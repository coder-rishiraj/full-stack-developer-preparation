---
summary: A Spring Boot service spends most of its life running in production, and the riskiest moments are when it starts, stops and gets packaged. You will learn how Boot shuts down without dropping requests, why an application can exit by itself, how to build container images with buildpacks or a layered Dockerfile, how Docker Compose support speeds up local development, and which settings must never reach production.
difficulty: intermediate
minutes: 70
objectives:
  - Explain what happens between SIGTERM and JVM exit in a Spring Boot application, and configure graceful shutdown and its timeout
  - Explain why daemon and virtual threads cannot keep the JVM alive, and when spring.main.keep-alive is needed
  - Build an OCI image with Cloud Native Buildpacks and with a layered Dockerfile, and compare the two
  - Use spring-boot-docker-compose for local services without leaking it into production
  - Identify remote admin features and Actuator endpoints that are unsafe to expose, and apply a production configuration checklist
---

## Introduction

Writing a controller that returns the right JSON is half of a backend engineer's job. The other half is everything that happens around it: the application has to be **packaged** into something a server can run, **started** with the right configuration, kept **running** for weeks, and **stopped** many times a day as new versions are deployed. A platform such as Kubernetes may stop and replace your instances during every deployment, every node upgrade and every scale-down. If stopping an instance drops the twenty requests it was handling, users see errors every time you ship.

This lesson covers that lifecycle for Spring Boot 3 (behaviour that changed between minor versions is labelled). It is organised around the moments where things go wrong:

| Moment | Question | Section |
|---|---|---|
| Stopping | How do in-flight requests finish before the process exits? | Graceful shutdown |
| Running | Why did my application exit on its own right after starting? | Keep-alive and daemon threads |
| Packaging | How do I turn a jar into a container image? | Buildpacks, layered images |
| Developing | How do I get a database running locally without manual steps? | Docker Compose support |
| Securing | Which convenient features are dangerous in production? | Admin and endpoint traps |
| Releasing | What should I check before the first production deploy? | Deployment checklist |

## Before you start

- **Executable jars** — what `java -jar app.jar` runs and how dependencies are nested inside. See [[c6-executable-jar]].
- **Actuator** — health, metrics and the idea of an endpoint. See [[c6-actuator]] and [[c6-actuator-endpoints]].
- **Liveness and readiness** — how a platform decides whether to restart an instance or stop sending it traffic. See [[c6-liveness-readiness]].
- **Containers** — what an image and a container are, and a basic `Dockerfile`. See [[c14-docker-images]] and [[c14-dockerfile]].
- **Threads** — what a thread is; virtual threads are covered in [[c6-virtual-threads-boot]].

## The intuition

Think of a restaurant closing for the night. A careless owner switches off the lights at 22:00 sharp, with diners halfway through their meals. A good owner locks the front door at 22:00 so no new guests arrive, lets the people already seated finish, and only switches off the lights when the last table is empty — or at 22:30 at the latest, because staff have to go home. That is graceful shutdown: **stop accepting, drain in-flight work, then stop, with a deadline**.

Packaging has its own analogy. Shipping a container image is like moving house with labelled boxes. If the books never change, you do not want to repack them on every move; you only repack the box of things that changed. Container image **layers** work the same way, and a Spring Boot application has a natural split: hundreds of megabytes of libraries that rarely change, and a few hundred kilobytes of your own code that changes on every commit.

## How a Spring Boot process stops

Before configuring anything, it helps to see the mechanism. When a platform wants to stop a process it sends a signal: **SIGTERM** means "please terminate", which the process may handle; **SIGKILL** ends the process immediately and cannot be caught. Kubernetes, Docker (`docker stop`) and systemd all send SIGTERM first and SIGKILL after a grace period (30 seconds by default in Kubernetes and 10 seconds for `docker stop`).

The JVM reacts to SIGTERM (and to `System.exit` and Ctrl+C) by running its **shutdown hooks** — threads registered with `Runtime.addShutdownHook`. Spring Boot registers one that closes the `ApplicationContext`. Closing the context is an ordered process:

1. The context publishes a `ContextClosedEvent`, and Actuator's availability state moves readiness to `REFUSING_TRAFFIC`.
2. `SmartLifecycle` beans are stopped in phases, highest phase first. The embedded web server's graceful-shutdown step and the step that stops it run in this stage, so the server is drained before the rest of the application disappears.
3. Singleton beans are destroyed: `@PreDestroy` methods run, connection pools close, executors shut down.
4. The hook thread finishes and the JVM halts.

The following plain Java program shows the same shape without Spring: a shutdown hook that stops accepting work and waits, with a deadline, for in-flight work to finish.

