---
summary: Structured logging writes each log event as a machine-readable record with named fields instead of a free-text sentence. You will learn how to design a stable JSON schema, carry request context with MDC, control volume with levels and sampling, keep secrets and personal data out of logs, and ship everything to Loki, ELK or CloudWatch Logs for querying.
difficulty: intermediate
minutes: 55
objectives:
  - Explain why structured JSON logs beat free-text logs for search, aggregation and correlation
  - Design a log schema with stable field names, types and required fields
  - Use SLF4J MDC to attach request context and propagate it across threads correctly
  - Choose log levels and apply sampling to control volume and cost
  - Implement redaction so passwords, tokens and personal data never reach the log store
  - Compare Loki, the ELK stack and CloudWatch Logs as aggregation back ends
---

## Introduction

Here is a typical log line from a Java service:

```text
2026-12-11 10:15:30 WARN  PaymentService - Payment for order ord-99 by user u-42 declined after 245ms (code=51)
```

A human reads it easily. Now imagine the questions an on-call engineer asks during an incident: *how many declines per minute in the last hour, grouped by decline code? Which users were affected? What else happened in the request with this order?* Answering from millions of lines like that means writing regular expressions that break the moment someone rewords the message.

**Structured logging** fixes this by writing each event as a record with named fields, usually one JSON object per line:

```json
{"ts":"2026-12-11T10:15:30.123Z","level":"WARN","service":"payment-api","logger":"PaymentService","trace_id":"4bf92f3577b34da6","message":"Payment declined","order_id":"ord-99","user_id":"u-42","decline_code":"51","duration_ms":245}
```

The message stays short and constant; the variable facts become fields. A log store can now filter `level = "WARN" AND decline_code = "51"`, count by `user_id`, and fetch every line with a given `trace_id` across all services. The mental model: **a log line is a row in a table**, and fields are its columns.

This lesson covers the five things that make structured logging work in production: a stable schema, request context, volume control, redaction and aggregation.

## Before you start

- [[c16-observability-foundations]] — where logs fit among the three signals and why context matters.
- Basic Java and Spring Boot; examples use SLF4J, the standard logging facade, with Logback underneath.
- [[c16-correlation-ids]] — how a request ID or trace ID is created and passed between services (introduced here, developed there).

## The intuition

Free-text logs are like a diary: rich, but you must read every page to find all the days it rained. Structured logs are like a spreadsheet with a column called `weather`: you filter the column. The diary can still have a "notes" column, the `message`, but nothing you might want to filter or count should live only inside it.

The spreadsheet only works if everyone uses the same columns. If one service writes `userId`, another `user_id` and a third buries the user in the message, the cross-service filter fails. That is why the schema is the first topic.

## JSON Log Schema & Stable Fields {#c16-json-log-schema}

A **log schema** is the agreed set of field names, types and meanings that every service uses in its log records. **Stable fields** are fields whose name and type never change once released, so queries, dashboards and alerts built on them keep working. Writing JSON is easy; agreeing on the schema is what makes logs queryable across a company.

### Why JSON, one object per line

JSON is the de facto format because every log shipper and store parses it natively. The convention is **newline-delimited JSON** (NDJSON): exactly one complete object per line, with newlines inside values escaped as `\n`. Shippers read line by line, so a multi-line stack trace printed raw would become dozens of separate, broken events. In JSON it is one escaped string field.

### A practical schema

Group fields into three layers:

| Layer | Fields | Notes |
|---|---|---|
| Required core | `ts` (or `@timestamp`), `level`, `service`, `message` | Present on every line; timestamp in UTC ISO-8601 with milliseconds |
| Context | `trace_id`, `span_id`, `request_id`, `user_id`, `tenant_id`, `env`, `version`, `host` | Added automatically from request context and environment |
| Event-specific | `order_id`, `duration_ms`, `decline_code`, `error.type`, `error.message`, `error.stack_trace` | Added by the code that logs the event |

