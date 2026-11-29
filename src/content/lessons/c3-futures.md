---
summary: A Future is a handle to a result that another thread is still computing. You will learn how Callable and FutureTask produce one, how get() waits and reports failure, what cancellation really does to a running thread, and how ExecutorCompletionService hands you results in the order they finish.
difficulty: intermediate
minutes: 50
objectives:
  - Explain what a Future is, how it differs from a thread, and how Callable and FutureTask fit together
  - Use get() with a timeout and unwrap ExecutionException to find the real failure
  - Predict what cancel(true) and cancel(false) do to a task in each of its states
  - Choose between invokeAll, invokeAny and ExecutorCompletionService for a batch of tasks
  - Debug the classic Future bugs - swallowed exceptions, unbounded waits and pool self-deadlock
---

## Introduction

Suppose a request handler needs three things before it can respond: the user's profile, their recent orders and a price quote from a partner service. Each call takes about 300 ms. Done one after another, the handler spends 900 ms waiting. The calls do not depend on each other, so in principle all three could be in flight at once and the handler would wait only about 300 ms.

To do that, the handler has to hand each call to another thread and then, later, collect the answers. That raises a practical question: when you give work to a thread pool, what do you get back? You cannot get the answer itself, because it does not exist yet. You need something that stands for "the answer, once it exists" — something you can keep, pass around, check, wait on, or give up on.

In Java that something is a **`Future<V>`**: an object representing the result of an asynchronous computation that may not have finished. You get one from an `ExecutorService` when you submit a task. Later you call `get()` on it to obtain the value, which waits if the task is still running. The same object tells you whether the task failed, lets you wait with a deadline, and lets you ask for the task to be cancelled.

`Future` has been in `java.util.concurrent` since Java 5 and is still the base contract: `CompletableFuture` implements it, `ForkJoinTask` implements it, and every `ExecutorService.submit` returns one. Understanding its exact rules — especially how failures and cancellation are reported — is what lets you use the richer tools correctly. This lesson covers the plain `Future`; its composable successor is [[c3-completablefuture]].

## Before you start

- **Threads and `Runnable`** — what a thread is and how it runs code. See [[c3-thread-vs-runnable]].
- **Executors and thread pools** — that `ExecutorService` keeps worker threads and runs submitted tasks on them. See [[c3-executors]] and [[c3-thread-pools]].
- **Interruption** — that `Thread.interrupt()` sets a flag and wakes blocking calls such as `sleep` with `InterruptedException`. See [[c3-interruption]].
- **Exceptions and lambdas** — checked vs unchecked exceptions ([[c1-exceptions]]) and lambda syntax ([[c1-lambdas]]).

## The intuition

A Future works like the ticket a dry cleaner gives you. You hand over a shirt (the task) and receive a ticket (the Future). The ticket is not the shirt. You can go and do other things. When you come back you can ask "is it ready?" (`isDone()`), wait at the counter until it is (`get()`), wait at most ten minutes and then leave (`get(timeout)`), or say "never mind, don't clean it" (`cancel`). If the shop ruined the shirt, the ticket does not hand you a ruined shirt silently — you are told that something went wrong and why (`ExecutionException` with a cause).

The analogy stops in one important place. Telling the dry cleaner "never mind" does not stop an employee who is already ironing your shirt unless that employee chooses to listen. Cancellation in Java is the same: it is a request, and a running task only stops if its code cooperates. That point gets its own section below.

A second thing to hold on to: a **Future is not a thread**. It is a small object that holds a state and, eventually, a result. The thread that runs the task belongs to the executor and goes on to run other tasks afterwards.

## The Future contract

`java.util.concurrent.Future<V>` has five classic methods:

| Method | What it does |
|---|---|
| `V get()` | Waits until the task is done, then returns its value or throws |
| `V get(long timeout, TimeUnit unit)` | Same, but throws `TimeoutException` if the deadline passes first |
| `boolean isDone()` | `true` once the task completed normally, failed, or was cancelled; never waits |
| `boolean cancel(boolean mayInterruptIfRunning)` | Attempts to cancel; returns `false` if the task had already completed |
| `boolean isCancelled()` | `true` if the task was cancelled before it completed normally |

