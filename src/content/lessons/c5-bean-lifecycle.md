---
summary: Every Spring bean moves through the same sequence of steps, from construction and injection through initialization callbacks to destruction when the context closes. You will learn that sequence precisely, which hook to use for which job, where proxies appear, and why prototype beans and long-running components need special care.
difficulty: intermediate
minutes: 55
objectives:
  - Trace the full lifecycle of a singleton bean from instantiation to destruction, naming each callback in order
  - Choose between constructor logic, @PostConstruct, InitializingBean and init-method for a given setup task
  - Explain where BeanPostProcessors run and why an AOP proxy appears only after initialization
  - Debug resource leaks caused by prototype beans whose destroy callbacks never run
  - Design a background component with SmartLifecycle so it starts and stops in the right phase
---

## Introduction

A Spring application is a collection of objects that the container creates for you. Some of those objects hold real resources: a connection pool opens sockets, a cache loads reference data, a message consumer starts a thread that polls a broker. Those resources have to be set up *after* the object has everything it needs, and released *before* the application exits, or you get half-initialized objects at startup and leaked connections at shutdown.

The **bean lifecycle** is the fixed sequence of steps the Spring container performs for every bean it manages: create the object, inject its dependencies, give infrastructure code a chance to inspect or wrap it, call the bean's own initialization hooks, hand it out for use, and — when the context closes — call its destruction hooks. Because the order is fixed and documented, you can put each piece of setup or teardown code at the one point where it is guaranteed to work.

This matters in everyday Spring Boot work more than it first seems. "Why is my field `null` in the constructor?", "Why does `@Transactional` not work when I call this method from `@PostConstruct`?", "Why is the connection pool of my prototype bean never closed?" and "Why does my Kafka consumer keep processing messages after shutdown began?" are all lifecycle questions. This lesson walks the sequence step by step, then covers each family of hooks in its own section.

## Before you start

- [[c5-beans]] — what a bean is, and the difference between singleton and prototype scope ([[c5-singleton-scope]], [[c5-prototype-scope]]).
- [[c5-di]] and [[c5-constructor-injection]] — how the container supplies dependencies through constructors, setters and fields.
- [[c5-applicationcontext]] — the container object that owns the beans, and [[c5-context-refresh-close]] for what `refresh()` and `close()` do at the top level.
- [[c1-annotations]] — reading annotations such as `@PostConstruct` on methods.

Proxies are mentioned several times; [[c5-proxies]] explains them in depth, but this lesson tells you what you need.

## The intuition

Picture a car assembly line. The body is welded first (instantiation). Then the engine, seats and wiring are fitted (dependency injection). Inspectors walk along the line and may stamp, adjust, or wrap a car in protective film (post-processors). The car is started once at the end of the line to check it runs (initialization callback). Then it is delivered and driven (the bean is in use). Years later it is taken off the road, drained of fluids and scrapped in an orderly way (destruction callbacks).

Two details of the analogy carry over exactly. First, you cannot test-start an engine before the engine is fitted — that is why work that needs dependencies belongs in an initialization callback, not the constructor. Second, the protective film goes on *after* the test start, so whoever drives the car touches the film, not the bare paint — that is the AOP proxy created after initialization. The analogy stops working in one place: Spring does not "deliver" prototype beans and then come back for them. Once a prototype is handed over, the container forgets it, so nobody scraps it unless you do.

## The full sequence at a glance

For a singleton bean in an `ApplicationContext` (Spring Framework 6.x, Spring Boot 3), creation happens during `refresh()` and runs these steps in order:

1. **Instantiate** — call the constructor or factory method.
2. **Populate** — inject `@Autowired` fields and setter methods, and `@Value` values.
3. **Aware callbacks** — `BeanNameAware`, `BeanClassLoaderAware`, `BeanFactoryAware`.
4. **`postProcessBeforeInitialization`** on every `BeanPostProcessor`. Two built-in processors do visible work here: one calls `ApplicationContextAware` and similar context callbacks, and one calls `@PostConstruct` methods.
5. **`InitializingBean.afterPropertiesSet()`**, if the bean implements it.
6. **Custom init method** (`@Bean(initMethod = …)` or XML `init-method`).
7. **`postProcessAfterInitialization`** on every `BeanPostProcessor` — this is where AOP proxies are usually created.
8. The bean is ready and stored in the singleton cache.

After *all* non-lazy singletons exist, the context calls `SmartInitializingSingleton.afterSingletonsInstantiated()` on beans that implement it, starts `SmartLifecycle` beans in phase order, and publishes `ContextRefreshedEvent`. When the context closes, it publishes `ContextClosedEvent`, stops lifecycle beans in reverse phase order, and then destroys singletons: **`@PreDestroy` → `DisposableBean.destroy()` → custom destroy method**.

```mermaid title="Singleton bean lifecycle"
flowchart TD
  A["Instantiate: constructor or factory method"] --> B["Populate: @Autowired fields and setters"]
  B --> C["Aware callbacks"]
  C --> D["BPP before-init (runs @PostConstruct)"]
  D --> E["afterPropertiesSet()"]
  E --> F["custom init-method"]
  F --> G["BPP after-init (AOP proxy)"]
  G --> H["Ready: in use"]
  H --> I["Context close: @PreDestroy"]
  I --> J["DisposableBean.destroy()"]
  J --> K["custom destroy-method"]
```

A detail that older diagrams often get wrong: `@PostConstruct` is not a separate step after the "before-init" processors. It *is* one of them. `CommonAnnotationBeanPostProcessor` calls `@PostConstruct` methods from inside its `postProcessBeforeInitialization`. That is why a custom `BeanPostProcessor`'s before-init method can run either before or after `@PostConstruct`, depending on processor ordering.

The rest of the lesson takes these steps one at a time.

## Instantiation & Population {#c5-instantiate-populate}

**Instantiation** is the step where Spring creates the raw Java object for a bean; **population** is the step where it fills in the dependencies that were not passed to the constructor. Together they turn a bean definition — a recipe saying "class `OrderService`, singleton, these dependencies" — into a live object with its fields set. Nothing about the bean is "initialized" yet at this point; it merely exists and is wired.

