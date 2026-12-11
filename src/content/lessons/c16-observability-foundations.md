---
summary: Observability is the ability to explain what a running system is doing from the data it emits. You will learn the three signal types, how observability differs from classic monitoring, the USE, RED and golden-signal checklists, the pipeline telemetry travels through, and why rich, high-cardinality context is what lets you debug problems nobody predicted.
difficulty: intermediate
minutes: 50
objectives:
  - Compare logs, metrics and traces and choose the right signal for a question
  - Explain the difference between monitoring and observability with a concrete incident
  - Apply the USE method, RED method and four golden signals to a service and its resources
  - Trace telemetry through the emit, collect, store, query and act stages and name a tool at each
  - Explain cardinality and why high-cardinality context helps debugging but is expensive in metrics
---

## Introduction

When a program runs on your laptop you can attach a debugger, add a `println` and run it again. In production you cannot. The code runs on dozens of machines you never log into, it serves real users whose requests you cannot replay, and the bug might only appear when one customer, one region and one slow dependency coincide. The only evidence you have is what the system recorded while it ran.

**Observability** is the property of a system that lets you answer questions about its internal behaviour from the outside, using the data it emits: *why is checkout slow for some users since 14:05?* The term comes from control theory, where a system is observable if its internal state can be inferred from its outputs. In software it has come to mean both that property and the practice of designing services to emit useful **telemetry**: logs, metrics and traces.

This lesson is the foundation for the rest of C16. It explains what the signals are, how they differ from traditional monitoring, which checklists tell you what to measure, how telemetry flows from code to a dashboard or alert, and why context with many distinct values is what separates "something is wrong" from "here is why".

## Before you start

- [[c14-monitoring-logging]] — the DevOps view of monitoring and logging; this lesson goes deeper on the concepts.
- [[c15-cloudwatch]] — an example of a managed metrics, logs and alarms service, used in some examples here.
- Basic HTTP request and response flow between services, as covered in the backend tracks.

## The intuition

Think of a hospital patient. A **monitor** by the bed tracks a few vital signs (heart rate, blood pressure, oxygen) and beeps when one crosses a threshold. That is monitoring: known measurements, known limits, known alarms. It tells the doctor *that* something is wrong.

To find out *why*, the doctor needs more: the patient's chart (a record of events, like **logs**), trends in the vital signs (time series, like **metrics**), and tests that follow one thing through the body, like a dye in a scan (**traces**, which follow one request through many services). An observable patient is one whose records are rich enough that a doctor can investigate a new symptom without first installing new equipment.

The analogy stops at one point: software can record far more than a hospital and the cost of recording is the real constraint. Much of observability engineering is deciding what to record and at what detail.

## Logs, Metrics & Traces {#c16-three-pillars}

The three main kinds of telemetry are often called the **three pillars**: logs, metrics and traces. They are not three tools to install; they are three shapes of data with different strengths. Understanding the shape tells you which question each can answer cheaply.

### Logs: discrete events with detail

A **log** is a timestamped record of one event: *order ord-99 failed with PaymentDeclined for user u-42*. Logs carry the most detail per event and are the natural place for error messages, stack traces and business context. Modern services emit **structured logs** (JSON records with named fields) rather than free text, so a log store can filter by field; [[c16-structured-logging]] covers this in depth.

Their weakness is volume. A service handling 2,000 requests per second that writes three lines per request produces over half a billion lines a day. Storing and searching that costs real money, and you cannot answer "what is the error rate over the last month?" quickly by scanning every line.

### Metrics: numbers aggregated over time

A **metric** is a numeric measurement recorded as a **time series**: a name, a set of **labels** (key-value dimensions) and a sequence of (timestamp, value) points. For example `http_server_requests_total{service="checkout", status="500"}` might be sampled every 15 seconds. Metrics are pre-aggregated, so storing them costs the same whether you served ten requests or ten million. That makes them ideal for dashboards, long-term trends and **alerts**.

Their weakness is that aggregation throws detail away. A metric can tell you the error rate rose to 4%, but not which users or which order IDs failed, unless you made those labels, which (as [[c16-unknown-unknowns|the cardinality section]] explains) you usually must not. Metric types (counters, gauges, histograms) are covered in [[c16-metrics]].

### Traces: one request across many services

