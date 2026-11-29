---
summary: A Spring Boot web application carries its own web server inside the jar. You will learn how Boot creates and starts embedded Tomcat (or Jetty), how to configure ports, context paths, compression, HTTP/2 and TLS through SSL bundles, how the servlet thread-per-request model limits throughput, what changes when virtual threads are enabled, and when a traditional WAR deployment still makes sense.
difficulty: intermediate
minutes: 55
objectives:
  - Explain how Spring Boot creates, starts and stops an embedded servlet container during the application lifecycle
  - Configure port, context path, compression, HTTP/2 and TLS with properties and SSL bundles
  - Swap embedded Tomcat for Jetty and explain the current status of Undertow
  - Calculate the throughput limit of a thread-per-request server and identify which Tomcat settings bound it
  - Decide when to enable virtual threads and name the pitfalls that remain
  - Compare executable JAR and WAR deployment and convert an application to a deployable WAR
---

## Introduction

Classic Java web applications were deployed *into* a server. Operations installed Apache Tomcat or a full application server on a machine, and developers handed over a WAR (Web Application Archive) file that the server unpacked and ran next to other applications. The server's version, its thread settings and its TLS certificates were configured separately from the application, often by a different team.

Spring Boot reverses that relationship. The **embedded web server** is a servlet container — Tomcat by default — included as an ordinary library in your application. Your `main` method starts Spring, Spring creates the server object, registers the `DispatcherServlet` and filters with it, and opens the port. The result is a single executable jar: `java -jar orders.jar` and the service is listening on port 8080. The server version is a dependency in your build, its configuration is ordinary Spring properties, and every environment runs the exact same artifact.

This matters to a backend engineer for two reasons. Operationally, it is why Boot services fit containers so well: one process, one port, configuration from the environment. And for performance, the embedded server's threading model decides how many requests the service can handle at once — knowing that model is how you size thread pools, set timeouts and judge whether virtual threads will help.

## Before you start

- [[c6-servlet-foundations]] — what a servlet, filter and servlet container are.
- [[c6-spring-application]] — what `SpringApplication.run()` does and how the web application type is chosen.
- [[c6-properties]] — how `server.*` properties are supplied and overridden.
- [[c3-thread-pools]] — what a thread pool is and why tasks queue when it is full.
- [[c3-virtual-threads]] — Java 21 virtual threads, needed for the virtual-thread section.
- [[c4-tls]] — the basics of certificates and TLS handshakes.

## The intuition

Think of the old model as renting a stall in a market hall: the hall (the application server) provides the doors, the electricity and the opening hours, and many stalls share it. The embedded model is a food truck: the kitchen brings its own generator and serving hatch, parks anywhere, and opens when the cook decides. The truck is self-contained and identical wherever it parks, which is exactly what containers and cloud platforms want.

Inside the truck, the serving hatch has a fixed number of cooks. Each order (request) is handed to one cook, who works on it from start to finish — including standing idle while the oven heats (waiting on a database). When all cooks are busy, new customers wait in line. That is the **thread-per-request** model, and most of the tuning in this lesson is about how many cooks you have, how long the line may grow, and — with virtual threads — letting a cook step away while the oven heats. The analogy breaks in one respect: a real cook is expensive, whereas a virtual thread costs a few hundred bytes, which is why the virtual-thread model changes the arithmetic so much.

## Embedded Tomcat {#c6-embedded-tomcat}

**Embedded Tomcat** is the Apache Tomcat servlet container used as a library inside a Spring Boot application rather than installed as a standalone server. It is the default because `spring-boot-starter-web` depends on `spring-boot-starter-tomcat`, which brings `tomcat-embed-core` and related jars. Spring Boot 3.x uses Tomcat 10.1 (Jakarta Servlet 6.0); Spring Boot 4.0 moves to Tomcat 11 (Servlet 6.1).

### How Boot starts it

Nothing in your code mentions Tomcat. Boot detects the servlet API on the classpath, deduces a servlet web application (see [[c6-web-application-type]]) and creates a `ServletWebServerApplicationContext`. Auto-configuration contributes a `TomcatServletWebServerFactory` bean, because Tomcat classes are present. During context refresh:

```mermaid title="Embedded Tomcat inside the context lifecycle"
sequenceDiagram
  participant Ctx as ServletWebServerApplicationContext
  participant F as TomcatServletWebServerFactory
  participant T as Tomcat
  participant DS as DispatcherServlet
  Ctx->>Ctx: refresh() begins, bean definitions loaded
  Ctx->>F: onRefresh(): getWebServer(initializers)
  F->>T: create Tomcat, Connector, Context
  T->>DS: ServletContextInitializers register servlet and filters
  Ctx->>Ctx: create remaining singleton beans
  Ctx->>T: finishRefresh: start connector, open port
  Ctx-->>Ctx: publish ServletWebServerInitializedEvent
```

In `onRefresh()` the context asks the factory for a `WebServer`. The factory builds a Tomcat instance, a **connector** (the component that owns the listening socket and its protocol), and a single web application context, then runs Boot's `ServletContextInitializer` beans — these register the `DispatcherServlet` and every `Filter` bean. Tomcat is initialised at this point but **does not accept connections yet**. The rest of your singletons are created, and only at the end of refresh is the connector started and the port bound. Boot then publishes a `ServletWebServerInitializedEvent`, which carries the actual port — useful with `server.port=0`, which picks a free random port, as tests do ([[c6-random-port-tests]]). This ordering means a request can never reach a half-initialised application: if any bean fails to start, the port was never opened.

On shutdown the context stops the server before destroying beans. With `server.shutdown=graceful` (the default from Spring Boot 3.4; `immediate` before that), Tomcat stops accepting new requests and lets in-flight ones finish within `spring.lifecycle.timeout-per-shutdown-phase` (default 30 s) — see [[c6-graceful-shutdown]].

### Customising Tomcat

Most settings are properties under `server.tomcat.*` (covered with their meaning in the thread-per-request section). For anything properties do not expose, register a customizer bean, which Boot applies to the factory before the server is created:

```java title="TomcatConfig.java"
@Configuration
class TomcatConfig {
    @Bean
    WebServerFactoryCustomizer<TomcatServletWebServerFactory> tomcatCustomizer() {
        return factory -> factory.addConnectorCustomizers(connector -> {
            // Reject request lines and headers larger than 16 KB at the socket level
            connector.setProperty("maxHttpRequestHeaderSize", "16384");
        });
    }
}
```

`WebServerFactoryCustomizer<T>` is typed by factory, so a Tomcat customizer silently does nothing if you later switch to Jetty — prefer properties (here `server.max-http-request-header-size=16KB`) when one exists, because they work across servers. This is a Spring fragment and was not run here.

## Jetty and Undertow alternatives {#c6-jetty-undertow}

Boot can embed other servlet containers instead of Tomcat. **Eclipse Jetty** is a mature, lightweight container often chosen for its small footprint and strong HTTP/2 and WebSocket support. **Undertow**, from Red Hat's JBoss project, is a non-blocking container that was popular for low memory use. Your controllers do not change when you switch, because they program against the Servlet API and Spring MVC, not against a specific container.

To switch, exclude the Tomcat starter and add another:

```xml title="pom.xml (fragment)"
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-web</artifactId>
  <exclusions>
    <exclusion>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-tomcat</artifactId>
    </exclusion>
  </exclusions>
</dependency>
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-jetty</artifactId>
</dependency>
```

Auto-configuration then finds Jetty classes instead of Tomcat ones and creates a `JettyServletWebServerFactory`. The common `server.*` properties (port, compression, SSL, HTTP/2, shutdown) still apply; container-specific tuning moves to `server.jetty.*`. Forgetting the exclusion leaves both on the classpath, and Boot picks Tomcat because its auto-configuration is checked first — a frequent "why is it still Tomcat?" question.

**Version status matters for Undertow.** Spring Boot 3.x still provides `spring-boot-starter-undertow`, but Undertow had not adopted Servlet 6.1, and Spring Boot 4.0 removed Undertow support. New projects should choose between Tomcat and Jetty. Reactive WebFlux applications are a separate case: their default server is Reactor Netty, not a servlet container ([[c6-webmvc-vs-webflux]]).

How to choose in practice: stay on Tomcat unless you have a concrete reason. It is the default, best documented and most widely run, so problems and tuning advice are easy to find. Teams pick Jetty when they already operate it, want its particular HTTP/2 or WebSocket behaviour, or standardise on Eclipse tooling. Throughput differences between the containers are usually small compared with your application's own database and network time.

## Server port, context path and compression {#c6-server-customization}

The most common server settings are container-independent properties under `server.*`. They configure the factory before the server starts, so they work for Tomcat and Jetty alike.

