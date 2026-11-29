---
summary: Spring code can be tested at two very different levels — as plain Java objects with no container at all, or inside a real ApplicationContext that the Spring TestContext Framework builds and caches for you. You will learn when each level is right, how @ContextConfiguration describes the context, why @DirtiesContext is expensive, and how @MockitoBean replaces beans with mocks in Spring Framework 6.2 and later.
difficulty: intermediate
minutes: 60
objectives:
  - Write fast unit tests for Spring components by calling their constructors directly, with fakes or Mockito mocks
  - Explain how the Spring TestContext Framework builds, caches and reuses an ApplicationContext across test classes
  - Configure an integration test with @ContextConfiguration or @SpringJUnitConfig and predict which beans it contains
  - Decide when @DirtiesContext is justified and choose its class and method modes
  - Compare @MockitoBean with the deprecated @MockBean and explain how bean overriding affects context caching
---

## Introduction

Once your code is wired by Spring, a question appears that did not exist with plain Java: *does a test need the container?* An `OrderService` that receives a `PaymentGateway` and an `OrderRepository` through its constructor is still an ordinary class. You can create it with `new`, hand it whatever collaborators you like and call its methods. Nothing about the business rule "an order with a non-positive amount is rejected" depends on Spring.

Other things do depend on Spring. Does the `@Configuration` class really define a `PaymentGateway` bean? Does component scanning pick up the repository? Is the `@Value("${payment.timeout}")` placeholder resolved? Does the `@Transactional` proxy wrap the method? Those questions can only be answered by starting an `ApplicationContext` and looking at what it built.

So Spring code is tested at two levels. **Plain unit tests** construct objects directly and run in milliseconds. **Spring integration tests** ask the **Spring TestContext Framework** — the part of the `spring-test` module that connects JUnit to Spring — to build a real context, inject beans into the test class, and keep that context in a cache so the next test class can reuse it. This lesson teaches both levels and the four tools that matter most: constructor-based unit tests, `@ContextConfiguration`, `@DirtiesContext`, and `@MockitoBean`.

The examples use Spring Framework 6.2 with JUnit 5 (Jupiter). Spring Boot adds its own layer on top — `@SpringBootTest`, test slices such as `@WebMvcTest` — which is covered in [[c6-testing]]; everything here applies underneath Boot as well.

## Before you start

- **Dependency injection and constructor injection** — the whole case for plain unit tests rests on dependencies arriving through the constructor. See [[c5-di]] and [[c5-constructor-injection]].
- **The ApplicationContext** — integration tests start one, so you need to know what it does at refresh. See [[c5-applicationcontext]] and [[c5-context-refresh-close]].
- **Java configuration and component scanning** — `@ContextConfiguration` points at configuration classes. See [[c5-configuration]] and [[c5-component-scanning]].
- **JUnit 5 and Mockito basics** — `@Test`, assertions, `mock()`, `when(...).thenReturn(...)`. See [[c13-junit]] and [[c13-mockito]].

## The intuition

Think of testing a car's brakes. You can put the brake assembly on a test bench, press the pedal with a machine and measure the clamping force. That is fast, repeatable, and tells you the brakes work — but not that they are bolted to the car. Then you can drive the whole car around a test track. That proves everything is connected, but each run is slow, so you do not repeat it for every small adjustment.

Plain unit tests are the bench; Spring integration tests are the track. A healthy project runs many bench tests and a smaller number of track tests. The TestContext Framework adds one more idea that the analogy needs: it keeps the car warmed up between track runs. If two test classes ask for the same car, the second one gets the already-running car from the garage instead of building a new one. Most of the practical advice in this lesson — avoid `@DirtiesContext`, keep mock definitions consistent — is really advice about not forcing Spring to build a new car.

## Plain Unit Tests via Constructor DI {#c5-plain-unit-constructor}

A **plain unit test** of a Spring component is a test that creates the component with `new`, passing its dependencies to the constructor, without starting any Spring container. It is possible because of a design choice, not a testing trick: when a class receives every collaborator through its constructor and stores them in `final` fields, Spring is only one of many possible callers of that constructor. A test is another.

