---
summary: A correlation ID is one identifier that follows a request through every service, log line, message and thread it touches. You will learn how to create and forward it, how the W3C traceparent and baggage headers standardise it, how to carry it over HTTP and message brokers, how it joins logs, metrics and traces, and why it disappears on thread pools.
difficulty: intermediate
minutes: 50
objectives:
  - Explain where a correlation ID is created, how it is forwarded, and why each service must not invent its own
  - Read and validate a W3C traceparent header and decide what belongs in baggage
  - Implement correlation-ID propagation across HTTP calls and Kafka messages in a Spring service
  - Join logs, metrics and traces for one request using trace IDs and exemplars
  - Diagnose and fix context loss on thread pools, CompletableFuture and reactive code
---

## Introduction

A customer writes to support: "My order failed at 14:32." The order went through an API gateway, an order service, a payment service and a notification service, each running ten replicas and each writing thousands of log lines per second. Searching for "14:32" and "error" returns hundreds of unrelated lines. Which of them belong to *this* customer's request?

The fix is simple to state: give the request an identifier when it first enters your system, pass that identifier along with every call the request causes, and write it on every log line. That identifier is a **correlation ID** (also called a request ID). With it, the support ticket becomes one search — `correlationId = 7f3c9a…` — that returns exactly the lines from that request, from every service, in order.

The idea is old and simple; making it work reliably is not. The ID has to survive HTTP hops, message queues, thread pools and asynchronous callbacks, and every one of those is a place where it can silently drop. Modern systems also go one step further: instead of a home-made header like `X-Request-Id`, they use the **trace ID** from the W3C Trace Context standard, so the same identifier links logs to distributed traces ([[c16-tracing]]) and metrics.

This lesson covers the whole chain: creating and forwarding the ID, the standard headers, propagation over HTTP and messaging, joining the three telemetry signals, and the threading traps that lose context.

## Before you start

- **Distributed tracing basics** — trace IDs, spans and parent spans. See [[c16-tracing]].
- **Logging with MDC** — Mapped Diagnostic Context puts per-request values on log lines. See [[c6-mdc-correlation]] and [[c16-mdc-context]].
- **Servlet filters** — code that runs before every request in Spring MVC. See [[c6-once-per-request-filter]].
- **ThreadLocal and thread pools** — values stored per thread, and executors that reuse threads. See [[c3-threadlocal]] and [[c3-executors]].

## The intuition

Think of a hospital patient's wristband. It is put on once, at admission. Every department — radiology, pharmacy, the lab — reads the band and writes its number on every form. Nobody issues a new band when the patient moves to a new ward; if they did, the patient's records would split into unrelated files. And if a sample is sent to an outside lab, the number goes on the sample's label, or the result comes back unidentifiable.

The correlation ID is the wristband. Three rules follow directly: **create it once at the edge**, **never replace it inside the system**, and **copy it onto everything that leaves** — outgoing HTTP calls, published messages, background tasks. Most correlation bugs are a violation of one of those rules.

## Correlation IDs: the basic pattern

A correlation ID implementation has four parts.

**1. Accept or create at the edge.** The first component that sees the request — usually the API gateway or load balancer, otherwise the first service — reads the incoming header. If it is present and valid, keep it; if not, generate a new one (a random UUID or a trace ID). Accepting a client-supplied ID lets a mobile app or a partner quote the ID in a bug report. But the header comes from outside, so **validate it**: a fixed maximum length and a restricted character set. Otherwise an attacker can put newlines into your logs (log injection) or a 1 MB string into every log line.

**2. Store it for the duration of the request.** Inside the service, put it into the logging context, so every log line includes it without each call site passing it around. In Java logging (SLF4J with Logback or Log4j 2), that context is the **MDC**, a per-thread map.

**3. Forward it on every outgoing call.** Every HTTP client call and every published message carries the ID in a header.

**4. Return it to the caller.** Echo the ID in the response header, so a client or support agent can quote it.