```properties title="application.properties"
server.port=8081
server.address=0.0.0.0
server.servlet.context-path=/orders
server.compression.enabled=true
server.compression.mime-types=text/html,text/css,application/javascript,application/json
server.compression.min-response-size=2KB
server.max-http-request-header-size=16KB
```

**`server.port`** (default 8080) chooses the listening port; `0` picks a random free port, and `-1` creates the application context without opening any HTTP port, which is occasionally useful for tests. **`server.address`** binds to a specific network interface. In a container the port is usually fixed and mapped by the platform; the twelve-factor habit is to supply it as `SERVER_PORT`.

**`server.servlet.context-path`** puts the whole application under a prefix. With `/orders`, a controller mapped to `/items` answers at `http://host:8081/orders/items`, and a request to `/items` returns 404. Context paths were essential when many WARs shared one server; with one service per container they are less common, and the prefix is often handled by an ingress or API gateway instead. If you do use one, remember that health checks and links must include it.

**Response compression** gzips responses when the client sends `Accept-Encoding: gzip`, the response's content type is in `mime-types`, and its body is at least `min-response-size` (default 2 KB). It is off by default. JSON and HTML often compress to a fraction of their size, which helps slow mobile links, at the cost of CPU on every response. Bodies smaller than the threshold are not worth it: compression headers and CPU cost exceed the saving. When a reverse proxy or CDN already compresses, enabling it in Boot too just wastes CPU; decide which layer does it.

Other frequently used settings: `server.servlet.session.timeout` for HTTP sessions, `server.error.*` for the default error response ([[c6-exception-handling]]), and `server.forward-headers-strategy=native` or `framework` when running behind a proxy that sets `X-Forwarded-*` headers, so redirects and generated links use the public scheme and host instead of the internal ones.

## HTTP/2, TLS and SSL bundles {#c6-http2-ssl-bundles}

**TLS** (Transport Layer Security) encrypts the connection between client and server; **HTTP/2** is a newer HTTP wire protocol that multiplexes many requests over one connection with compressed headers. Browsers only use HTTP/2 over TLS, so the two are usually configured together. Many deployments terminate TLS at a load balancer instead ([[c4-tls-termination]]); this section covers the case where the Boot application itself serves HTTPS, which is needed for end-to-end encryption or mutual TLS between services.

### Classic TLS configuration

```properties title="application.properties"
server.port=8443
server.ssl.key-store=classpath:keystore.p12
server.ssl.key-store-type=PKCS12
server.ssl.key-store-password=${KEYSTORE_PASSWORD}
server.ssl.key-alias=orders
server.http2.enabled=true
```

With `server.ssl.*` set, the connector serves HTTPS only on that port — Boot does not open a second plain-HTTP connector unless you add one in a customizer. `server.http2.enabled=true` lets clients negotiate HTTP/2 through ALPN during the TLS handshake. With Tomcat it can also serve `h2c` (HTTP/2 over cleartext) when TLS is not configured, which is mostly used between services or behind proxies.

### SSL bundles

Spring Boot 3.1 introduced **SSL bundles**: named sets of trust material — key store, trust store, or PEM certificate and private key files — defined once under `spring.ssl.bundle.*` and referred to by name wherever TLS is needed. Before bundles, the embedded server, Redis, Kafka, the Mongo client and HTTP clients each had their own differently named certificate properties.

```yaml title="application.yml"
spring:
  ssl:
    bundle:
      pem:
        web-server:
          reload-on-update: true
          keystore:
            certificate: "file:/etc/tls/tls.crt"
            private-key: "file:/etc/tls/tls.key"
server:
  port: 8443
  http2:
    enabled: true
  ssl:
    bundle: web-server
```

`pem` bundles read PEM files — the format produced by cert-manager and Let's Encrypt — so you no longer convert certificates to a PKCS12 key store; `jks` bundles read Java key stores. `server.ssl.bundle` points the embedded server at the bundle, and the same bundle can be used by `RestClient` builders ([[c6-restclient]]) or data clients through their `ssl.bundle` properties.

`reload-on-update: true` (Boot 3.2+) watches the files and hot-swaps the certificate in the running Tomcat or Netty server when they change. This matters because certificates from automated authorities are short-lived — Let's Encrypt issues 90-day certificates and is moving shorter — and a restart for every renewal is unwelcome. The files must be on the filesystem (`file:`), not inside the jar, to be watched.

## Servlet thread-per-request model {#c6-thread-per-request}