### How Spring creates the object

Spring picks one of three ways to instantiate, based on the bean definition:

- **Constructor** — for a scanned `@Component`, Spring calls a constructor. If the class has exactly one constructor, that one is used and its parameters are resolved as dependencies; no `@Autowired` is needed. With several constructors, Spring uses the one marked `@Autowired`, or else a no-argument constructor.
- **Factory method** — for a `@Bean` method, the "constructor" is the method itself. Spring calls `appConfig.dataSource(...)` and whatever it returns is the bean.
- **`FactoryBean`** — a special bean whose `getObject()` produces the real bean (see [[c5-factorybean]]).

Constructor parameters are resolved *before* the object exists, so a dependency supplied through the constructor is already present when the constructor body runs. That is the main reason [[c5-constructor-injection]] is preferred: there is no window in which the object is visible with a missing dependency.

### Populating the rest

After construction, Spring runs the population phase. Infrastructure processors scan the class for injection points and fill them:

- `AutowiredAnnotationBeanPostProcessor` injects `@Autowired` fields, calls `@Autowired` setter methods, and resolves `@Value("${...}")` placeholders.
- `CommonAnnotationBeanPostProcessor` handles `@Resource` (see [[c5-inject-resource]]).
- For XML or programmatic definitions, explicit property values (`<property name="..."/>`) are applied.

These processors are a special kind of post-processor ([[c5-instantiation-aware]]) that hook into creation itself, before the ordinary initialization callbacks.

### The constructor-time trap

The consequence beginners trip over: **field- and setter-injected dependencies are `null` inside the constructor**, because population has not happened yet.

```java title="ReportService.java"
@Component
public class ReportService {

    @Autowired
    private Clock clock;             // injected during population

    private final Instant createdAt;

    public ReportService() {
        // NullPointerException: population has not run yet
        this.createdAt = clock.instant();
    }
}
```

Spring calls `new ReportService()`, the constructor dereferences `clock`, and context startup fails with a `BeanCreationException` caused by a `NullPointerException`. Two fixes work. Move the dependency into the constructor, so it exists before the body runs:

```java title="ReportService.java"
@Component
public class ReportService {

    private final Instant createdAt;

    public ReportService(Clock clock) {
        this.createdAt = clock.instant();
    }
}
```

Or keep the field injection and move the work into an initialization callback (next section), which runs after population. The first fix is better: the class becomes testable with a plain `new ReportService(fixedClock)` and its fields can be `final`.

### What should — and should not — happen at construction

A useful rule: **the constructor assigns and validates; initialization does work**. Assigning fields and checking arguments (`Objects.requireNonNull`, range checks on configuration values) is fine in a constructor. Opening network connections, loading caches or starting threads is not — not because the dependencies are missing (with constructor injection they are present) but because the object is not yet finished. Post-processors have not run, so no proxy exists yet, and if construction of another bean fails later in `refresh()`, Spring destroys only beans it has fully registered. Expensive or side-effecting work belongs in an init callback, or in `SmartLifecycle.start()` if it is ongoing.

### Aware interfaces

Between population and the init callbacks, Spring calls the **Aware** interfaces a bean implements: `BeanNameAware.setBeanName`, `BeanClassLoaderAware.setBeanClassLoader`, `BeanFactoryAware.setBeanFactory`, and — through a processor in the before-init step — `EnvironmentAware`, `ResourceLoaderAware`, `ApplicationEventPublisherAware`, `ApplicationContextAware` ([[c5-applicationcontextaware]]) and others. They give a bean access to the container itself. Application code rarely needs them now, because most of those objects can be injected as ordinary dependencies (`ApplicationEventPublisher publisher` as a constructor parameter, for example), which keeps the class free of Spring interfaces.

## @PostConstruct & @PreDestroy {#c5-postconstruct-predestroy}

`@PostConstruct` marks a method Spring calls **once, after the bean has been fully injected**, to perform setup. `@PreDestroy` marks a method Spring calls **once, when the container is destroying the bean**, to release resources. They are the recommended way to write init and destroy logic in your own classes.

Both annotations come from Jakarta Annotations, not from Spring: in Spring Framework 6 and Spring Boot 3 the package is `jakarta.annotation`; in Spring 5 and Boot 2 it was `javax.annotation`. Spring Boot starters include the `jakarta.annotation-api` dependency. Because they are a Java standard, a class using them does not depend on any Spring type.

### A complete example

```java title="ExchangeRateCache.java"
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ExchangeRateCache {

    private final RateClient client;
    private final Map<String, BigDecimal> rates = new ConcurrentHashMap<>();

    public ExchangeRateCache(RateClient client) {
        this.client = client;              // assign only
    }

    @PostConstruct
    void load() {
        // runs after injection: client is guaranteed to be set
        rates.putAll(client.fetchAll());
        System.out.println("loaded " + rates.size() + " rates");
    }

    @PreDestroy
    void flush() {
        System.out.println("clearing " + rates.size() + " rates");
        rates.clear();
    }

    public BigDecimal rate(String currency) {
        return rates.get(currency);
    }
}
```

When the context refreshes, Spring constructs the cache with a `RateClient`, then calls `load()`. If `fetchAll()` returns, say, 32 entries, the console shows `loaded 32 rates` during startup. When the context closes (Spring Boot registers a JVM shutdown hook that does this on `Ctrl+C` or `SIGTERM`), it shows `clearing 32 rates`.

### Rules for the annotated methods

- The method must take **no parameters**. Spring does not inject arguments into it.
- It should return `void` (a return value would be ignored).
- It **must not be static** — it runs on the bean instance.
- Any visibility works, including private and package-private; Spring calls it reflectively. Package-private, as above, keeps it out of the public API.
- It may throw checked exceptions. An exception from `@PostConstruct` aborts creation of that bean, so `refresh()` fails and the application does not start — which is usually what you want for a broken configuration. An exception from `@PreDestroy` is logged and the remaining beans are still destroyed.
- A superclass's `@PostConstruct` method runs before the subclass's.

