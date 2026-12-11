---
summary: Grafana turns the queries you write against Prometheus, Loki, Tempo or CloudWatch into dashboards that people can read under pressure. You will learn how Grafana is put together, how to design boards that answer incident questions fast, the RED and USE layouts, variables that make one board serve every service, and how to keep dashboards in Git as code.
difficulty: intermediate
minutes: 60
objectives:
  - Explain what Grafana stores and what it only queries, and how a panel turns a PromQL query into a visualisation
  - Design an incident dashboard that leads from customer impact to likely cause in a fixed reading order
  - Build RED panels for a request-driven service and USE panels for a resource such as a connection pool
  - Use query, custom and interval variables, including multi-value selections, to make one dashboard serve many services
  - Manage dashboards as code with provisioning, generated JSON and review in Git
---

## Introduction

Prometheus can answer "what is the 5xx ratio of `orders-api` right now?", but its own web UI shows one query at a time as a bare graph. During an incident an on-call engineer needs a dozen answers at once: is the error rate up, for whom, since when, is latency rising, is the database pool full, did someone just deploy? They need those answers on one screen, laid out so that the eye finds the problem in seconds.

**Grafana** is an open-source visualisation platform that does that. It does not store your metrics. It connects to **data sources** (Prometheus, Loki for logs, Tempo or Jaeger for traces, CloudWatch, PostgreSQL, Elasticsearch and many others), runs queries against them in their own languages, and draws the results as **panels** on **dashboards**. It also offers **Explore** for ad-hoc queries and **Grafana Alerting** for rules and notifications.

This lesson covers how Grafana works, then four skills: designing dashboards for incidents, the RED and USE layouts, variables for multi-service boards, and managing dashboards as code.

## Before you start

- [[c16-prometheus]]: PromQL, `rate()`, `histogram_quantile()` and recording rules. Almost every panel here is a PromQL query.
- [[c16-use-red-golden]]: where the RED, USE and golden-signal methods come from.
- [[c16-latency-percentiles]]: why dashboards show p99 rather than the average.

## The intuition

Think of the instrument panel in an aircraft cockpit. The pilot does not read a database of sensor values; she reads a few dials placed where she expects them, each with a coloured band that says "normal" or "trouble". The most important instruments sit straight ahead, and the rest are grouped by system. A cockpit designed for one aircraft type can be reused across a whole fleet because only the data behind the dials changes.

A Grafana dashboard is the cockpit. Each panel is a dial wired to a query, thresholds are the coloured bands, layout decides what the eye reads first, and variables let one design serve a whole fleet of services. The analogy stops working at storage: the cockpit gauges are connected to sensors, while Grafana keeps no data of its own and asks the data source every time a panel refreshes. A slow query makes a slow dashboard.

## How Grafana works

A Grafana server keeps a small database (SQLite by default, PostgreSQL or MySQL in production) holding **dashboards, users, teams, folders, permissions, data source definitions and alert rules**. It does not hold metric data.

When you open a dashboard, each panel sends its queries to the Grafana backend, which forwards them to the data source with the dashboard's time range and a computed step. For Prometheus that is a `query_range` call. The result comes back as data frames, optional **transformations** reshape them (join, rename, reduce), and the panel's **visualisation** draws them: time series, stat, gauge, bar gauge, table, heatmap, logs, or a traces view. **Field configuration** sets units (`s`, `reqps`, `percentunit`, `bytes`), decimals, min and max, and **thresholds**, which colour a value green, amber or red.

```mermaid title="What happens when a dashboard panel refreshes"
sequenceDiagram
  participant B as Browser
  participant G as Grafana server
  participant P as Prometheus
  B->>G: panel query, time range, variables
  G->>G: interpolate $service, $__rate_interval
  G->>P: query_range(expr, start, end, step)
  P-->>G: matrix of series
  G-->>B: data frames
  B->>B: transformations, units, thresholds, draw
```

Two other features matter during incidents. **Annotations** are vertical markers on time-series panels, usually generated from a query (deploy events, feature-flag changes), so a spike can be lined up with "release 2026-12-11.3 went out here". **Explore** is a query workbench where you can run ad-hoc PromQL beside a Loki log query or jump from an exemplar on a latency graph to the trace that produced it.

## Dashboard Design for Incidents {#c16-dashboard-design}

