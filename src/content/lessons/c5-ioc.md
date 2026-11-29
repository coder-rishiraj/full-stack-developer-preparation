---
summary: Inversion of Control moves the job of creating and wiring objects out of your classes and into a container, so each class only declares what it needs. You will learn what is being inverted, how it differs from dependency injection and from a service locator, and how Spring reads XML, annotation and Java-config metadata to build your object graph.
difficulty: intermediate
minutes: 50
objectives:
  - Explain what control is inverted in IoC and why that reduces coupling
  - Apply the Hollywood Principle to recognise framework callbacks versus library calls
  - Compare IoC, dependency injection and the service locator pattern with concrete code
  - Trace how a container turns configuration metadata into a wired object graph
  - Choose between XML, annotations and Java configuration for registering Spring beans
---

## Introduction

Look at this class:

```java title="OrderService.java (fragment)"
class OrderService {
    private final OrderRepository repo = new JdbcOrderRepository("jdbc:postgresql://prod/orders");
    private final Notifier notifier = new SmtpNotifier("smtp.example.com");
}
```

It works, but it has made three decisions that are not its business: *which* repository implementation to use, *how to construct* it (the database URL), and *when* to create it. To unit-test `OrderService` you now need a real database and a mail server. To switch to a different notifier you must edit and recompile a class whose purpose is placing orders. Multiply this across hundreds of classes and configuration is scattered everywhere.

**Inversion of Control (IoC)** is the design principle that takes those decisions away from the class. The class declares what it needs — usually as constructor parameters — and something outside it, typically a **container**, creates the collaborators and hands them in. Control over object creation, wiring and lifecycle is *inverted*: instead of your code calling `new` and controlling the flow, a framework controls it and calls your code.

In Spring, the container is the `ApplicationContext` ([[c5-applicationcontext]]), and the objects it manages are called **beans** ([[c5-beans]]). Nearly everything Spring does — transactions, security, web request handling, Spring Boot auto-configuration — depends on the container owning your objects, because only then can it wrap them, configure them, and call them at the right time.

## Before you start

- **Interfaces and polymorphism** — code against a type and swap implementations. See [[c1-interfaces]].
- **Composition over inheritance** — building objects out of collaborators. See [[d1-composition-vs-inheritance]].
- **Annotations** — what `@Something` on a class means and how frameworks read it with reflection. See [[c1-annotations]].

## The intuition

A restaurant kitchen is a fair picture. A cook who wants tomatoes could leave the kitchen, drive to a farm and buy some — that is a class calling `new`. In a real kitchen, the cook lists what each dish needs, and the restaurant's supply process delivers it to the station before service. The cook focuses on cooking; the restaurant decides which supplier, how much, and when. Change supplier and no recipe changes.

The analogy stops at one point: in a kitchen the cook still decides *when* to cook. Under IoC, the framework also often decides when your code runs — it calls your controller when a request arrives, your listener when an event is published, your init method once wiring is complete. That second half is the Hollywood Principle.

## Hollywood Principle {#c5-hollywood-principle}

The **Hollywood Principle** is the slogan "Don't call us, we'll call you." It describes the relationship between a framework and your code: you supply pieces that fit into hooks the framework defines, and the **framework decides when to call them**. It is the oldest and broadest meaning of inversion of control — inverting control of *flow*, not only of object creation.

The clearest way to see it is to compare a library with a framework. When you use a **library**, your code is in charge: you call `Collections.sort(list)` and the library returns. When you use a **framework**, the framework owns the main loop and calls you: a servlet container calls your `doGet`, JUnit calls your `@Test` methods, Spring MVC calls your `@GetMapping` method, Swing calls your `actionPerformed`. You never write the loop that waits for HTTP requests; you write the method that handles one.

This small program is a "framework" in miniature. `JobRunner` owns the loop; user code plugs in through a hook interface and a listener:

```java title="Hollywood.java"
import java.util.*;
import java.util.function.Consumer;

public class Hollywood {
    // A tiny "framework": it owns the loop and calls your code at fixed points.
    static class JobRunner {
        private final List<Consumer<String>> listeners = new ArrayList<>();
        void onFinished(Consumer<String> listener) { listeners.add(listener); }

        void run(List<String> jobs, Job job) {
            for (String name : jobs) {
                job.before(name);
                job.execute(name);
                listeners.forEach(l -> l.accept(name));
            }
        }
    }

    interface Job {
        default void before(String name) { }      // optional hook
        void execute(String name);                // required hook
    }

    public static void main(String[] args) {
        JobRunner runner = new JobRunner();
        runner.onFinished(name -> System.out.println("  finished " + name));
        runner.run(List.of("resize", "upload"), new Job() {
            public void before(String name) { System.out.println("preparing " + name); }
            public void execute(String name) { System.out.println("  running " + name); }
        });
    }
}
```

```output
preparing resize
  running resize
  finished resize
preparing upload
  running upload
  finished upload
```

The user code never decides the order of `before`, `execute` and the listener, never loops over jobs, and never calls itself. It only describes what to do *when called*. This is the same shape as the **Template Method** pattern (the framework fixes the algorithm's skeleton, you fill in steps) and the **Observer** pattern (you register a callback and the subject calls it).

Spring applies the principle everywhere. You do not call your `@PostConstruct` method; the container calls it after injecting dependencies ([[c5-bean-lifecycle]]). You do not call your `@EventListener` method; the context calls it when a matching event is published ([[c5-event-listener]]). You do not call your `@Scheduled` method, your `CommandLineRunner`, or your controller. In each case you hand the framework a piece of behaviour and trust it to invoke that piece at the right moment with the right arguments.

The benefit is that cross-cutting concerns — threading, error handling, transactions, ordering — live in one tested place, and your code shrinks to the decision that is actually yours. The cost is that control flow is no longer visible in your code: reading a controller does not tell you who calls it or in what order filters ran. Debugging framework code requires knowing the framework's lifecycle, which is why lessons such as [[c6-request-lifecycle]] exist.

## How a container builds the object graph

Before separating IoC from DI, it helps to see what a container actually does, without Spring's size hiding it. The program below is a working toy container in about 30 lines. It maps each interface to an implementation, then builds any requested class by looking at its constructor's parameter types and recursively building those first:

```java title="MiniContainer.java"
import java.lang.reflect.Constructor;
import java.util.*;

public class MiniContainer {
    interface Clock { long now(); }
    interface Notifier { void send(String msg); }

    static class FixedClock implements Clock {
        public long now() { return 1_700_000_000L; }
    }
    static class ConsoleNotifier implements Notifier {
        public void send(String msg) { System.out.println("notify: " + msg); }
    }
    static class ReminderService {
        private final Clock clock;
        private final Notifier notifier;
        ReminderService(Clock clock, Notifier notifier) {   // declares needs, creates nothing
            this.clock = clock;
            this.notifier = notifier;
        }
        void remind(String who) { notifier.send(who + " at " + clock.now()); }
    }

    // --- a toy IoC container: maps a type to the class that implements it ---
    private final Map<Class<?>, Class<?>> bindings = new HashMap<>();
    private final Map<Class<?>, Object> singletons = new HashMap<>();
    private final Deque<Class<?>> creating = new ArrayDeque<>();

    <T> void bind(Class<T> type, Class<? extends T> impl) { bindings.put(type, impl); }

    <T> T get(Class<T> type) {
        Object existing = singletons.get(type);
        if (existing != null) return type.cast(existing);
        if (creating.contains(type)) throw new IllegalStateException("cycle: " + creating + " -> " + type.getSimpleName());
        Class<?> impl = bindings.getOrDefault(type, type);
        try {
            creating.push(type);
            Constructor<?> ctor = impl.getDeclaredConstructors()[0];
            Object[] argsFor = Arrays.stream(ctor.getParameterTypes()).map(this::get).toArray();
            Object bean = ctor.newInstance(argsFor);
            System.out.println("created " + impl.getSimpleName());
            singletons.put(type, bean);
            return type.cast(bean);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("cannot create " + impl, e);
        } finally {
            creating.pop();
        }
    }

    public static void main(String[] args) {
        MiniContainer c = new MiniContainer();
        c.bind(Clock.class, FixedClock.class);
        c.bind(Notifier.class, ConsoleNotifier.class);

        ReminderService service = c.get(ReminderService.class);
        service.remind("dentist");
        System.out.println("same instance: " + (service == c.get(ReminderService.class)));
    }
}
```

```output
created FixedClock
created ConsoleNotifier
created ReminderService
notify: dentist at 1700000000
same instance: true
```

Follow `c.get(ReminderService.class)`. There is no binding for it, so the class itself is used. Its constructor needs a `Clock` and a `Notifier`, so the container calls `get` for each first — dependencies are created before the objects that need them, which is why `ReminderService` is printed last. Each created object is cached, so asking again returns the same instance: this is the **singleton scope**, Spring's default ([[c5-singleton-scope]]). The `creating` stack detects cycles: if `A` needed `B` and `B` needed `A` through constructors, neither could be built first, and the container fails with a clear message instead of recursing forever. Spring does the same and reports a `BeanCurrentlyInCreationException`.

`ReminderService` contains no `new`, no lookup, and no reference to the container. Changing `FixedClock` to a real system clock is a one-line change in the binding, and a unit test can call `new ReminderService(fakeClock, fakeNotifier)` with no container at all. Spring's container adds a great deal — metadata from annotations, scopes, lifecycle callbacks, proxies for AOP, property injection — but this is its core.

## IoC vs Dependency Injection {#c5-ioc-vs-di}

People often use "IoC" and "dependency injection" as synonyms. They are related but not the same. **Inversion of Control** is the general principle that something outside your code controls part of what your code would otherwise control — the program flow (the Hollywood Principle) or the creation and wiring of collaborators. **Dependency Injection (DI)** is one specific technique for inverting control of dependencies: an object receives its collaborators from outside, through its constructor, a setter or a field, instead of creating or looking them up itself.

So DI is a *kind* of IoC, not the other way round. The term "dependency injection" was coined by Martin Fowler in 2004 precisely because "inversion of control" was too broad to say what these containers did — every framework inverts control in some way. Saying "Spring is an IoC container" tells you who is in charge; saying "Spring does dependency injection" tells you *how* your objects get their collaborators.

| | Inversion of Control | Dependency Injection |
|---|---|---|
| What it is | A principle: give control away to a framework or container | A pattern: pass collaborators in from outside |
| What is inverted | Flow (callbacks, hooks), creation, lifecycle, configuration | Obtaining dependencies |
| Other ways to achieve it | Template Method, events, service locator, plugins | Not applicable — DI is itself one way |
| Spring examples | Container calls `@PostConstruct`, `@EventListener`, controllers | Constructor injection of a `@Repository` into a `@Service` |

### The three injection styles

Spring supports three ways of delivering a dependency:

```java title="Injection styles (Spring, fragment)"
@Service
class ConstructorStyle {                       // preferred
    private final PaymentGateway gateway;
    ConstructorStyle(PaymentGateway gateway) { this.gateway = gateway; }
}

@Service
class SetterStyle {                            // for optional or changeable dependencies
    private AuditLog audit;
    @Autowired(required = false)
    void setAudit(AuditLog audit) { this.audit = audit; }
}

@Service
class FieldStyle {                             // avoid in production code
    @Autowired private PaymentGateway gateway;
}
```

**Constructor injection** is the recommended default. Dependencies can be `final`, the object is never observed half-built, missing dependencies fail at startup, and a test can create the class with plain `new`. Since Spring 4.3, a class with a single constructor needs no `@Autowired` on it. **Setter injection** suits optional dependencies or ones that can be reconfigured. **Field injection** is concise but hides dependencies from the class's public shape, prevents `final`, and forces tests to use reflection or a Spring context. A useful side effect of constructor injection: when a constructor grows to eight parameters, the class is visibly doing too much — field injection hides that warning. [[c5-di]] covers injection, qualifiers and multiple candidates in depth.

DI does not require a container. Passing collaborators into constructors in `main` — called a **composition root** — is DI by hand, and for small programs it is often clearer than a framework. A container earns its place when the object graph is large, when objects need lifecycle management or proxies, or when wiring should change by environment.

## IoC vs Service Locator {#c5-ioc-vs-service-locator}

A **service locator** is a registry that classes call to fetch the collaborators they need: `ServiceLocator.lookup(PaymentGateway.class)`. It also removes `new SomeImplementation()` from business code — the class depends only on an interface — so it is a form of inversion of control over *which implementation* is used. The difference from dependency injection is the direction: with a locator the class **pulls** its dependencies; with DI the dependencies are **pushed** into it.

That difference has practical consequences. Compare the two in a program where nothing has been registered yet:

```java title="Locator.java"
import java.util.*;

public class Locator {
    interface PaymentGateway { String charge(int cents); }

    // Service Locator: a global registry that classes ask for what they need.
    static final class ServiceLocator {
        private static final Map<Class<?>, Object> services = new HashMap<>();
        static <T> void register(Class<T> type, T impl) { services.put(type, impl); }
        static <T> T lookup(Class<T> type) {
            Object s = services.get(type);
            if (s == null) throw new IllegalStateException("no service registered for " + type.getSimpleName());
            return type.cast(s);
        }
    }

    // Pulls its dependency: the constructor signature hides it.
    static class CheckoutWithLocator {
        String pay(int cents) { return ServiceLocator.lookup(PaymentGateway.class).charge(cents); }
    }

    // Receives its dependency: the constructor signature states it.
    static class CheckoutWithDi {
        private final PaymentGateway gateway;
        CheckoutWithDi(PaymentGateway gateway) { this.gateway = Objects.requireNonNull(gateway); }
        String pay(int cents) { return gateway.charge(cents); }
    }

    public static void main(String[] args) {
        try {
            new CheckoutWithLocator().pay(500);          // compiles fine, fails at call time
        } catch (IllegalStateException e) {
            System.out.println("locator: " + e.getMessage());
        }
        PaymentGateway fake = cents -> "charged " + cents + " (fake)";
        System.out.println("di: " + new CheckoutWithDi(fake).pay(500));

        ServiceLocator.register(PaymentGateway.class, fake);
        System.out.println("locator after register: " + new CheckoutWithLocator().pay(500));
    }
}
```

```output
locator: no service registered for PaymentGateway
di: charged 500 (fake)
locator after register: charged 500 (fake)
```

`new CheckoutWithLocator()` succeeds and looks dependency-free, yet it fails the first time `pay` runs, because its real dependency is hidden inside a method body. `CheckoutWithDi` cannot even be constructed without a gateway, so the problem would show at wiring time, and its constructor documents exactly what it needs. To test the locator version, the test has to mutate global static state — and remember to undo it, or other tests running in the same JVM see the fake. The DI version takes a fake as a constructor argument.

| | Service locator | Dependency injection |
|---|---|---|
| Direction | Class pulls from a registry | Container or caller pushes in |
| Dependencies visible in the API | No — hidden in method bodies | Yes — constructor parameters |
| Coupling | Every class depends on the locator | Classes know nothing of the container |
| Missing dependency detected | When the lookup runs | At construction / container startup |
| Testing | Configure global registry | Pass fakes to the constructor |

The locator is not useless. It is the right tool when the implementation can only be chosen at runtime by a key ("give me the exporter for format `csv`"), inside frameworks and plugin systems, and in legacy code that cannot be restructured. Java's own `java.util.ServiceLoader` is a locator for discovering plugin implementations on the classpath. In Spring, injecting a `Map<String, Exporter>` of all exporter beans, or an `ObjectProvider<T>` for lazy access, keeps the "choose at runtime" ability without making classes depend on the container. Calling `applicationContext.getBean(...)` from business code turns Spring itself into a service locator — the anti-pattern is covered in [[c5-getbean-antipattern]].

## XML, Annotations & Java Config Metadata {#c5-container-metadata}

A container cannot guess which classes to manage or how to connect them. It reads **configuration metadata**: a description of the beans — their classes, names, scopes, constructor arguments, properties and lifecycle methods. In Spring, every source of metadata is converted into the same internal form, a `BeanDefinition` ([[c5-bean-definition]]), before any bean is created. That is why the three formats can be mixed in one application: the container sees only bean definitions.

The same wiring — an `OrderService` that needs an `OrderRepository` — looks like this in each style.

### XML

```xml title="beans.xml"
<beans xmlns="http://www.springframework.org/schema/beans"
       xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
       xsi:schemaLocation="http://www.springframework.org/schema/beans
           https://www.springframework.org/schema/beans/spring-beans.xsd">
    <bean id="orderRepository" class="com.shop.JdbcOrderRepository"/>
    <bean id="orderService" class="com.shop.OrderService">
        <constructor-arg ref="orderRepository"/>
    </bean>
</beans>
```

XML was Spring's original format (Spring 1.x and 2.x). Its strength is that wiring lives completely outside the Java code: classes need no Spring imports, and you can rewire without recompiling. Its weaknesses are verbosity, class names as strings that the compiler cannot check, and refactoring tools that may miss them. It is loaded with `ClassPathXmlApplicationContext` or `@ImportResource`. New code rarely uses it, but you will meet it in older systems; [[c5-xml-configuration]] covers it.

### Annotations and component scanning

```java title="Annotation-based (fragment)"
@Repository
class JdbcOrderRepository implements OrderRepository { /* ... */ }

@Service
class OrderService {
    private final OrderRepository repo;
    OrderService(OrderRepository repo) { this.repo = repo; }
}
```

Annotating a class with `@Component` or a specialisation (`@Service`, `@Repository`, `@Controller`) marks it as a candidate, and **component scanning** ([[c5-component-scanning]]) searches configured packages for such classes and registers a bean definition for each. Wiring is resolved by type from constructor parameters. This style, available since Spring 2.5, is the most concise and keeps the configuration next to the code it describes. Its cost is that configuration is spread across many files and your classes now import Spring annotations. It also only works for classes you own — you cannot put `@Component` on a library's class.

### Java configuration

```java title="Java config (fragment)"
@Configuration
class PersistenceConfig {
    @Bean
    OrderRepository orderRepository(DataSource dataSource) {
        return new JdbcOrderRepository(dataSource);
    }

    @Bean
    OrderService orderService(OrderRepository orderRepository) {
        return new OrderService(orderRepository);
    }
}
```

A `@Configuration` class ([[c5-configuration]]) contains `@Bean` factory methods ([[c5-bean-methods]]); the container calls each method once (for singletons) and registers its return value as a bean, resolving method parameters from other beans. This is ordinary, type-checked Java, so you can use conditionals, builders and constructors of third-party classes — which is why it is the standard way to register a `DataSource`, an `ObjectMapper`, or an `HttpClient` you did not write. Spring Boot's auto-configuration is made of `@Configuration` classes guarded by `@Conditional...` annotations.

### Choosing

| Style | Best for | Drawbacks |
|---|---|---|
| XML | Legacy systems; wiring changed without recompiling | Verbose, stringly-typed, poor refactoring |
| Annotations + scanning | Your own application classes | Spring imports in domain classes; config spread out |
| Java config (`@Bean`) | Third-party classes, conditional or computed wiring | More code than an annotation |

Most modern Spring Boot applications combine the last two: annotate your own components and scan them, and use `@Configuration` classes for infrastructure and library objects. Whatever the source, the container then does the same thing — create bean definitions, instantiate beans in dependency order, inject them, run lifecycle callbacks.

## How it works internally

When a Spring context starts, the IoC work happens in two phases. First, **metadata is collected**: XML readers, the annotation scanner and `ConfigurationClassPostProcessor` ([[c5-configuration-class-postprocessor]]) register `BeanDefinition`s, and `BeanFactoryPostProcessor`s may modify them (for example, resolving `${...}` placeholders). Nothing has been instantiated yet. Second, **singletons are created**: for each non-lazy singleton definition, the container resolves its constructor arguments (recursively creating those beans first, as in `MiniContainer`), instantiates it, injects setter and field dependencies, runs `BeanPostProcessor`s — which is where AOP proxies for `@Transactional` are created — and calls init callbacks. Only then is the context ready. Because all singletons are built at startup, missing beans, ambiguous candidates and constructor cycles fail the application immediately rather than at the first request. [[c5-context-refresh-close]] walks through this refresh sequence.

## In real systems

- **Testing.** Constructor-injected services are tested with plain JUnit and fakes or Mockito mocks; Spring test slices and `@MockitoBean` ([[c5-mock-beans]]) replace beans in a context when integration matters.
- **Environment-specific wiring.** Profiles ([[c5-profiles]]) and conditional beans register a fake payment gateway locally and the real one in production, without touching business code.
- **Infrastructure for free.** Because the container creates the objects, it can return proxies that add transactions, caching, security checks and metrics around your methods ([[c5-aop]]).
- **Startup cost.** Large contexts scan thousands of classes and build thousands of beans; Spring Boot's AOT processing and lazy initialization exist to reduce that.

## Trade-offs and alternatives

IoC containers buy loose coupling, testability, centralised configuration and lifecycle management. They cost visibility — wiring happens by type matching you cannot see in the code — plus startup time and runtime reflection, and some error messages that require container knowledge to read. Alternatives sit on a spectrum: manual DI in a composition root (no framework, fully explicit, fine for small services and libraries); compile-time DI with **Dagger** or **Micronaut**, which generate wiring code at build time and fail at compile time; and **Guice**, a runtime container lighter than Spring. Spring remains the default in Java backends because the container is the foundation for the rest of its ecosystem, not only for DI.

## Common mistakes

**Calling `new` on a Spring-managed class.** `new OrderService(repo)` inside another bean creates an object the container knows nothing about: no `@Transactional` proxy, no `@PostConstruct`, no injected fields. Inject it instead.

**Field injection as the default.** It hides dependencies and blocks `final`; prefer constructors.

**Forgetting to scan a package.** A `@Service` outside the scanned packages (by default, the package of the `@SpringBootApplication` class and its sub-packages) is never registered, and startup fails with `NoSuchBeanDefinitionException` for whoever needs it.

**Two candidates for one type.** Two beans implementing `PaymentGateway` cause `NoUniqueBeanDefinitionException`; use `@Primary` or `@Qualifier` ([[c5-multiple-candidates]]).

**Mutable state in singletons.** A singleton bean is shared by every request thread. A field such as `private Order current;` becomes a race condition.

**Equating IoC with DI.** In interviews, say DI is one way to achieve IoC; the Hollywood-style callbacks are another.

## Interview perspective

**"What is IoC?"** Control over object creation, wiring and flow moves from application code to a framework; classes declare dependencies and the container supplies them. Give the `new JdbcOrderRepository()` example and what it costs for tests.

**"IoC vs DI?"** IoC is the principle; DI is a pattern implementing it for dependencies; other IoC forms include callbacks, template methods and service locators.

**"Why is constructor injection preferred?"** Immutability (`final`), complete objects, fail-fast startup, container-free tests, visible class size.

**"Why not a service locator?"** Hidden dependencies, coupling to the locator, late failure, global state in tests. Strong candidates add when it is acceptable: runtime selection by key, plugin discovery.

```quiz
Q: Which statement about IoC and dependency injection is correct?
- [ ] They are two names for exactly the same thing
- [ ] IoC is one specific way of implementing dependency injection
- [x] Dependency injection is one way of achieving inversion of control
- [ ] Dependency injection requires a container such as Spring
> IoC is the broad principle of handing control to a framework; DI is the specific pattern of pushing collaborators into an object. Callbacks and service locators are other forms of IoC. DI also works without a container, by passing dependencies in a composition root.
```

```quiz
Q: `new CheckoutWithLocator()` compiles and constructs fine, but `pay()` throws "no service registered". Why is this considered a weakness of the service locator?
- [x] The dependency is hidden inside the method, so a missing registration is only found when that code runs
- [ ] Service locators cannot return interfaces
- [ ] The locator creates a new instance on every call
- [ ] The compiler should have rejected the lookup
> With a locator the class pulls its dependency from a global registry inside a method body, so neither the compiler nor the constructor reveals it. With constructor injection the object cannot exist without its dependency, so the gap appears at wiring time.
```

```quiz
Q: You need to register Jackson's `ObjectMapper`, a library class you cannot edit, as a Spring bean with custom settings. Which metadata style fits best?
- [ ] Put `@Component` on `ObjectMapper`
- [x] A `@Bean` method in a `@Configuration` class
- [ ] Component scanning of the `com.fasterxml` package
- [ ] It cannot be a bean because it is not a Spring class
> Annotations only work on classes you own. A `@Bean` method is ordinary Java that constructs and configures the object and returns it to the container. Scanning a library package would find nothing, because library classes are not annotated with `@Component`.
```

## Practice

1. Rewrite the `OrderService` from the introduction so it can be unit-tested without a database. Write the test.
2. Add a `@PostConstruct`-like hook to `MiniContainer`: after creating a bean, call any no-argument method named `init`. Which principle does this demonstrate?
3. Give `MiniContainer` two classes that need each other in their constructors and observe the cycle error. Explain why setter injection could break the cycle and why that is usually a design smell.
4. Express the same three-bean graph in XML, annotations and Java config. Which one would you change to swap the repository implementation in tests only?

## Quick revision {#quick-revision}

- IoC: a framework/container controls creation, wiring, lifecycle and flow; classes declare needs instead of calling `new`.
- Hollywood Principle: "don't call us, we'll call you" — framework calls your hooks (controllers, `@PostConstruct`, `@EventListener`, JUnit tests). Library: you call it; framework: it calls you.
- Container core: map types to implementations, build constructor dependencies first, cache singletons, detect cycles.
- DI is one implementation of IoC: dependencies pushed in via constructor (preferred: `final`, fail-fast, testable), setter (optional), or field (avoid).
- DI works without a container — composition root in `main`.
- Service locator: class pulls from a registry; hidden dependencies, global state, late failure. OK for runtime selection by key and plugins (`ServiceLoader`). `getBean()` in business code = locator.
- Spring metadata: XML (legacy, external), annotations + component scanning (own classes), Java config `@Configuration`/`@Bean` (third-party, conditional). All become `BeanDefinition`s; can be mixed.
- Startup: collect bean definitions, post-process them, then instantiate singletons, inject, apply `BeanPostProcessor`s (proxies), init callbacks — errors surface at startup.

## Key takeaways {#key-takeaways}

- Inversion of control removes construction and wiring decisions from business classes, which is what makes them easy to test and reconfigure.
- The Hollywood Principle is IoC over control flow: frameworks own the loop and call the pieces you provide.
- Dependency injection is the push-based form of IoC for dependencies; constructor injection is the default to reach for.
- A service locator also hides implementations but makes dependencies invisible and global; prefer injection unless you truly select by key at runtime.
- Spring turns XML, annotations and Java config into the same bean definitions, so choose per situation: annotations for your classes, `@Bean` methods for everything else.
