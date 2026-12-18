---
summary: Every system has a maximum rate of useful work, and demand will sometimes exceed it. Overload control is the set of mechanisms that keep a system doing useful work at that point instead of collapsing - distributed rate limits, load shedding, backpressure, bounded queues with admission control, and priority and fairness between tenants. This lesson teaches each mechanism, where it sits, how to size it, and how they fit together, with runnable simulations of collapse and recovery.
difficulty: advanced
minutes: 115
objectives:
  - Explain why an overloaded system can lose almost all of its useful throughput, and why the failure can persist after the load drops (metastable failure)
  - Design distributed rate limiting across many gateway nodes, choosing between local, central and synchronised-budget counters, and estimate its accuracy and cost
  - Apply load shedding, backpressure and bounded queues correctly, sizing queues from the latency budget with Little's law and choosing what to drop
  - Protect critical traffic and well-behaved tenants with priorities, fair queuing, per-tenant quotas and shuffle sharding
  - Combine the mechanisms into a layered overload plan and walk through what happens in a traffic spike or a dependency slowdown
---

## Introduction

A server that can complete 1,000 requests per second does not fail gracefully at 1,001. Below its capacity, it answers everything. Slightly above, requests start to wait in queues. Further above, they wait so long that clients give up and retry, the retries add more load, the queues grow further, and soon the server is spending all its effort on requests whose clients have already left. Its CPU is at 100% and its useful output is nearly zero. If nothing intervenes, this can continue even after the original spike has passed.

**Overload** is the condition where demand exceeds the capacity of some resource: CPU, threads, connections, memory, a database's query rate, a downstream service's limit. It is not a rare accident. Traffic spikes (a product launch, a sale, a news event), retry storms after a brief failure, a slow dependency that makes every request hold resources longer, a single tenant's runaway batch job, and plain growth all push systems past their limits. The only question is what the system does then.

**Overload control** is the set of mechanisms that answer that question deliberately. Their shared principle: when you cannot do all the work, **choose which work not to do, decide it early and cheaply, and say so clearly**, so the work you do accept completes in time to be useful. The mechanisms differ in where they act and what they choose:

- **Rate limiting** caps how much each client or tenant may send, usually at the edge.
- **Load shedding** rejects work when the server itself is overloaded, regardless of who sent it.
- **Backpressure** makes a slow consumer slow down its producer instead of buffering without limit.
- **Bounded queues and admission control** cap how much work may wait and how much may run at once.
- **Priority and fairness** decide whose work is kept when not all of it can be.

This lesson teaches each one, then shows how they fit into one layered plan.

## Before you start

- [[d4-queueing-saturation]] — Little's law and why latency rises sharply as utilisation approaches 100%. This lesson uses both constantly.
- [[d4-throughput-concurrency]] — concurrency = throughput × latency.
- [[d6-rate-limiting]] — the token bucket, sliding window and fixed window algorithms and the `429` response. This lesson takes those algorithms as known and focuses on running them across many nodes.
- [[d5-queues]] — message queues and load levelling, which are one form of buffering.
- Helpful: [[c3-bounded-backpressure]] and [[c3-threadpoolexecutor]] for the Java mechanics, and [[d7-failure-containment]] for the timeouts, retries and circuit breakers that work alongside everything here.

## The intuition: a restaurant on its busiest night

A restaurant kitchen can cook 100 meals an hour. On a normal night 80 guests arrive per hour, and everyone eats. On the night of a big concert, 200 arrive.

A restaurant with **no overload control** seats everyone and takes every order. The kitchen falls behind; orders queue for an hour; guests who waited 40 minutes leave without paying, but their meals are still cooked, for nobody. Frustrated guests at the bar order again. The cooks are working flat out, and almost every meal served is to an empty table. After the concert crowd leaves, the kitchen still has a two-hour backlog of orders for people who are long gone, so even the normal 80 guests an hour are now served late and leave. That is **collapse**, and its persistence after the spike is **metastable failure**.

A restaurant **with overload control** does several things. The host stops seating people when the waiting list reaches what the kitchen can serve within 30 minutes and tells the rest honestly, "we are full, try again at 10" (**admission control** with a bounded queue and a `Retry-After`). A large party that booked "unlimited" is still limited to a fair share of the kitchen (**rate limiting** and **fairness**). Reserved tables and staff meals come first (**priority**). When the kitchen gets swamped, the dessert menu is suspended (**load shedding** and **graceful degradation**). The bar stops sending orders to the kitchen while the pass is full (**backpressure**). The kitchen still cooks 100 meals an hour, but now all 100 are eaten.

The analogy holds well, with one difference: software clients retry automatically and instantly, often several times, so a server that turns people away slowly or vaguely can receive several times its original load. Saying "no" quickly and clearly is part of the design.

## Why overload collapses throughput

Two quantities matter. **Throughput** is how many requests the server completes per second. **Goodput** is how many of those completions are still useful when they finish: the client is still waiting, and the result arrives within its deadline. Under normal load they are the same. Under overload they separate, and goodput is the one users experience.

Three effects drive collapse:

1. **Queueing delay grows without bound.** When arrivals exceed the service rate, the queue grows by the difference every second. A server doing 100 requests per second with 150 arriving per second adds 50 to its queue each second; after 20 seconds, a new request waits 1,000 / 100 = 10 seconds before it even starts.
2. **Timeouts turn finished work into wasted work.** Clients time out (say after 1 second). The server does not know, so it still processes requests whose clients have left. Once the queue delay exceeds the client timeout, nearly every completion is wasted.
3. **Retries amplify load.** Clients that time out retry. With two retries, every original request can become three, so the offered load can triple exactly when the system is weakest. Retries are covered in depth in [[d7-retry-strategies]].

A fourth effect often makes it worse: **resource contention** inside the server. More concurrent work means more lock contention, more garbage collection, more context switching, more cache misses, so the server's actual capacity falls as load rises past a point.

### Hands-on: collapse and recovery with and without a bound

The simulation runs a service that completes 100 requests per second. Clients wait at most 1 second and retry up to twice. Load is 80 per second, then a 10-second spike to 150, then 80 again. It compares an unbounded queue with a queue capped at 50, where requests arriving to a full queue are rejected immediately.

```js title="goodput-collapse.js"
// A service completes 100 requests/s. Clients give up after 1 s and retry once more
// (up to 2 retries). Offered load: 80/s, then a 10-second spike to 150/s, then 80/s again.
// Virtual time in 10 ms ticks. "Goodput" = replies that arrive before the client gave up.
const CAPACITY = 100, TIMEOUT = 1000, TICK = 10, END = 120_000;
const offered = (t) => (t >= 30_000 && t < 40_000 ? 150 : 80);

function run({ maxQueue }) {
  const queue = [];            // { born, attempt }
  const retries = [];          // { at, attempt }: clients that will try again
  let credit = 0, good = { before: 0, spike: 0, after: 0 }, rejected = 0, wasted = 0;
  let arrivalsDue = 0;
  for (let t = 0; t < END; t += TICK) {
    const phase = t < 30_000 ? 'before' : t < 40_000 ? 'spike' : t < 60_000 ? 'after' : null;
    arrivalsDue += (offered(t) * TICK) / 1000;
    const arrivals = [];
    while (arrivalsDue >= 1) { arrivals.push({ born: t, attempt: 0 }); arrivalsDue--; }
    while (retries.length && retries[0].at <= t) {
      const r = retries.shift(); arrivals.push({ born: t, attempt: r.attempt });
    }
    for (const req of arrivals) {
      if (queue.length >= maxQueue) {
        rejected++; // a fast "no": the client learns at once and does not retry here
      } else queue.push(req);
    }
    credit += (CAPACITY * TICK) / 1000;
    while (credit >= 1 && queue.length) {
      credit--;
      const req = queue.shift();
      if (t - req.born <= TIMEOUT) { if (phase) good[phase]++; }
      else wasted++; // work done for a client who already left
    }
    credit = Math.min(credit, 1);
    // clients still waiting past the timeout give up now and schedule a retry
    for (const req of queue) {
      if (!req.gaveUp && t - req.born > TIMEOUT) {
        req.gaveUp = true;
        if (req.attempt < 2) retries.push({ at: t + TICK, attempt: req.attempt + 1 });
      }
    }
  }
  const perSec = (n, s) => (n / s).toFixed(0).padStart(3);
  return `goodput/s before ${perSec(good.before, 30)}, spike ${perSec(good.spike, 10)}, ` +
    `20 s after ${perSec(good.after, 20)} | wasted ${wasted}, rejected ${rejected}, ` +
    `queue at end ${queue.length}`;
}

console.log('unbounded queue', run({ maxQueue: Infinity }));
console.log('queue max 50   ', run({ maxQueue: 50 }));
```

