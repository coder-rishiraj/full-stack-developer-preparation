---
summary: Dependency injection means an object is handed its collaborators instead of creating or looking them up. You will learn why that makes code testable and swappable, the three ways Spring injects (constructor, setter, field), how Spring chooses between several candidate beans, and how to express optional or lazily resolved dependencies.
difficulty: intermediate
minutes: 60
objectives:
  - Explain what dependency injection is and why it makes classes easier to test and change
  - Compare constructor, setter and field injection and justify constructor injection as the default
  - Resolve ambiguous dependencies with @Qualifier, @Primary and name matching, and debug the resulting startup errors
  - Choose between @Autowired, @Inject and @Resource, knowing how each resolves a bean
  - Implement optional and lazily resolved dependencies with Optional, @Nullable and ObjectProvider
---

## Introduction

Imagine an `OrderService` that needs to save orders and charge customers. The most direct way to write it is to let the service build what it needs:

```java title="OrderService.java (tightly coupled)"
public class OrderService {
    private final OrderRepository orders = new JdbcOrderRepository("jdbc:postgresql://prod-db/shop");
    private final PaymentClient payments = new StripePaymentClient(System.getenv("STRIPE_KEY"));
    // ...
}
```

This compiles and works, but the class has quietly taken on three jobs that are not its business. It decides **which implementation** of each collaborator to use, it knows **how to configure** each one (URLs, keys), and it controls **when they are created**. The consequences show up quickly. A unit test of `OrderService` now talks to a real database and a real payment provider. Switching from JDBC to JPA means editing `OrderService`, even though order logic has not changed. Two services that each `new` their own repository end up with two connection pools.

**Dependency injection (DI)** fixes this by turning the relationship around: the class *declares* what it needs, and something outside it *supplies* those objects. A **dependency** is any object a class uses to do its work (a repository, a client, a clock). **Injecting** it means passing it in — through a constructor, a setter or directly into a field — rather than the class creating it with `new` or fetching it from a global registry.

```java title="OrderService.java (injected)"
public class OrderService {
    private final OrderRepository orders;
    private final PaymentClient payments;

    public OrderService(OrderRepository orders, PaymentClient payments) {
        this.orders = orders;
        this.payments = payments;
    }
}
```

`OrderService` now depends only on two interfaces. Who builds the real objects, and which classes they are, is decided elsewhere. In a Spring application that "elsewhere" is the **IoC container** (the `ApplicationContext`), which creates every managed object — called a **bean** — and wires beans together. DI is the everyday face of Spring: almost every Spring class you write is a bean that receives other beans.

## Before you start

- **Interfaces in Java** — DI is most useful when a class depends on an interface, so the implementation can vary. See [[c1-interfaces]].
- **Annotations** — Spring reads annotations such as `@Service` and `@Autowired` at runtime. See [[c1-annotations]].
- **Inversion of control** — the broader principle that the framework, not your code, controls object creation. See [[c5-ioc]] and [[c5-ioc-vs-di]].
- **The ApplicationContext** — the container that holds beans. See [[c5-applicationcontext]]. How beans are declared (`@Component`, `@Bean`) and how long they live is covered in [[c5-beans]].

## The intuition

Think of a restaurant kitchen. A chef who must also farm vegetables, butcher meat and fix the oven before cooking is slow and hard to replace. A real kitchen gives the chef ingredients and equipment that someone else sourced; the chef's job is cooking. If the supplier changes, the chef does not change. To train a new chef, you can hand them practice ingredients.

`OrderService` is the chef. The container is the supply chain. The test is the practice kitchen where you hand in fakes.

The analogy breaks in one place: a chef can still walk to the market if a delivery is missing. A class written for constructor injection *cannot* run without its dependencies — and that is deliberate. Missing dependencies are detected before the object exists, not halfway through a request.

## DI without a framework

DI is a design pattern first and a Spring feature second. The program below wires everything by hand in `main`, which is called the **composition root**: the single place that knows the concrete classes.

```java title="Main.java"
import java.util.ArrayList;
import java.util.List;

interface OrderRepository {
    void save(String order);
    List<String> findAll();
}

interface PaymentClient {
    boolean charge(String customer, int cents);
}

class InMemoryOrderRepository implements OrderRepository {
    private final List<String> orders = new ArrayList<>();
    public void save(String order) { orders.add(order); }
    public List<String> findAll() { return List.copyOf(orders); }
}

class FakePaymentClient implements PaymentClient {
    public boolean charge(String customer, int cents) {
        // Pretend cards are declined above 100 euros.
        return cents <= 10_000;
    }
}

class OrderService {
    private final OrderRepository orders;
    private final PaymentClient payments;

    OrderService(OrderRepository orders, PaymentClient payments) {
        this.orders = orders;
        this.payments = payments;
    }

    String place(String customer, int cents) {
        if (!payments.charge(customer, cents)) {
            return "declined: " + customer;
        }
        orders.save(customer + ":" + cents);
        return "placed: " + customer;
    }

    int count() { return orders.findAll().size(); }
}

public class Main {
    public static void main(String[] args) {
        // The "composition root": the only place that knows the concrete classes.
        OrderRepository repo = new InMemoryOrderRepository();
        PaymentClient payments = new FakePaymentClient();
        OrderService service = new OrderService(repo, payments);

        System.out.println(service.place("ana", 2_500));
        System.out.println(service.place("ben", 25_000));
        System.out.println("orders stored: " + service.count());
    }
}
```