A **trace** records the path of one request through a distributed system. It is a tree of **spans**; each span is one unit of work (an HTTP handler, a database query, a call to another service) with a start time, duration, status and attributes. All spans of a request share a **trace ID**, which is passed between services in a header (the W3C `traceparent` header in OpenTelemetry). [[c16-tracing]] covers the details.

```mermaid title="One trace: spans across three services"
flowchart LR
  A["checkout-api: POST /orders (820 ms)"] --> B["inventory: reserve (40 ms)"]
  A --> C["payment: charge (730 ms)"]
  C --> D["payment: SELECT card_token (690 ms)"]
```

The trace answers a question neither logs nor metrics answer well: *where did the time go?* Here 690 of 820 ms is one database query inside the payment service. Traces are usually **sampled** (only a fraction of requests are kept) because recording every span of every request is expensive.

### Choosing and connecting the signals

| Signal | Shape | Best at | Weak at | Cost driver |
|---|---|---|---|---|
| Logs | Events with arbitrary detail | Why did this specific thing fail? | Fast aggregates over long periods | Volume of lines and bytes |
| Metrics | Aggregated numeric time series | Is it healthy? Trends, alerts | Per-request detail | Number of distinct label combinations |
| Traces | Tree of timed spans per request | Where is the latency or error in a call chain? | Population-wide statistics when sampled | Spans per request and sample rate |

The pillars are most powerful when **joined**. A latency alert (metric) links to example slow traces (via **exemplars**, trace IDs attached to metric samples), and each span links to the logs written during it because every log line carries the `traceId`. An investigation then flows metric → trace → log without guessing. Profiles and frontend events are increasingly treated as further signals, but the three above are the core. [[c16-log-metric-trace-join]] shows the join in practice.

## Monitoring vs Observability {#c16-monitoring-vs-observability}

**Monitoring** is watching known indicators of health and alerting when they cross known thresholds: CPU above 90%, error rate above 1%, disk 85% full. **Observability** is the ability to ask *new* questions of your system, ones you did not anticipate when you wrote the dashboards, and get answers from the telemetry you already collect.

The two are not rivals. Monitoring is something you *do*; observability is a property the system *has* to a greater or lesser degree. Good monitoring is built on top of observable systems.

### The difference in an incident

Suppose the checkout error-rate alert fires at 14:07. Monitoring did its job: it detected a known symptom. Now the engineer must answer questions nobody wrote a dashboard for:

- Is it all users or some? Breaking errors down by `country`, `app_version` and `payment_provider` shows 96% of failures are from app version 5.2.0 on Android.
- What do those requests have in common? Filtering traces for that version shows they all send a new field to the payment service, which rejects it.
- When did it start? The first failing trace is at 14:05, matching a mobile release.

A system that only has pre-built dashboards (CPU, overall error rate, overall latency) cannot answer those questions: there is no `app_version` panel, and the error-rate metric has no such label. The engineer would need to add logging, deploy and wait for the problem to recur. An observable system records the context (`app_version`, `user.id`, `payment.provider`) on each event and lets you slice by it after the fact.

### Known-knowns and unknown-unknowns

A useful framing: monitoring handles **known-knowns** (failure modes you predicted and wrote alerts for). Observability is needed for **unknown-unknowns** (failures you did not imagine, so you did not know which question to ask). In simple systems, most failures are predictable, and monitoring is enough. In distributed systems with many services, feature flags, regions and client versions, most serious incidents are novel combinations, which is why the shift happened. The [[c16-unknown-unknowns]] section develops this.

| | Monitoring | Observability |
|---|---|---|
| Question | Is something I predicted wrong? | What is happening and why? |
| Built from | Predefined metrics, thresholds, dashboards | Rich events, traces and metrics with context, queryable ad hoc |
| Good for | Detection, alerting, SLOs | Diagnosis, exploring novel failures |
| Typical output | A page: "error rate > 1%" | An answer: "Android 5.2.0 sends field X; payment rejects it" |

### Where alerts should point

Alerting comes from monitoring, and it should fire on **symptoms users feel** (errors, latency, availability) rather than on every possible cause, since causes are numerous and many do not hurt users. Diagnosis of the cause then uses observability. [[c16-symptom-vs-cause]] and [[c16-alerting]] build on this.

## USE, RED & Golden Signals {#c16-use-red-golden}

"Measure everything" is not a plan. Three short checklists tell you which measurements matter first: the **USE method** for resources, the **RED method** for request-driven services, and Google's **four golden signals**, which overlap both.

### The USE method (resources)

