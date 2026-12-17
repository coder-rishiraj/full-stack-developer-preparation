---
summary: Latency is how long one request takes and throughput is how many requests a system finishes per second. This lesson teaches how to measure both properly with percentiles, how concurrency, utilisation and queueing tie them together through Little's law, why systems fall apart as they approach full load, and the three biggest levers for speed — keeping data in faster memory, batching work and cutting round trips.
difficulty: intermediate
minutes: 95
objectives:
  - Explain latency, throughput, concurrency and utilisation and compute any one from the others with Little's law
  - Read and compute p50, p95 and p99 latency, and explain why fan-out makes tail latency the common case
  - Predict how queueing delay grows with utilisation and choose a safe utilisation target for a service
  - Compare memory tiers by latency and decide when spending memory on a cache or precomputation buys enough speed
  - Design a latency budget for a request and cut it with batching, compression and fewer round trips
---

## Introduction

A user taps "Buy" and waits. How long they wait is **latency**. Meanwhile, thousands of other users are tapping too, and how many of those taps the system can finish every second is **throughput**. Almost every performance question in system design is about one of these two numbers, and about the tension between them: a system pushed to finish more work per second usually makes each piece of work wait longer.

This lesson is the toolkit for reasoning about speed before anything is built. You will learn to describe latency honestly (with percentiles, not averages), to connect latency, throughput and the number of requests in flight with one formula that is always true, to predict the point at which a busy system stops coping, and to recognise the handful of techniques — faster memory tiers, batching, compression and fewer round trips — that produce most real speed-ups.

It builds directly on [[d4-design-goals]], which introduced performance as one of the four qualities a design is judged on, and on the requirement numbers from [[d4-non-functional-requirements]]. Later lessons lean on it constantly: load balancing ([[d4-load-balancing]]) is about keeping utilisation even, caching ([[d5-caching]]) is the memory-versus-latency trade made concrete, and overload protection ([[d7-backpressure]], [[d7-load-shedding]]) exists because of the queueing behaviour you will simulate here.

## Before you start

- **Components and data flow** — you should be able to trace a request through a load balancer, an app server, a cache and a database. See [[d4-components-data-flow]].
- **Non-functional requirements and SLOs** — know that a latency target such as "p99 under 300 ms" is a requirement. See [[d4-non-functional-requirements]].
- **Basic arithmetic with powers of ten** — milliseconds (ms, 10⁻³ s), microseconds (µs, 10⁻⁶ s) and nanoseconds (ns, 10⁻⁹ s). [[d8-order-of-magnitude]] has practice.
- No queueing theory or statistics is assumed; every formula is introduced and tested with a simulation.

## The intuition: a coffee counter

Picture a coffee counter with two baristas. A drink takes about two minutes to make. On a quiet morning you walk in, order, and get your coffee two minutes later: your latency is the **service time**, the time the work itself takes. The counter's throughput is at most one drink per minute (two baristas, two minutes each).

At 8:30 a.m. a train arrives and twenty people walk in at once. The baristas do not work any faster — each drink still takes two minutes — but you now wait behind eighteen people. Your latency is two minutes of making plus eighteen minutes of **waiting**. Nothing about the coffee machine changed; the waiting came entirely from the queue.

Three lessons are hidden in that scene. First, latency has two parts, doing and waiting, and under load the waiting part dominates. Second, the number of people in the shop, the rate at which they are served and the time each spends inside are locked together: if drinks come out at one a minute and twenty people are inside, the last one will be there about twenty minutes. That is Little's law, coming up below. Third, the counter feels fine at 50% busy and terrible at 95% busy, even though 95% is "only" twice as busy — because arrivals are bunchy, and bunches build queues that a nearly full counter never clears.

The analogy stops in one place. Coffee customers who wait too long leave. Computer requests usually do not: they sit in buffers and queues, holding memory and threads, and their senders often *retry*, adding more arrivals at the worst moment. Computers need explicit timeouts and limits to behave as sensibly as impatient humans.

## Latency, throughput and the performance budget

**Latency** is the time from when a request is sent to when its response arrives. Strictly, some authors use **response time** for what the client sees (including network and queueing) and reserve "latency" for the time a request spends waiting to be handled; in everyday system design the words are used interchangeably, and this track uses latency for the client-visible time unless it says otherwise. What matters is to say *where* you measure: at the client, at the load balancer, or inside one service.

**Throughput** is the number of operations completed per unit of time — requests per second (often written QPS, queries per second, or RPS), messages per second, or bytes per second. Throughput in bytes is not the same as **bandwidth**: bandwidth is the capacity of a link (a 10 gigabit per second network card), throughput is how much actually flows through it.

The two are related but independent. A satellite link can move a lot of data per second (good throughput) while every round trip takes 600 ms (poor latency). A single fast server can answer one request in 1 ms but only 2,000 of them per second. Improving one does not automatically improve the other, and the techniques often pull in opposite directions: batching, as you will see, raises throughput by making some requests wait longer.

### Where the time goes

Every request's latency is a sum of pieces, and naming them is the first step of any performance investigation:

- **Network time** — propagation (limited by the speed of light in fibre, roughly 200 km per millisecond), plus time to transmit the bytes, plus handshakes.
- **Waiting time** — time spent in queues: the accept queue of a server, a thread pool's queue, a database connection pool, a lock.
- **Service time** — the CPU, disk and memory work the request actually needs.
- **Downstream time** — calls to other services, each with their own network, waiting and service time.

### A latency budget

A **latency budget** splits a latency target across the steps of a request, so every team knows how much time it may spend. Suppose a product page must render in under 300 ms at the p99 (the slowest 1% may be slower; percentiles are explained in the next section). The server-side request looks like this:

```mermaid title="A product page request and its budget"
sequenceDiagram
    participant C as Client
    participant LB as Load balancer
    participant P as Page service
    participant Pr as Product DB
    participant R as Reviews
    participant I as Inventory
    C->>LB: GET /product/42 (network ~40 ms)
    LB->>P: forward (~1 ms)
    P->>Pr: product row (budget 20 ms)
    Pr-->>P: row
    par in parallel
        P->>R: top reviews (budget 60 ms)
        P->>I: stock level (budget 40 ms)
    end
    R-->>P: reviews
    I-->>P: stock
    P-->>C: HTML (render ~15 ms, network ~40 ms)
```

What to notice: sequential steps add up, but parallel steps cost only as much as the slowest of them. The budget is 40 (network in) + 1 + 20 + max(60, 40) + 15 + 40 (network out) = 176 ms of planned time, leaving about 120 ms of headroom for retries, slow moments and growth. If the reviews call is made *after* the stock call instead of alongside it, the same work costs 216 ms — a 40 ms loss from ordering alone.

Budgets turn a vague goal ("make it fast") into decisions: the reviews team knows they must answer within 60 ms at the p99, so they may need a cache, and the page service knows it must give up on reviews after, say, 80 ms rather than wait. That second decision — a timeout tied to the budget — is taught in [[d7-timeouts-deadlines]].

## p50, p95, p99 & tail latency {#d4-latency-percentiles}

A **latency percentile** answers the question "how long did the slowest X% of requests take?". The **p50** (the median) is the time that half of requests beat; the **p95** is the time 95% beat; the **p99** is the time 99% beat, so 1 request in 100 is slower. **Tail latency** is the name for the high percentiles — p99, p99.9 and beyond — where the slowest requests live. Percentiles exist because latency is not one number but a distribution, and the average of that distribution describes almost nobody's experience.

### Why the average misleads

