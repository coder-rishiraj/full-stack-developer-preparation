---
summary: Concurrency bugs depend on thread interleavings that a normal test rarely produces, so testing concurrent code needs different techniques. You will learn to force interleavings deterministically with latches and barriers, why sleep-based tests are flaky, how stress loops catch rare failures, and what JCStress and Lincheck check that hand-written tests cannot.
difficulty: advanced
minutes: 55
objectives:
  - Explain why a passing concurrent test proves little, and what makes concurrency bugs hard to reproduce
  - Implement deterministic tests that force a specific interleaving with CountDownLatch and CyclicBarrier
  - Replace sleep-based coordination with latches, futures and bounded waits, and justify the change
  - Design a stress loop with timeouts and failure capture that fails fast and leaves useful evidence
  - Describe what JCStress litmus tests and Lincheck linearizability checks verify, and when to reach for each
---

## Introduction

A unit test for a sequential method is straightforward: call it with an input, check the output. Run it a thousand times and you get the same answer a thousand times. Concurrent code breaks that assumption. Its behaviour depends on the **interleaving** — the order in which the operations of different threads happen to execute — and the interleaving is chosen by the operating system scheduler, the Just-In-Time (JIT) compiler and the CPU, not by your test.

That has an uncomfortable consequence: **a concurrency bug can pass a test thousands of times and then fail in production**. A race condition (see [[c3-race-conditions]]) needs two threads to be inside a small window at the same moment. On a developer laptop that might happen once in a million runs; on a server handling 10,000 requests per second it happens several times an hour. Worse, some bugs come from the Java Memory Model (JMM) allowing one thread to see another's writes late or out of order ([[c3-jmm]]); those depend on the hardware and the compiled code, and may never appear on the machine where the test runs.

So testing concurrent code is about **taking control of interleavings** wherever possible, and **searching many interleavings** where control is not possible. This lesson covers both: deterministic tests built from synchronizers, the anti-pattern of coordinating with `sleep`, stress loops that hunt for rare failures and capture evidence, and two specialised tools — JCStress for memory-model behaviour and Lincheck for concurrent data structures. The programs in this lesson run on JDK 21; outputs that depend on scheduling are marked as such.

## Before you start

- **Race conditions and check-then-act** — what a race is and why it is timing-dependent. See [[c3-race-conditions]] and [[c3-check-then-act]].
- **Synchronizers** — `CountDownLatch`, `CyclicBarrier` and how threads wait on them. See [[c3-countdownlatch]] and [[c3-cyclicbarrier]].
- **The Java Memory Model** — happens-before and reordering. See [[c3-jmm]], [[c3-happens-before]] and [[c3-reordering]].
- **Futures** — `Future.get` with a timeout. See [[c3-future-get-timeout]].

## The intuition

Imagine testing whether two people can collide in a doorway. If you tell them "walk through sometime in the next minute", they will almost never collide, and you learn nothing. To test the collision you need to **stage it**: have both stand on either side and say "go" at the same moment. To test it thoroughly you would stage it many times, varying who leans in first.

Concurrency tests work the same way. A latch is the "go" signal: it holds threads at a starting line until all are ready, then releases them together, which makes the dangerous overlap far more likely. A hook inside the code under test can go further and freeze one thread at an exact point until another thread arrives, which makes a specific interleaving **certain**. When the space of interleavings is too large to stage by hand, tools explore it automatically — Lincheck by systematically choosing thread switch points, JCStress by running tiny tests millions of times across many threads and recording every result.

## Deterministic tests with latches and barriers {#c3-test-with-coordinators}

A **deterministic concurrency test** forces threads into a known order using synchronizers, so the test produces the same interleaving — and the same verdict — on every run. The tools are the ones you already know from [[c3-synchronizers]]: a `CountDownLatch` to make threads wait for an event, and a `CyclicBarrier` to make a group wait for each other at a phase boundary.

### Forcing an exact interleaving

Here is a lazy initialiser with a classic check-then-act bug. Two threads can both see `value == null` and both create an instance. A plain test would almost never catch it, because the window between the check and the write is a few nanoseconds. Adding a **test hook** — a no-op `Runnable` by default — at the point between the check and the act lets the test hold each thread there until the other has also passed the check:

```java title="LazyRaceTest.java"
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class LazyRaceTest {
    static class LazyConfig {
        private volatile Object value;
        Runnable afterCheck = () -> {};          // test hook; no-op in production
        final AtomicInteger creations = new AtomicInteger();

        Object get() {
            if (value == null) {
                afterCheck.run();
                creations.incrementAndGet();
                value = new Object();
            }
            return value;
        }
    }

    public static void main(String[] args) throws Exception {
        LazyConfig cfg = new LazyConfig();
        CountDownLatch bothChecked = new CountDownLatch(2);
        cfg.afterCheck = () -> {
            bothChecked.countDown();              // "I have passed the null check"
            try {
                // wait until the other thread has passed it too; bounded so a bug cannot hang
                if (!bothChecked.await(2, TimeUnit.SECONDS)) throw new AssertionError("stuck");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        };

        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<Object> a = pool.submit(cfg::get);
        Future<Object> b = pool.submit(cfg::get);
        Object ra = a.get(5, TimeUnit.SECONDS);
        Object rb = b.get(5, TimeUnit.SECONDS);
        pool.shutdown();

        System.out.println("creations = " + cfg.creations.get());
        System.out.println("same instance = " + (ra == rb));
    }
}
```

```output
creations = 2
same instance = false
```

This output is the same on every run, which is the point. Step by step: each thread enters `get`, sees `null`, and calls the hook. The first to arrive counts the latch down to 1 and blocks in `await`. The second counts it down to 0, which releases both. Both have now passed the check, so both create an object. The test has turned a once-in-a-million race into a certainty, and it documents the exact interleaving that breaks the code.

After you fix the code — for example by doing the check and the write inside `synchronized`, or using the holder idiom — the hook is reached by one thread at a time, so the second thread can never arrive while the first waits. The first thread's bounded `await` then expires, which tells you the interleaving is no longer possible; a regression test for the fixed version asserts exactly that (one creation, and the hook never saw two threads at once). Note the role of the timeout there: it is a **safety net that ends a test**, not a way of coordinating threads — the next section explains the difference.

Hooks cost a field and a call, and some teams dislike test-only code in production classes. Alternatives are to inject a collaborator the test can block (a repository whose method waits on a latch), or to use a library's controllable executor. The idea is the same: make the scheduler's choice yours.

### Maximising overlap with a start gate

When you cannot pause code at an exact point, you can still make overlap far more likely. A **start gate** holds all worker threads until every one of them is ready, then releases them together, so they really do run at the same time instead of one finishing before the next starts:

```java title="StartGate.java"
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntSupplier;

public class StartGate {
    static class UnsafeCounter { int n; void inc() { n++; } }
    static class SafeCounter { final AtomicInteger n = new AtomicInteger(); void inc() { n.incrementAndGet(); } }

    static int race(Runnable inc, IntSupplier read, int threads, int perThread) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<?>> fs = new ArrayList<>();
        for (int t = 0; t < threads; t++) {
            fs.add(pool.submit(() -> {
                ready.countDown();               // "I am at the starting line"
                go.await();                      // wait for the gun
                for (int i = 0; i < perThread; i++) inc.run();
                return null;
            }));
        }
        ready.await();                           // every worker is waiting
        go.countDown();                          // release them together
        for (Future<?> f : fs) f.get(5, TimeUnit.SECONDS);   // also rethrows worker exceptions
        pool.shutdown();
        return read.getAsInt();
    }

    public static void main(String[] args) throws Exception {
        int lost = 0;
        for (int round = 0; round < 20; round++) {
            UnsafeCounter u = new UnsafeCounter();
            if (race(u::inc, () -> u.n, 4, 10_000) != 40_000) lost++;
        }
        System.out.println("unsafe rounds with lost updates: " + lost + "/20");
        SafeCounter s = new SafeCounter();
        System.out.println("safe total: " + race(s::inc, s.n::get, 4, 10_000));
    }
}
```

```output
unsafe rounds with lost updates: 14/20
safe total: 40000
```

The first number depends on your CPU and scheduler and will differ between runs — that is the nature of a race; the second line is always `40000`. Two details matter. `ready` ensures the main thread does not fire the gun before every worker is waiting; without it, early workers might finish before late ones start. And `f.get(...)` is essential: an exception thrown in a worker thread is otherwise invisible to the test, which would pass while the workers crashed. Reading `u.n` after the `get` calls is safe because `Future.get` establishes happens-before with the task's completion.