Java 19 added three convenience methods: `state()` returns `RUNNING`, `SUCCESS`, `FAILED` or `CANCELLED`; `resultNow()` returns the value of a task already known to have succeeded; and `exceptionNow()` returns the exception of a task known to have failed. Both of the latter throw `IllegalStateException` if the task is not in the expected state, so they are for code that has already checked — for example after `invokeAll`.

A Future is **one-shot**: it moves from not-done to done exactly once, and after that its outcome never changes. Every later call to `get()` returns the same value or throws the same exception immediately.

## Callable and FutureTask {#c3-callable-futuretask}

`Callable<V>` is the task type for work that produces a result. It is a functional interface with one method:

```java
public interface Callable<V> {
    V call() throws Exception;
}
```

Compare it with `Runnable`, whose `run()` returns `void` and declares no checked exceptions. Those two differences are the whole reason `Callable` exists. A `Runnable` that wants to report a result must write it into some shared variable, which then needs its own synchronization; a `Runnable` that calls a method throwing `IOException` must catch it inside the task, because `run()` cannot rethrow it. A `Callable` simply returns the value, or throws, and the executor records whichever happened.

**`FutureTask<V>`** is the standard class that connects a `Callable` to the `Future` interface. It implements `RunnableFuture<V>`, which is both `Runnable` and `Future<V>`. That double identity is the key design idea: the executor sees a `Runnable` it can run on a worker thread, and the caller sees a `Future` it can wait on. When `FutureTask.run()` executes, it calls the wrapped `call()`, stores the returned value or the thrown exception inside itself, marks itself done, and wakes every thread waiting in `get()`.

`ExecutorService.submit(Callable)` does exactly this for you: it wraps the callable in a `FutureTask` (through the protected `newTaskFor` method of `AbstractExecutorService`), hands it to `execute`, and returns it to you as a `Future`. You can also use `FutureTask` directly:

```java title="CallableDemo.java"
import java.util.concurrent.*;

public class CallableDemo {
    public static void main(String[] args) throws Exception {
        Callable<Integer> answer = () -> 6 * 7;

        // A FutureTask is both a Runnable (something to run) and a Future (its result).
        FutureTask<Integer> task = new FutureTask<>(answer);
        System.out.println("done before run? " + task.isDone());
        task.run();                       // runs on the current thread
        System.out.println("done after run?  " + task.isDone());
        System.out.println("result: " + task.get());

        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<String> f = pool.submit(() -> Thread.currentThread().getName());
        System.out.println("ran on: " + f.get());

        Future<?> r = pool.submit(() -> System.out.println("runnable says hi"));
        System.out.println("runnable result: " + r.get());
        pool.shutdown();
    }
}
```

```output
done before run? false
done after run?  true
result: 42
ran on: pool-1-thread-1
runnable says hi
runnable result: null
```

Walk through it. The first part never touches a thread pool: `task.run()` executes the callable on `main`, and afterwards the task is done and `get()` returns at once. This shows that a `FutureTask` is only a container with a state machine — it does not start any thread by itself. The second part submits a lambda that returns a `String`, so the compiler picks the `submit(Callable)` overload and the result is the worker's name. The third part submits a lambda with no return value, so it matches `submit(Runnable)`; the Future still tells you *when* it finished and whether it threw, but `get()` returns `null`. (There is also `submit(Runnable, T result)`, which returns the given value on success.)

Internally, `FutureTask` keeps an `int state` that moves through `NEW → COMPLETING → NORMAL` on success, `NEW → COMPLETING → EXCEPTIONAL` on failure, and `NEW → CANCELLED` or `NEW → INTERRUPTING → INTERRUPTED` on cancellation. The transitions use compare-and-set, so only one of "finish" and "cancel" can win a race. Threads calling `get()` while the state is `NEW` are queued on a simple linked list and parked with `LockSupport.park`; the finishing thread unparks them all. The write of the result happens before the state change that `get()` reads, so a value returned by `get()` is fully visible to the caller — in Java Memory Model terms ([[c3-jmm]]), actions in the task *happen-before* a successful `get()` returns.

