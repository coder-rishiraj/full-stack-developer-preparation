---
summary: A thread pool keeps a limited set of worker threads alive and feeds them tasks from a queue, so a server can run thousands of tasks without creating thousands of threads. You will learn why pools exist, how to size them for CPU-bound and I/O-bound work, how to isolate workloads, name and instrument pool threads, and how a pool can deadlock on itself.
difficulty: intermediate
minutes: 55
objectives:
  - Explain what a thread pool reuses and limits, and why thread-per-task breaks down under load
  - Calculate a starting pool size for CPU-bound and I/O-bound work and explain the formula's assumptions
  - Design bulkheads that stop one slow dependency from exhausting threads shared with other features
  - Write a ThreadFactory that names threads and sets handlers, and read pool saturation metrics
  - Diagnose and prevent thread-pool starvation deadlock caused by tasks waiting on tasks in the same pool
---

## Introduction

A web server receives a request, and something must run the code that handles it. The simplest design starts a new thread for every request and lets it die afterwards. That **thread-per-task** model works in a demo and fails in production, for three reasons.

**Threads are expensive to create.** A Java platform thread is backed by an operating-system thread. Creating one means a system call, kernel bookkeeping and reserving a stack (the default maximum stack size is 1 MB on 64-bit Linux and macOS, though memory is committed only as the stack is used). Starting and tearing down a thread costs tens of microseconds, which can exceed the cost of a small task.

**Threads are limited.** The operating system caps threads per process, and each thread's stack and kernel structures consume memory. A traffic spike that creates 20,000 threads can fail with `OutOfMemoryError: unable to create native thread`, and the failure takes the whole process with it.

**More threads do not mean more work done.** A machine with 8 cores runs at most 8 threads at any instant. With 2,000 runnable threads, the scheduler constantly switches between them; each **context switch** saves and restores registers and pollutes CPU caches. Past a point, adding threads makes throughput *worse*.

A **thread pool** solves all three. It starts a bounded number of **worker threads** and keeps them alive. Work is submitted as **tasks** (`Runnable` or `Callable` objects) into a queue, and each idle worker takes the next task, runs it, and returns for another. Creation cost is paid once, the maximum number of threads is fixed, and excess work waits in a queue (or is rejected) instead of creating more threads.

This is the producer-consumer pattern from [[c3-producer-consumer]]: submitters produce tasks, workers consume them, and a `BlockingQueue` sits in between. In Java the pool is an `ExecutorService`, most often a `ThreadPoolExecutor`. Its constructor parameters, queue choices, rejection policies and shutdown are taught in [[c3-executors]]. This lesson is about the engineering decisions around a pool: how many threads, how many pools, how to make them observable, and how they fail.

## Before you start

- **Threads and their states** — see [[c3-thread-lifecycle]] and [[c3-thread-states]].
- **Producer-consumer and `BlockingQueue`** — a pool is built on them. See [[c3-producer-consumer]].
- **`Runnable`, `Callable` and `Future`** — how tasks are written and results collected. See [[c3-thread-vs-runnable]] and [[c3-futures]].
- **Concurrency vs parallelism** — why 8 cores cannot run 100 threads at once. See [[c3-concurrency-vs-parallelism]].

## The intuition

Think of a supermarket. Opening a new checkout lane for each customer (thread-per-task) would mean hiring a cashier per customer: slow to set up and impossible at rush hour. Instead the store has a fixed number of lanes (workers) and a line (the queue). When the line becomes too long, the manager can open extra lanes up to the number of tills, or turn new customers away at the door (rejection).

Two decisions follow immediately. How many lanes? That depends on how long each cashier spends actually scanning versus waiting, for example for a card terminal. And should one line serve everyone? If one customer's price check takes twenty minutes, everyone behind waits; an express lane protects quick customers from slow ones. These are the questions of [[c3-pool-sizing|pool sizing]] and [[c3-pool-isolation|pool isolation]].

The analogy breaks in one respect: a cashier waiting for a card terminal is visibly idle, but a thread blocked on a network call looks the same as a busy one from the outside. That is why pools need metrics.

## Pools in the Java standard library

The `Executors` class has factory methods for common configurations. Each returns an `ExecutorService` backed by a specific queue and thread policy:

