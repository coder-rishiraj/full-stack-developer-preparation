---
summary: Spring Boot gives every application a working logging setup — SLF4J as the API, Logback as the engine — and lets you tune it through properties instead of code. You will learn how that stack fits together, how to choose levels and formats, how to write files that rotate, how to emit JSON for log aggregators, how to tag every line of a request with a correlation ID, and how to diagnose a misbehaving or non-starting application.
difficulty: intermediate
minutes: 70
objectives:
  - Explain the roles of SLF4J, Logback and Boot's LoggingSystem, and swap the backend when needed
  - Configure log levels per package and per logger group, from files, environment variables and the command line
  - Set up file logging with size- and time-based rotation and a total size cap
  - Enable Boot 3.4+ structured (JSON) logging and explain what fields it emits
  - Implement request correlation with MDC, including clearing it and propagating it to other threads
  - Diagnose startup and auto-configuration problems with --debug, the condition evaluation report and failure analyzers
---

## Introduction

When a production service misbehaves at 3 a.m., nobody can attach a debugger to it. What you have is what the application wrote down while it ran: its **logs**. A log is a time-ordered stream of records, each saying *when* something happened, *where* in the code, *how serious* it was, and *what* happened. Good logs let an engineer reconstruct the story of a failed request; bad logs are either silent at the moment that mattered or so noisy that the important line is buried among millions.

Writing `System.out.println` everywhere does not scale to that job. It has no notion of severity, so you cannot turn detail on for one package and off for the rest. It has no timestamps, thread names or class names unless you add them by hand. It always writes to standard output, so you cannot send the same record to a file and a JSON pipeline. And every call does its string work even when nobody wants the output.

Spring Boot answers this with a ready-made stack. Your code talks to **SLF4J**, a small logging API. Underneath, **Logback** does the real work of filtering, formatting and writing. Boot configures Logback before your first bean is created, with a readable console format, and exposes the common knobs — levels, patterns, files, rotation, JSON output — as ordinary properties you already know how to set from [[c6-properties]].

This lesson walks through that stack from the bottom up: the facade and backend, levels and groups, console patterns and rotating files, built-in structured logging, correlation IDs with MDC, changing levels on a running instance, and finally the `--debug` switch and the reports Boot prints when it will not start. Logging is one of the three pillars of observability, alongside metrics and traces; [[c6-actuator]] covers the metrics side for Boot, and [[c16-structured-logging]] and [[c16-log-aggregation]] cover what happens to your logs after they leave the process.

## Before you start

- [[c6-properties]] — how Boot reads `application.yml`, environment variables and command-line arguments; every logging setting is a property.
- [[c6-spring-application]] — the startup sequence; logging is initialized very early in it, which explains several rules below.
- [[c6-auto-configuration]] — the condition evaluation report at the end of this lesson is a report on auto-configuration decisions.
- [[c6-filters]] — the usual place to set up per-request logging context.
- [[c3-threadlocal]] — MDC is built on thread-local storage; knowing how `ThreadLocal` behaves in thread pools explains its main pitfall.

## The intuition

Think of logging as a newsroom. Reporters (your classes) file short stories with a priority stamp: routine, notable, urgent. They do not decide which paper prints the story or in what typeface — they hand it to the editor's desk. The editor (Logback) holds a rulebook: "from the payments desk, print everything notable or above; from the database desk, only urgent". Stories that pass go to one or more printing presses (appenders): the console, a file that starts a new volume every day, a JSON feed to a news agency.

SLF4J is the standard form every reporter fills in. Because the form is standard, you could replace the editor's desk with another (Log4j2) without retraining any reporter. Boot is the newspaper owner who sets up the desk with sensible rules on day one and lets you change those rules from a settings sheet.

The analogy breaks in one useful place: a real editor reads every story before rejecting it. A well-written log call is rejected *before* the story is written — the level check happens first, so a disabled `debug` line costs almost nothing. That property shapes how you should write log statements.

## SLF4J, Logback and LoggingSystem {#c6-logging-facade-backend}

Java has several logging libraries — `java.util.logging` (JUL) in the JDK, Log4j2, Logback, and older ones such as Commons Logging. Libraries you depend on were written against different ones. If each wrote output its own way, one application would produce several formats on several destinations with several sets of level settings. The solution the ecosystem settled on is a **facade**: a thin API that code logs against, with the actual implementation plugged in underneath.

**SLF4J** (Simple Logging Facade for Java) is that facade. You obtain a `Logger` for a class and call level methods on it:

```java title="PaymentService.java"
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PaymentService {
    // One logger per class, named after the class: "com.example.pay.PaymentService".
    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    public void charge(String orderId, long cents) {
        log.info("Charging order {} for {} cents", orderId, cents);
        if (cents > 1_000_000) {
            log.warn("Unusually large charge for order {}", orderId);
        }
    }
}
```

The logger's **name** is the fully qualified class name. That matters because names form a hierarchy by their dots: `com.example.pay.PaymentService` is a child of `com.example.pay`, which is a child of `com.example`, and every logger descends from the **root** logger. Settings applied to a parent apply to all its descendants unless a descendant overrides them. This is how one line of configuration can quieten an entire library.

The `{}` markers are **placeholders**. SLF4J replaces them with the arguments only if the record is going to be written. Compare the two calls below in a toy logger that follows the same contract:

```java title="LazyLogging.java"
public class LazyLogging {
    enum Level { TRACE, DEBUG, INFO, WARN, ERROR }

    // A toy logger with the same contract as SLF4J: format only if the level is enabled.
    static class MiniLogger {
        Level threshold = Level.INFO;

        boolean isEnabled(Level level) {
            return level.compareTo(threshold) >= 0;
        }

        void log(Level level, String template, Object... args) {
            if (!isEnabled(level)) return;           // cheap exit, args never formatted
            StringBuilder out = new StringBuilder();
            int argIndex = 0, from = 0, at;
            while ((at = template.indexOf("{}", from)) >= 0 && argIndex < args.length) {
                out.append(template, from, at).append(args[argIndex++]);
                from = at + 2;
            }
            out.append(template.substring(from));
            System.out.println(level + " " + out);
        }
    }

    static int toStringCalls = 0;

    record Order(long id) {
        @Override public String toString() {
            toStringCalls++;
            return "Order#" + id;
        }
    }

    public static void main(String[] args) {
        MiniLogger log = new MiniLogger();
        Order order = new Order(42);

        log.log(Level.DEBUG, "concat: " + order);    // string built before the call
        System.out.println("after concat at DEBUG: toString calls = " + toStringCalls);

        log.log(Level.DEBUG, "placeholder: {}", order); // never formatted
        System.out.println("after placeholder at DEBUG: toString calls = " + toStringCalls);

        log.log(Level.INFO, "Charging {} for {} cents", order, 1999);
        System.out.println("after placeholder at INFO: toString calls = " + toStringCalls);
    }
}
```