### Phases with CyclicBarrier

A `CyclicBarrier` checks code that works in **phases** — for example, a simulation where every worker must finish step 1 before any begins step 2. Each worker calls `barrier.await()` at the end of a phase; the barrier opens only when all parties arrive, and can run a **barrier action** at that moment. A test can record events from each worker and assert that no phase-2 event appears before the last phase-1 event. Always use the timed `await(timeout, unit)` in tests: if one worker dies, the others get a `TimeoutException` or `BrokenBarrierException` instead of hanging forever.

## Why tests must not coordinate with sleep() {#c3-no-sleep-tests}

**Sleep-based coordination** means using `Thread.sleep` to wait for another thread to reach some state — "start the consumer, sleep 100 ms so it is waiting, then put an item". It is the most common cause of **flaky tests**: tests that pass or fail on the same code depending on machine load.

### The problem

```java
// Flaky: assumes the worker finishes within 100 ms
Thread worker = new Thread(() -> cache.put("k", loadValue()));
worker.start();
Thread.sleep(100);
assertEquals("v", cache.get("k"));
```

`sleep(100)` encodes a guess: "the worker will be done in 100 ms." On a fast laptop it is done in 2 ms and the test passes. On a busy CI machine running eight builds in parallel, the worker may not even be scheduled for 150 ms, and the test fails — although the code is correct. Raising the sleep to 1 second makes failures rarer and the suite slower, and still guarantees nothing; a garbage-collection pause or a slow container can exceed any number. Sleep-based tests are therefore **both slow and unreliable**: they always wait the full time on success and still fail under load.

There is also a correctness problem. Sleeping does not create a **happens-before** relationship. Even if the worker has finished, the JMM does not promise the test thread sees its writes unless there is synchronisation between them. `Thread.join`, `Future.get`, latches and concurrent collections all provide that edge; `sleep` provides none.

### The fix: wait for the event, not for time

Replace each sleep with a wait on the event you actually care about:

| You want to wait until... | Use |
|---|---|
| A thread has finished | `thread.join(timeout)` or `future.get(timeout, unit)` |
| N things have happened | `CountDownLatch.await(timeout, unit)` |
| A value has been produced | `BlockingQueue.poll(timeout, unit)` or a `CompletableFuture` |
| Several threads reach a point together | `CyclicBarrier.await(timeout, unit)` |
| An asynchronous state eventually becomes true | A polling helper such as Awaitility's `await().atMost(...).until(...)` |

The fixed version of the example:

```java
Future<?> done = executor.submit(() -> cache.put("k", loadValue()));
done.get(5, TimeUnit.SECONDS);    // returns as soon as the work is done
assertEquals("v", cache.get("k"));
```

On success this returns in 2 ms, not 100; the 5-second timeout is only reached if the code is genuinely broken or hung. That is the right role for time in a test: **a generous upper bound that turns a hang into a failure**, never the mechanism that orders events.

When the code under test gives you no handle — a background job that eventually updates a database row — polling with a short interval and a long upper bound (Awaitility, or a small loop of `poll`-and-check with `Thread.onSpinWait()` or a brief park) is acceptable, because it waits for the *condition* and returns as soon as it holds.

### Time-dependent code under test

If the *code* uses time — caches with expiry, retry back-off, rate limiters — inject the clock (`java.time.Clock` or a `Ticker`-style interface) and advance a fake clock in the test, rather than sleeping until a real deadline passes. A test of "entries expire after 10 minutes" should run in milliseconds.

> [!MISTAKE] "It only fails on CI"
> A test that fails only on loaded machines is almost always coordinating with time. Search the test for `sleep`, fixed `wait(ms)` calls or assumptions like "the thread has started by now", and replace them with a wait on the actual event.

## JCStress and JMM litmus tests {#c3-jcstress}

**JCStress** (the Java Concurrency Stress tests harness, part of the OpenJDK project) is a tool for checking what the Java Memory Model allows to happen when a few threads access shared variables at once. Each test is a **litmus test**: a tiny program of two to four "actors" doing a couple of reads and writes, plus a list of which result combinations are acceptable, forbidden or interesting. JCStress runs it millions of times with varied thread placement and compiler modes and reports how often each result appeared.

