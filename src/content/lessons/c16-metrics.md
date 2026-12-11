---
summary: Metrics turn millions of individual events into a few cheap numbers over time, so you can draw dashboards, fire alerts and set SLOs. You will learn the four metric types, how labels multiply cost, how metrics travel from your process to a database, and how Spring Boot publishes them through Micrometer.
difficulty: intermediate
minutes: 60
objectives:
  - Choose between a counter, gauge, histogram and summary for a given measurement and justify the choice
  - Explain how Prometheus turns a counter into a per-second rate and why counter resets do not break it
  - Calculate the number of time series a metric produces and spot labels that cause a cardinality explosion
  - Compare pull-based and push-based collection and pick one for a service, a batch job and a serverless function
  - Instrument a Spring Boot 3 service with Micrometer counters, gauges and timers that export to Prometheus
---

## Introduction

Imagine an order service handling 2,000 requests per second. Someone asks a simple question: "Did checkout get slower after this morning's deploy?" You could search the logs, but that means reading roughly 170 million log lines for a single day and computing durations from them. It is slow, expensive, and you would have to do it again for every question.

A **metric** answers the same question differently. Instead of keeping every event, the service keeps a handful of numbers that it updates as events happen: how many requests it has served, how many failed, how long they took, grouped into a few ranges. Every few seconds a monitoring system records those numbers with a timestamp. A sequence of (timestamp, value) pairs for one named measurement is a **time series**, and a metrics system is a database built to store and query millions of them cheaply.

Because the service only sends a few numbers rather than a record per request, the cost of a metric does not grow with traffic. A counter that has been incremented once and a counter incremented a billion times are both a single number. That is why metrics are the backbone of dashboards, alerting, autoscaling and Service Level Objectives (SLOs): they are cheap enough to keep for every service, all the time.

The price is detail. A metric can tell you that 0.4% of checkout requests failed in the last five minutes; it cannot tell you *which* requests or why. That is the job of logs ([[c16-structured-logging]]) and traces ([[c16-tracing]]). The three work together: metrics tell you *that* something is wrong and roughly where, traces and logs explain the specific case.

This lesson covers the building blocks every later observability topic depends on: the metric types, labels, how metrics are collected, and how a Java service publishes them.

## Before you start

- **What observability is for** — the difference between metrics, logs and traces. See [[c16-three-pillars]].
- **Basic Spring Boot** — beans, constructor injection and `application.properties`. The Micrometer section builds on [[c6-actuator]].
- **HTTP status codes** — the difference between `4xx` and `5xx` responses, used in the label examples.

## The intuition

Think of a hospital patient's chart. A nurse does not record every heartbeat; she writes down the pulse, temperature and blood pressure every hour. From that chart a doctor can see a fever developing over the night without having watched the patient continuously. The chart is useful because it is *summarised* and *regular*.

Metrics are the same chart for software. The service keeps running totals (requests served, bytes sent), current readings (memory in use, queue length) and distributions (how many requests took under 100 ms, under 250 ms, and so on). A collector reads them on a fixed schedule. Dashboards draw the trends, and alerts fire when a line crosses a threshold.

The analogy stops working in one place: a nurse's reading of the pulse is a snapshot, and if she misses an hour the information is gone. A well-designed metric such as a counter is *cumulative*, so a missed reading loses nothing — the next reading still contains everything that happened. That property shapes how the main metric types are designed.

## What a metric looks like

In Prometheus, the most widely used open-source metrics system, a metric is a name plus a set of key-value **labels**. Each distinct combination of name and label values is its own time series:

```text title="Prometheus exposition format"
# TYPE http_server_requests_seconds_count counter
http_server_requests_seconds_count{method="GET",uri="/orders/{id}",status="200"} 18233
http_server_requests_seconds_count{method="GET",uri="/orders/{id}",status="404"} 120
http_server_requests_seconds_count{method="POST",uri="/orders",status="201"} 4410
# TYPE jvm_memory_used_bytes gauge
jvm_memory_used_bytes{area="heap",id="G1 Old Gen"} 1.43e8
```

The application exposes this text on an HTTP endpoint. Prometheus fetches it every 15 or 30 seconds, attaches a timestamp, and appends one sample to each series. Queries in PromQL ([[c16-promql-basics]]) then compute rates, ratios and percentiles across those series.

Two common frameworks organise *which* metrics to collect. The **RED method** (Rate, Errors, Duration) lists what to measure for every request-driven service. The **USE method** (Utilisation, Saturation, Errors) lists what to measure for every resource such as a CPU, a disk or a connection pool. Google's Site Reliability Engineering book calls latency, traffic, errors and saturation the **four golden signals**. All three are covered in [[c16-use-red-golden]]; this lesson provides the instruments they are built from.

