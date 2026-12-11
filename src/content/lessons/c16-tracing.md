---
summary: Distributed tracing records the path and timing of one request as it crosses services, as a tree of timed spans. You will learn how traces and spans are structured, what to record on a span, how sampling keeps the cost under control, which backends store traces, and how to use a trace to find the slow or failing service.
difficulty: intermediate
minutes: 55
objectives:
  - Explain how a trace, its spans and their parent-child links describe one request across services
  - Choose span kinds, attributes, events and status so a span is useful during an incident
  - Compare head and tail sampling and design a sampling policy that keeps errors and slow requests
  - Compare Jaeger, Zipkin, Grafana Tempo and AWS X-Ray as trace backends
  - Debug a slow or failing request by reading a trace waterfall and following it to the root cause
---

## Introduction

A customer reports that checkout "sometimes takes forever". Your dashboard agrees: the 99th-percentile latency of `POST /checkout` jumped from 300 ms to 900 ms an hour ago. But checkout does not do its work alone. It calls an inventory service, a fraud-scoring service and a payment service; the fraud service queries its own database and calls a third-party API. The metric tells you *that* checkout is slow. It cannot tell you *which* of those seven hops spent the extra 600 ms.

Logs do not answer it either. Each service writes its own log lines, on its own machine, with its own timestamps. Even if you can find the lines for one particular request, you still have to rebuild by hand which call happened inside which, and how long each one took.

**Distributed tracing** answers the question directly. Every service records each piece of work it does for a request as a **span**: a named, timed operation with a start time, a duration and a pointer to the span that caused it. All spans for one request share a **trace ID**, so a tracing backend can collect them from every service and draw them as one tree — usually displayed as a **waterfall**, a timeline with one bar per span. Open the waterfall for a slow checkout and you see at a glance that 700 of the 900 ms are a single `SELECT` in the fraud service's database.

Tracing is the third of the three classic telemetry signals, next to metrics and logs ([[c16-three-pillars]]). Metrics are cheap and tell you *something is wrong*; traces are richer and tell you *where*; logs carry the detailed *why* for one service. This lesson teaches the trace data model, what to record on a span, how to keep tracing affordable with sampling, where traces are stored, and how engineers actually debug with them.

## Before you start

- **Metrics and percentiles** — what p99 latency means and why averages hide slow requests. See [[c16-latency-percentiles]].
- **HTTP basics** — requests, responses, headers and status codes. Tracing context travels in HTTP headers. See [[c4-http]].
- **Logging with context** — how a log line can carry a request ID through MDC. See [[c6-mdc-correlation]].
- **A rough idea of microservices** — one user request fanning out to several services over the network.

You do not need to know OpenTelemetry yet. It is the standard most tracing now uses, and it gets its own lesson in [[c16-otel]]; how trace context crosses process boundaries is covered in depth in [[c16-correlation-ids]].

## The intuition

Think of a parcel tracking page. The parcel has one tracking number. Every depot that handles it adds a row: "arrived at sorting centre, 09:12", "left sorting centre, 11:40", "out for delivery, 07:05". From those rows you can see where the parcel spent its time — and if it is late, which depot held it for two days.

A trace is the same idea for a request. The tracking number is the **trace ID**. Each row is a **span**, except a span has both a start and an end, so it records a duration rather than a single moment. The difference that makes tracing more powerful than parcel tracking is **nesting**: when the checkout service calls the fraud service, the fraud service's work happens *inside* checkout's call. Each span therefore records not only the trace ID but also the ID of its **parent span**, and the spans form a tree rather than a list.

The analogy stops working in one place. A parcel is in one depot at a time; a request is not. Checkout may call inventory and fraud *in parallel*, so two child spans overlap in time. A trace is a tree of intervals, not a sequence of stops, and reading it means asking "which branch of the tree is on the slow path?" rather than "which stop took longest?".

## Traces, Spans & Parent-Child Links {#c16-spans-traces}

A **trace** is the complete record of one request — or, more precisely, one logical operation — as it moves through a distributed system. A **span** is one timed unit of work inside that trace: handling an incoming HTTP request, making an outgoing call, running a database query, publishing a message. The trace is not stored as a separate object. It exists only as the set of spans that carry the same trace ID.

### What a span contains

Every span carries a small fixed set of fields, plus optional data covered in the next section:

| Field | Meaning | Example |
|---|---|---|
| Trace ID | Shared by every span in the trace; 16 bytes, shown as 32 hex characters | `4bf92f3577b34da6a3ce929d0e0e4736` |
| Span ID | Unique to this span; 8 bytes, shown as 16 hex characters | `00f067aa0ba902b7` |
| Parent span ID | The span that caused this one; empty for the **root span** | `a2fb4a1d1a96d312` |
| Name | A low-variety label for the operation | `GET /orders/{id}` |
| Kind | The span's role in a call (below) | `SERVER` |
| Start and end time | Wall-clock timestamps; duration is end minus start | 160 ms → 860 ms |

The ID sizes above are those of the W3C Trace Context standard used by OpenTelemetry. Older systems used other formats — Zipkin's B3 headers allow 64-bit trace IDs, and AWS X-Ray uses its own `1-<time>-<random>` format — but the idea is identical.

The **span name** deserves care. It should describe the *kind* of operation, not the specific instance, so that thousands of spans group together: `GET /orders/{id}` is a good name, `GET /orders/91823` is not. Putting IDs in names creates millions of distinct names, which makes searching and aggregation useless and can overload a backend. Specific values belong in attributes.

