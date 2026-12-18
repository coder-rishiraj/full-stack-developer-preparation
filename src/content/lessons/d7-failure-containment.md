---
summary: In a system of many services, one slow or broken dependency can take down everything that calls it. This lesson teaches the patterns that stop that from happening — timeouts and deadline propagation, retries with backoff and jitter, circuit breakers, bulkheads, cascading-failure analysis, and fallbacks — with the arithmetic and simulations that show why each one works and how they fit together.
difficulty: intermediate
minutes: 110
objectives:
  - Explain how a slow dependency exhausts a caller's threads and connections, and size timeouts and pools with Little's law
  - Design a retry policy with exponential backoff, jitter, retry budgets and idempotency, and explain how retries amplify across layers
  - Trace a circuit breaker through its closed, open and half-open states and choose its thresholds
  - Partition resources with bulkheads and failure domains so one failure cannot consume everything
  - Analyse a cascading failure step by step and choose fallbacks that degrade gracefully instead of failing loudly
---

## Introduction

Picture an online shop whose product page calls six other services: prices, stock, reviews, recommendations, shipping estimates and images. One afternoon the reviews service gets slow — not down, just slow, answering in 20 seconds instead of 20 milliseconds. Nothing in the shop's code is wrong. Yet within a minute the product page stops loading for everyone, and soon after, checkout fails too, even though checkout never calls reviews. How did a non-essential widget take down the whole shop?

The answer is that the product page's servers held a thread (and a connection, and some memory) for every request that was waiting on reviews. Waiting requests piled up until there were no threads left for anything, including requests that had nothing to do with reviews. Load balancers saw the servers stop answering, marked them unhealthy, and pushed their traffic onto the remaining servers, which then filled up faster. Users pressed refresh. Clients retried. A local slowdown became a global outage.

**Failure containment** is the set of design patterns that keep a failure where it starts. Each pattern answers one question:

- **Timeouts and deadlines** — how long am I willing to wait?
- **Retries with backoff and jitter** — should I try again, and when, without making things worse?
- **Circuit breakers** — when a dependency is clearly broken, how do I stop calling it for a while?
- **Bulkheads and failure domains** — how do I make sure one failing part can use only its own share of resources?
- **Cascading-failure analysis** — how do failures spread, and where must I break the chain?
- **Fallbacks and graceful degradation** — when a call fails, what do I show instead?

None of these is optional at scale, and none is enough alone. A timeout without a bulkhead still lets a slow dependency use every thread for the length of the timeout; a retry without a budget turns a brief blip into a flood; a circuit breaker without a fallback just fails faster. This lesson teaches each pattern, then shows how they combine.

## Before you start

- **Partial failure and failure modes** — remote calls can fail, hang or answer wrongly. See [[d4-partial-failure]] and [[d4-failure-modes]].
- **Latency percentiles and queueing** — p99, tail latency, and why queues grow without bound near saturation. See [[d4-latency-percentiles]] and [[d4-queueing-saturation]].
- **Idempotency** — retries are only safe when repeating an operation does no extra harm. See [[d4-idempotency]] and [[d4-retries-side-effects]].
- **Service communication** — synchronous calls between services and how they compound. See [[d6-service-communication]].
- **Overload control** — load shedding and backpressure, the server-side partner of this lesson's client-side patterns. See [[d7-overload-control]]. Helpful, not required.

## The intuition: fuses, bulkheads and a polite queue

Three everyday pictures carry most of this lesson.

A house has **fuses** (or breakers) on each circuit. When a faulty heater draws too much current, its fuse trips and that one circuit goes dark. The fridge and the lights keep working. Without fuses, the faulty heater could overheat the main wiring and burn down the whole house. A circuit breaker in software does the same: it notices that calls to one dependency keep failing and stops making them, so the failure cannot spread through the caller.

A ship's hull is divided into watertight compartments called **bulkheads**. A hole floods one compartment; the others stay dry and the ship floats. In software, a bulkhead is a separate, limited pool of threads, connections or capacity for each dependency or customer, so one flood fills only its own compartment.

Finally, imagine a shop door that jams. If every customer outside pushes on it again the instant it jams, the crowd crushes against it and nobody gets in. If each waits a different, growing amount of time before trying again, people get through one by one. That is **backoff with jitter**.

The analogies stop working in one important place. A house fuse protects against too much current, a single measurable quantity. In software the dangerous quantity is often *time*: a dependency that is slow is far more harmful than one that is down, because a fast failure frees its resources immediately while a slow one holds them. Most of this lesson is about turning slowness into fast, contained failure.

## Why slow is worse than down

Before the patterns, the arithmetic that motivates them. **Little's law** (from queueing theory) says that the average number of requests in a system equals the arrival rate times the average time each spends inside:

`concurrent requests = arrivals per second x seconds each request takes`

A server handling 200 requests per second, each taking 50 ms, has on average 200 x 0.05 = 10 requests in flight, so it needs about 10 threads (or connections, or memory slots). Now the dependency slows down. Every request still arrives at 200 per second, but each now holds its thread for as long as the caller is willing to wait. The program below works out what that does to a pool of 100 threads.

```js title="slow-dependency-pool.js"
// Little's law: busy threads = arrival rate x time each request holds a thread.
const arrivalsPerSec = 200;
const poolSize = 100;
const cases = [
  ['healthy dependency (50 ms)', 0.05],
  ['slow dependency, 30 s timeout', 30],
  ['slow dependency, 1 s timeout', 1],
  ['slow dependency, 300 ms timeout', 0.3],
];
for (const [label, holdSec] of cases) {
  const needed = arrivalsPerSec * holdSec;
  const fillSec = needed > poolSize ? (poolSize / arrivalsPerSec).toFixed(2) : '-';
  console.log(`${label.padEnd(32)} threads needed ${String(needed).padStart(5)}` +
    `  pool ${poolSize}  ${needed > poolSize ? 'EXHAUSTED after ' + fillSec + ' s' : 'ok'}`);
}
```

```output
healthy dependency (50 ms)       threads needed    10  pool 100  ok
slow dependency, 30 s timeout    threads needed  6000  pool 100  EXHAUSTED after 0.50 s
slow dependency, 1 s timeout     threads needed   200  pool 100  EXHAUSTED after 0.50 s
slow dependency, 300 ms timeout  threads needed    60  pool 100  ok
```

Read the rows top to bottom. With a healthy dependency, the pool is 90% idle. With a 30-second timeout, the server would need 6,000 threads; with 100, it is full half a second after the slowdown begins, and every later request, including those that never touch the slow dependency, waits or fails. A 1-second timeout still needs 200 threads and still fills the pool. Only when the timeout is close to the dependency's normal latency does the pool survive, and then most calls to the slow dependency fail fast.

Two conclusions follow, and the rest of the lesson builds on them. First, **timeouts must be short and deliberate**, because the timeout, not the dependency's real latency, sets how long a broken call holds resources. Second, **timeouts alone are not enough**: even a short timeout lets one slow dependency occupy a share of the pool proportional to its traffic, which is why you also need circuit breakers to stop calling it and bulkheads to cap its share.

```mermaid title="How one slow dependency exhausts a shared pool"
flowchart LR
  U["Users"] --> LB["Load balancer"]
  LB --> S1["Product service: 100 threads"]
  S1 -->|"fast"| P["Prices"]
  S1 -->|"fast"| ST["Stock"]
  S1 -->|"20 s per call"| R["Reviews (slow)"]
  S1 -.->|"no threads left"| C["Checkout requests also stall"]
```

Notice that the arrows to prices and stock are still healthy; the damage comes entirely from requests sitting on the reviews arrow, holding threads that every other request also needs.

## Timeouts & Deadline Propagation {#d7-timeouts-deadlines}

A **timeout** is the longest a caller will wait for an operation before giving up and treating it as failed. A **deadline** is the same idea expressed as an absolute moment ("this request must finish by 12:00:01.250") rather than a duration, and **deadline propagation** means passing that moment along with every downstream call, so that each service knows how much time is left for the whole request, not only for its own step.

### Which timeouts exist

A single HTTP or RPC call usually has several separate timeouts, and leaving any of them at its default is a classic mistake.

| Timeout | What it bounds | Typical value inside one data centre | What goes wrong without it |
|---|---|---|---|
| Connect timeout | Establishing the TCP (and TLS) connection | 100 ms – 1 s | A dead host that drops packets makes each connection attempt hang for the operating system's default, often over a minute on Linux |
| Read (socket) timeout | Gap between bytes received | Close to the expected response time | A server that accepted the connection but never answers holds the caller forever |
| Request (total) timeout | The whole call, including retries of the body | The caller's latency budget for this step | A slow trickle of bytes resets the read timeout on every byte and never trips it |
| Pool acquisition timeout | Waiting for a free connection from the client's pool | Short, tens of milliseconds | Callers queue silently behind an exhausted pool |

