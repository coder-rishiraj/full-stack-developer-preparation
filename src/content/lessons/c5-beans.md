---
summary: A bean is an object that the Spring container creates, wires and manages. You will learn how classes become beans, how beans are named, what each scope means for how many instances exist and how long they live, why singleton beans must be thread-safe, and how FactoryBean and @Lazy change when and how beans are created.
difficulty: intermediate
minutes: 60
objectives:
  - Explain what makes an object a Spring bean and choose between stereotype annotations and @Bean methods
  - Predict a bean's name from its declaration and resolve name collisions and aliases
  - Compare singleton, prototype, request, session and application scopes and choose the right one
  - Diagnose thread-safety bugs in singleton beans and scope mismatches between beans
  - Use FactoryBean and @Lazy, explaining what each changes about bean creation
---

## Introduction

In a Spring application, most important objects — controllers, services, repositories, the connection pool, the JSON mapper — are not created with `new` by your code. They are created by the **Spring IoC container** (the `ApplicationContext`), which also hands them to each other and shuts them down at the end. An object the container creates and manages this way is called a **bean**.

That definition sounds bureaucratic, but it buys a lot. Because the container creates the objects, it can decide **how many** of each exist (one shared `OrderService`, or a new `ShoppingCart` per user), **wire** them together through dependency injection ([[c5-di]]), wrap them in **proxies** that add transactions or security, and run **lifecycle callbacks** such as opening a pool at startup and closing it at shutdown.

The two most important properties of a bean are its **name** — how the container identifies it — and its **scope** — how many instances exist and how long each lives. Most Spring bugs that are not plain logic errors come from getting one of these wrong: a bean missing because it was never registered, two beans fighting over one name, or a shared singleton holding one user's data while another user's request reads it.

Not every object should be a bean. Entities such as `Order`, DTOs and value objects are created per operation with `new`, by Jackson, or by JPA. Beans are the long-lived *machinery* of the application.

## Before you start

- **Dependency injection** — beans receive other beans through constructors. See [[c5-di]].
- **The ApplicationContext** — the container that holds the beans. See [[c5-applicationcontext]].
- **Thread safety** — singleton beans are shared across request threads, so you need to know what a race condition is. See [[c3-thread-safety]] and [[c3-race-conditions]].
- **Annotations** — see [[c1-annotations]].

## The intuition

Think of the container as a workshop's tool store. Some tools are **shared**: there is one drill press, and everyone uses it (singleton). Some are **consumables**: every request for sandpaper gets a fresh sheet, and the store forgets about it once handed out (prototype). Some are **checked out per job** or **per worker** and returned afterwards (request and session scopes). Every tool has a **label** on its shelf (the bean name), and the store keeps a **catalogue card** describing each one (the bean definition).

The analogy stops at one point: a shared drill press is used by one person at a time, but a singleton bean is used by *many threads at the same moment*. That is why shared beans must not keep per-user state.

## How objects become beans

A container works in two phases. First it collects **bean definitions** — metadata saying which class to instantiate, its scope, whether it is lazy, which init and destroy methods to call. Then, during context refresh, it instantiates the beans from those definitions. There are three main ways to contribute definitions:

1. **Component scanning**: annotate a class with `@Component` (or a specialisation such as `@Service`), and Spring finds it by scanning packages. In Spring Boot, scanning starts from the package of the `@SpringBootApplication` class. See [[c5-component-scanning]].
2. **`@Bean` methods** in a `@Configuration` class: you write the construction code yourself, which is essential for third-party classes you cannot annotate. See [[c5-bean-methods]].
3. **XML** or programmatic registration, mostly in older code ([[c5-xml-configuration]]).

```java title="AppConfig.java"
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AppConfig {
    @Bean
    ObjectMapper objectMapper() {
        // Third-party class: we cannot put @Component on it, so we build it here.
        return new ObjectMapper().disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }
}
```

Both routes end in the same place: a `BeanDefinition` in the container's registry. Conditional annotations such as `@Profile` and `@ConditionalOnProperty` decide whether a definition is registered at all ([[c5-profiles]], [[c5-conditional-beans]]).