### Parent-child links build the tree

When a service starts a span while another span is active, the new span becomes a **child** of the active one: it gets the same trace ID and records the active span's ID as its parent. That one rule builds the whole tree. Within a process, "active span" is tracked by a context object, usually stored per thread. Across a network hop, the caller sends its trace ID and current span ID in a header (the W3C `traceparent` header, taught in [[c16-traceparent-baggage]]); the receiving service reads it and starts its server span as a child of the caller's span.

```mermaid title="One checkout request as a span tree"
flowchart TB
  A["gateway SERVER: GET /checkout (900 ms)"]
  A --> B["checkout SERVER: POST /orders (880 ms)"]
  B --> C["checkout CLIENT: GET inventory (120 ms)"]
  B --> D["checkout CLIENT: POST fraud/score (740 ms)"]
  C --> E["inventory SERVER: GET /stock (110 ms)"]
  D --> F["fraud SERVER: POST /score (720 ms)"]
  F --> G["fraud CLIENT: SELECT risk_rules (700 ms)"]
```

Notice that each network call produces **two spans**: a CLIENT span in the caller and a SERVER span in the callee. They measure different things. The client span runs from "about to send" to "response received", so it includes network time, connection-pool waiting and the callee's queueing. The server span covers only the time the callee spent handling the request. If the client span is 740 ms and its server span is 720 ms, 20 ms went on the network and in queues. If the client span is 740 ms and the server span is 40 ms, the problem is *between* the services — a full connection pool, a slow load balancer, DNS — not inside the callee.

### Span kinds

The **span kind** tells the backend how to interpret a span's place in a call. OpenTelemetry defines five:

| Kind | Used for | Typical parent |
|---|---|---|
| `SERVER` | Handling an incoming synchronous request | A remote `CLIENT` span |
| `CLIENT` | Making an outgoing synchronous request (HTTP, gRPC, database) | A local span |
| `INTERNAL` | Work that does not cross a process boundary | A local span |
| `PRODUCER` | Sending a message to a broker | A local span |
| `CONSUMER` | Receiving or processing a message | A remote `PRODUCER` span, or linked to it |

Backends use kinds to draw **service graphs** — a CLIENT span in service A whose child is a SERVER span in service B means "A calls B" — and to calculate per-dependency latency. A missing CLIENT span (because the outgoing HTTP client was not instrumented) leaves the dependency invisible: the caller's span simply looks slow.

### Self time and the critical path

Two ideas turn a span tree into an answer. A span's **self time** is the part of its duration not covered by its children — time the service spent in its own code. The **critical path** is the chain of spans that actually determined the end-to-end latency; shortening a span that is not on it does not make the request faster. The program below builds the checkout tree from a flat list of spans, as a backend would after collecting them, and prints a text waterfall with each span's self time. The children of each span in this example run one after another, so their durations can be added.

```java title="Waterfall.java"
import java.util.*;

public class Waterfall {
    record Span(String id, String parent, String service, String name,
                int start, int end) {
        int duration() { return end - start; }
    }

    public static void main(String[] args) {
        List<Span> spans = List.of(
            new Span("a1", null, "gateway",   "GET /checkout",      0, 900),
            new Span("b2", "a1", "checkout",  "POST /orders",      10, 890),
            new Span("c3", "b2", "checkout",  "GET inventory",     20, 140),
            new Span("d4", "b2", "checkout",  "POST fraud/score", 140, 880),
            new Span("e5", "d4", "fraud",     "SELECT risk_rules", 160, 860));

        Map<String, List<Span>> children = new HashMap<>();
        for (Span s : spans) {
            if (s.parent() != null) {
                children.computeIfAbsent(s.parent(), k -> new ArrayList<>()).add(s);
            }
        }
        print(spans.get(0), children, 0);
    }

    static void print(Span s, Map<String, List<Span>> children, int depth) {
        List<Span> kids = children.getOrDefault(s.id(), List.of());
        // Self time: time inside this span not covered by any child.
        // Children here run one after another, so their durations add up.
        int childTime = kids.stream().mapToInt(Span::duration).sum();
        int self = s.duration() - childTime;
        int bars = Math.max(1, s.duration() / 50);
        String offset = " ".repeat(s.start() / 50);
        System.out.printf("%-34s %4d ms  self %3d ms  %s%s%n",
            "  ".repeat(depth) + s.service() + ": " + s.name(),
            s.duration(), self, offset, "#".repeat(bars));
        for (Span k : kids) print(k, children, depth + 1);
    }
}
```

```output
gateway: GET /checkout              900 ms  self  20 ms  ##################
  checkout: POST /orders            880 ms  self  20 ms  #################
    checkout: GET inventory         120 ms  self 120 ms  ##
    checkout: POST fraud/score      740 ms  self  40 ms    ##############
      fraud: SELECT risk_rules      700 ms  self 700 ms     ##############
```

The spans arrive as a flat list, exactly as a backend receives them from different services at different times. Grouping by parent ID rebuilds the tree; nothing else is needed. Reading the output, the root span is 900 ms but has only 20 ms of self time, so the gateway itself is not the problem. Following the largest child at each level leads to `SELECT risk_rules` with 700 ms of self time: that query is the critical path. The inventory call is not worth optimising — even making it instant would save at most 120 ms, and only because the calls here are sequential. If checkout had called inventory and fraud in parallel, inventory would be entirely off the critical path, and summing child durations would over-count; real backends compute self time from the union of child intervals for that reason.

