---
summary: Code coverage tells you which code your tests executed, not whether they would notice it being wrong. You will learn what line and branch coverage really measure, how mutation testing with PIT measures test strength, how static analysis catches bugs tests miss, and how to build quality gates that reward meaningful assertions instead of coverage chasing.
difficulty: intermediate
minutes: 50
objectives:
  - Explain what line, branch and instruction coverage measure and why 100% coverage can still miss bugs
  - Interpret a JaCoCo report and decide where uncovered code actually matters
  - Run mutation testing with PIT, read surviving mutants and use them to strengthen tests
  - Choose static analysis tools that complement tests and wire them into a quality gate
  - Write assertions that pin down behaviour precisely instead of tests that only execute code
---

## Introduction

Every team eventually asks: "are our tests good enough?" The most visible number available is **code coverage** — the percentage of code that the test suite executes. It is easy to measure, easy to chart and easy to put in a pipeline rule such as "coverage must be at least 80%". It is also easy to misunderstand. Coverage measures what the tests *ran*, not what they *checked*. A test that calls every method and asserts nothing reaches high coverage and catches almost no bugs.

This lesson is about measuring test quality honestly. It starts with what coverage numbers mean and where they stop being useful, then introduces **mutation testing**, which measures whether tests actually detect changes to the code, and **static analysis**, which finds whole classes of bugs without running anything. It ends with the habit that makes all of these numbers worth having: writing **meaningful assertions**. Together they make up a **quality gate** — the set of automated checks a change must pass before it merges.

## Before you start

- [[c13-unit-testing]] and [[c13-junit]] — writing JUnit 5 tests and assertions.
- [[c13-what-to-test]] — deciding which behaviour deserves tests.
- [[c13-behavior-vs-implementation]] — testing observable behaviour rather than internal details, which underpins the last section.
- Basic Maven or Gradle usage, since the tools here run as build plugins.

## The intuition

Imagine checking a security guard's patrol. A log that shows the guard walked through every corridor (coverage) proves they were *present* everywhere. It does not prove they would notice an open window. To test that, you open a window yourself and see whether it gets reported. That is **mutation testing**: deliberately plant small bugs and see whether the tests notice. Static analysis is a building inspector who never walks the patrol but reads the blueprints and spots that a fire door opens the wrong way. And meaningful assertions are the guard actually looking at each window instead of just walking past.

## Line vs Branch Coverage Limits {#c13-line-branch-coverage}

**Code coverage** is a measurement, taken while tests run, of which parts of the program were executed at least once. In Java the standard tool is **JaCoCo** (Java Code Coverage), which instruments the bytecode with probes (typically via a Java agent attached to the test JVM) and records which probes fired. It reports several counters, and the two that matter most are **line coverage** and **branch coverage**.

### The counters

- **Instruction coverage** — the share of bytecode instructions executed. It is the most fine-grained and independent of formatting.
- **Line coverage** — a source line counts as covered if at least one of its instructions ran. JaCoCo marks lines green (fully covered), yellow (partly covered — some instructions or branches on the line did not run) and red (not run).
- **Branch coverage** — the share of outcomes of decision points (`if`, `switch`, `?:`, `&&`, `||`, loops) that were taken. An `if` has two branches, true and false; both must be taken for full branch coverage.
- **Cyclomatic complexity, method and class counters** — how many independent paths exist and how many methods and classes were entered.

### Why line coverage misleads

Consider a discount rule written on one line:

```java title="Pricing.java (fragment)"
static double discount(int age, boolean member) {
    return (age >= 65 || member) ? 0.2 : 0.0;
}
```

A single test, `discount(70, false)`, executes the line, so line coverage is 100%. But the test only exercised one outcome of the ternary and only the left side of `||`. The `member` path and the "no discount" path never ran. Branch coverage reports this method as 1 of 4 branches covered (for `age >= 65` and `member`, true and false each), and JaCoCo colours the line yellow. **Line coverage counts lines; branch coverage counts decisions**, and bugs live in decisions far more often than in straight-line code. That makes branch coverage the more informative of the two.

### Why even 100% branch coverage misses bugs

Branch coverage is still a measure of execution, with three fundamental limits.

