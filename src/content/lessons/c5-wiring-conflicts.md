---
summary: Most Spring startup failures come from a small set of wiring problems — two beans where one was expected, beans that need each other, or beans that must start in a particular order. You will learn what Spring is doing when each error appears, how to read it, and which fix addresses the design problem rather than hiding it.
difficulty: intermediate
minutes: 55
objectives:
  - Diagnose NoUniqueBeanDefinitionException and resolve it with @Primary, @Qualifier, collection injection or a design change
  - Explain why constructor-injection cycles cannot be resolved while setter and field cycles can, using the singleton early-reference cache
  - Explain what spring.main.allow-circular-references changed in Spring Boot 2.6 and choose a fix that removes the cycle
  - Implement @Lookup method injection to obtain a fresh prototype from a singleton, and compare it with ObjectProvider
  - Use @DependsOn to order initialization and destruction when beans share a hidden dependency
---

## Introduction

Spring's promise is that you declare what a class needs and the container supplies it. For that to work, every request must have exactly one sensible answer, and the container must be able to build the objects in some order. When either condition fails, the application does not start, and you get one of a handful of exceptions with long stack traces.

This lesson covers those failures and the tools around them:

- **Ambiguity.** A constructor asks for a `PaymentGateway` and the context holds two. Spring refuses to guess and throws `NoUniqueBeanDefinitionException`.
- **Cycles.** `OrderService` needs `InventoryService`, and `InventoryService` needs `OrderService`. With constructor injection there is no order in which both can be built.
- **The Boot 2.6 change.** Spring Boot 2.6 started rejecting cycles that earlier versions quietly tolerated, controlled by `spring.main.allow-circular-references`.
- **Scope mismatch.** A singleton needs a *new* prototype each time, but it was injected only once. `@Lookup` method injection fixes this.
- **Hidden ordering.** A bean must start after another bean it never references — a cache warmer that needs the database schema migrated first. `@DependsOn` states the order.

Each of these is a message from the container about your design. The goal is to understand the message well enough to fix the design, not just silence the error.

## Before you start

- **Dependency injection and candidate selection** — how Spring matches beans by type and how `@Qualifier` and `@Primary` work. See [[c5-di]] and [[c5-autowired-qualifier-primary]].
- **Bean scopes** — the difference between singleton and prototype. See [[c5-singleton-scope]] and [[c5-prototype-scope]].
- **The bean lifecycle** — instantiation, population, initialization. See [[c5-bean-lifecycle]] and [[c5-instantiate-populate]].
- **Proxies** — some fixes and some failures involve CGLIB subclasses. See [[c5-proxies]].

## The intuition

Picture a workshop assembling furniture from orders. Each order card says "needs: one drawer". If the stockroom has two different drawers and the card does not say which, the worker stops and asks — that is the ambiguity error. Spring could pick one, but a silent guess that charges the wrong payment provider is far worse than a startup failure.

Now picture two cards: the desk needs a finished cabinet, and the cabinet needs a finished desk. Neither can be completed first. The only way out is to relax "finished": build the desk's frame, let the cabinet attach to the frame, finish the cabinet, then finish the desk. That is what Spring does for setter and field injection. Constructor injection is the strict version — nothing exists until it is finished — so no relaxing is possible.

The analogy stops at one point: Spring never asks. It either finds exactly one answer and one build order, or it fails at startup with a description of the problem.

## NoUniqueBeanDefinitionException {#c5-multiple-candidates}

`NoUniqueBeanDefinitionException` is the error Spring throws when an injection point, or a `getBean(Class)` call, matches more than one bean and nothing tells Spring which one to use. Its sibling `NoSuchBeanDefinitionException` is the opposite case: zero matches. Both are thrown during startup for constructor and field injection, so the application never runs with a wrong or missing dependency.

### How it arises

```java title="Gateways.java"
public interface PaymentGateway {
    String charge(long cents);
}

@Component
class StripeGateway implements PaymentGateway {
    public String charge(long cents) { return "stripe:" + cents; }
}

@Component
class AdyenGateway implements PaymentGateway {
    public String charge(long cents) { return "adyen:" + cents; }
}

@Service
class CheckoutService {
    private final PaymentGateway gateway;

    CheckoutService(PaymentGateway gateway) {
        this.gateway = gateway;
    }
}
```

At startup Spring looks for beans assignable to `PaymentGateway` and finds `stripeGateway` and `adyenGateway`. With Spring Boot the failure analyzer prints a readable summary; the underlying exception message has this shape:

