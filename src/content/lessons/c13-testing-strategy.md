---
summary: A testing strategy decides which tests to write, at which level, and when they run, so that a team gets the most confidence for the least time and maintenance. You will learn the test pyramid and the shapes that challenge it, how to choose what is worth testing, how to spend testing effort by risk, and how to keep feedback fast enough that tests actually change how you work.
difficulty: intermediate
minutes: 55
objectives:
  - Explain the test pyramid, the ice-cream-cone anti-pattern, and why each level has a different cost and confidence
  - Decide what to test and what not to test, testing behaviour rather than implementation
  - Rank features by likelihood and impact of failure to choose where testing effort goes
  - Design a feedback pipeline in which most failures are reported within minutes
  - Compare the pyramid with the testing trophy and honeycomb and choose a shape for a given system
---

## Introduction

Every team agrees that tests are good. Fewer teams can say *which* tests they should write. Without a strategy, test suites tend to drift into one of two bad states. In the first, the team writes almost no tests because "they take too long", and every release is a gamble that someone checks by clicking through the app. In the second, the team writes lots of tests, but they are the wrong kind: slow end-to-end scripts that take an hour, fail randomly, and break whenever a button is renamed. Developers stop running them, then stop trusting them.

A **testing strategy** is the set of decisions that avoids both: what kinds of tests exist in the codebase, what each kind is responsible for, roughly how many of each, what is deliberately not tested, and when each kind runs. The goal is not maximum coverage. The goal is **confidence that a change is safe to ship, delivered quickly and cheaply enough that developers rely on it**.

This lesson is the foundation for the rest of the testing module. Later lessons cover the tools — [[c13-unit-testing]], [[c13-mockito]], [[c13-integration-testing]], [[c13-testcontainers]], [[c13-contract-testing]] — and this one explains how they fit together.

## Before you start

- Basic Java — classes, methods, exceptions. Familiarity with JUnit helps but is not required; [[c13-junit]] covers it.
- A rough idea of a backend service: controllers, services, a database, calls to other services. Spring Boot examples appear briefly; [[c13-spring-boot-testing]] covers them fully.
- Optional: [[c12-slos]] — risk and error budgets connect testing effort to reliability.

## The intuition

Think about how a car is checked. Each part is tested on a bench as it is made: the brake pads for friction, the bolts for strength. These tests are quick, cheap and precise — if one fails, you know exactly which part is bad. Then assemblies are tested: does the brake system stop a wheel? Fewer of these, more expensive. Finally, a test driver takes a few finished cars around a track. That catches problems no bench test can — but it is slow, costly, and when something feels wrong it can take a while to find out why.

No manufacturer tests only on the track; it would be too slow and too vague. None tests only on the bench; parts that pass individually can still fail together. The strategy is a mix, with many cheap precise checks and a few expensive realistic ones. Software testing works the same way. The analogy stops working at one point: car parts are mostly independent, whereas software "parts" share data, configuration and network calls, so in some systems most bugs live in the connections — which is exactly the argument behind the trophy and honeycomb shapes later.

## Test pyramid vs ice-cream cone {#c13-test-pyramid}

The **test pyramid**, popularised by Mike Cohn and later by Martin Fowler's writing, is a picture of how many tests to have at each level:

```mermaid title="The test pyramid"
flowchart TB
    E2E["End-to-end tests: few, slow, realistic"]
    INT["Integration tests: some, medium speed"]
    UNIT["Unit tests: many, fast, precise"]
    E2E --- INT --- UNIT
```

The three levels differ in **scope** — how much real code and infrastructure each test exercises.

A **unit test** checks one small piece of logic — usually a class or a function — in isolation. It runs in memory, with no database, network or file system, and takes milliseconds. When it fails, the cause is almost always in the few lines it covers.

An **integration test** checks that a piece of your code works correctly with something real it depends on: the database, a message broker, the HTTP layer, Spring's configuration. It might start a PostgreSQL container and run a repository against it. It takes hundreds of milliseconds to seconds.

An **end-to-end (E2E) test** drives the whole deployed system as a user or client would — through the UI or the public API, across every service. It catches problems no other level can, such as misconfigured routing between services. It takes seconds to minutes and depends on many moving parts.

Each step up the pyramid trades along the same axes:

| | Unit | Integration | End-to-end |
|---|---|---|---|
| Speed | Milliseconds | Hundreds of ms to seconds | Seconds to minutes |
| Confidence that the real system works | Low per test | Medium | High |
| Failure precision | Exact lines | A component and its boundary | "Something somewhere" |
| Flakiness risk | Very low | Low to medium | High |
| Cost to write and maintain | Low | Medium | High |

