---
summary: Synchronizers are objects whose only job is to make threads wait for each other at the right moment. You will learn the five that java.util.concurrent provides — CountDownLatch, CyclicBarrier, Phaser, Semaphore and Exchanger — what each one's state means, when a thread blocks and when it is released, and how to pick the right one instead of hand-rolling wait/notify.
difficulty: intermediate
minutes: 65
objectives:
  - Explain what a synchronizer is and how its internal state decides whether a thread blocks or passes
  - Use CountDownLatch for one-shot "wait until N things happen" coordination and avoid stuck latches
  - Compare CyclicBarrier and Phaser for multi-phase algorithms, including barrier actions and dynamic parties
  - Apply Semaphore to bound concurrent access to a resource and release permits safely
  - Choose the right synchronizer (or a higher-level alternative) for a given coordination problem
---

## Introduction

Locks answer one question: "may I touch this shared data right now?" Many concurrency problems ask a different question: "has the thing I am waiting for happened yet?" A test wants to start ten threads at exactly the same moment. A server must not accept traffic until its three caches are warm. A simulation must finish step 4 on every worker before any worker starts step 5. A service may make at most twenty calls to a fragile downstream system at once.

You could build each of those with `wait()` and `notifyAll()` ([[c3-wait-notify]]), a lock, a counter and a loop guarding against spurious wakeups. People did, before Java 5, and they got it wrong often. The `java.util.concurrent` package instead provides **synchronizers**: small objects that hold some state and block or release threads according to that state. Each one packages a coordination pattern so you write `latch.await()` instead of twenty lines of monitor code.

This lesson covers the five standard synchronizers:

| Synchronizer | Question it answers | Reusable? |
|---|---|---|
| `CountDownLatch` | Have N events happened yet? | No (one-shot) |
| `CyclicBarrier` | Have all N threads reached this point? | Yes, automatically |
| `Phaser` | Have all currently registered parties finished this phase? | Yes, with changing parties |
| `Semaphore` | Is one of the N permits free? | Yes |
| `Exchanger` | Is my partner here to swap objects with? | Yes |

They show up constantly in tests, start-up code, batch jobs and rate limiting, and they are standard interview material because each one has a precise contract that is easy to misuse.

## Before you start

- **Thread lifecycle and blocking** — what `start()`, `join()` and a blocked thread look like. See [[c3-thread-lifecycle]] and [[c3-thread-states]].
- **Interruption** — every blocking method here throws `InterruptedException`; you need to know how to handle it. See [[c3-interruption]].
- **Locks and conditions** — synchronizers are built on the same machinery. See [[c3-locks]] and [[c3-lock-condition]].
- **Atomic variables** — the examples use `AtomicInteger` for counting. See [[c3-atomics]].

## The intuition

Each synchronizer is a familiar real-world gate:

- A **CountDownLatch** is a rocket launch countdown. It starts at some number, each event brings it down by one, and the moment it reaches zero everyone waiting is released. It cannot count back up — you build a new rocket for the next launch.
- A **CyclicBarrier** is a tour guide who waits at each stop until the whole group of N has arrived, then everyone walks to the next stop together. The guide resets automatically at every stop.
- A **Phaser** is the same tour, except people can join or leave the group between stops and the guide counts whoever is currently signed up.
- A **Semaphore** is a car park with N spaces and a barrier arm. A car takes a ticket to enter and returns it when leaving; when all tickets are out, arriving cars queue.
- An **Exchanger** is two people meeting to swap packages: whoever arrives first waits for the other, then they trade.

The analogies stop working in one way: real gates are physical, while a synchronizer's "waiting" is a thread being parked by the JVM, and what it guarantees is not only timing but **memory visibility** — writes made before a release are visible to threads after they pass. That second part is what makes the shared data in the examples below safe to read.

## How synchronizers work internally

`CountDownLatch` and `Semaphore` are built on **AbstractQueuedSynchronizer (AQS)** ([[c3-aqs]]), the same framework under `ReentrantLock`. AQS holds a single `volatile int state` and a queue of waiting threads. Each synchronizer interprets `state` in its own way: for a latch it is the remaining count, for a semaphore the number of free permits. A thread that tries to pass checks `state` (and changes it with compare-and-set, [[c3-cas]]); if it cannot pass, AQS adds it to the queue and parks it with `LockSupport.park` ([[c3-locksupport]]). When another thread changes `state` so that waiters may pass, AQS unparks them.