Rules that keep a schema stable:

- **Constant messages, variable fields.** Write `message: "Payment declined"` and put `order_id` in a field. A constant message can itself be grouped and counted ("top 10 messages this hour").
- **Fixed names.** Field names must never be dynamic. `{"user_u42_status": "active"}` creates a new field per user, which bloats the index of stores such as Elasticsearch, where each new field name adds to the mapping. Write `{"user_id": "u42", "status": "active"}`.
- **Fixed types.** If `duration_ms` is a number in one service and the string `"245ms"` in another, Elasticsearch rejects or mis-indexes one of them, and numeric range queries fail. Put units in the name (`duration_ms`, `size_bytes`) and keep values numeric.
- **One naming style.** Pick snake_case or dotted names and apply them everywhere. Adopting an existing standard saves arguments: **Elastic Common Schema (ECS)** uses names like `log.level`, `service.name`, `error.stack_trace`; **OpenTelemetry semantic conventions** use `service.name`, `trace_id`, `http.request.method` ([[c16-otel-semantic-conventions]]).
- **Errors as fields.** Map exceptions to `error.type`, `error.message` and `error.stack_trace` so you can count errors by type.
- **Version the schema.** Adding an optional field is safe. Renaming or retyping a field is a breaking change: add the new field, migrate queries, then remove the old one.

Document the required fields in a platform guide and enforce them in a shared logging library or encoder configuration, not by asking each developer to remember.

### Producing JSON in Java

You rarely format JSON by hand. With Logback, the widely used **logstash-logback-encoder** library provides a `LogstashEncoder` that writes each event as JSON, including MDC entries and structured arguments. Logback itself has shipped a simpler `JsonEncoder` since version 1.3.8. Log4j2 has `JsonTemplateLayout`. And **Spring Boot 3.4** added built-in structured logging: setting `logging.structured.format.console=ecs` (or `logstash`, or `gelf`) in `application.properties` switches console output to JSON with no extra library.

```xml title="logback-spring.xml"
<configuration>
  <appender name="JSON" class="ch.qos.logback.core.ConsoleAppender">
    <encoder class="net.logstash.logback.encoder.LogstashEncoder">
      <customFields>{"service":"payment-api","env":"prod"}</customFields>
    </encoder>
  </appender>
  <root level="INFO">
    <appender-ref ref="JSON"/>
  </root>
</configuration>
```

With that encoder, event-specific fields are added as structured arguments, which also render into the message if it has a placeholder:

```java title="PaymentService.java"
import static net.logstash.logback.argument.StructuredArguments.kv;

log.warn("Payment declined {}", kv("decline_code", code), kv("order_id", orderId));
```

The configuration and call above were not run while writing this lesson; they follow the logstash-logback-encoder documentation. The self-contained example in the next section was run.

In containers, write logs to **stdout**, not files. The container runtime captures stdout, and the platform's agent ships it. This is the twelve-factor convention and avoids filling disks with rotating files.

## MDC / Request Context {#c16-mdc-context}

The **Mapped Diagnostic Context (MDC)** is a per-thread map of key-value pairs that the logging framework automatically adds to every log line written on that thread. You put the request's `trace_id` and `user_id` into the MDC once at the start of a request, and every log statement in every class that handles the request carries them without passing them as parameters. SLF4J defines the API (`org.slf4j.MDC`); Logback and Log4j2 implement it.

### Why it is needed

Without MDC, correlating lines from one request means threading a `requestId` parameter through every method, which nobody does consistently. With MDC, the request filter sets context once:

```java title="RequestContextFilter.java"
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import java.io.IOException;
import java.util.UUID;

public class RequestContextFilter implements Filter {
    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        String id = ((HttpServletRequest) req).getHeader("X-Request-Id");
        MDC.put("request_id", id != null ? id : UUID.randomUUID().toString());
        try {
            chain.doFilter(req, res);
        } finally {
            MDC.clear();   // threads are pooled: never leak context to the next request
        }
    }
}
```