## Stereotype annotations {#c5-stereotypes}

A **stereotype annotation** marks a class as a bean candidate for component scanning and, at the same time, says what *role* the class plays. Spring defines one generic stereotype and three specialisations:

| Annotation | Role | Extra behaviour |
|---|---|---|
| `@Component` | Any Spring-managed component | None; the base stereotype |
| `@Service` | Business logic, use cases | None today; documents intent |
| `@Repository` | Data access (DAO) | Eligible for persistence exception translation |
| `@Controller` | Web MVC controller | Detected by Spring MVC as a request handler |

`@Service`, `@Repository` and `@Controller` are each meta-annotated with `@Component`. That is why scanning finds them: the scanner looks for `@Component` directly or as a meta-annotation. The same trick gives you `@RestController` (`@Controller` plus `@ResponseBody`) and `@Configuration`, which is itself a `@Component`.

```java title="Layers.java"
@RestController
class OrderController {
    private final OrderService orders;
    OrderController(OrderService orders) { this.orders = orders; }
}

@Service
class OrderService {
    private final OrderRepository repository;
    OrderService(OrderRepository repository) { this.repository = repository; }
}

@Repository
class JdbcOrderRepository implements OrderRepository { /* uses JdbcTemplate */ }
```

Why have several names if they mostly do the same thing? Three reasons.

**Behaviour where it exists.** `@Repository` classes are picked up by `PersistenceExceptionTranslationPostProcessor` (registered automatically in Spring Boot when JPA is present), which wraps them in a proxy that converts technology-specific exceptions — for example a Hibernate exception — into Spring's `DataAccessException` hierarchy, so callers do not depend on the persistence library. `@Controller` classes are scanned by Spring MVC for `@RequestMapping` methods.

**Targeting.** Aspects, filters and architecture tests can select by stereotype: "every `@Service` method is transactional", "no `@Controller` may depend on a `@Repository` directly".

**Readability.** A reader knows a class's layer at a glance.

Spring Data JPA repository *interfaces* (`interface OrderRepository extends JpaRepository<Order, Long>`) need no annotation at all; Spring Data creates the implementation bean and applies exception translation itself. Putting `@Repository` on such an interface is harmless but redundant.

Choosing between a stereotype and a `@Bean` method is simple: use a stereotype for your own classes, a `@Bean` method for third-party classes, or when construction needs logic (choose an implementation from configuration, call builder methods). More on semantics in [[c5-stereotype-semantics]].

> [!MISTAKE] The bean that never appears
> A class annotated `@Service` outside the scanned packages is silently ignored, and the first class that needs it fails with `NoSuchBeanDefinitionException`. In Spring Boot, keep the `@SpringBootApplication` class in the root package so every other package is beneath it.

## Bean names and aliases {#c5-bean-names-aliases}

Every bean has at least one **name**, unique within its container. Names matter less than types in day-to-day injection, but they decide qualifier matching, error messages, overrides and `getBean("...")` lookups.

**Default names.** For a scanned component, Spring's `AnnotationBeanNameGenerator` takes the simple class name and lowercases the first letter: `OrderService` becomes `orderService`. It uses the JavaBeans rule (`Introspector.decapitalize`), so if the *first two* letters are uppercase the name is unchanged: `URLShortener` stays `URLShortener`. For a `@Bean` method, the default name is the **method name**: `objectMapper()` gives `objectMapper`.

**Explicit names.** `@Service("orders")` or `@Component("orders")` sets the name. `@Bean("primaryDataSource")` or `@Bean(name = "primaryDataSource")` does the same for methods.

**Aliases.** A bean can have extra names. With `@Bean({"dataSource", "mainDataSource"})`, the first entry is the name and the rest are aliases; both refer to the same instance. Aliases help when different modules expect different names for one shared bean. XML has `<alias name="dataSource" alias="mainDataSource"/>`, and `@AliasFor` is unrelated (it links annotation attributes).

```java title="DataConfig.java"
@Configuration
class DataConfig {
    @Bean({"dataSource", "mainDataSource"})
    DataSource dataSource() { /* ... */ return null; }

    @Bean
    JdbcTemplate reportingJdbc(@Qualifier("mainDataSource") DataSource ds) {
        return new JdbcTemplate(ds);   // the alias resolves to the same bean
    }
}
```