### Why a hand-written test is not enough

Consider two threads and two plain `int` fields starting at 0:

| Thread 1 | Thread 2 |
|---|---|
| `x = 1;` `r1 = y;` | `y = 1;` `r2 = x;` |

Intuition says at least one thread must see the other's write, so `(r1, r2) = (0, 0)` is impossible. The JMM allows it: without synchronisation, each thread's write may sit in a CPU store buffer while the read proceeds, or the JIT may reorder the independent statements ([[c3-reordering]]). This is called **store buffering**, and on x86 hardware it is observable. A normal unit test running the two lines in two threads a few thousand times will rarely or never show it — the threads usually do not overlap at the right nanosecond. JCStress is built to make such outcomes appear.

### A litmus test

```java title="StoreBuffering.java"
import org.openjdk.jcstress.annotations.*;
import org.openjdk.jcstress.infra.results.II_Result;

@JCStressTest
@Outcome(id = {"0, 1", "1, 0", "1, 1"}, expect = Expect.ACCEPTABLE, desc = "Interleavings")
@Outcome(id = "0, 0", expect = Expect.ACCEPTABLE_INTERESTING, desc = "Store buffering")
@State
public class StoreBuffering {
    int x, y;

    @Actor
    public void actor1(II_Result r) { x = 1; r.r1 = y; }

    @Actor
    public void actor2(II_Result r) { y = 1; r.r2 = x; }
}
```

How to read it. `@State` marks the shared object; JCStress creates a fresh instance for every trial. Each `@Actor` method runs in its own thread, concurrently with the others. `II_Result` is a result holder with two `int` fields, `r1` and `r2`; JCStress has holders for other type combinations (`I_Result`, `JJ_Result` and so on). The `@Outcome` annotations classify each possible result: `ACCEPTABLE` (allowed and expected), `ACCEPTABLE_INTERESTING` (allowed but worth highlighting), and `FORBIDDEN` (must never happen — a test fails if it appears). An optional `@Arbiter` method runs after all actors finish, for checking final state.

Run on a typical x86-64 machine, this test usually records `0, 0` some fraction of the time. Change the fields to `volatile` and the JMM forbids `0, 0` (volatile accesses are sequentially consistent — see [[c3-volatile]]); changing the outcome to `Expect.FORBIDDEN` turns the test into a check that the fix works. This lesson's examples of JCStress were not run here, because JCStress is not part of the JDK; exact frequencies depend on hardware, JDK version and JIT mode.

### Using JCStress in practice

JCStress tests are built as a separate project (the OpenJDK site provides a Maven archetype) and run as a standalone JAR that executes every test and writes an HTML report. A full run takes minutes to hours, so it belongs in a nightly job, not every commit. The JCStress repository also contains a large set of annotated samples (`JCStressSample_*`) that are one of the best ways to learn the JMM concretely.

Use JCStress when the question is *"what can this thread observe?"* — validating a lock-free algorithm's use of `volatile` or `VarHandle` ([[c3-varhandle]]), checking safe publication ([[c3-safe-publication]]), or demonstrating why [[c3-double-checked-locking]] needs `volatile`. For checking that a whole data structure behaves correctly, Lincheck is a better fit.

## Lincheck for concurrent data structures {#c3-lincheck}

**Lincheck** is a JetBrains library for testing concurrent data structures on the JVM. You declare the operations of your structure; Lincheck generates many small concurrent scenarios, runs them, and checks that every observed result could also have been produced by **some sequential execution** of the same operations. That property is called **linearizability**, and it is the standard definition of correctness for concurrent objects such as queues, maps and counters.

### Linearizability in one example

Two threads use a concurrent counter starting at 0. Thread 1 calls `inc()`, thread 2 calls `inc()`, then `get()` returns 1. Is that correct? Lincheck tries every sequential ordering of the operations — `inc, inc, get` gives 2, and no ordering gives 1 — so the result is not linearizable and the counter is wrong. If `get()` had returned 2, an ordering explains it and the result is accepted. This frees you from writing expected outputs for concurrent scenarios: the sequential behaviour of the structure is the specification, and Lincheck derives the allowed concurrent results from it.

### A Lincheck test