```output
unbounded queue goodput/s before  80, spike  31, 20 s after   0 | wasted 8696, rejected 0, queue at end 13837
queue max 50    goodput/s before  80, spike 100, 20 s after  82 | wasted 0, rejected 450, queue at end 0
```

With an **unbounded queue**, goodput falls from 80 to 31 per second during the spike, then to **zero** for the 20 seconds after it, even though load is back to normal. Every timed-out request retried, so the offered load stayed far above 100 per second; the queue reached almost 14,000 requests; the server completed 8,696 requests for clients that had already given up. This is a **metastable failure**: a state that the trigger (the spike) pushed the system into, sustained by the system's own behaviour (retries feeding the queue), and persisting after the trigger is gone. The term comes from a 2021 paper by Bronson and colleagues that studied such outages at large companies.

With a **queue capped at 50**, no request waits more than half a second, so none times out and nothing is wasted. During the spike the server delivers its full 100 per second of goodput and rejects 450 requests quickly; after the spike it returns to normal at once. Same hardware, same traffic; the only difference is a bound and a fast "no".

> [!IMPORTANT] The central rule
> A queue that can grow without limit converts overload into latency, then into timeouts, then into wasted work. Every queue in a request path needs a bound derived from the latency budget, and work that cannot fit must be rejected early and cheaply.

## Distributed rate limiting {#d7-rate-limiting}

**Distributed rate limiting** enforces a request limit that applies across many machines: "tenant T may make 1,000 requests per second in total", even though those requests arrive at twenty gateway nodes and sixty service instances. The algorithms for counting (token bucket, sliding window and so on) are covered in [[d6-rate-limiting]]. The hard part at system scale is that the count is **shared state**: every node needs to know, quickly and cheaply, how much of the tenant's budget the other nodes have already used.

### Why rate limits exist at system scale

Rate limits protect three things, and it helps to know which one a given limit serves:

1. **Shared capacity.** No single client should be able to consume enough of a shared resource (database, search cluster, third-party API quota) to hurt everyone else.
2. **Fairness and contracts.** Tenants on a plan get what they pay for and no more.
3. **Abuse resistance.** Credential stuffing, scraping and accidental retry loops are cut off before they reach application code.

A rate limit is a promise about **a client's maximum demand**. It is not a promise about the server's capacity: the sum of all clients' limits is usually far above what the system can serve at once (overbooking, like airlines), which is why rate limiting alone does not prevent overload, and load shedding is still needed.

### Where limits live: layers

```mermaid title="Rate limits at several layers"
flowchart LR
  C["clients"] --> E["edge / CDN<br/>per IP, bot rules"]
  E --> G["API gateway<br/>per API key and tenant"]
  G --> S["service<br/>per user, per endpoint cost"]
  S --> D["dependency guard<br/>max DB queries per instance"]
  D --> DB[("database")]
```

What to notice: limits get more specific and more expensive to evaluate as you move right. The edge can drop a flood from one IP address without understanding the request; the service can charge an expensive search five tokens and a simple read one.

| Layer | Key | Protects against | Typical mechanism |
|---|---|---|---|
| Edge / CDN / WAF | IP, network, bot score | Floods, scrapers, unauthenticated abuse | Provider rules, per-PoP counters |
| API gateway | API key, tenant, route | Tenants exceeding their plan; runaway clients | Token bucket with a shared store or synchronised budgets |
| Service | User, operation, cost | Expensive operations, per-user abuse | Weighted tokens, per-endpoint limits |
| Dependency guard | Instance → dependency | Exhausting a database or third-party quota | Concurrency limits, client-side quotas |

### Four ways to share the count

Suppose a tenant may send 1,000 requests per second and its traffic arrives at 10 gateway nodes. The load balancer does not spread it evenly: long-lived connections stick to particular nodes, so one node sees 30% of the tenant's traffic and others see 3%.

1. **Local limit, full budget on each node.** Each node allows 1,000 per second. No coordination, but the tenant can actually get up to 10,000 per second.
2. **Local limit, budget divided by node count.** Each node allows 100 per second. No coordination and never over the limit, but a tenant whose traffic lands unevenly gets throttled well below its paid limit.
3. **Central counter.** Every request increments a counter in a shared store such as Redis, and is rejected if the counter is over the limit. Exact, but each request pays a network round trip to the store, and the store becomes a hot dependency for every request.
4. **Local budgets with periodic synchronisation.** Each node counts locally and, every 100 ms or so, reports its usage to the store and receives a share of the remaining budget, proportional to its recent demand. Near-exact, with one store call per node per period instead of per request.

### Hands-on: four strategies, one tenant

The simulation sends 1,500 requests per second from a tenant limited to 1,000, through 10 gateway nodes with uneven traffic, and counts what each strategy admits and how many calls it makes to a shared store.

```js title="distributed-limit.js"
// One tenant may make 1,000 requests/s in total. It sends 1,500/s through 10 gateway nodes,
// and the load balancer spreads it unevenly (sticky connections). 10 simulated seconds,
// 1 ms steps. Compare four ways of enforcing the shared limit.
const LIMIT = 1000, NODES = 10, RPS = 1500, SECONDS = 10;
const weights = [0.3, 0.2, 0.1, 0.1, 0.1, 0.05, 0.05, 0.04, 0.03, 0.03];

function run(strategy) {
  let admitted = 0, storeCalls = 0;
  const due = new Array(NODES).fill(0);
  // per-node budget for the current second (local strategies)
  let budget = new Array(NODES).fill(0);
  let globalCount = 0; // central counter for the current second
  const demand = new Array(NODES).fill(0); // requests seen in the current sync period
  const SYNC_MS = 100;
  for (let ms = 0; ms < SECONDS * 1000; ms++) {
    if (ms % 1000 === 0) {
      globalCount = 0;
      if (strategy === 'local, full limit each') budget.fill(LIMIT);
      if (strategy === 'local, limit / nodes') budget.fill(LIMIT / NODES);
    }
    if (strategy === 'local + periodic sync' && ms % SYNC_MS === 0) {
      // every 100 ms each node reports its recent demand (one store call per node)
      // and receives a share of this period's allowance proportional to that demand
      storeCalls += NODES;
      const total = demand.reduce((a, b) => a + b, 0) || NODES;
      const allowance = (LIMIT * SYNC_MS) / 1000;
      budget = demand.map((d) => (ms === 0 ? allowance / NODES : (allowance * d) / total));
      demand.fill(0);
    }
    for (let n = 0; n < NODES; n++) {
      due[n] += (RPS * weights[n]) / 1000;
      while (due[n] >= 1) {
        due[n]--;
        demand[n]++;
        if (strategy === 'central counter') {
          storeCalls++; // one round trip to the shared store per request
          if (globalCount < LIMIT) { globalCount++; admitted++; }
        } else if (budget[n] >= 1) { budget[n]--; admitted++; }
      }
    }
  }
  return `admitted ${String(Math.round(admitted / SECONDS)).padStart(6)}/s  store calls ${String(Math.round(storeCalls / SECONDS)).padStart(5)}/s`;
}

for (const s of ['local, full limit each', 'local, limit / nodes', 'central counter',
  'local + periodic sync']) console.log(s.padEnd(23), run(s));
```

```output
local, full limit each  admitted   1500/s  store calls     0/s
local, limit / nodes    admitted    800/s  store calls     0/s
central counter         admitted   1000/s  store calls  1500/s
local + periodic sync   admitted    978/s  store calls   100/s
```

The full-budget local limit admitted every request: 50% over the limit here, and up to 10 times over if the tenant spread its traffic perfectly. The divided local limit admitted only 800, because the busiest node (30% of traffic, 450 per second) was capped at 100 while quiet nodes left budget unused. The central counter is exact but made 1,500 store calls per second for one tenant; with 1,000 tenants that is 1.5 million round trips per second, each adding latency to a request. Synchronised local budgets came within about 2% of the limit with 100 store calls per second, fifteen times fewer than the central counter. Production gateways use variations of all four: a central store for low-volume, high-value limits (sign-ups, payments), synchronised budgets for high-volume tenant limits, and purely local limits as a cheap first filter.

