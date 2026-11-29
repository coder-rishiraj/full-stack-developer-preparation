---
summary: The Executor framework separates submitting a task from deciding which thread runs it and when. You will learn the Executor interfaces, exactly how ThreadPoolExecutor decides between starting a thread, queueing and rejecting, how the work-queue choice changes that behaviour, what each rejection policy does, how to schedule delayed and periodic work, and how to shut an executor down without losing or hanging work.
difficulty: intermediate
minutes: 60
objectives:
  - Explain the roles of Executor, ExecutorService and ScheduledExecutorService and why submission is separated from execution
  - Trace ThreadPoolExecutor's submission path through core threads, the queue, extra threads and rejection
  - Choose a work queue (direct handoff, bounded or unbounded) and predict how the pool will grow under load
  - Compare the four built-in rejection policies and use CallerRunsPolicy as backpressure
  - Schedule one-shot and periodic tasks correctly, and shut an executor down gracefully with a bounded wait
---

## Introduction

Before Java 5, running code concurrently meant writing `new Thread(task).start()` wherever you needed it. The code that *had* work was also responsible for deciding *how* it ran: how many threads, when to create them, what to do when there were too many. Changing that policy meant editing every call site.

The **Executor framework** in `java.util.concurrent` separates the two. Code that has work calls `executor.execute(task)` or `executor.submit(task)` and moves on. The executor, configured once, decides whether the task runs on a new thread, an existing pooled thread, the caller's thread or a virtual thread, and when. Switching from a fixed pool to virtual threads becomes a one-line change where the executor is created.

Executors are the engine behind nearly all concurrent Java code: `@Async` methods in Spring, `CompletableFuture.supplyAsync`, servlet containers, schedulers for periodic jobs, and parallel batch processing. Configuring one badly causes some of the most common production incidents: memory exhaustion from an unbounded queue, request threads blocked by an unexpected policy, and deployments that hang because a pool never shut down.

This lesson covers the interfaces, then the workhorse implementation `ThreadPoolExecutor` in detail: its parameters and decision logic, its work queues, its rejection policies, scheduled execution and shutdown. How to *size* and *isolate* pools, name their threads and monitor them is covered in [[c3-thread-pools]].

## Before you start

- **Threads and `Runnable`** — see [[c3-thread-vs-runnable]].
- **`BlockingQueue` and its methods** — an executor's work queue is one. See [[c3-producer-consumer]] and [[c3-offer-put-poll-take]].
- **`Future`** — what `submit` returns. See [[c3-futures]].
- **Interruption** — how `shutdownNow` stops tasks. See [[c3-interruption]].

## The intuition

An executor is a dispatcher at a courier company. Customers (your code) hand parcels (tasks) to the front desk and leave; they do not choose a driver. Behind the desk, the dispatcher follows a policy: a few drivers are always on shift; when they are all out, parcels wait on a shelf; when the shelf is full, temporary drivers are called in, up to a limit; when even those are busy, the desk refuses new parcels, or asks the customer to deliver it themselves. At closing time, the desk stops accepting parcels and the drivers finish what is on the shelf.

Every part of that story is a parameter of `ThreadPoolExecutor`. The detail that surprises most people is the order: temporary drivers are called only **after the shelf is full**, not when the permanent drivers are busy.

## The Executor interfaces

Three interfaces build on each other.

**`Executor`** has one method, `void execute(Runnable command)`. It promises only that the task will run at some point, on some thread. It returns nothing, so you cannot get a result or know when the task finished.

**`ExecutorService`** extends `Executor` with what real programs need:

- `submit(Callable<T>)` and `submit(Runnable)` return a `Future` for the result, completion and cancellation.
- `invokeAll(tasks)` runs a collection of tasks and waits for all; `invokeAny(tasks)` returns the result of the first to succeed and cancels the rest.
- Lifecycle: `shutdown()`, `shutdownNow()`, `awaitTermination(...)`, `isShutdown()`, `isTerminated()`. Since Java 19 it also implements `AutoCloseable`, so `try (var ex = Executors.newVirtualThreadPerTaskExecutor()) { ... }` shuts down and waits at the end of the block.

**`ScheduledExecutorService`** extends `ExecutorService` with delayed and periodic execution ([[c3-scheduled-executor|ScheduledExecutorService]]).

One difference between `execute` and `submit` matters in production. With `execute`, an exception thrown by the task propagates out of the worker thread and reaches its uncaught-exception handler, which prints it by default. With `submit`, the task is wrapped in a `FutureTask` that catches the exception and stores it in the `Future`; it is rethrown, wrapped in `ExecutionException`, only when someone calls `get()`. If nobody calls `get()`, the failure is silent. Use `execute` for fire-and-forget work, or make sure every `Future` is checked ([[c3-callable-futuretask]]).

The `Executors` utility class provides factory methods that build preconfigured implementations: `newFixedThreadPool`, `newCachedThreadPool`, `newSingleThreadExecutor`, `newScheduledThreadPool`, `newWorkStealingPool` and, since Java 21, `newVirtualThreadPerTaskExecutor`. All the pool-based ones except the work-stealing pool are thin wrappers around `ThreadPoolExecutor`, and understanding that class explains their behaviour, including their risks.

