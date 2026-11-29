---
summary: Every Spring Boot service starts with one line, SpringApplication.run(). You will learn what @SpringBootApplication switches on, the exact sequence of steps and events run() goes through, how Boot decides between a servlet, reactive or non-web application, how to run code at startup, how a Boot process reports success or failure through exit codes, and how to read and extend Boot's startup failure reports.
difficulty: intermediate
minutes: 55
objectives:
  - Explain the three annotations @SpringBootApplication combines and what each contributes
  - Trace SpringApplication.run() step by step, naming the event published at each stage
  - Predict which web application type Boot deduces from a classpath and override it
  - Choose between CommandLineRunner, ApplicationRunner and an ApplicationReadyEvent listener for startup work
  - Design exit codes for a batch-style Boot application with ExitCodeGenerator and ExitCodeExceptionMapper
  - Debug a failed startup using the failure analysis report, the condition report and a custom FailureAnalyzer
---

## Introduction

A plain Spring Framework application needs a fair amount of ceremony before it serves a single request: create an `ApplicationContext`, register configuration classes, load property files, create and start a web server, register the `DispatcherServlet` with it, and arrange for everything to shut down cleanly. A Spring Boot application replaces all of that with a class like this:

```java title="OrdersApplication.java"
package com.acme.orders;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class OrdersApplication {
    public static void main(String[] args) {
        SpringApplication.run(OrdersApplication.class, args);
    }
}
```

Two things are doing the work. The annotation `@SpringBootApplication` tells Spring *what* to configure: scan this package for your components, and switch on auto-configuration for everything on the classpath. The call `SpringApplication.run(...)` decides *how and in what order* the application comes to life: it prepares the configuration environment, picks the right kind of `ApplicationContext`, refreshes it (which creates all the beans and starts the embedded server), runs your startup code, and announces each stage through events.

Engineers need to understand this sequence because most hard startup problems live inside it. "My listener never fires", "my startup code runs before the database is ready", "the app starts Tomcat even though it is a batch job", "the container restarts the pod in a loop and the log only says `APPLICATION FAILED TO START`" — each is answered by knowing which step of `run()` you are in. This lesson walks through that sequence from the annotation to the process exit code.

## Before you start

- [[c5-ioc]] — what an IoC container is and why Spring creates your objects for you.
- [[c5-applicationcontext]] — what an `ApplicationContext` is and what `refresh()` does; this lesson builds directly on it.
- [[c5-component-scanning]] — how `@ComponentScan` finds `@Component` classes from a base package.
- [[c5-configuration]] — `@Configuration` classes, `@Bean` methods and `proxyBeanMethods`.
- [[c5-application-events]] — `ApplicationEvent`, `ApplicationListener` and `@EventListener`; Boot's startup events are ordinary Spring events.
- [[c6-project-structure]] — where the main class sits in a Boot project.

Auto-configuration itself is taught in [[c6-auto-configuration]]; here you only need to know that it exists and is switched on by the main annotation.

## The intuition

Think of opening a restaurant for the evening. Before guests arrive, the manager works through a fixed checklist: unlock the building and read today's notes (configuration), decide whether tonight is dine-in, takeaway only, or a private kitchen-only catering job (the application type), bring in the staff and equipment (create beans), turn on the ovens and open the doors (start the web server), run the pre-service tasks like tasting the sauces (runners), and only then flip the sign to "Open" (ready to accept traffic). At each step the manager announces what is happening so anyone who cares — the host, the kitchen — can react.

`SpringApplication.run()` is that checklist, and the announcements are **startup events**. The analogy stops working in one place: a restaurant can open its doors and still be tasting sauces, but in Spring Boot the "Open" sign — readiness — is deliberately only flipped *after* the runners finish, so a load balancer never sends traffic to an application that is still initialising.

## @SpringBootApplication composition {#c6-springbootapplication}

`@SpringBootApplication` is a **composed annotation**: an annotation whose own declaration carries other annotations, so placing it on a class has the same effect as placing all of those annotations there. Its source in Spring Boot 3.x is, stripped of attribute aliases:

```java title="SpringBootApplication.java (simplified from Spring Boot 3.x)"
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Inherited
@SpringBootConfiguration
@EnableAutoConfiguration
@ComponentScan(excludeFilters = {
        @Filter(type = FilterType.CUSTOM, classes = TypeExcludeFilter.class),
        @Filter(type = FilterType.CUSTOM, classes = AutoConfigurationExcludeFilter.class) })
public @interface SpringBootApplication { ... }
```

So the one annotation contributes three separate behaviours.

**`@SpringBootConfiguration`** is itself annotated with `@Configuration`. It makes the main class a configuration class, so you may declare `@Bean` methods on it. The extra marker exists so that Boot's test support can *find* the application's configuration: `@SpringBootTest` and the test slices search upward from the test's package for the class carrying `@SpringBootConfiguration` and use it as the root of the test context. That is why an application should have exactly one such class.

**`@EnableAutoConfiguration`** turns on auto-configuration: Boot loads a list of candidate configuration classes shipped by the libraries on your classpath and keeps those whose conditions match — a `DataSource` when a JDBC driver is present, Jackson's `ObjectMapper` when Jackson is present, and so on. The mechanics are the subject of [[c6-enable-auto-configuration]].

**`@ComponentScan`** with no `basePackages` scans the package of the annotated class and all its sub-packages. This is the reason the main class belongs in the root package (`com.acme.orders`) with everything else beneath it (`com.acme.orders.web`, `com.acme.orders.billing`). Put the main class in a sub-package and components in sibling packages are silently never found. The two exclude filters matter too. `TypeExcludeFilter` lets Boot's test slices remove beans they do not want from a scan; `AutoConfigurationExcludeFilter` stops a class that is an auto-configuration from being picked up as an ordinary component, because auto-configurations must be loaded *only* through the auto-configuration mechanism, where their ordering and conditions are respected.

### Attributes worth knowing