### Making a central counter correct

If you use a shared store, the check and the increment must be **atomic**, or two nodes can read "999" at the same moment and both admit. In Redis, run the whole token-bucket update as one Lua script, which Redis executes without interleaving other commands:

```lua
-- KEYS[1] = bucket key; ARGV = capacity, refill per second, now (ms), cost
local cap, rate, now, cost = tonumber(ARGV[1]), tonumber(ARGV[2]), tonumber(ARGV[3]), tonumber(ARGV[4])
local b = redis.call('HMGET', KEYS[1], 'tokens', 'ts')
local tokens = tonumber(b[1]) or cap
local ts = tonumber(b[2]) or now
tokens = math.min(cap, tokens + (now - ts) / 1000 * rate)  -- refill since last call
local allowed = tokens >= cost
if allowed then tokens = tokens - cost end
redis.call('HSET', KEYS[1], 'tokens', tokens, 'ts', now)
redis.call('PEXPIRE', KEYS[1], math.ceil(cap / rate * 1000) * 2)  -- idle buckets vanish
return allowed and 1 or 0
```

This script was not run here; it is shown to illustrate the shape. Two details matter in production. First, pass `now` from the caller only if callers' clocks are well synchronised; otherwise read the store's clock with `redis.call('TIME')`. Second, in a Redis Cluster, all keys used by one script must live in the same hash slot, which is natural here because each bucket is one key.

### Sizing the limiter

Worked estimate. A platform has 5,000 active tenants and a peak of 200,000 requests per second through 40 gateway nodes.

- **Central counter for every request:** 200,000 Redis operations per second. Each Lua call is cheap (well under 0.1 ms of server time), so a single Redis node could approach its limit; shard tenants across 4-8 nodes by tenant ID. Each request gains about 0.3-1 ms of round-trip latency.
- **Synchronised budgets every 100 ms:** each node reports only tenants it saw in the period. If each node sees about 1,000 distinct tenants per period, that is 40 nodes × 10 periods × 1,000 = 400,000 updates per second if sent one by one, but batched as one pipeline per node per period it is 400 round trips per second carrying 400,000 small updates. Latency added to requests: none (counting is local).
- **Memory:** one bucket per tenant per limit, about 100 bytes each: 5,000 tenants × 5 limits × 100 B = 2.5 MB. Trivial; the cost is in operations, not memory.

### When the limiter's store fails

If the shared store is unreachable, each gateway must decide: **fail open** (allow requests, fall back to local limits) or **fail closed** (reject). For most API traffic, fail open with a conservative local limit (the divided budget) is right: an outage of the limiter should not become an outage of the API. For limits that exist to stop abuse or protect money (login attempts, payment creation), fail closed or fall back to a strict local limit. Write the policy down per limit and test it.

### Telling clients

A rejected client should get `429 Too Many Requests` (defined in RFC 6585) with a `Retry-After` header saying when to try again, and ideally headers showing its limit and remaining budget. A clear, fast rejection lets well-behaved clients back off; a slow or ambiguous one invites retries. Client-side behaviour (exponential backoff with jitter, retry budgets) is covered in [[d7-retry-strategies]].

```quiz
Q: A gateway tier of 20 nodes enforces a per-tenant limit of 500 requests per second by giving each node a local limit of 25. A large customer complains they are throttled at around 200 requests per second, well below their limit. Their client uses a few long-lived HTTP/2 connections. What is happening, and what fixes it?
- [ ] The token bucket capacity is too small; increase burst size on every node
- [x] Their traffic lands on only a few nodes, each capped at 25; use synchronised budgets (or a shared counter) so unused budget on other nodes can move to where the traffic is
- [ ] The customer is exceeding the limit and the measurement is wrong
- [ ] Switch the local limiters from token bucket to sliding window
> Long-lived connections pin a client to a handful of nodes. With the budget divided statically, those nodes reject at 25 per second each while the other nodes' budgets go unused; eight connections give about 200 per second. A shared count, or local budgets rebalanced every 100 ms or so in proportion to demand, gives the tenant its full 500 wherever its traffic lands. Changing the algorithm or burst size on each node does not change the static per-node cap.
```

## Load shedding {#d7-load-shedding}

**Load shedding** is a server deliberately rejecting or dropping some work when it is overloaded, so that the work it keeps completes in time. Where rate limiting asks "has this client used up its allowance?", load shedding asks "can *I* take this request right now and still meet my deadlines?". A rate limiter can admit a request that is well within its client's quota and the server can still shed it, because the server is overloaded for reasons that have nothing to do with that client: a slow database, a failed zone, everyone's peak at once.

### Detecting overload

The shedding decision needs a signal that is cheap to read and that rises *before* the server is beyond saving:

| Signal | What it tells you | Caveat |
|---|---|---|
| **Concurrent requests in flight** | Direct measure of work in the server | Needs a limit chosen by testing or adaptively |
| **Queue length or queue wait time** | Work is arriving faster than it completes | Wait time is better than length: it is in units the client cares about |
| **Latency of recent requests** (p99) | Users are already being hurt | Lags; compare against a baseline |
| **CPU utilisation** | Compute saturation | Misses I/O-bound overload (waiting on a database) |
| **Dependency errors or timeouts** | A downstream bottleneck | May need shedding of only the work that uses that dependency |

Queue wait time is the most widely useful. A well-known technique from network routers, **CoDel** (Controlled Delay), drops packets when the *minimum* queue wait over an interval stays above a small target: a queue that never empties is a standing queue, which only adds delay. Facebook has described applying the same idea to server request queues, together with switching to **LIFO** (last in, first out) order when the queue is backed up, so that the newest requests (whose clients are most likely still waiting) are served first and the oldest are dropped.

### What to shed

The point of shedding is to choose. Options, from most to least preferable:

1. **Shed the cheapest-to-lose work.** Prefetches, analytics events, recommendation widgets, background refreshes, retries (which are duplicates of work already attempted). Requests should carry a **criticality** tag so every server can tell these apart (see [[d7-priority-fairness]]).
2. **Degrade instead of rejecting.** Serve a cached or simplified response: a product page without personalised recommendations, search results without spell-correction, a static fallback page. **Graceful degradation** keeps the user's core task working.
3. **Reject with a clear signal.** `503 Service Unavailable` with `Retry-After`, sent as early as possible: ideally before parsing the body, before authenticating, certainly before touching the database. A shed request should cost microseconds.
4. **Shed by age.** Drop requests that have already waited so long their deadline has passed. If clients send their deadline (gRPC propagates deadlines; HTTP clients can send a header carrying a timeout budget), the server can drop work whose deadline cannot be met instead of doing it for nobody. See [[d7-timeouts-deadlines]].

### Adaptive and client-side shedding

A fixed threshold ("reject above 500 concurrent requests") is simple but wrong whenever the workload changes: a mix of cheap requests can run 2,000 at once, a mix of expensive ones only 200. Two adaptive techniques are widely used:

- **Adaptive concurrency limits** (covered with bounded queues below) find the right in-flight limit from observed latency.
- **Client-side throttling.** Clients track, over the last couple of minutes, how many requests they sent and how many the backend accepted. When the backend is rejecting most requests, sending them anyway still costs the backend the work of rejecting. Google's SRE book describes a client rule that starts dropping requests locally with probability `max(0, (requests − K × accepts) / (requests + 1))`, with `K` around 2: once accepts fall below half of requests, the client rejects the excess itself, without a network round trip.

### Shedding and autoscaling

Autoscaling adds capacity, but it takes minutes (new instances must start, warm up and pass health checks), and it cannot add capacity to a shared database. Shedding works in milliseconds. They are complements: shedding keeps the system alive during the minutes autoscaling needs, and autoscaling removes the need to keep shedding. A system that sheds for hours is under-provisioned, and the shed rate is the alert that says so.

```quiz
Q: During a sale, an API's database becomes the bottleneck. The API servers' CPU is at 30%, but p99 latency has risen from 80 ms to 4 s and the error rate is climbing. A load shedder configured to reject requests when CPU exceeds 80% has not triggered. What should the shedding signal be?
- [ ] Memory usage, because slow requests hold memory
- [x] In-flight requests or queue wait time (or dependency latency), because the overload is in waiting, not computing
- [ ] Network bandwidth, because the database is remote
- [ ] Nothing; autoscaling the API servers will fix it
> The servers are not busy; they are waiting on the database, so CPU stays low while requests pile up. Concurrency in flight and queue wait time rise as soon as requests take longer, regardless of what they are waiting for, so they catch I/O-bound overload. Adding API servers would send even more concurrent queries to the database that is already the bottleneck.
```