```output
after concat at DEBUG: toString calls = 1
after placeholder at DEBUG: toString calls = 1
INFO Charging Order#42 for 1999 cents
after placeholder at INFO: toString calls = 2
```

With concatenation, Java builds the string *before* calling `log`, so `toString()` runs even though the DEBUG line is thrown away. With a placeholder, the logger checks the level first and the argument is never formatted. In a hot loop, or when `toString()` serializes a large object, the difference is real CPU and garbage. Placeholders do not stop the *arguments themselves* from being evaluated — `log.debug("{}", expensiveQuery())` still runs the query. For that case, SLF4J 2.x has a fluent API that takes a supplier, `log.atDebug().addArgument(() -> expensiveQuery()).log("result {}")`, or you can guard with `if (log.isDebugEnabled())`. When the last argument is a `Throwable` with no placeholder left for it, SLF4J prints its stack trace: `log.error("Charge failed for {}", orderId, ex)`.

**Logback** is the implementation Boot uses by default. It is the "editor's desk": it holds logger levels, decides whether each record passes, and hands passing records to **appenders** (console, file, socket and so on), each with an **encoder** or layout that turns the record into bytes. Logback implements the SLF4J API natively, so there is no translation layer between the two.

### What the starter brings

Every Boot starter depends on `spring-boot-starter-logging`, which pulls in three things: Logback (`logback-classic`), the `log4j-to-slf4j` bridge that routes Log4j2 API calls into SLF4J, and the `jul-to-slf4j` bridge that routes `java.util.logging` calls into SLF4J. The bridges are what make the facade idea work in practice: Tomcat logs through JUL, some libraries log through the Log4j2 API, and all of it ends up in the same Logback configuration and the same output. Spring Framework's own code logs through `spring-jcl`, which also forwards to SLF4J when it is present.

### LoggingSystem: Boot's abstraction over backends

Boot does not configure Logback directly from its own startup code. It goes through **`LoggingSystem`**, an abstraction with implementations for Logback, Log4j2 and JUL. At startup Boot picks the first one whose library is on the classpath, in that order. The `LoggingApplicationListener` reacts to the earliest `SpringApplication` events, reads the `logging.*` properties from the `Environment`, and asks the chosen `LoggingSystem` to initialize itself — before the application context, and therefore before any of your beans, exists.

That early timing has two consequences you will meet later. First, logging configuration cannot come from `@PropertySource` on a configuration class, because those sources are added after logging is set up; use `application.yml`, environment variables or command-line arguments. Second, if you supply your own backend configuration file, Boot looks for it by name, in this order of preference for Logback: `logback-spring.xml`, `logback-spring.groovy`, `logback.xml`, `logback.groovy`. Prefer the `-spring` variant. A plain `logback.xml` is read by Logback itself the moment its classes load, before Boot can prepare anything, so Boot's extensions such as `<springProfile>` (profile-specific sections) and `<springProperty>` (reading a value from the `Environment`) do not work in it. You can also point at any file with `logging.config=classpath:my-logging.xml`.

```xml title="logback-spring.xml"
<configuration>
    <!-- Reuse Boot's defaults (patterns, console appender) instead of starting from zero. -->
    <include resource="org/springframework/boot/logging/logback/defaults.xml"/>
    <include resource="org/springframework/boot/logging/logback/console-appender.xml"/>

    <springProfile name="dev">
        <logger name="com.example" level="DEBUG"/>
    </springProfile>

    <root level="INFO">
        <appender-ref ref="CONSOLE"/>
    </root>
</configuration>
```

Once you provide your own file, Boot's property-driven defaults apply only to the extent the file includes them; a common surprise is that `logging.file.name` stops working because the custom file never declares a file appender. Most services never need an XML file at all — properties cover levels, patterns, files, rotation and JSON.

### Swapping the backend

To use Log4j2 instead, exclude the logging starter and add the Log4j2 starter:

```xml title="pom.xml (fragment)"
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-web</artifactId>
    <exclusions>
        <exclusion>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-logging</artifactId>
        </exclusion>
    </exclusions>
</dependency>
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-log4j2</artifactId>
</dependency>
```

Your code does not change, because it only imports `org.slf4j.*`. That is the payoff of the facade. You can force a particular `LoggingSystem` with the system property `org.springframework.boot.logging.LoggingSystem` set to a class name, or to `none` to stop Boot from touching logging at all. Having two SLF4J providers on the classpath (for example Logback and `slf4j-simple`) makes SLF4J warn and pick one; fix the dependency tree rather than living with that warning.

> [!NOTE] Logback and Log4j2 are both fine
> Teams sometimes switch to Log4j2 for its asynchronous loggers. For most services the default Logback setup is fast enough, and staying on the default means less configuration and fewer dependency conflicts. Choose based on a measured need, not reputation.

## Levels, groups and package configuration {#c6-log-levels-groups}

A **log level** is a severity attached to each record. SLF4J defines five, from most to least severe: `ERROR`, `WARN`, `INFO`, `DEBUG`, `TRACE`. Each logger has a **threshold**; a record is written only if its level is at least as severe as the threshold. A logger set to `INFO` writes `ERROR`, `WARN` and `INFO`, and silently drops `DEBUG` and `TRACE`. In Boot's properties you may also write `FATAL` (treated as `ERROR` by Logback) and `OFF` (write nothing).

Choosing a level for a log statement is a promise about how the reader should react:

| Level | Meaning for the reader | Example |
|---|---|---|
| `ERROR` | Something failed and someone may need to act | Payment gateway returned 500 after all retries |
| `WARN` | Unexpected but handled; watch for patterns | Retry 2 of 3 succeeded; config value deprecated |
| `INFO` | Notable lifecycle or business event | Application started on port 8080; order 42 shipped |
| `DEBUG` | Detail useful when investigating | Cache miss for key `user:17`; chosen pricing rule |
| `TRACE` | Step-by-step internals, very high volume | Every row mapped; every header read |