`CyclicBarrier` is built differently, on a `ReentrantLock` and a `Condition`, with a generation object that is replaced on every trip. `Phaser` packs its phase number and party counts into one `long` updated with CAS, and keeps its own lists of waiting threads. `Exchanger` uses a CAS-based slot (and an arena of slots under contention) where the first thread parks its item.

All five give a **happens-before** guarantee ([[c3-happens-before]]): actions in a thread before it counts down, arrives, releases or exchanges are visible to the threads that are released because of it. That is why the examples can read plain arrays and lists filled by other threads without extra locking.

## CountDownLatch {#c3-countdownlatch}

A **`CountDownLatch`** is a one-shot gate that starts closed with a count you choose and opens permanently when the count reaches zero. Any thread can call `countDown()` to decrease the count by one; any thread can call `await()` to block until the count is zero. Once open, it stays open — later `await()` calls return immediately and the count can never be reset.

The two threads involved are often different: workers count down, and a coordinator awaits. Counting down never blocks.

### Two classic uses

The **completion signal**: a coordinator starts N tasks and waits until all have finished, using a latch of N where each task counts down once. The **start signal**: N threads are created and wait on a latch of 1, and the coordinator releases them all at once with a single `countDown()`. This is how you make threads start as close to simultaneously as possible in a concurrency test ([[c3-test-with-coordinators]]). The example uses both:

```java title="LatchDemo.java"
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

public class LatchDemo {
    public static void main(String[] args) throws InterruptedException {
        int services = 3;
        CountDownLatch startSignal = new CountDownLatch(1);
        CountDownLatch ready = new CountDownLatch(services);
        AtomicInteger warmed = new AtomicInteger();

        for (int i = 0; i < services; i++) {
            new Thread(() -> {
                try {
                    startSignal.await();          // wait for the "go"
                    warmed.incrementAndGet();     // pretend to warm a cache
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    ready.countDown();            // always count down, even on failure
                }
            }).start();
        }

        System.out.println("count before go = " + ready.getCount());
        startSignal.countDown();                  // release all workers at once
        ready.await();                            // block until all three counted down
        System.out.println("all ready, warmed = " + warmed.get());
        System.out.println("count after = " + ready.getCount());
    }
}
```

```output
count before go = 3
all ready, warmed = 3
count after = 0
```

Walk through it. The three workers start and immediately block on `startSignal.await()`, because its count is 1. The main thread prints the `ready` count — still 3, since no worker can have passed the start gate. One `countDown()` on `startSignal` opens it and all three proceed. Each increments `warmed` and counts `ready` down. The main thread's `ready.await()` returns only when the third countdown arrives, so `warmed` is guaranteed to be 3 when printed.

### The `finally` rule

Put `countDown()` in a `finally` block. If a worker throws before counting down, the count never reaches zero and the coordinator waits forever — a hang with no exception and no log line. In production code also prefer the timed form, `boolean done = latch.await(30, TimeUnit.SECONDS)`, which returns `false` on timeout so you can report which tasks never finished instead of hanging ([[c3-timeouts-deadlocks]]).

### Rules worth knowing

- `countDown()` when the count is already zero does nothing. Extra countdowns are harmless; missing ones hang.
- `await()` responds to interruption by throwing `InterruptedException`.
- A latch only knows *how many* events happened, not *which*. If a task can count down twice by mistake, another task's missing countdown is hidden.
- `getCount()` is for logging and debugging, not for decisions — it may change the instant after you read it.

When the tasks are submitted to an executor, `invokeAll` or `CompletableFuture.allOf(...).join()` often replace a completion latch and also deliver results and exceptions, which a latch cannot ([[c3-executors]], [[c3-completablefuture]]).

## CyclicBarrier {#c3-cyclicbarrier}

A **`CyclicBarrier`** makes a fixed group of N threads wait for each other at a common point. Each thread calls `await()`; the first N−1 to arrive block; when the Nth arrives, the barrier **trips**, all N are released together, and the barrier resets itself for the next round. "Cyclic" refers to that automatic reuse.