Many libraries default some of these to "wait forever". In Java, `java.net.http.HttpClient` has no request timeout unless you call `HttpRequest.Builder.timeout(...)` and no connect timeout unless you set `connectTimeout(...)`; JDBC drivers and many Redis clients have similar infinite or very long defaults. Treat "what are my timeouts?" as a required question for every dependency.

### Choosing the number

A useful starting rule: set the timeout a little above the dependency's **p99 or p99.9 latency under normal load**, and then check it fits the caller's own budget. If the stock service answers in 40 ms at p99 and 90 ms at p99.9, a timeout of about 150–200 ms means fewer than one call in a thousand is cut off on a normal day, while a slow day costs at most 200 ms of a thread per call. A timeout of 30 seconds protects nothing; it only decides how long the outage lasts in each thread.

The second check is the **budget**. If the user-facing request must finish in 1 second and the service makes three sequential calls, their timeouts plus local work must fit in that second. If they do not, the design is wrong (calls should be parallel, cached or removed), not the timeouts.

Setting timeouts too *short* is the opposite failure: calls that would have succeeded are abandoned, and if the caller retries, the dependency does the same work twice. A timeout that fires on 5% of normal traffic turns into a 5% extra load plus a 5% error rate. Base the number on measured latency, revisit it when latency changes, and alert when the timeout rate rises.

### Why each hop needs the remaining time, not its own timeout

In a chain of services, fixed per-hop timeouts do not add up correctly. Suppose a gateway calls orders, which calls pricing, which calls tax, and each hop waits up to 2 seconds for the next. The user's browser gives up after 1 second. When tax becomes slow, every service in the chain keeps working, and holding resources, for a request whose user has already left. Worse, if each hop retries on timeout, the work multiplies.

Deadline propagation fixes this. The first service sets an absolute deadline (now + 1,000 ms) and sends it with each call; each downstream service computes `remaining = deadline - now`, refuses to start work it cannot finish, and passes the same deadline on. The simulation compares the two on the same chain. It uses a virtual clock (plain numbers), so the output is the same on every run.

```js title="deadline-propagation.js"
// A request flows gateway -> orders -> pricing -> tax. Each hop does some local work
// before calling the next. The user gives up after 1000 ms.
// Today tax is slow (1500 ms). Compare fixed per-hop timeouts with a propagated deadline.
const hops = [
  { name: 'gateway', work: 20 },
  { name: 'orders', work: 100 },
  { name: 'pricing', work: 150 },
  { name: 'tax', work: 1500 }, // the slow one
];
const USER_DEADLINE = 1000;

function fixedTimeouts(timeoutMs) {
  // Each hop waits up to its own fixed timeout for the next, ignoring how much time is left.
  let clock = 0;
  const log = [];
  for (const h of hops) {
    clock += h.work;
    log.push(`${h.name} finished local work at t=${clock}ms`);
  }
  log.push(`user gave up at t=${USER_DEADLINE}ms; downstream still busy until t=${clock}ms`);
  log.push(`work done after nobody was waiting: ${clock - USER_DEADLINE}ms (fixed timeout ${timeoutMs}ms per hop)`);
  return log;
}

function propagated() {
  const deadline = USER_DEADLINE; // absolute deadline, carried in every call
  let clock = 0;
  const log = [];
  for (const h of hops) {
    const remaining = deadline - clock;
    if (remaining <= 0) { log.push(`${h.name}: deadline already passed, rejected without work`); break; }
    if (h.work > remaining) {
      clock = deadline;
      log.push(`${h.name}: had ${remaining}ms left, stopped at t=${clock}ms with DEADLINE_EXCEEDED`);
      break;
    }
    clock += h.work;
    log.push(`${h.name}: had ${remaining}ms left, finished local work at t=${clock}ms`);
  }
  log.push(`work done after nobody was waiting: 0ms`);
  return log;
}

console.log('--- fixed 2000 ms timeout at every hop ---');
fixedTimeouts(2000).forEach(l => console.log(l));
console.log('--- propagated deadline ---');
propagated().forEach(l => console.log(l));
```

```output
--- fixed 2000 ms timeout at every hop ---
gateway finished local work at t=20ms
orders finished local work at t=120ms
pricing finished local work at t=270ms
tax finished local work at t=1770ms
user gave up at t=1000ms; downstream still busy until t=1770ms
work done after nobody was waiting: 770ms (fixed timeout 2000ms per hop)
--- propagated deadline ---
gateway: had 1000ms left, finished local work at t=20ms
orders: had 980ms left, finished local work at t=120ms
pricing: had 880ms left, finished local work at t=270ms
tax: had 730ms left, stopped at t=1000ms with DEADLINE_EXCEEDED
work done after nobody was waiting: 0ms
```

With fixed timeouts, 770 ms of work happens after the user has given up. That waste is small for one request and enormous during an incident: it is capacity the system needs most when it has the least. With a propagated deadline, the tax service knows it has 730 ms left and stops at the deadline. A real implementation goes one step further: if a service knows from its own latency history that it cannot finish in the time left, it fails immediately instead of starting.

### How deadlines travel in practice

**gRPC** has deadlines built in. The client sets a deadline, the library sends the remaining time in the `grpc-timeout` request header, and the server sees it as the call's deadline. When the server makes its own outgoing calls with the incoming context (in Go, passing the request's `ctx`; in Java, within the same gRPC `Context`), the deadline carries over automatically, so the whole chain shares one budget. A call that runs out of time ends with the status `DEADLINE_EXCEEDED`.

**HTTP** has no standard deadline header. Teams that want propagation agree on one (for example a header carrying the absolute deadline in epoch milliseconds, or the remaining budget), set it at the edge, read it in middleware, and use it to compute each outgoing call's timeout as `min(own_timeout, remaining - safety_margin)`. Absolute times depend on clocks being roughly in sync; sending the *remaining duration* avoids that, at the cost of not counting network time in transit, which is why a small safety margin is subtracted at each hop.