## ThreadPoolExecutor {#c3-threadpoolexecutor}

`java.util.concurrent.ThreadPoolExecutor` is the JDK's general-purpose thread pool: an `ExecutorService` that runs tasks on a set of reused worker threads, fed from a `BlockingQueue`. It is fully configurable, and the most important thing to learn about it is the exact rule it uses to decide what happens to each submitted task.

### The parameters

The full constructor takes seven arguments:

```java title="ThreadPoolExecutor constructor"
public ThreadPoolExecutor(int corePoolSize,
                          int maximumPoolSize,
                          long keepAliveTime,
                          TimeUnit unit,
                          BlockingQueue<Runnable> workQueue,
                          ThreadFactory threadFactory,
                          RejectedExecutionHandler handler)
```

| Parameter | Meaning |
|---|---|
| `corePoolSize` | Threads the pool keeps even when idle (unless `allowCoreThreadTimeOut(true)`) |
| `maximumPoolSize` | Upper limit on threads, reached only when the queue is full |
| `keepAliveTime`, `unit` | How long a thread above the core size may stay idle before it exits |
| `workQueue` | Holds tasks waiting for a worker ([[c3-work-queues]]) |
| `threadFactory` | Creates worker threads; used for names and handlers ([[c3-threadfactory]]) |
| `handler` | Decides what happens when a task cannot be accepted ([[c3-rejection-policies]]) |

Shorter constructors default the factory to `Executors.defaultThreadFactory()` and the handler to `AbortPolicy`. Threads are created lazily: a new pool has zero threads until tasks arrive (call `prestartAllCoreThreads()` to warm it up).

### The submission path

When `execute(task)` is called on a running pool, it follows these steps in order:

1. If fewer than `corePoolSize` threads exist, **start a new worker** with this task as its first task. This happens even if other workers are idle.
2. Otherwise, try to **queue** the task with `workQueue.offer(task)`, which does not block.
3. If the queue refused it (full), and fewer than `maximumPoolSize` threads exist, **start a new worker** for it.
4. Otherwise, **reject** it: call the `RejectedExecutionHandler`.

```mermaid title="ThreadPoolExecutor.execute decision order"
flowchart TD
  S["execute(task)"] --> C{"threads < core?"}
  C -->|yes| N1["start core worker with task"]
  C -->|no| Q{"queue.offer(task) succeeds?"}
  Q -->|yes| QD["task waits in queue"]
  Q -->|no| M{"threads < max?"}
  M -->|yes| N2["start extra worker with task"]
  M -->|no| R["handler.rejectedExecution"]
```

Steps 2 and 3 are the counterintuitive part: **the pool prefers queueing over growing**. It grows past the core size only when the queue is full. This program shows every step with core 2, maximum 4 and a queue of 2, using tasks that block so that nothing finishes during the experiment:

```java title="SubmissionPath.java"
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class SubmissionPath {
    public static void main(String[] args) throws InterruptedException {
        ThreadPoolExecutor pool = new ThreadPoolExecutor(
                2,                               // corePoolSize
                4,                               // maximumPoolSize
                30, TimeUnit.SECONDS,            // keepAliveTime for threads above core
                new ArrayBlockingQueue<>(2));    // bounded work queue
        CountDownLatch hold = new CountDownLatch(1);
        Runnable blocker = () -> {
            try { hold.await(); } catch (InterruptedException ignored) { }
        };

        for (int task = 1; task <= 7; task++) {
            try {
                pool.execute(blocker);
                System.out.printf("task %d accepted: threads=%d queued=%d%n",
                        task, pool.getPoolSize(), pool.getQueue().size());
            } catch (RejectedExecutionException e) {
                System.out.printf("task %d rejected (AbortPolicy)%n", task);
            }
        }

        hold.countDown();
        pool.shutdown();
        pool.awaitTermination(5, TimeUnit.SECONDS);
        System.out.println("largest pool size: " + pool.getLargestPoolSize());
    }
}
```

```output
task 1 accepted: threads=1 queued=0
task 2 accepted: threads=2 queued=0
task 3 accepted: threads=2 queued=1
task 4 accepted: threads=2 queued=2
task 5 accepted: threads=3 queued=2
task 6 accepted: threads=4 queued=2
task 7 rejected (AbortPolicy)
largest pool size: 4
```

Tasks 1 and 2 each start a core thread (step 1). Tasks 3 and 4 go into the queue even though the pool could grow to 4 (step 2). Only when task 5 finds the queue full does a third thread start (step 3), and task 6 starts the fourth. Task 7 finds the queue full and the pool at its maximum, so `AbortPolicy` throws `RejectedExecutionException` (step 4). The output is deterministic because worker creation happens synchronously inside `execute`.

Notice that task 5 and 6 start running *before* tasks 3 and 4, which are still queued: a new extra worker runs the task that caused it to be created. Task order in a pool is not strictly FIFO.

### Lifecycle and shrinking