```output
placed: ana
declined: ben
orders stored: 1
```

Nothing in `OrderService` changed to make it run against an in-memory list and a fake payment client — exactly what a unit test needs. In production, the composition root would pass a JDBC repository and a real client instead. Manual wiring like this is perfectly fine for a small program. It stops scaling when there are hundreds of classes, when some objects must be shared, and when objects need lifecycle handling (open a pool at startup, close it at shutdown). That bookkeeping is what a container automates.

## How a container injects: a toy version

To demystify Spring, here is a 30-line container that does the core of constructor injection: to build a class, find its constructor, build each parameter type first (recursively), then call the constructor. It also caches one instance per class, which is what Spring's default **singleton** scope does.

```java title="Main.java"
import java.lang.reflect.Constructor;
import java.util.HashMap;
import java.util.Map;

class Clock {
    String now() { return "2026-01-01T10:00"; }
}

class AuditLog {
    private final Clock clock;
    AuditLog(Clock clock) { this.clock = clock; }
    void record(String event) { System.out.println(clock.now() + " " + event); }
}

class UserService {
    private final AuditLog audit;
    UserService(AuditLog audit) { this.audit = audit; }
    void register(String name) { audit.record("registered " + name); }
}

/** A toy container: constructor injection by type, one instance per class. */
class TinyContainer {
    private final Map<Class<?>, Object> singletons = new HashMap<>();

    <T> T get(Class<T> type) {
        Object existing = singletons.get(type);
        if (existing != null) {
            return type.cast(existing);
        }
        try {
            Constructor<?> ctor = type.getDeclaredConstructors()[0];
            Class<?>[] paramTypes = ctor.getParameterTypes();
            Object[] args = new Object[paramTypes.length];
            for (int i = 0; i < paramTypes.length; i++) {
                args[i] = get(paramTypes[i]);   // resolve dependencies first
            }
            System.out.println("creating " + type.getSimpleName());
            T instance = type.cast(ctor.newInstance(args));
            singletons.put(type, instance);
            return instance;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("cannot create " + type, e);
        }
    }
}

public class Main {
    public static void main(String[] args) {
        TinyContainer container = new TinyContainer();
        UserService users = container.get(UserService.class);
        users.register("ana");
        AuditLog again = container.get(AuditLog.class);
        System.out.println("same AuditLog? " + (again == container.get(AuditLog.class)));
    }
}
```

```output
creating Clock
creating AuditLog
creating UserService
2026-01-01T10:00 registered ana
same AuditLog? true
```

The output shows the graph being built **bottom-up**: `UserService` was requested first, but `Clock` was created first because nothing can be constructed before its constructor arguments exist. Spring does the same, with far more machinery: it works from **bean definitions** (metadata about each bean collected from `@Component` scanning and `@Bean` methods), matches by type *and* by qualifiers, handles interfaces with several implementations, applies scopes, and wraps beans in proxies for transactions. The toy also has no cycle detection — if `A` needed `B` and `B` needed `A`, it would recurse forever, whereas Spring detects the cycle and fails with a clear error ([[c5-circular-dependencies]]).

In Spring itself, the work is split between the bean factory, which resolves constructor arguments while instantiating, and `AutowiredAnnotationBeanPostProcessor`, which finds `@Autowired`, `@Value` and `@Inject` annotations on constructors, fields and methods and injects into them. The lifecycle around this — instantiate, populate properties, initialise — is covered in [[c5-bean-lifecycle]].

```mermaid title="Spring wiring OrderService at startup"
sequenceDiagram
  participant C as ApplicationContext
  participant R as OrderRepository bean
  participant P as PaymentClient bean
  participant S as OrderService
  C->>C: read bean definitions
  C->>R: create repository
  C->>P: create payment client
  C->>S: new OrderService(repository, client)
  Note over S: fully initialised, then cached as singleton
```

## Constructor injection {#c5-constructor-injection}

**Constructor injection** supplies a bean's required dependencies as constructor parameters. It is the style the Spring team recommends for mandatory dependencies, and the one you should reach for by default.

```java title="OrderService.java"
import org.springframework.stereotype.Service;

@Service
public class OrderService {
    private final OrderRepository orders;
    private final PaymentClient payments;

    public OrderService(OrderRepository orders, PaymentClient payments) {
        this.orders = orders;
        this.payments = payments;
    }
}
```