```java title="HookDemo.java"
import java.util.concurrent.*;

public class HookDemo {
    public static void main(String[] args) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("hook: stop accepting new work");
            pool.shutdown();
            try {
                boolean done = pool.awaitTermination(5, TimeUnit.SECONDS);
                System.out.println("hook: in-flight work drained = " + done);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }));
        pool.submit(() -> {
            try { Thread.sleep(500); } catch (InterruptedException e) { return; }
            System.out.println("request 1 done");
        });
        System.out.println("main exiting; JVM begins shutdown");
        System.exit(0);
    }
}
```

```output
main exiting; JVM begins shutdown
hook: stop accepting new work
request 1 done
hook: in-flight work drained = true
```

`System.exit(0)` starts JVM shutdown while the task is still sleeping. The hook calls `shutdown()`, which rejects new tasks but lets submitted ones run, and `awaitTermination` waits up to five seconds. The task finishes after about 500 ms, so the hook reports that everything drained. The order of the second and third lines depends on thread scheduling, but the task takes far longer than the hook's first print, so this order is what you will see in practice. If the task slept for ten seconds instead, `awaitTermination` would return `false` and the JVM would exit with the task unfinished — exactly the trade-off Spring's timeout makes.

## Graceful Shutdown & Timeout {#c6-graceful-shutdown}

**Graceful shutdown** is the behaviour where an application that has been asked to stop first refuses new requests, then lets requests already being processed complete, and only then shuts down — within a configurable time limit. Without it, closing the web server aborts every open connection, so clients mid-request get a reset connection or a `502` from the load balancer.

### Turning it on and setting the deadline

Spring Boot supports graceful shutdown for all four embedded servers (Tomcat, Jetty, Undertow and Reactor Netty), for both Spring MVC and WebFlux. Two properties control it:

```properties title="application.properties"
# Default is "graceful" since Spring Boot 3.4; set it explicitly on older versions
server.shutdown=graceful
# How long each lifecycle phase may take to stop; the default is 30s
spring.lifecycle.timeout-per-shutdown-phase=20s
```

`server.shutdown` accepts `graceful` or `immediate`. Before Spring Boot 3.4 the default was `immediate`, so many existing applications that do not set it close connections abruptly; from 3.4 the default is `graceful`. Naming it explicitly costs nothing and makes the intent obvious to the next reader.

`spring.lifecycle.timeout-per-shutdown-phase` is the deadline. As the name says, it applies **per phase** of `SmartLifecycle` shutdown, not to the whole shutdown. The web server's graceful drain is one phase; if requests are still running when the deadline passes, Spring logs that the grace period elapsed and stops the server anyway, aborting what is left. Bean destruction afterwards (closing pools, flushing logs) also takes time. So the total time from SIGTERM to exit can exceed the property value.

### What "stop accepting" means per server

The servers reject new work in slightly different ways, which matters when you reason about what a client sees:

| Server | During the grace period |
|---|---|
| Tomcat, Jetty, Reactor Netty | Stop accepting new connections at the network layer; a new client fails to connect |
| Undertow | Keeps accepting connections but answers new requests with `503 Service Unavailable` |

In both cases a request already in progress continues normally. Neither behaviour is useful on its own if a load balancer keeps routing traffic to the instance, which leads to the most important part of the topic.

### Coordinating with the platform

On Kubernetes, removing a pod from the Service's endpoints and sending it SIGTERM happen **in parallel**, not in sequence. For a short time after SIGTERM, kube-proxy and ingress controllers on other nodes may still send new requests to the pod. If the server has already stopped accepting connections, those requests fail.

The standard fix is a short delay before shutdown begins, so routing catches up first:

```yaml title="deployment.yaml (excerpt)"
spec:
  terminationGracePeriodSeconds: 45
  containers:
    - name: orders
      lifecycle:
        preStop:
          # Older clusters: exec ["sh", "-c", "sleep 10"] (needs a shell in the image)
          sleep:
            seconds: 10
```

The `preStop` hook runs *before* Kubernetes sends SIGTERM. The `sleep` action is built into Kubernetes from version 1.30 (beta, enabled by default; earlier versions need an `exec` hook and a `sleep` binary in the image, which buildpack images built on minimal "tiny" stacks may not have). The timing must add up:

```mermaid title="Shutdown timeline on Kubernetes"
sequenceDiagram
    participant K as Kubernetes
    participant P as Pod (Spring Boot)
    participant LB as Load balancer
    K->>LB: Remove pod from endpoints
    K->>P: Run preStop (sleep 10s)
    Note over LB: Routing updates propagate
    K->>P: SIGTERM
    P->>P: Readiness REFUSING_TRAFFIC, stop accepting
    P->>P: Drain in-flight requests (up to 20s)
    P->>P: Destroy beans, close pools
    P-->>K: Process exits
    Note over K: SIGKILL only if 45s elapsed
```

The budget is: `preStop` delay + shutdown phase timeout + bean cleanup must be less than `terminationGracePeriodSeconds`. With 10 s + 20 s + a few seconds, 45 s leaves a safe margin. If the sum exceeds the grace period, SIGKILL arrives mid-drain and graceful shutdown silently becomes immediate.

