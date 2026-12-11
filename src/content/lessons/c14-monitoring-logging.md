---
summary: A delivery pipeline is only finished when you can see what the release is doing in production. You will learn how teams install Prometheus and Grafana on Kubernetes with Helm, how to choose between monitoring and logging services, how the four golden signals decide whether a deploy continues or rolls back, and how incident communication works in chat.
difficulty: intermediate
minutes: 50
objectives:
  - Install a Prometheus and Grafana stack on Kubernetes with Helm and make it scrape a Spring Boot service
  - Compare self-hosted and managed monitoring and logging services and choose one for a given team
  - Explain the four golden signals and write PromQL queries that gate a canary or rollback
  - Design an incident communication flow with ChatOps roles, channels and status updates
  - Debug common mistakes such as unscraped targets, missing histograms and noisy alerts
---

## Introduction

A green pipeline tells you the build compiled, the tests passed and the new image is running. It does not tell you whether customers can still check out. A release can pass every test and still double the response time of one endpoint, leak memory over six hours, or fail only for requests that carry a header your tests never sent. The last stage of continuous delivery is therefore not "deploy" but "**observe**": watch the running system, compare it with the version before, and act when it gets worse.

This lesson covers the delivery side of that work. The deeper theory of metrics, logs and traces lives in the observability module ([[c16-prometheus]], [[c16-grafana]], [[c16-structured-logging]]); here the question is practical: how does a DevOps team install monitoring next to its services, which hosted products might replace that installation, which numbers should a pipeline look at before promoting a release, and how do people talk to each other when those numbers go bad.

Two words recur. **Monitoring** means collecting known measurements (request rate, error count, memory) and alerting when they cross limits you chose in advance. **Logging** means recording individual events — "order 812 failed: card declined" — so a person can reconstruct what happened. Metrics answer "is something wrong and how much"; logs answer "what exactly happened to this request". A delivery team needs both.

## Before you start

- [[c14-kubernetes]] — Pods, Deployments, Services and namespaces; the monitoring stack runs as ordinary Kubernetes workloads.
- [[c14-cicd]] — pipeline stages, because golden-signal checks become a stage after deploy.
- [[c16-metrics]] — counters, gauges and histograms, at the level of "what is a time series".
- Basic Spring Boot Actuator knowledge helps for the example service; it is explained where used.

## The intuition

Think of a release as a new driver taking over a delivery van. Tests are the driving exam: necessary, but they happen in a car park. Monitoring is the van's dashboard on the real road — speed, fuel, engine temperature — and an alert is the warning light. Logs are the trip recorder you read after something odd happened. Incident communication is the radio call to dispatch: one clear voice saying what is wrong, who is fixing it, and when the next update comes.

The analogy stops at one point: a van has one driver, but a service has hundreds of copies and thousands of simultaneous trips. That is why monitoring works with **aggregates** (rates, percentiles across all copies) rather than with one reading, and why logs must be searchable centrally rather than read on one machine.

## Prometheus & Grafana with Helm {#c14-prometheus-grafana-helm}

**Prometheus** is an open-source monitoring system that periodically **scrapes** (fetches over HTTP) a metrics page from each target, stores the numbers as time series, evaluates alert rules, and answers queries written in **PromQL**. **Grafana** is a dashboard tool that sends queries to data sources such as Prometheus and draws the results. **Helm** is the package manager for Kubernetes: a **chart** is a bundle of templated Kubernetes manifests, and installing it with your own values creates a **release**.

Installing Prometheus by hand on Kubernetes means writing a Deployment or StatefulSet, a ConfigMap with scrape configuration, RBAC rules so it may list Pods, a Service, persistent storage, then the same again for Grafana, Alertmanager and the exporters that expose node and cluster metrics. The community chart **kube-prometheus-stack** packages all of that.

### What the chart installs

