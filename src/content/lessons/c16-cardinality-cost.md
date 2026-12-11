---
summary: Telemetry is not free, and its cost grows in ways that surprise teams, from one label that multiplies a metric into millions of series to debug logs that cost more than the service they describe. You will learn where the cost comes from, how to estimate it, which labels are dangerous, how head, tail and adaptive sampling keep the useful traces, and how per-service budgets keep spending under control.
difficulty: intermediate
minutes: 50
objectives:
  - Calculate the number of time series a metric produces and explain why high-cardinality labels break metric systems
  - Choose where per-user or per-request detail belongs instead of metric labels
  - Estimate log ingestion and retention cost and reduce it with levels, sampling, tiering and retention policies
  - Compare head-based, tail-based and adaptive sampling and design a tail-sampling policy
  - Design a telemetry budget for a service and the controls that enforce it
---

## Introduction

Every metric series, log line and span costs money three times: once to send, once to store, and again every time someone queries it. At small scale nobody notices. Then one day the Prometheus server runs out of memory, or the logging bill is larger than the compute bill of the services producing the logs, and the observability system itself becomes an incident.

The causes are rarely mysterious. A developer adds a `user_id` label to a latency histogram and the series count multiplies by fifty thousand. A service logs every request body at `INFO`. Every trace is kept, although 99 % of them are fast and successful and nobody will ever open one. This lesson is about the arithmetic behind those failures and the standard controls: keep metric labels bounded, decide how long and in which tier logs live, sample traces intelligently, and give each service a budget it can see.

## Before you start

- [[c16-metrics]] and [[c16-prometheus]]: what a time series and a label are, and how Prometheus stores them.
- [[c16-structured-logging]]: log levels and structured fields.
- [[c16-tracing]]: spans and traces. [[c16-trace-sampling]] introduced head sampling; this lesson extends it.
- [[c16-otel]]: the OpenTelemetry Collector, where most sampling and filtering happens.

## The intuition

A metrics system is like a filing cabinet with one drawer per unique combination of labels. Adding a label with four values turns every drawer into four. That is fine for `method` or `status`. Adding a label whose value is different for every user turns every drawer into fifty thousand, and the cabinet, which has to hold every open drawer in memory, collapses.

Logs and traces are more like a stream of paper. The cost is the volume of paper per second times how long you keep it. You control the first by writing less (levels, sampling) and the second by moving old paper to cheaper storage or shredding it. The analogy is imperfect for traces in one way: you cannot decide whether a trace is worth keeping until it is complete, which is exactly the problem tail sampling solves.

## Dangerous High-Cardinality Labels {#c16-high-cardinality-labels}

**Cardinality** is the number of distinct values something can take. For a metric, what matters is the number of distinct **label combinations**, because each one is a separate time series. A **high-cardinality label** is one with many possible values, such as a user id, request id, email, full URL, IP address or timestamp. Putting one on a metric is the most common way to break a metrics system.

### The arithmetic

The series count of a metric is the product of the number of values of each label, multiplied by the series per combination. A classic Prometheus histogram produces one series per bucket plus `_sum` and `_count`, so a histogram with 12 buckets (counting `+Inf`) produces 14 series per label combination.

```js title="series-count.js"
// How many time series does one histogram metric create?
const labels = {
  method: 4,        // GET POST PUT DELETE
  route: 40,        // templated routes like /orders/{id}
  status: 6,        // 200 201 400 404 500 503
  instance: 10,     // pods
};
const product = Object.values(labels).reduce((a, b) => a * b, 1);
console.log('label combinations:', product);
console.log('series for the histogram:', product * 14);

// Now someone adds user_id with 50,000 active users
const withUser = product * 50_000;
console.log('combinations with user_id:', withUser.toLocaleString('en-US'));
console.log('series with user_id:', (withUser * 14).toLocaleString('en-US'));
```

```output
label combinations: 9600
series for the histogram: 134400
combinations with user_id: 480,000,000
series with user_id: 6,720,000,000
```