Imagine ten requests that take 10, 10, 11, 11, 12, 12, 12, 13, 14 and 900 ms. The mean is 100.5 ms — a time that *no request actually took*. Nine users waited about 12 ms; one waited almost a second. The p50 (12 ms) describes the typical user well, and the maximum describes the unlucky one; the mean describes neither. Real latency distributions are almost always shaped like this: a tight bulk of normal requests and a long right tail of slow ones caused by garbage-collection pauses, cache misses, lock waits, packet loss and retransmissions, or a busy neighbour on the same machine.

To compute a percentile from raw samples, sort them and take the value at rank ⌈p × n⌉ (the **nearest-rank** method): for 1,000 samples the p99 is the 990th smallest. Monitoring systems usually do not keep every sample; they use histograms with fixed buckets or compact sketches (such as HdrHistogram or t-digest) that estimate percentiles within a small error.

### Why the tail matters more than it seems

It is tempting to shrug at the p99: "only 1% of requests". Three facts make that shrug expensive.

- **Heavy users hit the tail most.** The customers with the biggest carts, the most data or the most followers often have the slowest requests — and they are frequently the most valuable.
- **One user makes many requests.** A session of 100 page views at a 1% slow rate will very likely include a slow one.
- **Fan-out turns the tail into the typical case.** When one user request calls many backends in parallel and must wait for all of them, it is as slow as the *slowest* call. If each call is slow 1% of the time, a request that fans out to 100 calls is slow with probability 1 − 0.99¹⁰⁰ ≈ 63%. This effect, called **tail latency amplification**, was made famous by Jeffrey Dean and Luiz Barroso's 2013 article "The Tail at Scale", and it is why large systems care about p99.9 inside individual services.

### Hands-on: measure percentiles and watch fan-out amplify the tail

The program below simulates a backend call that takes 10–20 ms normally and 100–300 ms 2% of the time. It reports percentiles for single calls, then for pages that fan out to 5, 20 and 100 parallel calls and must wait for the slowest. The last line shows a common reporting mistake. The random numbers are seeded, so the output is the same on every run.

```js title="percentiles.js"
// Latency percentiles from 10,000 simulated requests, then fan-out.
function mulberry32(seed) {
  return function () {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = mulberry32(7);

// One backend call: usually 10-20 ms; 1 in 50 hits a slow path (GC pause,
// cold cache, lock wait) and takes 100-300 ms.
function callMs() {
  return rand() < 0.02 ? 100 + rand() * 200 : 10 + rand() * 10;
}

// Nearest-rank percentile: the smallest value that p of the samples do not exceed.
function percentile(sorted, p) {
  return sorted[Math.ceil(p * sorted.length) - 1];
}
function summary(label, samples) {
  const s = [...samples].sort((a, b) => a - b);
  const mean = s.reduce((a, b) => a + b, 0) / s.length;
  const f = (x) => x.toFixed(1).padStart(6);
  console.log(`${label} mean ${f(mean)}  p50 ${f(percentile(s, 0.5))}  ` +
    `p95 ${f(percentile(s, 0.95))}  p99 ${f(percentile(s, 0.99))}  ` +
    `max ${f(s[s.length - 1])}`);
}

const N = 10_000;
const single = Array.from({ length: N }, callMs);
summary('1 call per request  ', single);

// A page that calls k backends in parallel waits for the slowest one.
for (const k of [5, 20, 100]) {
  const pages = [];
  for (let i = 0; i < N; i++) {
    let slowest = 0;
    for (let j = 0; j < k; j++) slowest = Math.max(slowest, callMs());
    pages.push(slowest);
  }
  const slowShare = pages.filter((ms) => ms >= 100).length / N;
  summary(`fan-out to ${String(k).padStart(3)} calls`, pages);
  console.log(`   pages that waited >= 100 ms: ${(slowShare * 100).toFixed(1)}%` +
    `  (theory 1 - 0.98^${k} = ${((1 - 0.98 ** k) * 100).toFixed(1)}%)`);
}

// Averaging percentiles is wrong: two servers with very different loads.
const busy = Array.from({ length: 9_000 }, () => 10 + rand() * 10);
const quiet = Array.from({ length: 1_000 }, () => 200 + rand() * 50);
const p99 = (xs) => percentile([...xs].sort((a, b) => a - b), 0.99);
console.log(`server A p99 ${p99(busy).toFixed(1)}, server B p99 ${p99(quiet).toFixed(1)}, ` +
  `average of the two ${((p99(busy) + p99(quiet)) / 2).toFixed(1)}, ` +
  `true p99 of all traffic ${p99(busy.concat(quiet)).toFixed(1)}`);
```

```output
1 call per request   mean   19.0  p50   15.1  p95   19.7  p99  197.1  max  298.9
fan-out to   5 calls mean   35.7  p50   18.9  p95  200.2  p99  277.6  max  299.6
   pages that waited >= 100 ms: 9.6%  (theory 1 - 0.98^5 = 9.6%)
fan-out to  20 calls mean   83.2  p50   19.9  p95  274.9  p99  295.0  max  300.0
   pages that waited >= 100 ms: 33.9%  (theory 1 - 0.98^20 = 33.2%)
fan-out to 100 calls mean  203.1  p50  229.9  p95  294.8  p99  298.9  max  300.0
   pages that waited >= 100 ms: 86.8%  (theory 1 - 0.98^100 = 86.7%)
server A p99 19.9, server B p99 249.0, average of the two 134.4, true p99 of all traffic 245.1
```

Read the output line by line.

- **A single call's p99 is ten times its p50.** The p95 (19.7 ms) looks healthy because only 2% of calls are slow; the p99 (197 ms) lands inside the slow group. Which percentile you put in an SLO decides whether the slow path is visible at all.
- **The mean (19.0 ms) is not where any request lives.** It sits between the fast bulk and the slow tail.
- **Fan-out moves the tail into the middle.** With 100 parallel calls, the *median* page is 230 ms, and 86.8% of pages waited for at least one slow call, matching 1 − 0.98¹⁰⁰. Nothing about the backend changed; only how many calls each page needs.
- **Percentiles cannot be averaged.** Server A's p99 is 19.9 ms and server B's is 249 ms; their average, 134 ms, is meaningless. The true p99 over all traffic is 245 ms, because B's slow requests are 10% of all traffic. To combine percentiles across servers or time windows, merge the underlying histograms, then compute the percentile.

> [!TIP] Try changing it
> Set the slow-path probability in `callMs` from `0.02` to `0.002` and run again. The single-call p99 falls back into the fast range, but the 100-call fan-out still waits for a slow call on about 18% of pages. Fan-out punishes even rare slowness.

### Reducing tail latency

Because the tail comes from rare events, the fixes look different from ordinary optimisation:

- **Fan out less.** Fewer parallel calls per user request means fewer chances to hit a slow one. Precompute or cache combined results ([[d4-memory-vs-latency]]).
- **Hedged requests.** If a call has not answered by about its p95, send the same request to another replica and use whichever answers first. This trims the tail at the price of a few percent of extra load, and it is safe only for idempotent reads ([[d4-idempotency]]).
- **Timeouts with fallbacks.** Give up on an optional call that exceeds its budget and render without it ([[d7-fallbacks]]).
- **Remove the causes.** Large garbage-collection pauses, noisy neighbours, background jobs on serving machines, and queues that let a burst wait for seconds.

### Measuring honestly

