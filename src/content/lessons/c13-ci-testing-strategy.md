---
summary: A CI testing strategy decides which tests run where, when and for whom, so that every change gets fast, trustworthy feedback and the team can ship with confidence. You will learn how to split and parallelise suites, what belongs in pull-request checks versus nightly runs, who owns a failing test, how testing extends into production, and how to judge whether a service is ready to ship.
difficulty: intermediate
minutes: 50
objectives:
  - Design a CI test layout that keeps pull-request feedback under about ten minutes as the suite grows
  - Compare hash-based and timing-based sharding and explain why the slowest shard sets the wall-clock time
  - Choose which tests belong in pull-request checks, post-merge runs and nightly suites, and justify the choice by cost and risk
  - Explain how ownership and a triage process stop a red build from becoming normal
  - Compare shift-left and shift-right techniques and apply a production-confidence checklist to a service
---

## Introduction

A Java backend team starts with forty unit tests that run in eight seconds. Nobody thinks about "strategy": every push runs everything. Two years later the same repository holds 6,000 tests, including Testcontainers suites that start PostgreSQL and Kafka, contract tests, a load-test smoke run and a handful of browser end-to-end tests. Running everything now takes 55 minutes on one machine. Developers stop waiting for CI, merge on a hunch, and a failing test sits red for three days because nobody is sure whether it is "theirs".

Nothing in that story is a bug in any single test. It is a failure of **CI testing strategy**: the set of decisions about *which* tests run, *when* they run, *where* they run, *how* their results are acted on, and *who* is responsible for them. Continuous Integration (CI) means every change is merged into a shared mainline often — at least daily — and verified automatically by a build and test run. That definition contains a promise: the verification must be fast enough that people wait for it, and trustworthy enough that people believe it.

This lesson is about keeping that promise as a codebase grows. It covers five ideas, each of which also has its own page:

- **Parallelization and sharding** — making a large suite finish quickly by spreading it across processes and machines.
- **PR checks versus nightly suites** — deciding which tests gate a merge and which run on a schedule.
- **Test ownership and failure triage** — making sure every red result reaches a person who acts on it.
- **Shift-left and shift-right testing** — catching problems earlier in development, and also verifying safely in production.
- **A production-confidence checklist** — the questions to answer before you call a service ready.

## Before you start

You will get the most from this lesson if you already know:

- **The kinds of automated test** — unit, integration and end-to-end, and why they differ in speed and scope. See [[c13-testing-strategy]] and [[c13-test-pyramid]].
- **Fast feedback and hermetic tests** — why tests that share nothing can run in any order. See [[c13-fast-feedback]] and [[c13-hermetic-tests]].
- **Flaky tests** — tests that pass and fail on the same code. See [[c13-flaky-tests]].
- **Coverage and quality gates** — what a gate is and why coverage alone is a weak signal. See [[c13-coverage-quality]].

A rough idea of what a CI pipeline is (a sequence of automated stages triggered by a push) is enough; [[c14-cicd]] and [[c14-pipeline-stages]] cover pipelines in depth.

## The intuition

Think of an airport security process. Every passenger goes through a quick, cheap check: a bag scan and a metal detector. It takes a minute and catches most problems. A smaller number of bags get a slower, more expensive check — a swab, a hand search — chosen by risk. Behind the scenes, there are checks nobody waits for: audits, staff drills, reviews of last week's incidents. And once the plane is in the air, there is still monitoring: the crew watches, instruments report, and there is a plan if something goes wrong.

No airport runs the hand search on every bag. That would be thorough and useless, because the queue would never move. CI works the same way. The **pull-request check** is the bag scan: fast, run on every change, good at the common failures. **Nightly and scheduled suites** are the audits: slower, broader, run when nobody is waiting. **Production monitoring and progressive rollout** are the in-flight instruments. A strategy is the deliberate assignment of each kind of check to the place where its cost is acceptable and its signal is useful.

Where the analogy stops working: airport checks are independent of each other, but test layers are not. A bug that escapes the PR check is cheaper to find in the nightly run than in production, so the layers form a funnel where each one exists to catch what the faster ones are structurally unable to catch.

## What a good strategy optimises for

Every decision in this lesson trades among four properties. Naming them makes the trade-offs discussable instead of a matter of taste.

**Feedback time** is how long a developer waits between pushing and knowing whether the change is good. Research and practice agree on rough thresholds: under about ten minutes, people wait and stay in context; past twenty or thirty, they switch tasks, batch up changes, and stop reading results carefully. The DORA research programme (DevOps Research and Assessment) consistently finds fast, reliable automated testing among the capabilities associated with high delivery performance.

**Signal quality** is how much a result can be trusted. A test that fails 2% of the time for reasons unrelated to the change teaches the team to press "re-run" instead of reading the failure. Once that habit forms, real failures are re-run too. A slow but honest suite is more useful than a fast suite that cries wolf.

**Coverage of risk** is how much of what can actually go wrong in production is exercised somewhere before users hit it. This is not line coverage. A service with 90% line coverage and no test of its database migration has a large uncovered risk.

**Cost** is CI compute, maintenance time, and the human time spent waiting and triaging. Parallelism trades money for feedback time; nightly suites trade feedback time for money.

