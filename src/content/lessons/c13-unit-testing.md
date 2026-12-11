---
summary: A unit test checks one small piece of behaviour quickly, in isolation and with the same result every run. You will learn how to structure tests with Arrange–Act–Assert, how to test behaviour instead of implementation, how to cover many inputs with parameterized and property-style tests, and how to recognise the anti-patterns that make a suite slow, flaky or brittle.
difficulty: intermediate
minutes: 50
objectives:
  - Explain what makes a test a unit test and why speed, isolation and determinism matter
  - Structure a test with Arrange–Act–Assert and name it after the behaviour it checks
  - Distinguish tests that protect behaviour from tests coupled to implementation details
  - Design parameterized and property-style tests that cover boundaries and invariants
  - Diagnose common unit-test anti-patterns and choose the fix for each
---

## Introduction

Suppose you change one line in a pricing rule and want to know whether anything broke. You could start the whole application, log in, add items to a cart and look at the total. That takes minutes, depends on a database and a browser, and checks one case. A **unit test** answers the same question in milliseconds: it calls the pricing code directly with chosen inputs and compares the result with what you expect.

A unit test is a small program that exercises **one unit of behaviour** — usually a method or a class, sometimes a small cluster of classes that work together — and fails loudly if the behaviour is wrong. Three properties define it:

- **Fast.** A unit test runs in milliseconds, so a project can have thousands and run them on every save.
- **Isolated.** It does not touch the network, a real database, the file system or the system clock. Anything slow or unpredictable is replaced by a **test double** (a stand-in object), or the code is designed so it never needs one.
- **Deterministic.** Given the same code, it gives the same result every run, on every machine, in any order.

Unit tests sit at the base of the test pyramid described in [[c13-testing-strategy]]: many cheap unit tests, fewer integration tests that check wiring against real infrastructure ([[c13-integration-testing]]), and a handful of end-to-end tests. Their job is to pin down logic — calculations, validation rules, state transitions, edge cases — so you can refactor with confidence. They also document intent: a well-named test tells the next engineer exactly what the code is supposed to do.

This lesson teaches the craft of writing good unit tests. The tools come next: [[c13-junit]] is the framework that discovers and runs tests in Java, and [[c13-mockito]] creates test doubles.

## Before you start

- **Java classes, interfaces and records** — tests construct objects and call methods. See [[c1-classes]], [[c1-interfaces]] and [[c1-records]].
- **Exceptions** — many tests check that invalid input is rejected. See [[c1-exceptions]].
- **Constructor injection** — code that receives its collaborators through the constructor is far easier to test. See [[c5-constructor-injection]].

## The intuition

Think of a unit test as a laboratory experiment on a single component. A chemist testing a reaction controls the temperature, measures exact quantities and keeps out contamination, so that if the result is unexpected the cause is the reaction itself. A unit test does the same for code: it controls every input, removes outside influences (network, clock, shared data), runs the code once, and measures the outcome.

The analogy also shows the limit. A controlled experiment proves the component behaves correctly *under the conditions you set*. It does not prove the component behaves correctly once it is connected to a real database that rounds differently, or a real HTTP client that times out. That is why unit tests are the base of a strategy, not the whole of it.

## What a unit test looks like

Before any framework, here is a unit test written in plain Java so you can see there is no magic. The unit is a pure function that applies a loyalty discount: 5% per year, capped at 20%, with prices in integer cents to avoid floating-point rounding.

```java title="Main.java"
import java.util.*;

public class Main {
    // The unit under test: a pure function with no collaborators.
    static long discountedCents(long cents, int loyaltyYears) {
        if (cents < 0) throw new IllegalArgumentException("negative price");
        int percent = Math.min(loyaltyYears * 5, 20);  // 5% per year, capped at 20%
        return cents - (cents * percent) / 100;
    }

    static int passed = 0, failed = 0;

    static void check(String name, long expected, long actual) {
        if (expected == actual) { passed++; System.out.println("PASS " + name); }
        else { failed++; System.out.println("FAIL " + name + ": expected " + expected
                + " but was " + actual); }
    }

    public static void main(String[] args) {
        // Arrange
        long price = 10_000;
        int years = 2;
        // Act
        long result = discountedCents(price, years);
        // Assert
        check("two loyal years give 10% off", 9_000, result);

        // A table of cases: same check, many inputs (parameterized style)
        long[][] cases = { {10_000, 0, 10_000}, {10_000, 4, 8_000},
                           {10_000, 9, 8_000}, {0, 3, 0}, {999, 1, 950} };
        for (long[] c : cases) {
            check(c[0] + " cents, " + c[1] + " years", c[2],
                  discountedCents(c[0], (int) c[1]));
        }
        System.out.println(passed + " passed, " + failed + " failed");
    }
}
```