There is no `@Autowired` here, and none is needed. **Since Spring 4.3, a class with a single constructor has that constructor used for autowiring automatically.** When Spring creates the `OrderService` bean it looks at the constructor's parameter types, finds one bean assignable to `OrderRepository` and one to `PaymentClient`, and calls the constructor with them.

When a class has **several constructors**, Spring needs to be told which to use. Mark one with `@Autowired`. If none is marked, Spring falls back to a no-argument constructor if there is one; if there is not, startup fails because Spring cannot instantiate the class. In practice, a bean class should have one constructor.

### Why it is the default

**Required dependencies are guaranteed.** A Java object cannot exist until its constructor returns, so an `OrderService` without a repository is impossible to construct. If no `OrderRepository` bean exists, the context fails at startup with `NoSuchBeanDefinitionException` (wrapped in an `UnsatisfiedDependencyException` naming the parameter), rather than failing later with a `NullPointerException` in the middle of a customer's request.

**Fields can be `final`.** Final fields are assigned exactly once, so the dependencies cannot be swapped or nulled later, and the Java Memory Model guarantees that other threads see final fields correctly initialised once construction completes. Singleton beans are shared by many request threads, so this matters ([[c1-immutability]]).

**Tests need no Spring.** A unit test calls the constructor with fakes or mocks: `new OrderService(new InMemoryOrderRepository(), fakePayments)`. The compiler then tells you if the test forgets a dependency. See [[c5-plain-unit-constructor]].

**Design smells become visible.** A constructor with nine parameters is uncomfortable to read, which is useful: it tells you the class has too many responsibilities. Field injection hides the same problem behind nine one-line annotations.

**Cycles fail fast.** If `A`'s constructor needs `B` and `B`'s constructor needs `A`, neither can be built first. Spring reports `BeanCurrentlyInCreationException` at startup. That is a design problem to fix (extract a third class, or use events), not something to work around. See [[c5-circular-dependencies]].

### Lombok and records

Many Spring codebases generate the constructor with Lombok's `@RequiredArgsConstructor`, which creates a constructor for every `final` field. The result is identical to writing it by hand. One caution: Lombok does not copy `@Qualifier` from a field onto the constructor parameter unless the project's `lombok.config` lists it under `lombok.copyableAnnotations`, so qualified dependencies can silently resolve differently than you expect.

### `@Bean` methods use the same mechanism

For classes you do not own (a third-party client, for example), you declare a bean with a `@Bean` method in a `@Configuration` class. Its parameters are resolved exactly like constructor parameters:

```java title="PaymentConfig.java"
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PaymentConfig {
    @Bean
    PaymentClient paymentClient(HttpClientSettings settings) {
        return new StripePaymentClient(settings.baseUrl(), settings.apiKey());
    }
}
```

Spring finds an `HttpClientSettings` bean, calls the method, and registers the returned object as a bean named `paymentClient`. See [[c5-bean-methods]].

> [!TIP] Rule of thumb
> Required collaborators go in the constructor, in `final` fields, with no `@Autowired`. Reach for the other styles only for a specific reason.

## Setter injection {#c5-setter-injection}

**Setter injection** supplies a dependency by calling a method on an already-constructed object. Spring first instantiates the bean (with a no-argument constructor or one with fewer parameters), then calls each `@Autowired` method with the resolved beans.

```java title="ReportService.java"
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class ReportService {
    private final ReportRepository reports;
    private ReportCache cache = ReportCache.NONE;   // sensible default

    public ReportService(ReportRepository reports) {
        this.reports = reports;
    }

    @Autowired(required = false)
    public void setCache(ReportCache cache) {
        this.cache = cache;
    }
}
```

Here the repository is required, so it is a constructor parameter. The cache is genuinely optional: the service works without it, just more slowly. With `required = false`, Spring calls `setCache` only if a `ReportCache` bean exists; otherwise the method is not called and the default stays in place.

Setter injection is the right tool in a few situations:

- **Optional dependencies with a default**, as above.
- **Reconfigurable dependencies**, where something (for example a management endpoint) may legitimately replace the collaborator after startup. This is rare; most beans should be immutable.
- **Framework callbacks and legacy code**, such as JavaBeans-style classes configured in older XML (`<property name="cache" ref="..."/>`), or classes that need a no-arg constructor for another tool.

Note that `@Autowired` works on *any* method, not only ones named `setXxx`; a method `void init(A a, B b)` annotated with `@Autowired` is called with both beans. Such methods are called after the constructor and after field injection, before initialisation callbacks such as `@PostConstruct`.

The costs follow from the mechanism. The field cannot be `final`, so the dependency could be changed or set to `null` later. Between construction and the setter call the object exists in a half-configured state; this is invisible when Spring creates the object, but a unit test that forgets to call the setter gets an object that fails at first use. For required dependencies, that is a strictly worse deal than constructor injection.