Boot's default threshold is `INFO` for everything. That is why a fresh app prints its startup banner and "Started ... in 2.1 seconds" but none of Spring's internal decisions.

### Setting levels per logger

Because logger names are hierarchical, you set levels by name prefix under `logging.level`:

```yaml title="application.yml"
logging:
  level:
    root: WARN                          # everything not listed below
    com.example: INFO                   # all of your code
    com.example.pay.PaymentService: DEBUG
    org.hibernate.SQL: DEBUG            # each SQL statement Hibernate sends
    org.springframework.web: INFO
```

Resolution walks up the name: for `com.example.pay.PaymentService` the most specific configured entry is the class itself, so it logs at `DEBUG`; `com.example.pay.Refunds` has no entry of its own nor for `com.example.pay`, so it inherits `INFO` from `com.example`; `io.netty.Channel` falls through to `root` and logs only `WARN` and above. A child's explicit level always overrides its parent's, in both directions — you can make a noisy child quieter than its parent, too.

The same keys work from every property source. On the command line: `--logging.level.org.springframework.web=DEBUG`. As an environment variable: `LOGGING_LEVEL_ORG_SPRINGFRAMEWORK_WEB=DEBUG`. Relaxed binding lower-cases environment variable names, so an environment variable can only target a package, never a class name with capitals such as `PaymentService`; use a config file or `SPRING_APPLICATION_JSON` for that.

### Logger groups

Some areas of concern span several unrelated packages. To debug "everything about the embedded Tomcat" you would otherwise need to list `org.apache.catalina`, `org.apache.coyote` and `org.apache.tomcat` every time. A **logger group** gives a set of loggers one name:

```yaml title="application.yml"
logging:
  group:
    tomcat: org.apache.catalina, org.apache.coyote, org.apache.tomcat
    payments: com.example.pay, com.acme.gatewayclient
  level:
    tomcat: TRACE
    payments: DEBUG
```

Setting a level on a group sets it on every member. Boot predefines two groups. **`web`** covers Spring's HTTP and Spring MVC packages (`org.springframework.core.codec`, `org.springframework.http`, `org.springframework.web`, `org.springframework.boot.actuate.endpoint.web` and `org.springframework.boot.web.servlet.ServletContextInitializerBeans`). **`sql`** covers `org.springframework.jdbc.core`, `org.hibernate.SQL` and `org.jooq.tools.LoggerListener`. So `logging.level.web=DEBUG` shows each request being mapped to a controller method and each message converter chosen, and `logging.level.sql=DEBUG` shows the SQL your repositories send.

> [!WARNING] DEBUG and TRACE can leak data
> `org.hibernate.SQL` at `DEBUG` prints statements; `org.hibernate.orm.jdbc.bind` at `TRACE` (Hibernate 6) prints the bound parameter *values* — emails, names, sometimes tokens. HTTP client and web loggers at `TRACE` may print headers including `Authorization`. Enable these briefly, on a scoped logger, and never as a permanent production default. See [[c16-pii-redaction]].

### Choosing levels in practice

A sensible production baseline is `root: INFO` (or `WARN` for very chatty stacks), your own code at `INFO`, and specific libraries turned down when they are noisy. Log at `INFO` what an operator would want in a timeline of the service: startup, shutdown, configuration that was chosen, and business events at a rate the log pipeline can afford. Log exceptions once, at the place that decides what to do about them; logging the same exception at every layer it passes through creates five stack traces for one failure. [[c16-log-levels-sampling]] goes further into level discipline and sampling across a fleet.

## Console patterns, files and rotation {#c6-log-patterns-files}

Out of the box, Boot writes to the console only, in a pattern designed for humans. A line from a Boot 3.4 application looks like this:

```output
2026-11-29T10:15:02.118Z  INFO 48211 --- [orders] [           main] c.e.orders.OrdersApplication             : Started OrdersApplication in 2.304 seconds (process running for 2.71)
```

Reading left to right: the timestamp with millisecond precision; the level, padded to five characters so columns align; the process ID; a `---` separator; the application name from `spring.application.name` in square brackets (Boot 3.3 and later, controlled by `logging.include-application-name`); the thread name, padded; the logger name, abbreviated so `com.example.orders` becomes `c.e.orders`; and after the colon, the message. When Micrometer Tracing is active (Boot 3.4 and later), a correlation section with the trace and span IDs appears after the thread. Exact spacing varies between Boot versions; do not write parsers against the human pattern — that is what structured logging is for.

On a terminal that supports it, levels are coloured. Boot decides automatically; force it with `spring.output.ansi.enabled=always` or `never`.

### Customizing the pattern

The pattern is a Logback **conversion pattern**: literal text mixed with `%` conversion words. Common words are `%d` (date), `%level` or `%p` (level), `%thread` or `%t`, `%logger{36}` (logger name abbreviated to about 36 characters), `%msg` or `%m`, `%n` (newline), `%X{key}` (an MDC value, covered below) and `%ex` (the exception). Padding works like `printf`: `%-5level` left-aligns the level in five characters.

```yaml title="application.yml"
logging:
  pattern:
    console: "%d{HH:mm:ss.SSS} %-5level [%thread] %logger{30} [%X{requestId:-}] %msg%n"
    dateformat: "yyyy-MM-dd'T'HH:mm:ss.SSSXXX"   # used by the default patterns
    level: "%5p"                                  # how the level column is rendered
```

`logging.pattern.console` replaces the whole console pattern; `logging.pattern.dateformat` and `logging.pattern.level` adjust pieces of the *default* pattern without rewriting it. `%X{requestId:-}` means "the MDC value `requestId`, or empty if absent" — the `:-` syntax supplies a default.

### Writing to a file

Set exactly one of two properties to add a file appender:

| Property | Effect |
|---|---|
| `logging.file.name=/var/log/orders/orders.log` | Write to this exact file (relative paths are relative to the working directory) |
| `logging.file.path=/var/log/orders` | Write `spring.log` inside this directory |

If both are set, `logging.file.name` wins. The file receives the same levels as the console; there is no separate file threshold through properties. Its pattern is `logging.pattern.file`, which by default matches the console pattern without colours.

### Rotation