> [!WARNING] Graceful shutdown needs a signal the JVM can handle
> Shutdown hooks run on SIGTERM, SIGINT and `System.exit`, never on SIGKILL (`kill -9`) or when the container is out of memory and killed by the kernel. Also make sure the JVM is process 1 or receives forwarded signals: a Dockerfile `ENTRYPOINT java -jar app.jar` in *shell form* runs Java as a child of `/bin/sh`, which does not forward SIGTERM, so Java is SIGKILLed after the timeout. Use the exec form `ENTRYPOINT ["java", "-jar", "app.jar"]`.

### Long-running work beyond HTTP

Graceful shutdown of the web server covers HTTP requests. Other work needs its own handling. Spring Boot's auto-configured `ThreadPoolTaskExecutor` and scheduler can wait for running tasks: set `spring.task.execution.shutdown.await-termination=true` with `await-termination-period`, and the equivalent `spring.task.scheduling.shutdown.*` properties. Message listeners (Kafka, RabbitMQ) stop consuming as part of lifecycle shutdown; a message being processed should finish or be left unacknowledged so the broker redelivers it. Anything that cannot finish within the deadline must be safe to retry, because a hard kill can always happen — a crash or SIGKILL does not run shutdown hooks at all. Graceful shutdown reduces errors during deploys; it does not remove the need for idempotent work.

## spring.main.keep-alive & Daemon Threads {#c6-keep-alive}

A Java process does not stop when `main` returns. It stops when the last **non-daemon thread** finishes. A **daemon thread** is a background thread the JVM does not wait for: when only daemon threads remain, the JVM begins shutdown and those threads are abandoned mid-step. `spring.main.keep-alive` is a Spring Boot property (added in 3.2) that starts one non-daemon thread purely so the JVM stays alive while the application context is running.

### Why a Boot application normally stays alive

`SpringApplication.run` returns once the context has started, and then `main` returns. A web application keeps running because the embedded server starts non-daemon threads (Tomcat, for example, keeps a non-daemon thread waiting on its shutdown). Those threads, not your code, are what hold the process open.

Now take an application with no web server — a worker that only runs `@Scheduled` jobs or consumes messages. Its scheduler threads were platform threads that kept the JVM alive, so this worked. Then you enable virtual threads with `spring.threads.virtual.enabled=true`, and the application starts, logs "Started WorkerApplication", and exits a moment later.

### Virtual threads are always daemons

The cause is a rule of the Java platform: **virtual threads are always daemon threads**, and `setDaemon(false)` on one throws an exception. This plain program shows the consequence:

```java title="DaemonDemo.java"
public class DaemonDemo {
    public static void main(String[] args) throws Exception {
        Thread worker = Thread.ofVirtual().start(() -> {
            try {
                Thread.sleep(2_000);
                System.out.println("worker finished");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        System.out.println("virtual thread daemon? " + worker.isDaemon());
        Runtime.getRuntime().addShutdownHook(new Thread(
                () -> System.out.println("shutdown hook ran")));
        System.out.println("main returns");
    }
}
```

```output
virtual thread daemon? true
main returns
shutdown hook ran
```

`worker finished` is never printed. When `main` returns, the only remaining application thread is the virtual one, which is a daemon, so the JVM runs its shutdown hooks and exits while the worker is still sleeping. Change `Thread.ofVirtual()` to `Thread.ofPlatform()` (non-daemon by default) and the program waits two seconds and prints `worker finished` before the hook.

With `spring.threads.virtual.enabled=true`, Boot configures its task executor and task scheduler to use virtual threads. In a non-web application nothing non-daemon is left, so the process exits exactly as above — Spring's shutdown hook even closes the context cleanly, which makes the exit look deliberate in the logs.

### The fix

```properties title="application.properties"
spring.threads.virtual.enabled=true
# Keep the JVM alive even though every worker thread is a virtual (daemon) thread
spring.main.keep-alive=true
```

With `keep-alive` enabled, Boot starts a non-daemon thread when the context is refreshed and stops it when the context closes, so a normal SIGTERM still shuts the application down. You do not need it for web applications, which already have server threads, or for command-line applications that are meant to do one job and exit. You do need it for long-running, non-web processes when their work runs on daemon threads — virtual threads being the common case, but a hand-built daemon executor has the same problem.

> [!MISTAKE] Adding a sleep loop to main
> Before this property existed, people added `Thread.currentThread().join()` or a `while (true) sleep(...)` at the end of `main`. That keeps the process alive, but it is invisible configuration hidden in code. Prefer the property: it is documented, tied to the context lifecycle and easy to spot in review.

## OCI Images with Cloud Native Buildpacks {#c6-buildpacks}

