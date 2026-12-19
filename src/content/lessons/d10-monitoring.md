---
summary: Design a metrics monitoring and alerting platform that collects about ten million active time series from thousands of services, stores them for a year at low cost, answers dashboard queries in under two seconds, and pages the right person within a minute or two of a real problem without burying them in noise. The lesson covers requirements, estimates, API, data model and architecture, then goes deep on high-throughput ingestion, time-series storage and downsampling, and alert evaluation, routing and deduplication, with runnable simulations of each.
difficulty: advanced
minutes: 105
objectives:
  - Gather requirements for a metrics platform and estimate series count, sample rate, storage, memory and query load from stated assumptions
  - Explain the metric data model (names, labels, counters, gauges, histograms) and why label cardinality decides the platform's cost
  - Design an ingestion path with pull or push collection, a sharded and replicated write path, per-tenant limits and backpressure
  - Explain how a time-series database compresses samples, organises blocks and indexes, and why downsampling and recording rules keep long-range queries fast
  - Design alert evaluation with pending periods and burn-rate rules, and route, group, deduplicate and silence notifications
---

## Introduction

Every production system needs to answer, at any moment, "is it healthy, and if not, where is it hurting?" Logs tell you what happened to one request; a **metric** is a number measured repeatedly over time, such as requests per second, error count, queue depth, CPU use or the 99th-percentile latency of checkout. Plotted over time, metrics show trends, spikes and slow leaks that no single log line reveals, and they are cheap enough to keep for every service, all the time. A **monitoring and alerting platform** collects those numbers from every service and machine, stores them, lets engineers query and graph them, and continuously checks rules such as "page the on-call engineer if checkout's error rate stays above 2% for five minutes".

An everyday picture: a hospital ward's patient monitors. Each bed has sensors reporting heart rate, oxygen and blood pressure every few seconds. A central station shows every patient's charts, keeps the history so a doctor can see last night's trend, and sounds an alarm when a reading crosses a threshold for long enough to be real rather than a loose sensor. A good station does not ring for every flicker, and when one patient's alarms go off together, the nurse gets one call, not twelve. The analogy fits sampling, history, thresholds and grouping. It stops on scale and on one detail that drives this whole design: in software, a careless engineer can add a new "sensor" per user, and the station must survive that.

This lesson follows the fixed D10 structure. Its three deep dives are the three nested concepts: high-throughput ingestion, time-series storage and downsampling, and alert evaluation, routing and deduplication. Logs and distributed traces are related systems with different storage needs; they are mentioned where they connect, but the design here is for metrics.

## Before you start

- [[d7-golden-signals]], [[d7-sli]] and [[d7-slo]] explain what is worth measuring (latency, traffic, errors, saturation) and how service-level objectives are defined.
- [[d7-error-budgets]] explains error budgets, which the burn-rate alerts in this lesson are built on.
- [[d4-latency-percentiles]] explains percentiles and why averages hide tail latency.
- [[d4-consistent-hashing]], [[d4-virtual-nodes]] and [[d4-replication]] explain how series are spread and copied across ingesters.
- [[d5-object-storage]] and [[d5-retention]] cover the cheap, durable storage that holds old data, and retention tiers.
- [[d7-backpressure]] and [[d7-load-shedding]] explain what the write path does when it cannot keep up.
- [[d5-inverted-index]] explains the index structure used to find series by label.

## Requirements

### Functional requirements

1. **Collect** counters, gauges and histograms, each identified by a metric name and a set of labels, from services, hosts, containers and short-lived batch jobs.
2. **Query** with a query language that can filter by label, compute rates, aggregate across series (sum by service), and compute percentiles from histograms.
3. **Dashboards** that refresh panels every 15 to 60 seconds, and ad-hoc exploration over any time range up to the retention period.
4. **Alert rules**: an expression, a threshold, a pending duration, labels (severity, team) and a description; evaluated continuously.
5. **Notification routing**: send alerts to the right team's pager, chat channel or ticket queue, grouped and deduplicated, with silences for maintenance and inhibition of follow-on alerts.
6. **Multi-tenancy**: many teams (or customers) share the platform, with quotas on series and ingestion rate.

### Non-functional requirements

| Requirement | Target | Why |
|---|---|---|
| Ingestion | About 1 million samples per second at peak; losses under 0.01% in normal operation | Missing data hides incidents and breaks alert rules |
| Freshness | A sample is queryable within about 30 s of being measured | Alerts and dashboards are only as current as the data |
| Alert latency | A real problem pages within 1 to 2 minutes, after its pending period | The point of alerting is to beat the customers to it |
| Query latency | Dashboard panels p99 under 2 s for ranges up to 7 days; longer ranges may take longer | Engineers query during incidents, under pressure |
| Retention | Full resolution for 15 days; reduced resolution for 13 months (year-over-year comparison) | Recent detail for debugging, long history for capacity planning |
| Availability | The alerting path more available than the systems it watches | A monitoring outage during an incident is the worst time to be blind |
| Isolation | One tenant's cardinality explosion cannot take down others | Mistakes in instrumentation are common |

One requirement deserves emphasis: monitoring must keep working when everything else is failing. That pushes the design towards independence (its own infrastructure, its own failure domains) and towards an external check that the monitoring itself is alive.

## Scale estimates

Assumptions (state them, then let the interviewer adjust):

- 5,000 services, averaging 20 instances each, so 100,000 scrape targets.
- Each instance exposes about 100 series (with labels such as route and status), so **10 million active series**.
- Each series is sampled every 15 s.
- Deployments replace instances, so series churn: about 20% of series are replaced each day.
- 2,000 engineers have dashboards open at busy times, 20 panels each, refreshed every 30 s; 50,000 alert rules evaluated every 30 s.

**Sample rate.** 10 million series / 15 s ≈ **667,000 samples per second** on average. Deploys, autoscaling and incidents add series and scrapes, so plan for **1 million per second** at peak.

**Bytes per sample.** An uncompressed sample is 16 bytes: an 8-byte timestamp and an 8-byte floating-point value. Time-series compression (deep dive 2) brings that to roughly 1 to 2 bytes for typical data. (The notes for this topic said 16 bytes *compressed*; that is the uncompressed size.)

**Storage.** At 1.5 bytes per sample: 667,000 × 1.5 B ≈ 1 MB/s ≈ **86 GB per day**. Fifteen days at full resolution ≈ 1.3 TB. A full year at full resolution ≈ 31 TB. Object storage at a few cents per gigabyte per month makes that affordable, so the earlier claim that a year of metrics at this scale reaches petabytes was an overestimate by more than an order of magnitude. Index and label data add a sizeable fraction on top, especially with high churn.

**Ingester memory.** The newest two hours of each series sit in memory before being written as a block. A working figure for Prometheus-style storage is a few kilobytes per active series, including its label index; take 5 KB as an assumption. 10 million × 5 KB = 50 GB, and with three replicas 150 GB across the ingester fleet, for example 15 ingesters with about 10 GB of series data each. This number grows linearly with series count, which is why cardinality, not sample rate, is what takes ingesters down.

**Write bandwidth.** Agents send samples in batches with labels, compressed with Snappy in the Prometheus remote-write protocol. Assuming about 10 bytes per sample on the wire after compression (labels dominate and vary a great deal), 1 million samples per second is about 10 MB/s into the distributors, three times that between distributors and ingesters with replication.

**Query load.** 2,000 × 20 panels / 30 s ≈ **1,300 panel queries per second**. A single panel showing `sum by (route)` of a request rate over 24 hours at a 15 s resolution across 1,000 series reads 1,000 × 5,760 = 5.8 million samples. Multiplied across 1,300 queries a second, raw reads are untenable, which is why the design caches results, aligns query steps, and precomputes common aggregations with recording rules.

**Alert evaluation.** 50,000 rules / 30 s ≈ 1,700 rule evaluations per second, each a query. Most should hit precomputed series.

```quiz
Q: A platform has 4 million active series scraped every 30 s, with samples compressing to 1.5 bytes. Roughly how much storage does one year at full resolution need, before replication?
- [ ] About 200 GB
- [x] About 6 TB
- [ ] About 60 TB
- [ ] About 2 PB
> Samples per second = 4,000,000 / 30 ≈ 133,000. Bytes per second = 133,000 × 1.5 ≈ 200 KB. Per day: 200 KB × 86,400 ≈ 17 GB. Per year: 17 GB × 365 ≈ 6.3 TB. 60 TB uses 15 bytes per sample (near the uncompressed size) and a petabyte figure is off by several orders of magnitude. Index data and series churn add to this, but the sample data is the part that grows with time.
```

## API

The platform has three faces: a write path for agents, a query API for dashboards and the rule evaluator, and a management API for rules and routing.