### When a request is not a tree: span links

Some work has more than one cause. A consumer that reads a batch of 50 Kafka messages and processes them together has 50 producers, each in its own trace. A span can have only one parent, so the consumer's span instead records **span links**: references to other spans (trace ID plus span ID) that are related but not its parent. A backend shows links as clickable jumps between traces. Links are also used when a long-running job deliberately starts a new trace but wants to point back to the request that scheduled it.

> [!NOTE] Clock skew
> Span timestamps come from each host's own clock. If two machines' clocks disagree by 30 ms, a child span can appear to start before its parent. Backends such as Jaeger adjust for obvious skew when displaying a trace, but durations measured *within* one span on one host are reliable, while comparisons of start times across hosts are only as good as your clock synchronisation (NTP or similar).

## Attributes, Events & Status {#c16-span-attributes}

A span with only a name and a duration tells you *that* something was slow. To learn *why*, the span needs context: which route, which customer tier, which database table, which error. OpenTelemetry gives a span three places to put that context — attributes, events and status — and each has a different job.

### Attributes: facts about the whole operation

**Attributes** are key-value pairs that describe the span as a whole. Values are strings, booleans, integers, floating-point numbers, or arrays of those. Typical attributes on an HTTP server span are `http.request.method = "POST"`, `http.route = "/orders/{id}"`, `http.response.status_code = 201` and `server.address = "orders.internal"`. A database client span might carry `db.system = "postgresql"` and the operation name.

Those names are not arbitrary. OpenTelemetry's **semantic conventions** ([[c16-otel-semantic-conventions]]) define standard attribute names so that every library and every backend agree on what `http.response.status_code` means. Auto-instrumentation fills them in for you. Your own job is to add the **business attributes** that only your code knows: `order.item_count`, `customer.tier`, `payment.provider`, `feature_flag.new_pricing`. During an incident these are often the attributes that solve it — "all slow traces have `payment.provider = acme`" is an answer no infrastructure metric can give.

Attributes are cheap per span but not free. Each one is stored for every recorded span, so a 4 KB request body as an attribute on every request becomes gigabytes per day. SDKs therefore apply limits; OpenTelemetry's defaults are 128 attributes per span, with an optional cap on value length. And attributes are stored and shown to anyone with access to the tracing tool, so **never put secrets or personal data in them**: no passwords, tokens, full card numbers, emails or raw request bodies. Use an internal customer ID instead of an email, and scrub at the collector as a second defence ([[c16-pii-redaction]]).

### Events: things that happened at a moment

An **event** (sometimes called a span log or annotation) is a named, timestamped record *inside* a span, with its own attributes. Use an event when the time something happened matters: "cache miss" at 12 ms, "retry attempt 2" at 310 ms, "lock acquired" at 450 ms. An attribute could say `retries = 2`; events show *when* the retries happened, which lets you see that 400 ms of a span was spent waiting between attempts.

The most important event is the **exception event**. When code records an exception on a span, OpenTelemetry adds an event named `exception` with attributes `exception.type`, `exception.message` and `exception.stacktrace`. Backends display it on the span, so you see the stack trace right where the failure happened, without searching logs.

Events are not a replacement for logs. They are attached to sampled spans only, and they are stored with the trace, so writing hundreds of debug events per span bloats every trace. Use events for a handful of meaningful milestones and keep detailed diagnostics in logs that carry the trace ID ([[c16-log-metric-trace-join]]).

### Status: did the operation succeed?

**Span status** has three values in OpenTelemetry: `Unset` (the default), `Ok` and `Error`, plus an optional description for errors. Backends use `Error` to colour spans red, to count error rates per service and dependency, and as the main input to "keep all errors" sampling rules.

Instrumentation libraries set status according to the semantic conventions, and the rules are deliberately asymmetric for HTTP:

| HTTP status | Server span | Client span |
|---|---|---|
| 2xx, 3xx | `Unset` | `Unset` |
| 4xx | `Unset` — the server worked correctly; the caller sent a bad request | `Error` — the call did not get what it asked for |
| 5xx | `Error` | `Error` |

The reasoning: a 404 from your API is usually the client's mistake, and marking it as a server error would flood your error dashboards. From the client's point of view, though, the call failed. Your own code should set `Error` when an operation fails in a way an operator would care about, and leave status `Unset` for success — instrumentation guidance reserves `Ok` for cases where a developer explicitly wants to override a status that would otherwise be considered an error.

### Putting it together in code

With the OpenTelemetry Java API, the common pattern for a manual span looks like this. It is a fragment from a service that already has the OpenTelemetry SDK or Java agent configured ([[c16-otel-sdk-auto]]), which is what provides the `tracer`:

```java title="FraudScorer.java (fragment)"
Span span = tracer.spanBuilder("fraud.score")
    .setSpanKind(SpanKind.INTERNAL)
    .setAttribute("order.item_count", order.items().size())
    .setAttribute("customer.tier", order.customerTier())
    .startSpan();
try (Scope scope = span.makeCurrent()) {   // child spans attach to this one
    span.addEvent("rules.loaded");
    Score score = rules.evaluate(order);
    span.setAttribute("fraud.score", score.value());
    return score;
} catch (RuntimeException e) {
    span.recordException(e);                 // adds the "exception" event
    span.setStatus(StatusCode.ERROR, "scoring failed");
    throw e;
} finally {
    span.end();                              // a span that never ends is never exported
}
```