### Why not just use the constructor?

With constructor injection, the dependencies *are* present in the constructor, so you could call `client.fetchAll()` there. Three reasons to prefer `@PostConstruct` for real work:

1. **Field and setter injection.** If any dependency is injected after construction, only `@PostConstruct` sees it.
2. **Separation of concerns.** A constructor that performs I/O makes the class awkward to test: every `new ExchangeRateCache(fakeClient)` hits the client. With the work in `load()`, a unit test can construct the object cheaply and call `load()` when it chooses.
3. **Clear failure point.** Failures in an init method are reported by Spring as "Invocation of init method failed" on a named bean, which is easier to read than a constructor failure buried in reflection.

### The proxy caveat

`@PostConstruct` runs during `postProcessBeforeInitialization`, **before** any AOP proxy has been created. Inside `load()`, `this` is the raw object. So if `load()` calls a method on the same class annotated with `@Transactional`, `@Cacheable` or `@Async`, the annotation has no effect — there is no proxy yet, and even later a self-call bypasses the proxy (see [[c5-self-invocation]]). If startup work needs a transaction, put it in another bean and call that, or move it to an `ApplicationReadyEvent` listener or `SmartInitializingSingleton`, which run after all beans and their proxies exist.

### Scope behaviour

For singletons, `@PostConstruct` runs once at startup (or on first use for a [[c5-lazy-beans|lazy bean]]) and `@PreDestroy` runs once at shutdown. For request- and session-scoped beans ([[c5-web-scopes]]) both run per request or session. For prototypes, `@PostConstruct` runs for every new instance but `@PreDestroy` **never runs** — see [[c5-prototype-destroy|Prototype Destroy Ownership]].

## InitializingBean & DisposableBean {#c5-initializing-disposable}

`InitializingBean` and `DisposableBean` are two Spring interfaces that serve the same purpose as `@PostConstruct` and `@PreDestroy`, expressed through Java types instead of annotations. `InitializingBean` declares `void afterPropertiesSet() throws Exception`, called after injection; `DisposableBean` declares `void destroy() throws Exception`, called at destruction.

```java title="LegacyConnectionPool.java"
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;

public class LegacyConnectionPool implements InitializingBean, DisposableBean {

    private String url;
    private int size;

    public void setUrl(String url) { this.url = url; }
    public void setSize(int size) { this.size = size; }

    @Override
    public void afterPropertiesSet() {
        // setters have run; validate the combination before use
        if (url == null || size <= 0) {
            throw new IllegalStateException("url and positive size are required");
        }
        System.out.println("opening " + size + " connections to " + url);
    }

    @Override
    public void destroy() {
        System.out.println("closing pool for " + url);
    }
}
```

The name `afterPropertiesSet` tells you what the interface was designed for. In early Spring, beans were configured mostly through setters from XML, so there was no single moment when "all properties are set" except the one Spring signalled. This method was the place to validate that combination of properties, as above.

### Where they sit in the order

Within initialization the order is fixed: `@PostConstruct` (inside the before-init processors) → `afterPropertiesSet()` → custom init method. Destruction mirrors it: `@PreDestroy` → `destroy()` → custom destroy method. If one class used all three styles, each method would run once in that order.

If the same method is registered through more than one mechanism — for example, a class implements `DisposableBean` and also declares `@Bean(destroyMethod = "destroy")` — Spring detects that it is the same method and calls it **once**.

### Why they are now considered legacy style

The interfaces work, are fully supported and are still used inside Spring itself and many libraries. For application code, the Spring reference documentation recommends the annotations or `@Bean` attributes instead, because implementing these interfaces **couples your class to Spring**. A class that implements `InitializingBean` cannot be compiled without Spring on the classpath, and anyone reading it must know Spring's contract to understand when `afterPropertiesSet` runs. `@PostConstruct` is a Java standard and reads as self-explanatory.

There are two cases where the interfaces remain the better choice:

- **Framework and library code** that must not depend on `jakarta.annotation` being present, or that wants the compiler to enforce the method signature.
- **Performance-sensitive infrastructure**: interface callbacks are a direct method call, while annotation callbacks require Spring to scan the class for annotated methods once per bean class. The difference is negligible for typical applications.

A related interface worth knowing is `SmartInitializingSingleton`. Its single method, `afterSingletonsInstantiated()`, runs once after *every* non-lazy singleton in the context has been created and initialized. Use it when setup needs other beans to be fully ready, including their proxies — for example, scanning all beans of some type to build a registry.

## init-method & destroy-method {#c5-init-destroy-methods}

`init-method` and `destroy-method` let you **name** the setup and teardown methods of a bean in its configuration, instead of marking them in the class. In Java configuration they are attributes of `@Bean`: `@Bean(initMethod = "start", destroyMethod = "stop")`. In XML they are attributes of `<bean>`. This is the tool for classes you cannot edit — a third-party client that has `connect()` and `close()` methods but knows nothing about Spring.

```java title="MessagingConfig.java"
@Configuration
public class MessagingConfig {

    @Bean(initMethod = "connect", destroyMethod = "disconnect")
    public BrokerClient brokerClient(@Value("${broker.url}") String url) {
        // the class comes from a library; we cannot annotate its methods
        return new BrokerClient(url);
    }
}
```

Spring calls the factory method, runs the usual population and before-init processing on the returned object, then calls `connect()` (after any `@PostConstruct` and `afterPropertiesSet`). At shutdown it calls `disconnect()` after any `@PreDestroy` and `destroy()`. The named methods must have no parameters; they may be private, and they may throw exceptions.

### Inferred destroy methods

`@Bean` has a convenience that surprises people in both directions. The default value of `destroyMethod` is the special string `"(inferred)"`. When it is left at that default, Spring looks at the returned object and, if it has a **public no-argument `close()` or `shutdown()` method**, registers that as the destroy method automatically. So this bean is closed at shutdown without any configuration:

```java title="DataConfig.java"
@Bean
public HikariDataSource dataSource() {
    // HikariDataSource has a public close(); Spring infers and calls it
    return new HikariDataSource(hikariConfig());
}
```

That is usually what you want. Occasionally it is not — for example, when a `@Bean` method returns an object whose lifetime is managed elsewhere (a shared JNDI resource, or a client owned by another component). Then disable inference explicitly with an empty string:

```java title="SharedConfig.java"
@Bean(destroyMethod = "")
public SharedClient sharedClient() {
    return SharedClientRegistry.get();   // not ours to close
}
```

Inference also applies to scanned components and other definitions in one narrower form: if a bean implements `AutoCloseable` (or `Closeable`), Spring calls its `close()` method at destruction even without configuration. Inference by method name alone (`close()` or `shutdown()` without the interface) is the `@Bean` default only. In XML, inference happens only when you write `destroy-method="(inferred)"`, either on a bean or as `default-destroy-method` on `<beans>`.

### Choosing among the three styles

| Situation | Use |
|---|---|
| Your own class | `@PostConstruct` / `@PreDestroy` |
| Third-party class you create in a `@Bean` method | `@Bean(initMethod, destroyMethod)` — or rely on inference for `close()` |
| Library or framework code that must not need `jakarta.annotation` | `InitializingBean` / `DisposableBean` |
| XML-defined bean (legacy) | `init-method` / `destroy-method` attributes |

All three can coexist, and the order between them is always annotations → interfaces → named methods. In practice, pick one style per class so a reader does not have to remember that order.

## BeanPostProcessor in the Lifecycle {#c5-bpp-in-lifecycle}

A **`BeanPostProcessor`** (BPP) is a bean whose job is to inspect or modify *other* beans while they are being created. It has two methods, both with default no-op implementations:

```java title="BeanPostProcessor.java (Spring interface, simplified)"
public interface BeanPostProcessor {

    default Object postProcessBeforeInitialization(Object bean, String beanName) {
        return bean;
    }

    default Object postProcessAfterInitialization(Object bean, String beanName) {
        return bean;
    }
}
```

Spring calls `postProcessBeforeInitialization` on every registered BPP just before a bean's init callbacks, and `postProcessAfterInitialization` just after them. The key property is in the return type: **whatever object a BPP returns replaces the bean**. Return the same instance and nothing changes; return a different object — typically a proxy wrapping the original — and every other bean that injects this one receives the replacement.

BPPs are how Spring implements most of its annotation-driven features. You rarely write one, but you rely on them constantly:

| Built-in processor | What it does | When |
|---|---|---|
| `AutowiredAnnotationBeanPostProcessor` | `@Autowired`, `@Value` injection | Population |
| `CommonAnnotationBeanPostProcessor` | `@Resource` injection, `@PostConstruct`, `@PreDestroy` | Population, before-init, destruction |
| `ApplicationContextAwareProcessor` | `ApplicationContextAware`, `EnvironmentAware` and other context callbacks | Before-init |
| `AnnotationAwareAspectJAutoProxyCreator` | Wraps beans in AOP proxies for `@Transactional`, `@Cacheable`, `@Async`, aspects | After-init |
| `PersistenceExceptionTranslationPostProcessor` | Proxies `@Repository` beans to translate exceptions | After-init |

### Why proxies are created after initialization

The auto-proxy creator works in `postProcessAfterInitialization` deliberately. If it wrapped the bean earlier, the init callbacks would run against the proxy, and the proxy's advice (opening a transaction, checking a cache) would fire during setup on an object that is not ready yet. By waiting, Spring guarantees the raw bean is fully initialized before it is wrapped, and the proxy is what everyone else sees afterwards. The cost is the caveat from the `@PostConstruct` section: init code runs on the unproxied object.

(There is one exception. If two singletons depend on each other in a cycle, Spring may need to hand out an early reference before initialization finishes, and the proxy creator then creates the proxy early through `getEarlyBeanReference`. See [[c5-circular-dependencies]].)

### Writing a BeanPostProcessor

Here is a small processor that measures how long each bean takes to initialize, a realistic diagnostic tool:

```java title="InitTimingPostProcessor.java"
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class InitTimingPostProcessor implements BeanPostProcessor {

    private final Map<String, Long> starts = new ConcurrentHashMap<>();

    @Override
    public Object postProcessBeforeInitialization(Object bean, String name) {
        starts.put(name, System.nanoTime());
        return bean;
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String name) {
        Long start = starts.remove(name);
        if (start != null) {
            long ms = (System.nanoTime() - start) / 1_000_000;
            if (ms > 100) {
                System.out.println(name + " took " + ms + " ms to initialize");
            }
        }
        return bean;   // unchanged: we only observe
    }
}
```

Because it is registered as a bean, Spring detects that it implements `BeanPostProcessor` and creates it *early* in `refresh()`, before ordinary beans, so that it can process them. The time measured covers the init callbacks of each bean (plus any other processors ordered in between), so a slow `@PostConstruct` shows up by name.

### Rules and pitfalls

- **BPPs apply to every bean**, so keep them fast and filter by type or annotation early.
- **Declare BPPs from `static` `@Bean` methods** when they are defined in a `@Configuration` class: `@Bean static MyPostProcessor myPostProcessor()`. A non-static method forces the configuration class itself to be created early, before all processors exist, and Spring logs `Bean 'x' of type [...] is not eligible for getting processed by all BeanPostProcessors`.
- **Dependencies of a BPP are created early too**, and miss processing by the processors created after them. If a BPP injects your `OrderRepository`, that repository may end up without its transactional proxy. Keep BPP dependencies minimal, or inject them lazily with `ObjectProvider` ([[c5-object-provider]]).
- **Order with `Ordered` or `PriorityOrdered`** when it matters which processor wraps first.
- **Do not confuse BPPs with `BeanFactoryPostProcessor`** ([[c5-beanfactory-post-processor]]). A BeanFactoryPostProcessor runs *before any bean is created* and modifies bean *definitions* (the recipes); a BeanPostProcessor runs *during creation* and modifies bean *instances*.
- BPPs do not process themselves or other BPPs in the usual way, and they are container-scoped: a BPP in a parent context does not process beans in a child context.