```java title="CorrelationIdFilter.java"
@Component
class CorrelationIdFilter extends OncePerRequestFilter {
    static final String HEADER = "X-Request-Id";
    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9-]{8,64}");

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res,
                                    FilterChain chain) throws ServletException, IOException {
        String incoming = req.getHeader(HEADER);
        String id = (incoming != null && VALID.matcher(incoming).matches())
            ? incoming
            : UUID.randomUUID().toString();
        MDC.put("correlationId", id);
        res.setHeader(HEADER, id);
        try {
            chain.doFilter(req, res);
        } finally {
            MDC.remove("correlationId");   // the thread goes back to the pool
        }
    }
}
```

The filter runs once per request, before controllers. The `finally` block matters more than it looks: Tomcat reuses its worker threads, and the MDC is stored per thread. Without the removal, the *next* request on that thread starts with the previous request's ID until something overwrites it, and its log lines are attributed to the wrong customer. The log pattern then includes the value with `%X{correlationId}`.

This is a complete, working design and many systems run on it. Its weakness is that it is home-made: `X-Request-Id`, `X-Correlation-Id` and `X-Amzn-Trace-Id` are all in use, proxies and libraries do not know your header, and the ID carries no structure — it cannot tell you which call caused which. That is what W3C Trace Context standardises.

> [!NOTE] Correlation ID versus trace ID
> A correlation ID identifies a request. A trace ID identifies a request *and* sits at the top of a tree of span IDs, so it also records the call structure and timings. If you run distributed tracing, the trace ID can serve as your correlation ID. Many teams keep an `X-Request-Id` as well, because it is easy to show to customers and survives through systems that do not trace.

## traceparent, W3C Trace Context & Baggage {#c16-traceparent-baggage}

**W3C Trace Context** is a web standard (a W3C Recommendation since 2020) that defines two HTTP headers for passing trace identity between services: `traceparent` and `tracestate`. A separate W3C specification, **Baggage**, defines a third header for carrying application key-value pairs. OpenTelemetry uses all three by default, as does Spring Boot 3's Micrometer Tracing with the OpenTelemetry bridge. Because they are standards, a request can pass through a gateway from one vendor, a service instrumented by another and a cloud load balancer, and keep one trace.

### The traceparent header

`traceparent` has four fields separated by dashes:

```text
traceparent: 00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01
             |  |                                |                |
          version  trace-id (16 bytes)     parent-id (8 bytes)   flags
```

| Field | Size | Meaning |
|---|---|---|
| `version` | 2 hex chars | Format version; currently `00` |
| `trace-id` | 32 hex chars | Identifies the whole trace; all zeros is invalid |
| `parent-id` | 16 hex chars | The span ID of the caller's span that made this request; all zeros is invalid |
| `trace-flags` | 2 hex chars | Bit field; the lowest bit is **sampled** (`01` = the caller is recording) |

All hex must be lowercase. Two rules define how services behave. A service receiving the header keeps the **trace-id unchanged** and, when it calls the next service, sends its **own span ID** as the new parent-id — so each hop rewrites only the middle-right field. And if the header is malformed, the receiver must ignore it and start a new trace, rather than trying to repair it; a half-trusted ID is worse than a fresh one.

The program below implements exactly those rules: parse, validate, and produce the header for the next hop.

```java title="TraceParent.java"
import java.util.HexFormat;
import java.util.Random;
import java.util.regex.Pattern;

public class TraceParent {
    record Ctx(String traceId, String parentId, boolean sampled) {
        String header() {
            return "00-" + traceId + "-" + parentId + "-" + (sampled ? "01" : "00");
        }
    }

    static final Pattern FORMAT =
        Pattern.compile("00-([0-9a-f]{32})-([0-9a-f]{16})-([0-9a-f]{2})");
    static final Random RANDOM = new Random(1);  // fixed seed: same output every run

    // Returns null for anything invalid, so the caller starts a new trace.
    static Ctx parse(String header) {
        if (header == null) return null;
        var m = FORMAT.matcher(header.trim());
        if (!m.matches()) return null;
        String traceId = m.group(1), parentId = m.group(2);
        if (traceId.equals("0".repeat(32)) || parentId.equals("0".repeat(16))) return null;
        int flags = HexFormat.fromHexDigits(m.group(3));
        return new Ctx(traceId, parentId, (flags & 1) == 1);
    }

    static String randomHex(int bytes) {
        byte[] b = new byte[bytes];
        RANDOM.nextBytes(b);
        return HexFormat.of().formatHex(b);
    }

    // What a service does before calling the next hop: same trace, new span ID.
    static Ctx child(Ctx incoming) {
        if (incoming == null) return new Ctx(randomHex(16), randomHex(8), true);
        return new Ctx(incoming.traceId(), randomHex(8), incoming.sampled());
    }

    public static void main(String[] args) {
        String[] inputs = {
            "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01",
            "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-00",
            "00-00000000000000000000000000000000-00f067aa0ba902b7-01",
            "00-4BF92F3577B34DA6A3CE929D0E0E4736-00f067aa0ba902b7-01",
            null
        };
        for (String in : inputs) {
            Ctx parsed = parse(in);
            System.out.println("in:  " + in);
            System.out.println("out: " + child(parsed).header()
                + (parsed == null ? "   (new trace)" : ""));
        }
    }
}
```