Workers above `corePoolSize` that stay idle for `keepAliveTime` exit, so the pool shrinks back to its core after a burst. `allowCoreThreadTimeOut(true)` applies the same timeout to core threads, which suits pools that are idle most of the time. Core size, maximum size, keep-alive and handler can all be changed at run time with setters, which some systems use for dynamic tuning.

The pool itself moves through run states: `RUNNING` (accepting tasks), `SHUTDOWN` (no new tasks, finishing queued ones), `STOP` (no new tasks, queue drained, workers interrupted), `TIDYING` and `TERMINATED`. The run state and the worker count are packed into a single `AtomicInteger` field, `ctl`, so both can be checked and changed atomically.

### Extension hooks

Subclasses can override `beforeExecute(Thread, Runnable)`, `afterExecute(Runnable, Throwable)` and `terminated()`. They run on the worker thread around each task, and are the standard place to time tasks, set and clear per-task context, and log failures. In `afterExecute`, the `Throwable` argument is non-null only for exceptions that escaped a task run with `execute`; for `submit`ted tasks the exception is inside the `Future`.

> [!MISTAKE] "Setting maximumPoolSize higher makes the pool scale under load"
> Only if the queue can fill. With an unbounded queue, step 2 always succeeds, so step 3 never runs and the pool stays at `corePoolSize` forever. The maximum is then ignored.

## Work Queues: Direct, Bounded & Unbounded {#c3-work-queues}

The **work queue** is the `BlockingQueue<Runnable>` in which a `ThreadPoolExecutor` holds tasks that have been accepted but not yet started. Because the submission path tries the queue *before* adding threads beyond the core, the kind of queue decides how the whole pool behaves under load: whether it grows, when it rejects, and how much memory it can consume. There are three strategies.

**Direct handoff: `SynchronousQueue`.** A `SynchronousQueue` has no capacity. `offer` succeeds only if an idle worker is already waiting in `take()` or `poll()`. Otherwise it fails immediately and the pool starts a new thread, up to the maximum, and then rejects. Tasks never wait in a queue; each one either gets a thread at once or is refused. This is the configuration of `newCachedThreadPool()`, with a maximum of `Integer.MAX_VALUE`, which is why that pool creates a thread for every concurrent task under load.

**Bounded queue: `ArrayBlockingQueue` or `LinkedBlockingQueue(capacity)`.** Tasks queue up to the capacity; once full, the pool grows from core towards maximum; once at maximum, it rejects. This is the only configuration in which all three parameters (core, queue, maximum) take effect, and the only one where memory and thread count are both bounded. It is the usual production choice.

**Unbounded queue: `LinkedBlockingQueue()` with no capacity.** `offer` always succeeds, so the pool never grows beyond `corePoolSize` and never rejects. Under sustained overload the queue grows until `OutOfMemoryError`, and every queued task's latency grows with it. This is the configuration of `newFixedThreadPool(n)` and `newSingleThreadExecutor()`.

The same pool parameters (core 2, maximum 4) with the three queues, under a burst of ten blocking tasks:

```java title="QueueChoices.java"
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class QueueChoices {
    static void run(String label, BlockingQueue<Runnable> queue) throws InterruptedException {
        ThreadPoolExecutor pool = new ThreadPoolExecutor(2, 4, 30, TimeUnit.SECONDS, queue);
        CountDownLatch hold = new CountDownLatch(1);
        int rejected = 0;
        for (int i = 0; i < 10; i++) {
            try {
                pool.execute(() -> {
                    try { hold.await(); } catch (InterruptedException ignored) { }
                });
            } catch (RejectedExecutionException e) {
                rejected++;
            }
        }
        System.out.printf("%-22s threads=%d queued=%d rejected=%d%n",
                label, pool.getPoolSize(), pool.getQueue().size(), rejected);
        hold.countDown();
        pool.shutdown();
        pool.awaitTermination(5, TimeUnit.SECONDS);
    }

    public static void main(String[] args) throws InterruptedException {
        run("SynchronousQueue", new SynchronousQueue<>());
        run("ArrayBlockingQueue(3)", new ArrayBlockingQueue<>(3));
        run("LinkedBlockingQueue()", new LinkedBlockingQueue<>());
    }
}
```

```output
SynchronousQueue       threads=4 queued=0 rejected=6
ArrayBlockingQueue(3)  threads=4 queued=3 rejected=3
LinkedBlockingQueue()  threads=2 queued=8 rejected=0
```

With direct handoff, four tasks get threads and six are rejected, because nothing can wait. With the bounded queue, four run, three wait and three are rejected. With the unbounded queue, the pool never passes its two core threads, and the other eight tasks wait. With ten tasks that is harmless; with ten million it is an outage. The maximum of 4 was ignored entirely.

### Choosing

| Queue | Grows to max? | Rejects? | Memory bound | Typical use |
|---|---|---|---|---|
| `SynchronousQueue` | Immediately | When at max | Threads only | Short tasks, low latency, max sized carefully |
| Bounded | After queue fills | When full and at max | Yes | Most production pools |
| Unbounded | Never | Never (until shutdown) | None | Only where arrival rate is inherently limited |
| `PriorityBlockingQueue` | Never (unbounded) | Never | None | Tasks that must run by priority; elements must be `Comparable` |