Three details matter. `makeCurrent()` puts the span into the current context so that the database span created inside `rules.evaluate` becomes its child; without it, that database span would attach to whatever span was current before, flattening the tree. The `finally` block guarantees `end()`; a span that is never ended is never exported, so a forgotten `end()` on an error path makes exactly the failing requests disappear. And `recordException` alone does not mark the span as failed — status is a separate call.

## Head vs Tail Sampling {#c16-trace-sampling}

**Sampling** is deciding which traces to keep. Recording and storing every span of every request is expensive: a service handling 5,000 requests per second, with 20 spans per request at around 1 KB each, produces about 100 MB of span data per second — over 8 TB a day before replication. Most of those traces show healthy, ordinary requests that nobody will ever open. Sampling keeps a representative fraction plus the interesting ones, and drops the rest.

The hard rule of sampling is that the decision must be **consistent across a trace**. If checkout keeps its spans but fraud drops its spans for the same request, you get a broken tree with gaps exactly where you needed to look. There are two broad places to make the decision: at the start of the trace (head) or after it has finished (tail).

### Head sampling

In **head sampling**, the decision is made when the root span starts, before anything is known about how the request will go. The decision is then propagated downstream: the `traceparent` header carries a **sampled flag**, and well-behaved downstream services obey it rather than deciding again. In OpenTelemetry this is the `ParentBased` sampler: if there is a parent, follow the parent's decision; if this is a root span, use the root sampler, typically `TraceIdRatioBased`.

`TraceIdRatioBased` has a useful property: its decision depends only on the trace ID. Trace IDs are random, so treating part of the ID as a number and comparing it with a threshold keeps the requested fraction — and any service that applies the same rule to the same ID reaches the same answer, even without the flag. The program below imitates that rule, using the low 64 bits of the ID as the OpenTelemetry Java SDK does.

```java title="HeadSampler.java"
import java.util.HexFormat;

public class HeadSampler {
    // Same rule in every service: look only at the trace ID, so all
    // services that see this trace reach the same decision.
    static boolean sampled(String traceIdHex, double ratio) {
        long low = HexFormat.fromHexDigitsToLong(traceIdHex.substring(16));
        long bound = (long) (ratio * Long.MAX_VALUE);
        return Math.abs(low) < bound;
    }

    public static void main(String[] args) {
        String[] ids = {
            "4bf92f3577b34da6a3ce929d0e0e4736",
            "0af7651916cd43dd8448eb211c80319c",
            "c74c216a02f967b00a18b094fca8eb98",
            "80f198ee56343ba864fe8b2a57d3eff7"
        };
        for (String id : ids) {
            System.out.printf("%s  checkout=%b  fraud=%b%n",
                id, sampled(id, 0.10), sampled(id, 0.10));
        }
        int kept = 0;
        java.util.Random r = new java.util.Random(42);
        for (int i = 0; i < 100_000; i++) {
            String id = String.format("%016x%016x", r.nextLong(), r.nextLong());
            if (sampled(id, 0.10)) kept++;
        }
        System.out.println("kept " + kept + " of 100000");
    }
}
```

```output
4bf92f3577b34da6a3ce929d0e0e4736  checkout=false  fraud=false
0af7651916cd43dd8448eb211c80319c  checkout=false  fraud=false
c74c216a02f967b00a18b094fca8eb98  checkout=true  fraud=true
80f198ee56343ba864fe8b2a57d3eff7  checkout=false  fraud=false
kept 9962 of 100000
```

Each ID gets the same decision in both services, and over 100,000 random IDs the sampler keeps 9,962 — close to the requested 10%. The exact count varies with the random IDs; the fraction is what the sampler guarantees on average. (Newer OpenTelemetry specifications define a refined consistent-probability scheme using a dedicated random field and a threshold in `tracestate`; the idea is the same.)

Head sampling is **cheap and simple**: unsampled requests create almost no telemetry, so the cost saving happens inside the application, not just in storage. Its weakness is fundamental: it decides *before* the request has happened. At a 1% rate, 99% of errors and 99% of 5-second requests are thrown away, because at decision time they looked like every other request. For a rare failure that affects one request in 10,000, you may have no trace of it at all.

### Tail sampling

In **tail sampling**, every service records and exports all spans, and the decision is made after the trace is complete, when you know its duration, whether any span had `Error` status, and which attributes it carried. Policies can then say things like: keep every trace with an error; keep every trace slower than 1 second; keep every trace touching the payment service; keep 5% of everything else.

The usual place for tail sampling is the OpenTelemetry Collector's `tail_sampling` processor ([[c16-otel-collector]]). It buffers spans in memory, grouped by trace ID, waits a configurable `decision_wait` (30 seconds by default) for late spans to arrive, then evaluates the policies.

```yaml title="collector-tail-sampling.yaml (excerpt)"
processors:
  tail_sampling:
    decision_wait: 10s
    policies:
      - name: keep-errors
        type: status_code
        status_code: { status_codes: [ERROR] }
      - name: keep-slow
        type: latency
        latency: { threshold_ms: 1000 }
      - name: baseline
        type: probabilistic
        probabilistic: { sampling_percentage: 5 }
```

A trace is kept if any policy says to keep it. Tail sampling has real costs, and they are why it is not the default:

- **All spans must be exported**, so applications pay the full instrumentation and network cost even for traces that will be dropped.
- **The collector must hold every trace in memory** for the decision window. At 100 MB/s and a 10-second window, that is roughly a gigabyte of buffered spans.
- **All spans of one trace must reach the same collector instance**, or each instance sees a fragment and decides differently. Large deployments run two collector tiers: a first tier with the `loadbalancing` exporter that routes spans by trace ID, and a second tier that does the sampling.
- **Late spans** that arrive after the decision (a slow async consumer, for example) are handled according to the cached decision if the collector still remembers it, or may be lost.