**Collisions.** Two definitions with the same name are a problem, and how it shows depends on where they come from. Two *scanned* classes with the same default name in different packages (`com.shop.billing.Validator` and `com.shop.orders.Validator`) fail with `ConflictingBeanDefinitionException`; give one an explicit name. A `@Bean` definition whose name matches an existing definition is a **bean definition override**. Plain Spring Framework allows overriding by default (the later definition wins), but **Spring Boot disables it since 2.1** and fails with `BeanDefinitionOverrideException`, because silently replacing a bean is a frequent source of confusing bugs. `spring.main.allow-bean-definition-overriding=true` re-enables it; use it only knowingly.

Names are identifiers, not types: two beans of the same type with different names are two separate beans, and injecting by type then needs a qualifier ([[c5-autowired-qualifier-primary]]).

## Singleton scope and thread safety {#c5-singleton-scope}

The **singleton scope** is the default: the container creates **one instance per bean definition** and returns that same instance to every injection point and every `getBean` call.

This is not the same as the Gang of Four Singleton pattern. The pattern means one instance per class per JVM (enforced by a private constructor and a static field). Spring's singleton is one instance **per bean definition per container**. Two `@Bean` methods returning `new PriceFormatter()` produce two separate singleton beans of the same class; two separate `ApplicationContext`s each have their own instance; and a test can still call `new PriceFormatter()` freely.

Singletons are created **eagerly** during context refresh by default. That costs startup time but means configuration errors — a missing dependency, a bad URL that fails in a constructor — surface when the application starts, not on the first user request.

The program below models the difference between a shared singleton and a fresh-per-request prototype with a tiny registry. It is plain Java, so it runs without Spring.

```java title="Main.java"
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

class ShoppingCart {
    private static int created = 0;
    private final int id = ++created;
    int id() { return id; }
}

class PriceFormatter {
    private static int created = 0;
    private final int id = ++created;
    int id() { return id; }
}

/** Two registration styles, mirroring Spring's singleton and prototype scopes. */
class Registry {
    private final Map<Class<?>, Supplier<?>> recipes = new HashMap<>();
    private final Map<Class<?>, Object> cache = new HashMap<>();
    private final Map<Class<?>, Boolean> isSingleton = new HashMap<>();

    <T> void singleton(Class<T> type, Supplier<T> recipe) {
        recipes.put(type, recipe);
        isSingleton.put(type, true);
    }

    <T> void prototype(Class<T> type, Supplier<T> recipe) {
        recipes.put(type, recipe);
        isSingleton.put(type, false);
    }

    <T> T get(Class<T> type) {
        if (isSingleton.get(type)) {
            return type.cast(cache.computeIfAbsent(type, t -> recipes.get(t).get()));
        }
        return type.cast(recipes.get(type).get());
    }
}

public class Main {
    public static void main(String[] args) {
        Registry registry = new Registry();
        registry.singleton(PriceFormatter.class, PriceFormatter::new);
        registry.prototype(ShoppingCart.class, ShoppingCart::new);

        for (int i = 0; i < 3; i++) {
            System.out.println("formatter #" + registry.get(PriceFormatter.class).id()
                    + ", cart #" + registry.get(ShoppingCart.class).id());
        }
    }
}
```

```output
formatter #1, cart #1
formatter #1, cart #2
formatter #1, cart #3
```

Spring keeps singletons in a map in much the same way (inside `DefaultSingletonBeanRegistry`), while prototypes are built from their definition on every request.

### Why singletons must be thread-safe