**Dashboard design for incidents** means building a board for one moment: someone has just been paged, is under stress, possibly half awake, and has to answer "is something wrong, how bad, where, and since when" in under a minute. A board that is pleasant to browse on a quiet afternoon can be useless then. The design goal is that the reader never has to think about *how* to read the board, only about what it says.

### Start with impact, then drill down

Order panels the way an investigation runs. The top row answers *is the customer hurt?* using symptom signals: success rate, latency at a high percentile, and traffic for the user-facing endpoint or SLO. The next rows answer *where?*: the same signals split by route, region or downstream dependency. Lower rows answer *why?*: saturation of resources such as CPU, heap, GC pauses, connection pools and queue depth. Each row narrows the question raised by the row above.

A practical layout for a service board:

| Row | Question | Panels |
|---|---|---|
| 1. Service health | Are users affected? | Stat: success rate vs SLO; stat: p99 latency; time series: requests/s |
| 2. Breakdown | Where is it happening? | Error rate by route; p99 by route; error rate by downstream call |
| 3. Dependencies | Is something we call failing? | Database query p99; HTTP client errors by target; Kafka consumer lag |
| 4. Resources | Are we running out of something? | CPU and throttling; heap after GC; Hikari pool active vs max; thread pool queue |
| 5. Context | What changed? | Deploy annotations on every panel; links to logs, traces and runbook |

### Make values readable at a glance

- **Use units and thresholds.** A stat panel showing `0.9971` makes the reader do arithmetic; `99.71%` in amber against a 99.9% objective does not. Set thresholds from the SLO, not from what the graph happens to look like today.
- **Show percentiles, not averages.** An average latency of 120 ms can hide 3% of requests taking 4 seconds. Show p50 and p99, or a heatmap of the histogram buckets.
- **Keep scales honest.** Start rate and percentage axes at zero unless the panel is explicitly about small variations, and keep the same unit for panels that will be compared.
- **Fewer panels.** Ten well-chosen panels above the fold beat forty. Every panel that does not answer an incident question competes for attention. Put deep-dive panels in collapsed rows.
- **Name panels as questions or plain labels**, with the query's meaning in the description field ("5xx responses / all responses, 5m window").

### Connect the board to the rest of the toolkit

A dashboard should be the start of an investigation, not a dead end. Add **deploy annotations** so a regression lines up with its release. Add **data links** on panels that open Explore, the log view filtered to the same service and time range, or a trace search. Put the runbook and the owning team's channel in the dashboard's links. Grafana passes the current time range and variable values through links, so the next tool opens already focused.

### Keep it fast

A board opened by twenty people during an incident sends twenty times its queries to Prometheus. Back the heavy panels (fleet-wide percentiles, error ratios) with **recording rules** ([[c16-recording-rules]]), set a reasonable default time range (the last 3 or 6 hours, not 30 days), and avoid auto-refresh faster than the scrape interval. A 5-second refresh on data scraped every 30 seconds only adds load.

```quiz
Q: An on-call engineer opens the service dashboard and the first row shows CPU, heap and GC pause time. Why is this a weak design for incidents?
- [ ] Resource metrics are not available in Prometheus
- [x] The first thing to establish is whether users are affected; resource panels show possible causes before the reader knows there is a symptom
- [ ] CPU panels are slow to query
- [ ] Grafana cannot show more than three panels in a row
> High CPU might be harmless, and users can be failing while CPU looks normal. Leading with success rate and latency against the SLO tells the reader how bad things are; resource rows then help explain why.
```

## RED/USE Dashboard Patterns {#c16-red-use-boards}

**RED and USE** are two checklists for choosing what a dashboard should show, so you do not have to invent a layout for every service. **RED** (Rate, Errors, Duration), described by Tom Wilkie, is for anything that handles requests: an HTTP API, a gRPC service, a message consumer. **USE** (Utilization, Saturation, Errors), described by Brendan Gregg, is for resources that work gets queued on: CPU, memory, disks, connection pools, thread pools. A service dashboard usually has RED rows at the top and USE rows underneath.

### RED for a Spring Boot service

With Micrometer's HTTP server metrics (`http_server_requests_seconds_*`), the three RED panels are:

```promql
# Rate: requests per second, per service
sum by (service) (rate(http_server_requests_seconds_count{service=~"$service"}[$__rate_interval]))

# Errors: fraction of responses that are 5xx
sum by (service) (rate(http_server_requests_seconds_count{service=~"$service", status=~"5.."}[$__rate_interval]))
/
sum by (service) (rate(http_server_requests_seconds_count{service=~"$service"}[$__rate_interval]))

# Duration: p99 latency from histogram buckets
histogram_quantile(0.99,
  sum by (service, le) (rate(http_server_requests_seconds_bucket{service=~"$service"}[$__rate_interval])))
```