```output
in:  00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01
out: 00-4bf92f3577b34da6a3ce929d0e0e4736-73d51abbd89cb819-01
in:  00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-00
out: 00-4bf92f3577b34da6a3ce929d0e0e4736-6f0efb6892f94d68-00
in:  00-00000000000000000000000000000000-00f067aa0ba902b7-01
out: 00-fccc2c35f0b84609e5f12c55dd85aba8-d5d9bef76808f3b5-01   (new trace)
in:  00-4BF92F3577B34DA6A3CE929D0E0E4736-00f067aa0ba902b7-01
out: 00-72e5900112b81927ba5bb5f67e1bda28-b4049bf0e4aed78d-01   (new trace)
in:  null
out: 00-b15d7bf2fc0c34e9a99de4ef3bc2b17c-8137ad659878f9e9-01   (new trace)
```

The first two inputs are valid: the outgoing header keeps the trace ID and the sampled flag and replaces only the parent-id. The all-zero trace ID and the uppercase header are rejected, so a new trace starts — an instrumentation library would do the same. With no header at all, this service is the edge and becomes the root. (A real SDK would also apply its sampler to a new root rather than always sampling; the fixed seed only makes the output repeatable.) The program accepts only version `00`; the specification asks parsers to also tolerate future versions with extra fields, which real libraries handle.

### tracestate

`tracestate` is a companion header holding vendor-specific data as a comma-separated list, for example `tracestate: congo=t61rcWkgMzE,rojo=00f067aa0ba902b7`. Each tracing system may add its own entry without disturbing others. Application code rarely touches it; it is how two tracing vendors in the same request path can each keep their own state.

### Baggage

**Baggage** carries application-defined key-value pairs alongside the trace context, through every hop:

```text
baggage: tenant.id=acme,user.tier=gold,experiment=checkout-v2
```

Where `traceparent` says *which request this is*, baggage says *something about the request that downstream services should know*. A typical use: the gateway resolves the tenant from the API key and puts `tenant.id` in baggage; five hops later, a service that never saw the API key can still tag its spans, metrics and log lines with the tenant, or route to a tenant-specific database.

Baggage is not automatically added to spans or logs. It travels in context and headers; your code, or a configured span processor, copies chosen entries onto spans. In Spring Boot 3 you list allowed keys with `management.tracing.baggage.remote-fields` (to propagate) and `management.tracing.baggage.correlation.fields` (to also put them in the MDC).

Baggage has real costs and risks, which is why it should be used sparingly:

- **It is sent on every downstream call**, including to third parties if an outgoing client propagates it. Never put personal data, secrets or tokens in it.
- **It is untrusted input.** Any client can send a `baggage` header. Do not make authorisation decisions from baggage that arrived from outside; strip external baggage at the edge and set it yourself.
- **It has size limits.** The specification requires implementations to propagate at least 64 entries and 8,192 bytes in total, and lets them drop anything beyond what they support. Large baggage inflates every request.

> [!WARNING] Baggage is not a hidden parameter channel
> If a downstream service's behaviour depends on a baggage value, that value is an undocumented API parameter that bypasses your interface contracts and tests. Use baggage for telemetry context and routing hints; put real inputs in the request.