Two practical points. First, a common configuration sets `corePoolSize == maximumPoolSize` with a bounded queue: a fixed number of threads, a bounded backlog, and rejection beyond that. It avoids the surprise of threads appearing only when the queue is full. Second, if you want "grow threads first, queue second", the standard `ThreadPoolExecutor` cannot do it directly. Tomcat's executor achieves it with a custom `TaskQueue` whose `offer` returns `false` while the pool can still grow, which is a hint at how tightly behaviour is tied to the queue.

Choose the capacity with the same reasoning as any producer-consumer buffer: roughly throughput × the longest acceptable wait, limited by memory ([[c3-bounded-backpressure]]).

## Rejection Policies & CallerRuns {#c3-rejection-policies}

A **rejection policy** is the `RejectedExecutionHandler` that a `ThreadPoolExecutor` calls when it cannot accept a task: either the queue is full and the pool is at its maximum (saturation), or the pool has been shut down. It is the executor's answer to the backpressure question "what should happen to work we have no room for?" The JDK provides four policies as nested classes of `ThreadPoolExecutor`.

| Policy | On saturation | Caller sees | Work lost? |
|---|---|---|---|
| `AbortPolicy` (default) | Throws `RejectedExecutionException` | An exception | Yes, unless the caller handles it |
| `CallerRunsPolicy` | Runs the task in the submitting thread | `execute` returns after the task finishes | No (unless the pool is shut down) |
| `DiscardPolicy` | Silently drops the new task | Nothing | Yes, silently |
| `DiscardOldestPolicy` | Drops the oldest queued task, then retries the new one | Nothing | Yes, silently |

This program saturates a one-thread pool with a queue of one: task A runs and blocks, B waits in the queue, and C cannot be accepted.

```java title="RejectionPolicies.java"
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class RejectionPolicies {
    static void demo(String name, RejectedExecutionHandler policy) throws InterruptedException {
        // One thread, queue of one: the third task cannot be accepted.
        ThreadPoolExecutor pool = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(1), policy);
        CountDownLatch hold = new CountDownLatch(1);
        List<String> ran = new CopyOnWriteArrayList<>();

        pool.execute(() -> {
            try { hold.await(); } catch (InterruptedException ignored) { }
            ran.add("A");
        });
        pool.execute(() -> ran.add("B"));                  // waits in the queue
        try {
            pool.execute(() -> ran.add("C on " + threadKind()));
        } catch (Exception e) {
            ran.add("C threw " + e.getClass().getSimpleName());
        }

        hold.countDown();
        pool.shutdown();
        pool.awaitTermination(5, TimeUnit.SECONDS);
        System.out.printf("%-20s %s%n", name, ran);
    }

    static String threadKind() {
        String name = Thread.currentThread().getName();
        return name.startsWith("pool-") ? "pool worker" : name;
    }

    public static void main(String[] args) throws InterruptedException {
        demo("AbortPolicy", new ThreadPoolExecutor.AbortPolicy());
        demo("CallerRunsPolicy", new ThreadPoolExecutor.CallerRunsPolicy());
        demo("DiscardPolicy", new ThreadPoolExecutor.DiscardPolicy());
        demo("DiscardOldestPolicy", new ThreadPoolExecutor.DiscardOldestPolicy());
    }
}
```

```output
AbortPolicy          [C threw RejectedExecutionException, A, B]
CallerRunsPolicy     [C on main, A, B]
DiscardPolicy        [A, B]
DiscardOldestPolicy  [A, C on pool worker]
```

Read each line. `AbortPolicy` threw, so the submitter knew immediately and could return an error or retry. `CallerRunsPolicy` ran C on the `main` thread, inside the `execute` call, before A and B finished. `DiscardPolicy` dropped C with no trace. `DiscardOldestPolicy` evicted B, the oldest queued task, and queued C in its place, so C ran on the pool worker and B never ran.

### CallerRunsPolicy as backpressure

`CallerRunsPolicy` deserves special attention because it turns rejection into **backpressure** without losing work. When the pool is saturated, the submitting thread has to run the task itself. While it is busy doing that, it cannot submit anything else. The rate of submission automatically drops to what the pool plus the caller can process, and by the time the caller returns, workers have usually freed space in the queue.

That self-regulation is valuable for internal batch pipelines, where a producer reading records from a file should simply slow down. It has costs that must be understood before using it on a request path:

- **The caller's latency jumps.** A request thread that expected to hand off a 2-second task and return in a millisecond now runs it for 2 seconds.
- **It can block the wrong thread.** If the submitter is a Netty event loop, a scheduler thread or a UI thread, running a task there stalls everything else that thread handles.
- **The pressure spreads upstream.** In a web server, request threads doing the work themselves means fewer threads accept new requests, and the server's own queue fills. Often that is the intended effect; sometimes it surprises people.
- **Shutdown discards.** If the pool has been shut down, `CallerRunsPolicy` silently discards the task instead of running it.

### Rejection after shutdown

Calling `execute` after `shutdown()` also invokes the handler. With `AbortPolicy` you get `RejectedExecutionException`, which is useful: it shows code is submitting to a pool it no longer owns.