## Counters & Gauges {#c16-counters-gauges}

Counters and gauges are the two simplest metric types, and choosing the wrong one is one of the most common instrumentation mistakes.

### Counters

A **counter** is a number that only goes up: requests served, errors raised, bytes written, messages consumed. The service increments it every time the event happens and never decreases it. The only time a counter goes down is when the process restarts and the in-memory value starts again from zero.

That sounds limited, because nobody wants to know that the service has handled 18,233 requests since it started. What you want is "requests per second right now". The trick is that the monitoring system derives that from the counter. If the counter read 1,000 at 12:00:00 and 1,600 at 12:01:00, then 600 requests happened in that minute, which is 10 per second. In PromQL this is `rate(http_requests_total[1m])`.

Storing the cumulative total instead of "requests in the last interval" has two benefits:

1. **Missed scrapes lose nothing.** If Prometheus misses one collection, the next value still includes every request, so the rate over a longer window is still correct.
2. **Any window works.** You can compute a rate over 1 minute, 5 minutes or 1 hour from the same series. If the service sent per-interval deltas instead, the interval would be fixed by the sender.

The restart case is handled by **counter reset detection**: when a value is *lower* than the previous one, Prometheus assumes the process restarted, and treats the new value as counted from zero. The program below does the same arithmetic on six scrapes taken 15 seconds apart, with a restart after the fourth:

```java title="CounterRate.java"
public class CounterRate {
    // Prometheus-style increase(): a drop in a counter means the process restarted,
    // so the new value is counted from zero instead of producing a negative delta.
    static double increase(double[] samples) {
        double total = 0;
        for (int i = 1; i < samples.length; i++) {
            double delta = samples[i] - samples[i - 1];
            total += delta >= 0 ? delta : samples[i];
        }
        return total;
    }

    public static void main(String[] args) {
        // http_requests_total scraped every 15 s; the pod restarts after the 4th scrape
        double[] scrapes = {1000, 1150, 1300, 1450, 40, 190};
        double windowSeconds = 15 * (scrapes.length - 1);
        double naive = scrapes[scrapes.length - 1] - scrapes[0];
        double inc = increase(scrapes);
        System.out.println("naive last - first = " + naive);
        System.out.println("reset-aware increase = " + inc);
        System.out.printf("rate = %.1f requests/second%n", inc / windowSeconds);
    }
}
```

```output
naive last - first = -810.0
reset-aware increase = 640.0
rate = 8.5 requests/second
```

Subtracting the first sample from the last gives a negative number of requests, which is nonsense. The reset-aware version adds 150 + 150 + 150, then sees the drop from 1,450 to 40 and counts those 40 as new requests, then adds 150 more: 640 in total. The real `rate()` function also extrapolates slightly to the edges of the window, so its answer can differ a little from this simplified one, but the reset logic is the same.

This is also why you must **never apply `rate()` to a gauge**, and never use a gauge for something that should be a counter. If you store "requests in the last 10 seconds" as a gauge, every dip looks like a reset to `rate()`, and missed scrapes silently drop data.

> [!MISTAKE] Decrementing a counter
> A counter that goes down for any reason other than a restart breaks rate calculations. If the value can legitimately fall — active sessions, items in a cart — it is a gauge. If you want "net change", use two counters (`items_added_total`, `items_removed_total`) and subtract their rates.

### Gauges

A **gauge** is a reading of a current value that can go up or down: heap memory in use, number of threads, queue length, open database connections, temperature. Each scrape records the value at that instant, and nothing is accumulated between scrapes.

Because a gauge is a snapshot, it can miss what happens between readings. A queue that fills to 10,000 items and drains within 5 seconds may never be seen by a 15-second scrape. For short spikes you either scrape more often, track the maximum since the last scrape, or record a counter of the events that cause the spike (items enqueued, items rejected).

Gauges are queried directly or with functions that make sense for levels: `avg_over_time`, `max_over_time`, and `deriv` (slope). Summing gauges across instances is fine when the quantity adds up — total queue depth across pods — but averaging a percentage gauge such as CPU utilisation across instances of different sizes can mislead.

### Choosing between them