| Component | Job |
|---|---|
| Prometheus Operator | Watches custom resources (`ServiceMonitor`, `PodMonitor`, `PrometheusRule`) and turns them into Prometheus configuration |
| Prometheus | Scrapes targets, stores series, evaluates rules |
| Alertmanager | Receives firing alerts, groups and silences them, sends them to Slack, email or a pager |
| Grafana | Dashboards, pre-loaded with Kubernetes dashboards |
| node-exporter | A DaemonSet exposing per-node CPU, memory, disk and network |
| kube-state-metrics | Exposes the state of Kubernetes objects: desired vs available replicas, Pod restarts |

The **operator pattern** is the important idea. Instead of editing one large `prometheus.yml`, each team ships a small `ServiceMonitor` object next to its own Deployment, and the operator regenerates the scrape configuration. Monitoring becomes part of the application's manifests and goes through the same review and pipeline.

### Installing it

```bash title="install-monitoring.sh"
helm repo add prometheus-community https://prometheus-community.github.io/helm-charts
helm repo update

# A dedicated namespace keeps monitoring separate from application workloads.
helm install monitoring prometheus-community/kube-prometheus-stack \
  --namespace monitoring --create-namespace \
  --values monitoring-values.yaml

kubectl get pods -n monitoring
```

The release name (`monitoring`) matters later: object names and, by default, a selector label are derived from it. A small values file overrides what you need and leaves the rest at chart defaults:

```yaml title="monitoring-values.yaml"
prometheus:
  prometheusSpec:
    retention: 15d          # how long raw samples are kept on disk
    storageSpec:            # without this, data is lost when the Pod restarts
      volumeClaimTemplate:
        spec:
          resources:
            requests:
              storage: 50Gi
grafana:
  admin:
    existingSecret: grafana-admin   # never commit the admin password in values
```

Pin the chart version (`--version`) in a real pipeline. Charts change defaults between major versions, and an unpinned `helm upgrade` can silently change your monitoring at the moment you need it most. Treat the values file like any other infrastructure code: review it, store it in Git, apply it from CI.

### Making Prometheus scrape your service

A Spring Boot 3 service exposes Prometheus-format metrics when it has the `micrometer-registry-prometheus` dependency and the endpoint is exposed:

```properties title="application.properties"
management.endpoints.web.exposure.include=health,prometheus
# Publish histogram buckets so Prometheus can compute percentiles across Pods.
management.metrics.distribution.percentiles-histogram.http.server.requests=true
```

The service now answers `GET /actuator/prometheus` with lines such as `http_server_requests_seconds_count{method="GET",status="200",uri="/orders",...} 1532`. To tell the operator about it, add a `ServiceMonitor` that selects the application's Kubernetes Service by label and names the port:

```yaml title="orders-servicemonitor.yaml"
apiVersion: monitoring.coreos.com/v1
kind: ServiceMonitor
metadata:
  name: orders
  namespace: shop
  labels:
    release: monitoring      # the chart's Prometheus selects monitors with this label
spec:
  selector:
    matchLabels:
      app: orders            # must match the labels on the orders Service
  endpoints:
    - port: http             # the *name* of the port in the Service, not a number
      path: /actuator/prometheus
      interval: 30s
```

Three links must all hold, and each is a classic failure: the `ServiceMonitor` must carry the label the Prometheus instance selects on (with chart defaults, `release: <release name>`); its `selector` must match the Service's labels; and `port` must be the Service port's name. When any link breaks, nothing errors — the target is missing. Check under **Status → Targets** in the Prometheus UI (`kubectl port-forward -n monitoring svc/monitoring-kube-prometheus-prometheus 9090`), which lists every target with its last scrape result.

```mermaid title="How a ServiceMonitor becomes a scrape"
flowchart LR
  SM["ServiceMonitor (label release=monitoring)"] --> OP[Prometheus Operator]
  OP --> CFG["generated scrape config"]
  CFG --> P[Prometheus]
  P -- "GET /actuator/prometheus every 30s" --> POD["orders Pods (via Service endpoints)"]
  G[Grafana] -- PromQL --> P
  P -- firing alerts --> AM[Alertmanager]
  AM --> S["Slack / pager"]
```