A useful way to state the goal: *each change should get the strongest signal that can be produced within the time a developer will actually wait, and everything slower should still run often enough that its failures can be traced to a small set of changes.*

## Parallelization and sharding {#c13-test-sharding}

**Parallelization** means running more than one test at the same time instead of one after another. **Sharding** is a specific form of it: splitting the test suite into several disjoint pieces, called **shards**, and running each piece on a separate CI machine (or container) at once. If a suite takes 40 minutes serially and splits evenly into four shards, the wall-clock time drops to about 10 minutes plus the fixed cost of starting each machine.

The reason this matters is that test suites grow roughly with the codebase, but a developer's patience does not. Sharding is usually the first lever teams pull when PR checks get slow, because it requires no change to the tests themselves — provided the tests are independent.

### Levels of parallelism

There are three places to add parallelism, and they stack.

**Inside one JVM, across threads.** JUnit 5 (Jupiter) can run tests concurrently. It is off by default; you enable it in `src/test/resources/junit-platform.properties`:

```properties title="junit-platform.properties"
junit.jupiter.execution.parallel.enabled = true
# run test classes concurrently, but methods within a class one at a time
junit.jupiter.execution.parallel.mode.default = same_thread
junit.jupiter.execution.parallel.mode.classes.default = concurrent
junit.jupiter.execution.parallel.config.strategy = dynamic
```

This is the cheapest form, but also the most dangerous: tests now share one JVM's static fields, system properties, singletons and Spring application contexts. A test that sets `TimeZone.setDefault(...)` or mutates a static cache will break another test running at the same moment. JUnit offers `@ResourceLock` and `@Isolated` to serialise tests that touch shared state, which is a useful escape hatch and a clear marker of which tests are not hermetic.

**Across JVM processes on one machine.** Gradle's `maxParallelForks` and Maven Surefire's `forkCount` start several JVMs, each running a subset of test classes. Separate processes share no heap, so static state is no longer a problem — but they still share the machine's CPU, memory, disk, network ports and any Docker daemon. Two forks that both bind port 8080, or both write to `/tmp/test-output`, still collide.

```groovy title="build.gradle"
tasks.named('test') {
    useJUnitPlatform()
    // one fork per two cores leaves headroom for Testcontainers' Docker work
    maxParallelForks = Math.max(1, Runtime.runtime.availableProcessors().intdiv(2))
}
```

**Across machines (sharding).** The CI system starts N jobs; each job runs only its share of the tests. In GitHub Actions this is usually a matrix:

```yaml title=".github/workflows/ci.yml"
jobs:
  test:
    runs-on: ubuntu-latest
    strategy:
      fail-fast: false        # let every shard finish so you see all failures
      matrix:
        shard: [0, 1, 2, 3]
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with: { distribution: temurin, java-version: '21', cache: gradle }
      - run: ./gradlew test -PshardIndex=${{ matrix.shard }} -PshardTotal=4
```

GitHub Actions does not split tests for you; `shardIndex` and `shardTotal` are values your build script must read to choose which classes to include. Some tools have sharding built in — Playwright has `--shard=1/4`, Jest has `--shard` — while for JVM builds teams typically write a small filter or use a plugin or a CI vendor's test-splitting feature.

### How to split: hash versus timing

The simplest split assigns each test class to a shard by hashing its name: `shard = hash(className) mod N`. It is deterministic, needs no history, and a given class always lands in the same shard (until N changes). Its weakness is that it ignores how long each class takes. One 4-minute integration class and twenty 1-second unit classes count the same.

**Timing-based splitting** uses recorded durations from previous runs (most CI systems can store JUnit XML reports) and balances total time. A common greedy approach — "longest processing time first" — sorts classes from slowest to fastest and drops each one into whichever shard currently has the least total time.

The program below compares both approaches on eight test classes. It is a planning model, not a CI plugin: it shows why the choice matters.

```java title="ShardPlanner.java"
import java.util.*;

public class ShardPlanner {
    record TestClass(String name, int seconds) {}

    // Hash-based: stable and needs no history, but ignores how long each class takes.
    static List<List<TestClass>> byHash(List<TestClass> tests, int shards) {
        List<List<TestClass>> out = new ArrayList<>();
        for (int i = 0; i < shards; i++) out.add(new ArrayList<>());
        for (TestClass t : tests) {
            out.get(Math.floorMod(t.name().hashCode(), shards)).add(t);
        }
        return out;
    }

    // Timing-based (longest first, into the currently lightest shard).
    static List<List<TestClass>> byTiming(List<TestClass> tests, int shards) {
        List<List<TestClass>> out = new ArrayList<>();
        int[] load = new int[shards];
        for (int i = 0; i < shards; i++) out.add(new ArrayList<>());
        List<TestClass> sorted = new ArrayList<>(tests);
        sorted.sort(Comparator.comparingInt(TestClass::seconds).reversed());
        for (TestClass t : sorted) {
            int lightest = 0;
            for (int i = 1; i < shards; i++) if (load[i] < load[lightest]) lightest = i;
            out.get(lightest).add(t);
            load[lightest] += t.seconds();
        }
        return out;
    }

    static void print(String label, List<List<TestClass>> plan) {
        System.out.println(label);
        int slowest = 0;
        for (int i = 0; i < plan.size(); i++) {
            int total = plan.get(i).stream().mapToInt(TestClass::seconds).sum();
            slowest = Math.max(slowest, total);
            System.out.printf("  shard %d: %3ds %s%n", i, total,
                plan.get(i).stream().map(TestClass::name).toList());
        }
        System.out.println("  wall clock = slowest shard = " + slowest + "s");
    }

    public static void main(String[] args) {
        List<TestClass> tests = List.of(
            new TestClass("OrderApiIT", 240), new TestClass("PaymentFlowIT", 180),
            new TestClass("InventoryRepoIT", 120), new TestClass("PricingTest", 20),
            new TestClass("CartTest", 15), new TestClass("UserRepoIT", 90),
            new TestClass("DiscountTest", 10), new TestClass("ShippingIT", 60));
        int total = tests.stream().mapToInt(TestClass::seconds).sum();
        System.out.println("serial run = " + total + "s");
        print("hash sharding (3 shards)", byHash(tests, 3));
        print("timing sharding (3 shards)", byTiming(tests, 3));
    }
}
```