The difference from a latch is who waits. With a latch, waiters and counters are usually different threads, and the count is of *events*. With a barrier, every participant is both: arriving *is* the signal, and every participant waits for all the others. Use a barrier when a group of threads works in **rounds** and no thread may start round k+1 until every thread has finished round k — parallel simulations, iterative numerical solvers, and multi-pass data processing.

### The barrier action

The constructor `new CyclicBarrier(n, action)` takes an optional `Runnable` that runs once per trip, in the last thread to arrive, after all N have arrived and **before** any of them is released. That makes it the natural place to combine the round's results, because every worker is guaranteed to be waiting and none has started overwriting its data for the next round.

```java title="BarrierDemo.java"
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CyclicBarrier;

public class BarrierDemo {
    static final int WORKERS = 3, ROUNDS = 3;
    static final long[] partial = new long[WORKERS];
    static int round = 0;

    public static void main(String[] args) throws InterruptedException {
        // The barrier action runs once per trip, in the last thread to arrive,
        // before any waiting thread is released.
        CyclicBarrier barrier = new CyclicBarrier(WORKERS, () -> {
            long total = 0;
            for (long p : partial) total += p;
            System.out.println("round " + round++ + " total = " + total);
        });

        Thread[] ts = new Thread[WORKERS];
        for (int w = 0; w < WORKERS; w++) {
            final int id = w;
            ts[w] = new Thread(() -> {
                try {
                    for (int r = 0; r < ROUNDS; r++) {
                        partial[id] = (long) (id + 1) * (r + 1);   // this round's work
                        barrier.await();                           // wait for the others
                    }
                } catch (InterruptedException | BrokenBarrierException e) {
                    System.out.println("barrier broken: " + e);
                }
            });
            ts[w].start();
        }
        for (Thread t : ts) t.join();
        System.out.println("broken? " + barrier.isBroken());
    }
}
```

```output
round 0 total = 6
round 1 total = 12
round 2 total = 18
broken? false
```

In round r, worker `id` writes `(id + 1) * (r + 1)`, so the round totals are 1+2+3 = 6, then 12, then 18. The output is deterministic even though the three workers run in arbitrary order, because the action reads `partial` only when all three have written it, and no worker writes again until the action has finished. Plain array accesses are safe here thanks to the barrier's happens-before edges; `round` is touched only inside the action, which runs in one thread per trip.

`await()` returns an arrival index (N−1 for the first to arrive down to 0 for the last), which you can use to pick one thread for extra work instead of a barrier action.

### The broken barrier

A barrier is all-or-nothing. If any waiting thread is interrupted, times out (`await(timeout, unit)`), or the barrier action throws, the barrier enters a **broken** state: every thread currently waiting, and every thread that calls `await()` later, gets a `BrokenBarrierException` (the interrupted one gets `InterruptedException`, the timed-out one `TimeoutException`). This is deliberate — if one member of the group failed, the others must not wait forever for it. `reset()` returns the barrier to its initial state but breaks it for any thread currently waiting, so call it only when you know the group has stopped.

The fixed party count is the barrier's main limitation. If one worker finishes early and stops calling `await()`, the others hang at the next round. When the number of participants changes over time, use a `Phaser`.

## Phaser {#c3-phaser}

A **`Phaser`** (Java 7) is a reusable barrier whose number of participants, called **registered parties**, can change while it is in use. It numbers its rounds: the **phase** starts at 0 and increases by one each time every registered party has arrived. Parties can join with `register()` and leave with `arriveAndDeregister()` at any time, so it covers both latch-like and barrier-like coordination plus cases neither handles.

### The vocabulary

| Method | Meaning |
|---|---|
| `new Phaser(n)` | Start with n registered parties |
| `register()` / `bulkRegister(k)` | Add parties for the current and later phases |
| `arriveAndAwaitAdvance()` | Arrive and wait for the rest — like `CyclicBarrier.await()` |
| `arrive()` | Arrive without waiting (signal only); returns the phase number |
| `arriveAndDeregister()` | Arrive and leave; later phases need one fewer party |
| `awaitAdvance(phase)` | Wait for the given phase to end without being a party |
| `onAdvance(phase, parties)` | Override to run code when a phase ends; return `true` to terminate |