`FutureTask` also guarantees the task runs at most once: `run()` does nothing if the state is no longer `NEW` or another thread is already running it. Subclasses can override the protected `done()` hook, which runs after any completion, including cancellation — `ExecutorCompletionService` uses exactly this hook, as you will see.

> [!NOTE] Runnable vs Callable at a glance
> Use `Callable` when the task produces a value or calls code that throws checked exceptions. Use `Runnable` for fire-and-forget side effects — but even then, keep the returned Future if you care whether the task failed.

## get(), Timeout and Exception Wrapping {#c3-future-get-timeout}

`get()` is how a caller turns a Future back into a value. It does one of four things:

1. If the task completed normally, it returns the value.
2. If the task threw, it throws **`ExecutionException`** whose `getCause()` is the exception the task threw.
3. If the task was cancelled, it throws **`CancellationException`** (an unchecked exception).
4. If the *calling* thread is interrupted while waiting, it throws `InterruptedException`.

If the task is not done, `get()` blocks the calling thread until one of these applies. That is the main cost of plain Futures: the waiting thread does nothing useful, and if the task never finishes — a remote service that never responds, a lock that is never released — `get()` waits forever. The timed version, `get(timeout, unit)`, adds a fifth outcome: if the deadline passes first, it throws **`TimeoutException`**.

### Why the exception is wrapped

`get()` is declared to throw `ExecutionException` rather than the task's own exception for two reasons. First, Java needs a fixed `throws` clause: `call()` may throw any `Exception`, and `get()` cannot declare "whatever the task threw". Second, wrapping keeps two different failures apart. An `InterruptedException` from `get()` means *your* thread was interrupted while waiting; an `ExecutionException` whose cause is `InterruptedException` means the *task's* thread was interrupted. Without the wrapper you could not tell them apart.

The consequence is a rule: when you catch `ExecutionException`, look at `getCause()`. Logging only the wrapper's message gives you something like `java.lang.NumberFormatException: ...` hidden behind a stack trace that points at `FutureTask.report`, not at your code.

```java title="GetDemo.java"
import java.util.concurrent.*;

public class GetDemo {
    public static void main(String[] args) throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(2);

        Future<String> slow = pool.submit(() -> {
            Thread.sleep(2_000);
            return "late";
        });
        try {
            slow.get(200, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            System.out.println("timed out; still running? " + !slow.isDone());
            slow.cancel(true);           // we no longer want it: free the worker
        } catch (ExecutionException e) {
            throw new AssertionError(e);
        }

        Future<Integer> broken = pool.submit(() -> Integer.parseInt("forty-two"));
        try {
            broken.get();
        } catch (ExecutionException e) {
            System.out.println("wrapper: " + e.getClass().getSimpleName());
            System.out.println("cause:   " + e.getCause());
        }
        pool.shutdown();
    }
}
```

```output
timed out; still running? true
wrapper: ExecutionException
cause:   java.lang.NumberFormatException: For input string: "forty-two"
```

The first block shows what a timeout does and does not do. After 200 ms `get` gives up and throws `TimeoutException`, but the task is **still running** — the timeout only limits how long *the caller* waits. If nothing else happened, the worker would stay busy for the full two seconds producing a value nobody reads. That is why the handler calls `slow.cancel(true)`: having decided it no longer wants the result, it should also free the worker. The second block shows the wrapping: the task threw `NumberFormatException`, and the caller sees an `ExecutionException` carrying it as the cause.

### Handling InterruptedException properly

Because `get()` can throw `InterruptedException`, many code bases write `catch (InterruptedException e) {}` to make the compiler stop complaining. That throws away a cancellation request aimed at the *current* thread. The correct choices are to declare `throws InterruptedException` and let it propagate, or to catch it, restore the flag with `Thread.currentThread().interrupt()`, and exit what you are doing. [[c3-interruption]] covers the reasoning in full.

### Choosing a timeout

A timeout should come from what the caller can afford, not from a guess about the task. If an HTTP request must answer within one second and the handler has already spent 300 ms, waiting 2 s on a downstream Future is wrong regardless of how long the downstream call "usually" takes. When several Futures share one deadline, compute the remaining time for each `get`:

```java title="Deadline.java (fragment)"
long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(1);
for (Future<Price> f : futures) {
    long remaining = deadline - System.nanoTime();
    prices.add(f.get(Math.max(0, remaining), TimeUnit.NANOSECONDS));
}
```

Using the same fixed timeout for each of `n` Futures would allow up to `n` times the intended wait.

### invokeAll and invokeAny

`ExecutorService` has two batch methods built on the same machinery. `invokeAll(tasks)` submits every task and waits until **all** of them are done, returning a list of completed Futures in the same order as the tasks; the timed version `invokeAll(tasks, timeout, unit)` cancels any tasks not finished by the deadline, so some returned Futures may be cancelled. `invokeAny(tasks)` returns the result of **one task that completed successfully** — typically the first — and cancels the rest; if every task fails, it throws `ExecutionException`. `invokeAny` is useful for "ask three replicas, use whichever answers first". Note that cancelling the losers only interrupts them, so tasks that ignore interruption keep running until they finish on their own.

## Cancellation and Interruption {#c3-future-cancellation}

`Future.cancel(boolean mayInterruptIfRunning)` asks for a task not to complete. What it actually does depends on the task's state at the moment of the call, and this is the part of the API most often misunderstood.

| Task state when `cancel` is called | `cancel(false)` | `cancel(true)` |
|---|---|---|
| Not started (still queued) | Marked cancelled; will never run; returns `true` | Same |
| Running | Marked cancelled; the code keeps running to the end; returns `true` | Marked cancelled; the worker thread is **interrupted**; returns `true` |
| Already completed, failed or cancelled | No effect; returns `false` | Same |

In every successful case, the Future becomes done and cancelled immediately: `isDone()` and `isCancelled()` return `true`, and `get()` throws `CancellationException` straight away, even if the task's code is still executing. The Future and the work have separated. Whatever the running code eventually returns is discarded — `FutureTask` refuses to store a result once it has been cancelled.

The only lever `cancel(true)` has over running code is **interruption**. Interrupting a thread sets its interrupt flag; blocking methods that respond to interruption (`Thread.sleep`, `Object.wait`, `BlockingQueue.take`, `Future.get`, `Lock.lockInterruptibly`, and I/O on `InterruptibleChannel`s) then throw `InterruptedException` or `ClosedByInterruptException`. Code that does none of these and never checks `Thread.currentThread().isInterrupted()` is not affected at all. Classic blocking socket reads through `java.io` streams are also not interruptible; to unblock them you must close the socket.

```java title="CancelDemo.java"
import java.util.concurrent.*;

public class CancelDemo {
    public static void main(String[] args) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);

        Future<?> polite = pool.submit(() -> {
            try {
                Thread.sleep(10_000);
            } catch (InterruptedException e) {
                System.out.println("polite: interrupted, cleaning up");
            }
        });
        Future<?> stubborn = pool.submit(() -> {
            long spins = 0;
            long end = System.nanoTime() + 500_000_000L; // ~0.5 s of busy work
            while (System.nanoTime() < end) spins++;     // never checks interrupt
            System.out.println("stubborn: finished anyway");
        });

        Thread.sleep(100);
        System.out.println("cancel polite:   " + polite.cancel(true));
        System.out.println("cancel stubborn: " + stubborn.cancel(true));
        System.out.println("isCancelled: " + stubborn.isCancelled()
                + ", isDone: " + stubborn.isDone());
        try {
            stubborn.get();
        } catch (CancellationException e) {
            System.out.println("get() -> CancellationException");
        }
        pool.shutdown();
        pool.awaitTermination(2, TimeUnit.SECONDS);
        System.out.println("cancel after done: " + polite.cancel(true));
    }
}
```

```output
polite: interrupted, cleaning up
cancel polite:   true
cancel stubborn: true
isCancelled: true, isDone: true
get() -> CancellationException
stubborn: finished anyway
cancel after done: false
```

The exact interleaving of the first two lines depends on thread scheduling — the worker's message and `main`'s message can appear in either order — but the outcomes are stable. The polite task was blocked in `sleep`, so the interrupt woke it with `InterruptedException` and it stopped. The stubborn task was spinning in a loop that never looks at the interrupt flag, so `cancel(true)` returned `true`, the Future reports cancelled and done, `get()` throws — and the code still printed "finished anyway" about 400 ms later. Finally, `cancel` on a Future that is already done returns `false` and changes nothing.