`$service` and `$__rate_interval` are Grafana variables, explained in the next section. Set the units to `reqps`, `percentunit` and `s`. Show errors as a *ratio*, not a count: 50 errors per second means something very different at 100 requests per second than at 50,000. Show duration as p99 (and p50 for shape) rather than the average.

Decide deliberately what counts as an error. A 404 for a missing order is usually the client's problem, and counting `4xx` would make the panel noisy. A 429 from your own rate limiter, on the other hand, is a customer-visible failure. Many teams also count requests slower than the SLO threshold as failures on the SLO panel.

### USE for resources

For each resource, ask three questions: how busy is it (**utilization**), how much work is waiting for it (**saturation**), and is it failing (**errors**). For a JVM service:

| Resource | Utilization | Saturation | Errors |
|---|---|---|---|
| CPU | `process_cpu_usage` | CPU throttling (`container_cpu_cfs_throttled_periods_total` rate) | n/a |
| Heap | `jvm_memory_used_bytes{area="heap"}` / max | GC pause time rate (`jvm_gc_pause_seconds_sum`) | `OutOfMemoryError` count from logs |
| DB pool (HikariCP) | `hikaricp_connections_active` / `hikaricp_connections_max` | `hikaricp_connections_pending` | `hikaricp_connections_timeout_total` rate |
| Executor | `executor_active_threads` / pool size | `executor_queued_tasks` | `executor_rejected` rate (if instrumented) |

Saturation is the column people forget and the one that explains most latency incidents. A pool at 100% utilization with nobody waiting is fine; a pool at 100% with 40 threads pending is why p99 just jumped to 30 seconds, the Hikari connection timeout.

### The four golden signals

Google's SRE book proposes latency, traffic, errors and saturation. RED covers the first three for a service; USE supplies saturation for its resources. The methods agree; they are different entry points ([[c16-use-red-golden]]).

### Generate the panels, do not copy them

Every service should get the *same* RED row, so engineers can read any service's board without relearning it. A short function that produces the panels for any selection guarantees that, which leads into the next two sections:

```js title="red-panels.js"
// One function builds the three RED panels for any service, so every
// service gets the same board and a fix lands everywhere at once.
function redPanels(startY) {
  const sel = 'service=~"$service"';
  const specs = [
    ['Rate (req/s)', `sum by (service) (rate(http_server_requests_seconds_count{${sel}}[$__rate_interval]))`, 'reqps'],
    ['Errors (%)', `sum by (service) (rate(http_server_requests_seconds_count{${sel},status=~"5.."}[$__rate_interval])) / sum by (service) (rate(http_server_requests_seconds_count{${sel}}[$__rate_interval]))`, 'percentunit'],
    ['Duration p99 (s)', `histogram_quantile(0.99, sum by (service, le) (rate(http_server_requests_seconds_bucket{${sel}}[$__rate_interval])))`, 's'],
  ];
  return specs.map(([title, expr, unit], i) => ({
    type: 'timeseries',
    title,
    gridPos: { x: i * 8, y: startY, w: 8, h: 8 },
    fieldConfig: { defaults: { unit } },
    targets: [{ refId: 'A', expr }],
  }));
}

const dashboard = {
  uid: 'svc-red',
  title: 'Service RED overview',
  templating: {
    list: [{
      name: 'service',
      type: 'query',
      query: 'label_values(http_server_requests_seconds_count, service)',
      multi: true,
      includeAll: true,
    }],
  },
  panels: redPanels(0),
};

console.log(dashboard.panels.map((p) => `${p.title} -> unit ${p.fieldConfig.defaults.unit}`).join('\n'));
console.log(`panels: ${dashboard.panels.length}, JSON size: ${JSON.stringify(dashboard).length} chars`);
```

```output
Rate (req/s) -> unit reqps
Errors (%) -> unit percentunit
Duration p99 (s) -> unit s
panels: 3, JSON size: 1154 chars
```