```text
No qualifying bean of type 'com.example.PaymentGateway' available:
expected single matching bean but found 2: adyenGateway,stripeGateway
```

The message tells you the type requested and the bean names found. Bean names default to the class name with a lower-case first letter. The fix depends on *why* there are two.

### The resolution order

When several beans match by type, Spring narrows the candidates in this order and stops at the first rule that leaves exactly one:

1. **`@Qualifier`** at the injection point keeps only beans with a matching qualifier (by default, the bean name).
2. **`@Primary`** — if exactly one candidate is marked primary, it wins.
3. **`@Fallback`** (Spring 6.2+) — candidates marked as fallbacks are removed if a non-fallback remains.
4. **Priority** — `@Priority` (from `jakarta.annotation`) on the bean class picks the highest priority.
5. **Name match** — if the parameter or field name equals a candidate's bean name, that bean is chosen.

If none of these leaves one, the exception is thrown. Each tool expresses something different:

```java title="Choosing a gateway"
@Component
@Primary
class StripeGateway implements PaymentGateway { /* ... */ }    // the usual choice

@Service
class RefundService {
    RefundService(@Qualifier("adyenGateway") PaymentGateway gateway) { /* ... */ }
}
```

**`@Primary`** says "this is the default everywhere unless someone asks otherwise". **`@Qualifier`** says "this particular consumer needs that particular bean". Use them together: a primary for the common case, qualifiers for the exceptions. A qualifier wins over a primary, so `RefundService` gets Adyen.

Name matching works only if parameter names are available at runtime. Spring Framework 6.1 removed the fallback that read names from debug information, so the code must be compiled with `-parameters`. Spring Boot's Maven and Gradle plugins set this, which is why name matching "works in Boot" and fails in some hand-built projects. Relying on a parameter name is fragile anyway — renaming a variable changes which bean you get — so prefer an explicit `@Qualifier`.

### When several beans are the point

Sometimes two implementations are not a conflict but the design: a notification service that sends through every channel, or a strategy chosen per request. Inject them all:

```java title="ChannelRouter.java"
@Service
class PaymentRouter {
    private final Map<String, PaymentGateway> byName;

    PaymentRouter(Map<String, PaymentGateway> byName) {
        this.byName = byName;   // {"adyenGateway" -> ..., "stripeGateway" -> ...}
    }

    String charge(String provider, long cents) {
        PaymentGateway g = byName.get(provider + "Gateway");
        if (g == null) throw new IllegalArgumentException("Unknown provider " + provider);
        return g.charge(cents);
    }
}
```

`List<PaymentGateway>` gets every matching bean, ordered by `@Order` or `Ordered` if present. `Map<String, PaymentGateway>` keys them by bean name. Collection injection never throws the uniqueness exception, and an empty collection is not injected — if there are zero matches, injection fails unless the dependency is optional. `ObjectProvider<PaymentGateway>` offers `getIfUnique()` and `orderedStream()` for code that wants to decide at runtime ([[c5-object-provider]]).

### Common sources of duplicates

Look for the cause before reaching for `@Primary`:

| Cause | Fix |
|---|---|
| A class is both `@Component` and returned from a `@Bean` method | Keep one registration |
| A library's auto-configuration and your own `@Bean` both define the type | Usually the auto-configuration backs off (`@ConditionalOnMissingBean`); check the bean type matches exactly |
| Two profiles active at once, each contributing an implementation | Fix the activation or the `@Profile` expressions ([[c5-active-profiles]]) |
| Test configuration adds a stub alongside the real bean | Use `@MockitoBean` or `@Primary` in test config, or exclude the real one |
| Injecting a broad type (`Object`, `DataSource` with two pools) | Inject the narrower type, or qualify |

`@Primary` on the "real" bean to silence a duplicate you did not intend leaves a dead bean in the context and hides the real issue.

## Circular Dependencies {#c5-circular-dependencies}

A **circular dependency** exists when following "needs" from one bean leads back to itself: A needs B and B needs A, or a longer loop such as A → B → C → A. Whether Spring can build such a group depends entirely on *how* the dependencies are injected.

### Why constructor cycles are impossible

With constructor injection, an object does not exist until its constructor returns, and its constructor cannot run until its arguments exist:

```java title="Cycle.java"
@Service
class OrderService {
    private final InventoryService inventory;
    OrderService(InventoryService inventory) { this.inventory = inventory; }
}

@Service
class InventoryService {
    private final OrderService orders;
    InventoryService(OrderService orders) { this.orders = orders; }
}
```