| Factory | Threads | Queue | Risk under overload |
|---|---|---|---|
| `newFixedThreadPool(n)` | Exactly `n` | Unbounded `LinkedBlockingQueue` | Queue grows until `OutOfMemoryError` |
| `newCachedThreadPool()` | 0 to `Integer.MAX_VALUE`, idle ones die after 60 s | `SynchronousQueue` (no storage) | Creates a thread per concurrent task, unbounded |
| `newSingleThreadExecutor()` | Exactly 1 | Unbounded | Same as fixed; serial execution |
| `newScheduledThreadPool(n)` | `n` core threads | Delay queue (unbounded) | Same; for delayed and periodic tasks |
| `newWorkStealingPool()` | Parallelism = cores | Per-worker deques | A `ForkJoinPool`; see [[c3-forkjoin]] |
| `newVirtualThreadPerTaskExecutor()` (Java 21) | New virtual thread per task | None | Concurrency is unbounded; limit it explicitly |

The fixed and cached pools are fine for tools and tests, but in services both hide an unbounded resource: queued tasks for the fixed pool, threads for the cached pool. Production services typically construct a `ThreadPoolExecutor` directly with a bounded queue, named threads and an explicit rejection policy ([[c3-threadpoolexecutor]]).

**Virtual threads** (Java 21, [[c3-virtual-threads]]) change the picture for blocking I/O. A virtual thread is cheap to create and does not hold an OS thread while blocked on most I/O, so a server can use one per task without pooling. The rule since Java 21 is: **do not pool virtual threads**. Pools of platform threads remain the tool for CPU-bound work, and for any work where you want the pool size itself to limit concurrency. With virtual threads you limit concurrency with a `Semaphore` instead ([[c3-vt-semaphore]]).

## CPU-Bound vs I/O-Bound Sizing {#c3-pool-sizing}

**Pool sizing** is choosing how many worker threads a pool should have. Too few and work queues up while the CPU sits idle; too many and threads compete for cores, memory and downstream connections. The right number depends mostly on one property of the tasks: how much of each task's time is spent **computing** on the CPU, and how much is spent **waiting** — for a database, a remote service, a disk or a lock.

### CPU-bound work

A **CPU-bound** task spends nearly all its time computing: image resizing, compression, parsing, encryption, number crunching. While it runs it needs a core. With `N` cores, at most `N` CPU-bound tasks make progress at once; a ninth thread on an 8-core machine only takes turns with the other eight.

So for CPU-bound work, a pool of about **`N` threads** (`Runtime.getRuntime().availableProcessors()`) is the starting point. *Java Concurrency in Practice* suggests `N + 1`, so that if one thread briefly stalls (a page fault, a pause) another can use the core. More threads than that add context switching and cache misses with no gain. Fewer leave cores idle.

`availableProcessors()` respects container limits. Since JDK 10 (and backported to 8u191), the JVM reads the container's CPU limit from Linux control groups, so a container limited to 2 CPUs on a 64-core host reports 2. You can override it with `-XX:ActiveProcessorCount=n`.

### I/O-bound work

An **I/O-bound** task spends most of its time waiting. A request handler might use 5 ms of CPU and then wait 95 ms for a remote API. While it waits, its thread is blocked and its core is free. To keep 8 cores busy, you need enough threads that while most wait, some are always ready to compute.

Brian Goetz's formula captures this:

```text
threads = cores × target utilisation × (1 + wait time / compute time)
```

With target utilisation 1 (aim to use all cores), the program below evaluates it for a few cases:

```java title="PoolSizing.java"
public class PoolSizing {
    // Threads needed to keep `cores` CPUs busy when each task waits `waitMs`
    // for every `computeMs` of CPU work: cores * (1 + wait / compute).
    static int ioPoolSize(int cores, double waitMs, double computeMs) {
        return (int) Math.ceil(cores * (1 + waitMs / computeMs));
    }

    public static void main(String[] args) {
        int cores = 8;   // fixed here so the output is reproducible; use availableProcessors()
        System.out.println("CPU-bound (no waiting):        " + ioPoolSize(cores, 0, 10));
        System.out.println("10 ms CPU, 10 ms DB call:      " + ioPoolSize(cores, 10, 10));
        System.out.println("5 ms CPU, 95 ms remote call:   " + ioPoolSize(cores, 95, 5));
        System.out.println("this machine reports cores > 0: "
                + (Runtime.getRuntime().availableProcessors() > 0));
    }
}
```

```output
CPU-bound (no waiting):        8
10 ms CPU, 10 ms DB call:      16
5 ms CPU, 95 ms remote call:   160
this machine reports cores > 0: true
```

Why does the formula work? A task that waits 95 ms per 5 ms of compute uses its core only 5 % of the time. To fill one core you need 20 such tasks in flight (1 + 95/5 = 20); to fill eight cores, 160.

### What the formula leaves out

The formula answers "how many threads keep the CPU busy?" It does not answer "how many threads can the rest of the system handle?", and that is often the real limit.

