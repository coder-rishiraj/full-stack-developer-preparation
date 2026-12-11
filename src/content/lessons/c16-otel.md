---
summary: OpenTelemetry is the vendor-neutral standard for producing traces, metrics and logs — an API, SDKs, auto-instrumentation, a wire protocol and a Collector. You will learn how its pieces fit together, when to use the Java agent versus the SDK, how to run a Collector pipeline, how exporters keep you independent of any vendor, and why semantic conventions matter.
difficulty: intermediate
minutes: 50
objectives:
  - Explain what OpenTelemetry standardises and what it deliberately does not provide
  - Compare the three signals and how they share context and resource attributes
  - Choose between the Java agent, Spring Boot's Micrometer integration and manual SDK spans
  - Design an OpenTelemetry Collector pipeline with receivers, processors and exporters
  - Apply semantic conventions so telemetry from different services and libraries can be queried together
---

## Introduction

Before OpenTelemetry, instrumenting a service meant choosing a vendor first. A Datadog agent produced Datadog traces; Zipkin's Brave library produced Zipkin spans; the Prometheus client produced Prometheus metrics. Each had its own API in your code, its own header format between services and its own attribute names. Switching vendors meant re-instrumenting every service, and two services instrumented with different libraries could not join one trace.

**OpenTelemetry** (OTel) removes that coupling. It is an open-source project of the Cloud Native Computing Foundation (CNCF), formed in 2019 by merging OpenTracing and OpenCensus, that defines one standard way to **produce, process and transmit** telemetry: a language API, SDK implementations, automatic instrumentation for common libraries, a wire protocol called **OTLP** (OpenTelemetry Protocol), a standalone pipeline called the **Collector**, and a dictionary of attribute names called **semantic conventions**. You instrument once; where the data goes is configuration.

What OpenTelemetry does *not* do is just as important: it is **not a backend**. It does not store traces, draw dashboards or fire alerts. Jaeger, Tempo, Prometheus, Grafana, Datadog, Honeycomb and many others do that, and all of them accept OTel data. This lesson explains the pieces in the order data flows through them: the signals, how applications produce them, the Collector, exporters, and the naming conventions that make it all queryable.

## Before you start

- **Distributed tracing** — spans, traces, sampling. See [[c16-tracing]].
- **Context propagation** — `traceparent` and baggage. See [[c16-correlation-ids]].
- **Metrics basics** — counters, gauges, histograms. See [[c16-metrics]] and [[c16-counters-gauges]].
- **Spring Boot Actuator and Micrometer** — Spring's own metrics and observation API. See [[c6-actuator]] and [[c16-micrometer]].

## The intuition

Think of electrical plugs. Before standards, every appliance maker could choose its own plug, and you would need a different socket for each. A standard socket means any appliance works in any house, and any power company can supply any house. OpenTelemetry is the standard socket between *code that produces telemetry* (your app, Spring, JDBC drivers, Kafka clients) and *systems that consume it* (backends). Library authors instrument against the OTel API once; you plug that into whichever backend you buy.

The analogy has a limit: plugs are fixed, but OTel keeps evolving. Some parts are stable and safe to depend on (the tracing API, OTLP, the HTTP conventions); others are still changing. Check the stability status of the specific component you use.

## The architecture at a glance

```mermaid title="Where each OpenTelemetry piece sits"
flowchart LR
  subgraph App["Application process"]
    L["Libraries: Spring, JDBC, Kafka"] --> API["OTel API"]
    C["Your code"] --> API
    API --> SDK["OTel SDK: sampler, processors, exporter"]
  end
  SDK -- "OTLP" --> COL["OTel Collector"]
  COL --> J["Jaeger or Tempo"]
  COL --> P["Prometheus"]
  COL --> V["Vendor backend"]
```

The **API** is a thin set of interfaces (`Tracer`, `Meter`, `Logger`, `Context`, propagators). Libraries depend only on the API; if no SDK is installed, every call is a cheap no-op, which is why it is safe for a library to instrument itself. The **SDK** is the implementation you install in your application: it decides what to sample, batches data, adds resource attributes and exports. The **Collector** is a separate process that receives, transforms and routes data. **Exporters** speak a backend's protocol, either in the SDK or in the Collector.

