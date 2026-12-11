---
summary: Throughput is how much work a system completes per unit of time. You will learn how to measure it, how it relates to latency and concurrency through Little's Law, why latency explodes as a system approaches its capacity, and how to use throughput for load testing and autoscaling.
difficulty: intermediate
minutes: 45
objectives:
  - Measure throughput from counters and distinguish offered load from completed work
  - Apply Little's Law to relate requests per second, latency and requests in flight
  - Explain why latency grows sharply as utilisation approaches 100% and identify the knee of the curve
  - Find a service's sustainable capacity with a load test and choose autoscaling targets from it
  - Diagnose a throughput plateau by locating the saturated resource
---

## Introduction

A service handles 100 requests per second in 50 ms. Will it handle 500? Latency alone cannot tell you. **Throughput** — the amount of work completed per unit of time — is the other half of the performance picture. For a web service it is usually measured in **requests per second (RPS)**; for a queue consumer, messages per second; for a batch pipeline, records or bytes per second.

Throughput matters because every system has a maximum. Below it, extra traffic is served with little change in latency. Near it, latency rises sharply, queues build up, and eventually requests time out. Knowing where that point is — and how far your peak traffic is from it — is the basis of capacity planning, load-test acceptance criteria and autoscaling. In the four golden signals ([[c16-use-red-golden]]) throughput appears as **traffic**.

## Before you start

- **Counters and `rate()`** — throughput is the rate of a request counter. See [[c16-counters-gauges]].
- **Latency percentiles** — throughput is always judged together with latency. See [[c16-latency-percentiles]].
- **Thread pools** — the concurrency limit inside most Java services. See [[c3-thread-pools]].

## The intuition

Think of a motorway. At 3 a.m. there are few cars and each drives at full speed. As traffic grows, more cars pass each hour and speed barely changes. Then, at some density, cars start braking for each other; adding more cars no longer increases how many pass per hour, and journey times shoot up. Push further and a jam forms where *fewer* cars get through than before.

That curve — throughput rising with load until a **knee**, then flattening while latency climbs — describes nearly every computer system too. The goal is to run below the knee with enough headroom for peaks.

## Measuring throughput

Throughput comes from a counter of completed work. In Prometheus, with Spring Boot's HTTP metrics ([[c16-micrometer]]):

```promql
sum by (uri) (rate(http_server_requests_seconds_count[1m]))
```

This is the per-route RPS summed over all instances. Three distinctions make the number meaningful.

**Offered load vs completed work.** *Offered load* is what clients send; *throughput* is what the service finishes. Below capacity they are equal. Above it, they diverge: work queues up or is rejected. A request counter incremented on completion shows throughput; edge metrics such as load balancer request counts show offered load. A gap between them means the service is falling behind.

**Good throughput.** A service returning `503` very quickly can show high RPS while doing no useful work. Measure successful throughput (or *goodput*) alongside total throughput, and always read throughput with error rate ([[c16-error-rates]]) and latency.

**Not all requests are equal.** 1,000 RPS of cached reads and 1,000 RPS of report generation are different loads. Break throughput down by route, and for capacity work consider payload size as well as request count.

## RPS, Concurrency & Saturation Link {#c16-rps-concurrency}

Three quantities describe a running service: how many requests arrive per second (**throughput**, written λ), how long each spends inside (**latency**, W), and how many are inside at once (**concurrency**, L — requests in flight). They are not independent.

### Little's Law

**Little's Law** states that, for any stable system averaged over a long enough period:

```text
L = λ × W
concurrency = throughput × average latency
```

It holds regardless of the arrival pattern or the order requests are served in, as long as the system is stable (on average, as much leaves as arrives). Note that W is the **mean** latency — one of the places where the average is the right statistic ([[c16-avg-lies]]).

```java title="LittlesLaw.java"
public class LittlesLaw {
    public static void main(String[] args) {
        double rps = 800;          // arrival rate (lambda)
        double latencySec = 0.120; // average time each request spends in the service
        System.out.printf("requests in flight = %.0f%n", rps * latencySec);

        // A dependency slows down; traffic is unchanged.
        System.out.printf("in flight at 600 ms = %.0f%n", rps * 0.600);

        // With a fixed pool of 200 threads, the most the service can complete is:
        int threads = 200;
        System.out.printf("max throughput at 120 ms = %.0f rps%n", threads / latencySec);
        System.out.printf("max throughput at 600 ms = %.0f rps%n", threads / 0.600);
    }
}
```