```output
serial run = 735s
hash sharding (3 shards)
  shard 0: 255s [OrderApiIT, CartTest]
  shard 1: 270s [InventoryRepoIT, UserRepoIT, ShippingIT]
  shard 2: 210s [PaymentFlowIT, PricingTest, DiscountTest]
  wall clock = slowest shard = 270s
timing sharding (3 shards)
  shard 0: 250s [OrderApiIT, DiscountTest]
  shard 1: 240s [PaymentFlowIT, ShippingIT]
  shard 2: 245s [InventoryRepoIT, UserRepoIT, PricingTest, CartTest]
  wall clock = slowest shard = 250s
```

Three things are worth reading out of this output.

First, **the wall-clock time is the slowest shard**, not the average. The job is done only when every shard is done, so one overloaded shard wastes the idle time of all the others. Hash sharding here leaves shard 2 idle for a full minute while shard 1 finishes.

Second, there is a floor neither method can beat. The ideal is the total divided by the shard count, 735 / 3 = 245 seconds, and no shard can finish faster than its single longest class, 240 seconds. Timing-based splitting landed at 250 seconds, within 5 seconds of the ideal. Hash sharding happened to be only 20 seconds worse on this input because the names hashed fairly evenly; on other inputs it can be much worse, and adding one new slow class can unbalance it. Edit the list and re-run to see this.

Third, the `OrderApiIT` class alone takes 240 seconds. Adding more shards cannot get below that. When one class dominates, the fix is to split *that class* (or make it faster), not to add machines.

### Costs that sharding does not remove

Each shard pays a fixed **setup cost**: starting a runner, checking out the repository, restoring dependency caches, compiling, starting Docker. If setup takes 90 seconds, then eight shards of a 16-minute suite give 2 minutes of tests plus 1.5 minutes of setup each — and you pay for eight machines' setup. Past a certain point, more shards cost money and save almost no time. Build caching ([[c14-pipeline-caching]]) shrinks this overhead.

Sharding also **exposes hidden coupling**. A suite that passed serially for years may start failing when split, because test B silently depended on data that test A inserted. That is not a sharding bug; it is a hermeticity bug ([[c13-hermetic-tests]]) that serial ordering was hiding. Expect a cleanup period when you first shard.

Finally, results must be **merged**. Each shard produces its own JUnit XML report and coverage file; a final job collects them so the pull request shows one test summary and one coverage number. Without that step, a reviewer sees "shard 2 failed" with no context.

### Test selection: running less instead of running faster

Sharding makes a full run faster. **Test impact analysis** (also called selective testing) avoids a full run: it uses the dependency graph or coverage data to run only tests affected by the changed files. Build tools with fine-grained task graphs (Gradle with build caching, Bazel, Nx) get part of this for free — an unchanged module's test task is a cache hit and does not re-run. This is powerful in monorepos but has a failure mode: if the dependency information is wrong (reflection, configuration files, resources loaded by name), affected tests are skipped and the PR goes green incorrectly. Teams that use selection usually still run the full suite after merge or on a schedule as a safety net.

> [!TIP] Measure before you shard
> Export test durations from the JUnit XML reports and sort them. It is common for 5% of test classes to account for half of the runtime — often integration tests that each start their own Spring context or container. Fixing context caching ([[c13-context-caching]]) or container reuse can save more than doubling the shard count.

## PR checks vs nightly suites {#c13-pr-vs-nightly}

Not every test should run on every change. The decision of *when* a test runs is as important as whether it exists. Teams usually have three or four trigger points, each with a different time budget and a different purpose.

A **pull-request (PR) check**, also called a pre-merge check, runs when someone opens or updates a pull request. Its result appears on the PR and can be marked *required*, so the merge button is blocked until it passes. Its job is to answer one question quickly: *is this change safe to merge into the mainline?*

A **post-merge** (or mainline) run happens after the change lands on `main`. It can be a little slower and broader, and it verifies the combined result of everyone's merges — two PRs can each pass alone and break together.