To create `OrderService`, Spring needs an `InventoryService`. To create that, it needs an `OrderService` — which is still being created. Spring tracks beans that are "currently in creation"; when it is asked for one of them again, it knows it has gone in a circle and throws `BeanCurrentlyInCreationException`:

```text
Error creating bean with name 'orderService': Requested bean is currently in creation:
Is there an unresolvable circular reference?
```

Spring Boot's failure analyzer adds a diagram of the cycle, beginning with "The dependencies of some of the beans in the application context form a cycle", listing each bean and the injection point that leads to the next. Read that diagram first; it names exactly which edges to cut.

This failure is not a Spring limitation. No language can construct two immutable objects that each hold a final reference to the other through their constructors. The error is the container reporting a real logical impossibility.

### How setter and field cycles are resolved

With setter or field injection, creation has two separate steps: **instantiate** (call a no-argument or dependency-free constructor) and **populate** (inject fields and call setters). Between the two, the object exists, even though it is incomplete. Spring uses this gap: after instantiating a singleton, it registers an **early reference** to it so that a bean being populated can receive the half-built object.

The program below is a toy container, not Spring, that shows both behaviours. "Constructor injection" is modelled by not publishing an early reference — exactly the situation Spring is in when the object cannot exist before its constructor finishes.

```java title="ToyCycles.java"
import java.util.*;
import java.util.function.*;

public class ToyCycles {
    static class A { B b; }
    static class B { A a; }

    // Beans whose creation has started but not finished.
    static final Set<String> inCreation = new LinkedHashSet<>();
    static final Map<String, Object> finished = new HashMap<>();
    // Half-built objects other beans may borrow (Spring's early references).
    static final Map<String, Object> early = new HashMap<>();
    static final Map<String, Function<ToyCycles, Object>> constructors = new HashMap<>();
    static boolean allowEarly;

    Object getBean(String name) {
        if (finished.containsKey(name)) return finished.get(name);
        if (allowEarly && early.containsKey(name)) {
            System.out.println("  " + name + " is still being built; handing out early reference");
            return early.get(name);
        }
        if (!inCreation.add(name)) {
            throw new IllegalStateException("Requested bean is currently in creation: "
                + name + " (path " + inCreation + " -> " + name + ")");
        }
        Object bean = constructors.get(name).apply(this);
        finished.put(name, bean);
        inCreation.remove(name);
        return bean;
    }

    static void reset(boolean early_) {
        inCreation.clear(); finished.clear(); early.clear(); allowEarly = early_;
    }

    public static void main(String[] args) {
        ToyCycles c = new ToyCycles();

        System.out.println("Constructor injection:");
        reset(false);
        // Each object needs the other *before* it can exist.
        constructors.put("a", f -> { A a = new A(); a.b = (B) f.getBean("b"); return a; });
        constructors.put("b", f -> { B b = new B(); b.a = (A) f.getBean("a"); return b; });
        try {
            c.getBean("a");
        } catch (IllegalStateException e) {
            System.out.println("  " + e.getMessage());
        }

        System.out.println("Setter injection:");
        reset(true);
        // Create the object first, publish it, then fill in its dependencies.
        constructors.put("a", f -> { A a = new A(); early.put("a", a);
                                     a.b = (B) f.getBean("b"); return a; });
        constructors.put("b", f -> { B b = new B(); early.put("b", b);
                                     b.a = (A) f.getBean("a"); return b; });
        A a = (A) c.getBean("a");
        System.out.println("  a.b.a == a? " + (a.b.a == a));
    }
}
```

```output
Constructor injection:
  Requested bean is currently in creation: a (path [a, b] -> a)
Setter injection:
  a is still being built; handing out early reference
  a.b.a == a? true
```

In the first run, `a` starts, asks for `b`, `b` starts and asks for `a`. `a` is in the in-creation set with no early reference, so the toy fails with the path. In the second run, `a` publishes itself as soon as it is instantiated. When `b` asks for `a`, it receives that early object, finishes, and returns to `a`, which then finishes too. The final check shows the loop is closed: `b` holds the same `a` that the container returned.

### Spring's three caches

Real Spring keeps three maps in `DefaultSingletonBeanRegistry`:

| Cache | Holds |
|---|---|
| `singletonObjects` | Fully initialized singletons — the normal lookup |
| `earlySingletonObjects` | Early references already handed out to someone |
| `singletonFactories` | For each singleton in creation, a factory that can produce its early reference on demand |