## HTTP / Messaging Header Propagation {#c16-header-propagation}

**Header propagation** is the mechanics of moving trace context and correlation IDs across process boundaries: writing them into the outgoing request or message (**injection**) and reading them on the other side (**extraction**). In-process, context lives in a thread-local; the moment a request crosses a network or a broker, the only thing that survives is what you put in headers.

### HTTP

OpenTelemetry names the two operations explicitly. A **propagator** knows a header format — W3C `traceparent`, W3C baggage, B3, AWS X-Ray — and has `inject(context, carrier)` and `extract(carrier)` methods. Instrumentation calls them for you: the server instrumentation extracts on every incoming request, the client instrumentation injects on every outgoing one. You configure which formats to use; OpenTelemetry's default is `tracecontext,baggage`, and during a migration from Zipkin-based tracing you might set `tracecontext,baggage,b3multi` so both old and new services understand each other.

In Spring Boot 3, propagation works automatically **only for clients created through Spring's auto-configured builders**. Inject `RestClient.Builder`, `WebClient.Builder` or `RestTemplateBuilder` and build from it; those builders carry an observation customiser that adds the headers. A client created with `new RestTemplate()` or `RestClient.create()` bypasses it: requests go out without `traceparent`, the downstream service starts a new trace, and the chain silently breaks. The same applies to raw `java.net.http.HttpClient` unless you use the OpenTelemetry Java agent, which instruments it at the bytecode level.

If you keep a custom `X-Request-Id` as well, forward it with a client interceptor:

```java title="RequestIdInterceptor.java"
class RequestIdInterceptor implements ClientHttpRequestInterceptor {
    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body,
                                        ClientHttpRequestExecution execution)
            throws IOException {
        String id = MDC.get("correlationId");
        if (id != null) {
            request.getHeaders().set("X-Request-Id", id);
        }
        return execution.execute(request, body);
    }
}
```

Register it on the shared builder (`builder.requestInterceptor(new RequestIdInterceptor())` for `RestClient`) so every client gets it, rather than relying on each team to remember.

Infrastructure must cooperate too. Proxies, API gateways and service meshes need to forward `traceparent`, `tracestate` and `baggage` unchanged — or, if they participate in tracing (Envoy, NGINX with its OpenTelemetry module, AWS load balancers), update the parent-id correctly. A proxy that drops unknown headers breaks every trace that passes through it.

### Messaging

Messages break the request-response shape: the producer may finish long before the consumer starts, and one message may be processed by several consumers. The mechanism is the same — inject into message headers on publish, extract on consume — but the carrier differs per broker:

| Broker | Where context goes |
|---|---|
| Kafka | Record headers (since Kafka 0.11) — `traceparent` as a header on the `ProducerRecord` |
| RabbitMQ (AMQP) | Message properties' headers table |
| AWS SQS | Message attributes (each message has a limit of 10) |
| JMS | Message string properties |

With Spring Kafka 3, enable observation on both sides: `KafkaTemplate.setObservationEnabled(true)` (or `spring.kafka.template.observation-enabled=true`) and `spring.kafka.listener.observation-enabled=true` for listener containers. The template then creates a PRODUCER span and injects `traceparent` into the record headers; the listener extracts it and creates a CONSUMER span. The OpenTelemetry Java agent instruments the Kafka client directly instead.

```mermaid title="Context crossing HTTP and Kafka"
sequenceDiagram
  participant G as Gateway
  participant O as Order service
  participant K as Kafka
  participant N as Notification service
  G->>O: POST /orders, traceparent 00-4bf9...-aaaa...-01
  O->>K: record headers: traceparent 00-4bf9...-bbbb...-01
  O-->>G: 201, X-Request-Id echoed
  K->>N: poll returns record with headers
  Note over N: extract headers, CONSUMER span joins trace 4bf9...
```

Should the consumer's span be a **child** of the producer span, or start a new trace with a **link** to it? Both are used. A child keeps one trace from HTTP request to email sent, which is easy to read when one message leads to one unit of work. When a consumer processes a batch of messages from many producers, a single parent is impossible, so the consumer span links to each producer span instead ([[c16-spans-traces]]). Very long delays (a message processed hours later) also argue for a new trace with a link, since a trace lasting hours is awkward to view.

