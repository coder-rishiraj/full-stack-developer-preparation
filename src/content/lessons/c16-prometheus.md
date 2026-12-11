---
summary: Prometheus is the open-source metrics system most backend teams run. It scrapes numbers from your services, stores them as time series and answers questions in PromQL. You will learn how scraping and discovery work, how to write and precompute queries, why label cardinality can take the server down, and how to make it highly available and keep data for a long time.
difficulty: intermediate
minutes: 75
objectives:
  - Explain the pull model, the scrape loop and the job and instance labels Prometheus attaches to every series
  - Write PromQL that turns counters into rates, aggregates across labels and computes p99 latency from histogram buckets
  - Configure Kubernetes service discovery and relabeling to choose targets and shape their labels
  - Design recording rules that precompute expensive dashboard and alert queries
  - Diagnose a cardinality explosion and choose between replicas, federation and remote write for HA and long-term storage
---

## Introduction

You have instrumented a Spring Boot service with Micrometer, and `/actuator/prometheus` now prints a page of numbers: request counts, latency buckets, heap usage. Those numbers are only a snapshot. To draw a graph of yesterday's error rate, or to page someone when the error rate climbs, something has to read that page regularly, keep every reading with a timestamp, and let you query the history.

**Prometheus** is that something. It is an open-source monitoring system, a graduated Cloud Native Computing Foundation (CNCF) project, built around four jobs:

1. **Scrape**: every few seconds it sends an HTTP `GET` to each target's metrics endpoint and parses the text it gets back.
2. **Store**: each reading becomes a sample in a local **time series database (TSDB)** on the server's disk.
3. **Query**: its query language, **PromQL**, computes rates, ratios, percentiles and aggregates over those series. Grafana dashboards are mostly PromQL.
4. **Evaluate rules**: on a schedule it runs recording rules (saving query results as new series) and alerting rules (sending alerts to Alertmanager when an expression is true for long enough).

It is the default metrics stack for Kubernetes, and the format it reads (the Prometheus exposition format, standardised as OpenMetrics) is spoken by Micrometer, by the OpenTelemetry Collector and by hundreds of exporters for databases, queues and operating systems.

This lesson goes from the server's architecture to PromQL, scraping and discovery, recording rules, cardinality, and finally high availability and long-term storage.

## Before you start

- [[c16-metrics]]: counters, gauges and histograms, and why a counter only goes up. PromQL assumes you know which type you are querying.
- [[c16-metric-labels]]: every distinct label combination is a separate series. The cardinality section builds on that.
- [[c16-pull-vs-push]]: why Prometheus pulls rather than receiving pushes.
- [[c16-micrometer]]: how a Spring Boot app exposes `/actuator/prometheus`.

## The intuition

Picture a meter reader for a block of flats. Every fifteen minutes she walks past each flat, reads its electricity meter and writes the reading in a ledger with the time. She never asks tenants to phone in readings; she has a list of flats and visits them. If a door is locked, she writes "no answer" for that flat, and that is itself useful: something is wrong there.

The meters only go up, so the ledger can answer "how much power did flat 4 use between 2 and 3 pm?" by subtracting two readings, even if she missed one visit in between. The ledger lets her add up a whole floor or compare buildings.

Prometheus is the meter reader. The list of flats is service discovery, the visit is a scrape, the ledger is the TSDB, "no answer" is the `up` series being `0`, and the subtraction is `rate()`. The analogy breaks in one place: a real meter reader carries the readings away, while Prometheus keeps everything on its own disk. If that server dies, so does its ledger. That is why high availability gets its own section.

## How Prometheus works internally

```mermaid title="One Prometheus server and the systems around it"
flowchart LR
  SD["Service discovery (Kubernetes API, Consul, files)"] --> S[Scrape manager]
  S -->|"GET /metrics every 15s"| T1[App pods]
  S -->|"GET /metrics"| T2[node_exporter]
  S --> DB[("TSDB: head block + WAL, 2h blocks on disk")]
  DB --> Q[PromQL engine]
  R[Rule manager] --> Q
  R -->|recorded series| DB
  R -->|firing alerts| AM[Alertmanager]
  G[Grafana] -->|PromQL over HTTP| Q
  DB -.->|remote_write| LT["Long-term store (Mimir, Thanos, Cortex)"]
```

**Service discovery** produces a list of targets. The **scrape manager** visits each one on its `scrape_interval`. A scrape returns lines like these:

```text
# TYPE http_server_requests_seconds_count counter
http_server_requests_seconds_count{method="GET",status="200",uri="/orders"} 18342
http_server_requests_seconds_count{method="GET",status="500",uri="/orders"} 17
# TYPE jvm_memory_used_bytes gauge
jvm_memory_used_bytes{area="heap",id="G1 Eden Space"} 4.194304E7
```

