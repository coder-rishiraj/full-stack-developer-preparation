---
summary: The ApplicationContext is Spring's full IoC container — it holds your bean definitions and singletons, and adds events, messages, resources, environment and lifecycle on top of the basic BeanFactory. You will learn what happens during refresh and close, how web applications get their context, and why calling getBean or implementing ApplicationContextAware in business code is usually a mistake.
difficulty: intermediate
minutes: 50
objectives:
  - Compare BeanFactory and ApplicationContext and explain why applications use the latter
  - Trace the steps of refresh(), start(), stop() and close() and the events each publishes
  - Explain how WebApplicationContext and parent-child contexts work, and how Spring Boot simplifies them
  - Identify getBean() used as a service locator and replace it with injection or ObjectProvider
  - Decide when ApplicationContextAware is justified and what to use instead
---

## Introduction

When a Spring Boot application starts, the log shows a banner, some property sources, then `Started Application in 2.3 seconds`. In those two seconds Spring built a single object that holds every bean in your application, knows the active profiles and properties, can load files from the classpath, resolve translated messages, and deliver events between beans. That object is the **`ApplicationContext`**: Spring's central interface for a running IoC container ([[c5-ioc]]).

You rarely touch it directly — and that is the point. Your classes receive their dependencies by injection, and the context stays in the background. But knowing what it is and how it lives matters in practice: startup failures are refresh failures, memory leaks and "bean not found" errors depend on which context you are in, graceful shutdown depends on `close()`, and test speed depends on how many contexts you build. This lesson covers the interface, its lifecycle, its web variant, and the two common ways people misuse it.

## Before you start

- **IoC and dependency injection** — the container creates and wires beans. See [[c5-ioc]] and [[c5-di]].
- **Beans and bean definitions** — what a bean is and how it is described. See [[c5-beans]] and [[c5-bean-definition]].
- **Bean lifecycle** — constructor, injection, init and destroy callbacks. See [[c5-bean-lifecycle]].

## The intuition

Picture an airport. The **BeanFactory** is the gate system: ask for a flight and it boards the plane. The **ApplicationContext** is the whole airport: gates, plus the announcement system (events), the multilingual signs (messages), the baggage system (resource loading), the rules for which terminals are open today (environment and profiles), and an opening and closing procedure each day (lifecycle). Every airport has gates, but nobody builds an airport with only gates.

Where the analogy stops: an airport's facilities are separate buildings, while an `ApplicationContext` *is* a `BeanFactory` — it implements that interface and delegates bean work to an internal `DefaultListableBeanFactory`.

## What an ApplicationContext is

`ApplicationContext` is an interface in `org.springframework.context`. It extends several smaller interfaces, each giving one capability:

| Interface | Capability | Typical use |
|---|---|---|
| `ListableBeanFactory`, `HierarchicalBeanFactory` | Look up beans by name or type; parent contexts | The container itself |
| `ApplicationEventPublisher` | Publish events to listeners | `@EventListener` ([[c5-application-events]]) |
| `MessageSource` | Resolve i18n messages by code and locale | Validation and UI messages |
| `ResourcePatternResolver` | Load `classpath:`, `file:` and pattern resources | Reading templates, SQL scripts |
| `EnvironmentCapable` | Profiles and property sources | `@Value`, `@Profile` ([[c5-profiles]]) |

Common implementations: `AnnotationConfigApplicationContext` (Java config and scanning, standalone), `ClassPathXmlApplicationContext` (XML), `GenericApplicationContext` (programmatic registration), and in Spring Boot, `AnnotationConfigServletWebServerApplicationContext` for servlet web apps or `AnnotationConfigReactiveWebServerApplicationContext` for WebFlux. `SpringApplication.run(...)` chooses one based on what is on the classpath and returns it as a `ConfigurableApplicationContext`, the sub-interface that adds `refresh()`, `close()` and configuration methods.