An **OCI image** is a container image in the format standardised by the Open Container Initiative — the format Docker, Podman, containerd and Kubernetes all run. **Cloud Native Buildpacks** (CNB) are a specification and set of tools for building such images directly from source or a built artifact, *without writing a Dockerfile*. A buildpack inspects your application, decides what it needs (a JRE of the right version, a launcher, memory settings) and assembles the image layers. Spring Boot's Maven and Gradle plugins have buildpack support built in.

### Building an image

```bash title="Terminal"
# Maven
./mvnw spring-boot:build-image
# Gradle
./gradlew bootBuildImage
# Run it
docker run --rm -p 8080:8080 docker.io/library/orders:0.0.1-SNAPSHOT
```

The plugin builds the jar, then talks to a local Docker-compatible daemon (Docker or Podman) to run a **builder** image. A builder bundles a set of buildpacks and a base "stack". Spring Boot uses Paketo builders by default; the exact default builder image has changed between Boot versions (for example towards smaller "tiny" Java builders without a shell), so check the plugin documentation for your version. The default image name is `docker.io/library/<artifactId>:<version>`.

The Java buildpack then:

- picks a JRE (Java Runtime Environment) — Paketo uses BellSoft Liberica by default — matching your project's Java version, which you can override with the environment variable `BP_JVM_VERSION`;
- splits the application into layers using the jar's layer index (see the next section);
- adds a **memory calculator** that, at container start, reads the container's memory limit and sets `-Xmx`, metaspace and thread stack sizes so the JVM fits within it;
- runs the application as a non-root user.

Configuration goes in the build file:

```xml title="pom.xml (excerpt)"
<plugin>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-maven-plugin</artifactId>
  <configuration>
    <image>
      <name>registry.example.com/shop/orders:${project.version}</name>
      <env>
        <BP_JVM_VERSION>21</BP_JVM_VERSION>
      </env>
      <!-- Push to the registry after building; credentials go under <docker> -->
      <publish>true</publish>
    </image>
  </configuration>
</plugin>
```

### Reproducibility and its surprise

By default, buildpack images have a fixed creation date of 1 January 1980 so that building the same input twice produces the identical image digest. `docker images` therefore shows the image as "46 years ago" (or similar), which alarms people the first time. It is intentional; set `createdDate` to `now` in the plugin configuration if you prefer a real timestamp.

### Why choose buildpacks

The main benefit is that you do not maintain a Dockerfile, a base image or the JRE inside it. When a JRE security update is released, rebuilding with an updated builder picks it up, and a platform team can enforce the same builder for every service. The costs are less control (adding an operating system package needs a custom buildpack or a different base), a dependency on a Docker daemon during the build, and builder images that must be downloaded the first time. Buildpacks can also build GraalVM native images; see [[c6-aot-native]].

## Development-time Docker Compose Support {#c6-docker-compose-support}

**Docker Compose support** is a Spring Boot feature (since 3.1) that, when you start your application during development, finds a Compose file, runs `docker compose up` for you, and automatically configures the application to connect to the containers it started — no URLs, ports or passwords copied into `application.properties`.

### Setup

Add the module only for development:

```xml title="pom.xml (excerpt)"
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-docker-compose</artifactId>
  <!-- optional: excluded from the repackaged jar -->
  <optional>true</optional>
</dependency>
```

In Gradle, declare it as `developmentOnly("org.springframework.boot:spring-boot-docker-compose")`. Both mechanisms keep the module out of the production jar, which matters: if it were on the production classpath it would try to run Docker on your server.

Then put a `compose.yaml` (or `compose.yml`, `docker-compose.yaml`, `docker-compose.yml`) in the working directory:

```yaml title="compose.yaml"
services:
  postgres:
    image: postgres:16
    environment:
      POSTGRES_DB: orders
      POSTGRES_USER: app
      POSTGRES_PASSWORD: secret
    ports:
      - "5432"
```

Start the application from your IDE or with `./mvnw spring-boot:run`. The port mapping `"5432"` asks Docker for a random free host port, which is fine because Boot discovers it.

### How the connection is configured

When the application starts, Boot runs `docker compose up`, waits for the containers to be ready, and reads each running service's image name, mapped ports and environment. It recognises well-known images (PostgreSQL, MySQL, MongoDB, Redis, RabbitMQ, Kafka, Elasticsearch and others) and creates **service connection** beans — for PostgreSQL a `JdbcConnectionDetails` with the URL `jdbc:postgresql://localhost:<mapped port>/orders`, user `app` and password `secret`. Auto-configuration of the `DataSource` uses those details instead of `spring.datasource.*`. This is the same `ConnectionDetails` mechanism Testcontainers uses in tests ([[c6-testcontainers-serviceconnection]]).

A few defaults are worth knowing:

| Property | Default | Meaning |
|---|---|---|
| `spring.docker.compose.lifecycle-management` | `start-and-stop` | Start containers on startup and stop them on shutdown (`start-only` and `none` also exist) |
| `spring.docker.compose.stop.command` | `stop` | Containers are stopped, not removed, so data survives restarts; use `down` to remove them |
| `spring.docker.compose.start.command` | `up` | Use `start` to only start containers that already exist |
| `spring.docker.compose.skip.in-tests` | `true` | Compose support does nothing while tests run |
| `spring.docker.compose.file` | (search) | Point at a file in another location |

To keep a service out of the automatic wiring (for example an admin UI container), add the label `org.springframework.boot.ignore: true` to it. With [[c6-devtools]] restarts, containers are not restarted on each code reload, because only the application classloader restarts.

> [!NOTE] Development only
> Compose support is a convenience for a developer laptop. Production databases are provisioned by the platform, and the connection comes from environment variables or mounted secrets ([[c6-configtree-secrets]]).

## Layered Container Images {#c6-layered-container-images}

A **layered container image** is one whose files are split across several image layers ordered from least to most frequently changing, so that a rebuild after a code change only replaces the small top layer. Spring Boot supports this by writing a **layer index** into every executable jar (enabled by default since Boot 2.4) and providing a tool to extract the jar into those layers.

### Why one fat layer is wasteful

A naive Dockerfile copies the jar:

```dockerfile title="Dockerfile (naive)"
FROM eclipse-temurin:21-jre
COPY target/orders.jar /app/app.jar
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
```

An image is a stack of layers, and each layer is identified by a hash of its contents. A typical jar might be 80 MB, of which 79.5 MB are libraries and 0.5 MB your classes. Change one line of code and the jar's hash changes, so the whole 80 MB layer is new. Every build pushes 80 MB to the registry and every node pulls 80 MB.

### The four default layers

Boot's layer index assigns every file in the jar to one of four layers, listed from least to most likely to change:

| Layer | Contents |
|---|---|
| `dependencies` | Release (non-SNAPSHOT) library jars |
| `spring-boot-loader` | The launcher classes that start a Boot jar |
| `snapshot-dependencies` | SNAPSHOT library jars, which change more often |
| `application` | Your classes and resources from `src/main` |

You can inspect it:

```bash title="Terminal"
java -Djarmode=tools -jar target/orders.jar list-layers
```

```output
dependencies
spring-boot-loader
snapshot-dependencies
application
```

### A layered Dockerfile

The `tools` jar mode (Spring Boot 3.3; earlier versions used `-Djarmode=layertools` with an `extract` command that has different options) extracts the jar into one directory per layer:

```dockerfile title="Dockerfile"
FROM eclipse-temurin:21-jre AS builder
WORKDIR /builder
COPY target/orders.jar application.jar
RUN java -Djarmode=tools -jar application.jar extract --layers --launcher \
        --destination extracted

FROM eclipse-temurin:21-jre
WORKDIR /application
# Least-changing layers first so Docker can reuse them from cache
COPY --from=builder /builder/extracted/dependencies/ ./
COPY --from=builder /builder/extracted/spring-boot-loader/ ./
COPY --from=builder /builder/extracted/snapshot-dependencies/ ./
COPY --from=builder /builder/extracted/application/ ./
RUN useradd --system app
USER app
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
```

The first stage only unpacks; nothing from it ships except the copied directories. Each `COPY` creates its own layer. After a code change, Docker sees that the first three layers' contents are identical, reuses them from cache, and builds only the last one; the registry already has the large layers, so a push or pull transfers only the application layer. The entry point starts the launcher directly because the jar has been unpacked (`--launcher` keeps the launcher classes; the class lives in `org.springframework.boot.loader.launch` since Boot 3.2). The exec-form `ENTRYPOINT` makes Java the process that receives SIGTERM, which graceful shutdown depends on.

You can customise layers — for example put your company's internal libraries in their own layer — with a layers configuration in the Maven or Gradle plugin. Buildpacks use the same layer index automatically, which is why a buildpack rebuild is also fast.

| | Buildpacks | Layered Dockerfile |
|---|---|---|
| Dockerfile to maintain | None | Yes |
| JRE updates | Rebuild with a new builder | Update the base image tag |
| Customisation | Limited to buildpack options | Anything a Dockerfile can do |
| Memory settings | Calculated automatically | You set `-Xmx` or `-XX:MaxRAMPercentage` |
| Build needs | Docker daemon | Docker daemon or any OCI builder |

## Remote Admin & Unsafe Endpoint Traps {#c6-admin-enabled-trap}

Spring Boot ships several features that let someone **inspect or control a running application remotely**: Java Management Extensions (JMX) beans, Actuator endpoints, DevTools remote support and embedded web consoles. They are useful on a laptop and in tightly controlled operations networks. The trap is enabling them for convenience and letting that configuration reach an environment where untrusted networks can reach them.