## OTel Signals: Logs, Metrics, Traces {#c16-otel-signals}

A **signal** in OpenTelemetry is one category of telemetry with its own data model, API and SDK. There are three stable signals — traces, metrics and logs — and a fourth, profiles, under development. What makes them more than three separate libraries is that they share two things: **context** and **resource**.

### Traces

Traces model requests as spans with parents, attributes, events, links and status, exactly as taught in [[c16-spans-traces]]. The tracing API was the first part of OTel to be declared stable, and it is the most widely adopted. Each span is produced through a `Tracer`, obtained from a `TracerProvider` and named after the instrumentation library (for example `io.opentelemetry.spring-webmvc-6.0`), so you can tell which library produced which span.

### Metrics

Metrics are produced through a `Meter` with a small set of **instruments**:

| Instrument | Records | Example |
|---|---|---|
| Counter | Values that only increase | Requests served, bytes sent |
| UpDownCounter | Values that go up and down, reported as changes | Items in a queue, active connections |
| Histogram | Distribution of values | Request duration, payload size |
| Gauge (and observable variants) | A current value read at collection time | CPU usage, heap used |

The SDK **aggregates** in memory — a counter becomes a running sum, a histogram becomes bucket counts — and exports aggregated points periodically (every 60 seconds by default for the periodic reader in the Java SDK), not one record per call. That is why metrics are cheap and complete while traces are sampled. Two OTel concepts matter when you meet Prometheus: **temporality** (cumulative totals since start, which Prometheus expects, versus delta values per interval, which some vendors prefer) and **exponential histograms**, which pick bucket boundaries automatically at a chosen resolution and give better percentile estimates than hand-picked buckets ([[c16-histograms-summaries]]).

### Logs

Logs are different by design. OpenTelemetry did not invent a new logging API for applications to call; Java developers keep using SLF4J with Logback or Log4j 2. Instead OTel defines a **log data model** and a **bridge**: an appender (installed by the Java agent, or added manually) that converts each log event into an OTel log record. The record gets the current trace ID and span ID automatically, plus the same resource attributes as the traces and metrics. That gives every log line a reliable link to its trace, which is the join described in [[c16-log-metric-trace-join]]. Exporting logs through OTel is optional; many teams keep writing JSON logs to stdout for a log shipper and only make sure the trace ID is in them.

### What ties the signals together

**Context** is the in-process carrier of the current span (and baggage). When a log is written or a histogram exemplar is recorded while a span is current, the SDK can attach that span's trace ID. **Resource** is the set of attributes describing the entity producing telemetry: `service.name`, `service.version`, `deployment.environment.name`, `host.name`, `k8s.pod.name`, `cloud.region`. It is attached once to everything a process emits. Because all three signals carry the same resource, a backend can show the traces, metrics and logs of `service.name = checkout` in pod `checkout-7d9f` side by side.

> [!IMPORTANT] Set `service.name`
> Without it the SDK reports `unknown_service:java`, and every service lands in one bucket in your backend. Set it with the `OTEL_SERVICE_NAME` environment variable or, in Spring Boot, with `spring.application.name`, which the Boot integration uses as the service name.

## SDK vs Auto-Instrumentation {#c16-otel-sdk-auto}

**Instrumentation** is the code that creates spans, metrics and logs. OpenTelemetry offers two ways to get it into a Java service, and most real services use a combination: **auto-instrumentation**, where a Java agent or framework integration instruments common libraries without you writing telemetry code, and **manual instrumentation**, where you call the API yourself for business operations the libraries cannot know about.

### The Java agent

The **OpenTelemetry Java agent** is a JAR you attach at startup:

```bash
java -javaagent:/opt/otel/opentelemetry-javaagent.jar \
     -jar checkout.jar
```

configured through environment variables (or matching system properties):