**It does not check results.** A test can take every branch and assert nothing, or assert something trivial such as `assertNotNull(result)`. The coverage tool cannot tell.

**It does not test boundaries.** For `age >= 65`, the tests `80` and `30` take both branches. So would the buggy `age > 65`, because neither test is near the boundary. Branch coverage is satisfied without ever checking 64 and 65, the values where the code actually changes behaviour.

**It does not see missing code.** If the requirement says "members get 20% unless the item is already on sale" and the sale check was never written, there is no branch to be uncovered. Coverage measures the code that exists against the tests that exist; neither knows about the requirement.

There are also combinations: with two independent `if` statements, branch coverage needs each `if` both ways, but there are four *paths* through the pair. A bug that only appears when both conditions are true can be missed with 100% branch coverage.

### Using coverage well

Coverage is most useful **in reverse**: it is a good tool for finding code that is *not* tested, and a poor tool for proving code *is* tested. Practical habits:

- Read the report for **red and yellow areas in important code** — pricing, permissions, money movement, state transitions. Uncovered getters and generated code matter far less.
- Prefer a gate on **coverage of new or changed code** ("80% of changed lines and branches") over a global number. It applies pressure where work is happening and does not punish a team for legacy code.
- **Exclude** generated code, configuration classes and DTOs from the denominator explicitly rather than writing tests to cover them.
- Never make coverage a target for individuals. As Goodhart's law puts it, a measure that becomes a target stops being a good measure: people write tests that execute code without checking it.

