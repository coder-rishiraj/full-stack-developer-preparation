---
summary: Design a rate limiter that enforces per-client quotas across a fleet of API servers with a sub-millisecond decision, predictable behaviour under flash-sale load, and an explicit plan for when its own store fails. The lesson works through requirements, estimates, API, data model and architecture, then goes deep on the algorithms, on keeping shared counters correct, and on fail-open versus fail-closed, with runnable simulations of each.
difficulty: advanced
minutes: 110
objectives:
  - Gather requirements for a distributed rate limiter and estimate its request rate, memory and store load with stated assumptions
  - Compare fixed window, sliding log, sliding window counter, token bucket and leaky bucket on burst behaviour, accuracy and memory, and choose one for a given policy
  - Design shared limiter state that stays correct under concurrency, using atomic increments or scripts, and explain the race that read-then-write counters suffer
  - Choose fail-open, fail-closed or a local fallback per policy, and walk through what happens when the counter store slows down or goes away
  - Present the whole design in a 45-minute interview, including hot keys, multi-region limits and client-facing headers
---

## Introduction

A public API is shared by thousands of clients. Most send a few requests a minute. A few send thousands a second: a buggy retry loop, a scraper, a load test someone forgot to point at staging, or an attacker guessing passwords. Without a limit, that small group consumes the database connections, CPU and third-party quota that everyone else needs, and a single bad client becomes an outage for all of them. A **rate limiter** is the component that counts how many requests each client has made recently and rejects the ones over its allowance, quickly and cheaply, before they reach the expensive part of the system.

An everyday picture: a theme-park ride lets a fixed number of people board per minute, and each visitor's wristband allows a limited number of rides per hour. The gate does not ask the ride whether it is busy; it checks the wristband and either waves you through or tells you when to come back. The analogy holds for the main idea (a cheap check at the entrance, an allowance that refills over time, a clear "come back at" answer). It stops working at scale: a real API has many gates (servers), and they must agree on how many rides each wristband has used, which is the hard part of this lesson.

This lesson designs the limiter as a **D10 design problem**, in the fixed order every D10 lesson uses: requirements, estimates, API, data model, high-level design, deep dives, scaling, failure handling, trade-offs and an interview walkthrough. The three deep dives are the three nested concepts: the algorithms, distributed counter state, and what to do when the limiter's own store fails.

## Before you start

- [[d7-rate-limiting]] introduces rate limiting as one tool for overload control and compares four ways to share a count across gateways. This lesson builds the full design on top of it.
- [[d3-rate-limiter-lld]] designs a single-process limiter as classes. Here the focus is what changes when the state lives outside the process.
- [[c10-rate-limiting]] and [[c10-transactions-scripting]] show the Redis commands and Lua scripting used for the shared counters.
- [[c12-rate-limiting]] covers rate limiting from the reliability side, and [[d7-retry-strategies]] covers how well-behaved clients react to a rejection.
- [[d8-qps]] and [[d8-estimation-method]] give the estimation habits used in the numbers section.

## Requirements

### Functional requirements

1. **Limit by identity.** Count requests per API key, per authenticated user, per tenant, or per IP address for anonymous traffic, as configured.
2. **Multiple policies per request.** One request can be subject to several limits at once: 100 per second per user, 10,000 per second per tenant, and 5 per minute on `POST /login` per IP. It is allowed only if every applicable limit allows it.
3. **Weighted cost.** Some requests are more expensive than others; a policy can charge more than one unit (an export might cost 50, a lookup 1).
4. **Tell the client.** A rejected request gets `429 Too Many Requests` with a `Retry-After` header; every response can carry the client's limit and remaining budget.
5. **Configure without deploys.** Operators change limits per plan, per route or per customer, and the change takes effect within seconds.

Out of scope, and worth saying so in an interview: billing and long-term quotas (monthly usage caps are metered and invoiced, a different system), and bot detection (the limiter enforces numbers; deciding who is a bot is a separate classifier that can feed it).

### Non-functional requirements

| Requirement | Target | Why |
|---|---|---|
| Decision latency | p99 under 1-2 ms added to each request in-region | The limiter is on the path of every request, so its latency is paid by everyone |
| Accuracy | Never admit more than about 10% over a limit; never reject a client clearly under it | Over-admission defeats the purpose; false rejections break paying customers |
| Availability | A limiter failure must not take the API down | The limiter is protective; it should not become the outage |
| Scale | Hundreds of thousands of decisions per second, tens of millions of distinct keys | Per-key state grows with the number of clients, not with traffic |
| Consistency | Limits apply across all servers, not per server | Clients are spread over many servers by the load balancer |

The table already contains the central tension: the accuracy row wants one shared count, while the latency and availability rows want each server to decide on its own. Every design decision below is a position on that tension.

## Scale estimates

Assumptions (state them out loud; the interviewer may change them):

- Peak traffic 50,000 requests per second across the API, average about a fifth of that.
- 10 million distinct API keys and users seen per day; about 1 million active in any given minute.
- Each request is checked against 2 policies on average (per user and per tenant), with a third for sensitive routes.
- 40 gateway servers.

**Decisions per second.** 50,000 requests × 2 policies = **100,000 limit checks per second** at peak. If each check is one round trip to a shared store, that is 100,000 store operations per second. A single Redis primary handles on the order of 100,000 simple commands per second, fewer when each one is a script that does several reads and writes, so plan for **4 to 8 shards** to keep each under half its capacity.

**Memory, token bucket.** A token bucket stores two numbers per key (tokens and last refill time). With the store's per-key overhead, budget about 100 bytes per bucket. Buckets for idle keys expire, so only recently active keys count: 1 million active keys × 3 policies × 100 B = **300 MB**. Even if all 10 million daily keys were live at once, it would be 3 GB. Memory is not the constraint.

**Memory, sliding log.** A sliding log stores one timestamp per admitted request. For a limit of 100 per minute, each heavy user can have 100 entries; at roughly 60 bytes per sorted-set entry, that is 6 KB per key, and 1 million active keys would need about **6 GB** for one policy. That number is why the sliding log is rarely used for high limits at this scale.

**Network.** Each check sends a key, a few arguments, and gets back a small reply: about 200 bytes round trip. 100,000 × 200 B = **20 MB/s**, well within one network interface.

**Latency.** A round trip inside one availability zone is roughly 0.2-0.5 ms; across zones in a region, 0.5-1.5 ms. Adding a cross-region call (tens of milliseconds) to every request is unacceptable, which rules out one global counter for all regions.

The estimates say what to worry about: not memory or bandwidth, but **operations per second on hot keys** and **latency of the store round trip**.

## API

The limiter is usually a library or sidecar inside the gateway, but it helps to describe its contract as an API, both for the internal call and for what clients see.

```http
POST /v1/ratelimit/check
{
  "descriptors": [
    { "policy": "user_default", "key": "user:42" },
    { "policy": "tenant_default", "key": "tenant:acme" }
  ],
  "cost": 1
}

200 OK
{ "allowed": true,  "limit": 100, "remaining": 37, "resetMs": 420 }
{ "allowed": false, "limit": 100, "remaining": 0,  "retryAfterMs": 380, "policy": "user_default" }
```

What the client of the public API sees on a rejection:

```http
HTTP/1.1 429 Too Many Requests
Retry-After: 1
RateLimit-Policy: "user_default";q=100;w=1
RateLimit: "user_default";r=0;t=1
Content-Type: application/problem+json

{ "type": "https://api.example.com/errors/rate-limited",
  "title": "Rate limit exceeded", "retryAfterSeconds": 1 }
```

`429` is defined in RFC 6585 and `Retry-After` in the HTTP semantics specification (RFC 9110). The `RateLimit` and `RateLimit-Policy` headers come from an IETF working-group draft whose exact syntax has changed between revisions; many public APIs instead use their own `X-RateLimit-Limit`, `X-RateLimit-Remaining` and `X-RateLimit-Reset` headers. Pick one scheme, document it, and keep it stable.