## Prototype Destroy Ownership {#c5-prototype-destroy}

A **prototype-scoped** bean is one for which the container creates a new instance every time it is requested (see [[c5-prototype-scope]]). Spring runs the full *creation* lifecycle for each instance — injection, `@PostConstruct`, `afterPropertiesSet`, init method, post-processors — and then hands the object over and **keeps no reference to it**. As a direct consequence, Spring **never calls destroy callbacks on prototype beans**. `@PreDestroy`, `DisposableBean.destroy()` and `destroyMethod` are all silently ignored for that scope. The code that requested the instance owns it, and owns its cleanup.

### Why Spring behaves this way

To call a destroy method at shutdown, the container would need to remember every instance it ever created. For a singleton that is one object. For a prototype it could be millions — one per request, perhaps — and holding them all would prevent garbage collection and leak memory. So the Spring reference documentation describes the container's role for prototypes as a replacement for the `new` operator: it builds and configures the object, then steps back. You would not expect `new` to close your file handle for you.

### The leak this causes

```java title="ReportGenerator.java"
@Component
@Scope("prototype")
public class ReportGenerator {

    private final ExecutorService pool = Executors.newFixedThreadPool(4);

    @PreDestroy
    void shutdown() {
        pool.shutdown();          // never called for a prototype
    }

    public Report generate(Query q) { /* uses pool */ return null; }
}
```

Each time a caller obtains a `ReportGenerator`, four threads start. Because `shutdown()` never runs and the pool's non-daemon threads keep themselves alive, each instance leaks four threads permanently — garbage collection cannot reclaim an executor whose worker threads are still running. After a few thousand reports the process runs out of threads or memory, and the JVM cannot exit normally at shutdown.

### Ways to take ownership

**1. Close it yourself.** Make the bean `AutoCloseable` and use try-with-resources at the call site:

```java title="ReportController.java"
@RestController
public class ReportController {

    private final ObjectProvider<ReportGenerator> generators;

    public ReportController(ObjectProvider<ReportGenerator> generators) {
        this.generators = generators;
    }

    @GetMapping("/report")
    public Report report(Query q) {
        // a fresh prototype per call; we own it, so we close it
        try (ReportGenerator gen = generators.getObject()) {
            return gen.generate(q);
        }
    }
}
```

Here `ReportGenerator` implements `AutoCloseable` with `close()` shutting the pool down. `ObjectProvider` gives a new instance each call (see [[c5-object-provider]]), and try-with-resources guarantees `close()` even if `generate` throws.

**2. Ask the container to run the destroy callbacks.** `AutowireCapableBeanFactory.destroyBean(Object)` applies a bean's destruction callbacks (`@PreDestroy`, `DisposableBean`) to an instance you pass in. A caller that injected the `ConfigurableListableBeanFactory` can call `beanFactory.destroyBean(gen)` when finished. This keeps the cleanup logic in the bean but still requires the caller to decide *when*.

**3. Do not hold resources in prototypes.** Often the cleanest fix is design: move the expensive resource (the thread pool) into a singleton that the prototype *uses*, and keep the prototype a lightweight holder of per-use state. The singleton's `@PreDestroy` then runs normally.

**4. Use a scope with a defined end.** If the instance's lifetime really matches a web request or session, use `@RequestScope` or `@SessionScope` ([[c5-web-scopes]]). Those scopes do record their instances and run destroy callbacks when the request or session ends.

> [!WARNING] Singletons holding prototypes
> Injecting a prototype into a singleton field gives the singleton one instance, created once, that lives as long as the singleton. Spring still will not destroy it. If the prototype holds resources, the singleton's own `@PreDestroy` must release them.

### A related case: beans you create yourself

The same rule applies to any object Spring did not register as a singleton. An object you construct with `new` inside a `@Bean` method and keep in a private field is invisible to the container; only the returned object gets lifecycle callbacks. Return resources as beans, or close them from the owning bean's destroy method.

## SmartLifecycle & Phased Start {#c5-smart-lifecycle}

Init and destroy callbacks run per bean, at creation and destruction, and in an order driven by the dependency graph. Some components need something different: to **start doing work after the whole application is ready, and to stop doing work before any bean is destroyed**, in a controlled order across many components. A message listener should not consume messages before the database repositories it calls exist; an embedded web server should stop accepting requests before the connection pool closes. `SmartLifecycle` is Spring's interface for these long-running, startable and stoppable components.

### The interfaces

`Lifecycle` declares three methods: `start()`, `stop()` and `isRunning()`. `SmartLifecycle` extends it with:

| Method | Default | Meaning |
|---|---|---|
| `isAutoStartup()` | `true` | Start automatically when the context refreshes |
| `getPhase()` | `Integer.MAX_VALUE` (since Spring 5.1) | Lower phases start earlier and stop later |
| `stop(Runnable callback)` | calls `stop()` then `callback.run()` | Asynchronous stop; call the callback when finished |

A plain `Lifecycle` bean is **not** started automatically on refresh; it starts only when someone calls `context.start()` explicitly. Running `Lifecycle` beans are still stopped when the context closes. `SmartLifecycle` is what you want for the "start with the application" behaviour.

### Phases

Every lifecycle bean has a phase, an `int`. On refresh, after all singletons have been created and initialized, the context's `LifecycleProcessor` starts auto-startup beans **from the lowest phase to the highest**. On close, it stops them **from the highest to the lowest**. So a component with phase `0` starts before one with phase `100`, and stops after it. Within a phase, the processor also respects declared dependencies: a bean is started after the beans it depends on.