Brendan Gregg's **USE method** says: for every **resource**, check **Utilisation**, **Saturation** and **Errors**.

- **Utilisation**: the fraction of time (or capacity) the resource was busy. CPU 75%, disk 60% busy.
- **Saturation**: work the resource has but cannot service yet, usually a queue. Run-queue length, threads waiting for a database connection from a full pool, requests waiting in a load balancer queue.
- **Errors**: error events for that resource. Disk I/O errors, dropped network packets, connection-pool timeouts.

Resources include hardware (CPU, memory, disk, network) and software resources with limits: thread pools, connection pools, file descriptors, queues. Saturation is the most overlooked: a pool at 100% utilisation with no waiting work is fine, but the same pool with 50 waiting threads is the cause of the latency spike. [[c16-saturation-signals]] covers this for the JVM.

### The RED method (services)

Tom Wilkie's **RED method** says: for every **service** (or endpoint), measure **Rate**, **Errors** and **Duration**.

- **Rate**: requests per second.
- **Errors**: failed requests per second, or as a fraction of rate.
- **Duration**: the distribution of response times, reported as percentiles (p50, p95, p99), not just an average.

RED describes the service as its callers experience it, which makes it the natural basis for dashboards and alerts. USE describes the machinery underneath. In practice: alert on RED, diagnose with USE.

### The four golden signals

Google's SRE book names four **golden signals** for user-facing systems: **latency**, **traffic**, **errors** and **saturation**. The first three are RED (duration, rate, errors). Saturation brings in USE's insight that you must watch how full the system is before it falls over. The book also advises measuring the latency of successful and failed requests separately, because a fast error (an instant `500`) can make average latency look better while things get worse.

| | Rate / traffic | Errors | Latency / duration | Utilisation | Saturation |
|---|---|---|---|---|---|
| RED | yes | yes | yes | | |
| USE | | yes (resource) | | yes | yes |
| Golden signals | yes | yes | yes | | yes |

### Computing RED from requests

The program below computes RED for a one-minute window of 1,200 requests where 5% hit a slow dependency taking about 2 seconds and 2% fail with `503`. It also shows why the average is misleading.

```java title="RedMetrics.java"
import java.util.*;

public class RedMetrics {
    record Request(long latencyMs, int status) {}

    static long percentile(long[] sorted, double p) {      // nearest-rank method
        int rank = (int) Math.ceil(p / 100.0 * sorted.length);
        return sorted[Math.max(rank, 1) - 1];
    }

    public static void main(String[] args) {
        List<Request> window = new ArrayList<>();
        // 60 seconds of traffic: 1,200 requests. Most are fast; 5% hit a slow dependency.
        for (int i = 0; i < 1200; i++) {
            boolean slow = i % 20 == 0;
            long latency = slow ? 2000 + (i % 7) * 100 : 40 + (i % 30);
            int status = (i % 50 == 0) ? 503 : 200;
            window.add(new Request(latency, status));
        }
        double seconds = 60.0;
        long errors = window.stream().filter(r -> r.status() >= 500).count();
        long[] lat = window.stream().mapToLong(Request::latencyMs).sorted().toArray();
        double avg = Arrays.stream(lat).average().orElse(0);

        System.out.printf("Rate:     %.1f req/s%n", window.size() / seconds);
        System.out.printf("Errors:   %d (%.2f%%)%n", errors, 100.0 * errors / window.size());
        System.out.printf("Duration: avg=%.0fms p50=%dms p95=%dms p99=%dms%n",
                avg, percentile(lat, 50), percentile(lat, 95), percentile(lat, 99));
    }
}
```

```output
Rate:     20.0 req/s
Errors:   24 (2.00%)
Duration: avg=167ms p50=55ms p95=69ms p99=2500ms
```

Read the duration line carefully. The average, 167 ms, describes *no real request*: the fast ones take 40–69 ms and the slow ones over 2,000 ms. The p95 is 69 ms because exactly 5% of requests are slow, so the 95th percentile still lands on a fast one. Only p99 reveals that one in twenty users waits over two seconds. This is why services report several percentiles and why tail latency matters: a page that makes 20 backend calls hits the slow path on most loads. Real systems compute percentiles from histograms rather than sorting every request; see [[c16-latency-percentiles]] and [[c16-histograms-summaries]].

## Emit → Collect → Store → Query → Act {#c16-telemetry-pipeline}