The `finally` block is essential. Servlet containers reuse threads from a pool, so context not cleared from one request appears on the next request's log lines, attributing one user's actions to another. When you use OpenTelemetry's Java agent or Micrometer Tracing in Spring Boot 3, `trace_id` and `span_id` are put into the MDC for you, so the logs join traces with no custom code ([[c16-log-metric-trace-join]]).

### The thread boundary

Because the MDC is stored per thread (internally a `ThreadLocal`), it does **not** follow work handed to another thread. Code submitted to an `ExecutorService`, a `CompletableFuture.supplyAsync`, a `@Async` method or a reactive pipeline runs on a different thread with an empty or, worse, stale MDC. The fix is to **capture** the context on the submitting thread and **restore** it on the worker, then clean up.

The self-contained program below models this with a `ThreadLocal` map (the same mechanism Logback uses) and a tiny JSON logger. It also includes a redaction step used in a later section.

```java title="JsonLog.java"
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Pattern;

public class JsonLog {
    // A tiny stand-in for SLF4J's MDC: one map per thread.
    static final ThreadLocal<Map<String, String>> MDC =
            ThreadLocal.withInitial(LinkedHashMap::new);

    static final Set<String> SECRET_KEYS = Set.of("password", "token", "authorization");
    static final Pattern CARD = Pattern.compile("\\b(\\d{4})\\d{8,11}(\\d{4})\\b");

    static String esc(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    static String redact(String key, String value) {
        if (SECRET_KEYS.contains(key.toLowerCase())) return "[REDACTED]";
        return CARD.matcher(value).replaceAll("$1********$2");
    }

    static void log(String level, String msg, Map<String, String> fields) {
        Map<String, String> all = new LinkedHashMap<>();
        all.put("ts", Instant.parse("2026-12-11T10:15:30.123Z").toString()); // fixed for the demo
        all.put("level", level);
        all.put("service", "checkout-api");
        all.putAll(MDC.get());
        all.put("message", msg);
        all.putAll(fields);
        StringJoiner j = new StringJoiner(",", "{", "}");
        all.forEach((k, v) -> j.add("\"" + esc(k) + "\":\"" + esc(redact(k, v)) + "\""));
        System.out.println(j);
    }

    static Map<String, String> kv(String... pairs) {   // keeps insertion order
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) m.put(pairs[i], pairs[i + 1]);
        return m;
    }

    public static void main(String[] args) throws Exception {
        MDC.get().put("traceId", "4bf92f3577b34da6");
        MDC.get().put("userId", "u-42");
        log("INFO", "Order received", kv("orderId", "ord-99"));
        log("WARN", "Card \"declined\" by issuer",
            kv("card", "4111111111111111", "password", "hunter2"));

        ExecutorService pool = Executors.newSingleThreadExecutor();
        pool.submit(() -> log("INFO", "Async email queued", kv())).get();

        Map<String, String> captured = new LinkedHashMap<>(MDC.get());
        pool.submit(() -> {
            MDC.get().putAll(captured);
            try { log("INFO", "Async email queued", kv()); }
            finally { MDC.remove(); }
        }).get();
        pool.shutdown();
        MDC.remove();
    }
}
```

```output
{"ts":"2026-12-11T10:15:30.123Z","level":"INFO","service":"checkout-api","traceId":"4bf92f3577b34da6","userId":"u-42","message":"Order received","orderId":"ord-99"}
{"ts":"2026-12-11T10:15:30.123Z","level":"WARN","service":"checkout-api","traceId":"4bf92f3577b34da6","userId":"u-42","message":"Card \"declined\" by issuer","card":"4111********1111","password":"[REDACTED]"}
{"ts":"2026-12-11T10:15:30.123Z","level":"INFO","service":"checkout-api","message":"Async email queued"}
{"ts":"2026-12-11T10:15:30.123Z","level":"INFO","service":"checkout-api","traceId":"4bf92f3577b34da6","userId":"u-42","message":"Async email queued"}
```