### Combining them

Production systems often combine both: a generous head-sampling rate (say 10–25%) to cap the load on applications and collectors, then tail sampling on that stream to keep every error and slow trace while thinning the healthy ones further. Note the catch: errors in the requests head sampling dropped are still lost. If you need every error trace, head sampling must keep 100% and only tail sampling can reduce volume.

| | Head sampling | Tail sampling |
|---|---|---|
| Decision time | Root span start | After trace completes |
| Knows about errors and latency | No | Yes |
| Application overhead for dropped traces | Almost none | Full |
| Infrastructure | None beyond the SDK | Stateful collector tier, routed by trace ID |
| Risk | Rare failures missing | Memory pressure, late spans, operational complexity |

> [!WARNING] Sampling changes what your numbers mean
> If you compute error rates or latency percentiles from *sampled* traces, the result is biased: tail sampling deliberately over-represents errors and slow requests. Compute rates and percentiles from metrics ([[c16-error-rates]]), or from span metrics generated *before* sampling (the collector's `spanmetrics` connector does this), and use traces to explain them.

Spring Boot 3 with Micrometer Tracing uses head sampling with `management.tracing.sampling.probability`, which defaults to `0.1` (10%). Many teams are surprised that local development shows only one trace in ten; set it to `1.0` locally. Adaptive approaches that change the rate with traffic are covered in [[c16-adaptive-sampling]].

## Jaeger / Zipkin / Tempo / X-Ray {#c16-trace-backends}

A **trace backend** receives spans from many services, stores them, reassembles them into traces by trace ID, and gives you a user interface to search and view them. The application side (creating spans and propagating context) is now largely standardised by OpenTelemetry, which means the backend is a separate, swappable choice: the same instrumented service can send to any of the systems below, usually through an OpenTelemetry Collector.

### Jaeger

**Jaeger** was created at Uber and is a graduated Cloud Native Computing Foundation (CNCF) project. It provides collection, storage and a web UI with trace search, waterfall view, trace comparison and a service dependency graph. Storage is pluggable: in-memory and Badger for development, and Cassandra, Elasticsearch or OpenSearch for production. Jaeger accepts OpenTelemetry Protocol (OTLP) natively, and Jaeger v2 (released in late 2024) is itself built on the OpenTelemetry Collector. Its older client libraries have been retired in favour of OpenTelemetry SDKs. Jaeger is a strong default when you want a self-hosted, open-source, trace-focused tool and are willing to operate a search database.

### Zipkin

**Zipkin** came from Twitter and is the older of the two open-source pioneers, based on Google's Dapper paper. It is simple to run — a single Java server with in-memory, MySQL, Cassandra or Elasticsearch storage — and its **B3** propagation headers (`X-B3-TraceId`, `X-B3-SpanId`, `X-B3-Sampled`, or the single-header `b3` form) are still found in many existing systems. Spring Cloud Sleuth, the predecessor of Micrometer Tracing, used Brave (Zipkin's Java tracer) and B3 by default, so older Spring estates often speak B3. OpenTelemetry can export to Zipkin and can propagate B3 alongside W3C headers during a migration.

### Grafana Tempo

**Tempo**, from Grafana Labs, takes a different storage approach. Instead of indexing every attribute in a search database, it writes traces in compressed blocks to cheap object storage (S3, Google Cloud Storage, Azure Blob) and makes lookup by trace ID very efficient. That makes it inexpensive to keep a large volume of traces. Searching by attributes is done with **TraceQL**, Tempo's query language, which scans stored blocks (aided by columnar Parquet storage) — powerful, but not as instant as an indexed search over huge time ranges. Tempo's real strength is integration with the rest of the Grafana stack: jump from a Prometheus latency spike to example traces (exemplars), and from a span to its logs in Loki. It fits teams already on Grafana and Prometheus ([[c16-grafana]]).

### AWS X-Ray

**AWS X-Ray** is a managed tracing service. You do not run storage; you pay per trace recorded and scanned. It integrates directly with AWS services: API Gateway, Lambda, Application Load Balancer and others can add trace headers or segments themselves, and the console draws a service map that includes those managed services. X-Ray uses its own ID format and its own header, `X-Amzn-Trace-Id` (for example `Root=1-5759e988-bd862e3fe1be46a994272793;Parent=53995c3f42cd8ad8;Sampled=1`), and calls spans *segments* and *subsegments*. AWS supports sending to X-Ray from OpenTelemetry through the AWS Distro for OpenTelemetry (ADOT), which converts IDs and propagates the X-Ray header. Its sampling is controlled centrally with sampling rules, by default one request per second plus 5% of additional requests per host. It suits teams running mostly on AWS who prefer not to operate a tracing store ([[c15-cloudwatch-logs]] covers the neighbouring logging service).

### Choosing

| | Jaeger | Zipkin | Tempo | X-Ray |
|---|---|---|---|---|
| Hosting | Self-hosted (open source) | Self-hosted (open source) | Self-hosted or Grafana Cloud | AWS managed |
| Storage | Cassandra, Elasticsearch/OpenSearch, Badger | MySQL, Cassandra, Elasticsearch | Object storage | Managed |
| Search model | Indexed tags | Indexed tags | Trace ID lookup plus TraceQL | Filter expressions |
| Native ingest | OTLP, Jaeger, Zipkin | Zipkin | OTLP, Jaeger, Zipkin | X-Ray segments; OTLP through ADOT |
| Best when | Trace-focused open-source stack | Simple setup, existing B3 estate | Large volume, Grafana users | AWS-heavy, no ops wanted |

