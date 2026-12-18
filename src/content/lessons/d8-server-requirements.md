---
summary: Server requirements turn a traffic and storage estimate into a fleet — how many instances of what size, how much headroom, and what it will cost. This lesson teaches how to find the resource that limits a server first, why servers must run well below 100% utilisation, how to build a capacity model and prove it with a load test, and how to express the result as cost per request and per user.
difficulty: intermediate
minutes: 85
objectives:
  - Calculate the maximum request rate of one instance from its CPU, memory, network, disk and pool limits, and identify the bottleneck
  - Explain with queueing behaviour why latency rises sharply near full utilisation, and choose utilisation targets and redundancy for zone failures and deploys
  - Build a capacity model for a service from per-request costs and a traffic mix, and design a load test that validates it without misleading results
  - Compute a cost envelope and unit economics (cost per million requests, per active user) and name the levers that change them
---

## Introduction

The traffic estimate says 60,000 requests per second at peak. The storage estimate says 30 TB of database and 10 PB of objects. A team still cannot order anything, because neither number says how many machines are needed. **Server requirements** are the last step of estimation: they translate rates and bytes into instance counts, sizes, redundancy and money.

The translation has four parts, and they are the four sections of this lesson. First, a server has several resources — CPU, memory, disk I/O, network, and software limits such as connection pools — and whichever runs out first sets its capacity. Second, a server cannot be run at 100% of that capacity, because latency rises steeply as utilisation approaches the limit and because the fleet must survive failures and deploys; so capacity is planned with **headroom**. Third, the per-server numbers are assumptions until a **load test** measures them, and a capacity model is only as good as the test that validated it. Fourth, the fleet has a cost, and expressing it per request or per user — **unit economics** — is how engineering decisions are compared with business ones.

This lesson builds on [[d8-qps]] (where peak QPS, concurrency and fan-out come from) and [[d8-storage]] (bytes, bandwidth and cache size). It leads into the interview framework in [[d9-capacity]], where the same arithmetic is compressed into a few minutes.

## Before you start

- **Peak QPS, Little's law and fan-out** — the inputs to every calculation here. See [[d8-qps]], [[d8-concurrent-connections]] and [[d8-fanout-amplification]].
- **Latency percentiles** — p50, p99 and why averages hide tails. See [[d4-latency-percentiles]].
- **Queueing and saturation** — the general idea that queues grow as load approaches capacity. See [[d4-queueing-saturation]].
- **Horizontal scaling and redundancy** — adding instances behind a load balancer and placing them across availability zones. See [[d4-horizontal-vs-vertical]] and [[d4-redundancy-every-tier]].
- **Thread and connection pools** — what a pool is and why it has a size. See [[c3-thread-pools]] and [[c7-connection-pooling]].

## The intuition: a restaurant kitchen

A restaurant expects 300 covers on a Saturday night. How many cooks? The owner first works out what limits a cook. Each dish needs four minutes of hands-on work, so one cook could in theory finish 15 dishes an hour. But each cook also needs a burner, and there are only six; each dish needs a plate from the dishwasher, which turns over 80 plates an hour. Whichever runs out first — cooks, burners or plates — sets the kitchen's capacity. That is the **bottleneck** idea.

Then the owner notices that a kitchen working at full stretch is a kitchen where orders back up: with no slack, any table that orders at the same moment as another waits, and waits compound. Kitchens that run smoothly plan for about two-thirds of their theoretical maximum. That is **headroom**, and it is about queueing, not laziness.

The owner also wants the kitchen to survive a cook calling in sick — **redundancy** — and a Saturday when a nearby concert doubles demand — **growth and spikes**.

Before committing to hiring, the owner runs a full rehearsal with friends ordering from the real menu, timing every dish. That is the **load test**, and it usually finds a limit nobody predicted (the single fryer, the narrow pass). Finally, the owner checks that the wage bill per cover is below the price of a meal — **unit economics**.

The analogy stops in one place: a cook can see the queue and choose to work faster or skip a garnish. A server cannot; it processes each request at its own speed, so the only levers are more capacity, less work per request, or refusing work (load shedding).

## Server and capacity requirements

The basic calculation is a division:

```text
instances = peak load ÷ (capacity per instance × target utilisation)
```

then adjusted for redundancy and growth. Every term hides a question. *Peak load* of what — requests, connections, queries, bytes? *Capacity per instance* limited by which resource? *Target utilisation* chosen how? The sections below answer each in turn; this section sets out what a complete server-requirements answer contains.

A complete answer has one line per tier, because each tier is limited by something different:

| Tier | Load unit | Usually limited by |
|---|---|---|
| Edge / load balancer | Connections, new connections/s, Gbps | Managed service limits, network |
| Stateless API servers | Requests/s | CPU, sometimes memory or downstream pools |
| Connection gateways (WebSocket) | Concurrent connections, messages/s | Memory per connection, file descriptors |
| Cache | Operations/s, GB of working set | Memory, network, single-thread throughput per node |
| Relational database | Queries/s, write rate, GB | CPU, disk I/O, memory for the working set, connections |
| Object storage | GB stored, requests/s, Gbps | Usually managed; cost, per-prefix request rates |
| Queue / log broker | Messages/s, MB/s, retention GB | Disk throughput, network, partitions |
| Background workers | Jobs/s or job backlog | CPU, downstream rate limits |

For each tier, the answer states the load, the capacity per instance (and which resource sets it), the utilisation target, the redundancy rule, and the resulting count. Stateless tiers scale by adding instances. Stateful tiers (databases, caches, brokers) scale by adding replicas for reads and partitions for writes and size, which is a design change rather than a number change — so for them the requirement is often "fits on one primary until month 18", which is a date, not a count.