```java title="Standalone context (Spring Framework 6, fragment)"
@Configuration
@ComponentScan("com.shop")
class AppConfig { }

public class Main {
    public static void main(String[] args) {
        try (var ctx = new AnnotationConfigApplicationContext(AppConfig.class)) {
            OrderService orders = ctx.getBean(OrderService.class);   // entry point only
            orders.placeDemoOrder();
        }   // close(): destroy callbacks run here
    }
}
```

The constructor registers `AppConfig` and calls `refresh()`; try-with-resources calls `close()`. The one `getBean` in `main` is legitimate — something has to fetch the first object from the container. Everything inside `OrderService` should arrive by injection.

## BeanFactory vs ApplicationContext {#c5-beanfactory-vs-context}

**`BeanFactory`** is Spring's most basic container interface: it can return a bean by name or type, create it according to its definition, and inject its dependencies. **`ApplicationContext`** is a sub-interface of `BeanFactory` that adds application-level services and, just as importantly, *automates* infrastructure that a plain bean factory leaves to you. In modern Spring you use an `ApplicationContext`; `BeanFactory` matters mostly for understanding the architecture and for reading framework code.

| | Plain `DefaultListableBeanFactory` | `ApplicationContext` |
|---|---|---|
| Singleton creation | Lazy — on first `getBean` | Eager — all non-lazy singletons during `refresh()` |
| `BeanPostProcessor`s | Must be added by hand with `addBeanPostProcessor` | Detected among beans and registered automatically |
| `BeanFactoryPostProcessor`s (placeholders, `@Configuration` processing) | Must be invoked by hand | Invoked automatically |
| Events, `MessageSource`, resource patterns, `Environment` | Not provided | Provided |
| Lifecycle (`start`/`stop`, `SmartLifecycle`) | No | Yes |

The eager row is the one with everyday consequences. Because the context builds every singleton at startup, a missing dependency, ambiguous candidates or a bad property value **fails the application at startup** rather than on the first request that happens to need that bean. That is almost always what you want in a server. Individual beans can opt out with `@Lazy` ([[c5-lazy-beans]]), and Spring Boot's `spring.main.lazy-initialization=true` makes everything lazy — faster startup, at the price of errors surfacing later.

The post-processor rows explain a classic surprise. Annotations such as `@Autowired`, `@PostConstruct` and `@Transactional` are not magic built into the bean factory; they are implemented by post-processors (`AutowiredAnnotationBeanPostProcessor`, `CommonAnnotationBeanPostProcessor`, the AOP auto-proxy creator). A bare `DefaultListableBeanFactory` with annotated classes registered creates the objects but silently ignores those annotations, because nobody registered the processors. An annotation-config context registers them for you.

`BeanFactory` is still visible in a few places: the `ApplicationContext` delegates to an internal `DefaultListableBeanFactory` (reachable through `getBeanFactory()` on a configurable context); `BeanFactoryPostProcessor`s ([[c5-beanfactory-post-processor]]) operate on it; and `FactoryBean` ([[c5-factorybean]]) is a factory-level concept. Old advice to use `BeanFactory` "for memory-constrained devices" dates from the early 2000s and no longer applies.

## refresh(), start & close {#c5-context-refresh-close}

A context has a lifecycle: it is created, **refreshed** (built), optionally **started** and **stopped**, and finally **closed**. These are methods on `ConfigurableApplicationContext`, and each publishes an event that listeners can react to.

### refresh(): building the container

`refresh()` turns configuration into a running container. `AbstractApplicationContext.refresh()` performs these steps in order (Spring Framework 6):

```mermaid title="What refresh() does"
flowchart TD
    A["prepareRefresh: validate required properties"] --> B["obtain / prepare BeanFactory"]
    B --> C["invoke BeanFactoryPostProcessors: @Configuration parsing, scanning, placeholders"]
    C --> D["register BeanPostProcessors"]
    D --> E["init MessageSource and event multicaster"]
    E --> F["onRefresh: Boot creates the embedded web server"]
    F --> G["register listeners"]
    G --> H["instantiate all non-lazy singletons"]
    H --> I["finishRefresh: start SmartLifecycle beans, publish ContextRefreshedEvent"]
```