## Field injection {#c5-field-injection}

**Field injection** puts `@Autowired` directly on a field. Spring instantiates the object, then uses reflection to assign the field, bypassing any constructor or setter.

```java title="InvoiceService.java"
@Service
public class InvoiceService {
    @Autowired
    private InvoiceRepository invoices;

    @Autowired
    private TaxCalculator taxes;

    public Invoice create(Order order) {
        return invoices.save(new Invoice(order, taxes.taxFor(order)));
    }
}
```

It is popular because it is short. It is discouraged in production code because of what the shortness hides.

**The class cannot be built correctly without a container.** In a plain unit test, `new InvoiceService()` compiles and runs, and then `create` throws `NullPointerException` because nothing set the private fields. To test it you must either start Spring, or use reflection-based tools such as Mockito's `@InjectMocks` — which silently leaves a field `null` if it cannot find a matching mock.

**Fields cannot be `final`.** Spring has to assign them after construction, which `final` forbids. You lose immutability and the safe-publication guarantee final fields provide.

**Dependencies are invisible from outside.** The public API of `InvoiceService` (its constructor) says it needs nothing. Readers and tools must open the class body to learn otherwise, and a class can accumulate fifteen injected fields without anyone noticing.

**It ties the class to the framework.** The class only works inside a DI container that understands `@Autowired`.

Where is field injection acceptable? In code that always runs inside a Spring context and is never constructed by hand: Spring test classes (`@Autowired` fields in a `@SpringBootTest` class are standard), and sometimes `@Configuration` classes. IntelliJ IDEA flags field injection in production beans with a warning for these reasons.

| Style | Can be `final` | Works without Spring | Missing dependency detected | Typical use |
|---|---|---|---|---|
| Constructor | Yes | Yes, via `new` | At startup, and by the compiler in tests | Required dependencies (default) |
| Setter / method | No | Yes, if you remember to call it | At startup if `required = true` | Optional or reconfigurable dependencies |
| Field | No | No (needs reflection) | At startup, but tests get `null` | Test classes; avoid in production beans |

## `@Autowired`, `@Qualifier` and `@Primary` {#c5-autowired-qualifier-primary}

`@Autowired` is Spring's own annotation that marks an **injection point** — a constructor, method, field or parameter Spring should fill. Spring resolves it **by type** first: it collects every bean whose type is assignable to the declared type. If exactly one matches, that bean is injected. Zero matches gives `NoSuchBeanDefinitionException` (unless the point is optional). Several matches is where `@Qualifier` and `@Primary` come in.

Consider two implementations of one interface:

```java title="Senders.java"
public interface MessageSender { void send(String to, String body); }

@Component("emailSender")
class EmailSender implements MessageSender { /* ... */ }

@Component("smsSender")
class SmsSender implements MessageSender { /* ... */ }

@Service
class AlertService {
    AlertService(MessageSender sender) { /* which one? */ }
}
```

Startup fails with:

```output
NoUniqueBeanDefinitionException: No qualifying bean of type 'MessageSender' available:
expected single matching bean but found 2: emailSender,smsSender
```

Spring refuses to guess. You resolve the ambiguity in one of the following ways.

**`@Primary`** marks one bean as the default whenever several candidates match. It is declared on the *bean* (its class or `@Bean` method), so it is a global decision:

```java
@Component("emailSender")
@Primary
class EmailSender implements MessageSender { /* ... */ }
```

Now every unqualified `MessageSender` injection point gets `EmailSender`. This suits a "normal choice plus special cases" situation — for example a primary `DataSource` plus a reporting replica. Two `@Primary` beans of the same type are again ambiguous and fail.

**`@Qualifier`** is declared at the *injection point*, so it is a local decision:

```java
@Service
class AlertService {
    AlertService(@Qualifier("smsSender") MessageSender sender) { /* ... */ }
}
```

A qualifier value is matched against qualifiers declared on beans, and **as a fallback the bean name counts as a qualifier value**, which is why `"smsSender"` works without annotating `SmsSender` itself. You can also place `@Qualifier("sms")` on the bean to give it a stable label separate from its name, or define your own qualifier annotation (an annotation meta-annotated with `@Qualifier`, such as `@Sms`), which is typo-proof because the compiler checks it. A `@Qualifier` at the injection point wins over `@Primary`.

**Name matching.** If several candidates remain and none is primary, Spring compares the injection point's field or parameter name with the bean names. A parameter named `smsSender` resolves to the bean `smsSender`. Treat this as a fallback, not a design: renaming a parameter changes wiring. It also needs parameter names at runtime; from Spring Framework 6.1, code must be compiled with `javac -parameters` for this to work on constructor and method parameters (Spring Boot's Maven and Gradle plugins set this flag). Spring Framework 6.2 also added `@Fallback`, the opposite of `@Primary`: a bean that is used only if no other candidate remains.