```output
PASS two loyal years give 10% off
PASS 10000 cents, 0 years
PASS 10000 cents, 4 years
PASS 10000 cents, 9 years
PASS 0 cents, 3 years
PASS 999 cents, 1 years
6 passed, 0 failed
```

The first check has the three-part shape every good test shares: set up inputs, call the code once, compare. The table that follows runs the same check over several inputs — including the cap (9 years still gives 20%), zero, and an odd amount where integer division truncates (`999 * 5 / 100` is `49`, so the result is `950`). Each row was chosen to probe a different rule, not picked at random.

A test framework such as JUnit replaces the hand-written `check` method and `main` with annotations, assertion methods, reporting and build integration, but the idea is identical. The rest of this lesson uses JUnit 5 syntax; [[c13-junit]] explains the framework itself.

### What counts as a "unit"?

There are two schools of thought, and knowing both prevents pointless arguments:

| | Solitary ("London" / mockist) | Sociable ("Detroit" / classicist) |
|---|---|---|
| Unit | One class | One behaviour, possibly several classes |
| Collaborators | Replaced with test doubles | Real, unless slow or non-deterministic |
| Strength | Pinpoints which class failed | Survives refactoring between classes |
| Risk | Tests coupled to how classes call each other | A bug in a shared class fails many tests |

Most experienced teams lean sociable: use real objects for in-process logic (value objects, mappers, policies) and replace only what crosses a process boundary or is non-deterministic — databases, HTTP clients, message brokers, clocks, random number generators. This lesson follows that default; [[c13-when-not-to-mock]] argues it in detail.

## Arrange–Act–Assert {#c13-aaa-pattern}

**Arrange–Act–Assert (AAA)** is a layout for the body of a test: first **arrange** the objects and inputs the test needs, then **act** by calling the behaviour being tested exactly once, then **assert** that the outcome is what you expect. It is the same pattern as the Given–When–Then phrasing used in behaviour-driven development: *given* some state, *when* something happens, *then* this should be true.

The value of the pattern is readability. A reader can find the single line that matters (the act), see everything it depends on above it, and see the claims it is making below it. When a test fails at 2 a.m. on a build server, that clarity is what lets someone fix it in two minutes instead of twenty.

```java title="ShoppingCartTest.java"
import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;

class ShoppingCartTest {

    @Test
    void totalAppliesLoyaltyDiscountToSubtotal() {
        // Arrange
        var cart = new ShoppingCart(new LoyaltyPolicy(), 2 /* loyalty years */);
        cart.add(new Item("book", 6_000));
        cart.add(new Item("pen", 4_000));

        // Act
        long total = cart.totalCents();

        // Assert
        assertThat(total).isEqualTo(9_000);
    }
}
```

This needs JUnit 5 and AssertJ on the test classpath and assumes a small `ShoppingCart` class, so it is shown without output. Walk through it: the arrange block builds a cart for a two-year customer with a 10,000-cent subtotal; the act block computes the total; the assert block states the one expected fact. The comments are optional — many teams separate the three parts with a blank line instead.

### Rules that make AAA work

**One act per test.** If a test calls the behaviour, asserts, calls it again and asserts again, it is really two tests sharing a body. When it fails you cannot tell which behaviour broke, and the second half silently depends on the state the first half left behind. Split it.

**Assert one behaviour, not necessarily one assertion.** Checking that a created order has status `PAID`, the right total and one line item is one logical outcome expressed in three assertions. That is fine. What you avoid is a test that checks the discount rule *and* the shipping rule *and* the tax rule; those deserve three tests with three names.

**Keep the arrange block short and relevant.** If arranging takes thirty lines, the reader cannot tell which details matter. Move incidental construction into a helper or a **test data builder** — a small class with sensible defaults where the test overrides only what it cares about:

```java title="OrderBuilder usage (fragment)"
var order = anOrder().withTotalCents(50_000).withCountry("DE").build();
```

Everything not mentioned (customer name, creation time, currency) gets a valid default. The test now *says* that total and country are what matter for this behaviour.

**Name the test after the behaviour.** A name such as `test1` or `testCalculate` tells the reader nothing. Good names state the scenario and the expected result: `totalAppliesLoyaltyDiscountToSubtotal`, `rejectsOrderWhenCartIsEmpty`, or the `method_condition_expected` convention (`placeOrder_emptyCart_throws`). JUnit's `@DisplayName` lets you write a full sentence (see [[c13-nested-display-name]]).

**Assert on specifics.** `assertThat(total).isPositive()` passes for many wrong answers. `isEqualTo(9_000)` passes for exactly one. The more precise the assertion, the more bugs it catches — the idea behind [[c13-meaningful-assertions]].

### Testing exceptions and void methods