The third map exists because of proxies. If `a` will eventually be wrapped in a transactional or AOP proxy, `b` must receive the proxy, not the raw object — otherwise calls from `b` would skip the transaction. The factory calls `getEarlyBeanReference` on every `SmartInstantiationAwareBeanPostProcessor`, which lets the AOP infrastructure create the proxy early. Post-processors that wrap beans later and do not support early references — `@Async` is the classic case — produce this error instead:

```text
Bean with name 'a' has been injected into other beans [b] in its raw version as part of
a circular reference, but has eventually been wrapped.
```

That message means `b` holds an object that is not the final bean, and Spring refuses to continue in an inconsistent state.

```mermaid title="Resolving a field-injection cycle with an early reference"
sequenceDiagram
  participant C as Container
  participant A as bean a
  participant B as bean b
  C->>A: instantiate a
  C->>C: register early-reference factory for a
  C->>A: populate a, needs b
  C->>B: instantiate b
  C->>B: populate b, needs a
  C->>C: a is in creation: use early reference
  C-->>B: inject early a
  C->>B: initialize b
  C-->>A: inject b
  C->>A: initialize a
```

### Cycles that are never resolved

Spring can bridge a cycle only through singleton early references. A cycle in which any constructor is part of the loop, or one involving **prototype** beans, always fails: a prototype is created fresh for each request, so there is no single half-built instance to share. Lazily initialized beans can delay a cycle failure until first use, which is worse.

### Fixing a cycle

A cycle usually means two classes share a responsibility that belongs in neither. Fixes, from best to most tactical:

1. **Extract the shared part.** If `OrderService` and `InventoryService` both need "reserve stock for order", move that logic to a third class that both depend on. The graph becomes a tree.
2. **Invert one edge with an event.** `OrderService` publishes `OrderPlaced`; `InventoryService` listens. Neither holds a reference to the other ([[c5-application-events]]).
3. **Pass the value, not the service.** If B only needs a piece of data from A, pass it as a method argument.
4. **Defer one lookup.** Inject `ObjectProvider<OrderService>` or mark the parameter `@Lazy`. With `@Lazy`, Spring injects a proxy and resolves the real bean on first method call, so construction succeeds. This keeps the cycle, but makes it explicit at the injection point.

Switching from constructor to field injection "to make the cycle go away" is the fix to avoid: the cycle remains, the objects become mutable, and a test can now create either class without its dependency.

## allow-circular-references (Boot 2.6+) {#c5-allow-circular-references}

`spring.main.allow-circular-references` is a Spring Boot property that controls whether the container may resolve circular references through early singleton references. Since **Spring Boot 2.6** its default is `false`, so any cycle — including setter and field cycles that Spring Framework can technically resolve — fails startup.

### What changed and why

Before Boot 2.6, the field-injection cycle in the previous section started fine. Spring Framework itself still allows such cycles by default; `AbstractAutowireCapableBeanFactory.setAllowCircularReferences(true)` is the framework default. Boot 2.6 changed the setting it applies to the factory. The reasons given by the Boot team were that cycles are a design smell, that they depend on half-initialized objects (a bean receiving an early reference must not call it during its own initialization, since the other bean may not have run its `@PostConstruct` yet), and that the early-reference machinery interacts badly with some proxies, as the `@Async` error showed.

After upgrading to 2.6 or later, an application with a hidden field-injection cycle fails with the cycle diagram described earlier, followed by a hint:

```text
Relying upon circular references is discouraged and they are prohibited by default.
Update your application to remove the dependency cycle between beans. As a last resort,
it may be possible to break the cycle automatically by setting
spring.main.allow-circular-references to true.
```

### Turning it back on

```yaml title="application.yml"
spring:
  main:
    allow-circular-references: true
```

or programmatically with `SpringApplication.setAllowCircularReferences(true)`. This restores the pre-2.6 behaviour for setter and field cycles. It cannot fix constructor cycles — those were never resolvable — and it applies to the whole context, so new cycles anywhere will be accepted silently.

The sensible use is as a **temporary bridge during an upgrade**: enable it so the upgraded application runs, record each cycle the failure analysis reported, and remove them one at a time with the fixes from the previous section, turning the property off at the end. Leaving it permanently on means accepting that some beans may observe others half-initialized.