A timeline makes the separation visible:

| Time | Caller (`main`) | Worker running `stubborn` | Future state |
|---|---|---|---|
| 0 ms | submits task | starts loop | `NEW` |
| 100 ms | `cancel(true)` | interrupt flag set; loop does not check it | `INTERRUPTED` (cancelled, done) |
| 100 ms | `get()` throws `CancellationException` | still looping | cancelled |
| ~500 ms | — | prints, returns; result discarded | cancelled |

### Writing cancellable tasks

To make long-running CPU work stoppable, check the flag at sensible points, for example once per batch:

```java title="CancellableWork.java (fragment)"
for (Chunk c : chunks) {
    if (Thread.currentThread().isInterrupted()) {
        throw new InterruptedException("cancelled after " + done + " chunks");
    }
    process(c);
    done++;
}
```

Two rules complete the picture. When a task catches `InterruptedException` and cannot exit immediately, it should restore the flag with `Thread.currentThread().interrupt()` so the code above it can still see the request. And a task should never swallow the interrupt and carry on, because the pool thread will then run the rest of a task its caller has already abandoned. `ThreadPoolExecutor` clears a worker's interrupt flag before it runs the next task, so a stale interrupt does not leak into an unrelated task.

`cancel(false)` still has a use: it stops queued tasks from starting while letting running ones finish cleanly, which suits work that must not be stopped halfway (a task that writes a file in two steps, for example). `ExecutorService.shutdownNow()` is the pool-wide version of `cancel(true)`: it interrupts all running workers and returns the tasks that never started.

> [!WARNING] Cancelled does not mean stopped
> `isCancelled() == true` tells you the result will never be delivered. It does not tell you the code has stopped, released its locks or rolled back its side effects. If that matters, the task itself must check for interruption and clean up.

## ExecutorCompletionService {#c3-completionservice}

When you submit a batch of tasks and loop over the Futures in submission order, you wait for them in that order too. If the first task is the slowest, you sit in `futures.get(0).get()` while later results are already finished and could have been processed. **`ExecutorCompletionService`** fixes this: it gives you results in the order the tasks **complete**, not the order they were submitted.

`CompletionService<V>` is the interface; `ExecutorCompletionService<V>` is the implementation. You construct it around an existing `Executor`, submit tasks through it, and then call `take()` (block until some task is done), `poll()` (return a done Future or `null` immediately) or `poll(timeout, unit)`. Each returns a `Future` that is already complete, so its `get()` does not block.

```java title="CompletionDemo.java"
import java.util.List;
import java.util.concurrent.*;

public class CompletionDemo {
    public static void main(String[] args) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(3);
        CompletionService<String> cs = new ExecutorCompletionService<>(pool);

        List<Integer> delaysMs = List.of(600, 200, 400);
        for (int d : delaysMs) {
            cs.submit(() -> {
                Thread.sleep(d);
                return "task(" + d + "ms)";
            });
        }
        long start = System.nanoTime();
        for (int i = 0; i < delaysMs.size(); i++) {
            String result = cs.take().get();   // next *finished* task
            long t = (System.nanoTime() - start) / 100_000_000 * 100;
            System.out.println("~" + t + "ms  " + result);
        }
        pool.shutdown();
    }
}
```

```output
~200ms  task(200ms)
~400ms  task(400ms)
~600ms  task(600ms)
```

The tasks were submitted as 600, 200, 400 ms, but they come out fastest first, each as soon as it finishes. The times are approximate and depend on the machine; what the example demonstrates is the order. Looping over the Futures in submission order instead would print nothing for 600 ms and then all three lines together.

### How it works

The implementation is small. `ExecutorCompletionService` wraps each submitted task in a private `FutureTask` subclass whose `done()` hook puts the task onto a `BlockingQueue` (a `LinkedBlockingQueue` unless you pass your own). `take()` is `queue.take()`. Because `done()` runs on every completion — success, failure or cancellation — a failed task also appears in the queue, and its `get()` throws `ExecutionException`. The pool itself is unaware of any of this; the completion service only decorates tasks on the way in.