The admin side is ordinary CRUD over policies (`PUT /v1/policies/{id}`), stored durably and pushed to gateways.

## Data model

Two kinds of data with very different needs:

| Data | Example | Store | Properties needed |
|---|---|---|---|
| **Policy** | `user_default`: token bucket, 100/s, burst 200, identity = user id, routes `/*` | Relational database or config service, cached in every gateway | Durable, small (thousands of rows), read constantly, changed rarely |
| **Counter state** | `rl:{user:42}:user_default` → `{tokens: 37.5, ts: 1734512345123}` | In-memory store (Redis or similar), sharded by key | Fast atomic updates, expires when idle, losing it is tolerable |

The policy row: `id`, `algorithm`, `limit`, `window_ms` or `refill_per_sec`, `burst`, `identity` (which request attribute forms the key), `match` (routes, methods), `cost_rule`, `failure_mode` (open, closed, local), `version`.

The counter key embeds the policy and identity. The braces in `rl:{user:42}:...` are a Redis Cluster **hash tag**: only the part inside the braces is hashed to choose the shard, so all policies for one user land on the same shard and a single script can update them together.

Losing counter state is acceptable by design: if a shard restarts empty, clients briefly get a fresh allowance. That is why counter state is not replicated synchronously or written to disk on every change; durability would cost latency for little benefit.

## High-level design

```mermaid title="Request path through an inline rate limiter"
flowchart LR
  C[Client] --> LB[Load balancer]
  LB --> G1[Gateway 1]
  LB --> G2[Gateway N]
  G1 --> RL1["Limiter library + local cache"]
  G2 --> RL2["Limiter library + local cache"]
  RL1 --> R[("Counter store, sharded")]
  RL2 --> R
  CFG[("Policy store")] -.push.-> RL1
  CFG -.push.-> RL2
  RL1 -->|allowed| S[Backend services]
  RL1 -->|"429 + Retry-After"| C
  RL1 -.events.-> K[Metrics and abuse stream]
```

Notice three things. The limiter runs **inside each gateway**, so there is no extra network hop to a limiter service, only the hop to the counter store. Policies are **pushed** to gateways and cached, so the policy store is never on the request path. And rejection events go to a stream **off** the critical path, for dashboards and abuse detection.

Walk one request through it:

1. The gateway authenticates the request and extracts identities: user id from the token, tenant from the user, IP from the connection (or from a trusted proxy header).
2. It matches the request against cached policies, producing a list of descriptors such as `(user_default, user:42)` and `(tenant_default, tenant:acme)`.
3. It sends one atomic script call per shard to the counter store with all descriptors for that shard and the request's cost.
4. The store applies the algorithm to each key, and either charges all of them or none, then returns allow or deny with remaining budget and reset time.
5. On allow, the gateway forwards to the backend and adds rate-limit headers to the response. On deny, it returns `429` immediately.
6. Either way, it increments local metrics; denials are sampled onto the event stream.

### Where the limiter can live

| Placement | Example | Pros | Cons | Choose when |
|---|---|---|---|---|
| Edge / CDN | CDN or WAF rules by IP | Stops floods before they reach you | Only knows IPs and paths, not users or tenants | Anonymous floods, credential stuffing by IP |
| API gateway | Gateway plugin or Envoy filter | One place for all services, knows identity after auth | Gateway becomes critical; coarse cost knowledge | Public API quotas per key or plan |
| Separate limiter service | Envoy's global rate limit service pattern | Shared by many gateways and meshes; central policy | One more network hop and dependency | Many heterogeneous proxies need the same limits |
| In the service | Middleware in each service | Knows true cost (rows scanned, tokens generated) | Every service must implement it | Limits on expensive internal operations |

Large systems use several layers: coarse IP limits at the edge, per-key quotas at the gateway, cost-based limits inside the services that know the cost.

## Rate-limiting algorithms {#d10-rate-limit-algorithms}

A rate-limiting **algorithm** is the rule that decides, from a client's recent history, whether the next request fits its allowance. All the common algorithms answer "at most L requests per window W", but they differ in three ways that matter: how much **burst** they allow (many requests at once), how **accurate** they are at window edges, and how much **state** they keep per client. This section explains the five standard algorithms, runs them on the same traffic, and gives a rule for choosing.

### Fixed window counter

Divide time into windows of length W aligned to the clock (12:00:00-12:00:59, 12:01:00-12:01:59, ...). Keep one counter per client per window. Each request increments the counter; if it would exceed L, reject. When a new window starts, the count starts again at zero.

It is the cheapest algorithm: one integer per key, and in Redis one `INCR` plus an expiry. Its flaw is the **boundary burst**. A client can send L requests in the last moment of one window and L more in the first moment of the next, so 2L requests pass within a very short time, although each window individually is within the limit. Fixed windows also synchronise clients: everyone's allowance resets at the same instant, so traffic spikes at the top of each window.

### Sliding window log

Store the timestamp of every admitted request. On each new request, discard timestamps older than now − W, and admit if fewer than L remain. This is **exact**: at every instant, the last W milliseconds contain at most L admitted requests. The cost is memory proportional to L per client, plus the work of trimming old entries. In Redis it is usually a sorted set with timestamps as scores (`ZREMRANGEBYSCORE`, `ZCARD`, `ZADD`). It suits low limits where exactness matters, such as 5 login attempts per 15 minutes.

### Sliding window counter

Keep only two counters per client: this fixed window and the previous one. Estimate the count over the last W by assuming the previous window's requests were spread evenly:

```text
estimate = previous_count × (fraction of the previous window still inside the last W) + current_count
```

If 30% of the way into the current window, 70% of the previous window is still "in view", so a previous count of 80 contributes 56. The estimate removes most of the boundary burst at the cost of two integers per key. It is an approximation: if the previous window's requests were bunched at its start or end, the estimate is off. Measurements published by operators of large edge networks found the error small for real traffic, which is why it is a popular default for per-key limits.

### Token bucket

A bucket holds up to **capacity** C tokens and gains tokens at a steady **refill rate** R per second, never beyond C. Each request takes one token (or `cost` tokens); if not enough tokens are there, reject. Implemented lazily, the bucket stores two values, `tokens` and `lastRefillTime`; on each request it adds `(now − lastRefillTime) × R` tokens, caps at C, then tries to take.

Two parameters give two separate controls: R is the long-run rate, C is the largest burst. A client idle for a while can send C requests at once, then is held to R per second. Over any interval of length T, it can be admitted at most C + R × T requests. That makes token bucket a good match for real API clients, whose traffic is bursty (a page load fires 20 calls, then nothing). It also handles weighted costs naturally.

### Leaky bucket

The **leaky bucket** has two forms, and interviewers sometimes mean either.

- **As a queue (a shaper).** Requests enter a fixed-size queue; a worker removes them at a constant rate R. If the queue is full, new requests are dropped. Output is perfectly smooth, which protects a downstream that cannot take bursts (a legacy system, a payment provider with a strict per-second limit). Requests wait in the queue, so latency rises; this form changes *when* work happens, not only *whether*.
- **As a meter.** No queue: the algorithm only decides admit or reject as if a queue existed. A compact form, the **Generic Cell Rate Algorithm (GCRA)** from ATM networking, keeps one timestamp per key, the "theoretical arrival time" when the bucket would next be empty, and admits a request if that time is not too far in the future. As a meter, leaky bucket makes the same decisions as a token bucket with matching parameters, using one stored number instead of two.

### Hands-on: five algorithms on the same traffic