Commercial platforms (Datadog, Honeycomb, New Relic, Dynatrace, Grafana Cloud and others) accept OTLP too, and add features such as high-cardinality analysis across all spans. The practical rule is to **instrument with OpenTelemetry and keep the backend choice in the collector configuration**. Then switching from Jaeger to Tempo, or sending to both during a migration, is a configuration change rather than a code change ([[c16-otel-exporters]]).

## Trace-Driven Debugging Across Services {#c16-trace-driven-debug}

**Trace-driven debugging** is the practice of using traces as the map for an investigation: start from a symptom, find representative traces, read where time or errors are concentrated, then drill into that one service's logs, metrics or code. It replaces the slow alternative of asking every team to search its own logs.

### The workflow

```mermaid title="From symptom to root cause with traces"
flowchart LR
  A["Alert: p99 or error rate"] --> B["Find example traces"]
  B --> C["Read waterfall: critical path"]
  C --> D["Compare slow vs normal trace"]
  D --> E["Group by attributes"]
  E --> F["Jump to logs and metrics of that span"]
  F --> G["Fix and confirm with new traces"]
```

**1. Start from the symptom, not from a random trace.** An alert on a metric ([[c16-alerting]]) tells you the service, route and time window. In the trace backend, search that service and operation in that window, filtered to `duration > 1s` or `status = error`. If your metrics backend supports **exemplars** — trace IDs attached to histogram buckets — click the slow bucket and open a trace directly.

**2. Read the waterfall for the critical path.** Look for the longest bar with large *self time*. Ignore spans that are long only because their children are long. Watch for patterns:

| Pattern in the waterfall | Likely cause |
|---|---|
| One child span takes most of the parent's time | Slow dependency or query — look inside that span |
| Dozens of short, identical sequential DB spans | N+1 queries: a loop issuing one query per item |
| Calls that could overlap run one after another | Missing parallelism |
| Gap in the parent with no child spans | Uninstrumented work: CPU, lock wait, GC pause, missing instrumentation |
| CLIENT span much longer than its SERVER span | Network, connection-pool wait, or callee queueing |
| The same CLIENT span repeated with error events | Retries — check for a retry storm amplifying load |
| Trace ends abruptly, or downstream spans appear as separate traces | Broken context propagation |

**3. Compare against a normal trace.** One slow trace is an anecdote. Open a fast trace for the same operation and compare: which span grew? Jaeger has a trace comparison view for this. If the database span is 700 ms in the slow trace and 15 ms in the fast one, the query is the suspect, not the service.

**4. Group by attributes to find what slow traces have in common.** Query for slow traces and break them down by attributes: `customer.tier`, `http.route`, `cloud.region`, `service.version`, `payment.provider`. "All slow traces are on version `2.14.0`" points at a deployment; "all are for customers with more than 500 items" points at an algorithm. This is where the business attributes from [[c16-span-attributes]] pay off.

**5. Pivot to logs and metrics for that span.** The trace says *where*; the service's logs say *why*. If logs carry the trace ID and span ID (Spring Boot 3.2+ adds them to the log pattern automatically when tracing is on), search logs for that trace ID and you get exactly the lines from that request, across services. The service's own metrics — connection-pool usage, GC pauses, CPU — explain whether the slowness is local load. See [[c16-log-metric-trace-join]].

**6. Confirm the fix with traces.** After deploying, the same search should show the span shrinking, and the latency metric should return to normal.

### A worked investigation

The checkout p99 alert fires at 14:05. Searching for `checkout POST /orders` traces over 800 ms in the last 30 minutes returns 312 traces. The first one has the shape from the waterfall above: 900 ms total, `fraud: SELECT risk_rules` 700 ms of self time. A fast trace from 13:30 shows the same query at 12 ms. Grouping the slow traces by `service.version` shows that every one of them passed through fraud-service `3.8.0`, deployed at 14:01. The fraud service's logs for one trace ID show the query plan changing; the new version added a filter on an unindexed column. The team rolls back, the span drops to 12 ms, and the alert resolves. The trace did not find the missing index itself; it reduced "checkout is slow" to "this query in this version", which is the step that usually takes the longest.

### When the trace itself is broken

Sometimes the trace you open is the problem: a fraud server span appears as the root of its own trace, or a trace stops at an outgoing call. These **orphan spans** and truncated traces almost always mean context propagation failed: a service did not forward `traceparent` (an uninstrumented HTTP client, a proxy that strips headers), work moved to another thread without the context ([[c16-async-context]]), or a message was published without trace headers ([[c16-header-propagation]]). Fixing propagation is a prerequisite for trace-driven debugging; a backend cannot join spans that do not share an ID.

> [!TIP] Make traces findable before the incident
> Agree on a few span attributes every service sets (`service.version`, `deployment.environment.name`, tenant or customer tier) and return the trace ID to clients in a response header. Support can then hand engineers the exact trace for a complaint instead of a timestamp and a guess.

## How it works internally

From a single span to a stored trace, the path is the same in every OpenTelemetry-based system:

1. **Context extraction.** An instrumented HTTP server reads the incoming `traceparent` header and creates a context holding the remote parent's trace ID and span ID.
2. **Sampling decision.** The sampler decides whether the new span is recorded. Unsampled spans are cheap no-op objects that still propagate context, so downstream services see the same trace ID and the "not sampled" flag.
3. **Span lifetime.** The span is started, made current in a thread-local context, accumulates attributes and events, and is ended.
4. **Processing.** On `end()`, a span processor receives it. The **batch span processor** puts it in an in-memory queue (2,048 spans by default in the Java SDK) and a background thread exports batches (up to 512 spans, every 5 seconds by default). Exporting off the request thread keeps tracing from adding network latency to requests — but a full queue drops spans, and a process killed without a clean shutdown loses whatever is still queued.
5. **Export.** Batches go over OTLP to a collector or directly to a backend.
6. **Assembly and storage.** The backend indexes spans by trace ID (and, depending on the backend, by service, operation and attributes). A trace is reassembled at query time from whatever spans arrived; missing spans simply leave gaps.

Because assembly happens at query time, a trace is *eventually* complete. Spans from a slow asynchronous consumer may show up minutes after the rest.

## In real systems

A typical Spring Boot 3 service gets tracing with two dependencies — `spring-boot-starter-actuator` and `micrometer-tracing-bridge-otel` — plus an exporter such as `opentelemetry-exporter-otlp`. Spring MVC, `RestClient`, `WebClient`, `RestTemplate` built from the auto-configured builder, JDBC (with extra instrumentation) and Spring Kafka (with observation enabled) then create spans automatically. Alternatively, teams attach the OpenTelemetry Java agent and get instrumentation without code changes. Either way, the platform team runs a collector tier that adds Kubernetes metadata, applies tail sampling and exports to the chosen backend.

Mature teams also derive **span metrics** — request rate, error rate and duration histograms per service and operation — from the full, unsampled span stream, and draw **service graphs** from CLIENT/SERVER pairs. That gives accurate rates (from metrics) alongside rich examples (from sampled traces), which is exactly the split described in [[c16-three-pillars]].

## Trade-offs and alternatives

Tracing's advantages are the latency breakdown per hop, the error's point of origin, a live dependency map and a shared view across team boundaries. Its costs are storage and processing at scale, instrumentation gaps that silently break trees, the operational weight of collectors, and the risk of leaking personal data through attributes.

The alternatives each cover part of the problem. **Logs with request IDs** ([[c16-correlation-ids]]) let you find every line for a request but leave you to reconstruct timing and nesting. **Metrics** give cheap, accurate aggregates but no per-request story. **Profilers** ([[c16-profiling]]) show where CPU time goes inside one process, which tracing cannot, but they do not cross services. Proprietary **APM agents** bundle tracing with metrics and profiling at the cost of vendor lock-in. For a monolith with one database, a profiler plus database slow-query logs may be enough; tracing becomes essential once a request regularly crosses three or more services, or crosses queues.

## Common mistakes

> [!MISTAKE] Recording 100% of traces in production by default
> It feels safest, but at scale it overloads collectors and multiplies storage cost, and most of the data is never read. Use head sampling to cap volume and tail sampling to guarantee errors and slow requests.

- **Uninstrumented outbound clients.** A hand-built `HttpClient` or a third-party SDK with no instrumentation creates no CLIENT span and sends no `traceparent`. The caller's span just looks slow and the callee starts a new trace. Use instrumented clients (Spring's auto-configured builders) or wrap the call in a manual span and inject context.
- **High-cardinality span names.** `GET /users/8812` as a span name breaks grouping. Use the route template and put the ID in an attribute.
- **Forgetting `span.end()` on error paths.** The failing requests are exactly the ones that never get exported. End spans in `finally`.
- **Recording an exception but not setting status.** `recordException` adds an event; the span stays `Unset` and does not count as an error until status is set to `Error`.
- **Personal data in attributes.** Emails, tokens and full request bodies in spans end up in a store with broad read access and long retention. Allow-list attributes and redact at the collector.
- **Treating sampled traces as statistics.** Error rates computed from tail-sampled traces are inflated by design. Use metrics for rates.
- **Losing context across threads.** Work submitted to a thread pool or `CompletableFuture.supplyAsync` without context propagation produces orphan spans ([[c16-async-context]]).

## Interview perspective

> [!INTERVIEW] "How would you debug a slow request in a microservice system?"
> A strong answer starts from metrics to scope the problem (which service, route, time window, percentile), then pulls example traces for slow requests, reads the waterfall for the span with the largest self time on the critical path, compares with a fast trace, groups slow traces by attributes such as version or region, and then pivots to that service's logs using the trace ID. Mention that the CLIENT/SERVER span difference separates network or pool waits from slow handlers.

Other questions you should be ready for:

- **Trace vs span?** A trace is all spans sharing one trace ID for one logical request; a span is one timed operation with a parent pointer. The tree comes from parent IDs.
- **Head vs tail sampling?** Head decides at the root, is cheap, but drops rare errors; tail decides after completion, keeps errors and slow traces, but needs every span exported and a stateful collector routed by trace ID.
- **Why do traces break?** Missing header propagation, uninstrumented clients or proxies stripping headers, thread hops without context, messaging without trace headers.
- **Does tracing replace metrics?** No. Metrics are complete and cheap for alerting and rates; traces are sampled examples that explain them.
- **Follow-up: how is the sampling decision kept consistent?** The sampled flag in `traceparent` with a parent-based sampler, and trace-ID-based ratio sampling that gives the same answer everywhere.