Lincheck is written in Kotlin but usable from Java and JUnit. The shape of a test (shown with the Lincheck 2.x API; package names may differ in later versions, and this example was not run here):

```java title="CounterTest.java"
import org.jetbrains.kotlinx.lincheck.annotations.Operation;
import org.jetbrains.kotlinx.lincheck.strategy.managed.modelchecking.ModelCheckingOptions;
import org.jetbrains.kotlinx.lincheck.strategy.stress.StressOptions;
import org.junit.jupiter.api.Test;

public class CounterTest {
    private final BuggyCounter counter = new BuggyCounter();   // n++ without synchronisation

    @Operation public void inc() { counter.inc(); }
    @Operation public int get() { return counter.get(); }

    @Test void stressTest() { new StressOptions().check(this.getClass()); }

    @Test void modelCheckingTest() { new ModelCheckingOptions().check(this.getClass()); }
}
```

Kotlin code calls the `check` extension function instead of the options classes. Each `@Operation` method is something a generated scenario may call. Lincheck creates a fresh test-class instance per scenario, so the structure under test is a field.

### Two strategies

- **Stress testing** runs each scenario many times on real threads, like a well-built stress loop, and checks every result for linearizability.
- **Model checking** runs threads under Lincheck's control and systematically chooses where to switch between them, exploring many interleavings in a bounded way. When it finds a failure it prints the **exact interleaving** — which thread ran which operation up to which line, and where the switch happened. That trace is usually enough to understand the bug without a debugger.

Model checking explores interleavings under sequentially consistent semantics, so it finds atomicity bugs (lost updates, check-then-act) but not weak-memory reordering bugs; for those, JCStress is the tool. Lincheck can also check non-blocking progress guarantees and supports custom sequential specifications when the structure's own sequential behaviour is not the intended one.

Use Lincheck when you write or modify a concurrent data structure — a custom queue, cache or lock-free stack (see [[c3-lock-free-progress]]) — or wrap a non-thread-safe structure and want evidence that your synchronisation is complete.

## Stress loops, timeouts and failure capture {#c3-stress-failure-capture}

A **stress loop** repeats a concurrent scenario many times to make a rare interleaving likely to occur at least once. It is the pragmatic middle ground between a deterministic test (one chosen interleaving) and a specialised tool: you write it with plain JUnit and the JDK. Two companions make it useful rather than dangerous: **timeouts**, so a deadlock fails the test instead of hanging the build, and **failure capture**, so a failure that happens once in 10,000 iterations leaves enough evidence to debug.

### A stress loop with both

```java title="Stress.java"
import java.util.*;
import java.util.concurrent.*;

public class Stress {
    static class UnsafeCounter { int n; void inc() { n++; } }

    public static void main(String[] args) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            for (int iter = 1; iter <= 1_000; iter++) {
                UnsafeCounter c = new UnsafeCounter();          // fresh state every iteration
                CountDownLatch go = new CountDownLatch(1);
                List<Future<?>> fs = new ArrayList<>();
                for (int t = 0; t < 4; t++) {
                    fs.add(pool.submit(() -> {
                        go.await();
                        for (int i = 0; i < 1_000; i++) c.inc();
                        return null;
                    }));
                }
                go.countDown();
                for (Future<?> f : fs) {
                    try {
                        f.get(5, TimeUnit.SECONDS);       // a hang fails fast, never blocks CI
                    } catch (TimeoutException e) {
                        dumpThreads();
                        throw new AssertionError("iteration " + iter + " hung", e);
                    }
                }
                if (c.n != 4_000) {
                    System.out.println("FAILED at iteration " + iter + ": expected 4000, got " + c.n);
                    return;
                }
            }
            System.out.println("no failure in 1000 iterations");
        } finally {
            pool.shutdownNow();                           // never leave threads behind
        }
    }

    static void dumpThreads() {
        for (var e : Thread.getAllStackTraces().entrySet()) {
            System.err.println(e.getKey() + " " + e.getKey().getState());
            for (StackTraceElement f : e.getValue()) System.err.println("    at " + f);
        }
    }
}
```

```output
FAILED at iteration 1: expected 4000, got 2191
```

The iteration and the lost count vary from run to run; with this unsafe counter on a multi-core machine the failure usually appears in the first few iterations. The structure is what matters:

1. **Fresh state per iteration.** A failure in one iteration must not be caused by leftovers from the previous one.
2. **A start gate** (`go`) so the four workers overlap.
3. **Bounded waits.** `f.get(5, SECONDS)` turns a deadlock or livelock into a test failure with a message. JUnit 5's `@Timeout` or `assertTimeoutPreemptively` provides a similar outer bound for the whole test.
4. **Failure capture.** On a hang, dump every thread's stack before failing — the dump shows which locks each thread is waiting for ([[c3-deadlock-detection]]). On a wrong result, report the iteration and the actual values, not only "assertion failed".
5. **Cleanup.** `shutdownNow()` in `finally` interrupts workers so a failed test does not leave threads running into the next test.

### Making failures reproducible

The most frustrating stress failure is one you cannot reproduce. Log anything that varies between iterations: the iteration number, the random seed if inputs are randomised (create `new Random(seed)` from a logged seed so you can rerun the exact inputs), the thread count, and the JVM version. Keep the scenario small — two or three threads and a few operations — because small scenarios fail more often per iteration and are easier to reason about. Once a stress loop finds a bug, try to turn it into a **deterministic test** with hooks and latches, which documents the interleaving permanently.

### Making failures more likely

Run with more threads than cores, so the scheduler preempts threads mid-operation. Vary the work per thread. Run the suite on machines with different core counts. Some teams add a small randomised `Thread.yield()` in test hooks to perturb timing. None of these give a guarantee — a stress loop that passes is evidence, not proof — which is why critical structures also deserve Lincheck model checking.

> [!WARNING] Exceptions in worker threads
> An exception thrown inside a thread you created with `new Thread(...)` goes to the uncaught exception handler and is printed, but the test thread never sees it and the test passes. Always submit work through an executor and call `Future.get`, or collect worker exceptions explicitly (see [[c3-uncaught-handler]]).

## In real systems