```mermaid title="Phased start and stop"
sequenceDiagram
  participant C as Context
  participant P0 as Phase 0 (connection warmer)
  participant P1 as Phase 1000 (Kafka listener)
  Note over C: refresh(): all singletons initialized
  C->>P0: start()
  C->>P1: start()
  Note over C: application running
  Note over C: close()
  C->>P1: stop(callback)
  P1-->>C: callback.run() after in-flight work
  C->>P0: stop(callback)
  P0-->>C: callback.run()
  Note over C: then @PreDestroy and destroy methods run
```

The crucial ordering guarantee: **all lifecycle stops happen before any singleton destruction begins**. By the time `@PreDestroy` methods run, every listener, scheduler and server registered as a lifecycle bean has already stopped feeding work into the beans being destroyed.

### A complete example

```java title="OutboxPublisher.java"
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Component
public class OutboxPublisher implements SmartLifecycle {

    private final OutboxRepository outbox;
    private ScheduledExecutorService scheduler;
    private volatile boolean running;

    public OutboxPublisher(OutboxRepository outbox) {
        this.outbox = outbox;
    }

    @Override
    public void start() {
        scheduler = Executors.newSingleThreadScheduledExecutor();
        scheduler.scheduleWithFixedDelay(this::publishBatch, 0, 1, TimeUnit.SECONDS);
        running = true;
    }

    @Override
    public void stop(Runnable callback) {
        running = false;
        scheduler.shutdown();
        // finish the batch in progress on another thread, then report back
        Thread.ofVirtual().start(() -> {
            try {
                scheduler.awaitTermination(20, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                callback.run();
            }
        });
    }

    @Override
    public void stop() {
        stop(() -> { });
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public int getPhase() {
        // stop early, before lower-phase infrastructure shuts down
        return Integer.MAX_VALUE - 1000;
    }

    private void publishBatch() { outbox.publishPending(); }
}
```

Walk through it. Spring constructs the bean and injects `OutboxRepository` as usual; the constructor starts nothing. Once *every* singleton is ready — including the repository's transactional proxy — the lifecycle processor calls `start()`, which schedules polling. The processor calls `start()` only when `isRunning()` returns `false` and `stop()` only when it returns `true`, so `isRunning()` must report truthfully. At shutdown, `stop(callback)` stops scheduling new batches, waits on a separate thread for the current one to finish, and then calls `callback.run()` to tell Spring this component is done. Spring waits for all callbacks in a phase before moving to the next lower phase, up to a timeout per phase — 30 seconds by default, configurable in Spring Boot with `spring.lifecycle.timeout-per-shutdown-phase`. `Thread.ofVirtual()` requires Java 21.

### Where Spring Boot uses it

Spring Boot builds graceful shutdown on these phases. With `server.shutdown=graceful` (the default in Spring Boot 3.4 and later; `immediate` before that), the embedded web server stops accepting new requests in a late-stopping lifecycle phase, waits for in-flight requests, and only then lets lower phases and bean destruction proceed. Message listener containers for Kafka, RabbitMQ and JMS, and Spring's own task schedulers, are also `SmartLifecycle` beans. Your own background components fit into the same sequence by choosing a phase relative to them.

### Choosing between SmartLifecycle and init callbacks

Use `@PostConstruct` for **one-off setup** of the bean itself (validating configuration, building an in-memory index). Use `SmartLifecycle` for **ongoing activity** — anything that starts threads, listens on sockets, consumes from queues or schedules work — because it starts after the whole context is ready, can be stopped and restarted, and stops before destruction with a bounded wait.

## How it works internally

The lifecycle lives in a handful of methods in `AbstractAutowireCapableBeanFactory`, which `ApplicationContext` implementations delegate to:

| Method | Steps |
|---|---|
| `createBean` → `doCreateBean` | Orchestrates everything below for one bean |
| `createBeanInstance` | Instantiation: constructor resolution or factory method |
| `populateBean` | `postProcessAfterInstantiation`, then `postProcessProperties` (annotation injection), then explicit property values |
| `initializeBean` | Aware callbacks → `applyBeanPostProcessorsBeforeInitialization` → `invokeInitMethods` (`afterPropertiesSet`, then custom init) → `applyBeanPostProcessorsAfterInitialization` |
| `registerDisposableBeanIfNecessary` | Records a `DisposableBeanAdapter` for singletons (and scoped beans) that have any destroy callback |

At the context level, `AbstractApplicationContext.refresh()` calls `registerBeanPostProcessors` (creating all BPPs first), then `finishBeanFactoryInitialization` (creating all non-lazy singletons, then calling `afterSingletonsInstantiated`), then `finishRefresh` (starting lifecycle beans and publishing `ContextRefreshedEvent`). `close()` publishes `ContextClosedEvent`, calls `LifecycleProcessor.onClose()`, then `destroySingletons()`.

Destruction order is the reverse of dependency order: if `OrderService` depends on `DataSource`, `OrderService` is destroyed first, so its `@PreDestroy` can still use the data source. Spring tracks these relationships as beans are injected, and `@DependsOn` ([[c5-depends-on]]) adds explicit edges — the depending bean is created after, and destroyed before, the bean it names.

## Worked example: watching the order

This Spring Boot 3 component uses every hook so the log shows the sequence. It needs a Spring Boot project (for example from start.spring.io with no extra dependencies); it does not run in the in-page Java runner, which has no Spring on its classpath.