| You want to know | Type | Example name |
|---|---|---|
| How many times something happened, as a rate | Counter | `http_requests_total`, `orders_failed_total` |
| How much of something has been processed | Counter | `bytes_sent_total`, `kafka_records_consumed_total` |
| How much of something exists right now | Gauge | `jvm_memory_used_bytes`, `queue_size` |
| A configured limit, for comparison | Gauge | `hikaricp_connections_max` |
| When something last happened | Gauge holding a timestamp | `last_successful_backup_timestamp_seconds` |

The test is short: *can the value go down during normal operation?* If yes, gauge. If no, counter. By Prometheus convention, counter names end in `_total` and include the unit when there is one (`_bytes_total`, `_seconds_total`).

## Histograms, Summaries & Buckets {#c16-histograms-summaries}

Counters and gauges hold a single number. For latency or payload size you need the *distribution*: how many requests took under 50 ms, how many over 1 second. An average cannot tell you that, because one 10-second request and a hundred 10-millisecond ones average to about 109 ms, a value no real request had (see [[c16-avg-lies]]). Histograms and summaries are the two ways to record a distribution.

### Histograms

A **histogram** sorts each observation into **buckets** with fixed upper bounds chosen in advance, for example 50 ms, 100 ms, 250 ms, 500 ms, 1 s and infinity. In Prometheus the buckets are **cumulative**: the bucket labelled `le="0.25"` (less than or equal to 0.25 seconds) counts every request that took 0.25 s or less, including those also counted in the 0.1 bucket. A histogram is therefore a set of counters:

- `http_request_duration_seconds_bucket{le="..."}` — one counter per bucket, including `le="+Inf"`
- `http_request_duration_seconds_count` — the total number of observations (equal to the `+Inf` bucket)
- `http_request_duration_seconds_sum` — the sum of all observed values, so `sum / count` gives the mean

Because every part is a counter, histograms inherit counter properties. You can compute them over any time window with `rate()`, and — most importantly — **you can add histograms from different instances together** bucket by bucket. Ten pods' histograms summed give the histogram of the whole fleet, and a percentile from that is the true fleet percentile, within bucket accuracy.

To get a percentile, PromQL's `histogram_quantile()` finds the bucket containing the requested rank and **linearly interpolates** inside it, assuming observations are spread evenly across the bucket. The program below sorts ten latencies into buckets and repeats that estimate:

```java title="BucketQuantile.java"
import java.util.Arrays;

public class BucketQuantile {
    static final double[] BOUNDS = {0.05, 0.1, 0.25, 0.5, 1.0, Double.POSITIVE_INFINITY};

    // Linear interpolation inside the bucket that contains the rank,
    // which is what Prometheus histogram_quantile() does.
    static double quantile(double q, long[] cumulative) {
        long total = cumulative[cumulative.length - 1];
        double rank = q * total;
        for (int i = 0; i < BOUNDS.length; i++) {
            if (cumulative[i] >= rank) {
                if (Double.isInfinite(BOUNDS[i])) return BOUNDS[i - 1];
                double lower = i == 0 ? 0 : BOUNDS[i - 1];
                long below = i == 0 ? 0 : cumulative[i - 1];
                long inBucket = cumulative[i] - below;
                return lower + (BOUNDS[i] - lower) * (rank - below) / inBucket;
            }
        }
        throw new IllegalStateException();
    }

    public static void main(String[] args) {
        double[] latencies = {0.03, 0.04, 0.06, 0.07, 0.08, 0.09, 0.12, 0.2, 0.3, 0.9};
        long[] cumulative = new long[BOUNDS.length];
        for (double v : latencies) {
            for (int i = 0; i < BOUNDS.length; i++) {
                if (v <= BOUNDS[i]) cumulative[i]++;   // "le" buckets are cumulative
            }
        }
        System.out.println("le buckets  = " + Arrays.toString(BOUNDS));
        System.out.println("cumulative  = " + Arrays.toString(cumulative));
        System.out.printf("estimated p50 = %.3f s%n", quantile(0.5, cumulative));
        System.out.printf("estimated p90 = %.3f s%n", quantile(0.9, cumulative));
        double[] sorted = latencies.clone();
        Arrays.sort(sorted);
        System.out.println("true p50 (nearest rank) = " + sorted[4]);
        System.out.println("true p90 (nearest rank) = " + sorted[8]);
    }
}
```

```output
le buckets  = [0.05, 0.1, 0.25, 0.5, 1.0, Infinity]
cumulative  = [2, 6, 8, 9, 10, 10]
estimated p50 = 0.088 s
estimated p90 = 0.500 s
true p50 (nearest rank) = 0.08
true p90 (nearest rank) = 0.3
```