A log file that only grows will eventually fill the disk and stop the service — or worse, stop whatever else shares the disk. **Rotation** closes the current file at some boundary, renames it, optionally compresses it, and starts a fresh one; **retention** deletes old archives. Boot's Logback default rolls when the file reaches 10 MB and keeps archives for 7 days. Tune it with `logging.logback.rollingpolicy.*`:

```yaml title="application.yml"
logging:
  file:
    name: /var/log/orders/orders.log
  logback:
    rollingpolicy:
      file-name-pattern: "${LOG_FILE}.%d{yyyy-MM-dd}.%i.gz"   # the default pattern
      max-file-size: 50MB       # roll when the active file reaches this size
      max-history: 14           # keep this many days (periods) of archives
      total-size-cap: 2GB       # delete oldest archives beyond this total
      clean-history-on-start: false
```

The file name pattern decides the time boundary and the archive names. `%d{yyyy-MM-dd}` rolls daily; `%i` is an index for several size-based rolls within one day; a `.gz` suffix makes Logback compress archives. With the settings above, a busy day produces `orders.log.2026-11-28.0.gz`, `orders.log.2026-11-28.1.gz` and so on. `max-history` counts periods of the date pattern (days here), not files. `total-size-cap` defaults to `0`, meaning no cap — set one, because `max-history` alone cannot bound disk use on a day when traffic spikes.

> [!TIP] In containers, prefer standard output
> On Kubernetes or ECS the platform collects each container's standard output and ships it to the log store. Writing files inside the container duplicates that work, uses ephemeral disk that vanishes on restart, and needs its own rotation. The usual setup is console only, in JSON, with the platform doing collection. Files are for virtual machines and bare-metal hosts where an agent tails them.

### Asynchronous appending

Every write to the console or a file happens on the thread that called `log.info`. If the disk stalls, request threads stall. Logback's `AsyncAppender` puts records on an in-memory queue and writes them from a background thread, which lowers latency on request threads. The costs: records still in the queue are lost if the JVM is killed abruptly, and by default it drops `TRACE`, `DEBUG` and `INFO` records when the queue is 80% full. It requires a `logback-spring.xml`; there is no property for it.

## Built-in structured logging {#c6-structured-logging-boot}

The human pattern is easy to read in a terminal and hard to process by machine. A log store that receives `2026-11-29T10:15:02.118Z  INFO 48211 --- [orders] [main] ...` must parse it with a regular expression that breaks when someone adds a field or a message contains a newline. **Structured logging** writes each record as a self-describing object — in practice, one JSON object per line — with named fields for timestamp, level, logger, thread, message and any context. The store indexes the fields directly, so you can query `log.level:ERROR AND requestId:"9f2c"` without parsing.

Before Boot 3.4 this needed a third-party encoder such as `logstash-logback-encoder` and a custom `logback-spring.xml`. **Since Boot 3.4**, it is a property:

```yaml title="application.yml"
spring:
  application:
    name: orders
logging:
  structured:
    format:
      console: ecs      # ecs, gelf or logstash
      # file: logstash  # the file appender can use a different format
```

Three formats are built in:

| Format | Origin | Typical consumer |
|---|---|---|
| `ecs` | Elastic Common Schema | Elasticsearch, Kibana, OpenSearch |
| `gelf` | Graylog Extended Log Format | Graylog |
| `logstash` | Field layout of `logstash-logback-encoder` | Logstash pipelines and many generic stores |

With `ecs`, a startup line becomes a single JSON object (shown here wrapped for reading; it is one line in reality):

```output
{"@timestamp":"2026-11-29T10:15:02.118Z","log.level":"INFO","process.pid":48211,
"process.thread.name":"main","service.name":"orders","log.logger":"c.e.orders.OrdersApplication",
"message":"Started OrdersApplication in 2.304 seconds","ecs.version":"8.11"}
```

The field names follow the chosen schema: ECS uses dotted names such as `log.level` and `service.name`; Logstash uses `@timestamp`, `level`, `logger_name`, `thread_name`. Service identity comes from `spring.application.name` (and `spring.application.version` or `logging.structured.ecs.service.*` properties where supported). The logger name in the JSON is the full class name; abbreviation is only for the human pattern — the line above abbreviates it only to keep the example short.

### Context fields come for free

Every entry in the MDC at the time of the call is added as a field, and so are SLF4J 2 **key-value pairs** attached through the fluent API:

```java title="OrderService.java (fragment)"
log.atInfo()
   .addKeyValue("orderId", order.id())
   .addKeyValue("amountCents", order.amountCents())
   .log("Order placed");
```

In a structured format this produces `"orderId":42,"amountCents":1999` alongside `"message":"Order placed"`. Key-value pairs are better than baking values into the message text, because the store can filter and aggregate on them, and the message stays a constant string that groups identical events together. With the human pattern, key-value pairs are not shown unless the pattern includes them (`%kvp`), so do not move information you need into them while still logging in plain text.

### Customizing the output

Boot 3.5 added property-level control over the JSON members: `logging.structured.json.include` and `.exclude` to filter members, `.rename` to change a member's name, and `.add` to add constant members such as an environment name. Stack traces can be shortened with `logging.structured.json.stacktrace.*`. For full control, implement `StructuredLogFormatter<ILoggingEvent>` and set `logging.structured.format.console` to its fully qualified class name; Boot instantiates it and uses it for every record. Check the documentation for your exact version before relying on these, since this feature has grown in each minor release.

> [!IMPORTANT] JSON is for machines; keep a readable profile for humans
> A common setup is human-readable output in the `dev` profile and `ecs` or `logstash` in deployed environments: put `logging.structured.format.console` in `application-prod.yml`. Developers reading JSON in a terminal miss problems they would spot in the plain pattern.

## MDC and correlation IDs {#c6-mdc-correlation}

A web service handles many requests at once, each on its own thread, and their log lines interleave in the output. When a customer reports "my checkout failed at 10:15", you need every line from *that one request* — from the controller, the service, the repository, the HTTP client — and none from the other two hundred requests running at the same moment. Adding an ID parameter to every method so it can be logged would pollute every signature in the code base.

The **Mapped Diagnostic Context (MDC)** solves this. It is a map of string keys to string values that belongs to the current thread. Code early in the request puts an ID into it; every log statement on that thread afterwards can include the value automatically, through `%X{requestId}` in a pattern or as a JSON field in structured logging. A **correlation ID** is such an ID: a value that ties together all records belonging to one unit of work, often also sent onward to other services in an HTTP header so their logs share it.