Prometheus adds two labels to every series it scrapes: **`job`** (the name of the scrape config) and **`instance`** (the target's `host:port`). It also writes a few series of its own for each scrape. The most useful is **`up`**: `1` if the scrape succeeded, `0` if it failed. `scrape_duration_seconds` and `scrape_samples_scraped` tell you how slow and how big each scrape was.

Each sample goes into the **head block**, an in-memory structure holding roughly the last two hours, and is appended to a **write-ahead log (WAL)** so a crash does not lose it. Every two hours the head is cut into an immutable on-disk **block**, and blocks are later **compacted** into larger ones. Data older than the retention period (15 days by default, set with `--storage.tsdb.retention.time` or `--storage.tsdb.retention.size`) is deleted. The cost that matters most is the head: each *active series* holds an index entry, its label set and a chunk of recent samples in memory. Memory grows with the number of series, not with how often they change, which is the root of the cardinality problem later on.

A minimal configuration that scrapes one Spring Boot service:

```yaml title="prometheus.yml"
global:
  scrape_interval: 15s      # the built-in default is 1m; 15s-30s is typical
  evaluation_interval: 15s  # how often rules run

rule_files:
  - rules/*.yml

scrape_configs:
  - job_name: orders-api
    metrics_path: /actuator/prometheus
    static_configs:
      - targets: ['orders-1:8080', 'orders-2:8080']
```

Two targets, one job. Every series from them gets `job="orders-api"` and `instance="orders-1:8080"` or `instance="orders-2:8080"`.

## PromQL Basics {#c16-promql-basics}

**PromQL** (Prometheus Query Language) is the language you use to read Prometheus data. Every Grafana panel, every alert and every recording rule is a PromQL expression. It looks small, but it is built around one idea that trips up newcomers: an expression returns a *set of series*, not a single number, and most functions only make sense for one metric type.

### Selectors and the four value types

The simplest expression is a metric name. It returns the latest sample of every series with that name: an **instant vector**, one value per series at the evaluation time.

```promql
http_server_requests_seconds_count
```

Curly braces filter by label. There are four matchers: `=` (equal), `!=` (not equal), `=~` (regex match) and `!~` (regex does not match). Regexes are fully anchored, so `status=~"5.."` matches `500` and `503` but not `1500`.

```promql
http_server_requests_seconds_count{job="orders-api", status=~"5.."}
```

Add a duration in square brackets and you get a **range vector**: for each series, every sample in that window. `[5m]` with a 15-second scrape interval gives about 20 samples per series. You cannot graph a range vector directly. It exists to be fed to functions such as `rate()`. The other two types are a **scalar** (a plain number such as `0.05`) and a string, which is rarely used.

"Latest sample" has a limit. When a series stops being scraped, an instant query keeps finding its last value for up to **five minutes** (the lookback delta), unless Prometheus marked it stale. Prometheus writes a staleness marker when a target disappears from a scrape, so a deleted pod's series end cleanly instead of floating on.

### Turning counters into rates

A raw counter is a number that has been going up since the process started. Graphing it shows an ever-rising line that says nothing useful, and it drops to zero whenever the process restarts. What you want is *how fast* it is rising, so you wrap it in `rate()`:

```promql
rate(http_server_requests_seconds_count{job="orders-api"}[5m])
```

`rate(v[5m])` takes each series' samples in the last five minutes, works out the increase, and divides by the window to give an average **per-second** rate. Two details make it correct:

- **Counter resets.** If a value is lower than the one before it, the process must have restarted. `rate()` treats the new value as fresh growth rather than a huge negative jump.
- **Extrapolation.** The first and last samples are rarely exactly at the edges of the window, so `rate()` extrapolates to the window boundaries. That is why `increase()` (which is `rate()` times the window length) can return a non-integer such as `40.3` for a counter of whole requests.

Here is the reset handling on its own, without extrapolation, so you can see why it matters:

```js title="counter-reset.js"
// Samples of a counter scraped every 15 s: [secondsSinceStart, value]
const samples = [
  [0, 1000], [15, 1150], [30, 1300], [45, 1420],
  [60, 30],   // the process restarted: counter began again from 0
  [75, 180], [90, 330],
];

function increase(points) {
  let total = 0;
  for (let i = 1; i < points.length; i++) {
    const prev = points[i - 1][1];
    const cur = points[i][1];
    // A drop can only mean a reset, so the new value is all new growth
    total += cur >= prev ? cur - prev : cur;
  }
  return total;
}

const inc = increase(samples);
const seconds = samples.at(-1)[0] - samples[0][0];
console.log(`increase over ${seconds}s: ${inc}`);
console.log(`per-second rate: ${(inc / seconds).toFixed(2)}`);
console.log(`naive last - first: ${samples.at(-1)[1] - samples[0][1]}`);
```

```output
increase over 90s: 750
per-second rate: 8.33
naive last - first: -670
```

Subtracting the first reading from the last gives `-670`, which is nonsense. Summing the step-by-step increases and counting the post-restart value as growth gives 750 requests. Real `rate()` does the same, then extrapolates to the window edges.

Pick a window of **at least four scrape intervals**. With fewer than two samples in the window, `rate()` returns nothing, and with only two or three, one missed scrape makes the line jump. `irate()` uses only the last two samples. It reacts faster on a zoomed-in graph but is too jumpy for alerts. Never apply `rate()` to a gauge: every decrease looks like a reset and the result is garbage. For a gauge use the value itself, or `avg_over_time()`, `max_over_time()` and `deriv()`.

### Aggregation

`rate()` still returns one series per label combination: per pod, per URI, per status. Usually you want a total. Aggregation operators combine series, and `by` or `without` say which labels to keep:

```promql
# Requests per second for the whole service, split only by status
sum by (status) (rate(http_server_requests_seconds_count{job="orders-api"}[5m]))
```

The other aggregators work the same way: `avg`, `min`, `max`, `count`, `topk(5, …)`, `bottomk`, `quantile`. `without (instance)` keeps every label except `instance`, which is handy when you do not know all the labels in advance.

**Order matters: rate first, then sum.** `rate(sum(x)[5m])` is not even valid syntax without a subquery, and the subquery version is wrong anyway. When one pod restarts, its counter drops, and the sum drops with it. `rate()` would see a reset in a sum that never really reset. Take the rate of each raw counter, then add the rates.

### Binary operators and ratios

Arithmetic between two instant vectors matches series with identical label sets. Error ratio is the classic example:

```promql
sum by (job) (rate(http_server_requests_seconds_count{status=~"5.."}[5m]))
/
sum by (job) (rate(http_server_requests_seconds_count[5m]))
```

Both sides are aggregated down to `job`, so they match one to one and the result is the fraction of requests that failed. If the two sides have different labels, use `on (labels)` or `ignoring (labels)` to say which labels to match on, and `group_left` when many series on the left match one on the right. A typical use is joining a version label from an info metric onto a rate.

Comparison operators filter. `… > 0.05` keeps only the series whose value is above 5% and drops the rest. That is exactly what an alerting rule needs: the alert fires for every series the expression returns.

### Percentiles from histograms

A Micrometer timer with histogram buckets enabled exports cumulative `_bucket` counters with an `le` ("less than or equal") label. To get p99 latency, take the rate of each bucket, sum across instances while keeping `le`, and interpolate:

```promql
histogram_quantile(0.99,
  sum by (le) (rate(http_server_requests_seconds_bucket{job="orders-api"}[5m])))
```

Forgetting `le` in the `by` clause is the most common mistake: without it, `histogram_quantile` has no buckets to work with and returns nothing. The result is an estimate. Prometheus assumes requests are spread evenly inside a bucket, so its accuracy depends on where the bucket boundaries are. If the boundaries are 0.1 s and 0.5 s, a p99 of "0.42 s" really means "somewhere between 0.1 and 0.5". See [[c16-histograms-summaries]] for choosing buckets. Newer Prometheus versions also support *native histograms*, which pick bucket boundaries automatically; check your version's documentation before relying on them.

### Time modifiers

`offset 1w` shifts a selector back in time. `rate(x[5m]) / rate(x[5m] offset 1w)` compares today's traffic with the same moment last week. The `@` modifier pins evaluation to a fixed Unix timestamp, which is useful for reproducing an incident's graph. Functions such as `absent(up{job="orders-api"})` return a series only when nothing matches, which lets you alert on a target that has vanished entirely rather than one that reports `up == 0`.

```quiz
Q: A dashboard shows `sum(http_server_requests_seconds_count)` and the line drops sharply every time a pod restarts. What is the correct fix?
- [ ] Wrap the whole expression in `rate(...)[5m]` so the drops are smoothed
- [x] Use `sum(rate(http_server_requests_seconds_count[5m]))`: rate each counter first, then sum
- [ ] Switch the metric to a gauge so it can go down
- [ ] Use `max` instead of `sum` across pods
> `rate()` only handles resets correctly on the raw counter of one process. Summing first hides which series reset, so a restart looks like a real drop. Rating each series and then summing gives the correct requests per second. Changing the metric to a gauge would lose the property that missed scrapes lose nothing.
```

## Scraping & Service Discovery {#c16-scrape-service-discovery}

**Scraping** is how Prometheus collects data: an HTTP `GET` to each target's metrics endpoint every `scrape_interval`, with a `scrape_timeout` (10 s by default, and it must not exceed the interval). **Service discovery** is how it knows which targets exist. Static lists work for three VMs, but in Kubernetes pods come and go every deploy, with new IP addresses each time. Nobody could keep a static list up to date, so Prometheus asks the platform instead.

### What a scrape does

For each target, on each interval, Prometheus:

1. sends `GET <scheme>://<address><metrics_path>` with a header saying how long it will wait;
2. parses the response into samples, all stamped with the scrape's start time;
3. applies `metric_relabel_configs` to each sample (see below);
4. appends the samples to the TSDB and writes `up`, `scrape_duration_seconds` and `scrape_samples_scraped`;
5. writes staleness markers for any series that was present last time and is missing now.

If the request fails or times out, `up` becomes `0` and no other samples are written for that scrape. Because the target's counters are cumulative, the next successful scrape still includes everything that happened in between. Only resolution is lost. A long stop-the-world GC pause that exceeds `scrape_timeout` is a common cause of gaps on JVM services.

Prometheus also attaches the target's labels to every series. With `honor_labels: false` (the default), if the scraped data already carries a `job` or `instance` label, the target's value wins and the scraped one is renamed to `exported_job` or `exported_instance`. Set `honor_labels: true` only when scraping something that relays other systems' metrics, such as the Pushgateway, where the scraped labels are the real ones.

### Kubernetes service discovery

`kubernetes_sd_configs` watches the Kubernetes API and turns objects into targets. The `role` decides what becomes a target: `node`, `pod`, `service`, `endpoints`, `endpointslice` or `ingress`. Each discovered target comes with **meta labels** describing it, for example `__meta_kubernetes_namespace`, `__meta_kubernetes_pod_name`, `__meta_kubernetes_pod_label_app` and `__meta_kubernetes_pod_annotation_<name>`. Any label starting with `__` is temporary: it exists while Prometheus decides what to do with the target, and is dropped before samples are stored.

That decision is made by **relabeling**. `relabel_configs` is a list of rules applied, in order, to each *target's* labels before it is scraped. A rule can keep or drop the target, rewrite a label, or copy meta labels into real ones. A common pattern scrapes only pods that opted in with an annotation:

```yaml title="prometheus.yml (Kubernetes pods)"
scrape_configs:
  - job_name: kubernetes-pods
    kubernetes_sd_configs:
      - role: pod
    relabel_configs:
      # 1. Keep only pods annotated prometheus.io/scrape: "true"
      - source_labels: [__meta_kubernetes_pod_annotation_prometheus_io_scrape]
        action: keep
        regex: "true"
      # 2. Let the pod override the path, e.g. /actuator/prometheus
      - source_labels: [__meta_kubernetes_pod_annotation_prometheus_io_path]
        action: replace
        target_label: __metrics_path__
        regex: (.+)
      # 3. Copy useful metadata into real labels that survive storage
      - source_labels: [__meta_kubernetes_namespace]
        target_label: namespace
      - source_labels: [__meta_kubernetes_pod_label_app]
        target_label: service
      - source_labels: [__meta_kubernetes_pod_name]
        target_label: pod
```

Rule 1 uses `keep`: targets whose annotation does not match `true` are discarded. Rule 2 writes to `__metrics_path__`, one of the special labels that control the scrape itself (along with `__address__` and `__scheme__`). Rules 3 to 5 copy meta labels into permanent ones, so a query can filter by `namespace` or `service`. The `prometheus.io/scrape` annotation is a community convention implemented by these rules, not a Kubernetes or Prometheus built-in. Without the `keep` rule, every pod would be scraped.

Many clusters use the **Prometheus Operator** instead of hand-written configs. You declare a `ServiceMonitor` or `PodMonitor` custom resource next to your app ("scrape services labelled `app: orders` on port `http`, path `/actuator/prometheus`"), and the operator generates the scrape config and relabeling for you. The mechanism underneath is exactly what is shown above.

Outside Kubernetes the same model applies with other discovery mechanisms: `ec2_sd_configs` for AWS instances, `consul_sd_configs`, `dns_sd_configs` for SRV records, and `file_sd_configs`, where any tool can write a JSON or YAML list of targets that Prometheus watches.

### Relabeling samples after the scrape

`metric_relabel_configs` uses the same rule syntax but runs on each *scraped sample*, after the scrape and before storage. It is your last chance to drop expensive data:

```yaml
    metric_relabel_configs:
      # Drop a high-cardinality metric that nobody queries
      - source_labels: [__name__]
        regex: tomcat_sessions_.*
        action: drop
      # Remove a label that holds a unique id per request
      - regex: request_id
        action: labeldrop
```

Prometheus still downloads and parses dropped samples, so fixing the application is better, but this protects the server while the fix ships.

### Push exceptions

Pull needs a process that lives long enough to be scraped. A batch job that runs for 20 seconds may finish between scrapes. For that case, the **Pushgateway** accepts pushed metrics and holds them for Prometheus to scrape. Use it only for service-level batch jobs. It never forgets a series until you delete it, it does not represent the job's health in `up`, and it becomes a single point of failure if every service pushes through it.

```quiz
Q: A team adds a `keep` relabel rule for pods with annotation `prometheus.io/scrape: "true"`, but their Spring Boot pod, which has the annotation, returns 404 on every scrape. What is the most likely cause?
- [ ] `keep` rules drop targets that match the regex
- [x] The scrape uses the default path `/metrics`, but the app serves `/actuator/prometheus`, and nothing sets `__metrics_path__`
- [ ] Meta labels are removed before relabeling runs
- [ ] Prometheus cannot scrape pods, only services
> The target was kept, since a 404 means Prometheus reached it. The default `metrics_path` is `/metrics`, and Spring Boot's Actuator serves `/actuator/prometheus`. Set `metrics_path` in the job, or add a rule that copies a path annotation into `__metrics_path__`. Meta labels are available during relabeling and dropped only afterwards.
```

## Recording Rules {#c16-recording-rules}

A **recording rule** is a PromQL expression that Prometheus evaluates on a schedule, saving the result as a new time series under a name you choose. A query that would otherwise be recomputed from thousands of raw series every time someone opens a dashboard is computed once per interval instead, and dashboards and alerts read the small precomputed series.

### Why you need them

Take the p99 query from earlier across a fleet of 200 pods, 40 URIs, 5 statuses and 15 buckets. That is up to 600,000 bucket series, and a dashboard asking for 24 hours at 15-second resolution makes the engine evaluate the expression 5,760 times. With ten engineers opening the board during an incident, Prometheus spends its time recomputing the same answer, while the incident makes it slower. Alerting rules add their own copy of the same work every evaluation interval.

A recording rule moves that work to one place. Every 15 seconds the rule manager evaluates the expression once and writes a handful of output series. Dashboards then query those, which is fast because there are only a few of them and no aggregation is needed.

### Writing them

Rules live in YAML files listed under `rule_files`, grouped into named groups:

```yaml title="rules/orders.yml"
groups:
  - name: orders-api-red
    interval: 30s           # optional; defaults to global evaluation_interval
    rules:
      - record: job:http_server_requests:rate5m
        expr: sum by (job) (rate(http_server_requests_seconds_count[5m]))

      - record: job:http_server_requests_errors:rate5m
        expr: sum by (job) (rate(http_server_requests_seconds_count{status=~"5.."}[5m]))

      # Builds on the two rules above, which run first in the same group
      - record: job:http_server_requests_errors:ratio_rate5m
        expr: job:http_server_requests_errors:rate5m / job:http_server_requests:rate5m

      - record: job_le:http_server_requests_seconds_bucket:rate5m
        expr: sum by (job, le) (rate(http_server_requests_seconds_bucket[5m]))
```

The names follow the Prometheus convention **`level:metric:operations`**: `level` is the labels the result is aggregated to (`job`, or `job_le`), `metric` is the original metric name, and `operations` lists what was applied (`rate5m`, `ratio_rate5m`). It looks fussy, but it means anyone reading `job:http_server_requests_errors:ratio_rate5m` knows exactly what it is without opening the rule file.

Rules within a group run **in order**, one after another, each at the same evaluation timestamp, so a later rule can use the output of an earlier one, as the ratio rule does. Different groups run independently and concurrently. Put rules that depend on each other in the same group.

Note the last rule. It records bucket *rates* summed by `le`, not the p99 itself. Then `histogram_quantile(0.99, job_le:http_server_requests_seconds_bucket:rate5m)` gives p99, and so does p50 or p95, from the same precomputed data. Recording a quantile directly would lock you into one percentile and make it impossible to average or recombine later.

You can check rule files before deploying them with `promtool check rules rules/orders.yml`, and unit-test them with `promtool test rules`, which feeds in synthetic series and asserts on the output.

### Rules to avoid

A recording rule is only useful if it *reduces* the number of series. A rule that keeps every label, such as `rate(x[5m])` with no aggregation, doubles your series count and saves nothing. Rules also only start recording from the moment they are deployed. History is not backfilled automatically (`promtool tsdb create-blocks-from rules` can backfill if you need it). And a recorded rate is fixed at its window: if a dashboard needs `[1h]`, record that separately or compute it from the raw data.

Alerting rules use the same files and groups, with `alert:` instead of `record:`. They are covered in [[c16-alerting]].

```quiz
Q: Why does a well-designed recording rule store `sum by (job, le) (rate(..._bucket[5m]))` rather than the p99 value directly?
- [ ] `histogram_quantile` cannot be used inside a recording rule
- [x] Bucket rates can still produce any quantile later, and can be summed further; a stored p99 cannot be recombined into a different percentile or aggregated across jobs
- [ ] Stored quantiles use more disk space than bucket rates
- [ ] Recording rules can only contain `sum` expressions
> `histogram_quantile` is allowed in rules, but percentiles do not add: you cannot average two jobs' p99 into a fleet p99. Rated buckets keep the distribution, so p50, p95 and p99, per job or summed across jobs, all come from one recorded series set.
```

## Prometheus Cardinality Explosions {#c16-prom-cardinality}

**Cardinality** is the number of distinct time series a metric produces, which is the number of distinct combinations of its label values. A **cardinality explosion** is what happens when one label suddenly has thousands or millions of values: the series count multiplies, Prometheus's memory grows with it, queries slow down, and the server can run out of memory and crash, taking your monitoring down at the moment you need it.

### Where the series come from

The series count of a metric is the product of the number of values of each label. Suppose `http_server_requests_seconds_bucket` has these labels:

| Label | Distinct values |
|---|---|
| `instance` | 50 pods |
| `method` | 4 |
| `uri` | 30 routes |
| `status` | 6 |
| `le` | 15 buckets |

That is 50 × 4 × 30 × 6 × 15 = 1,080,000 possible series. In practice not every combination occurs, but even a fifth of that is over 200,000 series from one metric. Every one of those series lives in the head block's memory, with its label set, index postings and a chunk of samples. Adding one more label with 10 values multiplies the whole thing by 10.

### How explosions happen

The classic causes are labels whose values are **unbounded**, meaning they grow with users or traffic rather than with your code:

- **Raw URIs**: `uri="/orders/83914"` instead of the route template `uri="/orders/{id}"`. Spring MVC's Micrometer instrumentation uses the template, but a custom filter that reads `request.getRequestURI()` does not. Bots probing random paths each make a new series. Micrometer tags unmatched paths as `NOT_FOUND` or `UNKNOWN` instead, for exactly this reason.
- **Identifiers**: `user_id`, `order_id`, `session_id`, `trace_id`, email addresses.
- **Free text**: exception messages, SQL text, user agent strings.
- **Churn**: values that are bounded at any one moment but keep changing, such as pod names in a cluster that deploys twenty times a day. Each deploy creates a fresh set of series and the old ones stay in the head until it is compacted, so churn inflates memory and makes long-range queries touch many dead series.

The test for a label is: *can I write down the full set of values today, and will it stay roughly the same size as traffic grows?* If the answer is no, the value belongs in logs or trace attributes, where per-event detail is cheap ([[c16-high-cardinality-labels]]).

### Detecting it

Prometheus tells you where its series are. The **TSDB status page** in the web UI (`/tsdb-status`) lists the metric names and label names with the most series, and `promtool tsdb analyze` does the same offline. In PromQL:

```promql
# The ten metric names with the most series right now
topk(10, count by (__name__) ({__name__=~".+"}))

# Total series in the head block, and how fast new ones are being created
prometheus_tsdb_head_series
rate(prometheus_tsdb_head_series_created_total[5m])
```

The first query is itself expensive on a large server, so run it once, not on a dashboard. `prometheus_tsdb_head_series` is cheap, so alert on it: a sudden step after a deploy is the clearest sign of a new bad label. `scrape_series_added` per target shows which target introduced the new series.

### Defending against it

Fix the source first: change the label to a bounded template, or remove it. Then add guards so one bad deploy cannot take the server down:

```yaml
scrape_configs:
  - job_name: orders-api
    sample_limit: 20000        # fail the whole scrape if a target exposes more
    label_limit: 30            # max labels per series
    label_value_length_limit: 200
```

With `sample_limit` set, a target that exceeds the limit has its scrape rejected (`up` becomes `0`, so it shows up) rather than flooding the TSDB. That trades the metrics of one misbehaving service for the safety of everyone else's. `metric_relabel_configs` with `drop` or `labeldrop` removes known offenders while the application fix ships.

```quiz
Q: A metric has labels `instance` (20 values), `uri` (25 values) and `status` (5 values). A developer adds `customer_tier` with 3 values. How many series can the metric now produce, and is the new label a problem?
- [ ] 53 series; adding labels adds to the count
- [x] 7,500 series (20 × 25 × 5 × 3); the label is fine because its values are bounded and small
- [ ] 2,500 series; labels with few values do not count
- [ ] It is a problem because every new label is a cardinality explosion
> Series multiply: 20 × 25 × 5 = 2,500 before, times 3 = 7,500 after. Tripling is a real cost to budget for, but the label is bounded and will not grow with traffic. Labels like `customer_id`, whose values grow with users, are what explode.
```

## HA, Federation & Long-Term Storage {#c16-prom-ha}

A single Prometheus server is a single point of failure: if it crashes, restarts for an upgrade or loses its disk, you lose dashboards and alerts during the outage, and possibly history. Its local storage is also deliberately simple: one machine, a retention of days or weeks, no replication. This section covers the three tools that fix that: **HA pairs** for availability, **federation** for aggregating across servers, and **remote write** to a long-term store for durability and global queries.

### High availability: run two identical servers

Prometheus has no clustering. The standard answer is to run **two identical replicas** with the same configuration, each scraping every target independently. Each has a complete copy of the data, so either can serve queries and evaluate alerts if the other is down. Their samples differ slightly in timing, because they scrape at different moments, which is harmless.

Both replicas evaluate the same alerting rules, so both send every alert. **Alertmanager** deduplicates them. You run Alertmanager itself as a cluster of usually three instances that gossip with each other (the `--cluster.peer` flags), and point each Prometheus at *all* of them. Alertmanager instances share notification state and silences, so one page goes out even though two Prometheus servers fired the alert to three Alertmanagers.

Each replica should set a distinguishing **external label**, which is attached when data leaves the server (alerts, federation, remote write):

```yaml
global:
  external_labels:
    cluster: eu-west-1-prod
    replica: A      # B on the other server
```

Alertmanager's deduplication needs the alert labels to be identical, so configure it to ignore the replica label, or drop it from alerts with `alert_relabel_configs`. Long-term stores use the replica label to deduplicate stored data, as described below.

The pair does not solve two things: a replica that was down has a gap in its own history, and each server still only knows about its own cluster.

### Federation

**Federation** lets one Prometheus scrape selected series from another through its `/federate` endpoint. The common pattern is hierarchical: each cluster's Prometheus records aggregated series with recording rules, and a global Prometheus federates only those aggregates.

```yaml title="global prometheus.yml"
scrape_configs:
  - job_name: federate
    honor_labels: true            # keep the source's job and instance labels
    metrics_path: /federate
    params:
      'match[]':
        - '{__name__=~"job:.*"}'  # only recording-rule outputs
    static_configs:
      - targets: ['prom-eu:9090', 'prom-us:9090']
```

Federation works well for a small number of aggregates. It breaks down when used to copy everything to a central server: each scrape becomes enormous, the global server needs as much memory as all the others combined, and it inherits every gap. For full data in one place, use remote write.

### Remote write and long-term stores

**Remote write** streams every sample, shortly after it is scraped, to an external system over HTTP. Prometheus buffers from its WAL, so a short outage of the receiver causes delay, not loss, as long as the WAL still holds the data (about two hours by default). Compatible long-term stores include:

| System | How it ingests | What it adds |
|---|---|---|
| **Grafana Mimir** / **Cortex** | Remote write into a horizontally scaled cluster | Multi-tenant, replicated, object-storage backed, global PromQL |
| **Thanos** | Sidecar uploads each 2h TSDB block to object storage (S3, GCS), or Thanos Receive accepts remote write | Querier fans out and deduplicates HA replicas by the `replica` label; compactor downsamples old data |
| **VictoriaMetrics** | Remote write | Single binary or cluster, PromQL-compatible (MetricsQL) |
| **Managed services** | Remote write (Amazon Managed Service for Prometheus, Grafana Cloud, others) | Someone else runs the storage |

These systems store data in cheap object storage for months or years, and their query layer answers PromQL across every cluster at once. With HA pairs, both replicas write and the store deduplicates using the replica external label, filling one replica's gaps from the other.

When local querying is not needed at all, Prometheus can run in **agent mode** (`--agent`, available since version 2.32). It scrapes and remote-writes but disables local querying, rules and long-term local storage, which makes it much lighter on memory. That suits edge clusters that only forward data.

```mermaid title="Two clusters with HA pairs writing to one long-term store"
flowchart LR
  subgraph EU[eu cluster]
    A1[Prometheus replica A] 
    A2[Prometheus replica B]
  end
  subgraph US[us cluster]
    B1[Prometheus replica A]
    B2[Prometheus replica B]
  end
  A1 & A2 & B1 & B2 -->|remote_write| M[("Mimir / Thanos, object storage")]
  A1 & A2 & B1 & B2 --> AM["Alertmanager cluster (3 nodes)"]
  G[Grafana] -->|PromQL| M
```

### Monitoring the monitor

A Prometheus that silently stops working produces no alerts, which looks exactly like a healthy system. Watch it from outside: have each replica scrape the other, and use a **dead man's switch**, an alert that always fires (`expr: vector(1)`) and is routed to an external service that pages *when the alert stops arriving*. Track `prometheus_remote_storage_samples_failed_total`, rule evaluation failures (`prometheus_rule_evaluation_failures_total`) and `prometheus_tsdb_head_series`.

```quiz
Q: Two identical Prometheus replicas both evaluate the same alert rule. Why does the on-call engineer get one page, not two?
- [ ] Only the leader replica evaluates rules; the other is passive
- [x] Both send the alert to the Alertmanager cluster, which deduplicates identical alerts and shares notification state between its peers
- [ ] Federation merges the two replicas into one before alerting
- [ ] Remote write drops duplicate alerts
> Prometheus has no leader election, so both replicas fire. Alertmanager groups alerts with identical labels (with the replica label excluded) and its clustered instances gossip so that only one notification is sent. Federation and remote write move metrics, not alerts.
```

## In real systems

A typical Spring Boot shop on Kubernetes runs the Prometheus Operator (often through the `kube-prometheus-stack` Helm chart), which installs an HA pair of Prometheus, a three-node Alertmanager cluster, node_exporter on every node, kube-state-metrics and Grafana. Each service ships a `ServiceMonitor` in its Helm chart, so scraping is part of the deployment rather than a ticket to the platform team.

Retention on the in-cluster servers is short, a few days, with remote write to Mimir, Thanos or a managed service for months of history. Platform teams maintain recording rules for the RED signals of every service (`job:..._ratio_rate5m` and bucket rates), which back both the shared dashboards and SLO burn-rate alerts. They also watch the head series count per team and set `sample_limit` on every job, because the most common real Prometheus outage is a cardinality explosion from one service's new label.

## Trade-offs and alternatives

| Strength | Cost |
|---|---|
| Pull model gives free health checks (`up`) and central control of scrape rate | Prometheus must reach every target over the network; short-lived jobs need the Pushgateway or push via OTLP |
| PromQL is expressive for rates, ratios and percentiles | Learning curve; easy to write queries that are wrong in subtle ways (sum before rate) |
| Single binary, simple local storage, no dependencies | No clustering, no replication; HA and long retention need extra systems |
| Huge exporter ecosystem | Cardinality has to be policed by people |

Alternatives: **CloudWatch** or other cloud-native metrics if you are all-in on one provider and accept less flexible queries ([[c15-cloudwatch]]); **Datadog**, New Relic and similar SaaS products, which take pushed metrics and charge per custom series; **OpenTelemetry Collector** pipelines that can scrape Prometheus endpoints or receive OTLP and write to any backend ([[c16-otel-collector]]). Prometheus is not a log store or a tracing system; pair it with Loki or Elasticsearch and a tracing backend.

## Common mistakes

- **Graphing a raw counter.** It only rises and resets on restart. Wrap it in `rate()`.
- **`sum` before `rate`.** Restarts of one instance look like drops in the total. Rate each series, then aggregate.
- **`rate()` window too short.** A `[30s]` window at a 15-second scrape interval has one or two samples and returns gaps. Use at least four intervals, or `$__rate_interval` in Grafana.
- **Dropping `le` in a histogram aggregation.** `histogram_quantile` then has no buckets and returns nothing.
- **Putting IDs in labels.** User IDs, raw paths and error messages create unbounded series. Put them in logs or traces.
- **Treating the Pushgateway as a general push endpoint.** Its series never expire and `up` reflects the gateway, not your service.
- **One Prometheus, no meta-monitoring.** When it is down, nothing alerts. Run a pair and a dead man's switch.

## Interview perspective

**"How would you monitor a Spring Boot service with Prometheus?"** Add `micrometer-registry-prometheus`, expose `/actuator/prometheus`, enable histogram buckets for HTTP timings, and get it scraped through a `ServiceMonitor` or annotations. Then build RED queries: `rate` of the request counter, the 5xx ratio, and `histogram_quantile` on buckets. Strong answers mention recording rules for those and an alert on `up == 0` or `absent()`.

**"How do you get p99 latency?"** From histogram buckets: `histogram_quantile(0.99, sum by (le) (rate(x_bucket[5m])))`. Follow-up: why not summaries? Their quantiles are computed per process and cannot be aggregated across instances.

**"What is cardinality and why does it matter?"** The number of label combinations. Memory grows with active series, so unbounded labels crash the server. Good answers include how to find the offender (TSDB status, `topk(count by (__name__))`) and how to guard (`sample_limit`, relabel drops).

**"How do you make Prometheus highly available?"** Two identical replicas, an Alertmanager cluster for deduplication, and remote write or a Thanos sidecar to a long-term store that deduplicates by replica label. Mention why federation does not replace this.

## Practice

1. Write a PromQL expression for the fraction of `orders-api` requests slower than 500 ms over 5 minutes, using bucket `le="0.5"` and the `_count` series.
2. A metric shows `uri="/users/1234"`, `uri="/users/5678"` and so on. Write a `metric_relabel_configs` rule that drops the metric, then describe the proper fix in the application.
3. Turn the error-ratio query into a recording rule with a conventional name, and write the alert expression that uses it.
4. Explain, with numbers, what happens to head-block series when a 40-pod deployment is rolled out ten times in a day.
5. Sketch the setup for two Kubernetes clusters that need global dashboards and one year of retention.

> [!HINT] Hint for exercise 1
> `sum(rate(x_bucket{le="0.5"}[5m])) / sum(rate(x_count[5m]))` is the fraction *at or under* 500 ms. Subtract from 1 for the slow fraction.

## Quick revision {#quick-revision}

- Prometheus scrapes `GET /metrics` on `scrape_interval`, adds `job` and `instance`, writes `up`, stores samples in a local TSDB (head block in memory + WAL, 2h blocks, 15d default retention).
- Instant vector = latest value per series; range vector `[5m]` = samples in a window, fed to functions. Matchers: `=`, `!=`, `=~`, `!~` (anchored regex).
- `rate()` = per-second average increase of a counter, handles resets, extrapolates; window of at least 4 scrape intervals. Never `rate()` a gauge. Rate first, then `sum by`.
- p99: `histogram_quantile(0.99, sum by (le) (rate(x_bucket[5m])))`; keep `le`.
- Service discovery (Kubernetes, EC2, Consul, file) yields targets with `__meta_*` labels; `relabel_configs` chooses targets and labels before scraping; `metric_relabel_configs` filters samples after scraping.
- Recording rules precompute queries into series named `level:metric:operations`; rules in a group run in order; record bucket rates, not quantiles.
- Cardinality = product of label value counts; unbounded labels (IDs, raw paths) explode memory. Detect with `/tsdb-status`, `prometheus_tsdb_head_series`; guard with `sample_limit` and relabel drops.
- HA = two identical replicas + clustered Alertmanager for dedup. Federation for a few aggregates. Remote write to Mimir/Thanos/Cortex/VictoriaMetrics for durability, long retention and global queries. Agent mode only forwards.

## Key takeaways {#key-takeaways}

- Prometheus pulls metrics from targets it discovers, stores them locally, and answers PromQL; `up` tells you whether each target could be scraped.
- Counters only make sense through `rate()` or `increase()`, applied per series before aggregating.
- Relabeling is how you control which targets are scraped and which labels and samples are kept.
- Recording rules turn expensive, repeated queries into cheap precomputed series for dashboards and alerts.
- Memory scales with active series, so every label must have a small, bounded set of values.
- A single server is neither highly available nor long-term storage: pair replicas with Alertmanager deduplication and remote write.