The pyramid's argument follows from this table: since lower-level tests are faster, more precise and more stable, **push each check down to the lowest level that can catch the bug**. Test pricing rules in unit tests, not by clicking through checkout. Test the SQL query against a real database in an integration test, not through the UI. Keep a small number of E2E tests for the critical journeys that only a full system can verify.

The opposite shape is the **ice-cream cone** anti-pattern: few unit tests, some integration tests, many E2E or UI tests, and often a large "scoop" of manual testing on top. It usually grows by accident — a QA team automates its manual scripts through the UI, or code is hard to unit-test because logic lives in controllers. The symptoms are recognisable: the suite takes an hour or more, it runs only nightly, failures are random enough that people click "re-run", and a failure says "checkout broke" without saying where. Teams in this state test less often and release less often, which is the opposite of what tests are for.

The pyramid is a heuristic, not a ratio to hit. Its lasting lesson is about **cost and feedback**, not about exact proportions — a point the trophy section returns to.

## What to test vs what not to test {#c13-what-to-test}

Tests cost time to write, time to run and time to maintain whenever code changes. A test earns its place if it is likely to catch a bug that matters, or makes a future change safe. Some code clearly deserves tests; some clearly does not.

**Test:**

- **Business rules and decisions** — pricing, discounts, permissions, state transitions, validation. These are where bugs cost money.
- **Boundaries and edge cases** — empty input, zero, the maximum, the exact threshold where a rule changes, `null`, negative numbers, time zones and daylight-saving changes.
- **Error handling** — what happens when input is invalid or a dependency fails. These paths run rarely in development and so hide bugs.
- **Your queries and mappings against the real database** — JPA mappings, custom SQL, constraints. These fail in ways mocks cannot reproduce.
- **Contracts at service boundaries** — the shape of the JSON you send and receive ([[c13-contract-testing]]).
- **Bugs you have fixed** — a regression test that reproduces the bug before the fix proves the fix and prevents its return.

**Usually do not test:**

- **Framework and library behaviour** — that Spring injects a bean or that `ArrayList.add` works. Their authors test them.
- **Trivial code with no logic** — getters, setters, constructors that only assign fields, Lombok-generated code. A test here repeats the code.
- **Private methods directly.** Test them through the public behaviour that uses them; if a private method feels like it needs its own tests, it may belong in its own class.
- **Implementation details** — which internal method was called how many times, the order of internal steps. These tests break on every refactor without catching bugs.

The last point is the most important principle in this section: **test behaviour, not implementation** ([[c13-behavior-vs-implementation]]). A behaviour test says "given this input, the observable result is this". An implementation test says "the code calls `repository.findById` then `mapper.toDto`". The first survives refactoring and fails only when behaviour changes. The second fails whenever code is restructured, even when it still works — so it produces work without producing confidence.

Here is a complete example. The production method is pure logic, so tests are cheap and thorough. To keep it runnable without JUnit on the classpath, a tiny `check` helper stands in for JUnit's `assertEquals`; in a real project these would be `@Test` methods.

```java title="DiscountTest.java"
import java.math.BigDecimal;
import java.math.RoundingMode;

public class DiscountTest {
    // Production code: pure logic, no I/O, so it is cheap to test exhaustively.
    static BigDecimal discountedTotal(BigDecimal subtotal, int loyaltyYears) {
        if (subtotal.signum() < 0) throw new IllegalArgumentException("negative subtotal");
        int percent = Math.min(loyaltyYears * 5, 20);          // 5% per year, capped at 20%
        BigDecimal factor = BigDecimal.valueOf(100 - percent).movePointLeft(2);
        return subtotal.multiply(factor).setScale(2, RoundingMode.HALF_EVEN);
    }

    static int passed, failed;

    static void check(String name, Object expected, Object actual) {
        if (expected.equals(actual)) { passed++; System.out.println("PASS " + name); }
        else { failed++; System.out.println("FAIL " + name + ": expected " + expected
                + " but was " + actual); }
    }

    public static void main(String[] args) {
        check("new customer pays full price",
              new BigDecimal("100.00"), discountedTotal(new BigDecimal("100"), 0));
        check("two years gives 10%",
              new BigDecimal("90.00"), discountedTotal(new BigDecimal("100"), 2));
        check("cap at 20% (boundary: 4 years)",
              new BigDecimal("80.00"), discountedTotal(new BigDecimal("100"), 4));
        check("cap at 20% (beyond: 10 years)",
              new BigDecimal("80.00"), discountedTotal(new BigDecimal("100"), 10));
        check("rounding of cents",
              new BigDecimal("9.32"), discountedTotal(new BigDecimal("9.81"), 1));
        try {
            discountedTotal(new BigDecimal("-1"), 0);
            check("negative subtotal rejected", "exception", "no exception");
        } catch (IllegalArgumentException e) {
            check("negative subtotal rejected", "exception", "exception");
        }
        System.out.println(passed + " passed, " + failed + " failed");
    }
}
```