A web server handles requests on many threads at once (a Tomcat pool has 200 by default). Every one of those threads calls methods on the *same* `OrderService` instance. The container does not synchronise anything for you. So a singleton bean must be **thread-safe**, and the simplest way is to make it **stateless**: no mutable fields, only `final` references to other thread-safe beans, with all per-request data in local variables and method parameters (local variables live on each thread's own stack).

Here is the classic bug:

```java title="DiscountService.java (broken)"
@Service
public class DiscountService {
    private String currentCustomer;          // shared by every thread

    public int discountFor(String customer, int cents) {
        currentCustomer = customer;
        int percent = loyaltyPercent();       // reads the field
        return cents * percent / 100;
    }

    private int loyaltyPercent() {
        return "gold-member".equals(currentCustomer) ? 20 : 0;
    }
}
```

Two requests running at the same time can interleave like this:

| Time | Thread A (customer `gold-member`) | Thread B (customer `guest`) | `currentCustomer` |
|---|---|---|---|
| t1 | `currentCustomer = "gold-member"` | | `gold-member` |
| t2 | | `currentCustomer = "guest"` | `guest` |
| t3 | `loyaltyPercent()` reads `guest` → 0% | | `guest` |
| t4 | | `loyaltyPercent()` reads `guest` → 0% | `guest` |

The gold member silently loses their discount. Whether this happens depends on thread scheduling, so it passes every single-user test and fails intermittently under load — the worst kind of bug. The fix is to pass the value as a parameter (`loyaltyPercent(customer)`), removing the shared state entirely.

When a singleton genuinely needs shared mutable state — a counter, an in-memory cache — use thread-safe types: `AtomicLong`, `ConcurrentHashMap`, or a proper cache library, and see [[c3-synchronization]]. Do not store `HttpServletRequest` data, the current user or a non-thread-safe helper such as `SimpleDateFormat` in a singleton field; use method parameters, `DateTimeFormatter` (immutable), a request-scoped bean, or [[c3-threadlocal]] (with care to clear it).

> [!IMPORTANT] Default to stateless
> Treat every singleton bean as if a thousand threads call it at once, because in production they do. Fields should be `final` references to other beans or immutable configuration values.

## Prototype scope {#c5-prototype-scope}

A **prototype** bean gets a **new instance every time it is requested** from the container — each `getBean` call and each injection point. Declare it with `@Scope("prototype")` or `@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)`:

```java title="CsvImportJob.java"
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
public class CsvImportJob {
    private final List<String> errors = new ArrayList<>();   // per-job state is fine here
    private int rowsImported;
    // ...
}
```

Use prototype for objects that hold **state for one unit of work** but still benefit from injection: a job, a builder, a stateful parser that is not thread-safe. Prototypes are created lazily (on request), not at startup.

Two behaviours surprise people.

**The container does not manage a prototype's end of life.** After handing a prototype out, Spring keeps no reference to it. Initialisation callbacks (`@PostConstruct`) run, but **destruction callbacks (`@PreDestroy`) are not called**. If a prototype holds a resource such as a file handle, the code that obtained it must close it. Once unreferenced, the instance is garbage-collected like any object — not "immediately", but whenever the garbage collector runs. See [[c5-prototype-destroy]].

**A prototype injected into a singleton is created once.** Injection happens when the singleton is created, and the singleton is created only once, so it holds the same "prototype" instance forever:

```java
@Service
class ImportService {
    private final CsvImportJob job;               // one instance, shared by all calls
    ImportService(CsvImportJob job) { this.job = job; }
}
```

Every call to `ImportService` now shares one job's error list across threads — the scope has been silently defeated. The fixes all move the lookup to call time: inject `ObjectProvider<CsvImportJob>` and call `getObject()` per import ([[c5-object-provider]]); use a scoped proxy with `@Scope(value = "prototype", proxyMode = ScopedProxyMode.TARGET_CLASS)`, which creates a new target on *every method call* — usually not what you want for a stateful job ([[c5-scoped-proxies]]); or use `@Lookup` method injection ([[c5-lookup-method]]). `ObjectProvider` is usually the clearest.

## Request, session and application scopes {#c5-web-scopes}

In a web application (a web-aware `ApplicationContext`, such as any Spring MVC application), three more scopes tie a bean's lifetime to web concepts:

| Scope | One instance per | Typical use |
|---|---|---|
| `request` | HTTP request | Per-request context: correlation id, request timing, resolved tenant |
| `session` | HTTP session | Per-user data that outlives one request: wizard state, recently viewed items |
| `application` | `ServletContext` | App-wide values tied to the web application |
| `websocket` | WebSocket session | State of one WebSocket connection |

Spring provides shortcut annotations `@RequestScope`, `@SessionScope` and `@ApplicationScope`.

```java title="RequestContext.java"
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component
@RequestScope
public class RequestContext {
    private String correlationId;
    public String getCorrelationId() { return correlationId; }
    public void setCorrelationId(String id) { this.correlationId = id; }
}
```

A filter sets the correlation id at the start of each request; any service further down can read it, and each request sees only its own instance. When the request ends, the instance is discarded and its destruction callbacks run (unlike prototypes, Spring does manage the end of these scopes).

### The scope mismatch and scoped proxies

There is an obvious problem: `OrderService` is a singleton created at startup, when no HTTP request exists. How can it receive a request-scoped bean? The answer is a **scoped proxy**. Instead of the real `RequestContext`, Spring injects a proxy object (a generated subclass). Each time you call a method on it, the proxy looks up the instance belonging to the *current* request — Spring tracks the current request with a thread-bound holder — and forwards the call.

```mermaid title="A singleton calling a request-scoped bean through a proxy"
sequenceDiagram
  participant S as OrderService (singleton)
  participant P as RequestContext proxy
  participant R as Current request's scope
  participant T as RequestContext for this request
  S->>P: getCorrelationId()
  P->>R: find instance for current request
  R-->>P: instance (created on first use)
  P->>T: getCorrelationId()
  T-->>S: "abc-123"
```

`@RequestScope`, `@SessionScope` and `@ApplicationScope` already set `proxyMode = ScopedProxyMode.TARGET_CLASS`, so injecting them into singletons works out of the box. With plain `@Scope("request")` you must add `proxyMode` yourself; otherwise startup fails because the scope is not active when the singleton is created. Calling a request-scoped proxy outside a request — in a `@Scheduled` job or a thread you started yourself — throws `IllegalStateException` with a message about no thread-bound request being found, because there is no current request to resolve against. More in [[c5-scoped-proxies]].

### Application scope versus singleton

They sound alike. A singleton is per `ApplicationContext`; an application-scoped bean is per `ServletContext` and is also stored as a `ServletContext` attribute, so it is visible to non-Spring servlet code. A web application can have several Spring contexts sharing one `ServletContext` (a classic root context plus a `DispatcherServlet` context, see [[c5-web-application-context]]); they share application-scoped beans but each has its own singletons. In a typical Spring Boot application with one context the practical difference is small.

> [!WARNING] Session scope and scaling
> Session-scoped beans live in the HTTP session, which by default is in the memory of one server. With several instances behind a load balancer, you need sticky sessions or a shared session store (for example Spring Session with Redis), and the beans must be `Serializable`. Many teams avoid server-side session state in APIs for this reason.

## FactoryBean {#c5-factorybean}

A **`FactoryBean<T>`** is a bean whose job is to *produce another object*. You register the factory, and the container exposes the factory's product under the factory's name. It is a hook for objects whose creation is too complex for a constructor or simple `@Bean` method, especially in reusable libraries.

```java title="FactoryBean.java (simplified)"
public interface FactoryBean<T> {
    T getObject() throws Exception;       // the product
    Class<?> getObjectType();             // lets the container match by type before creating
    default boolean isSingleton() { return true; }   // cache the product?
}
```

An example: a factory that builds a configured HTTP client.

```java title="HttpClientFactoryBean.java"
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.FactoryBean;
import org.springframework.stereotype.Component;

@Component("httpClient")
public class HttpClientFactoryBean implements FactoryBean<HttpClient> {
    @Override
    public HttpClient getObject() {
        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    @Override
    public Class<?> getObjectType() { return HttpClient.class; }
}
```

Anything that injects `HttpClient` receives the built client, not the factory. Because `isSingleton()` returns `true`, the container calls `getObject()` once and caches the result. If it returned `false`, `getObject()` would be called for each request.

To get the **factory itself**, prefix the name with an ampersand: `context.getBean("&httpClient")` returns the `HttpClientFactoryBean`, while `context.getBean("httpClient")` returns the `HttpClient`.

`getObjectType()` matters more than it looks. The container uses it to answer "which beans are of type `HttpClient`?" *without* creating anything. If it returns `null`, type-based injection of the product may not find the bean.

Do not confuse `FactoryBean` with `BeanFactory`: `BeanFactory` is the container interface itself ([[c5-beanfactory-vs-context]]), while a `FactoryBean` is one bean inside it. In application code a `@Bean` method is almost always simpler and does the same job. `FactoryBean` shows up mainly in frameworks: Spring Data's repository factories, `LocalContainerEntityManagerFactoryBean` for JPA, and `ProxyFactoryBean` in Spring AOP.

## `@Lazy` initialization {#c5-lazy-beans}

By default, singleton beans are created **eagerly** while the context starts. **`@Lazy`** defers a bean's creation until it is first needed.

```java title="PdfRenderer.java"
@Component
@Lazy
public class PdfRenderer {
    public PdfRenderer() {
        // Loads fonts and templates: slow, and many deployments never render PDFs.
    }
}
```

`@Lazy` can be placed in three places with different effects.

**On a bean** (its class or `@Bean` method): the bean is not created during startup; it is created the first time something requests it. On a `@Configuration` class, it applies to all of that class's `@Bean` methods.

**At an injection point** (`MyService(@Lazy PdfRenderer renderer)`): Spring injects a **lazy-resolution proxy** instead of the real bean. The target is resolved and, if lazy, created on the first method call. This is the important detail behind a common pitfall: if a lazy bean is injected *without* `@Lazy` at the injection point into an eager singleton, the eager bean's creation forces the lazy bean to be created immediately, and `@Lazy` on the bean achieves nothing.

**Globally**: Spring Boot's `spring.main.lazy-initialization=true` makes every bean lazy. It can cut startup time considerably, which is attractive for development and some serverless setups.

The trade-off is when errors appear. An eager context fails at startup if a bean cannot be built; a lazy one fails at the first request that touches the bean, possibly hours after deployment and in front of a user. Lazy beans also make the first request slower, and a health check may report "up" before the application can actually serve. Use `@Lazy` selectively: expensive, rarely used beans, or breaking an unavoidable startup-order issue, rather than as a global default in production. `@Lazy` at an injection point can also break a circular dependency, but refactoring the cycle is usually the better fix ([[c5-circular-dependencies]]).

## How it works internally

At startup, `refresh()` on the `ApplicationContext` runs roughly this sequence ([[c5-context-refresh-close]], [[c5-container-internals]]):

1. Bean definitions are loaded: scanning, `@Configuration` classes and `@Bean` methods are processed into `BeanDefinition`s, keyed by name, with aliases recorded separately.
2. `BeanFactoryPostProcessor`s may modify the definitions (resolving `${...}` placeholders, for example).
3. `BeanPostProcessor`s are registered; they will later wrap beans in proxies.
4. Every non-lazy singleton is created: instantiate, inject dependencies, run initialisation callbacks, apply post-processors, then store in the singleton cache.

On each later `getBean` or injection, the container checks the definition's scope. Singleton: return from the cache. Prototype: run the creation steps again. Request or session: ask the registered `Scope` implementation, which stores instances in the current request or session. A `FactoryBean` adds one step: after obtaining the factory, call `getObject()` (and cache the product if it is a singleton).

```mermaid title="What getBean does for each scope"
flowchart TB
  A["getBean(name)"] --> B["Resolve alias to canonical name"]
  B --> C{"Scope of definition?"}
  C -->|"singleton"| D{"In singleton cache?"}
  D -->|"yes"| R["Return cached instance"]
  D -->|"no"| N["Create, inject, initialise, cache"]
  C -->|"prototype"| P["Create, inject, initialise; do not cache"]
  C -->|"request / session"| S["Ask Scope for current request or session instance"]
  N --> F{"Is it a FactoryBean and name lacks '&'?"}
  R --> F
  P --> F
  S --> F
  F -->|"yes"| G["Return getObject() product"]
  F -->|"no"| H["Return the bean"]
```

## In real systems

Almost every bean in a production Spring Boot application is a **stateless singleton**: controllers, services, repositories, clients, mappers. Shared infrastructure — `DataSource`, `ObjectMapper`, `RestClient.Builder`, `Clock` — is defined once, often by auto-configuration, and injected everywhere. Prototype beans are rare and mostly found in batch or job-processing code. Request scope appears for request context (tenant, correlation id), although many teams prefer passing context explicitly or using framework support such as MDC for logging. Session scope is common in server-rendered applications and rare in stateless REST APIs. `@Lazy` is used surgically for heavy beans, and global lazy initialisation is mostly a development-time setting.

## Trade-offs and alternatives

Container-managed beans give consistent wiring, lifecycle management, and a place for cross-cutting behaviour such as transactions. The costs: startup work, runtime rather than compile-time wiring errors, and scope rules that can bite (stateful singletons, prototype-in-singleton, session state across instances).

| Scope | Instances | Destroy callbacks | State allowed | Main risk |
|---|---|---|---|---|
| Singleton | One per definition per container | Yes | Only thread-safe | Race conditions on mutable fields |
| Prototype | One per request to the container | No | Yes, per instance | Frozen when injected into a singleton; leaked resources |
| Request | One per HTTP request | Yes | Yes | Used outside a request thread |
| Session | One per HTTP session | Yes | Yes | Memory use; multi-instance deployments |
| Application | One per `ServletContext` | Yes | Only thread-safe | Confused with singleton |

## Common mistakes

**Storing per-request data in singleton fields.** The race shown above. Keep request data in parameters and local variables.

**Assuming Spring singleton means JVM singleton.** Two `@Bean` methods of the same class, or two contexts, give two instances.

**Expecting `@PreDestroy` on prototypes.** It does not run; release resources yourself.

**Injecting a prototype or request bean directly into a singleton without a proxy or provider.** One instance is frozen in, or startup fails.

**Name collisions between same-named classes in different packages.** Give one an explicit bean name.

**Marking a bean `@Lazy` and wondering why it is still created at startup.** An eager bean depends on it without `@Lazy` at the injection point.

**Making every class a bean.** Entities, DTOs and value objects should be plain objects.

## Interview perspective

**"What is a Spring bean?"** An object instantiated, assembled and managed by the IoC container, described by a bean definition with a name, class, scope and lifecycle callbacks. Contrast with ordinary objects created with `new`.

**"`@Component` versus `@Bean`?"** `@Component` (and stereotypes) on your own classes, found by scanning; `@Bean` methods for third-party classes or construction logic. Both produce bean definitions.

**"Is a singleton bean thread-safe?"** Not automatically. Spring only guarantees one shared instance; thread safety is the developer's responsibility, normally achieved by statelessness.

**"What happens when you inject a prototype into a singleton?"** It is injected once, so the singleton always uses the same instance. Fix with `ObjectProvider`, `@Lookup` or a scoped proxy. A strong answer explains *why*: injection happens only when the singleton is created.

**Follow-ups:** what `&` does with a `FactoryBean`; why request-scoped beans need a proxy; how Spring Boot treats duplicate bean names (fails since 2.1); the downside of global lazy initialisation.

> [!INTERVIEW] Precise wording wins
> Say "one instance per bean definition per ApplicationContext", not "one instance per JVM". Interviewers use this distinction to separate memorised answers from understanding.

## Practice

1. Add a `request` scope to the `Registry` program: keep a `Map` per "request id", and show that two calls within one request share an instance while different requests do not.
2. Rewrite the broken `DiscountService` so it is thread-safe without using `synchronized`. Explain why your version cannot race.
3. Predict the bean names for `@Service class PaymentGateway`, `@Component class SQLRunner`, `@Bean ObjectMapper jsonMapper()` and `@Bean({"cache", "localCache"}) Cache build()`.
4. A singleton `ReportService` injects a prototype `ReportBuilder` that accumulates rows. Users report seeing each other's rows. Explain the cause and give two fixes.
5. Write a `FactoryBean` that produces a `java.time.Clock` (system clock in production). Explain what `getBean("&clock")` returns.

```quiz
Q: Two `@Bean` methods in the same configuration class both return `new PriceFormatter()`, with default singleton scope. How many `PriceFormatter` instances does the container hold?
- [ ] One, because singleton means one instance per class
- [x] Two, because singleton means one instance per bean definition
- [ ] None until first use, because @Bean methods are lazy
- [ ] It fails at startup because singletons must be unique by type
> Spring's singleton scope is per bean definition per container, not per class. Each `@Bean` method is its own definition, so there are two beans (and injecting `PriceFormatter` by type would then need a qualifier). Singletons are created eagerly at startup unless marked lazy.
```

```quiz
Q: A singleton service has a field `private CsvImportJob job;` injected through its constructor, and `CsvImportJob` is prototype-scoped. What happens when ten requests call the service concurrently?
- [ ] Each request gets its own job because the bean is prototype-scoped
- [x] All requests share the single job instance injected when the singleton was created
- [ ] Spring throws an exception because prototypes cannot be injected into singletons
- [ ] Spring creates a new job on each method call automatically
> Injection happens once, when the singleton is built, so the prototype scope only applied to that one creation. To get a new job per call, look it up at call time with `ObjectProvider.getObject()`, `@Lookup`, or a scoped proxy.
```

```quiz
Q: A `FactoryBean<HttpClient>` is registered under the name `httpClient`. What does `context.getBean("&httpClient")` return?
- [ ] The `HttpClient` product
- [x] The factory bean object itself
- [ ] A new `HttpClient` every time
- [ ] `null`, because `&` is not valid in bean names
> The `&` prefix asks for the factory rather than its product. Without the prefix, `getBean("httpClient")` returns the product from `getObject()`, cached if `isSingleton()` is true.
```

```quiz
Q: Why can a `@RequestScope` bean be injected into a singleton controller without errors?
- [ ] Because the controller is recreated for every request
- [ ] Because request-scoped beans are actually singletons
- [x] Because Spring injects a proxy that finds the current request's instance on each method call
- [ ] Because injection is delayed until the first request arrives
> `@RequestScope` uses `proxyMode = TARGET_CLASS`, so the singleton receives a proxy created at startup. Each call is routed to the instance stored for the request on the current thread. The controller is still a singleton created once.
```

## Quick revision {#quick-revision}

- Bean = object created, wired and managed by the IoC container; described by a `BeanDefinition` (class, scope, lazy, callbacks).
- Register via stereotypes + component scanning (own classes) or `@Bean` methods (third-party, construction logic).
- Stereotypes: `@Component` base; `@Service` (intent); `@Repository` (exception translation to `DataAccessException`); `@Controller` (MVC handlers); all meta-annotated with `@Component`.
- Names: class name with first letter lowercased (`URLShortener` stays as is); `@Bean` → method name; explicit `@Service("x")`; `@Bean({"name","alias"})`. Boot 2.1+ forbids overriding by default.
- Singleton (default): one per definition per container, eager; must be thread-safe → keep stateless.
- Prototype: new per request to container; no `@PreDestroy`; frozen when injected into a singleton → `ObjectProvider`, `@Lookup`, scoped proxy.
- Web scopes: request, session, application (per `ServletContext`), websocket; `@RequestScope` etc. include a `TARGET_CLASS` proxy; outside a request → `IllegalStateException`.
- `FactoryBean<T>`: bean name returns `getObject()` product; `&name` returns the factory; `getObjectType` enables type matching.
- `@Lazy`: on bean defers creation; at injection point injects a lazy proxy; Boot `spring.main.lazy-initialization`; errors move from startup to first use.

## Key takeaways {#key-takeaways}

- A bean is an object whose creation, wiring and lifecycle belong to the Spring container; entities and DTOs are not beans.
- Use stereotypes for your own classes and `@Bean` methods for third-party classes; `@Repository` and `@Controller` carry real behaviour.
- Bean names come from the class or method name unless set; Spring Boot rejects duplicate names rather than silently overriding.
- Singleton is the default and means one instance per definition per container, shared by all threads, so singleton beans must be stateless or thread-safe.
- Narrower scopes (prototype, request, session) injected into a singleton need a provider or proxy, because injection happens only once.
- `FactoryBean` and `@Lazy` change how and when a bean is created; use them deliberately, since laziness moves failures from startup to runtime.