The p50 estimate is close: rank 5 falls in the 0.05–0.1 bucket, which holds 4 observations, and interpolation lands at 0.088 s against a true 0.08 s. The p90 estimate is far off. Rank 9 falls exactly at the top of the 0.25–0.5 bucket, so the estimate is the bucket's upper bound, 0.5 s, while the real value was 0.3 s. The histogram only knows "the 9th request was somewhere between 0.25 and 0.5 s".

That is the central trade-off of histograms: **accuracy depends on bucket boundaries**. Put boundaries close together around the values you care about — especially your SLO threshold. If the SLO is "99% of requests under 300 ms", a bucket at exactly 0.3 lets you count how many requests met it with no estimation at all: `bucket{le="0.3"} / count`. If the requested percentile falls in the `+Inf` bucket, `histogram_quantile` can only return the highest finite bound, so a missing high bucket hides how bad the tail really is.

### Summaries

A **summary** computes percentiles *inside the application* using a streaming algorithm and exports the results directly, for example `{quantile="0.99"} 0.412`. It also exports `_sum` and `_count`.

The appeal is precision: the percentile is computed from the actual observations rather than estimated from buckets. The cost is that **summary quantiles cannot be aggregated**. The p99 of pod A and the p99 of pod B do not combine into the p99 of both; averaging them can be wildly wrong (the latency lesson shows a case where the mean of two pod p99s is 1,525 ms while the true fleet p99 is 50 ms). Summary percentiles are also fixed to a sliding time window chosen in the client, so you cannot ask for a different window at query time.

| | Histogram | Summary |
|---|---|---|
| Where percentiles are computed | Server side, at query time | Client side, in the process |
| Aggregate across instances | Yes, sum the buckets | No |
| Accuracy | Limited by bucket boundaries | Accurate for the configured quantiles |
| Choose percentiles later | Yes, any quantile | No, fixed in code |
| Cost | One series per bucket | One series per quantile |

For a service running more than one instance — nearly every production service — prefer histograms. Summaries fit a single process where you need an exact percentile and will never combine it with others.

> [!NOTE] Newer histogram formats
> Prometheus 2.40 added experimental **native histograms** with automatically chosen, exponentially sized buckets, and OpenTelemetry has a similar **exponential histogram**. They reduce the bucket-choice problem. Check what your Prometheus version and exporter support before relying on them; classic `le` buckets remain the most widely compatible format.

## Labels / Dimensions {#c16-metric-labels}

A **label** (also called a tag or dimension) is a key-value pair attached to a metric that lets you split it: `method="GET"`, `status="500"`, `uri="/orders/{id}"`, `region="eu-west-1"`. One counter called `http_requests_total` with those labels lets you ask "error rate of `POST /orders` in eu-west-1" or "total traffic for the whole service" from the same data, by filtering on some labels and summing over others.

### Every combination is a separate series

The essential fact about labels is that the storage engine treats **each unique combination of label values as its own time series**, with its own memory in the index and its own samples on disk. The number of series is called **cardinality**, and it is the product of the number of values of each label:

```java title="Cardinality.java"
public class Cardinality {
    public static void main(String[] args) {
        int methods = 4, routes = 30, statuses = 8, instances = 20;
        int buckets = 12;                   // a histogram adds one series per bucket
        int perHistogram = buckets + 1 + 2; // +Inf bucket, _sum and _count
        long base = (long) methods * routes * statuses * instances;
        System.out.println("series for one counter   = " + base);
        System.out.println("series for one histogram = " + base * perHistogram);
        long users = 100_000;
        System.out.println("add a user_id label      = " + base * perHistogram * users);
    }
}
```

```output
series for one counter   = 19200
series for one histogram = 288000
add a user_id label      = 28800000000
```

This is an upper bound — not every route returns every status — but it shows the shape. Four modest labels already produce tens of thousands of series, a histogram multiplies that by its bucket count, and one **unbounded** label such as a user ID multiplies it by the number of users. A single Prometheus server comfortably handles a few million active series; 28.8 billion will exhaust its memory long before you reach it. This failure is called a **cardinality explosion**, and in hosted systems that bill per series it also shows up as a very large invoice. [[c16-high-cardinality-labels]] and [[c16-cardinality-cost]] cover detection and cost control.

### Good and bad labels

A good label has a **small, bounded set of values** that you actually want to group or filter by.

| Label | Bounded? | Verdict |
|---|---|---|
| `method` (GET, POST, ...) | Yes, a handful | Good |
| `status` or status class (`2xx`, `5xx`) | Yes | Good |
| `uri="/orders/{id}"` (route template) | Yes, one per endpoint | Good |
| `uri="/orders/91823"` (raw path) | No, one per order | Bad — use the template |
| `user_id`, `order_id`, `trace_id`, `email` | No | Bad — put it in logs or trace attributes |
| `exception="TimeoutException"` (class name) | Yes, roughly | Usually fine |
| `error_message` (free text) | No | Bad |