| Attribute | Alias for | Use |
|---|---|---|
| `exclude`, `excludeName` | `@EnableAutoConfiguration` | Switch off specific auto-configurations by class or by fully-qualified name |
| `scanBasePackages`, `scanBasePackageClasses` | `@ComponentScan` | Scan packages other than the main class's own |
| `proxyBeanMethods` | `@Configuration` | Whether `@Bean` methods on the main class are CGLIB-proxied (default `true`) |
| `nameGenerator` | `@ComponentScan` | Custom bean naming for scanned components |

```java title="Attribute examples"
@SpringBootApplication(
        scanBasePackages = {"com.acme.orders", "com.acme.shared.audit"},
        exclude = DataSourceAutoConfiguration.class)
public class OrdersApplication { ... }
```

Prefer `scanBasePackageClasses = AuditMarker.class` over string package names when you can: a rename in the IDE then updates the reference, whereas a misspelt string fails silently by scanning nothing.

### Writing the annotations out by hand

Because the annotation is only a composition, you can replace it with its parts — for example to drop component scanning in favour of explicit `@Import`s, which some teams do in very large codebases to make the bean set obvious:

```java title="Equivalent without component scanning"
@SpringBootConfiguration
@EnableAutoConfiguration
@Import({OrderController.class, OrderService.class})
public class OrdersApplication { ... }
```

The trade-off is that you must now list every component yourself. Most applications keep `@SpringBootApplication`.

> [!MISTAKE] Putting @ComponentScan or @EnableAutoConfiguration on a second class
> Adding a second `@SpringBootApplication` or `@EnableAutoConfiguration` elsewhere does not create a second application; it merely makes the configuration harder to reason about, and two `@SpringBootConfiguration` classes in one package tree confuse test-slice discovery. Keep one main class and add plain `@Configuration` classes for everything else.

## SpringApplication.run() {#c6-springapplication-run}

`SpringApplication.run(OrdersApplication.class, args)` is a convenience for `new SpringApplication(OrdersApplication.class).run(args)`. The class you pass is the **primary source**: the configuration class from which the context is built. `run()` returns the fully started `ConfigurableApplicationContext`, which you rarely need in a server but which batch jobs and tests use.

### What the constructor does

Creating a `SpringApplication` does not start anything. The constructor only gathers decisions that do not depend on configuration:

1. Records the primary sources.
2. **Deduces the web application type** from the classpath (servlet, reactive or none — see [[c6-web-application-type]]).
3. Loads `BootstrapRegistryInitializer`, `ApplicationContextInitializer` and `ApplicationListener` implementations listed in `META-INF/spring.factories` files on the classpath.
4. Finds the class containing `main` from the stack trace, for logging.

Splitting creation from running lets you customise the instance first:

```java title="Customising before run"
public static void main(String[] args) {
    SpringApplication app = new SpringApplication(OrdersApplication.class);
    app.setBannerMode(Banner.Mode.OFF);
    app.setAdditionalProfiles("local");
    app.addListeners(new StartupTimingListener());
    app.run(args);
}
```

`SpringApplicationBuilder` offers the same in fluent form (`new SpringApplicationBuilder(OrdersApplication.class).bannerMode(Banner.Mode.OFF).run(args)`), plus support for parent/child context hierarchies. Almost every setter has a property equivalent under `spring.main.*` — `spring.main.banner-mode=off`, `spring.main.lazy-initialization=true`, `spring.main.web-application-type=none` — which is usually better because it can change per environment without recompiling.

### The steps of run()

The method body in Spring Boot 3.x follows this order. The event published at each step is in the right-hand column; [[c6-startup-events]] explains what each event is good for.

| # | Step | Event published |
|---|---|---|
| 1 | Start a timer; create the `DefaultBootstrapContext` (a tiny registry usable before the real context exists) | — |
| 2 | Configure headless mode; load `SpringApplicationRunListener`s | `ApplicationStartingEvent` |
| 3 | Wrap `args` in `ApplicationArguments`; **prepare the `Environment`**: create it for the application type, add command-line arguments and property sources, process `application.properties`/`.yml` and active profiles | `ApplicationEnvironmentPreparedEvent` |
| 4 | Print the banner | — |
| 5 | **Create the `ApplicationContext`** of the class matching the web application type | — |
| 6 | Prepare the context: attach the environment, run `ApplicationContextInitializer`s | `ApplicationContextInitializedEvent` |
| 7 | Close the bootstrap context; log the startup info and active profiles; register `springApplicationArguments` and the banner as singletons; load the primary sources as bean definitions | `ApplicationPreparedEvent` |
| 8 | **Refresh the context**: process configuration classes (component scan, auto-configuration), run post-processors, create all non-lazy singletons, start the embedded web server, start `SmartLifecycle` beans | `ContextRefreshedEvent`, `WebServerInitializedEvent` (from the framework and the web server, not from `run()` itself) |
| 9 | Log `Started OrdersApplication in 2.1 seconds` | `ApplicationStartedEvent`, then `AvailabilityChangeEvent` (`LivenessState.CORRECT`) |
| 10 | **Call runners** (`ApplicationRunner`, `CommandLineRunner`) | — |
| 11 | Mark the application ready | `ApplicationReadyEvent`, then `AvailabilityChangeEvent` (`ReadinessState.ACCEPTING_TRAFFIC`) |

If anything throws between steps 2 and 11, `run()` catches it, publishes `ApplicationFailedEvent`, works out an exit code ([[c6-exit-codes]]), prints a failure analysis ([[c6-startup-failure-analysis]]), closes the context, and rethrows the exception wrapped so that `main` terminates.

```mermaid title="SpringApplication.run() at a glance"
flowchart TD
    A["new SpringApplication(primary source)"] --> B["deduce web application type"]
    B --> C["run(args)"]
    C --> D["prepare Environment"]
    D --> E["create ApplicationContext"]
    E --> F["prepare context, load sources"]
    F --> G["refresh(): beans, auto-config, web server"]
    G --> H["call runners"]
    H --> I["ready: accepting traffic"]
    G -->|"exception"| X["ApplicationFailedEvent, failure analysis, exit"]
    H -->|"exception"| X
```