### `spring.application.admin.enabled`

Setting `spring.application.admin.enabled=true` registers the `SpringApplicationAdminMXBean` in the platform MBean server. Through JMX, anyone connected can read environment properties, check whether the application is ready, and **invoke `shutdown()`**. IDEs use it to stop applications they launched. In production it is only as safe as your JMX access: if remote JMX is enabled without authentication and TLS (Transport Layer Security), or a JMX-over-HTTP bridge such as Jolokia is exposed, anyone on the network can stop the service. Leave it unset in production.

### Actuator endpoints that do damage

Actuator endpoints are reachable over HTTP once they are **exposed** (see [[c6-endpoint-exposure]]). By default only `health` is exposed over the web. The trap is the line every tutorial suggests:

```properties title="application.properties (do not ship this)"
management.endpoints.web.exposure.include=*
```

With that, and no security rules on the management paths, these become public:

| Endpoint | Risk |
|---|---|
| `heapdump` | Downloads the JVM heap, which contains passwords, tokens, session data and personal data in plain memory |
| `env`, `configprops` | Reveal configuration; values are masked by default since Boot 3.0 (`show-values=never`), but a careless `show-values=always` reveals secrets |
| `loggers` | Accepts POST requests that change log levels, for example to `TRACE`, flooding disks or logging request bodies |
| `threaddump`, `mappings`, `beans` | Map your internals for an attacker |
| `shutdown` | Stops the application with one POST; disabled by default |

The `shutdown` endpoint is turned on with `management.endpoint.shutdown.access=unrestricted` in Spring Boot 3.4 and later (earlier: `management.endpoint.shutdown.enabled=true`). There is rarely a reason to enable it; platforms stop processes with signals.

Safe practice, covered in [[c6-actuator-security]]: expose only what you use (`health,info,prometheus` is typical), serve management endpoints on a separate port with `management.server.port` that is not routed from the internet, and require authentication for everything except the health probes.

### Other remote features

- **DevTools remote** lets a developer push class changes into a running application when `spring.devtools.remote.secret` is set. Running it in production means arbitrary code changes protected by a shared string. DevTools is disabled automatically when the app runs from a packaged jar via `java -jar`, but do not include it in production artifacts.
- **H2 console** (`spring.h2.console.enabled=true`) gives a SQL prompt in the browser. It is for in-memory development databases only.
- **Swagger UI and API docs** are not dangerous in themselves, but on an internal service they publish the full attack surface.
- **Detailed error pages**: `server.error.include-stacktrace=always` leaks class names and library versions; see [[c6-error-information-leaks]].

> [!IMPORTANT] Profiles are not a security boundary
> Putting `exposure.include=*` in `application-dev.properties` is fine only if the `dev` profile can never be active in production. A forgotten `SPRING_PROFILES_ACTIVE=dev` in a deployment file brings every dev setting with it. Keep risky settings out of shared files entirely and check the active profiles in the startup log.

## Production Configuration Checklist {#c6-deployment-checklist}

A **production configuration checklist** is a short, reviewed list of settings and behaviours an application must have before it serves real traffic. Most production incidents in Spring Boot services are not code bugs but configuration gaps: no timeouts, wrong profile, debug logging, exposed endpoints, or a shutdown that drops requests. Writing the list down turns tribal knowledge into something a reviewer can verify.

The list below is a starting point; each item links the reason back to a lesson.

**Lifecycle**

- `server.shutdown=graceful` set explicitly, `spring.lifecycle.timeout-per-shutdown-phase` chosen, and the platform's grace period larger than `preStop` delay plus that timeout.
- Liveness and readiness probes wired to `/actuator/health/liveness` and `/actuator/health/readiness`, with readiness reflecting dependencies the instance cannot work without ([[c6-liveness-readiness]]).
- Non-web workers on virtual threads have `spring.main.keep-alive=true`.
- The container entry point uses exec form so the JVM receives SIGTERM.

**Configuration and secrets**

- Active profiles are set explicitly per environment and printed in the startup log; no `dev` or `local` profile can activate by accident ([[c6-profiles-groups]]).
- Secrets come from environment variables, mounted files or a secret manager, never from the jar or Git ([[c6-configtree-secrets]]).
- `@ConfigurationProperties` classes are validated, so a missing setting fails startup instead of failing the first request ([[c6-config-validation]]).

**Security of operational surfaces**

- Actuator exposure is an explicit allowlist; management port separated or protected; `heapdump`, `env` and `shutdown` not public.
- `spring.application.admin.enabled`, DevTools, H2 console and stack traces in error responses are off.

**Resilience**

- Every outbound call has connect and read timeouts ([[c6-client-timeouts]]); the database pool size and connection timeout are set deliberately ([[c7-connection-pooling]]).
- Container memory limit set, and the JVM sized to fit inside it (buildpack memory calculator or `-XX:MaxRAMPercentage`).