```output
requests in flight = 96
in flight at 600 ms = 480
max throughput at 120 ms = 1667 rps
max throughput at 600 ms = 333 rps
```

The first line is the everyday use: at 800 RPS and 120 ms, about 96 requests are in progress at any moment, so a pool of 200 worker threads is comfortably enough. The second shows why slow dependencies are dangerous. Traffic has not changed, but a downstream call slowed so that requests now take 600 ms, and 480 requests want to be in flight. The service has only 200 threads.

Rearranging the law gives the **capacity** of a concurrency-limited service: `λ_max = L_max / W`. With 200 threads and 600 ms per request, the service can complete at most 333 RPS, far below the 800 arriving. The remaining requests wait in a queue, which adds to their latency, which lowers capacity further. This is how a slow database query turns into a full outage in an unrelated service: concurrency is a fixed resource, and latency decides how much throughput it can buy.

The same arithmetic sizes resources. A database connection pool ([[c7-hikari-pgbouncer]]) must hold `queries per second × average query time` connections, plus headroom. A Kafka consumer group needs enough consumers that `messages per second × processing time` fits within them.

### Utilisation and queueing: the knee

**Utilisation** is the fraction of time a resource is busy: `throughput / capacity`. Intuition says a server at 90% utilisation still has 10% to spare. Queueing theory says otherwise. When requests arrive at random times, they sometimes arrive in bunches, and a bunch has to wait even if the average load is below capacity. The closer utilisation gets to 100%, the longer the queues that bunches create.

For the simplest model (one server, random arrivals, random service times — the M/M/1 queue), the mean time in the system is `service time / (1 - utilisation)`:

```java title="QueueKnee.java"
public class QueueKnee {
    public static void main(String[] args) {
        double serviceMs = 10;                  // one server needs 10 ms per request
        double capacity = 1000 / serviceMs;     // so it can complete 100 requests/s
        System.out.println("arrivals/s  utilisation  avg time in system (ms)");
        for (double lambda : new double[] {10, 50, 70, 80, 90, 95, 99}) {
            double rho = lambda / capacity;
            double w = serviceMs / (1 - rho);   // M/M/1 mean time in system
            System.out.printf("%10.0f  %10.0f%%  %12.0f%n", lambda, rho * 100, w);
        }
    }
}
```

```output
arrivals/s  utilisation  avg time in system (ms)
        10          10%            11
        50          50%            20
        70          70%            33
        80          80%            50
        90          90%           100
        95          95%           200
        99          99%          1000
```

From 10% to 50% utilisation latency doubles; from 90% to 99% it grows tenfold. Real systems are not exactly M/M/1, but the shape is general: **latency stays flat, bends at a knee, then rises steeply** as utilisation approaches 100%. That is why capacity targets leave headroom — running a web tier at 60–70% of measured capacity, not 95%.

### Saturation: when arrivals exceed capacity

Once offered load exceeds capacity, the system is **saturated**. Throughput stops rising (it is capped at capacity) and the excess accumulates as a backlog:

```java title="Backlog.java"
public class Backlog {
    public static void main(String[] args) {
        int capacityPerSec = 1200;
        int[] offered = {1000, 1100, 1300, 1500, 1500, 1200, 1000, 900};
        long queue = 0;
        System.out.println("sec offered completed queued");
        for (int t = 0; t < offered.length; t++) {
            long work = queue + offered[t];
            long done = Math.min(work, capacityPerSec);
            queue = work - done;
            System.out.printf("%3d %7d %9d %6d%n", t, offered[t], done, queue);
        }
    }
}
```

```output
sec offered completed queued
  0    1000      1000      0
  1    1100      1100      0
  2    1300      1200    100
  3    1500      1200    400
  4    1500      1200    700
  5    1200      1200    700
  6    1000      1200    500
  7     900      1200    200
```