```http title="Platform API"
POST /api/v1/push                       remote-write batch (protobuf + Snappy)
X-Scope-OrgID: team-checkout            tenant, set by the authenticating gateway
-> 200 | 400 (bad sample, not retried) | 429 (rate or series limit, retry later)

GET  /api/v1/query?query=sum by (route) (rate(http_requests_total{service="checkout"}[5m]))&time=…
GET  /api/v1/query_range?query=…&start=…&end=…&step=60s
GET  /api/v1/series?match[]=http_requests_total{service="checkout"}
GET  /api/v1/labels/route/values

PUT  /api/v1/rules/{namespace}          rule groups (recording and alerting) as YAML
GET  /api/v1/alerts                     currently pending and firing alerts
POST /api/v2/silences                   { matchers, startsAt, endsAt, createdBy, comment }
PUT  /api/v1/routing                    routing tree: matchers -> receivers
```

The response codes on the write path matter. A **400** means the batch contained something that will never be accepted (a sample too old, a malformed label); the agent drops it and logs it, because retrying would loop forever. A **429** means "you are over your limit": the agent should back off and retry, buffering locally. This split is how the platform pushes back on producers without losing data it could have kept ([[d6-error-modelling]]).

`query_range` takes a **step**: the resolution of the returned graph. Aligning `start` and `end` to multiples of the step lets results be cached and reused across refreshes, since a dashboard that refreshes every 30 s asks for almost the same windows each time.

## Data model

A **time series** is identified by its metric name plus its full set of labels, and holds a sequence of `(timestamp, value)` samples:

```text title="Metric exposition format, as scraped from /metrics"
# HELP http_requests_total Total HTTP requests handled.
# TYPE http_requests_total counter
http_requests_total{route="/cart",method="GET",status="200"} 81723
http_requests_total{route="/cart",method="GET",status="500"} 14
# TYPE http_request_duration_seconds histogram
http_request_duration_seconds_bucket{route="/cart",le="0.1"} 70114
http_request_duration_seconds_bucket{route="/cart",le="0.25"} 80990
http_request_duration_seconds_bucket{route="/cart",le="+Inf"} 81737
http_request_duration_seconds_sum{route="/cart"} 5302.4
http_request_duration_seconds_count{route="/cart"} 81737
# TYPE process_resident_memory_bytes gauge
process_resident_memory_bytes 2.1e+08
```

Each line is one series. The scraper adds target labels (`service="checkout"`, `instance="10.2.3.4:8080"`), so two instances of the same service produce different series.

The metric types differ in what the value means:

- A **counter** only goes up (requests served, bytes sent) and resets to zero when the process restarts. You never graph a counter directly; you graph its **rate**, the increase per second over a window, and the rate function detects resets (a drop in value) and compensates.
- A **gauge** is a current reading that goes up and down: memory in use, queue depth, temperature.
- A **histogram** counts observations into cumulative buckets (`le` means "less than or equal") plus a sum and a count. Buckets from many instances can be added together and a percentile estimated from the sum; this is how you get "p99 latency of checkout across all 40 instances".
- A **summary** computes percentiles inside the process. They cannot be combined across instances (there is no correct way to merge two p99s), so for anything aggregated across a fleet, histograms are the right choice.

**Cardinality** is the number of distinct series, which is the product of the number of distinct values of each label. `http_requests_total` with 40 instances × 25 routes × 4 methods × 6 status codes = 24,000 series. Add a `user_id` label with a million users and it becomes up to 24 billion. The platform's memory, index size and query cost all grow with cardinality, not with the number of samples, so the rule is: **labels describe bounded dimensions** (route, status class, region), and unbounded identifiers (user ids, request ids, email addresses, full URLs) belong in logs or traces, never in metric labels. Labels must also never hold personal data or secrets.

Other stored entities are small: **rule groups** (name, interval, a list of recording and alerting rules), **silences** (matchers, start, end, author, comment), the **routing tree** (matchers mapped to receivers with grouping and timing settings), and **tenant limits** (maximum active series, samples per second, query concurrency).

## High-level design

```mermaid title="Metrics monitoring and alerting platform"
flowchart LR
  T[Services and hosts] -->|"scrape /metrics"| AG[Collection agents]
  J[Batch jobs] -->|"push"| AG
  AG -->|"remote write"| D[Distributors]
  D --> I[("Ingesters: memory + WAL, 3 replicas")]
  I -->|"2 h blocks"| OS[("Object storage")]
  C[Compactor] <--> OS
  QF[Query frontend] --> Q[Queriers]
  Q --> I
  Q --> SG[Store gateways]
  SG --> OS
  G[Dashboards] --> QF
  R[Rule evaluators] --> Q
  R --> AM[Alert router]
  AM --> P[Pager, chat, tickets]
```

What to notice: writes and reads are separate paths that meet only at the ingesters (recent data) and object storage (older data). Each component scales on its own: distributors with incoming samples, ingesters with active series, queriers with query load, store gateways with the amount of history queried. The alert path (rule evaluators and alert router) depends on the query path, which is why it gets priority and its own capacity. This shape is how horizontally scaled Prometheus-compatible systems such as Cortex, Grafana Mimir and Thanos are built, with differences in detail.

### Walking one sample through the system

1. The checkout service increments `http_requests_total{route="/cart",status="500"}` in memory. Nothing is sent per request; the counter just changes.
2. Every 15 s, a collection agent in the same cluster scrapes `/metrics` from each checkout instance, adds target labels, and appends the samples to its local write-ahead log.
3. The agent batches samples from many series and remote-writes them to a distributor, with the tenant's identity attached by the authenticating gateway.
4. The distributor validates the batch (label names, sample age, size), checks the tenant's rate and series limits, hashes each series' labels to find its three ingesters on the hash ring, and sends the series to all three. It acknowledges the agent once two of the three have accepted (deep dive 1).
5. Each ingester appends the sample to its write-ahead log on disk and to the series' in-memory chunk. The sample is now queryable.
6. Every two hours, ingesters cut their in-memory data into an immutable **block** and upload it to object storage. A compactor later merges the three replicas' blocks into one, combines small blocks into larger ones, and (for long retention) produces downsampled versions (deep dive 2).
7. A dashboard asks the query frontend for the last 6 hours of the 500 rate. The frontend splits the range by day, checks its results cache, and sends the remaining work to queriers, which read recent samples from ingesters and older ones from store gateways, merge them, and compute the rate.
8. A rule evaluator runs `checkout error ratio > 2%` every 30 s through the same query path. After the condition has held for its pending period, it sends a firing alert to the alert router, which groups, deduplicates and routes it to the checkout team's pager (deep dive 3).

### Why each component exists

| Component | Why it exists |
|---|---|
| Collection agents | Scrape targets close to them (same cluster), buffer during outages, and forward in batches |
| Distributors | Stateless gatekeepers: validation, tenant limits, sharding and replication fan-out |
| Ingesters | Hold recent data in memory for fast writes and fresh queries; WAL for crash recovery |
| Object storage | Cheap, durable home for immutable blocks; makes long retention affordable |
| Compactor | Deduplicates replicas, merges blocks, applies retention, downsamples |
| Store gateways | Serve queries over historical blocks, caching indexes and chunks |
| Query frontend | Splits, queues, caches and limits queries so one heavy query cannot starve others |
| Rule evaluators | Evaluate recording and alerting rules on schedule |
| Alert router | Groups, deduplicates, silences, inhibits and routes notifications |

### How the design evolves

Stage one is a single Prometheus server scraping all targets, with Alertmanager for routing: it is simple, fast and enough for a surprising number of companies, but bounded by one machine's memory and disk, with retention of weeks (Prometheus's default retention is 15 days) and no high availability beyond running two identical copies. Stage two runs one Prometheus per cluster or team, with federation or a global query layer on top: it scales collection, but cross-cluster queries are awkward and long retention is still expensive. Stage three is the design above: agents remote-write to a horizontally scaled backend with object storage. Stage four adds per-tenant quotas, recording rules managed as a product, downsampling tiers, and independent alerting paths in several regions.

## High-throughput metric ingestion {#d10-monitoring-ingestion}

**Metric ingestion** is the write path of the platform: everything between a service measuring a number and that number being stored, replicated and queryable. At a million samples a second from a hundred thousand targets, the hard parts are not raw bandwidth but four others: collecting from targets that come and go, spreading series evenly across machines while keeping each series on a known machine, surviving the loss of any machine without dropping data, and protecting the platform from a producer that suddenly sends a thousand times more series than yesterday.

### Pull or push

In the **pull** model, the platform's agents discover targets (from Kubernetes, a service registry, or cloud APIs) and scrape an HTTP endpoint on each at a fixed interval. Prometheus works this way. Pull has real advantages: the monitoring side controls the rate, so a misbehaving service cannot flood it; a failed scrape is itself a signal (the synthetic `up` series becomes 0, so "target down" is detectable); and an engineer can open `/metrics` in a browser to see exactly what a service exposes.

In the **push** model, services send their metrics to a collector. StatsD (over UDP) and the OpenTelemetry Protocol (OTLP) work this way. Push suits short-lived work: a batch job that runs for 20 s may finish between two scrapes and never be seen. It also suits clients that cannot be reached, such as mobile apps and devices behind firewalls. Prometheus covers batch jobs with a Pushgateway, a small service that holds the last pushed values for scraping, which is meant for service-level batch jobs, not as a general push channel.