A **nightly** or **scheduled suite** runs on a timer, typically outside working hours, against the current `main`. Nobody is waiting, so it can take an hour or more and run tests that are too slow, too expensive or too environment-dependent for every PR.

A **release** or pre-deploy check runs before a build is promoted to an environment, and is closely tied to the deployment pipeline ([[c14-ci-vs-cd]]).

### Deciding where a test belongs

Place each test by asking three questions: How long does it take? How likely is the code it covers to break from a typical change? How bad is it if a break reaches `main` for a day?

| Kind of test | Typical time | Usual home | Reason |
|---|---|---|---|
| Compile, lint, static analysis | seconds–1 min | PR | Cheap, catches many mistakes, never flaky |
| Unit tests | 1–3 min | PR | Fast and deterministic, cover most logic changes |
| Slice and integration tests with Testcontainers | 3–10 min (sharded) | PR | Catch SQL, mapping and wiring bugs unit tests cannot |
| Consumer-driven contract verification | 1–3 min | PR | Breaking an API consumer should block the merge |
| Full end-to-end across several services | 15–60 min | Post-merge or nightly | Slow and more flaky; keep a small smoke subset on PR |
| Load, soak and spike tests | 30 min–hours | Nightly or weekly | Need stable, production-like environments |
| Mutation testing on the whole codebase | 30 min+ | Nightly (incremental on PR) | Too slow to run fully per change |
| Dependency and container image scanning | 1–5 min | PR and nightly | New vulnerabilities appear without any code change |
| Database migration against a production-size copy | 10–60 min | Nightly or pre-release | Lock and duration problems only show at scale |

Two entries deserve explanation. Vulnerability scanning appears in *both* places because a CVE (Common Vulnerabilities and Exposures entry) can be published for a library you have not touched in months; a nightly scan is the only thing that notices without a code change. And load tests are rarely on PRs, not because performance is unimportant, but because their results on shared CI runners vary too much to gate on; a small, fixed-load smoke test with a generous threshold ([[c13-latency-slos-in-tests]]) is the usual compromise.

### The cost of moving a test to nightly

Moving a test out of the PR check speeds up every PR, but it changes what a failure costs. When a PR check fails, the culprit is obvious: this change. When a nightly suite fails, the culprit is one of the twenty-odd changes merged since the last green nightly. Someone has to bisect — find which commit broke it — and by then the author has moved on.

That gives a clear rule: **a test can leave the PR check only if its nightly failure will be traced and fixed quickly.** In practice that means the nightly suite reports results to a named owner, the report lists the commits since the last green run, and a failed nightly is treated as urgent the next morning. A nightly suite whose failures are read once a week is not a safety net; it is a log of problems you already shipped.

Several techniques narrow the gap:

- **Smoke subsets.** Keep three to five of the most important end-to-end journeys on every PR (login, checkout, the main API call). They catch gross breakage cheaply.
- **Merge queues.** GitHub's merge queue, GitLab merge trains and similar tools test each PR rebased on top of the PRs ahead of it, so the combined result is verified before it reaches `main`. This catches the "two green PRs break together" case without a nightly.
- **Path-based triggers.** Run the expensive migration suite on a PR only when files under `db/migration/` change.
- **On-demand runs.** Let reviewers add a label such as `run-e2e` to trigger the full suite on a risky PR.

```yaml title=".github/workflows/nightly.yml"
on:
  schedule:
    - cron: '0 2 * * *'   # 02:00 UTC daily; GitHub may start scheduled runs late under load
  workflow_dispatch: {}     # also allow manual runs
jobs:
  e2e:
    runs-on: ubuntu-latest
    timeout-minutes: 90
    steps:
      - uses: actions/checkout@v4
      - run: ./gradlew e2eTest loadSmokeTest
```

> [!WARNING] A required check that is often skipped is not a gate
> If a PR check runs only when certain paths change, configure the "required" status carefully. In GitHub, a required check that never starts leaves the PR waiting forever, so teams sometimes make it optional — and then it is silently skipped on the PR that needed it. Use a small always-running job that reports success when the expensive job was correctly skipped.

## Test ownership and failure triage {#c13-test-ownership}

**Test ownership** means every test, and every suite, has a clearly identified team responsible for keeping it green, fast and meaningful. **Failure triage** is the process of looking at a failed run, deciding what kind of failure it is, and routing it to the person who can fix it. Together they answer a question that tools alone cannot: *when CI goes red, who does what, by when?*

Without ownership, the "tragedy of the commons" appears. A test fails on `main`. Each developer who sees it assumes it is someone else's change, or an infrastructure blip, and re-runs it. After a few days the red build is normal, and a second, real failure in the same run goes unnoticed because the build was already red.

### Making ownership explicit

Ownership should be written down where tools can read it, not held in people's heads.

- **Code owners files.** GitHub and GitLab support a `CODEOWNERS` file mapping paths to teams. Applying the same mapping to test directories means a failure in `src/test/java/com/shop/payments/` can be routed to the payments team automatically.
- **Annotations or tags.** JUnit 5's `@Tag("team-payments")` (or a custom annotation) lets reports group failures by owner and lets a team run its own subset.
- **Suite owners.** Shared suites — the end-to-end suite, the nightly load test — need a named owning team too, or they rot fastest of all.