Three observations generalise. During the overload (seconds 2–4), completed throughput sits flat at 1,200 — **a throughput graph that plateaus while traffic grows is the signature of saturation**. The backlog keeps growing as long as arrivals exceed capacity, and every queued request waits longer. And the backlog persists after traffic drops back to exactly capacity (second 5); it only drains when load falls *below* capacity. With timeouts in the real world, many queued requests would expire before being served, wasting the work. This is why bounded queues and load shedding ([[c12-bounded-queues]], [[c12-load-shedding]]) reject excess early instead of letting it pile up.

Saturation shows up first on whichever resource runs out: CPU, threads, database connections, disk I/O or a downstream service. Finding *which* is the subject of [[c16-saturation-signals]].

## Finding capacity with load tests

A load test measures the throughput a service sustains while meeting its latency SLO ([[c13-load-testing]]). The usual procedure:

1. Use a realistic mix of routes and payloads, taken from production traffic, not one cheap endpoint.
2. Warm up first. A Java service runs slower until the JIT compiler has optimised hot code and caches are filled; measure only after a warm-up period.
3. Ramp offered load in steps (say 100, 200, ... RPS), holding each long enough for latency to settle.
4. At each step record throughput, error rate, p99 latency and resource utilisation.
5. The **sustainable capacity** is the highest step where p99 still meets the SLO and errors stay within budget — usually just before the knee.

A typical result: throughput rises linearly to 1,200 RPS per instance then flattens, while p99 jumps from 80 ms to 2 s. Capacity is about 1,200 RPS; a safe operating target is perhaps 800 RPS per instance.

Make sure the load generator itself is not the bottleneck — a single client machine can run out of CPU or connections before the service does — and use an open-loop generator that sends at a fixed rate so you avoid coordinated omission ([[c16-p50-p95-p99]]).

## Throughput as a scaling signal

Autoscaling adds instances when load rises ([[c15-auto-scaling]]). CPU utilisation is the default signal, and it works for CPU-bound services. Many web services are I/O-bound — they spend their time waiting on databases and other services — so they saturate threads or connections long before CPU. For those, **requests per instance** is a better signal: AWS target tracking on `ALBRequestCountPerTarget` set to the safe target from the load test (800 in the example) adds instances before the knee. Queue consumers scale on backlog or lag rather than CPU.

Scaling takes time — launching instances, JVM startup, warm-up — so the target must leave headroom for traffic growth during that delay.

## In real systems

A team preparing for a sales event load-tests checkout at three times last year's peak. Throughput flattens at 900 RPS per pod with CPU at only 40%. Little's Law points at the cause: the HikariCP pool has 20 connections and each checkout holds a connection for 22 ms on average, so the pool can serve about 20 / 0.022 ≈ 900 queries per second. Raising the pool is not free — the database has its own connection limit — so the team removes one query from the hot path, which shortens connection hold time and raises the ceiling. The bottleneck then moves to CPU, which autoscaling handles.

That pattern — the bottleneck moving from one resource to the next as each is fixed — is normal. Document the measured capacity and the limiting resource for each service so the next review starts from facts.

## Trade-offs and alternatives