Lines 1 and 2 carry `traceId` and `userId` without the log calls mentioning them: that is MDC at work. Line 3 is the bug: the task ran on the pool's thread, whose map is empty, so the event cannot be tied to its request. Line 4 is the fix: the submitting thread copies its map, the task installs it, and `finally` removes it so the pooled thread does not leak context into the next task. (The quote inside the message is escaped as `\"`, which is why hand-built JSON is risky and real encoders are preferred.)

In real code, SLF4J provides `MDC.getCopyOfContextMap()` and `MDC.setContextMap(...)` for exactly this capture and restore. Spring offers a `TaskDecorator` for `@Async` executors that does it once for all tasks, and the Micrometer **context-propagation** library handles Reactor and other async APIs ([[c16-async-context]]). Virtual threads (Java 21) each have their own thread-locals, so the same rule applies: context does not cross to a new virtual thread unless you copy it.

For a single block of work, `MDC.putCloseable("order_id", id)` returns an `AutoCloseable` that removes the key at the end of a try-with-resources block, which avoids forgetting cleanup.

## Levels, Sampling & Volume Control {#c16-log-levels-sampling}

**Log levels** label each event with its severity, and the framework drops events below a configured threshold. **Sampling** keeps only a fraction of some events. Together they are the main tools for controlling log **volume**, which in production translates directly into ingestion and storage cost, and into noise that hides the lines you need.

### The levels and what they mean

SLF4J has five levels, from most to least verbose:

| Level | Use for | In production |
|---|---|---|
| `TRACE` | Very fine-grained flow, loop iterations, payload dumps | Off |
| `DEBUG` | Diagnostic detail useful while developing or investigating | Off by default; enable per logger temporarily |
| `INFO` | Significant business or lifecycle events: started, order placed, job finished | On (typical default) |
| `WARN` | Something unexpected that was handled: retry succeeded, fallback used, deprecated input | On |
| `ERROR` | A failure that needs attention: request failed, data not saved | On, and often alerted |

Setting the root level to `INFO` means `INFO`, `WARN` and `ERROR` are written and `DEBUG` and `TRACE` are discarded. Levels are configured per logger name, so `logging.level.com.acme.payment=DEBUG` in Spring Boot turns on debug for one package. Spring Boot Actuator's `/actuator/loggers` endpoint can change a level at runtime without a restart, which is the safe way to get debug detail during an incident and then turn it off.

Two level mistakes are common. **Logging expected outcomes as `ERROR`** (a user typing a wrong password, a 404) floods error dashboards and trains people to ignore them; those are `INFO` or `WARN`, or not logged at all. **Logging the same exception at every layer** as it propagates produces five stack traces for one failure; log it once, where it is handled.

### Cheap disabled logging

Always use parameterised messages: `log.debug("Cart {} has {} items", cartId, items.size())`. The string is only built if `DEBUG` is enabled. Writing `log.debug("Cart " + cartId + ...)` builds the string even when the line is discarded. If computing an argument is itself expensive, guard it with `if (log.isDebugEnabled())`. SLF4J 2.x also has a fluent API (`log.atDebug().setMessage(...).addKeyValue("cart_id", id).log()`) that supports key-value pairs directly.

### Sampling and rate limiting

Some events are useful but too frequent to keep in full. Strategies:

- **Probabilistic sampling**: keep 1% of successful-request access logs; keep 100% of errors. Record the sample rate as a field (`sample_rate: 100`) so counts can be scaled back up.
- **Trace-consistent sampling**: keep all log lines of a request if its trace was sampled, so you never get half a story. Using the trace's sampling decision gives this for free ([[c16-trace-sampling]]).
- **Rate limiting / deduplication**: log a repeated identical warning at most once per minute with a count of suppressed repeats, so a stuck dependency does not emit a million identical lines.
- **Dropping at the edge**: filter health-check and readiness-probe access logs in the shipper or collector; they are often a large share of volume and nearly useless.