Ownership is about the *test*, not about blame for the change. The author of a breaking change fixes the breakage; the owner of a test is responsible for its health — removing flakiness, keeping it fast, deleting it when it no longer protects anything.

### A triage process

When a run fails, the first job is classification, because each class has a different fix and a different owner.

```mermaid title="Triage of a failed CI run"
flowchart TD
    F["CI run failed"] --> R{"Fails again on re-run of same commit?"}
    R -- "yes, consistently" --> C{"Fails on the parent commit too?"}
    C -- "no" --> P["Product regression: author of the change fixes or reverts"]
    C -- "yes" --> M["Main is already broken: find the breaking commit, revert"]
    R -- "no, passed on retry" --> K["Flaky test: quarantine, ticket to test owner"]
    F --> I{"Error is in CI itself? runner, network, registry"}
    I -- "yes" --> E["Infrastructure failure: platform team"]
```

The categories are:

1. **Real regression** — the change broke behaviour. The author fixes it, or reverts.
2. **Broken mainline** — the test already fails on `main`; this PR is innocent. Find the breaking commit (often with `git bisect` or the CI history) and revert it.
3. **Flaky test** — the test passes and fails on the same code. It needs a fix by its owner; until then it should be quarantined.
4. **Infrastructure failure** — the runner ran out of disk, Docker Hub rate-limited the image pull, a network call timed out. This belongs to whoever runs the CI platform.

Many teams formalise this with a rotating **build sheriff** (or "build cop"): one engineer per week whose first duty is keeping `main` green. The sheriff does not fix every failure; they classify it, revert or quarantine as needed, and open a ticket for the owner. Reverting first and debugging later is usually right — a revert restores everyone's ability to merge in minutes, while a forward fix under pressure may take hours.

### Quarantine, retries and their limits

**Quarantine** moves a known-flaky test out of the blocking set: it still runs, its result is still recorded, but it cannot fail the build. This removes noise without deleting the test. Quarantine is only healthy with two rules: every quarantined test has a ticket and an owner, and there is a time limit (for example two weeks) after which the test is either fixed or deleted. A quarantine list that only grows is a slow way of deleting tests without admitting it.

**Automatic retries** — Gradle's test-retry plugin, Maven Surefire's `rerunFailingTestsCount` — re-run a failed test and accept a pass. They reduce interruptions, but they hide information. A sensible configuration retries at most once or twice and *reports* every test that needed a retry, so flakiness becomes a tracked metric instead of an invisible one. Never retry the whole job blindly: that turns a 2% flake into a doubled CI bill and teaches nobody anything.

Useful health metrics for a suite, each tracked per owner, are: the **flake rate** (failures that passed on retry, divided by runs), the **time to green** after `main` breaks, the **P95 duration** of the PR check, and the size and age of the quarantine list.

> [!NOTE] Ownership extends to deletion
> A test that has not failed in two years, takes four minutes and duplicates coverage from faster tests is a cost with little benefit. Owners should be empowered to delete or demote such tests. A strategy that only ever adds tests eventually fails its own time budget.

## Shift-left and shift-right testing {#c13-shift-left-right}

Picture the software lifecycle as a line running left to right: design, code, build, test, release, operate. **Shift-left testing** means moving verification earlier on that line — closer to when the code is written — so problems are found when they are cheapest to fix. **Shift-right testing** means extending verification later — into release and production — to learn things that no pre-production environment can reveal. They are complementary, not competing philosophies.

### Shift-left

The argument for shift-left is cost. A mistake caught by the compiler costs seconds. Caught by a unit test on the developer's laptop, a minute. Caught by a reviewer, an hour of two people's time. Caught in a staging environment, perhaps a day, because the author has moved on and must reload context. Caught by a customer, it costs an incident, a fix, a release and some trust. The exact multipliers quoted in old studies are debated, but the direction is not.

Shift-left techniques for a Java backend include:

- **Type systems and the compiler** — sealed interfaces, records and exhaustive `switch` in Java 21 move whole classes of errors to compile time.
- **Static analysis** in the IDE and in pre-commit hooks — Error Prone, SpotBugs, Checkstyle, and dependency checks ([[c13-static-analysis-tests]]).
- **Fast local tests** that developers actually run before pushing, which is only realistic if the unit suite runs in seconds.
- **Testcontainers on the laptop** so integration tests against real PostgreSQL run locally, not only in CI ([[c13-testcontainers]]).
- **Contract tests** that detect a breaking API change before the provider merges it ([[c13-contract-testing]]).
- **Security in the pipeline** — secret scanning and dependency audits on every PR, the core idea of [[c14-devsecops]].
- **Design-time testing** — agreeing acceptance criteria and test cases while writing the ticket, so behaviour is defined before code exists.

Shift-left has a limit. Every check moved earlier must still be fast and accurate at that earlier point, or it slows everyone down. A pre-commit hook that takes three minutes gets bypassed with `--no-verify`.

### Shift-right