Two practical problems remain with messaging. First, **outbox and batch patterns**: if you write events to an outbox table and a relay publishes them later ([[c11-transactional-outbox]]), store the `traceparent` in an outbox column and put it on the message when relaying, or the relay's context is used instead. Second, **retries and dead-letter queues**: keep the original headers when re-publishing so a message replayed from a dead-letter queue can still be traced to its origin ([[c11-dlq]]).

> [!MISTAKE] Generating a new ID in every service
> A service that ignores the incoming header and creates its own UUID "to be safe" splits every request into unrelated fragments. Only the edge creates; everyone else reuses what arrived.

## Joining Logs ↔ Metrics ↔ Traces {#c16-log-metric-trace-join}

The three signals are each incomplete. Metrics tell you the error rate rose; traces show which call failed; logs explain the exception inside it. **Joining** them means you can move from one signal to the matching data in another without guessing by timestamp. The shared keys are the trace ID and span ID, plus common resource attributes such as `service.name`.

### Logs to traces: trace ID on every line

The join from logs to traces is the trace ID in the log line. Spring Boot 3.2 and later, with Micrometer Tracing on the classpath, automatically puts `traceId` and `spanId` into the MDC and adds them to the default console and file log pattern (controlled by `logging.pattern.correlation`). With structured JSON logging ([[c16-structured-logging]]) they become fields:

```json
{"@timestamp":"2026-12-11T14:32:07.412Z","level":"ERROR","service":"payment",
 "traceId":"4bf92f3577b34da6a3ce929d0e0e4736","spanId":"53995c3f42cd8ad8",
 "message":"card authorisation timed out after 2000 ms"}
```

Now a search for `traceId:4bf92f…` in your log store returns this request's lines from all services. In the other direction, log backends like Loki, Elasticsearch/Kibana or Datadog can turn the `traceId` field into a link that opens the trace view, and trace UIs (Grafana's Tempo-to-Loki link, for example) can show "logs for this span" by querying for its span ID. OpenTelemetry's log data model makes trace ID and span ID first-class fields of every log record, so logs exported through the OpenTelemetry log bridge carry them without any pattern configuration.

### Metrics to traces: exemplars

Metrics are aggregates — a histogram bucket counting 312 requests over 1 second contains no IDs. Adding the trace ID as a label would create one time series per request and destroy the metrics system ([[c16-high-cardinality-labels]]). The solution is **exemplars**: a histogram sample can carry, alongside the count, one example trace ID that fell into that bucket. Prometheus supports exemplars in the OpenMetrics format, Micrometer attaches them automatically when tracing is active (with the Prometheus registry), and Grafana draws them as dots on a latency graph. Click a dot in the slow region and you open a trace that was actually slow.

### Traces to metrics: span metrics

The reverse direction derives metrics from spans. The collector's `spanmetrics` connector, or the backend, computes request counts, error counts and duration histograms per service and operation from the full span stream, before sampling. Those metrics share names and attributes with the spans, so you can pivot from "error rate for `POST /orders`" to traces of that exact operation.

### Making the join work

The joins only work if identifiers and names are consistent:

| Requirement | Why |
|---|---|
| Same `service.name` in logs, metrics and traces | Dashboards and links filter by service; mismatched names show three different services |
| Trace ID in the same format everywhere | 32 lowercase hex characters; some log tools or X-Ray use other forms and need mapping |
| Trace ID in logs even when the trace is not sampled | Logs still group by request; the trace link just will not find a stored trace |
| Clock synchronisation | Time-window queries across signals assume clocks agree |

The third row is worth understanding: with 10% head sampling, 90% of log lines carry a trace ID that has no stored trace. That is normal. The ID still correlates the logs across services; it is only the trace view that is missing.

## Async / Thread-Pool Context Loss {#c16-async-context}

**Async context loss** is what happens when a correlation ID or trace context, stored in a thread-local, does not follow work that moves to another thread. Log lines written by the task have no ID, spans it creates become new root traces, and the request's story breaks at exactly the point where code goes concurrent.