**Downstream capacity.** 160 threads all calling the same database need 160 connections. If the connection pool has 20, then 140 threads wait for a connection, and the real concurrency is 20. Size the thread pool and the connection pool together; a thread pool much larger than the connection pool only moves the queue somewhere less visible.

**Little's Law.** For a stable system, *concurrent requests = throughput × latency*. A service handling 400 requests per second at 100 ms each has 40 requests in flight on average, so a pool far below 40 forms a queue, and a pool far above 40 is mostly idle threads. This gives a sanity check that needs no knowledge of the CPU/wait split.

**Memory.** Each platform thread's stack and any per-thread buffers or `ThreadLocal` caches multiply by the pool size.

**Variance.** When the remote service slows from 95 ms to 2 s, the formula's answer jumps twentyfold. You do not want the pool to grow twentyfold; you want timeouts and isolation ([[c3-pool-isolation|bulkheads]]).

The practical method is: start from the formula or Little's Law, cap by downstream limits, then load-test while watching CPU utilisation, queue depth and latency ([[c3-pool-metrics|pool metrics]]), and adjust. For heavily I/O-bound work on Java 21, virtual threads remove the sizing question for threads themselves, leaving only the downstream limits.

> [!WARNING] Mixing CPU and I/O tasks in one pool
> A pool sized for I/O (say 160 threads) running CPU-heavy tasks will oversubscribe the cores 20 times. A pool sized for CPU (8 threads) running blocking calls will sit at 5 % CPU with a growing queue. Give the two kinds of work separate pools.

## Bulkheads & Pool Isolation {#c3-pool-isolation}

**Pool isolation** means giving different kinds of work their own thread pools instead of sharing one. The pattern is called a **bulkhead**, after the watertight compartments in a ship's hull: if one compartment floods, the walls stop the water from sinking the whole ship. In software, if one dependency becomes slow, only the threads in its compartment get stuck.

### The failure isolation prevents

Consider an online shop whose request threads call both a checkout service and a reporting service. One afternoon the reporting service starts taking 30 seconds to respond. Every request that touches reporting holds a thread for 30 seconds. Report requests keep arriving, and within a minute all 200 shared threads are blocked waiting on reports. Checkout requests, which would take 20 ms, now wait in the queue behind them. A slow, unimportant feature has taken down the most important one. This is how **cascading failures** begin.

With bulkheads, report calls run in their own small pool. When reporting slows down, that pool fills and starts rejecting, while the checkout pool is untouched:

```java title="Bulkheads.java"
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class Bulkheads {
    static ThreadPoolExecutor pool(int threads, int queue) {
        return new ThreadPoolExecutor(threads, threads, 0, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(queue));
    }

    public static void main(String[] args) throws Exception {
        ThreadPoolExecutor reportsPool = pool(2, 2);   // slow dependency gets its own pool
        ThreadPoolExecutor checkoutPool = pool(4, 10);
        CountDownLatch reportServiceHangs = new CountDownLatch(1);

        int reportRejections = 0;
        for (int i = 0; i < 10; i++) {
            try {
                reportsPool.execute(() -> {
                    try { reportServiceHangs.await(); } catch (InterruptedException e) { }
                });
            } catch (RejectedExecutionException e) {
                reportRejections++;   // fail fast instead of tying up more threads
            }
        }

        Future<String> checkout = checkoutPool.submit(() -> "checkout OK");
        System.out.println(checkout.get(1, TimeUnit.SECONDS));
        System.out.println("report requests rejected: " + reportRejections);

        reportServiceHangs.countDown();
        for (ExecutorService p : new ExecutorService[] {reportsPool, checkoutPool}) {
            p.shutdown();
            p.awaitTermination(5, TimeUnit.SECONDS);
        }
    }
}
```

```output
checkout OK
report requests rejected: 6
```

The latch stands in for a hung reporting service. Ten report requests arrive: two occupy the two report threads, two wait in the report queue, and the remaining six are rejected immediately with `RejectedExecutionException`. A caller can turn that into a fast error ("reports temporarily unavailable") instead of a hung request. Meanwhile checkout completes normally because its threads were never shared.

### How to draw the compartments

Isolate along the lines where failures should not spread:

- **By dependency.** One pool per slow or unreliable downstream service, sized to what that service can handle.
- **By workload type.** CPU-bound work and blocking I/O in separate pools, each sized appropriately ([[c3-pool-sizing|sizing]]).
- **By priority.** User-facing requests separate from background jobs, so a nightly batch cannot starve live traffic.
- **By tenant**, in multi-tenant systems where one noisy customer must not degrade the rest.