```java title="LifecycleDemoApplication.java"
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.BeanNameAware;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.SmartLifecycle;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class LifecycleDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(LifecycleDemoApplication.class, args).close();
    }

    @Bean(initMethod = "customInit", destroyMethod = "customDestroy")
    Probe probe() { return new Probe(); }

    @Bean
    static BeanPostProcessor tracer() {
        return new BeanPostProcessor() {
            public Object postProcessBeforeInitialization(Object b, String n) {
                if (b instanceof Probe) System.out.println("4 BPP before-init");
                return b;
            }
            public Object postProcessAfterInitialization(Object b, String n) {
                if (b instanceof Probe) System.out.println("8 BPP after-init");
                return b;
            }
        };
    }

    static class Probe implements BeanNameAware, InitializingBean, DisposableBean,
            SmartLifecycle {
        private boolean running;

        Probe() { System.out.println("1 constructor"); }
        public void setBeanName(String n) { System.out.println("2 setBeanName " + n); }
        @PostConstruct void post() { System.out.println("5 @PostConstruct"); }
        public void afterPropertiesSet() { System.out.println("6 afterPropertiesSet"); }
        void customInit() { System.out.println("7 initMethod"); }
        public void start() { running = true; System.out.println("9 start"); }
        public void stop() { running = false; System.out.println("10 stop"); }
        public boolean isRunning() { return running; }
        @PreDestroy void pre() { System.out.println("11 @PreDestroy"); }
        public void destroy() { System.out.println("12 destroy"); }
        void customDestroy() { System.out.println("13 destroyMethod"); }
    }
}
```

Expected output (Spring Boot 3.x, among the usual startup log lines):

```output
1 constructor
2 setBeanName probe
5 @PostConstruct
4 BPP before-init
6 afterPropertiesSet
7 initMethod
8 BPP after-init
9 start
10 stop
11 @PreDestroy
12 destroy
13 destroyMethod
```

The numbers follow the conceptual steps, and two of them are worth a closer look. Number 3 is missing: it stands for population, which this bean has nothing for. Lines 5 and 4 appear "out of order" because `@PostConstruct` is not a separate step — it is called by `CommonAnnotationBeanPostProcessor`, which implements `PriorityOrdered`. Spring applies `PriorityOrdered` processors first, then `Ordered` ones, then unordered ones such as `tracer`, so `@PostConstruct` runs before `tracer`'s before-init method. The order of the other lines does not depend on processor ordering. Lines 9 and 10 come from `SmartLifecycle`: start after every singleton is ready, stop before any destruction.

## In real systems

- **Connection pools and clients.** `HikariDataSource`, Lettuce's Redis client and HTTP clients are returned from `@Bean` methods and closed at shutdown through inferred `close()` methods. Forgetting this in a test suite that creates many contexts is a classic cause of "too many connections".
- **Cache warming.** Reference data (countries, currencies, feature flags) is loaded in `@PostConstruct` so the first request does not pay for it. If the load can fail transiently, teams often move it to an `ApplicationReadyEvent` listener with retries, so a slow dependency does not block startup.
- **Graceful shutdown in Kubernetes.** On `SIGTERM`, Spring Boot closes the context: the web server stops taking new requests (a `SmartLifecycle` phase), message listeners stop, and only then are pools closed. Getting phases right is what makes rolling deployments drop zero requests.
- **Framework features.** `@Transactional`, `@Cacheable`, `@Async`, `@Scheduled`, `@EventListener` and Spring Security's method security are all wired by post-processors during the lifecycle you have just studied.

## Trade-offs and alternatives

Lifecycle hooks give you **guaranteed ordering and guaranteed cleanup** without manual bookkeeping, at the price of some framework-specific knowledge. The main tensions:

- **Constructor vs init callback.** Constructors make objects immediately usable and testable; init callbacks allow work that needs the finished bean. Do assignment and validation in the constructor, I/O in the callback.
- **Startup time vs fail-fast.** Heavy `@PostConstruct` work slows startup, which matters for autoscaling and serverless cold starts. Moving it to a lazy path or background `SmartLifecycle` makes startup faster but lets the application report "ready" before it can really serve. Pair the latter with a readiness probe.
- **Three init styles.** Supporting annotations, interfaces and named methods gives flexibility for code you do and do not own, but mixing them in one class makes order hard to read.
- **Alternatives.** `ApplicationListener<ApplicationReadyEvent>` (Spring Boot) for work after everything, including the web server, has started; `SmartInitializingSingleton` for work after all singletons exist; `CommandLineRunner`/`ApplicationRunner` for one-off startup tasks in Boot.

## Common mistakes

1. **Using an injected field in the constructor.** Field and setter injection happen after construction, so the field is `null`. Use constructor injection or `@PostConstruct`.
2. **Calling `@Transactional` or `@Cacheable` methods from `@PostConstruct` on the same bean.** No proxy exists yet and self-calls bypass proxies anyway. Call another bean, or use `ApplicationReadyEvent`.
3. **Expecting `@PreDestroy` on a prototype.** It never runs. Close the instance yourself or move the resource into a singleton.
4. **Starting threads in `@PostConstruct` with no stop.** The thread may consume work before other beans are ready and keep running during destruction. Use `SmartLifecycle` with a proper `stop(Runnable)`.
5. **A `BeanPostProcessor` declared in a non-static `@Bean` method, or injecting business beans.** Those beans are created too early and miss proxying. Make the method `static` and keep dependencies minimal.
6. **Assuming `@PreDestroy` runs on `kill -9` or a crash.** Destruction happens only when the context is closed — on normal exit, `SIGTERM`, or an explicit `close()`. A forcibly killed process runs nothing, so critical data must not depend on a destroy hook alone.
7. **Relying on init order between unrelated beans.** Without a dependency, creation order is not guaranteed. Express the dependency (inject it), or use `@DependsOn` when the relationship is not visible in code.

## Interview perspective

**"Walk me through the Spring bean lifecycle."** A strong answer lists the steps in order — instantiate, populate, Aware callbacks, BPP before-init (which runs `@PostConstruct`), `afterPropertiesSet`, init method, BPP after-init (proxy), ready, then `@PreDestroy`, `destroy`, destroy method at close — and adds that `SmartLifecycle` start and stop wrap the "ready" period. Mentioning that `@PostConstruct` is itself implemented by a post-processor is a signal of real understanding.

**"When is the AOP proxy created, and why does it matter?"** In `postProcessAfterInitialization`, after init callbacks. So init code runs on the raw object and transactional or cached methods called from `@PostConstruct` are not advised. The exception is circular references, where an early proxy may be created.

