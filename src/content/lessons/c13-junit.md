---
summary: JUnit is the framework that discovers, runs and reports Java tests. You will learn how JUnit 5 (Jupiter) runs a test class, how its lifecycle, assertions, assumptions, nested classes and extension model work, and how to migrate a JUnit 4 suite.
difficulty: intermediate
minutes: 50
objectives:
  - Explain the JUnit Platform, the Jupiter engine and how build tools run tests
  - Trace the per-method lifecycle and choose between @BeforeEach, @BeforeAll and PER_CLASS
  - Choose the right assertion or assumption, including assertAll, assertThrows and timeouts
  - Organise tests with @Nested, display names and tags
  - Write a simple extension and migrate JUnit 4 rules, runners and annotations to JUnit 5
---

## Introduction

[[c13-unit-testing]] showed that a test is a small program that calls your code and fails if the result is wrong. You could write those programs with `main` methods and `if` statements, but you would soon want more: a way to find every test automatically, run each one independently so one failure does not stop the rest, clear failure messages, setup and cleanup hooks, reports your build server understands, and a way to run only some tests. **JUnit** provides all of that, and it is the default test framework for Java. Maven, Gradle, IntelliJ IDEA, Eclipse, VS Code and Spring Boot's test support all build on it.

This lesson is about **JUnit 5**, whose programming model is called **Jupiter** (`org.junit.jupiter.*`). JUnit 5 replaced JUnit 4 in 2017 with a redesigned architecture: annotations and composable extensions instead of base classes, runners and rules. JUnit 6, released in 2025, keeps the same Jupiter API and annotations with a Java 17 baseline, so everything here applies to it; where this lesson names a version-specific detail, it says so.

## Before you start

- **Unit-testing principles** — what to test and how to structure it. See [[c13-unit-testing]].
- **Annotations** — JUnit is driven by annotations read at runtime through reflection. See [[c1-annotations]].
- **Lambdas** — assertions such as `assertThrows` take code as a lambda. See [[c1-lambdas]].
- **Inner classes** — `@Nested` test classes are non-static inner classes. See [[c1-inner-classes]].

## The intuition

Think of JUnit as a stage manager. You write each scene (test method) and label it with an annotation. The stage manager finds every labelled scene, sets the stage fresh before each one (setup), lets it play, clears the stage afterwards (teardown), and writes down which scenes went wrong and why. Extensions are crew members you can hire to do extra jobs at fixed moments: inject a prop (a mock), time the scene, or skip it under certain conditions.

## How JUnit 5 is organised

JUnit 5 is three projects rather than one jar:

| Part | Role |
|---|---|
| **JUnit Platform** | The launcher: discovers and runs tests through pluggable *test engines*; IDEs and build tools talk to it |
| **JUnit Jupiter** | The programming model you write against (`@Test`, assertions, extensions) plus the engine that runs it |
| **JUnit Vintage** | An engine that runs old JUnit 3 and 4 tests on the Platform (deprecated in JUnit 6) |