Bulkheads cost something. Each pool reserves threads that sit idle when its workload is quiet, so total thread count rises, and many small pools are harder to tune than one big one. Isolate the dependencies that are risky or important, not every call.

Thread pools are one way to build a bulkhead; a `Semaphore` limiting concurrent calls to a dependency is another, and is the natural choice with virtual threads, where there is no pool to size ([[c3-semaphore]]). Libraries such as Resilience4j provide both a thread-pool bulkhead and a semaphore bulkhead, usually combined with timeouts and circuit breakers so that a failing dependency is cut off entirely instead of merely contained.

Isolation also applies to pools you do not create yourself. `CompletableFuture.supplyAsync(task)` without an executor and `parallelStream()` both use the JVM-wide `ForkJoinPool.commonPool()`. A blocking call inside them occupies a common-pool thread that every other library in the process shares ([[c3-common-pool]]). Pass your own executor for blocking work ([[c3-cf-executors]]).

## ThreadFactory, Naming & Context {#c3-threadfactory}

A `ThreadFactory` is the object a pool asks whenever it needs a new worker thread. It is an interface with one method, `Thread newThread(Runnable r)`: the pool hands over the runnable that will become the worker's loop, and the factory returns an unstarted thread to run it. Supplying your own factory is how you control everything about pool threads that the pool itself does not: their **names**, whether they are **daemon** threads, their **priority**, their **uncaught-exception handler**, and any context they should carry.

### Why names matter

During an incident you will look at a thread dump (`jstack <pid>`, `jcmd <pid> Thread.print`) or a profiler, with hundreds of threads listed. The default factory names threads `pool-N-thread-M`, which says nothing about what they do. A name such as `invoice-pdf-3` tells you immediately which feature owns a blocked or busy thread. Names also appear in log lines if your log pattern includes the thread (`%thread` in Logback).

```java title="NamedThreads.java"
import java.util.Set;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class NamedThreads {
    static ThreadFactory named(String prefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return runnable -> {
            Thread t = new Thread(runnable, prefix + "-" + counter.getAndIncrement());
            t.setDaemon(false);   // explicit: pool threads keep the JVM alive until shutdown
            t.setUncaughtExceptionHandler((thread, e) ->
                    System.out.println(thread.getName() + " died: " + e.getMessage()));
            return t;
        };
    }

    public static void main(String[] args) throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(2, named("invoice-pdf"));
        Set<String> seen = new ConcurrentSkipListSet<>();
        for (int i = 0; i < 20; i++) {
            pool.execute(() -> seen.add(Thread.currentThread().getName()));
        }
        pool.shutdown();
        pool.awaitTermination(5, TimeUnit.SECONDS);
        System.out.println("threads that ran tasks: " + seen);

        ExecutorService unnamed = Executors.newSingleThreadExecutor();
        unnamed.execute(() -> System.out.println("default name: "
                + Thread.currentThread().getName()));
        unnamed.shutdown();
        unnamed.awaitTermination(5, TimeUnit.SECONDS);
    }
}
```

```output
threads that ran tasks: [invoice-pdf-1, invoice-pdf-2]
default name: pool-1-thread-1
```

Twenty tasks ran on exactly two threads, both carrying the feature name, which is the reuse a pool promises. The counter is an `AtomicInteger` because a pool may create threads from several submitting threads at once. The default pool's name `pool-1-thread-1` is what an unnamed pool shows in a dump; the `1` after `pool-` increments for each default factory created in the JVM.

Since Java 21 the builder API gives the same result without a lambda: `Thread.ofPlatform().name("invoice-pdf-", 1).factory()` returns a factory producing `invoice-pdf-1`, `invoice-pdf-2` and so on. Guava's `ThreadFactoryBuilder().setNameFormat("api-%d")` and Spring's `CustomizableThreadFactory` are common third-party equivalents.

### The other settings

**Daemon status.** The JVM exits when only daemon threads remain ([[c3-daemon-threads]]). Pool threads are normally non-daemon, so a pool you forget to shut down keeps the JVM running. Making them daemon avoids the hang but lets the JVM exit in the middle of a task, so daemon pool threads suit only work that may be safely abandoned.

**Uncaught-exception handler.** If a task submitted with `execute` throws, the exception propagates out of the worker, the thread's uncaught-exception handler runs (by default it prints the stack trace to `System.err`), the worker dies and the pool replaces it. Setting a handler in the factory routes these to your logging ([[c3-uncaught-handler]]). Tasks submitted with `submit` behave differently: the exception is captured in the returned `Future` and the handler never runs, so an unchecked `Future` silently swallows failures.