### Custom handlers

`RejectedExecutionHandler` is a one-method interface, `rejectedExecution(Runnable r, ThreadPoolExecutor executor)`, so custom policies are common. Typical ones increment a rejection counter and then throw (no getter exists for rejections, so you must count them yourself for metrics), log with context and throw, divert the task to a fallback such as a persistent queue, or block the caller with `executor.getQueue().put(r)`. The blocking variant behaves like a bounded producer-consumer queue, but it can wait forever and bypasses the pool's shutdown checks, so use it with a timed `offer` instead.

Choosing a policy is choosing which failure is acceptable: an explicit error (`Abort`), a slower caller (`CallerRuns`), or lost work (`Discard*`). The silent discard policies are appropriate only for work that is genuinely optional, such as a cache refresh or a sampled metric, and should still be counted.

## ScheduledExecutorService {#c3-scheduled-executor}

A `ScheduledExecutorService` is an `ExecutorService` that can run a task **after a delay** or **repeatedly at an interval**. It replaces the older `java.util.Timer`, which uses a single thread and stops all its tasks permanently if any one of them throws. You create one with `Executors.newScheduledThreadPool(n)` (or `newSingleThreadScheduledExecutor()`); the implementation is `ScheduledThreadPoolExecutor`.

It adds four methods:

| Method | Runs |
|---|---|
| `schedule(Runnable or Callable, delay, unit)` | Once, after `delay` |
| `scheduleAtFixedRate(task, initialDelay, period, unit)` | At `initialDelay`, then every `period` measured start to start |
| `scheduleWithFixedDelay(task, initialDelay, delay, unit)` | At `initialDelay`, then `delay` after each run *finishes* |

Each returns a `ScheduledFuture`, which you can `cancel` and query with `getDelay`.

### Fixed rate versus fixed delay

The difference shows up when a run takes longer than expected. Suppose the period is 10 seconds and one run takes 4 seconds:

- **Fixed rate** aims for runs at 0, 10, 20, 30 s. The next start is computed from the previous *scheduled* start. If a run takes longer than the period (say 15 s), the next one starts late, immediately after it finishes; runs never overlap, and the schedule tries to catch up.
- **Fixed delay** waits 10 s after each run ends: starts at 0, 14, 28 s. The gap between runs is constant; the rate drifts with the run time.

Use fixed rate for things tied to wall-clock cadence, such as emitting a metric every minute. Use fixed delay for work that must not pile up, such as polling a remote system, where a slow response should push the next poll back.

### Exceptions stop periodic tasks

This is the most important behaviour to know: **if a run of a periodic task throws, all future runs are cancelled**, silently. The exception is stored in the `ScheduledFuture`, and nothing is printed.

```java title="Scheduling.java"
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class Scheduling {
    public static void main(String[] args) throws Exception {
        ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);

        ScheduledFuture<String> once = scheduler.schedule(() -> "ran once after 100 ms",
                100, TimeUnit.MILLISECONDS);
        System.out.println(once.get());

        AtomicInteger runs = new AtomicInteger();
        ScheduledFuture<?> periodic = scheduler.scheduleAtFixedRate(() -> {
            int n = runs.incrementAndGet();
            System.out.println("tick " + n);
            if (n == 3) throw new IllegalStateException("tick 3 failed");
        }, 0, 50, TimeUnit.MILLISECONDS);

        try {
            periodic.get();   // a periodic task's future completes only by failing or cancelling
        } catch (ExecutionException e) {
            System.out.println("periodic task stopped: " + e.getCause().getMessage());
        }
        Thread.sleep(200);
        System.out.println("runs after failure: " + runs.get());

        scheduler.shutdown();
        System.out.println("terminated: " + scheduler.awaitTermination(1, TimeUnit.SECONDS));
    }
}
```

```output
ran once after 100 ms
tick 1
tick 2
tick 3
periodic task stopped: tick 3 failed
runs after failure: 3
terminated: true
```

The one-shot task returns its value through the future after about 100 ms. The periodic task ticks every 50 ms until the third run throws; after that, 200 ms pass (time for four more ticks) and the count stays at 3. In a real service, nobody calls `get()` on a periodic future, so the job just stops and the only symptom is that its effect disappears. The fix is to catch everything inside the task body:

```java title="Safe periodic task (fragment)"
scheduler.scheduleWithFixedDelay(() -> {
    try {
        refreshCache();
    } catch (Exception e) {
        log.error("cache refresh failed; will retry next run", e);
    }
}, 0, 30, TimeUnit.SECONDS);
```

### Other details

`ScheduledThreadPoolExecutor` is a `ThreadPoolExecutor` with a fixed number of core threads and an internal unbounded delay queue (a binary heap ordered by trigger time). Because the queue is unbounded, the `maximumPoolSize` setting has no useful effect. Its threads are reused: if all are busy with long runs, other scheduled tasks start late. Give long-running jobs their own scheduler or hand the heavy work off to another pool.