In practice large platforms accept both at the edge and normalise behind it: agents scrape what can be scraped and receive what must be pushed, then forward everything in the same batched format. Between the agents and the central platform, the transfer is always push (remote write), because the platform cannot scrape a hundred thousand targets across the network itself.

| | Pull (scrape) | Push |
|---|---|---|
| Rate control | Platform decides | Producer decides; needs limits |
| Detecting dead targets | Built in (`up` = 0) | Needs heartbeats or absence alerts |
| Short-lived jobs | Missed between scrapes | Natural fit |
| Firewalls, mobile clients | Hard | Natural fit |
| Choose this when | Long-running services in an environment you can discover | Batch jobs, serverless, clients you cannot reach |

### Agents and batching

An agent runs in every cluster (or every node). It scrapes local targets, which keeps scrape traffic inside the cluster, and keeps a **write-ahead log (WAL)**: every scraped sample is appended to a local file before being sent. If the central platform is slow or unreachable, the agent keeps scraping and the WAL grows; when the platform recovers, the agent sends the backlog. The WAL's size bounds how long an outage the agent can bridge, typically hours.

Agents send samples in **batches** of a few thousand, grouped by series so each series' labels are sent once per batch, and compressed. Batching turns a million samples a second into a few hundred requests a second, which is what makes the rest of the path affordable ([[d4-batching-compression]]). Agents also relabel and filter before sending, which is the cheapest place to drop a label nobody needs.

### Sharding series with a hash ring

The distributor must send each series to the same ingesters every time, so that one ingester holds a series' recent samples contiguously and can compress them. It computes a hash of the series' labels (sorted, so label order does not matter) and looks it up on a **hash ring**: each ingester owns many points ("tokens") on a circle of hash values, and a series belongs to the first token clockwise from its hash. Taking the next two distinct ingesters clockwise gives the replicas. Many tokens per ingester spread load evenly and mean that when an ingester joins or leaves, only a small share of series move ([[d4-consistent-hashing]], [[d4-virtual-nodes]]).

Writes use a **quorum**: with a replication factor of 3, the distributor acknowledges once 2 ingesters have accepted. One slow or dead ingester then delays nothing, and any two surviving replicas contain every acknowledged sample ([[d4-quorums]]).

The simulation builds a ring of four ingesters with 32 tokens each, writes 2,000 series for a tenant, writes one more series with an ingester down, and then simulates a deploy that adds `user_id` as a label, against a limit of 3,000 active series per tenant.

```js title="ingest-ring.js"
// A distributor shards series over ingesters with a hash ring (virtual tokens),
// replicates each series to 3 ingesters, needs 2 acks per write, and enforces a
// per-tenant limit on active series.
const fnv1a = (s) => {
  let h = 0x811c9dc5;
  for (let i = 0; i < s.length; i++) h = Math.imul(h ^ s.charCodeAt(i), 0x01000193) >>> 0;
  h ^= h >>> 16; h = Math.imul(h, 0x85ebca6b) >>> 0;   // final mixing spreads similar keys
  h ^= h >>> 13; h = Math.imul(h, 0xc2b2ae35) >>> 0;
  return (h ^ (h >>> 16)) >>> 0;
};
const seriesKey = (name, labels) =>
  name + '{' + Object.keys(labels).sort().map((k) => `${k}="${labels[k]}"`).join(',') + '}';

const ingesters = ['ing-a', 'ing-b', 'ing-c', 'ing-d'];
const ring = [];
for (const ing of ingesters)
  for (let v = 0; v < 32; v++) ring.push({ token: fnv1a(`${ing}#${v}`), ing });
ring.sort((a, b) => a.token - b.token);

function replicasFor(key, rf = 3) {
  const h = fnv1a(key);
  let i = ring.findIndex((e) => e.token >= h);
  if (i < 0) i = 0;
  const out = [];
  while (out.length < rf) {                    // walk clockwise, skip repeats
    const ing = ring[i % ring.length].ing;
    if (!out.includes(ing)) out.push(ing);
    i++;
  }
  return out;
}

const down = new Set();
const stored = Object.fromEntries(ingesters.map((i) => [i, 0]));
const tenantSeries = new Map();                // tenant -> Set of series keys
const LIMIT = 3_000;

function write(tenant, name, labels) {
  const key = seriesKey(name, labels);
  const active = tenantSeries.get(tenant) ?? new Set();
  if (!active.has(key) && active.size >= LIMIT) return 'rejected: series limit';
  active.add(key); tenantSeries.set(tenant, active);
  const acks = replicasFor(key).filter((ing) => !down.has(ing));
  for (const ing of acks) stored[ing]++;
  return acks.length >= 2 ? 'ok' : 'failed: no quorum';
}

let ok = 0;
for (let pod = 0; pod < 250; pod++)
  for (const route of ['/home', '/cart', '/pay', '/search'])
    for (const status of ['200', '500'])
      if (write('shop', 'http_requests_total', { pod: `p${pod}`, route, status }) === 'ok') ok++;
console.log(`shop: ${ok} series written, replicas per ingester`, stored);

down.add('ing-c');
const r = write('shop', 'http_requests_total', { pod: 'p999', route: '/home', status: '200' });
console.log(`with ing-c down, new series -> ${r}, replicas ${replicasFor(
  seriesKey('http_requests_total', { pod: 'p999', route: '/home', status: '200' })).join(',')}`);

let rejected = 0;
for (let user = 0; user < 3_000; user++)        // a deploy adds user_id as a label
  if (write('shop', 'http_requests_total', { pod: 'p1', route: '/home', status: '200',
    user_id: `u${user}` }).startsWith('rejected')) rejected++;
console.log(`user_id label: ${3_000 - rejected} new series accepted, ${rejected} rejected; ` +
  `tenant now has ${tenantSeries.get('shop').size} active series`);
```

```output
shop: 2000 series written, replicas per ingester { 'ing-a': 1471, 'ing-b': 1567, 'ing-c': 1556, 'ing-d': 1406 }
with ing-c down, new series -> ok, replicas ing-a,ing-b,ing-c
user_id label: 999 new series accepted, 2001 rejected; tenant now has 3000 active series
```

Three observations. First, with four ingesters and three replicas each ingester holds about three quarters of the series (2,000 × 3 / 4 = 1,500 expected); the spread from 1,406 to 1,567 comes from the random placement of 32 tokens per ingester, and more tokens would even it out further. The final mixing step in the hash matters: without it, the near-identical series names hash to clustered values, and an earlier version of this program gave a lopsided spread, with one ingester holding replicas of 1,996 of the 2,000 series and another only 912. Second, the series written while `ing-c` was down still had two live replicas, so the write met its quorum and succeeded. Third, the `user_id` deploy hit the tenant's series limit after 999 new series; the remaining 2,001 were refused. The tenant loses those series (and should get an alert saying so), but the ingesters, and every other tenant on them, are protected.

### Limits and backpressure

The limit in the simulation is one of several the distributor applies per tenant: **samples per second** (with a burst allowance, like a token bucket), **active series** (globally, and per metric name, so one bad metric cannot consume a tenant's whole allowance), **labels per series** and **label value length**. Requests over a rate limit get HTTP 429; agents back off, buffer in their WAL and retry, so a brief burst costs only freshness ([[d7-backpressure]]). Requests that break a hard rule get 400 and are dropped. Every rejection increments a per-tenant counter, which is itself a metric with alerts, so teams learn that their data is being dropped.

Ingesters protect themselves too: a global cap on in-memory series per ingester, beyond which new series are refused, prevents the out-of-memory crash that would otherwise cascade (the ingester dies, its series move to its neighbours, who then also run out of memory).

### Ordering, duplicates and high-availability pairs

Prometheus-style storage expects each series' samples in increasing time order and, by default, rejects a sample older than the newest one already stored for that series (Prometheus added an optional out-of-order window in version 2.39, and Mimir supports a configurable window too). Two causes produce out-of-order samples in practice: clock skew between agents, and **high-availability (HA) agent pairs**. Teams often run two identical agents scraping the same targets so collection survives one agent failing; both push the same series with slightly different timestamps. Distributors handle this with **HA deduplication**: they accept samples from one replica of each pair (the elected one) and drop the other's, switching only if the elected replica stops sending for a timeout. Without it, every series would be stored twice.

### Ingester crashes and the write-ahead log

An ingester appends each accepted sample to a local WAL before acknowledging. On restart, it replays the WAL to rebuild its in-memory series, so a process crash loses nothing that was acknowledged. A lost *machine* (disk included) loses that ingester's unflushed data, but the other two replicas still have it. Replaying a large WAL takes minutes, during which that ingester cannot serve, which is another reason to keep per-ingester series counts moderate.

```quiz
Q: A team adds a label `request_path` holding the full URL path including product ids, on a metric scraped from 200 instances. Traffic covers about 50,000 distinct paths per hour. What is the most likely effect, and the right fix?
- [ ] Storage grows slightly because each sample is a little larger; compress harder
- [x] Active series jump towards 10 million for that one metric, exhausting ingester memory or the tenant's series limit; replace the label with a bounded route template such as `/product/:id`
- [ ] Queries get slower but ingestion is unaffected; add a results cache
- [ ] Nothing, because labels are only indexed when queried
> Every distinct label combination is a new series with its own memory, index entries and chunk. 200 instances × 50,000 paths = up to 10 million new series per hour from one metric, more than the whole platform's normal load. Samples are tiny; series are what cost. The fix is to label with the route template (a small, fixed set) and keep exact paths in logs or traces. Labels are indexed on write, not on query, which is why the damage is immediate.
```

## Time-series storage and downsampling {#d10-monitoring-tsdb}

A **time-series database (TSDB)** stores sequences of timestamped numbers and is built around how metrics are used: writes arrive in time order for millions of series at once, almost never change once written, and are read as ranges ("the last six hours of these 40 series"), usually aggregated. **Downsampling** is producing lower-resolution copies of old data (one summarised point per 5 minutes or per hour instead of one per 15 seconds) so that queries over months touch far fewer points. Together with compression and a label index, these let a platform keep a year of history and still draw a 30-day graph in a second.

### Why a general database is the wrong tool

Storing each sample as a row `(series_id, timestamp, value)` in a relational table works on day one. At 667,000 inserts a second it does not: every insert updates a B-tree index, rows are tens of bytes plus per-row overhead instead of one or two bytes, and reading 6 hours of one series means touching 1,440 rows scattered among millions of others. A TSDB instead groups each series' samples into **chunks**: append-only arrays of consecutive samples of one series, compressed together, stored contiguously. Reading a range of a series means decoding a few chunks.

### Compression: delta-of-delta and XOR

Metric data is extremely regular, and the encoding described in Facebook's 2015 Gorilla paper exploits that. **Timestamps** arrive at a nearly fixed interval: 15, 15, 15, 16, 15 seconds apart. Store the first timestamp in full, then the difference between consecutive *deltas* (the delta-of-delta): for a perfectly regular series that is 0 every time, which takes a single bit. Small irregularities take a short prefix plus a few bits. **Values** often repeat or change slightly. XOR each value's 64-bit floating-point representation with the previous one: identical values give 0 (one bit); similar values share their sign, exponent and leading mantissa bits, so the XOR has long runs of zeros at both ends and only the "meaningful" middle bits are stored.

The simulation encodes 30 minutes of two series at a 15 s interval, with one late scrape, counting bits as the paper's scheme would:

```js title="gorilla-compression.js"
// Gorilla-style compression of one time series: delta-of-delta timestamps and XOR-ed
// float values, counting the bits each sample needs (bucket sizes follow the 2015 paper).
const f64 = new DataView(new ArrayBuffer(8));
const bitsOf = (x) => { f64.setFloat64(0, x); return f64.getBigUint64(0); };
const clz = (v) => (v === 0n ? 64 : 64 - v.toString(2).length);
const ctz = (v) => { let n = 0; while (((v >> BigInt(n)) & 1n) === 0n) n++; return n; };