The order explains several behaviours. Bean *definitions* are complete before any bean is created, so post-processors can still change them (step C). `BeanPostProcessor`s are registered before ordinary singletons are built (step D), so every ordinary bean passes through them — and a `BeanPostProcessor` that itself depends on ordinary beans forces those beans to be created early, which produces the log warning "is not eligible for getting processed by all BeanPostProcessors" ([[c5-bpp-in-lifecycle]]). The embedded Tomcat is created in `onRefresh` but starts accepting requests only in `finishRefresh`, through a `SmartLifecycle` bean — so the server does not take traffic before all singletons exist. `ContextRefreshedEvent` is published last.

If any step throws, `refresh()` destroys the singletons already created, resets the context, and rethrows; in Spring Boot that is the stack trace ending in `Application run failed`. A `GenericApplicationContext` (which Boot and annotation contexts are based on) can be refreshed only once — a second call throws `IllegalStateException`. XML-based refreshable contexts can be refreshed again, rebuilding everything.

### start() and stop()

`start()` calls `start()` on every bean implementing `Lifecycle` that is not already running and publishes `ContextStartedEvent`; `stop()` does the reverse and publishes `ContextStoppedEvent`. Nothing calls `start()` for you — neither a plain context nor Spring Boot. Components that must run automatically, such as the web server, message-listener containers and schedulers, implement **`SmartLifecycle`** ([[c5-smart-lifecycle]]) with `isAutoStartup()` returning `true`; they are started at the end of refresh and stopped during close, in phase order. So `ContextStartedEvent` is *not* the "application is up" signal; `ContextRefreshedEvent`, or in Spring Boot `ApplicationReadyEvent`, is.

### close(): shutting down cleanly

`close()` publishes `ContextClosedEvent`, stops `Lifecycle` beans (giving `SmartLifecycle` components like the web server a chance to finish in-flight requests), then destroys singletons in reverse dependency order — calling `@PreDestroy` methods, `DisposableBean.destroy()` and configured destroy methods — and finally closes the bean factory. Destroy callbacks run only for singletons; the container does not track prototype beans after handing them out.

A context that is never closed never runs destroy callbacks: connection pools are not drained, Kafka consumers do not commit offsets, files are not flushed. In a standalone program, use try-with-resources or call `registerShutdownHook()`, which closes the context when the JVM receives a normal shutdown (Ctrl+C, `SIGTERM`). Spring Boot registers such a hook by default, and with `server.shutdown=graceful` (the default since Boot 3.4) the web server stops accepting new requests and waits for active ones during close. A `kill -9` skips all of this.

### Events in order, and Spring Boot's additions

A Spring Boot application publishes more events around the core ones:

| Order | Event | Meaning |
|---|---|---|
| 1 | `ApplicationStartingEvent` | `run()` began; no context yet |
| 2 | `ApplicationEnvironmentPreparedEvent` | Properties and profiles loaded |
| 3 | `ApplicationContextInitializedEvent` | Context created, initializers run, no definitions loaded |
| 4 | `ApplicationPreparedEvent` | Definitions loaded, refresh about to start |
| 5 | `ContextRefreshedEvent` | Refresh finished (core Spring event) |
| 6 | `ApplicationStartedEvent` | Context refreshed, before runners |
| 7 | `ApplicationReadyEvent` | `CommandLineRunner`/`ApplicationRunner`s done; ready for traffic |
| on shutdown | `ContextClosedEvent` | `close()` began (core Spring event) |

The first few happen before beans exist, so an `@EventListener` bean cannot receive them; they need a listener registered with `SpringApplication` or through `META-INF/spring.factories`. Use `ApplicationReadyEvent` for "warm caches once the app is up". Be careful with `ContextRefreshedEvent` in applications with parent and child contexts: it fires once per context, so a listener in the parent sees it twice. [[c6-startup-events]] goes deeper.

## WebApplicationContext {#c5-web-application-context}