### Context propagation

Pool threads are reused across unrelated tasks, which affects anything stored per thread. A `ThreadLocal` set by one task is still there when the next task runs on the same worker, which can leak memory or, worse, leak one user's data into another user's request ([[c3-threadlocal]]). Conversely, context that lives in the *submitting* thread, such as a logging Mapped Diagnostic Context (MDC) with a request id, a security principal or a tracing span, is **not** visible inside the task, because the task runs on a different thread.

The factory runs once per thread, not once per task, so it cannot solve per-task context. That is done by wrapping each task: capture the context at submission time, install it before running, and clear it in `finally`. Spring's `TaskDecorator` and the OpenTelemetry context-wrapping executors do exactly this. Since Java 21, scoped values offer a structured alternative for passing context into child tasks (a preview feature in Java 21 to 24; see [[c3-scoped-values]]).

## Pool Saturation Metrics {#c3-pool-metrics}

**Saturation** is the state in which a pool cannot take on more work immediately: every worker is busy and tasks are waiting in the queue, or being rejected. Pool metrics are the numbers that tell you how close a pool is to saturation and whether it is keeping up. Without them, a struggling pool looks exactly like a slow downstream service, because both show up only as rising latency.

`ThreadPoolExecutor` exposes the raw numbers through getters:

| Method | Meaning |
|---|---|
| `getPoolSize()` | Worker threads that currently exist |
| `getActiveCount()` | Approximate number of threads running a task right now |
| `getQueue().size()` | Tasks waiting for a worker |
| `getQueue().remainingCapacity()` | Free slots in the queue |
| `getLargestPoolSize()` | Most threads that ever existed at once |
| `getCompletedTaskCount()` | Approximate tasks finished so far |
| `getTaskCount()` | Approximate tasks ever scheduled (completed + running + queued) |

There is no getter for rejections: count them yourself in a custom `RejectedExecutionHandler` or around `execute`. The "approximate" values are snapshots computed while tasks change state, which is fine for monitoring and not suitable for program logic.

This program saturates a pool of two threads with a queue of three and reads the gauges:

```java title="PoolMetrics.java"
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class PoolMetrics {
    public static void main(String[] args) throws InterruptedException {
        ThreadPoolExecutor pool = new ThreadPoolExecutor(
                2, 2, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(3));
        CountDownLatch started = new CountDownLatch(2);
        CountDownLatch release = new CountDownLatch(1);

        int rejected = 0;
        for (int i = 0; i < 6; i++) {
            try {
                pool.execute(() -> {
                    started.countDown();
                    try { release.await(); } catch (InterruptedException ignored) { }
                });
            } catch (RejectedExecutionException e) {
                rejected++;
            }
        }
        started.await();   // both workers are now inside a task
        print("saturated", pool, rejected);

        release.countDown();
        pool.shutdown();
        pool.awaitTermination(5, TimeUnit.SECONDS);
        print("after drain", pool, rejected);
    }

    static void print(String label, ThreadPoolExecutor p, int rejected) {
        System.out.printf("%-11s pool=%d active=%d queued=%d remaining=%d completed=%d rejected=%d%n",
                label, p.getPoolSize(), p.getActiveCount(), p.getQueue().size(),
                p.getQueue().remainingCapacity(), p.getCompletedTaskCount(), rejected);
    }
}
```

```output
saturated   pool=2 active=2 queued=3 remaining=0 completed=0 rejected=1
after drain pool=0 active=0 queued=0 remaining=3 completed=5 rejected=1
```

Six tasks meet capacity five (two running, three queued), so one is rejected. The `started` latch makes the first reading reliable: without it, `getActiveCount()` might be read before the workers had begun their tasks. After the release, all five accepted tasks complete and, because the pool was shut down, the workers exit (`pool=0`).

### Which signals matter

- **Utilisation**: `active / maximumPoolSize`. Persistently near 100 % means the pool is the bottleneck, or what it calls is slow.
- **Queue depth** and its trend. A queue that grows during a burst and drains afterwards is doing its job. A queue that grows steadily means arrivals exceed throughput, and it will fill.
- **Queue wait time**: how long a task waited before starting. It is the latency the pool adds and the best user-facing signal. It is not built in; measure it by recording the submission time in a task wrapper, or by overriding `beforeExecute`.
- **Rejections**: any non-zero rate means callers are being refused; alert on it.
- **Task execution time**, via `beforeExecute`/`afterExecute` hooks, to tell "tasks got slower" apart from "more tasks arrived".