The **thread-per-request model** means the servlet container assigns one worker thread to each request, and that thread runs the entire request — filters, `DispatcherServlet`, your controller, database calls, response writing — before it is returned to a pool. Code is simple to write and debug, because everything for one request happens on one thread with an ordinary call stack. The cost is that a thread is occupied even while it does nothing but wait for a database or remote API.

### Inside Tomcat's NIO connector

Tomcat's default connector (NIO) separates connections from threads:

```mermaid title="Tomcat NIO connector: connections are cheap, workers are limited"
flowchart LR
  C["Clients"] --> A["Acceptor thread"]
  A -->|"over max-connections: OS backlog up to accept-count"| Q["OS accept queue"]
  A --> P["Poller: watches idle keep-alive sockets"]
  P -->|"data ready"| W["Worker pool: threads.max = 200"]
  W --> App["Filters, DispatcherServlet, controller"]
```

An **acceptor** thread accepts TCP connections. A **poller** uses non-blocking I/O to watch many idle connections (for example keep-alive connections between requests) without dedicating a thread to each. When a request's bytes arrive, the poller hands the socket to a **worker** thread from the pool, which reads the request and runs your code. The key properties and their Spring Boot 3.x defaults:

| Property | Default | Meaning |
|---|---|---|
| `server.tomcat.threads.max` | 200 | Maximum worker threads, i.e. requests processed concurrently |
| `server.tomcat.threads.min-spare` | 10 | Workers kept alive when idle |
| `server.tomcat.max-connections` | 8192 | Connections Tomcat accepts and tracks at once |
| `server.tomcat.accept-count` | 100 | OS-level queue for connections beyond `max-connections` |
| `server.tomcat.connection-timeout` | 20 s (Tomcat's default) | How long to wait for request data after connecting |

So up to 8,192 connections can be open, but only 200 requests run at a time; the rest wait — accepted connections wait for a free worker, and beyond `max-connections` the operating system queues up to 100 more before refusing.

### The arithmetic of blocking

**Little's law** relates the three numbers that matter: concurrency = throughput × latency. If each request holds a worker for 100 ms (mostly waiting on the database), 200 workers sustain at most 200 / 0.1 s = 2,000 requests per second. If the database slows to 1 s per call, the same pool caps out at 200 requests per second, queues build, latency rises further, and clients time out — even though the CPU is nearly idle. Here is that effect scaled down, using two worker threads and requests that block for 200 ms:

```java title="PoolQueue.java"
import java.util.concurrent.*;

public class PoolQueue {
    public static void main(String[] args) throws Exception {
        // Two worker threads stand in for Tomcat's request pool; each "request"
        // blocks for 200 ms as if waiting on a database.
        ExecutorService workers = Executors.newFixedThreadPool(2);
        long start = System.nanoTime();
        CountDownLatch done = new CountDownLatch(6);
        for (int i = 1; i <= 6; i++) {
            int id = i;
            workers.submit(() -> {
                try { Thread.sleep(200); } catch (InterruptedException e) { return; }
                long ms = (System.nanoTime() - start) / 1_000_000;
                long rounded = Math.round(ms / 100.0) * 100;
                System.out.println("request " + id + " finished at ~" + rounded + " ms");
                done.countDown();
            });
        }
        done.await();
        workers.shutdown();

        ExecutorService virtual = Executors.newVirtualThreadPerTaskExecutor();
        long start2 = System.nanoTime();
        CountDownLatch done2 = new CountDownLatch(6);
        for (int i = 1; i <= 6; i++) {
            virtual.submit(() -> {
                try { Thread.sleep(200); } catch (InterruptedException e) { return; }
                done2.countDown();
            });
        }
        done2.await();
        long ms = (System.nanoTime() - start2) / 1_000_000;
        System.out.println("virtual threads: all 6 finished at ~" + Math.round(ms / 100.0) * 100 + " ms");
        virtual.close();
    }
}
```

```output
request 2 finished at ~200 ms
request 1 finished at ~200 ms
request 3 finished at ~400 ms
request 4 finished at ~400 ms
request 6 finished at ~600 ms
request 5 finished at ~600 ms
virtual threads: all 6 finished at ~200 ms
```

The order within each pair depends on thread scheduling and can differ between runs; the times are rounded to the nearest 100 ms. With two workers, requests complete in waves: the third request cannot start until a worker frees up, so it finishes at about 400 ms, though its own work took 200 ms. That waiting is queueing latency, and it is what users feel when a Tomcat pool is saturated. The last line previews the next section: with a virtual thread per task, all six sleep at the same time.

### What to do about it

The model is fine for most services; the risks are slow dependencies and long-running requests. Set client timeouts on every outbound call ([[c6-client-timeouts]]) so a slow dependency cannot hold workers indefinitely. Size the database connection pool together with the worker pool: 200 workers sharing a 10-connection pool means up to 190 workers waiting for a connection. Raise `threads.max` cautiously — each platform thread reserves stack memory (often 512 KB–1 MB of address space) and adds context-switching. For long-running or streaming responses, servlet async ([[c6-mvc-async]]) releases the worker while work continues elsewhere.

## Boot virtual thread integration {#c6-virtual-threads-boot}

**Virtual threads** (final in Java 21, [[c3-virtual-threads]]) are threads managed by the JVM rather than the operating system. When a virtual thread blocks on I/O, the JVM unmounts it from its carrier OS thread, which is freed to run another virtual thread. Millions can exist at once. Spring Boot 3.2 added a single switch to use them across the application:

```properties title="application.properties"
spring.threads.virtual.enabled=true
```

On Java 21 or later, this property makes Boot configure:

- **Embedded Tomcat and Jetty** to run each request on a new virtual thread instead of a pooled platform worker.
- The auto-configured **`AsyncTaskExecutor`** (used by `@Async`, MVC async processing and others) as a `SimpleAsyncTaskExecutor` that creates virtual threads ([[c6-task-executor-auto-config]]).
- The **task scheduler** for `@Scheduled` methods to use virtual threads ([[c6-task-scheduler-auto-config]]).
- Several integrations such as RabbitMQ and Kafka listener containers and Spring Data Redis listeners.

On Java 17 the property has no effect. With it enabled, the "200 workers" ceiling disappears: a request blocked on JDBC no longer pins a scarce thread, so throughput for I/O-bound services is no longer limited by `threads.max`. Your code stays in the familiar blocking, one-request-one-thread style — that is the attraction compared with rewriting for reactive WebFlux.

### What does not change

Virtual threads remove the thread limit, not the other limits, and several pitfalls remain:

**Downstream capacity becomes the bottleneck.** If 5,000 virtual threads hit a 20-connection Hikari pool, 4,980 wait for a connection, and a downstream service with no thread limit in front of it can be overwhelmed. Keep connection pools bounded and add explicit concurrency limits (a semaphore, a rate limiter) for fragile dependencies; you have lost the accidental back-pressure the 200-thread pool provided.

**Pinning.** A virtual thread blocked inside a `synchronized` block could not unmount on JDK 21–23, so it held its carrier OS thread, and with few carriers the whole application could stall. JDK 24 (JEP 491) removed this limitation for `synchronized`; on Java 21 prefer `ReentrantLock` around blocking calls and check libraries for long `synchronized` sections. Native calls still pin on all versions.

**CPU-bound work gains nothing.** Virtual threads help when threads mostly wait. Image processing or heavy JSON transformation needs CPU cores, not more threads.

**ThreadLocal-heavy code.** Each request now gets a fresh thread, so per-thread caches that relied on pooled threads being reused are rebuilt every time ([[c3-vt-threadlocal]]).

**Daemon threads and keep-alive.** Virtual threads are always daemon threads, so the JVM can exit when only virtual threads remain. An application with no web server that relies on, say, a scheduler to keep running should set `spring.main.keep-alive=true` (Boot 3.2+).

In practice, enable virtual threads for I/O-bound servlet services on Java 21+, load-test with realistic downstream limits, and watch for pinning with the JDK's `jdk.VirtualThreadPinned` JFR event.

## Executable JAR vs traditional WAR {#c6-war-deployment}

Spring Boot supports two packaging styles. An **executable JAR** contains your classes, all dependency jars and the embedded server, and runs with `java -jar`. A **WAR** (Web Application Archive) is the traditional format deployed into an external servlet container that is already running.

### The executable JAR

Boot's build plugin repackages the normal jar into a nested layout ([[c6-executable-jar]]):

```text title="orders.jar layout (Spring Boot 3.2+)"
META-INF/MANIFEST.MF         Main-Class: org.springframework.boot.loader.launch.JarLauncher
                             Start-Class: com.acme.orders.OrdersApplication
BOOT-INF/classes/            your compiled classes and application.yml
BOOT-INF/lib/                dependency jars, including tomcat-embed-core
org/springframework/boot/loader/...   the launcher classes
```

`java -jar` runs `JarLauncher` (moved to the `org.springframework.boot.loader.launch` package in Boot 3.2), which builds a class loader able to read the nested jars and then calls your `main`. One artifact contains everything; the Java runtime is the only prerequisite, and container images are built from it directly or as layers ([[c6-layered-container-images]]).

### Building a deployable WAR

Some organisations still run shared Tomcat or commercial application servers. To deploy there, three changes are needed:

```xml title="pom.xml (fragment)"
<packaging>war</packaging>

<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-tomcat</artifactId>
  <scope>provided</scope>   <!-- the external server supplies Tomcat -->
</dependency>
```

```java title="OrdersApplication.java"
@SpringBootApplication
public class OrdersApplication extends SpringBootServletInitializer {

    @Override
    protected SpringApplicationBuilder configure(SpringApplicationBuilder builder) {
        return builder.sources(OrdersApplication.class);
    }

    public static void main(String[] args) {
        SpringApplication.run(OrdersApplication.class, args);
    }
}
```

The packaging becomes `war`; the embedded Tomcat dependency becomes `provided` so its classes are not used when deployed (Gradle uses `providedRuntime`); and the main class extends `SpringBootServletInitializer`. When the external container starts the WAR, it discovers that initializer through the Servlet 3.0+ `ServletContainerInitializer` mechanism and calls `configure`, which tells Boot where your configuration is. Boot then builds the application context *inside* the container's `ServletContext` instead of creating its own server. Because `main` remains, the repackaged WAR can still run with `java -jar` (Boot places provided jars under `WEB-INF/lib-provided` for that purpose).

The external server must match: Spring Boot 3 requires a Jakarta EE 10 container with Servlet 6.0, such as Tomcat 10.1 or later; a Tomcat 9 (`javax.servlet`) server cannot run it. When deployed, the `server.*` properties for port, TLS and threads no longer apply — the external server's own configuration controls those.

### Choosing

| Concern | Executable JAR | WAR in external server |
|---|---|---|
| Deployment unit | One self-contained process | Archive dropped into a running server |
| Server version | Your dependency, upgraded with the app | Owned by the server's operators |
| Configuration | `server.*` properties | Server's XML and admin tools |
| Several apps per server | No (one per process/container) | Yes, sharing memory and ports |
| Containers and cloud platforms | Natural fit | Possible but adds a layer |

Choose the JAR for new services. Choose a WAR only when the deployment environment requires it — a mandated application server, shared hosting with strict operational controls, or an incremental migration of a legacy estate.

## How it works internally

The pieces fit together during `SpringApplication.run()`. Boot deduces `SERVLET` application type and creates an `AnnotationConfigServletWebServerApplicationContext`. `ServletWebServerFactoryAutoConfiguration` registers the factory for whichever container is on the classpath (Tomcat first, then Jetty, then Undertow in 3.x), and binds `server.*` into a `ServerProperties` bean which a customizer applies to the factory. `DispatcherServletAutoConfiguration` registers the `DispatcherServlet` through a `DispatcherServletRegistrationBean`, and every `Filter` bean is wrapped in a registration. During `onRefresh` the factory creates the server and applies these registrations; at the end of refresh a `SmartLifecycle` bean starts it. If `spring.threads.virtual.enabled` is true on Java 21+, an additional customizer replaces the connector's executor with one that creates a virtual thread per task.

A request then flows: acceptor accepts the TCP connection, poller detects readable bytes, a worker (pooled platform or new virtual thread) parses HTTP, runs the filter chain, then `DispatcherServlet` maps it to your controller — the lifecycle continued in [[c6-request-lifecycle]].

## In real systems

A typical production deployment runs one Boot jar per container on Kubernetes. The container listens on a fixed port such as 8080, TLS terminates at an ingress or service mesh, `server.forward-headers-strategy` makes the application aware of the original HTTPS request, compression is handled at the edge, and `server.shutdown=graceful` with a pre-stop delay lets rolling deployments drain traffic. Services with end-to-end TLS requirements mount certificates from cert-manager and use a PEM SSL bundle with `reload-on-update`.

Tuning happens in response to measurements: Tomcat exposes `tomcat.threads.busy` and `tomcat.threads.config.max` metrics through Micrometer when `server.tomcat.mbeanregistry.enabled=true`, and a busy count pinned at the maximum with rising latency signals a saturated pool. Teams on Java 21+ increasingly enable virtual threads for I/O-heavy services instead of raising `threads.max`, while keeping database pool sizes and timeouts deliberate.

## Trade-offs and alternatives

Embedding the server makes every environment identical and deployment trivial, and it puts server upgrades in the application team's hands — which is also a responsibility: a Tomcat security fix means rebuilding and redeploying every service, typically by bumping the Spring Boot version. An external application server centralises that work and can host several applications in one JVM, but couples their lifecycles and configuration.

The thread-per-request model is simple and debuggable but bounded by the pool. Virtual threads lift the bound with minimal code change on Java 21+, while reactive WebFlux on Netty achieves similar concurrency with an event loop at the price of a different programming model ([[c6-webmvc-vs-webflux]]). Terminating TLS in the application gives end-to-end encryption and enables mutual TLS, while terminating at a load balancer centralises certificates and offloads CPU.

## Common mistakes

> [!MISTAKE] Raising server.tomcat.threads.max to fix slow responses
> If requests are slow because the database is slow or its pool is small, more threads only add more waiters, more memory and more context switching. Find what the threads are waiting for (a thread dump shows it, see [[c2-thread-dumps]]), fix the dependency or its timeouts, and size the connection pool and thread pool together.

**Adding Jetty without excluding Tomcat.** Both containers end up on the classpath and Boot keeps choosing Tomcat. Exclude `spring-boot-starter-tomcat`.

**Forgetting the context path in health checks.** With `server.servlet.context-path=/orders`, a probe hitting `/actuator/health` gets 404 and the platform restarts healthy pods.

**Expecting `server.*` settings to apply to a deployed WAR.** In an external container, port, TLS and threading come from the container's configuration.

**Enabling virtual threads and removing all limits.** Unbounded concurrency moves the overload to the database or downstream services; keep pools bounded and add concurrency limits.

**Enabling HTTP/2 and expecting browsers to use it over plain HTTP.** Browsers only speak HTTP/2 over TLS; `h2c` is for service-to-service or proxy traffic.

**Deploying a Boot 3 WAR to Tomcat 9.** Boot 3 uses the `jakarta.*` namespace and needs Servlet 6.0 (Tomcat 10.1+); the deployment fails with class-not-found errors.

## Interview perspective

> [!INTERVIEW] "Your Spring MVC service has 200 Tomcat threads and latency spikes when a downstream API slows down. Explain and fix."
> Walk through Little's law: each request now holds a worker longer, so the fixed pool saturates, requests queue in Tomcat, and latency climbs for every endpoint, including ones that do not call that API. Fixes, in order: timeouts and a circuit breaker on the downstream call so workers are released; bulkheads so one dependency cannot consume all workers ([[c12-thread-pool-isolation]]); then virtual threads on Java 21+ to remove the thread ceiling, with an explicit concurrency limit toward the slow API.

Other questions you may meet: *How does a Boot app start Tomcat without a server installation?* The `ServletWebServerApplicationContext` asks an auto-configured `TomcatServletWebServerFactory` for a `WebServer` during refresh and starts it at the end. *How do you switch to Jetty?* Exclude the Tomcat starter, add `spring-boot-starter-jetty`. *What does `spring.threads.virtual.enabled` change?* Request handling, the auto-configured task executor and scheduler, and several messaging listeners use virtual threads on Java 21+. *JAR or WAR?* JAR by default; WAR with `SpringBootServletInitializer` and a provided container dependency only when an external Servlet 6.0 container is mandated. A strong follow-up answer on virtual threads mentions pinning (and that JDK 24 fixed it for `synchronized`) and the loss of implicit back-pressure.

## Practice

1. Configure a service to listen on port 9443 with HTTPS from PEM files mounted at `/etc/tls/`, HTTP/2 enabled, certificates reloaded on change, and compression for JSON responses larger than 1 KB.
2. A Tomcat service handles requests that take 50 ms on average with 200 workers. What is its maximum throughput? After a database incident each request takes 400 ms; what happens to throughput and to queued requests?
3. Modify `PoolQueue` to use three workers and nine requests. Predict the completion waves before running it.
4. List the changes needed to deploy an existing Boot 3 application as a WAR to an external Tomcat 10.1, and the `server.*` settings that will stop having any effect.

```quiz
Q: When does embedded Tomcat begin accepting connections during Spring Boot startup?
- [ ] As soon as the main method starts, before the context is created
- [ ] When the TomcatServletWebServerFactory bean is created
- [x] At the end of context refresh, after all singleton beans have been created
- [ ] Only after all CommandLineRunner beans have finished
> The server is created in onRefresh but its connector is started only when refresh finishes, so a request can never reach a partially initialised context. Runners execute after refresh, so the port is already open while they run; readiness is what waits for them.
```

```quiz
Q: A thread-per-request service has 200 workers and each request spends 500 ms waiting on a database. Roughly what is the maximum throughput?
- [ ] 200 requests per second
- [x] 400 requests per second
- [ ] 2,000 requests per second
- [ ] Unlimited, because waiting threads use no CPU
> Little's law: throughput = concurrency / latency = 200 / 0.5 s = 400 requests per second. Waiting threads use no CPU but still occupy a worker, which is why the pool, not the CPU, sets the limit.
```

```quiz
Q: You add spring-boot-starter-jetty to a project with spring-boot-starter-web, but the logs still show Tomcat starting. Why?
- [ ] Jetty requires Java 21
- [x] spring-boot-starter-tomcat was not excluded, and Boot prefers Tomcat when both are present
- [ ] Jetty only works with WebFlux
- [ ] server.jetty.enabled=true must also be set
> spring-boot-starter-web pulls in the Tomcat starter. With both containers on the classpath, the Tomcat factory configuration is applied first. Excluding the Tomcat starter leaves only Jetty; there is no enable property.
```

```quiz
Q: After setting spring.threads.virtual.enabled=true on Java 21, a service under load starts failing with database connection timeouts. What is the most likely cause?
- [ ] Virtual threads cannot use JDBC
- [ ] The property disables the HikariCP pool
- [x] Concurrency is no longer capped at 200 workers, so far more requests now compete for a fixed-size connection pool
- [ ] Virtual threads are slower than platform threads for I/O
> Virtual threads remove the worker ceiling that used to limit how many requests reached the database at once. JDBC works on virtual threads, and the pool is unchanged; it is simply oversubscribed. Bound concurrency explicitly or size the pool and timeouts deliberately.
```

## Quick revision {#quick-revision}

- Embedded server = servlet container as a library; `spring-boot-starter-web` brings Tomcat (10.1 in Boot 3.x, 11 in Boot 4).
- `ServletWebServerApplicationContext.onRefresh()` creates the server via `TomcatServletWebServerFactory`; the port opens at the end of refresh; `ServletWebServerInitializedEvent` gives the real port.
- Customise with `server.*` properties first, `WebServerFactoryCustomizer<...Factory>` otherwise.
- Jetty: exclude `spring-boot-starter-tomcat`, add `spring-boot-starter-jetty`. Undertow exists in 3.x, removed in Boot 4.0.
- `server.port` (0 random, -1 no HTTP), `server.servlet.context-path`, `server.compression.enabled` (off by default, 2 KB threshold), `server.forward-headers-strategy` behind proxies.
- TLS via `server.ssl.*` or SSL bundles (`spring.ssl.bundle.pem|jks.<name>`, Boot 3.1+; `reload-on-update` 3.2+); `server.http2.enabled`; browsers use HTTP/2 only over TLS.
- Tomcat defaults: threads.max 200, min-spare 10, max-connections 8192, accept-count 100.
- Little's law: throughput = concurrency / latency.
- `spring.threads.virtual.enabled=true` (Boot 3.2+, Java 21+): virtual threads for Tomcat/Jetty requests, task executor, scheduler; watch pool limits, pinning (fixed for `synchronized` in JDK 24), `spring.main.keep-alive`.
- WAR: `packaging war`, Tomcat starter `provided`, extend `SpringBootServletInitializer`; needs Servlet 6.0 container (Tomcat 10.1+).

## Key takeaways {#key-takeaways}

- Spring Boot creates and starts the servlet container itself during context refresh, opening the port only once every bean is ready.
- Tomcat is the default; Jetty is a drop-in replacement through starter exclusion; Undertow is gone in Boot 4.
- Port, context path, compression, HTTP/2 and TLS are portable `server.*` properties, and SSL bundles give one reloadable definition of certificates for the server and clients.
- In the thread-per-request model the worker pool size divided by request latency bounds throughput, so slow dependencies saturate the server long before the CPU.
- Virtual threads remove the worker ceiling for I/O-bound code with one property on Java 21+, but connection pools and downstream services must still be protected.
- Package as an executable JAR by default; build a WAR only when an external Jakarta EE 10 container is required.