## Backpressure {#d7-backpressure}

**Backpressure** is a signal that flows from a slower consumer back to a faster producer, telling it to slow down, so that the work in between never exceeds what the consumer can handle. The term comes from fluid systems: resistance downstream pushes back against the flow. In software it is the alternative to the two bad defaults: **buffering without limit** (memory grows until the process dies, and latency grows with it) and **dropping silently** (data disappears with no one knowing).

A producer-consumer pair has only four possible responses when the consumer falls behind:

| Response | Behaviour | Memory | Latency | Data loss | Use when |
|---|---|---|---|---|---|
| **Buffer** (unbounded) | Keep everything | Grows without limit | Grows without limit | None until the crash | Never as the only answer |
| **Block / slow the producer** | Producer waits for space | Bounded | Bounded by buffer size | None | Producer can wait (pipelines, internal stages) |
| **Drop newest** (reject) | Refuse new items when full | Bounded | Bounded | New items, with an error the producer sees | Requests that can be retried or failed |
| **Drop oldest** (or keep latest) | Evict the oldest item to make room | Bounded | Lowest | Old items | Telemetry, positions, prices: only the latest value matters |

Backpressure means choosing one of the bounded rows deliberately and making the producer aware of it.

### Hands-on: four overflow policies

A producer emits 1,500 messages per second; the consumer handles 1,000. The simulation runs ten seconds with a 2,000-message buffer (unbounded for the first policy).

```js title="overflow-policies.js"
// A producer wants to emit 1,500 messages/s; the consumer handles 1,000/s.
// Ten simulated seconds in 1 ms steps. What happens to memory, latency and data
// under each overflow policy? Buffer limit (when there is one): 2,000 messages.
const PRODUCE = 1500, CONSUME = 1000, MS = 10_000, CAP = 2000;

function run(policy) {
  const buf = []; // timestamps of messages waiting
  let pDue = 0, cDue = 0, produced = 0, consumed = 0, dropped = 0, maxBuf = 0, maxWait = 0;
  for (let t = 0; t < MS; t++) {
    pDue += PRODUCE / 1000;
    while (pDue >= 1) {
      if (policy !== 'unbounded' && buf.length >= CAP) {
        if (policy === 'block producer') break;        // producer waits: pDue keeps nothing
        if (policy === 'drop newest') { pDue--; dropped++; continue; }
        if (policy === 'drop oldest') { buf.shift(); dropped++; }
      }
      pDue--; produced++; buf.push(t);
    }
    if (policy === 'block producer') pDue = Math.min(pDue, 1); // a blocked producer does not bank work
    maxBuf = Math.max(maxBuf, buf.length);
    cDue += CONSUME / 1000;
    while (cDue >= 1 && buf.length) {
      cDue--; consumed++;
      maxWait = Math.max(maxWait, t - buf.shift());
    }
  }
  return `produced ${String(produced).padStart(5)} consumed ${consumed} dropped ` +
    `${String(dropped).padStart(4)} max buffer ${String(maxBuf).padStart(4)} max wait ${maxWait} ms`;
}

for (const p of ['unbounded', 'block producer', 'drop newest', 'drop oldest'])
  console.log(p.padEnd(14), run(p));
```

```output
unbounded      produced 15000 consumed 10000 dropped    0 max buffer 5001 max wait 3333 ms
block producer produced 11999 consumed 10000 dropped    0 max buffer 2000 max wait 1999 ms
drop newest    produced 11999 consumed 10000 dropped 3001 max buffer 2000 max wait 1999 ms
drop oldest    produced 15000 consumed 10000 dropped 3001 max buffer 2000 max wait 1333 ms
```

The consumer completed 10,000 messages in every case; nothing a policy does changes the consumer's rate. What changes is everything else. **Unbounded** buffering accepted all 15,000, but the buffer grew by 500 per second (5,000 after ten seconds, 43 million after a day) and the wait reached 3.3 seconds and kept rising. **Blocking** held the producer to the consumer's pace: nothing lost, buffer bounded, but even a bounded buffer adds latency, here up to 2 seconds, because 2,000 waiting messages at 1,000 per second take 2 seconds to drain. **Drop newest** has the same memory and latency but loses 3,001 messages, which the producer learns about immediately. **Drop oldest** loses the same number but keeps the freshest data, so its worst wait is lower; it suits data where only the latest value matters.

The 2-second wait in the bounded cases is the key sizing insight: **a buffer's size is a latency budget**. A buffer of N items in front of a consumer that handles R per second adds up to N / R seconds of delay. Size buffers from the delay you can tolerate, not from the memory you have.

### Backpressure across a whole pipeline

Backpressure only works if every stage propagates it. If stage C slows and stage B blocks, B's input buffer fills, then A must slow, and so on back to the source. A single unbounded buffer anywhere in the chain absorbs the signal: the stages before it never learn, and that buffer becomes the place memory grows.

Real mechanisms:

- **TCP flow control.** The receiver advertises a window of how much more data it can accept; the sender stops when the window is zero. This is backpressure built into the network.
- **HTTP/2 and gRPC flow control** apply the same window idea per stream and per connection.
- **Reactive Streams** (Project Reactor, RxJava, Akka Streams, Java's `java.util.concurrent.Flow`) are **pull-based**: the subscriber calls `request(n)` to say how many more items it can take, and the publisher may send no more than that. Operators such as `onBackpressureDrop`, `onBackpressureLatest` and bounded `onBackpressureBuffer` make the overflow policy explicit.
- **Kafka consumers** pull at their own pace; the broker's log is the buffer, bounded by retention. Backpressure shows up as **consumer lag**, which must be monitored, since the producer is never slowed by it ([[c11-consumer-lag]]).
- **Thread pools with bounded queues** in Java push back through their rejection policy; `CallerRunsPolicy` makes the submitting thread run the task itself, which slows the producer naturally.

### Backpressure at the system edge

Inside a pipeline you can block a producer. At the edge of a system, the producers are users and other companies' servers, and you cannot block them indefinitely; holding their connections open just moves the unbounded buffer into your connection table. The edge form of backpressure is a fast rejection with a signal: `429` or `503` with `Retry-After`. That is why backpressure, load shedding and rate limiting are close relatives: at the boundary of the system, all three end in the same response.

## Bounded queues & admission control {#d7-bounded-queues}

A **bounded queue** is a queue with a maximum length; work that arrives when it is full is rejected (or the producer is made to wait). **Admission control** is the decision, made when work arrives, whether to accept it at all, based on how much work is already waiting or running. Together they give a server two hard limits: how much work may **run** at once (concurrency) and how much may **wait** (queue length). Anything beyond both is refused at the door.

### Sizing from the latency budget

Use Little's law ([[d4-queueing-saturation]]): the average number of items in a system equals arrival rate × average time in the system. Applied to a queue in front of workers:

- Workers: a service has 50 worker threads, each request takes on average 20 ms of work, so its throughput at full use is 50 / 0.020 = **2,500 requests per second**.
- Budget: clients time out after 1 second, and the service's own p99 target is 300 ms.
- Queue wait you can afford: about 300 ms − 20 ms (service time) ≈ 280 ms.
- Maximum queue length: 2,500 requests per second × 0.28 seconds ≈ **700 requests**. Any longer and the requests at the back cannot meet the target; let them be rejected instead.

Notice that 700 is a small number. Defaults are often far from it: `Executors.newFixedThreadPool` in Java uses an unbounded `LinkedBlockingQueue`, so an overloaded service queues work until it runs out of memory. Many web servers have bounded but large accept queues and connection limits; Tomcat's defaults (used by Spring Boot) are 200 worker threads, an accept queue of 100, and up to 8,192 connections, and each of those numbers is a queue someone should size deliberately ([[c6-thread-per-request]]).

### Hands-on: a bounded executor that refuses work

The Java program below builds a pool with 2 workers and a queue of 3, keeps the workers busy, and submits 8 tasks. The first 2 run, the next 3 wait, and the last 3 are rejected immediately, which is where a web server would send `503` with `Retry-After`.

```java title="Main.java"
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class Main {
    public static void main(String[] args) throws Exception {
        // 2 workers, room for 3 waiting tasks; anything beyond that is refused at once.
        ThreadPoolExecutor pool = new ThreadPoolExecutor(
                2, 2, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(3),
                new ThreadPoolExecutor.AbortPolicy());

        CountDownLatch release = new CountDownLatch(1); // holds the workers busy
        AtomicInteger completed = new AtomicInteger();
        int accepted = 0, rejected = 0;
        for (int i = 1; i <= 8; i++) {
            try {
                pool.execute(() -> {
                    try { release.await(); } catch (InterruptedException e) { return; }
                    completed.incrementAndGet(); // finishing order depends on scheduling
                });
                accepted++;
            } catch (RejectedExecutionException e) {
                rejected++;
                System.out.println("task " + i + " rejected: send 503 + Retry-After");
            }
        }
        System.out.println("accepted=" + accepted + " rejected=" + rejected
                + " queued=" + pool.getQueue().size());
        release.countDown();
        pool.shutdown();
        pool.awaitTermination(5, TimeUnit.SECONDS);
        System.out.println("completed=" + completed.get());
    }
}
```

```output
task 6 rejected: send 503 + Retry-After
task 7 rejected: send 503 + Retry-After
task 8 rejected: send 503 + Retry-After
accepted=5 rejected=3 queued=3
completed=5
```

Walk through it. `ThreadPoolExecutor` with core and maximum size 2 creates a worker for each of the first two tasks; both block on the latch, so they stay busy. Tasks 3, 4 and 5 go into the `ArrayBlockingQueue` of capacity 3. Task 6 finds both workers busy and the queue full, so the `AbortPolicy` throws `RejectedExecutionException` immediately, and so do 7 and 8. The rejection costs almost nothing, which is the point: the caller learns at once. Releasing the latch lets all five accepted tasks finish. The order in which they finish depends on thread scheduling, which is why the program counts completions instead of printing them. Swap in `CallerRunsPolicy` and tasks 6 to 8 would run on the submitting thread instead, slowing the submitter: backpressure rather than rejection.

### Adaptive concurrency limits

A fixed concurrency limit has to be retuned whenever the workload or the dependencies change. An **adaptive concurrency limit** discovers it continuously, using the same idea TCP uses to find a network path's capacity: increase the limit slowly while latency stays near its baseline, and cut it sharply when latency rises, a pattern called **AIMD** (additive increase, multiplicative decrease). Netflix published an open-source library of such limiters (`concurrency-limits`), with AIMD, Vegas-style and gradient algorithms.

The simulation shows AIMD finding a backend's capacity, then the backend losing half its capacity (a slow dependency) and the limit following it down.

```js title="aimd-limit.js"
// Adaptive concurrency limit (AIMD: additive increase, multiplicative decrease).
// The backend's true capacity is unknown to the caller: up to 20 requests in flight
// finish in 50 ms; beyond that, every extra request adds 10 ms for all of them.
// Halfway through, a slow dependency halves the capacity to 10.
// Each round, the caller sends `limit` concurrent requests and looks at the latency.
function latencyMs(inflight, capacity) {
  return 50 + Math.max(0, inflight - capacity) * 10;
}

let limit = 5;
const rows = [];
for (let round = 1; round <= 40; round++) {
  const capacity = round <= 20 ? 20 : 10;
  const lat = latencyMs(limit, capacity);
  const before = limit;
  if (lat > 50 * 1.5) limit = Math.max(1, Math.floor(limit * 0.75)); // back off hard
  else limit += 1;                                                      // probe gently
  if (round % 4 === 0 || round === 21 || round === 22)
    rows.push(`round ${String(round).padStart(2)} cap ${capacity}  limit ${String(before).padStart(2)}` +
      `  latency ${String(lat).padStart(3)} ms  -> ${limit}`);
}
console.log(rows.join('\n'));
```

```output
round  4 cap 20  limit  8  latency  50 ms  -> 9
round  8 cap 20  limit 12  latency  50 ms  -> 13
round 12 cap 20  limit 16  latency  50 ms  -> 17
round 16 cap 20  limit 20  latency  50 ms  -> 21
round 20 cap 20  limit 17  latency  50 ms  -> 18
round 21 cap 10  limit 18  latency 130 ms  -> 13
round 22 cap 10  limit 13  latency  80 ms  -> 9
round 24 cap 10  limit 10  latency  50 ms  -> 11
round 28 cap 10  limit  9  latency  50 ms  -> 10
round 32 cap 10  limit 13  latency  80 ms  -> 9
round 36 cap 10  limit 12  latency  70 ms  -> 13
round 40 cap 10  limit 11  latency  60 ms  -> 12
```

The limit climbs by one per round while latency stays at the 50 ms baseline, overshoots the true capacity of 20 slightly, sees latency rise, and drops back: the characteristic sawtooth around the capacity. When capacity halves at round 21, latency jumps to 130 ms, and within two rounds the limit has fallen from 18 to 9, close to the new capacity of 10. No one had to retune anything. The cost is that the limit always oscillates around the capacity, occasionally letting latency rise a little (60-80 ms here) while it probes.

### Where to put admission control

Admission control is cheapest at the outermost point that knows enough to decide. A practical stack: a connection limit at the load balancer; a concurrency limit and short queue at each service instance (adaptive if possible); a concurrency limit on each outbound dependency (so a slow database cannot occupy every worker; this is the bulkhead idea, see [[d7-bulkheads]]); and bounded consumer prefetch for message queues.

```quiz
Q: A service has 40 worker threads; each request takes about 50 ms; the p99 latency target is 500 ms. Using Little's law, roughly how long should its request queue be?
- [ ] About 40, one per thread
- [x] About 360: throughput 40 / 0.05 = 800 per second, times about 0.45 s of affordable wait
- [ ] About 8,000, to absorb bursts
- [ ] Unbounded, with an alert on queue length
> Throughput at full use is 40 / 0.05 s = 800 requests per second. The affordable wait is the latency target minus the service time, about 0.45 s. Little's law gives 800 × 0.45 ≈ 360 waiting requests; any request further back will finish after the target, so admitting it only wastes work. A queue of 8,000 represents 10 seconds of waiting; an unbounded queue turns overload into collapse.
```

## Priority, fairness & tenant isolation {#d7-priority-fairness}

When a system cannot do all the work it is offered, something decides which work gets done. Without a design, the decision is made by accident: whoever sends the most requests, or happens to arrive first, wins. **Priority** means more important work is served before less important work. **Fairness** means each client or tenant gets a reasonable share of capacity regardless of how much the others send. **Tenant isolation** means one tenant's behaviour (a runaway job, a bug, an attack) cannot degrade service for the others.

### Criticality classes

Give every request a **criticality** class, set at the edge (by route and caller) and propagated with the request to every downstream service, so all layers make the same choice. A common set of tiers:

| Class | Examples | Under overload |
|---|---|---|
| Critical | Login, checkout, payment, health of the control plane | Shed last |
| Interactive | Browsing, search, viewing content | Shed after the lower tiers |
| Best effort | Recommendations, prefetch, previews | Shed early; degrade gracefully |
| Background | Batch jobs, analytics, reindexing, retries | Shed first; resume later |

Google's SRE material describes a similar scheme in which criticality propagates automatically with RPCs, so a backend several hops away knows that a request originated from a background batch and can shed it first.

Two cautions. **Strict priority can starve** lower classes completely: if critical traffic alone exceeds capacity, nothing else ever runs, including background work that the system needs eventually (for example, retries that complete payments). Give lower classes a small guaranteed share. And **priority must be assigned by the server side**, not trusted from clients, or every client will mark everything critical.

### Fair queuing

A single shared FIFO queue is unfair under overload: each tenant gets service in proportion to how much it sends, so the tenant sending the most crowds out everyone else. **Fair queuing** gives each tenant (or each class) its own queue and serves the queues in turn, so each active tenant gets an equal share of capacity (or a weighted share: **weighted fair queuing**). A tenant that sends more than its share only lengthens its own queue.

```mermaid title="Shared FIFO versus fair queuing"
flowchart LR
  subgraph Shared["one shared queue"]
    A1["A A A B A A C A A"] --> W1["workers"]
  end
  subgraph Fair["one queue per tenant, round-robin"]
    QA["A queue"] --> RR{"take one from each in turn"}
    QB["B queue"] --> RR
    QC["C queue"] --> RR
    RR --> W2["workers"]
  end
```

What to notice: in the shared queue, B and C wait behind A's backlog. With per-tenant queues, A's backlog only delays A.

### Hands-on: one noisy tenant

Three tenants share workers that complete 100 requests per second. Tenant A runs a batch job at 300 per second; B and C send 30 and 20. Requests time out after 1 second. The simulation compares a shared FIFO queue (80 slots) with per-tenant queues (25 slots each) served round-robin.

```js title="fair-queuing.js"
// Three tenants share workers that complete 100 requests/s. Tenant A has a runaway
// batch job sending 300/s; B sends 30/s and C 20/s. Requests time out after 1 s.
// 20 simulated seconds in 1 ms steps. Compare one shared FIFO queue with
// fair queuing (one queue per tenant, served round-robin). The shared queue holds 80;
// each per-tenant queue holds 25, so no request can wait much longer than the timeout.
const CAP = 100, TICK = 1, END = 20_000, TIMEOUT = 1000, QMAX = { fifo: 80, fair: 25 };
const rates = { A: 300, B: 30, C: 20 };
let seed = 7;
const rand = () => ((seed = (seed * 16807) % 2147483647) / 2147483647);

function run(mode) {
  seed = 7;
  const queues = mode === 'fifo' ? { all: [] } : { A: [], B: [], C: [] };
  const ok = { A: 0, B: 0, C: 0 }, fail = { A: 0, B: 0, C: 0 };
  let credit = 0, rr = 0;
  for (let t = 0; t < END; t += TICK) {
    for (const ten of Object.keys(rates)) {
      // random arrivals (seeded, so every run prints the same numbers)
      if (rand() < (rates[ten] * TICK) / 1000) {
        const q = mode === 'fifo' ? queues.all : queues[ten];
        if (q.length >= QMAX[mode]) fail[ten]++; else q.push({ ten, born: t });
      }
    }
    credit += (CAP * TICK) / 1000;
    const names = Object.keys(queues);
    while (credit >= 1 && names.some((n) => queues[n].length)) {
      // round-robin across non-empty queues (with one queue this is plain FIFO)
      let q;
      do { q = queues[names[rr++ % names.length]]; } while (!q.length);
      const req = q.shift();
      credit--;
      if (t - req.born <= TIMEOUT) ok[req.ten]++; else fail[req.ten]++;
    }
  }
  return Object.keys(rates)
    .map((k) => `${k} ${((ok[k] / (ok[k] + fail[k])) * 100).toFixed(0).padStart(3)}% ok`)
    .join('   ');
}

console.log('shared FIFO  ', run('fifo'));
console.log('fair queuing ', run('fair'));
```

```output
shared FIFO   A  30% ok   B  21% ok   C  24% ok
fair queuing  A  16% ok   B 100% ok   C 100% ok
```

With the shared queue, the queue is always full of A's requests, and B and C succeed only about a fifth of the time, even though together they send only half of the capacity. Every tenant suffers because of one. With fair queuing, B and C get **100%** success: their small queues are served every round, so they never wait behind A. A receives what is left (100 − 30 − 20 = 50 per second, about 16% of its 300), which is exactly the right outcome: the tenant causing the overload absorbs it. Combine this with a per-tenant rate limit and A's excess would be rejected at the gateway before it consumed even queue space.

### Isolation beyond queues

Fair queuing protects the CPU and worker pool. Other shared resources need their own isolation:

- **Per-tenant quotas** on concurrent requests, connections, storage and expensive operations, enforced where the resource is consumed.
- **Bulkheads**: separate pools of threads, connections or even instances per class or per large tenant, so exhaustion in one does not spill into others ([[d7-bulkheads]]).
- **Shuffle sharding.** Assign each tenant to a small random subset of workers (say 2 of 16) instead of all of them. A tenant that brings down its workers affects only tenants that share *both* of its workers, which with many possible combinations is a very small fraction (16 choose 2 = 120 combinations, so a given other tenant has a 1 in 120 chance of sharing exactly the same pair). AWS has described using this technique widely; Kubernetes' API Priority and Fairness feature uses shuffle sharding to assign request flows to queues.
- **Cells**: entirely separate copies of the stack, each serving a subset of tenants, so a failure is contained to one cell ([[d7-cell-architecture]]).

```quiz
Q: A multi-tenant analytics API serves 2,000 tenants. Twice a month one tenant's misconfigured script floods it, and every tenant sees timeouts for 30 minutes. A per-tenant rate limit of 200 requests per second exists, but the flood comes from a tenant whose expensive queries each take 5 seconds of database time. Which change best protects the other tenants?
- [ ] Lower every tenant's rate limit to 50 requests per second
- [ ] Add more API servers
- [x] Add per-tenant concurrency limits (or cost-weighted limits) on database work and fair queuing between tenants, so one tenant's expensive queries cannot occupy the shared capacity
- [ ] Switch the API to serverless so it scales automatically
> The rate limit counts requests, but this tenant's requests are expensive: 200 per second × 5 s means up to 1,000 concurrent heavy queries. Limiting each tenant's concurrent database work (or charging tokens by cost) caps what one tenant can occupy, and fair queuing keeps other tenants' requests from waiting behind its backlog. Lowering everyone's limit punishes well-behaved tenants and still does not bound cost. More API servers or serverless scaling send even more concurrent queries to the shared database.
```

## How the mechanisms fit together

Each mechanism answers a different question, and a robust system uses all of them at different points:

```mermaid title="Layered overload control on one request path"
flowchart LR
  C["client<br/>backoff, retry budget,<br/>adaptive throttling"] --> E["edge<br/>per-IP limits, WAF"]
  E --> G["gateway<br/>per-tenant rate limit,<br/>criticality tag"]
  G --> S["service instance<br/>adaptive concurrency limit,<br/>bounded queue, fair queuing,<br/>shed by priority and deadline"]
  S --> D["dependency client<br/>per-dependency concurrency cap,<br/>timeout, circuit breaker"]
  D --> DB[("database")]
```

What to notice: each layer protects the layer behind it with a cheaper check than the work it guards. The client reduces offered load before it is sent; the gateway removes clients beyond their contract; the service admits only what it can complete in time; the dependency client stops one slow dependency from consuming all workers.

| Mechanism | Question it answers | Where it acts | Decides on |
|---|---|---|---|
| Rate limiting | Is this client within its allowance? | Edge, gateway | Client identity and history |
| Load shedding | Can I take this right now? | Every server | Current server state |
| Backpressure | Should my producer slow down? | Between pipeline stages | Consumer's free capacity |
| Bounded queues / admission control | Is there room to wait or run? | Every queue and pool | Queue length, concurrency |
| Priority and fairness | Whose work goes first? | Queues, schedulers | Request class and tenant |

### How it works internally: one request under overload

Follow one request through the stack during a spike:

1. The client checks its local throttle (recent accept ratio); the backend has been accepting most requests, so it sends.
2. The gateway identifies the tenant from the API key, takes a token from the tenant's bucket (local budget, synchronised every 100 ms), and tags the request `interactive`. A request from a tenant without tokens gets `429` with `Retry-After` here.
3. The service instance's admission check reads its in-flight count. It is at its adaptive limit, so the request goes to the per-tenant queue for its class. That queue has room, so it waits.
4. While it waits, the instance sheds: background requests in its queues are rejected with `503`; the request's own wait time is checked against its deadline when a worker picks it up.
5. A worker takes it after 120 ms; its remaining deadline allows the work. The worker calls the database through a dependency client that allows at most 20 concurrent queries per instance; one is free, so the query runs.
6. The response returns. The instance records the latency, which feeds the adaptive limit; the client records an accept, which feeds its throttle.

Every step that could refuse the request did so in microseconds, before expensive work. That is the design goal.

## Failure walkthroughs

### A flash crowd ten times normal traffic

1. Traffic jumps from 10,000 to 100,000 requests per second within a minute. Autoscaling starts new instances, which will take several minutes to be ready.
2. Per-IP limits at the edge catch bots riding the crowd. Per-tenant limits at the gateway do not trigger for most real users, because each is within its allowance; the overload is collective.
3. Service instances hit their concurrency limits. Queues fill to their bounds; requests beyond that receive `503` with `Retry-After` in microseconds. Best-effort features (recommendations) are shed first and pages render without them.
4. Clients back off with jitter; their adaptive throttles reduce offered load further.
5. Goodput stays at the fleet's full capacity throughout instead of collapsing. As new instances become ready, the concurrency limits on the fleet rise, the shed rate falls, and recommendations return.
6. If the crowd persists for hours, the shed rate alert drives a capacity decision; shedding was never meant to be permanent.

### A database slows to a third of its speed

1. A bad query plan makes the database three times slower. Each request now holds a worker three times as long.
2. Without overload control: by Little's law, the same arrival rate needs three times the concurrency; worker pools fill, queues grow, timeouts and retries begin, and the system collapses even though no traffic changed.
3. With overload control: adaptive concurrency limits see latency rise and cut the in-flight limit; per-dependency concurrency caps stop the database from receiving more concurrent queries (which would slow it further); queues stay bounded, so excess requests are rejected fast; criticality-based shedding keeps checkout working while best-effort traffic is dropped.
4. Circuit breakers on non-critical calls to the slow database open and serve fallbacks ([[d7-fallbacks]]).
5. When the query plan is fixed, latency falls, limits climb back, and normal service resumes without a recovery storm, because no unbounded backlog was built.

### The rate limiter's store goes down

1. Gateway calls to the shared counter store time out. Each gateway falls back to local limits (the per-node divided budget) and logs the change.
2. Tenants with uneven traffic may be throttled below their limit, and no tenant can exceed its total limit, because each node enforces only its share.
3. Limits that are set to fail closed (login attempts, payment creation) reject with `503`; everything else continues.
4. When the store returns, synchronisation resumes; counters start from fresh windows, so a brief over-admission at the boundary is possible and acceptable.

### A retry storm after a brief outage

1. A five-second network blip fails thousands of requests. Every client retries; many retry immediately and several times.
2. The servers come back to a load several times normal, the classic trigger for metastable failure.
3. Bounded queues reject the excess quickly; the client-side throttles see low accept rates and drop requests locally; retry budgets (for example, retries may be at most 10% of requests) cap amplification; `Retry-After` and jittered backoff spread the rest over time.
4. The system returns to normal goodput within seconds instead of staying stuck in overload.

## In real systems

- **API gateways and proxies** offer both local and global rate limiting: Envoy has a local rate-limit filter and a separate global rate-limit service backed by a store such as Redis; managed API gateways enforce per-key quotas and burst limits.
- **Web servers and runtimes** provide admission control through thread pool sizes, accept queues and connection limits (Tomcat's `maxThreads`, `acceptCount`, `maxConnections`), and through Java's bounded executors and rejection policies.
- **Large service platforms** propagate criticality and deadlines with every request; Google has written about both in its SRE books, and Facebook has described adaptive LIFO and CoDel-style queue management for its services.
- **Netflix** open-sourced adaptive concurrency limiters used in its Java services.
- **Kubernetes' API server** uses API Priority and Fairness: requests are classified into priority levels, and within each level, flows (such as a user or a namespace) are assigned to queues with shuffle sharding and served with fair queuing, so one misbehaving controller cannot starve others.
- **Message-driven systems** apply backpressure through consumer prefetch limits, bounded in-memory buffers, and monitoring of consumer lag to drive autoscaling.

## Trade-offs and alternatives

| Choice | Latency | Consistency / accuracy | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Local rate limits only | No added latency | Inaccurate across nodes | Lowest | Low | Independent per node | A cheap first filter; few nodes |
| Central counter | +1 round trip per request | Exact | Store load per request | Moderate | Store is a hard dependency; needs fail-open policy | Low-volume, high-value limits |
| Synchronised local budgets | No added latency | Near-exact (lags by sync period) | Low | Moderate-high | Degrades to local limits | High-volume per-tenant limits |
| Static concurrency limit | Bounded | n/a | Low | Low | Wrong when workload changes | Stable, well-measured workloads |
| Adaptive concurrency limit | Bounded; small oscillation | n/a | Low | Moderate | Follows capacity changes automatically | Variable workloads and dependencies |
| Block producer (backpressure) | Grows to buffer bound | No loss | Low | Low inside one process | Stalls propagate upstream | Internal pipelines that can wait |
| Drop / reject when full | Bounded | Loses work, visibly | Low | Low | Fast failure; needs client retry or degrade | Request paths with timeouts |
| Strict priority | Best for top class | n/a | Low | Low | Lower classes can starve | Few classes with a clear order, plus a minimum share |
| Fair queuing | Bounded per tenant | n/a | Moderate (per-tenant state) | Moderate | Noisy tenant absorbs its own overload | Multi-tenant shared services |
| Over-provisioning only | Best while capacity holds | n/a | Highest | Lowest | Collapses past the provisioned peak | Never on its own |

The main alternative to rejecting work is **deferring** it: accept the request, put the work on a durable queue, and return `202 Accepted` with a status URL. This suits work that does not need an immediate answer (exports, emails, video processing). The queue then needs its own bound and backpressure, but the user's request is not lost.

## Common mistakes

- **Unbounded queues and pools.** `Executors.newFixedThreadPool` and similar defaults queue without limit. Fix: bounded queues sized from the latency budget, with an explicit rejection policy.
- **Queue length sized by memory instead of time.** A 100,000-item queue is 100 seconds of waiting at 1,000 per second. Fix: size with Little's law from the deadline.
- **Shedding late.** Rejecting after authenticating, parsing and querying wastes the capacity you are trying to save. Fix: decide at the door, before expensive work.
- **Rejecting slowly or ambiguously.** Hanging connections or generic `500` errors invite immediate retries. Fix: fast `429`/`503` with `Retry-After`.
- **Local limits treated as global.** Twenty nodes each enforcing the full limit allow twenty times the limit. Fix: shared counters or synchronised budgets, and know which one you have.
- **CPU-only overload detection.** Misses I/O-bound overload. Fix: in-flight concurrency, queue wait time, dependency latency.
- **One shared queue for all tenants.** The noisiest tenant wins. Fix: fair queuing and per-tenant concurrency limits.
- **Priority set by clients.** Everything becomes critical. Fix: assign criticality server-side from route and caller.
- **Strict priority with no minimum share.** Background work (including retries that finish payments) starves forever. Fix: weighted shares.
- **An unbounded buffer hidden in the middle of a pipeline.** It absorbs backpressure and becomes the memory leak. Fix: bound every stage, monitor every buffer.
- **Treating autoscaling as overload control.** It takes minutes and cannot scale shared databases. Fix: shed and limit first; autoscale behind that.

## Interview perspective

Overload questions appear inside almost every design interview ("what happens when traffic spikes 10x?") and as dedicated questions ("design a rate limiter").

**Questions you will hear:**

- "Design a distributed rate limiter." State the key (API key, tenant), the algorithm (token bucket for bursts), where the count lives (central Redis with an atomic Lua script, or local budgets synchronised periodically), the accuracy and latency of each, fail-open versus fail-closed, response headers, and capacity numbers. [[d10-rate-limiter]] works through the full design.
- "What happens when traffic is 10x normal?" Walk the layers: edge limits, gateway limits, admission control and bounded queues, shedding by criticality, degraded features, autoscaling behind it, client backoff.
- "What is the difference between rate limiting and load shedding?" Rate limiting enforces a client's allowance; shedding protects the server's capacity regardless of allowances. You need both because the sum of allowances exceeds capacity.
- "What is backpressure?" The consumer's capacity limits the producer, through blocking, bounded buffers and explicit signals; give examples (TCP windows, Reactive Streams `request(n)`, bounded executors, `429`/`503`).

**Follow-ups they push on:**

- "How big should the queue be?" Little's law from throughput and the latency budget, with numbers.
- "How do you stop one tenant hurting others?" Per-tenant limits, cost-weighted tokens, fair queuing, concurrency quotas, shuffle sharding, cells.
- "How do you detect overload?" In-flight requests, queue wait, latency against baseline; not CPU alone.
- "Why does the system stay down after the spike?" Metastable failure: retries and backlog keep it overloaded; fix with bounded queues, fast rejection, retry budgets and client throttling.
- "Redis is down; what does the limiter do?" Fail open to local limits for most traffic; fail closed for abuse-sensitive endpoints.

**What strong answers include:** goodput rather than throughput; rejecting early and cheaply; numbers from Little's law; a layered plan; criticality classes; and the observation that the mechanisms exist to keep the system *doing useful work*, not merely staying up.

## Practice

### Easy: classify the mechanism

Name the mechanism: (a) a Kafka consumer group falls behind and lag grows; the producer is unaffected; (b) a gateway returns `429` to an API key after 100 requests in a minute; (c) during a database slowdown, a product page renders without "customers also bought"; (d) a Java executor's `CallerRunsPolicy` makes the HTTP thread do the work itself; (e) a service rejects requests when 300 are already in flight.

> [!HINT] Hint
> Ask who decides (client allowance, server state, consumer capacity) and what happens to the work.

**Solution.** (a) Buffering in a durable log without backpressure to the producer; lag is the signal to watch and to autoscale consumers on. (b) Rate limiting by client identity. (c) Load shedding by graceful degradation of a best-effort feature. (d) Backpressure: the producer (the HTTP thread) is slowed to the consumer's pace. (e) Admission control with a concurrency limit, a form of load shedding.

### Medium: size the bounds

An order service runs 12 instances, each with 64 worker threads. A request takes 40 ms on average, of which 30 ms is waiting for the database. The client timeout is 2 seconds and the service's p99 target is 400 ms. The database can sustain 9,000 queries per second, and each request makes 1 query. Size the per-instance queue, the per-instance database concurrency cap, and the fleet's maximum goodput.

> [!HINT] Hint
> Compute per-instance throughput from threads and service time; queue length from throughput and affordable wait; database concurrency from its rate and query time; then take the smaller of the two limits.

**Solution.**

1. **Worker throughput per instance:** 64 / 0.040 s = 1,600 requests per second; fleet 12 × 1,600 = 19,200.
2. **Database limit:** 9,000 queries per second across the fleet = 750 per instance. With 30 ms per query, Little's law gives a concurrency of 750 × 0.030 ≈ 22.5, so cap concurrent database queries at about **22 per instance**. Fleet goodput is therefore limited by the database at about **9,000 requests per second**, not by threads.
3. **Queue:** the effective per-instance throughput is 750 per second (database bound). Affordable wait ≈ 400 − 40 = 360 ms. Queue ≈ 750 × 0.36 ≈ **270 requests per instance**. Requests beyond that get `503` with `Retry-After`.
4. **Check the threads:** at 750 per second and 40 ms, only 750 × 0.04 = 30 threads are busy; 64 threads leave headroom, and the database cap stops the extra threads from overloading the database.
5. **Observation:** a client timeout of 2 seconds is much longer than the 400 ms target; queueing up to the timeout would waste work, which is why the queue is sized from the target.

### Hard: design overload control for a multi-tenant API

A B2B search API serves 3,000 tenants through 30 gateway nodes and 80 search instances backed by a search cluster that handles 20,000 queries per second. Plans allow 50, 500 or 5,000 queries per second per tenant; total sold allowance is 400,000 per second. Queries vary in cost by 50x (a prefix lookup versus a large aggregation). Last quarter, one tenant's aggregation job degraded search for everyone for an hour. Design the overload control.

> [!HINT] Hint
> The sold allowance is 20x capacity, so rate limits alone cannot prevent overload. Think about cost rather than request count, about fairness between tenants, and about what each layer does when the cluster is saturated.

**Solution.**

1. **Cost-weighted rate limits at the gateway.** Charge tokens by estimated cost (a prefix lookup = 1, an aggregation = 50, estimated from the query shape). Enforce per tenant with local budgets synchronised every 100 ms through a sharded Redis; fail open to divided local budgets if Redis is unreachable. Return `429` with `Retry-After` and remaining-budget headers.
2. **Criticality.** Classify interactive queries (from end-user search boxes) above batch and export queries, based on the API route or a declared client type, assigned server-side.
3. **Admission at search instances.** Each instance runs an adaptive concurrency limit (AIMD on latency) in front of the search cluster, so the fleet backs off automatically when the cluster slows. Queues per instance are bounded from the latency target (for example 300 ms × the instance's throughput).
4. **Fair queuing by tenant within each class.** Weighted by plan (5,000-plan tenants get larger weights) so that under saturation each tenant gets a share proportional to what it pays, and a single tenant's backlog only delays itself.
5. **Per-tenant concurrency cap on expensive work.** At most, say, 20 concurrent aggregations per tenant across the fleet (tracked in the same store), which bounds the "one tenant's job" scenario directly: 20 concurrent 2-second aggregations cannot occupy the cluster.
6. **Shedding order.** Batch queries first, then expensive interactive queries (return partial results or a "refine your query" response), then cheap interactive queries last.
7. **Isolation for the largest tenants.** Shuffle-shard tenants onto subsets of search instances, or give the largest tenants a dedicated cell, so a pathological workload affects few others.
8. **Async path for heavy work.** Offer an export endpoint that accepts the job, returns `202 Accepted`, and runs it from a bounded queue at off-peak priority, so heavy aggregations stop competing with interactive search at all.
9. **Observability.** Shed rate by class and tenant, `429` rate by tenant, adaptive limit values, queue wait times, cluster latency, so the next incident shows which tenant and which mechanism acted.

Check the numbers: the cluster's 20,000 queries per second is the capacity to protect; if the average cost unit is 2 tokens, the fleet can serve roughly 10,000 to 20,000 requests per second depending on the mix, so the admission layer (not the rate limits) is what keeps the cluster in its safe zone when many tenants are busy at once.

## Quick revision {#quick-revision}

- **Overload**: demand exceeds a resource's capacity. **Goodput** (useful completions) collapses while throughput looks fine.
- Collapse drivers: unbounded queueing delay, timeouts that waste finished work, retries that amplify load, contention. **Metastable failure**: overload that persists after the trigger because retries and backlog sustain it.
- Core rule: bound every queue; reject early, cheaply and clearly (`429`/`503` + `Retry-After`).
- **Distributed rate limiting**: the count is shared state. Local full-limit over-admits (up to N×); local divided under-admits uneven traffic; central counter is exact but costs a round trip per request; synchronised local budgets are near-exact and cheap. Atomic check-and-increment (Redis Lua). Fail open for most traffic, closed for abuse-sensitive limits.
- Sum of rate limits usually exceeds capacity, so rate limiting does not replace shedding.
- **Load shedding**: server-side rejection under overload; signal on in-flight requests or queue wait (not CPU only); shed by criticality, degrade gracefully, drop expired deadlines; CoDel and adaptive LIFO; client-side adaptive throttling.
- **Backpressure**: consumer limits producer. Options: block, drop newest, drop oldest; never unbounded. Buffer size = latency (N / R seconds). Must propagate through every stage. TCP/HTTP/2 windows, Reactive Streams `request(n)`, bounded executors, Kafka lag.
- **Bounded queues**: size = throughput × affordable wait (Little's law). Java's `newFixedThreadPool` queue is unbounded. Rejection policies: Abort, CallerRuns, Discard, DiscardOldest.
- **Adaptive concurrency (AIMD)**: +1 while latency is normal, ×0.75 (or similar) when it rises; follows capacity changes automatically.
- **Priority**: criticality classes assigned server-side and propagated; give lower classes a minimum share to avoid starvation.
- **Fairness**: per-tenant queues with (weighted) fair queuing; per-tenant concurrency and cost-weighted quotas; bulkheads; shuffle sharding; cells.
- Autoscaling is slow and cannot scale shared databases; shedding buys the minutes it needs.

## Key takeaways {#key-takeaways}

- Every system has a maximum rate of useful work; overload control decides which work to refuse so the rest completes in time, and its measure of success is goodput, not throughput.
- Unbounded queues and uncontrolled retries turn a short spike into a long collapse; bounded queues sized from the latency budget and fast, explicit rejections prevent it.
- Distributed rate limits are a shared-state problem: choose between local, central and synchronised counting by the accuracy, latency and store load you can accept, and decide fail-open or fail-closed per limit.
- Load shedding protects the server regardless of client allowances; detect overload from in-flight work and queue wait, shed the least important work first, and reject before doing expensive work.
- Backpressure must be explicit and propagated end to end; at the system's edge it becomes a `429` or `503` with `Retry-After`.
- Priority and fairness decide who absorbs overload: tag criticality server-side, use fair queuing and per-tenant limits so the tenant causing the overload is the one that feels it.
- Layer the mechanisms from client to dependency, each protecting the next with a cheaper check, and let autoscaling add capacity behind them rather than relying on it to react in time.