```bash
OTEL_SERVICE_NAME=checkout
OTEL_EXPORTER_OTLP_ENDPOINT=http://otel-collector:4318
OTEL_TRACES_SAMPLER=parentbased_traceidratio
OTEL_TRACES_SAMPLER_ARG=0.1
OTEL_RESOURCE_ATTRIBUTES=service.version=2.14.0,deployment.environment.name=prod
```

The agent uses the JVM's instrumentation interface to **rewrite bytecode** as classes load ([[c2-bytecode]]): it inserts span creation and context propagation into well-known libraries — servlet containers, Spring MVC and WebFlux, JDBC, `java.net.http.HttpClient`, Apache and OkHttp clients, Kafka, RabbitMQ, Redis clients, gRPC, executors and well over a hundred more. It also bridges Logback and Log4j to OTel logs and exports JVM metrics. Since agent 2.0 the default OTLP protocol is HTTP/protobuf on port 4318; port 4317 is gRPC.

The agent's strengths are coverage without code changes and consistent semantic conventions across services written by different teams. Its costs are some startup time (classes are transformed while loading), a little per-call overhead, the occasional surprise when it instruments something you did not expect, and an extra artefact to version alongside your app. It does not work in GraalVM native images, where bytecode is not rewritten at runtime.

### Spring Boot 3 and Micrometer

Spring Boot 3 takes another route. Spring's own code is instrumented with Micrometer's **Observation** API, and Micrometer Tracing turns observations into spans through a **bridge**. Adding `micrometer-tracing-bridge-otel` plus an OTLP exporter (`io.opentelemetry:opentelemetry-exporter-otlp`) makes Spring MVC, WebFlux, the auto-configured `RestClient`/`WebClient`/`RestTemplate` builders, Spring Kafka (with observation enabled) and others produce OpenTelemetry spans, exported over OTLP:

```yaml title="application.yml"
spring:
  application:
    name: checkout-api          # becomes service.name
management:
  tracing:
    sampling:
      probability: 0.1          # head sampling; default is 0.1
  otlp:
    tracing:
      endpoint: http://otel-collector:4318/v1/traces
  opentelemetry:
    resource-attributes:
      deployment.environment.name: prod
```

The `management.otlp.tracing.endpoint` property exists from Spring Boot 3.1 and `management.opentelemetry.resource-attributes` from 3.2; check the version you run, because these properties have moved between releases. This approach works in native images and keeps everything inside Spring's configuration, but it covers only what Spring and Micrometer instrument. A JDBC driver call, for instance, needs an extra library (such as `datasource-micrometer`) to produce spans. Metrics in this setup usually stay in Micrometer and are exported with the Micrometer OTLP or Prometheus registry.

Choose one approach per service. Running the Java agent *and* the Micrometer bridge both instrumenting Spring MVC gives **duplicate spans** for every request.

### Manual spans with the SDK API

Neither approach knows that "price the cart" or "reserve inventory" are meaningful steps in your domain, or that `customer.tier` is the attribute that explains your outliers. For that you write manual instrumentation against the API — `tracer.spanBuilder(...)`, `span.setAttribute(...)`, `meter.counterBuilder(...)` — as shown in [[c16-span-attributes]]. With the agent, inject `GlobalOpenTelemetry` or use the `@WithSpan` annotation (from `opentelemetry-instrumentation-annotations`) on methods; with Micrometer, use `Observation.createNotStarted(...)` or `@Observed`.

| | Java agent | Spring Boot + Micrometer bridge | Manual SDK/API |
|---|---|---|---|
| Code changes | None | Dependencies and config | Code at each operation |
| Coverage | Broad: many libraries | Spring-instrumented components | Exactly what you write |
| Native image | No | Yes | Yes |
| Best for | Fast, uniform coverage across many services | Spring-centric teams, native images | Business operations and attributes |

### What the SDK does with a span: the batch processor

Whichever way spans are created, the SDK's **batch span processor** decides how they leave the process. Exporting each span synchronously on the request thread would add a network round-trip to every request, so the processor queues ended spans in memory and a background thread exports them in batches. The Java SDK defaults are a queue of 2,048 spans, batches of up to 512, and an export every 5 seconds. When the queue is full, new spans are **dropped** rather than blocking the request. The program below simulates an application ending 1,000 spans per tick while the exporter only manages one 512-span batch per tick, for example because the Collector is slow.