The program below implements all five as functions that take a request time in milliseconds and return allow or deny, each configured for 5 requests per 1,000 ms (token bucket: capacity 5, refill 5 per second; GCRA: one request every 200 ms with a burst of 5). It feeds them two traces: ten requests packed around the 1,000 ms boundary, and a steady 10 requests per second for two seconds.

```js title="algorithms.js"
// Five rate-limiting algorithms, each allowing "5 requests per 1000 ms",
// fed the same request timestamps (in ms) so their decisions can be compared.
const LIMIT = 5, WINDOW = 1000;

function fixedWindow() {
  let windowStart = -1, count = 0;
  return (t) => {
    const w = Math.floor(t / WINDOW) * WINDOW;     // which window t falls in
    if (w !== windowStart) { windowStart = w; count = 0; }
    if (count < LIMIT) { count++; return true; }
    return false;
  };
}

function slidingLog() {
  const log = [];                                   // timestamps of admitted requests
  return (t) => {
    while (log.length && log[0] <= t - WINDOW) log.shift();
    if (log.length < LIMIT) { log.push(t); return true; }
    return false;
  };
}

function slidingCounter() {
  let curStart = 0, cur = 0, prev = 0;
  return (t) => {
    const w = Math.floor(t / WINDOW) * WINDOW;
    if (w !== curStart) {                           // roll windows forward
      prev = (w - curStart === WINDOW) ? cur : 0;
      cur = 0; curStart = w;
    }
    const overlap = (WINDOW - (t - curStart)) / WINDOW; // share of previous window still in view
    const estimate = prev * overlap + cur;
    if (estimate < LIMIT) { cur++; return true; }
    return false;
  };
}

function tokenBucket(capacity = LIMIT, perSec = LIMIT) {
  let tokens = capacity, last = 0;
  return (t) => {
    tokens = Math.min(capacity, tokens + (t - last) * perSec / 1000);
    last = t;
    if (tokens >= 1) { tokens -= 1; return true; }
    return false;
  };
}

// Leaky bucket as a meter (GCRA): one request "drains" every 200 ms,
// with room for a burst of up to 5 queued-up requests.
function leakyMeter(emission = WINDOW / LIMIT, burst = LIMIT) {
  let tat = 0;                                       // theoretical arrival time
  const tolerance = emission * (burst - 1);
  return (t) => {
    const next = Math.max(tat, t);
    if (next - t > tolerance) return false;          // bucket would overflow
    tat = next + emission;
    return true;
  };
}

const algos = {
  'fixed window   ': fixedWindow,
  'sliding log    ': slidingLog,
  'sliding counter': slidingCounter,
  'token bucket   ': tokenBucket,
  'leaky (GCRA)   ': leakyMeter,
};

function run(title, times) {
  console.log(`${title}`);
  console.log(`  times: ${times.join(' ')}`);
  for (const [name, make] of Object.entries(algos)) {
    const allow = make();
    const marks = times.map((t) => (allow(t) ? 'A' : '.')).join('');
    const admitted = [...marks].filter((m) => m === 'A').length;
    console.log(`  ${name} ${marks}  admitted ${admitted}/${times.length}`);
  }
}

// Trace 1: ten requests packed around the 1000 ms boundary.
run('Boundary burst (10 requests in 190 ms)',
  [900, 920, 940, 960, 980, 1000, 1020, 1040, 1060, 1090]);

// Trace 2: a steady 10 requests per second for 2 seconds.
run('Steady 10 per second for 2 s',
  Array.from({ length: 20 }, (_, i) => i * 100));
```

```output
Boundary burst (10 requests in 190 ms)
  times: 900 920 940 960 980 1000 1020 1040 1060 1090
  fixed window    AAAAAAAAAA  admitted 10/10
  sliding log     AAAAA.....  admitted 5/10
  sliding counter AAAAA.A...  admitted 6/10
  token bucket    AAAAA.....  admitted 5/10
  leaky (GCRA)    AAAAA.....  admitted 5/10
Steady 10 per second for 2 s
  times: 0 100 200 300 400 500 600 700 800 900 1000 1100 1200 1300 1400 1500 1600 1700 1800 1900
  fixed window    AAAAA.....AAAAA.....  admitted 10/20
  sliding log     AAAAA.....AAAAA.....  admitted 10/20
  sliding counter AAAAA......A.A.A.A.A  admitted 10/20
  token bucket    AAAAAAAAA.A.A.A.A.A.  admitted 14/20
  leaky (GCRA)    AAAAAAAAA.A.A.A.A.A.  admitted 14/20
```

Read the first trace. The **fixed window** admits all ten, because five fall in window 0-999 and five in window 1000-1999; ten requests passed in 190 ms against a limit of five per second. The **sliding log** is exact and admits five. The **sliding counter** admits six: at 1,020 ms, 98% of the previous window is still in view, so its estimate is 5 × 0.98 = 4.9, which is under 5. The estimate assumed the previous window's five requests were spread evenly, but they were all at its end. That is the approximation error, and it is small. **Token bucket** and **GCRA** admit the first five (the full burst capacity) and then reject until tokens refill.

Read the second trace, a steady overload of twice the limit. Fixed window and sliding log admit the first five of each second and then nothing, so the admitted traffic arrives in clumps. The sliding counter spaces admissions out in the second second. Token bucket and GCRA admit 14, not 10: they started full (a burst of 5) and then refilled at 5 per second for 1.9 seconds, so 5 + 9.5 rounds down to 14. That is not a bug; it is exactly the C + R × T guarantee, and it shows that **a token bucket's "limit" is two numbers**. If 10 per 2 seconds must be a hard ceiling, set a smaller capacity. Note also that token bucket and GCRA made identical decisions on both traces, as the meter equivalence predicts.

### Choosing an algorithm

| Algorithm | State per key | Burst at window edges | Accuracy | Smoothness | Choose when |
|---|---|---|---|---|---|
| Fixed window | 1 integer | Up to 2L | Low at edges | Clumps at window start | Coarse limits where edge bursts are harmless (daily quotas), or as the cheapest first version |
| Sliding log | L timestamps | None | Exact | Clumps | Small limits that must be exact: login attempts, password resets, OTP sends |
| Sliding window counter | 2 integers | Small, estimated | Close | Spreads admissions | General per-key "N per minute" limits at large scale |
| Token bucket | 2 numbers | Up to C by design | Exact for its definition | Burst then steady | API quotas where bursty clients are normal; weighted costs |
| Leaky bucket (meter / GCRA) | 1 timestamp | Up to burst tolerance | Exact for its definition | Evenly spaced | Same as token bucket with less state; "one request every X ms" |
| Leaky bucket (queue) | A queue | None; smooths fully | Exact output rate | Perfectly even | Protecting a downstream that cannot accept bursts, when delay is acceptable |

A good default answer in an interview: **token bucket per API key for general quotas** (it matches how clients behave and supports costs), **sliding log or a tight token bucket for security-sensitive endpoints**, and **fixed window for long-period quotas** such as per-day caps, where a boundary burst does not matter.

### Weighted costs and multiple policies

A request costing 50 tokens is checked by asking for 50 tokens instead of 1. When a request matches several policies, it must pass **all** of them, and it should be **charged to all or none**. If the per-user check passes and charges one token, but the per-tenant check then rejects, the user lost a token for a request that never ran. Doing all checks for one request inside one atomic script on one shard (which the hash tag makes possible for per-user policies) avoids this; across shards, check all first and charge only when all allow, accepting a tiny race window.

```quiz
Q: A login endpoint must allow at most 5 attempts per IP in any 15-minute period, and security reviewers say a burst of 10 attempts across a window boundary is unacceptable. Traffic on this endpoint is low. Which algorithm fits best?
- [ ] Fixed window counter, because it is cheapest
- [x] Sliding window log, because it is exact at every instant and the small limit keeps its memory cost tiny
- [ ] Token bucket with capacity 10 and refill 5 per 15 minutes
- [ ] Leaky bucket as a queue, so excess logins wait their turn
> The sliding log never allows more than 5 attempts in any 15-minute span, and with a limit of 5 it stores at most 5 timestamps per IP. A fixed window allows up to 10 across a boundary, which the reviewers rejected. A token bucket with capacity 10 explicitly allows a burst of 10. A queue would delay login attempts rather than refuse them, which helps an attacker keep trying and gives users a confusing wait.
```