### What it is good for

- **Processing results as they arrive.** Rendering search results from several shards, or writing each converted image to disk as soon as it is ready.
- **First good answer, then cancel the rest.** Submit to several replicas, `take()` until one succeeds, then cancel the remaining Futures you kept from `submit`. This is how `AbstractExecutorService.invokeAny` is implemented internally.
- **Bounded latency.** `poll(remaining, unit)` in a loop lets you collect whatever finished before a deadline and give up on the rest.

Two practical rules. Keep count of how many tasks you submitted and call `take()` exactly that many times: an extra `take()` blocks forever, because nothing will ever arrive. And because the queue holds completed Futures until you take them, a producer that submits thousands of tasks and never drains the service keeps all those results in memory.

For new code that already uses [[c3-completablefuture]], the same "handle each as it completes" behaviour comes from attaching a callback to each future (`thenAccept`), but `ExecutorCompletionService` remains the simplest option when you are working with plain executors and Futures.

## Worked example: a parallel price lookup with a deadline

This combines the pieces. A handler asks three partner services for a price, accepts whatever arrives within 500 ms, and cancels the stragglers so the pool is not left doing useless work.

```java title="PriceLookup.java"
import java.util.*;
import java.util.concurrent.*;

public class PriceLookup {
    static int fetch(String partner, int delayMs, int price) throws InterruptedException {
        Thread.sleep(delayMs);              // stands in for a network call
        if (price < 0) throw new IllegalStateException(partner + " returned garbage");
        return price;
    }

    public static void main(String[] args) throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(3);
        CompletionService<Integer> cs = new ExecutorCompletionService<>(pool);
        List<Future<Integer>> all = List.of(
            cs.submit(() -> fetch("alpha", 100, 42)),
            cs.submit(() -> fetch("beta", 200, -1)),
            cs.submit(() -> fetch("gamma", 2_000, 39)));

        List<Integer> prices = new ArrayList<>();
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(500);
        for (int i = 0; i < all.size(); i++) {
            long left = deadline - System.nanoTime();
            Future<Integer> f = cs.poll(left, TimeUnit.NANOSECONDS);
            if (f == null) break;                       // deadline reached
            try {
                prices.add(f.get());                    // already done: no wait
            } catch (ExecutionException e) {
                System.out.println("skipped: " + e.getCause().getMessage());
            }
        }
        all.forEach(f -> f.cancel(true));               // no-op for finished ones
        System.out.println("prices within deadline: " + prices);
        pool.shutdown();
    }
}
```

```output
skipped: beta returned garbage
prices within deadline: [42]
```

Alpha answers at about 100 ms and is collected. Beta fails at about 200 ms; its `get()` throws `ExecutionException`, and the handler reports the cause and moves on. Gamma would take two seconds, so at 500 ms `poll` returns `null` and the loop stops. The final `cancel(true)` interrupts gamma's `sleep`, freeing its worker; for alpha and beta it returns `false` and does nothing. The output depends on the delays being well separated, which they are here, but on a heavily loaded machine timing-based examples can vary.

## In real systems

- **Fan-out in request handlers.** Before `CompletableFuture` became common, services submitted downstream calls to a bounded pool and collected them with `get(timeout)`. Much existing code still does, and it is a perfectly good pattern when the steps do not need to be chained.
- **Batch jobs.** `invokeAll` over a list of `Callable`s is a direct way to process a batch of files or database partitions in parallel and wait for all of them.
- **Framework return types.** Spring's `@Async` methods may return `Future<T>` (and `CompletableFuture<T>`); the caller treats the result with the same rules described here.
- **Virtual threads (Java 21).** With virtual threads ([[c3-virtual-threads]]), blocking in `get()` no longer ties up a scarce platform thread, which makes the simple "submit, then get" style attractive again. `Executors.newVirtualThreadPerTaskExecutor()` returns an ordinary `ExecutorService`, so everything in this lesson applies unchanged. [[c3-structured-concurrency]] builds on the same idea with clearer cancellation rules (a preview API in Java 21).