### Why the order matters

Three consequences follow from this order, and each is a common source of confusion.

**The environment is complete before any bean exists.** Property sources (command-line arguments, environment variables, `application.yml`, profile-specific files) are all assembled in step 3. By the time `@Value` and `@ConfigurationProperties` beans are created in step 8, the configuration cannot change underneath them. This is also why changing configuration *from a bean* is too late: the only supported way to add property sources programmatically is an `EnvironmentPostProcessor` registered in `spring.factories`, which runs during step 3.

**Refresh is the long step.** Steps 1–7 normally take tens of milliseconds. Step 8 is where database connection pools open, Hibernate scans entities and the web server binds its port; it accounts for nearly all startup time and nearly all startup failures.

**The port is open before the application is ready.** The embedded server starts accepting TCP connections at the end of refresh, but runners have not run yet and readiness is still `REFUSING_TRAFFIC`. In Kubernetes this is harmless when the readiness probe points at `/actuator/health/readiness`, because that endpoint reports the readiness state and not merely "port open". It is not harmless if the probe only checks the TCP port.

### A typical startup log, annotated

```output
  .   ____          _            __ _ _
 /\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
...
INFO  OrdersApplication  : Starting OrdersApplication using Java 21.0.5 with PID 41234
INFO  OrdersApplication  : The following 1 profile is active: "local"
INFO  TomcatWebServer    : Tomcat initialized with port 8080 (http)
INFO  ServletWebServerApplicationContext : Root WebApplicationContext: initialization completed in 612 ms
INFO  TomcatWebServer    : Tomcat started on port 8080 (http) with context path '/'
INFO  OrdersApplication  : Started OrdersApplication in 1.874 seconds (process running for 2.19)
```

This is an abbreviated Spring Boot 3.x log (exact wording varies between minor versions). The first two lines come from step 7; the Tomcat lines come from inside refresh; `Started ... in` is step 9, so the time it reports excludes runners.

## Servlet, reactive and non-web application types {#c6-web-application-type}

A Spring Boot application is one of three **web application types**, represented by the enum `WebApplicationType`:

| Type | Meaning | Context class created (Boot 3.x) |
|---|---|---|
| `SERVLET` | Blocking web application on a servlet container (Tomcat by default, or Jetty/Undertow) running Spring MVC | `AnnotationConfigServletWebServerApplicationContext` |
| `REACTIVE` | Non-blocking web application on Netty (by default) running Spring WebFlux | `AnnotationConfigReactiveWebServerApplicationContext` |
| `NONE` | No web server at all: a batch job, a message consumer, a command-line tool | `AnnotationConfigApplicationContext` |

The type matters because it decides which context class is created in step 5 of `run()`, whether an embedded server is started during refresh, and which auto-configurations apply — many are guarded by `@ConditionalOnWebApplication(type = SERVLET)` or `REACTIVE`. The servlet-versus-reactive programming models are compared in [[c6-webmvc-vs-webflux]].

### How Boot deduces the type

`SpringApplication`'s constructor calls `WebApplicationType.deduceFromClasspath()`, which checks whether certain classes can be loaded. In Spring Boot 3.x the rule is:

1. If WebFlux's `org.springframework.web.reactive.DispatcherHandler` is present **and** Spring MVC's `org.springframework.web.servlet.DispatcherServlet` is **not** present **and** Jersey's `ServletContainer` is not present → `REACTIVE`.
2. Otherwise, if `jakarta.servlet.Servlet` or `org.springframework.web.context.ConfigurableWebApplicationContext` is missing → `NONE`.
3. Otherwise → `SERVLET`.

So the decision is made from dependencies, not from your code. Adding `spring-boot-starter-web` makes an application a servlet application; adding only `spring-boot-starter-webflux` makes it reactive; neither makes it non-web.

Note the asymmetry in rule 1: **when both MVC and WebFlux are on the classpath, Boot picks `SERVLET`.** This happens more often than people expect, because teams add `spring-boot-starter-webflux` merely to use `WebClient` in an MVC application. That is a supported combination — you get Spring MVC on Tomcat, with `WebClient` available as an HTTP client — but someone expecting a Netty-based reactive server is surprised.

### Overriding the deduction

Set the type explicitly when the classpath gives the wrong answer:

```properties title="application.properties"
# A Kafka consumer that has spring-web on the classpath only for RestClient
spring.main.web-application-type=none
```

or in code with `app.setWebApplicationType(WebApplicationType.NONE)`. Choosing `none` for a worker process is more than tidiness: it saves the memory and startup time of an embedded server, avoids binding a port that nothing uses (and that can clash with another process), and makes it obvious to readers that the process serves no HTTP.

Overriding to `reactive` when both stacks are present is also valid, provided WebFlux's server dependencies (Reactor Netty by default) are on the classpath.

> [!WARNING] A non-web application exits when main returns
> With `NONE` there is no server thread keeping the JVM alive. After `run()` returns, `main` ends, and if no other non-daemon thread exists the JVM exits — which is exactly what a batch job wants. A message consumer stays alive only because its listener container (Kafka, RabbitMQ) runs non-daemon threads. If a `NONE` application exits immediately when you expected it to keep running, check that something actually owns a non-daemon thread. `spring.main.keep-alive=true` (Spring Boot 3.2 and later) keeps the JVM alive explicitly, which matters for applications whose only work is on virtual threads, since those are always daemon threads.

### Where the type shows up later

Tests use the same idea: `@SpringBootTest(webEnvironment = ...)` chooses whether a test starts a real server, and `@WebMvcTest`/`@WebFluxTest` slice by stack ([[c6-test-slices]]). In your own configuration, `@ConditionalOnWebApplication` lets a library register beans only in web applications.

## Startup events and listeners {#c6-startup-events}

`SpringApplication` publishes **startup events** — ordinary `ApplicationEvent` subclasses — at fixed points of `run()`, so that code can react to a stage without modifying Boot. Spring Boot 3.x publishes these, in this order, on a successful start:

| Event | When | Typical use |
|---|---|---|
| `ApplicationStartingEvent` | Very start of `run()`, before anything except listener registration | Initialise very early infrastructure (Boot's logging system uses it) |
| `ApplicationEnvironmentPreparedEvent` | `Environment` is ready, context not yet created | Inspect final configuration; Boot's logging is configured here |
| `ApplicationContextInitializedEvent` | Context created and initializers run, no bean definitions loaded | Rare; framework integration |
| `ApplicationPreparedEvent` | Bean definitions of the primary source loaded, not yet refreshed | Register extra bean definitions before refresh |
| `ContextRefreshedEvent` | End of `refresh()` (published by Spring Framework) | Framework-level "all singletons exist" hook |
| `WebServerInitializedEvent` | Embedded server has started (subclasses for servlet and reactive) | Discover the actual port when `server.port=0` |
| `ApplicationStartedEvent` | After refresh, **before** runners | Work that must precede runners |
| `AvailabilityChangeEvent` (`LivenessState.CORRECT`) | Immediately after the above | Liveness probes |
| `ApplicationReadyEvent` | After runners | "Fully started": warm caches, register with a discovery service, log a summary |
| `AvailabilityChangeEvent` (`ReadinessState.ACCEPTING_TRAFFIC`) | Immediately after the above | Readiness probes flip to UP |
| `ApplicationFailedEvent` | Instead of the remaining events, if startup throws | Alerting, cleanup |

### Early events need early listeners

The trap with this list is that the first four events fire *before the application context is refreshed* — before any `@Component` exists. A listener declared as a bean therefore never sees them:

```java title="This listener never prints"
@Component
class TooLate implements ApplicationListener<ApplicationEnvironmentPreparedEvent> {
    @Override
    public void onApplicationEvent(ApplicationEnvironmentPreparedEvent event) {
        System.out.println("never printed: the event fired before this bean existed");
    }
}
```

To receive an early event, register the listener with `SpringApplication` itself, either in code:

```java title="Registering an early listener"
SpringApplication app = new SpringApplication(OrdersApplication.class);
app.addListeners((ApplicationListener<ApplicationEnvironmentPreparedEvent>) event ->
        System.out.println("profiles: " + String.join(",",
                event.getEnvironment().getActiveProfiles())));
app.run(args);
```

or, for a library that cannot touch `main`, in `META-INF/spring.factories`:

```properties title="META-INF/spring.factories"
org.springframework.context.ApplicationListener=\
com.acme.platform.EarlyEnvironmentListener
```

Listeners registered with `SpringApplication` are also added to the context, so they see later events too. Bean listeners (`@Component` or `@EventListener` methods) reliably see `ContextRefreshedEvent` onwards, which covers almost all application needs.

### A worked example: watching the sequence

This Spring Boot 3.x program logs every stage. Create it in a project generated from start.spring.io with the Spring Web dependency. It does not run in the in-page Java runner, which has no Spring on its classpath.

```java title="StartupDemoApplication.java"
package com.example.demo;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.event.*;
import org.springframework.boot.web.context.WebServerInitializedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;

@SpringBootApplication
public class StartupDemoApplication {

    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(StartupDemoApplication.class);
        // Registered on SpringApplication, so it also sees the pre-refresh events.
        app.addListeners((ApplicationListener<SpringApplicationEvent>) e ->
                System.out.println("[app listener] " + e.getClass().getSimpleName()));
        app.run(args);
    }

    @Bean
    ApplicationRunner runner() {
        return args -> System.out.println("[runner] running");
    }

    // A bean listener: exists only from refresh onwards.
    @EventListener
    void onRefreshed(ContextRefreshedEvent e) {
        System.out.println("[bean listener] ContextRefreshedEvent");
    }

    @EventListener
    void onServer(WebServerInitializedEvent e) {
        System.out.println("[bean listener] web server on port " + e.getWebServer().getPort());
    }
}
```

Expected output (Spring Boot 3.x, with the usual log lines removed):

```output
[app listener] ApplicationStartingEvent
[app listener] ApplicationEnvironmentPreparedEvent
[app listener] ApplicationContextInitializedEvent
[app listener] ApplicationPreparedEvent
[bean listener] web server on port 8080
[bean listener] ContextRefreshedEvent
[app listener] ApplicationStartedEvent
[runner] running
[app listener] ApplicationReadyEvent
```

Walk through it. The four pre-refresh events reach only the `SpringApplication` listener. The listener's type is `SpringApplicationEvent`, the common superclass of Boot's own events, so it ignores `ContextRefreshedEvent` and the web-server event, which are not `SpringApplicationEvent`s; the bean listeners catch those. `WebServerInitializedEvent` appears before `ContextRefreshedEvent` because in Boot 3.x the server is started by a `SmartLifecycle` bean during the lifecycle phase of refresh, which precedes the refreshed event. The runner sits between `ApplicationStartedEvent` and `ApplicationReadyEvent`, exactly as the table promised.

### Ready means ready

`ApplicationReadyEvent` is the right hook for work that should happen once the application is fully up: sending a "deployed" notification, registering with a non-Kubernetes service registry, or starting to consume from a queue only after warm-up. Two cautions apply. Listeners run synchronously on the main thread, so slow work here delays nothing visible but does block `main`. And in Spring Boot 3.x readiness flips to `ACCEPTING_TRAFFIC` right after `ApplicationReadyEvent` listeners return, so a slow ready-listener postpones readiness; cache warm-up that must finish before traffic belongs here precisely *because* of that.

## CommandLineRunner and ApplicationRunner {#c6-runners}

A **runner** is a bean whose `run` method Spring Boot calls once, after the context has been refreshed and before the application is declared ready. It is the standard place for "do this once at startup" code: seed a development database, validate that an external dependency is reachable, or — in a command-line tool — do the actual job.

Boot offers two interfaces that differ only in how they receive the program arguments:

```java title="The two runner interfaces"
@FunctionalInterface
public interface CommandLineRunner extends Runner {
    void run(String... args) throws Exception;
}

@FunctionalInterface
public interface ApplicationRunner extends Runner {
    void run(ApplicationArguments args) throws Exception;
}
```

`CommandLineRunner` gets the raw `String[]` passed to `main`. `ApplicationRunner` gets an `ApplicationArguments` object that has already split them into **option arguments** (those starting with `--`) and **non-option arguments**. (The shared `Runner` super-interface was added in Spring Boot 3.3; earlier versions have the two interfaces only.)

### ApplicationArguments in practice

Suppose a reporting tool is started as:

```bash
java -jar report.jar --region=eu --region=us --dry-run monthly.csv
```

```java title="ReportRunner.java"
@Component
class ReportRunner implements ApplicationRunner {
    @Override
    public void run(ApplicationArguments args) {
        System.out.println("options:  " + args.getOptionNames());
        System.out.println("region:   " + args.getOptionValues("region"));
        System.out.println("dry-run:  " + args.containsOption("dry-run")
                + " values=" + args.getOptionValues("dry-run"));
        System.out.println("files:    " + args.getNonOptionArgs());
        System.out.println("raw:      " + String.join(" ", args.getSourceArgs()));
    }
}
```

```output
options:  [region, dry-run]
region:   [eu, us]
dry-run:  true values=[]
files:    [monthly.csv]
raw:      --region=eu --region=us --dry-run monthly.csv
```

A repeated option collects all its values; an option without `=value` is present with an empty list; `getOptionValues` returns `null` for an option that was not given at all. The set returned by `getOptionNames()` is unordered in principle, so do not rely on its order.

Those same `--name=value` arguments are also added to the `Environment` as the highest-priority property source, so `--server.port=9090` changes the port. That means a runner can read `@Value("${region}")` just as well — `ApplicationArguments` is most useful for non-option arguments and repeated options, which properties cannot express. Command-line properties can be disabled with `app.setAddCommandLineProperties(false)` when arguments are meant only for the runner.

### Ordering, threading and failure

- **Order.** If there are several runners, annotate them with `@Order` or implement `Ordered`; lower values run first. Both interfaces are sorted together in one list. Without an order, the sequence is not something to depend on.
- **Thread.** Runners run sequentially on the thread that called `run()` — normally `main`. A runner that loops forever therefore stops startup at that point: `ApplicationReadyEvent` never fires and readiness never becomes `ACCEPTING_TRAFFIC`. Long-running background work belongs on its own thread or in a `SmartLifecycle` bean, not in a runner.
- **Failure.** An exception thrown from a runner is a startup failure. Boot wraps it in an `IllegalStateException("Failed to execute ApplicationRunner")` (or `CommandLineRunner`), publishes `ApplicationFailedEvent`, closes the context and exits non-zero. Use this deliberately: a runner that verifies a required schema version and throws if it is wrong turns a subtle runtime bug into a clear failed deployment.

### Runner or event listener?

| Need | Use |
|---|---|
| Access to non-option command-line arguments | `ApplicationRunner` |
| One-off job in a CLI or batch application | A runner, often with `spring.main.web-application-type=none` |
| Work that must finish before readiness, no arguments needed | A runner or an `ApplicationReadyEvent` listener (both precede readiness) |
| Work that must happen after all runners | `ApplicationReadyEvent` listener |
| Initialising one bean's own state | `@PostConstruct` in that bean ([[c5-bean-lifecycle]]), not a runner |

> [!MISTAKE] Runners in tests
> Runners are beans, so `@SpringBootTest` runs them too — a seeding runner then inserts data into every test database, and a CLI runner executes its whole job when the test context starts. Guard such runners with a profile (`@Profile("!test")`, see [[c5-profiles]]) or a property condition, or move CLI logic out of runners in code that tests should load.

## Application exit codes {#c6-exit-codes}

When a JVM process ends, it hands the operating system an integer **exit code**: `0` means success and anything else means failure. Shell scripts (`$?`), cron, CI pipelines, Kubernetes Jobs and container orchestrators all decide what happens next from that number. A Kubernetes Job is retried when its container exits non-zero; a CI step fails; a shell `&&` chain stops. For a web server this rarely matters — it is meant to run until stopped — but for batch jobs and CLI tools built on Boot, the exit code *is* the result.

### The default behaviour

- **Startup fails**: `run()` rethrows the exception, `main` terminates with an uncaught exception, and the JVM exits with status `1`.
- **Application stopped by a signal** (Ctrl+C, `SIGTERM` from Kubernetes): Boot's shutdown hook closes the context gracefully; the exit status is decided by the JVM and operating system (commonly `130` for `SIGINT` and `143` for `SIGTERM` as reported by shells), not by Boot.
- **Non-web application whose runners finish**: `main` returns, no non-daemon threads remain, the JVM exits with `0` — but the context's shutdown hook still closes the context first.

### SpringApplication.exit and ExitCodeGenerator

To choose the code yourself, close the context through `SpringApplication.exit(context, generators...)`, which returns the chosen code, then pass it to `System.exit`:

```java title="BatchApplication.java"
@SpringBootApplication
public class BatchApplication {

    public static void main(String[] args) {
        System.exit(SpringApplication.exit(
                SpringApplication.run(BatchApplication.class, args)));
    }

    // Any bean implementing ExitCodeGenerator is consulted by SpringApplication.exit.
    @Bean
    ExitCodeGenerator importResult(ImportJob job) {
        return () -> job.rejectedRows() == 0 ? 0 : 3;
    }
}
```

`SpringApplication.exit` collects every `ExitCodeGenerator` bean plus any passed in as arguments, computes the code, publishes an `ExitCodeEvent` with it, closes the context (running all destruction callbacks), and returns the number. It does not call `System.exit` itself, which is why the code is wrapped in `System.exit(...)`. In Spring Boot 3.x, when several generators exist they are sorted by `@Order`/`Ordered` and **the first non-zero code wins**. (Spring Boot 2.x instead picked the code with the largest magnitude; if you are migrating code that relied on that, add explicit ordering.)

### Exit codes for failures: ExitCodeExceptionMapper

A batch job usually needs *different* failure codes: `2` for bad input, `4` for an unreachable dependency, so that the scheduler can decide whether retrying makes sense. Boot supports this for exceptions that escape `run()` in two ways.

An exception class can implement `ExitCodeGenerator` itself:

```java title="InvalidInputException.java"
public class InvalidInputException extends RuntimeException implements ExitCodeGenerator {
    public InvalidInputException(String message) { super(message); }

    @Override
    public int getExitCode() { return 2; }
}
```

Or, for exceptions you do not own, define an `ExitCodeExceptionMapper` bean:

```java title="Mapping third-party exceptions"
@Bean
ExitCodeExceptionMapper exitCodeMapper() {
    return ex -> {
        if (ex.getCause() instanceof java.net.ConnectException) return 4;
        return 1;
    };
}
```

When startup throws — including from a runner, where most batch work happens — Boot examines the exception (unwrapping the runner's wrapper), asks the mappers and the exception, and if the result is non-zero publishes an `ExitCodeEvent` and arranges for the JVM to exit with that code once `main` terminates. Note the mapper receives the exception as thrown; with a runner, that is the `IllegalStateException` wrapper, which is why the example inspects `getCause()`. Mappers are beans, so they only work if the context got far enough to create them; a failure very early in refresh falls back to code `1`.

| Situation | Exit code |
|---|---|
| Runners complete, `SpringApplication.exit` with no generators | `0` |
| `ExitCodeGenerator` bean returns `3` | `3` |
| Runner throws `InvalidInputException` (implements `ExitCodeGenerator`, returns `2`) | `2` |
| Runner throws, mapper maps the cause to `4` | `4` |
| Startup throws, no mapping applies | `1` |

> [!TIP] Make codes meaningful to the scheduler
> Document the codes next to the job, and keep them below 126: shells reserve 126–255 for "not executable", "command not found" and signal terminations, so a custom `137` would be indistinguishable from the container being killed for using too much memory. Kubernetes Jobs can act on specific codes through a Pod failure policy (`onExitCodes`), for example to stop retrying on "bad input" while still retrying on "dependency unavailable".

## FailureAnalyzers and startup diagnostics {#c6-startup-failure-analysis}

When startup fails, the raw exception is often a deep chain — a `BeanCreationException` wrapping an `UnsatisfiedDependencyException` wrapping a `NoSuchBeanDefinitionException` — whose real message is forty lines down. Spring Boot improves this with **failure analyzers**: components that recognise a particular exception and turn it into a short report with a *Description* of what went wrong and an *Action* to fix it.

### Reading a failure analysis

Start an application while another process holds port 8080 and Boot prints:

```output
***************************
APPLICATION FAILED TO START
***************************

Description:

Web server failed to start. Port 8080 was already in use.

Action:

Identify and stop the process that's listening on port 8080 or configure this application to listen on another port.
```

A missing dependency produces another common one:

```output
***************************
APPLICATION FAILED TO START
***************************

Description:

Parameter 0 of constructor in com.acme.orders.OrderService required a bean of type 'com.acme.orders.PaymentClient' that could not be found.

Action:

Consider defining a bean of type 'com.acme.orders.PaymentClient' in your configuration.
```

These are Spring Boot 3.x messages; wording varies slightly between versions. Boot ships dozens of analyzers, covering missing or duplicate beans, circular references, a `DataSource` without a URL ("Failed to configure a DataSource: 'url' attribute is not specified"), invalid `@ConfigurationProperties` values and unbindable properties. The full stack trace is still logged, at `DEBUG` level for analysed failures, so nothing is lost.

When you see the second report, the first question is *why* the bean is missing: is the class outside the scanned packages ([[c6-springbootapplication]]), is it guarded by a condition that did not match, or did an auto-configuration back off? Boot prints a hint:

```output
Error starting ApplicationContext. To display the condition evaluation report re-run your application with 'debug' enabled.
```

Running with `--debug` (or `debug=true` in properties) prints the **condition evaluation report**, which lists every auto-configuration and why it matched or did not; reading it is taught in [[c6-condition-report]]. Note that `--debug` enables debug logging only for core loggers such as the embedded container and Hibernate plus this report — not for your own packages.

### How analysis works

When `run()` catches a startup exception, it loads every `FailureAnalyzer` listed in `META-INF/spring.factories` and asks each in turn to analyse it. The first non-null `FailureAnalysis` (description, action, cause) is passed to the `FailureAnalysisReporter`, which prints the block above. Most analyzers extend `AbstractFailureAnalyzer<T extends Throwable>`, which walks the exception's cause chain and calls you only if an exception of type `T` is somewhere in it.

### Writing your own

A custom analyzer is worth writing for failures your team causes repeatedly — a missing licence key, an unsupported database version detected at startup. Spring Boot 3.x example:

```java title="LicenseFailureAnalyzer.java"
package com.acme.platform;

import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

class LicenseFailureAnalyzer extends AbstractFailureAnalyzer<MissingLicenseException> {

    @Override
    protected FailureAnalysis analyze(Throwable rootFailure, MissingLicenseException cause) {
        return new FailureAnalysis(
                "No licence key was configured for the reporting engine.",
                "Set 'acme.reporting.license-key' (environment variable "
                        + "ACME_REPORTING_LICENSEKEY), or disable reporting with "
                        + "'acme.reporting.enabled=false'.",
                cause);
    }
}
```

```properties title="src/main/resources/META-INF/spring.factories"
org.springframework.boot.diagnostics.FailureAnalyzer=\
com.acme.platform.LicenseFailureAnalyzer
```

Analyzers are not beans: they are created by `SpringApplication` after the context may already have failed. In Spring Boot 3.x an analyzer that needs context can declare a constructor taking `BeanFactory` and/or `Environment`, and Boot passes them in (the older `BeanFactoryAware`/`EnvironmentAware` approach is deprecated). Keep analyzers defensive — the context they look at is broken by definition — and return `null` when unsure, so another analyzer or the raw stack trace takes over.

### Other startup diagnostics

Failure analysis tells you *why* startup failed. A slow but successful startup needs different tools:

- **Startup step recording.** Spring records named steps such as `spring.beans.instantiate` through the `ApplicationStartup` API. Calling `app.setApplicationStartup(new BufferingApplicationStartup(2048))` buffers them, and with Actuator the `/actuator/startup` endpoint returns them with durations, showing which bean took seconds to create. `FlightRecorderApplicationStartup` sends the same steps to Java Flight Recorder instead.
- **`spring.main.log-startup-info`** controls the "Starting.../Started..." lines; leave it on, because the startup time is the first number to watch.
- **Lazy initialisation** (`spring.main.lazy-initialization=true`) creates beans only when first used. It shortens startup and is useful in development, but moves configuration errors from startup to the first request — usually the wrong trade in production.

Startup debugging more broadly is in [[c6-startup-debug]].

## In real systems

**Web services** rarely customise `run()`. What they do depend on is the tail of the sequence: Kubernetes readiness probes on `/actuator/health/readiness`, which are only `UP` after `ApplicationReadyEvent` ([[c6-liveness-readiness]]), and graceful shutdown on `SIGTERM` ([[c6-graceful-shutdown]]). A cache warm-up in an `ApplicationReadyEvent` listener ensures the first real request is not slow.

**Batch jobs and CLIs** are where runners and exit codes earn their keep. A typical nightly import is a Boot application with `web-application-type=none`, one `ApplicationRunner` that does the work, exceptions mapped to documented codes, and `System.exit(SpringApplication.exit(...))` in `main`, run as a Kubernetes `Job` or a cron entry that alerts on non-zero status.

**Platform teams** ship internal starters that register `ApplicationListener`s and `EnvironmentPostProcessor`s through `spring.factories` — for example to fail fast if a required property is missing for the current environment — together with `FailureAnalyzer`s that explain their own failures in the team's terms.

**Tests** run the same sequence for every `@SpringBootTest` context. Spring's test context cache reuses contexts between test classes with identical configuration, so startup cost is paid once per distinct configuration ([[c6-context-caching]]).

## Trade-offs and alternatives

`SpringApplication` buys convention: a fixed, well-documented startup order, environment handling, a web server and lifecycle events without writing them. The costs are startup time and opacity. Classpath scanning, condition evaluation and reflection-heavy bean creation make a medium Boot service take one to several seconds to start on the JVM, which is fine for a long-running service but noticeable for serverless functions or short CLIs.

The alternatives trade flexibility for speed. Spring AOT processing and GraalVM native images ([[c6-aot-native]]) do much of the configuration work at build time, giving startup in tens of milliseconds at the cost of build complexity and a closed-world assumption. Coordinated Restore at Checkpoint ([[c6-crac]]) snapshots a started JVM and restores it. Using the plain Spring Framework `AnnotationConfigApplicationContext` gives full control and none of Boot's environment or lifecycle conveniences. Frameworks such as Micronaut and Quarkus resolve dependency injection at compile time instead.

## Common mistakes

**Main class in a sub-package.** `com.acme.orders.app.OrdersApplication` scans only `com.acme.orders.app`, so controllers in `com.acme.orders.web` are not found and requests return 404 with no error at startup. Move the main class to the root package, or set `scanBasePackages`.

**Bean listener for an early event.** A `@Component` listening for `ApplicationEnvironmentPreparedEvent` never fires. Register it with `SpringApplication.addListeners` or in `spring.factories`.

**Long-running work in a runner.** A runner that polls a queue in a `while (true)` loop blocks `main`: the application never becomes ready, and Kubernetes eventually restarts it for failing readiness. Use a listener container, a scheduled task or a `SmartLifecycle` bean.

**Unintended servlet application.** Adding `spring-boot-starter-web` to a worker (for `RestClient`) starts Tomcat on port 8080, which can collide with another process. Set `spring.main.web-application-type=none`, or depend on `spring-web` alone without the starter's embedded server.

**Exit code always 0 in a batch job.** Catching every exception inside the runner and logging it makes a failed import report success to the scheduler. Let the exception escape, or return a non-zero code through an `ExitCodeGenerator`.

**Calling `System.exit` from a runner.** It exits while `run()` is still in progress; the shutdown hook then closes the context concurrently, and you lose control of the code. Return to `main` and use `SpringApplication.exit`.

**Ignoring the failure analysis.** Scrolling straight to the stack trace misses the one-paragraph explanation Boot printed. Read the *Description* and *Action* first, then the condition report.

## Interview perspective

**"What does `@SpringBootApplication` do?"** A strong answer names all three parts — `@SpringBootConfiguration` (a `@Configuration` that tests can find), `@EnableAutoConfiguration`, and `@ComponentScan` from the class's package — and then draws the practical consequence about where the main class must live. The misconception to avoid is "it only enables component scanning".

**"Walk me through what happens when a Boot application starts."** Structure it: deduce application type → prepare environment (all property sources, profiles) → create context of the right class → load sources → refresh (configuration classes, auto-configuration, singletons, web server) → started → runners → ready. Mentioning that readiness waits for runners, and why, signals real production experience.

**"How would you run code once at startup?"** Compare options rather than naming one: `@PostConstruct` for a single bean's initialisation, a runner for application-level startup work (with arguments), an `ApplicationReadyEvent` listener for work after everything else. Follow-up: *what happens if it throws?* — startup fails and the process exits non-zero, which can be desirable.

**"Why didn't my listener fire?"** The interviewer is probing whether you know that early events precede the context. **"How does Boot decide whether to start Tomcat or Netty?"** Classpath deduction, with the "both present means servlet" rule, and `spring.main.web-application-type` to override.

**"How would a batch job report failure to Kubernetes?"** Non-zero exit codes via `ExitCodeGenerator`/`ExitCodeExceptionMapper` and `System.exit(SpringApplication.exit(...))`; bonus for Pod failure policies on specific codes.

## Practice

1. Create a Boot project with Spring Web, add the listener and runner from the startup-events example, and confirm the order. Then move the `SpringApplication` listener into `META-INF/spring.factories` and verify the early events still arrive.
2. Add both `spring-boot-starter-web` and `spring-boot-starter-webflux`. Predict which server starts, check the log, then force the other with `spring.main.web-application-type`.
3. Build a CLI that takes `--dry-run` and a list of file names via `ApplicationArguments`, exits `0` on success, `2` if any file does not exist (exception implementing `ExitCodeGenerator`), and runs without a web server. Check the code with `echo $?`.
4. Write a `FailureAnalyzer` for an exception your runner throws when a required property is blank, register it, and compare the output with and without it.
5. With Actuator and `BufferingApplicationStartup`, find the slowest startup step of an application with Spring Data JPA.

```quiz
Q: A component annotated with @Component implements ApplicationListener<ApplicationEnvironmentPreparedEvent>. What happens at startup?
- [ ] It runs before any other listener because environment events have the highest priority
- [x] It never receives the event, because the event is published before the context creates any beans
- [ ] It receives the event during refresh, after property binding
- [ ] Startup fails because environment listeners must be static
> ApplicationEnvironmentPreparedEvent fires in step 3 of run(), before the ApplicationContext even exists, so no @Component bean is there to receive it. Such listeners must be registered on SpringApplication or in META-INF/spring.factories. Nothing fails; the listener is silently never called.
```

```quiz
Q: An application has both spring-boot-starter-web and spring-boot-starter-webflux on the classpath and no web-application-type setting. What does Boot start?
- [ ] A reactive application on Netty, because WebFlux is newer
- [ ] Both Tomcat and Netty on different ports
- [x] A servlet application on Tomcat, with WebClient still available
- [ ] Nothing: startup fails with an ambiguous application type
> Deduction picks REACTIVE only when DispatcherHandler is present and DispatcherServlet is absent. With both present it falls through to SERVLET. This is the intended setup for MVC applications that use WebClient as an HTTP client; set spring.main.web-application-type=reactive to choose WebFlux instead.
```

```quiz
Q: Where in the startup sequence do CommandLineRunner and ApplicationRunner beans run?
- [ ] Before the context is refreshed, so they can change configuration
- [ ] After ApplicationReadyEvent, once the app is accepting traffic
- [x] After refresh and ApplicationStartedEvent, before ApplicationReadyEvent and readiness
- [ ] On a separate thread pool in parallel with request handling
> Runners are beans, so they cannot run before refresh creates them. Boot calls them on the main thread after ApplicationStartedEvent and only then publishes ApplicationReadyEvent and switches readiness to ACCEPTING_TRAFFIC, so a slow runner delays readiness rather than racing with traffic.
```

```quiz
Q: A batch job's runner throws an exception whose class implements ExitCodeGenerator and returns 2. main is just SpringApplication.run(...). What exit code does the process end with?
- [ ] 0, because main returned normally
- [ ] 1, because every uncaught exception exits with 1
- [x] 2, because Boot uses the exception's own exit code for a failed startup
- [ ] 130, the code for an interrupted Java process
> A runner failure is a startup failure. Boot unwraps the runner's wrapper, finds an exception implementing ExitCodeGenerator, and arranges for the JVM to exit with its code. The default of 1 applies only when no exception code or ExitCodeExceptionMapper provides a non-zero value.
```

## Quick revision {#quick-revision}

- `@SpringBootApplication` = `@SpringBootConfiguration` (a `@Configuration` that tests discover) + `@EnableAutoConfiguration` + `@ComponentScan` of the main class's package, with `TypeExcludeFilter` and `AutoConfigurationExcludeFilter`.
- Main class goes in the root package; attributes `exclude`, `excludeName`, `scanBasePackages`, `scanBasePackageClasses`, `proxyBeanMethods`.
- `new SpringApplication(source)` deduces web type and loads initializers/listeners from `spring.factories`; `run(args)` does the work. Most setters have `spring.main.*` property equivalents.
- `run()` order: starting → environment prepared → banner → create context → context initialized → prepared → refresh (beans, auto-config, web server) → started → liveness CORRECT → runners → ready → readiness ACCEPTING_TRAFFIC. Failure → `ApplicationFailedEvent`, failure analysis, close, rethrow.
- Web type deduction: REACTIVE only if WebFlux present and MVC/Jersey absent; NONE if servlet API missing; else SERVLET. Override with `spring.main.web-application-type`.
- Early events (before refresh) need listeners registered on `SpringApplication` or in `spring.factories`; bean listeners see `ContextRefreshedEvent` onward.
- `CommandLineRunner(String...)` vs `ApplicationRunner(ApplicationArguments)`; ordered with `@Order`; run on main thread; an exception fails startup.
- `System.exit(SpringApplication.exit(ctx))`; `ExitCodeGenerator` beans (Boot 3: first non-zero in order wins); exceptions implementing `ExitCodeGenerator`; `ExitCodeExceptionMapper` beans; unmapped startup failure exits 1.
- `FailureAnalyzer` (via `spring.factories`, usually `AbstractFailureAnalyzer<T>`) prints Description/Action; `--debug` prints the condition report; `BufferingApplicationStartup` + `/actuator/startup` time the steps.

## Key takeaways {#key-takeaways}

- `@SpringBootApplication` is three annotations in one, and its component scan is the reason the main class sits at the root of the package tree.
- `SpringApplication.run()` is a fixed sequence: environment first, then the context, then refresh, then runners, then readiness; most startup questions are answered by locating yourself in it.
- Boot chooses servlet, reactive or no web server from the classpath, preferring servlet when both stacks are present; set the type explicitly for workers and mixed classpaths.
- Startup events let code react to each stage, but only listeners registered with `SpringApplication` see the events before refresh.
- Runners do one-off startup work on the main thread before the app is marked ready; an exception in a runner deliberately fails startup.
- For batch and CLI applications, design exit codes with `ExitCodeGenerator` and `ExitCodeExceptionMapper`, because schedulers act only on that number.
- When startup fails, read the failure analysis first, then the condition report; write a `FailureAnalyzer` for failures your team causes repeatedly.