**Inject all of them.** Sometimes ambiguity is the point — you want every implementation. Declaring `List<MessageSender>` or `Map<String, MessageSender>` (keyed by bean name) injects all matching beans. A list is ordered by `@Order` or the `Ordered` interface when present. This is how plug-in style designs work: a `PaymentRouter` receives every `PaymentProvider` bean and picks one at runtime.

```mermaid title="How Spring resolves one injection point"
flowchart TB
  A["Collect beans assignable to the declared type"] --> B{"How many?"}
  B -->|"0"| E["Optional point: inject nothing / null. Required: NoSuchBeanDefinitionException"]
  B -->|"1"| F["Inject it"]
  B -->|"many"| Q{"@Qualifier at injection point?"}
  Q -->|"yes"| G["Keep only matching qualifier or bean name"]
  Q -->|"no"| P{"Exactly one @Primary?"}
  P -->|"yes"| F
  P -->|"no"| N{"Name of field or parameter matches a bean?"}
  N -->|"yes"| F
  N -->|"no"| U["NoUniqueBeanDefinitionException"]
  G --> F
```

The diagram simplifies a few rules (generic type matching, `@Priority`, `@Fallback`), but captures the order you will need when reading error messages. More detail is in [[c5-multiple-candidates]] and [[c5-wiring-conflicts]].

> [!MISTAKE] Fixing ambiguity by deleting an implementation
> When `NoUniqueBeanDefinitionException` appears after adding a dependency, the cause is often a library that registered its own bean of the same type (an `ObjectMapper`, a `RestClient.Builder`). Decide which one should be the default and mark it `@Primary`, or qualify the injection point. Do not exclude auto-configuration until you understand what else depends on it.

## `@Inject` vs `@Resource` {#c5-inject-resource}

Spring understands two standard annotations besides its own `@Autowired`. They exist because Java has specifications for DI that are not tied to Spring, and code using them can, in principle, run under other containers.

**`@Inject`** comes from JSR-330, now `jakarta.inject.Inject` (the `jakarta.inject-api` artifact must be on the classpath). Spring Framework 6 and Spring Boot 3 use the `jakarta.*` namespace; the old `javax.inject` package is not supported by Spring 6. `@Inject` behaves almost exactly like `@Autowired`: it resolves by type, can be placed on constructors, methods and fields, and uses `@Named("...")` (or `@Qualifier`) to choose among candidates. The main difference is that `@Inject` has **no `required` attribute**; to make it optional you use `Optional<T>`, `@Nullable` or a `Provider<T>`.

```java
import jakarta.inject.Inject;
import jakarta.inject.Named;

public class AlertService {
    @Inject
    public AlertService(@Named("smsSender") MessageSender sender) { /* ... */ }
}
```

**`@Resource`** comes from Jakarta Annotations (`jakarta.annotation.Resource`). It resolves **by name first**. With `@Resource(name = "smsSender")`, Spring looks up the bean named `smsSender`. With no `name`, it takes the field name (or, for a setter, the property name — `setSmsSender` gives `smsSender`), and if no bean has that name it falls back to matching by type. `@Resource` is supported on **fields and single-argument setter methods only, not constructors**, which is the biggest practical limitation: you cannot combine it with constructor injection.

```java
import jakarta.annotation.Resource;

public class AlertService {
    @Resource(name = "smsSender")
    private MessageSender sender;
}
```

| | `@Autowired` | `@Inject` | `@Resource` |
|---|---|---|---|
| Package | `org.springframework.beans.factory.annotation` | `jakarta.inject` | `jakarta.annotation` |
| Primary matching | By type | By type | By name, then type |
| Choosing a candidate | `@Qualifier` | `@Named` or `@Qualifier` | `name` attribute |
| Optional | `required = false` | `Optional`, `@Nullable`, `Provider` | Not directly |
| Constructors | Yes | Yes | No |

Which should you use? In a Spring Boot application the honest answer is: write a single constructor and use no annotation at all. When an annotation is needed, `@Autowired` is the Spring-native choice and has the most features. `@Inject` is reasonable if a team values specification-only code. `@Resource` is mainly useful when you genuinely mean "the bean with this exact name", for example among many beans of one type.

## `ObjectProvider` and delayed lookup {#c5-object-provider}

Normal injection resolves a dependency **once, when the bean is created**. Sometimes that is too early or too rigid: the dependency might not exist, there might be several, you might need a fresh instance each time, or creating it might be expensive and rarely needed. `ObjectProvider<T>` is Spring's answer. Instead of the bean, you inject a small handle that can look the bean up **when you call it**.