The 134,400 is already a large number for one metric, and it is an upper bound: in practice not every method is used with every route and status, so the real count is lower. The `user_id` line is the point. Not every user hits every route either, so the true number would be far below 6.7 billion, but even a few percent of that is tens of millions of series, well beyond what a single Prometheus server can hold.

### Why it breaks things

Prometheus keeps recently written series in an in-memory **head block**, with an index from every label value to the series that contain it. Memory grows with the number of active series, on the order of a few kilobytes each including the index, so tens of millions of series means tens of gigabytes. Queries that aggregate over a metric must read every matching series, so dashboards slow down. And **churn**, where label values constantly change (a pod name per deployment, a request id), creates series that are written a few times and abandoned, yet stay in the head block and the index until they age out. Hosted metric services charge per active series, so the same mistake shows up as a bill instead of an out-of-memory crash.

### Which labels are dangerous

| Label | Verdict | Why |
|---|---|---|
| `method`, `status`, `status_class` | Safe | A handful of values |
| `route` (templated, `/orders/{id}`) | Safe | Bounded by the code's routes |
| Raw `path` (`/orders/81723`) | Dangerous | One value per id |
| `instance`, `pod` | Usually acceptable | Bounded at any moment, but churns on each deploy |
| `customer_tier` | Safe | A few values |
| `customer_id`, `user_id`, `session_id`, `trace_id` | Dangerous | Unbounded |
| `error_message` | Dangerous | Free text, often contains ids |
| `exception` class name | Acceptable with care | Bounded by code, but bound it to known classes |

A useful rule: a label is safe if you could list all its values on a whiteboard, and the list would not grow with traffic.

### Where the detail goes instead

The need behind a `user_id` label is real: "which customers are affected?" The answer is to put the identifier where cardinality is cheap. Put it on **spans** as an attribute and on **structured logs** as a field ([[c16-span-attributes]]); trace and log stores are indexed per event, not per series. Use **exemplars**, which attach a sample trace id to a histogram bucket, so a latency spike on a dashboard links to an example trace without a per-trace label. If a per-customer number is genuinely needed, aggregate it for a bounded set (top 50 customers by revenue, everyone else as `other`) or compute it from logs in a separate analytics store.

Detect problems before they reach production: count series per metric in the instrumentation library's tests, check `prometheus_tsdb_head_series` and the cardinality pages in Prometheus or Grafana, and set limits. Prometheus scrape configs accept `sample_limit` and `label_limit`, which fail a scrape that exceeds them rather than letting it take the server down. The Prometheus-specific details are in [[c16-prom-cardinality]].

> [!MISTAKE] Templating too late
> Spring Boot's Micrometer instrumentation uses the route template as its `uri` tag, but a hand-written metric using `request.getRequestURI()` records raw paths. So does a client metric built from the full URL. Always label with the template, or with `UNKNOWN` when no route matched, because 404 scanners send endless unique paths.

## Log Volume & Retention Cost {#c16-log-volume-cost}

**Log volume cost** is what you pay to ship, index and store logs, and it is usually the largest single item in an observability bill. Most log platforms charge per gigabyte ingested (and indexing is the expensive part), plus storage per gigabyte per month for as long as the logs are retained. Volume therefore depends on four numbers: requests per second, log lines per request, bytes per line, and days retained.

### Estimating it

```js title="log-cost.js"
// Monthly cost of one service's logs
const requestsPerSec = 800;
const linesPerRequest = 6;
const bytesPerLine = 450;
const pricePerGBIngested = 0.5;      // illustrative list price, USD
const pricePerGBMonthStored = 0.03;  // illustrative hot-storage price, USD
const retentionDays = 30;

const bytesPerDay = requestsPerSec * 86_400 * linesPerRequest * bytesPerLine;
const gbPerDay = bytesPerDay / 1e9;
const ingest = gbPerDay * 30 * pricePerGBIngested;
const storedGB = gbPerDay * retentionDays;  // steady state: this many GB always on disk
const storage = storedGB * pricePerGBMonthStored;
console.log(`${gbPerDay.toFixed(1)} GB/day`);
console.log(`ingest  $${ingest.toFixed(0)}/month`);
console.log(`storage $${storage.toFixed(0)}/month for ${storedGB.toFixed(0)} GB retained`);
```