In Spring Boot, Micrometer's `ExecutorServiceMetrics` binds these gauges for registered executors, publishing metrics such as `executor.active`, `executor.queued`, `executor.pool.size` and `executor.completed`. In a thread dump, saturation looks like every worker named `orders-*` in `RUNNABLE` or blocked on the same downstream call, which is where good thread names pay off.

### Reading the combinations

| Utilisation | Queue | CPU | Likely meaning |
|---|---|---|---|
| High | Growing | High | CPU-bound and out of cores: optimise or scale out |
| High | Growing | Low | Threads blocked on I/O or locks: downstream is slow, or pool too small for I/O |
| Low | Empty | Any | Over-provisioned; fine unless memory is tight |
| High | Full, rejections | Low | A dependency has stalled; bulkheads and timeouts should be containing it |

## Thread-Pool Starvation Deadlock {#c3-thread-pool-starvation}

**Thread-pool starvation deadlock** happens when tasks running in a pool wait for other tasks that need a thread from the *same* pool, and every thread is occupied by a waiting task. The tasks being waited on sit in the queue forever because no worker is free to run them, and the workers never become free because they are waiting for those tasks. No locks are involved, so classic deadlock detection does not see it, but the effect is the same: progress stops.

The smallest case is a single-thread pool whose task submits a subtask and waits for it:

```java title="StarvationDeadlock.java"
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public class StarvationDeadlock {
    public static void main(String[] args) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(1);

        Future<String> outer = pool.submit(() -> {
            // The inner task is queued behind... the task that is waiting for it.
            Future<String> inner = pool.submit(() -> "inner result");
            try {
                return "outer got " + inner.get(500, TimeUnit.MILLISECONDS);
            } catch (TimeoutException e) {
                return "outer timed out: the only worker is busy waiting for itself";
            }
        });

        System.out.println(outer.get());
        pool.shutdown();
        System.out.println("terminated: " + pool.awaitTermination(1, TimeUnit.SECONDS));
    }
}
```

```output
outer timed out: the only worker is busy waiting for itself
terminated: true
```

The outer task occupies the only worker. It submits the inner task, which goes into the queue, and then waits for it. The inner task needs a worker; the only worker is the one waiting. Without the 500 ms timeout, `inner.get()` would block forever and so would the program. With the timeout the outer task gives up; once it returns, the worker is free and runs the queued inner task, which is why the pool still terminates cleanly.

With a pool of `n` threads the same thing happens as soon as `n` outer tasks run at once. The code works in development with light load, then hangs in production when concurrency first reaches the pool size, which makes it hard to reproduce.

```mermaid title="Two workers, both waiting on queued children"
flowchart LR
  W1["Worker 1: parent A waits"] -->|"waits for"| CA["child A (queued)"]
  W2["Worker 2: parent B waits"] -->|"waits for"| CB["child B (queued)"]
  CA -->|"needs a free worker"| W1
  CB -->|"needs a free worker"| W2
```

### Other forms

- **Dependent pipeline stages in one pool**: stage 1 tasks block waiting on stage 2 results computed in the same pool.
- **Bounded resources inside tasks**: 50 tasks each holding a pool thread while waiting for one of 10 database connections, while the tasks that would release connections wait in the queue for a thread.
- **`CompletableFuture.join()` inside async callbacks** that run on the same small executor.
- **Producer-consumer within one pool**: a producer task blocked on a full queue, and the consumer tasks that would drain it queued behind it.

A related, milder problem is **pool exhaustion** without a cycle: all threads blocked on a slow external call. That recovers when the call returns; starvation deadlock never does.

### Prevention

1. **Do not block on tasks of the same pool.** Use separate pools for parent and child levels, so children always have threads of their own.
2. **Compose instead of waiting.** With `CompletableFuture`, chain with `thenCompose`/`thenCombine` so no thread sits in `get()` ([[c3-completablefuture]]). The parent's thread returns to the pool and the continuation runs when the child completes.
3. **Use a pool designed for it.** `ForkJoinPool` handles recursive `fork`/`join`: a worker that joins an unfinished subtask runs queued tasks itself (work stealing) instead of only waiting ([[c3-forkjoin]]).
4. **Use virtual threads for blocking fan-out** (Java 21). Each task gets its own thread, so a waiting parent never takes a thread from a child ([[c3-vt-per-task]]). Structured concurrency formalises parent-child waiting ([[c3-structured-concurrency]]).
5. **Always put timeouts on `get()`**, so a starvation bug becomes an error you can see instead of a silent hang.

To diagnose a hang in production, take a thread dump: every worker of one pool parked in `FutureTask.get` (or `CompletableFuture.get`), plus a non-empty queue in the pool metrics, is the signature.