The three panels sit side by side (`gridPos` widths of 8 on Grafana's 24-column grid). The output is plain dashboard JSON, the same format Grafana exports. This program only prints a summary; it was run with Node, not imported into a Grafana instance.

```quiz
Q: A HikariCP pool shows 10 of 10 connections active for an hour, and p99 latency is normal. Which USE signal would tell you whether the pool is actually a problem?
- [ ] Utilization, because 100% always means trouble
- [x] Saturation: `hikaricp_connections_pending`, the number of threads waiting for a connection
- [ ] Errors, because a full pool always throws exceptions
- [ ] Rate of HTTP requests
> A fully used pool with no waiters is efficient, not broken. Pending connections show work queuing for the resource, which is what adds latency and eventually connection timeouts (the errors column).
```

## Variables & Multi-Service Boards {#c16-variables-templating}

**Dashboard variables** (also called templating) are placeholders such as `$service` or `$env` that appear as drop-downs at the top of a dashboard. Panel queries use the placeholders, and when you change the selection every panel re-runs with the new value. One well-designed dashboard can then serve fifty services and three environments, instead of fifty copies drifting apart.

### Variable types

| Type | Values come from | Example |
|---|---|---|
| **Query** | A query to a data source | `label_values(up{namespace="$namespace"}, job)` lists jobs in the chosen namespace |
| **Custom** | A fixed comma-separated list | `p50,p90,p99` |
| **Data source** | All data sources of a type | Switch between the EU and US Prometheus |
| **Interval** | A list of durations | `1m,5m,15m,1h` for a user-chosen window |
| **Text box** | Free text typed by the user | A pod-name filter |
| **Constant** | A hidden fixed value | A shared label selector |
| **Ad hoc filters** | Any label/value pairs, added on the fly | `status = 503` applied to every query |

For Prometheus, the query helpers are `label_values(metric, label)` (values of a label, optionally filtered by a selector), `label_names()`, `metrics(regex)` and `query_result(expr)`. Restricting `label_values` with a metric and selector keeps the lookup fast and the list relevant.

### Chaining variables

Variables can depend on each other. Define `env` first, then `namespace` from `label_values(kube_namespace_labels{env="$env"}, namespace)`, then `service` from `label_values(up{namespace="$namespace"}, job)`. Changing `env` refreshes the `namespace` list, which refreshes `service`. Set each variable's refresh option to "On time range change" if its values come and go (pods), or "On dashboard load" for stable lists.

### Multi-value and "All"

With **Multi-value** enabled, the user can choose several services. Grafana then formats the value for the data source; for Prometheus it becomes a regex alternation such as `(orders|payments)`. That only works with the regex matcher:

```promql
sum by (service) (rate(http_server_requests_seconds_count{service=~"$service"}[$__rate_interval]))
```

Writing `service="$service"` works for one value and silently returns nothing for two. The **Include All** option adds "All"; by default it expands to every value joined into a regex, which can produce a huge query on a large fleet. Setting a **custom all value** of `.*` keeps the query short. Grafana also has explicit formats such as `${service:regex}`, `${service:pipe}` and `${service:csv}` when you need a specific shape.

### Built-in variables

Grafana defines some variables for you. `$__interval` is the step Grafana chose for the panel's time range and width. **`$__rate_interval`** (Grafana 7.2 and later) is meant for `rate()` windows: it is the larger of `$__interval` plus one scrape interval and four times the scrape interval, so the window always holds enough samples. Set the data source's scrape interval setting correctly for this to work. `$__range` is the whole selected time range, useful for "errors in the selected period" stat panels with `increase(x[$__range])`.

### Repeating panels and rows

A panel or row can **repeat** for each selected value of a multi-value variable. Repeat a "Service health" row by `service` and choosing three services gives three identical rows, each with `$service` bound to one of them. It is a quick way to compare services side by side, though more than a dozen repeats make a slow and cluttered board.

### Links carry the context

Dashboard links and panel data links can include variables and the time range (`?var-service=${service}&from=${__from}&to=${__to}`), so clicking from the fleet overview to a service board, or from a panel to Explore, keeps the selection.

```quiz
Q: A panel uses `{service="$service"}`. It works with one service selected but shows "No data" when two are selected. Why?
- [ ] Prometheus cannot filter on two values at once
- [x] Multi-value selections are interpolated as a regex like `(orders|payments)`, which only matches with the `=~` operator
- [ ] Multi-value variables only work with Loki
- [ ] The variable needs to be refreshed on time range change
> With `=`, Prometheus looks for a service literally named `(orders|payments)`, which does not exist. `service=~"$service"` treats the value as an anchored regex and matches both.
```

## Dashboards as Code {#c16-dashboard-as-code}

**Dashboards as code** means keeping dashboard definitions in version control and deploying them automatically, instead of building them by clicking in the UI and hoping nobody breaks them. Every Grafana dashboard is a JSON document (the **JSON model**, visible under Dashboard settings), so it can be generated, reviewed, diffed and rolled back like any other configuration.

### Why click-built dashboards decay

Dashboards built by hand drift. Someone edits a query during an incident and saves it. A metric is renamed in a library upgrade and half the panels go blank, and nobody notices until the next outage. Teams copy a board and change it, so there are six slightly different "orders overview" boards. There is no review, no history beyond Grafana's own version list, and no way to rebuild a lost Grafana instance. Treating dashboards as code fixes each of these: changes go through pull requests, the Git history shows who changed what, and a new environment gets identical boards.

### The building blocks

**The JSON model.** A dashboard has a `uid` (stable identifier used in URLs and links), a `title`, `templating.list` for variables, `panels` with `gridPos`, `targets` and `fieldConfig`, `annotations`, `time` and a `schemaVersion`. Grafana migrates older schema versions when it loads a dashboard, so exports from older versions usually still import. Keep `uid` fixed: links and alert rules refer to it.

**Provisioning.** Grafana can load dashboards from files at startup and keep them in sync. A provider file points at a directory of JSON:

```yaml title="provisioning/dashboards/services.yaml"
apiVersion: 1
providers:
  - name: services
    folder: Services          # Grafana folder the dashboards appear in
    type: file
    allowUiUpdates: false     # UI edits cannot be saved; Git is the source of truth
    options:
      path: /var/lib/grafana/dashboards/services
      foldersFromFilesStructure: false
```

Data sources and alerting resources can be provisioned the same way from YAML. In Kubernetes, the Grafana Helm chart can run a sidecar that loads dashboards from ConfigMaps carrying a label, so each service's Helm chart can ship its own dashboard.

**Generating JSON.** Hand-editing thousands of lines of JSON is error-prone. Teams generate it instead: **Grafonnet** (a Jsonnet library), the **Grafana Foundation SDK** (typed builders in TypeScript, Go, Python, Java and others), or plain scripts like the `redPanels` function in the previous section. A function such as `serviceDashboard('orders')` produces the standard RED and USE rows, so all services share one tested layout and a fix to the p99 query reaches every board in one pull request.

**Applying through an API.** The **Terraform Grafana provider** manages dashboards, folders, data sources, permissions and alert rules as Terraform resources, which suits teams that already run infrastructure that way. Grafana's HTTP API (`POST /api/dashboards/db`) is what all these tools use underneath.

### A workflow that works

1. Engineers prototype in the UI or Explore, then export the JSON or translate it into the generator.
2. The generated JSON is committed. CI checks that it is valid, that every query uses `$__rate_interval` rather than a hard-coded window, and that `uid`s are unique.
3. A pipeline provisions or applies the dashboards to each Grafana instance.
4. UI saves are blocked for provisioned boards (`allowUiUpdates: false`), so a fix during an incident is a quick pull request, or a "Save as" copy in a scratch folder that is deleted later.

The costs are real: a generator is one more tool to learn, and very small teams may not need it. A reasonable middle ground is exporting JSON into Git and provisioning it, without a generator, until there are enough services that consistency becomes a problem.

```quiz
Q: A provisioned dashboard has `allowUiUpdates: false`. During an incident an engineer fixes a broken query in the UI. What happens?
- [ ] Grafana saves the change and writes it back to Git
- [x] The change cannot be saved over the provisioned dashboard; the fix has to go into the source file (or be saved as a separate copy)
- [ ] Grafana deletes the dashboard
- [ ] The next scrape overwrites the query
> Provisioned dashboards are owned by their files. Blocking UI saves keeps Git as the single source of truth, so the next deploy does not silently revert someone's fix, and every change is reviewed.
```

## In real systems

A typical platform team runs Grafana with SSO login, folders per team, and viewer access for most people with editor access only in team folders. Data sources are provisioned: the in-cluster Prometheus for recent data, Mimir or Thanos for long ranges, Loki for logs and Tempo for traces, wired together so that an exemplar on a latency panel opens the trace and a trace opens its logs.

Each service ships a standard dashboard generated from shared code: a RED row with SLO thresholds, a dependencies row, and USE rows for the JVM, Hikari pool and executors, all with deploy annotations from CI. Fleet overview boards use multi-value `service` variables and repeated rows. Expensive panels read recording rules. Grafana itself is monitored, and its alert-delivery failures page someone.

## Trade-offs and alternatives

Grafana's strengths are breadth (one UI over metrics, logs and traces from many backends), flexible visualisation and a large community of ready-made dashboards, such as the JVM (Micrometer) and node_exporter boards on grafana.com. Its costs: dashboard sprawl without ownership, heavy queries that load the data source, and another system to secure. A public Grafana without authentication leaks internal data.

Alternatives include the cloud consoles (CloudWatch dashboards, Azure Monitor workbooks), which need no extra system but only see that cloud; SaaS products such as Datadog and New Relic, where storage and dashboards come together; and Kibana for Elasticsearch-centric log analysis. Prometheus's own UI is for checking queries, not for operations dashboards.

## Common mistakes

- **Averages instead of percentiles.** The mean hides the slow tail that users notice.
- **Hard-coded `[1m]` windows.** At wide zoom levels the step exceeds the window and samples are skipped; at short scrape intervals `[1m]` is fine but at 30 s it is too small. Use `$__rate_interval`.
- **`=` with a multi-value variable.** Use `=~`.
- **Error counts instead of error ratios.** A count grows with traffic and cannot be compared to an SLO.
- **Copy-and-edit dashboards.** They drift. Generate them from shared code.
- **A 30-day default range with 5-second refresh.** It hammers Prometheus during the moment you need it most.
- **Thinking Grafana stores the data.** Deleting a dashboard loses no metrics; losing Prometheus loses all the graphs.

## Interview perspective

**"Prometheus or Grafana: what does each do?"** Prometheus scrapes, stores and evaluates PromQL and rules; Grafana queries it (and other sources) and visualises the results, plus alerting and Explore. Neither replaces the other.

**"Design a dashboard for a payments service."** Lead with customer impact: success rate against the SLO, p99 latency, traffic. Then breakdowns by route and dependency, then USE rows for pools and the JVM, deploy annotations and links to logs, traces and the runbook. Mention variables for environment and service, and recording rules behind heavy panels.

**"How do you keep 80 services' dashboards consistent?"** Generate them from a shared library (Grafonnet, the Foundation SDK or Terraform), keep them in Git, provision them, block UI edits, and review changes.

## Practice

1. Sketch the five rows of an incident dashboard for a Kafka consumer service. What are its RED signals, given that it has no HTTP requests?
2. Write the variable definitions for `env`, `namespace` and `service` so that each filters the next, and one panel query that uses all three.
3. Extend `redPanels` to add a USE row for the Hikari pool (active/max, pending, timeouts).
4. A board uses `rate(x[1m])` and shows gaps at a 7-day range. Explain why and fix it.
5. Write a provisioning file that loads dashboards from a `dashboards/payments` directory into a "Payments" folder.

> [!HINT] Hint for exercise 1
> For a consumer, Rate is records processed per second, Errors is failed or dead-lettered records as a ratio, and Duration is processing time per record, with consumer lag as the key saturation signal.

## Quick revision {#quick-revision}

- Grafana stores dashboards, users, data source definitions and alert rules; metric data stays in Prometheus or other sources and is queried on every refresh.
- Panel = queries + transformations + visualisation + field config (units, thresholds). Annotations mark deploys; Explore is for ad-hoc queries; data links jump to logs and traces.
- Incident boards: impact first (success rate vs SLO, p99, traffic), then breakdowns, dependencies, resources, context. Ratios and percentiles, units and SLO thresholds, few panels, short default range.
- RED (Rate, Errors, Duration) for request-driven services; USE (Utilization, Saturation, Errors) for resources; saturation (queues, pending) explains most latency.
- Variables: query (`label_values`), custom, interval, data source, text box, constant, ad hoc. Chain them; multi-value needs `=~`; custom all value `.*`; `$__rate_interval` for `rate()` windows; repeat rows per value.
- Dashboards as code: JSON model with stable `uid`, file provisioning (`allowUiUpdates: false`), generation (Grafonnet, Foundation SDK, scripts), Terraform provider, review in Git.

## Key takeaways {#key-takeaways}

- Grafana visualises and alerts on data it does not store; dashboard speed depends on the queries behind it.
- Design boards for the paged engineer: customer impact first, then where, then why.
- RED rows for services and USE rows for resources give every board the same readable shape.
- Variables let one dashboard serve every service and environment; use regex matchers and `$__rate_interval`.
- Dashboards kept in Git and generated from shared code stay consistent, reviewed and recoverable.