The standard place to set it is a servlet filter, because a filter wraps the entire request (see [[c6-once-per-request-filter]]):

```java title="CorrelationIdFilter.java"
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)   // run before other filters so they log with the ID too
public class CorrelationIdFilter extends OncePerRequestFilter {
    static final String HEADER = "X-Request-Id";

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res,
                                    FilterChain chain) throws ServletException, IOException {
        String id = req.getHeader(HEADER);
        if (id == null || id.isBlank() || id.length() > 64) {
            id = UUID.randomUUID().toString();   // do not trust absent or oversized input
        }
        MDC.put("requestId", id);
        res.setHeader(HEADER, id);               // let the client quote it in a bug report
        try {
            chain.doFilter(req, res);
        } finally {
            MDC.remove("requestId");             // the thread goes back to the pool next
        }
    }
}
```

Walk through it. The filter reuses an incoming ID if an upstream gateway already assigned one, so a request keeps the same ID across services; otherwise it generates one. It validates the header because it is client input that will be written to logs. It returns the ID in the response so a user or frontend can report it. And it removes the value in `finally` — the most important line in the class.

### Why the `finally` matters: threads are reused

The MDC is stored in a `ThreadLocal`. Tomcat serves requests from a pool of reusable threads (see [[c6-thread-per-request]]). If request A puts `req-A` into the MDC and nobody removes it, the thread returns to the pool still carrying `req-A`, and the next request served on that thread logs under the wrong ID. The second pitfall is the reverse: when work moves to *another* thread — an `@Async` method, a `CompletableFuture`, an executor — that thread has its own, empty MDC. This plain-Java program reproduces both, using a `ThreadLocal` map in place of SLF4J's MDC:

```java title="MdcLeak.java"
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class MdcLeak {
    // A tiny stand-in for SLF4J's MDC: one map per thread.
    static final ThreadLocal<Map<String, String>> MDC =
            ThreadLocal.withInitial(HashMap::new);

    static void log(String msg) {
        String id = MDC.get().getOrDefault("requestId", "-");
        System.out.println("[" + Thread.currentThread().getName() + "] [" + id + "] " + msg);
    }

    // Copies the caller's context into the worker thread, then restores it.
    static Runnable withContext(Runnable task) {
        Map<String, String> captured = new HashMap<>(MDC.get());
        return () -> {
            Map<String, String> previous = MDC.get();
            MDC.set(new HashMap<>(captured));
            try {
                task.run();
            } finally {
                MDC.set(previous);
            }
        };
    }

    public static void main(String[] args) throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor(r -> new Thread(r, "worker"));

        // 1. Request A sets the id on the worker thread and forgets to clear it.
        pool.submit(() -> { MDC.get().put("requestId", "req-A"); log("handled A"); }).get();
        // 2. Request B never sets an id, but the reused thread still carries req-A.
        pool.submit(() -> log("handled B")).get();

        // 3. Handing work to another thread loses the caller's context entirely.
        pool.submit(() -> MDC.get().clear()).get();
        MDC.get().put("requestId", "req-C");
        log("request C starts");
        pool.submit(() -> log("async part of C, no propagation")).get();
        // 4. Wrapping the task copies the context across.
        pool.submit(withContext(() -> log("async part of C, propagated"))).get();
        pool.submit(() -> log("next task on worker")).get();

        pool.shutdown();
        pool.awaitTermination(1, TimeUnit.SECONDS);
    }
}
```

```output
[worker] [req-A] handled A
[worker] [req-A] handled B
[main] [req-C] request C starts
[worker] [-] async part of C, no propagation
[worker] [req-C] async part of C, propagated
[worker] [-] next task on worker
```

Line 2 is the leak: request B is logged as `req-A`. Line 4 is the lost context: the async part of request C has no ID. Line 5 shows the fix — `withContext` captures a copy of the caller's map when the task is *created* and installs it on the worker when the task *runs*, restoring the worker's previous state afterwards, so line 6 is clean. The single-thread pool makes this output deterministic; with a larger pool the same leaks happen, just less predictably.

In Spring you rarely write `withContext` yourself. The equivalent is a **`TaskDecorator`**: Boot's auto-configured `ThreadPoolTaskExecutor` (used by `@Async`) applies a `TaskDecorator` bean if you define one. A minimal one calls `MDC.getCopyOfContextMap()` on the submitting thread and `MDC.setContextMap(...)` then `MDC.clear()` on the worker. Spring Framework 6.1 also ships `ContextPropagatingTaskDecorator`, which uses the Micrometer context-propagation library to carry MDC, tracing and security context together. [[c6-task-context-propagation]] covers this in depth, and [[c3-scoped-vs-threadlocal]] explains why scoped values fit virtual threads better than thread-locals.

### Trace IDs replace hand-made correlation IDs

If your service uses Micrometer Tracing (with a Brave or OpenTelemetry bridge, plus Actuator), every incoming request already has a **trace ID** and a **span ID**, and Boot puts them into the MDC as `traceId` and `spanId`. In Boot 3.4 and later the default console pattern shows them in the correlation section, and structured formats include them as fields. Trace IDs also propagate to downstream services through the W3C `traceparent` header, so a single ID joins logs across the whole call chain and links each log line to its trace. In that setup a custom `X-Request-Id` filter is often redundant; keep it only if clients or gateways depend on that header. See [[c16-correlation-ids]], [[c16-mdc-context]] and [[c16-log-metric-trace-join]].

> [!MISTAKE] Putting user data into the MDC
> Everything in the MDC is written on *every* line of the request. A user's email or session token placed there for convenience ends up thousands of times in the log store. Use opaque identifiers — a user ID, a tenant ID — never secrets or personal data.

## Runtime log-level changes {#c6-runtime-loggers}

Levels in `application.yml` are read at startup. During an incident you often need more detail *now*, from the instance that is misbehaving — and a restart may destroy the very state you wanted to observe. Boot lets you change a logger's level on a running application through the Actuator **`loggers` endpoint**, without a restart.

Add `spring-boot-starter-actuator` and expose the endpoint (only `health` is exposed over HTTP by default; see [[c6-endpoint-exposure]]):

```yaml title="application.yml"
management:
  endpoints:
    web:
      exposure:
        include: health,loggers
```