The raw-path case is the most common accident. A framework that tags requests with the concrete URL rather than the route template creates a new series per ID. Spring MVC avoids this by using the matched pattern (`/orders/{id}`), and records unmatched requests as `uri="UNKNOWN"` or similar rather than the raw path, so that a scanner probing random URLs cannot create unlimited series.

### Querying across labels

Labels make aggregation flexible, but you must aggregate deliberately. `sum by (uri) (rate(http_requests_total[5m]))` gives traffic per route summed over all instances, methods and statuses. To get an error *ratio*, divide two sums that keep the same labels:

```promql
sum by (uri) (rate(http_server_requests_seconds_count{status=~"5.."}[5m]))
/
sum by (uri) (rate(http_server_requests_seconds_count[5m]))
```

Keep label names consistent across services (`service`, not `app` in one place and `application` in another), so dashboards can join them. Infrastructure labels such as `instance`, `pod` and `namespace` are usually added by the collector from service discovery, not by your code.

> [!TIP] Where high-cardinality data belongs
> If you need to know which customer was affected, record the customer ID on the trace span or the structured log line, and use the metric to find *when* and *where* to look. Some backends support **exemplars**: a metric sample that carries one trace ID, linking a latency spike directly to an example trace without making the trace ID a label.

## Pull vs Push Metrics {#c16-pull-vs-push}

Once a service has metrics in memory, they must reach a time-series database. There are two models, and the difference is **who starts the connection**.

In the **pull model**, the service exposes its current metric values on an HTTP endpoint (for Spring Boot, `/actuator/prometheus`) and the monitoring server fetches it on a schedule. This fetch is called a **scrape**. Prometheus is the best-known pull system: its configuration lists targets, usually discovered automatically from Kubernetes, EC2 or Consul ([[c16-scrape-service-discovery]]).

In the **push model**, the service sends its metrics to a collector on its own schedule. Amazon CloudWatch (`PutMetricData`), Datadog's agent API, StatsD and the OpenTelemetry Protocol (OTLP) exporters work this way.

```mermaid title="Pull and push collection"
flowchart LR
  subgraph Pull
    P[Prometheus] -->|"GET /actuator/prometheus every 15 s"| A[Service pod]
  end
  subgraph Push
    B[Service pod] -->|"send batch every 60 s"| C["Collector or vendor API"]
  end
```

### What pull gives you

- **A free health signal.** If a scrape fails, Prometheus records `up == 0` for that target. You learn the instance is unreachable even though it could not tell you itself.
- **The collector controls load.** A misbehaving service cannot flood the monitoring system, because it only answers when asked.
- **Easy debugging.** You can open the endpoint in a browser or `curl` it and see exactly what the service is exposing.
- **Central configuration.** Scrape interval and target list live in one place.

Pull's weaknesses come from needing to reach the target. The monitoring server must have network access to every instance, which is awkward across firewalls, NAT or separate accounts. And a process that lives for less than one scrape interval may never be scraped at all.

### What push gives you

- **Short-lived work is captured.** A batch job, a cron task or an AWS Lambda function ([[c15-lambda]]) can send its final numbers before it exits.
- **Works behind restrictive networks.** Only outbound connections from the service are needed.
- **Fits vendor SaaS.** Hosted backends usually accept pushed data.

Its weaknesses mirror pull's strengths: silence is ambiguous (did the service die, or is it idle?), so you need separate liveness detection, and a burst of senders can overload the receiver unless it has rate limits.

### Mixed setups in practice

Real systems usually combine the two. Prometheus provides the **Pushgateway** for batch jobs: the job pushes its metrics there at the end of a run and Prometheus scrapes the gateway. It is intended for service-level batch jobs, not as a way to turn Prometheus into a push system for long-running services, because the gateway keeps the last pushed value forever and so cannot tell you a job has died. The **OpenTelemetry Collector** ([[c16-otel-collector]]) can receive pushed OTLP data from applications and then expose it for scraping or forward it with Prometheus `remote_write`. Prometheus itself can receive OTLP pushes in recent versions (behind a feature flag from 2.47, and as a stable receiver enabled with `--web.enable-otlp-receiver` from 3.0).

