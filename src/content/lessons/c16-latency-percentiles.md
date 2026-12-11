---
summary: Latency percentiles describe how long requests take across the whole distribution, not just the middle. You will learn what p50, p95 and p99 mean, why averages hide the slow requests users actually notice, and how to measure and aggregate percentiles correctly in production.
difficulty: intermediate
minutes: 45
objectives:
  - Explain what p50, p95, p99 and p99.9 mean and compute them from a list of durations
  - Show with a concrete example why an average can stay flat while users experience a regression
  - Estimate percentiles from histogram buckets and explain where the estimate can be wrong
  - Avoid the common measurement errors - averaging percentiles, dropping timeouts and coordinated omission
  - Choose a latency SLO and the percentile it should be based on
---

## Introduction

A search API reports an average latency of 40 ms. The dashboard is green, and yet the support team keeps hearing that search "sometimes hangs". Both are true. Most searches finish in 30 ms, but one in fifty hits a cold cache and takes two seconds. The average folds those slow searches into a single small number; the users who hit them do not experience an average.

**Latency** is the time between a request arriving and its response being sent (or, from the client's view, between sending and receiving). It is one of the four golden signals ([[c16-use-red-golden]]), and it is the one users feel most directly. The difficulty is that latency is not one number — every request has its own — so you need a way to summarise a distribution of thousands of values per second without losing what matters.

**Percentiles** are that summary. They answer "how slow is the request that is slower than X% of all requests?" This lesson explains how to read them, why the high ones (the **tail**) deserve most of your attention, why averages mislead, and how percentiles are computed from the histogram metrics introduced in [[c16-metrics]].

## Before you start

- **Metric types**, especially histograms and their buckets. See [[c16-histograms-summaries]].
- **Basic statistics vocabulary** — what a median is. The lesson defines the rest.
- **Labels** — percentiles are usually computed per route or per service. See [[c16-metric-labels]].

## The intuition

Think of the queue for a ride at a theme park, measured over a day. The typical visitor waits 20 minutes. But on the afternoon a ride broke down, a few hundred people waited two hours. If you report the average wait, those two hours are diluted by thousands of short waits and look like a few extra minutes. If you report "95% of visitors waited under 25 minutes, and 1% waited over 90", the breakdown is visible — and the people who waited 90 minutes are the ones writing complaints.

Percentiles describe the *shape* of the experience. The low ones tell you what is normal; the high ones tell you how bad it gets for the unlucky.

## p50 / p95 / p99 Tail Latency {#c16-p50-p95-p99}

A **percentile** of a set of measurements is the value below which a given percentage of the measurements fall. The **p99** latency is the duration that 99% of requests are faster than (or equal to); the other 1% are slower. Correspondingly:

| Percentile | Also called | What it describes |
|---|---|---|
| p50 | Median | The typical request: half are faster, half slower |
| p90 / p95 | | Nearly everyone, excluding the slow tail |
| p99 | Tail | The slowest 1 in 100 requests |
| p99.9 | Extreme tail | The slowest 1 in 1,000 |
| max | | The single slowest request — dominated by one-off events |

The high percentiles, from about p95 upward, are called **tail latency** because they describe the long tail on the right side of a latency distribution. Latency distributions are almost never symmetric: there is a hard lower limit (a request cannot be faster than the work it does) but no upper limit, because things like garbage collection pauses, lock contention, retries, cache misses and queueing can each add hundreds of milliseconds to an unlucky request.

### Computing a percentile

The simplest definition is the **nearest-rank method**: sort the values and take the one at position `ceil(p/100 × n)`, counting from 1. The program below builds 1,000 request durations with a realistic shape — most fast, 2.5% hitting a slow cache miss at 400 ms and 1.5% waiting behind a 2.5-second pause — and prints the summary statistics:

```java title="Percentiles.java"
import java.util.Arrays;

public class Percentiles {
    // Nearest-rank percentile: the smallest value with at least p% of samples at or below it.
    static long percentile(long[] sorted, double p) {
        int rank = (int) Math.ceil(p / 100.0 * sorted.length);
        return sorted[Math.max(rank, 1) - 1];
    }

    public static void main(String[] args) {
        long[] ms = new long[1000];
        for (int i = 0; i < ms.length; i++) {
            ms[i] = 20 + (i % 40);            // 960 fast requests: 20..59 ms
        }
        for (int i = 0; i < 25; i++) ms[i] = 400;   // 2.5% hit a slow cache miss
        for (int i = 25; i < 40; i++) ms[i] = 2500; // 1.5% wait behind a GC pause
        long[] sorted = ms.clone();
        Arrays.sort(sorted);
        double avg = Arrays.stream(ms).average().orElse(0);
        System.out.printf("average = %.1f ms%n", avg);
        double[] ps = {50, 90, 95, 97, 99, 99.9};
        String[] names = {"p50", "p90", "p95", "p97", "p99", "p99.9"};
        for (int i = 0; i < ps.length; i++) {
            System.out.println(names[i] + " = " + percentile(sorted, ps[i]) + " ms");
        }
        System.out.println("max = " + sorted[sorted.length - 1] + " ms");
    }
}
```

```output
average = 85.4 ms
p50 = 40 ms
p90 = 57 ms
p95 = 59 ms
p97 = 400 ms
p99 = 2500 ms
p99.9 = 2500 ms
max = 2500 ms
```

Read the output from top to bottom. The median, 40 ms, is the typical experience. p90 and p95 are still under 60 ms, because only 4% of requests are slow and p95 looks at the boundary of the slowest 5%. At p97 the cache misses appear, and at p99 the 2.5-second pause dominates. The average, 85.4 ms, describes no real request at all: it is twice the median and thirty times smaller than the tail.

Two lessons follow. First, **the percentile you watch decides which problems you can see**: an SLO on p95 would not notice this 2.5-second pause at all. Second, there are several definitions of percentile (nearest rank, linear interpolation between ranks, and others); on large samples they agree closely, but on small samples they differ, so do not compare a p99 from one tool with a p99 from another to the millisecond.

### Why the tail matters more than it looks

It is tempting to say "1% of requests is a rounding error". Three effects make it much larger in practice.

**Users make many requests.** Loading one page might trigger 30 API calls. If each has a 1% chance of being slower than p99, the chance that *at least one* is slow is `1 - 0.99^30`, about 26%. So a quarter of page loads include a p99-slow call, and the page is only as fast as its slowest required call.

**Fan-out multiplies it inside your system.** When a request to service A calls 100 backend shards in parallel and must wait for all of them, A's latency is the maximum of 100 samples. Its typical latency is close to each shard's p99. This is why large systems care about p99.9 on internal services: a rare event on one backend becomes a common event for the caller.

**The slow requests often belong to the most valuable users.** Customers with the largest carts, the longest histories or the most data hit the slowest code paths. Tail latency is frequently concentrated on exactly the users you least want to annoy.

### Choosing percentiles for SLOs and alerts

For user-facing request/response services, a common pattern is to watch p50 (is normal behaviour changing?) and p99 (is the tail getting worse?), and to set the latency SLO on p95 or p99 — for example "99% of checkout requests complete within 300 ms over 28 days" ([[c12-slos]]). p99.9 is worth tracking for high-traffic internal services and those that sit under heavy fan-out; for low-traffic endpoints it is too noisy, because with 500 requests an hour the p99.9 is decided by a single request.

That noise point generalises: a percentile needs enough samples to mean something. A p99 over a window with 50 requests is essentially the maximum. On low-traffic routes, use longer windows or alert on "fraction of requests slower than the threshold" instead.

When comparing a canary deployment with the stable version ([[c14-k8s-rolling-updates]]), compare their p99s side by side over the same window and traffic mix. A change that improves p50 while worsening p99 is a regression for the users who matter most.

### Estimating percentiles from histograms

Production systems do not sort every request's latency. They record a histogram ([[c16-histograms-summaries]]) and estimate percentiles from bucket counts. In Prometheus, with Spring Boot's HTTP histogram enabled:

```promql
histogram_quantile(
  0.99,
  sum by (le, uri) (rate(http_server_requests_seconds_bucket[5m]))
)
```

Read it from the inside out. `rate(...[5m])` turns each bucket counter into a per-second rate over the last five minutes. `sum by (le, uri)` adds those rates across every pod, keeping the bucket boundary (`le`) and the route — you must keep `le`, or there is nothing to compute a quantile from. `histogram_quantile(0.99, ...)` then finds the bucket that contains the 99th percentile and interpolates linearly within it.

The interpolation assumes requests are spread evenly inside a bucket, so the estimate can be off by up to the bucket's width. With buckets at 0.5 s and 1 s, a true p99 of 0.55 s may be reported as anything up to 1 s. Put bucket boundaries close together around your SLO threshold, and include buckets well above it, so that the tail lands in a bucket with a finite upper bound. Tools such as HdrHistogram and t-digest give much tighter estimates with bounded memory and are used inside some clients and backends.

## Why Averages Lie {#c16-avg-lies}

The **arithmetic mean** (average) of a set of latencies is their sum divided by their count. It is easy to compute and easy to aggregate, which is why it appears on so many dashboards. For latency it is the wrong summary in three distinct ways.

### 1. It describes no real request

Latency distributions are skewed: a long tail of slow requests pulls the mean far above the median. In the earlier example the mean was 85.4 ms while 95% of requests took under 60 ms and the slowest took 2,500 ms. Nobody experienced 85 ms. A mean is a good summary for a symmetric distribution such as the heights of adults; it is a poor one for a skewed distribution such as latency or income.

### 2. It can stay flat while users suffer

Because the mean blends fast and slow requests, a change that helps most users and badly hurts a few can leave it unchanged. Here everyone waits 100 ms before a deploy; afterwards 97% wait 40 ms and 3% wait 2 seconds:

```java title="AvgLies.java"
import java.util.Arrays;

public class AvgLies {
    static long p99(long[] values) {
        long[] s = values.clone();
        Arrays.sort(s);
        return s[(int) Math.ceil(0.99 * s.length) - 1];
    }

    static double avg(long[] values) {
        return Arrays.stream(values).average().orElse(0);
    }

    public static void main(String[] args) {
        long[] before = new long[100];
        long[] after = new long[100];
        for (int i = 0; i < 100; i++) {
            before[i] = 100;                  // everyone waits 100 ms
            after[i] = i < 97 ? 40 : 2000;    // most got faster, 3 got much slower
        }
        System.out.printf("before: avg %.1f ms, p99 %d ms%n", avg(before), p99(before));
        System.out.printf("after:  avg %.1f ms, p99 %d ms%n", avg(after), p99(after));

        // Averaging per-pod p99s is not the fleet p99.
        long[] podA = new long[900];
        long[] podB = new long[100];
        Arrays.fill(podA, 50);
        for (int i = 0; i < 100; i++) podB[i] = i < 90 ? 50 : 3000;
        long[] all = new long[1000];
        System.arraycopy(podA, 0, all, 0, 900);
        System.arraycopy(podB, 0, all, 900, 100);
        System.out.println("pod A p99 = " + p99(podA) + ", pod B p99 = " + p99(podB));
        System.out.println("mean of pod p99s = " + (p99(podA) + p99(podB)) / 2.0);
        System.out.println("true fleet p99 = " + p99(all));
    }
}
```

```output
before: avg 100.0 ms, p99 100 ms
after:  avg 98.8 ms, p99 2000 ms
pod A p99 = 50, pod B p99 = 3000
mean of pod p99s = 1525.0
true fleet p99 = 50
```

The first two lines are the regression an average cannot see. The mean even *improved* slightly, from 100 to 98.8 ms, while three users in every hundred now wait twenty times longer. An alert on average latency would stay quiet; an alert on p99 would fire.

### 3. Averaging percentiles is not a percentile

The second half of the program shows a related trap that catches experienced engineers. Pod A served 900 requests, all at 50 ms. Pod B served 100, of which 10 took 3 seconds. Each pod's p99 is correct for that pod. Their mean, 1,525 ms, suggests the fleet's tail is terrible. But in the combined 1,000 requests only 10 are slow — exactly 1% — so the fleet p99 is 50 ms. The 10 slow requests sit just beyond the p99 boundary.

The mean of percentiles ignores how many requests each pod served and cannot reconstruct where the combined boundary lies. It can be wrong in either direction. The fix is the one from the metrics lesson: aggregate **histogram buckets** across pods, then compute the percentile once. The same rule applies over time — the average of the last 60 one-minute p99 values is not the p99 of the hour.

### When the mean is still useful

The mean is not worthless; it answers a different question. Total work done is `mean × count`, so the mean is right for capacity arithmetic such as Little's Law ([[c16-rps-concurrency]]), for cost calculations, and for throughput of batch jobs. Plotting mean and median together is also informative: when the mean rises far above the median, the tail has grown. What the mean must not be is your only latency signal, or the basis of a latency SLO.

> [!MISTAKE] Using max as the fix
> Switching from average to maximum swings too far. The maximum is set by a single request — one GC pause, one retry storm — and jumps around so much that it cannot be alerted on. Percentiles sit between the two: robust to single outliers, sensitive to a growing tail.

## How measurement goes wrong

Percentiles are only as good as the samples behind them. Three measurement errors produce tail latency that looks better than reality.

**Timeouts that are never recorded.** If the code records a duration only when a response is produced, requests that time out or are cancelled vanish from the histogram. The slowest requests are exactly the ones dropped, so p99 improves as the outage worsens. Record the duration on every outcome, with a status label, in a `finally` block or through framework instrumentation that sees the final result.

**Coordinated omission.** A load-testing tool that sends a request, waits for the response, and only then sends the next one *coordinates* with the system under test. When the server stalls for 2 seconds, the tool sends nothing during the stall, so it records one slow request instead of the hundreds that real users, who do not wait for each other, would have experienced. The result understates the tail dramatically. Tools such as wrk2 and Gatling's open workload models avoid this by scheduling requests at a fixed rate and measuring from the *intended* send time. See [[c13-load-testing]].

**Measuring in the wrong place.** Server-side timing starts when the framework receives the request. Time spent queued in the load balancer, in the operating system's accept queue, or waiting for a free thread may not be included. Compare server-side percentiles with client-side or load-balancer measurements; a growing gap means waiting is happening before your timer starts.

## In real systems

A typical Spring Boot service enables `management.metrics.distribution.percentiles-histogram.http.server.requests=true`, so every endpoint exports buckets. The service's Grafana dashboard plots p50, p95 and p99 per route using `histogram_quantile`, usually precomputed with a recording rule ([[c16-recording-rules]]) because fleet-wide quantiles over many series are expensive to evaluate on every dashboard refresh. The latency SLO is written as a ratio — requests under the threshold divided by all requests — which can be computed exactly from the bucket at the threshold and feeds burn-rate alerts ([[c16-burn-rate-alerts]]).

When the tail grows, engineers follow it to the cause: an exemplar or a slow trace ([[c16-trace-driven-debug]]) shows which span took the time — a database query, a downstream call, a GC pause ([[c2-garbage-collection]]). Typical tail fixes include tighter timeouts with retries to another replica (hedged requests), cache warming, moving slow work off the request path, and tuning garbage collection.

## Trade-offs and alternatives

| Summary | Strength | Weakness |
|---|---|---|
| Mean | Cheap, aggregates exactly, right for capacity maths | Hides tail, describes no real request |
| Median (p50) | Robust typical value | Ignores the tail entirely |
| p95 / p99 | Captures the slow experiences users notice | Needs histograms; estimate depends on buckets; noisy at low traffic |
| p99.9 | Shows rare stalls that matter under fan-out | Needs large traffic to be stable |
| Max | Finds the single worst case | Too noisy to alert on |
| Apdex | Maps latency to a 0–1 satisfaction score from a threshold | Hides the actual durations; threshold is arbitrary |

For batch jobs, one run is one sample, so percentiles make little sense: record each run's duration as a gauge or histogram and alert on runs that exceed a deadline.

## Common mistakes

- **Alerting on average latency.** It misses tail regressions. Alert on p99 or on the fraction of requests over a threshold.
- **Averaging p99s across pods or across time.** It is not the fleet or period p99. Sum histogram buckets, then compute.
- **Dropping `le` in a `sum by`.** `histogram_quantile` needs the `le` label; without it the query returns nothing useful.
- **Bucket layout that misses the SLO.** No boundary near the threshold means a large estimation error exactly where you need accuracy.
- **Not recording failures and timeouts.** The tail looks healthier while users are getting errors.
- **Comparing percentiles across different traffic mixes.** A route serving mostly cached reads and a route doing writes have different shapes; compare like with like, per route.

## Interview perspective

**"What does p99 latency mean?"** 99% of requests are at least this fast; 1% are slower. A strong answer adds why it matters — fan-out and many requests per user turn a 1% tail into a common experience — and avoids the misconception that p99 is "the maximum divided by 100" or "99% of the maximum".

**"Average is 100 ms and p99 is 5 s. Is there a problem?"** Yes: a small fraction of requests are very slow, and the average hides it. Describe how you would find them: break p99 down by route and instance, then look at slow traces for the shared cause.

**"How do you compute p99 across 50 pods?"** Sum the histogram bucket rates across pods by `le`, then run `histogram_quantile`. Do not average the pods' p99s. Mention that the result is an estimate limited by bucket boundaries.

**Follow-up: "What is coordinated omission?"** A closed-loop load generator stops sending during a stall, so it records one slow request where real users would have produced many, understating the tail. The fix is an open-loop generator that measures from the intended send time.

## Practice

1. Given latencies `12, 15, 15, 18, 20, 22, 25, 30, 45, 900` ms, compute the mean, p50 and p90 with the nearest-rank method. Which describes a real user best?
2. A page makes 20 independent backend calls. What fraction of page loads include at least one call slower than that backend's p99?
3. Your histogram has buckets at 0.1, 0.5, 1 and 5 seconds and the SLO is 300 ms. Explain the problem and propose a better layout.
4. Modify `AvgLies` so pod B serves 500 requests with 10 slow ones. What are the pod p99s, their mean, and the fleet p99 now?
5. Find where a timer is recorded in one of your own services and check whether exceptions and timeouts are included.

```quiz
Q: A deploy makes 97% of requests faster and 3% much slower. Which metric is most likely to miss the regression?
- [x] Average latency
- [ ] p99 latency
- [ ] Fraction of requests over the SLO threshold
- [ ] p97 latency
> The average blends the many faster requests with the few slower ones and can stay flat or even improve, as the program showed (100 ms to 98.8 ms). p99 and p97 look directly at the slow tail, and the over-threshold fraction counts the slow requests explicitly.
```

```quiz
Q: Pod A's p99 is 50 ms and pod B's p99 is 3,000 ms. What is the p99 across both pods?
- [ ] 1,525 ms, the average of the two
- [ ] 3,000 ms, the larger of the two
- [x] It cannot be known from these two numbers; it depends on how many requests each pod served and their full distributions
- [ ] 50 ms, because pod A is healthy
> Percentiles do not combine arithmetically. In the lesson's example the fleet p99 was 50 ms because pod B handled only 10% of traffic, but with different traffic shares it could be much higher. You need the underlying histogram buckets from both pods.
```

```quiz
Q: Why does recording latency only for successful responses make p99 look better during an incident?
- [ ] Successful responses are always slower than failures
- [x] Timeouts and cancelled requests are usually the slowest, so dropping them removes the tail from the data
- [ ] Prometheus ignores histograms that contain errors
- [ ] Failed requests are counted twice
> A request that times out took at least the timeout duration, often the longest in the window. If it is never recorded, the histogram only contains requests that finished, so the tail appears to shrink exactly when users are suffering.
```

## Quick revision {#quick-revision}

- pN = value that N% of requests are at or below. p50 = median, p95/p99 = tail, p99.9 = extreme tail.
- Latency distributions are right-skewed; the mean sits above the median and describes no real request.
- Tail matters more than 1% suggests: many calls per page (`1 - 0.99^n`) and fan-out turn rare slowness into common slowness.
- The percentile you watch decides what you can see: p95 can miss a problem affecting 1.5% of requests.
- **Averages lie**: they can stay flat while a few users get much slower; averaging percentiles across pods or time is not a percentile.
- Fleet percentile: `histogram_quantile(0.99, sum by (le, ...) (rate(..._bucket[5m])))`; accuracy limited by buckets; put a bucket at the SLO.
- Record timeouts and errors; beware coordinated omission in load tests; compare server-side with client-side timing.
- Mean is still right for capacity maths (Little's Law) and cost.

## Key takeaways {#key-takeaways}

- Latency is a distribution, and percentiles describe its shape: p50 for the typical request, p95/p99 for the slow ones users remember.
- The tail grows in importance with every call a page makes and every backend a request fans out to.
- Averages hide tail regressions and percentiles cannot be averaged; aggregate histogram buckets and compute the percentile once.
- Percentile estimates from histograms are only as accurate as the bucket boundaries around the value you care about.
- Measure every request including failures, and make sure your measurement starts where the user's wait starts.