function compress(samples) {
  let bits = 64 + 64;                       // first timestamp and first value stored raw
  let prevT = samples[0][0], prevDelta = 0, prevV = bitsOf(samples[0][1]);
  let lead = -1, trail = -1;                // previous meaningful-bit window
  for (const [t, v] of samples.slice(1)) {
    const delta = t - prevT, dod = delta - prevDelta;
    if (dod === 0) bits += 1;
    else if (dod >= -63 && dod <= 64) bits += 2 + 7;
    else if (dod >= -255 && dod <= 256) bits += 3 + 9;
    else if (dod >= -2047 && dod <= 2048) bits += 4 + 12;
    else bits += 4 + 32;
    prevT = t; prevDelta = delta;

    const cur = bitsOf(v), x = cur ^ prevV;
    if (x === 0n) bits += 1;                // same value as before: one bit
    else {
      const l = Math.min(clz(x), 31), r = ctz(x);
      if (lead >= 0 && l >= lead && r >= trail) bits += 2 + (64 - lead - trail);
      else { bits += 2 + 5 + 6 + (64 - l - r); lead = l; trail = r; }
    }
    prevV = cur;
  }
  return bits;
}

const start = 1_786_000_000;
const gauge = [], counter = [];
let requests = 10_000;
for (let i = 0; i < 120; i++) {                 // 30 minutes at a 15 s interval
  const t = start + i * 15 + (i % 40 === 17 ? 1 : 0);   // an occasional late scrape
  gauge.push([t, i < 60 ? 4 : 5]);              // e.g. number of busy threads
  requests += 37 + (i % 7);                     // a counter that grows irregularly
  counter.push([t, requests]);
}
for (const [name, s] of [['gauge', gauge], ['counter', counter]]) {
  const bits = compress(s);
  console.log(`${name.padEnd(7)} ${s.length} samples: ${Math.ceil(bits / 8)} bytes, ` +
    `${(bits / 8 / s.length).toFixed(2)} bytes/sample (raw 16)`);
}
```

```output
gauge   120 samples: 58 bytes, 0.48 bytes/sample (raw 16)
counter 120 samples: 253 bytes, 2.11 bytes/sample (raw 16)
```

The gauge sits at 4, then 5: almost every sample costs 2 bits (one for "same delta", one for "same value"), and the 16 bytes spent storing the first sample in full dominate. The counter changes every time, so each value costs a dozen or more meaningful bits, still about 2 bytes against 16 raw. The paper reported an average of about 1.37 bytes per sample on Facebook's production data; Prometheus uses a variant of the same scheme with millisecond timestamps and slightly different bucket sizes. Data that is noisy in its low bits (high-precision floats that change every sample) compresses worse, which is a reason to avoid exporting meaningless precision.

### Blocks, the head and the index

A Prometheus-style TSDB divides time into **blocks**. The newest data lives in the **head block** in memory, backed by the WAL; chunks there are filled up to about 120 samples (30 minutes at 15 s) and then frozen. Every two hours, the head's oldest two hours are written out as an immutable block: a directory containing the compressed chunks, an index, and metadata such as the time range. Background **compaction** merges adjacent blocks into larger ones (covering days), which reduces the number of files a long query must open and applies deletions.

The **index** is an inverted index from each `label=value` pair to the sorted list of series ids that have it, called **postings**. To answer `{service="checkout", status="500"}`, the TSDB intersects the postings for `service="checkout"` and `status="500"`, both sorted, in a single merge pass, and gets the matching series ids, then reads their chunks for the requested time range ([[d5-inverted-index]]). High cardinality inflates exactly these structures: every new series adds entries to the postings of each of its label pairs and a symbol-table entry for each new value.

In the scaled-out design, ingesters run this TSDB per tenant and upload each two-hour block to object storage. Since three ingesters hold each series, three overlapping blocks arrive; the compactor merges them and drops duplicate samples, so object storage holds one copy (object storage is itself replicated internally, [[d5-storage-durability]]). Store gateways serve queries over these blocks, keeping the indexes (or parts of them) and hot chunks in memory and caches, so a query downloads only the byte ranges it needs from object storage.

### Retention and downsampling

Raw data at 15 s resolution is valuable for a few weeks: debugging an incident needs it. For older data, nobody needs every 15 s point on a 6-month graph; a 1,000-pixel-wide chart cannot even show them. **Downsampling** replaces each fixed window (5 minutes, then 1 hour) with a few aggregates. The aggregates must be chosen so that queries over downsampled data give correct answers: keep **count, sum, min and max** (and for counters, the counter value at window ends, so rates still work). From count and sum you get exact averages over any combination of windows; from min and max you keep spikes visible.

```js title="downsample.js"
// Downsampling raw latency samples into 5-minute rollups. Each rollup keeps count, sum,
// min and max, so averages over longer ranges stay exact. Averaging the averages does not.
const raw = [];                       // [minute, latency ms]; traffic is uneven
for (let m = 0; m < 10; m++) {
  const perMinute = m < 5 ? 2 : 20;   // quiet first window, busy second window
  for (let i = 0; i < perMinute; i++) raw.push([m, m < 5 ? 400 + i * 10 : 100 + (i % 5) * 5]);
}