### Why it happens

MDC, OpenTelemetry's current `Context`, and Micrometer's current observation are all stored in `ThreadLocal`s ([[c3-threadlocal]]). A `ThreadLocal` is a value per thread: a pool thread that runs your task has its own copy, which knows nothing about the thread that submitted the task. Thread pools also *reuse* threads, which creates the opposite bug: a value left behind by one task is seen by the next, unrelated task. The program below demonstrates both, using a plain `ThreadLocal` in place of the MDC.

```java title="ContextLoss.java"
import java.util.concurrent.*;

public class ContextLoss {
    // Stands in for MDC or the OpenTelemetry current context: both are thread-local.
    static final ThreadLocal<String> REQUEST_ID = new ThreadLocal<>();

    static void log(String msg) {
        System.out.println("[" + REQUEST_ID.get() + "] " + msg);
    }

    // Capture on the submitting thread, restore on the worker, always clean up.
    static Runnable wrap(Runnable task) {
        String captured = REQUEST_ID.get();
        return () -> {
            String previous = REQUEST_ID.get();
            REQUEST_ID.set(captured);
            try { task.run(); } finally { REQUEST_ID.set(previous); }
        };
    }

    public static void main(String[] args) throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();

        REQUEST_ID.set("req-1");
        log("handling request");
        pool.submit(() -> log("async without wrapping")).get();
        pool.submit(wrap(() -> log("async with wrapping"))).get();

        // A leak: a task sets the value and never clears it.
        pool.submit(() -> REQUEST_ID.set("req-1")).get();
        REQUEST_ID.set("req-2");
        pool.submit(() -> log("next request's task, unwrapped")).get();

        CompletableFuture.runAsync(() -> log("runAsync on the common pool")).get();
        pool.shutdown();
    }
}
```

```output
[req-1] handling request
[null] async without wrapping
[req-1] async with wrapping
[req-1] next request's task, unwrapped
[null] runAsync on the common pool
```

Line by line: the request thread logs with its ID. The unwrapped task runs on the pool thread, whose `ThreadLocal` is empty, so it logs `null`. The wrapped task gets the ID because `wrap` **captured** it on the submitting thread and **restored** it on the worker. Then a careless task sets the value and never clears it; the next task, submitted while handling `req-2`, logs `req-1` — the wrong customer's ID, which is worse than no ID. Finally, `CompletableFuture.runAsync` without an executor runs on `ForkJoinPool.commonPool()`, which has the same problem. Because the pool here has one thread, the output is deterministic; with a larger pool the leak appears only on whichever thread happens to be reused, which is why it shows up as intermittent wrong IDs in production.

The capture–restore–clean-up pattern in `wrap` is the entire fix. Every real solution is this pattern, applied automatically.

### The fixes in practice

| Situation | Fix |
|---|---|
| Spring `@Async` and `ThreadPoolTaskExecutor` | Set a `TaskDecorator`. Spring Framework 6.1+ ships `ContextPropagatingTaskDecorator`, which uses Micrometer's context-propagation library to copy the observation, trace context and MDC |
| Your own `ExecutorService` | Wrap it: OpenTelemetry's `Context.taskWrapping(executor)`, or Micrometer's `ContextExecutorService.wrap(executor)` |
| `CompletableFuture.supplyAsync` | Always pass a wrapped executor; never rely on the common pool |
| Project Reactor / WebFlux | Context lives in the Reactor `Context`, not thread-locals. Call `Hooks.enableAutomaticContextPropagation()` (Reactor 3.5.3+); Spring Boot 3.2+ does it when `spring.reactor.context-propagation=auto` |
| Kafka listeners, scheduled jobs | No incoming request: extract context from message headers, or start a new trace or job ID per run |
| OpenTelemetry Java agent | Instruments common executors automatically, which covers many cases without code |

```java title="AsyncConfig.java"
@Configuration
@EnableAsync
class AsyncConfig {
    @Bean
    ThreadPoolTaskExecutor taskExecutor() {
        var executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(8);
        executor.setTaskDecorator(new ContextPropagatingTaskDecorator());
        executor.initialize();
        return executor;
    }
}
```