> [!INTERVIEW] "Can a thread pool deadlock without any locks?"
> Yes. Describe a task that submits a subtask to the same bounded pool and blocks on its `Future`. Once every worker is a waiting parent, the children can never be scheduled. Then give the fixes: separate pools, non-blocking composition, `ForkJoinPool`, or virtual threads.

## How it works internally

A `ThreadPoolExecutor` worker is an inner class, `Worker`, that extends `AbstractQueuedSynchronizer` (used as a simple non-reentrant lock marking "running a task") and implements `Runnable`. Its thread runs a loop:

```text
task = firstTask
while task != null or (task = getTask()) != null:
    lock worker; beforeExecute(thread, task)
    task.run()
    afterExecute(task, exception); unlock worker; completedTasks++
worker exits → processWorkerExit (pool may replace it)
```

`getTask()` calls `workQueue.take()` for core threads, so they park until work arrives, and `workQueue.poll(keepAliveTime)` for threads above the core size, which return `null` and exit if idle that long. That is how the pool shrinks after a burst. The decision of when to create a worker, queue a task or reject it is covered in [[c3-threadpoolexecutor]].

An idle pool therefore costs only memory: parked workers are in the `WAITING` state and use no CPU. In a thread dump they appear parked inside `LinkedBlockingQueue.take` or `ArrayBlockingQueue.take`, which is normal.

## In real systems

**Servlet containers.** Tomcat's connector has its own pool of request threads (default `maxThreads` 200 in Tomcat 9 and 10, configured in Spring Boot as `server.tomcat.threads.max`). Every blocking call in a controller holds one of those threads. Since Spring Boot 3.2, `spring.threads.virtual.enabled=true` runs requests on virtual threads instead.

**Application pools.** Spring's `ThreadPoolTaskExecutor` wraps a `ThreadPoolExecutor` for `@Async` methods; its core size, queue capacity and thread name prefix are configuration properties. Teams typically define one per workload, which is pool isolation in configuration form.

**Database connection pools** such as HikariCP are not thread pools but limit concurrency in the same way and must be sized together with them. HikariCP's own guidance favours small connection pools, often near `cores × 2` on the database server, because the database's CPU and disks have the same limits discussed in [[c3-pool-sizing|sizing]].

## Trade-offs and alternatives

| Model | Good at | Watch out for |
|---|---|---|
| Platform thread pool | CPU-bound work; bounding concurrency | Sizing; blocking wastes threads; starvation |
| Virtual thread per task (Java 21) | Many concurrent blocking I/O tasks | No built-in concurrency limit; pinning in some cases ([[c3-vt-pinning]]) |
| `ForkJoinPool` | Recursive divide-and-conquer, parallel streams | Blocking tasks in the common pool |
| Event loop (Netty, WebFlux) | Very high connection counts on few threads | Any blocking call stalls everything on that loop |

## Common mistakes

**Using `newFixedThreadPool` or `newCachedThreadPool` in a service without thinking about bounds.** One has an unbounded queue, the other unbounded threads. Build a `ThreadPoolExecutor` with explicit limits.

**One shared pool for everything.** A single slow dependency drains it. Separate pools by dependency and workload.

**Sizing by guesswork.** "200 threads, because Tomcat does" ignores the CPU/wait profile and downstream limits. Calculate a starting point, then measure.

**Leaving threads unnamed.** Thread dumps full of `pool-7-thread-12` waste the first hour of an incident. Use a naming `ThreadFactory`.

**Blocking on a subtask in the same pool.** It works until load reaches the pool size, then hangs. Use separate pools or composition.

**Leaving `ThreadLocal` values set.** Reused workers carry them into the next task. Clear them in `finally`.

**Forgetting to shut a pool down.** Non-daemon workers keep the JVM alive ([[c3-graceful-shutdown]]).

## Interview perspective

**"Why use a thread pool?"** Thread reuse removes creation cost; a fixed upper bound protects memory and the CPU from oversubscription; a queue and rejection policy define behaviour under overload.

**"How many threads?"** Separate CPU-bound (about the number of cores) from I/O-bound (`cores × (1 + wait/compute)`), then say what the formula ignores: downstream connection limits, Little's Law, memory, and the need to measure. Mentioning that `availableProcessors()` respects container limits is a strong signal.

**"A service hangs under load with low CPU. What do you check?"** Thread dump for workers blocked on the same call or on `Future.get` in the same pool; pool metrics for a full queue; whether a shared pool is exhausted by one slow dependency.