No staging environment reproduces production exactly. Real traffic has a different mix of requests, real data has shapes nobody anticipated, real infrastructure has noisy neighbours and partial failures. Some questions — "does this query stay fast with 400 million rows and real access patterns?", "does the new cache improve P99 latency for real users?" — can only be answered in production. Shift-right accepts this and makes production verification *safe* and *deliberate*.

Shift-right techniques include:

- **Progressive delivery.** A **canary release** sends a small share of traffic (say 1%, then 10%, then 50%) to the new version and compares its error rate and latency with the old version before continuing. A **blue-green deployment** keeps the old environment ready for instant switch-back.
- **Feature flags.** New code ships dark (deployed but switched off) and is enabled for internal users, then a percentage of customers. Turning a flag off is faster than a rollback.
- **Synthetic monitoring.** Scripted requests exercise critical journeys against production every minute, so a broken checkout is detected even at 3 a.m. with no traffic ([[c15-cloudwatch-synthetics]]).
- **Observability and SLO alerts.** Metrics, logs and traces with alerts on the service-level objectives that matter to users ([[c14-monitoring-logging]], [[c14-golden-signals-devops]]).
- **Shadow traffic.** Production requests are copied to the new version, whose responses are compared but discarded. Read-only paths only — shadowing a payment request would charge twice.
- **Chaos experiments.** Deliberately injected failures (kill an instance, add latency to a dependency) verify that resilience mechanisms work ([[c13-chaos-in-test]]).

Shift-right needs guardrails: a small **blast radius** (how many users can be affected), automatic rollback criteria decided *before* the rollout, and no experiments that touch irreversible operations without a kill switch.

### Using both

| | Shift-left | Shift-right |
|---|---|---|
| Main question | Did we build what we intended? | Does it behave well for real users? |
| Finds | Logic bugs, contract breaks, known vulnerabilities, style issues | Performance at scale, unknown data shapes, emergent failures, user impact |
| Cost of a finding | Low, author still in context | Higher, but limited by blast radius |
| Main risk | Slow checks that people bypass | Real users affected if guardrails fail |

A mature strategy uses shift-left to make the common failures rare and shift-right to make the rare failures small. Neither replaces the other: canary releases do not excuse missing unit tests, and 95% coverage does not tell you whether the new index helps under real load.

## In real systems

A typical layout for a Spring Boot service at a company with a few dozen engineers looks like this:

```mermaid title="Where each check runs for one change"
flowchart LR
    A["Laptop: compile, unit tests, pre-commit lint"] --> B["PR check: unit + sharded integration + contracts + scans, about 8 min"]
    B --> C["Merge queue: same checks on rebased commit"]
    C --> D["Main: build image, deploy to staging, smoke e2e"]
    D --> E["Canary 5 percent with SLO comparison"]
    E --> F["Full rollout"]
    N["Nightly: full e2e, load, mutation, migration on prod-size data"] -.-> D
```

Large engineering organisations push each idea further. Google's TAP system runs affected tests across a monorepo for every change and has published on the prevalence and handling of flaky tests. Many companies run a merge queue on the main repository because, at high merge rates, "green PR, red main" happens daily. And most organisations that deploy many times per day rely heavily on canaries and feature flags precisely because their pre-merge checks are deliberately limited in time.

## Trade-offs and alternatives

**Sharding versus faster tests.** Sharding buys speed with money and keeps slow tests slow; it also makes local runs no faster. Making tests faster (context caching, shared containers, replacing an end-to-end test with a contract test) is slower work but helps everywhere. Use sharding to stop the bleeding, then fix the slowest classes.

**Strict gates versus developer flow.** Requiring every check before merge maximises the health of `main` but can make merging painful when checks are slow or flaky. Fewer, faster, more reliable gates plus strong post-merge monitoring often produce a greener `main` than many slow gates that people learn to work around.

**Monorepo selection versus full runs.** Selective testing scales to huge repositories but depends on an accurate dependency graph. Full runs are simple and correct but stop scaling. A hybrid — selective on PR, full post-merge — is common.

**Pre-production confidence versus production verification.** Building a production-identical staging environment is expensive and still imperfect. Investing in progressive delivery and observability is often a better use of the same money, once the basics are covered.

## Production-confidence checklist {#c13-testing-checklist}

A **production-confidence checklist** is a short, explicit list of questions a team answers before declaring a service, or a significant change, ready to run in production. Its purpose is not bureaucracy. It turns "I think we tested it" into specific evidence, and it catches the risks that fall between test layers — the ones nobody's unit test was ever going to cover. The checklist below is organised by what can go wrong; adapt it to your service rather than copying it whole.

**Correctness of logic.** Are the core business rules covered by fast unit tests that assert on behaviour, not implementation ([[c13-behavior-vs-implementation]])? Do the tests include edge cases — empty input, maximum sizes, time zones and daylight-saving transitions, currency rounding? Has mutation testing or careful review shown that the assertions would fail if the logic were wrong ([[c13-mutation-testing]])?

**Integration with real dependencies.** Do repository tests run against the same database engine and major version as production, not an in-memory substitute ([[c13-h2-vs-postgres]])? Are serialization, HTTP status codes and error bodies tested at the web layer? Are message producers and consumers tested against a real broker or a faithful container?