A **`WebApplicationContext`** is an `ApplicationContext` for a servlet web application. It adds one thing to the interface — `getServletContext()`, access to the servlet container's `ServletContext` — and it enables the web scopes `request`, `session` and `application` ([[c5-web-scopes]]). It is stored as an attribute of the `ServletContext`, so servlet-level code such as filters can find it with `WebApplicationContextUtils.getWebApplicationContext(servletContext)`.

### The classic two-context setup

Before Spring Boot, a web application deployed as a WAR file usually had **two** contexts in a parent-child hierarchy:

```mermaid title="Traditional Spring MVC context hierarchy"
flowchart TD
    R["Root WebApplicationContext: services, repositories, DataSource"]
    D1["DispatcherServlet context: controllers, view resolvers"]
    D2["Second DispatcherServlet context: API controllers"]
    R --> D1
    R --> D2
```

`ContextLoaderListener`, registered in `web.xml` or a `WebApplicationInitializer`, created the **root context** for shared middle-tier beans. Each `DispatcherServlet` ([[c6-dispatcherservlet]]) then created its own **child context** for web beans. The visibility rule is one-way: a child can see and inject beans from its parent, but the parent cannot see the child's beans. That rule caused a famous bug: putting `@EnableTransactionManagement` or AOP configuration in the root context, while services were scanned in the child, meant the proxies were never applied — post-processors work only on beans in their own context. Another was scanning the same packages in both contexts, which created every service twice.

### Spring Boot: one context

A Spring Boot servlet application normally has a **single** context, an `AnnotationConfigServletWebServerApplicationContext`, which is a `WebApplicationContext`. The `DispatcherServlet` is registered as a bean and uses that same context, so there is no root/child split and controllers and services live together. The context also *creates* the embedded web server (in `onRefresh`), reversing the old relationship in which the servlet container created Spring. Reactive applications use a `ReactiveWebServerApplicationContext`, which is not a `WebApplicationContext` because there is no servlet API. Parent-child hierarchies still exist in Boot for special cases (`SpringApplicationBuilder.parent(...).child(...)`) and are used internally by Spring Cloud, but in an ordinary application you can assume one context.

## getBean() as a Service Locator {#c5-getbean-antipattern}

`getBean(Class)` and `getBean(String)` ask the context for a bean by type or name. Used inside business code, they turn the context into a **service locator** — the class pulls its dependencies from a global registry instead of declaring them — which undoes most of what dependency injection offers ([[c5-ioc-vs-service-locator]]).

```java title="The anti-pattern (fragment)"
@Service
class ReportService {
    @Autowired private ApplicationContext ctx;

    Report build(String format) {
        ReportRepository repo = ctx.getBean(ReportRepository.class);       // hidden dependency
        Exporter exporter = ctx.getBean(format + "Exporter", Exporter.class);
        return exporter.export(repo.findAll());
    }
}
```

What goes wrong is concrete. `ReportService`'s constructor and fields reveal nothing about its real needs. A misspelled bean name or a missing exporter fails only when `build` runs with that format, not at startup — the eager validation the context gives you is bypassed. Unit tests must create or mock an entire `ApplicationContext`. And business code is now coupled to Spring's container API.

Each legitimate need has an injection-based replacement:

| Need | Instead of `getBean` |
|---|---|
| A fixed collaborator | Constructor injection |
| Pick one of several implementations at runtime | Inject `Map<String, Exporter>` (keyed by bean name) or `List<Exporter>` and choose |
| A new prototype instance per use | `ObjectProvider<T>.getObject()` or a `@Lookup` method ([[c5-prototype-scope]]) |
| An optional or lazily created bean | `ObjectProvider<T>.getIfAvailable()` / `@Lazy` injection |
| Break a construction-time cycle | Redesign; at worst `ObjectProvider` or `@Lazy` |

```java title="Rewritten with injection (fragment)"
@Service
class ReportService {
    private final ReportRepository repo;
    private final Map<String, Exporter> exporters;      // all Exporter beans, by name

    ReportService(ReportRepository repo, Map<String, Exporter> exporters) {
        this.repo = repo;
        this.exporters = exporters;
    }

    Report build(String format) {
        Exporter exporter = exporters.get(format + "Exporter");
        if (exporter == null) throw new IllegalArgumentException("unknown format " + format);
        return exporter.export(repo.findAll());
    }
}
```