### Alerts and dashboards as code

Alert rules ship as `PrometheusRule` objects, again labelled so the operator picks them up. Grafana dashboards can be provisioned from ConfigMaps (the chart's Grafana sidecar loads ConfigMaps carrying the label `grafana_dashboard: "1"` by default). Keeping both in Git means a rollback of the application also rolls back its alerts, and a new environment gets identical monitoring on day one — see [[c16-dashboard-as-code]].

Logging is not in this chart. Teams usually add a log collector (Fluent Bit or the OpenTelemetry Collector as a DaemonSet) and a store such as Grafana Loki or OpenSearch, so logs appear beside metrics in Grafana.

## Monitoring & Logging Services Overview {#c14-monitoring-services}

The monitoring and logging market splits along one decision: **run it yourself** or **pay someone to run it**. Both options collect the same kinds of data — metrics, logs, traces — and differ in who carries the operational burden and how the bill grows.

### Self-hosted, open source

The Prometheus and Grafana stack above is the reference self-hosted choice for metrics. For logs, the common combinations are the **ELK stack** (Elasticsearch, Logstash, Kibana) or its open-source fork **OpenSearch** with OpenSearch Dashboards, which index the full text of every log line and therefore search quickly but need a lot of disk and memory; and **Grafana Loki**, which indexes only labels (service, namespace, level) and stores the log text compressed, which is cheaper but makes free-text search slower. **Jaeger** and **Grafana Tempo** store traces. Shippers such as **Fluent Bit**, **Vector** and the **OpenTelemetry Collector** read container logs from each node and forward them.

Self-hosting gives you control over data location and no per-gigabyte vendor bill, but someone must upgrade it, size its storage, back it up and keep it available — and the monitoring system has to stay up precisely when the rest of the cluster is in trouble.

### Managed and SaaS

Cloud providers offer built-in services: **Amazon CloudWatch** (metrics, logs, alarms; see [[c15-cloudwatch]]), Amazon Managed Service for Prometheus and Amazon Managed Grafana, Google Cloud Monitoring and Logging, Azure Monitor. Commercial platforms — **Datadog**, **New Relic**, **Dynatrace**, **Splunk**, **Grafana Cloud**, **Honeycomb** — offer agents, dashboards, alerting and correlation across metrics, logs and traces in one product.

Managed services remove the operating work and often add features that are hard to build (anomaly detection, long retention, polished correlation). The cost is the bill, which usually scales with hosts, ingested gigabytes of logs and the number of distinct metric series, so an innocent change — logging every request body, or adding a `userId` label — can multiply it ([[c16-cardinality-cost]], [[c16-log-volume-cost]]).

### Choosing

| Question | Points toward self-hosted | Points toward managed |
|---|---|---|
| Who operates it? | A platform team with time to run stateful systems | A small team that should ship product |
| Data rules | Data must stay in your network or region | Vendor meets your compliance needs |
| Cost shape | Large, steady volume; engineers cheaper than licences | Small or spiky volume; licences cheaper than engineers |
| Lock-in | Want portable tooling | Accept vendor agents and query language |

A practical way to keep options open is to instrument with vendor-neutral standards: Micrometer or **OpenTelemetry** in the application, Prometheus exposition format for metrics, JSON-structured logs. Then switching backends changes the collector configuration, not every service ([[c16-otel]]).

## Golden Signals in Deploy Pipelines {#c14-golden-signals-devops}

The **four golden signals**, popularised by Google's *Site Reliability Engineering* book, are the minimum set of measurements for a user-facing service:

- **Latency** — how long requests take. Track successful and failed requests separately: a fast error is not good latency.
- **Traffic** — how much demand arrives, such as requests per second.
- **Errors** — the rate of failing requests, explicit (HTTP 5xx) or implicit (a 200 with the wrong content).
- **Saturation** — how full the service is: CPU, memory, thread pools, connection pools, queue depth.

They are covered in depth in [[c16-use-red-golden]]. This section is about using them as a **release gate**: after a deploy, the pipeline asks Prometheus whether the new version is healthy, and continues or rolls back based on the answer.

### Why tests are not enough

Tests run against a known set of inputs. Production traffic contains inputs nobody predicted, data volumes that do not exist in a test database, and interactions with other services' current versions. A **progressive delivery** strategy limits the damage: send a small share of traffic to the new version (a **canary**), compare its signals with the stable version, and widen the share only while the comparison stays good.

### The queries

With the Spring Boot metrics from the previous section, error ratio over the last five minutes for one version is:

```promql
sum(rate(http_server_requests_seconds_count{app="orders", version="v2", status=~"5.."}[5m]))
/
sum(rate(http_server_requests_seconds_count{app="orders", version="v2"}[5m]))
```

`rate(...[5m])` turns an ever-growing counter into per-second increase over five minutes; summing across Pods gives the whole version; dividing errors by all requests gives a ratio between 0 and 1. The `app` and `version` labels are assumptions: they exist only if your scrape configuration copies them from Pod labels (a `podTargetLabels` entry on the `ServiceMonitor` does this).

The 99th percentile latency uses the histogram buckets enabled earlier:

```promql
histogram_quantile(0.99,
  sum by (le) (rate(http_server_requests_seconds_bucket{app="orders", version="v2"}[5m])))
```

Without `percentiles-histogram`, there are no `_bucket` series and this query returns nothing. Averages are not a substitute: an average can stay flat while one request in fifty becomes ten times slower ([[c16-avg-lies]]).

### Wiring the gate

```mermaid title="Canary release gated by golden signals"
flowchart TD
  D["Deploy v2 to 10% of traffic"] --> W["Wait 10 minutes"]
  W --> Q{"v2 errors and p99 within limits of v1?"}
  Q -- yes --> P["Promote to 50%, then 100%"]
  Q -- no --> R["Roll back to v1 and alert the team"]
```

Tools automate this loop. **Argo Rollouts** uses an `AnalysisTemplate` that runs a Prometheus query and a success condition; **Flagger** does the same with a `Canary` resource; Spinnaker's Kayenta compares canary and baseline statistically. In a plain CI pipeline, a step can call the Prometheus HTTP API (`/api/v1/query`) and fail the job if the result crosses a threshold.

Some rules make the gate trustworthy. Compare the canary to the current version measured over the same window, not to a fixed number, so normal daily changes do not cause false failures. Require **enough traffic** before judging — ten requests with one error is a 10% error rate that means nothing. Check saturation too: a version that leaks memory passes a ten-minute error check and fails at hour six, so long-running gates or post-deploy alerts on memory growth matter. Finally, mark deploys on dashboards (Grafana annotations) so anyone looking at a spike sees "v2 deployed at 14:02" on the same graph.

## Incident Comms (ChatOps Patterns) {#c14-incident-comms}

An **incident** is an unplanned event that degrades or interrupts a service for users. When one happens, most of the lost time is usually not spent typing the fix; it is spent finding the right people, working out who is doing what, and answering "any update?" messages. **Incident communication** is the set of habits that removes that waste, and **ChatOps** is the practice of running operational work — alerts, commands, decisions — inside a shared chat tool such as Slack or Microsoft Teams, so the conversation and the actions live in one visible timeline.

### From alert to channel

Alertmanager (or a paging service such as PagerDuty or Opsgenie) sends an alert to the on-call engineer. A good alert message already carries the context: which service, which signal, current value, a dashboard link and a **runbook** link explaining first steps ([[c16-runbook-links]]). The on-call engineer acknowledges it — so the escalation stops — and, if it is real, declares an incident. Many teams use a chat bot command for this, which creates a dedicated channel such as `#inc-2026-12-11-checkout-errors`, posts the alert, and invites the right people.

A dedicated channel keeps the incident's discussion out of general team chat and produces a timestamped record for the review afterwards.

### Roles

Even a small incident benefits from naming roles explicitly:

| Role | Responsibility |
|---|---|
| **Incident commander** | Coordinates, decides, assigns tasks; does not debug |
| Technical lead / responders | Investigate and apply fixes |
| **Communications lead** | Posts updates to stakeholders and the status page |
| Scribe (optional) | Records decisions and timestamps |

The commander not touching the keyboard is deliberate: someone must keep the overall picture while everyone else is deep in logs. In a two-person incident one person may hold several roles, but saying so out loud ("I'm IC and comms") still prevents two people assuming the other is talking to customers.

### Updates that work

A useful update states **impact, current status, next step and time of next update**: "Checkout failing for about 20% of users since 14:05. Cause narrowed to release v2 of orders. Rolling back now. Next update 14:40." Fixed update intervals, even when nothing changed, stop stakeholders from interrupting responders. External users get a shorter, plain-language version on a **status page**.

### ChatOps commands

Bots can run safe, audited actions from the channel: show recent deploys, post a graph, roll back a release, page another team. Because the command and its output appear in the channel, everyone sees what was done and when. Restrict which commands exist and who may run them; a chat command that can delete production is a security problem, not a convenience.

After the incident, a **blameless post-incident review** uses the channel timeline to ask what happened, why the system allowed it, and what changes (alerts, tests, gates) would catch it earlier — see [[c16-post-incident-telemetry]].

## In real systems

A typical Kubernetes team ships each service with its Deployment, Service, `ServiceMonitor`, `PrometheusRule` and dashboard ConfigMap in one Helm chart or Kustomize directory. The cluster runs kube-prometheus-stack installed from a pinned chart version by the platform team's pipeline, plus Fluent Bit sending logs to Loki or a vendor. Releases go through Argo Rollouts with an analysis step on error ratio and p99 latency. Alerts route through Alertmanager to a paging tool, which opens a Slack incident channel. Companies that prefer not to run this replace the bottom half with Datadog, Grafana Cloud or CloudWatch while keeping the same instrumentation.

## Trade-offs and alternatives

Self-hosted Prometheus is a single server per replica with local storage; it scales to large volumes but long retention and global queries need additions such as Thanos or Grafana Mimir ([[c16-prom-ha]]). Automated canary gates catch regressions early but need traffic splitting (a service mesh, an ingress controller that supports weights, or Argo Rollouts) and enough traffic to be statistically meaningful; a low-traffic internal service may be better served by a fast manual rollback. ChatOps speeds up response but chat is not a reliable system of record on its own — decisions should be copied into the incident record.

## Common mistakes

- **Target silently missing.** The `ServiceMonitor` lacks the `release` label, or `port` names a number instead of the port name. Fix: check Status → Targets; compare labels exactly.
- **No persistent storage.** Prometheus loses history on every Pod restart. Fix: set `storageSpec`.
- **Percentiles from averages.** Without histogram buckets, teams graph mean latency and miss tail regressions. Fix: enable percentile histograms and use `histogram_quantile`.
- **Fixed thresholds in canary gates.** A gate of "error rate below 1%" fails every night during a batch job. Fix: compare against the baseline version over the same window.
- **Alerting on causes.** Paging on "CPU above 80%" wakes people for harmless load. Fix: page on user-facing symptoms (errors, latency); show causes on dashboards ([[c16-symptom-vs-cause]]).
- **Everyone debugging, nobody coordinating.** Fix: name an incident commander in the first minutes.

## Interview perspective

**"How would you monitor a new service on Kubernetes?"** Expose metrics (Actuator with Micrometer), add a `ServiceMonitor` so Prometheus discovers it, define alerts on golden signals as `PrometheusRule` objects, ship structured logs to a central store, and keep all of it in Git with the service. Mention persistent storage and chart pinning.

**"How do you know a deploy is safe?"** Progressive delivery: canary, compare error ratio and p99 latency against the baseline, require minimum traffic, roll back automatically on failure. A strong answer notes that saturation problems may appear later and need alerting after the gate.

**"Self-hosted or Datadog?"** No universal answer: weigh team capacity, data rules and how cost scales with volume and cardinality; recommend vendor-neutral instrumentation to keep the choice reversible.

**"Walk me through an incident."** Alert with runbook → acknowledge → declare and open a channel → assign IC and comms → mitigate first (often rollback) → regular updates → blameless review.

```quiz
Q: You applied a ServiceMonitor for your service, but Prometheus shows no target for it. What is the most likely cause?
- [ ] Prometheus needs a restart to read new ServiceMonitors
- [x] The ServiceMonitor's labels or selector do not match what the Prometheus instance and the Service expect
- [ ] Spring Boot only exposes metrics in JSON
- [ ] ServiceMonitors only work in the monitoring namespace
> The operator reconfigures Prometheus automatically, so no restart is needed. A missing target almost always means a broken label link: the monitor lacks the label Prometheus selects on, its selector misses the Service, or the port name is wrong. The `micrometer-registry-prometheus` endpoint uses Prometheus text format, and monitors in other namespaces work when the selectors allow them.
```

```quiz
Q: Why should a canary gate compare the new version with the current version instead of a fixed error threshold?
- [ ] Prometheus cannot evaluate fixed thresholds
- [ ] Fixed thresholds are slower to compute
- [x] Normal conditions change error and latency levels, so a relative comparison over the same window isolates the effect of the release
- [ ] The current version always has zero errors
> Background error rates and latency vary with time of day, batch jobs and dependencies. Measuring both versions over the same window cancels those effects; a fixed number either fails healthy releases on bad days or passes bad ones on good days.
```

```quiz
Q: During an incident, what is the incident commander's main job?
- [ ] Find the root cause personally
- [x] Coordinate people, decisions and communication while others investigate
- [ ] Write the post-incident review during the incident
- [ ] Restart all affected Pods
> If the commander debugs, nobody holds the overall picture: tasks get duplicated and stakeholders go unanswered. Root-cause work belongs to responders, and the review comes afterwards.
```

## Practice

1. Install kube-prometheus-stack in a local cluster (kind or minikube) with a pinned version and persistent storage. Deploy a Spring Boot service and make it appear as an **up** target.
2. Break the setup on purpose three ways — remove the `release` label, change `port` to `8080`, change the Service's labels — and note how each looks in Status → Targets.
3. Write a `PrometheusRule` that fires when the 5xx ratio of `orders` exceeds 5% for 5 minutes, with a runbook annotation.
4. Write the incident update you would post 15 minutes into an outage where search returns empty results for 30% of users.

## Quick revision {#quick-revision}

- Monitoring = known measurements and alerts; logging = individual events for reconstruction.
- kube-prometheus-stack (Helm) installs Prometheus Operator, Prometheus, Alertmanager, Grafana, node-exporter, kube-state-metrics.
- `ServiceMonitor` → operator → scrape config. Needs the Prometheus selector label (default `release: <release>`), a matching Service selector and a named port.
- Pin chart versions, add persistent storage, keep values, rules and dashboards in Git.
- Spring Boot: `micrometer-registry-prometheus`, expose `prometheus`, enable percentile histograms.
- Services: self-hosted (Prometheus, Loki, OpenSearch, Jaeger/Tempo) vs managed (CloudWatch, Datadog, Grafana Cloud…). Cost grows with volume and cardinality; OpenTelemetry keeps it portable.
- Golden signals: latency, traffic, errors, saturation. Gate canaries on error ratio and p99 relative to baseline, with minimum traffic.
- Incidents: alert with runbook, dedicated channel, IC + comms roles, updates with impact/status/next step/next time, blameless review.

## Key takeaways {#key-takeaways}

- A deploy is not done until production signals confirm it is healthy.
- Helm and the Prometheus Operator turn monitoring into versioned manifests shipped with each service.
- Most "no data" problems are label mismatches, not broken software.
- Hosted or self-run is a trade between engineer time and a volume-based bill; vendor-neutral instrumentation keeps it reversible.
- Golden-signal checks against a baseline let a pipeline roll back bad releases before most users notice.
- Clear roles and scheduled updates shorten incidents more than faster typing does.