| Workload | Sensible default |
|---|---|
| Long-running service in Kubernetes | Pull: Prometheus scrapes each pod |
| Nightly batch job | Push to Pushgateway at the end of the run |
| AWS Lambda | Push: CloudWatch Embedded Metric Format in logs, or OTLP |
| Service in a locked-down network | Push to a local agent or collector that forwards outward |

One consequence of push to remember: **counters vs deltas**. Some push protocols send cumulative values (like Prometheus), others send deltas per interval (StatsD, CloudWatch, OTLP with delta temporality). Delta data loses information if a send fails, which is the reverse of the counter benefit described earlier.

## Micrometer / Spring Metrics {#c16-micrometer}

**Micrometer** is a metrics facade for the Java Virtual Machine (JVM), in the same way that SLF4J is a logging facade. Your code records measurements against Micrometer's API; a **registry** implementation translates them into the format of a particular backend — Prometheus, CloudWatch, Datadog, OTLP and others. Switching backends means changing a dependency, not rewriting instrumentation. Spring Boot 3 uses Micrometer for all of its built-in metrics.

### Setting it up

With Spring Boot 3, add `spring-boot-starter-actuator` and `io.micrometer:micrometer-registry-prometheus`, then expose the endpoint:

```properties title="application.properties"
management.endpoints.web.exposure.include=health,prometheus
# Add an application tag to every meter so dashboards can tell services apart
management.metrics.tags.application=orders-service
# Publish histogram buckets for HTTP server timings, so p99 can be aggregated
management.metrics.distribution.percentiles-histogram.http.server.requests=true
```

With only that configuration, `/actuator/prometheus` already serves dozens of metrics: JVM memory and garbage collection, thread counts, CPU, HikariCP connection pool usage if you use a DataSource, and `http_server_requests_seconds` for every Spring MVC or WebFlux request, tagged with `method`, `uri` (the route template), `status`, `outcome` (`SUCCESS`, `CLIENT_ERROR`, `SERVER_ERROR` and so on) and `exception`.

### Custom meters

Micrometer calls every metric a **meter**. You create meters from the injected `MeterRegistry`; the registry returns the same meter for the same name and tags, so creating them once in a constructor is the normal pattern. This class needs a Spring Boot application with Micrometer on the classpath, so it is not a standalone program:

```java title="CheckoutMetrics.java"
import io.micrometer.core.instrument.*;
import org.springframework.stereotype.Component;
import java.util.concurrent.BlockingQueue;
import java.util.function.Supplier;

@Component
class CheckoutMetrics {
    private final Counter ordersCreated;
    private final MeterRegistry registry;
    private final Timer checkoutTimer;

    CheckoutMetrics(MeterRegistry registry, BlockingQueue<Runnable> fulfilmentQueue) {
        this.registry = registry;
        this.ordersCreated = Counter.builder("orders.created")
                .description("Orders successfully created")
                .register(registry);
        this.checkoutTimer = Timer.builder("checkout.duration")
                .publishPercentileHistogram()          // export le buckets
                .serviceLevelObjectives(java.time.Duration.ofMillis(300)) // exact SLO bucket
                .register(registry);
        // A gauge samples a value on each scrape. Micrometer holds the queue weakly,
        // so keep a strong reference elsewhere or the gauge will report NaN.
        Gauge.builder("fulfilment.queue.size", fulfilmentQueue, BlockingQueue::size)
                .register(registry);
    }

    <T> T timeCheckout(Supplier<T> work) {
        return checkoutTimer.record(work);
    }

    void orderCreated() {
        ordersCreated.increment();
    }

    void paymentFailed(String reason) {
        // reason must come from a small fixed set, such as "declined" or "timeout"
        registry.counter("payments.failed", "reason", reason).increment();
    }
}
```

Several details here matter in production:

- **Names use dots; the registry converts them.** Micrometer names are lowercase and dot-separated (`orders.created`). The Prometheus registry converts them to `orders_created_total` for a counter and to `checkout_duration_seconds_bucket`, `_count`, `_sum` and `_max` for a timer, adding base units and suffixes according to Prometheus conventions.
- **A `Timer` is both a counter and a distribution.** It records how many events happened, their total time, the maximum, and — if you ask — histogram buckets. That one meter covers both the Rate and Duration of RED.
- **`publishPercentileHistogram()` vs `publishPercentiles(0.5, 0.99)`.** The first exports buckets that the server can aggregate across pods. The second computes percentiles in the JVM, like a summary, and those values cannot be combined across instances. For multi-instance services use the histogram.
- **`serviceLevelObjectives(...)` adds an exact bucket boundary**, so "fraction under 300 ms" is a count rather than an estimate.
- **Gauges hold weak references.** If nothing else in the application references the queue, it can be garbage-collected and the gauge will report `NaN`.
- **Tag values must be bounded.** `paymentFailed` takes a reason string; if a caller passes the exception message instead of a fixed code, it creates a series per distinct message.