**Follow-ups.** "Should you pool virtual threads?" (No; limit concurrency with a semaphore.) "What is a bulkhead?" "What happens to an exception thrown in `execute` versus `submit`?"

## Practice

1. Change `StarvationDeadlock` to use two pools, one for outer tasks and one for inner tasks, and confirm the outer task gets `inner result`.
2. A service makes one database call (40 ms wait) per request and does 10 ms of CPU work, on a 4-core container. Compute the formula's pool size, then explain why a 10-connection database pool changes your answer.
3. Write a `ThreadFactory` with `Thread.ofPlatform()` that names threads `report-1`, `report-2`, … and test it with a fixed pool.
4. Extend `PoolMetrics` with a `ThreadPoolExecutor` subclass overriding `beforeExecute` and `afterExecute` to print each task's execution time.

```quiz
Q: A pool runs request handlers that each spend 2 ms on the CPU and 18 ms waiting for a database, on 4 cores. What does the sizing formula suggest?
- [ ] 4 threads, one per core
- [ ] 5 threads, cores + 1
- [x] 40 threads, 4 × (1 + 18 / 2)
- [ ] 72 threads, 4 × 18
> Each task uses its core only 10 % of the time, so about 10 tasks per core keep it busy: 4 × (1 + 9) = 40.
> `cores` or `cores + 1` is the CPU-bound answer and would leave cores idle while threads wait. The formula
> is a starting point; a database connection pool smaller than 40 would cap real concurrency lower.
```

```quiz
Q: A fixed pool of 4 threads runs tasks that each submit a subtask to the same pool and call `get()` on it with no timeout. What happens when 4 such tasks start at once?
- [ ] The pool creates a fifth thread for the subtasks
- [x] All 4 workers wait for subtasks that sit in the queue, and nothing progresses
- [ ] The JVM detects the deadlock and throws an exception
- [ ] The subtasks run on the submitting threads automatically
> A fixed pool never grows beyond its size, so the subtasks wait for a worker while every worker waits for
> a subtask. No monitor locks form a cycle, so the JVM's deadlock detection does not report it. Running a
> task on the caller only happens with `CallerRunsPolicy` on rejection, which a queued task never reaches.
```

```quiz
Q: Why should each pool be given a `ThreadFactory` that names its threads?
- [ ] Named threads are scheduled with higher priority
- [ ] The pool cannot reuse unnamed threads
- [x] Thread dumps, profilers and logs show which pool and feature a thread belongs to
- [ ] Naming prevents `ThreadLocal` leaks between tasks
> Names carry no scheduling meaning and do not affect reuse or `ThreadLocal` contents. Their value is
> diagnostic: during an incident, `invoice-pdf-3` blocked on a socket tells you what is stuck, while
> `pool-4-thread-3` does not.
```

## Quick revision {#quick-revision}

- Pool = reused workers + task queue + bounded thread count. Avoids creation cost, thread exhaustion and oversubscription.
- Factories: fixed (unbounded queue), cached (unbounded threads), single, scheduled, work-stealing, virtual-per-task (Java 21). In services prefer an explicit `ThreadPoolExecutor`.
- Do not pool virtual threads; limit their concurrency with a `Semaphore`.
- CPU-bound: about `cores` (or `cores + 1`). I/O-bound: `cores × (1 + wait/compute)`. Cap by downstream limits; check with Little's Law; measure.
- `availableProcessors()` respects container CPU limits (JDK 10+, 8u191+).
- Bulkhead: separate pools per dependency, workload type, priority or tenant, so one slow dependency cannot consume all threads.
- `ThreadFactory`: names, daemon flag, uncaught-exception handler. `execute` exceptions reach the handler; `submit` exceptions stay in the `Future`.
- Pool threads are reused: clear `ThreadLocal`s; propagate MDC/security/trace context by wrapping tasks.
- Metrics: pool size, active count, queue depth, queue wait time, rejections, task time.
- Starvation deadlock: tasks block on tasks in the same bounded pool. Fix with separate pools, composition, `ForkJoinPool`, virtual threads, and timeouts.

## Key takeaways {#key-takeaways}

- A thread pool trades unbounded thread creation for a fixed set of reused workers and a queue, which makes resource use predictable.
- Size a pool from how tasks spend their time, then cap it by what downstream systems can handle and verify under load.
- Isolate risky dependencies and different workload types in separate pools so one failure cannot starve everything else.
- Name pool threads and export pool metrics; both turn an opaque hang into a diagnosable one.
- Never let a task block waiting on another task in the same bounded pool.
- On Java 21, prefer virtual threads for blocking I/O and keep platform pools for CPU-bound work and explicit concurrency limits.