Two measurement traps distort percentiles. **Measuring at the wrong place**: a service's own timer misses the time a request waited in a load balancer or the server's accept queue, so client-side percentiles are usually worse than server-side ones. **Coordinated omission** (a term coined by Gil Tene): a load-testing tool that waits for each response before sending the next request quietly sends fewer requests while the system is stalled, so stalls are under-represented in its percentiles. Load tests should send requests on a fixed schedule and measure from the time each request *should* have been sent. [[c13-load-testing]] covers load testing in practice.

```quiz
Q: A search page calls 40 index shards in parallel and waits for all of them. Each shard answers within 50 ms 99% of the time and is slower otherwise, independently. About what fraction of searches wait longer than 50 ms?
- [ ] 1%, because each shard is slow only 1% of the time
- [ ] 40%, because 40 shards × 1%
- [x] About 33%, because 1 − 0.99⁴⁰ ≈ 0.33
- [ ] 99%, because at least one shard is always slow
> A search is fast only if all 40 shards are fast: 0.99⁴⁰ ≈ 0.67, so about a third of searches hit at least one slow shard. "40 × 1%" overcounts because it adds probabilities of overlapping events; it happens to be close for small numbers but reaches 100% at 100 shards, which is impossible. This is tail latency amplification: the per-shard tail becomes a common user experience.
```

## Throughput, concurrency & utilization {#d4-throughput-concurrency}

**Throughput** is the rate at which a system completes work, such as 2,000 requests per second. **Concurrency** is the number of requests in progress at the same moment — being worked on or waiting inside the system. **Utilisation** is the fraction of time a resource (a CPU core, a disk, a thread pool, a database connection) is busy. These three, together with latency, describe how a system behaves under load, and they are tied together by one relationship you will use in almost every design.

### The relationship: concurrency = throughput × latency

If a service completes 2,000 requests per second and each spends 50 ms inside it, then at any moment about 2,000 × 0.05 = **100 requests** are in flight. This is Little's law (stated formally in the next section) and it holds for any stable system, whatever the distribution of arrivals or service times. It answers sizing questions directly:

- **Thread pools.** A blocking service that must handle 2,000 requests/s at 50 ms each needs at least 100 threads busy on average — more for bursts. If the database slows so requests take 500 ms, the same throughput needs 1,000 threads.
- **Connection pools.** If each request holds a database connection for 5 ms and the service does 4,000 requests/s, it needs 4,000 × 0.005 = 20 connections on average.
- **Concurrent users.** A chat server with 2 million connected users, each holding a connection, has a concurrency of 2 million regardless of how few messages flow ([[d8-concurrent-connections]]).

Read the formula the other way and it explains a common surprise. **If concurrency is capped, throughput = concurrency / latency.** A server with 200 threads and 50 ms requests tops out at 4,000 requests/s; if latency rises to 200 ms, its ceiling falls to 1,000 requests/s *with the CPU idle*. Slowness in a dependency reduces your throughput even though your own machine is doing less work.

### Utilisation

Utilisation is busy time divided by total time. A core that spends 600 ms of every second running code is 60% utilised. For a whole service it is roughly arrival rate × service time ÷ number of workers: 1,200 requests/s × 4 ms of CPU each ÷ 8 cores = 0.6. Utilisation cannot exceed 100%, and as it approaches 100% waiting time grows sharply — the subject of the next section. That is why capacity plans aim for a utilisation well below 100% at peak ([[d8-utilization-headroom]]).

### Why adding workers stops helping

If one worker does 100 requests/s, do 32 workers do 3,200? Only if they share nothing. Real workers compete for shared things — a lock, a database row, a connection pool, the memory bus — and sometimes must coordinate with each other. Two well-known models describe the effect:

- **Amdahl's law** — if a fraction of the work is serial (only one worker can do it at a time), the speed-up is capped at 1 ÷ that fraction no matter how many workers you add. With 5% serial work, the cap is 20×.
- **The Universal Scalability Law** (Neil Gunther) adds a second penalty, **coherency**: workers spending time keeping each other's views consistent. With coherency cost, throughput does not merely flatten; past a point it *falls* as you add workers.

The program below evaluates the Universal Scalability Law for three cases and, using Little's law, shows what happens to latency.

```js title="concurrency.js"
// How throughput responds to more concurrency.
// Universal Scalability Law: X(N) = N * X1 / (1 + sigma*(N-1) + kappa*N*(N-1))
//   sigma = contention (waiting for a shared lock, disk or connection pool)
//   kappa = coherency (workers keeping each other's data in sync)
const X1 = 100;                       // one worker completes 100 requests/s
const models = {
  ideal:      { sigma: 0,    kappa: 0 },
  contention: { sigma: 0.05, kappa: 0 },
  both:       { sigma: 0.05, kappa: 0.002 },
};
const X = (n, { sigma, kappa }) => (n * X1) / (1 + sigma * (n - 1) + kappa * n * (n - 1));

console.log('workers' + ['ideal', 'contention', 'both'].map((h) => h.padStart(12)).join('') +
  '   latency (both)');
for (const n of [1, 2, 4, 8, 16, 32, 64, 128]) {
  const row = Object.values(models).map((m) => X(n, m).toFixed(0).padStart(12));
  const latencyMs = (n / X(n, models.both)) * 1000;   // Little's law: W = L / X
  console.log(`${String(n).padStart(7)} ${row.join('')}   ${latencyMs.toFixed(1).padStart(11)} ms`);
}
// Peak of the "both" curve: N* = sqrt((1 - sigma) / kappa)
const { sigma, kappa } = models.both;
console.log(`best concurrency for "both": about ${Math.sqrt((1 - sigma) / kappa).toFixed(0)} workers`);
```

```output
workers       ideal  contention        both   latency (both)
      1          100         100         100          10.0 ms
      2          200         190         190          10.5 ms
      4          400         348         341          11.7 ms
      8          800         593         547          14.6 ms
     16         1600         914         717          22.3 ms
     32         3200        1255         706          45.3 ms
     64         6400        1542         524         122.1 ms
    128        12800        1741         321         398.6 ms
best concurrency for "both": about 22 workers
```

- **"Contention" flattens.** With 5% contention, 128 workers deliver 17× one worker, not 128×. Each doubling buys less.
- **"Both" turns over.** Past about 22 workers, throughput *drops*: at 128 workers it is below what 4 workers achieved. Adding threads to a lock-heavy service can make it slower.
- **Latency climbs with concurrency.** At fixed throughput, more requests in flight means each waits longer (W = N ÷ X). At 128 workers each request takes 399 ms instead of 10 ms.

The practical conclusion: **the right concurrency limit is found by measurement, not set to "as high as possible"**. Load tests that plot throughput against concurrency show the knee; production systems use connection-pool limits, thread-pool limits and adaptive concurrency limits to stay slightly below it.

```quiz
Q: A service has a pool of 50 database connections. Each request holds one connection for 25 ms. What is the most requests per second the service can push through the database, and what happens if a slow query raises the hold time to 250 ms?
- [ ] 50 requests/s, falling to 5 requests/s
- [x] 2,000 requests/s, falling to 200 requests/s
- [ ] 1,250 requests/s, unchanged at 250 ms
- [ ] Unlimited, because connections are reused
> With concurrency capped at 50, throughput = concurrency ÷ time held = 50 ÷ 0.025 s = 2,000 requests/s. At 250 ms per hold, the same 50 connections give 50 ÷ 0.25 = 200 requests/s. Reuse is already accounted for: each connection serves 40 requests a second at 25 ms each. This is why one slow query can starve a whole service even though the database CPU is not busy.
```

## Queueing, saturation & Little's law {#d4-queueing-saturation}