### Budget and retention

Treat log volume as a budget per service ([[c16-log-volume-cost]], [[c16-telemetry-budgets]]). Look at which messages or loggers produce the most bytes; usually a few account for most volume. Combine with **retention tiers**: keep full logs searchable for days to a few weeks, archive to cheap object storage for compliance, and turn frequently needed numbers (error counts, decline rates) into metrics rather than querying raw logs for them.

### Asynchronous appenders

Writing logs synchronously means a slow disk or network blocks request threads. Logback's `AsyncAppender` puts events on a bounded queue and writes them from a background thread. By default, when the queue is 80% full it discards `TRACE`, `DEBUG` and `INFO` events to protect the application, and with `neverBlock=true` it drops rather than blocks when full. The trade-off: events still in the queue are lost if the process crashes, so flush on graceful shutdown and do not rely on the very last lines before a hard crash.

## PII Redaction & Secrets in Logs {#c16-pii-redaction}

**PII** (personally identifiable information) is data that identifies a person: names, email addresses, phone numbers, home addresses, government IDs, often IP addresses. **Secrets** are credentials: passwords, API keys, session tokens, `Authorization` headers, private keys. **Redaction** is removing or masking them before a log event leaves the process. Logs are copied to many systems, kept for months and read by many people, so anything sensitive written to a log should be treated as leaked.

### Why it matters

Logs are rarely protected as carefully as the primary database: they are shipped to third-party services, exported to analytics and readable by everyone on call. Regulations such as GDPR (EU personal data) and PCI DSS (payment card data) apply to logs as much as to tables. PCI DSS, for example, forbids storing sensitive authentication data such as CVV after authorisation and requires the card number (PAN) to be unreadable wherever it is stored; showing at most the first six and last four digits is the commonly allowed masked form. A logged password or API key is an incident in itself: it must be rotated, and the logs must be purged where possible.

### Defence in layers

No single control catches everything, so use several:

1. **Do not log it in the first place.** Log identifiers, not objects: `order_id`, not the whole `Order` with its customer's address. Do not log full request or response bodies or headers by default. Override `toString()` on sensitive types (Java records generate `toString()` including every component, so a `record User(String email, String password)` printed in a log leaks both).
2. **Typed wrappers.** Wrap secrets in a type whose `toString()` returns `"****"`, so accidental logging is harmless.
3. **Key-based redaction in the encoder.** Mask values of fields named `password`, `token`, `authorization`, `secret`, `cookie` and so on, whatever code logged them. The program in the MDC section does this: `password` becomes `[REDACTED]`.
4. **Pattern-based redaction.** Regular expressions catch values that slip into free text, such as card-number-like digit runs (the demo masks `4111111111111111` to `4111********1111`), email addresses or `Bearer` tokens. Patterns cost CPU on every line and produce false positives and misses, so they are a safety net, not the main control.
5. **Pipeline redaction.** Collectors such as the OpenTelemetry Collector, Fluent Bit or Logstash can apply redaction rules again before storage, and CloudWatch Logs offers data protection policies that detect and mask sensitive data in log groups.
6. **Access and retention.** Restrict who can read production logs, encrypt them at rest, and keep them no longer than needed.

### Pseudonymisation

Sometimes you need to correlate by person without knowing who they are, for example "are all failures from one customer?". Use an internal opaque ID such as `user_id: "u-42"` rather than an email. If only the email is available, a keyed hash (HMAC with a secret key) gives a stable pseudonym; a plain unkeyed hash of an email can be reversed by hashing a list of known emails. Note that under GDPR pseudonymised data is still personal data, so it reduces risk but does not remove obligations.

### Untrusted input in logs