## Distributed counters and atomicity {#d10-rate-limit-distributed-state}

In a single process, a rate limiter is a map from key to counter, protected by a lock. In a fleet of servers behind a load balancer, one client's requests land on many servers, and each server sees only part of the traffic. **Distributed counter state** is the shared record of how much of each client's allowance has been used, kept somewhere all servers can reach, and updated in a way that stays correct when many servers update the same key at the same moment. This section covers why the naive version breaks, how atomic operations fix it, and how to keep the shared store from becoming the bottleneck.

### Why per-server counters are not enough

If each of 40 servers enforces "100 per second per user" on its own, a client whose requests are spread evenly gets 40 × 100 = 4,000 per second. Dividing the limit (each server allows 100 / 40 = 2.5) fixes the total but punishes clients whose traffic is uneven: a client using a few long-lived connections may land on only three servers and get 7.5 per second. [[d7-rate-limiting]] walks through these trade-offs; this lesson takes the next step and makes a shared count correct and fast.

### The read-then-write race

The obvious shared implementation reads the current count from the store, checks it, and writes back count + 1. That is two round trips with a gap in between. If several servers read the same value before any of them writes, they all see room and all admit. This is the classic **lost update**, and it is not rare: a burst of requests from one client arrives at many servers at nearly the same time, which is exactly when the limit matters.

The fix is to make check-and-update a single **atomic** operation inside the store. A store like Redis runs each command, and each Lua script or Redis Function, to completion before starting the next, so an operation that reads and writes inside one command cannot be interleaved with another client's.

### Hands-on: the race, the fix, and periodic sync

This simulation models a single-threaded store and four gateway nodes, each receiving five requests for the same key at the same moment, with a limit of 10. Each check is written as a sequence of round trips; the scheduler runs one round trip from each pending check in turn, which is how concurrent calls interleave at a real store. Part 2 shows a second, quieter bug, and part 3 measures the over-admission of local counting with periodic sync.

```js title="distributed-state.js"
// A tiny single-threaded "store" like Redis: each command runs to completion
// before the next one starts. What differs is how many round trips a check needs.
class Store {
  constructor() { this.data = new Map(); this.expiry = new Map(); this.now = 0; }
  sweep() {
    for (const [k, at] of this.expiry) if (at <= this.now) { this.data.delete(k); this.expiry.delete(k); }
  }
  get(k) { this.sweep(); return this.data.get(k) ?? 0; }
  set(k, v) { this.sweep(); this.data.set(k, v); }
  incr(k) { this.sweep(); const v = (this.data.get(k) ?? 0) + 1; this.data.set(k, v); return v; }
  expire(k, ms) { this.expiry.set(k, this.now + ms); }
  // Runs a whole function atomically, like a Lua script or a Redis Function.
  script(fn) { this.sweep(); return fn(this); }
}

const LIMIT = 10;

// Part 1: 4 gateway nodes each receive 5 requests for the same key at the same moment.
// Each check is a sequence of steps; the scheduler runs one step from each node in turn,
// which is how concurrent round trips interleave at the store.
function race(label, makeSteps) {
  const store = new Store();
  const pending = [];
  for (let node = 0; node < 4; node++)
    for (let r = 0; r < 5; r++) pending.push(makeSteps(store));
  let admitted = 0;
  while (pending.length) {
    for (const it of [...pending]) {
      const { done, value } = it.next();
      if (done) { pending.splice(pending.indexOf(it), 1); if (value) admitted++; }
    }
  }
  console.log(`${label}: admitted ${admitted} of 20 (limit ${LIMIT}), counter = ${store.get('k')}`);
}

race('GET then SET (two round trips)', function* (s) {
  const seen = s.get('k'); yield;           // round trip 1 returns the current count
  if (seen >= LIMIT) return false;
  s.set('k', seen + 1); yield;              // round trip 2 writes count + 1
  return true;
});

race('INCR, then compare (one round trip)', function* (s) {
  const after = s.incr('k'); yield;         // the store increments and returns atomically
  return after <= LIMIT;
});

race('check-and-increment script', function* (s) {
  const ok = s.script((st) => {
    const c = st.get('k');
    if (c >= LIMIT) return false;
    st.set('k', c + 1);
    return true;
  });
  yield;
  return ok;
});

// Part 2: INCR followed by a separate EXPIRE. If the caller dies between the two,
// the window key never expires, and the user stays blocked forever.
{
  const s = new Store();
  for (let i = 0; i < 10; i++) {
    const v = s.incr('user:42:window');
    if (v === 1 && i !== 0) s.expire('user:42:window', 60_000);
    // i === 0: the gateway crashed after INCR, before sending EXPIRE
  }
  s.now = 10 * 60_000;                      // ten minutes later
  console.log(`after a crash between INCR and EXPIRE, 10 min later: count = ${s.get('user:42:window')}`);
  const s2 = new Store();
  for (let i = 0; i < 10; i++) s2.script((st) => {
    const v = st.incr('user:42:window');
    if (v === 1) st.expire('user:42:window', 60_000);  // same script, cannot be split
    return v;
  });
  s2.now = 10 * 60_000;
  console.log(`with INCR and EXPIRE in one script, 10 min later: count = ${s2.get('user:42:window')}`);
}

// Part 3: local counting with periodic sync. Each of N nodes admits locally against the
// last global count it saw, and pushes its local increments every SYNC ms.
function syncedLimiter(nodes, syncMs, perNodeRate, limit, windowMs) {
  let global = 0, admitted = 0;
  const local = Array(nodes).fill(0), seen = Array(nodes).fill(0);
  for (let t = 0; t < windowMs; t++) {
    if (t % syncMs === 0) {                  // flush and refresh view on every node
      for (let n = 0; n < nodes; n++) { global += local[n]; local[n] = 0; }
      seen.fill(global);
    }
    if (t % Math.round(1000 / perNodeRate) === 0) {
      for (let n = 0; n < nodes; n++) {
        if (seen[n] + local[n] < limit) { local[n]++; admitted++; }
      }
    }
  }
  return admitted;
}
for (const syncMs of [10, 100, 500]) {
  const a = syncedLimiter(20, syncMs, 200, 1000, 1000);
  console.log(`20 nodes, sync every ${String(syncMs).padStart(3)} ms: admitted ${a} (limit 1000)`);
}
```

```output
GET then SET (two round trips): admitted 20 of 20 (limit 10), counter = 1
INCR, then compare (one round trip): admitted 10 of 20 (limit 10), counter = 20
check-and-increment script: admitted 10 of 20 (limit 10), counter = 10
after a crash between INCR and EXPIRE, 10 min later: count = 10
with INCR and EXPIRE in one script, 10 min later: count = 0
20 nodes, sync every  10 ms: admitted 1000 (limit 1000)
20 nodes, sync every 100 ms: admitted 1200 (limit 1000)
20 nodes, sync every 500 ms: admitted 2000 (limit 1000)
```

**Part 1.** With GET then SET, all 20 checks read 0 before any write lands, all admit, and all write 1: the limit is ignored and the counter even ends at 1, which hides the problem from anyone looking at it. With a single `INCR` and a comparison of the returned value, the store serialises the increments, so exactly 10 checks see a value of 10 or below. The counter ends at 20 because rejected requests also incremented it; that is harmless for a fixed window (rejections count against the client, which is usually what you want) but matters for algorithms that should not charge rejected requests. The script version checks before incrementing, so it charges only admitted requests.