Telemetry does not jump from your code to a dashboard. It travels through a **telemetry pipeline** of five stages, and each stage has its own design choices, failure modes and costs. Knowing the stages tells you where to look when data is missing and where to cut cost.

```mermaid title="The telemetry pipeline"
flowchart LR
  E["Emit: app code, SDKs, agents"] --> C["Collect: agents, OTel Collector"]
  C --> S["Store: TSDB, log store, trace store"]
  S --> Q["Query: PromQL, LogQL, Logs Insights, trace search"]
  Q --> A["Act: dashboards, alerts, on-call, automation"]
```

**1. Emit.** Code and libraries produce telemetry. **Instrumentation** is the code that does it: manual (you call a logger, increment a counter, start a span) or automatic (a Java agent or framework integration that wraps HTTP servers, clients and JDBC calls). **OpenTelemetry (OTel)** is the vendor-neutral standard for APIs, SDKs and the wire protocol (OTLP) for all three signals; [[c16-otel]] covers it. Spring Boot apps commonly use **Micrometer** for metrics ([[c16-micrometer]]). The choices here decide what context exists at all: a field not emitted cannot be queried later.

**2. Collect.** Something gathers telemetry from many processes and forwards it. Metrics may be **pulled** (Prometheus scrapes an HTTP `/metrics` endpoint on each target) or **pushed** (the app sends to a collector); see [[c16-pull-vs-push]]. Logs are typically written to stdout and picked up by an agent (Fluent Bit, the CloudWatch agent, Promtail or Grafana Alloy). The **OpenTelemetry Collector** receives, processes and exports all signals. Collection is where you **buffer** (survive a backend outage), **batch** (fewer, larger writes), **enrich** (add `k8s.pod.name`, `region`), **filter and sample** (drop health-check logs, keep 10% of successful traces) and **redact** (strip secrets).

**3. Store.** Each signal has storage suited to its shape. Metrics go to a **time-series database** (Prometheus, Mimir, CloudWatch Metrics) that compresses numeric points. Logs go to an indexed or label-indexed store (Elasticsearch/OpenSearch, Loki, CloudWatch Logs). Traces go to a trace store (Jaeger, Tempo, AWS X-Ray). Storage decisions are mainly about **retention** (how long) and **resolution** (keep raw data for days, downsampled for months), and they dominate cost.

**4. Query.** Engineers and machines ask questions: PromQL for Prometheus, LogQL for Loki, Logs Insights for CloudWatch, trace search by attribute or duration. Query speed depends on how data was stored: a label-indexed log store is cheap to write but slower for full-text search than a fully indexed one.

**5. Act.** Results become **dashboards** for humans, **alerts** that page on-call engineers, SLO burn-rate reports, and sometimes automation (scaling, rollback). This is the stage that delivers value; telemetry nobody queries or alerts on is pure cost.

### Failure and cost at each stage

| Stage | Typical failure | Typical cost lever |
|---|---|---|
| Emit | Missing context; secrets logged; blocking I/O slows requests | Log levels, what to instrument |
| Collect | Agent crashes or buffer overflows drop data | Sampling, filtering, batching |
| Store | Retention too short for the investigation | Retention, downsampling, cardinality limits |
| Query | Slow or impossible queries on unindexed fields | Index choice, pre-aggregation (recording rules) |
| Act | Noisy alerts ignored; dashboards nobody reads | Alert hygiene, fewer better dashboards |

One principle runs across the pipeline: **the pipeline must not take down the application.** Emitting should be non-blocking with bounded buffers, so a slow log backend drops telemetry rather than stalling user requests. Also monitor the pipeline itself (dropped spans, agent restarts); otherwise an outage can look like a quiet day.

## Unknown-Unknowns & High-Cardinality Context {#c16-unknown-unknowns}

An **unknown-unknown** is a failure you did not predict and therefore did not build a dashboard or alert for. You only find its cause if your telemetry already contains the right **context**: the attributes that distinguish the failing requests from the healthy ones. Very often that attribute has a huge number of possible values, such as a user ID, an order ID or a build version. That property is called **high cardinality**, and handling it well is the hardest practical part of observability.

### What cardinality means

The **cardinality** of a field is the number of distinct values it takes. `http.method` has low cardinality (a handful of values). `status_code` is low (dozens). `region` is low. `app_version` is medium (tens to hundreds). `user_id`, `order_id`, `trace_id` and `ip_address` are high (millions or unbounded).