Now the dependencies are visible, a test can pass a `Map.of("csvExporter", fakeExporter)`, and the unknown-format case is an explicit, handled error. `ObjectProvider` still resolves beans at call time, but it is type-safe, scoped to one type, and easy to fake.

`getBean` *is* appropriate where there is no injection: in `main` to fetch the entry point, in integration tests, and in framework or infrastructure code that bridges non-Spring objects (a servlet filter created by the container, a plugin system).

## ApplicationContextAware {#c5-applicationcontextaware}

**`ApplicationContextAware`** is a callback interface with one method, `setApplicationContext(ApplicationContext)`. If a bean implements it, the container calls that method with the context that created the bean. It is one of a family of `*Aware` interfaces (`BeanNameAware`, `BeanFactoryAware`, `EnvironmentAware`, `ResourceLoaderAware`, `ApplicationEventPublisherAware`) that let a bean receive a piece of container infrastructure.

The callback is invoked by `ApplicationContextAwareProcessor`, a `BeanPostProcessor` the context registers itself, so it runs **after** the bean's constructor and dependency injection, and **before** init callbacks such as `@PostConstruct` and `afterPropertiesSet()`. The context is therefore available inside an init method but not inside the constructor.

```java title="ApplicationContextAware (fragment)"
@Component
class PluginRegistry implements ApplicationContextAware {
    private ApplicationContext context;

    @Override
    public void setApplicationContext(ApplicationContext context) {
        this.context = context;          // called after injection, before @PostConstruct
    }

    @PostConstruct
    void init() {
        context.getBeansOfType(Plugin.class).forEach((name, p) -> System.out.println(name));
    }
}
```

The interface predates annotation-driven injection. Since Spring 2.5 you can inject the context like any other dependency — `PluginRegistry(ApplicationContext context)` — which is simpler, works with `final` fields, and does not tie the class to a Spring interface. More often, you do not need the whole context at all: inject the narrow interface you actually use, such as `ApplicationEventPublisher` to publish events, `Environment` for properties, `ResourceLoader` for files, or `ObjectProvider<T>` for lazy lookups. Narrow dependencies document intent and are trivial to fake.

The classic misuse is a **static context holder**:

```java title="Static holder anti-pattern (fragment)"
@Component
class SpringContext implements ApplicationContextAware {
    private static ApplicationContext ctx;
    public void setApplicationContext(ApplicationContext c) { ctx = c; }
    static <T> T bean(Class<T> type) { return ctx.getBean(type); }
}
```

It lets any object — even one created with `new` — call `SpringContext.bean(X.class)`. That is a global service locator with all the problems of the previous section, plus new ones: code that runs before the holder is initialised gets a `NullPointerException`; tests that create several contexts overwrite one another's static field; and the static reference keeps a closed context and all its beans reachable, a memory leak in environments that redeploy applications. Reach for it only at a genuine boundary with code Spring does not create (for example, a JPA entity listener in very old setups), and prefer framework-provided bridges where they exist.

`ApplicationContextAware` remains reasonable for infrastructure code: a registry that discovers beans by type or annotation at startup, a framework integration, or library code that must also run on old Spring versions.

## How it works internally

Putting the pieces together for `SpringApplication.run(Application.class, args)` in a servlet application:

1. Boot prepares the `Environment` (property sources, profiles) and creates an `AnnotationConfigServletWebServerApplicationContext`.
2. It registers `Application` as a configuration class and calls `refresh()`.
3. `ConfigurationClassPostProcessor` parses configuration: component scanning from `Application`'s package, `@Bean` methods, auto-configuration imports filtered by conditions. Bean definitions are complete.
4. `BeanPostProcessor`s are registered; `onRefresh` creates the embedded Tomcat (not yet accepting connections).
5. All non-lazy singletons are created in dependency order — injected, post-processed (proxies created), initialised, and `*Aware` callbacks invoked along the way.
6. `finishRefresh` starts `SmartLifecycle` beans — Tomcat begins accepting connections — and publishes `ContextRefreshedEvent`.
7. Boot runs `ApplicationRunner`s and `CommandLineRunner`s and publishes `ApplicationReadyEvent`.
8. On `SIGTERM`, the shutdown hook calls `close()`: `ContextClosedEvent`, graceful web-server stop, `@PreDestroy` methods, bean factory closed.