When the last arrival of a phase happens, `onAdvance` runs (the Phaser's equivalent of a barrier action), the phase number increments, and waiting parties are released. If `onAdvance` returns `true` the Phaser **terminates**: waits return immediately and `isTerminated()` becomes true. The default `onAdvance` terminates when the number of registered parties drops to zero.

### Parties that leave at different times

Here three workers stay for one, two and three phases respectively, and the main thread is also registered so that it controls when the work begins and can follow along:

```java title="PhaserDemo.java"
import java.util.concurrent.Phaser;

public class PhaserDemo {
    public static void main(String[] args) throws InterruptedException {
        Phaser phaser = new Phaser(1) {            // 1 party: the main thread
            @Override
            protected boolean onAdvance(int phase, int registeredParties) {
                System.out.println("phase " + phase + " done, parties = " + registeredParties);
                return registeredParties == 0;     // terminate when nobody is left
            }
        };

        Thread[] ts = new Thread[3];
        for (int i = 0; i < 3; i++) {
            final int phasesToRun = i + 1;         // worker i stays for i+1 phases
            phaser.register();
            ts[i] = new Thread(() -> {
                for (int p = 0; p < phasesToRun - 1; p++) {
                    phaser.arriveAndAwaitAdvance();
                }
                phaser.arriveAndDeregister();      // last phase: arrive and leave
            });
            ts[i].start();
        }

        while (!phaser.isTerminated()) {
            if (phaser.getRegisteredParties() == 1) {
                phaser.arriveAndDeregister();      // main leaves once workers are gone
            } else {
                phaser.arriveAndAwaitAdvance();
            }
        }
        for (Thread t : ts) t.join();
        System.out.println("terminated = " + phaser.isTerminated());
    }
}
```

```output
phase 0 done, parties = 3
phase 1 done, parties = 2
phase 2 done, parties = 1
phase 3 done, parties = 0
terminated = true
```

Trace it. Phase 0 starts with four parties: main plus three workers. Worker 0 arrives and deregisters; the other three arrive and wait. When the fourth arrival lands, `onAdvance(0, 3)` runs — the `registeredParties` argument is the count for the *next* phase. In phase 1, worker 1 deregisters, leaving main and worker 2. In phase 2, worker 2 deregisters and only main remains. In phase 3 main sees it is alone and deregisters, so `onAdvance(3, 0)` returns `true` and the Phaser terminates. A `CyclicBarrier` could not express this: its party count is fixed at construction.

Registering the coordinating thread itself is a common Phaser idiom: it stops the first phase from completing before all workers have been registered, which would otherwise be possible if early workers arrived while the main thread was still creating later ones.

### More capabilities

- **Signal without waiting.** `arrive()` lets a producer say "my part of this phase is done" and carry on, like a latch countdown that resets each phase.
- **Tiering.** A Phaser can have a parent (`new Phaser(parent)`). With thousands of parties, a tree of Phasers reduces contention on one shared state word; each child registers with its parent as a single party.
- **Timeouts and interruption.** `arriveAndAwaitAdvance()` is *not* interruptible. Use `awaitAdvanceInterruptibly(phase, timeout, unit)` when you need either.
- **Limits.** At most 65,535 parties per Phaser; phase numbers wrap around after `Integer.MAX_VALUE` to 0.

Phaser is the most flexible and the most complex of the five. If the party count is fixed, `CyclicBarrier` or `CountDownLatch` says what you mean more clearly.

## Semaphore {#c3-semaphore}

A **`Semaphore`** maintains a number of **permits**. `acquire()` takes a permit, blocking until one is available; `release()` returns one, possibly waking a waiting thread. With N permits, at most N threads can be between `acquire()` and `release()` at once. Unlike a lock, a semaphore does not limit access to one thread, and it has no notion of an owner: any thread can release a permit, including one that never acquired it.

This makes it the tool for **bounding concurrency**: no more than 20 simultaneous calls to a payment provider, no more than 4 concurrent large file uploads, no more than 100 open connections. It is also how you make a bounded resource pool.

```java title="SemaphoreDemo.java"
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;

public class SemaphoreDemo {
    static final Semaphore permits = new Semaphore(3);
    static final AtomicInteger inside = new AtomicInteger();
    static final AtomicInteger maxInside = new AtomicInteger();

    static void callDownstream() throws InterruptedException {
        permits.acquire();                 // blocks while 3 calls are in flight
        try {
            int now = inside.incrementAndGet();
            maxInside.accumulateAndGet(now, Math::max);
            Thread.sleep(20);              // simulated remote call
            inside.decrementAndGet();
        } finally {
            permits.release();             // always give the permit back
        }
    }

    public static void main(String[] args) throws InterruptedException {
        Thread[] ts = new Thread[10];
        for (int i = 0; i < ts.length; i++) {
            ts[i] = new Thread(() -> {
                try { callDownstream(); } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            ts[i].start();
        }
        for (Thread t : ts) t.join();
        System.out.println("max concurrent calls = " + maxInside.get());
        System.out.println("tryAcquire with 3 free: " + permits.tryAcquire(3));
        System.out.println("tryAcquire one more:    " + permits.tryAcquire());
    }
}
```

```output
max concurrent calls = 3
tryAcquire with 3 free: true
tryAcquire one more:    false
```

Ten threads compete for three permits, and the measured peak is 3 — it can never exceed 3. (On a slow or heavily loaded machine it could in principle be lower if threads never overlapped, but with a 20 ms call it reaches 3 in practice.) After all threads finish, all three permits are back, so `tryAcquire(3)` takes them all and the next `tryAcquire()` fails immediately rather than blocking.

### The acquire/release pattern

The `acquire(); try { ... } finally { release(); }` shape matters for the same reason as with locks: an exception between acquire and release would leak a permit forever, and after N leaks the resource is unreachable. Note that `acquire()` sits *outside* the `try`: if it throws `InterruptedException`, no permit was taken, and a `release()` in `finally` would hand out a permit that never existed — the semaphore would silently grow.

### Variants

- `tryAcquire()` returns `false` instead of waiting — good for **load shedding**: reject the request with HTTP 503 rather than queue it. `tryAcquire(timeout, unit)` waits a bounded time.
- `acquire(n)` / `release(n)` take or return several permits at once, for weighted resources (a large job takes 4 units of a 16-unit budget).
- `new Semaphore(n, true)` creates a **fair** semaphore: waiting threads get permits in arrival (FIFO) order. The default non-fair mode lets an arriving thread take a free permit ahead of queued ones (barging), which gives higher throughput but can starve a waiting thread ([[c3-fairness]]). Note that `tryAcquire()` without a timeout barges even on a fair semaphore.
- A semaphore with one permit is a **binary semaphore**, a mutual-exclusion gate. Unlike `ReentrantLock` it is not reentrant (the same thread acquiring twice blocks itself), and any thread can release it — occasionally useful, usually a sign you want a lock.
- `release()` beyond the initial count is allowed and simply increases the number of permits. That flexibility is a bug source: an accidental double release silently raises your concurrency limit.

With virtual threads, a semaphore is the recommended way to limit concurrent access to a resource, replacing the old habit of using a small thread pool as a limiter ([[c3-vt-semaphore]], [[c3-virtual-threads]]).

## Exchanger {#c3-exchanger}

An **`Exchanger<V>`** is a meeting point where exactly two threads swap objects. Each calls `exchange(myObject)`; the first to arrive blocks; when the second arrives, each receives the other's object and both continue. It is a two-party barrier that also transfers data.

The canonical use is **double buffering** between a producer and a consumer. The producer fills a buffer while the consumer drains another; when the producer's buffer is full and the consumer's is empty, they exchange, and each carries on with the other's buffer. No buffer is ever touched by both threads at once, and no new buffers are allocated.

```java title="ExchangerDemo.java"
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Exchanger;

public class ExchangerDemo {
    public static void main(String[] args) throws InterruptedException {
        Exchanger<List<Integer>> exchanger = new Exchanger<>();
        List<Integer> consumed = new ArrayList<>();

        Thread producer = new Thread(() -> {
            List<Integer> buffer = new ArrayList<>();
            try {
                for (int batch = 0; batch < 2; batch++) {
                    for (int i = 0; i < 3; i++) buffer.add(batch * 3 + i);
                    buffer = exchanger.exchange(buffer);   // hand full, get empty back
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });

        Thread consumer = new Thread(() -> {
            List<Integer> buffer = new ArrayList<>();
            try {
                for (int batch = 0; batch < 2; batch++) {
                    buffer = exchanger.exchange(buffer);   // hand empty, get full back
                    consumed.addAll(buffer);
                    buffer.clear();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });

        producer.start(); consumer.start();
        producer.join(); consumer.join();
        System.out.println("consumed " + consumed);
    }
}
```

```output
consumed [0, 1, 2, 3, 4, 5]
```

In each batch the producer fills its list with three numbers and calls `exchange`. The consumer has been waiting in `exchange` with an empty list. They swap: the consumer now holds the full list and drains it; the producer holds the empty list and refills it. The exchange's happens-before guarantee means the consumer sees every element the producer added, with no locking on the `ArrayList`. The main thread reads `consumed` safely after `join()`.

`exchange(x, timeout, unit)` throws `TimeoutException` if no partner arrives in time. If more than two threads use one Exchanger, they pair up in arbitrary order, which is rarely what you want. In practice Exchanger is the least used of the five; a `BlockingQueue` ([[c3-blockingqueue]]) or `SynchronousQueue` handles most producer–consumer hand-offs and allows producers and consumers to run at different rates ([[c3-producer-consumer]]).

## Choosing a synchronizer

```mermaid title="Picking a synchronizer"
flowchart TD
    Q{"What are you coordinating?"} -->|"Limit how many at once"| S["Semaphore"]
    Q -->|"Two threads swap data"| E["Exchanger"]
    Q -->|"Wait for events"| L{"Happens once?"}
    L -->|Yes| CDL["CountDownLatch"]
    L -->|"No, repeated rounds"| P{"Fixed group of threads?"}
    P -->|Yes| CB["CyclicBarrier"]
    P -->|"No, parties join and leave"| PH["Phaser"]
```

| | CountDownLatch | CyclicBarrier | Phaser | Semaphore |
|---|---|---|---|---|
| Who waits | Usually separate awaiting threads | All parties | Parties (or outsiders via `awaitAdvance`) | Threads wanting a permit |
| Reset | Never | Automatic each trip | Automatic each phase | Permits recycle |
| Party count | Fixed count of events | Fixed | Dynamic | n/a |
| Action on completion | No | Barrier action | `onAdvance` | No |
| On failure | Others wait (use timeouts) | Barrier breaks for all | Parties can deregister | Leaked permits shrink capacity |

## In real systems

**Tests.** A start latch releases N threads together to maximise interleaving, and a done latch with a timeout fails the test instead of hanging. Testing tools such as jcstress and Lincheck build this kind of coordination in ([[c3-concurrency-testing]]).

**Application start-up.** A service starts several initialisers in parallel and blocks readiness until a latch reaches zero, so its health check reports ready only when caches, connections and configuration are loaded.

**Bulkheads and rate limits.** Resilience libraries such as Resilience4j implement a semaphore-based bulkhead that caps concurrent calls per downstream dependency, so one slow dependency cannot consume every request thread ([[c3-pool-isolation]]).

**Batch and parallel computing.** Iterative algorithms — physics simulations, PageRank-style computations, game-of-life grids split across threads — use a barrier or Phaser per iteration. `ForkJoinPool` itself does not need them, because fork/join coordinates through `join()` ([[c3-forkjoin]]).

**Connection pools.** A pool of N connections is a semaphore of N permits plus a concurrent collection of idle connections: acquire a permit, take a connection, and release the permit when the connection is returned.

## Trade-offs and alternatives

Synchronizers are low-level compared to executors and futures. If what you really want is "run these tasks and give me their results", `ExecutorService.invokeAll`, `CompletableFuture.allOf` or structured concurrency ([[c3-structured-concurrency]]) carry results and exceptions and cancel the rest on failure — a latch carries neither. If you want a hand-off between producers and consumers, a `BlockingQueue` is simpler than an Exchanger. Reach for synchronizers when the coordination itself is the point: starting together, waiting in rounds, or bounding concurrency.

Against hand-written `wait`/`notify`, synchronizers win almost always: they handle spurious wakeups ([[c3-spurious-wakeup]]), interruption and timeouts correctly, and their names state intent. The cost is a small amount of object overhead, which is negligible.

## Common mistakes

**Countdown not in `finally`.** A worker that throws skips `countDown()`, and `await()` hangs forever. Count down in `finally`, and use `await(timeout, unit)`.

**Reusing a latch.** A `CountDownLatch` at zero stays at zero; the second "round" sails through without waiting. Create a new latch per round or use `CyclicBarrier`/`Phaser`.

**Releasing a permit you did not acquire.** Putting `acquire()` inside the `try` and `release()` in `finally` releases a phantom permit when `acquire()` is interrupted, permanently raising the limit. Acquire before `try`.

**Wrong party count on a barrier.** A `CyclicBarrier(4)` with three threads waits forever; with five, the fifth thread starts the next round alone and waits there. The count must equal the number of threads that call `await()` per round.

**Ignoring `BrokenBarrierException`.** Catching and continuing the loop sends the thread to `await()` again on a broken barrier, which throws immediately — a spinning error loop. Treat a broken barrier as the end of the group's work.

**Blocking a small thread pool on a synchronizer.** Submitting five tasks that each wait on a `CyclicBarrier(5)` to a pool of four threads deadlocks: the fifth task never gets a thread, so the barrier never trips. This is a form of thread-pool starvation ([[c3-thread-pool-starvation]]).

**Using `arriveAndAwaitAdvance()` where interruption matters.** It ignores interrupts. Use `awaitAdvanceInterruptibly`.

## Interview perspective

**"CountDownLatch vs CyclicBarrier?"** Latch: one-shot, counts events, waiters and counters usually differ, cannot reset. Barrier: reusable, counts arriving threads that all wait for each other, optional barrier action, breaks for everyone if one fails. A good answer gives an example of each: start-up readiness versus iterative rounds.

**"When would you use a Phaser?"** When the number of participants changes between phases, or when you need phase numbers, termination logic in `onAdvance`, or a tree of synchronizers for thousands of parties.

**"How would you limit calls to a downstream service to 10 at a time?"** A `Semaphore(10)` with acquire before `try` and release in `finally`; `tryAcquire` with a timeout to shed load rather than queue indefinitely; mention fairness if starvation matters, and that with virtual threads this replaces a fixed-size pool as the limiter.

**"Semaphore with one permit vs a lock?"** Both give mutual exclusion, but the semaphore has no owner (any thread may release), is not reentrant, and has no `Condition` support.

**"How are these implemented?"** Latch and Semaphore on AQS's `state` and wait queue, CyclicBarrier on `ReentrantLock` plus `Condition`. Mentioning that every release establishes happens-before shows real understanding.

## Practice

1. Write a `ParallelInitializer` that runs a list of `Runnable` initialisers on separate threads and returns only when all have completed, throwing an exception naming the stragglers if they do not finish within 5 seconds. Use a `CountDownLatch`, then rewrite it with `CompletableFuture.allOf` and compare.
2. Implement Conway's Game of Life on a 100×100 grid with four worker threads, each owning 25 rows, using a `CyclicBarrier` with a barrier action that swaps the current and next grids. Explain why the swap must be in the barrier action.
3. Modify the previous exercise so a worker can finish early (its region becomes static) and stop participating. Which synchronizer do you switch to, and what changes?
4. Build a `BoundedPool<T>` with `T borrow(long timeoutMs)` and `void giveBack(T item)` using a `Semaphore` and a `ConcurrentLinkedQueue`. What goes wrong if a caller calls `giveBack` twice for the same item, and how could you detect it?
5. Write a test that deliberately leaks a permit when a call throws, then show how the service's throughput degrades after N failures.

```quiz
Q: A coordinator creates a CountDownLatch(3) and starts three workers that each call countDown() at the end of their work. One worker throws an exception before reaching countDown(). What happens to the coordinator's latch.await()?
- [ ] It returns after the other two workers finish, because the exception counts as completion
- [ ] It throws the worker's exception
- [x] It blocks forever, because the count stays at 1
- [ ] It throws BrokenBarrierException
> A latch only counts countDown() calls; it knows nothing about exceptions in other threads. The count
> stays at 1 and the untimed await never returns. That is why countDown() belongs in finally and why
> production code uses await(timeout, unit). BrokenBarrierException belongs to CyclicBarrier.
```

```quiz
Q: Which statement about a CyclicBarrier's barrier action is true?
- [ ] It runs in a new background thread after all parties have been released
- [x] It runs once per trip in the last arriving thread, before any waiting party is released
- [ ] It runs in every party's thread when that party calls await()
- [ ] It runs only when the barrier breaks
> The action runs once, in the thread whose arrival trips the barrier, while all others are still waiting.
> That ordering is what makes it safe to combine every party's results there before anyone starts the next
> round.
```

```quiz
Q: Workers in an iterative algorithm sometimes finish early and stop taking part in later rounds. Which synchronizer fits best?
- [ ] CountDownLatch
- [ ] CyclicBarrier
- [x] Phaser
- [ ] Exchanger
> Phaser lets a party leave with arriveAndDeregister(), so later phases wait only for the remaining parties.
> A CyclicBarrier's party count is fixed, so the remaining workers would wait forever; a latch is one-shot.
```

```quiz
Q: Why should semaphore.acquire() be called before the try block rather than inside it?
- [ ] acquire() cannot be called inside a try block
- [ ] It makes the semaphore fair
- [x] If acquire() is interrupted, no permit was taken, and a release() in finally would add a permit that never existed
- [ ] release() inside finally would deadlock
> A semaphore has no owner and accepts any release, so releasing after a failed acquire silently increases
> the number of permits and raises the concurrency limit. Placing acquire() before try guarantees that
> finally releases only a permit that was actually obtained.
```

## Quick revision {#quick-revision}

- **Synchronizer**: an object whose state decides whether threads block or pass; every release gives happens-before to the released threads.
- **CountDownLatch(n)**: `countDown()` never blocks; `await()` blocks until zero; one-shot, no reset. Uses: start signal (latch of 1), completion signal (latch of N). Count down in `finally`; use timed `await`.
- **CyclicBarrier(n, action)**: all n parties `await()` each other; trips and resets automatically; action runs in the last arriver before release. Interrupt, timeout or action failure **breaks** it for everyone (`BrokenBarrierException`).
- **Phaser**: dynamic parties (`register`, `arriveAndDeregister`), numbered phases, `arrive()` to signal without waiting, `onAdvance` for per-phase logic and termination, tiering for many parties. `arriveAndAwaitAdvance` is not interruptible.
- **Semaphore(n[, fair])**: permits, no owner. `acquire()` before `try`, `release()` in `finally`. `tryAcquire` for load shedding; `acquire(k)` for weights; extra releases grow capacity. Fair = FIFO, non-fair = barging and higher throughput.
- **Exchanger<V>**: two threads swap objects at a meeting point; double buffering. Prefer `BlockingQueue` for most hand-offs.
- Implementation: Latch and Semaphore on AQS `state`; CyclicBarrier on `ReentrantLock` + `Condition`; Phaser and Exchanger on CAS.
- Blocking pool threads on a barrier larger than the pool deadlocks.

## Key takeaways {#key-takeaways}

- Synchronizers express "wait until something has happened" — a different question from the "may I touch this data" that locks answer — and they handle spurious wakeups, interruption and visibility for you.
- Use `CountDownLatch` for one-off events, `CyclicBarrier` for a fixed group working in rounds, `Phaser` when the group changes, `Semaphore` to bound concurrency, and `Exchanger` for a two-thread buffer swap.
- Most synchronizer bugs are hangs: a countdown skipped by an exception, a wrong party count, a leaked permit, or tasks waiting on each other in a pool too small to run them all. Countdowns and releases belong in `finally`, and waits should have timeouts.
- A barrier breaking for everyone when one party fails is a feature, not a bug: it turns a silent hang into an exception every party sees.
- When tasks produce results or can fail, higher-level tools such as `invokeAll`, `CompletableFuture` and structured concurrency usually express the coordination better than a bare latch.