High-cardinality fields are exactly the ones that answer debugging questions: *is it one customer?*, *is it one tenant?*, *is it one build?* An incident caused by one large tenant's unusual data is invisible in averages and obvious once you can group by `tenant_id`.

### Why metrics and high cardinality clash

In a metrics system, every unique combination of label values is a separate time series, with its own memory and storage. The count of series is roughly the product of each label's cardinality:

| Labels on `http_requests_total` | Series |
|---|---|
| `method` (5) × `route` (40) × `status` (10) | 2,000 |
| + `region` (4) | 8,000 |
| + `user_id` (1,000,000) | up to 8,000,000,000 |

Adding `user_id` as a metric label multiplies cost by the number of users, and a time-series database such as Prometheus will run out of memory long before that. This is a **cardinality explosion**, and it is the most common way teams break their metrics system ([[c16-cardinality-cost]], [[c16-high-cardinality-labels]]). The rule: **metric labels must have small, bounded value sets.** Never put IDs, emails, raw URLs with IDs in them, or error messages in labels.

### Where high-cardinality context belongs

High-cardinality context lives in **events**: structured logs and trace spans. Each event is stored once regardless of how many distinct values exist, so attaching `user.id`, `order.id` and `app.version` to a span or log line costs a few bytes per event, not a new series. Systems built for this (column-oriented event stores, trace backends with attribute search, Logs Insights) can then group and filter by any field after the fact.

This leads to a practical recipe:

- **Metrics** with low-cardinality labels for detection and alerting: rate, errors and latency per service and route.
- **Wide events** (spans and structured logs with many fields) for diagnosis. Attach every attribute that might distinguish a failure: user or tenant ID, build version, feature flags, region, dependency, retry count. Many teams aim for one rich, "wide" event per request per service rather than dozens of thin log lines.
- **Shared IDs** (`trace_id`) so you can move from a metric spike to specific events.

### Limits and care

High-cardinality data still costs money in volume, so sampling and retention apply. Some fields are high-cardinality *and* sensitive: user IDs may be fine, but emails, IP addresses and anything identifying under privacy law need a policy (pseudonymise, hash or omit); [[c16-pii-redaction]] covers this. And context only helps if fields are named consistently across services. If one service writes `userId`, another `user_id` and a third `uid`, a cross-service query fails. Shared conventions such as the **OpenTelemetry semantic conventions** (`http.request.method`, `user.id`, `service.name`) solve this; see [[c16-otel-semantic-conventions]].

## In real systems

A typical Spring Boot service on Kubernetes emits JSON logs to stdout with `trace_id` in every line, Micrometer metrics scraped by Prometheus, and OpenTelemetry traces exported via OTLP to a Collector that samples them and forwards to Tempo or Jaeger. Grafana shows RED dashboards per service and USE dashboards per node and connection pool; alerts on error rate and p99 latency page on-call; and each panel links to traces and logs filtered by the same time window and service. On AWS the same shape appears with CloudWatch Logs, CloudWatch metrics and X-Ray or an OTel distribution.

## Common mistakes

- **Treating the three pillars as three silos.** Without a shared `trace_id` and consistent `service.name`, you cannot move from an alert to the cause. Join them.
- **Alerting on averages.** Averages hide the tail; alert on percentiles or SLO burn rates.
- **Putting user IDs or full URLs into metric labels.** It explodes series count. Put them on spans and logs.
- **Alerting on every cause.** High CPU that does not hurt users should not wake anyone. Alert on symptoms, investigate causes.
- **Logging everything at DEBUG in production "for observability".** Volume is not insight; structure and context are.
- **Not monitoring the pipeline.** Dropped telemetry during an incident looks like silence.
- **Inconsistent field names across services**, which breaks every cross-service query.

## Interview perspective

**"What is the difference between monitoring and observability?"** Monitoring watches known signals against thresholds and detects predicted problems; observability is the property that lets you ask new questions of telemetry to diagnose unpredicted ones. Give an incident example where slicing by a context field found the cause.

**"Logs, metrics or traces for X?"** Alerts and trends: metrics. Latency across a call chain: traces. Exact error and business context of one failure: logs. Then explain how they link via trace IDs and exemplars.

**"What would you put on a service dashboard?"** RED per endpoint (rate, error rate, p50/p95/p99), plus saturation of key resources (connection pool, thread pool, CPU, heap), plus dependency latency.