> [!TIP] Find cycles before they reach production
> Constructor injection everywhere makes every cycle a startup failure in development, where it is cheap to fix. Architecture tests (for example ArchUnit's slice cycle checks) can catch package-level cycles even earlier, in the build.

## @Lookup Method Injection {#c5-lookup-method}

`@Lookup` marks a method whose body Spring replaces: each call returns a bean from the container instead of running your code. It solves a specific problem — a long-lived singleton that needs a **new instance of a prototype bean every time**, not the single instance it received at construction.

### The problem it solves

```java title="ScopeMismatch.java"
@Component
@Scope("prototype")
class ReportBuilder {
    private final List<String> lines = new ArrayList<>();
    void add(String line) { lines.add(line); }
    String build() { return String.join("\n", lines); }
}

@Service
class ReportService {
    private final ReportBuilder builder;          // injected once

    ReportService(ReportBuilder builder) {
        this.builder = builder;
    }

    String monthly() {
        builder.add("monthly");                     // shared between all calls
        return builder.build();
    }
}
```

`ReportBuilder` is prototype-scoped because it holds per-report state. But `ReportService` is a singleton, created once, and its constructor is called once, so it receives one `ReportBuilder` and keeps it for the life of the application. The second call to `monthly()` returns two lines, the third three, and concurrent calls corrupt each other's reports. The prototype scope has no effect, because the singleton asked only once. This is the **scope mismatch** problem.

### The @Lookup solution

```java title="ReportService.java"
@Service
abstract class ReportService {

    @Lookup
    protected abstract ReportBuilder newBuilder();

    String monthly() {
        ReportBuilder builder = newBuilder();     // a fresh prototype on every call
        builder.add("monthly");
        return builder.build();
    }
}
```

Spring sees `@Lookup` and, instead of instantiating `ReportService` directly, generates a CGLIB subclass at runtime that overrides `newBuilder()` to call `beanFactory.getBean(ReportBuilder.class)`. The class can be abstract, as here, because Spring never instantiates it directly; a concrete method with a placeholder body (`return null;`) also works and is overridden the same way. `@Lookup("reportBuilder")` looks up by bean name instead of by return type. Arguments passed to the method are forwarded to `getBean(name, args)`, so they reach the prototype's constructor.

The rules follow from how it works:

- The class and the method must not be `final` and the method not `private`, because CGLIB overrides them in a subclass.
- It works only for beans Spring instantiates from the class: component-scanned classes or beans registered by class (for example with `context.register(...)`). A bean returned from a `@Bean` method is created by your `new`, so Spring has no chance to substitute the subclass and the lookup method is not overridden.
- Each call really goes to the container, so if the target is a singleton you get the same instance back — `@Lookup` does not change scopes, it repeats the request.

### Alternatives

| Approach | How it looks | Notes |
|---|---|---|
| `@Lookup` | Abstract method, overridden by CGLIB | No Spring type in the business method; class must be subclassable |
| `ObjectProvider<ReportBuilder>` | `provider.getObject()` in the method | Explicit, works with `@Bean` methods and constructor injection; usually the modern choice ([[c5-object-provider]]) |
| `jakarta.inject.Provider<ReportBuilder>` | `provider.get()` | Same idea, standard API |
| Scoped proxy | `@Scope(value = "prototype", proxyMode = TARGET_CLASS)` | Every *method call* hits a new instance, which breaks stateful builders; better for request/session scopes ([[c5-scoped-proxies]]) |
| Plain factory | `new ReportBuilder()` | Best when the builder needs no Spring dependencies |

`ObjectProvider` is the common choice in new code because it is visible in the constructor and easy to fake in a test. `@Lookup` remains useful where you want the class to have no dependency on Spring APIs in its signature.

## @DependsOn {#c5-depends-on}

`@DependsOn` declares that a bean must be initialized after one or more other beans, named explicitly, even though it does not inject them. Spring also uses the declaration in reverse at shutdown: a bean is destroyed **before** the beans it depends on.

### When ordering needs stating

Spring already orders beans correctly when one injects another: a dependency is always fully initialized before it is injected. The problem is a **hidden dependency** — a side effect one bean relies on without holding a reference:

- A cache warmer queries tables that a schema-migration bean creates.
- A bean registers itself with a static registry that another bean sets up.
- A bean starts a background thread that uses a connection pool configured elsewhere.

Spring cannot see these relationships, so it may create the beans in any order. Usually the order happens to work, and then a refactoring or a classpath change reorders scanning and it breaks.

```java title="CacheWarmer.java"
@Component
@DependsOn("schemaMigrator")
class CacheWarmer {
    private final JdbcTemplate jdbc;

    CacheWarmer(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @PostConstruct
    void warm() {
        // the products table exists, because schemaMigrator has already initialized
        jdbc.queryForList("select id from products");
    }
}
```

`@DependsOn` takes bean **names**, so it can go on a `@Component` class or a `@Bean` method, and accepts several names. Before creating `cacheWarmer`, Spring fully creates and initializes `schemaMigrator` (and everything it needs). At shutdown, `cacheWarmer`'s destroy callbacks run first, then `schemaMigrator`'s, so a bean never outlives what it relied on.

Spring Boot itself uses this mechanism: when Flyway or Liquibase is on the classpath, Boot makes beans such as `EntityManagerFactory` and `JdbcTemplate` depend on the migration bean, which is why database migrations run before JPA validates the schema.

### Limits

- Names are strings, so a rename breaks it — Spring fails at startup with `NoSuchBeanDefinitionException` for the missing name, which at least is loud.
- `@DependsOn` cycles (`a` depends on `b`, `b` depends on `a`) are detected and fail with "Circular depends-on relationship".
- On a lazy bean it does nothing until that bean is first requested; it does not force anything to be eager.
- It orders **creation**, not readiness of things the bean starts asynchronously. If `schemaMigrator` kicked off migrations on another thread, `@DependsOn` would not wait for them.

If the dependency is real, prefer making it visible by injecting it: a constructor parameter `SchemaMigrator migrator` gives the same ordering, with a compile-time reference and no string. `@DependsOn` is for the cases where there is genuinely nothing to call. For ordering things that start and stop — servers, consumers, schedulers — `SmartLifecycle` phases are the better tool ([[c5-smart-lifecycle]]).

## How it works internally

All of these features live in the same place: `DefaultListableBeanFactory` resolving a dependency and `AbstractBeanFactory.doGetBean` creating a bean.

When a constructor parameter or field needs a bean, the factory calls `resolveDependency`. That collects every bean definition whose type matches (`findAutowireCandidates`), then applies the narrowing rules — qualifiers during matching, then `determineAutowireCandidate` for primary, fallback, priority and name. If the declared type is a `List`, `Map`, array or `ObjectProvider`, the factory builds that container instead of picking one. More than one remaining candidate gives `NoUniqueBeanDefinitionException`.

When `doGetBean` is asked for a singleton, it first checks the three caches. If the bean is absent, it processes the definition's `dependsOn` names — calling `getBean` for each and recording the relationship for shutdown — then marks the bean as in creation and calls `createBean`. That instantiates the object (constructor resolution, possibly creating constructor arguments recursively), adds a singleton factory for early references if `allowCircularReferences` is true, populates properties, and initializes. A second request for a bean marked in creation either finds an early reference or throws `BeanCurrentlyInCreationException`.

`@Lookup` is handled earlier: during instantiation, `AutowiredAnnotationBeanPostProcessor` records lookup methods as method overrides on the bean definition, and the instantiation strategy (`CglibSubclassingInstantiationStrategy`) sees the overrides and creates a CGLIB subclass whose intercepted methods call `getBean`.

## Worked example: untangling an order system

A team upgrades from Boot 2.5 to Boot 3 and the application no longer starts. The failure analysis shows:

```text
┌─────┐
|  orderService (field private com.shop.InventoryService com.shop.OrderService.inventory)
↑     ↓
|  inventoryService (field private com.shop.OrderService com.shop.InventoryService.orders)
└─────┘
```

Looking at the code, `OrderService.place()` calls `inventory.reserve(items)`, and `InventoryService.restock()` calls `orders.releaseBackorders(sku)` to complete orders waiting for stock. The services each know about the other's job.

**Step 1 — Stabilise.** Set `spring.main.allow-circular-references=true` so the upgraded build runs and tests can pass; record the cycle as a ticket.

**Step 2 — Find the shared responsibility.** "Release backorders when stock arrives" is a reaction to an inventory event; it does not need `InventoryService` to call into orders. Make it an event:

```java title="After the change"
record StockReplenished(String sku, int quantity) {}

@Service
class InventoryService {
    private final ApplicationEventPublisher events;

    InventoryService(ApplicationEventPublisher events) {
        this.events = events;
    }

    void restock(String sku, int quantity) {
        // update stock levels...
        events.publishEvent(new StockReplenished(sku, quantity));
    }
}

@Service
class OrderService {
    private final InventoryService inventory;

    OrderService(InventoryService inventory) {
        this.inventory = inventory;
    }

    @EventListener
    void on(StockReplenished e) {
        // release backorders for e.sku()
    }
}
```

**Step 3 — Switch to constructor injection** so any new cycle fails immediately, and remove the property.

Now the graph is `OrderService → InventoryService → ApplicationEventPublisher`, with no loop. As a bonus, `InventoryService` can be unit-tested without an `OrderService`, and other listeners (a notification service, analytics) can react to `StockReplenished` without touching inventory code. Events in Spring are synchronous by default, so behaviour and transactions stay the same as the direct call ([[c5-events-resources]]).

The Spring code in this lesson was not run here (no Spring runtime was available); the exception texts follow Spring Framework 6 and Spring Boot 3 and may differ slightly between versions. `ToyCycles` was compiled and run on Java 21.

## In real systems

Ambiguity errors appear most often when adding a library: a second `ObjectMapper`, `DataSource` or `RestClient.Builder` defined by your configuration next to Boot's. Boot's auto-configurations are guarded by `@ConditionalOnMissingBean`, so defining your own usually replaces the default — unless your bean has a different type or name than the condition checks, in which case both exist. Applications with several data sources mark one `@Primary` and qualify the others, because many auto-configurations inject the single `DataSource` without a qualifier.

Teams that use constructor injection and Boot 2.6+ defaults see cycles at development time and remove them, usually by extracting a class or introducing events. `@Lookup` is rare in modern codebases; `ObjectProvider` has largely replaced it. `@DependsOn` appears in infrastructure code — migrations, embedded servers in tests, legacy static registries — and is a hint to look for a design where the dependency can be injected.

## Trade-offs and alternatives

Strict wiring — failing on ambiguity and on cycles — costs a little convenience and buys reliability: every startup that succeeds has an unambiguous, acyclic graph, and no bean sees another half-initialized. Turning the strictness off with `allow-circular-references` or blanket `@Primary` makes errors disappear without making the design better.

For choosing among beans, `@Qualifier` is explicit and local; `@Primary` is global and convenient; collection injection is right when multiplicity is the design. For scope mismatch, `ObjectProvider` is explicit and testable, `@Lookup` keeps Spring out of method signatures, and scoped proxies suit web scopes. For ordering, injection is better than `@DependsOn`, and `SmartLifecycle` is better for start/stop ordering.

## Common mistakes

- **Adding `@Primary` to hide an accidental duplicate.** Find why there are two beans; often one registration is a mistake.
- **Relying on parameter names to pick beans.** Breaks without `-parameters` in Spring 6.1+, and on renames. Use `@Qualifier`.
- **Switching to field injection to dodge a constructor cycle.** The cycle stays, and since Boot 2.6 it fails anyway. Remove the cycle.
- **Calling an injected bean from `@PostConstruct` inside a cycle.** With early references, the other bean may not be initialized yet. Another reason to remove cycles.
- **Leaving `allow-circular-references=true` forever.** New cycles slip in unnoticed. Treat it as an upgrade bridge.
- **Injecting a prototype into a singleton and expecting fresh instances.** It is injected once. Use `ObjectProvider` or `@Lookup`.
- **Putting `@Lookup` in a class created by a `@Bean` method.** The override is never applied and the method returns whatever its body returns. Use component scanning or `ObjectProvider`.
- **Using `@DependsOn` where an injection would do, or expecting it to wait for asynchronous work.** It orders creation only.

## Interview perspective

**"What is `NoUniqueBeanDefinitionException` and how do you fix it?"** Two or more beans match a type at a single-valued injection point. Strong answers list the resolution order (qualifier, primary, priority, name), suggest checking *why* there are duplicates, and mention collection injection when multiple beans are intentional.

**"How does Spring resolve circular dependencies?"** For singletons with setter or field injection, through early references held in a three-level cache, with `getEarlyBeanReference` letting proxies be created early. Constructor and prototype cycles cannot be resolved. A follow-up is often "what changed in Boot 2.6?" — the default for `spring.main.allow-circular-references` became `false`.

**"Why is a cycle a design problem?"** Each class depends on the other's internals, neither can be tested or reused alone, and an early reference exposes a half-initialized object. The fix is extracting a shared component or using events.

**"How do you get a new prototype from a singleton each time?"** `ObjectProvider.getObject()`, `@Lookup`, `Provider.get()`, or a scoped proxy — and know why plain injection does not work.

**"When would you use `@DependsOn`?"** For a hidden initialization dependency with no reference, and note that it reverses at shutdown.

## Practice

1. Modify `ToyCycles` to model a three-bean loop `a → b → c → a` with constructor injection and confirm the path printed. Then make only `c` publish an early reference: does the loop resolve? Explain why Spring's rule (early references only for beans already instantiated) gives the same answer.
2. A context has `primaryDs` (`@Primary`) and `reportingDs`, both `DataSource`. Predict which bean each injection receives: `DataSource ds`, `@Qualifier("reportingDs") DataSource ds`, `List<DataSource> all`, `DataSource reportingDs` (compiled with `-parameters`).
3. Rewrite the `@Lookup`-based `ReportService` with `ObjectProvider<ReportBuilder>` and write a plain unit test (no Spring) that supplies fake builders.
4. A cache warmer intermittently fails with "table not found" after a dependency upgrade. List two ways to fix the ordering and say which you prefer and why.

```quiz
Q: Two beans implement `Notifier`: `emailNotifier` is `@Primary`, and `smsNotifier` is not. A constructor parameter is `@Qualifier("smsNotifier") Notifier n`. Which bean is injected?
- [ ] `emailNotifier`, because `@Primary` overrides qualifiers
- [x] `smsNotifier`, because a qualifier at the injection point narrows the candidates first
- [ ] Neither; startup fails with `NoUniqueBeanDefinitionException`
- [ ] Both, wrapped in a composite
> Qualifiers are applied while candidates are matched, so only `smsNotifier` remains before `@Primary` is even considered. `@Primary` is a default for unqualified injection points, not an override. With one candidate left there is nothing ambiguous.
```

```quiz
Q: Why can Spring resolve a field-injection cycle between two singletons but not a constructor-injection cycle?
- [ ] Field injection uses reflection, which bypasses the cycle check
- [ ] Constructor injection creates prototypes, which cannot be cached
- [x] With fields, each object can be instantiated first and shared as an early reference before its fields are filled; with constructors, neither object exists until the other does
- [ ] Spring sorts field dependencies alphabetically to avoid cycles
> Early references require an existing object. A field-injected bean is instantiated and then populated, so a half-built instance can be handed out in between. A constructor-injected bean cannot exist before its constructor receives its arguments, so the loop has no starting point. Reflection and scope are unrelated to the distinction.
```

```quiz
Q: After upgrading to Spring Boot 3, an app with a field-injection cycle fails to start. Setting `spring.main.allow-circular-references=true` makes it start. What is the best next step?
- [ ] Keep the property; it restores standard Spring behaviour with no downside
- [ ] Convert all beans to field injection so the property is not needed
- [x] Use the property temporarily, then remove the cycle (extract a shared class or use events) and turn the property off
- [ ] Mark one of the beans `@Primary`
> The property bridges the upgrade but accepts that beans may see each other half-initialized, and it lets new cycles in silently. Field injection keeps the cycle, and `@Primary` addresses ambiguity, not cycles. Removing the cycle fixes the design.
```

## Quick revision {#quick-revision}

- `NoUniqueBeanDefinitionException`: >1 candidate at a single-valued point; message "expected single matching bean but found N: names". Zero = `NoSuchBeanDefinitionException`.
- Narrowing order: `@Qualifier` → `@Primary` → `@Fallback` (6.2+) → `@Priority` → parameter/field name (needs `-parameters` since Spring 6.1).
- Multiple beans by design: `List<T>` (respects `@Order`), `Map<String, T>` (bean names), `ObjectProvider<T>`.
- Constructor cycles and prototype cycles: always `BeanCurrentlyInCreationException`.
- Setter/field singleton cycles: resolved by early references — `singletonObjects`, `earlySingletonObjects`, `singletonFactories`; `getEarlyBeanReference` creates early proxies. `@Async` can fail with "injected ... in its raw version".
- Fix cycles: extract shared class > events > pass data > `@Lazy`/`ObjectProvider`. Never "switch to field injection".
- Boot 2.6+: `spring.main.allow-circular-references=false` by default; `true` restores setter/field resolution only; use as a temporary bridge.
- `@Lookup`: CGLIB overrides method to call `getBean` each time; fixes prototype-in-singleton; class/method not final or private; not for `@Bean`-method beans. Modern alternative: `ObjectProvider`.
- `@DependsOn("name")`: init after named beans, destroy before them; strings; cycles detected; orders creation only. Prefer real injection or `SmartLifecycle`.

## Key takeaways {#key-takeaways}

- Spring fails at startup rather than guess or build an inconsistent graph; each wiring error names the design problem.
- Resolve intended alternatives with `@Primary` plus `@Qualifier`, and intended multiplicity with collection injection; investigate accidental duplicates.
- Constructor cycles are logically impossible; setter and field cycles work only through half-initialized early references, which Boot 2.6+ rejects by default.
- Break cycles by extracting the shared responsibility or replacing one call with an event, then keep constructor injection so new cycles fail fast.
- A singleton gets an injected prototype once; use `ObjectProvider` or `@Lookup` when it needs a new one per use.
- `@DependsOn` states a hidden initialization order and reverses it at shutdown; prefer an explicit dependency whenever one exists.