## Trade-offs and alternatives

| Need | Plain `Future` | Alternative |
|---|---|---|
| One background result, wait later | Good fit | — |
| Wait for all of a batch | `invokeAll` | `CompletableFuture.allOf` |
| Results as they finish | `ExecutorCompletionService` | callbacks on `CompletableFuture` |
| Chain step B after step A without blocking | Not supported: you must `get()` A, then submit B | `CompletableFuture.thenCompose` |
| Combine results and handle errors declaratively | Manual try/catch around each `get()` | `thenCombine`, `handle` |

The main limitation is that `Future` has no way to say "when this is done, do that". The only way to use the result is to call `get()`, which blocks a thread. That is cheap with virtual threads and acceptable at modest scale with platform threads, but it becomes a problem when every request holds a pool thread blocked on several Futures. The other limitation is that a `Future` cannot be completed from outside: it only ever holds what its task produced. `CompletableFuture` removes both restrictions.

## Common mistakes

- **Never calling `get()` on a submitted task.** An exception thrown inside a task submitted with `submit` is captured in its Future. If nobody calls `get()`, the failure is silent: no stack trace, no log. Either call `get()` or catch and log inside the task. (Tasks passed to `execute` instead propagate to the thread's uncaught-exception handler, which prints the trace by default.)
- **Logging `ExecutionException` without its cause.** The wrapper's stack trace points into `FutureTask`, not your code. Log `e.getCause()`, or rethrow it in a meaningful form.
- **Calling `get()` with no timeout on remote work.** One unresponsive dependency then pins a thread forever. Use `get(timeout, unit)` and decide what to do on `TimeoutException`.
- **Assuming a timeout stops the task.** It stops the *waiting*. Call `cancel(true)` if you no longer want the work.
- **Swallowing `InterruptedException`.** This makes your task uncancellable and hides shutdown requests. Restore the flag or propagate it.
- **Waiting on a task from inside the same bounded pool.** If a task running on a 2-thread pool submits two subtasks to that pool and calls `get()` on both, and two such parent tasks are running, both workers are blocked waiting for subtasks that can never start. That is thread-pool starvation deadlock ([[c3-thread-pool-starvation]]). Use a separate pool for the subtasks, restructure so the parent does not wait, or use a work-stealing design such as [[c3-forkjoin]].

## Interview perspective

**"What is the difference between `Callable` and `Runnable`?"** `Callable.call()` returns a value and may throw checked exceptions; `Runnable.run()` does neither. A strong answer adds that `FutureTask` adapts a `Callable` into a `Runnable` the executor can run, while exposing it to the caller as a `Future`.

**"What does `ExecutionException` mean?"** The task itself failed; the real exception is `getCause()`. Interviewers like hearing why it is wrapped: `get()` needs a fixed signature, and it keeps the task's failure distinct from the caller's own `InterruptedException`.

**"Does `cancel(true)` stop the task?"** Not necessarily. It marks the Future cancelled and interrupts the worker. The task stops only if it is blocked in an interruptible call or checks the interrupt flag. A follow-up is usually "how would you make a CPU-bound task cancellable?" — check `isInterrupted()` in the loop.

**"`invokeAll` vs `invokeAny`?"** All results (in task order, waiting for all) versus one successful result (others cancelled).

**"Why can `get()` cause a deadlock?"** Blocking on a subtask that needs a thread from the same exhausted pool. Mentioning thread-pool starvation and the fix (separate pools or non-blocking composition) is a strong signal.

**"Future vs CompletableFuture?"** A plain Future can only be waited on; a `CompletableFuture` can be completed explicitly and composed with callbacks without blocking.

## Practice

1. Submit five `Callable`s that each sleep a random 100–900 ms and return their delay. Collect the results first in submission order and then with `ExecutorCompletionService`, printing a timestamp for each. Explain the difference in when the first line appears.
2. Write a task that sums the numbers from 1 to 10 billion in a loop, then make it cancellable by checking the interrupt flag every million iterations. Verify with `cancel(true)` that it stops.
3. Reproduce the self-deadlock: a `newFixedThreadPool(1)` where a task submits a second task to the same pool and calls `get()` on it. Use `get(1, TimeUnit.SECONDS)` so the program terminates, and explain the `TimeoutException`.
4. Using `invokeAll` with a timeout, run three tasks of 100 ms, 300 ms and 1 s with a 500 ms limit, and print each returned Future's `state()` (Java 19+).

```quiz
Q: A task submitted with `pool.submit(...)` throws `IllegalArgumentException`. What does the caller see when it calls `future.get()`?
- [ ] `IllegalArgumentException` is rethrown directly
- [x] `ExecutionException` whose `getCause()` is the `IllegalArgumentException`
- [ ] `get()` returns `null`
- [ ] Nothing - the exception was printed on the worker thread and lost
> `FutureTask` captures whatever `call()` throws and reports it from `get()` wrapped in `ExecutionException`, so the real failure is `getCause()`. It is not rethrown directly because `get()` has a fixed `throws` clause. Nothing is printed on the worker either, which is why a Future nobody calls `get()` on hides the failure.
```

```quiz
Q: A task is spinning in a CPU loop that never checks the interrupt flag. You call `future.cancel(true)`. What happens?
- [ ] The thread is killed immediately and the task stops
- [ ] `cancel` returns `false` because the task is running
- [x] `cancel` returns `true`, `get()` throws `CancellationException`, and the loop keeps running to the end
- [ ] The task stops at its next method call
> Cancellation marks the Future cancelled and interrupts the worker, but interruption only sets a flag. Code that never blocks interruptibly or checks `isInterrupted()` is unaffected, so the work continues and its result is discarded. `cancel` returns `false` only if the task had already completed.
```

```quiz
Q: Why does `ExecutorCompletionService.take()` return futures in completion order?
- [ ] It sorts tasks by estimated duration before running them
- [ ] It runs tasks one at a time
- [x] Each task's `done()` hook enqueues its future onto a blocking queue when it completes, and `take()` reads from that queue
- [ ] It polls every future's `isDone()` in a loop
> The service wraps each task in a `FutureTask` subclass whose `done()` method adds it to a `BlockingQueue`. Whichever finishes first is enqueued first. There is no sorting or busy polling, and tasks run concurrently on the underlying executor.
```

## Quick revision {#quick-revision}

- `Future<V>` = handle to a result being computed elsewhere; not a thread; completes exactly once.
- `Callable<V>`: `call()` returns a value and may throw checked exceptions; `Runnable`: neither.
- `FutureTask` = `RunnableFuture`: executor runs it as a `Runnable`, caller waits on it as a `Future`; `submit` creates one.
- `get()`: value, or `ExecutionException` (cause = task's exception), `CancellationException`, or `InterruptedException` (caller interrupted).
- `get(timeout, unit)` throws `TimeoutException`; the task keeps running — cancel it if unwanted.
- With several Futures and one deadline, pass the *remaining* time to each `get`.
- `cancel(false)`: prevents start; running code continues. `cancel(true)`: also interrupts the worker. Returns `false` if already done.
- After a successful cancel: `isCancelled()` and `isDone()` true, `get()` throws immediately, result discarded — but code may still be running.
- Make tasks cancellable: respond to `InterruptedException`, check `isInterrupted()` in loops, restore the flag when catching.
- `invokeAll` = all results in task order; `invokeAny` = one successful result, others cancelled.
- `ExecutorCompletionService` = results in completion order via `done()` → `BlockingQueue`; `take()` once per submitted task.
- Java 19+: `state()`, `resultNow()`, `exceptionNow()`.
- Don't block on subtasks in the same bounded pool (starvation deadlock).

## Key takeaways {#key-takeaways}

- A Future separates submitting work from collecting its result; `get()` is the only way to collect it, and it blocks.
- Task failures arrive as `ExecutionException`; always inspect `getCause()`, and always eventually call `get()` or log inside the task, or failures disappear.
- Timeouts bound how long you wait, not how long the work runs.
- Cancellation is cooperative: `cancel(true)` interrupts, and only code that responds to interruption actually stops.
- Use `ExecutorCompletionService` when you want to act on results as they finish rather than in submission order.
- When you need to chain or combine asynchronous steps without blocking, move to [[c3-completablefuture]].