**"Why not add `user_id` as a Prometheus label?"** Each distinct value creates a time series; series count multiplies across labels and exhausts memory. Use spans or logs for per-user context.

A follow-up interviewers like: *how would you find out that only one tenant is affected?* Group error events or spans by `tenant.id`, which requires that the attribute was emitted on them.

## Practice

1. For a REST service backed by PostgreSQL and a Redis cache, list the RED metrics for the service and the USE metrics for its connection pool, Redis client and host. Which would you alert on?
2. Change `RedMetrics.java` so 0.5% of requests are slow instead of 5%. Which percentile now shows the problem, and what does the average do?
3. Estimate the series count for `http_requests_total` labelled with `route` (60), `status` (8), `pod` (30) and `region` (3). Which label would you drop first if the budget allowed only 5,000 series?
4. Draw the telemetry pipeline for a service you know and mark where telemetry could be lost during a backend outage.

```quiz
Q: A team adds `customer_id` (about 2 million values) as a label on their request-count metric to debug a customer complaint. What is the likely result?
- [ ] Better dashboards with no other effect
- [x] A cardinality explosion: millions of new time series that overload the metrics store
- [ ] Prometheus automatically samples the label down to 100 values
- [ ] Nothing, because labels are stored as plain text
> Every distinct label combination is a separate series, so the series count multiplies by the number of customers. Metrics stores do not sample labels for you. Per-customer context belongs on spans or structured logs, where each event is stored once.
```

```quiz
Q: Which pairing of method and target is correct?
- [ ] RED for a disk, USE for an HTTP endpoint
- [x] RED for a request-serving service, USE for a resource such as a connection pool
- [ ] Both are only for hardware
- [ ] Golden signals replace both and do not include saturation
> RED (rate, errors, duration) describes how callers experience a service. USE (utilisation, saturation, errors) describes resources, including software ones like pools and queues. The golden signals are latency, traffic, errors and saturation, so they do include saturation.
```

```quiz
Q: The error-rate alert fires and the overall dashboard shows nothing else unusual. What makes the cause findable quickly?
- [ ] A larger CPU dashboard
- [ ] Raising the alert threshold
- [x] Request events (spans or logs) carrying context such as app version, tenant and region, queryable after the fact
- [ ] Increasing metric scrape frequency
> The cause of a novel failure is usually a shared attribute of the failing requests. It can only be found if that attribute was recorded on each event. More frequent or more numerous aggregate metrics still lack per-request context.
```

## Quick revision {#quick-revision}

- **Observability**: inferring internal state from emitted telemetry; ask new questions without shipping new code.
- **Logs**: timestamped events, richest detail, volume-priced. **Metrics**: aggregated numeric time series with labels, cheap per request, ideal for alerts. **Traces**: tree of spans per request sharing a trace ID; show where time and errors are; usually sampled.
- Join signals with `trace_id` on logs and exemplars on metrics: metric → trace → log.
- **Monitoring** = known questions, thresholds, alerts (known-knowns). **Observability** = diagnosing novel failures (unknown-unknowns). Alert on symptoms; diagnose causes.
- **USE** (resources): utilisation, saturation, errors. **RED** (services): rate, errors, duration. **Golden signals**: latency, traffic, errors, saturation.
- Report latency as percentiles; averages hide tails. Measure success and error latency separately.
- **Pipeline**: emit (instrumentation, OTel, Micrometer) → collect (agents, Collector; buffer, batch, enrich, sample, redact) → store (TSDB, log store, trace store; retention) → query (PromQL, LogQL, Logs Insights) → act (dashboards, alerts).
- Telemetry must never block the app; monitor the pipeline itself.
- **Cardinality** = distinct values. Metric series = product of label cardinalities. Never put IDs in metric labels.
- High-cardinality context goes on **wide events** (spans, structured logs). Use consistent names (OTel semantic conventions); handle PII.

## Key takeaways {#key-takeaways}

- Logs, metrics and traces are different data shapes with different costs; use metrics to detect, traces to locate, and logs to explain, and link them by trace ID.
- Monitoring detects the problems you predicted; observability lets you diagnose the ones you did not.
- RED tells you how a service feels to its callers, USE tells you which resource is struggling, and the golden signals combine both views.
- Telemetry passes through emit, collect, store, query and act; each stage can lose data or money, and the whole pipeline must never slow the application.
- The context that explains novel failures is usually high-cardinality; keep it on events, not metric labels, and name it consistently across services.