## CPU, memory, disk I/O and network limits {#d8-cpu-memory-io}

A server is a bundle of resources, and each one imposes its own maximum request rate. The server's capacity is the **smallest** of those maxima. Finding which resource that is — the **bottleneck** — is the first job of capacity planning, because adding more of anything else does nothing.

### CPU

The CPU limit comes from **CPU time per request**: the time a core spends actually executing code for one request, not the wall-clock time the request takes (which includes waiting for the database and the network). If a request needs 4 ms of CPU, one core can complete at most 1,000 ÷ 4 = 250 requests per second, and an 8-core instance about 2,000. CPU time per request comes from profiling or from dividing measured CPU usage by measured throughput; it depends heavily on the work done (serialising large JSON, TLS handshakes, compression, template rendering, business logic) and on the language runtime.

Published "requests per core" rules of thumb vary by more than an order of magnitude because they hide this variable. A cached lookup returning a small JSON body might cost well under a millisecond of CPU; a request that renders a page, calls five services and serialises a 200 KB response might cost 20 ms. State your assumption as CPU milliseconds per request and you can defend it; state it as "1,000 RPS per server" and you cannot.

### Memory

Memory is consumed in two ways: a **fixed base** (the runtime, loaded code, in-process caches, connection pools) and a **per-in-flight cost** (buffers, objects and stacks held while a request is being processed, or per open connection for long-lived connections). Little's law converts the per-request cost into a rate limit: in-flight requests = rate × wall-clock latency, so memory needed = base + rate × latency × memory per request.

For a request/response API, memory is rarely the bottleneck unless requests are large (file processing, big result sets) or latency is long. For connection-holding services (WebSocket gateways, streaming), memory per connection usually *is* the bottleneck. For managed runtimes there is an extra subtlety: a Java heap needs free space for the garbage collector to work efficiently, and a container's memory limit must cover heap, metaspace, thread stacks, direct buffers and native memory, not just the heap ([[c2-container-memory]], [[c2-heap-area]]). A JVM given a heap equal to the container limit is killed by the operating system when native memory pushes it over.

### Disk I/O

Disks have two limits: **IOPS** (input/output operations per second, which matters for many small random reads and writes) and **throughput** (MB/s, which matters for large sequential transfers). Local NVMe SSDs deliver hundreds of thousands of random IOPS; a spinning hard disk delivers on the order of a hundred or two; cloud block volumes deliver whatever was provisioned or what their type allows, and many have both an IOPS cap and a throughput cap. A database whose working set fits in memory barely touches the disk for reads; one whose working set does not fit turns every cache miss into random reads.

Writes to a durable database have one more limit: each commit must reach durable storage before it is acknowledged, which costs a flush (an `fsync`) to the write-ahead log. Databases batch concurrent commits into one flush (**group commit**) to amortise this, but commit latency and the disk's flush rate still bound single-row write throughput. That is why bulk writes are batched into larger transactions and why write-heavy systems separate the log onto fast storage. [[c7-wal]] covers the mechanism.

### Network

A network interface has a bandwidth limit (10 Gbps moves at most 1.25 GB/s) and a packets-per-second limit that matters for many small messages. The request-rate limit from bandwidth is interface bytes per second ÷ bytes per response. Cloud instances often have network bandwidth tied to instance size, sometimes with burst allowances that run out under sustained load. [[d8-bandwidth]] covers sizing the flows; here the question is only whether one instance's network fills before its CPU does. For APIs with small responses it rarely does; for file, image and video serving it often does.

### Limits that are not hardware

Some of the tightest limits are configuration and software:

- **Connection pools.** If each request runs two queries of 5 ms each, it holds a pooled database connection for about 10 ms. A pool of 15 connections therefore supports at most 15 ÷ 0.010 = 1,500 requests per second per instance, however many cores the instance has.
- **Thread pools.** A thread-per-request server with 200 threads and 100 ms latency handles at most 2,000 requests per second (Little's law again).
- **File descriptors and ephemeral ports** for connection-heavy services.
- **Single-threaded components.** Redis executes commands on one main thread, so one node's throughput is bounded by one core however large the machine ([[c10-single-threaded-event-loop]]). A single partition of a log is consumed in order by one consumer.
- **Locks and hot rows.** If every request updates the same counter row, the rate is bounded by how fast that one row can be locked and updated, independent of hardware ([[d5-hot-partitions]]).
- **Downstream limits.** A third-party API with a rate limit of 500 calls per second caps every request that depends on it.

### Hands-on: find the bottleneck

```js title="bottleneck.js"
// Which resource limits one API instance first?
const instance = { vcpus: 8, memGB: 16, nicGbps: 10 };
const request = {
  cpuMs: 4,            // CPU time per request (measured by profiling)
  latencyMs: 60,       // wall-clock time, mostly waiting on the database
  memMB: 1.5,          // heap held while a request is in flight
  responseKB: 40,
  dbQueries: 2,        // each holds a pooled connection ~5 ms
};
const dbPoolPerInstance = 15;
const baseMemGB = 6;   // runtime, caches, libraries

const limits = {
  cpu: (instance.vcpus * 1000) / request.cpuMs,
  memory: ((instance.memGB - baseMemGB) * 1024 / request.memMB) /
          (request.latencyMs / 1000),
  network: (instance.nicGbps * 1e9 / 8) / (request.responseKB * 1e3),
  dbPool: dbPoolPerInstance / (request.dbQueries * 0.005),
};
for (const [name, rps] of Object.entries(limits)) {
  console.log(name.padEnd(8), Math.round(rps).toLocaleString('en-US'), 'req/s');
}
const [bottleneck, max] = Object.entries(limits).sort((a, b) => a[1] - b[1])[0];
console.log(`bottleneck: ${bottleneck} at ${Math.round(max)} req/s (at 100% use)`);
```

```output
cpu      2,000 req/s
memory   113,778 req/s
network  31,250 req/s
dbPool   1,500 req/s
bottleneck: dbPool at 1500 req/s (at 100% use)
```

Memory and network are nowhere near their limits; CPU would allow 2,000 requests per second; but the database connection pool caps the instance at 1,500. Moving to a 16-core instance would change nothing. The fix is either a bigger pool (if the database can accept more connections — check [[c7-max-connections]] and the total across all instances), shorter query time, or fewer queries per request. This is a common real-world finding: the first bottleneck is often a configuration value nobody revisited.

Two caveats keep this honest. The per-request numbers are averages, and real traffic mixes cheap and expensive requests (the capacity-model section handles that). And these are limits at 100% use, which no one should plan to run at — the next section explains why.

```quiz
Q: An instance has 16 cores. Each request uses 5 ms of CPU and waits 95 ms for a downstream service; the server uses a fixed pool of 100 worker threads, one per in-flight request. What is the instance's maximum request rate?
- [ ] 3,200 req/s, set by CPU
- [x] 1,000 req/s, set by the thread pool
- [ ] 10,000 req/s, set by the 100 threads at 10 ms each
- [ ] 160 req/s, set by 16 cores at 100 ms each
> CPU allows 16 × 1,000 ÷ 5 = 3,200 req/s. But each request holds a thread for its full 100 ms wall-clock time, so 100 threads support 100 ÷ 0.1 = 1,000 req/s (Little's law). The smaller limit wins. The third option uses CPU time instead of wall-clock time for the thread; the fourth uses wall-clock time for the CPU, as if a core sat idle while waiting.
```

## Utilisation targets and headroom {#d8-utilization-headroom}

**Utilisation** is the fraction of a resource's capacity in use: a CPU at 70% utilisation is busy 70% of the time. **Headroom** is the capacity held in reserve. Capacity plans set a **utilisation target** — the level the busiest resource should reach at normal peak — well below 100%. There are three independent reasons, and each one alone would justify it.

### Reason 1: queueing makes latency explode near 100%

When requests arrive at random moments (as real traffic does), some arrive while the server is busy and must wait. The busier the server, the more often that happens and the longer the waits. The simplest queueing model, a single server with random arrivals and random service times (written M/M/1), gives an average response time of service time ÷ (1 − utilisation). At 50% utilisation responses take twice the service time; at 90%, ten times; at 99%, a hundred times. Servers with many workers sharing one queue behave much better, because an arriving request only waits if *all* workers are busy, but they hit the same wall closer to 100%.

```js title="utilisation-latency.js"
// Average response time as utilisation rises, for a service time of 10 ms.
// M/M/1: one worker. M/M/c: c workers sharing one queue (Erlang C).
function mmcResponse(serviceMs, c, rho) {
  const a = c * rho;                       // offered load in "workers"
  let sum = 0, term = 1;                   // term = a^k / k!
  for (let k = 0; k < c; k++) { sum += term; term *= a / (k + 1); }
  const top = term / (1 - rho);            // a^c / c! / (1 - rho)
  const pWait = top / (sum + top);
  return serviceMs + (pWait * serviceMs) / (c * (1 - rho));
}

console.log('util   1 worker   16 workers');
for (const rho of [0.5, 0.7, 0.8, 0.9, 0.95, 0.99]) {
  const one = mmcResponse(10, 1, rho);
  const many = mmcResponse(10, 16, rho);
  console.log(`${(rho * 100).toFixed(0).padStart(3)}%` +
    `${one.toFixed(1).padStart(10)} ms${many.toFixed(1).padStart(10)} ms`);
}
```

```output
util   1 worker   16 workers
 50%      20.0 ms      10.0 ms
 70%      33.3 ms      10.3 ms
 80%      50.0 ms      11.0 ms
 90%     100.0 ms      13.7 ms
 95%     200.0 ms      19.8 ms
 99%    1000.0 ms      69.6 ms
```

The single-worker column shows the classic curve: latency doubles between 80% and 90% and doubles again by 95%. The 16-worker column — closer to a multi-core server or a pool of instances behind one load balancer — stays nearly flat to about 80%, rises noticeably by 90%, and then turns sharply. Two lessons follow. Pooling capacity (one shared queue in front of many workers) tolerates higher utilisation than many small separate queues. And whatever the pool size, there is a **knee** beyond which a small increase in load causes a large increase in latency. These are averages; tail latencies (p99) turn upward earlier. The models assume random arrivals and service times; real systems differ in detail but show the same shape, which is why the load test in the next section looks for the knee empirically. [[d4-queueing-saturation]] covers the theory further.

### Reason 2: the fleet must survive losing part of itself

Instances fail, and whole availability zones occasionally fail or are drained for maintenance. If a service runs in three zones and must survive the loss of one, the other two must carry the full peak. A fleet that is 70% utilised across three zones would be at 105% across two — overloaded. Survival requires either a lower normal target or extra instances:

```text
with Z zones, surviving the loss of one:
  normal utilisation ≤ emergency ceiling × (Z − 1) ÷ Z
  e.g. 3 zones, emergency ceiling 90%  →  normal ≤ 60%
```

The same logic at smaller scale is **N+1** (one spare instance beyond what peak needs) or **N+2** (survive one failure while another instance is being deployed or replaced). For small fleets this matters a lot: a tier of 2 instances running at 60% becomes 1 instance at 120% when one fails.

### Reason 3: deploys, spikes and slow reactions

- **Rolling deploys** take a fraction of instances out of service at a time. If 25% are restarting, the rest carry the load.
- **Cold instances.** A newly started JVM service runs slowly until its just-in-time compiler warms up and its caches fill; new instances are briefly weaker than old ones.
- **Autoscaling lag.** Scaling up takes minutes: detect, launch, boot, warm, pass health checks. Headroom covers the gap until new capacity is serving.
- **Unforecast spikes** — a viral post, a marketing email, a retry storm.
- **Shared and throttled resources.** Noisy neighbours on shared hosts, CPU throttling when a container exceeds its quota, garbage-collection pauses.

### Choosing a target

There is no universal number, but common practice puts the bottleneck resource of a stateless tier at roughly 50–70% at expected peak, lower for latency-critical or small fleets, and higher (perhaps 80%) for large fleets of interchangeable instances with fast autoscaling. Databases and other stateful tiers usually get *more* headroom than stateless ones, because they cannot be scaled up quickly: adding a replica means copying data, and adding a shard means a migration. Batch tiers, where latency does not matter, can run near 100%.

```js title="capacity-plan.js"
// From peak traffic to an instance count that survives a zone failure.
const peakRps = 60_000;
const growth = 1.5;            // traffic expected in 12 months
const perInstanceMax = 1_500;  // measured: highest rate still meeting the SLO
const targetUtil = 0.6;        // run at 60% of that in normal peak
const zones = 3;

const futurePeak = peakRps * growth;
const needed = Math.ceil(futurePeak / (perInstanceMax * targetUtil));
console.log('future peak:', futurePeak, 'req/s');
console.log('instances at 60% target:', needed);

// Survive losing one zone: the remaining zones carry the whole peak,
// and in that emergency we accept running near the measured maximum.
const perZoneNormal = Math.ceil(needed / zones);
const total = perZoneNormal * zones;
const afterLoss = perZoneNormal * (zones - 1);
console.log(`deploy ${perZoneNormal} per zone = ${total} instances`);
console.log(`after losing a zone: ${afterLoss} instances, ` +
  `${Math.round((futurePeak / (afterLoss * perInstanceMax)) * 100)}% of max`);
```

```output
future peak: 90000 req/s
instances at 60% target: 100
deploy 34 per zone = 102 instances
after losing a zone: 68 instances, 88% of max
```

Read the plan from top to bottom: today's peak grows 50% over the planning horizon; dividing by 60% of the measured per-instance maximum gives 100 instances; rounding up to an equal number per zone gives 102; and losing a zone leaves 68 instances at 88% of their maximum — degraded but serving. If 88% were judged too close to the knee, the target would drop to 55% and the fleet would grow to about 110. The "measured" maximum is the key input, and it is defined as the highest rate at which the service still meets its latency objective, not the rate at which it falls over.

> [!WARNING] Headroom is not a reason to skip limits
> Headroom handles expected variation. Traffic beyond what was planned still needs a defence, or it will push the fleet past the knee and slow every request. Rate limiting and load shedding reject excess work cheaply so that the work you accept is served well. See [[d7-load-shedding]] and [[d7-overload-control]].

```quiz
Q: A stateless service runs in 3 zones at 75% CPU at peak. One zone fails. What happens, and what should the normal-peak target have been to keep the survivors at or below 90%?
- [ ] Survivors run at 75%, because the load balancer spreads traffic evenly; 75% is fine
- [x] Survivors run at about 112%, i.e. overloaded; the normal target should have been about 60%
- [ ] Survivors run at about 100%; the target should have been about 70%
- [ ] Survivors run at 25% higher, about 94%; the target should have been about 72%
> The same total load moves onto two-thirds of the capacity, so utilisation rises by 3/2: 75% × 1.5 = 112.5%. To keep survivors at 90%, normal utilisation must be at most 90% × 2/3 = 60%. The first option forgets that the failed zone's share must go somewhere; the last adds 25% instead of multiplying by 1.5.
```

## Capacity model and load-test validation {#d8-capacity-model}

A **capacity model** is a written, checkable description of how a service's resource use depends on its load: for each kind of request, what it costs in CPU, memory, I/O, network and downstream calls; for the expected traffic mix, what each resource's total use will be at a given rate; and therefore at what rate each resource hits its target. The model is how you answer "what if traffic doubles?" or "what if we add this feature?" without guessing. A **load test** is how you find out whether the model is true.

### Building the model

A model that treats every request as identical is wrong whenever endpoint costs differ, and they nearly always do. The practical approach groups endpoints into a few classes by cost:

| Request class | Share of traffic | CPU ms | DB queries | Response KB |
|---|---|---|---|---|
| Cached reads (product page, profile) | 80% | 1.5 | 0.1 (cache misses) | 8 |
| Uncached reads (search, filters) | 15% | 12 | 3 | 30 |
| Writes (orders, updates) | 5% | 8 | 6 | 2 |

The weighted average CPU per request is 0.8 × 1.5 + 0.15 × 12 + 0.05 × 8 = 3.4 ms, and DB queries per request are 0.08 + 0.45 + 0.3 = 0.83. The model now predicts both instance CPU and database query load at any total rate, and it shows something a single average hides: search is 15% of requests but over half of the CPU (1.8 of 3.4 ms). If a product change doubles search traffic, CPU per request rises by half even though total traffic barely changes. A good model is updated whenever the mix or the code changes, and compared with production metrics after every launch.

### What a load test must get right

A load test generates artificial traffic against a test environment (or carefully against production) and measures throughput, latency and resource use. Done well, it finds the real per-instance maximum and the first bottleneck. Done badly, it produces a comforting number that production disproves. The common ways it goes wrong:

- **Unrealistic traffic mix.** Hammering one cheap endpoint measures that endpoint. Replay a sample of production traffic or generate the model's mix.
- **Unrealistic data.** A test database with 10,000 rows fits in memory and every query is fast; production has 500 million rows and its indexes do not fit. Test against production-sized data, or at least know which queries will behave differently.
- **Unrealistic cache state.** A test that repeats the same few keys measures a 100% hit ratio. Use a realistic key distribution, and test cold-cache behaviour separately.
- **Testing the load generator.** If the generator's own CPU or network saturates, the test measures the generator. Watch its resources too.
- **Closed versus open load.** A **closed** generator has a fixed number of virtual users, each sending a request, waiting for the reply, then sending the next. When the server slows down, the generator automatically sends less — exactly the opposite of real traffic, where users keep arriving regardless. An **open** generator sends requests at a fixed arrival rate whatever the response time, which matches public internet traffic. Closed tests hide overload.
- **Coordinated omission.** A related measurement bug: if a generator waits for a slow response before sending its next scheduled request, the requests that *would* have been sent during the stall are never measured, so the reported latency percentiles omit exactly the worst periods. Tools designed with this in mind (for example wrk2, and the arrival-rate executors in k6 and similar tools) schedule requests at fixed intervals and measure latency from the intended send time.
- **Too short.** A five-minute test misses memory leaks, garbage-collection build-up, log-disk filling and connection churn. A **soak test** runs at expected load for hours.

### Kinds of test

| Test | Load pattern | Question it answers |
|---|---|---|
| Load test | Step up to expected peak and hold | Do we meet the latency objective at planned load? |
| Stress test | Keep increasing past peak until failure | Where is the knee, what breaks first, does it fail gracefully? |
| Spike test | Jump from normal to many times normal in seconds | Do autoscaling, queues and limits absorb a sudden burst? |
| Soak test | Expected load for hours or days | Do leaks, fragmentation or slow growth appear over time? |

### Hands-on: finding the knee

The program simulates an open-loop load test against a server with 4 workers and an average service time of 10 ms — a theoretical maximum of 400 requests per second. It steps the arrival rate up and reports latency percentiles. A seeded random generator makes the output repeatable.

```js title="load-test-sim.js"
// A simulated load test: open-loop arrivals at a fixed rate against a
// server with 4 workers and a random service time averaging 10 ms.
// Seeded random numbers make every run print the same result.
let seed = 42;
function random() {               // mulberry32: small, seedable generator
  seed = (seed + 0x6d2b79f5) | 0;
  let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
  t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
  return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
}
const exp = (mean) => -mean * Math.log(1 - random());

function loadTest(ratePerSec, workers = 4, serviceMs = 10, n = 20_000) {
  const free = new Array(workers).fill(0);   // when each worker is next free
  const latencies = [];
  let t = 0;
  for (let i = 0; i < n; i++) {
    t += exp(1000 / ratePerSec);              // next arrival time, in ms
    free.sort((a, b) => a - b);
    const start = Math.max(t, free[0]);       // wait for the first free worker
    const end = start + exp(serviceMs);
    free[0] = end;
    latencies.push(end - t);
  }
  latencies.sort((a, b) => a - b);
  const pct = (p) => latencies[Math.floor(p * (n - 1))].toFixed(0);
  return `${String(ratePerSec).padStart(5)} req/s  ` +
    `util ${((ratePerSec * serviceMs) / (workers * 1000) * 100).toFixed(0).padStart(3)}%  ` +
    `p50 ${pct(0.5).padStart(4)} ms  p99 ${pct(0.99).padStart(5)} ms`;
}

for (const rate of [200, 280, 320, 360, 380, 420]) console.log(loadTest(rate));
```

```output
  200 req/s  util  50%  p50    8 ms  p99    49 ms
  280 req/s  util  70%  p50   10 ms  p99    55 ms
  320 req/s  util  80%  p50   14 ms  p99    75 ms
  360 req/s  util  90%  p50   19 ms  p99    86 ms
  380 req/s  util  95%  p50   34 ms  p99   160 ms
  420 req/s  util 105%  p50 1238 ms  p99  2458 ms
```

Up to about 80% utilisation, latency barely moves. Between 90% and 95% the p99 nearly doubles. Above 100%, the queue grows without limit: the reported latencies depend only on how long the test ran, because each new request waits behind all the unserved ones before it. If the latency objective were "p99 under 100 ms", the measured maximum would be about 360 requests per second — 90% of the theoretical 400 — and a 60–70% target would put normal peak at 220–250. With a closed-loop generator, the last line would never appear: the generator would slow down to match the server and report a comfortable latency, which is why open-loop testing matters.

### Closing the loop

The model predicts; the test measures; the difference teaches. If the test reaches the CPU limit at 1,200 requests per second where the model predicted 2,000, either CPU per request was underestimated (profile it) or something else is consuming CPU (logging, TLS, garbage collection). If latency rises while CPU is at 40%, the bottleneck is not CPU — look at pools, locks, downstream services and disk. After launch, production metrics replace test results as the source of truth, and the model is re-fitted to them. [[c13-load-testing]] covers the tooling, and [[d9-build-break-measure]] shows how the same loop appears in design practice.

```quiz
Q: A load test with 200 virtual users (each waits for a response before sending the next request) reports p99 latency of 120 ms at "maximum load". In production, a traffic spike drives p99 to 4 seconds. What is the most likely flaw in the test?
- [ ] The test should have used more virtual users
- [x] A closed-loop test slows its sending rate when the server slows, so it never pushed the server past its knee or measured the queueing that real open-loop traffic causes
- [ ] p99 is the wrong percentile; p50 would have predicted it
- [ ] Load tests cannot predict production behaviour at all
> With a fixed number of users who wait for responses, the arrival rate falls as latency rises, so the server can never be driven into the region where queues grow without bound. Real users keep arriving. More virtual users would raise the load but keep the same self-limiting flaw. An open-loop (fixed arrival rate) test, measured from intended send times, reveals the knee.
```

## Cost envelope and unit economics {#d8-cost-envelope}

The **cost envelope** is the estimated monthly cost of running a design, broken down by component. **Unit economics** divides that cost by a business unit — per million requests, per active user, per gigabyte stored, per order — so that it can be compared with revenue, with alternatives and over time. A design that works but costs more per user than the product earns per user is not a working design. Even when an interview does not ask about cost, a candidate who can say what dominates the bill and how to change it shows senior judgement.

### Building the envelope

The envelope is a table with one row per significant component: compute (per tier), databases, caches, object storage, bandwidth and CDN, observability (logs, metrics, traces — often surprisingly large), and managed services. Each row comes from the estimates already made: instance counts from the capacity plan, storage from [[d8-storage]], egress from [[d8-bandwidth]]. Prices come from the provider's price list for the chosen region and commitment; in early design, round placeholder prices are fine as long as they are labelled as such.

```js title="unit-economics.js"
// Unit economics: monthly cost per million requests and per active user.
// All prices are illustrative placeholders, not quotes from a provider.
const monthly = {
  'API instances (102 x $150)': 102 * 150,
  'database cluster': 12_000,
  'cache cluster': 3_000,
  'object storage (500 TB x $20/TB)': 500 * 20,
  'CDN + egress (2 PB x $10/TB)': 2_000 * 10,
  'logs, metrics, tracing': 6_000,
};
const requestsPerMonth = 30e9;     // ~11.6k req/s average
const mau = 20e6;

let total = 0;
for (const [item, cost] of Object.entries(monthly)) {
  total += cost;
  console.log(item.padEnd(34), ('$' + cost.toLocaleString('en-US')).padStart(9));
}
console.log('total'.padEnd(34), ('$' + total.toLocaleString('en-US')).padStart(9));
console.log('per million requests: $' + (total / (requestsPerMonth / 1e6)).toFixed(2));
console.log('per active user per month: $' + (total / mau).toFixed(4));
```

```output
API instances (102 x $150)           $15,300
database cluster                     $12,000
cache cluster                         $3,000
object storage (500 TB x $20/TB)     $10,000
CDN + egress (2 PB x $10/TB)         $20,000
logs, metrics, tracing                $6,000
total                                $66,300
per million requests: $2.21
per active user per month: $0.0033
```

With these placeholder prices, delivery (CDN and egress) is the largest line, compute second, and the whole system costs about a third of a cent per active user per month. Change the inputs and the conclusions move: double the image sizes and egress dominates; add a search cluster and it may become the largest line. The value of the envelope is not the total — which depends on prices you would look up — but knowing **which lines dominate**, because those are the only ones worth optimising.

### Units that make decisions possible

- **Cost per million requests** compares architectures. If a design change cuts CPU per request by 30%, it cuts the compute line by roughly 30% at the same traffic.
- **Cost per active user** compares with revenue per user. An ad-supported product earning a few dollars per user per year can afford very different infrastructure from a subscription product earning ten dollars a month.
- **Cost per stored GB per month** and **cost per delivered GB** for storage and media products, where bytes, not requests, drive the bill.
- **Marginal cost** — what one more user or one more feature adds — matters more than average cost when deciding whether to launch in a new region or add a heavy feature. Some costs (a database cluster sized for redundancy) are fixed up to a threshold and then step up; others (egress) scale linearly.

### Levers that change the envelope

Once the dominant lines are known, the standard levers are:

- **Do less work per request:** cache results, batch calls, cut payload sizes, compress, avoid fan-out ([[d8-fanout-amplification]]). These shrink compute, database and bandwidth together.
- **Move bytes to cheaper paths:** a CDN for cacheable content, direct uploads to object storage, lifecycle rules for old data ([[d8-retention-tiers]]).
- **Match capacity to demand:** autoscale stateless tiers so the 4 a.m. fleet is smaller than the 9 p.m. fleet; schedule batch work for off-peak hours.
- **Buy capacity more cheaply:** committed-use or reserved pricing for the steady baseline, and interruptible (spot or preemptible) instances for batch work that can tolerate being stopped.
- **Right-size:** instances chosen for the measured bottleneck (memory-optimised for caches, compute-optimised for CPU-bound APIs) rather than a default size.
- **Control observability volume:** sample traces, drop debug logs in production, limit high-cardinality metrics ([[c16-log-volume-cost]], [[c16-cardinality-cost]]).

Each lever has a cost of its own — engineering time, complexity, operational risk — so the envelope is also how you decide which lever is worth pulling. Saving 5% of a small line is not worth a quarter of engineering time; halving the largest line might be. [[d7-cost-performance]] covers the architectural trade-offs, and [[c15-cost-governance]] the organisational side.

```quiz
Q: A cost envelope shows: CDN and egress $40k/month, compute $25k, database $15k, logs $12k, cache $3k. The team proposes migrating the cache to a cheaper engine to save 40% of its cost. What is the best response?
- [ ] Approve it: a 40% saving is large
- [x] Point out that it saves about $1.2k of $95k; look first at egress (for example, image sizes or CDN hit ratio) and log volume, which are far larger
- [ ] Cut the database, because databases are always the most expensive component
- [ ] Ignore cost; it is not an engineering concern
> 40% of $3k is $1.2k, about 1.3% of the bill, and a migration has its own cost and risk. The envelope's purpose is to point effort at the dominant lines: egress here is 42% of the total, and logs are 13%. "Databases are always the most expensive" is a generalisation this envelope contradicts.
```

## Putting it together: a full requirements answer

For a read-heavy API with 60,000 requests/s at peak today and 90,000 planned, the requirements section of a design reads:

```text
API tier
  Mix: 80% cached reads (1.5 ms CPU), 15% search (12 ms), 5% writes (8 ms) → 3.4 ms CPU avg
  8-vCPU instance: CPU limit ≈ 2,350 req/s; pool of 15 DB connections,
    held ~10 ms per request on average → 1,500 req/s ← bottleneck
  Load test: SLO (p99 < 150 ms) met up to 1,500 req/s per instance
  90,000 ÷ (1,500 × 0.6) = 100 → 34 per zone × 3 = 102 instances; 88% of max after a zone loss

Database
  0.83 queries/request × 90k = ~75k queries/s before caching of search
  Writes: 4,500 writes/s × 6 queries = 27k write queries/s → too many for one primary
    unless batched; plan to shard orders by customer before reaching it
  Reads: read replicas for search, or move search to a dedicated search engine

Cost envelope (placeholder prices): ~$66k/month, ~$2.2 per million requests; egress the largest line
```

Notice the requirement that reshapes the design: the write load, multiplied by six queries per write, is too much for one primary. The arithmetic found a design problem before any code existed. That is the purpose of server requirements.

## In real systems

- **Capacity reviews.** Teams review capacity quarterly or before major events: current peak, growth trend, per-instance maximum from the latest load test, headroom per tier, and the date each tier hits its target. The output is a list of actions with deadlines, not a single number.
- **Autoscaling with floors and ceilings.** Stateless tiers scale on CPU, request rate or concurrency, with a minimum (so a quiet hour does not leave too few instances to absorb a spike) and a maximum (so a runaway client cannot scale the fleet until the database behind it collapses).
- **Continuous load testing.** Some organisations run regular load tests in pre-production on every major release, and some run controlled tests in production at low-traffic times, to catch performance regressions before users do ([[c13-perf-regressions]]).
- **Saturation signals in monitoring.** Utilisation and saturation of each resource (CPU, memory, pool usage, queue length, disk latency) sit next to traffic and latency on dashboards; the golden signals ([[d7-golden-signals]]) include saturation for this reason.
- **Cost reporting per team and per unit.** Mature organisations publish cost per request or per customer for each service and watch it as closely as latency.

## Trade-offs and alternatives

**Estimate first or measure first?** For a new system, estimation tells you whether the design is plausible and roughly how large it is; a load test then pins the numbers. For an existing system, measure and extrapolate. Skipping estimation and "just autoscaling" still needs limits — autoscaling scales the stateless tier, not the database behind it, and needs a maximum.

**Scale up or out?** Bigger instances reduce coordination and per-instance overhead and suit stateful tiers that are hard to split. More, smaller instances give finer-grained scaling and smaller blast radius per failure, and suit stateless tiers. Very small fleets suffer most from N+1 overhead; very large instances leave fewer, larger failure units. [[d4-horizontal-vs-vertical]] covers the general trade-off.

**Higher utilisation or lower latency?** Running hotter saves money and costs tail latency and resilience. Latency-sensitive user-facing paths justify lower targets; batch pipelines can run hot.

**Precision versus speed.** In an interview, one weighted average and one bottleneck are enough. In a production capacity plan, per-class models, load-test evidence and per-tier redundancy rules are expected.

## Common mistakes

- **Using average QPS.** Size for peak over a planning horizon that includes growth.
- **Using wall-clock latency as CPU time.** A request that takes 100 ms mostly waiting uses far less than 100 ms of CPU; but it holds threads, connections and memory for the full 100 ms.
- **Ignoring non-hardware limits.** Connection pools, thread pools, database `max_connections`, single-threaded components and hot rows often bind before CPU does.
- **Planning at 100%.** Latency explodes near saturation; plan for a target well below it and say why.
- **Forgetting zone failure and deploys.** A fleet that only fits when every instance is healthy will fail on the first bad day.
- **Load tests that cannot fail.** Closed-loop generators, tiny datasets, warm caches and a single endpoint all produce optimistic results.
- **Scaling the stateless tier into the database.** Autoscaling the API to 300 instances, each with a pool of 20 connections, asks the database for 6,000 connections.
- **Cost as an afterthought.** Not knowing which line dominates the bill means optimising the wrong thing.
- **False precision.** "103.7 instances" invites the question of where the 0.7 came from; round and state assumptions.

## Interview perspective

Server requirements usually come up as a follow-on to the traffic estimate: "So how many servers do you need?" A good answer is short and shows its reasoning.

**"How many application servers?"** State peak QPS (with growth), an assumed per-instance capacity expressed in its source ("about 4 ms of CPU per request, so roughly 2,000 per 8-core instance, but I'd confirm with a load test"), a utilisation target with its reason, and a redundancy rule. Then the count. Spend seconds on the arithmetic and words on the assumptions.

**"What would limit this server first?"** Walk the resources: CPU from CPU time per request, memory from in-flight requests or connections, network from response size, and pools from Little's law. Name the one that binds.

**"Why not run at 90%?"** Queueing: latency rises sharply near saturation. Failure tolerance: losing a zone moves its load to the others. Deploys and autoscaling lag. Then give a target and a short justification.

**"How would you validate this?"** A load test with a realistic mix and data size, open-loop arrival rate, measuring percentiles against the SLO; find the knee; soak test for leaks; compare with the model and update it.

**"What does it cost and how would you reduce it?"** Name the largest line and a lever for it. "Egress dominates; a CDN with a higher hit ratio and smaller images cut it more than any compute change."

> [!INTERVIEW] The phrase that signals experience
> "I'd plan at about 60% of the load-tested maximum per instance, so we survive losing a zone, and I'd cap autoscaling so the API can't overwhelm the database." That one sentence covers headroom, redundancy, validation and downstream protection.

## Practice

### Easy: size a stateless tier

Peak traffic is 24,000 requests/s and expected to grow 25% in the next year. Profiling shows 6 ms of CPU per request on 4-vCPU instances. The service runs in 3 zones and must survive losing one with survivors at no more than 90% CPU.

1. Compute the per-instance CPU limit and the instance count at a target that satisfies the zone rule.
2. Express the result as instances per zone.

> [!HINT] Approach
> Per-instance limit: 4 × 1,000 ÷ 6 ≈ 667 req/s. The zone rule allows a normal target of 90% × 2/3 = 60%, so 400 req/s per instance. Future peak 30,000 ÷ 400 = 75 instances, 25 per zone.

### Medium: find the hidden bottleneck

An order service on 8-vCPU instances uses 3 ms of CPU per request, has 400 worker threads, a database pool of 25 connections, and each request runs 4 queries of 3 ms each. Average wall-clock latency is 40 ms. Responses are 5 KB on a 10 Gbps interface.

1. Compute each limit per instance and name the bottleneck.
2. The team plans to "fix performance" by moving to 16-vCPU instances. What happens to capacity?
3. Propose two changes that would raise the real limit, and what each needs to check.

> [!HINT] Approach
> CPU: 8,000 ÷ 3 ≈ 2,667. Threads: 400 ÷ 0.04 = 10,000. Pool: 25 ÷ 0.012 ≈ 2,083 — the bottleneck. Network: 1.25 GB/s ÷ 5 KB = 250,000. Doubling cores raises the CPU limit, not the pool limit, so capacity stays at about 2,083. Larger pools (check the database's total connection budget across instances) or fewer and faster queries (batching, indexes) raise it.

### Hard: a capacity plan for a launch

A ticketing service expects a sale where 2 million users arrive within 10 minutes, each making about 15 requests (browse, seat map, hold, pay). The heaviest request, the seat-hold, is 1 of the 15, costs 20 ms of CPU, and writes to a seat table where each event's seats live on one database partition. Other requests average 2 ms of CPU and are cacheable.

1. Estimate peak QPS overall and for seat-holds, assuming arrivals are concentrated so that the busiest minute has 3× the average of the 10 minutes.
2. Size the API tier with a capacity model of the two classes.
3. Identify the bottleneck that adding instances cannot fix, and propose a design change (for example, a virtual waiting room that admits users at a controlled rate, or partitioning seats by section).
4. Design the load test you would run before the sale, including which type of test and how you would avoid coordinated omission.

> [!HINT] Approach
> 30 million requests in 600 s is 50,000/s average and about 150,000/s in the busiest minute; seat-holds are 1/15, about 10,000/s. CPU: (14 × 2 + 1 × 20) ÷ 15 = 3.2 ms average, so about 480 CPU-seconds per second, or 60 eight-core instances at 100% and about 100 at 60%. The single event partition receiving 10,000 contended writes per second is the bottleneck: a waiting room that admits users at the rate the seat store can handle turns an unbounded spike into a bounded queue. Run a spike test with an open-loop, fixed-arrival-rate generator measured from intended send times.

## Quick revision {#quick-revision}

- Instances = peak load ÷ (per-instance capacity × target utilisation), then round up per zone and add redundancy and growth.
- One line per tier: load unit, capacity per instance and its limiting resource, utilisation target, redundancy rule, count. Stateful tiers often give a date, not a count.
- Per-instance capacity = the smallest of: cores × 1,000 ÷ CPU ms per request; spare memory ÷ (memory per in-flight × latency); NIC bytes/s ÷ response bytes; pool size ÷ time held per request; threads ÷ latency; downstream limits.
- CPU time ≠ wall-clock time. Waiting holds threads, connections and memory, not CPU.
- Disk: IOPS for random small I/O, MB/s for sequential; commits need log flushes (group commit amortises them).
- M/M/1 response = service ÷ (1 − utilisation): ×2 at 50%, ×10 at 90%. Shared queues with many workers stay flat longer but still have a knee.
- Zone rule: normal utilisation ≤ emergency ceiling × (Z − 1) ÷ Z (3 zones, 90% ceiling → 60%). N+1/N+2 for small fleets.
- Also budget for rolling deploys, cold instances, autoscaling lag and spikes; stateful tiers get more headroom than stateless.
- Capacity model: per-class costs × traffic mix; shows which class dominates each resource.
- Load tests: realistic mix, data size and cache state; open-loop arrival rate; avoid coordinated omission; load, stress, spike and soak tests.
- Measured per-instance maximum = highest rate that still meets the latency SLO, not the rate at which it crashes.
- Cost envelope per component; unit economics per million requests, per user, per GB. Optimise the dominant lines; mind marginal and step costs.

## Key takeaways {#key-takeaways}

- A server's capacity is set by whichever resource runs out first, and that is often a pool, a lock or a downstream limit rather than the CPU.
- Plan for a utilisation target well below 100%, because latency rises sharply near saturation and the fleet must survive zone failures, deploys and spikes.
- A capacity model built from per-request costs and the traffic mix predicts the effect of change; a well-designed open-loop load test is what makes it trustworthy.
- Express the result as cost per unit so that it can be compared with revenue and alternatives, and spend optimisation effort on the largest lines of the bill.
- Good server requirements often reveal a design problem — a write path one primary cannot carry, a partition everyone contends on — before any code exists.