## Practice

1. Extend `Waterfall.java` so that children may overlap in time. Compute self time from the union of child intervals, then make inventory and fraud run in parallel (inventory 20–140, fraud 20–760) and check that the root's self time stays correct.
2. Write the attribute list you would add to a span for "apply discount code" in an e-commerce service. Mark which ones are safe to store and which must not be recorded.
3. Your traffic is 2,000 requests per second, 15 spans per request, 800 bytes per span. Estimate daily storage at 100%, at 10% head sampling, and with tail sampling that keeps 2% of traffic as errors plus 3% baseline.
4. A downstream team reports that their server spans always appear as root spans. List three possible causes and how you would check each.

```quiz
Q: A CLIENT span in checkout for `POST fraud/score` lasts 740 ms, but the matching SERVER span in the fraud service lasts only 35 ms. Where should you look first?
- [ ] Inside the fraud service's request handler
- [x] Between the services: connection-pool waits, network, proxies or queueing before the handler ran
- [ ] At the fraud service's database
- [ ] At the root span in the gateway
> The server span measures only the time the fraud service spent handling the request, and it was fast. The remaining 700 ms were spent before the request reached the handler or on the way back. Looking inside the fraud service or its database would find nothing, because those are covered by the 35 ms server span.
```

```quiz
Q: Why is `TraceIdRatioBased` sampling consistent across services even if one of them ignores the sampled flag?
- [ ] Every service shares a random number generator seed
- [ ] The collector tells each service the decision
- [x] The decision is computed only from the trace ID, which every service in the trace sees
- [ ] Ratio sampling keeps every trace, so there is nothing to disagree on
> The sampler compares part of the random trace ID with a threshold. The same ID and the same ratio give the same answer in any process. Nothing is shared at runtime; the trace ID itself is the shared input.
```

```quiz
Q: You need to keep every trace that contains an error, while storing only about 5% of healthy traces. Which setup achieves it?
- [ ] Head sampling at 5%
- [ ] Head sampling at 5% with the `ParentBased` sampler
- [x] Record all spans and use tail sampling with an error policy plus a 5% probabilistic policy
- [ ] Head sampling at 5% followed by a tail sampling error policy
> Head sampling decides before errors happen, so at 5% it drops 95% of error traces, and a tail policy cannot keep traces that were never exported. Only tail sampling over the full stream sees every error before deciding.
```

```quiz
Q: An HTTP server span returns status 404. What status does OpenTelemetry instrumentation give the server span?
- [x] `Unset`, because a 4xx response usually means the client sent a bad request
- [ ] `Error`, because every non-2xx response is an error
- [ ] `Ok`, because the server returned a response
- [ ] It depends on whether an exception was thrown
> Semantic conventions mark server spans as errors only for 5xx. A 404 means the server worked correctly; flagging it would flood error dashboards. The *client* span for the same call does get `Error`, because from the caller's side the request failed.
```

## Quick revision {#quick-revision}

- Trace = all spans with one trace ID (16 bytes); span = one timed operation with its own span ID (8 bytes) and a parent span ID; the root span has no parent.
- Parent-child links build the tree; context travels in-process via the current context and across processes via the `traceparent` header.
- Span kinds: `SERVER`, `CLIENT`, `INTERNAL`, `PRODUCER`, `CONSUMER`. Each network call = CLIENT span + SERVER span; the gap between them is network, pool and queue time.
- Span names are low-cardinality (`GET /orders/{id}`); IDs go in attributes.
- Span links connect a span to spans in other traces (batch consumers, scheduled jobs).
- Attributes describe the whole span; events are timestamped moments (`exception` event with type, message, stack trace); status is `Unset`/`Ok`/`Error`.
- HTTP status rule: server spans are `Error` only for 5xx; client spans for 4xx and 5xx.
- Never put secrets or personal data in attributes; SDK default limit is 128 attributes per span.
- Head sampling: decided at root, propagated via sampled flag, `ParentBased` + `TraceIdRatioBased`; cheap but loses rare errors.
- Tail sampling: decided after completion in the collector (`tail_sampling`, `decision_wait`); keeps errors and slow traces; needs all spans and trace-ID routing (`loadbalancing` exporter).
- Spring Boot `management.tracing.sampling.probability` defaults to 0.1.
- Backends: Jaeger (CNCF, indexed search, Cassandra/Elasticsearch), Zipkin (simple, B3 headers), Tempo (object storage, TraceQL, Grafana), X-Ray (AWS managed, `X-Amzn-Trace-Id`, ADOT).
- Debug loop: metric alert → example traces → critical path by self time → compare with fast trace → group by attributes → logs via trace ID → confirm fix.
- Orphan spans = broken propagation.

## Key takeaways {#key-takeaways}

- A distributed trace is a tree of timed spans joined by trace ID and parent span ID; it shows where a request's time and errors went across services.
- The most useful reading of a trace is self time along the critical path, and the difference between a CLIENT span and its SERVER span.
- Attributes, events and status make a span explain itself; business attributes are often what solves an incident, and personal data must stay out.
- Sampling is mandatory at scale: head sampling is cheap but blind to outcomes, tail sampling keeps what matters at the cost of a stateful collector tier.
- Instrument with OpenTelemetry and treat the backend — Jaeger, Zipkin, Tempo, X-Ray or a vendor — as a configuration choice.
- Traces explain metrics; they do not replace them. Use metrics for rates and alerts, traces for the story behind them, and logs for the details inside one span.