```output
186.6 GB/day
ingest  $2799/month
storage $168/month for 5599 GB retained
```

The prices are illustrative, since they vary by vendor and contract, but the shape holds widely: ingestion and indexing dominate, and storage is the smaller part until retention grows long. So the most effective lever is **writing fewer bytes**, and the formula shows which ones. Six lines per request at 800 requests per second is the problem; one structured line per request with the same information would cut the bill by about five sixths.

### The levers

**Log levels.** Production services usually run at `INFO`, with `DEBUG` off. A single `DEBUG` statement left in a hot loop can produce more volume than everything else. Levels should be changeable at runtime (Spring Boot Actuator's `loggers` endpoint) so you can turn on detail for one logger during an investigation, then off again. See [[c16-log-levels-sampling]].

**One event per unit of work.** Instead of "received request", "validated", "saved", "responded", emit one **wide event** at the end of the request with all the fields: route, status, duration, user tier, trace id. It is cheaper and easier to query.

**Sampling.** Successful, repetitive logs can be sampled (keep 1 in 100 health-check lines, or 10 % of successful request logs) while errors and warnings are kept in full. Sample consistently by trace id so that a kept request has all its lines, and record the sample rate as a field so counts can be multiplied back.

**Dropping at the pipeline.** The OTel Collector or a log shipper (Fluent Bit, Vector) can drop or trim known-noisy events centrally: health checks, verbose framework messages, oversized stack traces. This helps when you cannot change the service quickly.

**Tiering and retention.** Not all logs need to stay searchable for months. A common pattern is 7 to 15 days in an indexed **hot** tier, then 90 days or more in cheap object storage (Amazon S3 or similar), searchable slowly or rehydrated on demand, and deletion after that. Retention also has a compliance side in both directions: audit logs may be legally required for years, while personal data must not be kept longer than needed. Write those as explicit policies per log type rather than one global setting.

> [!TIP]
> Metrics are far cheaper than logs for questions you ask repeatedly. If a dashboard runs a query that counts log lines every minute, turn it into a counter metric. Logs are for detail you cannot predict needing.

## Adaptive / Tail-Based Sampling {#c16-adaptive-sampling}

**Sampling** means keeping only some traces. **Head-based sampling** decides at the start of a trace, before anything is known about it. **Tail-based sampling** decides after the trace has finished, so it can keep the interesting ones: errors and slow requests. **Adaptive sampling** adjusts sampling rates automatically to keep the volume of kept traces near a target as traffic changes. Together they let you keep the traces you will actually open while dropping most of the rest.

### Why head sampling is not enough

Head sampling, covered in [[c16-trace-sampling]], is cheap and simple: the root service picks, say, 5 % of trace ids, and the `sampled` flag in `traceparent` tells every downstream service to follow. Its weakness is that the decision is blind. If 0.1 % of requests fail, a 5 % sample keeps only one in twenty of those failures, and the specific failing request a customer reports is probably gone. The traces you most need are the rarest, and head sampling keeps them at the same low rate as everything else.

### How tail sampling works

A tail sampler buffers all spans of a trace until the trace is complete (in practice, until no new span has arrived for a configured wait), then applies policies to the whole trace:

```js title="tail-decision.js"
// Tail-based sampling decision, made after the whole trace has arrived
function decide(trace, baselineRate) {
  if (trace.spans.some((s) => s.status === 'ERROR')) return 'keep: error';
  if (trace.durationMs > 2000) return 'keep: slow';
  // deterministic hash of the trace id, so every collector replica agrees
  const bucket = parseInt(trace.traceId.slice(-8), 16) / 0xffffffff;
  return bucket < baselineRate ? 'keep: baseline' : 'drop';
}

const traces = [
  { traceId: 'a1b2c3d4e5f6a7b8c9d0e1f2a3b4c5d6', durationMs: 140, spans: [{ status: 'OK' }] },
  { traceId: '0f1e2d3c4b5a69788796a5b4c3d2e1f0', durationMs: 95, spans: [{ status: 'ERROR' }] },
  { traceId: '11112222333344445555666677778888', durationMs: 3400, spans: [{ status: 'OK' }] },
  { traceId: '9999aaaabbbbccccddddeeee00000a00', durationMs: 120, spans: [{ status: 'OK' }] },
];
for (const t of traces) console.log(t.traceId.slice(0, 8), decide(t, 0.05));
```

```output
a1b2c3d4 drop
0f1e2d3c keep: error
11112222 keep: slow
9999aaaa keep: baseline
```

Every error and every slow trace is kept, and a small baseline of normal traces is kept so you still know what "healthy" looks like. The baseline uses the trace id rather than a random number so the decision is reproducible. In the OpenTelemetry Collector, the `tail_sampling` processor implements exactly this with policies such as `status_code`, `latency`, `probabilistic` and `and`/`composite` combinations, plus a `decision_wait` setting (commonly around 10 s).

```yaml title="otel-collector tail sampling (fragment)"
processors:
  tail_sampling:
    decision_wait: 10s
    policies:
      - name: errors
        type: status_code
        status_code: { status_codes: [ERROR] }
      - name: slow
        type: latency
        latency: { threshold_ms: 2000 }
      - name: baseline
        type: probabilistic
        probabilistic: { sampling_percentage: 5 }
```

A trace is kept if any policy says keep. The fragment shows only the processor; it belongs in a full collector configuration with receivers, exporters and a traces pipeline ([[c16-otel-collector]]).

### The costs of tail sampling

Tail sampling has real costs, and they are architectural. **All spans of a trace must reach the same collector instance**, because a collector cannot judge a trace it has only part of. With more than one collector, a first layer routes spans by trace id (the Collector's `loadbalancing` exporter) to a second layer that samples. The sampler must **buffer** every span for the decision wait, so memory scales with traffic times wait time. A span that arrives after the decision (a slow async consumer) is judged alone. And every service still has to *send* every span to the collector, so tail sampling cuts storage and backend cost but not the network and CPU cost of exporting. Many teams combine both: head-sample at a generous rate (say 25 %) to limit export volume, then tail-sample within that.

### Adaptive sampling

Fixed percentages break when traffic changes. 5 % of a quiet endpoint may be one trace a day, while 5 % of a high-traffic endpoint may still be thousands per second. **Adaptive sampling** sets rates per service or per operation to aim for a target number of kept traces per second. AWS X-Ray's default rule is a simple version: keep the first request each second (the reservoir), then 5 % of the rest, so every endpoint gets at least some traces. Jaeger's adaptive sampling computes per-operation probabilities centrally and pushes them to services, raising rates on rare operations and lowering them on busy ones. The trade-off is that the effective rate varies, so any count derived from traces has to be scaled by the rate recorded on each span; for counts, rates and percentiles, use metrics, which are never sampled.

> [!IMPORTANT]
> Sampling applies to traces and logs. Compute request rates, error ratios and latency percentiles from unsampled metrics. A dashboard built by counting sampled traces will be wrong whenever the sampling rate changes.

## Telemetry Budgets per Service {#c16-telemetry-budgets}

A **telemetry budget** is an agreed limit on how much observability data a service may produce, for example active metric series, log gigabytes per day and spans per second, with an owner, a dashboard showing usage against the limit, and controls that act when it is exceeded. It turns cost from a surprise bill at the end of the month into a number each team sees and manages, in the same way an error budget turns reliability into something a team can spend.

### Why per service

Observability cost is usually paid centrally by a platform team, while it is generated by dozens of product teams who never see the bill. Without attribution, nobody has a reason to remove a noisy log line, and the platform team ends up policing other teams' code. Per-service budgets fix the incentive: each service's consumption is visible next to its name, growth is discussed in the same review as compute spend, and teams decide for themselves what is worth paying for.

### Designing one

Start with measurement. Every metric series, log record and span must carry the service name (`service.name` in OpenTelemetry, a `job` or `service` label in Prometheus), so usage can be attributed. Then set limits per signal, sized from current usage and the service's traffic:

| Signal | Example budget | Measured by |
|---|---|---|
| Metrics | 50,000 active series | Series count per `service` in the metrics store |
| Logs | 40 GB/day ingested, 14 days hot | Bytes per `service.name` at the collector |
| Traces | 200 kept traces per second | Spans per service after sampling |

The budget should scale with traffic in some way, either as a per-request allowance (bytes of logs per request) or by review when traffic grows, otherwise a successful product looks like an offender.

### Enforcing it

Enforcement comes in layers, softest first. **Visibility**: a dashboard of usage against budget per service, and a weekly report. **Alerts**: a ticket-level alert to the owning team at 80 % of budget, never a page. **Pipeline controls**: when a service exceeds its log budget, the collector samples its `INFO` logs harder or drops `DEBUG`, while always keeping `WARN` and `ERROR`; Prometheus `sample_limit` rejects a scrape that suddenly explodes in series. **Review**: new metrics with new labels go through code review with an estimate of series count, as in the arithmetic above.

The hard rule is to never silently drop the data you need during an incident. Budgets should degrade the least valuable telemetry first (verbose logs, baseline traces) and protect errors, alerts' input metrics and audit logs entirely.

> [!NOTE]
> Budgets are a social tool as much as a technical one. A budget nobody agreed to gets bypassed. Set them with the owning teams, review them quarterly, and make it easy to request more when a feature genuinely needs it.

## How it works internally

Cost and cardinality show up at different layers. In a metrics store, every new label combination allocates a series in the in-memory head block plus index entries, and lives until the block is compacted. In a log store, cost is dominated by indexing: full-text indexes (Elasticsearch, OpenSearch) index every field, while label-indexed stores (Grafana Loki) index only a few labels and scan compressed chunks, trading query speed for much cheaper ingestion, which is why Loki labels have the same cardinality rules as Prometheus. In a tracing pipeline, head sampling happens inside each service's SDK, before export; tail sampling happens in the collector after all spans have arrived; and adaptive sampling adds a feedback loop from observed throughput back to the samplers.

## In real systems

A typical mature setup looks like this. Services use OpenTelemetry SDKs with a parent-based head sampler at a generous rate. A gateway layer of collectors routes spans by trace id to a sampling layer that keeps all errors, slow traces and a few percent of the rest. Logs go through the same collectors, which drop health checks, cap line size and apply per-service sampling when budgets are exceeded. Metrics stores enforce per-tenant series limits (Grafana Mimir and Cortex have per-tenant limits built in). A platform dashboard shows each team's series, log volume and span rate, and cost reviews include observability alongside compute and storage.

## Trade-offs and alternatives

Every control trades visibility for cost. Lower log levels save money but remove the detail you wanted in the incident nobody predicted. Shorter retention breaks investigations of slow-burning problems and year-over-year comparisons. Tail sampling keeps the right traces but adds infrastructure that must itself be monitored and scaled, and it fails open or closed in ways you must choose. Coarser metric labels keep series bounded but may hide the dimension that explains an outage. The general strategy is to keep **cheap, aggregated, unsampled metrics** for detection, and **sampled, detailed traces and logs** for explanation, linked by exemplars and trace ids.

## Common mistakes

- **Adding ids as metric labels.** User, order or request ids explode series counts. Put them on spans and logs, and use exemplars.
- **Computing rates from sampled traces.** The numbers change when the sampling rate changes. Use metrics.
- **Tail sampling across several collectors without routing by trace id.** Each instance sees fragments and makes wrong decisions. Add a load-balancing layer keyed by trace id.
- **One retention period for everything.** Debug logs kept for a year cost money and create privacy risk; audit logs deleted after 14 days may break compliance. Set retention per log type.
- **Budgets enforced by silently dropping errors.** Always protect the highest-value signals when trimming.

## Interview perspective

- *"Our Prometheus is out of memory. What do you check?"* Active series by metric name and by label (`topk` over `count by (__name__)`), recent changes that added labels, and churn from pods or ids. Mention `sample_limit` as a guard and exemplars as the alternative for per-request detail.
- *"Head versus tail sampling?"* Head is cheap and consistent but blind; tail keeps errors and slow traces but needs buffering and trace-id routing. Good answers mention combining them and computing rates from metrics.
- *"How would you cut a logging bill in half without losing debuggability?"* Measure by service and log type first, then consolidate to wide events, sample successful requests, drop noise in the pipeline, and tier retention, while protecting errors.

## Practice

1. A counter `http_requests_total` has labels `method` (5 values), `route` (60), `status` (8) and `pod` (12). Compute the upper bound on series. A teammate proposes adding `tenant_id` with 2,000 tenants. What happens, and what do you suggest instead?
2. Using the cost formula above, compute the effect of reducing lines per request from 6 to 1 and moving logs older than 7 days to a tier costing a tenth as much.
3. Write the policy list for a tail sampler that keeps all errors, all traces over 1.5 s on `/checkout`, and 2 % of everything else.
4. Draft a telemetry budget for a new service expected to serve 300 requests per second, with justification for each number.

```quiz
Q: Why is adding a `user_id` label to a latency histogram dangerous?
- [ ] Prometheus rejects labels whose values are numeric
- [x] Every distinct user creates a new series for each bucket, so memory and query cost grow with the number of users
- [ ] It makes the histogram's percentiles inaccurate
> Series count is the product of label value counts times series per combination; an unbounded label multiplies that by the user count. Prometheus accepts numeric strings as label values, and percentile accuracy is unchanged; the problem is the explosion in series.
```

```quiz
Q: What is required for tail-based sampling to work with three collector replicas?
- [ ] Each replica samples with a different random seed
- [ ] Services must make the sampling decision before exporting
- [x] All spans of a trace must be routed to the same replica, for example by a load-balancing layer keyed on trace id
> A tail sampler judges the whole trace, so it needs every span of it. Different seeds would make inconsistent decisions, and deciding in the services is head sampling, which cannot see errors or latency that have not happened yet.
```

```quiz
Q: A dashboard shows request rate by counting stored traces. After switching to adaptive sampling, the graph drops by 60 % while traffic is unchanged. What is the right fix?
- [ ] Disable adaptive sampling
- [x] Compute request rate from an unsampled metric counter, keeping traces for detail
- [ ] Increase trace retention
> Sampled traces are not a reliable count once rates vary; metrics are never sampled. Disabling adaptive sampling hides the symptom and restores the cost problem, and retention does not affect how many traces are kept per second.
```

## Quick revision {#quick-revision}

- Series = product of label value counts × series per combination (classic histogram: buckets + `_sum` + `_count`).
- **Dangerous labels**: user, session, request, trace and order ids, raw paths, emails, IPs, free-text messages. Safe if you could list all values and the list does not grow with traffic.
- Put ids on **spans and logs**, use **exemplars**, or bound to top-N plus `other`. Guard with `sample_limit` and series dashboards.
- Log cost ≈ requests/s × lines/request × bytes/line, ingested, plus storage × retention. Ingestion and indexing dominate.
- Levers: levels changeable at runtime, one wide event per request, sample successes (keep errors), drop noise in the pipeline, hot/cold tiers, retention per log type.
- **Head sampling**: decided at the start, cheap, blind. **Tail sampling**: decided after completion, keeps errors and slow traces, needs buffering and trace-id routing. **Adaptive**: rates adjusted to hit a target throughput.
- Compute rates and percentiles from **metrics**, never from sampled data.
- **Telemetry budgets**: per-service limits per signal, attribution by `service.name`, dashboards, 80 % alerts, pipeline controls that degrade low-value data first.

## Key takeaways {#key-takeaways}

- Metric cost is driven by cardinality, a product of label value counts, so one unbounded label can multiply a metric by millions.
- Per-request identity belongs on traces and logs, which are indexed per event, not on metrics.
- Logs usually dominate the bill; the cheapest byte is the one never written, so reduce lines before shortening retention.
- Tail sampling keeps the traces you will actually open, at the price of buffering and routing infrastructure; combine it with head sampling and unsampled metrics.
- Budgets make telemetry cost visible to the teams who generate it, and should trim the least valuable data first.
