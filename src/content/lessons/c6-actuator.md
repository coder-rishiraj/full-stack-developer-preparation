---
summary: Spring Boot Actuator adds production endpoints to an application — health, metrics, loggers, configuration and more — so orchestrators, monitoring systems and operators can see inside a running service. You will learn how endpoints are modelled, exposed and secured, how health checks aggregate into liveness and readiness probes for Kubernetes, how Micrometer metrics are published, and how to write your own health indicators and endpoints.
difficulty: intermediate
minutes: 75
objectives:
  - Explain the Actuator endpoint model and the difference between an endpoint being accessible and being exposed
  - Configure exposure, access levels and a separate management port so only intended endpoints are reachable
  - Implement a HealthIndicator and predict the aggregated status and HTTP code of the health endpoint
  - Design liveness and readiness probes, and choose what each one should and should not check
  - Publish custom Micrometer metrics and read them through the metrics and Prometheus endpoints
  - Secure sensitive endpoints with Spring Security and write a custom Actuator endpoint
---

## Introduction

Once a service is deployed, many parties need to ask it questions. Kubernetes needs to know whether a pod is alive and whether it is ready for traffic. Prometheus needs request counts and latencies every fifteen seconds. An on-call engineer needs to know which configuration value won, which beans exist, or what every thread is doing right now. Without help, each team writes its own `/status` controller, its own metrics code and its own admin pages, each slightly different and each a possible security hole.

**Spring Boot Actuator** standardizes all of this. Adding one dependency, `spring-boot-starter-actuator`, gives the application a set of **endpoints** — `health`, `info`, `metrics`, `loggers`, `env`, `threaddump` and around twenty more — that report on or control the running process. They are reachable over HTTP under `/actuator` and, optionally, over JMX (Java Management Extensions). Health checks for the database, disk, Redis and other dependencies are configured automatically based on what is on the classpath. Metrics are collected through **Micrometer**, a vendor-neutral metrics library, and can be exported to Prometheus, Datadog, CloudWatch and others.

Actuator is also one of the easiest ways to leak secrets from a service. The `env` endpoint can show configuration values, `heapdump` returns the entire memory of the process, and `loggers` lets a caller change behaviour. For that reason almost nothing is exposed over HTTP by default, and a large part of this lesson is about deciding what to open, to whom, and on which port.

The lesson builds up in order: the endpoint model; exposure, access and the management port; health contributors; liveness and readiness; health groups; the Micrometer bridge; securing endpoints; and writing your own endpoint.

## Before you start

- [[c6-auto-configuration]] — Actuator's endpoints and health indicators are auto-configured beans with conditions.
- [[c6-properties]] — every Actuator setting is a `management.*` property.
- [[c6-logging]] — the `loggers` endpoint changes log levels at runtime; that lesson covers the logging side.
- [[c9-security-filter-chain]] — securing endpoints uses an ordinary `SecurityFilterChain`.
- [[c14-kubernetes]] — useful for the probes section: what a pod is and how a Service routes traffic to it.

## The intuition

Think of a modern car. The driver uses the steering wheel and pedals — the application's normal API. But the car also has a diagnostic port under the dashboard. A mechanic plugs in a reader and gets engine health, fault codes, sensor values, and can even reset some settings. The port uses a standard protocol, so any garage's reader works with any car.

Actuator is that diagnostic port for a Boot application, and Micrometer is the standard protocol for the sensor readings. Kubernetes is a mechanic who checks two warning lights every few seconds; Prometheus is a logger recording sensor values continuously; an engineer is a mechanic with a laptop. Where the analogy fails is the important part: a car's port is inside the cabin, but an HTTP endpoint is reachable by anyone who can reach the port number. Actuator therefore makes you choose explicitly which readings are offered and to whom.

## The Actuator endpoint model {#c6-actuator-endpoints}

An **endpoint** in Actuator is a named unit of management functionality — `health`, `metrics`, `loggers` — defined once, independently of how it is reached. The same endpoint can be served over HTTP and over JMX. Each endpoint has an **id** (`health`), which becomes the HTTP path (`/actuator/health`) and the JMX name, and a set of **operations**:

| Operation type | Annotation | HTTP method | Purpose |
|---|---|---|---|
| Read | `@ReadOperation` | `GET` | Return information |
| Write | `@WriteOperation` | `POST` | Change something; arguments come from the JSON body |
| Delete | `@DeleteOperation` | `DELETE` | Remove something |

Parameters annotated `@Selector` become path segments. The `loggers` endpoint, for example, has a read operation with no parameters (`GET /actuator/loggers`, list all), a read operation with a selector (`GET /actuator/loggers/com.example`, one logger), and a write operation with a selector and a body field (`POST /actuator/loggers/com.example` with `{"configuredLevel":"DEBUG"}`).

This model is why Actuator can apply uniform rules: exposure, access control and security all operate on endpoint ids and operation types rather than on individual URLs.

### The built-in endpoints

Adding the starter makes these available (some only when their supporting library or bean is present):

| Id | What it does | Sensitivity |
|---|---|---|
| `health` | Aggregated health status and, optionally, per-component details | Low (status only) |
| `info` | Arbitrary application info: build, git, Java, OS | Low to medium |
| `metrics` | Micrometer meters, browsable by name and tag | Medium |
| `prometheus` | All metrics in Prometheus text format (needs `micrometer-registry-prometheus`) | Medium |
| `loggers` | View and change log levels | High (write) |
| `env` | All property sources and their values (values masked by default) | High |
| `configprops` | All `@ConfigurationProperties` beans and bound values (masked by default) | High |
| `beans` | Every bean in the context and its dependencies | Medium |
| `conditions` | The condition evaluation report for auto-configuration | Medium |
| `mappings` | All `@RequestMapping` routes | Medium |
| `threaddump` | Stack traces of every thread | Medium |
| `heapdump` | An HPROF heap dump file of the JVM | Very high |
| `scheduledtasks` | `@Scheduled` tasks and their triggers | Low |
| `httpexchanges` | Recent HTTP requests (needs an `HttpExchangeRepository` bean) | High |
| `startup` | Startup steps (needs `BufferingApplicationStartup`) | Low |
| `shutdown` | Gracefully shuts the application down | Very high (write) |