```java title="ExportService.java"
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

@Service
public class ExportService {
    private final ObjectProvider<PdfRenderer> pdfRenderer;
    private final ObjectProvider<ExportJob> jobs;

    public ExportService(ObjectProvider<PdfRenderer> pdfRenderer,
                         ObjectProvider<ExportJob> jobs) {
        this.pdfRenderer = pdfRenderer;
        this.jobs = jobs;
    }

    public void export(Report report, boolean asPdf) {
        ExportJob job = jobs.getObject();          // prototype bean: new one per call
        if (asPdf) {
            PdfRenderer renderer = pdfRenderer.getIfAvailable();
            if (renderer == null) {
                throw new UnsupportedOperationException("PDF export not configured");
            }
            job.run(report, renderer);
        } else {
            job.run(report, null);
        }
    }
}
```

The methods worth knowing:

| Method | Behaviour |
|---|---|
| `getObject()` | Returns the bean; throws if none or not unique |
| `getIfAvailable()` | Returns the bean, or `null` if none exists |
| `getIfAvailable(Supplier)` | Returns the bean, or the supplier's default |
| `getIfUnique()` | Returns the bean only if exactly one candidate (or one primary) exists, else `null` |
| `ifAvailable(Consumer)` | Runs the consumer only if the bean exists |
| `stream()` / `orderedStream()` | All matching beans, optionally in `@Order` order |

Three problems this solves well:

**Prototype beans inside a singleton.** If a singleton receives a prototype-scoped bean through its constructor, it gets one instance for its whole life — the scope is effectively lost. Calling `jobs.getObject()` each time asks the container for a fresh one. (Alternatives are scoped proxies, [[c5-scoped-proxies]], and lookup methods, [[c5-lookup-method]].)

**Expensive or rarely used beans.** The bean is not created until `getObject()` is first called, which can speed up startup or avoid creating something a given deployment never uses (combine with `@Lazy` on the bean, see [[c5-lazy-beans]]).

**Optional or multiple beans.** `getIfAvailable` and `orderedStream` let a library adapt to whatever the application has defined. Spring Boot's own auto-configuration uses `ObjectProvider` heavily for exactly this reason.

The JSR-330 equivalent is `jakarta.inject.Provider<T>` with a single `get()` method. Both are far better than injecting the `ApplicationContext` and calling `getBean`, because the dependency is still declared and typed in the constructor; see [[c5-getbean-antipattern]].

> [!WARNING] A provider moves the failure to runtime
> With direct injection, a missing bean stops startup. With `ObjectProvider.getObject()`, the same problem surfaces only when the code path runs. Use a provider when you need delayed or conditional lookup, not as a general way to avoid startup errors.

## Optional dependencies {#c5-optional-dependencies}

An **optional dependency** is one the bean can work without: a metrics recorder that may not be configured, a cache that only exists in some profiles, a plug-in another module may contribute. By default every injection point is required, and a missing bean stops the context. Spring offers several ways to say "inject it if it exists".

**`Optional<T>`** (Java 8+) is the most explicit and works with constructor injection:

```java title="CheckoutService.java"
import java.util.Optional;

@Service
public class CheckoutService {
    private final PaymentClient payments;
    private final Optional<FraudChecker> fraud;

    public CheckoutService(PaymentClient payments, Optional<FraudChecker> fraud) {
        this.payments = payments;
        this.fraud = fraud;
    }

    public boolean approve(Order order) {
        boolean suspicious = fraud.map(f -> f.isSuspicious(order)).orElse(false);
        return !suspicious && payments.charge(order.customer(), order.cents());
    }
}
```

If no `FraudChecker` bean exists, Spring injects `Optional.empty()`.

**`@Nullable`** on a parameter or field tells Spring to inject `null` when the bean is missing. Spring accepts any annotation named `Nullable` (Spring's own `org.springframework.lang.Nullable`, JSpecify's `org.jspecify.annotations.Nullable`, which Spring Framework 7 adopts, and others). The code must then check for `null` itself.

**`@Autowired(required = false)`** on a field or setter means "skip this injection point if nothing matches". The field keeps whatever value it had, so it pairs naturally with a default value. On a constructor the semantics are different and more confusing (it marks the constructor as one candidate among several), so prefer `Optional` or `@Nullable` for constructor parameters.

**`ObjectProvider<T>`** with `getIfAvailable()` or `ifAvailable(...)`, covered in [[c5-object-provider]], is the best choice when the lookup should also be delayed.

A design alternative often beats all of these: the **Null Object pattern**. Instead of an optional `FraudChecker`, always register a bean — the real one, or a `NoOpFraudChecker` that returns `false` — selected by configuration such as `@ConditionalOnMissingBean` or a profile ([[c5-conditional-beans]], [[c5-profiles]]). Then the consumer has a required dependency, needs no `null` checks, and the decision lives in configuration.