const rollups = new Map();
for (const [m, v] of raw) {
  const w = Math.floor(m / 5) * 5;
  const r = rollups.get(w) ?? { count: 0, sum: 0, min: Infinity, max: -Infinity };
  r.count++; r.sum += v; r.min = Math.min(r.min, v); r.max = Math.max(r.max, v);
  rollups.set(w, r);
}
for (const [w, r] of rollups) {
  console.log(`window ${String(w).padStart(2)}-${w + 4} min: count ${r.count}, ` +
    `avg ${(r.sum / r.count).toFixed(1)}, min ${r.min}, max ${r.max}`);
}
const all = [...rollups.values()];
const exact = raw.reduce((s, [, v]) => s + v, 0) / raw.length;
const fromRollups = all.reduce((s, r) => s + r.sum, 0) / all.reduce((s, r) => s + r.count, 0);
const avgOfAvgs = all.reduce((s, r) => s + r.sum / r.count, 0) / all.length;
console.log(`exact average over 10 min:      ${exact.toFixed(1)}`);
console.log(`sum/count from rollups:         ${fromRollups.toFixed(1)}`);
console.log(`average of the window averages: ${avgOfAvgs.toFixed(1)}  (wrong)`);
console.log(`samples stored: raw ${raw.length}, rollup fields ${all.length * 4}`);
```

```output
window  0-4 min: count 10, avg 405.0, min 400, max 410
window  5-9 min: count 100, avg 110.0, min 100, max 120
exact average over 10 min:      136.8
sum/count from rollups:         136.8
average of the window averages: 257.5  (wrong)
samples stored: raw 110, rollup fields 8
```

The quiet window had 10 slow requests and the busy window 100 fast ones. The true 10-minute average is 136.8 ms, and sum divided by count over the rollups reproduces it exactly. Averaging the two window averages gives 257.5 ms, because it weighs 10 requests the same as 100. A downsampler that kept only averages would make every long-range average wrong in this way. The same reasoning is why percentiles cannot be downsampled by averaging them: keep histogram buckets (which add up) instead.

A typical tier plan: raw for 15 to 30 days, 5-minute rollups for 90 days to a year, 1-hour rollups for a year or more. Thanos's compactor produces 5-minute and 1-hour downsampled blocks; Grafana Mimir does not downsample, and relies on compression, caching and query splitting instead. A point worth making in an interview, and a correction to the common belief: **downsampling is mainly for query speed over long ranges, not for storage savings**. Each rollup point stores several aggregates, so a 5-minute rollup of 15 s data saves about 4× in samples rather than 20×, and since the raw data is usually kept for its own retention as well, total storage can even rise. What drops sharply is the number of points a 6-month query must decode.

### Making queries fast

- **Recording rules** precompute expensive expressions on a schedule and store the result as a new series. A dashboard panel for `sum by (service) (rate(http_requests_total[5m]))` over 100,000 series becomes a read of 5,000 precomputed series. Alert rules should also read recording-rule output where possible.
- **Query splitting and caching** in the query frontend: a 7-day query is split into seven 1-day queries run in parallel; completed days (which never change) are cached, so the next refresh recomputes only the newest piece. Step alignment makes cache keys repeat.
- **Choosing resolution automatically**: queries over long ranges read the downsampled tier whose resolution matches the requested step.
- **Query limits**: maximum series touched, samples fetched and query duration per tenant, with a queue in the frontend so a heavy query waits its turn instead of starving others.

### Storage choices compared

| Option | Write cost | Query over 30 days | Cost and complexity | Failure behaviour | Choose this when |
|---|---|---|---|---|---|
| Single Prometheus | Low | Fine for one server's data | Lowest | One server; HA by running two | A few million series, weeks of retention |
| Horizontally scaled TSDB on object storage (Mimir, Cortex, Thanos) | Low per sample | Fast with caching and splitting | Many components to run | Replicated ingesters; object store durability | Tens of millions of series, months to years, many tenants |
| General columnar store (ClickHouse and similar) | Low with batching | Very flexible SQL | Moderate; schema design matters | Replicated tables | Mixed analytics with high-cardinality dimensions |
| Relational table per sample | High | Slow | Familiar | Standard database replication | Prototypes and tiny volumes only |
| Managed service (Datadog, cloud monitoring) | None to operate | Good | Paid per series or host; cost grows with cardinality | Vendor's responsibility | Small platform teams, or as a starting point |

```quiz
Q: A team wants a dashboard showing average checkout latency per week for the past year, using 1-hour downsampled data. Which aggregates must the downsampler keep for this to be correct?
- [ ] The average of each hour; averaging the hourly averages gives the weekly average
- [x] The sum and count of each hour; the weekly average is the total sum divided by the total count
- [ ] The maximum of each hour, since latency dashboards should show the worst case
- [ ] The p50 of each hour, since the median is more robust than the mean
> Averages of averages are only correct when every window has the same number of requests, and traffic varies by hour. Sum and count add across windows, so the exact average over any range is sum of sums divided by sum of counts. Maximums are useful but answer a different question, and medians cannot be combined at all: the median of hourly medians is not the weekly median.
```

## Alert evaluation, routing and deduplication {#d10-monitoring-alert-evaluation}

**Alert evaluation** is the part of the platform that repeatedly runs rule expressions against fresh data and decides when a problem is real. **Routing and deduplication** is what happens next: turning a stream of firing alerts, often hundreds at once from many replicas and machines, into a small number of useful notifications delivered to the right team, while respecting silences for planned work. Good alerting is judged by two numbers that pull against each other: how quickly real problems page someone, and how rarely anyone is paged for nothing. Alert fatigue (people ignoring pages because most are noise) is a reliability problem in its own right.

### Rules, evaluation and the pending period

An **alerting rule** is a query plus a condition, evaluated every interval (commonly 15 s to 1 minute; Prometheus's default evaluation interval is 1 minute, and many teams set 15 or 30 s):

```yaml title="An alerting rule in Prometheus format"
groups:
  - name: checkout
    interval: 30s
    rules:
      - record: service:http_errors:ratio_rate5m
        expr: |
          sum by (service) (rate(http_requests_total{status=~"5.."}[5m]))
          / sum by (service) (rate(http_requests_total[5m]))
      - alert: HighErrorRate
        expr: service:http_errors:ratio_rate5m{service="checkout"} > 0.05
        for: 2m
        labels: { severity: page, team: checkout }
        annotations:
          summary: "Checkout error ratio {{ $value | humanizePercentage }}"
```

The first rule is a recording rule; the alert reads its output. Each evaluation, every series the expression returns is an active alert instance, identified by its labels. The `for: 2m` clause is the **pending period**: an instance that starts matching becomes **pending**, and only after it has matched continuously for 2 minutes does it become **firing** and get sent to the router. If it stops matching while pending, it goes back to inactive silently. When a firing alert stops matching, it is **resolved**, and a resolved notice is sent so the incident can be closed. (Prometheus 2.42 added `keep_firing_for`, which keeps an alert firing for a while after the condition clears, to avoid flapping notifications.)

```js title="alert-evaluation.js"
// Part 1: a rule "error ratio > 5% for 2m", evaluated every 30 s, moves through
// inactive -> pending -> firing -> resolved. Part 2: two replicas of the evaluator send the
// same alerts; the router deduplicates by label fingerprint and groups by service.
const errorRatio = [0.01, 0.07, 0.08, 0.03, 0.09, 0.09, 0.10, 0.11, 0.06, 0.02, 0.01];
const FOR = 120, EVERY = 30;
let state = 'inactive', activeSince = null;
const events = [];
errorRatio.forEach((v, i) => {
  const t = i * EVERY, breaching = v > 0.05;
  const before = state;
  if (breaching) {
    if (state === 'inactive' || state === 'resolved') { state = 'pending'; activeSince = t; }
    if (state === 'pending' && t - activeSince >= FOR) state = 'firing';
  } else if (state === 'pending' || state === 'resolved') state = 'inactive';
  else if (state === 'firing') state = 'resolved';      // send one "resolved" notice
  const note = before !== state ? `  <- ${before} to ${state}` : '';
  console.log(`t=${String(t).padStart(3)}s ratio ${v.toFixed(2)} ${state}${note}`);
  if (before !== state && (state === 'firing' || state === 'resolved')) events.push([t, state]);
});
console.log('notifications:', events.map(([t, s]) => `${s}@${t}s`).join(', '));

const fingerprint = (labels) => Object.keys(labels).sort().map((k) => `${k}=${labels[k]}`).join(',');
const incoming = [];
for (const replica of ['eval-1', 'eval-2'])
  for (const pod of ['p1', 'p2', 'p3'])
    incoming.push({ replica, labels: { alertname: 'HighErrorRate', service: 'checkout', pod } });
incoming.push({ replica: 'eval-1', labels: { alertname: 'DiskFull', service: 'search', pod: 'p7' } });

const seen = new Map();
for (const a of incoming) seen.set(fingerprint(a.labels), a.labels);
const groups = new Map();
for (const labels of seen.values()) {
  const key = `${labels.alertname}/${labels.service}`;
  groups.set(key, [...(groups.get(key) ?? []), labels.pod]);
}
console.log(`received ${incoming.length} alerts, ${seen.size} unique, ${groups.size} notifications:`);
for (const [k, pods] of groups) console.log(`  ${k}: ${pods.length} pod(s) (${pods.join(', ')})`);
```

```output
t=  0s ratio 0.01 inactive
t= 30s ratio 0.07 pending  <- inactive to pending
t= 60s ratio 0.08 pending
t= 90s ratio 0.03 inactive  <- pending to inactive
t=120s ratio 0.09 pending  <- inactive to pending
t=150s ratio 0.09 pending
t=180s ratio 0.10 pending
t=210s ratio 0.11 pending
t=240s ratio 0.06 firing  <- pending to firing
t=270s ratio 0.02 resolved  <- firing to resolved
t=300s ratio 0.01 inactive  <- resolved to inactive
notifications: firing@240s, resolved@270s
received 7 alerts, 4 unique, 2 notifications:
  HighErrorRate/checkout: 3 pod(s) (p1, p2, p3)
  DiskFull/search: 1 pod(s) (p7)