`GET /actuator/loggers` lists every logger and group with two fields: `configuredLevel` (set explicitly, or `null`) and `effectiveLevel` (what actually applies after inheritance). `GET /actuator/loggers/com.example.pay` shows one:

```json title="GET /actuator/loggers/com.example.pay"
{ "configuredLevel": null, "effectiveLevel": "INFO" }
```

To change it, `POST` a JSON body with the new level:

```bash title="terminal"
curl -X POST http://localhost:8081/actuator/loggers/com.example.pay \
     -H 'Content-Type: application/json' \
     -d '{"configuredLevel":"DEBUG"}'
# Response: 204 No Content. Later, to go back to inheriting from the parent:
curl -X POST http://localhost:8081/actuator/loggers/com.example.pay \
     -H 'Content-Type: application/json' -d '{"configuredLevel":null}'
```

From the next log call onward, `com.example.pay` and every logger under it write `DEBUG` records. Groups work the same way: posting to `/actuator/loggers/sql` changes every member of the `sql` group. Under the hood the endpoint calls `LoggingSystem.setLogLevel(name, level)`, and you can inject `LoggingSystem` and call the same method from your own admin code if you need to.

Three properties of this mechanism shape how you use it. The change is **in memory**: a restart reverts to the configured levels, which is usually what you want for incident debugging. It is **per instance**: with ten replicas behind a load balancer, posting to the service URL changes one random replica; you must target each instance (for example by pod IP) or use a tool that fans out. And it is **powerful**: anyone who can call it can turn on `TRACE` for loggers that print request bodies or SQL parameters, or flood the disk. Treat `loggers` as an administrative endpoint — expose it only on an internal management port and require an admin role ([[c6-actuator-security]]). Set a reminder to revert; a forgotten `DEBUG` on a hot path costs money in log volume ([[c16-log-volume-cost]]).

## --debug and startup reports {#c6-startup-debug}

Two kinds of startup puzzles are common in Boot. In the first, the application starts but does something unexpected: an auto-configured bean you expected is missing, or one you did not want appeared. In the second, it does not start at all. Boot has a tool for each.

### Debug mode and the condition evaluation report

Start the application with `--debug` (or `java -jar app.jar --debug`, or `debug=true` in properties, or the environment variable `DEBUG=true`). Debug mode does **not** set every logger to `DEBUG` — that would bury the output. It turns on `DEBUG` for a selected set of core loggers (the embedded container, Hibernate and Spring Boot itself) and, most usefully, prints the **condition evaluation report** after the context starts. `--trace` does the same with `TRACE` for those core loggers and is rarely needed.

The report lists, for every auto-configuration class, whether its conditions matched and why:

```output
============================
CONDITIONS EVALUATION REPORT
============================

Positive matches:
-----------------
   DataSourceAutoConfiguration matched:
      - @ConditionalOnClass found required classes 'javax.sql.DataSource', ... (OnClassCondition)

Negative matches:
-----------------
   RedisAutoConfiguration:
      Did not match:
         - @ConditionalOnClass did not find required class
           'org.springframework.data.redis.core.RedisOperations' (OnClassCondition)

   DataSourceAutoConfiguration.EmbeddedDatabaseConfiguration:
      Did not match:
         - EmbeddedDataSource found supported pooled data source (EmbeddedDatabaseCondition)

Exclusions:
-----------
   None

Unconditional classes:
----------------------
   org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration
```

(Abridged; a real report runs to hundreds of lines.) Read it by searching for the feature you are puzzled about. **Positive matches** say what was configured and which condition allowed it. **Negative matches** say what was skipped and the exact reason: a class missing from the classpath (you forgot a dependency), a property not set, or `@ConditionalOnMissingBean` backing off because *you* defined a bean of that type. **Exclusions** lists auto-configurations removed with `exclude`. This turns "why is there no `RedisTemplate`?" from guesswork into a one-line answer. The same information is available on a running application from the Actuator `conditions` endpoint. [[c6-auto-config-backoff]] explains the conditions themselves.

### When startup fails: failure analyzers

If startup throws, Boot runs its **failure analyzers** — components that recognise common exceptions and translate them into a short diagnosis. Instead of a 120-line stack trace about a `BindException`, you get:

```output
***************************
APPLICATION FAILED TO START
***************************

Description:

Web server failed to start. Port 8080 was already in use.

Action:

Identify and stop the process that's listening on port 8080 or configure this application
to listen on another port.
```

Built-in analyzers cover a port already in use, a missing `DataSource` URL ("Failed to configure a DataSource: 'url' attribute is not specified"), no unique bean for an injection point, circular references, and invalid `@ConfigurationProperties` values, among others. You can add your own by implementing `FailureAnalyzer` (usually by extending `AbstractFailureAnalyzer<YourException>`) and registering it in `META-INF/spring.factories` under `org.springframework.boot.diagnostics.FailureAnalyzer`. When no analyzer matches, Boot logs the full stack trace, and if the failure happened during context refresh it adds a hint: re-run with debug enabled to see the condition evaluation report. Read a raw stack trace from the bottom "Caused by" upward — the deepest cause is usually the real problem.

### Other startup diagnostics

Two more tools help with slow, rather than broken, startups. The `ApplicationStartup` hook records timed steps of context startup; configure `new BufferingApplicationStartup(2048)` on the `SpringApplication` and read the steps from the Actuator `startup` endpoint to see which bean took eight seconds to initialize. And `logging.level.org.springframework.boot.context.config=TRACE` shows which config files were found and loaded — the first thing to check when a property seems to be ignored.

## How it works internally

The sequence below shows what happens from `main` to the first log line written by a bean.

```mermaid title="Logging initialization during startup"
sequenceDiagram
    participant Main as main()
    participant SA as SpringApplication
    participant LAL as LoggingApplicationListener
    participant LS as LogbackLoggingSystem
    participant Ctx as ApplicationContext
    Main->>SA: run(args)
    SA->>LAL: ApplicationStartingEvent
    LAL->>LS: get(classLoader), beforeInitialize()
    SA->>LAL: ApplicationEnvironmentPreparedEvent
    LAL->>LS: initialize(logging.config or defaults)
    LAL->>LS: apply logging.level.* and logging.group.*
    SA->>Ctx: create and refresh
    Ctx->>Ctx: beans log through SLF4J into Logback
    SA->>LAL: ContextClosedEvent
    LAL->>LS: cleanUp()
```