When the expected outcome is an exception, the act and assert merge into one statement, because the exception happens *during* the act:

```java title="Exception assertion (fragment)"
@Test
void rejectsNegativePrice() {
    var policy = new LoyaltyPolicy();

    var error = assertThrows(IllegalArgumentException.class,
            () -> policy.discountedCents(-1, 2));

    assertThat(error).hasMessageContaining("negative");
}
```

`assertThrows` runs the lambda, fails if it does not throw the given type, and returns the exception so you can check its message. Never write `try { ...; } catch (Exception e) { }` with no failure in the `try` branch: if nothing throws, the test passes for the wrong reason.

A method that returns `void` still has an observable outcome; you assert on that. If it changes state, call a query method afterwards (`cart.itemCount()`). If its job is to tell a collaborator something — send an email, publish an event — then the call to the collaborator *is* the outcome, and that is one of the legitimate uses of interaction verification covered in [[c13-verify-interactions]].

```quiz
Q: A test calls `cart.add(item)`, asserts the item count is 1, calls `cart.remove(item)`, then asserts the count is 0. What is the main problem?
- [ ] It uses two assertions, which AAA forbids
- [x] It has two acts, so it tests two behaviours and a failure does not say which one broke
- [ ] Remove should be tested with a mock
> AAA does not forbid several assertions about one outcome. The problem is two separate acts: the second half depends on state left by the first, and the test name can describe only one of them. Splitting into `addIncreasesCount` and `removeDecreasesCount` gives clear failures.
```

## Behavior vs Implementation Coupling {#c13-behavior-vs-implementation}

A test is **coupled to behaviour** when it checks what the code does as seen from outside — its return values, the state it leaves behind, the messages it sends across a boundary. A test is **coupled to implementation** when it checks how the code does it — which private helpers run, in what order internal collaborators are called, what intermediate data structures look like. The first kind protects you; the second kind punishes you every time you improve the code.

The reason this matters is what tests are *for*. A test suite should fail when behaviour breaks and stay green when behaviour is preserved. A refactoring is by definition a change that preserves behaviour. If your tests go red during a correct refactoring, they are producing **false positives**, and a team that sees enough false positives learns to "fix the tests" mechanically — at which point the suite stops catching real bugs too.

### An example of the difference

Consider a service that calculates a shipping quote by asking a rate table and then applying a discount:

```java title="ShippingQuoteService.java (fragment)"
class ShippingQuoteService {
    private final RateTable rates;

    ShippingQuoteService(RateTable rates) { this.rates = rates; }

    long quoteCents(Parcel parcel) {
        long base = rates.baseRateCents(parcel.zone());
        long weightCharge = rates.perKgCents(parcel.zone()) * parcel.kg();
        return applyBulkDiscount(base + weightCharge, parcel.kg());
    }

    private long applyBulkDiscount(long cents, int kg) {
        return kg >= 20 ? cents * 90 / 100 : cents;
    }
}
```

An implementation-coupled test, using Mockito, might look like this:

```java title="Implementation-coupled test (avoid)"
@Test
void quote() {
    when(rates.baseRateCents("EU")).thenReturn(500L);
    when(rates.perKgCents("EU")).thenReturn(100L);

    service.quoteCents(new Parcel("EU", 25));

    InOrder order = inOrder(rates);
    order.verify(rates).baseRateCents("EU");
    order.verify(rates).perKgCents("EU");
    verifyNoMoreInteractions(rates);
}
```

It never checks the price. It checks that two lookups happened in a particular order and nothing else was called. If someone later adds a `rates.zoneRates(zone)` method that returns both numbers in one call — a sensible performance improvement — this test fails although every customer still gets the same quote. Conversely, if someone breaks the discount so it gives 50% off, this test still passes.

The behaviour-coupled version asserts on the one thing callers care about:

```java title="Behaviour-coupled test (prefer)"
@Test
void parcelsOf20KgOrMoreGetTenPercentOff() {
    var rates = new FixedRateTable(Map.of("EU", new Rate(500, 100)));
    var service = new ShippingQuoteService(rates);

    long quote = service.quoteCents(new Parcel("EU", 25));

    assertThat(quote).isEqualTo(2_700);   // (500 + 25 * 100) * 0.9
}
```

`FixedRateTable` is a small hand-written **fake** — a working in-memory implementation of `RateTable`. The test survives any internal restructuring and fails the moment the price is wrong.

### How to tell which kind you are writing

Ask: **"Could a correct refactoring make this test fail?"** If yes, the test is coupled to implementation. Some concrete signals:

| Signal | Usually implementation-coupled | Behaviour-coupled alternative |
|---|---|---|
| Testing a private method via reflection or by making it package-private "for tests" | Yes | Test through the public method that uses it |
| `verify` on a query method (one that only returns data) | Yes | Assert on the result that used the data |
| `InOrder` / `verifyNoMoreInteractions` everywhere | Yes | Reserve for protocols where order truly matters |
| Asserting the exact SQL string or log text | Often | Assert the persisted state or the returned data |
| Asserting a returned value, a stored state, or a published event | No | — |

The rule behind the `verify` row is the distinction between **queries** (methods that return information and change nothing, such as `baseRateCents`) and **commands** (methods whose purpose is a side effect, such as `sendEmail` or `publish`). Stub queries and assert on what the code did with the answer; verify only commands that cross a boundary you own. A missing email is a real behavioural failure; a missing rate lookup is not, as long as the price is right.

### Private methods

"How do I test a private method?" is one of the most common beginner questions. The answer is: through the public method that calls it. A private method is an implementation detail by definition. If `applyBulkDiscount` is correct, `quoteCents` returns the right numbers for 19 kg and 20 kg — test those two cases. If a private method grows so complex that testing it through the public API is awkward, that is a design signal: extract it into its own class with its own public method (`BulkDiscountPolicy`) and test that class directly. The new class is a real unit with a real contract, not a back door.

> [!IMPORTANT] Observable behaviour includes outgoing commands
> Behaviour is not only return values. If the contract of `OrderService.place` is "charge the card and publish `OrderPlaced`", then verifying that the payment gateway was charged and the event published is a behaviour test. What makes interaction checks fragile is verifying internal, replaceable steps — not verifying the effects the outside world depends on.

```quiz
Q: A refactoring merges two repository calls into one, with no change in what users see. Twelve tests fail. What does this most likely indicate?
- [ ] The refactoring introduced a bug
- [x] The tests verify internal interactions instead of observable outcomes
- [ ] The tests need `lenient()` stubbing
> Since users see no change, the behaviour was preserved. Tests that fail on a behaviour-preserving change are coupled to implementation, typically by verifying query calls. `lenient()` only relaxes unused-stub checks; it does not address what the tests assert.
```

## Pure Domain / Pure Function Tests {#c13-pure-logic-tests}

A **pure function** is one whose result depends only on its arguments and which has no side effects: it does not read the clock, a database, a global variable or a random generator, and it does not write anything outside itself. Call it twice with the same arguments and you get the same answer twice. **Pure domain logic** extends the idea to classes: value objects, policies and state machines that work only on the data they are given.

Pure code is the easiest code in the world to test. There is nothing to arrange except inputs, nothing to replace with a double, no cleanup, and no possibility of flakiness. A pure test is a table of inputs and expected outputs. That makes the most effective testing strategy partly a *design* strategy: push decisions into pure code and keep the impure parts — I/O, time, randomness — thin and at the edges.

### Functional core, imperative shell

This design is often called **functional core, imperative shell**. The core decides; the shell gathers data, calls the core, and carries out the decision.

```mermaid title="Pure core surrounded by a thin I/O shell"
flowchart LR
    A["HTTP request"] --> S["Shell: load data, read clock"]
    S --> C["Core: pure decision"]
    C --> S2["Shell: save, send, respond"]
    DB[("Database")] --> S
    S2 --> DB
```

Here is a subscription-renewal rule written badly, with the decision tangled into I/O:

```java title="Tangled (hard to unit test)"
void renewIfDue(long subscriptionId) {
    Subscription s = repository.findById(subscriptionId).orElseThrow();
    if (LocalDate.now().isAfter(s.paidUntil().minusDays(3)) && !s.cancelled()) {
        paymentGateway.charge(s.customerId(), s.priceCents());
        repository.save(s.extendedByMonths(1));
    }
}
```

To test "renews three days before expiry" you must mock the repository, the gateway, and — worse — `LocalDate.now()`, which reads the real system clock. A test that passes today might fail tomorrow. Now extract the decision:

```java title="RenewalPolicy.java"
record RenewalPolicy(int daysBefore) {
    boolean isDue(Subscription s, LocalDate today) {
        return !s.cancelled() && today.isAfter(s.paidUntil().minusDays(daysBefore));
    }
}
```

`isDue` is pure: the date is an argument, not a hidden dependency. Its tests are plain:

```java title="RenewalPolicyTest.java (fragment)"
@Test
void dueWithinThreeDaysOfExpiry() {
    var policy = new RenewalPolicy(3);
    var sub = activeSubscriptionPaidUntil(LocalDate.of(2026, 3, 10));

    assertThat(policy.isDue(sub, LocalDate.of(2026, 3, 8))).isTrue();
    assertThat(policy.isDue(sub, LocalDate.of(2026, 3, 7))).isFalse();
}
```