Two of these deserve a word here. **`info`** is a place to publish facts about the build. It aggregates `InfoContributor` beans: `build` (from `META-INF/build-info.properties`, generated by the Maven or Gradle plugin's `build-info` goal), `git` (from `git.properties`), and opt-in contributors `env` (properties under `info.*`, enabled with `management.info.env.enabled=true`), `java`, `os` and `process`. Knowing exactly which commit is running in production is worth the two lines of build configuration. **`heapdump`** is the reverse: a heap dump contains every string in memory, including passwords, tokens and customer data, and producing one can pause the JVM for seconds. Treat it as never-expose unless you have a controlled process for it.

### Accessible versus exposed

Two separate switches decide whether an endpoint can be used. An endpoint is **accessible** if access control allows its operations at all — if not, its bean is not even created. It is **exposed** if it is published over a particular technology (HTTP or JMX). An endpoint is reachable only when it is both. By default, every endpoint except `shutdown` is accessible, but only `health` is exposed over HTTP (and over JMX). That is why a new Actuator app answers `/actuator/health` and returns 404 for `/actuator/env`. The next section shows how to change both switches.

`GET /actuator` itself returns a **discovery page** listing links to every exposed endpoint — a quick way to check what you have actually opened:

```json title="GET /actuator"
{
  "_links": {
    "self":   { "href": "http://localhost:8081/actuator", "templated": false },
    "health": { "href": "http://localhost:8081/actuator/health", "templated": false },
    "health-path": { "href": "http://localhost:8081/actuator/health/{*path}", "templated": true }
  }
}
```

## Exposure, access and the management port {#c6-endpoint-exposure}

The previous section introduced the two switches. This section shows how to set them, and how to move Actuator onto its own port so network rules can separate it from public traffic.

### Exposure

Exposure is configured per technology with include and exclude lists of endpoint ids:

```yaml title="application.yml"
management:
  endpoints:
    web:
      exposure:
        include: health,info,prometheus,loggers
        # exclude: env,beans
      base-path: /actuator          # the default; "/" is not allowed when sharing the app port
    jmx:
      exposure:
        exclude: "*"                # turn off JMX exposure entirely
```

`include: "*"` exposes every accessible endpoint, and `exclude` always wins over `include`, so `include: "*"` with `exclude: env,heapdump` exposes everything except those two. In YAML, quote the `*`, because a bare `*` has special meaning. A wildcard is convenient on a developer laptop and a serious mistake on a public port: it exposes `env`, `configprops`, `heapdump` and every endpoint added by future dependency upgrades. In production, list ids explicitly.

The environment-variable form is the same key under relaxed binding: `MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE=health,prometheus`.

### Access (Boot 3.4 and later)

Since Boot 3.4, access is expressed with three levels: `none` (endpoint not available at all), `read-only` (only `@ReadOperation`s are allowed) and `unrestricted` (all operations). Set a default for every endpoint, then override per endpoint:

```yaml title="application.yml"
management:
  endpoints:
    access:
      default: none                 # opt-in model: nothing unless named below
  endpoint:
    health:
      access: read-only
    prometheus:
      access: read-only
    loggers:
      access: read-only             # can view levels, cannot change them
```

`management.endpoints.access.max-permitted` caps what any endpoint may be granted, which lets a platform team enforce "read-only at most" across services regardless of what individual configs say. Before Boot 3.4 the equivalent was a boolean `management.endpoint.<id>.enabled` and `management.endpoints.enabled-by-default`; those properties still work but are deprecated. `read-only` access for `loggers` is a useful middle ground: operators can see effective levels but nobody can change them over HTTP.

### Masking values

The `env` and `configprops` endpoints show property *keys* always, but since Boot 3.0 they replace every *value* with `******` by default, because values contain passwords and connection strings. The setting `management.endpoint.env.show-values` (and the same for `configprops`) can be `never` (default), `when-authorized` (only to authenticated users, optionally with specific roles) or `always`. Never use `always` outside local development. For the same reason, `health` details are hidden by default, as covered later.

### A separate management port

By default Actuator shares the application's port: `/actuator/health` sits next to `/api/orders`. Many teams move it to its own port:

```yaml title="application.yml"
server:
  port: 8080            # public API traffic
management:
  server:
    port: 8081          # Actuator only
    # address: 127.0.0.1  # optionally bind to one interface
```

Boot then starts a second embedded web server (a child context) that serves only Actuator endpoints. The benefit is network-level isolation: the Kubernetes Service or load balancer for the public API forwards to 8080 only, while Prometheus and the kubelet reach 8081 on the pod network, and a `NetworkPolicy` or security group can block 8081 from everything else. A mistake in Actuator configuration is then not instantly exploitable from the internet. Setting `management.server.port=-1` disables HTTP access to Actuator altogether. Separate ports reduce exposure, but they do not replace authentication for sensitive endpoints — anything inside the cluster can still reach 8081.

> [!WARNING] A separate port changes what liveness means
> If probes call the management port, they can succeed while the main server is wedged or not yet listening, because a different server answers them. Boot can add the probe paths to the main port too (`management.endpoint.health.probes.add-additional-paths=true` serves `/livez` and `/readyz` on the application port). Pointing probes at those paths checks the server that actually handles traffic.

## HealthContributor and HealthIndicator {#c6-health-contributors}

The `health` endpoint answers one question for machines: should I treat this instance as working? It does so by asking a set of **health contributors** — one per dependency or concern — and combining their answers into one **status**.

The basic contributor is a **`HealthIndicator`**: a bean with one method, `health()`, that returns a `Health` object holding a `Status` and optional details. Boot auto-configures indicators for what it finds: `db` (runs a validation query or `Connection.isValid` against each `DataSource`), `diskSpace` (free space above a threshold, 10 MB by default), `ping` (always up), and `redis`, `mongo`, `elasticsearch`, `rabbit`, `cassandra`, `mail` and others when those libraries and beans are present. Each can be turned off with `management.health.<name>.enabled=false`.

### Statuses and aggregation

Four statuses are built in: `UP`, `DOWN`, `OUT_OF_SERVICE` (deliberately taken out, for example for maintenance) and `UNKNOWN`. The **status aggregator** combines components by severity using the order `DOWN`, `OUT_OF_SERVICE`, `UP`, `UNKNOWN`: the overall status is the first status in that list that any component reports. The HTTP response code then follows a **status mapping**: `DOWN` and `OUT_OF_SERVICE` return `503 Service Unavailable`, everything else `200 OK`. Load balancers and probes usually look only at the HTTP code, so this mapping is what actually takes an instance out of rotation.

The following plain-Java program models the default aggregation and mapping so you can try combinations:

```java title="HealthAggregation.java"
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public class HealthAggregation {
    // Boot's default severity order: the first status in this list that any
    // component reports becomes the overall status.
    static final List<String> ORDER = List.of("DOWN", "OUT_OF_SERVICE", "UP", "UNKNOWN");

    static int httpStatus(String status) {
        return switch (status) {
            case "DOWN", "OUT_OF_SERVICE" -> 503;   // default mapping
            default -> 200;
        };
    }

    static String aggregate(Map<String, String> components) {
        return ORDER.stream()
                .filter(components::containsValue)
                .findFirst()
                .orElse("UNKNOWN");
    }

    static void report(String label, Map<String, Supplier<String>> indicators) {
        Map<String, String> results = new LinkedHashMap<>();
        indicators.forEach((name, check) -> {
            String status;
            try {
                status = check.get();
            } catch (RuntimeException ex) {
                status = "DOWN";   // an indicator that throws is reported DOWN
            }
            results.put(name, status);
        });
        String overall = aggregate(results);
        System.out.println(label + ": " + results + " -> " + overall
                + " (HTTP " + httpStatus(overall) + ")");
    }

    public static void main(String[] args) {
        Map<String, Supplier<String>> healthy = new LinkedHashMap<>();
        healthy.put("db", () -> "UP");
        healthy.put("diskSpace", () -> "UP");
        report("all good", healthy);

        Map<String, Supplier<String>> dbDown = new LinkedHashMap<>(healthy);
        dbDown.put("db", () -> { throw new IllegalStateException("connection refused"); });
        report("db throws", dbDown);

        Map<String, Supplier<String>> maintenance = new LinkedHashMap<>(healthy);
        maintenance.put("search", () -> "OUT_OF_SERVICE");
        report("maintenance", maintenance);

        Map<String, Supplier<String>> unknownOnly = new LinkedHashMap<>(healthy);
        unknownOnly.put("cache", () -> "UNKNOWN");
        report("one unknown", unknownOnly);
    }
}
```

```output
all good: {db=UP, diskSpace=UP} -> UP (HTTP 200)
db throws: {db=DOWN, diskSpace=UP} -> DOWN (HTTP 503)
maintenance: {db=UP, diskSpace=UP, search=OUT_OF_SERVICE} -> OUT_OF_SERVICE (HTTP 503)
one unknown: {db=UP, diskSpace=UP, cache=UNKNOWN} -> UP (HTTP 200)
```

The second case shows the rule that matters most: **one `DOWN` component makes the whole instance `DOWN` and returns 503**. That is correct when the component is essential, and harmful when it is not — a recommendations service being down should not make your checkout service look dead. The last case shows that `UNKNOWN` ranks below `UP`, so an indicator that cannot decide does not fail the instance. Both the order and the mapping are configurable (`management.endpoint.health.status.order` and `management.endpoint.health.status.http-mapping.*`), which is how you add a custom status such as `DEGRADED`.

### What the endpoint returns

By default `GET /actuator/health` returns only the overall status: `{"status":"UP"}`. Details are controlled by `management.endpoint.health.show-details` (and `show-components` for the component list without details), each `never` (default), `when-authorized` or `always`:

```json title="GET /actuator/health (show-details: always)"
{
  "status": "UP",
  "components": {
    "db": { "status": "UP", "details": { "database": "PostgreSQL", "validationQuery": "isValid()" } },
    "diskSpace": { "status": "UP", "details": { "total": 62671097856, "free": 41838436352,
                   "threshold": 10485760, "path": "/app/.", "exists": true } },
    "ping": { "status": "UP" }
  }
}
```

Details can reveal database products, versions, hostnames and exception messages. Use `when-authorized` with `management.endpoint.health.roles` so only operators see them; probes and load balancers need only the status code. A single component can be queried directly: `GET /actuator/health/db`.

### Writing your own indicator

Write one when the application depends on something Boot does not check, such as a payment gateway or a licence server. The bean name, minus a `HealthIndicator` suffix, becomes the component name:

```java title="PaymentGatewayHealthIndicator.java"
import java.time.Duration;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

@Component   // appears as "paymentGateway" in the health response
public class PaymentGatewayHealthIndicator implements HealthIndicator {
    private final PaymentClient client;

    public PaymentGatewayHealthIndicator(PaymentClient client) {
        this.client = client;
    }

    @Override
    public Health health() {
        long start = System.nanoTime();
        try {
            client.ping(Duration.ofMillis(500));   // a cheap call with a short timeout
            long ms = (System.nanoTime() - start) / 1_000_000;
            return Health.up().withDetail("latencyMs", ms).build();
        } catch (Exception ex) {
            return Health.down(ex).build();          // adds an "error" detail
        }
    }
}
```

`PaymentClient` stands for your own client class. Three design choices are deliberate. The check is a cheap call (a ping or a `HEAD` request), not a real payment. It has a short timeout, because the health endpoint calls every indicator on every request, and a probe that hangs for 30 seconds is worse than one that fails quickly. And exceptions become `DOWN` rather than escaping (Boot would also report an escaping exception as `DOWN`, but handling it yourself lets you shape the details). `AbstractHealthIndicator` is a convenient base class that does the try/catch for you: you implement `doHealthCheck(Health.Builder builder)` and throw on failure. Since Boot 3.1, indicators slower than `management.endpoint.health.logging.slow-indicator-threshold` (10 seconds by default) are logged as a warning.

Related types complete the picture. A **`CompositeHealthContributor`** groups several contributors under one name, for example one per shard (`/actuator/health/shards/eu1`). A **`ReactiveHealthIndicator`** returns `Mono<Health>` for WebFlux applications. Whether your custom indicator should affect the overall status at all is a design decision covered under health groups below and in [[c12-dependency-probes]].

## Liveness, readiness and availability states {#c6-liveness-readiness}

Kubernetes checks each container with **probes** — periodic HTTP requests (or commands) whose result decides what the platform does. Two matter here, and they answer different questions:

| Probe | Question | Action on failure |
|---|---|---|
| **Liveness** | Is this process broken beyond self-repair? | Kill and restart the container |
| **Readiness** | Can this instance serve requests right now? | Remove it from Service endpoints; no restart |

Mixing them up causes outages. Suppose the liveness probe includes the database check. The database has a two-minute blip. Every pod's liveness fails, Kubernetes restarts every pod, and they all reconnect at once when the database returns — a **restart storm** that turns a short dependency problem into a full outage, while restarting fixed nothing because the pods were not broken. The rule: liveness checks only the application's own internal state; readiness may reflect whether it can usefully serve.

### Availability states in Boot

Boot models these as **application availability** states, held by an `ApplicationAvailability` bean:

- **`LivenessState`**: `CORRECT` or `BROKEN`.
- **`ReadinessState`**: `ACCEPTING_TRAFFIC` or `REFUSING_TRAFFIC`.

Boot moves through them during the lifecycle automatically. Once the application context has refreshed, liveness becomes `CORRECT`. Once all `ApplicationRunner` and `CommandLineRunner` beans have run, readiness becomes `ACCEPTING_TRAFFIC` — so a runner that warms a cache delays readiness until it finishes, which is exactly what you want. When graceful shutdown begins, readiness becomes `REFUSING_TRAFFIC`, so the platform stops sending new requests while in-flight ones complete ([[c6-graceful-shutdown]]).

```mermaid title="Availability states through the application lifecycle"
stateDiagram-v2
    [*] --> Starting
    Starting --> LiveNotReady: "context refreshed (Liveness CORRECT)"
    LiveNotReady --> Ready: "runners finished (Readiness ACCEPTING_TRAFFIC)"
    Ready --> LiveNotReady: "app publishes REFUSING_TRAFFIC"
    LiveNotReady --> Ready: "app publishes ACCEPTING_TRAFFIC"
    Ready --> ShuttingDown: "graceful shutdown (REFUSING_TRAFFIC)"
    Ready --> Broken: "app publishes Liveness BROKEN"
    Broken --> [*]: "platform restarts container"
    ShuttingDown --> [*]
```

### Exposing the states as probes

Boot exposes the states as two health groups, `liveness` and `readiness`, at `/actuator/health/liveness` and `/actuator/health/readiness`. They are enabled automatically when Boot detects it is running on Kubernetes (it checks for the `*_SERVICE_HOST` and `*_SERVICE_PORT` environment variables Kubernetes injects), and anywhere else with `management.endpoint.health.probes.enabled=true`. By default, the liveness group contains only the `livenessState` contributor and the readiness group only `readinessState` — external dependencies are deliberately not included. A matching deployment:

```yaml title="deployment.yaml (fragment)"
containers:
  - name: orders
    image: registry.example.com/orders:1.4.2
    ports:
      - containerPort: 8080
    livenessProbe:
      httpGet: { path: /livez, port: 8080 }      # add-additional-paths=true
      periodSeconds: 10
      failureThreshold: 3
    readinessProbe:
      httpGet: { path: /readyz, port: 8080 }
      periodSeconds: 5
      failureThreshold: 2
    startupProbe:
      httpGet: { path: /livez, port: 8080 }
      periodSeconds: 5
      failureThreshold: 30                        # up to 150 s for a slow start
```

The **startup probe** holds off the other two until it first succeeds, so a slow-starting JVM is not killed by liveness during startup. Without it you would have to set a long initial delay on liveness, which also delays detection of real failures later.

### Changing state from your code

The application can change its own state by publishing an `AvailabilityChangeEvent`. Typical uses: refuse traffic while a large cache reloads, or declare liveness broken when an internal invariant is violated and only a restart can recover.

```java title="CacheReloader.java"
import org.springframework.boot.availability.AvailabilityChangeEvent;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class CacheReloader {
    private final ApplicationEventPublisher events;
    private final PriceCache cache;

    public CacheReloader(ApplicationEventPublisher events, PriceCache cache) {
        this.events = events;
        this.cache = cache;
    }

    public void reload() {
        AvailabilityChangeEvent.publish(events, this, ReadinessState.REFUSING_TRAFFIC);
        try {
            cache.reloadAll();   // requests would see half-loaded data during this
        } finally {
            AvailabilityChangeEvent.publish(events, this, ReadinessState.ACCEPTING_TRAFFIC);
        }
    }
}
```

`PriceCache` is a placeholder for your own class. While `reloadAll()` runs, `/actuator/health/readiness` returns `503` with `{"status":"OUT_OF_SERVICE"}`, and Kubernetes stops routing to this pod after the readiness failure threshold is reached. Other beans can react to state changes with `@EventListener` methods that take an `AvailabilityChangeEvent<ReadinessState>`, and can query the current state from `ApplicationAvailability`. Be careful about publishing `REFUSING_TRAFFIC` on every replica at once — if all pods reload together, the service has no ready pods.

> [!INTERVIEW] Should readiness include the database?
> It depends on what readiness failure achieves. If the database is shared by all replicas, it is down for all of them, so failing readiness everywhere removes every pod and clients get connection errors instead of a clear 503 from your app. Including it helps only when the failure is specific to some instances (one pod's connection pool is broken). Many teams keep readiness to the app's own state and handle dependency failures with timeouts, circuit breakers and error responses. Saying "it depends, and here is why" is the strong answer.

## Health groups {#c6-health-groups}

A **health group** is a named subset of health contributors with its own settings, served at `/actuator/health/<group>`. The `liveness` and `readiness` probes from the previous section are two predefined groups; you can define your own. Groups solve the problem that one health status cannot serve every consumer: Kubernetes wants a narrow check, a load balancer may want a slightly wider one, and an operator dashboard wants every component with full details.

```yaml title="application.yml"
management:
  endpoint:
    health:
      show-details: never                # the main endpoint stays terse
      group:
        readiness:
          include: readinessState, db    # widen the default readiness group
        deep:
          include: "*"
          exclude: diskSpace
          show-details: when-authorized
          roles: OPS
        lb:
          include: ping, db
          additional-path: "server:/healthz"   # also served on the main port
```

Each group takes `include` and `exclude` lists of contributor names (including `"*"`), and may override `show-details`, `show-components`, `roles`, the status order and the HTTP status mapping. A component can belong to several groups. Membership does not change which indicators exist; it only changes which ones each URL aggregates. A request to `/actuator/health/deep` aggregates every contributor except `diskSpace`, and shows details only to authenticated users with role `OPS`. `additional-path` publishes a group on the main server (`server:`) or management server (`management:`) at a path outside `/actuator`, which is how the `/livez` and `/readyz` paths work.

Two cautions. First, the *main* `/actuator/health` still aggregates every contributor regardless of groups — if something external such as a load balancer polls it, a non-essential indicator going `DOWN` still produces 503 there. Point each consumer at a group designed for it. Second, a group that includes `db` inherits all the concerns from the readiness discussion: decide deliberately which dependencies may take instances out of rotation. [[c12-dependency-probes]] and [[d4-health-check-routing]] discuss these choices at the system level.

## Micrometer metrics bridge {#c6-micrometer-bridge}

Health says whether an instance works; **metrics** say how well — requests per second, latency percentiles, error rates, pool usage, memory. Boot's metrics support is built on **Micrometer**, which plays the same role for metrics that SLF4J plays for logging: your code records measurements against a neutral API, and a **registry** for a specific monitoring system formats and ships them. Actuator auto-configures a `MeterRegistry` bean and wires it to whatever registry libraries are on the classpath.

### Meters

A **meter** is a named measurement with **tags** (key/value dimensions). The main kinds:

| Meter | Measures | Example |
|---|---|---|
| `Counter` | A count that only goes up | Orders placed, payments failed |
| `Timer` | Count, total time and max of durations; optionally a histogram for percentiles | Latency of a gateway call |
| `Gauge` | A current value sampled when read | Queue size, cache entries |
| `DistributionSummary` | Distribution of non-time values | Payload sizes in bytes |

Boot registers many meters for you: `http.server.requests` (a timer for every Spring MVC or WebFlux request, tagged with `method`, `uri` template, `status`, `outcome` and `exception`), `jvm.memory.used`, `jvm.gc.pause`, `jvm.threads.live`, `process.cpu.usage`, `hikaricp.connections.active`, `logback.events` (log lines per level), `executor.*` for auto-configured executors, and client metrics for `RestClient`/`RestTemplate`/`WebClient` built from Boot's builders. Since Boot 3.0 most of these come from the **Observation API**, which records a timer and, if tracing is present, a span from the same instrumentation.

Business metrics are yours to add. Inject `MeterRegistry` and register meters once, at construction:

```java title="CheckoutService.java"
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Service;

@Service
public class CheckoutService {
    private final Counter placed;
    private final Counter declined;
    private final Timer gatewayTimer;
    private final PaymentClient gateway;

    public CheckoutService(MeterRegistry registry, PaymentClient gateway) {
        this.gateway = gateway;
        this.placed = Counter.builder("orders.placed").register(registry);
        this.declined = Counter.builder("orders.payment.declined")
                .tag("provider", "acme")   // a small, fixed set of values
                .register(registry);
        this.gatewayTimer = Timer.builder("payment.gateway.latency")
                .publishPercentileHistogram()   // lets Prometheus compute p95/p99
                .register(registry);
    }

    public void checkout(Order order) {
        boolean ok = gatewayTimer.record(() -> gateway.charge(order));
        if (ok) placed.increment(); else declined.increment();
    }
}
```

`Order` and `PaymentClient` stand for your own types (here `charge` returns a `boolean`). Tags must have **bounded cardinality**: `provider` has a handful of values, which is fine; a tag holding the order ID or user ID would create a new time series per value and can overwhelm the monitoring system ([[c16-high-cardinality-labels]]). Registering meters in the constructor avoids looking them up on every call. `registry.gauge(...)` holds only a weak reference to the observed object, so keep a strong reference to it in your bean, or the gauge silently reports nothing after garbage collection.

### Reading metrics

With `metrics` exposed, `GET /actuator/metrics` lists meter names, and `GET /actuator/metrics/http.server.requests?tag=uri:/api/orders&tag=status:200` returns the statistics for that combination of tags:

```json title="GET /actuator/metrics/http.server.requests?tag=uri:/api/orders"
{
  "name": "http.server.requests",
  "baseUnit": "seconds",
  "measurements": [
    { "statistic": "COUNT", "value": 1532.0 },
    { "statistic": "TOTAL_TIME", "value": 38.71 },
    { "statistic": "MAX", "value": 0.412 }
  ],
  "availableTags": [ { "tag": "method", "values": ["GET", "POST"] },
                     { "tag": "status", "values": ["200", "201", "400"] } ]
}
```

(Values illustrative.) This endpoint is for humans exploring; monitoring systems use an export. For Prometheus, add `io.micrometer:micrometer-registry-prometheus` and expose `prometheus`; `GET /actuator/prometheus` returns every meter in Prometheus text format, renamed to Prometheus conventions (`http_server_requests_seconds_count{method="GET",uri="/api/orders",status="200",...} 1532`). Prometheus **pulls** that page on a schedule. Push-based systems (Datadog, CloudWatch, OTLP) instead have registries that send metrics on an interval, configured under `management.<system>.metrics.export.*`.

Common tags identify the source of every series. Set `management.metrics.tags.application=${spring.application.name}` (and perhaps `region`) once rather than tagging each meter. `management.metrics.distribution.percentiles-histogram.http.server.requests=true` publishes histogram buckets so the backend can compute latency percentiles across all instances, which is not possible from per-instance averages ([[c16-latency-percentiles]]). A `MeterFilter` bean can rename, deny or limit meters globally. [[c16-micrometer]] and [[c16-prometheus]] go further into the metrics side.

## Securing sensitive endpoints {#c6-actuator-security}

Actuator endpoints reveal configuration, code structure and memory, and some of them change behaviour. A secure setup combines three layers: expose as little as possible, isolate the management traffic on the network, and require authentication and authorization for anything beyond basic health.

The first two layers were covered above: explicit `include` lists, `access` levels, masked values, and a management port reachable only from inside the cluster. The third layer is Spring Security. If Spring Security is on the classpath and you have defined no `SecurityFilterChain` of your own, Boot's auto-configuration secures all Actuator endpoints except `health` (and secures your application endpoints too). As soon as you define your own `SecurityFilterChain`, that default backs off and you are responsible for Actuator rules as well — a common way to accidentally make `/actuator/env` public.

Boot provides **`EndpointRequest`**, a request matcher that understands endpoint ids, the configured base path and the management port, so rules keep working if you move Actuator:

```java title="ActuatorSecurityConfig.java"
import org.springframework.boot.actuate.autoconfigure.security.servlet.EndpointRequest;
import org.springframework.boot.actuate.health.HealthEndpoint;
import org.springframework.boot.actuate.info.InfoEndpoint;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class ActuatorSecurityConfig {

    @Bean
    @Order(1)   // evaluated before the application's own chain
    SecurityFilterChain actuatorChain(HttpSecurity http) throws Exception {
        http.securityMatcher(EndpointRequest.toAnyEndpoint())
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(EndpointRequest.to(HealthEndpoint.class, InfoEndpoint.class))
                    .permitAll()
                .requestMatchers(EndpointRequest.to("prometheus")).hasRole("METRICS")
                .anyRequest().hasRole("ACTUATOR_ADMIN"))
            .httpBasic(Customizer.withDefaults());
        return http.build();
    }
}
```

`securityMatcher(EndpointRequest.toAnyEndpoint())` makes this chain apply only to Actuator requests; everything else falls through to the application's chain ([[c9-multiple-filter-chains]]). Inside it, health and info are public (their details are still governed by `show-details`), Prometheus requires a scraping role, and every other endpoint requires an admin role. Rules are checked top to bottom, so the specific ones come first and `anyRequest()` last. Prometheus supports HTTP basic or bearer-token authentication in its scrape configuration.

Two details catch people out. **CSRF** (Cross-Site Request Forgery) protection is on by default in Spring Security, so `POST /actuator/loggers/...` from a script fails with 403 until you disable CSRF for this chain — reasonable for a non-browser, credential-authenticated API — or send a token. And **`show-details: when-authorized`** relies on the request being authenticated; on a chain where health is `permitAll()` with no credentials sent, details stay hidden, which is the intended behaviour for probes. Credentials for these roles should come from your identity provider or secrets store, not from `spring.security.user.password` in a committed file.

> [!MISTAKE] "Nobody knows the URL"
> Scanners on the internet probe `/actuator/env`, `/actuator/heapdump` and `/actuator/gateway/routes` on every host they find. Exposed Actuator endpoints are a well-known source of leaked credentials. Obscurity is not a layer; a wildcard exposure on a public port is an incident waiting to happen.

## Custom Actuator endpoints {#c6-custom-actuator-endpoint}

Sometimes operators need an operation specific to your application: list feature flags and toggle one, show the state of an internal queue, trigger a cache refresh. You could write a normal `@RestController`, but then it would not be covered by Actuator's exposure, access and security rules, would not live on the management port, and would not be available over JMX. A **custom endpoint** gets all of that for free.

An endpoint is a bean annotated `@Endpoint(id = "...")`, with methods annotated by operation type:

```java title="FeatureFlagsEndpoint.java"
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.actuate.endpoint.annotation.DeleteOperation;
import org.springframework.boot.actuate.endpoint.annotation.Endpoint;
import org.springframework.boot.actuate.endpoint.annotation.ReadOperation;
import org.springframework.boot.actuate.endpoint.annotation.Selector;
import org.springframework.boot.actuate.endpoint.annotation.WriteOperation;
import org.springframework.stereotype.Component;

@Component
@Endpoint(id = "features")
public class FeatureFlagsEndpoint {
    private final Map<String, Boolean> flags = new ConcurrentHashMap<>(
            Map.of("new-checkout", false, "dark-mode", true));

    @ReadOperation                       // GET /actuator/features
    public Map<String, Boolean> all() {
        return new TreeMap<>(flags);     // sorted copy for stable output
    }

    @ReadOperation                       // GET /actuator/features/{name}
    public Boolean one(@Selector String name) {
        return flags.get(name);          // null becomes 404 Not Found
    }

    @WriteOperation                      // POST /actuator/features/{name}  {"enabled": true}
    public void set(@Selector String name, boolean enabled) {
        flags.put(name, enabled);        // void becomes 204 No Content
    }

    @DeleteOperation                     // DELETE /actuator/features/{name}
    public void remove(@Selector String name) {
        flags.remove(name);
    }
}
```

Expose it like any other endpoint (`management.endpoints.web.exposure.include=health,features`), and secure it with `EndpointRequest.to("features")`. Calls then behave as follows:

```bash title="terminal"
curl http://localhost:8081/actuator/features
# {"dark-mode":true,"new-checkout":false}
curl -X POST http://localhost:8081/actuator/features/new-checkout \
     -H 'Content-Type: application/json' -d '{"enabled":true}'
# 204 No Content
curl http://localhost:8081/actuator/features/missing
# 404 Not Found
```

(Responses described from the documented operation mapping; not run here.) Notice how the method signatures drive the HTTP mapping. `@Selector` parameters become path segments. Other parameters of a write operation are read from the JSON body by **parameter name** — `enabled` here — which only works if the code is compiled with `-parameters`; the Boot Maven and Gradle plugins configure that, but a hand-rolled build may not. Read-operation parameters without `@Selector` come from query parameters. A `null` return from a read gives 404; a `void` write gives 204. Endpoint ids should be short lowercase alphanumeric words; Boot warns about ids containing dashes or dots.

Variants exist for special cases. `@WebEndpoint` and `@JmxEndpoint` restrict an endpoint to one technology. `@EndpointWebExtension(endpoint = X.class)` adds web-specific behaviour to an existing endpoint, such as returning a custom HTTP status — Boot's own health endpoint uses this to map statuses to codes. In Boot 3.4 and later, `@Endpoint` also takes a `defaultAccess` attribute so you can ship a sensitive endpoint as `Access.NONE` until someone explicitly enables it.

Keep custom endpoints small and operational. The flags here are in memory, so they are per instance and reset on restart, just like the `loggers` endpoint; anything that must be consistent across replicas belongs in a shared store, and anything customers use belongs in the regular API.

## How it works internally

At startup, Actuator's auto-configuration registers beans for each built-in endpoint whose access is not `none` and whose conditions match (for example, `FlywayEndpoint` only when Flyway is present). An **endpoint discoverer** then scans the context for beans annotated with `@Endpoint` and its variants, reads their operation methods, and builds an operation model: endpoint id, operation type, parameters, selectors. It applies the exposure filters for each technology. For the web, Boot registers a handler mapping on Spring MVC (or WebFlux, or Jersey) that maps each operation to a path under the base path; for JMX it registers MBeans.

When a request arrives at `/actuator/health/readiness`, it passes through the security filter chain like any other request, reaches the Actuator handler mapping, and invokes the health endpoint's read operation with the selector path `readiness`. The endpoint looks up the `readiness` group, calls each member contributor, aggregates statuses with the group's aggregator, decides whether to include details based on `show-details` and the current principal, and returns a response whose status code comes from the group's HTTP mapping. When management runs on a separate port, all of this happens in a child application context with its own embedded server, sharing the parent's beans.

```mermaid title="From probe to response"
sequenceDiagram
    participant K as kubelet
    participant S as Security filter chain
    participant H as Actuator handler mapping
    participant E as HealthEndpoint
    participant C as Contributors in group
    K->>S: GET /actuator/health/readiness
    S->>H: permitted
    H->>E: read operation, selector "readiness"
    E->>C: health() for each member
    C-->>E: statuses and details
    E-->>K: aggregated status, 200 or 503
```

Metrics follow a different path: Micrometer meters are updated by instrumentation as the application runs, and the `prometheus` endpoint (or a push registry's scheduler) reads the current values of all meters when asked. No meter is computed on demand except gauges, which sample their function at read time.

## In real systems

A typical production configuration on Kubernetes looks like this: Actuator on a management port; web exposure limited to `health`, `info` and `prometheus` (sometimes `loggers` read-only); probes on `/livez` and `/readyz` added to the main port; readiness kept to the application's own state; details visible only to an operator role; JMX off. Prometheus discovers pods through Kubernetes service discovery and scrapes `/actuator/prometheus` every 15–30 seconds; Grafana dashboards show RED metrics (rate, errors, duration) from `http.server.requests` and saturation from JVM and pool meters; alerts fire on error ratios and latency percentiles.

The `info` endpoint publishes the git commit and build version, which deployment tooling and dashboards display so engineers know exactly what is running. Custom health indicators exist for critical dependencies but are placed in a "deep" group for dashboards rather than in readiness. Sensitive endpoints, when needed at all, are enabled temporarily and protected by an admin role; some organizations add tools such as Spring Boot Admin to present fleet-wide Actuator data in one UI.

## Trade-offs and alternatives

| Approach | Strengths | Weaknesses |
|---|---|---|
| Actuator with minimal exposure | Standard, well-tested, integrates with probes and Prometheus | Needs deliberate configuration to stay safe |
| Hand-written `/health` controller | Full control | Reinvents aggregation, security integration and probe semantics |
| Platform-level checks only (TCP probe, mesh health) | No app changes | Cannot see application state such as a broken pool or a failed warm-up |
| Pull metrics (Prometheus endpoint) | Simple, discoverable, no outbound connections | Needs scrape reachability; short-lived jobs need a push gateway |
| Push metrics (OTLP, Datadog) | Works through firewalls; good for short-lived processes | Outbound dependency; batching and buffering to tune |

The main costs of Actuator are configuration responsibility and the temptation to over-check. Every indicator added to a probe is another way for a healthy instance to be removed or restarted. Every exposed endpoint is attack surface. Use Actuator's defaults as a starting point and add deliberately.

## Common mistakes

- **`include: "*"` in production.** Exposes `env`, `configprops`, `heapdump` and every future endpoint. List ids explicitly.
- **External dependencies in liveness.** Causes restart storms during dependency outages. Liveness checks only internal state.
- **Using the main `/actuator/health` for probes.** Any non-essential indicator going `DOWN` fails the probe. Use the liveness and readiness groups.
- **Slow health indicators without timeouts.** Probes time out and pods flap. Keep checks cheap with short timeouts.
- **`show-details: always` on a public port.** Leaks hostnames, versions and error messages. Use `when-authorized`.
- **Defining a `SecurityFilterChain` and forgetting Actuator.** Boot's default protection backs off; endpoints may become public. Add an `EndpointRequest`-based chain.
- **High-cardinality tags.** User IDs or raw URLs as tag values explode the number of series. Use bounded values; Boot already uses URI templates, not raw paths.
- **Expecting `loggers` or custom-endpoint changes to apply fleet-wide.** They change one instance's memory only.
- **Gauges on objects that get garbage-collected.** The gauge reports nothing. Keep a strong reference.

## Interview perspective

**"What is Spring Boot Actuator?"** A set of production endpoints — health, metrics, info, loggers and more — auto-configured from the classpath, exposed over HTTP or JMX, with Micrometer for metrics. A strong answer immediately adds that only `health` is exposed over HTTP by default and explains why.

**"Liveness versus readiness?"** Liveness failure means restart; readiness failure means stop routing traffic. Liveness should never depend on external systems; readiness may, with care. Mention Boot's `LivenessState`/`ReadinessState`, that readiness turns on after runners complete and off during graceful shutdown, and the startup probe for slow starts.

**"How do you secure Actuator?"** Minimal exposure lists, access levels, masked values, a separate management port behind network policy, and a Spring Security chain using `EndpointRequest` with roles. Follow-up: "What happens to Boot's default Actuator security when you add your own `SecurityFilterChain`?" — it backs off.

**"How does the health endpoint decide on 503?"** Contributors are aggregated by severity order (`DOWN`, `OUT_OF_SERVICE`, `UP`, `UNKNOWN`); `DOWN` and `OUT_OF_SERVICE` map to 503. Groups give each consumer its own aggregation.

**"How would you add a business metric?"** Inject `MeterRegistry`, register a `Counter` or `Timer` once, keep tags low-cardinality, export with a registry such as Prometheus.

## Practice

1. Write the `management.*` configuration for a service that runs Actuator on port 9090, exposes only `health`, `info` and `prometheus` over HTTP, disables JMX, enables probes, and serves `/livez` and `/readyz` on the main port.
2. Your service depends on PostgreSQL (essential) and a recommendations API (optional). Design the health groups: what goes into liveness, readiness, and a dashboard group? Justify each choice.
3. Implement a `HealthIndicator` for an SFTP server that reports `DOWN` if a connection cannot be opened within 300 ms and includes the latency as a detail when `UP`.
4. Add a `Timer` around a repository method and a `Counter` for failed logins tagged by reason (`bad_password`, `locked`, `unknown_user`). Explain why tagging by username would be a mistake.
5. Write a `SecurityFilterChain` that makes `health` public, requires role `SCRAPER` for `prometheus`, role `ADMIN` for everything else under Actuator, and disables CSRF only for Actuator requests.

```quiz
Q: A new Boot 3 application includes spring-boot-starter-actuator with no management configuration. Which request succeeds over HTTP?
- [x] GET /actuator/health
- [ ] GET /actuator/env
- [ ] GET /actuator/metrics
- [ ] POST /actuator/shutdown
> Most endpoints are accessible by default but only health is exposed over HTTP. env and metrics return 404 until added to management.endpoints.web.exposure.include, and shutdown is not even accessible by default.
```

```quiz
Q: The health endpoint has components db=UP, diskSpace=UP and search=OUT_OF_SERVICE, with default settings. What does it return?
- [ ] UP with HTTP 200, because most components are UP
- [x] OUT_OF_SERVICE with HTTP 503
- [ ] DOWN with HTTP 503
- [ ] OUT_OF_SERVICE with HTTP 200
> The aggregator picks the most severe status present using the order DOWN, OUT_OF_SERVICE, UP, UNKNOWN; there is no majority vote. The default HTTP mapping returns 503 for both DOWN and OUT_OF_SERVICE.
```

```quiz
Q: Why should the liveness probe not include a database health check?
- [ ] Database checks are too slow to run every ten seconds
- [ ] Boot does not allow db in the liveness group
- [x] A database outage would make every pod fail liveness and be restarted, which does not fix the database and causes a restart storm
- [ ] Liveness probes cannot return 503
> Liveness failure triggers a restart, which only helps when the process itself is broken. A shared dependency failing affects all pods equally; restarting them all adds load and downtime. Boot's liveness group includes only livenessState by default for this reason.
```

```quiz
Q: A team adds its own SecurityFilterChain for its REST API and nothing for Actuator, with health, env and loggers exposed. What is the risk?
- [ ] None; Boot always keeps Actuator endpoints secured
- [x] Boot's default Actuator protection backs off, so env and loggers are governed only by the team's chain and may be open
- [ ] Actuator endpoints stop working entirely
- [ ] Only health becomes reachable
> Boot's default security configuration applies only while no user-defined SecurityFilterChain exists. Once you define one, you must add rules for Actuator, typically a chain matched with EndpointRequest.toAnyEndpoint().
```

```quiz
Q: In a custom endpoint, a @WriteOperation method has parameters (@Selector String name, boolean enabled). How is enabled supplied over HTTP?
- [ ] As a second path segment
- [ ] As a query parameter on a GET request
- [x] As a field named enabled in the JSON body of a POST request
- [ ] As a request header
> Write operations map to POST, selectors map to path segments, and remaining parameters are bound from the JSON body by parameter name. That requires compiling with -parameters, which Boot's build plugins configure.
```

## Quick revision {#quick-revision}

- Starter: `spring-boot-starter-actuator`; endpoints under `/actuator`; operations `@ReadOperation` (GET), `@WriteOperation` (POST), `@DeleteOperation` (DELETE), `@Selector` for path segments.
- Reachable = **accessible** and **exposed**. Default: all accessible except `shutdown`; only `health` exposed over HTTP.
- `management.endpoints.web.exposure.include/exclude` (exclude wins; quote `"*"`); Boot 3.4+ `management.endpoint.<id>.access = none | read-only | unrestricted`, `management.endpoints.access.default`, `max-permitted`.
- `env`/`configprops` values masked by default since Boot 3.0 (`show-values`).
- `management.server.port` runs Actuator on a separate server; `-1` disables HTTP; `add-additional-paths` serves `/livez` `/readyz` on the main port.
- Health: `HealthIndicator` beans (name minus suffix); statuses aggregated by `DOWN, OUT_OF_SERVICE, UP, UNKNOWN`; `DOWN`/`OUT_OF_SERVICE` → 503; `show-details` `never | when-authorized | always`.
- Availability: `LivenessState CORRECT/BROKEN`, `ReadinessState ACCEPTING_TRAFFIC/REFUSING_TRAFFIC`; readiness on after runners, off at graceful shutdown; change with `AvailabilityChangeEvent.publish`.
- Probes auto-enabled on Kubernetes or with `management.endpoint.health.probes.enabled=true`; liveness never checks external dependencies; add a startup probe for slow starts.
- Health groups: `management.endpoint.health.group.<name>.include/exclude/show-details/roles/additional-path`.
- Micrometer: `MeterRegistry`, `Counter`, `Timer`, `Gauge`, `DistributionSummary`; `http.server.requests` built in; low-cardinality tags; `micrometer-registry-prometheus` + `prometheus` endpoint.
- Security: default protection backs off with your own `SecurityFilterChain`; use `EndpointRequest.toAnyEndpoint()`/`to(...)`; CSRF affects POST endpoints.
- Custom endpoint: `@Component @Endpoint(id="x")`; null read → 404, void write → 204; body params bound by name (`-parameters`).

## Key takeaways {#key-takeaways}

- Actuator gives every Boot service a standard diagnostic interface, but only what you deliberately expose and authorize should be reachable.
- Separate the questions: health status for machines, details for authorized humans, metrics for monitoring systems — each with its own endpoint, group or registry.
- Liveness means "restart me" and must reflect only the process's own state; readiness means "send me traffic" and is driven by Boot's availability states and your own events.
- Health aggregation is severity-based, so one `DOWN` component fails the whole endpoint; use groups to give each consumer the right subset.
- Micrometer is to metrics what SLF4J is to logging: record against a neutral API, keep tags bounded, and let a registry export to your monitoring system.
- Custom endpoints inherit Actuator's exposure, access, security and port rules, which makes them the right home for small operational controls.