**Part 2.** A fixed-window implementation often does `INCR key` and, if the result is 1, `EXPIRE key 60`. If the gateway crashes or times out between the two commands, the key has no expiry, the count never resets, and the user is locked out until someone deletes the key. Putting both in one script removes the gap. (Since Redis 7.0, `EXPIRE key seconds NX` sets an expiry only if none exists, which also makes a retried `EXPIRE` safe; it does not remove the crash window between two separate commands.)

**Part 3.** Here 20 nodes count locally and sync to the shared store periodically; total demand is 4,000 per second against a limit of 1,000. With a 10 ms sync, over-admission is negligible. With 100 ms, the nodes all saw 800 at the last sync and each admitted 20 more before learning the total had passed 1,000: 20% over. With 500 ms, the limit is doubled. The worst-case overshoot is roughly **nodes × per-node rate × sync interval**, which gives a direct way to choose the interval for an accuracy target.

### The atomic token bucket in the store

A production token bucket runs entirely inside the store. The following Lua script is an **unrun fragment** (no Redis was available when this lesson was written); it shows the shape of the server-side logic.

```lua title="token_bucket.lua"
-- KEYS[1]: bucket key, e.g. rl:{user:42}:user_default
-- ARGV: capacity, refill_per_sec, cost
local capacity = tonumber(ARGV[1])
local rate     = tonumber(ARGV[2])
local cost     = tonumber(ARGV[3])

-- Use the store's clock so gateways with skewed clocks cannot disagree.
local t = redis.call('TIME')                       -- {seconds, microseconds}
local now = tonumber(t[1]) * 1000 + math.floor(tonumber(t[2]) / 1000)

local state  = redis.call('HMGET', KEYS[1], 'tokens', 'ts')
local tokens = tonumber(state[1]) or capacity
local ts     = tonumber(state[2]) or now
if now > ts then
  tokens = math.min(capacity, tokens + (now - ts) / 1000 * rate)
end

local allowed = 0
local retry_ms = 0
if tokens >= cost then
  tokens = tokens - cost
  allowed = 1
else
  retry_ms = math.ceil((cost - tokens) / rate * 1000)
end

redis.call('HSET', KEYS[1], 'tokens', tokens, 'ts', math.max(now, ts))
-- An idle bucket refills completely in capacity / rate seconds; keep it a bit longer.
redis.call('PEXPIRE', KEYS[1], math.ceil(capacity / rate * 1000) + 1000)
return { allowed, math.floor(tokens), retry_ms }
```

Three details deserve explanation. The script reads the **store's clock** (`TIME`) instead of trusting a timestamp from the caller, because gateways' clocks can differ by milliseconds or more, and a gateway that is ahead would mint extra tokens. Since Redis 5, scripts replicate their effects rather than the script itself, which makes calling `TIME` inside a script safe for replication. The `if now > ts` guard and `math.max(now, ts)` protect against the store's own clock stepping backwards after a failover to a replica whose clock is slightly behind; without them, a negative elapsed time would remove tokens. And the expiry means idle clients cost no memory.

A note on clocks: the store's `TIME` is wall-clock time, not a monotonic clock, so it can jump. Taking one clock source (the store's) removes disagreement between gateways; the guard handles the jump. Neither makes time perfect, and a limiter does not need it to be.

### Scaling the counter store

**Shard by key.** Hash the identity part of the key to a shard (Redis Cluster does this with 16,384 hash slots). Load spreads as long as no single key is too hot.

**Replicas are for failover, not reads.** Every check is a write, so read replicas do not help throughput. Replicate asynchronously so a shard can fail over; losing the last few milliseconds of counts during failover is acceptable.

**Pipeline and batch.** A gateway can send all checks for one request in one script call per shard, and can pipeline concurrent checks on one connection, so round trips do not multiply with policies.

**Hot keys.** A tenant-wide limit of 50,000 per second means one key receives 50,000 updates per second, all on one shard. Options, in order of preference: enforce the hot, high-limit policy with **local counting plus periodic sync** (part 3 above shows the accuracy cost is small at short intervals, and high limits tolerate a few percent of error); or **split the key** into k sub-keys (`tenant:acme#0` ... `#7`), each with limit L/k, with each gateway using one sub-key, trading accuracy for spread. Low limits on individual users rarely create hot keys, because a user at 100 per second is 100 operations per second.

**Hierarchical limits.** Per-user limits inside per-tenant limits inside a global limit for a route. Check from most specific to least, all in one script where they share a shard, and use local-plus-sync for the global ones.

### Multi-region limits

A round trip between regions costs tens of milliseconds, so a single global counter is out. The common designs:

1. **Independent regional limits.** Each region enforces the full limit. Simple, but a client using three regions gets three times the limit. Acceptable when clients are pinned to a home region.
2. **Split budgets.** Divide the global limit among regions by recent traffic share (60% to the region where the client's traffic mostly arrives), and rebalance every few seconds through an asynchronous channel. Accuracy is close; latency stays local.
3. **Global reconciliation.** Each region counts locally and publishes usage to the others every second or so; each region subtracts the others' usage from its view. Over-admission is bounded by one sync interval of cross-region traffic.

All three accept approximate global limits. Say that explicitly in an interview: exact global rate limiting would put a cross-region consensus round trip on every request, and no limit is worth that.

```quiz
Q: A team implements a fixed-window limiter as "GET the counter; if below the limit, SET it to value + 1". In load tests it works, but in production a client sending a burst of 300 requests through 30 gateway servers gets all 300 admitted against a limit of 100. What is the most likely cause and fix?
- [ ] The window is too long; shorten it to one second
- [ ] Redis is losing writes; enable append-only persistence
- [x] Concurrent checks read the same count before any write lands; replace the read-then-write with one atomic operation such as INCR or a Lua script
- [ ] The load balancer is unfair; use sticky sessions so each client hits one server
> The burst reaches 30 servers at once, and each server's GET returns the same small value before any SET is applied, so they all admit. Load tests from a single client thread send requests one after another and never interleave, which is why the bug hid there. Making check and increment one operation inside the store serialises them. Persistence does not help, because no write is lost; the writes are all correct for the stale values they were based on. Sticky sessions would reduce the race but bring back per-server counting and its unfairness.
```

## Fail-open vs fail-closed {#d10-rate-limit-fail-open}

The rate limiter depends on its counter store, and that store will eventually be slow or unreachable: a shard fails over, a network partition separates a zone, a deploy goes wrong. At that moment, every gateway must still answer every request. **Fail-open** means "if I cannot check the limit, allow the request". **Fail-closed** means "if I cannot check the limit, reject the request". Neither is right for every policy, and the choice must be made per policy, before the incident, and tested.

### What each choice protects

A rate limit exists for one of a few reasons, and the reason decides the failure mode:

| Why the limit exists | Example | Cost of wrongly allowing | Cost of wrongly rejecting | Default failure mode |
|---|---|---|---|---|
| Fair sharing / plan quotas | 100 req/s per API key | Some clients briefly exceed plan | Every client is down | Open, with a local fallback |
| Protecting capacity | 10,000 req/s to the search cluster | Overload, possibly collapse | Lost traffic | Local fallback (approximate limit) |
| Security | 5 login attempts per 15 min per account | Password guessing succeeds | Users cannot log in | Closed, or strict local fallback |
| Money or scarce resources | 3 SMS OTPs per hour per phone number | Paying for SMS fraud ("toll fraud") | Users cannot receive codes | Closed or strict local fallback |

The pure forms are rarely the best answer. **Fail-open** turns a limiter outage into "no limits", exactly when an attacker or a retry storm may be happening. **Fail-closed** turns a limiter outage into a full API outage: the protective component becomes the single point of failure. The usual best answer is a third option: a **local fallback**, where each gateway enforces a conservative per-node limit (the global limit divided by the number of gateways) from its own memory until the store returns.

### Hands-on: three policies during a store outage

The simulation runs 10 seconds of traffic through 10 gateways. The store is down for seconds 3 to 6. Fifty normal users send 4 requests per second each; one abusive key sends 600 per second. Each key may send 100 per second, and the backend degrades above 500 requests per second.

```js title="fail-modes.js"
// 10 seconds of traffic through 10 gateway nodes. The shared counter store is down
// during seconds 3, 4, 5 and 6. Each key may send 100 requests per second.
// Traffic: 50 normal users at 4 req/s each, plus one abusive key at 600 req/s.
// The backend behind the gateways can serve 500 req/s before it degrades.
const NODES = 10, LIMIT = 100, BACKEND = 500;
const users = [...Array(50)].map((_, i) => ({ key: `u${i}`, rate: 4, abuser: false }));
users.push({ key: 'bot', rate: 600, abuser: true });
const storeDown = (sec) => sec >= 3 && sec <= 6;

function simulate(policy) {
  let legitOk = 0, legitTotal = 0, botOk = 0, peak = 0, overloadedSeconds = 0;
  for (let sec = 0; sec < 10; sec++) {
    let load = 0;
    for (const u of users) {
      let allowed;
      if (!storeDown(sec)) allowed = Math.min(u.rate, LIMIT);           // exact shared count
      else if (policy === 'fail-open') allowed = u.rate;                  // no limit at all
      else if (policy === 'fail-closed') allowed = 0;                     // reject everything
      else {
        // local fallback: each node enforces LIMIT / NODES for the key on its own
        const perNode = u.rate / NODES;                                   // traffic spreads evenly
        allowed = NODES * Math.min(perNode, LIMIT / NODES);
      }
      load += allowed;
      if (u.abuser) botOk += allowed; else { legitOk += allowed; legitTotal += u.rate; }
    }
    peak = Math.max(peak, load);
    if (load > BACKEND) overloadedSeconds++;
  }
  const pct = ((100 * legitOk) / legitTotal).toFixed(0);
  console.log(`${policy.padEnd(15)} legit served ${pct.padStart(3)}%  bot admitted ${String(botOk).padStart(4)}` +
    `  peak backend ${String(peak).padStart(3)} req/s  overloaded ${overloadedSeconds} s`);
}
['fail-open', 'fail-closed', 'local fallback'].forEach(simulate);
```

```output
fail-open       legit served 100%  bot admitted 3000  peak backend 800 req/s  overloaded 4 s
fail-closed     legit served  60%  bot admitted  600  peak backend 300 req/s  overloaded 0 s
local fallback  legit served 100%  bot admitted 1000  peak backend 300 req/s  overloaded 0 s
```

**Fail-open** keeps every legitimate request flowing, but for four seconds the abuser is unlimited, the backend sees 800 requests per second against a capacity of 500, and it is overloaded for the whole outage, which hurts the legitimate users too. **Fail-closed** keeps the backend safe but rejects every request for four seconds: 40% of legitimate traffic is lost, a full outage caused by the limiter. The **local fallback** serves all legitimate traffic and keeps the abuser at its limit, because each node allows 10 per second per key and the abuser's traffic is spread over 10 nodes.

The simulation assumes traffic spreads evenly across nodes. In reality it does not: a client pinned to one node by a long-lived connection is held to a tenth of its limit during the fallback, and a client spread over more nodes than expected gets slightly more. That inaccuracy is the price of independence, and it is acceptable for the minutes an outage lasts.

### Detecting failure without making it worse

The failure mode is only as good as the detection. A store that is down is easy; a store that is **slow** is dangerous. If the limiter waits a default 2-second client timeout on every check, a slow store adds 2 seconds to every request, threads pile up, and the gateway falls over: the limiter has caused the outage it was meant to prevent.

1. **A tight timeout.** The check should time out after a few milliseconds (for example 5-20 ms, a small multiple of the normal p99), not seconds.
2. **A circuit breaker** around the store client ([[d7-circuit-breakers]]). After a burst of timeouts or errors, stop calling the store for a short period and go straight to the fallback; probe occasionally to detect recovery. This prevents every request from paying the timeout.
3. **Per-shard state.** One failed shard should only move the keys on that shard to the fallback, not every key.
4. **A switchable override.** Operators need a runtime flag to force open, closed or local for a policy during an incident, without a deploy.

### Recovery

When the store returns, its counters may be empty (a restarted shard) or stale (a promoted replica that lost recent writes). Both mean clients get a fresh allowance, which can cause a short burst. For token buckets this is bounded by the capacity per key. The circuit breaker's half-open probing also staggers recovery, so all gateways do not return their full load to the store in the same millisecond.

### Make it observable and test it

Record, per policy: checks per second, denials, fallback decisions, store latency and timeout rate, and breaker state. Alert when fallback mode lasts more than a few minutes, because an approximate limiter that is never noticed eventually becomes the permanent one. Test the failure modes on purpose: block the store in a staging environment and check that the gateway's latency barely changes and that each policy behaves as written.

```quiz
Q: An SMS one-time-password endpoint allows 3 codes per phone number per hour, enforced by a shared Redis counter. Each SMS costs money, and fraudsters have previously triggered thousands of SMS messages to premium numbers. Redis becomes unreachable for 10 minutes. Which behaviour is best?
- [ ] Fail open, because availability of the login flow is the top priority
- [ ] Fail closed for the whole API, to be safe
- [x] For this policy, fail closed or fall back to a strict per-gateway limit, while ordinary API policies fall back to approximate local limits
- [ ] Queue the SMS requests until Redis returns, then send them all
> The SMS limit exists to protect money: failing open lets fraudsters run up costs exactly while protection is down. Failing closed for this policy only, or applying a tight local limit, keeps the cost bounded, while other policies keep the API available with local fallbacks. Failing closed for the whole API turns a limiter outage into a full outage. Queueing would deliver codes late (after they expire) and then send all of them, including the fraudulent ones.
```

## Scaling and bottlenecks

Put the pieces together and check the design against the estimates.

| Bottleneck | Symptom | Mitigation |
|---|---|---|
| Store operations per second | Shard CPU near 100%, latency rising | More shards; combine policies into one script call per shard; local-plus-sync for high limits |
| Hot key | One shard much busier than the rest | Local counting with sync, or sub-key splitting for that policy |
| Round-trip latency | p99 added latency above budget | Store in the same zone as gateways; connection pooling and pipelining; local decision for cheap policies |
| Key cardinality | Memory grows with distinct IPs during a scan or attack | Short expiry on idle keys; aggregate IPv6 by prefix (for example /64) since one user controls many addresses |
| Policy evaluation | CPU spent matching routes and building keys | Precompile policy matchers; cache policies in-process |
| Gateway restarts | Local buckets reset, briefly allowing extra | Bound by capacity; acceptable |

A practical evolution, which is also a good interview narrative:

1. **In-process fixed window per server.** Fine for one server; breaks with many because the effective limit is multiplied by the server count.
2. **Shared counters with `INCR` and expiry.** Correct across servers; suffers boundary bursts and the expiry race unless scripted.
3. **Token bucket in an atomic script, per-policy failure modes, `429` with headers.** The main design of this lesson.
4. **Local-plus-sync for hot and global limits, per-region budgets, an abuse pipeline consuming denial events.** What very large APIs run.

## Failure walkthroughs

### One counter shard fails

1. The shard's primary stops responding. Checks for keys on it time out after 10 ms.
2. Within a second, each gateway's breaker for that shard opens; checks for those keys go straight to the local fallback (per-node limits).
3. Clients on other shards are unaffected. Clients on the failed shard see slightly less accurate limits and no added latency.
4. The replica is promoted after the failure detector's timeout (seconds). It may be missing the last few milliseconds of updates, so some keys get a little extra allowance.
5. Breakers half-open, probe the new primary, and close. Fallback rate drops to zero; the alert clears.

### A client sends a burst of 5,000 requests in one second against a limit of 100

1. Requests spread over 40 gateways. Each gateway's script call for the key reaches the same shard.
2. The shard serialises the scripts. The first 100 (plus any stored burst capacity) are admitted; the rest get `allowed = 0` with a `retry_ms`.
3. Gateways return `429` with `Retry-After`. The shard handled 5,000 small script calls that second, a small fraction of its capacity.
4. If the client honours `Retry-After`, the burst stops. If it ignores it and retries in a tight loop, its requests keep hitting the same key; consider a second, longer-window penalty policy (for example, block for 5 minutes after 10,000 denials) enforced at the edge so the gateway stops paying even for rejections.

### The policy store is unreachable

Policies are cached in every gateway and pushed on change, so nothing happens to traffic. New policy changes are delayed until it returns. A gateway that restarts during the outage must have a policy snapshot (on disk or bundled in its config) or it starts with no limits; this is why policy caches should be persisted locally.

### A misconfigured policy sets every limit to 0

Every request is rejected within seconds of the push: a self-inflicted outage. Defences: validate policies on write (reject a limit of 0 on a default policy), roll out policy changes gradually (one gateway, then 10%, then all), watch denial rate after each step, and keep a one-click revert.

## Trade-offs and alternatives

| Decision | Option A | Option B | Latency | Accuracy | Cost and complexity | Failure behaviour | Choose A when... |
|---|---|---|---|---|---|---|---|
| Where state lives | Shared store, check per request | Local counting with periodic sync | A adds a round trip; B adds none | A exact; B over by about nodes × rate × interval | A: store sized for every request; B: fewer store calls, more code | A depends on store per request; B degrades gracefully | Limits are low and must be exact (security, money) |
| Algorithm | Token bucket | Sliding window counter | Same | Both good; bucket allows bursts by design | Similar | Same | Clients are bursty and you want cost-weighted requests |
| Failure mode | Fail open (with local fallback) | Fail closed | Both fast if timeouts are tight | Open is approximate; closed is strict | Similar | Open keeps API up; closed keeps limit exact | The limit protects fairness or capacity, not money or security |
| Placement | Gateway | In each service | Same | Service knows true cost | Gateway is one implementation; services need many | Gateway is a shared critical component | The limit is per client and cost can be estimated from the route |
| Multi-region | Independent regional limits | Split budgets with rebalancing | Both local | A allows up to regions × limit; B close to exact | B needs a rebalancing channel | Both survive region isolation | Clients are pinned to one region |

**Alternatives to building it.** Many API gateways and proxies have rate limiting built in: Envoy provides a local token-bucket filter and a global mode that calls an external rate-limit service; NGINX's `limit_req` module implements a leaky bucket; managed API gateways in the major clouds offer per-key throttling with token-bucket semantics. Use them when their identity model and policies fit; build your own when you need cost-weighted limits, per-tenant plan logic or custom failure modes. Rate limiting is also not the only overload defence: load shedding, bounded queues and adaptive concurrency limits ([[d7-overload-control]]) protect the server whatever the clients do, while rate limits protect clients from each other.

## In real systems

- **Public APIs publish their limits.** GitHub's REST API returns headers with the limit, remaining requests, the reset time and requests used, and documents a separate "secondary" limit for bursts of expensive calls. Stripe has written publicly about combining a request rate limiter (token bucket in Redis) with a concurrency limiter and load shedding by request priority.
- **Edge networks** use rate limiting by IP and path to absorb floods before they reach origin servers, and have published analyses of the sliding window counter's accuracy on real traffic.
- **Service meshes** put a limiter in every sidecar, often with a local token bucket per pod and an optional global service backed by Redis for cross-pod limits.
- **Login and OTP endpoints** combine several limits: per account, per IP, per device fingerprint, and a global ceiling, because attackers rotate whichever identity is limited.

Details like exact header names and limits change over time; check each provider's current documentation rather than relying on a snapshot.

## Common mistakes

1. **Counting per server and calling it a limit.** The effective limit becomes server count × limit, and it changes whenever autoscaling adds servers. Use shared or synchronised state, or divide explicitly and accept the unfairness.
2. **Read-then-write against the store.** Concurrent requests all see room. Use `INCR` or a script.
3. **Separate `INCR` and `EXPIRE`.** A crash between them leaves a key that never expires and a user blocked forever. Do both in one script.
4. **Trusting a client-supplied identity.** Limiting by an `X-User-Id` header lets an attacker rotate it. Derive identity from authentication; for IP limits, read the client IP only from your own proxy's header, not from whatever `X-Forwarded-For` the client sent.
5. **Limiting by IP for everything.** Thousands of users share an IP behind a corporate or mobile carrier NAT, so they get throttled together. Use authenticated identities where possible and keep IP limits generous.
6. **No timeout on the store call.** A slow store makes every request slow. Use a few-millisecond timeout and a circuit breaker.
7. **Fail-closed by default.** The limiter becomes a single point of failure for the whole API. Choose per policy.
8. **Rejecting without `Retry-After`.** Clients guess, usually by retrying immediately, which multiplies load.
9. **Using the gateway's clock in the bucket.** Skewed gateways disagree; use the store's clock in the script and guard against it going backwards.

## Interview perspective

### A 45-minute walkthrough

| Time | Phase | What to say and draw |
|---|---|---|
| 0-5 min | Clarify | Who is limited (key, user, tenant, IP)? Which limits (per second, per day)? Hard or soft? Single region or global? What happens on rejection (reject, queue, degrade)? Scale: requests per second, number of clients |
| 5-10 min | Requirements and estimates | Functional list; non-functional table with latency budget and "limiter must not cause outages". 50k RPS × 2 policies = 100k checks/s; token bucket memory is small; store ops and round-trip latency are the constraints |
| 10-15 min | API and data model | Internal check API with descriptors and cost; client-facing `429`, `Retry-After`, limit headers. Policy table vs counter keys with expiry and hash tags |
| 15-22 min | High-level design | Diagram: limiter library in gateway, sharded store, pushed policies, event stream. Walk one request |
| 22-35 min | Deep dives | Algorithms with their burst behaviour and your choice; atomicity (the race, the script); hot keys and local-plus-sync with its error bound |
| 35-42 min | Failure and scale | Store slow or down: timeouts, breaker, per-policy fail-open/closed/local. Multi-region budgets. Policy misconfiguration |
| 42-45 min | Wrap up | Trade-offs chosen, what you would monitor, how the design would evolve |

### Questions and follow-ups

- **"Token bucket or sliding window?"** A strong answer names what each allows: a token bucket allows a burst of up to its capacity, then the steady rate; a sliding window counter approximates "at most L in any window". Pick by client behaviour and by whether bursts hurt the backend.
- **"How do you make it work across 100 servers?"** Shared counters with atomic operations, and the cost of a round trip per check; then local-plus-sync for high limits, with the error bound.
- **"What if Redis goes down?"** Per-policy failure mode, tight timeout, circuit breaker, local fallback, and alerting. Mention that the limiter must not become a single point of failure.
- **"How would you limit by cost?"** Charge tokens by estimated cost, and reconcile with actual cost afterwards if it is only known at the end (charge the difference to the bucket, allowing it to go negative so the client waits longer next time).
- **"Global limits across regions?"** Approximate on purpose; split budgets or reconciliation; never a cross-region call per request.
- **"How do you rate limit WebSocket or streaming traffic?"** Limit connection attempts per identity at connect time, then messages per connection inside the server holding the connection, where the state is local by nature.

**Strong signals:** naming the boundary burst, the read-then-write race and the `INCR`/`EXPIRE` gap; giving numbers for store load and latency; choosing failure modes per policy with reasons; returning `429` with `Retry-After`. **Common mistakes that cost candidates:** drawing a limiter service with no discussion of where its state is; proposing a database row update per request; ignoring the limiter's own failure; claiming exact global limits across regions.

```quiz
Q: Estimate the store load. An API peaks at 80,000 requests per second. Each request is checked against a per-key limit and a per-tenant limit, which live on different shards, and 10% of requests also hit a per-route limit for expensive endpoints. How many store calls per second does the limiter make at peak, if each policy check is one call?
- [ ] 80,000
- [ ] 160,000
- [x] 168,000
- [ ] 240,000
> Every request makes two calls (key and tenant): 80,000 × 2 = 160,000. One in ten makes a third: 80,000 × 0.1 = 8,000. Total 168,000 calls per second. 240,000 assumes every request hits all three policies. If the per-key and per-route keys shared a hash tag, those two could be combined into one script call, which is a useful optimisation to mention.
```

## Practice

### Easy: pick the algorithm

For each policy, choose an algorithm and its parameters: (a) a free plan allows 10,000 API calls per day; (b) a search API allows 20 requests per second per key, and clients' dashboards fire 15 requests at once on page load; (c) password reset emails, at most 3 per hour per account; (d) an outbound integration must never send more than 50 requests per second to a partner's API, which returns errors above that.

> [!HINT] Hint
> Ask for each case: does a burst matter, does exactness matter, and should excess requests wait or be refused?

**Solution.** (a) Fixed window per day, one counter per key with a one-day expiry; a boundary burst of two days' worth in a few minutes is unlikely to matter, and if it does, a sliding window counter fixes it cheaply. (b) Token bucket with refill 20 per second and capacity around 30-40, so a 15-request page load passes in one burst while the long-run rate stays 20. (c) Sliding log (at most 3 timestamps per account): exact, tiny state, and it is a security-sensitive limit. (d) Leaky bucket as a queue (a shaper) with output 50 per second, maybe slightly below to leave margin: the goal is to delay outgoing requests to a smooth rate, not to reject your own work.

### Medium: size the store and the sync interval

A platform serves 200,000 requests per second through 50 gateways. Each request checks a per-user limit (100 per second) and a per-tenant limit. The largest tenant sends 40,000 requests per second against a limit of 50,000. Redis shards should run under 50,000 script calls per second each. (1) How many shards for per-request checks? (2) The largest tenant's key is hot; if you move tenant limits to local counting with periodic sync, how short must the sync interval be to keep over-admission under 2% of the limit?

> [!HINT] Hint
> Over-admission is about nodes × per-node rate × interval, and the per-node rate of the tenant is its traffic divided by the number of gateways.

**Solution.**

1. Per-request checks: 200,000 × 2 = 400,000 calls per second. At 50,000 per shard, that is 8 shards; with headroom for growth and failover, 10-12. If tenant limits move to local-plus-sync (part 2), per-request calls drop to 200,000 and 4-6 shards suffice, plus a small sync load.
2. The hot key: 40,000 requests per second all land on one shard, nearly its whole budget. With local-plus-sync, each gateway sees 40,000 / 50 = 800 per second of that tenant. Over-admission ≈ 50 × 800 × interval. 2% of 50,000 = 1,000, so 40,000 × interval ≤ 1,000, interval ≤ 25 ms. A 20 ms sync meets it. Sync load: 50 gateways × 50 syncs per second = 2,500 calls per second if batched per gateway, trivial. Overshoot only happens in the interval where the tenant crosses its limit, and the bound depends on how much traffic arrives in one interval, so it holds however long the tenant stays over the limit.

### Hard: design limits for an AI inference API

An inference API charges by tokens generated. Plans allow a number of requests per minute and a number of tokens per minute. A request's token count is known only after the response finishes, and responses stream for up to 60 seconds. There are three regions; large customers use all three. Requests are expensive (GPU time), so overload hurts. Design the limiting.

> [!HINT] Hint
> Separate what you can check before the request (request count, an estimate of tokens, concurrency) from what you learn afterwards (actual tokens), and decide how to reconcile. Think about which limits must be strict and which can be approximate across regions.

**Solution.**

1. **Three policies per key:** requests per minute (token bucket, refill = limit / 60 per second, capacity a few seconds' worth); tokens per minute (token bucket in units of tokens); and **concurrent requests** (a counter incremented at start and decremented at end, with a lease expiry so crashed servers do not leak slots). Concurrency matters because a long streaming request holds a GPU for a minute.
2. **Charge tokens in two steps.** Before the request, reserve an estimate: prompt tokens (known) plus the request's `max_tokens` or a typical output length. After it finishes, charge the difference (actual − estimate), which may be negative (a refund) or positive. Allow the bucket to go negative after the fact, so a client that under-estimated waits longer before its next request. Use a script so reserve and adjust are atomic per key.
3. **Regions.** Split each customer's per-minute budgets across regions by recent traffic share, rebalanced every few seconds; accept a few percent of error. Concurrency limits are per region (GPU capacity is regional anyway).
4. **Failure modes.** Request and token limits fall back to local per-node budgets (fairness). Because GPU overload is the real danger, also run an adaptive admission limit in front of the inference servers that sheds by plan priority regardless of the limiter's state; that protection does not depend on the counter store at all.
5. **Client contract.** `429` with `Retry-After` and headers for remaining requests and tokens; document that token limits are enforced after the fact, so a large response can push the remaining budget negative.
6. **Numbers.** If 5,000 requests per second arrive globally, each with a reserve, an adjust and a concurrency increment and decrement, that is 4 store calls per request, 20,000 per second, spread across three regions: small. The expensive part is the GPUs, which is why admission control is a separate layer.

## Quick revision {#quick-revision}

- A rate limiter counts recent requests per identity (key, user, tenant, IP) and rejects those over the allowance with `429` and `Retry-After`.
- Requirements tension: one shared count for accuracy versus local decisions for latency and availability.
- Estimates: checks per second = requests × policies; token bucket memory is about 100 B per active key; the constraints are store operations, hot keys and round-trip latency.
- Fixed window: one counter, boundary burst up to 2L. Sliding log: exact, L timestamps. Sliding counter: two counters, weighted estimate, small error. Token bucket: capacity C and refill R, admits at most C + R × T in T. Leaky bucket: as a queue it smooths output; as a meter (GCRA) it equals a token bucket with one timestamp.
- Read-then-write counters lose updates under concurrency; use `INCR` or a Lua script, which the store runs atomically.
- Put `INCR` and `EXPIRE` in one script, or a crash leaves a key that never expires.
- Use the store's clock in scripts and guard against it going backwards.
- Hot keys: local counting with periodic sync; overshoot ≈ nodes × per-node rate × interval. Or split keys.
- Multi-region: approximate on purpose with split budgets or reconciliation.
- Failure mode per policy: open with local fallback for fairness and capacity; closed or strict local for security and money. Tight timeouts plus a circuit breaker so a slow store does not slow every request.

## Key takeaways {#key-takeaways}

- The hard part of a distributed rate limiter is not the algorithm but the shared state: making the count correct under concurrency without paying too much latency per request.
- Choose the algorithm from client behaviour: token bucket for bursty API clients, sliding log for small exact security limits, fixed windows for long quotas, a leaky-bucket queue to protect a fragile downstream.
- Atomic operations inside the store, not locks in the gateways, are what make shared counters correct.
- Exactness is a dial: local counting with periodic sync trades a bounded, calculable overshoot for far fewer store calls, and multi-region limits are always approximate.
- The limiter must never become the outage: decide fail-open, fail-closed or local fallback per policy, enforce tight timeouts, and test the failure on purpose.
- Clear `429` responses with `Retry-After` and limit headers turn rejections into well-behaved client backoff instead of retry storms.