```output
PASS new customer pays full price
PASS two years gives 10%
PASS cap at 20% (boundary: 4 years)
PASS cap at 20% (beyond: 10 years)
PASS rounding of cents
PASS negative subtotal rejected
6 passed, 0 failed
```

Look at which cases were chosen. Zero years is the lower edge. Two years is an ordinary case. Four years is exactly where the cap starts, and ten years is beyond it — together they catch an off-by-one in the cap. The rounding case checks that 9.81 × 0.95 = 9.3195 becomes 9.32, which catches a missing `setScale`. The last case covers error handling. None of the tests checks *how* the discount is computed — `Math.min`, `movePointLeft` — only the result, so the method can be rewritten freely. Note also the use of `BigDecimal` with string constructors: `new BigDecimal("90.00")` and `new BigDecimal("90.0")` are not `equals`, because `equals` compares scale, which is exactly the kind of detail a test exposes.

## Risk-based test selection {#c13-risk-based-testing}

No team has time to test everything to the same depth. **Risk-based testing** spends effort in proportion to risk, where **risk = likelihood of failure × impact of failure**.

**Likelihood** is higher for code that is complex (many branches, concurrency, date arithmetic), changes often, was written in a hurry, depends on external systems, or has had bugs before. **Impact** is higher for code that touches money, security, personal data, or data that cannot be recovered, and for features many users depend on.

A simple matrix makes the decision visible:

| Feature | Likelihood | Impact | Risk | Testing depth |
|---|---|---|---|---|
| Payment capture and refunds | Medium | Very high | High | Unit for all rules, integration with provider sandbox, contract tests, one E2E journey |
| Permission checks on admin API | Medium | Very high | High | Unit tests for each role × action, integration tests through security filters |
| Discount calculation | High (changes monthly) | High | High | Thorough unit tests with boundaries; property-based tests |
| Order history page | Low | Medium | Medium | Integration test of the query; one UI smoke test |
| "About us" page | Very low | Low | Low | Smoke check only |

Risk also decides **which tests to run for a given change**, not only which to write. A change to the discount module should run its unit tests on every save and the checkout integration tests before merging; a change to the about page does not need the payment suite. Build tools support this — Gradle and Maven run only affected modules, and some CI systems select tests from the changed files. Selection must be conservative: if you cannot tell which tests a change affects (shared configuration, a library upgrade), run everything.

Risk is not only about code. Ask what would hurt most if it broke in production *and* would be noticed late. Silent data corruption — a wrong rounding that underbills customers for a month — is worse than a visible crash that is reverted in ten minutes. This is why correctness of money and data deserves more tests than UI polish, and why monitoring in production ([[c13-shift-left-right]]) complements tests: some risks are cheaper to detect fast than to prevent completely.

## Fast feedback loops {#c13-fast-feedback}

A test only changes behaviour if its result reaches the developer while they still remember the change. A failure reported in five seconds is fixed in a minute; the same failure reported the next morning, mixed with twenty other commits, takes an hour of investigation. **Feedback speed** is therefore a design goal of the strategy, not a side effect.

Organise tests into stages by how long they take, and run each stage at the point where its delay is acceptable:

```mermaid title="Feedback stages, fastest first"
flowchart LR
    A["Save: unit tests for changed module, seconds"] --> B["Pre-push or PR: all unit + integration, under 10 min"]
    B --> C["Merge to main: E2E smoke + contracts"]
    C --> D["Nightly: full E2E, load, mutation"]
    D --> E["Production: canary, synthetic probes, SLO alerts"]
```

Practical targets many teams use: unit tests for a module run in seconds; the pull-request pipeline finishes in under about 10 minutes; anything slower runs after merge or nightly ([[c13-pr-vs-nightly]]). The exact numbers matter less than the ordering — **fastest, most likely to fail tests first**, so the pipeline fails early.

Ways to keep feedback fast:

- **Keep logic in pure, unit-testable code**, so most checks need no Spring context or database. A class like `discountedTotal` above tests in microseconds.
- **Share expensive setup.** Spring caches application contexts between test classes that use the same configuration ([[c13-context-caching]]); Testcontainers can reuse one database container across tests.
- **Parallelise and shard.** Run test classes in parallel; split the suite across CI machines ([[c13-test-sharding]]).
- **Avoid sleeps.** Waiting with `Thread.sleep` is both slow and flaky; wait for a condition instead ([[c13-awaitility]]).
- **Remove flaky tests from the fast path** and fix them. A test that fails randomly destroys trust in every failure ([[c13-flaky-tests]]).

Speed is not only about the suite's runtime. **Clear failure messages** are part of feedback: `expected 80.00 but was 85.00` from a test named "cap at 20% (boundary: 4 years)" tells the developer what broke without opening the code. A test named `test3` with a bare `assertTrue` does not.

## Testing trophy and honeycomb variants {#c13-testing-trophy}

The pyramid was drawn when integration tests meant slow, shared test environments. Two later shapes argue that the balance should shift for many modern systems.

The **testing trophy**, proposed by Kent C. Dodds for JavaScript front-end applications, has four layers from bottom to top: **static** checks (type checker, linter), a modest layer of **unit** tests, the largest layer of **integration** tests, and a small cap of **E2E** tests. Its argument is "the more your tests resemble the way your software is used, the more confidence they can give you." In a UI, testing a component together with its children and a mocked network catches more real bugs than testing each tiny function alone, and modern tools make those tests fast.

The **testing honeycomb**, described by Spotify engineers for microservices, has a few **implementation-detail** tests (their name for narrow unit tests), many **integrated** tests, and few **integration** tests across multiple services. Their observation: in a microservice, the service is often thin — it receives a request, reads and writes a database, calls another service. The logic that can go wrong lives mostly in those interactions, so a test that starts the service with a real database (via Testcontainers) and calls its HTTP API gives far more confidence per test than unit tests of thin classes with every collaborator mocked.

| Shape | Largest layer | Best fit |
|---|---|---|
| Pyramid | Unit | Logic-heavy code: domain models, pricing engines, libraries, algorithms |
| Trophy | Integration (plus static checks) | Front-end apps, especially React with Testing Library |
| Honeycomb | Service-level integrated tests | Thin microservices that mostly move data between HTTP, DB and messages |

These shapes disagree less than they seem. All of them agree on three things: E2E tests should be few; static analysis and types are a cheap first layer of defence; and tests that only verify mocks interacting with mocks give little confidence ([[c13-when-not-to-mock]]). The real disagreement is about where the bulk of tests go, and the honest answer is **"where your bugs are"**. A service with a rich pricing engine needs a pyramid for that engine; the same service's thin REST layer may be best covered honeycomb-style. One codebase can have different shapes in different modules.

What changed to make integration-heavy shapes practical is tooling. Testcontainers starts a real PostgreSQL in a few seconds; Spring's test slices ([[c13-datajpatest]], [[c13-webmvc-test]]) start only part of the context. The pyramid's cost argument still holds — just with different costs than in 2009.

## In real systems

A typical Spring Boot service in a well-run team has: static analysis and formatting checks in the build ([[c13-static-analysis-tests]]); hundreds of fast unit tests for domain logic; tens of integration tests using Testcontainers for repositories and messaging; slice tests for controllers; consumer-driven contract tests with the services it talks to; a handful of E2E smoke tests that run after deployment to staging; and production checks — canary analysis and synthetic probes — that catch what tests cannot. The PR pipeline runs everything except the E2E and load tests in under ten minutes. Ownership is explicit ([[c13-test-ownership]]): the team that owns the code owns its tests, including the E2E ones.

## Trade-offs and alternatives

More tests are not automatically better: each adds runtime and maintenance. Coverage percentages measure what code ran, not whether results were checked, so a high number can hide weak tests ([[c13-coverage-quality]]; mutation testing in [[c13-mutation-testing]] measures that better). Heavy mocking makes unit tests fast but can make them confirm assumptions rather than behaviour. Integration tests catch more but need Docker in CI and more careful data setup. E2E tests are the only check of the whole system but are slow and flaky; production monitoring can cover some of what they would. Manual exploratory testing still has a place for usability and unknown unknowns — just not as the regression safety net.

## Common mistakes

- **Building an ice-cream cone.** Automating manual UI scripts produces slow, flaky suites; move checks down to the lowest level that catches the bug.
- **Chasing a coverage number.** Tests written to raise coverage often assert nothing useful.
- **Testing implementation details.** Verifying internal calls makes every refactor break tests without finding bugs.
- **Mocking what you do not own.** Mocking the database or an HTTP client tests your guess about it; use a real instance or a contract test.
- **Equal effort everywhere.** Spending the same time on an About page as on payments ignores risk.
- **Ignoring flaky tests.** Each "just re-run it" teaches the team to ignore red builds.
- **Running everything nightly only.** Feedback the next morning is too late to change behaviour.