| Technique | Missing bean gives | Works on constructor | Delayed lookup |
|---|---|---|---|
| `Optional<T>` | `Optional.empty()` | Yes | No |
| `@Nullable` | `null` | Yes | No |
| `@Autowired(required = false)` | Point skipped | Avoid | No |
| `ObjectProvider<T>` | `getIfAvailable()` returns `null` | Yes | Yes |
| Null Object bean | A no-op implementation | Yes (dependency stays required) | No |

## In real systems

In a typical Spring Boot service, controllers receive services, services receive repositories and clients, and every one of those classes has a single constructor with `final` fields. Teams usually enforce this with IDE inspections or ArchUnit tests that forbid `@Autowired` fields outside tests.

**Strategy selection** is one of the most common uses of qualifiers and collection injection: a `NotificationService` receives `Map<String, NotificationChannel>` and picks `"email"`, `"sms"` or `"push"` by a value in the request.

**Testing** is where DI pays back. Unit tests construct classes directly with fakes. Slice tests such as `@WebMvcTest` start a small part of the context and replace collaborators with mocks; from Spring Framework 6.2 / Spring Boot 3.4 the annotation for that is `@MockitoBean`, replacing the now-deprecated `@MockBean` ([[c5-mock-beans]]).

**Libraries and starters** use `ObjectProvider` and optional injection so they work with or without other beans, and use `@ConditionalOnMissingBean` so your own bean overrides their default without any qualifier at all.

## Trade-offs and alternatives

DI's advantages are explicit dependencies, easy substitution in tests, and configuration that decides implementations without changing business code. Its costs are real too. Wiring happens at runtime, so mistakes appear at application startup rather than at compile time. The indirection makes it harder for newcomers to find "where this object comes from". And container features (proxies, scopes) add concepts to learn.

Alternatives include **manual wiring** in a composition root, which is clear and has no magic, ideal for small tools and libraries; **compile-time DI** such as Dagger, which generates wiring code and reports errors at build time (common on Android); and the **Service Locator** pattern, where classes call a registry like `ServiceLocator.get(PaymentClient.class)`. Service Locator hides dependencies inside method bodies and makes tests set global state, so it is generally considered an anti-pattern ([[c5-ioc-vs-service-locator]]).

DI is for *services* — objects with behaviour and collaborators. Entities, DTOs and value objects (`Order`, `Money`) are created with `new` or by frameworks such as JPA, and should not be Spring beans.

## Common mistakes

**Calling `new` on a bean class.** `new OrderService(...)` inside another bean creates an object Spring knows nothing about: no transactions, no proxies, and its dependencies are whatever you passed. Inject it instead.

**Expecting injection in a constructor body with field injection.** With field injection, fields are set *after* the constructor runs, so using them in the constructor gives `NullPointerException`. Constructor injection avoids this entirely; otherwise move the logic to `@PostConstruct`.

**Qualifier typos.** `@Qualifier("smsSendr")` fails at startup with `NoSuchBeanDefinitionException`. Custom qualifier annotations or constants avoid string typos.

**Injecting a narrower-scoped bean into a singleton.** A request-scoped bean injected directly into a singleton is either rejected or frozen to one instance; it needs a scoped proxy or an `ObjectProvider`. See [[c5-web-scopes]] in the beans lesson.

**Making a dependency optional to silence an error.** If startup says a bean is missing, it is usually missing for a reason (a package not scanned, a profile not active). Find the cause instead of adding `required = false`.

## Interview perspective

**"What is dependency injection?"** A strong answer defines it (objects receive collaborators from outside), explains the benefit (decoupling from concrete classes, testability, central configuration), and connects it to IoC: the container, not the class, controls creation.

**"Constructor or field injection?"** Constructor, with reasons: required dependencies guaranteed, `final` fields, tests without Spring, visible design smells, cycles detected early. Mention that a single constructor needs no `@Autowired` since Spring 4.3. Acknowledge field injection is fine in test classes.

**"Two beans implement the same interface. What happens and how do you fix it?"** `NoUniqueBeanDefinitionException`; fix with `@Primary` (global default), `@Qualifier` (per injection point), or inject a `List`/`Map` of all. Bonus: the bean name acts as a fallback qualifier.

**Follow-ups** include circular dependencies (fail fast with constructors; refactor rather than switching to setter injection; Spring Boot 2.6+ rejects cycles by default), optional dependencies (`Optional`, `@Nullable`, `ObjectProvider`), and the difference between `@Autowired` and `@Resource` (type versus name).

> [!INTERVIEW] A trap answer
> "DI only works with interfaces" is false: Spring can inject a concrete class just as well. Interfaces help when you want several implementations or simpler mocking, but they are not required.

## Practice