> [!NOTE] Coverage across test types
> JaCoCo can merge results from unit and integration test runs (`jacoco:merge` or Gradle's report aggregation). Merged coverage tells you what *any* test touched; separate reports show what fast unit tests alone protect, which is often the more useful view for day-to-day work.

## Mutation Testing (PIT) {#c13-mutation-testing}

**Mutation testing** measures the strength of a test suite by deliberately introducing small faults into the code and checking whether the tests notice. Each modified version of the code is a **mutant**. If at least one test fails against a mutant, the mutant is **killed** — the tests detected the change. If all tests still pass, the mutant **survived**, which means there is a behaviour change the tests cannot see. The **mutation score** is the percentage of mutants killed. Where coverage asks "did the tests run this code?", mutation testing asks "would the tests notice if this code were wrong?"

For Java, the standard tool is **PIT** (also called PITest). It mutates compiled bytecode, which makes it fast compared with recompiling source, and it uses coverage data to run only the tests that execute each mutated line.

### What a mutant looks like

PIT applies **mutation operators** — rules for small changes. Its default set includes:

| Operator | Example change |
|---|---|
| Conditionals boundary | `>=` becomes `>`, `<` becomes `<=` |
| Negate conditionals | `==` becomes `!=`, `>=` becomes `<` |
| Math | `+` becomes `-`, `*` becomes `/` |
| Increments | `i++` becomes `i--` |
| Invert negatives | `-x` becomes `x` |
| Return values | return `true` → `false`, an object → `null`, a number → `0`, a collection → empty |
| Void method calls | a call such as `audit.log(...)` is removed |

The demonstration below plays the role of PIT for one line of code. It defines the original rule, three mutants PIT would generate from it, and two test suites. The weak suite has 100% line and branch coverage of the original.

```java title="MutantDemo.java"
import java.util.function.IntPredicate;

public class MutantDemo {
    // Production rule: discount from age 65 upward.
    static boolean original(int age) { return age >= 65; }
    // Mutants a tool like PIT would generate from that one line.
    static boolean boundary(int age) { return age > 65; }    // conditionals boundary
    static boolean negated(int age)  { return age < 65; }    // negate conditional
    static boolean alwaysTrue(int age) { return true; }      // return value

    // Weak suite: full line and branch coverage, far from the boundary.
    static boolean weakSuite(IntPredicate f) { return f.test(80) && !f.test(30); }
    // Strong suite: adds the boundary values.
    static boolean strongSuite(IntPredicate f) {
        return weakSuite(f) && f.test(65) && !f.test(64);
    }

    public static void main(String[] args) {
        IntPredicate[] mutants = { MutantDemo::boundary, MutantDemo::negated, MutantDemo::alwaysTrue };
        String[] names = { "boundary (> 65)", "negated  (< 65)", "always true    " };
        for (int s = 0; s < 2; s++) {
            String suiteName = s == 0 ? "weak  " : "strong";
            System.out.println(suiteName + " suite on original: "
                + (s == 0 ? weakSuite(MutantDemo::original) : strongSuite(MutantDemo::original)));
            for (int i = 0; i < mutants.length; i++) {
                boolean passes = s == 0 ? weakSuite(mutants[i]) : strongSuite(mutants[i]);
                System.out.println("  " + names[i] + " -> " + (passes ? "SURVIVED" : "killed"));
            }
        }
    }
}
```

```output
weak   suite on original: true
  boundary (> 65) -> SURVIVED
  negated  (< 65) -> killed
  always true     -> killed
strong suite on original: true
  boundary (> 65) -> killed
  negated  (< 65) -> killed
  always true     -> killed
```

Both suites pass on the original code and both have full branch coverage, so a coverage report cannot tell them apart. Mutation testing can: the weak suite lets the boundary mutant survive, because ages 80 and 30 give the same answers whether the rule is `>= 65` or `> 65`. The surviving mutant points at the exact missing test — the boundary — and adding 65 and 64 kills it. This is the typical way to use PIT: not to admire a score, but to read the surviving mutants as a to-do list of tests that would catch real bugs. An off-by-one at a boundary is precisely the kind of bug that reaches production.

### Running PIT

With Maven, PIT is a plugin. For JUnit 5 it needs the `pitest-junit5-plugin` dependency on the plugin, and you restrict it to your own packages:

```xml title="pom.xml (fragment)"
<plugin>
  <groupId>org.pitest</groupId>
  <artifactId>pitest-maven</artifactId>
  <version><!-- current release --></version>
  <dependencies>
    <dependency>
      <groupId>org.pitest</groupId>
      <artifactId>pitest-junit5-plugin</artifactId>
      <version><!-- current release --></version>
    </dependency>
  </dependencies>
  <configuration>
    <targetClasses><param>com.example.pricing.*</param></targetClasses>
    <mutationThreshold>70</mutationThreshold>
  </configuration>
</plugin>
```

`mvn test-compile org.pitest:pitest-maven:mutationCoverage` produces an HTML report showing each line with its mutants and their status. Besides killed and survived, PIT reports **no coverage** (no test even runs that line — a coverage gap) and **timed out** (the mutant caused an infinite loop, counted as detected). Gradle users have an equivalent community plugin (`info.solidsoft.pitest`). `mutationThreshold` fails the build when the score drops below the percentage.

### Costs and limits

Mutation testing is expensive: every mutant needs at least part of the test suite rerun. PIT reduces this by running only covering tests and stopping at the first failure, but a large codebase can still take a long time. Common mitigations are to run it on the most important modules, to run it nightly rather than on every commit, and to use incremental analysis (PIT's history files, or tooling that mutates only changed code in a pull request).

Some surviving mutants are **equivalent mutants**: the change does not alter observable behaviour, so no test could ever kill them. For example, changing `i < n` to `i != n` in a loop where `i` only ever increments by one from zero behaves identically. They are why a 100% mutation score is usually neither achievable nor a sensible target. Read survivors, fix the ones that reveal real gaps, and accept the equivalent ones.

## Static Analysis Alongside Tests {#c13-static-analysis-tests}

**Static analysis** examines source code or bytecode without running it, looking for patterns that are likely bugs, security problems or maintainability issues. It complements tests rather than replacing them: tests check behaviour on the inputs you thought of, while static analysis checks properties of *all* code paths, including those nobody wrote a test for. Some bugs are much easier to find statically — a resource that is never closed on one error path, a `null` that can reach a dereference, an `equals` comparing unrelated types — because writing a test for each would require already knowing the bug exists.

### The main Java tools

| Tool | Works on | Strong at |
|---|---|---|
| **Compiler warnings** (`javac -Xlint:all`) | Source | Unchecked generics, deprecation, fall-through, missing `serialVersionUID` |
| **Error Prone** (Google) | Source, as a `javac` plugin | Bug patterns at compile time, e.g. wrong `equals`, ignored return values of methods like `String.trim()` |
| **SpotBugs** (successor to FindBugs) | Bytecode | Null dereferences, resource leaks, bad synchronisation; with Find Security Bugs, injection and crypto issues |
| **PMD** | Source | Code smells, unused code, overly complex methods, copy-paste detection (CPD) |
| **Checkstyle** | Source | Formatting and style conventions |
| **SonarQube / SonarCloud** | Source and bytecode, with imported coverage | Aggregates bugs, vulnerabilities, smells, coverage and duplication into one quality gate |
| **ArchUnit** | Bytecode, as JUnit tests | Architecture rules: layers, dependency direction, naming |

Checkstyle and formatters keep code consistent but find few bugs; Error Prone and SpotBugs find real defects; SonarQube is a dashboard and gate that brings several kinds of finding together.

### Static analysis as tests

ArchUnit shows how static rules can live in the test suite. This JUnit test fails if any class in a `..web..` package depends directly on a repository, enforcing the layering of a Spring application:

```java title="ArchitectureTest.java (fragment)"
@AnalyzeClasses(packages = "com.example.shop")
class ArchitectureTest {
    @ArchTest
    static final ArchRule controllersDoNotUseRepositories =
        noClasses().that().resideInAPackage("..web..")
                   .should().dependOnClassesThat().resideInAPackage("..repository..");
}
```

No amount of behavioural testing would catch a controller that reaches past its service into the repository — the feature still works. The architectural rule catches it on the next build.

### Making it work in practice

Static analysis has a reputation for noise, and noise kills adoption: if most findings are irrelevant, developers stop reading them. A few practices keep the signal high:

- **Start with a small, high-confidence rule set** and enable more rules gradually.
- **Fail the build on new issues only.** On an existing codebase, record a baseline of current findings and gate on changes, the same "new code" idea as for coverage. SonarQube's default gate works this way.
- **Suppress deliberately, with a reason**, at the narrowest scope (`@SuppressWarnings` or `@SuppressFBWarnings(value = ..., justification = ...)` on one method), never by disabling a rule globally because of one false positive.
- **Run it early**: in the IDE and in the pull-request build, so findings arrive while the change is fresh.

Static analysis also cannot judge whether the logic matches the requirement. A perfectly clean report says nothing about whether the discount is 20% or 2%; that remains the job of tests with meaningful assertions.

## Meaningful Assertions over Coverage Chasing {#c13-meaningful-assertions}

A **meaningful assertion** checks the specific outcome that the behaviour under test is supposed to produce — the exact value, state change, emitted event or error — in a way that would fail if that behaviour were wrong. **Coverage chasing** is the opposite habit: writing tests whose real purpose is to make a coverage number go up, which execute code but check little or nothing. The difference is invisible in a coverage report and decisive in whether the suite catches bugs.

### What coverage-chasing tests look like

```java title="InvoiceServiceTest.java (fragment): weak tests"
@Test
void createInvoice() {
    Invoice invoice = service.create(order);
    assertNotNull(invoice);                  // passes for almost any implementation
}

@Test
void applyDiscount() {
    service.applyDiscount(invoice, "SPRING10");   // no assertion at all
}

@Test
void totalIsPositive() {
    assertTrue(service.total(invoice).signum() > 0);   // wrong totals still pass
}
```

All three tests execute the code and raise coverage. None would fail if the invoice had the wrong lines, if the discount code were ignored, or if the total were off by the tax amount. In mutation-testing terms, most mutants of `create`, `applyDiscount` and `total` would survive.

### What meaningful assertions look like

```java title="InvoiceServiceTest.java (fragment): meaningful tests"
@Test
void createInvoiceCopiesOrderLinesAndCustomer() {
    Invoice invoice = service.create(orderWith(line("SKU-1", 2, "10.00")));

    assertThat(invoice.customerId()).isEqualTo("customer-7");
    assertThat(invoice.lines())
        .extracting(InvoiceLine::sku, InvoiceLine::quantity)
        .containsExactly(tuple("SKU-1", 2));
}

@Test
void spring10TakesTenPercentOffTheSubtotalBeforeTax() {
    Invoice invoice = invoiceWithSubtotal("200.00");

    service.applyDiscount(invoice, "SPRING10");

    assertThat(invoice.discount()).isEqualByComparingTo("20.00");
    assertThat(service.total(invoice)).isEqualByComparingTo("216.00");   // (200 - 20) * 1.2 VAT
}

@Test
void unknownDiscountCodeIsRejected() {
    Invoice invoice = invoiceWithSubtotal("200.00");

    assertThatThrownBy(() -> service.applyDiscount(invoice, "NOPE"))
        .isInstanceOf(UnknownDiscountCodeException.class)
        .hasMessageContaining("NOPE");
}
```

These tests state the expected behaviour precisely: which lines, which values, in which order, which error. `isEqualByComparingTo` compares `BigDecimal` values numerically, so `20.00` equals `20.0` — the assertion is exact about the amount without depending on scale, a detail that a plain `isEqualTo` would get wrong. The test names describe behaviour, so a failure reads as a sentence about what broke. And each assertion would fail under realistic bugs: a discount applied after tax gives 220.00 instead of 216.00.

### Principles

- **Assert the specific value**, not a weak property. `isEqualTo(216.00)` beats `isPositive()`; `containsExactly` beats `isNotEmpty()`.
- **Assert every effect that matters**: the return value, the persisted state, the event published, the exception and its message. A method whose main job is a side effect needs an assertion on that side effect.
- **Choose inputs that discriminate.** If the expected result is the same with and without the logic under test (applying a 10% discount to a zero subtotal, say), the test cannot fail. Pick values where likely bugs give different answers, including boundaries.
- **Check that the test can fail.** Temporarily break the code, or let mutation testing do it. A test that has never been seen failing has not been shown to work.
- **Avoid over-specifying.** Meaningful does not mean asserting every field and every internal call. Asserting implementation details (exact private-method calls, internal ordering that does not matter) makes tests break on harmless refactors; see [[c13-behavior-vs-implementation]]. Assert what a caller relies on.

### Putting the gate together

A sensible quality gate for a backend service combines the techniques in this lesson, each covering a weakness of the others: all tests pass; **branch coverage on new code** above an agreed level (often around 80%) as a floor that catches untested additions; **no new high-severity static-analysis findings**; architecture rules as tests; and **mutation testing** on core modules, nightly or on changed code, with surviving mutants reviewed rather than a score worshipped. Code review then asks the question no tool can: do these tests check the behaviour the change was meant to deliver?

```mermaid title="What each quality signal can and cannot tell you"
flowchart TD
  C["Coverage: was the code run?"] --> M["Mutation testing: would tests notice a change?"]
  M --> A["Meaningful assertions: is the right result checked?"]
  S["Static analysis: risky patterns on all paths"] --> G["Quality gate"]
  A --> G
  R["Code review: does it match the requirement?"] --> G
```

## Common mistakes

- **Treating a coverage percentage as proof of quality.** It proves execution only. Use it to find untested code.
- **Global coverage targets on legacy code**, which lead to low-value tests of trivial code. Gate on new and changed code instead.
- **Assertions that cannot fail**: `assertNotNull`, `assertTrue(list.size() >= 0)`, no assertion at all.
- **Chasing a 100% mutation score**, including equivalent mutants. Read survivors and fix the meaningful ones.
- **Turning on every static-analysis rule at once**, drowning real findings in noise, then disabling the tool.
- **Over-specified tests** that assert internal calls and break on every refactor, teaching the team to distrust tests.

## Interview perspective

**"Is 100% code coverage a good goal?"** A strong answer: coverage measures execution, not verification; 100% can coexist with no assertions and missed boundaries, and the last few percent often costs a lot for little value. Use branch coverage on new code as a floor, and mutation testing or review to judge test strength.

**"What is mutation testing and how is it different from coverage?"** It injects small changes (mutants) and checks whether tests fail. Coverage says tests ran the code; mutation score says they would detect changes to it. Mention PIT, surviving mutants as a to-do list, equivalent mutants and cost.

**"How do you stop people writing tests just for coverage?"** Gate on changed-code coverage rather than global numbers, review tests for assertions, use mutation testing on important modules, and never make coverage an individual target.

**Follow-up: "What can static analysis find that tests cannot?"** Problems on paths nobody tested: resource leaks on rare error paths, possible null dereferences, concurrency misuse, security patterns, architecture violations.

## Practice

1. Write tests for `discount(int age, boolean member)` from the line-coverage example that achieve full branch coverage, then add the tests needed to kill a `>=` → `>` mutant.
2. Run PIT on one package of a project you know. Pick three surviving mutants and decide for each: missing test, weak assertion, or equivalent mutant.
3. Rewrite three tests in an existing suite that use `assertNotNull` or `assertTrue` on a weak property so they assert exact values. Break the code to confirm each new test can fail.
4. Write an ArchUnit rule for a layering convention your team follows but has never enforced.

```quiz
Q: A method has 100% line coverage but 50% branch coverage. What does that tell you?
- [ ] Half of the lines were never executed
- [x] Every line ran, but some decision outcomes (for example the false side of an `if`) were never taken
- [ ] The tests have no assertions
- [ ] The method has no bugs on the covered lines
> A line counts as covered if any of its instructions ran, so a one-line ternary or condition can be green while one outcome was never exercised. Coverage of either kind says nothing about assertions.
```

```quiz
Q: In mutation testing, what does a surviving mutant mean?
- [ ] The mutated code could not be compiled
- [ ] A test failed when the code was changed
- [x] The code was changed and every test still passed, so the tests cannot see that behaviour change
- [ ] The mutant caused an infinite loop
> A mutant survives when no test fails against it. That reveals a missing test or a weak assertion — unless it is an equivalent mutant whose behaviour is truly identical. A failing test kills the mutant; a timeout is counted as detected.
```

```quiz
Q: Which assertion is most likely to catch a bug where a 10% discount is applied after tax instead of before?
- [ ] `assertNotNull(service.total(invoice))`
- [ ] `assertTrue(service.total(invoice).signum() > 0)`
- [x] `assertThat(service.total(invoice)).isEqualByComparingTo("216.00")`
- [ ] `assertThat(service.total(invoice)).isNotEqualTo(BigDecimal.ZERO)`
> Only an exact expected value distinguishes 216.00 (discount before 20% tax) from 220.00 (after). The others pass for both correct and buggy totals, so they raise coverage without protecting behaviour.
```

```quiz
Q: Which problem is static analysis better placed to find than a typical unit test?
- [ ] A discount rate of 2% instead of 20%
- [x] A stream that is not closed on one rarely taken exception path
- [ ] A wrong field name in a JSON response
- [ ] An off-by-one in a business rule's threshold
> Static analysers reason about all paths, including error paths nobody wrote a test for, so resource leaks are a classic finding. Business values and thresholds require knowing the requirement, which only tests with precise assertions can check.
```

## Quick revision {#quick-revision}

- **Coverage** = what tests executed, not what they verified. JaCoCo counters: instruction, line, branch, complexity, method, class.
- **Line coverage**: any instruction on the line ran (yellow = partial). **Branch coverage**: each decision outcome taken; more informative.
- 100% branch coverage still misses: unchecked results, boundaries, missing code, path combinations.
- Use coverage to **find untested code**; gate on **new/changed code**; exclude generated code; never an individual target (Goodhart).
- **Mutation testing**: inject small faults (mutants); **killed** if a test fails, **survived** if not; mutation score = % killed.
- **PIT**: bytecode mutation, runs covering tests only; operators include conditionals boundary, negate conditionals, math, increments, return values, void calls; JUnit 5 needs `pitest-junit5-plugin`; `mutationThreshold`; costly → core modules, nightly, incremental. **Equivalent mutants** cannot be killed.
- **Static analysis**: Error Prone, SpotBugs (+ Find Security Bugs), PMD, Checkstyle, SonarQube gate, ArchUnit rules as tests. Gate on new issues, suppress narrowly with reasons.
- **Meaningful assertions**: exact values and effects, discriminating inputs and boundaries, seen failing, not over-specified.

## Key takeaways {#key-takeaways}

- Coverage tells you what code ran; it cannot tell you whether the tests would notice that code being wrong.
- Branch coverage is more useful than line coverage, and both are best used to find gaps rather than to prove quality.
- Mutation testing measures test strength directly; surviving mutants are a precise list of missing or weak tests.
- Static analysis finds bugs on paths tests never exercise and enforces rules, such as architecture, that behaviour tests cannot see.
- The foundation of all of it is assertions that check specific, discriminating outcomes; without them every metric can be gamed.