Cancelled tasks stay in the queue until their trigger time unless you call `setRemoveOnCancelPolicy(true)`, which matters when scheduling and cancelling many timeouts. After `shutdown()`, delayed tasks still run by default and periodic tasks do not; `setExecuteExistingDelayedTasksAfterShutdownPolicy` and `setContinueExistingPeriodicTasksAfterShutdownPolicy` change that.

Delays use `System.nanoTime`, a monotonic clock, so changing the system clock does not shift them. Scheduling a task "every day at 02:00" therefore needs a computed initial delay and is better served by a cron-style scheduler (Spring's `@Scheduled(cron = ...)`, Quartz). For timeouts on asynchronous results, `CompletableFuture.orTimeout` uses an internal scheduler of the same kind ([[c3-cf-timeouts]]).

## Graceful Executor Shutdown {#c3-graceful-shutdown}

**Graceful shutdown** of an executor means stopping it so that no new work is accepted, work already accepted is either completed or deliberately abandoned, and the application can then exit, all within a bounded time. Executor threads are normally non-daemon, so an executor that is never shut down keeps the JVM alive after `main` returns, and a service that shuts it down carelessly can drop in-flight work during a deployment.

### The methods

- **`shutdown()`** starts an orderly shutdown. New submissions are rejected; tasks already running *and* tasks already queued continue to completion. It does not wait; it returns immediately.
- **`awaitTermination(timeout, unit)`** blocks until all tasks have finished after a shutdown, the timeout expires, or the current thread is interrupted. It returns `true` if the executor terminated.
- **`shutdownNow()`** attempts to stop everything. New submissions are rejected, queued tasks are removed and returned as a `List<Runnable>`, and running tasks are interrupted with `Thread.interrupt()`. It does not wait either.
- **`isShutdown()`** is true after either shutdown method; **`isTerminated()`** is true once all tasks have completed after shutdown.
- **`close()`** (Java 19+) calls `shutdown()` and waits for termination, and if interrupted while waiting, calls `shutdownNow()`. It has no timeout.

`shutdownNow` cannot force a task to stop. Interruption is a request ([[c3-interruption]]): a task blocked in `sleep`, `wait`, `BlockingQueue.take` or `Future.get` receives `InterruptedException`, but a task in a tight computation loop that never checks `Thread.interrupted()`, or blocked in classic `java.io` socket I/O, keeps going. That is why the shutdown sequence needs a timeout on the second wait too.

### The standard pattern

The `ExecutorService` documentation gives a two-phase pattern: ask politely, wait, then insist, then wait again.

```java title="GracefulShutdown.java"
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public class GracefulShutdown {
    static void shutdownAndAwait(ExecutorService pool, long graceMs) throws InterruptedException {
        pool.shutdown();                                   // stop accepting; finish queued work
        if (!pool.awaitTermination(graceMs, TimeUnit.MILLISECONDS)) {
            List<Runnable> neverStarted = pool.shutdownNow(); // interrupt running tasks
            System.out.println("grace period over; tasks never started: " + neverStarted.size());
            if (!pool.awaitTermination(graceMs, TimeUnit.MILLISECONDS)) {
                System.out.println("pool did not terminate");
            }
        }
    }

    public static void main(String[] args) throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(1);
        AtomicBoolean cleanedUp = new AtomicBoolean();
        pool.execute(() -> {
            try {
                Thread.sleep(10_000);                      // a long task
                System.out.println("long task finished");
            } catch (InterruptedException e) {
                cleanedUp.set(true);                       // react to shutdownNow's interrupt
            }
        });
        for (int i = 0; i < 3; i++) pool.execute(() -> System.out.println("queued task ran"));

        shutdownAndAwait(pool, 200);

        try {
            pool.execute(() -> { });
        } catch (RejectedExecutionException e) {
            System.out.println("submit after shutdown rejected");
        }
        System.out.println("long task saw the interrupt: " + cleanedUp.get());
        System.out.println("isShutdown=" + pool.isShutdown() + " isTerminated=" + pool.isTerminated());
    }
}
```

```output
grace period over; tasks never started: 3
submit after shutdown rejected
long task saw the interrupt: true
isShutdown=true isTerminated=true
```

Walk through it. `shutdown()` stops new submissions, but the single worker is ten seconds into its sleep and three tasks are queued behind it. After the 200 ms grace period, `awaitTermination` returns `false`. `shutdownNow()` removes the three queued tasks, which never print anything, and returns them, so the program can log them or persist them for retry. It also interrupts the worker, whose `sleep` throws `InterruptedException`; the task records that and returns, and the second `awaitTermination` succeeds. A later `execute` is rejected.

The version in the JDK documentation adds one more detail: if the thread calling `awaitTermination` is itself interrupted, it calls `shutdownNow()` and then restores its own interrupt flag with `Thread.currentThread().interrupt()`, so that whatever is shutting *it* down still sees the request.

### Choosing the grace period

The first wait should be long enough for normal tasks to finish, and the total must fit inside whatever deadline the platform gives the process. Kubernetes, for example, sends `SIGTERM` and then `SIGKILL` after `terminationGracePeriodSeconds` (30 seconds by default). The JVM runs shutdown hooks on `SIGTERM`, and Spring closes its executors as part of context shutdown; Spring Boot's `spring.task.execution.shutdown.await-termination` and `await-termination-period` properties control whether and how long its task executor waits. Spring Boot's graceful web-server shutdown (`server.shutdown=graceful`) first stops accepting requests so that the executors stop receiving work.

### What to do with abandoned work

Tasks returned by `shutdownNow()` are lost unless you save them. For work that must not be lost, an in-memory executor is the wrong place to hold it during a deployment: persist the work (a database table or a message broker) and treat the executor as a way to process it, so unfinished items are picked up again after restart.

> [!WARNING] `shutdown()` does not wait
> Code that calls `pool.shutdown()` and then immediately reads results or closes resources the tasks use has a race. Always follow `shutdown()` with `awaitTermination`, and check its return value.

## How it works internally

`ThreadPoolExecutor` packs its state into one `AtomicInteger` called `ctl`: the top 3 bits hold the run state, the remaining 29 bits the worker count. `execute` reads `ctl`, and adds a worker with a compare-and-set loop on it ([[c3-cas]]), so no global lock is needed on the fast path. A `mainLock` (`ReentrantLock`) guards the set of workers and statistics.

Each worker is a `Worker` object that extends `AbstractQueuedSynchronizer` and wraps one thread. It holds its own lock while running a task, so that `shutdown()` can interrupt only idle workers (those whose lock it can acquire), while `shutdownNow()` interrupts all of them. The worker's loop calls `getTask()`, which uses `workQueue.take()` or, for threads above the core size (or all threads with `allowCoreThreadTimeOut`), `workQueue.poll(keepAliveTime)`; a `null` from `poll` means "idle too long", and the worker exits.

`submit` wraps the task in a `FutureTask` (via `newTaskFor`) and calls `execute`. `FutureTask.run` catches any exception and stores it as the future's outcome, which is why such exceptions never reach the thread's handler.

## In real systems

**Spring.** `ThreadPoolTaskExecutor` wraps a `ThreadPoolExecutor`; Spring Boot auto-configures one for `@Async` and exposes `spring.task.execution.pool.core-size`, `max-size`, `queue-capacity` and `keep-alive`. Its default queue capacity is `Integer.MAX_VALUE`, so the default maximum size has no effect until you set a capacity, the same pitfall as above. On Spring Boot 3.2+ with virtual threads enabled, the auto-configured executor uses virtual threads instead.

**Servers.** Tomcat and Jetty use their own executor implementations tuned to grow threads before queueing. Netty uses event-loop groups, which are executors with one thread per loop.

**Schedulers.** `@Scheduled` in Spring runs on a `ThreadPoolTaskScheduler`, a `ScheduledThreadPoolExecutor` with one thread by default, so one slow scheduled job delays all others unless the pool size is raised.

**Virtual threads (Java 21).** `Executors.newVirtualThreadPerTaskExecutor()` starts a new virtual thread for each task and has no queue and no pool. The questions of queue type and rejection disappear; the question of limiting concurrency moves to a `Semaphore` or the downstream resource ([[c3-vt-per-task]]).

## Trade-offs and alternatives

| Choice | Pros | Cons |
|---|---|---|
| Explicit `ThreadPoolExecutor` | Every limit visible and tunable | More code; must understand the submission path |
| `Executors` factories | One line | Hidden unbounded queue or unbounded threads |
| `ForkJoinPool` | Work stealing for recursive tasks ([[c3-forkjoin]]) | Poor fit for blocking tasks |
| Virtual-thread-per-task executor | No sizing for blocking I/O | No built-in limit or rejection |
| `ScheduledThreadPoolExecutor` | Simple delays and periods | Monotonic delays only; no cron; unbounded queue |

## Common mistakes

**Expecting `maximumPoolSize` to matter with an unbounded queue.** It never does. Bound the queue, or set core and maximum equal and accept a fixed size.

**Using the default `AbortPolicy` without handling `RejectedExecutionException`.** The exception propagates to a caller that did not expect it, often as a 500 error. Decide how saturation should appear to users.

**Calling `submit` and never checking the `Future`.** Exceptions vanish. Use `execute`, or handle results.

**Letting a periodic task throw.** It stops forever, silently. Catch inside the task.

**Calling `shutdown()` and assuming the work is done.** Follow it with `awaitTermination`.

**Never shutting the executor down.** Non-daemon threads keep the JVM running; in tests and command-line tools the process never exits. Use try-with-resources on Java 19+ or a shutdown hook.

**Tasks that ignore interruption.** `shutdownNow()` cannot stop them. Check `Thread.currentThread().isInterrupted()` in long loops and let `InterruptedException` end the task.

## Interview perspective

**"Explain ThreadPoolExecutor's parameters and what happens when you submit a task."** Name the seven parameters, then give the four-step path: core thread, queue, extra thread up to maximum, rejection. The strong signal is pointing out that extra threads are created only when the queue is full, and therefore never with an unbounded queue.

**"What is wrong with `newFixedThreadPool` in production?"** An unbounded `LinkedBlockingQueue`: no rejection, no growth, and memory exhaustion under sustained overload. For `newCachedThreadPool`, unbounded thread creation.

**"Which rejection policy would you use?"** It depends on whether losing work, failing fast or slowing the caller is acceptable. Explain `CallerRunsPolicy` as backpressure and its effect on request latency.

**"How do you shut down an executor?"** `shutdown`, `awaitTermination` with a timeout, then `shutdownNow` and a second bounded wait, handling interruption of the waiting thread. Mention that interruption is cooperative.

**Follow-ups.** "`scheduleAtFixedRate` versus `scheduleWithFixedDelay`?" "What happens if a scheduled task throws?" "`execute` versus `submit` exception behaviour?"

## Practice

1. Predict, then run, `SubmissionPath` with `corePoolSize = 0`, `maximumPoolSize = 4` and a `LinkedBlockingQueue` with no capacity. How many threads run? (The pool guarantees at least one worker when tasks are queued.)
2. Write a `RejectedExecutionHandler` that counts rejections in an `AtomicLong` and then delegates to `AbortPolicy`. Expose the count with a getter.
3. Change `Scheduling` so the periodic task survives its failure and keeps ticking. Confirm that the count keeps increasing.
4. A service's executor processes payment notifications. Design its shutdown: grace periods, what to do with tasks returned by `shutdownNow()`, and how this interacts with a 30-second Kubernetes termination grace period.

```quiz
Q: A ThreadPoolExecutor has core 4, maximum 16 and an unbounded LinkedBlockingQueue. Under heavy sustained load, how many threads will it run?
- [x] 4, because the queue always accepts tasks so the pool never grows past the core size
- [ ] 16, because the pool grows to maximum when all core threads are busy
- [ ] It alternates between 4 and 16 depending on the keep-alive time
- [ ] As many as needed, because the queue is unbounded
> `execute` adds a thread beyond the core only after `workQueue.offer` fails. An unbounded queue never
> refuses, so the extra threads are never created and the maximum is ignored. Growing when core threads are
> busy is a common misconception; the pool queues first.
```

```quiz
Q: A web request thread submits work to a saturated pool configured with CallerRunsPolicy. What happens?
- [ ] The task is dropped and the request continues
- [ ] The request thread blocks until a queue slot frees up, then queues the task
- [x] The request thread runs the task itself before `execute` returns, slowing that request
- [ ] The pool temporarily exceeds its maximum size to run the task
> `CallerRunsPolicy` executes the rejected task directly on the submitting thread. That throttles
> submissions (backpressure) without losing work, but the caller pays the task's full run time. Dropping is
> what the discard policies do, and the pool never exceeds `maximumPoolSize`.
```

```quiz
Q: A task scheduled with `scheduleAtFixedRate` throws an exception on its fifth run. What happens next?
- [ ] The exception is logged and the sixth run happens on schedule
- [x] No further runs happen; the exception is stored in the ScheduledFuture
- [ ] The scheduler thread dies and all other scheduled tasks stop
- [ ] The run is retried immediately
> A periodic task whose run throws is cancelled, and its future completes exceptionally. Nothing is logged
> unless someone calls `get()`. Other tasks on the same scheduler continue, unlike `java.util.Timer`, where
> one failure kills the timer thread. Catch exceptions inside periodic tasks.
```

## Quick revision {#quick-revision}

- `Executor.execute` → `ExecutorService` (`submit`, `invokeAll/Any`, lifecycle, `AutoCloseable` since 19) → `ScheduledExecutorService`.
- `execute`: exceptions reach the uncaught-exception handler. `submit`: exceptions stored in the `Future`.
- `ThreadPoolExecutor(core, max, keepAlive, unit, queue, factory, handler)`.
- Submission path: below core → new thread; else `queue.offer`; if full and below max → new thread; else reject.
- Queue first, grow second: with an unbounded queue the pool never exceeds core.
- Queues: `SynchronousQueue` (direct handoff, used by cached pool), bounded (production default), unbounded (fixed and single pools: OOM risk).
- Rejection: `Abort` (throw, default), `CallerRuns` (submitter runs it: backpressure), `Discard` (silent drop), `DiscardOldest` (drop head, retry). Count rejections yourself.
- Scheduling: `schedule`, `scheduleAtFixedRate` (start to start), `scheduleWithFixedDelay` (end to start). A throwing periodic task stops forever.
- Shutdown: `shutdown` → `awaitTermination(t)` → `shutdownNow` (returns unstarted tasks, interrupts running) → `awaitTermination(t)`. Interruption is cooperative.
- Hooks: `beforeExecute`, `afterExecute`, `terminated`.

## Key takeaways {#key-takeaways}

- Executors separate what work exists from how and where it runs, so the policy is configured in one place.
- `ThreadPoolExecutor` queues before it grows; the work queue therefore decides whether core, maximum and rejection ever take effect.
- Always bound the queue and choose a rejection policy deliberately: fail fast, slow the caller, or drop optional work.
- `CallerRunsPolicy` is built-in backpressure, paid for in the caller's latency.
- Catch exceptions inside periodic tasks, and check the futures of submitted tasks.
- Shut executors down in two phases with bounded waits, and persist any work that must survive a restart.