Two details complete the picture. **Cancellation** should travel with the deadline: when the caller gives up, its outgoing call should be cancelled so that the callee can stop work (gRPC cancels the server's context when the client disconnects or cancels; HTTP servers can detect a closed connection). And a timeout on the caller's side does not by itself stop anything on the callee's side; a thread in another process carries on unless it is told, or checks the deadline itself.

> [!WARNING] A timeout does not undo the operation
> When a call times out, you do not know whether the callee did the work. A payment call that timed out may have charged the card. Treat a timeout as "outcome unknown", not "failed", and make the operation idempotent before retrying it. See [[d4-retries-side-effects]].

```quiz
Q: A service's dependency has a p99 latency of 80 ms. The service has 50 threads and receives 400 requests per second, every one of which calls the dependency. The dependency starts hanging. Which timeout keeps the service from running out of threads?
- [ ] 2 seconds, so that slow but successful calls are not cut off
- [ ] 500 ms, about six times the p99
- [x] About 100 ms, and even then a circuit breaker or bulkhead is needed for safety
- [ ] No timeout is needed because the load balancer will remove the dependency
> By Little's law, threads needed = 400/s x timeout. At 2 s that is 800 threads; at 500 ms, 200; at 100 ms, 40, which just fits in 50. So the timeout must be close to normal latency, and even then the hanging dependency uses 80% of the pool, which is why the timeout should be paired with a breaker or bulkhead. A load balancer in front of the dependency does not help when the dependency itself is the slow part, and it cannot free the caller's threads.
```

## Retries, Backoff & Jitter {#d7-retry-strategies}

A **retry** is a repeated attempt at an operation that failed, made in the hope that the failure was **transient**: a dropped packet, a server restarting during a deploy, a brief lock conflict. Retries are the cheapest reliability tool there is and also one of the most dangerous, because every retry is extra load, and it arrives exactly when the system is struggling.

### What to retry

Retry only when two things are true: the error is likely transient, and repeating the operation is safe.

| Response or error | Retry? | Why |
|---|---|---|
| Connection refused, connection reset, DNS failure | Yes, with backoff | The next attempt may reach a healthy instance |
| Timeout | Only if the operation is idempotent | The first attempt may have succeeded |
| HTTP 429 Too Many Requests, 503 Service Unavailable | Yes, after the `Retry-After` delay if the server sends one | The server is asking you to slow down, not to stop |
| HTTP 500, 502, 504 | Usually yes, if idempotent | Often a bad instance or a proxy problem |
| HTTP 400, 401, 403, 404, 409, 422 | No | The request itself is wrong; it will fail the same way again |
| gRPC `UNAVAILABLE` | Yes | Defined as transient |
| gRPC `DEADLINE_EXCEEDED` | Rarely | The overall budget is spent; retrying inside it rarely fits |

**Idempotent** operations give the same result however many times they run. GET, PUT and DELETE are idempotent by HTTP's definition (RFC 9110); POST is not, unless you make it so with an **idempotency key**: the client sends a unique key with the request, and the server stores the result under that key so a repeat returns the stored result instead of acting again. See [[d6-idempotency]] for how to build that store.

### Backoff: wait longer each time

Retrying instantly is the worst choice. If a server is overloaded, an instant retry adds load at the worst moment; if it is restarting, the retry fails too. **Exponential backoff** waits longer after each failure: `delay = base x 2^attempt`, capped at a maximum. With a base of 100 ms and a cap of 5 s, the waits are 100, 200, 400, 800, 1,600, 3,200, 5,000, 5,000 ms. The cap stops the wait growing absurdly; a **maximum number of attempts** (typically 2–4 in total for a synchronous call) stops the loop.

### Jitter: do not wait in step

Backoff alone has a trap. When a shared dependency fails, thousands of clients fail at the same moment, and if they all use the same backoff schedule, they all retry at the same moment, fail together again, and retry together again. The retries arrive as synchronised waves. **Jitter** adds randomness to each wait so clients spread out. The common variants:

- **Full jitter**: `delay = random(0, base x 2^attempt)`. The widest spread.
- **Equal jitter**: `delay = half + random(0, half)`, where `half = (base x 2^attempt) / 2`. Guarantees some minimum wait.
- **Decorrelated jitter**: each delay is random between the base and three times the previous delay, capped. Similar results to full jitter.

The simulation below sends 500 clients at a recovering service in the same instant. The service accepts 20 requests per 10 ms slot, and rejecting extra requests costs it work too (every 40 excess requests in a slot cost one accepted request), which is how real servers behave: turning a request away still means accepting a connection and parsing headers. A seeded random-number generator keeps the output identical on every run.

```js title="retry-jitter.js"
// 500 clients hit a recovering service at the same moment. The service can
// accept 20 requests per 10 ms slot, but rejecting costs work too: every 40
// extra requests in a slot cost it one accepted request. Rejected calls retry.
// Compare retry schedules: how many calls in total, and how long until all succeed?
function mulberry32(seed) { // tiny deterministic PRNG so output is repeatable
  return function () {
    seed |= 0; seed = (seed + 0x6D2B79F5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const CLIENTS = 500, SLOT = 10, CAPACITY = 20, BASE = 10, CAP = 5000;

function delay(attempt, rand, kind) {
  const exp = Math.min(CAP, BASE * 2 ** attempt);
  if (kind === 'immediate') return SLOT;          // retry in the next slot
  if (kind === 'exponential') return exp;          // same schedule for everyone
  if (kind === 'equal jitter') return exp / 2 + rand() * (exp / 2);
  return rand() * exp;                             // full jitter
}

function run(kind) {
  const rand = mulberry32(7);
  const due = new Map();                           // slot -> [{id, attempt}]
  const add = (slot, c) => { if (!due.has(slot)) due.set(slot, []); due.get(slot).push(c); };
  for (let id = 0; id < CLIENTS; id++) add(0, { id, attempt: 0 });
  let calls = 0, done = 0, slot = 0, peak = 0;
  while (done < CLIENTS) {
    const batch = due.get(slot) || [];
    due.delete(slot);
    calls += batch.length;
    peak = Math.max(peak, batch.length);
    const excess = Math.max(0, batch.length - CAPACITY);
    const accepts = Math.max(1, CAPACITY - Math.floor(excess / 40));
    batch.forEach((c, i) => {
      if (i < accepts) { done++; return; }         // accepted
      const wait = delay(c.attempt, rand, kind);
      add(slot + Math.max(1, Math.ceil(wait / SLOT)), { id: c.id, attempt: c.attempt + 1 });
    });
    slot++;
  }
  return { calls, ms: slot * SLOT, peak };
}
console.log('schedule        total calls  all done at  busiest slot');
for (const kind of ['immediate', 'exponential', 'equal jitter', 'full jitter']) {
  const r = run(kind);
  console.log(`${kind.padEnd(15)} ${String(r.calls).padStart(11)}  ${String(r.ms).padStart(8)} ms  ${String(r.peak).padStart(12)}`);
}
```

```output
schedule        total calls  all done at  busiest slot
immediate             10779       370 ms           500
exponential           10779    140120 ms           500
equal jitter           2895       610 ms           500
full jitter            2664       820 ms           500
```

Look at the "total calls" column first. Immediate retries and plain exponential backoff both make about 10,800 calls to serve 500 clients, more than 20 per client, because every retry wave arrives together and the service spends its capacity turning most of it away. Plain exponential backoff is the worst of both: just as wasteful, and it takes over two minutes because the synchronised waves are spaced ever further apart. Both jittered schedules serve everyone with 2,700 to 2,900 calls, roughly a quarter of the load, in under a second. Immediate retry looks quick here only because the model has nothing else competing for the service; in a real outage, four times the load lands on a service that is trying to recover, and with a slightly stronger overload penalty it never recovers at all. Every row's busiest slot is 500 because all clients make their first attempt together; jitter can only spread the retries.

### Retries multiply across layers

Retries at several layers multiply. If a mobile app retries 3 times, the gateway retries 3 times, and the service retries its database call 3 times, one user action can become 3 x 3 x 3 = 27 database calls during an outage. The rule that follows is to **retry at one layer only**, usually the one closest to the failure that knows whether the operation is safe, and to make other layers fail fast. Where that is hard to enforce, a server can mark a failure as "do not retry" (for example, when it is overloaded), and callers respect that marker.

### Retry budgets

Even at one layer, a retry policy that retries every failure can double load in an incident: if 100% of calls fail, every call becomes two or three. A **retry budget** caps retries as a share of normal traffic, for example "retries may add at most 10% to the request rate". It is usually a token bucket: each successful call adds a fraction of a token, each retry spends a whole one, and when the bucket is empty, failures are returned without retrying. When things are healthy, the occasional failure is retried; in a full outage, retries stop by themselves. gRPC's retry throttling, Envoy's retry budgets and the AWS SDKs' retry quotas all work this way.

### Hedged requests

A **hedged request** is a retry sent *before* the first attempt has failed: if no answer arrives within, say, the p95 latency, the client sends a second copy to another replica and uses whichever answers first, cancelling the other. This attacks tail latency rather than failures, and it is safe only for idempotent reads. Its cost is bounded (about 5% extra requests if you hedge at p95), and it was popularised by Dean and Barroso's "The Tail at Scale" (2013). Do not hedge when the tail is caused by overload, because the extra copies add to it.

> [!MISTAKE] Retrying inside a loop with a fixed sleep
> `for (i = 0; i < 5; i++) { try { call(); break; } catch { sleep(1000); } }` retries non-idempotent calls, retries 4xx errors, uses no jitter, ignores `Retry-After`, has no budget, and can run past the caller's deadline. Use your client library's retry policy (or a library such as Resilience4j) and configure each of those things explicitly.

```quiz
Q: A checkout service calls a payment provider with POST /charges. The call times out. What should a correct retry policy do?
- [ ] Never retry, because POST is not idempotent
- [ ] Retry immediately up to five times, because timeouts are transient
- [x] Retry with backoff and jitter, sending the same idempotency key, within the request's remaining deadline
- [ ] Retry once without delay, then give up and tell the user the payment failed
> A timeout means the outcome is unknown: the charge may have happened. Retrying with the same idempotency key lets the provider return the original result instead of charging twice, so the retry becomes safe. "Never retry" leaves many recoverable failures unrecovered and still leaves the unknown outcome to resolve; immediate retries add load and synchronise; telling the user it failed may be false, because the first attempt may have succeeded.
```

## Circuit Breakers {#d7-circuit-breakers}

A **circuit breaker** is a wrapper around calls to a dependency that tracks recent failures and, when they cross a threshold, **stops making calls for a while**, failing them instantly instead. After a cooling-off period it lets a few trial calls through; if they succeed, normal calling resumes. It exists because retries and timeouts still *call* a broken dependency: each call costs a thread for the timeout and adds load to a service that is trying to recover. A breaker removes that load and returns errors in microseconds.

### The three states

```mermaid title="Circuit breaker states"
stateDiagram-v2
  [*] --> Closed
  Closed --> Open: failure rate over threshold in window
  Open --> HalfOpen: wait duration has passed
  HalfOpen --> Closed: trial calls succeed
  HalfOpen --> Open: trial calls fail
```

- **Closed** (normal): calls pass through. The breaker records each outcome in a **sliding window**, either the last N calls (count-based) or the last N seconds (time-based). When the failure rate in the window passes a threshold, and the window holds at least a minimum number of calls, it trips.
- **Open**: calls are rejected at once with an error (in Resilience4j, `CallNotPermittedException`), without touching the network. The caller uses a fallback or returns an error. After a configured wait, the breaker moves to half-open.
- **Half-open**: a small number of trial calls are allowed through. If they succeed, the breaker closes; if they fail, it opens again for another wait.

Notice the electrical analogy is reversed from everyday speech: "closed" means current flows (calls go through) and "open" means the circuit is broken (calls stop).

### A breaker on a virtual clock

The class below implements a count-based breaker. A dependency is down from t = 2,000 ms to t = 9,000 ms, and the caller makes one call every 250 ms. The clock is a loop variable, so nothing actually waits.

```js title="circuit-breaker.js"
// A count-based circuit breaker driven by a virtual clock (no real waiting).
class CircuitBreaker {
  constructor({ windowSize, minCalls, failureRate, openMs, halfOpenCalls }) {
    Object.assign(this, { windowSize, minCalls, failureRate, openMs, halfOpenCalls });
    this.state = 'CLOSED';
    this.window = [];        // last N outcomes: true = failure
    this.openedAt = 0;
    this.trial = [];         // outcomes of half-open trial calls
  }
  allow(now) {
    if (this.state === 'OPEN' && now - this.openedAt >= this.openMs) {
      this.to('HALF_OPEN', now);
    }
    if (this.state === 'OPEN') return false;
    if (this.state === 'HALF_OPEN') return this.trial.length < this.halfOpenCalls;
    return true;
  }
  record(now, failed) {
    if (this.state === 'HALF_OPEN') {
      this.trial.push(failed);
      if (failed) return this.to('OPEN', now);          // one bad trial reopens
      if (this.trial.length === this.halfOpenCalls) this.to('CLOSED', now);
      return;
    }
    this.window.push(failed);
    if (this.window.length > this.windowSize) this.window.shift();
    const fails = this.window.filter(Boolean).length;
    if (this.window.length >= this.minCalls && fails / this.window.length >= this.failureRate) {
      this.to('OPEN', now);
    }
  }
  to(state, now) {
    console.log(`t=${String(now).padStart(5)}ms  ${this.state} -> ${state}`);
    this.state = state;
    if (state === 'OPEN') this.openedAt = now;
    this.trial = [];
    if (state === 'CLOSED') this.window = [];
  }
}

const cb = new CircuitBreaker({ windowSize: 10, minCalls: 5, failureRate: 0.5, openMs: 5000, halfOpenCalls: 3 });
// The dependency is down from t=2000 to t=9000. One call every 250 ms.
const isDown = t => t >= 2000 && t < 9000;
let sent = 0, rejected = 0;
for (let t = 0; t <= 16000; t += 250) {
  if (!cb.allow(t)) { rejected++; continue; }   // fail fast: no network call made
  sent++;
  cb.record(t, isDown(t));
}
console.log(`calls sent to dependency: ${sent}, rejected instantly by breaker: ${rejected}`);
```

```output
t= 3000ms  CLOSED -> OPEN
t= 8000ms  OPEN -> HALF_OPEN
t= 8000ms  HALF_OPEN -> OPEN
t=13000ms  OPEN -> HALF_OPEN
t=13500ms  HALF_OPEN -> CLOSED
calls sent to dependency: 27, rejected instantly by breaker: 38
```

Trace it. Calls succeed until t = 2,000. At t = 3,000 the window of the last 10 calls holds 5 failures (2,000, 2,250, 2,500, 2,750 and 3,000), which reaches the 50% threshold, and the breaker opens. For the next 5 seconds calls are rejected instantly. At t = 8,000 it goes half-open and sends one trial call; the dependency is still down, so it reopens at once. At t = 13,000 it tries again; the dependency recovered at 9,000, so the three trial calls succeed and the breaker closes at 13,500. Of 65 calls, 38 never touched the network. Those 38 are threads that were not held for a timeout and load the recovering dependency never saw.

This simple version reopens on the first failed trial. Production libraries are more forgiving: Resilience4j, for example, computes a failure rate over all of the half-open trial calls and compares it with the same threshold.

### Choosing thresholds

| Setting | What it does | How to choose |
|---|---|---|
| Failure-rate threshold | Rate in the window that trips the breaker | High enough that normal error rates never trip it; 50% is a common start |
| Window size and type | How much history is judged | Enough calls for a stable rate; time-based for bursty traffic, count-based for steady traffic |
| Minimum calls | Calls needed before judging at all | Stops 1 failure out of 2 calls (50%) from tripping a quiet service |
| Slow-call threshold | Calls slower than this count as "slow"; a high slow-call rate also trips | Catches the hanging dependency that never returns an error |
| Wait in open state | How long to stop calling | Long enough for a restart or failover (seconds to a minute) |
| Trial calls in half-open | How many probes decide recovery | A few, so one lucky call does not reopen the floodgates |

Two settings deserve emphasis. The **slow-call threshold** matters because the most dangerous dependency is the slow one, and a breaker that counts only errors does not trip until timeouts fire. And **what counts as a failure** must be chosen: a 404 for a missing product is a correct answer, not a dependency failure, and counting it would trip the breaker on ordinary traffic.

In Java, Resilience4j is the standard library (Netflix's Hystrix, which popularised the pattern, has been in maintenance mode since 2018). Its configuration maps onto the table above:

```java title="BreakerConfig.java"
// Fragment: needs the io.github.resilience4j:resilience4j-circuitbreaker dependency.
CircuitBreakerConfig config = CircuitBreakerConfig.custom()
    .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
    .slidingWindowSize(50)
    .minimumNumberOfCalls(20)
    .failureRateThreshold(50)                         // percent
    .slowCallDurationThreshold(Duration.ofMillis(500))
    .slowCallRateThreshold(80)                        // percent
    .waitDurationInOpenState(Duration.ofSeconds(15))
    .permittedNumberOfCallsInHalfOpenState(5)
    .build();
CircuitBreaker reviews = CircuitBreaker.of("reviews", config);
Supplier<List<Review>> guarded =
    CircuitBreaker.decorateSupplier(reviews, () -> reviewsClient.fetch(productId));
```

### Where the breaker lives

A breaker in each client instance sees only that instance's calls. With 100 instances, each needs its own minimum number of calls before it trips, so detection is slower and some instances trip while others do not. That is usually acceptable, and it avoids the cost and fragility of sharing state. The alternative is to let the network layer do it: a **service mesh** or proxy (Envoy's outlier detection, for example) ejects individual unhealthy *instances* of a dependency from the load-balancing pool, which is finer-grained than a breaker that cuts off the whole dependency. Many systems use both: outlier detection for one bad instance, a client breaker for a dependency that is wholly down. See [[d6-service-mesh]].

> [!TIP] Expose breaker state as a metric
> Every transition (closed to open, open to half-open) should be a counter and a log line, and "breaker open" for a critical dependency should alert. A breaker that quietly sits open hides an outage behind fallbacks until a customer notices.

```quiz
Q: A breaker counts only exceptions as failures, with a 5-second timeout on each call. The dependency starts answering every call correctly but in 4.5 seconds. What happens?
- [ ] The breaker opens quickly, because the calls are slow
- [x] The breaker stays closed and the caller's threads fill up with slow calls; a slow-call threshold would fix this
- [ ] The breaker opens after the timeout fires
- [ ] Nothing harmful happens, because every call succeeds
> No call throws, because 4.5 s is under the 5 s timeout, so the failure rate stays at zero and the breaker never trips. Meanwhile each call holds a thread for 4.5 s instead of a few milliseconds, which is exactly the slow-dependency exhaustion from earlier. Counting calls slower than, say, 500 ms as slow, with a slow-call rate threshold, lets the breaker trip on latency as well as errors.
```

## Bulkheads & Failure Domains {#d7-bulkheads}

A **bulkhead** is a hard limit on how much of a shared resource one part of the system can use, so that when that part fails or slows, it fills only its own share. The resource may be threads, connections, memory, queue slots, CPU, or whole machines. A **failure domain** is the set of things that fail together because they share something: a process, a host, a rack, an availability zone, a region, a deployment, a database. Bulkheads draw lines inside a process; failure domains draw them across the infrastructure. Both apply the same idea: decide in advance how far any one failure can reach.

### Bulkheads inside a service

The usual forms are:

- **Separate thread pools per dependency** (thread-pool isolation). Calls to reviews run on a 20-thread pool; calls to search on a 40-thread pool. When reviews hangs, only its 20 threads hang.
- **Semaphores per dependency** (semaphore isolation). The call runs on the caller's thread, but at most N callers may be inside it at once; the next one is rejected immediately. Cheaper than a pool, but it cannot interrupt a call that hangs, so it relies on the call's own timeout.
- **Separate connection pools** per database or downstream service, so one slow query pattern cannot take every connection.
- **Per-tenant or per-priority quotas**, so one noisy customer, or batch traffic, cannot crowd out others (see [[d7-priority-fairness]]).

The simulation compares one shared pool of 60 workers with bulkheads of 40 (search) and 20 (reviews), while reviews has become slow (2 s per call) and search is healthy (30 ms). Both get 10 requests every 10 ms for 5 seconds.

```js title="bulkhead.js"
// One service calls two dependencies: "search" (fast) and "reviews" (just became slow).
// Compare one shared pool of 60 workers with bulkheads of 40 (search) and 20 (reviews).
// Time advances in 10 ms ticks; each dependency gets 10 requests per tick for 5 s.
const TICK = 10, DURATION = 5000, PER_TICK = 10;
const latency = { search: 30, reviews: 2000 };   // reviews holds a worker for 2 s

function simulate(pools) {             // pools: name -> {size, members}
  const busy = {};                     // pool name -> array of finish times
  for (const p of Object.keys(pools)) busy[p] = [];
  const stats = { search: { ok: 0, rejected: 0 }, reviews: { ok: 0, rejected: 0 } };
  for (let t = 0; t < DURATION; t += TICK) {
    for (const p of Object.keys(busy)) busy[p] = busy[p].filter(end => end > t);
    for (let i = 0; i < PER_TICK; i++) {
      for (const dep of ['reviews', 'search']) {   // reviews arrive first each tick
        const pool = Object.keys(pools).find(p => pools[p].members.includes(dep));
        if (busy[pool].length < pools[pool].size) {
          busy[pool].push(t + latency[dep]);
          stats[dep].ok++;
        } else {
          stats[dep].rejected++;       // no free worker: fail fast
        }
      }
    }
  }
  return stats;
}
const show = (label, s) => console.log(`${label}\n  search : ${s.search.ok} served, ${s.search.rejected} rejected` +
  `\n  reviews: ${s.reviews.ok} served, ${s.reviews.rejected} rejected`);
show('shared pool of 60', simulate({ shared: { size: 60, members: ['search', 'reviews'] } }));
show('bulkheads 40 + 20', simulate({
  searchPool: { size: 40, members: ['search'] },
  reviewsPool: { size: 20, members: ['reviews'] },
}));
```

```output
shared pool of 60
  search : 147 served, 4853 rejected
  reviews: 180 served, 4820 rejected
bulkheads 40 + 20
  search : 5000 served, 0 rejected
  reviews: 60 served, 4940 rejected
```

With a shared pool, slow reviews calls take over the workers within the first ticks, and search, which is perfectly healthy, serves only 147 of 5,000 requests. With bulkheads, search serves all 5,000 and reviews is confined to its 20 workers. Reviews does worse in absolute terms (60 served instead of 180) because it has fewer workers, and that is the point: the broken dependency loses, and the healthy one is protected.

### Sizing a bulkhead

Use Little's law with the dependency's healthy numbers and some headroom: a dependency called 1,000 times a second with a p99 of 30 ms needs about 1,000 x 0.03 = 30 concurrent slots at p99; 40 leaves room for spikes. A pool sized for healthy traffic is exactly what you want, because it caps the damage a slow dependency can do to that number of slots. Oversizing a bulkhead ("give it 500 threads to be safe") quietly removes the protection.

### Failure domains across the infrastructure

The same thinking applies at every scale:

| Failure domain | What fails together | How to contain it |
|---|---|---|
| Process | One bad request (a memory leak, an infinite loop) | Many instances; restart on liveness failure |
| Host or rack | Power, network switch, noisy neighbour | Spread replicas with anti-affinity rules |
| Availability zone | A data centre's power or network | Run in at least two or three zones; see [[d7-redundancy]] |
| Region | A cloud region, its control plane | Multi-region design; see [[d7-multi-region]] |
| Deployment | A bad release reaches every instance at once | Canary and staged rollouts, one zone or cell at a time |
| Cell or shard | A poison customer, a hot partition | **Cell architecture**: many independent copies of the stack, each serving a subset of customers; see [[d7-cell-architecture]] |

**Shuffle sharding** is a clever refinement for multi-tenant services. Instead of assigning each customer to one of 8 fixed groups of workers (so a bad customer harms one-eighth of everyone), assign each customer a random combination of, say, 2 workers out of 8. There are 28 such pairs, so the chance that another customer shares *both* of a bad customer's workers is small, and customers that share only one worker still have the other. The blast radius of one bad customer shrinks from "everyone in my group" to "almost nobody".

The cost of every bulkhead is efficiency. Idle threads in one pool cannot help a busy neighbour; a customer in a quiet cell cannot use spare capacity in another. You trade some utilisation for a guaranteed limit on damage.

```quiz
Q: A team gives every dependency its own thread pool but sizes each pool at 500 threads "so nothing is ever rejected". A dependency normally needs 10 concurrent calls. What have they achieved?
- [ ] Strong isolation, because each dependency has its own pool
- [x] Little isolation, because a slow dependency can still hold 500 threads and starve the process of memory and CPU
- [ ] Better latency, because there is never any queueing
- [ ] Nothing changes, because the operating system limits threads anyway
> A bulkhead protects by its limit. At 500 threads a hanging dependency can still pin hundreds of threads, each with its own stack memory, and the process degrades for everyone. Sizing the pool near the healthy concurrency (10 plus headroom, say 20) caps the damage at 20 threads. Rejections when a dependency is slow are the desired behaviour, not a defect.
```

## Cascading Failure Analysis {#d7-cascading-failures}

A **cascading failure** is one that spreads: a failure in one component increases the load or the waiting on others until they fail too, which increases load further. It is the reason small faults become large outages, and **cascading-failure analysis** is the habit of tracing, before an incident, how a fault in each component could spread, and where the chain is broken.

### The common mechanisms

Almost every cascade is driven by **positive feedback**: the failure causes something that makes the failure worse. The usual loops are:

1. **Resource exhaustion through waiting.** A slow dependency holds callers' threads and connections, so the callers slow down, so *their* callers hold resources too. Slowness travels upstream.
2. **Load redistribution.** When one server of five dies, the load balancer spreads its traffic over four. If they were already at 85% utilisation, each is now above 100%. One of them falls over, and the remaining three are hit harder still.
3. **Retry amplification.** Failures cause retries, retries add load, load causes failures (see [[d7-retry-strategies]]).
4. **Cache failure.** A cache absorbs most reads. If it fails or is flushed, the database underneath suddenly receives many times its normal load, and was never sized for it (see [[d5-cache-stampede]] and [[d7-cache-failure]]).
5. **Health-check death spirals.** An overloaded server answers health checks slowly, the load balancer marks it down, its traffic moves to others, they get overloaded and fail their health checks too. The health check, meant to remove broken servers, removes busy ones.
6. **Slow recovery.** Restarted servers come up with cold caches, empty connection pools and an un-warmed JIT compiler, receive full traffic, and fall over again before they warm up.

A related idea from research (Bronson and colleagues, "Metastable Failures in Distributed Systems", 2021) explains why some outages persist after their trigger is gone: the system enters a **metastable** state where the feedback loop (for example retries) keeps load high enough to stay failed even though the original fault, say a brief network blip, has ended. Recovering requires breaking the loop, by shedding load or turning retries off, not only by fixing the trigger.

### A cascade in numbers

Load redistribution is the easiest loop to see with arithmetic. Five servers share 4,600 requests per second; each can serve 1,000. In normal operation each runs at 920 per second, 92%. One server fails.

```js title="load-redistribution-cascade.js"
// Five servers share 4,600 requests/s behind a load balancer. Each can serve 1,000/s.
// A server pushed past 110% of its capacity runs out of memory and crashes (an assumption
// standing in for real death spirals: GC thrash, queue growth, health checks timing out).
function run(label, { shed }) {
  console.log(label);
  let alive = 5;
  const load = 4600, capacity = 1000;
  alive--;                                   // one server fails for an unrelated reason
  console.log(`  server lost; ${alive} remain`);
  while (alive > 0) {
    const offered = load / alive;
    const served = shed ? Math.min(offered, capacity) : offered;
    const pct = Math.round((served / capacity) * 100);
    if (!shed && pct > 110) {
      alive--;
      console.log(`  each server gets ${Math.round(offered)}/s (${pct}%) -> one crashes; ${alive} remain`);
      continue;
    }
    const dropped = Math.round(offered - served) * alive;
    console.log(`  each server gets ${Math.round(offered)}/s, serves ${Math.round(served)}/s;` +
      ` ${dropped}/s rejected fast; stable`);
    break;
  }
  if (alive === 0) console.log('  total outage');
}
run('without load shedding:', { shed: false });
run('with load shedding at capacity:', { shed: true });
```

```output
without load shedding:
  server lost; 4 remain
  each server gets 1150/s (115%) -> one crashes; 3 remain
  each server gets 1533/s (153%) -> one crashes; 2 remain
  each server gets 2300/s (230%) -> one crashes; 1 remain
  each server gets 4600/s (460%) -> one crashes; 0 remain
  total outage
with load shedding at capacity:
  server lost; 4 remain
  each server gets 1150/s, serves 1000/s; 600/s rejected fast; stable
```

Without protection, losing one server out of five destroys all five in a chain, because each survivor's share exceeds what it can survive. With load shedding, each remaining server accepts its capacity and rejects the excess fast and cheaply, so the system serves 4,000 of 4,600 requests per second instead of zero. Two lessons follow: run with **headroom** (with N servers, keep utilisation below (N-1)/N so that losing one still fits, here 80%), and make servers **shed load instead of dying** when overloaded (see [[d7-load-shedding]]).

### Walkthrough: what happens when the reviews service slows down

This is the outage from the introduction, step by step, with the defence that breaks each link.

1. **t = 0.** A bad index makes the reviews database slow; reviews' p99 goes from 20 ms to 20 s. *Defence: none yet; this is the trigger.*
2. **t = 1 s.** The product service has a 30 s timeout on reviews and a shared 100-thread pool. At 200 requests per second, the pool is full in half a second. *Defence: a 200 ms timeout plus a 20-thread bulkhead would confine the damage to reviews' slots.*
3. **t = 5 s.** Product pages stop loading. The gateway retries each product call twice, tripling the load on the product service. *Defence: retry at one layer only, with a budget.*
4. **t = 15 s.** The product service fails its health checks because the health endpoint, too, waits for a thread. The load balancer removes instances one by one, pushing traffic onto the rest. *Defence: health endpoints that do not depend on downstream services and run on a reserved thread; readiness that fails slowly, with hysteresis.*
5. **t = 30 s.** Checkout calls the product service to validate items, and its threads now wait on product. Checkout fails, though it never calls reviews. *Defence: a breaker on checkout's call to product, and the bulkhead in step 2 that would have prevented this.*
6. **t = 10 min.** Engineers fix the index. Reviews is fast again, but users refreshing and clients retrying keep the product service overloaded, and restarted instances die on start-up. *Defence: load shedding, retry budgets, and slow ramp-up of restarted instances to break the metastable loop.*

```mermaid title="The cascade and where each defence cuts it"
flowchart TB
  T["Reviews slow"] --> E["Product threads exhausted"]
  E --> R["Gateway retries x3"]
  R --> E
  E --> H["Health checks fail"]
  H --> M["Traffic moves to fewer instances"]
  M --> E
  E --> C["Checkout waits on product"]
  B1["Timeout + bulkhead"] -.->|"cuts"| E
  B2["Retry budget"] -.->|"cuts"| R
  B3["Breaker on product"] -.->|"cuts"| C
```

Notice the two loops back into "Product threads exhausted": those are the positive feedback that turns a slow widget into an outage, and each defence breaks one edge.

### How to analyse a design for cascades

For each component on a critical path, ask three questions and write the answers down. *If this becomes slow (not down), what holds resources waiting for it, and what limits that?* *If this disappears, where does its load go, and is there headroom there?* *What retries, refreshes or reconnections does its failure trigger, and what caps them?* A design review that answers these for every arrow in the diagram finds most cascades before production does. Chaos experiments (injecting latency or killing instances on purpose, in staging and then carefully in production) check that the answers are true.

```quiz
Q: A service runs on 4 servers at 85% utilisation. One server fails. Each server sheds load above 100% of capacity. What happens?
- [ ] All servers crash because 85% is too high
- [x] The 3 survivors each get about 113% of capacity, serve 100%, and reject the excess, so about 12% of requests fail but the service stays up
- [ ] Nothing, because 85% leaves 15% headroom
- [ ] The load balancer sends the failed server's traffic back to users as errors only
> Total load is 4 x 0.85 = 3.4 servers' worth. Spread over 3, it is about 113% each. With shedding, each serves 100% and rejects the rest: 0.4 of 3.4, roughly 12% of requests. Without shedding, the overloaded servers could fail in turn, as in the cascade simulation. 15% headroom on 4 servers is not enough to absorb losing one, which needs utilisation at or below 75%.
```

## Fallbacks & Graceful Degradation {#d7-fallbacks}

A **fallback** is what a caller does instead when a call fails, times out or is rejected by a breaker or bulkhead. **Graceful degradation** is the broader design goal: when parts of the system fail, the product loses features in a planned order rather than failing completely. A product page without reviews is a slightly worse product page; a product page that does not load is a lost sale.

### Kinds of fallback

| Fallback | Example | Good for | Watch out for |
|---|---|---|---|
| Stale or cached data | Show yesterday's recommendations, last known price | Data that changes slowly | Showing stale data where freshness matters (balances, stock levels for the last item) |
| Default or static value | "Popular items" instead of personalised ones; standard shipping estimate | Non-essential personalisation | Defaults that look like real answers and mislead |
| Hide the feature | Omit the reviews widget | Optional page sections | The page layout must handle the missing section |
| Simpler computation | Rule-based fraud score instead of the ML model | Decisions that have a cruder safe version | The simpler path must be tested and sized |
| Alternate provider | Second payment or SMS provider | Critical external dependencies | Cost, and whether the alternate shares the failure |
| Queue for later | Accept the order, charge the card when the processor recovers | Actions that can complete asynchronously | Telling the user honestly what happened |
| Fail open or fail closed | Rate limiter unavailable: allow (open) or deny (closed) | Policy checks | Choose per check: fail closed for authorisation, often open for rate limits |

The last row is the most consequential decision. **Failing open** means allowing the action when the check cannot run; **failing closed** means refusing it. An authorisation check must fail closed, because letting everyone in is worse than an outage. A rate limiter often fails open, because blocking all traffic when the limiter's cache is down would cause the very outage it exists to prevent. Decide each case explicitly and write it down.

### A fallback in Java

This program asks a slow recommendations service for results with a 300 ms limit, and returns a static "popular items" list when it times out. `CompletableFuture.orTimeout` (Java 9 and later) completes the future exceptionally with a `TimeoutException` if no result arrives in time.

```java title="Main.java"
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public class Main {
    // Stands in for a remote recommendations service that has become slow.
    static List<String> fetchRecommendations(String userId) {
        try {
            Thread.sleep(2_000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return List.of("personalised-1", "personalised-2");
    }

    // Last good answer kept from earlier calls; a static list if we have nothing.
    static final List<String> POPULAR = List.of("bestseller-1", "bestseller-2");

    static List<String> recommendationsWithFallback(String userId) {
        return CompletableFuture
                .supplyAsync(() -> fetchRecommendations(userId))
                .orTimeout(300, TimeUnit.MILLISECONDS)          // Java 9+
                .exceptionally(error -> {
                    String why = error instanceof TimeoutException
                            || error.getCause() instanceof TimeoutException
                            ? "timeout" : error.toString();
                    System.out.println("fallback used (" + why + ")");
                    return POPULAR;
                })
                .join();
    }

    public static void main(String[] args) {
        long start = System.nanoTime();
        List<String> recs = recommendationsWithFallback("u42");
        long ms = (System.nanoTime() - start) / 1_000_000;
        System.out.println(recs);
        System.out.println("answered within 1 s: " + (ms < 1_000));
    }
}
```

```output
fallback used (timeout)
[bestseller-1, bestseller-2]
answered within 1 s: true
```

The caller gets an answer in about 300 ms instead of 2 seconds, and the page renders with popular items. Note what `orTimeout` does *not* do: the background task keeps sleeping on its thread until it finishes, because timing out the future does not interrupt the work. In a real client you would pass the deadline to the HTTP call itself so the work stops too, and run it on a bounded executor (a bulkhead) rather than the shared common pool.

### Rules for fallbacks that work

A fallback is code that runs only during incidents, which makes it the least-tested code in the system. Four rules keep it honest.

**The fallback must not depend on the thing that failed.** A fallback that reads "last known recommendations" from the same database that just went down fails too. Keep fallback data somewhere independent (a local cache, a static file baked into the deploy).

**The fallback must be cheaper than the primary.** A fallback that runs an expensive database query when the cache is down multiplies load on the database at the worst moment. That is a cascade wearing a fallback's clothes.

**The fallback must be exercised.** Test it in normal operation: some teams serve the degraded path to a small fraction of traffic continuously, or switch to it during game days. Feature flags and **kill switches** (flags that turn off a non-essential feature instantly) let operators degrade on purpose during an incident, before anything breaks.

**The fallback must be visible.** Count every fallback served and alert when the rate rises; otherwise a broken dependency can sit hidden behind defaults for weeks.

A related design principle is **static stability**: a system should keep working in its last known good state when a dependency, especially a control plane, is unavailable. A load balancer that cannot reach its configuration service should keep routing with its last configuration rather than drop all routes; a service that cannot fetch new feature-flag values should keep the old ones. Static stability is a fallback planned at the architecture level.

```quiz
Q: The fraud-scoring service is down. Which fallback is the most defensible for a checkout service?
- [ ] Skip fraud checks for all orders until the service is back
- [ ] Reject all orders, because fraud checks failed
- [x] Accept orders under a value limit using simple rules, and hold larger orders for review
- [ ] Retry the fraud service in a loop until it answers
> Fraud checks protect money, so failing fully open invites fraud; failing fully closed turns a fraud-service outage into a total sales outage. A simpler rule-based check with a value limit, plus queuing risky orders for review, keeps most revenue flowing with bounded risk. Retrying in a loop holds threads and adds load to a service that is down.
```

## Putting the patterns together

The patterns work as layers around each remote call. From the outside in, a common arrangement is:

```mermaid title="Resilience layers around one dependency call"
flowchart LR
  Req["Incoming request with deadline"] --> FB["Fallback handler"]
  FB --> RT["Retry: backoff, jitter, budget"]
  RT --> CB["Circuit breaker"]
  CB --> BH["Bulkhead: max concurrent calls"]
  BH --> TO["Timeout: min of own limit and remaining deadline"]
  TO --> D["Dependency"]
```

Read it from the right. Each attempt has a **timeout** derived from the remaining deadline. The **bulkhead** caps how many attempts are in flight at once. The **breaker** records each attempt's outcome, and when open it rejects attempts before they reach the bulkhead. The **retry** sits outside the breaker so that an open breaker stops retries too (a retry policy should treat "breaker open" as not worth retrying). The **fallback** sits outermost and catches whatever is left. Resilience4j's Spring Boot integration applies its annotations in a similar nesting by default (Retry outermost, then CircuitBreaker, RateLimiter, TimeLimiter and Bulkhead innermost), and lets you change the order.

### A worked sizing example

A product service handles 2,000 requests per second at peak. Each request calls the recommendations service, whose healthy p99 is 60 ms and p99.9 is 120 ms. The page must render within 800 ms.

1. **Timeout.** Just above the p99.9: 150 ms. It fits well inside the 800 ms budget, which leaves room for one retry.
2. **Bulkhead.** Healthy concurrency at p99 is 2,000 x 0.06 = 120 calls. Allow 160 for spikes. If recommendations hangs, the worst case is 160 threads held for 150 ms each.
3. **Retries.** One retry with jitter (recommendations is a read, so it is safe), limited by a budget of 10% of calls, so at most 200 extra calls per second in an outage.
4. **Breaker.** Time-based window of 10 s (about 20,000 calls at peak), minimum 100 calls, trips at 50% failures or 80% of calls slower than 120 ms; open for 10 s; 10 trial calls.
5. **Fallback.** A list of popular items refreshed every hour into local memory, so it does not depend on recommendations or its database.
6. **Worst-case cost of a total recommendations outage.** Before the breaker trips (within the first 10 s window), each request costs up to 150 ms plus one retry; afterwards, each costs microseconds and serves the fallback. The product page never waits more than about 300 ms on recommendations.

## In real systems

**Service meshes and proxies** such as Envoy (used by Istio) provide timeouts, retries with budgets, outlier detection and connection-pool limits configured per route, outside the application. This puts consistent policy everywhere at once, at the cost of the proxy not knowing which operations are idempotent unless you tell it per route.

**Client libraries** carry most of this in application code: Resilience4j in Java, Polly in .NET, the retry and deadline features built into gRPC, and the retry modes in the AWS SDKs. Cloud SDKs ship with backoff and jitter on by default, which is one reason the same patterns appear in every cloud provider's guidance.

**Large web services** combine them with degradation plans: streaming services fall back to a generic row of popular titles when personalisation is slow; shops hide reviews and recommendations before they touch checkout; payment systems queue charges when a processor is down and complete them later. These choices are made in design reviews ahead of time, documented in runbooks, and practised in game days and chaos experiments rather than improvised in an incident.

## Trade-offs and alternatives

| Pattern | Latency | Correctness risk | Cost | Complexity | Failure behaviour | Choose it when |
|---|---|---|---|---|---|---|
| Short timeouts | Bounded worst case | Cut-off calls whose outcome is unknown | Some false failures | Low | Slow becomes fast failure | Always; tune from measured p99/p99.9 |
| Deadline propagation | Stops wasted work | None extra | Header plumbing | Medium | Downstream stops when caller gives up | Call chains deeper than two hops |
| Retries with jitter | Adds latency on failure | Duplicates without idempotency | Extra load | Low–medium | Recovers transient errors; amplifies if unbudgeted | Idempotent operations with transient errors |
| Circuit breaker | Instant failure when open | Rejects some calls that would succeed | Small | Medium | Removes load from a broken dependency | Dependencies that fail for seconds to minutes |
| Bulkheads | Rejections under stress | None | Idle capacity | Medium | Damage limited to one partition | Several dependencies or tenants share a process |
| Fallbacks | Fast degraded answer | Stale or approximate data | Fallback data and tests | Medium–high | Feature loss instead of outage | Non-essential features, or essentials with a safe cruder version |

Alternatives worth knowing: making a call **asynchronous** (put work on a queue, see [[d5-queues]]) removes the waiting chain entirely, at the cost of the user not getting an immediate result; **caching** a dependency's answers reduces how often you need it; and **removing the dependency** from the critical path is the strongest containment of all.

## Common mistakes

- **Library defaults left in place.** Infinite or minute-long timeouts on HTTP clients, database drivers and caches. Fix: set connect, read, total and pool timeouts explicitly for every dependency, from measured latency.
- **Retries at every layer.** 3 x 3 x 3 = 27 attempts per user action in an outage. Fix: retry at one layer, fail fast elsewhere, add a retry budget.
- **Retrying non-idempotent writes.** Duplicate orders and charges. Fix: idempotency keys, or no automatic retry.
- **Backoff without jitter.** Synchronised waves that keep a recovering service down. Fix: full or decorrelated jitter.
- **Breakers that count only errors.** Hanging dependencies never trip them. Fix: a slow-call threshold.
- **Counting client errors as failures.** 404s trip the breaker on normal traffic. Fix: decide which outcomes are dependency failures.
- **Oversized bulkheads.** A 500-thread pool for a dependency that needs 10 protects nothing. Fix: size from healthy concurrency plus headroom.
- **Fallbacks that share the failure or cost more.** Reading fallback data from the failed database, or running an expensive query as a fallback. Fix: independent, cheaper fallback data, tested regularly.
- **Health checks that call dependencies.** One slow dependency makes every instance "unhealthy" and the load balancer removes them all. Fix: liveness checks only the process; readiness checks only what is local to the instance.
- **No headroom.** Running N servers at a utilisation where losing one overloads the rest. Fix: plan for N-1 (or the loss of a whole zone).

## Interview perspective

Interviewers rarely ask "what is a circuit breaker?" by itself. They draw your design and ask "what happens if this service gets slow?" or "the payment provider is timing out; what does your system do?". The strong answer names the patterns with numbers and explains the order in which they act.

> [!INTERVIEW] What a strong answer sounds like
> "Every call out of the order service has a timeout set just above the dependency's p99.9 and capped by the remaining request deadline, which we propagate in gRPC. Reads retry once with full jitter under a 10% retry budget; payment calls carry an idempotency key and retry only within the deadline. Each dependency has its own bulkhead sized from healthy concurrency, and a breaker that trips on 50% errors or 80% slow calls. If recommendations is down we serve a cached popular list; if fraud scoring is down we accept low-value orders on rules and queue the rest. We run with enough headroom to lose a zone, and servers shed load rather than fall over."

Questions to be ready for, and what a strong answer covers:

- **"How do you pick a timeout?"** Measured p99/p99.9, the caller's budget, propagation of the remaining deadline, and the outcome-unknown problem.
- **"When is it safe to retry?"** Transient errors only, idempotent operations or idempotency keys, backoff with jitter, one layer, a budget, respect for `Retry-After`.
- **"Explain the circuit breaker states."** Closed, open, half-open; window, minimum calls, threshold, slow calls, wait duration, trial calls; per-instance state versus mesh outlier detection.
- **"How would one slow dependency take down your service?"** Little's law on threads, then bulkheads and breakers.
- **"Walk me through a cascading failure."** Resource exhaustion, load redistribution, retries, cache loss, health-check spirals, metastable recovery, and where each defence cuts the loop.
- **"What does the user see when X is down?"** A specific fallback per dependency, fail open versus closed with reasons.

Follow-ups interviewers push on: "Your service has 1,000 instances, each with its own breaker; how quickly does the fleet stop calling a dead dependency?", "What happens when the breaker is half-open and 1,000 instances all send trial calls at once?" (jitter the open wait, keep trial counts low), "Why not just retry forever on a queue?" (poison messages need a dead-letter queue; see [[d5-ack-visibility-dlq]]).

Mistakes that cost candidates: saying "add retries" with no backoff, jitter, budget or idempotency; describing a breaker with no fallback; ignoring the slow (not dead) case; and treating a timeout as a failure when it is really an unknown outcome.

## Practice

### Easy: classify the retries

For each failure, say whether a client should retry automatically, and why: (a) GET /products/42 returns 503 with `Retry-After: 2`; (b) POST /orders returns 400 "missing address"; (c) POST /payments times out after 2 s, with no idempotency key; (d) a gRPC call returns `UNAVAILABLE`; (e) PUT /users/7/email times out.

> [!HINT] Hint
> Ask two questions each time: is this error likely to go away, and is repeating the request harmless?

> [!HINT] Solution
> (a) Yes, after about 2 seconds (with a little jitter), because 503 is transient and the server told you when to come back. (b) No: the request is invalid and will fail identically. (c) Not automatically: the charge may have succeeded, and without an idempotency key a retry could charge twice. Return "outcome unknown" to the user flow, or query the payment's status, and fix the API to accept idempotency keys. (d) Yes, with backoff and jitter; `UNAVAILABLE` is defined as transient. (e) Yes: PUT is idempotent, so setting the same email twice is harmless, though the retry should still respect the remaining deadline.

### Medium: size the defences

An API gateway calls a search service. Peak traffic is 3,000 requests per second. Search has a healthy p50 of 15 ms, p99 of 70 ms and p99.9 of 140 ms. The gateway's end-to-end budget for a search request is 500 ms. Choose a timeout, a bulkhead size, a retry policy and breaker settings, and work out how many gateway threads search can hold in the worst case.

> [!HINT] Hint
> Use Little's law for the bulkhead and for the worst case: concurrent calls = rate x time held.

> [!HINT] Solution
> **Timeout**: about 175 ms, just above p99.9, so about 1 call in 1,000 is cut off on a normal day. **Retries**: search is a read, so one retry with full jitter fits the budget (two attempts of at most 175 ms plus a jittered wait of up to about 100 ms is under 500 ms); add a retry budget of 10%. **Bulkhead**: healthy concurrency at p99 is 3,000 x 0.07 = 210; allow about 280. **Breaker**: time-based 10 s window (about 30,000 calls), minimum 200 calls, trip at 50% failures or 80% of calls slower than 140 ms, open for 10 s, 10 trial calls. **Worst case**: if search hangs, without the bulkhead the gateway would need 3,000 x 0.175 = 525 threads for first attempts alone; the bulkhead caps it at 280, and after the breaker trips (within about 10 s) search holds almost none. The fallback is an error page that says search is unavailable, or results from a stale cache of popular queries.

### Hard: diagnose and fix a cascade

A ticketing site runs 6 web servers at 75% utilisation behind a load balancer. Each request reads the event from a Redis cache (99% hit rate) and falls back to PostgreSQL on a miss; PostgreSQL can handle 3,000 queries per second and normally sees about 600. The web servers' health check queries PostgreSQL. On sale day the Redis node restarts and comes back empty. Traffic is 50,000 requests per second. Describe, step by step, how the outage unfolds, then redesign the system so that a Redis restart costs a few slow seconds instead of an outage.

> [!HINT] Hint
> Work out the database load with a 0% hit rate, then follow what the health check does. Look for every feedback loop.

> [!HINT] Solution
> **Unfolding.** With an empty cache, every request misses: up to 50,000 queries per second against a database that can do 3,000. Database latency explodes, so web-server threads wait on queries and pools fill (resource exhaustion). The health check also queries PostgreSQL, so every web server fails it at roughly the same time; the load balancer removes them, and the site is fully down even though the web servers are fine (health-check spiral). Users refresh and clients retry, so load stays high after Redis is back (metastable state). The cache never warms because the queries that would fill it time out.
>
> **Redesign.** (1) Make the health check local: liveness checks the process; readiness checks only local state, never the shared database. (2) Protect the database with a bulkhead: a small, fixed connection pool per web server (6 servers x 40 connections caps load near what PostgreSQL can serve), with a short pool-acquisition timeout. (3) Add **request coalescing** (single-flight): concurrent misses for the same event share one database query; with a few thousand popular events, misses collapse to a few thousand queries spread over the first seconds. (4) Keep a small in-process cache of hot events with a short TTL as a second layer, so a Redis loss does not reach the database at all for the hottest keys. (5) Use a replicated Redis (primary plus replica with automatic failover) so that a node restart does not empty the cache. (6) Add a breaker on database reads with a fallback of "event details temporarily unavailable, try again shortly" for non-hot events, and shed load at the web tier when queues grow. (7) Retry only once, with jitter, under a budget. (8) Check headroom: 6 servers at 75% carry 4.5 servers' worth of load. Losing one leaves 5 at 90%, which fits; losing two (for example a zone holding two of them) leaves 4 at about 113%, which does not. If the servers sit in three zones of two, keep utilisation at or below about 65% or add servers. Afterwards, rehearse "flush the cache at peak" in a game day.

## Quick revision {#quick-revision}

- Slow is worse than down: by Little's law, threads held = arrival rate x time each call waits; a long timeout on a slow dependency exhausts any pool.
- Set connect, read, total and pool-acquisition timeouts explicitly, just above the dependency's p99/p99.9, and inside the caller's budget.
- Propagate an absolute deadline (or remaining budget) down the call chain; each hop uses `min(own timeout, remaining - margin)` and refuses work it cannot finish. gRPC does this with `grpc-timeout`.
- A timeout means "outcome unknown", not "failed".
- Retry only transient errors and only idempotent operations (or with idempotency keys). Use exponential backoff with a cap, full or decorrelated jitter, a few attempts, one layer, and a retry budget. Respect `Retry-After`.
- Hedged requests cut tail latency for idempotent reads at a small extra cost.
- Circuit breaker: closed (counting), open (fail fast), half-open (trial calls). Configure window, minimum calls, failure-rate and slow-call thresholds, open duration, trial count. Count only real dependency failures.
- Bulkheads cap each dependency's or tenant's share of threads, connections or capacity; size them from healthy concurrency plus headroom. Failure domains (host, zone, region, deploy, cell) limit blast radius across infrastructure; shuffle sharding shrinks it further.
- Cascades come from positive feedback: waiting, load redistribution, retries, cache loss, health-check spirals, cold restarts. Metastable failures persist after the trigger is gone.
- Run with N-1 headroom and shed load instead of dying.
- Fallbacks: stale data, defaults, hiding features, simpler logic, alternate providers, queueing, fail open or closed by policy. They must be independent, cheaper, tested and monitored. Static stability: keep working on last known good state.
- Order around a call: fallback, retry, breaker, bulkhead, timeout, dependency.

## Key takeaways {#key-takeaways}

- Most outages that spread do so through waiting, so the first job of failure containment is to turn slowness into fast, bounded failure with deliberate timeouts and propagated deadlines.
- Retries are load: make them rare, spread out, budgeted, confined to one layer and only for operations that are safe to repeat.
- Circuit breakers stop calling a broken dependency and give it room to recover; they need slow-call detection and a fallback to be useful.
- Bulkheads and failure domains decide in advance how far one failure can reach, trading some utilisation for a guaranteed limit on damage.
- Analyse every critical arrow for what happens when it is slow, when it disappears, and what retries it triggers; break each feedback loop on purpose.
- Graceful degradation is designed and tested before the incident: the product loses features in a planned order instead of failing all at once.