The boundary is exact: on 8 March, `paidUntil - 3 days` is 7 March, and 8 March is after it; on 7 March it is not. The shell now asks the policy, and only needs a couple of sociable or integration tests to confirm it is wired correctly. When the shell must know the time, inject a `java.time.Clock` instead of calling `LocalDate.now()` directly, and pass `Clock.fixed(...)` in tests — the technique is covered in [[c13-clock-time]].

### What belongs in the pure core

Good candidates are calculations (prices, taxes, scores), validation rules, state transitions (`order.cancel()` returning a new state or throwing if not allowed), mappings between representations, and parsing. Records and immutable value objects ([[c1-immutability]]) are natural fits because they cannot be changed behind the test's back.

Pure tests should make up the bulk of a healthy unit suite. They are also where boundary analysis pays off most: for each rule, test just below, at, and just above every threshold, plus empty, zero, negative and maximum values. The next section shows how to do that without copy-pasting tests.

## Parameterized & Property-Style Inputs {#c13-parameterized-tests}

A **parameterized test** is one test method run several times with different arguments. Instead of five near-identical tests that differ only in their numbers, you write the logic once and supply a table of cases. A **property-style test** goes further: instead of listing cases, you state a rule that must hold for *all* inputs (a **property** or **invariant**) and let a generator try many inputs, often hundreds, looking for one that breaks it.

Both exist because edge cases are where bugs live, and writing a separate method per edge case is tedious enough that people skip them.

### Parameterized tests in JUnit 5

JUnit's `@ParameterizedTest` (in the `junit-jupiter-params` artifact, included in the `junit-jupiter` aggregate) replaces `@Test` and takes its arguments from a **source** annotation:

```java title="LoyaltyPolicyTest.java"
import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LoyaltyPolicyTest {

    private final LoyaltyPolicy policy = new LoyaltyPolicy();

    @ParameterizedTest(name = "{0} cents after {1} years -> {2}")
    @CsvSource({
        "10000, 0, 10000",   // no discount
        "10000, 1,  9500",
        "10000, 4,  8000",   // reaches the cap
        "10000, 9,  8000",   // stays at the cap
        "    0, 3,     0",
        "  999, 1,   950"    // integer division truncates 49.95 to 49
    })
    void appliesFivePercentPerYearCappedAtTwenty(long cents, int years, long expected) {
        assertThat(policy.discountedCents(cents, years)).isEqualTo(expected);
    }
}
```

Each row becomes its own test invocation in the report, named by the `name` pattern (`{0}`, `{1}` refer to arguments by position), so a failure says exactly which row broke. JUnit converts the CSV strings to `long` and `int` automatically.

The common sources are:

| Source | Supplies | Typical use |
|---|---|---|
| `@ValueSource(ints = {...})` | One argument per invocation, literal values | Many invalid inputs that should all be rejected |
| `@CsvSource` / `@CsvFileSource` | Several arguments per row | Input/expected tables |
| `@EnumSource(Status.class)` | Each enum constant (optionally filtered) | "Every status except X behaves like Y" |
| `@MethodSource("cases")` | A static method returning `Stream<Arguments>` | Complex objects that do not fit in CSV |
| `@NullSource`, `@EmptySource`, `@NullAndEmptySource` | `null` and/or an empty string or collection | Blank-input validation |

Parameterize when the cases share **one rule**. If different rows need different arrange steps or different kinds of assertion, they are different behaviours and should be separate tests; forcing them into one table with `if` statements inside the test makes it unreadable.

### Choosing the rows: boundary analysis

A parameterized table is only as good as its rows. For each rule, look for **equivalence classes** (ranges of input that should behave the same) and test one value from each plus the **boundaries** between them. The loyalty rule has classes "0 years", "1–3 years (5% steps)", "4+ years (capped)". Boundaries sit at 0, 3, 4 and very large years. Add the value classes for price — zero, small, odd (rounding), and very large — and you have a table that probes every decision in the code.

### Property-style testing

Example tables check the cases you thought of. Bugs often hide in cases you did not think of. A property-style test states something that must always be true and checks it against many generated inputs. For the discount function, two properties are obvious: the result never exceeds the original price, and it is never less than 80% of it.

Here is a property check written in plain Java so you can run it. It uses a fixed seed so the run is repeatable:

```java title="Props.java"
import java.util.Random;

public class Props {
    static long discountedCents(long cents, int loyaltyYears) {
        int percent = Math.min(loyaltyYears * 5, 20);
        return cents - (cents * percent) / 100;
    }

    public static void main(String[] args) {
        Random random = new Random(42);  // fixed seed: the run is repeatable
        for (int i = 1; i <= 1_000; i++) {
            long cents = random.nextLong(0, Long.MAX_VALUE);
            int years = random.nextInt(0, 30);
            long result = discountedCents(cents, years);
            // Properties that must hold for every input, whatever the exact value
            boolean neverIncreases = result <= cents;
            boolean atMost20PercentOff = result >= cents - cents / 5 - 1;
            if (!neverIncreases || !atMost20PercentOff) {
                System.out.println("Counterexample after " + i + " tries: cents=" + cents
                        + ", years=" + years + ", result=" + result);
                return;
            }
        }
        System.out.println("1000 random cases passed");
    }
}
```