At `ApplicationStartingEvent` — before configuration files are even read — the listener finds the `LoggingSystem` for the classpath and lets it prepare (Logback's default configuration is quietened so it does not print before Boot's). Once the `Environment` is ready, the listener initializes the system: it loads a `logback-spring.xml` if present, otherwise builds Boot's default configuration programmatically from the `logging.*` properties (patterns, file appender, rolling policy, structured format). It then applies levels and groups. Only after that does the application context start, so every bean's log calls hit a fully configured Logback.

Inside Logback, a call such as `log.debug("x={}", x)` goes through a fast path: the logger's effective level is cached, so the check is a comparison of two integers. If it fails, the call returns. If it passes, Logback creates a logging event (capturing timestamp, thread name, a snapshot of the MDC map and any key-value pairs), passes it through any turbo filters and appender filters, and calls each attached appender. Each appender's encoder formats the event — applying the conversion pattern, or producing JSON — and writes bytes to its output stream. The rolling file appender checks its triggering policy on each write and performs a rollover (rename, compress in the background, delete per retention) when the boundary is crossed.

## In real systems

A typical Boot service in production on Kubernetes logs JSON to standard output (`logging.structured.format.console=ecs` in the production profile), with `root` at `INFO` and a few noisy libraries turned down. The container runtime writes standard output to node files; an agent such as Fluent Bit or the OpenTelemetry Collector ships them to Elasticsearch, Loki or a vendor; dashboards and alerts query by fields. Every record carries `service.name`, `traceId` and `spanId`, so an engineer can jump from an alert on a metric to the traces of slow requests and from a trace to its log lines.

Request handling sets context once — trace IDs automatically, plus a tenant or user ID from a filter after authentication — and async boundaries use a context-propagating `TaskDecorator`. Log statements use constant messages with key-value pairs, which keeps message text groupable and the values queryable. On virtual machines without a platform collector, the same service writes to a rotating file with a `total-size-cap` and an agent tails it.

During incidents, operators raise a single package to `DEBUG` on one instance through the `loggers` endpoint on the internal management port, gather what they need, and reset it. Teams that need to redact data do it at two layers: never logging sensitive fields in the first place, and a pipeline processor that masks patterns (card numbers, tokens) as a safety net.

## Trade-offs and alternatives

| Choice | Benefits | Costs |
|---|---|---|
| Plain console pattern | Readable by humans, zero setup | Fragile to parse; context hidden in text |
| Structured JSON (Boot 3.4+) | Queryable fields; context and key-value pairs included | Hard to read raw; slightly larger records |
| File appender with rotation | Works without a platform collector | Disk management, agent needed, duplicate effort in containers |
| `AsyncAppender` | Request threads do not block on I/O | Records lost on hard kill; drops low levels when full |
| Custom `logback-spring.xml` | Full control: multiple appenders, filters, async | You now own config that properties would have handled |
| Log4j2 instead of Logback | Fast async loggers, different plugin ecosystem | Extra dependency setup; less common in Boot projects |

Logs are not always the right signal. To count events or measure latency, use metrics: incrementing a counter is far cheaper than writing and indexing a line per event, and percentiles over millions of requests are not something you compute from logs ([[c16-metrics]]). To see the path and timing of a request across services, use traces ([[c16-tracing]]). Logs are best for the detailed, discrete facts — what decision was made, what input caused an error — that the other two signals cannot hold.

## Common mistakes

- **Concatenating strings in log calls.** `log.debug("user=" + user)` builds the string even when `DEBUG` is off. Use placeholders: `log.debug("user={}", user)`.
- **Logging and rethrowing at every layer.** One failure produces several stack traces and inflated error counts. Log where the exception is handled; elsewhere, wrap with context and rethrow.
- **Swallowing the exception object.** `log.error("Failed: " + ex.getMessage())` loses the stack trace and the cause chain. Pass the exception as the last argument: `log.error("Charge failed for {}", orderId, ex)`.
- **Using `logback.xml` with Spring features.** `<springProfile>` is silently not applied in `logback.xml`. Rename it to `logback-spring.xml`.
- **Expecting `@PropertySource` to configure logging.** Logging is initialized before those sources load. Put `logging.*` keys in `application.yml`, environment variables or arguments.
- **Not clearing the MDC.** Pooled threads carry stale IDs into unrelated requests. Always remove MDC keys in a `finally` block.
- **Assuming MDC follows `@Async`.** New threads start with an empty MDC. Configure a `TaskDecorator` or context propagation.
- **Rotating without a size cap.** `max-history` limits days, not bytes. Add `total-size-cap`.
- **Leaving `DEBUG`/`TRACE` on in production.** Costs money, slows the service, and may log secrets. Enable narrowly and revert.
- **Thinking `--debug` sets everything to `DEBUG`.** It enables a handful of core loggers and the condition report. To debug your own package, set its level.

## Interview perspective

**"What is SLF4J and why not use Logback directly?"** SLF4J is an API; Logback is an implementation. Coding against the facade means libraries and your code share one logging pipeline, and the backend can be swapped (to Log4j2) without code changes. Strong answers mention the bridges (`jul-to-slf4j`, `log4j-to-slf4j`) that route other libraries' logging into the same place.

**"How do you change log levels in a Boot application?"** `logging.level.<logger>` in config, environment variables or arguments; groups for multi-package areas; at runtime through the Actuator `loggers` endpoint. Follow-up: "Why can't an environment variable set a level for one class?" — environment variable names are lower-cased during relaxed binding, so they can only express package names.

**"Why use placeholders instead of concatenation?"** Formatting is deferred until after the level check. Good candidates add that arguments are still evaluated, and mention suppliers or `isDebugEnabled()` for expensive ones.

**"How would you trace a single request through your logs?"** MDC with a correlation or trace ID set in a filter, cleared in `finally`, propagated to async work with a `TaskDecorator`, forwarded downstream in a header. With Micrometer Tracing, trace IDs do this automatically. A strong signal is mentioning the thread-pool leak without being prompted.

**"An auto-configured bean is missing. How do you find out why?"** Run with `--debug` and read the negative matches in the condition evaluation report, or query the `conditions` endpoint.

## Practice