### Higher-level instrumentation

Spring Boot 3 also provides the **Observation API**: wrapping code in an `Observation` (or annotating a bean method with `@Observed`, which needs AOP support) produces a timer metric *and* a trace span from the same instrumentation, so metrics and traces share names and tags. Micrometer's `@Timed` and `@Counted` annotations exist too, but require registering their aspects (`TimedAspect`, `CountedAspect`) as beans.

A `MeterFilter` bean lets you control meters globally: deny noisy ones, rename them, or cap the number of distinct values for a tag so that a mistake cannot become a cardinality explosion. Spring Boot applies a similar safeguard to HTTP client metrics with `management.metrics.web.client.max-uri-tags` (default 100).

## In real systems

A typical Spring Boot service on Kubernetes publishes `/actuator/prometheus` on a management port, and Prometheus discovers every pod through the Kubernetes API and scrapes it every 15–30 seconds. Grafana ([[c16-grafana]]) draws a standard RED dashboard per service: request rate by route, error ratio by route, and p50/p95/p99 latency from histogram buckets. Alert rules evaluate PromQL expressions and page when the error budget burns too quickly ([[c16-burn-rate-alerts]]). Expensive expressions, such as fleet-wide percentiles over many series, are precomputed with recording rules ([[c16-recording-rules]]).

On AWS, the same metrics might go to CloudWatch via a push registry, and autoscaling policies read them directly ([[c15-cloudwatch-metrics-alarms]]). Teams adopting OpenTelemetry often keep Micrometer in the application and export through the OTLP registry to a collector, which then fans data out to one or more backends.

## Trade-offs and alternatives