The split is what lets other frameworks — jqwik, Cucumber, Spock 2 — plug in as engines and run side by side with Jupiter tests in one build. In a Maven or Gradle project you usually add one dependency, the `org.junit.jupiter:junit-jupiter` aggregate (often through the `junit-bom` or Spring Boot's `spring-boot-starter-test`, which also brings AssertJ, Mockito and Hamcrest). Maven Surefire runs tests natively from version 2.22.0; Gradle needs `useJUnitPlatform()` in its `test` task. By default both pick up classes whose names match patterns such as `*Test` and `*Tests`.

### A first test class

```java title="CalculatorTest.java"
import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class CalculatorTest {

    @Test
    void addsTwoNumbers() {
        assertEquals(5, new Calculator().add(2, 3));
    }
}
```

Three things differ from JUnit 4: neither the class nor the method needs to be `public` (package-private is the convention), `@Test` comes from `org.junit.jupiter.api`, and assertions come from `org.junit.jupiter.api.Assertions`. A test method must not be `private` or `static` and must return `void`; methods that break these rules are not run as tests.

A test **passes** if the method returns normally. It **fails** if any exception escapes — an `AssertionError` from a failed assertion or an unexpected `NullPointerException` alike. It is **aborted** (shown as skipped) if an assumption fails, and it is **skipped** if `@Disabled` or a condition excludes it.

## Lifecycle: @BeforeEach / @AfterEach / Extensions {#c13-junit5-lifecycle}

The **test lifecycle** is the sequence of steps JUnit performs around each test method: creating an instance of the test class, running setup methods, running the test, and running cleanup methods. Understanding it answers practical questions: where to put setup code, whether instance fields are shared between tests, and why `@BeforeAll` must usually be `static`.

### A new instance for every test

By default, Jupiter creates a **new instance of the test class for every test method**. This is called the `PER_METHOD` lifecycle. The reason is isolation: if tests shared an instance, a field changed by one test would leak into the next, and results would depend on execution order.

You can see the mechanism with a toy runner built from the same Java features JUnit uses — runtime annotations and reflection. This is a simplified model, not JUnit itself:

```java title="Main.java"
import java.lang.annotation.*;
import java.lang.reflect.*;
import java.util.*;

// A toy model of JUnit Jupiter's default lifecycle: a NEW instance for every test.
public class Main {
    @Retention(RetentionPolicy.RUNTIME) @interface Test {}
    @Retention(RetentionPolicy.RUNTIME) @interface BeforeEach {}

    public static class CartTest {
        List<String> cart;                       // instance state
        static int instances = 0;

        public CartTest() { instances++; }

        @BeforeEach public void setUp() { cart = new ArrayList<>(); }

        @Test public void addsOneItem() {
            cart.add("book");
            if (cart.size() != 1) throw new AssertionError("expected 1 but was " + cart.size());
        }

        @Test public void startsEmpty() {
            if (!cart.isEmpty()) throw new AssertionError("expected empty but was " + cart);
        }
    }

    public static void main(String[] args) throws Exception {
        Method[] methods = CartTest.class.getDeclaredMethods();
        Arrays.sort(methods, Comparator.comparing(Method::getName));  // fixed order for demo
        for (Method test : methods) {
            if (!test.isAnnotationPresent(Test.class)) continue;
            Object instance = CartTest.class.getDeclaredConstructor().newInstance();
            for (Method m : methods)
                if (m.isAnnotationPresent(BeforeEach.class)) m.invoke(instance);
            try {
                test.invoke(instance);
                System.out.println("PASS " + test.getName());
            } catch (InvocationTargetException e) {
                System.out.println("FAIL " + test.getName() + ": " + e.getCause().getMessage());
            }
        }
        System.out.println("instances created: " + CartTest.instances);
    }
}
```

```output
PASS addsOneItem
PASS startsEmpty
instances created: 2
```

`addsOneItem` runs first and puts a book in its cart, yet `startsEmpty` still sees an empty cart. Two things guarantee that: each test got its own instance (two were created), and `setUp` built a fresh list before each test. The `catch` shows how a runner turns an escaped exception into a reported failure without stopping the remaining tests. Real JUnit adds a great deal — extensions, parameter injection, display names, reporting — but the shape is the same.

### The lifecycle annotations

| Annotation | Runs | Typical use |
|---|---|---|
| `@BeforeAll` | Once, before any test in the class | Expensive shared, read-only setup (start a container) |
| `@BeforeEach` | Before every test method | Build fresh objects and doubles |
| `@AfterEach` | After every test method, even if it failed | Restore global state, delete temp data |
| `@AfterAll` | Once, after all tests in the class | Release shared resources |

The full order for a class with two tests is:

```mermaid title="Default PER_METHOD lifecycle for two tests"
sequenceDiagram
    participant J as JUnit
    participant C as Test class
    J->>C: @BeforeAll (static)
    J->>C: new instance #1
    J->>C: @BeforeEach, test A, @AfterEach
    J->>C: new instance #2
    J->>C: @BeforeEach, test B, @AfterEach
    J->>C: @AfterAll (static)
```

Because `@BeforeAll` runs before any instance exists, it must be `static` under the default lifecycle. Forgetting `static` makes JUnit report an error for the class instead of running its tests.

Inheritance follows a predictable rule: a superclass's `@BeforeEach` methods run before the subclass's, and a superclass's `@AfterEach` methods run after the subclass's — setup from the outside in, teardown from the inside out. JUnit does not promise an order among several `@BeforeEach` methods declared in the *same* class, so do not split dependent setup across them.

### PER_CLASS lifecycle

Annotating a class with `@TestInstance(TestInstance.Lifecycle.PER_CLASS)` makes JUnit create **one instance for all its tests**. `@BeforeAll` and `@AfterAll` can then be instance methods, which is convenient in Kotlin and with some Spring setups. The cost is that instance fields are now shared: any test that mutates them affects the others. Use `PER_CLASS` only when you need non-static `@BeforeAll` and reset all mutable state in `@BeforeEach`.

### Test order

Do not rely on the order tests run in. Jupiter's default method order is deterministic but intentionally not obvious (it is not source order), so that tests are not written to depend on each other. If a scenario genuinely needs steps in sequence, that is usually one test, or an integration test. When order is required, `@TestMethodOrder(MethodOrderer.OrderAnnotation.class)` with `@Order(1)`, `@Order(2)` makes it explicit. Order dependence is also why enabling parallel execution (`junit.jupiter.execution.parallel.enabled=true` in `junit-platform.properties`) exposes hidden shared state.

### Where extensions fit

Extensions hook into this same timeline. An extension's `beforeEach` callback runs before the test class's own `@BeforeEach` methods and its `afterEach` callback after the class's `@AfterEach` methods. This is how `MockitoExtension` can create `@Mock` fields before your setup code uses them. The extension model has its own section, [[c13-junit-extensions]].

```quiz
Q: A test class has a non-static `@BeforeAll` method and no `@TestInstance` annotation. What happens?
- [ ] It runs once per test, like @BeforeEach
- [ ] It runs once, on the first test's instance
- [x] JUnit reports an error for the class because @BeforeAll must be static under the PER_METHOD lifecycle
> Under the default lifecycle there is no instance when @BeforeAll runs, so it must be static. Either make it static or annotate the class with @TestInstance(Lifecycle.PER_CLASS), accepting that instance state is then shared between tests.
```

## Assertions & Assumptions {#c13-assertions-assumptions}

An **assertion** states something that must be true for the test to pass; if it is false, it throws an `AssertionError` and the test fails. An **assumption** states something that must be true for the test to be *meaningful*; if it is false, the test is **aborted** and reported as skipped, not failed. Assertions check your code. Assumptions check the environment the test is running in.

### Jupiter's assertions

The static methods in `org.junit.jupiter.api.Assertions` cover the common cases. Note the argument order: **expected first, actual second**, then an optional message. Swapping them still passes or fails correctly but produces a misleading message ("expected 3 but was 5" when the code returned 3).

```java title="AssertionsTest.java"
import static org.junit.jupiter.api.Assertions.*;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class AssertionsTest {

    @Test
    void examples() {
        assertEquals(4, 2 + 2);
        assertEquals(0.3, 0.1 + 0.2, 1e-9);          // doubles need a tolerance
        assertTrue(List.of(1, 2).contains(2), "list should contain 2");
        assertNull(System.getProperty("no.such.key"));
        assertIterableEquals(List.of(1, 2, 3), List.of(1, 2, 3));
        assertSame(Boolean.TRUE, Boolean.valueOf(true));

        var e = assertThrows(ArithmeticException.class, () -> divide(1, 0));
        assertEquals("/ by zero", e.getMessage());

        assertDoesNotThrow(() -> divide(4, 2));
        assertTimeout(Duration.ofSeconds(1), () -> divide(9, 3));
    }

    static int divide(int a, int b) { return a / b; }
}
```

Shown without output because it needs JUnit on the classpath; every assertion in it passes. A few details are worth explaining.

**Floating-point equality.** `0.1 + 0.2` is `0.30000000000000004` in binary floating point, so `assertEquals(0.3, 0.1 + 0.2)` fails. The three-argument overload takes a tolerance (delta). This plain Java program shows the underlying behaviour:

```java title="F.java"
public class F {
    public static void main(String[] a) {
        double t = 0.1 + 0.2;
        System.out.println(t);
        System.out.println(t == 0.3);
        System.out.println(Math.abs(t - 0.3) <= 1e-9);
    }
}
```

```output
0.30000000000000004
false
true
```

**`assertThrows` returns the exception.** It fails if the lambda throws nothing or throws an unrelated type; it passes if the lambda throws the given type *or a subtype*. Use `assertThrowsExactly` when the exact class matters. Capturing the result lets you assert on the message or cause.

**Messages can be lazy.** Every assertion accepts a `String` or a `Supplier<String>` as its last argument. The supplier form, `() -> "user " + id + " missing"`, builds the string only when the assertion fails.

**`assertAll` reports every failure.** Normally the first failed assertion stops the test. `assertAll` runs a group of assertions and reports all failures together, which is useful when checking several fields of one result:

```java title="assertAll (fragment)"
assertAll("address",
    () -> assertEquals("Berlin", address.city()),
    () -> assertEquals("10115", address.postcode()),
    () -> assertEquals("DE", address.country()));
```

**Timeouts come in two flavours.** `assertTimeout` runs the code in the *same thread* and, if it overruns, fails after it finishes — it waits for slow code to complete. `assertTimeoutPreemptively` runs the code in a *different thread* and abandons it when time is up. The preemptive form can break code that relies on `ThreadLocal` state, such as Spring-managed transactions, because the code no longer runs on the test thread. For whole methods there is also the `@Timeout(5)` annotation (seconds by default).

### AssertJ and Hamcrest

Many teams prefer **AssertJ**, a fluent assertion library (`assertThat(actual).isEqualTo(expected)`), because the actual value comes first, the IDE autocompletes assertions specific to the type (strings, collections, optionals, exceptions), and failure messages are detailed:

```java title="AssertJ (fragment)"
assertThat(order.lines())
    .hasSize(2)
    .extracting(Line::sku)
    .containsExactly("A-1", "B-7");
assertThatThrownBy(() -> parser.parse(""))
    .isInstanceOf(ParseException.class)
    .hasMessageContaining("empty");
```

JUnit's own assertions are sufficient for simple checks; AssertJ is the usual choice in Spring projects because `spring-boot-starter-test` includes it. Hamcrest (`assertThat(x, is(5))`) is an older matcher library still found in legacy code. Choose one style per codebase.

### Assumptions

Assumptions live in `org.junit.jupiter.api.Assumptions`:

```java title="Assumptions (fragment)"
@Test
void runsOnlyOnCi() {
    assumeTrue("true".equals(System.getenv("CI")), "not on CI");
    // ... test body runs only when CI=true; otherwise the test is aborted (skipped)
}

@Test
void partlyConditional() {
    assumingThat(isLinux(), () -> assertEquals("/", fileSeparatorRoot()));
    // code here runs on every OS
}
```

`assumeTrue` and `assumeFalse` abort the rest of the test by throwing `TestAbortedException` (from the opentest4j library). `assumingThat` runs only its lambda conditionally and continues either way.

For conditions known before the test starts, declarative annotations are clearer: `@EnabledOnOs(OS.LINUX)`, `@DisabledOnJre(JRE.JAVA_17)`, `@EnabledIfEnvironmentVariable(named = "CI", matches = "true")`, `@EnabledIfSystemProperty`. `@Disabled("reason")` skips a test unconditionally — always give a reason and a ticket, or disabled tests are forgotten.

> [!WARNING] Assumptions can hide gaps
> An aborted test is reported as skipped, and a green build with fifty skips looks the same as one with none at a glance. Use assumptions for genuine environment limits, and check skip counts in CI reports.

```quiz
Q: What is the difference between a failed assertion and a failed assumption?
- [ ] There is none; both fail the test
- [x] A failed assertion fails the test; a failed assumption aborts it and it is reported as skipped
- [ ] A failed assumption retries the test once
> Assertions check the code under test; assumptions check that the test's preconditions hold. When an assumption is false, the test is not meaningful in this environment, so JUnit aborts it instead of reporting a defect.
```

## @Nested & Display Names {#c13-nested-display-name}

**`@Nested`** lets you group tests inside a test class as non-static inner classes, each with its own setup, so that the structure of the test file mirrors the scenarios being tested. **Display names** replace method names in reports with readable text. Together they turn a test report into a specification that a reader can scan.

### Why nest

A test class for a stateful object often has groups of tests that share a starting state: "when the account is new", "when it has a balance", "when it is frozen". Without nesting, each test repeats the setup or the class grows a tangle of helper methods. With `@Nested`, each group is a class whose `@BeforeEach` builds on the outer one:

```java title="AccountTest.java"
import static org.assertj.core.api.Assertions.*;
import org.junit.jupiter.api.*;

@DisplayName("An account")
class AccountTest {

    Account account;

    @BeforeEach
    void createAccount() {
        account = new Account();
    }

    @Test
    @DisplayName("starts with a zero balance")
    void startsEmpty() {
        assertThat(account.balanceCents()).isZero();
    }

    @Nested
    @DisplayName("after a deposit of 100")
    class AfterDeposit {

        @BeforeEach
        void deposit() {
            account.deposit(100);       // runs after the outer @BeforeEach
        }

        @Test
        @DisplayName("allows withdrawing up to the balance")
        void withdrawWithinBalance() {
            account.withdraw(60);
            assertThat(account.balanceCents()).isEqualTo(40);
        }

        @Test
        @DisplayName("rejects overdrawing")
        void rejectOverdraw() {
            assertThatThrownBy(() -> account.withdraw(101))
                .isInstanceOf(InsufficientFundsException.class);
        }
    }
}
```

The report then reads as a tree:

```text
An account
├─ starts with a zero balance
└─ after a deposit of 100
   ├─ allows withdrawing up to the balance
   └─ rejects overdrawing
```

How it runs: for each test inside `AfterDeposit`, JUnit creates an `AccountTest` instance, runs its `@BeforeEach` (fresh account), then creates an `AfterDeposit` instance tied to it (a non-static inner class always has an enclosing instance), runs its `@BeforeEach` (deposit), and finally runs the test. Teardown happens in the reverse order. Because the inner class is non-static, it can read the outer field `account` directly. A `static` nested class is not a `@Nested` test class — JUnit treats it as a separate top-level test class with no shared setup.

Nest one or two levels. Deeper trees become hard to follow, because the reader must assemble the state from several `@BeforeEach` methods spread across the file.

### Display names

`@DisplayName` accepts any text, including spaces and punctuation, and works on classes and methods. Writing it on every method is tedious, so JUnit can generate names:

- `@DisplayNameGeneration(DisplayNameGenerator.ReplaceUnderscores.class)` turns `rejects_overdrawing_when_balance_too_low` into "rejects overdrawing when balance too low".
- `@IndicativeSentencesGeneration` joins the class and method names into one sentence, such as "An account, rejects overdrawing".
- A default generator for the whole project can be set with `junit.jupiter.displayname.generator.default` in `junit-platform.properties`.

Parameterized tests have their own naming pattern: `@ParameterizedTest(name = "{0} is rejected")`.

### Tags

Related to organisation, `@Tag("slow")` or `@Tag("integration")` labels tests (or whole classes) so build tools can include or exclude them: Maven Surefire with `<groups>` / `<excludedGroups>`, Gradle with `useJUnitPlatform { excludeTags("slow") }`. This is how teams keep the fast stage of CI fast ([[c13-pr-vs-nightly]]). You can also create a **composed annotation** — your own `@IntegrationTest` annotated with `@Tag("integration")` and `@ExtendWith(...)` — and JUnit honours the meta-annotations.

## Extension Model {#c13-junit-extensions}

An **extension** is a class that JUnit calls at defined points in the test lifecycle to add behaviour: injecting parameters, setting up and tearing down resources, deciding whether a test should run, handling exceptions, or observing results. It is how JUnit 5 is extended by libraries — Mockito, Spring, Testcontainers — and by your own team, without inheritance.

### Why extensions replaced runners and rules

JUnit 4 had two extension mechanisms. A **runner** (`@RunWith(SpringRunner.class)`) took over the whole execution of a class, and a class could have only one, so combining Spring and Mockito runners was impossible. **Rules** (`@Rule`) wrapped test execution but only around methods, with limited access to context. Jupiter replaced both with a single model: an extension implements one or more small callback interfaces, and any number of extensions can be registered on one class.

### Extension points

| Interface | Called | Example use |
|---|---|---|
| `BeforeAllCallback`, `AfterAllCallback` | Around the whole class | Start/stop a shared server |
| `BeforeEachCallback`, `AfterEachCallback` | Around each test, outside `@BeforeEach`/`@AfterEach` | Reset a database, init mocks |
| `BeforeTestExecutionCallback`, `AfterTestExecutionCallback` | Immediately around the test method body | Timing the test alone |
| `ParameterResolver` | When a test or lifecycle method has parameters | Inject a `Clock`, a mock, a temp dir |
| `TestInstancePostProcessor` | After the test instance is created | Field injection (`@Mock`, `@Autowired`) |
| `ExecutionCondition` | Before running, to enable or disable | Skip unless a Docker daemon is available |
| `TestExecutionExceptionHandler` | When the test throws | Translate or record exceptions |
| `TestWatcher` | After the outcome is known | Report results, capture screenshots |
| `InvocationInterceptor` | Wraps the invocation itself | Run the test on a specific thread |

### Writing an extension

This extension measures how long each test body takes and prints it, using the context's **store** — a key-value map scoped to the extension and the current test — to carry the start time between callbacks:

```java title="TimingExtension.java"
import org.junit.jupiter.api.extension.*;

public class TimingExtension
        implements BeforeTestExecutionCallback, AfterTestExecutionCallback {

    private static final ExtensionContext.Namespace NS =
            ExtensionContext.Namespace.create(TimingExtension.class);

    @Override
    public void beforeTestExecution(ExtensionContext context) {
        context.getStore(NS).put("start", System.nanoTime());
    }

    @Override
    public void afterTestExecution(ExtensionContext context) {
        long start = context.getStore(NS).remove("start", long.class);
        long micros = (System.nanoTime() - start) / 1_000;
        System.out.println(context.getDisplayName() + " took " + micros + " µs");
    }
}
```

Why the store instead of a field? JUnit may create one extension instance and use it for many tests, possibly in parallel; storing per-test state in a field would mix tests up. The store is keyed by the current `ExtensionContext`, and namespacing by the extension class prevents collisions with other extensions. The printed time varies by machine and run, so no output is shown.

A **parameter resolver** lets tests declare what they need as method parameters:

```java title="FixedClockResolver.java"
import java.time.*;
import org.junit.jupiter.api.extension.*;

public class FixedClockResolver implements ParameterResolver {
    @Override
    public boolean supportsParameter(ParameterContext p, ExtensionContext e) {
        return p.getParameter().getType() == Clock.class;
    }

    @Override
    public Object resolveParameter(ParameterContext p, ExtensionContext e) {
        return Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
    }
}
```

A test annotated `@ExtendWith(FixedClockResolver.class)` can now declare `void expiresAfter30Days(Clock clock)` and receive a frozen clock. Jupiter has built-in resolvers for `TestInfo`, `TestReporter` and `RepetitionInfo`, and the built-in `@TempDir` annotation injects a temporary directory that is deleted after the test.

### Registering extensions

There are three ways:

1. **Declaratively** with `@ExtendWith(MyExtension.class)` on a class, method, field or parameter. JUnit instantiates it with a no-argument constructor. `@ExtendWith(MockitoExtension.class)` and `@SpringBootTest` (which carries `@ExtendWith(SpringExtension.class)` as a meta-annotation) are the most common examples.
2. **Programmatically** with `@RegisterExtension` on a field, when the extension needs configuration: `@RegisterExtension static WireMockExtension wm = WireMockExtension.newInstance().options(...).build();`. A `static` field registers class-level callbacks; an instance field only per-test callbacks.
3. **Automatically** through Java's `ServiceLoader` (`META-INF/services/org.junit.jupiter.api.extension.Extension`), active only when `junit.jupiter.extensions.autodetection.enabled=true`.

Extensions registered first wrap those registered later: "before" callbacks run in registration order and "after" callbacks in reverse order, like nested `try/finally` blocks.

> [!TIP] Prefer existing extensions
> Before writing one, check for an existing extension: Mockito (`MockitoExtension`), Spring (`SpringExtension`), Testcontainers (`@Testcontainers` / `@Container`), WireMock and system-stubs (environment variables and system properties) cover most needs.

```quiz
Q: Why does a JUnit 5 extension usually keep per-test state in the ExtensionContext store rather than in an instance field?
- [ ] Fields are not allowed in extension classes
- [x] One extension instance can serve many tests, possibly in parallel, so a field would be shared between them
- [ ] The store is persisted to disk between builds
> JUnit does not promise a fresh extension instance per test. The store is scoped to the current context and namespace, so each test's data stays separate and is cleaned up with the context.
```

## JUnit 4 → 5 Migration Notes {#c13-junit4-migration}

**Migrating from JUnit 4 to JUnit 5** means moving a test suite from the `org.junit` API to `org.junit.jupiter.api`. It is mostly mechanical — renamed annotations and moved assertion arguments — with a few real redesigns where JUnit 4 used runners and rules. Because the JUnit Platform can run both, you can migrate gradually instead of in one large change.

### Step 1: run both side by side

Add the Jupiter dependency and the **Vintage engine** (`org.junit.vintage:junit-vintage-engine`). The Platform then discovers and runs old JUnit 4 tests through Vintage and new tests through Jupiter in the same build. New tests are written in Jupiter; old ones are migrated class by class; Vintage is removed at the end. JUnit 6 deprecates the Vintage engine, so plan to finish the migration rather than keep both indefinitely. Spring Boot 2.4 and later stopped including Vintage in `spring-boot-starter-test`, which surprises teams whose JUnit 4 tests silently stop running after an upgrade — the build reports zero tests instead of failures.

### Step 2: the mechanical mapping

| JUnit 4 | JUnit 5 (Jupiter) |
|---|---|
| `org.junit.Test` | `org.junit.jupiter.api.Test` |
| `@Before` / `@After` | `@BeforeEach` / `@AfterEach` |
| `@BeforeClass` / `@AfterClass` | `@BeforeAll` / `@AfterAll` |
| `@Ignore` | `@Disabled` |
| `@Category(Slow.class)` | `@Tag("slow")` |
| `@RunWith(MockitoJUnitRunner.class)` | `@ExtendWith(MockitoExtension.class)` |
| `@RunWith(SpringRunner.class)` | `@ExtendWith(SpringExtension.class)`, already included in `@SpringBootTest` and the test-slice annotations |
| `@RunWith(Parameterized.class)` | `@ParameterizedTest` with a source annotation |
| `@Test(expected = X.class)` | `assertThrows(X.class, () -> ...)` |
| `@Test(timeout = 100)` | `@Timeout(value = 100, unit = MILLISECONDS)` or `assertTimeoutPreemptively` |
| `@Rule TemporaryFolder` | `@TempDir Path dir` |
| `@Rule ExpectedException` | `assertThrows` |
| Other `@Rule` / `@ClassRule` | An extension, or `@RegisterExtension` |
| `Assert.assertThat(x, matcher)` | Hamcrest's `MatcherAssert.assertThat` or AssertJ |

### Step 3: the traps

**Message argument position.** In JUnit 4 the optional message came **first**: `assertEquals("totals differ", expected, actual)`. In Jupiter it comes **last**: `assertEquals(expected, actual, "totals differ")`. A mechanical import swap can compile and still be wrong: with `String` arguments, `assertEquals("msg", "a", "b")` in Jupiter compares `"msg"` with `"a"` and uses `"b"` as the message.

**`@Test(expected = ...)` was too broad.** It passed if the exception came from *any* line in the test, including setup. `assertThrows` wraps only the call that should throw, so migrated tests sometimes start failing — correctly, because they were passing for the wrong reason.

**Visibility.** JUnit 4 required `public` classes and methods. Jupiter does not; removing `public` is optional cleanup. Jupiter does refuse `private` test methods.

**Mixed imports.** A class that imports `org.junit.Test` but `org.junit.jupiter.api.BeforeEach` will have its setup ignored by whichever engine runs it. Search for stray `org.junit.` imports (excluding `org.junit.jupiter`) to finish the job. OpenRewrite has migration recipes that automate most of the mapping; IntelliJ IDEA also offers a migration inspection.

**Runners with no direct equivalent.** Custom runners must be rewritten as extensions. `Parameterized` with constructor injection becomes `@ParameterizedTest` methods, which is usually clearer.

## In real systems

A Spring Boot service typically has hundreds or thousands of Jupiter tests. Plain unit tests use `@ExtendWith(MockitoExtension.class)`; slice and integration tests use `@WebMvcTest`, `@DataJpaTest` or `@SpringBootTest`, which register `SpringExtension` for you ([[c13-spring-boot-testing]]). Tags split fast and slow suites across CI stages, `@DisplayName` and `@Nested` keep reports readable, and `junit-platform.properties` in `src/test/resources` holds suite-wide settings such as the display-name generator and parallel execution. Surefire's XML reports, produced from Platform events, feed CI dashboards that track failures and slow tests.

## Trade-offs and alternatives

JUnit 5 is the default for Java because every tool supports it and its extension model composes. Alternatives exist: **TestNG** offers built-in test dependencies and grouping that some integration suites like; **Spock** (Groovy) offers expressive given/when/then blocks and built-in mocking; **Kotest** suits Kotlin projects. All three run on the JUnit Platform or alongside it, so the choice is about style. Plain `main` methods are fine for learning but give no isolation, reporting or build integration.

## Common mistakes

- **Mixing JUnit 4 and 5 imports** in one class, so setup or tests silently do not run.
- **Non-static `@BeforeAll`** without `PER_CLASS`, so the class fails to initialise.
- **Comparing doubles without a delta.**
- **Swapping expected and actual**, producing misleading failure messages.
- **Mutable `static` fields shared across tests**, which break under parallel execution and reordering.
- **`@Disabled` with no reason**, leaving permanent gaps in coverage.
- **Using `assertTimeoutPreemptively` with Spring transactions**, which then run on a different thread and do not roll back as expected.

## Interview perspective

**"What changed from JUnit 4 to JUnit 5?"** A modular architecture (Platform, Jupiter, Vintage), the extension model replacing runners and rules, renamed lifecycle annotations, lambda-based assertions (`assertThrows`, `assertAll`), first-class parameterized and nested tests, and no requirement for public classes or methods.

**"`@BeforeEach` vs `@BeforeAll`?"** Per test versus once per class; `@BeforeAll` is static under the default per-method lifecycle because no instance exists yet. A strong follow-up is explaining why a new instance per test is the default (isolation).

**"How do you run only some tests?"** Tags with build-tool filters, or IDE selection; a good answer connects tags to CI stages.

**"Explain the extension model."** Callback interfaces at lifecycle points, registered declaratively, programmatically or automatically, composable without inheritance; give `MockitoExtension` or `SpringExtension` as the concrete example.

## Practice

1. Write a test class for a `Stack` with `@Nested` groups "when new" and "after pushing an element", using display names, and draw the order in which constructors and `@BeforeEach` methods run for one nested test.
2. Migrate a JUnit 4 class that uses `@RunWith(MockitoJUnitRunner.class)`, `@Before`, `@Test(expected = ...)` and an assertion with a message. Check the message position.
3. Write a `ParameterResolver` that injects a seeded `java.util.Random` and use it in a test.
4. Tag two slow tests and configure Gradle or Maven to exclude them from the default test task.

## Quick revision {#quick-revision}

- JUnit 5 = Platform (launcher), Jupiter (API and engine), Vintage (runs JUnit 3/4; deprecated in JUnit 6).
- Test methods: not private, not static, return void; classes need not be public.
- Default lifecycle `PER_METHOD`: new instance per test. `@BeforeAll`/`@AfterAll` static unless `@TestInstance(PER_CLASS)`.
- Superclass `@BeforeEach` runs before subclass's; `@AfterEach` in reverse. Do not rely on test order; use `@Order` only when needed.
- Assertions: expected first, message last; doubles need a delta; `assertThrows` returns the exception; `assertAll` reports every failure.
- `assertTimeout` same thread, waits; `assertTimeoutPreemptively` other thread, aborts (breaks `ThreadLocal`-based code).
- Assumptions abort (skip) a test; assertions fail it. Conditional annotations: `@EnabledOnOs`, `@EnabledIfEnvironmentVariable`, `@Disabled("reason")`.
- `@Nested` = non-static inner class; outer `@BeforeEach` runs first. `@DisplayName`, `@DisplayNameGeneration`, `@Tag`.
- Extensions: callback interfaces, `ParameterResolver`, `ExecutionCondition`, `TestWatcher`; register with `@ExtendWith`, `@RegisterExtension`, or ServiceLoader; keep state in the `ExtensionContext` store.
- Migration: run Vintage alongside, map annotations, runners → extensions, rules → extensions or `@TempDir`/`assertThrows`, move assertion messages to the last argument.

## Key takeaways {#key-takeaways}

- JUnit separates the launcher (Platform) from the programming model (Jupiter), which is why many test engines and tools work together.
- A fresh test instance per method is the default because isolation between tests matters more than saving object creation.
- Pick assertions that state the exact expected outcome and give useful failure messages; use assumptions only for environment preconditions.
- `@Nested`, display names and tags turn a test suite into a readable, filterable specification.
- Extensions replace JUnit 4's runners and rules with composable callbacks; most needs are met by existing ones such as Mockito's and Spring's.
- Migrate from JUnit 4 incrementally, watching for the moved message argument and for tests that stop running silently.