```output
Counterexample after 3 tries: cents=2555597905911497398, years=19, result=2597880646940484466
```

The example table passed every row, yet within three random tries the property check found a real bug: for very large prices, `cents * percent` overflows `long`, wraps around to a negative number, and the "discounted" price comes out *higher* than the original. No hand-written row used a price near `Long.MAX_VALUE`. The fixes are to validate a sensible maximum price, or compute with `Math.multiplyExact` (which throws on overflow) or `BigDecimal`.

Dedicated libraries do this properly. In Java, **jqwik** is a test engine for the JUnit Platform: you annotate a method with `@Property` and its parameters with `@ForAll`, it generates inputs (deliberately including edge values such as 0, -1 and `Long.MAX_VALUE`), and when it finds a failure it **shrinks** the input to the smallest counterexample it can, so the report shows a simple failing input rather than an arbitrary 19-digit number. It also reports the seed so a failure can be replayed.

Good properties to look for include: round trips (`parse(format(x)) == x`), invariants (a sorted list has the same elements and is ordered), comparison with a simple reference implementation, and monotonicity (more loyalty years never makes the price higher). Property tests complement example tests rather than replacing them: examples document specific, readable expectations; properties explore the space you did not think to list.

```quiz
Q: Why should a property-style test use a reported or fixed random seed?
- [ ] Random inputs are faster with a seed
- [x] So a failing input can be reproduced exactly and the test stays deterministic when replayed
- [ ] Without a seed Java's Random throws an exception
> A test that fails only sometimes, with no way to recreate the input, is a flaky test. Libraries such as jqwik print the seed of a failing run so you can replay it, and the shrunk counterexample can be copied into an example-based regression test.
```

## Unit-Test Anti-Patterns {#c13-unit-anti-patterns}

An **anti-pattern** is a habit that looks reasonable but causes predictable damage. Unit-test anti-patterns make a suite slow, flaky, brittle or — worst of all — green while the code is broken. Recognising them by name lets you spot them in code review. Each one below comes with the symptom you will see, the cause, and the fix.

### Testing the mock instead of the code

**Symptom:** the test stubs a collaborator to return `X`, calls the method, and asserts the result is `X`. Nothing the code under test does could make it fail. A variation is mocking the class under test itself, or stubbing so much of it with a spy that the real logic never runs.

**Fix:** ask "what bug would make this fail?". If the answer is "none", delete it or rewrite it to assert on a transformation the code performs. Never mock the **system under test (SUT)** — the class whose behaviour you are checking.

### Over-mocking and over-specification

**Symptom:** every collaborator is a mock, including value objects and simple helpers; every call is verified; tests break on every refactoring. This is the implementation coupling described in [[c13-behavior-vs-implementation]], applied wholesale.

**Fix:** use real objects for in-process logic, fakes for repositories, and mocks only for boundary commands. The guidance is collected in [[c13-when-not-to-mock]].

### Shared mutable state between tests

**Symptom:** tests pass alone but fail when run together, or fail only in a certain order or only when the build enables parallel execution. The cause is state that survives between tests: a `static` list, a singleton cache, a shared fixture object that one test mutates, or a system property one test sets and never restores.

**Fix:** create fresh state per test (JUnit already creates a new test-class instance for each test method, so instance fields set in `@BeforeEach` are safe — see [[c13-junit5-lifecycle]]). Avoid `static` mutable fields in tests and in production code. Restore anything global in `@AfterEach`. The trade-offs of sharing are discussed in [[c13-shared-fixtures]].

### Hidden non-determinism: time, randomness, concurrency

**Symptom:** a test that fails once a month, around midnight, at month end, or on a slower CI machine. Typical causes are calling `LocalDate.now()` or `System.currentTimeMillis()`, using an unseeded `Random`, relying on `HashMap` iteration order, or `Thread.sleep(100)` "to let the background task finish".

**Fix:** inject a `Clock` and a seeded or injected random source; compare collections in an order-insensitive way when order is not part of the contract; replace sleeps with condition polling (Awaitility, see [[c13-awaitility]]) or, better, test the logic synchronously and keep concurrency in a thin shell. Flakiness is treated at length in [[c13-flaky-tests]].

### Assertion-free and weak-assertion tests

**Symptom:** a test that calls the code and asserts nothing ("it didn't throw"), or asserts only `isNotNull()`. It raises **code coverage** — the percentage of lines executed by tests — without checking anything. Coverage measures what ran, not what was verified ([[c13-coverage-quality]]).