```

Part 1 shows both sides of the pending period. The breach at 30 to 60 s never pages, because it ended at 90 s before 2 minutes had passed: that is the protection against blips. The breach from 120 s pages at 240 s, exactly 2 minutes after it started: that is the cost, a deliberate delay before every real page. Detection time is therefore roughly the rule's window (the 5-minute rate reacts gradually), plus the pending period, plus up to one evaluation interval, plus the router's grouping wait. Part 2 shows the router's first job: two evaluator replicas each sent the same three checkout alerts, and the router, keying alerts on their sorted labels, kept 3 unique ones and grouped them by alert name and service into one notification listing three pods. One more alert from search became its own notification. Seven incoming alerts, two pages.

### Better rules: symptoms and burn rates

Rules on causes ("CPU above 80%") page for things customers never notice and miss failures with unexpected causes. Rules on **symptoms** customers feel (errors, latency, availability of the user-facing path) page less and catch more. The strongest form ties alerts to a **service-level objective (SLO)**: if checkout promises 99.9% successful requests over 30 days, the **error budget** is the 0.1% of requests allowed to fail. The **burn rate** is how fast the budget is being spent relative to plan: an error ratio of 0.1% is burn rate 1 (the budget lasts exactly 30 days), and an error ratio of 1.44% is burn rate 14.4.

A burn rate of 14.4 sustained for one hour spends 14.4 × 1 / 720 hours = 2% of the month's budget, which is worth waking someone for. A burn rate of 6 for six hours spends 5%. The widely used pattern, described in Google's Site Reliability Workbook, is the **multi-window, multi-burn-rate** alert: page if the burn rate over the last hour is above 14.4 *and* the burn rate over the last 5 minutes is also above 14.4 (the short window makes the alert stop soon after the problem is fixed); page or ticket on burn rate 6 over 6 hours and 30 minutes; ticket on slower burns over days. This pages quickly for severe outages, slowly but surely for slow leaks, and never for a 30-second blip that cost 0.01% of the budget ([[d7-error-budgets]]).

### Evaluating rules at scale

Rule groups are sharded across evaluator instances (by hashing the group name onto a ring), and each group's rules run in order every interval. Two risks need watching. **Missed evaluations**: if a group takes longer than its interval to evaluate, iterations are skipped; the evaluator exports its own duration and missed-iteration metrics. **Evaluating on incomplete data**: a rule run at 12:00:00 over data whose latest samples are still in flight from agents may see a temporary dip. Evaluators query slightly behind "now" or rely on the rate window being long enough that one late scrape does not matter.

**Absence** needs its own rules. If a service stops exporting metrics entirely, its error-ratio rule returns nothing, and "nothing" never crosses a threshold. Pair important alerts with `absent()`-style rules or "target down" rules on the scrape health series.

### Routing, grouping, inhibition and silences

The **alert router** (Prometheus's Alertmanager is the common example) receives firing and resolved alerts and decides who hears about them:

- **Routing tree.** Alerts walk a tree of matchers, `team="checkout"` to the checkout pager, `severity="ticket"` to the ticket queue, with a default route at the root so nothing is dropped silently.
- **Grouping.** Alerts with the same values for the group-by labels (for example alert name and service) are batched into one notification. The router waits `group_wait` (Alertmanager's default is 30 s) before sending a new group's first notification, so that alerts arriving together are sent together; it sends updates for a group at most every `group_interval` (default 5 minutes) and repeats an unresolved notification every `repeat_interval` (default 4 hours).
- **Deduplication.** Identical alerts (same label set) from multiple evaluator replicas collapse into one, as in the simulation; resent alerts for an already-notified group do not page again before the repeat interval.
- **Inhibition.** If "datacenter eu-1 unreachable" is firing, suppress the hundreds of "service X down in eu-1" alerts it causes. Inhibition rules say: while an alert matching A is firing, mute alerts matching B that share certain labels.
- **Silences.** Time-limited mutes created by people, with matchers, an author and a comment: "mute everything for `service="search"` during the 02:00-03:00 migration". Silences that never expire are a smell; require an end time.

The router itself runs as a cluster of three replicas for availability. Each evaluator sends every alert to all router replicas; the replicas share notification state and silences through a gossip protocol, and each waits a short, replica-specific delay and checks whether a peer has already sent the notification. The result is at-least-once delivery of pages with duplicates rare ([[d4-gossip]]). Notification receivers (paging services, chat, email) should accept a deduplication key as well, so a duplicate send becomes one incident, not two.

### Monitoring the monitor

If the alerting path dies, no alert says so. The standard defence is a **dead man's switch**: an alert that always fires (often named `Watchdog`), routed to an external service that expects to hear from it every few minutes and pages through an independent channel when it stops. Alerting infrastructure also runs in a separate failure domain from what it watches, and critical alert rules can be evaluated in two regions independently, accepting duplicate pages over silence.

| Decision | Options | Choose this when |
|---|---|---|
| What to alert on | Causes (CPU, disk) vs symptoms (errors, latency) vs SLO burn rate | Page on symptoms and burn rates; send causes to dashboards or tickets |
| Pending period | None, short (1-2 min), long (10+ min) | Short for severe symptom alerts; long for slow-moving resources; none only for things that are always real (watchdog absence) |
| Grouping | By alert name only, by service, by cluster | Group by what one person would fix together |
| Duplicates vs gaps | One evaluator vs replicated evaluators with router dedup | Replicate: duplicates are cheap to remove, missed pages are not |

```quiz
Q: Checkout's SLO is 99.9% success over 30 days. For the last hour the error ratio has been 0.5%. What is the burn rate, and how much of the monthly error budget did the hour use?
- [ ] Burn rate 0.5; 0.07% of the budget
- [x] Burn rate 5; about 0.7% of the budget
- [ ] Burn rate 50; about 7% of the budget
- [ ] Burn rate 5; 5% of the budget
> The budget is a 0.1% error ratio, so 0.5% is 5 times the planned rate: burn rate 5. One hour is 1/720 of 30 days, so the hour used 5 / 720 ≈ 0.69% of the budget. At this rate the whole budget would last 720 / 5 = 144 hours, six days. It is below the 14.4 fast-burn threshold, so a well-designed policy opens a ticket or a slower page, rather than waking someone at once. "5% of the budget" forgets to divide by the 720 hours in the window.
```

## Scaling and bottlenecks

| Bottleneck | Symptom | Fix |
|---|---|---|
| Cardinality explosion | Ingester memory climbs, out-of-memory restarts, WAL replays | Per-tenant and per-metric series limits; relabelling to drop labels at the agent; cardinality dashboards showing top metrics and labels |
| Series churn from deploys | Index and head memory grow though active series are stable | Avoid labels that change per deploy (pod names are unavoidable, image hashes usually are not); shorter head retention |
| Heavy dashboard queries | Query latency high, queriers saturated | Recording rules, results cache, step alignment, query splitting, per-tenant query limits |
| Long-range queries | Months of raw data decoded per panel | Downsampled tiers matched to the step; store-gateway caches |
| Rule evaluation lag | Missed iterations, late pages | Shard rule groups; base alerts on recording rules; separate evaluators for paging rules |
| Hot tenant | One tenant's load slows ingesters for all | Shuffle sharding (each tenant on a subset of ingesters), per-tenant limits |
| Object storage request rate | Slow queries on old data, high request costs | Compaction into fewer, larger blocks; index and chunk caches |

**Shuffle sharding** deserves a sentence: instead of spreading every tenant across all ingesters, each tenant is assigned a small, pseudo-random subset. A tenant that overloads its subset affects only the few other tenants that happen to share all of those ingesters, which is a small fraction ([[d7-bulkheads]]).

## Failure walkthroughs

### A deploy adds an unbounded label

1. A new release of the search service labels a latency histogram with `query` (the user's search text). Each instance creates thousands of new series per minute; each histogram series has a dozen bucket series.
2. The distributor's per-metric series limit for the search tenant is reached within minutes; further new series are refused with 429 or a limit error, counted in `discarded_samples_total{reason="per_metric_series_limit"}`.
3. An alert on discarded samples pages the platform on-call and notifies the search team. Other tenants are unaffected, and search's other metrics keep flowing because the per-metric limit stopped short of the tenant-wide one.
4. The search team rolls back or relabels; the bad series go stale and are dropped from the head after their last sample ages out.

Without limits, step 2 instead ends with ingesters running out of memory one after another as their series move to neighbours, and the whole platform, including alerting for every team, goes dark.

### An ingester dies

1. `ing-c` loses its machine. Distributors notice failed writes and the ring marks it unhealthy; writes for its series still reach the other two replicas and meet the quorum.
2. Queries for recent data read from all replicas and merge, so results are complete from the surviving two.
3. A replacement joins the ring, takes over `ing-c`'s tokens, and starts receiving new samples for those series. Its recent history (samples before the replacement) is still held by the other two replicas until they flush their blocks.
4. If a second ingester holding the same series died before the first was replaced, the series with both replicas lost would keep only one copy; losing all three would lose up to two hours of those series. Spreading replicas across availability zones (zone-aware replication) makes that require three simultaneous zone failures.

### The central platform is unreachable from one cluster for 20 minutes

Agents keep scraping and append to their WAL. Dashboards for that cluster show a gap; alert rules evaluated centrally see no new data. This is where a rule on absent data or a stale-target rule matters: "no samples from cluster eu-3 for 5 minutes" pages. When connectivity returns, agents replay the backlog, oldest first, under rate limits. Some deployments also run a small local evaluator in each cluster for the most critical alerts, so the cluster can page even when cut off from the central platform.

### The alert router cluster loses one replica

Evaluators send every alert to every router replica, so the remaining two keep routing. A replica that comes back rejoins the gossip mesh and receives current silences and notification state. If the whole router cluster is down, the dead man's switch stops arriving at the external service, which pages through its own channel.

### A query of death

An engineer runs a regular-expression query across all tenants' series for 90 days. The query frontend splits it, estimates its cost, and rejects it as exceeding the per-query series and sample limits; if it slipped through, per-query timeouts and the frontend's per-tenant queue keep the damage to that tenant's query capacity instead of the whole query path.

## Trade-offs and alternatives

| Choice | Option A | Option B | Guidance |
|---|---|---|---|
| Collection | Pull | Push | Pull for discoverable long-running services; push for batch, serverless and remote clients; both at the edge |
| Storage architecture | Single Prometheus per team | Scaled TSDB on object storage | Single servers until retention, global queries or tenant isolation require more |
| Retention | Long raw retention | Raw short + downsampled long | Downsample for query speed on long ranges; keep raw as long as cost allows for debugging |
| Freshness vs cost | 10 s scrapes | 60 s scrapes | Six times fewer samples at 60 s; alerts react up to a minute later |
| Alert sensitivity | Short windows, no pending | SLO burn rates with pending periods | Burn rates for pages; short windows produce noise |
| Build or buy | Self-hosted open source | Managed vendor | Managed for small teams; self-hosting pays off at large, stable scale, and cost tracks series count in both |
| Metrics vs logs vs traces | Metrics for aggregates | Logs and traces for individual events | Use all three, linked: exemplars on histogram buckets point to trace ids |

**Exemplars** connect the three signals: a histogram bucket can carry the trace id of one example request that fell into it, so an engineer looking at a p99 spike can jump straight to a slow trace. This is how metrics, traces and logs are joined without putting request ids into labels.

## In real systems

Prometheus (the open-source monitoring system, originally from SoundCloud and now a Cloud Native Computing Foundation project) defined the data model, exposition format and query language PromQL that most of this lesson uses; Alertmanager is its router. Thanos, Cortex and Grafana Mimir extend Prometheus to many tenants, long retention and object storage, each with the distributor, ingester, querier, compactor and store-gateway roles described here, though their names and details differ. VictoriaMetrics and InfluxDB are other time-series databases with their own trade-offs. Facebook's Gorilla paper (2015) introduced the compression scheme most of them adapt. OpenTelemetry standardises how applications emit metrics, traces and logs and the OTLP protocol for pushing them. Commercial platforms such as Datadog and the cloud providers' monitoring services follow the same broad pipeline and typically price by host, by series or by ingested volume, which is why cardinality control is as much a budget question as a technical one.

## Common mistakes

- **Unbounded label values** (user ids, request ids, full URLs, error messages). Each value is a new series. Fix: bounded labels only; put identifiers in logs and traces; enforce limits.
- **Averaging percentiles** across instances or time. The result is not a percentile. Fix: aggregate histogram buckets, then compute the percentile, as the quantile simulation below shows.
- **Graphing counters directly.** Resets after restarts produce saw-tooth graphs. Fix: graph `rate()` or `increase()`.
- **Paging on causes and every threshold.** Leads to alert fatigue. Fix: page on symptoms and SLO burn rates; route the rest to tickets and dashboards.
- **No pending period, or windows shorter than two scrapes.** One late scrape fires an alert. Fix: rate windows of at least four scrape intervals and a pending period.
- **No alert on missing data.** A dead service exports nothing and nothing fires. Fix: absence and target-down rules, and a dead man's switch for the alerting path.
- **Running monitoring on the infrastructure it watches.** An outage takes both down. Fix: separate failure domains and an external check.
- **Downsampling to averages only.** Long-range averages become wrong and spikes vanish. Fix: keep count, sum, min, max and histogram buckets.

The percentile mistake is common enough to see in numbers. Two instances of a service report latency histograms; one is fast, one is slow:

```js title="histogram-quantile.js"
// Estimating p99 latency from cumulative histogram buckets, the way histogram_quantile
// does it: find the bucket holding the target rank, then interpolate linearly inside it.
function quantile(q, buckets) {              // buckets: [upper bound, cumulative count]
  const total = buckets[buckets.length - 1][1];
  const rank = q * total;
  let prevBound = 0, prevCount = 0;
  for (const [bound, count] of buckets) {
    if (count >= rank) return prevBound + (bound - prevBound) * (rank - prevCount) / (count - prevCount);
    prevBound = bound; prevCount = count;
  }
}
// Two instances of the same service, buckets in ms (le = "less than or equal").
const a = [[50, 900], [100, 970], [250, 995], [500, 1000], [1000, 1000]];
const b = [[50, 100], [100, 300], [250, 700], [500, 950], [1000, 1000]];
const merged = a.map(([le, c], i) => [le, c + b[i][1]]);  // buckets add across instances