A **queue** forms whenever work arrives faster than it can be served, even briefly. **Saturation** is the state where a resource has more work than it can handle, so work waits — the queue is non-empty most of the time and growing. **Little's law** is the rule that ties queue length, arrival rate and waiting time together. This section explains why queues appear long before a system is "full", and how to see saturation coming.

### Little's law

**Little's law**, proved by John Little in 1961, says that for any system in a steady state:

> L = λ × W — the average number of items in the system equals the average arrival rate times the average time each item spends in the system.

"System" can be anything with a boundary: a whole service, one thread pool's queue, a database, a coffee shop. The law needs no assumptions about the distribution of arrivals or service times; it only needs the system to be stable (on average, as much leaves as arrives). That generality is what makes it so useful in design reviews:

- A queue holds 30,000 messages and consumers drain 500 per second. A new message will wait about 30,000 ÷ 500 = **60 seconds** before it is processed.
- Monitoring shows 120 requests in flight in a service handling 3,000 requests/s. The average time in the service is 120 ÷ 3,000 = **40 ms**, without looking at any latency metric.

### Why queues form below 100% utilisation

If a server can handle 100 requests/s and 80 arrive per second, why is there ever a queue? Because they do not arrive evenly. Arrivals cluster by chance — three in one millisecond, none for the next twenty — and service times vary. During a cluster, requests wait; the server cannot "bank" idle time from the quiet moments to spend later. The busier the server, the less idle time there is to clear each cluster before the next one arrives, and queues compound.

For the simplest mathematical model — random (Poisson) arrivals, random (exponential) service times and one server, called **M/M/1** — the average time in the system is:

> W = S ÷ (1 − ρ), where S is the average service time and ρ is the utilisation.

At 50% utilisation a request takes 2 × S on average; at 90%, 10 × S; at 99%, 100 × S. Real systems differ from the model in detail, but the shape — gentle at first, then a wall — is universal.

### Hands-on: drive a server towards saturation

The program below simulates one server with a 10 ms average service time (capacity 100 requests/s) at five levels of utilisation, 200,000 requests each. For each it reports the mean and p99 time in system, the measured average number of requests in the system (L), λ × W, and the M/M/1 prediction.

```js title="queueing.js"
// One server, one queue. Requests arrive at random (Poisson) and each takes
// a random amount of work (exponential, mean 10 ms). Seeded, so output is fixed.
function mulberry32(seed) {
  return function () {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const exp = (rand, mean) => -mean * Math.log(1 - rand());

const SERVICE_MS = 10;                 // capacity: 100 requests per second
console.log('util  arrivals/s  mean wait+work  p99    L measured  lambda*W  M/M/1 W');
for (const util of [0.5, 0.7, 0.8, 0.9, 0.95]) {
  const rand = mulberry32(2024);
  const lambdaPerMs = util / SERVICE_MS;
  let clock = 0, serverFreeAt = 0;
  const times = [];
  const n = 200_000;
  for (let i = 0; i < n; i++) {
    clock += exp(rand, 1 / lambdaPerMs);           // next arrival
    const start = Math.max(clock, serverFreeAt);   // wait if the server is busy
    serverFreeAt = start + exp(rand, SERVICE_MS);
    times.push(serverFreeAt - clock);              // time in system
  }
  // L = average number in the system = total time spent by all requests / elapsed time
  const total = times.reduce((a, b) => a + b, 0);
  const L = total / serverFreeAt;
  const W = total / n;
  const lambda = n / clock;                        // measured arrival rate per ms
  times.sort((a, b) => a - b);
  const p99 = times[Math.ceil(0.99 * n) - 1];
  const theory = SERVICE_MS / (1 - util);
  console.log(`${util.toFixed(2)}  ${(lambda * 1000).toFixed(1).padStart(9)}  ` +
    `${W.toFixed(1).padStart(10)} ms  ${p99.toFixed(0).padStart(4)} ms  ` +
    `${L.toFixed(2).padStart(8)}  ${(lambda * W).toFixed(2).padStart(8)}  ` +
    `${theory.toFixed(1).padStart(6)} ms`);
}
```

```output
util  arrivals/s  mean wait+work  p99    L measured  lambda*W  M/M/1 W
0.50       49.9        19.8 ms    92 ms      0.99      0.99    20.0 ms
0.70       69.9        32.9 ms   152 ms      2.30      2.30    33.3 ms
0.80       79.9        48.7 ms   227 ms      3.89      3.89    50.0 ms
0.90       89.9        93.3 ms   415 ms      8.39      8.39   100.0 ms
0.95       94.9       176.9 ms   914 ms     16.79     16.79   200.0 ms
```

- **The wall is real.** Going from 50% to 95% busy — less than doubling the load — multiplies mean latency by 9 and p99 by 10. The p99 at 95% utilisation is almost a second for work that averages 10 ms.
- **The model predicts the simulation well.** The measured means sit close to S ÷ (1 − ρ); the gap at 95% is sampling noise from a run that is long but not infinite, and it shrinks with more requests.
- **L and λ × W agree exactly.** Over a long window, Little's law is an accounting identity: total time spent by all requests ÷ elapsed time is both the average number present and the arrival rate times the average time. That is why you can trust it on any system.

### Saturation and headroom

The practical rule that follows: **do not plan to run a latency-sensitive resource near 100% utilisation**. Capacity planners commonly target a peak utilisation somewhere around 50–70% for interactive services (the exact figure depends on how bursty traffic is and how strict the latency target is), and accept higher utilisation for batch work where waiting is fine ([[d8-utilization-headroom]]).

To spot saturation in a running system, look beyond CPU percentage. A useful checklist is the **USE method** (Brendan Gregg): for each resource, check **Utilisation** (how busy), **Saturation** (how much work is waiting — queue lengths, run-queue length, pending connections) and **Errors**. Saturation signals appear before utilisation hits 100% on average, because averages over a minute hide the bursts that build queues.

### What to do when a queue grows without bound

When arrivals exceed capacity for long, no queue is big enough; a bigger buffer only means longer waits and more memory. The responses, each taught later, are:

- **Add capacity** — more servers, if the bottleneck is one you can scale ([[d4-horizontal-vs-vertical]]).
- **Bound the queue** and reject work beyond it quickly, so the work you accept still meets its deadline ([[d7-bounded-queues]]).
- **Push back on producers** so they slow down instead of piling up ([[d7-backpressure]]).
- **Shed the least important load first** ([[d7-load-shedding]], [[d7-priority-fairness]]).

```quiz
Q: A worker pool processes image thumbnails. Jobs arrive at 40 per second and the queue dashboard shows an average of 1,200 jobs waiting or in progress. Users complain that thumbnails appear "about half a minute" after upload. Is the dashboard consistent with the complaint?
- [ ] No — 1,200 jobs at 40 per second means a 3-second wait
- [x] Yes — by Little's law the average time in the system is 1,200 ÷ 40 = 30 seconds
- [ ] No — Little's law only applies to queues with constant arrival rates
- [ ] Cannot tell without knowing the service time distribution
> W = L ÷ λ = 1,200 ÷ 40 per second = 30 s, which matches. Little's law holds for any stable system regardless of how arrivals or service times are distributed, so no distribution is needed. Cutting the wait means either more throughput (more workers) or fewer jobs in the system; a 3-second wait would need about 120 jobs in the system.
```

## Memory vs latency {#d4-memory-vs-latency}

**Memory versus latency** is the trade-off between how much fast storage a system spends and how quickly it can answer. It has two halves. The first is the **memory hierarchy**: each tier — CPU cache, main memory, solid-state drive, network, another continent — is roughly 10 to 1,000 times slower than the one above it, so *where* data sits sets the floor on how fast you can read it. The second is the design move that follows: **spend memory to buy latency**, by keeping copies of data, indexes or precomputed answers in a faster tier.