```java title="BatchQueue.java"
import java.util.ArrayDeque;

public class BatchQueue {
    static final int MAX_QUEUE = 2048;   // Java SDK default maxQueueSize
    static final int MAX_BATCH = 512;    // Java SDK default maxExportBatchSize

    public static void main(String[] args) {
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        int dropped = 0, exported = 0, next = 0;
        // Each tick: the app ends 1,000 spans; the exporter manages one batch.
        for (int tick = 1; tick <= 5; tick++) {
            for (int i = 0; i < 1000; i++) {
                if (queue.size() < MAX_QUEUE) queue.add(next++);
                else { dropped++; next++; }   // never block the request thread
            }
            for (int i = 0; i < MAX_BATCH && !queue.isEmpty(); i++) {
                queue.poll();
                exported++;
            }
            System.out.printf("tick %d: queued %4d  exported %4d  dropped %4d%n",
                tick, queue.size(), exported, dropped);
        }
    }
}
```

```output
tick 1: queued  488  exported  512  dropped    0
tick 2: queued  976  exported 1024  dropped    0
tick 3: queued 1464  exported 1536  dropped    0
tick 4: queued 1536  exported 2048  dropped  416
tick 5: queued 1536  exported 2560  dropped  904
```

For three ticks the queue absorbs the excess. In tick 4 it fills up at 2,048 and the overflow is dropped; from then on almost half of all spans are lost every tick. The application stays fast — that is the design choice — but traces get holes. The lesson for production: watch the SDK's dropped-span metrics, size the queue and batch for your span rate, keep the Collector close and healthy, and shut the SDK down cleanly on exit so the queue is flushed ([[c12-graceful-shutdown]]). The simulation uses ticks instead of real timing; a real processor also exports early whenever a full batch is ready.

## OpenTelemetry Collector {#c16-otel-collector}

The **OpenTelemetry Collector** is a standalone, vendor-neutral process that receives telemetry, processes it and sends it on. Applications export to the Collector over OTLP, and the Collector handles everything that should not live inside every application: retries and buffering to backends, enrichment, filtering, sampling, redaction and routing to one or several destinations.

### Pipelines

The Collector is configured as **pipelines**, one per signal, built from components:

- **Receivers** accept data: `otlp` (gRPC 4317, HTTP 4318), `prometheus` (scrapes Prometheus endpoints), `jaeger`, `zipkin`, `filelog` (tails log files), `hostmetrics`, `kafka`.
- **Processors** transform it, in order: `memory_limiter` (refuse data before running out of memory), `batch`, `k8sattributes` (add pod, namespace, deployment from the Kubernetes API), `resource` and `attributes` (add, rename, delete attributes), `filter` (drop data), `transform` (rules in the OpenTelemetry Transformation Language), `tail_sampling`.
- **Exporters** send it on: `otlp`/`otlphttp` (to any OTLP backend or another Collector), `prometheusremotewrite`, `debug` (print to the Collector's log), vendor exporters, `loadbalancing`.
- **Connectors** join pipelines: they act as an exporter of one pipeline and a receiver of another. `spanmetrics` turns spans into request and duration metrics.
- **Extensions** provide non-pipeline features: `health_check`, `pprof`, authentication.

```yaml title="otel-collector.yaml"
receivers:
  otlp:
    protocols:
      grpc: { endpoint: 0.0.0.0:4317 }
      http: { endpoint: 0.0.0.0:4318 }

processors:
  memory_limiter: { check_interval: 1s, limit_percentage: 80, spike_limit_percentage: 20 }
  k8sattributes: {}
  attributes/scrub:
    actions:
      - { key: http.request.header.authorization, action: delete }
      - { key: user.email, action: delete }
  batch: {}

connectors:
  spanmetrics: {}

exporters:
  otlp/tempo:
    endpoint: tempo:4317
    tls: { insecure: true }
  prometheusremotewrite:
    endpoint: http://prometheus:9090/api/v1/write

service:
  pipelines:
    traces:
      receivers: [otlp]
      processors: [memory_limiter, k8sattributes, attributes/scrub, batch]
      exporters: [otlp/tempo, spanmetrics]
    metrics:
      receivers: [otlp, spanmetrics]
      processors: [memory_limiter, k8sattributes, batch]
      exporters: [prometheusremotewrite]
```

Read it from the `service` section: a component defined above but not listed in a pipeline does nothing. Traces come in over OTLP, are guarded by the memory limiter, enriched with Kubernetes metadata, scrubbed of sensitive attributes and batched, then go to Tempo *and* into the `spanmetrics` connector, which feeds the metrics pipeline. Order matters: `memory_limiter` goes first so it can push back before other processors allocate memory, and `batch` usually goes last. (The Prometheus remote-write receiver must be enabled on the Prometheus side; `tls: insecure` is only acceptable inside a trusted network.)

### Distributions and deployment

The Collector comes in **distributions**: `otelcol` (core components only), `otelcol-contrib` (hundreds of community components), vendor builds (AWS Distro for OpenTelemetry, Grafana Alloy, Splunk and others), or a custom build made with the OpenTelemetry Collector Builder containing exactly the components you need — smaller and with less attack surface.

There are two deployment patterns, often combined:

| Pattern | Where it runs | Good for |
|---|---|---|
| **Agent** | Next to the app: a sidecar, or a DaemonSet with one Collector per node | Fast local export, host metrics, log file tailing, adding node and pod metadata |
| **Gateway** | A central, horizontally scaled service | Tail sampling, central redaction, credentials for backends, routing and fan-out |

```mermaid title="Agent and gateway tiers"
flowchart LR
  A1["App pods"] --> N1["Agent Collector (per node)"]
  A2["App pods"] --> N2["Agent Collector (per node)"]
  N1 --> LB["loadbalancing exporter by trace ID"]
  N2 --> LB
  LB --> G1["Gateway Collector 1: tail_sampling"]
  LB --> G2["Gateway Collector 2: tail_sampling"]
  G1 --> B["Backends"]
  G2 --> B
```

A Collector does not need to run on every pod; that is a common misconception. Small systems can export directly from SDKs to a backend with no Collector. You add Collectors when you want to change backends without redeploying apps, remove sensitive data centrally, sample on the tail, or stop each app holding backend credentials.

The Collector is also a new piece of infrastructure that can fail. If a single gateway is down, SDK queues fill and drop data, as in the simulation above. Run gateways with several replicas behind a load balancer, monitor the Collector's own metrics (accepted, refused and dropped items, exporter queue size), and consider the exporter's persistent queue (`sending_queue` with file storage) where losing telemetry during a backend outage is unacceptable.

## Exporters & Vendors {#c16-otel-exporters}

An **exporter** is the component that sends telemetry out of an SDK or Collector in a particular protocol. Exporters are the point where OpenTelemetry's vendor neutrality becomes concrete: everything before them — instrumentation, context, conventions — is the same for every backend.

### OTLP first

**OTLP** is OpenTelemetry's own protocol, defined with Protocol Buffers and carried over gRPC (port 4317) or HTTP (port 4318, paths `/v1/traces`, `/v1/metrics`, `/v1/logs`, with protobuf or JSON bodies). It carries all three signals with their full data models, it is stable, and nearly every observability vendor and open-source backend now accepts it directly: Jaeger, Tempo, Prometheus (OTLP ingestion, enabled with a feature flag in 2.x), Grafana Cloud, Datadog, Honeycomb, New Relic, Elastic, Dynatrace, Splunk and AWS (via ADOT or native endpoints). The practical rule is: **applications export OTLP, and only OTLP**. Backend-specific formats belong in the Collector.

Choosing gRPC or HTTP is mostly operational. gRPC is efficient with long-lived connections; HTTP is easier through proxies, load balancers and firewalls, and works from browsers. The SDK reads the protocol from `OTEL_EXPORTER_OTLP_PROTOCOL` (`grpc`, `http/protobuf`, `http/json`), and the endpoint from `OTEL_EXPORTER_OTLP_ENDPOINT`.

### Other exporters

Some backends or older systems need their own format: the `prometheus` exporter exposes a scrape endpoint ([[c16-prometheus]] and [[c16-pull-vs-push]]); `prometheusremotewrite` pushes to Prometheus-compatible stores; `zipkin` sends Zipkin JSON; vendor exporters exist in `otelcol-contrib` for systems without OTLP ingestion. The old Jaeger-protocol exporters were removed from the SDKs once Jaeger accepted OTLP natively.

### Vendor neutrality in practice

Because the Collector can **fan out**, one pipeline can send the same spans to two backends. That makes migrations safe: export to the old vendor and the new one in parallel for a few weeks, compare, then remove the old exporter — without touching application code. It also enables split strategies, such as keeping all metrics in self-hosted Prometheus while sending sampled traces to a vendor.

Neutrality has limits worth stating. Vendor features — their query language, dashboards, alerting rules, anomaly detection — are not portable; your dashboards and alerts must be rebuilt when you move. Some vendors' own agents still offer features beyond OTel data (for example continuous profiling or deep runtime analysis). And dual export doubles cost while it lasts. OpenTelemetry makes switching *possible and mostly a configuration change*; it does not make it free.

> [!TIP] Use the debug exporter
> When telemetry is not reaching a backend, add the `debug` exporter (with `verbosity: detailed`) to the pipeline. If spans appear in the Collector's log, the problem is the backend exporter; if they do not, it is between the application and the Collector.

## Semantic Conventions {#c16-otel-semantic-conventions}

**Semantic conventions** are OpenTelemetry's standard names and meanings for attributes, span names, metric names and units. They answer questions like "what is the attribute for the HTTP status code called, and is it a string or an integer?" so that every library, in every language, records the same thing the same way.

### Why they matter

Imagine three services. One records `status=200`, another `http_status="200"`, a third `response.code=200`. A query for "all 5xx responses across services" has to know all three spellings and types, and every new team adds another. Dashboards break whenever a library is swapped. Semantic conventions remove this: an instrumented HTTP server in Java, Go or Python all record `http.response.status_code` as an integer, so one query works everywhere, and backends can build features (service maps, error highlighting, database query views) that rely on the names.

### Common conventions

| Area | Examples |
|---|---|
| Resource | `service.name`, `service.version`, `service.namespace`, `deployment.environment.name`, `host.name`, `k8s.pod.name`, `cloud.region` |
| HTTP | `http.request.method`, `http.route`, `http.response.status_code`, `url.path`, `url.scheme`, `server.address`, `server.port`, `user_agent.original` |
| Database | `db.system` (newer versions `db.system.name`), `db.namespace`, `db.operation.name`, `db.query.text` |
| Messaging | `messaging.system`, `messaging.destination.name`, `messaging.operation.type` |
| Exceptions | `exception.type`, `exception.message`, `exception.stacktrace` |
| Metrics | `http.server.request.duration` (a histogram in seconds), `jvm.memory.used` |

Conventions also say how to **name spans**: an HTTP server span is named with the method and route, `GET /orders/{id}`, never with the raw path. Database spans use the operation and collection, such as `SELECT orders`. Units are specified too: durations in seconds for OTel metrics, which differs from many older millisecond conventions.

### Stability and migrations

Conventions are versioned (v1.20, v1.26, and so on) and have stability levels. The HTTP conventions became stable in v1.23.0 (late 2023), and in the process several names changed: `http.method` became `http.request.method`, `http.status_code` became `http.response.status_code`, and `http.url` was split into `url.*` attributes. Database conventions were stabilised later with further renames, and `deployment.environment` became `deployment.environment.name`. Instrumentation libraries let you emit old, new or both during a migration (in Java the `OTEL_SEMCONV_STABILITY_OPT_IN` setting, for example `http/dup`). When you upgrade the agent or SDK, check the changelog for convention changes, because dashboards and alerts that filter on old names silently go empty. Micrometer-based Spring Boot instrumentation has historically used its own names (such as `http.server.requests`), so mixed estates need mapping in queries or in the Collector's `transform` processor.

### Your own attributes

Conventions cover infrastructure, not your domain. For business attributes, follow the same style: lowercase, dot-separated namespaces, a prefix for your company or domain (`shop.order.item_count`, `shop.customer.tier`), consistent types, and no personal data. Write the list down and share it as a library constant, so `customer.tier` is not also `customerTier` and `tier` in three other services.

## In real systems

A typical platform setup: every Java service runs with either the Java agent or the Spring Boot Micrometer bridge, configured only through environment variables injected by the deployment (service name, version, environment, Collector endpoint). A DaemonSet Collector on each Kubernetes node receives OTLP, tails container logs and adds pod metadata, then forwards to a gateway tier that redacts, tail-samples and exports traces to Tempo or a vendor, metrics to Prometheus-compatible storage, and logs to Loki or Elasticsearch. The platform team owns the Collector configuration as code; application teams own their manual spans and business attributes.

## Trade-offs and alternatives

OpenTelemetry's advantages are vendor neutrality, one consistent model for all three signals, a very large ecosystem of instrumentation and a CNCF-governed standard. Its costs are the Collector as infrastructure to run, a fast-moving project where parts are still maturing and conventions have been renamed, and configuration that can be confusing because it can be set in several places (agent, Spring properties, environment variables).

Alternatives remain reasonable in specific cases. A **vendor's own agent** can be simpler for a team committed to one vendor and wanting its extra features. **AWS X-Ray SDKs** fit small AWS-only systems, though AWS itself now steers users towards OpenTelemetry. The **Prometheus client library** or Micrometer with the Prometheus registry is often all a small service needs for metrics. For a tiny application, Spring Boot Actuator metrics and good logs may be enough to start; adopting OpenTelemetry later is straightforward because it is designed to be added incrementally.

## Common mistakes

- **Missing `service.name`** — everything appears as `unknown_service:java`. Set it in every deployment.
- **Agent plus Micrometer bridge on the same app** — duplicate spans. Choose one instrumentation path.
- **Exporting synchronously or ignoring drops** — use the batch processor and alert on dropped spans.
- **One Collector instance as a single point of failure** — run gateway replicas and monitor the Collector itself.
- **Thinking OTel stores data** — it needs a backend; OTel only produces and transports.
- **100% sampling with no plan** — configure head sampling in SDKs and tail sampling in the gateway ([[c16-trace-sampling]]).
- **Ignoring semantic-convention upgrades** — dashboards filtering on `http.status_code` go empty after an upgrade to stable HTTP conventions.
- **Wrong processor order** — `memory_limiter` must come first in each pipeline.

## Interview perspective

> [!INTERVIEW] "What is OpenTelemetry and why would you adopt it?"
> It is a vendor-neutral standard and toolkit for producing and transporting traces, metrics and logs: API, SDKs, auto-instrumentation, the OTLP protocol, the Collector and semantic conventions. It is not a backend. Adopting it means instrumenting once, keeping the backend choice in Collector configuration, getting consistent attribute names across services and languages, and correlating all three signals through shared context and resource attributes.

Typical follow-ups: describe a Collector pipeline and why `memory_limiter` comes first; agent versus manual instrumentation; why tail sampling needs a gateway with trace-ID routing; what happens when the Collector is down (SDK queues fill and drop); how semantic conventions help and what changed when HTTP conventions became stable; how OTel relates to Prometheus (OTel can expose or remote-write Prometheus metrics; Prometheus can ingest OTLP) and to Jaeger (Jaeger is a backend that ingests OTLP).

## Practice

1. Write a Collector configuration that receives OTLP, deletes any attribute whose key starts with `http.request.header.`, and exports traces to two OTLP backends.
2. Configure a Spring Boot service to export traces over OTLP with `service.version` and environment resource attributes, and sample 100% in a `local` profile.
3. Change `BatchQueue.java` so the exporter handles two batches per tick. Does the queue ever fill? What does that tell you about sizing?
4. Your dashboards filter on `http.status_code`. List the steps to upgrade to stable HTTP conventions without breaking them.

```quiz
Q: A library depends only on the OpenTelemetry API, and the application using it installs no SDK. What happens when the library creates spans?
- [ ] The application fails at startup
- [ ] Spans are written to the console
- [x] The calls are no-ops with negligible cost
- [ ] Spans are buffered until an SDK is installed
> The API is designed so that, without an SDK, every call returns a no-op implementation. That is why libraries can safely depend on the API: users who do not want telemetry pay almost nothing.
```

```quiz
Q: Why should `memory_limiter` be the first processor in a Collector pipeline?
- [ ] It compresses data so later processors work faster
- [x] It can refuse data before other processors allocate memory for it, protecting the Collector from running out of memory
- [ ] The Collector requires processors in alphabetical order
- [ ] It batches data for the exporters
> Processors run in the listed order. If batching or enrichment ran first, they would already have allocated memory for data that the limiter would then refuse. Placing it first lets it push back on receivers early.
```

```quiz
Q: A team attaches the OpenTelemetry Java agent to a Spring Boot 3 service that also uses `micrometer-tracing-bridge-otel`. What is the most likely symptom?
- [ ] No spans at all
- [x] Duplicate server spans for each request
- [ ] Spans without trace IDs
- [ ] Metrics stop being exported
> Both mechanisms instrument Spring MVC independently, so each request produces two server spans. Choose one instrumentation path per service.
```

```quiz
Q: What is the main benefit of semantic conventions?
- [ ] They compress telemetry
- [ ] They encrypt attribute values
- [x] The same concept has the same attribute name and type across libraries, languages and services, so queries and backend features work everywhere
- [ ] They decide which spans to sample
> Without shared names, each team invents its own spellings and one query cannot cover all services. Conventions also let backends build features like service maps that rely on known attributes.
```

## Quick revision {#quick-revision}

- OpenTelemetry = API + SDK + auto-instrumentation + OTLP + Collector + semantic conventions; CNCF; not a backend.
- API without SDK = no-ops; libraries depend on the API, apps install the SDK.
- Signals: traces, metrics (Counter, UpDownCounter, Histogram, Gauge; aggregated in the SDK; cumulative vs delta; exponential histograms), logs (bridge from SLF4J/Logback/Log4j, records carry trace and span IDs). Profiles in development.
- Shared context + shared resource (`service.name`, `service.version`, `deployment.environment.name`, k8s attributes) tie signals together; missing name → `unknown_service:java`.
- Java agent: `-javaagent`, `OTEL_*` env vars, bytecode instrumentation of many libraries, OTLP http/protobuf on 4318 by default since 2.0, not for native images.
- Spring Boot 3: Micrometer Observation + `micrometer-tracing-bridge-otel` + OTLP exporter; `management.tracing.sampling.probability` (default 0.1); `spring.application.name` → service name. Do not combine with the agent.
- Manual spans for business operations; `@WithSpan` or `@Observed`.
- Batch span processor (Java defaults: queue 2,048, batch 512, 5 s) drops when full; flush on shutdown.
- Collector: receivers → processors → exporters per signal; connectors (`spanmetrics`); extensions; `memory_limiter` first, `batch` last; core, contrib, vendor or custom builds; agent and gateway tiers.
- Exporters: OTLP everywhere (gRPC 4317, HTTP 4318); backend-specific formats only in the Collector; fan-out for migrations; dashboards and alerts are not portable.
- Semantic conventions: standard names, types, span names and units; HTTP stable since v1.23 with renames (`http.response.status_code`); opt-in for dual emission.

## Key takeaways {#key-takeaways}

- OpenTelemetry standardises how telemetry is produced and transported, so instrumentation is written once and the backend becomes a configuration choice.
- Traces, metrics and logs are separate signals that share context and resource attributes, which is what makes them joinable.
- Use auto-instrumentation (the Java agent or Spring Boot's Micrometer bridge, not both) for coverage, and manual spans for the business steps only your code understands.
- The Collector is where processing belongs: enrichment, redaction, sampling and routing — but it must be scaled and monitored like any other production service.
- Export OTLP from applications and keep vendor formats and fan-out in the Collector.
- Semantic conventions make telemetry queryable across teams; track their version, because renamed attributes silently break dashboards.