**Fix:** every test asserts a specific expected outcome. Mutation testing ([[c13-mutation-testing]]) detects weak tests automatically by changing the code (for example, `>=` to `>`) and checking that some test fails.

### Swallowed failures

**Symptom:** a `try/catch` in the test that catches `Exception` (or even `AssertionError`) and logs it. JUnit fails a test by an exception escaping the method; catch it and the test passes.

**Fix:** let exceptions propagate. Use `assertThrows` when an exception is the expected outcome.

### Logic in tests

**Symptom:** loops, `if` statements or calculations inside the test that mirror the production code: `assertEquals(price - price * pct / 100, policy.apply(price))`. If the formula is wrong in production, the same wrong formula in the test agrees with it.

**Fix:** assert against literal expected values worked out independently (`9_000`), and let parameterized tests handle repetition.

### Slow "unit" tests

**Symptom:** a test class that starts a Spring application context, an embedded database or a web server for logic that needs none of them. One such test costs seconds; hundreds make the suite too slow to run on every save, and developers stop running it.

**Fix:** construct the class directly with `new`, passing doubles to its constructor. Reserve Spring test slices and `@SpringBootTest` ([[c13-spring-boot-testing]]) for checking wiring, configuration and integration.

### The anti-pattern map

| Anti-pattern | Main damage | Fix in one line |
|---|---|---|
| Testing the mock | False confidence | Assert on what the SUT computes |
| Over-mocking / over-verifying | Brittle on refactor | Real objects and fakes; verify only boundary commands |
| Shared mutable state | Order-dependent flakiness | Fresh fixture per test, no static mutation |
| Time, randomness, sleeps | Intermittent failures | Inject `Clock` and seeds; poll, do not sleep |
| No or weak assertions | Green while broken | Assert specific values; try mutation testing |
| Swallowed exceptions | Green while broken | Let exceptions escape; use `assertThrows` |
| Logic in tests | Bug mirrored in test | Literal expected values |
| Heavy context in unit tests | Slow feedback | `new` the class; keep containers for integration tests |

```quiz
Q: A test suite passes on developers' laptops but fails about one run in twenty on CI, always in a different test. Which cause is most likely?
- [ ] An assertion with the wrong expected value
- [x] Shared mutable state or hidden time/ordering dependence between tests
- [ ] Testing private methods
> A wrong expected value fails every run. Failures that move between tests and appear only sometimes point to non-determinism: state leaking between tests (worse under parallel execution or different ordering) or dependence on time, randomness or thread timing.
```

## How it works when you run the suite

When you run `mvn test` or `gradle test`, the build tool compiles `src/test/java` against your production classes plus test libraries, then hands the compiled classes to the **JUnit Platform**. The platform asks each registered test engine (Jupiter for JUnit 5 tests) to discover test methods, then executes them. For each test method, Jupiter creates a fresh instance of the test class, runs setup methods, runs the test, and records the outcome: a test **passes** if the method returns normally, **fails** if an `AssertionError` (or any other exception) escapes, and is **aborted** (reported as skipped) if an assumption is not met. The build tool collects the results into reports and fails the build if any test failed.

Nothing about a unit test is special to the JVM — it is ordinary Java code calling ordinary Java code in one process. That is precisely why it is fast: no network round-trips, no process startup beyond the one JVM, and no disk access.

## In real systems

In a typical Spring Boot service, unit tests cover domain classes, validators, mappers and services, each constructed with `new` and given fakes or mocks for repositories and clients. They run in the first CI stage on every push and are expected to finish within a few minutes for the whole module. Teams commonly adopt these practices:

- **Every bug fix starts with a failing test.** Reproduce the bug as a unit test, watch it fail, fix the code, watch it pass. The test then guards against regression forever.
- **Tests live next to the code they test** (`src/test/java` mirrors the package structure), so package-private helpers are reachable without opening up public APIs.
- **Test-driven development (TDD)** — writing the test before the code — is used by some teams for logic-heavy code because it forces the design toward small, pure, injectable units.
- **Fast suites are protected.** Slow tests are tagged and moved to a later stage so the unit stage stays quick ([[c13-fast-feedback]]).

## Trade-offs and alternatives

Unit tests are cheap to write and run, give precise failure locations and make refactoring safe. Their limit is scope: they cannot tell you that a Hibernate mapping is wrong, that a SQL query uses a column that does not exist, that JSON serialisation renames a field, or that two services disagree on a contract. Doubles can also drift from reality — a mock that returns data the real dependency never would lets a unit test pass while production fails.