Compare this with **field injection**, where Spring writes into a private field marked `@Autowired`. A test that creates such a class with `new` gets an object whose dependencies are `null`. To fill them, it must either start Spring or use reflection (`ReflectionTestUtils.setField`, or Mockito's `@InjectMocks`), which hides the dependency list and breaks silently when a field is renamed. Constructor injection makes the dependencies part of the class's public shape: the compiler refuses to build the object without them. That is the main reason the Spring team recommends constructor injection for required dependencies ([[c5-field-injection]] covers the other reasons).

Here is a service and a test-style `main` that exercises it with hand-written fakes. The program has no Spring and no testing library, so you can run it as is.

```java title="Main.java"
import java.util.*;

interface PaymentGateway { boolean charge(String customerId, long cents); }
interface OrderRepository { void save(Order order); }
record Order(String customerId, long cents, String status) {}

class OrderService {
    private final PaymentGateway gateway;
    private final OrderRepository repository;

    OrderService(PaymentGateway gateway, OrderRepository repository) {
        this.gateway = gateway;
        this.repository = repository;
    }

    Order place(String customerId, long cents) {
        if (cents <= 0) throw new IllegalArgumentException("amount must be positive");
        boolean paid = gateway.charge(customerId, cents);
        Order order = new Order(customerId, cents, paid ? "PAID" : "DECLINED");
        repository.save(order);
        return order;
    }
}

public class Main {
    public static void main(String[] args) {
        List<Order> saved = new ArrayList<>();
        OrderRepository fakeRepo = saved::add;            // in-memory fake
        PaymentGateway approveAll = (c, cents) -> true;   // stub that always approves
        PaymentGateway declineBig = (c, cents) -> cents < 10_000;

        Order a = new OrderService(approveAll, fakeRepo).place("alice", 2_500);
        Order b = new OrderService(declineBig, fakeRepo).place("bob", 50_000);
        System.out.println(a);
        System.out.println(b);
        System.out.println("saved = " + saved.size());
        try {
            new OrderService(approveAll, fakeRepo).place("carol", 0);
        } catch (IllegalArgumentException e) {
            System.out.println("rejected: " + e.getMessage());
        }
    }
}
```

```output
Order[customerId=alice, cents=2500, status=PAID]
Order[customerId=bob, cents=50000, status=DECLINED]
saved = 2
rejected: amount must be positive
```

Walk through what made this easy. The dependencies are interfaces, so a lambda can stand in for each. `fakeRepo` is a **fake** — a working, simplified implementation (an in-memory list) whose state you can inspect afterwards. `approveAll` and `declineBig` are **stubs** — they return canned answers so the test can steer the code down each branch. Each scenario builds a fresh `OrderService`, so no state leaks between cases. And nothing here took more than a few milliseconds, because nothing scanned a classpath or created a proxy. The vocabulary of fakes, stubs and mocks is treated in depth in [[c13-stubs-mocks-fakes]].

In a real project the same test is written with JUnit 5, and often Mockito instead of hand-written fakes:

```java title="OrderServiceTest.java"
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;

class OrderServiceTest {

    private final PaymentGateway gateway = mock(PaymentGateway.class);
    private final OrderRepository repository = mock(OrderRepository.class);
    private final OrderService service = new OrderService(gateway, repository);

    @Test
    void declinedPaymentIsStillSaved() {
        when(gateway.charge("bob", 50_000)).thenReturn(false);

        Order order = service.place("bob", 50_000);

        assertEquals("DECLINED", order.status());
        verify(repository).save(order);
    }
}
```

JUnit 5 creates a new instance of the test class for each test method by default, so the field initialisers give every test fresh mocks and a fresh service. A **mock** differs from a stub in that you also *verify* how it was called — `verify(repository).save(order)` fails the test if `save` was never called with that order. This snippet needs JUnit 5 and Mockito on the classpath and was not run here.

What plain unit tests cannot tell you is equally important. They do not prove that `OrderService` is a bean, that exactly one `PaymentGateway` bean exists to inject, or that `@Transactional` on `place` creates a transaction — that annotation does nothing at all when you call the method on an object you created with `new`, because the transaction behaviour lives in a proxy that only the container creates (see [[c5-transactional-as-aop]]). Those are wiring questions, and the next sections answer them.

> [!TIP] A practical rule
> Test business rules with plain unit tests. Write a Spring integration test only when the thing you want to prove involves the container: bean wiring, configuration properties, proxies (transactions, security, caching), or the interaction with a real database or web layer.

## How Spring builds a test context

Before looking at the annotations, it helps to know the machinery they configure. The **Spring TestContext Framework** lives in `org.springframework.test.context`. With JUnit 5 it is activated by `@ExtendWith(SpringExtension.class)`, a JUnit extension that hooks into the test lifecycle.

```mermaid title="What the SpringExtension does for one test class"
sequenceDiagram
    participant J as JUnit
    participant E as SpringExtension
    participant C as Context cache
    participant A as ApplicationContext
    J->>E: before test class
    E->>E: build merged configuration (classes, profiles, properties, overrides)
    E->>C: get(merged configuration)
    alt cache hit
        C-->>E: existing context
    else cache miss
        E->>A: create and refresh new context
        E->>C: put(configuration, context)
    end
    J->>E: post-process test instance
    E->>A: inject @Autowired fields into test
    J->>E: after each test / after class
    E->>C: close and remove only if marked dirty
```

The key object is the **merged context configuration**: a value describing everything that shapes the context — the configuration classes or XML locations, active profiles, initializers, inlined properties from `@TestPropertySource`, and bean overrides such as `@MockitoBean`. It is used as the key of the **context cache**, a static map that lives as long as the test JVM. Two test classes whose merged configurations are equal share one context instance; any difference produces a second context.

Contexts are expensive to start because a refresh scans classes, creates every singleton bean, and may open database pools or start embedded servers. A suite of 200 test classes that share one configuration starts one context; the same suite with 200 slightly different configurations starts 200. The cache holds at most 32 contexts by default (configurable with the `spring.test.context.cache.maxSize` property) and evicts the least recently used one beyond that. Setting the logger `org.springframework.test.context.cache` to `DEBUG` prints hit and miss statistics, which is the first thing to check when a suite is slow.

One consequence matters for everything that follows: **a cached context is shared state**. If one test changes a singleton bean — empties a cache, flips a feature flag, adds rows to an embedded database without rolling back — the next test class that reuses the context sees that change.

## @ContextConfiguration {#c5-contextconfiguration}

`@ContextConfiguration` is the class-level annotation that tells the TestContext Framework *which* application context to build for a test class. It names the configuration sources, and the framework uses them to create (or fetch from the cache) a context, then injects beans from it into the test.

Its main attributes are:

| Attribute | Meaning |
|---|---|
| `classes` | `@Configuration` classes (or any component classes) to register |
| `locations` | XML or Groovy configuration files, such as `"classpath:app-context.xml"` |
| `initializers` | `ApplicationContextInitializer` classes that customise the context before refresh |
| `inheritLocations` / `inheritInitializers` | Whether to add to the superclass's configuration (default `true`) |
| `loader` | The `ContextLoader` to use; rarely set, since the default is chosen from the other attributes |

A minimal integration test looks like this:

```java title="OrderWiringTest.java"
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.*;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = OrderWiringTest.TestConfig.class)
class OrderWiringTest {

    @Configuration
    @Import(OrderService.class)
    static class TestConfig {
        @Bean PaymentGateway gateway() { return (c, cents) -> true; }
        @Bean OrderRepository repository() { return order -> { }; }
    }

    @Autowired OrderService service;

    @Test
    void serviceIsWiredWithBothCollaborators() {
        assertEquals("PAID", service.place("alice", 100).status());
    }
}
```

Spring Framework offers a composed shortcut, `@SpringJUnitConfig(TestConfig.class)`, which combines `@ExtendWith(SpringExtension.class)` and `@ContextConfiguration`. Most hand-written Spring (non-Boot) tests use it.

Notice what this test proves that the plain unit test did not: that `OrderService` can be registered as a bean, that Spring picks its constructor, and that it finds exactly one candidate for each parameter. If you added a second `PaymentGateway` bean, the context would fail to start with a `NoUniqueBeanDefinitionException`, and the test would fail before any test method ran. That is the value of the test: it fails for wiring reasons.

**Defaults and detection.** If you write `@ContextConfiguration` with no attributes, Spring looks for defaults: static nested classes annotated with `@Configuration` inside the test class (as in the example), or, for XML, a file named after the test class such as `OrderWiringTest-context.xml` in the same package. Being explicit is clearer and avoids surprises when someone adds a nested class later.

**Inheritance.** `@ContextConfiguration` is inherited. A subclass that declares its own `classes` gets the superclass classes *plus* its own, in that order, unless `inheritLocations = false`. Many teams use a base class such as `AbstractIntegrationTest` carrying the shared configuration, so every subclass produces the same cache key and shares one context. For JUnit 5 `@Nested` test classes, configuration is inherited from the enclosing class by default (controlled with `@NestedTestConfiguration`).

**Context hierarchies.** `@ContextHierarchy` declares several `@ContextConfiguration` levels, producing a parent context and a child context — mirroring web applications where a root context holds services and a child holds web components. Child contexts can be cached and reused independently of the parent.

**Keep configurations small and few.** A test configuration is a trade-off between precision and cache reuse. A tiny, per-test configuration starts fast and proves exactly one wiring decision, but each distinct one is another cached context. A shared configuration loads more beans than any single test needs, but loads them once. For core Spring, a good default is a handful of shared configurations — say one per module — rather than one per test class.

> [!MISTAKE] Configuring the real application class in every test
> Pointing every test at your full production `AppConfig` drags in data sources, schedulers and HTTP clients that may need real infrastructure. Either build a test configuration that imports only what you need, or override the infrastructure beans (next sections) — and do it consistently, so the cache key stays the same.

Related annotations shape the same merged configuration and therefore the cache key: `@ActiveProfiles("test")` (see [[c5-active-profiles]]), `@TestPropertySource(properties = "payment.timeout=1s")`, and `@DynamicPropertySource` for values only known at runtime, such as a container's port ([[c6-dynamic-property-source]]).

## @DirtiesContext {#c5-dirties-context}

`@DirtiesContext` tells the TestContext Framework that a test has changed the shared application context in a way that later tests must not see, so the context should be **closed and removed from the cache**. The next test that needs the same configuration gets a freshly built context.

Recall that a cached context is shared state. Most tests leave it alone: they read beans, call methods, and roll back database changes (a test-managed transaction is rolled back by default when a test method runs inside `@Transactional`). But some tests genuinely modify singletons — they replace a bean's internal state, register a bean at runtime, shut down an executor, or change a property in a mutable `Environment`. Without `@DirtiesContext`, a later test class could fail or, worse, pass for the wrong reason, and the failure would depend on the order in which tests ran.

The annotation can go on a test class or on a test method:

| Placement | Mode attribute | Values (default first) | When the context is discarded |
|---|---|---|---|
| Class | `classMode` | `AFTER_CLASS` | After all tests in the class |
| | | `AFTER_EACH_TEST_METHOD` | After every test method in the class |
| | | `BEFORE_CLASS`, `BEFORE_EACH_TEST_METHOD` | Before the class / before each method (needs `DirtiesContextBeforeModesTestExecutionListener`, registered by default) |
| Method | `methodMode` | `AFTER_METHOD` | After this method |
| | | `BEFORE_METHOD` | Before this method |

For context hierarchies, `hierarchyMode` decides whether to clear the whole hierarchy (`EXHAUSTIVE`, the default) or only the current level (`CURRENT_LEVEL`).

```java title="FeatureFlagTest.java"
@SpringJUnitConfig(FlagConfig.class)
class FeatureFlagTest {

    @Autowired FeatureFlags flags;   // a singleton holding a mutable map

    @Test
    @DirtiesContext                  // methodMode = AFTER_METHOD
    void enablingBetaChangesCheckout() {
        flags.enable("beta-checkout");
        // ... assertions ...
    }

    @Test
    void defaultsAreOff() {
        assertFalse(flags.isEnabled("beta-checkout"));
    }
}
```

JUnit 5 does not guarantee method order by default, so without `@DirtiesContext` the second test could run after the first and see the flag still on. With it, the context is closed after `enablingBetaChangesCheckout`, and any later test gets a new `FeatureFlags`.

**The cost.** Each dirtied context must be rebuilt by the next test that needs it. `AFTER_EACH_TEST_METHOD` on a class with 30 tests means 30 context starts. In large suites `@DirtiesContext` is the most common reason a suite that "should" take one minute takes ten. Closing a context also runs destroy callbacks and shuts down pools, which is occasionally useful — for example, freeing a port — but usually just time.

**Prefer a cheaper fix.** Before reaching for `@DirtiesContext`, ask whether the test can stop dirtying the context:

- Reset state explicitly in `@AfterEach` (clear the cache, call `flags.reset()`).
- Use a test-managed transaction so database writes roll back.
- Make the mutable component prototype-scoped or move the state into the test.
- Use `@MockitoBean` mocks, which the framework resets after each test by default (see the next section).

Keep `@DirtiesContext` for cases where the state cannot reasonably be reset: a bean that was closed, a context-level singleton you cannot reach, or a library that caches something globally during startup.

> [!WARNING] It does not fix order dependence by itself
> `@DirtiesContext` affects the context *after* (or before) the annotated test. If test A dirties the context and test B in another class happens to run first, B never sees the problem — and the suite may pass locally and fail in CI with a different order. Mark the test that *causes* the change, not the one that suffers from it.

## @MockitoBean vs @MockBean {#c5-mock-beans}

`@MockitoBean` is an annotation on a test-class field that **replaces a bean in the test's ApplicationContext with a Mockito mock** (or adds one if no such bean exists) and injects that mock into the field. Every other bean that depended on the original now receives the mock. It exists for integration tests where you want the real wiring of most of the application but need to cut off one collaborator — a payment provider, an email client, a clock — that is slow, external or non-deterministic.

The plain unit test from earlier also used mocks, but it created them itself and passed them to a constructor. `@MockitoBean` solves a different problem: the object under test is built *by Spring*, possibly several layers away from the mocked dependency, so you cannot pass the mock in yourself.

```java title="CheckoutIntegrationTest.java"
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringJUnitConfig(AppConfig.class)
class CheckoutIntegrationTest {

    @MockitoBean PaymentGateway gateway;   // replaces the real gateway bean

    @Autowired CheckoutController controller;  // real bean, wired with the mock

    @Test
    void declinedCardShowsError() {
        when(gateway.charge(anyString(), anyLong())).thenReturn(false);

        String view = controller.checkout("bob", 50_000);

        assertEquals("payment-declined", view);
        verify(gateway).charge("bob", 50_000);
    }
}
```

### The history: two annotations

`@MockBean` (and its partner `@SpyBean`) came from **Spring Boot** — package `org.springframework.boot.test.mock.mockito` — and for years it was the standard tool. It only worked in Boot tests, because Boot's test infrastructure implemented it.

**Spring Framework 6.2** (November 2024) added a general **bean override** mechanism to `spring-test` itself, with `@MockitoBean`, `@MockitoSpyBean` and `@TestBean` in `org.springframework.test.context.bean.override`. Because it lives in the Framework, it works in any Spring test — plain `@SpringJUnitConfig` tests as well as Boot tests. **Spring Boot 3.4**, which ships with Framework 6.2, deprecated `@MockBean` and `@SpyBean` in favour of the new annotations, and **Spring Boot 4.0** removed them. New code should use `@MockitoBean`; existing code is migrated mostly by changing the import.

| | `@MockBean` | `@MockitoBean` |
|---|---|---|
| Provided by | Spring Boot (`spring-boot-test`) | Spring Framework (`spring-test`) |
| Works without Boot | No | Yes |
| Status | Deprecated in Boot 3.4, removed in Boot 4.0 | Current, since Framework 6.2 |
| Spy equivalent | `@SpyBean` | `@MockitoSpyBean` |
| Usable on `@Configuration` class fields | Yes | No — declare in the test class hierarchy |
| Default reset | After each test | After each test (`MockReset.AFTER`) |

The behavioural differences are small but real. `@MockBean` could be declared on fields of a `@Configuration` class used by tests; the new annotations are declared in the test class (and its superclasses, enclosing classes for `@Nested`, and implemented interfaces). Bean selection follows the same idea in both: by type by default, with a `name` attribute to pick one bean when several of the same type exist. `@MockitoSpyBean` wraps an existing bean so real methods run unless stubbed, and requires that bean to exist. `@TestBean` replaces a bean with an instance returned by a static factory method in the test class — useful when a hand-written fake is clearer than a mock.

### Why mock beans affect speed

Bean overrides are part of the merged context configuration, so **they are part of the cache key**. A test class with `@MockitoBean PaymentGateway` and one with `@MockitoBean EmailSender` cannot share a context, even if everything else is identical; each gets its own. A suite where every class mocks a slightly different set of beans quietly builds dozens of contexts. The standard remedy is to declare the common mocks once in a shared base class or a shared interface, so classes that need them produce the same key.

Mocks *are* reset between tests: by default the framework calls Mockito's `reset` after each test method, so stubbing from one test does not leak into the next even though the context, and the mock object, are reused. That is why mock beans rarely need `@DirtiesContext`.

> [!INTERVIEW] "Why did our test suite get slower when we added @MockitoBean?"
> A strong answer explains that bean overrides are part of the context cache key, so a new combination of mocks forces a new context to be built; and suggests consolidating the overrides into a shared base class, or replacing the integration test with a plain unit test if the container is not what is being tested.

## Choosing the right level

| You want to prove | Use |
|---|---|
| A calculation, validation rule, or branch in a service | Plain unit test with fakes or Mockito |
| A bean exists and its dependencies resolve | `@SpringJUnitConfig` with a small configuration |
| A property placeholder or profile switches behaviour | Context test with `@TestPropertySource` / `@ActiveProfiles` |
| A proxy applies (transaction, cache, security) | Context test with the real proxy-producing configuration |
| A component works with everything real except one external system | Context test with `@MockitoBean` on that one bean |

If a context test exists only to call one method on one bean with all its collaborators mocked, it is a unit test paying a container's startup cost; rewrite it with `new`.

## In real systems

Production codebases usually settle on a shape like this: the bulk of tests are plain JUnit tests of services and domain objects, a smaller layer of Spring context tests check wiring per module, and a few end-to-end or Boot tests start the full application against real infrastructure (often Testcontainers, see [[c13-testcontainers]]). Teams keep one or two shared base classes for context tests, with a fixed set of `@MockitoBean` declarations for external clients, so the whole suite starts only a few contexts. CI pipelines watch the context cache statistics or suite duration, and code review treats a new `@DirtiesContext` as something to justify.

## Common mistakes

- **Testing business logic through the container.** A context test that mocks every collaborator of one bean adds seconds per class and proves nothing about wiring. Use `new`.
- **Field injection in production code.** It forces tests to use reflection or a container. Switch to constructor injection; with one constructor no `@Autowired` is needed.
- **Expecting `@Transactional` or other proxy behaviour in a plain unit test.** The proxy only exists when Spring creates the bean.
- **`@DirtiesContext` as a reflex.** It hides shared-state bugs at a large speed cost. Reset state instead, and annotate only the test that changes it.
- **Scattered, inconsistent mock declarations.** Each unique set of `@MockitoBean` fields is a new context. Centralise them.
- **Still importing `org.springframework.boot.test.mock.mockito.MockBean`.** It is deprecated in Boot 3.4 and gone in Boot 4.0; use `org.springframework.test.context.bean.override.mockito.MockitoBean`.

## Interview perspective

- *"Why is constructor injection better for testing?"* Dependencies become constructor parameters, so a test creates the object with `new` and passes fakes; nothing is `null`, no reflection, no container. Mention `final` fields and that the compiler enforces completeness.
- *"How does Spring avoid starting a context for every test class?"* The TestContext Framework caches contexts keyed by the merged configuration (classes, profiles, properties, overrides), for the life of the JVM, up to 32 by default.
- *"When would you use `@DirtiesContext`?"* Only when a test changes context state that cannot be reset; explain the rebuild cost and the alternatives.
- *"`@MockBean` vs `@MockitoBean`?"* Origin (Boot vs Framework 6.2), deprecation in Boot 3.4 and removal in 4.0, both replace beans with mocks and reset them after each test, and both affect the cache key.

## Practice

1. Take a service in your own code that uses field injection, convert it to constructor injection, and write a plain unit test with a hand-written fake for one dependency and a Mockito mock for another.
2. Write a `@SpringJUnitConfig` test whose configuration defines two beans of the same interface. Observe the startup failure, then fix it with `@Primary` or `@Qualifier` (see [[c5-autowired-qualifier-primary]]).
3. Create three test classes using the same configuration and enable `DEBUG` logging for `org.springframework.test.context.cache`. Count the contexts created. Add a different `@MockitoBean` to one class and count again.
4. Write a test that modifies a singleton bean, show that a second test class sees the change, then fix it twice: once with `@DirtiesContext`, once with an `@AfterEach` reset. Compare the run times.

```quiz
Q: A test calls a `@Transactional` method on an `OrderService` that it created with `new`. What happens?
- [ ] Spring starts a transaction because the annotation is on the method
- [x] No transaction is started, because transactions are applied by a proxy that only the container creates
- [ ] The test fails with an exception because no transaction manager exists
- [ ] Mockito creates a transaction automatically
> `@Transactional` is only metadata. Spring reads it when it wraps the bean in a proxy during context startup. An object made with `new` has no proxy, so the method runs as plain Java — no exception, and no transaction.
```

```quiz
Q: Two test classes use the same `@ContextConfiguration` classes, but one declares `@MockitoBean EmailSender sender`. How many contexts are created?
- [ ] One, because the configuration classes are the same
- [x] Two, because bean overrides are part of the context cache key
- [ ] One, but the mock is added to it when the second class runs
- [ ] Zero, because mock beans disable the cache
> The cache key is the merged configuration, which includes bean overrides. Different overrides mean a different key, so the second class gets a new context. Adding the mock to the existing context would change it under the first class, which is exactly what the cache design avoids.
```

```quiz
Q: What is the default behaviour of `@DirtiesContext` placed on a test method?
- [ ] The context is rebuilt before the method runs
- [x] The context is closed and removed from the cache after the method finishes
- [ ] All cached contexts are cleared after the class finishes
- [ ] The mocks in the context are reset
> On a method the default `methodMode` is `AFTER_METHOD`. `BEFORE_METHOD` must be requested explicitly. Mock resetting is a separate mechanism that happens after every test regardless.
```

## Quick revision {#quick-revision}

- Two levels: plain unit tests (`new`, fakes/mocks, milliseconds) and Spring integration tests (real `ApplicationContext`).
- Constructor injection + `final` fields make components testable without Spring; field injection needs reflection or a container.
- Proxies (`@Transactional`, caching, security) do not exist in plain unit tests.
- TestContext Framework: `SpringExtension` for JUnit 5; `@SpringJUnitConfig` = `@ExtendWith(SpringExtension.class)` + `@ContextConfiguration`.
- Contexts cached per JVM, keyed by merged configuration (classes, locations, initializers, profiles, properties, bean overrides); default max 32, LRU.
- `@ContextConfiguration(classes | locations | initializers)`; inherited by subclasses; defaults to nested static `@Configuration` classes.
- `@DirtiesContext`: closes and evicts the context; class default `AFTER_CLASS`, method default `AFTER_METHOD`; expensive — prefer resetting state.
- `@MockitoBean` / `@MockitoSpyBean` / `@TestBean`: Framework 6.2+, `org.springframework.test.context.bean.override`; work without Boot.
- `@MockBean` / `@SpyBean`: Boot, deprecated in 3.4, removed in 4.0.
- Mock beans are reset after each test by default; different overrides = different cached context.

## Key takeaways {#key-takeaways}

- Most Spring code should be tested as plain Java; constructor injection is what makes that possible.
- Use a Spring context test only to prove something that involves the container: wiring, configuration, proxies, or integration with real infrastructure.
- The TestContext Framework caches contexts by their full configuration, so consistent configurations make suites fast and every variation costs a new context.
- `@DirtiesContext` is a last resort for state that cannot be reset, because each use forces a rebuild.
- Use `@MockitoBean` (Framework 6.2+) rather than the deprecated Boot `@MockBean`, and declare common mocks in one shared place to keep cache reuse high.