const pa = quantile(0.99, a), pb = quantile(0.99, b), pm = quantile(0.99, merged);
console.log(`p99 instance a: ${pa.toFixed(0)} ms, instance b: ${pb.toFixed(0)} ms`);
console.log(`average of the two p99s: ${((pa + pb) / 2).toFixed(0)} ms  (not a percentile)`);
console.log(`p99 of merged buckets:   ${pm.toFixed(0)} ms`);
```

```output
p99 instance a: 220 ms, instance b: 900 ms
average of the two p99s: 560 ms  (not a percentile)
p99 of merged buckets:   800 ms
```

Both instances served 1,000 requests. Of the 2,000 together, the 1,980th fastest took about 800 ms, which is the fleet's p99; averaging the instances' p99s gives 560 ms, a number no request distribution produced, and one that understates how bad the tail is. Merged buckets give the right answer because bucket counts add. The estimate is still only as precise as the bucket boundaries: anything between 500 and 1,000 ms is interpolated linearly, so bucket boundaries should be dense around the latencies the SLO cares about.

## Interview perspective

### A 45-minute walkthrough

| Time | Phase | What to say and draw |
|---|---|---|
| 0-5 min | Clarify | Metrics only or logs and traces too; number of services and series; retention; query patterns; alert latency; multi-tenant; self-hosted or SaaS |
| 5-10 min | Requirements and estimates | 10M series at 15 s ≈ 667k samples/s; 1.5 B/sample ≈ 86 GB/day; ingester memory 5 KB/series × RF 3; 1,300 dashboard queries/s |
| 10-15 min | API and data model | Remote write with 400 vs 429; PromQL-style queries; name plus labels; counters, gauges, histograms; cardinality |
| 15-22 min | High-level design | Agents → distributors → replicated ingesters → blocks in object storage; query frontend → queriers → ingesters and store gateways; rules → router |
| 22-35 min | Deep dives | Ingestion: pull vs push, hash ring with quorum, limits and HA dedup. Storage: chunks, compression, blocks, postings, downsampling with sum and count. Alerting: pending periods, burn rates, grouping, inhibition, silences, router HA |
| 35-42 min | Failures and scale | Cardinality explosion, ingester loss, cluster partition, router loss, query of death, monitoring the monitor |
| 42-45 min | Wrap up | Trade-offs, meta-monitoring, cost drivers, how logs and traces connect |

### Questions and follow-ups

- **"Pull or push?"** Both have a place; explain the `up` series, rate control, and the batch-job and firewall cases.
- **"What is cardinality and why does it matter?"** Product of label values; memory and index cost per series; limits and relabelling.
- **"How do you store a year of data cheaply?"** Compression to 1-2 bytes per sample, immutable blocks on object storage, compaction, downsampling for query speed.
- **"How do you compute p99 across a fleet?"** Histogram buckets summed across instances, then the quantile; never average percentiles.
- **"How do you avoid alert fatigue?"** Symptom and SLO burn-rate alerts, pending periods, grouping, inhibition, routing non-urgent alerts to tickets.
- **"How do you know monitoring itself is working?"** Meta-metrics, the always-firing watchdog to an external service, separate failure domains.
- **"Design it for many customers (SaaS)?"** Tenant id on every request from the gateway, per-tenant limits, shuffle sharding, per-tenant blocks and billing on active series.

**Strong signals:** naming cardinality as the main cost driver, separating write and read paths, quorum replication with a WAL, correct downsampling aggregates, burn-rate alerting, and meta-monitoring. **Mistakes that cost candidates:** storing samples as rows in a relational database at scale, user ids as labels, averaging percentiles, and an alerting design with no grouping, inhibition or plan for the monitor failing.

```quiz
Q: An interviewer asks how you would alert on checkout latency. Which answer is strongest?
- [ ] Page whenever average latency exceeds 300 ms on any instance, evaluated every 10 s
- [ ] Page whenever CPU on checkout hosts exceeds 80% for 5 minutes, since high CPU causes latency
- [x] Define an SLO such as 99% of requests under 300 ms over 30 days; compute the share of slow requests from histogram buckets; page on multi-window burn rates, and send slower burns to a ticket
- [ ] Page on the p99 averaged across instances, with no pending period so nothing is missed
> The SLO-based answer measures what users feel, aggregates correctly (bucket counts give "requests under 300 ms" exactly when 300 ms is a bucket boundary), and uses burn rates and two windows to balance fast detection against noise. Per-instance averages hide the tail and page on single noisy hosts; CPU is a cause that may or may not hurt users; averaging p99s is mathematically wrong, and having no pending period guarantees noisy pages.
```

## Practice

### Easy: fix the instrumentation

Review these metrics and say what is wrong and how to fix each: (a) `login_attempts_total{username="..."}`; (b) a gauge `requests_served` that each instance sets to its total since start; (c) a summary `api_latency_seconds{quantile="0.99"}` used on a dashboard showing fleet-wide p99; (d) `cache_hits_total` and `cache_misses_total` graphed as raw values.

> [!HINT] Hint
> Ask of each one: is any label unbounded, does the type match how the value behaves, and can the values be aggregated across instances?

**Solution.** (a) `username` is unbounded and personal data: drop the label, keep `result="success|failure"`, and log usernames (with care) instead. (b) A value that only increases is a counter; as a gauge, restarts are indistinguishable from drops and `rate()` will not handle resets. Expose it as `requests_served_total` of type counter. (c) Summary quantiles cannot be combined across instances; switch to a histogram and compute the fleet p99 from summed buckets. (d) Raw counters show ever-rising lines; graph `rate(cache_hits_total[5m]) / (rate(cache_hits_total[5m]) + rate(cache_misses_total[5m]))` as the hit ratio.

### Medium: size the ingesters and storage

A platform has 25 million active series scraped every 30 s, replication factor 3, about 4 KB of ingester memory per series replica, and 1.6 bytes per compressed sample. Ingesters have 64 GB of RAM, and you want them at most 60% full. Raw data is kept 30 days; 5-minute rollups for 1 year, each rollup point storing 5 values at 2 bytes each. (1) How many ingesters? (2) Raw storage for 30 days? (3) Rollup storage for a year?

> [!HINT] Hint
> Memory scales with series × replicas. Storage scales with samples per second × bytes × seconds; rollups have one point per series per 5 minutes.

**Solution.**

1. Memory: 25M × 3 × 4 KB = 300 GB. Usable per ingester: 64 × 0.6 ≈ 38 GB. 300 / 38 ≈ 7.9, so **8 ingesters** at the limit; use 9 to 12 so losing one (or a zone) does not overflow the others, and remember series churn makes the real head larger than the active count.
2. Raw: 25M / 30 s ≈ 833,000 samples/s × 1.6 B ≈ 1.33 MB/s ≈ 115 GB/day; 30 days ≈ **3.5 TB** (one copy in object storage after compaction deduplicates replicas).
3. Rollups: 25M series × (86,400 / 300) = 7.2 billion points per day × 10 B = 72 GB/day; a year ≈ **26 TB**. Note that the rollups for a year cost more than 30 days of raw data, because each point carries five values and the retention is twelve times longer; the gain is query speed, not storage.

### Hard: multi-tenant SaaS with noisy neighbours

You run the platform as a service for 2,000 customer organisations. The largest has 40 million series; the median has 20,000. One customer occasionally deploys code that doubles its series in minutes. Customers pay per active series. Design isolation, limits, billing measurement and alert evaluation so a bad customer cannot affect others and every customer's alerts keep working.

> [!HINT] Hint
> Think about where each tenant's data physically lives, how limits are enforced before memory is spent, and what resources alert evaluation shares.

**Solution.**

1. **Identity.** An authenticating gateway maps each API key to a tenant id and sets it on every request; components trust only that header from the gateway.
2. **Placement.** Shuffle sharding: each tenant gets a shard of ingesters sized to its series count (the median tenant 3 ingesters, the largest one 100 or more), chosen pseudo-randomly so two tenants rarely share the same full set. Queriers and store gateways shard similarly for reads.
3. **Limits before cost.** Distributors enforce per-tenant samples-per-second (token bucket with burst), active series, and per-metric series limits, plus labels-per-series and value-length limits. Limits are per plan, adjustable, and applied at the distributor so a rejected series never reaches ingester memory. A doubling customer hits its limit; it gets clear rejection metrics and an email, and nobody else notices.
4. **Billing measurement.** Count active series per tenant at the ingesters (deduplicated across replicas by dividing by the replication factor, or counted at the distributor with a sketch such as HyperLogLog) and sample it every few minutes; bill on an average or high percentile over the month so short spikes do not dominate. Publish the same numbers to the customer as a dashboard.
5. **Queries.** Per-tenant query concurrency, maximum series per query and query timeouts in the query frontend, with per-tenant fair queueing so one tenant's heavy dashboards wait behind each other, not in front of others.
6. **Alert evaluation.** Rule groups sharded by tenant across evaluators, with per-tenant limits on rule count and evaluation time; a dedicated evaluation path that reads recording-rule outputs; and a separate Alertmanager tenant configuration per customer. Rules from a tenant that exceeds its evaluation budget are slowed or flagged for that tenant only.
7. **Blast-radius checks.** Ingesters cap total in-memory series as a last resort; per-zone replication; canary limits changes; and a platform-level watchdog per tenant so the provider learns about broken alerting before the customer does.

## Quick revision {#quick-revision}

- A metrics platform collects (pull and push), ingests (distributors, replicated ingesters with WAL), stores (compressed chunks in blocks on object storage), queries (frontend, queriers, store gateways) and alerts (rule evaluators, alert router).
- A series is a metric name plus a label set; cardinality is the number of series and drives memory, index size and cost. No unbounded or personal values in labels.
- Counter (only up, use `rate()`), gauge (up and down), histogram (aggregatable buckets; compute percentiles after summing), summary (not aggregatable).
- Estimates: 10M series / 15 s ≈ 667k samples/s; about 1.5 B/sample compressed (16 B raw) ≈ 86 GB/day; a year is tens of terabytes, not petabytes; ingester memory a few KB per series replica.
- Pull gives rate control and `up`; push suits batch jobs and unreachable clients. Agents keep a WAL and batch remote writes.
- Hash ring with many tokens per ingester; replication factor 3 with write quorum 2; zone-aware replicas; per-tenant series and rate limits; 429 to back off, 400 to drop; HA pair deduplication at the distributor.
- TSDB: in-memory head with WAL, chunks of about 120 samples, 2-hour immutable blocks, compaction, postings index of `label=value` → series ids.
- Gorilla compression: delta-of-delta timestamps and XOR values; about 1.37 B/sample on the paper's data.
- Downsampling keeps count, sum, min, max (and histogram buckets); it speeds long-range queries more than it saves storage. Never average averages or percentiles.
- Recording rules, query splitting, step-aligned caching and query limits keep dashboards fast.
- Alerts: expression + `for` pending period; states inactive, pending, firing, resolved. Detection time ≈ window + pending + evaluation interval + `group_wait`.
- SLO burn rate = error ratio / budget ratio; multi-window, multi-burn-rate alerts (for example 14.4 over 1 h and 5 m for pages).
- Router: routing tree, grouping (`group_wait`, `group_interval`, `repeat_interval`), dedup by label fingerprint, inhibition, silences with end times; replicated with gossip. Watchdog alert to an external dead man's switch.

## Key takeaways {#key-takeaways}

- Cardinality, not sample volume, is what sizes and breaks a metrics platform; enforce series limits at the write path before memory is spent.
- Separate the write path (agents, distributors, replicated ingesters) from the read path (frontend, queriers, store gateways), and keep old data as immutable compressed blocks in object storage.
- Time-series compression makes a sample cost one or two bytes; downsampling must keep aggregates that combine correctly (sum, count, min, max, buckets) and mainly buys query speed.
- Compute percentiles from summed histogram buckets; averaging percentiles gives a number that describes no real distribution.
- Page on symptoms and SLO burn rates with pending periods; group, deduplicate, inhibit and silence so one incident produces one page.
- Monitoring must outlive what it monitors: replicate the alert path, run it in its own failure domain, and prove it is alive with an external dead man's switch.