- **Library and framework teams** (the JDK's `java.util.concurrent`, Netty, Caffeine, Kotlin coroutines) run JCStress or Lincheck suites alongside unit tests for their concurrent code.
- **Application teams** rely mostly on deterministic tests with latches for known interleavings, plus a few targeted stress tests around caches, idempotency and locking, run on every build with strict timeouts.
- **Flaky-test policies** typically quarantine and then fix sleep-based tests; CI dashboards that track per-test failure rates expose them quickly.
- **Production evidence** complements tests: thread dumps on hang detection, and metrics on contention, catch what tests missed.

## Trade-offs and alternatives

| Technique | Finds | Cost | Limits |
|---|---|---|---|
| Deterministic test with latches/hooks | A specific, known interleaving, every time | Low per test; needs hooks or injectable collaborators | Only the interleavings you thought of |
| Stress loop | Rare races and deadlocks by repetition | CPU time; careful design | Probabilistic; may miss bugs on some hardware |
| Lincheck | Atomicity/linearizability bugs, with an exact trace | A separate dependency; seconds per test | Model checking does not cover weak-memory effects |
| JCStress | Memory-model visibility and reordering effects | Separate project; long runs | Tiny tests only; not for whole components |

Static analysis (for example, tools that check `@GuardedBy` annotations) and code review catch some bugs no test will; the best defence is still simpler concurrency — immutable data, confinement and higher-level utilities — so there is less to test.

## Common mistakes

**Treating one green run as proof.** A concurrent test that passed once tells you that one interleaving worked. Prefer deterministic tests; otherwise repeat.

**Coordinating with `sleep`.** Slow and flaky. Wait on the event with a latch, future or join, with a generous timeout.

**Unbounded waits in tests.** `latch.await()` or `future.get()` without a timeout can hang a CI job for hours. Always bound waits in tests.

**Ignoring worker exceptions.** Use `Future.get` to surface them.

**Sharing state between iterations or tests.** A static cache or a reused executor carries state across iterations and makes failures irreproducible.

**Asserting on scheduling-dependent output.** Do not assert that thread A printed before thread B unless your test forced that order.

## Interview perspective

**"How would you test that this cache does not compute a value twice under concurrency?"** A strong answer forces the interleaving: inject a loader that counts calls and blocks on a latch, start two threads requesting the same key, release the loader, and assert one call. Mention bounded waits and `Future.get` to surface exceptions.

**"Why is `Thread.sleep` in a test a smell?"** It guesses at timing, makes tests slow on success and flaky under load, and creates no happens-before edge.

**"What is linearizability, and how would you check it?"** Every concurrent history's results match some sequential ordering consistent with real-time order. Lincheck checks it automatically.

**"How is JCStress different from a stress test?"** It targets memory-model outcomes in tiny litmus tests and classifies each result as acceptable, interesting or forbidden.

## Practice

1. Write a deterministic test with a hook that proves a check-then-act bug in a `HashMap`-based "register if absent" method. Fix it with `ConcurrentHashMap.putIfAbsent` ([[c3-chm-atomic-operations]]) and adapt the test.
2. Find a test in a codebase you know that uses `Thread.sleep` to wait for another thread and rewrite it with a latch or future.
3. Write a stress loop for a bounded buffer that checks no items are lost or duplicated, logs a seed, and dumps threads on timeout.
4. Read the JCStress sample on store buffering and predict which outcomes become forbidden with `volatile`.
5. Sketch the `@Operation` methods you would declare for a Lincheck test of a concurrent stack.

```quiz
Q: A test starts a worker thread, calls `Thread.sleep(100)`, then asserts the worker's result. Why is replacing the sleep with `future.get(5, TimeUnit.SECONDS)` better?
- [ ] It makes the worker run faster
- [x] It returns as soon as the work is done, gives a happens-before edge, and only waits 5 s if the code is broken
- [ ] It guarantees the worker never throws
> `Future.get` waits for the actual event, so success is fast and slow machines do not fail the test; it also makes the worker's writes visible. The 5-second timeout only turns a hang into a failure. Sleep guesses at timing and provides no visibility guarantee.
```

```quiz
Q: What does a `CountDownLatch` start gate add to a stress test?
- [ ] It makes the test deterministic
- [x] It releases all workers at once so their operations really overlap
- [ ] It prevents race conditions in the code under test
> Without a gate, early workers can finish before later ones start, so the race window is rarely hit. The gate increases overlap but does not choose an interleaving, so the test is still probabilistic.
```

```quiz
Q: Which tool would you use to show that two plain-field writes in different threads can both be invisible to the other thread's subsequent read?
- [ ] Lincheck model checking
- [x] JCStress
- [ ] A JUnit test with `@Timeout`
> This is a memory-model (store buffering) outcome. JCStress runs litmus tests designed to expose such results. Lincheck's model checking assumes sequentially consistent memory, so it cannot show this effect; a plain JUnit test rarely hits it.
```

## Quick revision {#quick-revision}

- Concurrency bugs depend on interleavings; a passing test proves only that one interleaving worked.
- Deterministic tests: hooks plus `CountDownLatch` force an exact interleaving every run.
- Start gate: `ready` latch + `go` latch makes workers overlap; still probabilistic.
- `CyclicBarrier.await(timeout, unit)` for phase-based code.
- Never coordinate with `sleep`: slow, flaky, no happens-before. Wait on join/future/latch/queue with a timeout.
- Timeouts in tests are safety nets that end a hung test, not ordering tools. Inject clocks for time-based code.
- Stress loop: fresh state per iteration, start gate, bounded waits, thread dump on hang, report iteration/seed/values, `shutdownNow` in `finally`.
- Surface worker exceptions with `Future.get`.
- JCStress: litmus tests of JMM outcomes; `@JCStressTest`, `@State`, `@Actor`, `@Outcome` (ACCEPTABLE / ACCEPTABLE_INTERESTING / FORBIDDEN), `@Arbiter`.
- Lincheck: `@Operation` methods; stress and model-checking strategies; checks linearizability; prints the failing interleaving.

## Key takeaways {#key-takeaways}

- Concurrent tests must control interleavings where possible and search them where not.
- Latches and test hooks turn rare races into reproducible, documented failures.
- `sleep` is never a synchronisation mechanism in tests; wait for events with bounded timeouts.
- Stress loops are useful only with timeouts, failure capture and clean state.
- JCStress answers "what can a thread observe?"; Lincheck answers "does this data structure behave like its sequential version?".
- Passing stress tests are evidence, not proof — simpler concurrency designs leave less to test.