Throughput alone is a misleading target: a service can raise throughput by batching or queuing more work and get worse latency for each user. Optimise for **throughput at an acceptable latency**, not maximum throughput. Concurrent-users figures from product teams need converting to RPS using think time (time between a user's requests) before they mean anything for capacity. And aggregate RPS hides hot endpoints; capacity is often limited by one expensive route.

## Common mistakes

- **Celebrating peak RPS without latency.** The highest throughput is usually reached in saturation, with terrible latency.
- **Load-testing a single cheap endpoint.** Capacity for real traffic will be much lower.
- **Measuring a cold JVM.** Results from the first minute understate steady-state throughput.
- **Assuming 90% utilisation leaves 10% spare.** Queueing makes latency rise steeply well before 100%.
- **Scaling an I/O-bound service on CPU.** It saturates threads or connections first; scale on request count or concurrency.
- **Unbounded queues.** They hide saturation until requests time out in bulk.

## Interview perspective

**"Throughput vs latency?"** Throughput is work per unit of time; latency is time per unit of work. They are linked through concurrency by Little's Law, and near capacity rising throughput costs sharply rising latency.

**"State Little's Law and use it."** `L = λW`. Example: 2,000 RPS at 50 ms average means 100 requests in flight, so a pool of 100 threads is already full. Strong answers show capacity falling when latency rises with fixed concurrency.

**"How do you find a service's maximum throughput?"** Ramp load with a realistic mix after warm-up, record throughput, p99 and errors, and find the knee where p99 breaks the SLO; then find the saturated resource.

**Follow-up: "Autoscale on CPU or RPS?"** CPU for compute-bound work; request count per instance (or concurrency) for I/O-bound web services; queue lag for consumers. Combining signals is common.

## Practice

1. A service receives 1,500 RPS with an average latency of 80 ms. How many requests are in flight? What happens to that number if latency rises to 400 ms?
2. A Tomcat pool has 200 threads and requests average 250 ms. What is the maximum throughput?
3. Using `QueueKnee`, find the utilisation at which mean latency is four times the service time.
4. Change `Backlog` so capacity is 1,400. When does a backlog form, if at all?
5. A load test shows throughput flat at 600 RPS with CPU at 35%. List three resources to inspect next and the metric for each.

```quiz
Q: A service with 100 worker threads normally handles 1,000 RPS at 50 ms. A database slows down and requests now take 200 ms. What is the service's maximum throughput?
- [ ] 1,000 RPS, because traffic has not changed
- [ ] 2,000 RPS
- [x] 500 RPS
- [ ] 100 RPS
> By Little's Law, maximum throughput = concurrency limit / latency = 100 / 0.2 s = 500 RPS. Traffic is still 1,000 RPS, so half the requests queue or fail. Latency decides how much throughput a fixed number of threads can deliver.
```

```quiz
Q: Why do capacity plans keep utilisation well below 100%?
- [ ] Monitoring stops working above 90%
- [x] With variable arrivals, queueing delay grows sharply as utilisation approaches 100%
- [ ] Servers draw more power above 70%
- [ ] Little's Law only holds below 50% utilisation
> Requests arrive in bursts, and bursts wait even when average load is under capacity. In the M/M/1 model latency doubles between 90% and 95% and grows tenfold between 90% and 99%. Little's Law holds at any utilisation for a stable system.
```

```quiz
Q: Offered load keeps rising but completed throughput is flat and p99 latency is climbing. What does this indicate?
- [ ] The load balancer is dropping metrics
- [ ] The service has become more efficient
- [x] The service is saturated: some resource is at capacity and excess work is queueing
- [ ] Traffic has fallen
> A plateau in completed work while offered load grows is the signature of saturation: throughput is capped at capacity and the backlog adds waiting time to each request. The next step is finding which resource — CPU, threads, connections or a dependency — is full.
```

## Quick revision {#quick-revision}

- Throughput = completed work per unit time: `sum(rate(..._count[1m]))`.
- Offered load (what arrives) vs throughput (what completes); a gap means queueing or rejection.
- Read throughput with error rate (goodput) and latency, per route.
- **Little's Law**: `L = λ × W` (concurrency = throughput × mean latency); capacity with fixed concurrency = `L_max / W`.
- Slower dependencies raise in-flight requests and cut capacity of fixed pools.
- Queueing: latency ≈ `service time / (1 - utilisation)` in M/M/1; knee well before 100%.
- Saturation: throughput plateaus, backlog grows while arrivals exceed capacity and drains only below it.
- Load test: realistic mix, warm-up, ramp, record p99/errors, capacity = last step meeting the SLO.
- Scale I/O-bound web tiers on requests per instance; CPU-bound on CPU; consumers on lag.

## Key takeaways {#key-takeaways}

- Throughput tells you how much work a system does; it is meaningful only alongside latency and errors.
- Little's Law ties throughput, latency and concurrency together and explains why slow dependencies exhaust thread and connection pools.
- Latency rises steeply as utilisation approaches 100%, so sustainable capacity lies before the knee, not at the maximum.
- A throughput plateau under rising load means saturation; find the full resource rather than adding load.
- Load tests find capacity, and that capacity sets autoscaling targets with headroom.