**Observability**

- Log level `INFO` by default with structured (JSON) logs a log system can parse ([[c6-structured-logging-boot]]); correlation ids in every line.
- Metrics exported (for example `prometheus`), and the application name and version included as tags.
- The `info` endpoint shows the build version and Git commit so you know what is running.

**Packaging**

- Image built reproducibly (buildpacks or layered Dockerfile), running as a non-root user, from a maintained base with current JRE patches.
- Image tagged with an immutable version, not only `latest`.

A useful habit is to verify the checklist against a running instance rather than reading files: start the built image locally with the production profile and production-like environment variables, then call `/actuator/health`, try `/actuator/env` and `/actuator/heapdump` (they should be refused), and send SIGTERM during a slow request to watch it complete.

## In real systems

In a typical company running Spring Boot on Kubernetes, the platform team provides a base: a builder or base image, a Helm chart or deployment template with probes, a `preStop` delay and a 45–60 second grace period, and a policy that blocks images running as root. Application teams own the Spring side of the contract — graceful shutdown, probe groups, actuator exposure and timeouts. Continuous integration builds the image once per commit, tags it with the commit hash, and the same image is promoted through staging to production with only configuration changing between environments. Docker Compose support lives on developer laptops, Testcontainers in the test suite, and neither reaches the artifact.

Shutdown problems usually surface as a small spike of `502` or `503` responses at every deployment. The usual causes, in order of frequency, are: no `preStop` delay, a shell-form entry point swallowing SIGTERM, a grace period shorter than the drain timeout, and long-running requests (exports, streaming) that can never finish within any reasonable deadline and should be moved to background jobs.

## Common mistakes

> [!MISTAKE] Assuming graceful shutdown alone prevents deploy errors
> Graceful shutdown handles requests the instance has already accepted. Requests routed to it after SIGTERM, before load balancers update, still fail. Add a `preStop` delay so routing changes first.

- **Timeout larger than the platform's grace period.** Setting `timeout-per-shutdown-phase=60s` with Kubernetes' default 30 s grace period means SIGKILL interrupts the drain. Size the grace period from the timeout, not the other way round.
- **Shell-form `ENTRYPOINT`.** Java runs under `/bin/sh`, never sees SIGTERM, and is killed after the grace period. Use exec form.
- **Worker exits right after starting** after switching to virtual threads. Add `spring.main.keep-alive=true`.
- **`spring-boot-docker-compose` as a normal dependency.** The production jar tries to start Docker. Use `optional` (Maven) or `developmentOnly` (Gradle).
- **Copying the fat jar into one layer.** Each release pushes the full jar. Extract layers or use buildpacks.
- **`exposure.include=*` in a shared configuration file.** It exposes `heapdump` and `env`. Use an allowlist and a protected management port.

## Interview perspective

**"What happens when Kubernetes stops your Spring Boot pod?"** A strong answer walks the timeline: endpoints removal and `preStop` in parallel with SIGTERM delivery, the JVM shutdown hook closing the context, readiness switching to refusing traffic, the web server draining within `timeout-per-shutdown-phase`, beans destroyed, then exit — and SIGKILL if the grace period runs out. Mention that hooks never run on SIGKILL, so work must be retry-safe.

**"Why might a Spring Boot app exit immediately after startup?"** No non-daemon thread remains: a non-web application whose work runs on virtual threads or other daemon threads. Fix with `spring.main.keep-alive=true`. A follow-up may ask why web apps are unaffected — the server's own non-daemon threads keep the JVM alive.

**"Buildpacks or Dockerfile?"** Discuss maintenance versus control: buildpacks remove Dockerfile and JRE maintenance and add a memory calculator; a layered Dockerfile gives full control. Both rely on the same layer index, and both avoid the single-fat-layer problem.

**"Which Actuator endpoints are dangerous?"** `heapdump` (secrets in memory), `env`/`configprops` if values are shown, `loggers` (writable), and `shutdown`. Expose an allowlist, separate the management port, and authenticate.

## Practice

1. Write a Spring MVC endpoint that sleeps for 15 seconds. Run the application with `server.shutdown=graceful` and a 20 s timeout, call the endpoint, and send SIGTERM (`kill <pid>`) while it is running. Confirm the request completes. Repeat with a 5 s timeout and read the log message.
2. Create a non-web Spring Boot application with one `@Scheduled(fixedRate = 1000)` method that logs a line. Enable `spring.threads.virtual.enabled=true` and observe the exit; then add `spring.main.keep-alive=true`.
3. Build an image with `spring-boot:build-image` and another with the layered Dockerfile. Change one controller, rebuild both, and compare how many layers Docker reports as new.
4. Write your own team's version of the checklist, with one command or HTTP request that verifies each item.