1. Write `application.yml` so that the whole app logs at `WARN`, your `com.shop` packages at `INFO`, the class `com.shop.checkout.PriceCalculator` at `TRACE`, and Hibernate's SQL at `DEBUG` using a predefined group. Which of these could you also set through an environment variable?
2. Configure file logging to `/var/log/shop/app.log` that rolls daily and at 100 MB, compresses archives, keeps 30 days and never uses more than 5 GB.
3. A teammate's `@Async` email sender logs without a `requestId`, and occasionally logs a *different* request's ID. Explain both symptoms and write the `TaskDecorator` that fixes them.
4. Switch a service to ECS JSON logging in production only, keeping readable output locally. Then add an `orderId` key-value pair to the "order placed" log line and describe how it appears in each mode.
5. Your app fails with "No qualifying bean of type 'RestClient.Builder'". Describe the steps you would take using `--debug` and the condition evaluation report.

```quiz
Q: A class logs with log.debug("Loaded {}", catalog) while its logger's effective level is INFO. What happens?
- [ ] The message is formatted, then discarded by the appender
- [x] The level check fails first, so catalog.toString() is never called and nothing is written
- [ ] The message is written, because placeholders bypass level checks
- [ ] SLF4J throws because DEBUG is disabled
> SLF4J loggers compare the call's level with the effective level before doing any formatting. Placeholder substitution happens only for enabled levels, which is why placeholders are cheaper than concatenation. The argument expression catalog itself is still evaluated, but that is just a reference here.
```

```quiz
Q: You put a <springProfile name="prod"> block in src/main/resources/logback.xml, and it has no effect. Why?
- [ ] springProfile only works in YAML files
- [ ] The prod profile must be activated through logging.config
- [x] Logback reads logback.xml itself before Boot initializes, so Boot's extensions are unavailable; the file must be named logback-spring.xml
- [ ] Logback does not support profiles
> Boot's extensions such as springProfile and springProperty are processed only when Boot loads the configuration. Logback finds logback.xml on its own at class-loading time, so those tags are not understood there. Renaming to logback-spring.xml lets Boot control the load.
```

```quiz
Q: A filter calls MDC.put("requestId", id) but never removes it. What is the most likely symptom in production?
- [ ] A memory leak that crashes the JVM within minutes
- [ ] Requests fail with IllegalStateException
- [x] Later requests served by the same pooled thread are logged with an earlier request's ID
- [ ] Nothing, because Tomcat clears thread-locals between requests
> MDC is thread-local and Tomcat reuses worker threads. Nothing resets the map between requests, so a request that sets no ID, or reads it before setting, inherits the previous request's value. The fix is MDC.remove or MDC.clear in a finally block.
```

```quiz
Q: What does starting a Boot application with --debug do?
- [ ] Sets the root logger to DEBUG
- [ ] Attaches a remote debugger on port 5005
- [x] Enables DEBUG on a set of core loggers and prints the condition evaluation report
- [ ] Disables auto-configuration so you can see the raw context
> Debug mode is targeted: core loggers for the container, Hibernate and Boot, plus the report showing which auto-configurations matched and why. Setting root to DEBUG would flood the output, and remote debugging is a JVM option (-agentlib:jdwp), unrelated to --debug.
```

```quiz
Q: You POST {"configuredLevel":"DEBUG"} to /actuator/loggers/com.example on a service with six replicas behind a load balancer. What is the result?
- [ ] All six replicas switch to DEBUG and keep it after restart
- [x] Only the replica that received the request switches to DEBUG, and only until it restarts
- [ ] All six replicas switch, but only until restart
- [ ] The change is written to application.yml
> The endpoint calls LoggingSystem.setLogLevel inside the process that handled the request. Nothing is shared between replicas or persisted. To change several instances you must call each one directly.
```

## Quick revision {#quick-revision}

- Code logs to **SLF4J**; **Logback** is Boot's default backend; `spring-boot-starter-logging` adds Logback plus `jul-to-slf4j` and `log4j-to-slf4j` bridges.
- **`LoggingSystem`** abstracts Logback/Log4j2/JUL; `LoggingApplicationListener` configures it before the context exists, so `@PropertySource` cannot configure logging.
- Use `logback-spring.xml` (not `logback.xml`) for `<springProfile>` and `<springProperty>`; `logging.config` points to a custom file.
- Switch to Log4j2: exclude `spring-boot-starter-logging`, add `spring-boot-starter-log4j2`.
- Levels: `ERROR > WARN > INFO > DEBUG > TRACE`; default `INFO`; `logging.level.<name>`; children inherit and may override.
- Groups: `logging.group.<name>=pkg1,pkg2`; built-in `web` and `sql`.
- Environment variables can set package levels only (names are lower-cased).
- Placeholders defer formatting; arguments are still evaluated; pass exceptions as the last argument.
- `logging.pattern.console/file/level/dateformat`; `%X{key:-}` prints MDC values.
- `logging.file.name` or `logging.file.path`; rotation defaults 10 MB / 7 days; set `total-size-cap`.
- Boot 3.4+: `logging.structured.format.console|file = ecs | gelf | logstash`; MDC and SLF4J key-value pairs become fields; Boot 3.5 adds `logging.structured.json.*` customization.
- MDC is thread-local: set in a filter, remove in `finally`, propagate with a `TaskDecorator`; Micrometer Tracing adds `traceId`/`spanId`.
- `/actuator/loggers/{name}` POST `{"configuredLevel":"DEBUG"}`; in-memory, per instance; secure it.
- `--debug`: core loggers at DEBUG + condition evaluation report; failure analyzers print Description/Action on startup failure.

## Key takeaways {#key-takeaways}

- Log through the SLF4J API and let Boot configure the backend; you can then change levels, formats and even the backend without touching code.
- Levels are thresholds on a hierarchy of logger names: configure broadly at the root, narrowly where you need detail, and treat `DEBUG`/`TRACE` in production as temporary.
- In containers, write JSON to standard output with Boot's built-in structured logging; on hosts, write rotating files with a total size cap.
- MDC attaches request context to every line, but only on the current thread — always clear it, and propagate it deliberately across thread boundaries.
- The `loggers` endpoint changes levels live on one instance until restart, which makes it ideal for incidents and dangerous if left unsecured.
- When Boot surprises you at startup, `--debug` and the condition evaluation report explain auto-configuration decisions, and failure analyzers explain why it would not start.