1. Take the manual-wiring `Main.java` above and add a `NotificationSender` interface with a console implementation. Inject it into `OrderService` and print a message after each successful order. Change only the composition root to switch to a "silent" implementation.
2. Extend the toy container so it throws a clear error, listing the chain of classes, when it detects a cycle (keep a `Set` of classes currently being created).
3. You have `@Component("fast") FastPricer` and `@Component("accurate") AccuratePricer`, both implementing `Pricer`, and a constructor parameter `Pricer pricer`. List three different changes that make startup succeed, and describe the global effect of each.
4. Rewrite a class with three `@Autowired` fields as constructor injection, and write a plain JUnit test for it without Spring.

```quiz
Q: A Spring bean has exactly one constructor, which takes an `OrderRepository`, and no `@Autowired` anywhere. What happens at startup?
- [ ] Spring calls a default constructor and leaves the repository null
- [x] Spring uses that constructor and injects an `OrderRepository` bean
- [ ] Startup fails because the constructor is not annotated
- [ ] Spring injects the repository only when the field is first used
> Since Spring 4.3, a single constructor is used for autowiring automatically. There is no default constructor here to fall back to, and Spring would not leave a constructor parameter null — if no repository bean existed, startup would fail with `NoSuchBeanDefinitionException`.
```

```quiz
Q: Two beans implement `MessageSender`: `emailSender` (marked `@Primary`) and `smsSender`. A constructor declares `@Qualifier("smsSender") MessageSender sender`. Which bean is injected?
- [ ] `emailSender`, because `@Primary` always wins
- [x] `smsSender`, because a qualifier at the injection point takes precedence
- [ ] Neither; startup fails with `NoUniqueBeanDefinitionException`
- [ ] Whichever bean was registered first
> `@Primary` is a default for unqualified injection points. A qualifier narrows the candidates at that specific point first, and the bean name `smsSender` counts as a fallback qualifier value. Registration order never decides injection.
```

```quiz
Q: Why can't `@Resource` be used for constructor injection?
- [ ] Because it resolves by type only
- [ ] Because it only works in XML configuration
- [x] Because the Jakarta specification allows it only on fields, methods and classes, and Spring supports it on fields and single-argument setters
- [ ] Because constructors cannot have annotations
> Constructors can carry annotations (`@Autowired` and `@Inject` work there). `@Resource` simply is not defined for constructors. It also resolves by name first, falling back to type — not by type only.
```

```quiz
Q: A singleton `ReportService` needs a new prototype-scoped `ExportJob` each time `export()` runs. Which approach works?
- [ ] Inject `ExportJob` into the constructor; prototype scope guarantees a new one per call
- [x] Inject `ObjectProvider<ExportJob>` and call `getObject()` inside `export()`
- [ ] Mark the `ExportJob` field `final`
- [ ] Use `@Autowired(required = false)` on the field
> Constructor injection resolves once, when the singleton is created, so it would hold the same `ExportJob` forever. An `ObjectProvider` asks the container at call time, and for a prototype bean the container creates a new instance on every request.
```

## Quick revision {#quick-revision}

- DI: a class receives its collaborators from outside instead of `new`-ing or looking them up. The container (ApplicationContext) builds beans bottom-up.
- Constructor injection: default; `final` fields; single constructor needs no `@Autowired` (Spring 4.3+); missing bean fails startup; testable with `new`; constructor cycles fail fast.
- Several constructors: mark one `@Autowired`, otherwise Spring uses the no-arg constructor.
- Setter/method injection: for optional or reconfigurable dependencies; `@Autowired(required = false)` skips the call if no bean.
- Field injection: reflection, no `final`, `null` in plain tests, hidden dependencies; acceptable in test classes.
- Resolution: by type; 0 matches → `NoSuchBeanDefinitionException`; many → `@Qualifier` (local) > `@Primary` (global) > name match; else `NoUniqueBeanDefinitionException`. Bean name is a fallback qualifier. `List`/`Map` injects all.
- `@Inject` (jakarta.inject): like `@Autowired`, `@Named` to qualify, no `required`. `@Resource` (jakarta.annotation): by name then type; fields/setters only.
- `ObjectProvider<T>`: delayed lookup; `getObject`, `getIfAvailable`, `getIfUnique`, `orderedStream`; solves prototype-in-singleton and optional beans.
- Optional dependencies: `Optional<T>`, `@Nullable`, `required = false`, `ObjectProvider`, or a Null Object bean.

## Key takeaways {#key-takeaways}

- Dependency injection separates *using* a collaborator from *choosing and building* it, which is what makes classes testable and swappable.
- Put required dependencies in a single constructor with `final` fields; Spring wires it without any annotation.
- Setter injection is for genuinely optional dependencies; field injection belongs in tests, not production beans.
- When several beans match a type, Spring will not guess: use `@Qualifier` at the injection point, `@Primary` on the default bean, or inject all of them as a collection.
- `@Autowired` and `@Inject` resolve by type; `@Resource` resolves by name and cannot be used on constructors.
- Use `ObjectProvider` when a dependency must be looked up later, may be absent, or must be a fresh prototype each time.