```quiz
Q: A Spring Boot 3.4 service has `spring.lifecycle.timeout-per-shutdown-phase=40s` and runs on Kubernetes with the default `terminationGracePeriodSeconds`. What happens to a request that needs 35 seconds when the pod is stopped?
- [ ] It completes, because graceful shutdown waits up to 40 seconds
- [x] It is likely cut off, because Kubernetes sends SIGKILL after its 30-second grace period
- [ ] It is rejected with 503 before it starts
- [ ] Spring extends the Kubernetes grace period automatically
> The platform's grace period (30 s by default) is a hard limit: when it expires the process receives SIGKILL, which no shutdown hook can intercept. Spring's timeout only applies within the time the platform allows, so the grace period must exceed the drain timeout plus any `preStop` delay. Spring cannot change Kubernetes settings.
```

```quiz
Q: A non-web Spring Boot worker runs scheduled jobs. After setting `spring.threads.virtual.enabled=true` it exits a second after startup with no error. Why?
- [ ] Virtual threads cannot run `@Scheduled` methods
- [ ] The scheduler is disabled when virtual threads are enabled
- [x] Virtual threads are always daemon threads, so no non-daemon thread keeps the JVM alive
- [ ] The application context failed to refresh
> The JVM exits when only daemon threads remain. The scheduler now runs on virtual threads, which are always daemons, and a non-web application has no server threads. The context started successfully; Spring's shutdown hook then closed it. `spring.main.keep-alive=true` adds a non-daemon thread for the context's lifetime.
```

```quiz
Q: What is the main benefit of copying the four extracted layers in separate `COPY` instructions rather than copying the jar once?
- [ ] The application starts faster because classes are unpacked
- [x] After a code change only the small application layer is rebuilt, pushed and pulled
- [ ] The image no longer needs a JRE
- [ ] Dependencies are verified against a checksum at startup
> Each `COPY` creates a layer identified by its content. Libraries rarely change, so their layers keep the same hash and are reused from cache and the registry. Unpacking can also slightly improve startup, but that is not why the layers are split; the image still needs a JRE.
```

## Quick revision {#quick-revision}

- Platforms send **SIGTERM**, wait a grace period (Kubernetes 30 s, `docker stop` 10 s), then **SIGKILL**. Shutdown hooks run on SIGTERM/SIGINT/`System.exit`, never on SIGKILL.
- Boot's hook closes the context: readiness → `REFUSING_TRAFFIC`, `SmartLifecycle` phases stop (web server drains), beans destroyed.
- `server.shutdown=graceful` (default since 3.4; `immediate` before) and `spring.lifecycle.timeout-per-shutdown-phase` (default 30 s, **per phase**).
- Tomcat/Jetty/Netty stop accepting connections; Undertow answers 503.
- Kubernetes: `preStop` sleep so routing updates first; grace period > preStop + drain + cleanup. Use exec-form `ENTRYPOINT`.
- JVM exits when only **daemon** threads remain; **virtual threads are always daemons**. Non-web apps on virtual threads need `spring.main.keep-alive=true` (Boot 3.2+).
- Buildpacks: `spring-boot:build-image` / `bootBuildImage`, Paketo builder, JRE chosen via `BP_JVM_VERSION`, memory calculator, non-root, fixed 1980 date for reproducibility, needs a Docker daemon.
- Docker Compose support (3.1+): `spring-boot-docker-compose` as `optional`/`developmentOnly`; runs `compose up`, creates `ConnectionDetails`; default `start-and-stop`, stop command `stop`, skipped in tests; `org.springframework.boot.ignore` label.
- Layers: `dependencies`, `spring-boot-loader`, `snapshot-dependencies`, `application`. `java -Djarmode=tools -jar app.jar extract --layers --launcher` (3.3+); launcher `org.springframework.boot.loader.launch.JarLauncher`.
- Unsafe in production: `spring.application.admin.enabled` (JMX shutdown), `exposure.include=*`, public `heapdump`/`env`/`loggers`, `shutdown` endpoint, DevTools remote, H2 console, stack traces in errors.
- Checklist: lifecycle, profiles and secrets, actuator allowlist, timeouts and pools, memory limits, structured logs and metrics, reproducible non-root images with immutable tags.

## Key takeaways {#key-takeaways}

- Stopping safely means stop accepting, drain with a deadline, then exit — and the platform's grace period must leave room for all of it.
- Graceful shutdown cannot fix routing lag or hard kills; add a `preStop` delay and make work retry-safe.
- A JVM stays alive only while a non-daemon thread runs; virtual threads never count, so long-running non-web apps need `spring.main.keep-alive`.
- Buildpacks and layered Dockerfiles both exploit Boot's layer index so that a code change ships a small layer instead of the whole jar.
- Docker Compose support is a development convenience and must stay out of the production artifact.
- Remote admin and broad Actuator exposure turn convenience into an attack surface; ship an allowlist and verify the checklist against a running instance.