### The latency ladder

These are approximate orders of magnitude for current server hardware. They change with each hardware generation, and the exact figures matter less than the gaps between rows.

| Operation | Rough time | Relative to a memory read |
|---|---|---|
| CPU L1 cache read | ~1 ns | 0.01× |
| Main memory (DRAM) read | ~100 ns | 1× |
| Read 1 MB sequentially from memory | ~10–50 µs | ~100–500× |
| Random read from an NVMe solid-state drive | ~20–100 µs | ~200–1,000× |
| Round trip within one data centre or cloud zone | ~0.1–0.5 ms | ~1,000–5,000× |
| Read from an in-memory cache server (one round trip) | ~0.5–1 ms | ~5,000–10,000× |
| Disk seek on a spinning hard drive | ~5–10 ms | ~50,000–100,000× |
| Round trip between continents (Europe–US East) | ~70–100 ms | ~1,000,000× |

Two observations drive design. First, **a network hop to a cache server costs far more than the memory read it delivers**; the speed of a remote cache comes from avoiding a slower database query, not from memory being fast. An in-process cache (inside the application's own memory) skips the hop entirely, at the cost of one copy per server and harder invalidation ([[d5-local-distributed-cache]]). Second, **distance is a hard floor**. Light in fibre covers about 200 km per millisecond, so London to New York (about 5,600 km) costs at least about 28 ms one way and 56 ms round trip before any processing. The only fix is to put data closer to users ([[d5-cdn]], [[d7-multi-region]]).

### Spending memory to buy latency

Many classic techniques are the same trade wearing different clothes:

| Technique | Memory spent on | Latency bought |
|---|---|---|
| Cache | Copies of hot data in memory | Skips a database query or remote call |
| Database index | A sorted structure next to the table | Turns a full scan into a few page reads ([[d5-secondary-indexes]]) |
| Precomputation / materialised view | Stored results of an expensive query | Read becomes a lookup ([[d5-cdc-materialized-views]]) |
| Denormalisation | Duplicate fields in several rows | Skips a join ([[d5-normalization-denormalization]]) |
| Fan-out on write (timelines) | One copy of each post per follower | Feed read becomes one lookup |
| Connection and thread pools | Idle connections held open | Skips setup handshakes |

Each one also buys a cost besides memory: copies must be kept up to date, so they can be **stale**, and writes get slower or more complex. The memory-for-latency trade is never only about memory.

The effective latency of a cached read follows a simple formula. With hit ratio h, cache time c and miss time m:

> average latency ≈ c + (1 − h) × m

(the cache is checked every time; misses also pay for the database). The hard part is h, because it depends on how much memory you spend *and* on how skewed the access pattern is.

### Hands-on: how much memory buys how much latency

The program below warms a cache with 200,000 reads and then measures 200,000 more, spread over 200,000 items whose popularity follows a skewed (Zipf-like) curve, typical of real read traffic. It tries least-recently-used (LRU) caches of several sizes and reports memory, hit ratio, mean latency and database load at 20,000 requests per second. Every constant is a stated assumption.

```js title="memory-vs-latency.js"
// Spend memory, buy latency: how big must a cache be, and what does it buy?
function mulberry32(seed) {
  return function () {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
// 200,000 items; popularity follows a Zipf-like law (item k is requested
// in proportion to 1/k^0.9), a common shape for real read traffic.
const ITEMS = 200_000;
const cdf = new Float64Array(ITEMS);
let acc = 0;
for (let k = 0; k < ITEMS; k++) { acc += 1 / Math.pow(k + 1, 0.9); cdf[k] = acc; }
function pick(rand) {
  const target = rand() * acc;
  let lo = 0, hi = ITEMS - 1;
  while (lo < hi) { const mid = (lo + hi) >> 1; if (cdf[mid] < target) lo = mid + 1; else hi = mid; }
  return lo;
}

const ENTRY_KB = 2;          // assumed size of one cached item, with overhead
const CACHE_MS = 0.5;        // network round trip to a cache server in the same zone
const DB_MS = 8;             // indexed read from the database, including the hop

console.log('cache entries  memory    hit ratio  mean latency  db reads/s at 20k req/s');
for (const size of [0, 1_000, 10_000, 50_000, 100_000, 200_000]) {
  const rand = mulberry32(11);
  const lru = new Map();
  let hits = 0;
  const WARMUP = 200_000, REQUESTS = 200_000;     // measure only a warm cache
  for (let i = 0; i < WARMUP + REQUESTS; i++) {
    const key = pick(rand);
    if (size > 0 && lru.has(key)) {
      if (i >= WARMUP) hits++;
      lru.delete(key); lru.set(key, 1);              // refresh recency
    } else if (size > 0) {
      lru.set(key, 1);
      if (lru.size > size) lru.delete(lru.keys().next().value);
    }
  }
  const h = hits / REQUESTS;
  const mean = size ? CACHE_MS + (1 - h) * DB_MS : DB_MS;
  const memMB = (size * ENTRY_KB) / 1024;
  console.log(`${String(size).padStart(13)}  ${memMB.toFixed(0).padStart(5)} MB  ` +
    `${(h * 100).toFixed(1).padStart(8)}%  ${mean.toFixed(2).padStart(9)} ms  ` +
    `${Math.round(20_000 * (1 - h)).toString().padStart(12)}`);
}
```

```output
cache entries  memory    hit ratio  mean latency  db reads/s at 20k req/s
            0      0 MB       0.0%       8.00 ms         20000
         1000      2 MB      30.0%       6.10 ms         13990
        10000     20 MB      53.0%       4.26 ms          9404
        50000     98 MB      75.2%       2.49 ms          4967
       100000    195 MB      83.3%       1.84 ms          3344
       200000    391 MB      83.3%       1.84 ms          3344
```

- **Diminishing returns.** The first 20 MB gets the hit ratio to 53%; ten times that memory (195 MB) adds only 30 more points. The first megabytes hold the most popular items, and each extra megabyte holds less popular ones.
- **Database load falls faster than latency.** At 98 MB the database sees a quarter of the reads. That is often the real reason for a cache: the database could not serve 20,000 reads per second, but it can serve 5,000 ([[d8-cache-sizing]]).
- **A cache that can hold everything still misses.** At 200,000 entries — room for every item — the hit ratio stops at 83.3%, the same as at 100,000. The remaining misses are items requested for the first time since the cache started (cold misses), and only prefetching or a longer-lived cache helps those.

### The costs on the other side

Memory is not free in latency terms either. Large in-process heaps in garbage-collected runtimes (the JVM, Node.js, Go) can cause longer collection pauses, which show up directly in the tail. A cache that is lost on restart (a deploy, a crash) leaves the database facing full load from a cold start — the cache stampede problem in [[d5-cache-stampede]]. And memory costs much more per gigabyte than SSD, so keeping a 5 TB data set entirely in memory is a budget decision, not only a technical one ([[d7-cost-performance]]).

```quiz
Q: A database read costs 10 ms and a remote cache lookup costs 1 ms. The current cache has a 60% hit ratio. Doubling the cache's memory would raise it to 80%. Roughly how much does the average read latency improve?
- [ ] From 10 ms to 5 ms
- [x] From about 5 ms to about 3 ms
- [ ] From 1 ms to 0.5 ms
- [ ] It does not change, because cache lookups still cost 1 ms
> Average ≈ c + (1 − h) × m. At 60%: 1 + 0.4 × 10 = 5 ms. At 80%: 1 + 0.2 × 10 = 3 ms. The database load also halves (40% of reads down to 20%), which is often the bigger benefit. The cache lookup cost is paid on every read, which is why a cache with a very low hit ratio can make the average *worse*.
```

## Batching, compression & fewer round trips {#d4-batching-compression}

**Batching** means grouping many small operations into one request so that per-request costs — a network round trip, a disk flush, a transaction commit — are paid once for the group. **Compression** means encoding data in fewer bytes so it takes less time to send or store, at the price of CPU time. **Cutting round trips** means redesigning an interaction so the client waits for the network fewer times. All three attack the fixed costs that dominate when operations are small, and all three are among the cheapest large speed-ups available.

### The fixed cost of a round trip

Every request between machines pays at least one network round trip before any useful work, plus a fixed server cost: parsing, routing, authentication, perhaps a transaction commit with a disk flush. When the useful work per item is small, these fixed costs are nearly all of the time.

The classic example is the **N+1 query problem**: code loads 50 orders with one query, then loops and loads each order's customer with 50 more queries. At 1 ms per query round trip, that is 51 ms where one query with a join or an `IN (...)` list would take 2 ms ([[c8-lazy-loading]]). The same pattern appears between services ("call the user service once per comment"), and the fix is the same: ask for everything in one request.

### Hands-on: batch size and the linger trade-off

The first part of the program inserts 10,000 rows into a database with batch sizes 1 to 1,000, using assumed costs for the round trip, the per-call work and the per-row work. The second part models a producer that receives events one at a time (about 2,000 per second, at random) and batches them before sending, flushing when the batch is full or when the oldest event has waited long enough. This waiting period is called **linger** in Kafka producers (`linger.ms`).

```js title="batching.js"
// Part 1: send 10,000 rows to a database one at a time, or in batches.
const ROWS = 10_000;
const RTT_MS = 0.5;          // network round trip inside one data centre
const PER_CALL_MS = 0.2;     // fixed server work per call: parse, plan, commit
const PER_ROW_MS = 0.01;     // work per row
console.log('batch size  calls   total time   rows/s');
for (const batch of [1, 10, 100, 1000]) {
  const calls = Math.ceil(ROWS / batch);
  const totalMs = calls * (RTT_MS + PER_CALL_MS) + ROWS * PER_ROW_MS;
  console.log(`${String(batch).padStart(10)}  ${String(calls).padStart(5)}  ` +
    `${(totalMs / 1000).toFixed(2).padStart(9)} s  ${Math.round(ROWS / (totalMs / 1000)).toString().padStart(7)}`);
}

// Part 2: events arrive one by one (about 2,000 per second, at random times).
// A batcher sends when it holds MAX items or the oldest has waited LINGER ms.
function mulberry32(seed) {
  return function () {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
console.log('\nmax  linger   sends   avg batch   avg added wait   worst added wait');
for (const [MAX, LINGER] of [[1, 0], [50, 5], [50, 20], [500, 20], [500, 100]]) {
  const rand = mulberry32(5);
  let t = 0, sends = 0, waitSum = 0, worst = 0;
  let pending = [];                                // arrival times of buffered events
  const flush = (at) => {
    for (const a of pending) { waitSum += at - a; worst = Math.max(worst, at - a); }
    sends++; pending = [];
  };
  const N = 20_000;
  for (let i = 0; i < N; i++) {
    t += -0.5 * Math.log(1 - rand());              // mean gap 0.5 ms = 2,000/s
    if (pending.length && t - pending[0] >= LINGER) flush(pending[0] + LINGER);
    pending.push(t);
    if (pending.length >= MAX) flush(t);
  }
  if (pending.length) flush(pending[0] + LINGER);
  console.log(`${String(MAX).padStart(3)}  ${String(LINGER).padStart(4)} ms  ` +
    `${String(sends).padStart(6)}  ${(N / sends).toFixed(1).padStart(9)}  ` +
    `${(waitSum / N).toFixed(2).padStart(12)} ms  ${worst.toFixed(2).padStart(14)} ms`);
}
```

```output
batch size  calls   total time   rows/s
         1  10000       7.10 s     1408
        10   1000       0.80 s    12500
       100    100       0.17 s    58824
      1000     10       0.11 s    93458

max  linger   sends   avg batch   avg added wait   worst added wait
  1     0 ms   20000        1.0          0.00 ms            0.00 ms
 50     5 ms    1815       11.0          2.74 ms            5.00 ms
 50    20 ms     491       40.7         10.12 ms           20.00 ms
500    20 ms     487       41.1         10.28 ms           20.00 ms
500   100 ms     100      200.0         50.21 ms          100.00 ms
```

- **Batching multiplies throughput.** One row per call spends 0.7 ms of fixed cost per 0.01 ms of real work; batches of 100 cut total time from 7.1 s to 0.17 s, a 40× gain. Beyond that the gains shrink because the per-row work starts to dominate (Amdahl's law again).
- **Batching costs latency for individual items.** In part 2, a 20 ms linger cuts the number of sends from 20,000 to about 490, but each event now waits about 10 ms on average and up to 20 ms. A larger batch size does not help when traffic is too light to fill it; the linger time decides.
- **Choose by requirement.** An analytics pipeline happily waits 100 ms per event for 200× fewer sends. A trading system or a chat message would set linger near zero.

Batching appears at every layer: TCP's Nagle algorithm coalesces small writes (and is often disabled for latency-sensitive protocols), databases group commits so one disk flush covers many transactions, message producers batch records ([[c11-batching-linger]]), and JDBC batches statements ([[c8-jdbc-batching]]).

### Compression: trading CPU for bytes

Compression helps when **bytes on the wire or on disk are the bottleneck**: large API responses to mobile clients, logs shipped between regions, data stored for years. Text formats such as JSON and HTML are repetitive and commonly shrink by 70–90% with general-purpose compressors (an approximate range; it depends heavily on the data). Common choices are gzip (universal), Brotli (better ratios for web content, widely supported by browsers) and Zstandard (fast, with tunable ratio, popular for storage and internal traffic).

It does *not* help when the data is already compressed (JPEG images, MP4 video, most archives) or when messages are tiny, because headers and CPU time outweigh the savings. A worked check: a 400 KB JSON response sent to a phone on a 10 Mbit/s link takes about 400 × 8 ÷ 10,000 = 0.32 s to transmit; compressed to 60 KB it takes about 0.05 s, and compressing it costs on the order of a millisecond of server CPU. On a 10 Gbit/s link inside a data centre, the same response transmits in about 0.3 ms, and compression may cost more than it saves. [[c4-compression]] covers HTTP compression in detail.

### Fewer round trips

When the round trip is long — a phone talking to a server across a continent at 150 ms — the number of round trips matters more than almost anything else. A first HTTPS request on a fresh connection pays for:

| Step | Round trips |
|---|---|
| DNS lookup (if not cached) | 1 |
| TCP handshake | 1 |
| TLS 1.3 handshake (TLS 1.2 needs 2) | 1 |
| The HTTP request itself | 1 |
| Large response beyond the initial congestion window | +1 or more |

At 150 ms per round trip, that is 600 ms before the page's first byte of a large response is complete, almost all of it waiting on light in fibre. The techniques that cut it:

- **Reuse connections** (keep-alive, connection pools) so the TCP and TLS handshakes are paid once, not per request ([[c4-httpclient-pooling]]).
- **Multiplex** many requests over one connection with HTTP/2 or HTTP/3 instead of opening several ([[c4-http2-multiplexing]]); HTTP/3 over QUIC also merges the transport and TLS handshakes into one round trip and can resume with zero.
- **Keep early responses small.** TCP starts each connection sending only about ten packets (roughly 14 KB, per RFC 6928) before waiting for acknowledgements, so a page whose critical first response fits in that window arrives a round trip sooner ([[c4-tcp-congestion-control]]).
- **Aggregate on the server.** A backend-for-frontend or GraphQL endpoint that returns everything a screen needs in one response replaces many client round trips with a few fast server-side calls inside the data centre ([[d6-graphql]]).
- **Move the endpoint closer** with a CDN or edge termination, shortening every round trip at once ([[d5-edge-origin]]).

```quiz
Q: A mobile app screen makes 6 API calls one after another, each a new HTTPS connection to a server 120 ms away (round trip), with TLS 1.3 and DNS already cached. Each call's server work is 10 ms. Which change saves the most time?
- [ ] Optimising server code so each call takes 5 ms instead of 10 ms
- [ ] Compressing the responses
- [x] Reusing one connection and combining the six calls into one aggregated request
- [ ] Adding a cache on the server
> Each fresh call costs TCP (1) + TLS (1) + request (1) = 3 round trips = 360 ms, so six sequential calls take about 6 × 370 = 2.2 s. One reused connection with one aggregated request costs about 3 round trips once: ~370 ms. Halving server work saves only 30 ms; compression and caching attack costs that are not the bottleneck here. Round trips dominate when distance is large and work is small.
```

## Failure walkthrough: a dependency gets slow

Performance problems become outages through the relationships in this lesson. Take a page service running on 10 servers, each with 200 worker threads (2,000 total), serving 4,000 requests/s at peak. Each request spends about 50 ms, including a 20 ms call to a recommendations service. By Little's law, about 4,000 × 0.05 = 200 threads are busy — 10% of the pool. Everything looks healthy.

1. **14:00** — the recommendations service's database starts a heavy background job. Its responses slow from 20 ms to 2 s. Recommendations does not fail; it is only slow, so nothing alarms on errors.
2. **14:00:01** — page requests now take about 2.03 s. To keep up with 4,000 requests/s, the page service would need 4,000 × 2.03 ≈ 8,100 threads. It has 2,000. Its maximum throughput is now 2,000 ÷ 2.03 ≈ 985 requests/s.
3. **14:00:02** — the other 3,000 requests/s queue in front of the thread pools. By the queueing results above, the queue grows without bound: arrivals exceed capacity. Latency for *every* page — including ones that would not have needed recommendations — climbs past users' patience.
4. **14:00:10** — users and clients time out and retry. Each retry is a new arrival, raising λ while capacity is unchanged. Load balancers see slow health checks and may remove servers, concentrating load on the rest. A slow dependency has become a full outage of a service whose own code and CPU are fine.

**What would change the outcome:** a 150 ms timeout on the recommendations call caps each request at about 200 ms. Required concurrency becomes 4,000 × 0.2 = 800 threads, within the pool of 2,000; pages render without recommendations, which is a degraded page instead of an outage. Add a bounded queue so excess work is rejected fast, and a circuit breaker that stops calling recommendations while it is slow ([[d7-circuit-breakers]]), and the failure stays contained. The general lesson: **latency spreads backwards through Little's law**, and timeouts are what stop it ([[d7-cascading-failures]]).

## In real systems

Teams that run large services treat percentiles as the primary latency metric. Dashboards show p50, p95, p99 and sometimes p99.9 side by side, SLOs are written as "99% of requests under 300 ms over 28 days", and alerts fire on percentile regressions rather than averages ([[c16-latency-percentiles]], [[d7-slo]]).

Capacity planning is built on throughput per instance at an acceptable latency, measured by load tests that ramp traffic until the p99 bends, then running instances at a fraction of that point. Autoscaling policies typically react to CPU utilisation or request rate per instance with a target well below saturation, and many services add **adaptive concurrency limits** that lower the number of in-flight requests when latency rises — an automated reading of Little's law.

Batching and compression are everywhere once you look: database drivers batch inserts, message brokers batch and compress records by default in their producers, browsers and CDNs negotiate Brotli or gzip, and mobile teams track the number of round trips on a screen's critical path as closely as its byte count.

## Trade-offs and alternatives

| Technique | Latency | Consistency | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Add servers (more capacity) | Lowers queueing delay; no effect on service time | Unchanged | Linear in servers | Low if stateless | More instances to fail, but each failure matters less | Utilisation is high and the bottleneck is scalable |
| Cache / precompute | Large cut on hits | Copies can be stale | Memory | Invalidation logic | Cache loss sends full load to the source | Reads dominate, access is skewed, slight staleness is acceptable |
| Batching | Raises per-item latency by the linger time | Partial batch failures need handling | Saves CPU and network | Moderate | One bad item can fail a batch | Throughput matters more than per-item latency |
| Compression | Faster on slow links; slower on fast links | Unchanged | CPU for bytes | Low | Rarely a failure source | Bytes are the bottleneck (mobile, cross-region, storage) |
| Fewer round trips (aggregation, connection reuse) | Large cut on long links | Unchanged | Low | Aggregation endpoints add coupling | Aggregator becomes a dependency of every screen | Clients are far away or calls are sequential |
| Hedged requests | Cuts the tail | Only for idempotent reads | A few percent extra load | Moderate | Can amplify load during an overload if not capped | Fan-out is high and tail latency is the SLO problem |

## Common mistakes

**Reporting the average.** A mean latency hides the tail and describes almost no request. Report p50 and p99 at least, and state where they were measured.

**Averaging percentiles across servers or time.** The average of two p99s is not a p99. Merge histograms, then compute.

**Planning to run at 90% or more utilisation.** Queueing delay explodes near saturation; a plan that needs 95% busy servers at peak will miss its latency target on the first burst. Leave headroom.

**Thinking a slow dependency only slows its own feature.** Through Little's law, slow calls hold threads and connections, cap throughput and can stall unrelated requests. Every remote call needs a timeout.

**Adding threads to fix a contention problem.** If throughput has flattened because of a lock or a shared pool, more threads add contention and can lower throughput. Measure the curve and find the shared resource.

**Treating a cache as free speed.** A remote cache costs a round trip on every read; with a low hit ratio it can raise average latency. Check the access pattern before adding one.

**Batching latency-sensitive paths.** A linger time that is harmless for analytics adds its full value to every chat message or payment step.

## Interview perspective

Performance fundamentals are rarely the whole question, but they decide how good your answers sound everywhere else. Interviewers listen for percentiles in your requirements, Little's law in your sizing and round trips in your critical path.

> [!INTERVIEW] What a strong answer sounds like
> "I'll target p99 under 200 ms for the read path. That page fans out to four services in parallel, so I'll give each a 120 ms budget with a timeout and a fallback, because the page is as slow as its slowest call. At 20,000 reads per second and about 40 ms each, Little's law says around 800 requests are in flight; with servers sized to run at about 60% CPU at peak, that's my starting fleet."

Questions you may be asked, and what a strong answer covers:

- **"Latency versus throughput — what's the difference, and can you improve one at the cost of the other?"** Define both with units; give batching as the classic trade (more throughput, more per-item latency) and parallelism as a way to improve latency without changing throughput.
- **"Why do we track p99 rather than average?"** Distributions are skewed; averages hide the tail; heavy users and fan-out make the tail common. Mention that percentiles cannot be averaged.
- **"How many servers/threads/connections do you need?"** Use concurrency = throughput × latency, divide by per-instance capacity, add headroom for utilisation and for losing a zone.
- **"What happens as this service approaches 100% CPU?"** Queueing delay grows sharply, p99 first; describe the wall and the remedies (capacity, bounded queues, shedding).
- **"This page is slow — how would you investigate?"** Break latency into network, waiting, service and downstream time; trace one request; check saturation signals (USE method); look at the p99, not the mean.

Follow-ups interviewers push on: "What if a downstream call's p99 doubles?" (budgets and timeouts), "How would you cut latency for users in Asia?" (round trips and distance), "Would you batch these writes?" (say what the linger costs), and "How would you load-test this?" (fixed-rate load, avoid coordinated omission).

Mistakes that cost candidates: quoting averages, sizing without headroom, adding a cache without a hit-ratio argument, and forgetting that parallel calls cost the slowest call while sequential calls add.

## Practice

### Easy: Little's law three ways

(a) An API handles 1,500 requests/s with an average latency of 80 ms. How many requests are in flight? (b) A queue of 90,000 emails is drained at 300 per second. How long does a newly queued email wait? (c) A service has 64 worker threads and each request occupies a thread for 40 ms. What is its maximum throughput?

> [!HINT] Hint
> L = λ × W. Rearrange for whichever quantity is missing, and keep units consistent (seconds).

> [!HINT] Solution
> (a) L = 1,500 × 0.08 = **120 requests** in flight. (b) W = L ÷ λ = 90,000 ÷ 300 = **300 s = 5 minutes**. (c) λ = L ÷ W = 64 ÷ 0.04 = **1,600 requests/s** at most — and in practice less, because running every thread 100% busy would mean long queues (the saturation section), so plan for perhaps 60–70% of that.

### Medium: build a latency budget

A checkout API must answer with p99 under 400 ms measured at the load balancer. It calls, in order: an auth check (p99 15 ms), a cart read (p99 25 ms), then in parallel a price calculation (p99 80 ms), a fraud check (p99 250 ms) and an inventory check (p99 60 ms), and finally a payment authorisation (p99 180 ms). Own processing adds 20 ms. Does the design meet the target? If not, propose two changes and recompute.

> [!HINT] Hint
> Sequential steps add; a parallel group costs its slowest member. Adding p99s is a conservative approximation (all slow at once is unlikely), which is fine for a budget. Look for steps that could move into the parallel group or leave the request path entirely.

> [!HINT] Solution
> Sequential sum: 15 + 25 + max(80, 250, 60) + 180 + 20 = **490 ms**, over the 400 ms target. Two changes: (1) The fraud check dominates the parallel group. Give it a 120 ms timeout with a fallback that approves low-value orders and queues a deeper check for later (an asynchronous review, see [[d6-sync-vs-async-api]]). The group now costs max(80, 120, 60) = 120 ms. (2) Run the cart read in parallel with auth if the cart can be read speculatively by session ID and discarded if auth fails: 25 replaces 15 + 25. New total: 25 + 120 + 180 + 20 = **345 ms**, leaving 55 ms of headroom. Payment authorisation is an external provider and usually cannot be cut; the budget is built around it.

### Hard: find the saturation point

A service is load-tested at increasing fixed request rates. Results: at 1,000 requests/s, p50 12 ms and p99 30 ms; at 2,000 requests/s, p50 14 ms and p99 45 ms; at 3,000, p50 20 ms and p99 120 ms; at 3,500, p50 45 ms and p99 600 ms; at 3,800, throughput stays at 3,600 and p99 exceeds 5 s. Production peak is forecast at 6,000 requests/s with a p99 target of 100 ms, and the company must survive the loss of one of three availability zones. How many instances are needed? Explain which load-test point you size from and why.

> [!HINT] Hint
> Find the highest rate per instance that still meets the p99 target with some margin, not the maximum throughput. Then size for the peak with one zone gone: the remaining two zones must carry everything.

> [!HINT] Solution
> The p99 target is 100 ms. At 3,000 requests/s p99 is already 120 ms, and at 2,000 it is 45 ms, so the safe operating point is about **2,000 requests/s per instance** (the knee lies between 2,000 and 3,000; utilisation at 2,000 is roughly 2,000 ÷ 3,600 ≈ 55% of maximum throughput). Peak 6,000 ÷ 2,000 = 3 instances' worth of capacity must survive losing a zone. With instances spread evenly over three zones, the two surviving zones must hold 3 instances' capacity, so each zone needs 1.5 → round up to **2 per zone, 6 instances in total**. On a normal day each runs at 1,000 requests/s (p99 about 30 ms); with a zone lost, the 4 survivors run at 1,500 requests/s, still under the knee. Sizing from 3,600 (maximum throughput) would give 2 instances and a p99 in the seconds at peak — the classic mistake of planning at saturation.

## Quick revision {#quick-revision}

- Latency = time per request (say where measured); throughput = completed requests per second; bandwidth = link capacity. Latency = network + waiting + service + downstream time.
- Latency budget: sequential steps add, parallel steps cost the slowest; tie timeouts to the budget.
- Percentiles: p50 median, p99 = 1 in 100 slower. Nearest rank = value at ⌈p × n⌉ of sorted samples. Never report only the mean; never average percentiles — merge histograms.
- Tail amplification: fan-out to n calls each slow with probability q → slow with probability 1 − (1 − q)ⁿ (100 calls at 1% → 63%). Fixes: fan out less, hedge idempotent reads, timeouts and fallbacks, remove pause sources.
- Coordinated omission: closed-loop load tests under-report stalls; send at a fixed rate.
- Little's law: L = λ × W, for any stable system. Concurrency = throughput × latency; capped concurrency → max throughput = concurrency ÷ latency.
- Utilisation = busy fraction. M/M/1: W = S ÷ (1 − ρ) → 2× at 50%, 10× at 90%, 100× at 99%. Plan peaks at roughly 50–70% for interactive work. USE method: utilisation, saturation, errors.
- Amdahl: serial fraction caps speed-up. USL: contention flattens, coherency makes throughput fall; find the knee by measurement.
- Latency ladder (approx.): L1 ~1 ns, DRAM ~100 ns, NVMe read ~20–100 µs, same-zone round trip ~0.1–0.5 ms, cache server ~0.5–1 ms, HDD seek ~5–10 ms, intercontinental ~70–100+ ms; fibre ≈ 200 km/ms.
- Cached read ≈ c + (1 − h) × m. Hit ratio has diminishing returns in memory; cold misses remain.
- Batching cuts fixed per-call costs (N+1 → one query); linger adds per-item latency. Compression trades CPU for bytes; helps on slow links, not for already-compressed data.
- Round trips: DNS + TCP + TLS 1.3 + request ≈ 4 on a fresh connection; reuse connections, multiplex, keep first responses within ~14 KB, aggregate server-side, move closer.

## Key takeaways {#key-takeaways}

- Describe latency with percentiles at a stated measuring point; the tail, amplified by fan-out, is where users suffer and where SLOs should look.
- Little's law (concurrency = throughput × latency) sizes thread pools, connection pools and fleets, and explains how a slow dependency caps your throughput.
- Queueing delay grows gently and then explodes as utilisation nears 100%; plan peaks well below saturation and bound queues so overload fails fast.
- Where data sits sets the speed floor; spending memory on caches, indexes and precomputed results buys latency at the price of staleness and cost.
- Small operations are dominated by fixed costs: batch them, compress bytes when the link is the bottleneck, and cut round trips — especially across long distances.
- Every remote call needs a budget and a timeout; without them, latency spreads backwards until a slow component becomes a full outage.