| Need | Better tool |
|---|---|
| Logic, rules, edge cases | Unit tests |
| ORM mappings and queries | `@DataJpaTest` with a real database ([[c13-datajpatest]], [[c13-testcontainers]]) |
| HTTP layer, validation, JSON | `@WebMvcTest` / MockMvc ([[c13-mockmvc]]) |
| Wiring and configuration | `@SpringBootTest` ([[c13-springboottest]]) |
| Cross-service compatibility | Contract tests ([[c13-contract-testing]]) |
| Legacy code with no tests | Characterisation tests: record current outputs first, then refactor |

## Common mistakes

- **Believing 100% coverage means well tested.** Coverage shows what executed, not what was checked. A test with no assertions gives coverage and no protection.
- **Thinking unit tests need a database.** If a test needs a real database, it is an integration test. Give the unit a fake repository or extract the logic into pure code.
- **Copying production logic into the expected value.** Work out expected values by hand.
- **Using `double` for money and comparing with `==`.** `0.1 + 0.2` is not `0.3` in binary floating point; use integer cents or `BigDecimal`, or compare doubles with a tolerance.
- **Testing getters and setters.** They have no logic; test the behaviour that uses them.
- **Ignoring the unhappy path.** Null, empty, negative, duplicate and maximum inputs are where production bugs come from.

## Interview perspective

**"What is the difference between a unit test and an integration test?"** A unit test exercises logic in isolation, in memory, in milliseconds, with collaborators that cross process boundaries replaced. An integration test checks that real components work together — the application against a real database, broker or HTTP layer. Strong answers add *why* you want both: unit tests for logic and edge cases at volume, integration tests for the wiring that unit tests cannot see.

**"How do you test a private method?"** Through the public API that uses it. If that is awkward, the private method probably deserves to be its own class. Mentioning that reflection-based tests break on refactoring shows you understand behaviour vs implementation coupling.

**"How do you test a method that returns `void`?"** Assert on the state it changed through a public query, or, if its purpose is a side effect on a collaborator, verify that command on a mock or inspect a fake.

**"When is mocking harmful?"** When it couples tests to implementation (verifying queries, call order), when the mock behaves differently from the real dependency, or when it replaces in-process logic that would be cheaper to use for real. Follow-ups often ask about "too many mocks" — a class needing six mocks usually has too many responsibilities.

**"How do you make tests that use time deterministic?"** Inject `java.time.Clock` and use `Clock.fixed` in tests.

## Practice

1. Write a parameterized test table for a password rule: 8–64 characters, at least one digit, no spaces. List the equivalence classes and boundaries first, then the rows.
2. Take a service method that calls `LocalDateTime.now()` and an email sender inside an `if`. Refactor it into a pure policy plus a thin shell, and write unit tests for the policy only.
3. Review a test that verifies four repository calls and asserts nothing about the result. Rewrite it to assert on behaviour, keeping at most one `verify` for a boundary command.
4. Write a property for a function that removes duplicates from a list while preserving first-occurrence order, and check it against 1,000 random lists with a fixed seed.

## Quick revision {#quick-revision}

- Unit test: one behaviour, in memory, milliseconds, deterministic, no network, database, file system or real clock.
- Solitary tests double every collaborator; sociable tests use real in-process collaborators and double only boundaries. Most teams lean sociable.
- AAA: Arrange inputs, Act once, Assert the outcome. One behaviour per test; several assertions about one outcome are fine.
- Name tests after behaviour; use test data builders to keep arrange blocks short.
- `assertThrows` for expected exceptions; never catch and ignore.
- Test behaviour (returns, state, boundary commands), not implementation (private methods, query calls, call order).
- A correct refactoring should not break tests. Stub queries, verify commands.
- Pure functions need no doubles; push decisions into a pure core, keep I/O and time in a thin shell, inject `Clock`.
- `@ParameterizedTest` with `@CsvSource`, `@ValueSource`, `@EnumSource`, `@MethodSource`, `@NullAndEmptySource`; rows from equivalence classes and boundaries.
- Property-style tests check invariants over generated inputs; jqwik adds edge-value generation, shrinking and seed replay.
- Anti-patterns: testing the mock, over-mocking, shared mutable state, time and sleeps, weak assertions, swallowed exceptions, logic in tests, heavy contexts.

## Key takeaways {#key-takeaways}

- A unit test is worth having only if it is fast, isolated and deterministic; lose any one of those and the suite stops being run or trusted.
- Arrange–Act–Assert with one act per test and a behaviour-describing name makes failures readable in seconds.
- Tests should fail when behaviour breaks and stay green when it is preserved; coupling to implementation details produces false alarms that erode trust.
- Designing logic as pure functions is the single biggest lever for easy testing.
- Parameterized tests cover boundaries cheaply; property-style tests find the cases you did not think of, such as overflow.
- Unit tests complement, not replace, integration and contract tests that check the wiring they cannot see.