Logging user input raw can also cause **log injection**: a value containing a newline can forge a fake log line in plain-text logs. JSON encoding escapes newlines and quotes (as the demo's second line shows with `\"`), which largely removes that problem. The 2021 **Log4Shell** vulnerability (CVE-2021-44228) showed a worse case: Log4j 2 versions before 2.15.0 interpreted `${jndi:...}` lookups inside logged strings, letting an attacker who could get a string logged run remote code. Keep logging libraries patched.

## Aggregation: Loki / ELK / CloudWatch Logs {#c16-log-aggregation}

**Log aggregation** means collecting logs from every instance of every service into one central store where they can be searched, filtered and alerted on. With dozens of containers that come and go, logging into machines to `grep` files is impossible: the container that logged the error may no longer exist. The usual flow is app → stdout → node agent → central store → query UI.

```mermaid title="Log aggregation flow"
flowchart LR
  A["App writes JSON to stdout"] --> B["Node agent: Fluent Bit / Alloy / CloudWatch agent"]
  B --> C["Optional processor: OTel Collector / Logstash"]
  C --> D["Store: Loki / Elasticsearch / CloudWatch Logs"]
  D --> E["Query and alert: Grafana / Kibana / Logs Insights"]
```

The agent tails container output, adds metadata (pod, namespace, node), buffers through outages and forwards. Three back ends dominate.

### Grafana Loki

**Loki** indexes only a small set of **labels** (such as `service`, `namespace`, `env`) and stores the log lines themselves as compressed chunks, typically in object storage like S3. A query first selects streams by label, then scans and filters their contents. **LogQL** looks like this:

```text
{service="payment-api", env="prod"} | json | level="ERROR" | decline_code="51"
```

The `| json` stage parses fields at query time. Because there is no full-text index, Loki is cheap to run and ingest, but queries scanning large time ranges are slower. Loki labels obey the same cardinality rule as metrics: putting `user_id` or `trace_id` in a label creates a separate stream per value and hurts performance; such fields stay inside the JSON. Loki pairs naturally with Grafana, Prometheus and Tempo.

### The ELK / Elastic stack

**ELK** is **Elasticsearch** (search engine and store), **Logstash** (processing pipeline) and **Kibana** (UI); lightweight shippers (Beats, or Fluent Bit) usually do collection, and **OpenSearch** is the open-source fork offered by AWS. Elasticsearch builds an **inverted index** over fields, so full-text and field searches across huge volumes are fast, and aggregations power rich dashboards. The cost is heavier ingestion, more storage and more cluster operations (shards, mappings, index lifecycle management). Here schema discipline matters most: inconsistent field types cause mapping conflicts, and dynamic field names cause **mapping explosion**.

### Amazon CloudWatch Logs

**CloudWatch Logs** is AWS's managed log service and the default destination for Lambda, ECS with the `awslogs` driver, and many AWS services. Logs are organised into **log groups** (usually one per application or function) containing **log streams** (one per instance, container or function instance). Important details:

- **Retention** is set per log group, and the default is **never expire**, which quietly accumulates cost. Set it explicitly.
- **Logs Insights** queries JSON fields directly: `fields @timestamp, message | filter level = "ERROR" and decline_code = "51" | stats count() by bin(5m)`.
- **Metric filters** turn matching log events into CloudWatch metrics for alarms.
- **Subscription filters** stream logs in near real time to Lambda, Kinesis or Firehose.
- The **Embedded Metric Format (EMF)** lets a JSON log line carry metric definitions that CloudWatch extracts automatically, so one write produces both a log and a metric.

See [[c15-cloudwatch-logs]] for the AWS details.

### Choosing

| | Loki | Elasticsearch / OpenSearch | CloudWatch Logs |
|---|---|---|---|
| Index | Labels only | Full inverted index | Managed; Insights scans fields at query time |
| Strength | Low cost, simple, Grafana integration | Fast search and analytics at scale | Zero operations on AWS, native integrations |
| Weakness | Slower broad searches; label cardinality limits | Operational and storage cost; mapping management | AWS-specific; per-GB ingestion and per-query scan pricing |
| Fits | Kubernetes teams on Grafana stack | Heavy search and analytics needs | AWS-centric workloads, Lambda |

Whatever the back end, structured JSON with a stable schema is what makes it useful. A well-designed schema can move between back ends; a free-text mess is painful in all of them.

## Worked example: investigating a decline spike

At 10:20 the payment decline-rate alert fires. In Logs Insights (or LogQL in Loki) the engineer filters `service = "payment-api" and message = "Payment declined"` over the last 30 minutes and groups by `decline_code`: code `51` (insufficient funds) is flat, but code `05` rose tenfold. Grouping those by `version` shows they all come from `version = "3.8.1"`, deployed at 10:12. Picking one `trace_id` and querying every service for it shows the checkout service sending the amount in cents to a field that now expects units. The whole investigation used fields, not regexes, and worked across services because they share `service`, `version` and `trace_id`. No log line contained the card number, because the encoder masks it.

## Common mistakes

- **Variable data in the message, not in fields.** Messages become unique and fields are missing. Keep messages constant.
- **Inconsistent names and types across services.** `userId` vs `user_id`, number vs string. Share a library and schema.
- **Not clearing MDC.** Pooled threads leak one request's context into another. Clear in `finally`.
- **Assuming MDC crosses threads.** It does not; capture and restore it for executors, `@Async` and reactive code.
- **Expected events at `ERROR`, and the same exception logged at every layer.** Noise hides real errors.
- **String concatenation in log calls.** Wasted work when the level is disabled; use `{}` placeholders.
- **Logging whole objects, requests or headers.** The usual way passwords, tokens and PII leak.
- **Never-expiring log groups and unfiltered health-check logs.** Silent cost growth.
- **High-cardinality labels in Loki.** Keep IDs in the JSON body.

## Interview perspective

**"Why structured logging?"** Queries by field instead of regex, aggregation and counting, correlation across services by `trace_id`, and stable alerts. Mention the schema and its enforcement.

**"How do you correlate logs across microservices?"** Propagate a trace ID (W3C `traceparent`) or request ID in headers, put it into the MDC at the edge of each service, and include it in every log line through the encoder. Follow-up: *what about async code?* Capture and restore MDC with `getCopyOfContextMap`/`setContextMap`, a `TaskDecorator`, or context-propagation.

**"How do you keep secrets out of logs?"** Do not log bodies or whole objects, mask sensitive types' `toString`, redact by key in the encoder, pattern-redact as a safety net, redact again in the pipeline, restrict access and set retention.

**"Loki vs Elasticsearch?"** Label index plus cheap object storage versus full inverted index; cost and simplicity versus search speed and analytics.

A trap question: *"Should I log the full card number at DEBUG to debug a payment bug?"* No. DEBUG gets turned on in production during incidents, and PCI DSS forbids storing the full PAN in readable form anywhere.

## Practice

1. Rewrite these three log calls with constant messages and fields: `"User " + id + " logged in from " + ip`, `"Retry 3 of 5 for job " + jobId`, `"Export took " + ms + "ms"`.
2. Extend `JsonLog.java` so values that look like email addresses are masked to `j***@example.com`. What false positives might the pattern produce?
3. Write a Spring `TaskDecorator` that copies the MDC into `@Async` tasks and clears it afterwards.
4. Write a Logs Insights or LogQL query that returns the error count per five minutes for one service, grouped by `error.type`.

```quiz
Q: A team logs `{"user_42_cart_total": 99.5}` for each user. What problem does this cause in Elasticsearch?
- [ ] None, JSON is always indexable
- [x] Every user creates a new field name, causing a mapping explosion and making queries across users impossible
- [ ] The value is stored as a string
- [ ] Elasticsearch drops numeric fields
> Field names must be fixed; the varying part (the user) belongs in a value, as `{"user_id": "42", "cart_total": 99.5}`. Dynamic names grow the index mapping without bound and cannot be filtered or aggregated as one field.
```

```quiz
Q: A request handler sets `MDC.put("trace_id", id)` and then calls `CompletableFuture.supplyAsync(...)`. The async task logs a line. What does that line contain?
- [ ] The same trace_id, because MDC is global
- [x] No trace_id (or a stale one from an earlier task on that worker), because MDC is per-thread and not copied automatically
- [ ] An exception is thrown
- [ ] A new random trace_id
> MDC is backed by a ThreadLocal, so the worker thread has its own map. Capture the context with `getCopyOfContextMap()` before submitting and restore it with `setContextMap()` in the task, clearing it in `finally`.
```

```quiz
Q: Which is the most reliable first line of defence against passwords appearing in logs?
- [ ] A regular expression in the log shipper
- [ ] Restricting log retention to 7 days
- [x] Not logging request bodies or whole objects, and redacting known sensitive keys in the encoder
- [ ] Setting the root level to WARN
> Prevention at the source and key-based redaction catch secrets whatever their format. Regexes are a fallback that misses unusual formats, short retention only limits exposure time, and a WARN line can still contain a password.
```

## Quick revision {#quick-revision}

- Structured logging: one JSON object per line (NDJSON), fields instead of prose; log line = table row.
- Schema layers: core (`ts`, `level`, `service`, `message`), context (`trace_id`, `span_id`, `user_id`, `version`, `env`), event fields (`order_id`, `duration_ms`, `error.type`).
- Constant messages; fixed field names (never dynamic); fixed types; units in names; one naming style (ECS or OTel conventions); exceptions as `error.*` fields; rename = breaking change.
- Java: logstash-logback-encoder `LogstashEncoder`, Logback `JsonEncoder` (1.3.8+), Log4j2 `JsonTemplateLayout`, Spring Boot 3.4 `logging.structured.format.console=ecs|logstash|gelf`. Write to stdout in containers.
- **MDC**: per-thread map added to every line. Set at request entry, `MDC.clear()` in `finally`. Not inherited by other threads: capture with `getCopyOfContextMap`, restore with `setContextMap`; `TaskDecorator`, context-propagation. OTel/Micrometer Tracing fill `trace_id`/`span_id`.
- Levels: TRACE < DEBUG < INFO < WARN < ERROR; prod default INFO; change at runtime via `/actuator/loggers`. Expected outcomes are not ERROR; log an exception once.
- Use `{}` placeholders. Sample successful noise, keep all errors, record sample rate; trace-consistent sampling; rate-limit repeats; drop health checks.
- `AsyncAppender`: bounded queue; discards TRACE/DEBUG/INFO when 80% full by default; may lose tail on crash.
- Redaction layers: don't log bodies/objects, safe `toString`, key-based masking, regex safety net, pipeline redaction (CloudWatch data protection), access control and retention. PAN: at most first 6 / last 4. HMAC for pseudonyms. Log4Shell: patch logging libraries.
- **Loki**: label index + compressed chunks, LogQL, low-cardinality labels only. **ELK/OpenSearch**: inverted index, fast search, heavier ops, mapping discipline. **CloudWatch Logs**: groups/streams, retention default never expire, Logs Insights, metric and subscription filters, EMF.

## Key takeaways {#key-takeaways}

- Structured logs turn every event into a queryable record; the message stays constant and the facts go into fields.
- A shared schema with stable names and types, enforced by a library or encoder, is what makes logs useful across services.
- MDC attaches request context to every line automatically, but it is per-thread: clear it after each request and copy it across thread boundaries.
- Levels, sampling, rate limiting and retention keep volume and cost under control without losing the events that matter.
- Assume anything logged is leaked: prevent sensitive data at the source and redact by key in the encoder and again in the pipeline.
- Loki, Elasticsearch and CloudWatch Logs trade cost against search power, and all of them depend on clean structured input.