## Interview perspective

Interviewers ask "How would you test this service?" to see whether you think in levels and trade-offs. A strong answer names levels, says what each covers and roughly how many, picks the shape based on where logic lives, and mentions when tests run. Expect follow-ups: "Why not just E2E tests?" — slow, flaky, imprecise. "What would you not test?" — framework behaviour, trivial code, internal calls. "How do you decide what to test first with limited time?" — likelihood × impact. "What is wrong with 100% coverage as a goal?" — coverage measures execution, not verification. Mentioning the trophy and honeycomb and explaining when they beat the pyramid shows you understand the reasoning, not only the picture.

```quiz
Q: A bug in a SQL query returns deleted orders. At which level should a test for it live?
- [ ] A unit test with the repository mocked
- [x] An integration test running the repository against a real database
- [ ] An end-to-end test through the UI
- [ ] No test; the query is framework code
> The bug is in your query's interaction with the real database, so a mock cannot reproduce it.
> An integration test is the lowest level that can catch it. An E2E test could too, but it is
> slower, flakier and would not point at the query when it fails.
```

```quiz
Q: Which test is most likely to break during a refactor that does not change behaviour?
- [ ] One asserting that a 4-year customer pays 80.00
- [x] One verifying that `calculate` calls `repository.findById` exactly once before `mapper.toDto`
- [ ] One asserting that a negative subtotal throws `IllegalArgumentException`
- [ ] One sending a request and checking the JSON response body
> Verifying internal call order tests implementation, so restructuring breaks it even though
> results are unchanged. The others check observable behaviour, which a refactor preserves by
> definition.
```

```quiz
Q: When does the testing honeycomb fit better than the pyramid?
- [ ] For a library of sorting algorithms
- [x] For a thin microservice that mostly moves data between HTTP, a database and a broker
- [ ] For any system using Java
- [ ] When the team has no Docker available in CI
> When little logic lives inside the service, most bugs are in its interactions, so service-level
> integrated tests with a real database give the most confidence per test. An algorithms library
> is logic-heavy and suits the pyramid; honeycomb tests usually need Docker for Testcontainers.
```

## Practice

1. Draw the current shape of a test suite you know. Is it a pyramid, a cone, or something else? List three tests you would move down a level.
2. Add two more boundary tests to `DiscountTest.java` (for example 3 years and a zero subtotal) and predict their results before running.
3. Introduce a bug — change the cap to `Math.min(loyaltyYears * 5, 25)` — and check which tests catch it. Which test name tells you what broke?
4. Build a risk matrix for five features of an application you know, and decide the testing depth for each.
5. Design a CI pipeline for a Spring Boot service with stages and time targets; say which test kinds run in each.

## Quick revision {#quick-revision}

- Strategy = which test kinds, how many, what each owns, what is not tested, when each runs.
- Unit: one piece in memory, ms, precise. Integration: code + real dependency, seconds. E2E: whole system, slow, realistic, flaky.
- Pyramid: many unit, some integration, few E2E; push each check to the lowest level that catches the bug.
- Ice-cream cone: mostly UI/E2E/manual; slow, flaky, imprecise — an anti-pattern.
- Test business rules, boundaries, error paths, real queries, contracts, past bugs. Skip framework behaviour, trivial code, private methods, call-order details.
- Test behaviour, not implementation, so refactors do not break tests.
- Risk = likelihood × impact; spend effort and select tests accordingly; when unsure which tests a change affects, run all.
- Fast feedback: fastest tests first; PR pipeline under ~10 minutes; shared contexts, containers reuse, sharding, no sleeps, fix flaky tests; clear names and messages.
- Trophy (static, unit, integration largest, E2E) for front ends; honeycomb (integrated service tests largest) for thin microservices; pyramid for logic-heavy code. All agree: few E2E tests.

## Key takeaways {#key-takeaways}

- The aim of testing is fast, trustworthy confidence that a change is safe, not maximum test count or coverage.
- Lower-level tests are faster, more precise and more stable, so each check belongs at the lowest level that can catch its bug.
- Tests that check behaviour survive refactoring; tests that check implementation create work without confidence.
- Testing effort should follow risk: likelihood of failure times its impact, with money, security and data at the top.
- Feedback delay decides whether tests change behaviour; order and split suites so most failures appear in minutes.
- Pyramid, trophy and honeycomb differ in where the bulk of tests go; choose by where your bugs actually live.