Tests follow the same path. `@SpringBootTest` builds a full context; the test framework caches contexts by configuration so later test classes reuse them ([[c6-context-caching]]), and `@DirtiesContext` ([[c5-dirties-context]]) forces a close and rebuild.

## In real systems

- **Startup diagnostics.** Most "app won't start" incidents are refresh failures. Read the *last* "Caused by" in the stack trace; Spring Boot's failure analyzers often print a plain-language description first.
- **Readiness.** Kubernetes readiness should follow `ApplicationReadyEvent`, not process start; Spring Boot's availability state ([[c6-liveness-readiness]]) does exactly that.
- **Graceful shutdown.** Deployments rely on `close()` running on `SIGTERM` so in-flight requests finish and resources are released before the pod is removed.
- **Inspecting the context.** The Actuator `/actuator/beans` endpoint lists every bean and its dependencies; `/actuator/conditions` shows why auto-configured beans were or were not registered.

## Common mistakes

**Calling `getBean` in services.** Inject instead; use `Map`/`List` injection or `ObjectProvider` for runtime selection.

**Static context holders.** They create global state, initialisation-order bugs and leaks. Inject what you need.

**Expecting `ContextStartedEvent` at startup.** It fires only on an explicit `start()`. Use `ContextRefreshedEvent` or `ApplicationReadyEvent`.

**Never closing a standalone context.** Destroy callbacks will not run. Use try-with-resources or `registerShutdownHook()`.

**Refreshing twice.** Annotation-based contexts throw on a second `refresh()`; create a new context instead.

**Configuring AOP in the wrong context.** In legacy parent-child setups, post-processors only affect beans in their own context.

**Building many full contexts in tests.** Each distinct configuration (different `@MockitoBean` sets, properties, profiles) costs a new context; keep test configurations consistent so the cache is reused.

## Interview perspective

**"What is the ApplicationContext and how does it differ from BeanFactory?"** It is the full container: bean lookup plus events, messages, resources, environment and lifecycle; it eagerly creates singletons and automatically registers post-processors, which is why annotations like `@Autowired` work.

**"What happens when a Spring Boot app starts?"** Environment prepared, context created, `refresh()` (definitions, post-processors, web server created, singletons, lifecycle start), runners, `ApplicationReadyEvent`. Strong answers mention eager singleton creation catching errors early and the server accepting traffic only after refresh.

**"Root context vs servlet context?"** Classic parent-child hierarchy, one-way visibility, post-processors scoped per context; Spring Boot uses one context.

**"Why avoid getBean / ApplicationContextAware?"** Hidden dependencies, late failures, container coupling, harder tests; alternatives are constructor injection, collection injection, `ObjectProvider`, narrow interfaces.

```quiz
Q: A service has a typo in a required property placeholder. With an ApplicationContext, when do you find out?
- [ ] On the first HTTP request that uses the service
- [x] At startup, because refresh() creates all non-lazy singletons and fails if one cannot be built
- [ ] Never; the field is left null
- [ ] Only if the bean is marked @Lazy
> The ApplicationContext pre-instantiates non-lazy singletons during refresh(), so wiring and property errors fail startup. A plain BeanFactory creates beans lazily, which would postpone the error; @Lazy has the same effect for one bean.
```

```quiz
Q: A Spring Boot application never calls `context.start()`. Which event will a listener for `ContextStartedEvent` receive during normal startup?
- [ ] It receives it after refresh, like ContextRefreshedEvent
- [x] It receives nothing; ContextStartedEvent is published only by an explicit start() call
- [ ] It receives it before any beans are created
- [ ] It receives it once per DispatcherServlet
> Auto-starting components implement SmartLifecycle and are started inside refresh(), which publishes ContextRefreshedEvent. ContextStartedEvent belongs to the explicit start() method, which Spring Boot does not call.
```