`ContextPropagatingTaskDecorator` captures a snapshot of all registered thread-local accessors when the task is submitted and restores them in the worker, with clean-up afterwards. If you only need the MDC and no tracing, a decorator that does `MDC.getCopyOfContextMap()` on submit and `MDC.setContextMap(...)` plus `MDC.clear()` in the worker does the same job.

### Virtual threads

Java 21 virtual threads ([[c3-virtual-threads]]) change the leak problem but not the loss problem. Because a virtual thread is normally created per task and never pooled, a forgotten value does not leak to an unrelated task. But a new virtual thread still starts with empty `ThreadLocal`s (only `InheritableThreadLocal` values are copied at creation), so context must still be passed explicitly. Scoped values ([[c3-scoped-values]]), finalised in Java 25, are designed to make this kind of propagation safer for structured concurrency.

> [!TIP] Test for it
> Write one integration test that starts a request with a known `traceparent`, triggers the async path, and asserts that the async log line or span carries the same trace ID. Context propagation breaks silently during refactors; a test is the only reliable alarm.

## In real systems

Platform teams usually package all of this into a shared starter: a filter that accepts or creates the ID and validates it, the response header echo, the log pattern or JSON encoder with `traceId`, `spanId` and `correlationId`, pre-configured client builders, Kafka observation turned on, and a context-propagating executor bean. The API gateway is configured to strip untrusted `baggage` and to create `traceparent` when missing. Support tools show the request ID on every error page, so a customer can quote it.

## Trade-offs and alternatives

A plain correlation ID is cheap, easy to understand, and works with logs alone; it gives no timing or call structure. W3C trace context adds structure and a standard every tool understands, at the cost of tracing infrastructure. Many teams run both: trace ID for engineering, a short request ID for humans. Session IDs are coarser — they group many requests from one user — and are useful alongside, not instead. For batch jobs with no incoming request, a job or run ID plays the same role. Baggage is powerful but has cost on every hop and a security surface; keep it to a few allow-listed keys.

## Common mistakes

- **New ID per service** — breaks the chain. Reuse the incoming one.
- **Not clearing MDC** — the next request on a pooled thread inherits a stale ID. Remove in `finally`.
- **Clients built with `new`** — bypass Spring's observation and send no `traceparent`. Use injected builders.
- **Trusting client headers** — unvalidated IDs allow log injection; external baggage can spoof tenants. Validate and strip at the edge.
- **Forgetting messaging** — the HTTP part of the trace is perfect, the Kafka consumer starts a new trace. Enable observation on both template and listener.
- **`supplyAsync` on the common pool** — context lost. Pass a wrapped executor.
- **Not returning the ID** — support cannot connect a complaint to logs.

## Interview perspective

> [!INTERVIEW] "How do you trace a single request across ten microservices?"
> Create or accept an ID at the edge (ideally W3C `traceparent`), store it in the MDC so every log line has it, forward it automatically through instrumented HTTP clients and message headers, propagate it across thread pools with a task decorator, and return it in the response. Then searching logs by trace ID, or opening the trace, shows the whole path. Mention validation of incoming headers and the difference between correlation ID and trace ID.

Likely follow-ups: what each field of `traceparent` means and which one changes per hop (only parent-id); what baggage is for and why it is risky; how context gets onto Kafka messages and whether the consumer span should be a child or a link; why a log line on an `@Async` method has no trace ID and how to fix it; how exemplars connect a latency spike to a trace without high-cardinality labels.

## Practice

1. Extend `TraceParent.java` to accept future versions: any two-hex-digit version other than `ff`, where for versions above `00` extra `-`-separated fields after the flags are ignored.
2. Write the `TaskDecorator` that copies only the MDC, and a test showing an `@Async` method logs the caller's correlation ID.
3. A Kafka consumer processes records in batches of 100. Design how its spans relate to the producers' traces and what it logs as the correlation ID.
4. List which headers your API gateway should strip, which it should create, and which it should pass through unchanged.