**"Does Spring call `@PreDestroy` for prototype beans?"** No: it does not track prototype instances, so the caller owns cleanup. Follow-ups often ask how to clean up: try-with-resources with an `AutoCloseable` prototype, `destroyBean`, or redesigning so the resource lives in a singleton.

**"How would you make bean A initialize before bean B?"** Inject A into B (the cleanest, as it expresses a real dependency), or annotate B with `@DependsOn("a")` when the dependency is indirect — for example, A sets up a database schema that B reads.

**"`@PostConstruct` vs `SmartLifecycle`?"** One-off setup of the bean vs ongoing work that should begin once the whole context is ready and stop in a phase before destruction.

## Practice

1. In the worked example, remove the `@PostConstruct` annotation and instead register `post` as the bean's init method. Predict where its line now prints relative to lines 4 and 6, and explain why using the order of init callbacks.
2. A `@Component` has an `@Autowired private Environment env;` field and reads `env.getProperty("app.mode")` in its constructor. Describe exactly what happens at startup and give two fixes.
3. Write a prototype bean that opens a temporary file in `@PostConstruct`. Write a caller that obtains five instances through `ObjectProvider` and guarantees every file is deleted, even when processing throws.
4. Design phases for three `SmartLifecycle` components: an HTTP server, a Kafka consumer that writes to the database, and a component that pre-opens database connections. Which starts first, which stops first, and why?

```quiz
Q: Inside a `@PostConstruct` method, the bean calls its own `@Transactional` method `seed()`. What happens?
- [ ] `seed()` runs inside a transaction, because `@PostConstruct` runs after the proxy is created
- [x] `seed()` runs without a transaction, because `@PostConstruct` runs on the raw object before the proxy exists
- [ ] Startup fails, because transactional methods cannot be called during initialization
- [ ] Spring defers the call until the proxy is ready
> `@PostConstruct` is invoked during `postProcessBeforeInitialization`, and AOP proxies are created later in `postProcessAfterInitialization`. The call goes straight to `this`, the unproxied object, so no transaction is started. Nothing fails or is deferred — it just silently runs without the advice.
```

```quiz
Q: A class implements `DisposableBean` and also has a `@PreDestroy` method and `@Bean(destroyMethod = "cleanup")`. In what order do they run when the context closes?
- [ ] `cleanup()`, then `destroy()`, then the `@PreDestroy` method
- [ ] Only the `@PreDestroy` method runs; the others are ignored
- [x] The `@PreDestroy` method, then `destroy()`, then `cleanup()`
- [ ] The order depends on method names
> Destruction mirrors initialization: annotation callbacks first, then the Spring interface, then the configured method. All three run (each once). Order never depends on names; only if two mechanisms point at the same method is it called a single time.
```

```quiz
Q: Why does Spring not call destroy callbacks on prototype-scoped beans?
- [ ] Prototype beans cannot declare `@PreDestroy` methods
- [ ] Prototypes are destroyed immediately after `@PostConstruct`
- [x] The container keeps no reference to prototype instances after handing them out, so it cannot destroy them
- [ ] Destroy callbacks run, but only when the garbage collector frees the instance
> Tracking every prototype would hold them all in memory and defeat garbage collection. Spring acts like `new`: it builds and configures the instance, then the caller owns it. The annotation compiles fine but is ignored, and garbage collection never triggers Spring callbacks.
```

```quiz
Q: Two `SmartLifecycle` beans have phases 0 and 100. In what order are they started and stopped?
- [x] Start 0 then 100; stop 100 then 0
- [ ] Start 0 then 100; stop 0 then 100
- [ ] Start 100 then 0; stop 0 then 100
- [ ] Both start and stop in bean-name order
> Lower phases start earlier and stop later, so shutdown is the mirror of startup. That lets low-phase infrastructure (connections) outlive the high-phase components (listeners, servers) that use it.
```

## Quick revision {#quick-revision}

- Creation order: **instantiate → populate (`@Autowired` fields/setters, `@Value`) → Aware → BPP before-init (includes `@PostConstruct`) → `afterPropertiesSet` → init method → BPP after-init (AOP proxy) → ready**.
- After all singletons: `SmartInitializingSingleton.afterSingletonsInstantiated` → `SmartLifecycle.start()` by ascending phase → `ContextRefreshedEvent`.
- Close: `ContextClosedEvent` → `SmartLifecycle.stop` by descending phase → `@PreDestroy` → `DisposableBean.destroy` → destroy method; dependents destroyed before dependencies.
- Field-injected dependencies are `null` in the constructor; constructor-injected ones are not.
- `@PostConstruct`/`@PreDestroy`: `jakarta.annotation` (Spring 6), no-arg, non-static, any visibility; exception in init fails startup.
- `InitializingBean`/`DisposableBean`: same role, couples class to Spring; fine for library code.
- `@Bean(initMethod, destroyMethod)` for third-party classes; `destroyMethod` defaults to `(inferred)` → public `close()`/`shutdown()`; `destroyMethod = ""` disables. `AutoCloseable` beans are closed automatically.
- BPP return value replaces the bean; proxies made after init; declare BPPs `static`; BPP dependencies miss processing.
- Prototypes: init yes, destroy never; caller owns cleanup (try-with-resources, `destroyBean`, or keep resources in singletons).
- `SmartLifecycle`: `isAutoStartup` true, default phase `Integer.MAX_VALUE`, `stop(Runnable)` for async stop, 30 s per phase default; plain `Lifecycle` needs explicit `start()`.

## Key takeaways {#key-takeaways}

- The lifecycle is a fixed sequence; knowing it tells you exactly where each piece of setup or teardown code is safe.
- Constructors assign and validate; `@PostConstruct` does one-off setup after injection; `SmartLifecycle` runs ongoing work between full startup and the start of destruction.
- `@PostConstruct` is executed by a `BeanPostProcessor`, and AOP proxies are added after initialization, so init code never goes through the bean's own proxy.
- Destruction happens only on an orderly context close, mirrors initialization order, and destroys dependents before their dependencies.
- Spring never destroys prototype beans; whoever obtains a prototype owns its cleanup.