```quiz
Q: What is the best replacement for `ctx.getBean(format + "Exporter", Exporter.class)` inside a service?
- [ ] Implement ApplicationContextAware and keep the context in a static field
- [ ] Mark every exporter @Lazy
- [x] Inject `Map<String, Exporter>` and select by key, handling unknown keys explicitly
- [ ] Create each exporter with `new` based on the format
> Collection injection keeps runtime selection while making the dependency visible, testable and validated at startup. A static holder is a global service locator; `new` bypasses the container entirely, losing proxies and injection.
```

## Practice

1. Write a standalone program with `AnnotationConfigApplicationContext`, two beans and a `@PreDestroy` method. Run it once with try-with-resources and once without closing; compare the output.
2. Add listeners for `ContextRefreshedEvent`, `ApplicationReadyEvent` and `ContextClosedEvent` to a Spring Boot app and record their order, then add a `CommandLineRunner` and see where it falls.
3. Find a class in a codebase you know that calls `getBean` or implements `ApplicationContextAware`. Rewrite it using injection and list what became easier to test.
4. Explain in a paragraph why `@EnableTransactionManagement` in a root context does not affect services defined in a `DispatcherServlet` child context.

## Quick revision {#quick-revision}

- `ApplicationContext` = `BeanFactory` + events (`ApplicationEventPublisher`) + i18n (`MessageSource`) + resources + `Environment` + lifecycle. Boot creates it in `SpringApplication.run`.
- BeanFactory: lazy singletons, post-processors registered manually. ApplicationContext: eager singletons in `refresh()` (fail fast), post-processors and `BeanFactoryPostProcessor`s automatic.
- `refresh()`: prepare, bean factory, `BeanFactoryPostProcessor`s (config parsing, scanning), register `BeanPostProcessor`s, MessageSource/multicaster, `onRefresh` (Boot creates web server), listeners, non-lazy singletons, `finishRefresh` (`SmartLifecycle` start, `ContextRefreshedEvent`). Failure destroys created beans. `GenericApplicationContext` refreshes once.
- `start()`/`stop()` only when called explicitly (`ContextStartedEvent`/`ContextStoppedEvent`); auto-start via `SmartLifecycle`.
- `close()`: `ContextClosedEvent`, stop lifecycle beans, destroy singletons (`@PreDestroy`, `DisposableBean`, destroy method), close factory. Prototypes not destroyed. `registerShutdownHook()`; Boot registers one.
- Boot events: Starting, EnvironmentPrepared, ContextInitialized, Prepared, ContextRefreshed, Started, Ready; ContextClosed on shutdown.
- `WebApplicationContext`: adds `getServletContext()`, web scopes; classic root (ContextLoaderListener) + child per DispatcherServlet, child sees parent only. Boot: one servlet web-server context.
- `getBean` in business code = service locator: hidden deps, late failure, Spring coupling. Use constructor injection, `Map`/`List` injection, `ObjectProvider`, `@Lookup`.
- `ApplicationContextAware`: callback after injection, before init callbacks. Prefer injecting `ApplicationContext` or narrower types (`ApplicationEventPublisher`, `Environment`, `ResourceLoader`); avoid static holders.

## Key takeaways {#key-takeaways}

- The ApplicationContext is the running Spring container; it extends BeanFactory with events, messages, resources, environment and lifecycle.
- Eager singleton creation during refresh() is a feature: wiring errors stop the application at startup instead of in production traffic.
- Refresh builds definitions before beans and starts the web server only after all singletons exist; close runs destroy callbacks only if something calls it.
- Spring Boot replaces the old root/servlet context hierarchy with a single web-server context.
- Treat getBean() and ApplicationContextAware as tools for entry points and infrastructure, not for business classes, which should declare their dependencies through constructors.