```quiz
Q: Service B receives `traceparent: 00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01` and calls service C. What does B send to C?
- [ ] The identical header, unchanged
- [ ] A new trace ID and a new parent-id
- [x] The same trace ID, B's own span ID as parent-id, and the same flags
- [ ] The same parent-id with a new trace ID
> The trace ID identifies the whole request and never changes inside it. The parent-id tells C which span called it, so B replaces it with the ID of its own CLIENT span. Forwarding the header unchanged would make C's span look like a child of A's span, skipping B.
```

```quiz
Q: A method annotated with `@Async` writes log lines without a trace ID, although the controller that calls it logs one. What is the cause?
- [ ] The log pattern does not include `%X{traceId}`
- [x] The MDC and trace context are thread-local and were not copied to the executor's thread
- [ ] `@Async` methods cannot be traced
- [ ] The trace was not sampled
> The controller's lines prove the pattern and the context are fine. `@Async` runs the method on another thread whose thread-locals are empty. A `TaskDecorator` such as `ContextPropagatingTaskDecorator` captures the context on submit and restores it in the worker. Sampling does not matter: the trace ID is logged even for unsampled traces.
```

```quiz
Q: Why is a trace ID not added as a Prometheus label to link metrics to traces?
- [ ] Prometheus labels cannot hold hex strings
- [x] Each request would create a new time series, exploding cardinality; exemplars attach example trace IDs instead
- [ ] Trace IDs are secret
- [ ] Metrics are always sampled, so the IDs would be wrong
> Every distinct label value creates a new series, so a per-request label would create millions of series. Exemplars store one example trace ID per histogram bucket sample without becoming part of the series identity.
```

```quiz
Q: What should a service do when it receives a malformed `traceparent` header?
- [ ] Reject the request with HTTP 400
- [ ] Fix the format, for example by lowercasing it, and continue the trace
- [x] Ignore it and start a new trace
- [ ] Copy it unchanged to downstream calls
> The specification tells receivers to discard an invalid header and begin a new trace. Rejecting requests would make tracing a source of outages, and repairing or forwarding a bad value spreads an untrustworthy ID.
```

## Quick revision {#quick-revision}

- Correlation ID: one ID per logical request; create or validate at the edge, never regenerate inside, forward on every hop, echo to the client.
- Store in MDC via a `OncePerRequestFilter`; remove in `finally` because threads are pooled.
- `traceparent` = `version-traceid(32 hex)-parentid(16 hex)-flags`; lowercase; all-zero IDs invalid; flag `01` = sampled; each hop changes only parent-id; invalid header → new trace.
- `tracestate` = vendor-specific entries. Baggage = app key-values on every hop; no PII or secrets; untrusted from outside; at least 64 entries and 8,192 bytes must be supported.
- Propagators inject/extract; OpenTelemetry default `tracecontext,baggage`; B3 for Zipkin-era services.
- Spring Boot 3: use injected `RestClient.Builder`/`WebClient.Builder`/`RestTemplateBuilder`; `new RestTemplate()` sends no context.
- Messaging: context in Kafka record headers, AMQP headers, SQS message attributes; Spring Kafka `observation-enabled` on template and listener; batch consumers use span links; carry `traceparent` through outbox and DLQ.
- Join: `traceId`/`spanId` in logs (Spring Boot 3.2+ automatic), exemplars for metrics→traces, span metrics for traces→metrics, consistent `service.name`.
- Async loss: thread-locals do not follow tasks; fix = capture, restore, clean up (`ContextPropagatingTaskDecorator`, `Context.taskWrapping`, Reactor `enableAutomaticContextPropagation`); never `supplyAsync` without an executor.

## Key takeaways {#key-takeaways}

- A correlation ID only works if it is created once, forwarded everywhere and never replaced; most bugs break one of those three rules.
- W3C `traceparent` is the standard correlation ID: a trace ID that also records the call structure, understood by gateways, meshes, libraries and backends.
- Baggage carries useful request context downstream but is sent everywhere and comes from untrusted clients, so keep it small and allow-listed.
- Propagation has to be explicit at every boundary: HTTP clients, proxies, message headers, outboxes and retries.
- Trace and span IDs in logs, exemplars on metrics and span metrics from traces are what turn three separate signals into one investigation.
- Thread-local context does not cross threads; capture it on submit, restore it in the worker and clear it afterwards.