**Contracts with other services.** Are the APIs this service exposes and consumes covered by contract tests, so a breaking change fails a PR rather than a deployment ([[c13-consumer-driven-contracts]])? Is backward compatibility kept for at least one release, so the old and new versions can run side by side during a rolling deployment?

**Data and schema changes.** Has each migration been tested from the previous schema version, not only from empty ([[c13-schema-migration-tests]])? Will it lock a large table, and how long will it take on production-size data? Is the change split into expand-then-contract steps so a rollback of the application does not require a rollback of the schema?

**Performance and capacity.** Is there a baseline for latency and throughput, and a test that would flag a significant regression ([[c13-perf-regressions]])? Have the expected peak load and a spike above it been tested ([[c13-soak-spike]])? Are connection pools, thread pools and timeouts set deliberately rather than left at defaults?

**Resilience.** What happens when each dependency is slow or down — is there a timeout, a retry with backoff, a circuit breaker, a fallback? Has at least one failure been injected to prove it? Does the service shut down gracefully, finishing in-flight requests?

**Security.** Are dependencies and images scanned, with no known critical vulnerabilities? Are secrets injected at runtime rather than baked into images or config? Are authentication and authorisation rules tested, including the negative cases (a user cannot read another user's order)?

**Observability.** Does the service expose health endpoints, metrics for the golden signals (latency, traffic, errors, saturation), structured logs with request IDs, and traces across service calls? Are there alerts tied to user-facing SLOs, and has someone checked that an alert actually fires and reaches a human?

**Release and rollback.** Can the change be rolled out progressively — canary or feature flag — and is the rollback path tested, not assumed? Is it clear what metrics decide whether to continue or roll back? Is there a runbook for the most likely failures, and does the on-call team know the service exists?

**The CI system itself.** Is the PR check under its time budget? Is the flake rate tracked and low? Is every suite owned? Does the nightly suite report to someone who reads it?

Two habits make a checklist useful rather than ceremonial. First, answer each item with **evidence** — a link to a test, a dashboard, a load-test report — not "yes". Second, **update the checklist after incidents**: when a problem reaches production, ask which item should have caught it, and add or sharpen that item. A checklist that has not changed in a year is probably not being read.

> [!INTERVIEW] "How would you know this service is ready for production?"
> A strong answer walks through risk categories — logic, integration, contracts, data, performance, resilience, security, observability, rollback — and names the concrete evidence for each, rather than quoting a coverage percentage. Mentioning that some confidence can only be gained in production, and how you would limit the blast radius while gaining it, shows senior judgement.

## Common mistakes

**Running everything on every PR until it hurts.** Teams add tests to the single CI job until it takes 40 minutes, then developers stop waiting. Set an explicit time budget for the PR check (for example 10 minutes at P95) and treat exceeding it as a defect to be fixed by sharding, speeding up or moving tests.

**Sharding non-hermetic tests.** Splitting a suite whose tests depend on order or shared data produces new, confusing failures. Make tests independent first, or at least expect and fix the order dependencies sharding reveals.

**Nightly suites nobody reads.** A nightly failure that is not routed to an owner within a day is no better than no test. Every scheduled suite needs an owner, a notification channel and the list of commits since the last green run.

**Unbounded retries and quarantine.** Retrying until green and quarantining without deadlines both hide real defects. Limit retries, report them, and give each quarantined test an owner and an expiry.

**Treating shift-right as a substitute for testing.** "We'll catch it with the canary" works only for problems that show up as metric changes within the canary window. Data corruption, a wrong tax calculation or a security hole often do not. Shift-right adds to pre-production testing; it does not replace it.

**Equating coverage with confidence.** A coverage gate says lines were executed, not that results were checked ([[c13-coverage-quality]]). The production-confidence checklist exists because the riskiest areas — migrations, timeouts, rollbacks — rarely show up in line coverage at all.

## Interview perspective

**"Our CI takes 45 minutes. What would you do?"** Start by measuring: which stages and which test classes take the time, and how much is setup. Then work in order of leverage: fix the slowest classes (context caching, shared containers), shard the remainder with timing-based splitting, cache builds, and move genuinely slow suites (full end-to-end, load) post-merge or nightly with clear ownership. Mention the floor: the slowest single test class bounds a sharded run.

**"What is the difference between hash and timing-based sharding?"** Hash sharding is deterministic and needs no history but ignores durations, so shards can be unbalanced. Timing-based sharding balances recorded durations, usually greedily, which gets close to total divided by shard count, but it needs stored timing data and can drift as tests change.

**"How do you handle flaky tests?"** Detect (track retry-passes), quarantine with an owner and deadline, fix the root cause (shared state, timing, order, external calls), and delete if it cannot be made reliable. Never normalise re-running red builds.

**"What is shift-left versus shift-right?"** Shift-left catches defects earlier where they are cheaper; shift-right verifies safely in production using canaries, flags, synthetic checks and observability, for questions only production can answer. Good answers present both as complementary.

**Follow-up: "If a test only runs nightly, how do you make sure regressions get fixed?"** Route failures to an owning team automatically, list the commits since the last green run, use bisection to find the culprit, and treat a red nightly as next-morning priority.

## Practice

1. Take the `ShardPlanner` program and add a ninth class, `ReportExportIT`, taking 300 seconds. Run both methods with 3 and with 4 shards. Explain why going from 3 to 4 shards helps much less than you might expect.
2. For a service you know (or an imaginary order service with a REST API, PostgreSQL and Kafka), write a table assigning each test type to PR, post-merge or nightly, with a one-sentence justification for each.
3. Write a triage note for this situation: the `PaymentFlowIT` test failed on your PR, passed on re-run, and the CI history shows it failed on three unrelated PRs this week. Who acts, and what do they do?
4. Pick one item from each section of the production-confidence checklist and write the concrete evidence you would link for it.

```quiz
Q: A suite is split into four shards that take 3, 4, 4 and 9 minutes. Ignoring setup, how long does the CI job take, and what is the best next step?
- [ ] 5 minutes, the average; add more shards
- [x] 9 minutes, the slowest shard; rebalance using timing data or split the slow tests
- [ ] 20 minutes, the total; shards run one after another
- [ ] 4 minutes, the median; nothing to fix
> The job finishes only when every shard finishes, so the slowest shard sets wall-clock time. Adding shards does not help if one shard holds a long test or poor balance; rebalancing by recorded durations, or splitting the dominant test class, attacks the real bottleneck.
```

```quiz
Q: Why is it risky to move the database migration test suite from PR checks to a nightly run without other changes?
- [ ] Migration tests cannot run on a schedule
- [ ] Nightly runs use a different JDK
- [x] A nightly failure must be traced among many merged commits, and the broken migration may already be on main
- [ ] Nightly suites do not produce test reports
> On a PR, a failure points at one change. Nightly, it points at everything merged since the last green run, so someone must bisect, and the broken migration may already have been deployed. Moving it is reasonable only with ownership and fast follow-up, or a path-based trigger that still runs it when migration files change.
```

```quiz
Q: Which is a shift-right technique?
- [ ] Running Error Prone in a pre-commit hook
- [ ] Writing contract tests for a new API
- [x] Routing 5% of traffic to a new version and comparing its error rate with the old one
- [ ] Agreeing acceptance criteria before coding
> A canary release verifies the change with real production traffic while limiting the blast radius, which is the essence of shift-right. The other options all move checks earlier in development, which is shift-left.
```

```quiz
Q: What makes quarantining a flaky test healthy rather than a hidden deletion?
- [ ] Re-running it until it passes
- [x] It still runs and records results, has an owner and ticket, and must be fixed or deleted by a deadline
- [ ] It is moved to the nightly suite permanently
- [ ] Its assertions are removed so it cannot fail
> Quarantine removes noise from the merge gate while keeping the signal visible. Without an owner and an expiry, the quarantine list only grows and those tests effectively stop protecting anything.
```

## Quick revision {#quick-revision}

- CI strategy decides which tests run, when, where, how results are acted on and who owns them. Optimise feedback time, signal quality, coverage of risk and cost.
- Keep the PR check under a time budget (about 10 minutes at P95). Past 20–30 minutes people stop waiting.
- Parallelism levels: threads in one JVM (JUnit parallel execution, shared static state risk), forked JVMs (Gradle `maxParallelForks`, Surefire `forkCount`), machines (CI matrix shards).
- Wall-clock time of a sharded run = slowest shard. Floors: total / shards, and the longest single class.
- Hash sharding: deterministic, no history, can be unbalanced. Timing sharding: balances recorded durations, needs stored reports.
- Sharding adds per-shard setup cost, exposes order dependencies, and needs report merging.
- Test impact analysis runs only affected tests; keep a full run post-merge as a safety net.
- PR: compile, lint, unit, sharded integration, contracts, scans. Post-merge or merge queue: combined result. Nightly: full e2e, load, full mutation, prod-size migrations, rescans.
- A test can leave the PR check only if its scheduled failures are owned and traced quickly.
- Triage classes: real regression (author), broken main (revert culprit), flaky (quarantine, owner), infrastructure (platform team). Revert first, debug later.
- Quarantine needs an owner and expiry; retries must be limited and reported. Track flake rate, time to green, P95 duration.
- Shift-left: compiler, static analysis, fast local tests, Testcontainers, contracts, security scans. Shift-right: canaries, blue-green, feature flags, synthetics, SLO alerts, shadow traffic, chaos — with a small blast radius.
- Production-confidence checklist: logic, integration, contracts, data/migrations, performance, resilience, security, observability, release/rollback, CI health — answered with evidence and updated after incidents.

## Key takeaways {#key-takeaways}

- A CI pipeline is only useful if people wait for it and believe it; strategy protects both properties as the suite grows.
- The slowest shard sets the pace, so measure durations and fix or split dominant tests before adding machines.
- Place each test by its cost and the cost of finding its failure late; anything moved off the PR check needs an owner who acts on its failures.
- Ownership and a triage routine stop red builds from becoming normal; quarantine and retries are tools with expiry dates, not solutions.
- Shift-left makes common failures cheap; shift-right makes rare failures small. Use both.
- Confidence for production comes from evidence across risk categories, not from a single metric such as coverage.