Metrics are the cheapest way to watch every request in aggregate. Their cost is fixed per series rather than per event, they compress well (a series with a slowly changing value takes a couple of bytes per sample in Prometheus's storage), and they are fast to query over weeks of history.

What you give up is individual detail and flexibility. You must decide in advance which labels to attach; a question about a dimension you did not record ("was it only Android users?") cannot be answered afterwards. Logs and traces keep that detail at a much higher storage cost per event. Some teams use **wide events** — one rich structured record per request — and derive metrics from them at query time; that gives flexibility but needs a backend designed for it and costs more per request.

Metrics also go wrong silently when aggregated incorrectly: averaging percentiles, `rate()` on a gauge, or summing a ratio. The data looks reasonable and is wrong.

## Common mistakes

- **Using a gauge for a count of events.** "Requests in the last interval" as a gauge loses data on missed scrapes and resets. Use a counter and `rate()`.
- **User IDs, order IDs or raw URLs as labels.** Each distinct value creates a new series. Use route templates and keep identifiers in logs and traces.
- **Client-side percentiles in a multi-instance service.** Summary quantiles cannot be combined. Publish histogram buckets.
- **Buckets that do not cover the SLO or the tail.** With no bucket near 300 ms you cannot measure a 300 ms SLO accurately; with no bucket above 1 s, a 10-second outage looks like "over 1 s".
- **Instrumenting only the success path.** If the error counter is incremented after the code that throws, failures are never counted. Time and count in a `finally` block or use the framework's built-in HTTP metrics, which see the final status.
- **Inconsistent names and units.** `latency_ms` in one service and `duration_seconds` in another make shared dashboards impossible. Follow one convention: base units (seconds, bytes) and `_total` for counters.

## Interview perspective

**"What is the difference between a counter and a gauge?"** A counter only increases (except on restart) and is queried as a rate; a gauge is a current level that goes up and down. A strong answer adds *why* counters are cumulative: missed scrapes lose nothing, and reset detection handles restarts.

**"What metrics would you put on a new microservice?"** Start with RED per endpoint — request rate, error rate, latency histogram — and USE for its key resources: CPU, heap, thread pool and connection pool utilisation and queueing. Mention labels you would use and the ones you would refuse (IDs).

**"Histogram or summary?"** Histogram for anything that runs more than one instance, because buckets add up across instances and percentiles are chosen at query time. Mention that accuracy depends on bucket boundaries and that you would place a bucket at the SLO threshold.

**Follow-up: "Our Prometheus is running out of memory."** Look for a cardinality explosion: query the series count per metric name (`topk(10, count by (__name__)({__name__=~".+"}))`), find the label with unbounded values, and remove or bound it. Then add guardrails — a `MeterFilter` or relabelling rules that drop the label.

## Practice

1. For each of these, choose a metric type and name: messages consumed from Kafka; current consumer lag; time to process each message; number of pods currently ready; the time of the last successful database backup.
2. A service has labels `method` (5 values), `route` (40), `status` (10) and runs on 12 pods. It records a timer with 14 histogram buckets. Estimate the maximum number of series for the timer alone.
3. A counter is scraped as `500, 620, 740, 30, 150` at 30-second intervals. Compute its reset-aware increase and average rate.
4. A batch job runs for 20 seconds every hour. Explain why scraping it directly with a 30-second interval is unreliable and describe a fix.
5. Rewrite `paymentFailed` so that an unknown reason is recorded as `"other"` instead of being used as a tag value.

```quiz
Q: A team stores "requests handled in the last 10 seconds" as a gauge and graphs `rate()` of it. What goes wrong?
- [ ] Nothing; rate() works on any numeric series
- [x] rate() treats every decrease as a counter reset, and scrapes that are missed lose those requests for good
- [ ] Gauges cannot be scraped by Prometheus
- [ ] The values will be reported in milliseconds instead of seconds
> rate() is designed for monotonically increasing counters: any drop is read as a restart, which corrupts the result. And since each gauge value covers only its own interval, a missed scrape erases that interval's requests. A cumulative counter fixes both, because the next reading still contains everything.
```

```quiz
Q: Why can you compute a fleet-wide p99 from Prometheus histograms but not from summaries?
- [ ] Summaries are only exported once per hour
- [ ] Histograms store every individual observation
- [x] Histogram buckets are counters that can be summed across instances before estimating the percentile; summary quantiles are already computed per instance and percentiles do not average
- [ ] Summaries do not export a _count series
> Summing bucket counters from every pod gives the bucket counts of the whole fleet, and the percentile is estimated from that. A summary gives each pod's p99, and there is no arithmetic that combines two p99s into the p99 of the union. Histograms do not store individual observations — only counts per bucket — which is why they are approximate.
```

```quiz
Q: Which label is safest to add to `http_server_requests_seconds`?
- [ ] `path="/orders/91823"`
- [ ] `user_id="u-55102"`
- [x] `uri="/orders/{id}"`
- [ ] `error_message="Connection reset by peer at 10.0.3.17"`
> Each distinct label value creates a separate time series. The route template has one value per endpoint, so it is bounded. Raw paths, user IDs and free-text error messages have effectively unlimited values and cause a cardinality explosion.
```

## Quick revision {#quick-revision}

- A metric is a named numeric time series; each unique label combination is its own series.
- **Counter**: only increases, reset to zero on restart; query with `rate()`/`increase()`, which detect resets. Name ends in `_total`.
- **Gauge**: current level, up or down; can miss spikes between scrapes; never `rate()` it.
- **Histogram**: cumulative `le` bucket counters plus `_sum` and `_count`; aggregatable across instances; `histogram_quantile()` interpolates inside a bucket, so accuracy depends on boundaries. Put a bucket at the SLO threshold.
- **Summary**: percentiles computed in the client; accurate but cannot be aggregated or re-windowed.
- **Cardinality** = product of label value counts (times buckets for histograms). Unbounded labels (IDs, raw paths, messages) cause explosions.
- **Pull** (Prometheus scrape): `up` metric for free, collector controls load, needs network reach, misses short-lived jobs. **Push** (CloudWatch, OTLP, StatsD): fits batch and serverless, silence is ambiguous. Pushgateway for batch jobs.
- **Micrometer**: JVM metrics facade; `MeterRegistry`, `Counter`, `Gauge` (weak reference), `Timer` (count + sum + max + optional buckets); `publishPercentileHistogram()` for aggregatable percentiles; Spring Boot exposes `/actuator/prometheus`.

## Key takeaways {#key-takeaways}

- Metrics trade per-request detail for a fixed, small cost per series, which makes them the right tool for dashboards, alerts and SLOs.
- Pick the type by asking whether the value can go down: if not, it is a counter, and its rate is derived at query time.
- Use histograms, not summaries or averages, for latency in any service with more than one instance, and choose buckets around your SLO.
- Every label multiplies the number of series; keep label values bounded and push identifiers into logs and traces.
- Pull suits long-running services, push suits short-lived and serverless work, and most real setups mix both.
- In Spring Boot, Micrometer provides HTTP, JVM and pool metrics out of the box; add custom counters, gauges and timers through `MeterRegistry`.
