---
summary: CompletableFuture lets you describe an asynchronous workflow as a chain of steps that run when their inputs are ready, instead of blocking a thread on get(). You will learn how stages are chained and combined, how errors and timeouts flow through a chain, which threads actually run your code, and why cancelling a future does not stop the work behind it.
difficulty: advanced
minutes: 70
objectives:
  - Explain how CompletableFuture differs from Future and how a dependent stage is triggered
  - Choose correctly between thenApply and thenCompose, and combine futures with thenCombine, allOf and anyOf
  - Trace how an exception propagates through a chain and recover with handle, exceptionally or whenComplete
  - Apply orTimeout and completeOnTimeout, and pick the executor each stage runs on
  - Propagate ThreadLocal context across async stages and explain the limits of cancellation
---

## Introduction

A product page needs a user's profile, their recommendations and the current prices of those recommendations. Recommendations depend on the profile, prices depend on the recommendations, and the whole page must render within 800 ms even if the pricing service is slow. With plain [[c3-futures]] you would submit the profile call, block on `get()`, submit the recommendations call, block again, and so on — tying up a thread for the full duration and writing a try/catch around every wait.

What you actually want to write is a description: "fetch the profile; *when it arrives*, fetch recommendations; *when those arrive*, fetch prices in parallel; *if* anything fails, show the cached page; *if* it takes longer than 800 ms, give up". No thread should sit idle while the description is waiting.

**`CompletableFuture<T>`** (Java 8+) is the standard library's tool for this. It is a `Future` — you can still call `get()` — but it also implements **`CompletionStage<T>`**, an interface of about 40 methods for attaching work that runs when the future completes. Each such method returns a new `CompletableFuture`, so you build a chain (more generally a graph) of **stages**. And unlike a plain Future, a `CompletableFuture` can be completed by anyone, at any time, by calling `complete(value)` or `completeExceptionally(ex)`. That makes it a **promise** as well as a future: code that does not run inside an executor at all — a callback from a network library, a message listener — can still produce one.

It is used throughout modern Java backends: Spring's `@Async` methods, the JDK's `java.net.http.HttpClient.sendAsync`, many database and messaging drivers, and hand-written fan-out code in services. The API is large, but it rests on a small number of ideas, which this lesson takes one at a time.

## Before you start

- **Future** — `get()`, `ExecutionException` and cooperative cancellation. See [[c3-futures]].
- **Executors and thread pools** — tasks run on pool threads, and pools are sized for a kind of work. See [[c3-executors]] and [[c3-pool-sizing]].
- **Lambdas and functional interfaces** — `Function`, `Supplier`, `Consumer`, `BiFunction`. See [[c1-lambdas]].
- **ThreadLocal** — one value per thread. See [[c3-threadlocal]] (needed for the context section).

## The intuition

Think of a CompletableFuture as a box that will eventually hold either a value or an exception, with a list of instructions taped to it: "when you are filled, run this function on the contents and put the answer in that other box". Filling a box runs its instructions, which fill the next boxes, which run *their* instructions. No one stands next to a box waiting; the act of completing it drives the chain forward.

This is the shift that matters. With `Future`, the consumer **pulls** the result by blocking. With `CompletableFuture`, the producer **pushes** completion into dependent stages. Blocking with `join()` or `get()` is still possible — usually once, at the very edge of the program — but the steps in between never block.

```java title="FirstChain.java"
import java.util.concurrent.CompletableFuture;

public class FirstChain {
    public static void main(String[] args) {
        CompletableFuture<Integer> length = CompletableFuture
            .supplyAsync(() -> "hello world")   // runs on a pool thread
            .thenApply(String::length);          // runs when the string is ready
        System.out.println(length.join());      // block once, at the edge
    }
}
```

```output
11
```

`supplyAsync` submits the supplier to an executor (here the default, `ForkJoinPool.commonPool()`) and immediately returns a future. `thenApply` registers a function and returns another future for its result. `join()` waits for the final value. `join()` is like `get()` except that it throws the unchecked `CompletionException` instead of the checked `ExecutionException`, which is why it is the usual choice inside lambdas and streams.

## Creating and completing futures

There are three ways to obtain a CompletableFuture:

| Factory | Meaning |
|---|---|
| `supplyAsync(supplier)` / `supplyAsync(supplier, executor)` | Run a `Supplier<T>` asynchronously; the future gets its return value |
| `runAsync(runnable)` / `runAsync(runnable, executor)` | Run a `Runnable`; the future is `CompletableFuture<Void>` |
| `completedFuture(value)`, `failedFuture(ex)` (Java 9) | Already-completed future, useful for caches, tests and fallbacks |
| `new CompletableFuture<>()` then `complete(v)` / `completeExceptionally(ex)` | Manual promise, completed by your own code |

The manual form is how callback-based APIs are adapted:

```java title="Adapter.java (fragment)"
CompletableFuture<Response> cf = new CompletableFuture<>();
client.send(request, new Callback() {
    public void onSuccess(Response r) { cf.complete(r); }
    public void onError(Throwable t)  { cf.completeExceptionally(t); }
});
return cf;
```

Only the first completion wins: `complete` returns `true` if it moved the future from incomplete to complete and `false` if something had already completed it. The same rule makes timeouts and cancellation possible, as later sections show.

## How it works internally

A CompletableFuture has two fields that matter: `result`, which holds the value (or an internal wrapper around an exception) once complete, and `stack`, a lock-free linked stack of **dependent actions** (internally `Completion` objects) that are waiting for that result.

When you call `a.thenApply(fn)`, the library creates a new future `b` and a completion object that says "apply `fn` to `a`'s result and complete `b`". If `a` is already complete, it runs the action right away, on the calling thread. Otherwise it pushes the action onto `a`'s stack with a compare-and-set. When `a` later completes, the completing thread atomically sets `result`, then pops and fires every dependent action. Each fired action completes its own future, which fires *its* dependents, and so on.

```mermaid title="Completion drives the chain"
sequenceDiagram
    participant Main
    participant Pool as Pool thread
    participant A as future a
    participant B as future b
    Main->>Pool: supplyAsync(supplier)
    Main->>A: thenApply(fn) pushes action onto a.stack
    Main->>B: join() parks Main
    Pool->>A: complete(value)
    A->>Pool: pop action, run fn(value)
    Pool->>B: complete(fn result)
    B->>Main: unpark, join returns
```

Two consequences follow from this design. First, a stage without the `Async` suffix runs on **whichever thread completes its source** — or on the caller's thread if the source is already complete. You do not control which. Second, stages with the `Async` suffix (`thenApplyAsync` and friends) instead hand the action to an executor, which costs a task submission but gives you control of the thread. The executor section returns to this.

## thenApply vs thenCompose {#c3-cf-apply-compose}

`thenApply` and `thenCompose` both say "when this future completes, use its value to produce the next one". The difference is what the function you pass returns.

- **`thenApply(Function<T, U>)`** takes a function that returns a plain value `U`. The result is `CompletableFuture<U>`. Use it for synchronous transformations: parsing, mapping a DTO, computing a total.
- **`thenCompose(Function<T, CompletionStage<U>>)`** takes a function that itself returns a future. The result is still `CompletableFuture<U>` — not a future of a future — because `thenCompose` waits for the inner future and passes *its* value through. Use it when the next step is another asynchronous call.

If you know streams, this is `map` versus `flatMap`. `Stream.map` with a function returning a stream gives you a `Stream<Stream<U>>`; `flatMap` flattens it. The same happens here:

```java title="ApplyCompose.java"
import java.util.concurrent.CompletableFuture;

public class ApplyCompose {
    static CompletableFuture<Integer> findUserId(String email) {
        return CompletableFuture.supplyAsync(() -> email.length()); // pretend lookup
    }
    static CompletableFuture<String> loadProfile(int userId) {
        return CompletableFuture.supplyAsync(() -> "profile#" + userId);
    }

    public static void main(String[] args) {
        // thenApply: the function returns a plain value -> one level of future
        CompletableFuture<String> upper =
            CompletableFuture.supplyAsync(() -> "ada").thenApply(String::toUpperCase);
        System.out.println(upper.join());

        // thenApply with an async function nests futures
        CompletableFuture<CompletableFuture<String>> nested =
            findUserId("ada@example.com").thenApply(ApplyCompose::loadProfile);
        System.out.println(nested.join().join());

        // thenCompose flattens: the next stage waits for the inner future
        CompletableFuture<String> flat =
            findUserId("ada@example.com").thenCompose(ApplyCompose::loadProfile);
        System.out.println(flat.join());
    }
}
```

```output
ADA
profile#15
profile#15
```

Look at the types. With `thenApply(ApplyCompose::loadProfile)`, the function returns `CompletableFuture<String>`, so the outer future's value *is* a future and the type becomes `CompletableFuture<CompletableFuture<String>>`. The program still works, but only by calling `join()` twice, and every later stage must deal with the inner future by hand. Worse, the outer future completes as soon as `loadProfile` has *started*, not when the profile has loaded — so a timeout or error handler attached to the outer future does not cover the inner call. With `thenCompose`, the returned future completes only when the inner one does, with the inner value, and an exception from either step flows down the same chain.

A quick test: if the lambda you are writing ends by returning something that is itself a `CompletableFuture` (or any `CompletionStage`), you want `thenCompose`. If it returns an ordinary object, you want `thenApply`.

### The rest of the family

Two siblings complete the picture. **`thenAccept(Consumer<T>)`** consumes the value and produces `CompletableFuture<Void>` — use it for terminal side effects such as writing a response. **`thenRun(Runnable)`** ignores the value and runs an action once the stage completes successfully. Each of the four (`thenApply`, `thenCompose`, `thenAccept`, `thenRun`) also has `...Async(fn)` and `...Async(fn, executor)` variants that run the function on an executor instead of on the completing thread.

All of these run **only on success**. If the source future failed, the function is skipped and the new future fails with the same exception (wrapped in `CompletionException`). That is what lets one error handler at the end of a chain cover every step before it, as the error-handling section shows.

> [!TIP] Sequential vs parallel
> `a.thenCompose(x -> b(x))` runs `b` *after* `a` because it needs `a`'s value. If `b` does not need `a`'s value, start both first and combine them with `thenCombine` — otherwise you have turned two parallel calls into a sequence.

## thenCombine, allOf and anyOf {#c3-cf-combine}

`thenCompose` expresses "B needs A". Many real workflows are instead "A and B are independent; I need both" or "I need whichever comes first". CompletableFuture has a combinator for each shape.

**`a.thenCombine(b, (x, y) -> ...)`** waits for two futures and applies a `BiFunction` to both values. Both are already running — `thenCombine` does not start them, it only joins them — so the total time is roughly the slower of the two, not the sum. If either fails, the combined future fails. Related methods are `thenAcceptBoth` (consume both, return `Void`) and `runAfterBoth`.

**`CompletableFuture.allOf(cf1, cf2, ...)`** waits for any number of futures and returns `CompletableFuture<Void>`. The `Void` is deliberate: the futures can have different types, so there is no single sensible result type. To collect the values, you join each original future after `allOf` completes; by then every `join()` returns immediately.

**`CompletableFuture.anyOf(cf1, cf2, ...)`** completes as soon as **any** of the futures completes — and that includes completing *exceptionally*. Its type is `CompletableFuture<Object>`, again because the inputs may differ, so you usually cast. The related two-future methods are `applyToEither`, `acceptEither` and `runAfterEither`.

```java title="Combine.java"
import java.util.List;
import java.util.concurrent.*;

public class Combine {
    static CompletableFuture<String> after(long ms, String value) {
        return CompletableFuture.supplyAsync(() -> {
            sleep(ms);
            return value;
        });
    }
    static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public static void main(String[] args) {
        CompletableFuture<String> user = after(300, "Ada");
        CompletableFuture<Integer> orders = after(200, "3").thenApply(Integer::parseInt);
        long t0 = System.nanoTime();
        String line = user.thenCombine(orders, (u, n) -> u + " has " + n + " orders").join();
        System.out.println(line + " (~" + (System.nanoTime() - t0) / 100_000_000 * 100 + "ms)");

        List<CompletableFuture<String>> prices =
            List.of(after(100, "9.99"), after(250, "4.50"), after(150, "12.00"));
        CompletableFuture<Void> all = CompletableFuture.allOf(
            prices.toArray(new CompletableFuture[0]));
        List<String> collected = all.thenApply(v ->
            prices.stream().map(CompletableFuture::join).toList()).join();
        System.out.println("allOf -> " + collected);

        CompletableFuture<Object> first =
            CompletableFuture.anyOf(after(300, "mirror-A"), after(100, "mirror-B"));
        System.out.println("anyOf -> " + first.join());

        CompletableFuture<String> fails = CompletableFuture.supplyAsync(() -> {
            throw new IllegalStateException("price service down");
        });
        try {
            CompletableFuture.allOf(after(100, "ok"), fails).join();
        } catch (CompletionException e) {
            System.out.println("allOf failed: " + e.getCause().getMessage());
        }
    }
}
```

```output
Ada has 3 orders (~300ms)
allOf -> [9.99, 4.50, 12.00]
anyOf -> mirror-B
allOf failed: price service down
```

The timings are approximate and assume the common pool has at least a few threads, which is true on any multi-core machine. Step through it:

- `user` and `orders` start as soon as they are created. `thenCombine` produces the line after about 300 ms — the slower of the two — not 500 ms.
- `allOf` completes when all three prices have arrived (about 250 ms). The collected list is in the order of the original `prices` list, not in completion order, because the code joins the futures in list order.
- `anyOf` returns `mirror-B`, which finished first. `mirror-A` keeps running; `anyOf` does not cancel the losers.
- When one input fails, `allOf` fails with that exception. It still waits for **all** inputs to finish before completing — it does not fail fast. If several inputs fail, which exception you see is not specified, so do not rely on it.

### Patterns built on these

A common helper turns a list of futures into a future of a list:

```java title="Sequence.java (fragment)"
static <T> CompletableFuture<List<T>> sequence(List<CompletableFuture<T>> cfs) {
    return CompletableFuture.allOf(cfs.toArray(new CompletableFuture[0]))
        .thenApply(v -> cfs.stream().map(CompletableFuture::join).toList());
}
```

If you need **fail-fast** behaviour — stop waiting as soon as one call fails — attach a handler to each input that completes a shared result future exceptionally on the first failure, or use [[c3-structured-concurrency]] in newer Java versions, whose `ShutdownOnFailure` policy is designed for exactly this (a preview API in Java 21).

If you need the **first successful** result rather than the first completion, `anyOf` is the wrong tool, because a fast failure wins the race. Instead, create a result future and have each input call `complete` on success; count failures and call `completeExceptionally` only when every input has failed.

> [!MISTAKE] Starting work inside the combinator
> `a.thenCombine(slowCall(), fn)` is fine because `slowCall()` is evaluated (and starts) immediately. But `a.thenCompose(x -> slowCall())` waits for `a` before starting `slowCall`. If the second call does not need `a`'s value, the first form is up to twice as fast.

## handle, exceptionally and whenComplete {#c3-cf-error-handling}

In a chain, an exception does not jump out to the caller like it would in sequential code. It is **stored** in the future that failed, and it **propagates** to every dependent stage: `thenApply`, `thenCompose`, `thenAccept` and the combinators skip their functions and fail with the same exception. The failure only becomes visible when some stage handles it or when someone calls `join()` or `get()`. If neither happens, the exception is silently lost — there is no default logging.

Three methods observe or recover from failures. They differ in when they run and whether they can change the outcome:

| Method | Runs on | Receives | Returns | Can change outcome? |
|---|---|---|---|---|
| `exceptionally(fn)` | failure only | the exception | a replacement value of the same type | yes: failure becomes success |
| `handle(bifn)` | success and failure | `(value, exception)`, one of them `null` | any new value, possibly another type | yes, both ways |
| `whenComplete(biconsumer)` | success and failure | `(value, exception)` | nothing — passes the original outcome on | no (only if the action itself throws) |

Java 12 added `exceptionallyCompose(fn)`, whose function returns a future — useful when recovery is itself asynchronous, such as retrying a call or reading from a fallback service.

```java title="Errors.java"
import java.util.concurrent.*;

public class Errors {
    static CompletableFuture<Integer> parse(String s) {
        return CompletableFuture.supplyAsync(() -> Integer.parseInt(s));
    }

    public static void main(String[] args) throws InterruptedException {
        // exceptionally: runs only on failure, supplies a fallback value
        System.out.println("exceptionally: " + parse("x").exceptionally(ex -> -1).join());

        // handle: always runs, sees (result, exception), returns a new value
        String h = parse("x").handle((v, ex) ->
            ex == null ? "value " + v : "failed: " + ex.getClass().getSimpleName()
                + " caused by " + ex.getCause().getClass().getSimpleName()).join();
        System.out.println("handle: " + h);

        // whenComplete: observes, cannot change the outcome
        CompletableFuture<Integer> observed = parse("x").whenComplete((v, ex) ->
            System.out.println("whenComplete saw: " + (ex == null ? v : "an error")));
        try {
            observed.join();
        } catch (CompletionException e) {
            System.out.println("join threw: " + e.getCause());
        }
        try {
            parse("x").get();
        } catch (ExecutionException e) {
            System.out.println("get threw ExecutionException, cause: "
                + e.getCause().getClass().getSimpleName());
        }

        // a failure skips thenApply stages until something handles it
        int r = parse("x").thenApply(n -> n * 2).thenApply(n -> n + 1)
            .exceptionally(ex -> 0).join();
        System.out.println("skipped stages, recovered to " + r);
    }
}
```

```output
exceptionally: -1
handle: failed: CompletionException caused by NumberFormatException
whenComplete saw: an error
join threw: java.lang.NumberFormatException: For input string: "x"
get threw ExecutionException, cause: NumberFormatException
skipped stages, recovered to 0
```

Read the output line by line.

1. `exceptionally` replaced the failure with `-1`, so `join()` returned normally.
2. `handle` received a **`CompletionException`** whose cause is the `NumberFormatException`. This wrapping is the most confusing part of the API. When a function inside `supplyAsync` or a dependent stage throws, the library stores it wrapped in `CompletionException`, and handlers further down see the wrapper. An exception passed directly to `completeExceptionally(ex)` on the very future you attach to is *not* wrapped. Because you often cannot tell which case you are in, robust handlers unwrap: `Throwable cause = ex instanceof CompletionException && ex.getCause() != null ? ex.getCause() : ex;`.
3. `whenComplete` ran its action but did not recover — the failure continued, and `join()` threw. `join()` throws `CompletionException` with the original as the cause; `get()` throws `ExecutionException` with the original as the cause.
4. The last chain shows propagation: both `thenApply` functions were skipped, and the single `exceptionally` at the end handled the failure from the first step.

### Where to put handlers

Position matters. A handler covers the stages *above* it in the chain, not those below. `cf.exceptionally(...).thenApply(f)` recovers first and then applies `f` to either the real or the fallback value; `cf.thenApply(f).exceptionally(...)` also catches exceptions thrown by `f`. Place recovery where you can produce a meaningful fallback — often at the end, sometimes per call (for example, each of several parallel lookups falls back to "unknown" so that one failure does not fail the whole `allOf`).

Use `whenComplete` for logging and metrics: it lets you record success or failure without changing what callers see. If the `whenComplete` action itself throws while the source succeeded, the returned future fails with the action's exception; if the source had already failed, the source's exception wins.

> [!WARNING] Unobserved failures disappear
> A chain that ends in `thenAccept(...)` with no handler and that nobody joins will swallow any exception without a trace. Every fire-and-forget chain should end with `whenComplete` or `exceptionally` that at least logs.

## orTimeout and completeOnTimeout {#c3-cf-timeouts}

Asynchronous code still needs deadlines. A remote call that never answers leaves its future incomplete forever, and every stage depending on it waits forever too. Before Java 9 the only built-in timeout was `get(timeout, unit)`, which blocks a thread — exactly what a CompletableFuture chain is trying to avoid. Java 9 added two non-blocking methods:

- **`orTimeout(timeout, unit)`** completes this future exceptionally with `java.util.concurrent.TimeoutException` if it has not completed within the time.
- **`completeOnTimeout(value, timeout, unit)`** completes this future normally with the given fallback value if it has not completed within the time.

Both return the **same** future (not a new one), so they are usually added right after the call they guard.

```java title="Timeouts.java"
import java.util.concurrent.*;

public class Timeouts {
    static CompletableFuture<String> slowQuote() {
        return CompletableFuture.supplyAsync(() -> {
            try { Thread.sleep(1_000); } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return "live quote";
        });
    }

    public static void main(String[] args) {
        String q = slowQuote().completeOnTimeout("cached quote", 200, TimeUnit.MILLISECONDS)
                              .join();
        System.out.println("completeOnTimeout -> " + q);

        try {
            slowQuote().orTimeout(200, TimeUnit.MILLISECONDS).join();
        } catch (CompletionException e) {
            System.out.println("orTimeout -> " + e.getCause().getClass().getName());
        }

        String recovered = slowQuote().orTimeout(200, TimeUnit.MILLISECONDS)
            .exceptionally(ex -> ex instanceof TimeoutException ? "fallback" : "other")
            .join();
        System.out.println("recovered -> " + recovered);
    }
}
```

```output
completeOnTimeout -> cached quote
orTimeout -> java.util.concurrent.TimeoutException
recovered -> fallback
```

### How the timer works

Internally both methods schedule a task on a single shared daemon thread inside `CompletableFuture` (a `ScheduledThreadPoolExecutor` named `CompletableFutureDelayScheduler`). When the delay expires, that task tries to complete the future — with `completeExceptionally(new TimeoutException())` or `complete(value)`. Because only the first completion wins, whichever happens first, the real result or the timer, decides the outcome. If the real result arrives first, the timer is cancelled.

This has two practical consequences. First, the **timeout does not stop the underlying work**: in the example, each `slowQuote` supplier keeps sleeping for its full second on a pool thread after the future has already timed out. The future and the work are separate things, as the cancellation section explains. Second, dependent stages triggered by the timeout run on that single scheduler thread if they are not `Async`. A slow `thenApply` attached after `orTimeout` can therefore delay every other timeout in the JVM. Keep non-async callbacks after timeouts short, or use the `Async` variants with your own executor.

### Choosing between them

Use `completeOnTimeout` when a sensible default exists — an empty recommendations list, a cached price — and the caller does not need to know a timeout happened. Use `orTimeout` when a timeout is a real failure that should be logged, counted, or turned into an error response; pair it with `exceptionally` or `handle`. For an overall deadline across several calls, put the timeout on the combined future (`allOf(...).orTimeout(...)`), and put shorter per-call timeouts with fallbacks on the calls that are optional.

`CompletableFuture.delayedExecutor(delay, unit)` (Java 9) exposes the same mechanism for your own use: it returns an `Executor` that runs tasks after a delay, handy for simple retries with backoff.

## Common Pool vs Explicit Executor {#c3-cf-executors}

Every stage runs on some thread, and choosing that thread is one of the most consequential decisions in CompletableFuture code. There are three possibilities:

1. **Async methods without an executor** (`supplyAsync(s)`, `thenApplyAsync(f)`) use the **default async executor**, which is `ForkJoinPool.commonPool()`. If the common pool's parallelism is less than 2 — on a single-CPU container, for example — the JDK instead creates a new thread for each task.
2. **Async methods with an executor** (`supplyAsync(s, ex)`, `thenApplyAsync(f, ex)`) run on the executor you pass.
3. **Non-async methods** (`thenApply(f)`) run on the thread that completes the source future, or on the calling thread if the source is already complete.

```java title="Executors1.java"
import java.util.concurrent.*;

public class Executors1 {
    static String where() { return Thread.currentThread().getName(); }

    public static void main(String[] args) {
        System.out.println("default async: "
            + CompletableFuture.supplyAsync(Executors1::where).join());

        ExecutorService io = Executors.newFixedThreadPool(4, r -> new Thread(r, "io-pool"));
        System.out.println("explicit:      "
            + CompletableFuture.supplyAsync(Executors1::where, io).join());

        // A non-async stage on an already-completed future runs on the caller's thread
        System.out.println("thenApply on completed: "
            + CompletableFuture.completedFuture(1).thenApply(x -> where()).join());
        System.out.println("thenApplyAsync(io):     "
            + CompletableFuture.completedFuture(1).thenApplyAsync(x -> where(), io).join());
        io.shutdown();
    }
}
```

```output
default async: ForkJoinPool.commonPool-worker-1
explicit:      io-pool
thenApply on completed: main
thenApplyAsync(io):     io-pool
```

The worker number on the first line varies between runs. (Naming every thread in a pool `io-pool` is only to keep the output short; a real `ThreadFactory` would number them.)

### Why the common pool is a poor default for I/O

The common pool is shared by the whole JVM: parallel streams, other libraries, and every `supplyAsync` without an executor. Its size defaults to the number of available processors minus one (configurable with `-Djava.util.concurrent.ForkJoinPool.common.parallelism`). That size is right for CPU-bound work, where more threads than cores only adds switching. It is wrong for blocking I/O. On an 8-core machine the common pool has 7 workers; if seven requests each call `supplyAsync(() -> httpCall())` and the remote service takes two seconds, every common-pool worker is blocked for two seconds, and every parallel stream and async task in the application — including unrelated ones — queues behind them. The pool does not add threads for ordinary blocking calls; see [[c3-common-pool]] and [[c3-managed-blocker]] for how and when it compensates.

The rule that follows: **pass an explicit executor for anything that blocks** — HTTP calls, JDBC, file I/O, locks — and size and name that pool for its job ([[c3-pool-sizing]], [[c3-pool-isolation]]). Keeping separate pools per downstream dependency also stops one slow dependency from starving calls to the others (the bulkhead pattern). In Java 21, `Executors.newVirtualThreadPerTaskExecutor()` is often the simplest correct executor for blocking calls, because a blocked virtual thread does not hold a platform thread ([[c3-virtual-threads]]).

### Async or not for later stages

Should later stages use `thenApply` or `thenApplyAsync`? For cheap transformations, `thenApply` is better: no task submission, no queueing. But remember it runs on *whatever thread completed the source*. That might be an HTTP client's I/O thread, a timeout scheduler thread, or a request thread that happened to call `complete`. Running heavy work there steals that thread from its real job. Use `thenApplyAsync(f, executor)` when the function is expensive or blocking, or when you need to guarantee it does not run on the caller's thread. Using `...Async` everywhere is not "safer"; it only adds overhead to trivial steps.

> [!IMPORTANT] Never block inside a stage
> Calling `join()` or `get()` on another future inside a `thenApply` blocks whichever thread is running the stage. In a bounded pool this is the same starvation deadlock as nested `Future.get()`. Compose with `thenCompose` or `thenCombine` instead.

## ThreadLocal / Trace Context Propagation {#c3-cf-context}

Much backend infrastructure stores per-request information in **`ThreadLocal`** variables: the trace and span IDs used by distributed tracing, the logging framework's Mapped Diagnostic Context (MDC) that adds a request ID to every log line, Spring Security's `SecurityContextHolder`, and transaction state. This works in thread-per-request code because the whole request runs on one thread. CompletableFuture breaks that assumption: each async stage may run on a different pool thread, and **ThreadLocal values do not travel with the task**. The pool thread sees whatever its own ThreadLocal holds — usually nothing, or worse, a leftover value from a previous request that ran on that thread.

```java title="Context.java"
import java.util.concurrent.*;
import java.util.function.Supplier;

public class Context {
    static final ThreadLocal<String> TRACE_ID = new ThreadLocal<>();

    // Capture the caller's value now; install it on whichever thread runs the task.
    static <T> Supplier<T> withTrace(Supplier<T> task) {
        String captured = TRACE_ID.get();
        return () -> {
            String previous = TRACE_ID.get();
            TRACE_ID.set(captured);
            try {
                return task.get();
            } finally {
                if (previous == null) TRACE_ID.remove(); else TRACE_ID.set(previous);
            }
        };
    }

    public static void main(String[] args) {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        TRACE_ID.set("req-42");
        System.out.println("caller sees:   " + TRACE_ID.get());

        String lost = CompletableFuture.supplyAsync(() -> "" + TRACE_ID.get(), pool).join();
        System.out.println("plain async:   " + lost);

        String kept = CompletableFuture.supplyAsync(withTrace(() -> TRACE_ID.get()), pool)
                                       .join();
        System.out.println("wrapped async: " + kept);
        pool.shutdown();
    }
}
```

```output
caller sees:   req-42
plain async:   null
wrapped async: req-42
```

The wrapper follows the pattern every propagation library uses: **capture** the value on the submitting thread at the moment the task is created, **restore** it on the executing thread before running the task, and **clean up** afterwards in `finally`. The clean-up step is not optional. Pool threads are reused, so a value left behind leaks into the next unrelated task — log lines tagged with the wrong request ID, or, with security context, one user's identity visible to another user's task.

`InheritableThreadLocal` does not solve this. It copies values only when a thread is *created*, and pool threads are created once and reused for thousands of tasks, so they carry whatever was set when they were born.

### Doing it in real code

Wrapping every lambda by hand is error-prone, so production code wraps the **executor** instead: a decorator whose `execute(Runnable r)` captures context and submits a wrapped runnable. Then every `supplyAsync(s, contextExecutor)` and `thenApplyAsync(f, contextExecutor)` propagates automatically. Libraries provide these:

- **Micrometer Context Propagation** (`ContextSnapshot`, `ContextExecutorService.wrap(...)`) — used by Spring Boot 3 to carry Micrometer Tracing and MDC values.
- **OpenTelemetry** — `Context.taskWrapping(executor)` wraps an executor so the current span follows tasks; the OpenTelemetry Java agent can instrument common executors automatically.
- **Spring** — `TaskDecorator` on `ThreadPoolTaskExecutor` for MDC or security context; `DelegatingSecurityContextExecutor` for Spring Security.

Two gaps remain even with a wrapped executor. Non-async stages run on the completing thread, which may be an I/O thread from a client library that knows nothing about your context. And stages triggered by `orTimeout` run on the JDK's delay scheduler thread. Use `...Async(f, contextExecutor)` for any stage that logs or needs the context, or rely on an agent that instruments these paths.

Java 21 also previews `ScopedValue` ([[c3-scoped-vs-threadlocal]]), an immutable, bounded alternative to ThreadLocal that is inherited automatically by subtasks forked inside a structured-concurrency scope. It does not flow into arbitrary `CompletableFuture` executors, so for CompletableFuture chains, executor wrapping remains the standard approach.

## Cancellation Does Not Automatically Stop Work {#c3-cf-cancellation}

`CompletableFuture` implements `Future.cancel(boolean mayInterruptIfRunning)`, but it does something quite different from `FutureTask`. The Javadoc states that the `mayInterruptIfRunning` argument "has no effect" here, because a CompletableFuture is not tied to any thread: it is a box that some code will fill, and it has no idea which thread, if any, is computing the value. So `cf.cancel(true)` does exactly one thing: it **completes the future exceptionally with a `CancellationException`**, if it was not already complete.

```java title="CfCancel.java"
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class CfCancel {
    public static void main(String[] args) throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        CompletableFuture<String> cf = CompletableFuture.supplyAsync(() -> {
            try { Thread.sleep(500); } catch (InterruptedException e) {
                System.out.println("worker: interrupted");   // never printed
                return "interrupted";
            }
            System.out.println("worker: still finished its work");
            return "result nobody will see";
        }, pool);
        CompletableFuture<String> next = cf.thenApply(s -> s + " -> next stage");

        Thread.sleep(100);
        System.out.println("cancel(true) returned " + cf.cancel(true));
        System.out.println("cf cancelled? " + cf.isCancelled());
        try {
            next.join();
        } catch (CompletionException e) {
            System.out.println("dependent failed with " + e.getCause().getClass().getSimpleName());
        }
        pool.shutdown();
        pool.awaitTermination(2, TimeUnit.SECONDS);

        // Cooperative cancellation: the task checks a flag the caller controls.
        AtomicBoolean stop = new AtomicBoolean();
        ExecutorService pool2 = Executors.newSingleThreadExecutor();
        CompletableFuture<Integer> work = CompletableFuture.supplyAsync(() -> {
            int chunks = 0;
            while (!stop.get() && chunks < 1_000) {
                try { Thread.sleep(10); } catch (InterruptedException e) { break; }
                chunks++;
            }
            return chunks;
        }, pool2);
        Thread.sleep(100);
        stop.set(true);
        System.out.println("cooperative task stopped early: " + (work.join() < 1_000));
        pool2.shutdown();
    }
}
```

```output
cancel(true) returned true
cf cancelled? true
dependent failed with CancellationException
worker: still finished its work
cooperative task stopped early: true
```

Even with `true`, the sleeping supplier was **not interrupted**: "worker: interrupted" never appears, and the supplier ran for its full 500 ms. The future was cancelled, dependents failed with `CancellationException` (wrapped in `CompletionException` when joined), and the eventual return value was thrown away because the future was already complete. In a real service that means the HTTP call, the database query or the CPU work behind a cancelled future keeps consuming resources.

### Which direction cancellation travels

Cancellation propagates **downstream** only. Cancelling `cf` fails `next`, because `next` depends on `cf`. Cancelling `next` does **not** cancel `cf`: `next` simply completes with `CancellationException`, and `cf` and its supplier carry on. So cancelling the final future of a long chain cancels nothing upstream. The same is true of timeouts — `orTimeout` on the last stage fails that stage but leaves all the work before it running.

### Stopping the work for real

If stopping matters, you have to connect the future to the work yourself:

- **A cancellation flag** checked by the task, as in the second half of the example. The caller sets it on cancel or timeout. This is the most portable approach.
- **Keep the underlying `Future`.** Submit the work with `executor.submit(...)` to get a `FutureTask`, complete a CompletableFuture from it, and when the CompletableFuture is cancelled, call `futureTask.cancel(true)`, which really does interrupt. A `whenComplete` on the CompletableFuture can do the forwarding: `cf.whenComplete((v, ex) -> { if (cf.isCancelled()) task.cancel(true); })`.
- **Use APIs that support cancellation.** `java.net.http.HttpClient` (Java 16+) documents that cancelling the future returned by `sendAsync` may abort the exchange; JDBC has `Statement.cancel()`; many drivers accept a timeout.
- **Structured concurrency** (preview in Java 21) shuts down the scope's subtasks by interrupting their threads when the scope ends or fails, which addresses this problem by design.

> [!INTERVIEW] A good one-sentence answer
> "Cancelling a CompletableFuture only completes it with `CancellationException` and fails its dependents; it never interrupts the code computing the value, so stopping the work needs a flag, the underlying `Future`, or an API with its own cancellation."

## Worked example: a product page with fan-out, fallback and deadline

This puts the pieces together. The page needs a profile, then recommendations (which need the profile), and in parallel a banner. Recommendations fall back to an empty list on failure; the whole page has a deadline with a fallback.

```java title="ProductPage.java"
import java.util.List;
import java.util.concurrent.*;

public class ProductPage {
    static final ExecutorService IO = Executors.newFixedThreadPool(8);

    static <T> CompletableFuture<T> call(String name, long ms, T value) {
        return CompletableFuture.supplyAsync(() -> {
            try { Thread.sleep(ms); } catch (InterruptedException e) {
                throw new CompletionException(e);
            }
            if (value == null) throw new IllegalStateException(name + " failed");
            return value;
        }, IO);
    }

    static CompletableFuture<String> render() {
        CompletableFuture<String> profile = call("profile", 100, "Ada");
        CompletableFuture<List<String>> recs = profile
            .thenCompose(p -> call("recs", 150, (List<String>) null))   // fails
            .exceptionally(ex -> List.of());                            // per-call fallback
        CompletableFuture<String> banner = call("banner", 120, "Winter sale");

        return profile
            .thenCombine(recs, (p, r) -> p + " | recs=" + r)
            .thenCombine(banner, (s, b) -> s + " | " + b)
            .completeOnTimeout("static fallback page", 800, TimeUnit.MILLISECONDS)
            .whenComplete((page, ex) ->
                System.out.println(ex == null ? "rendered" : "error: " + ex));
    }

    public static void main(String[] args) {
        System.out.println(render().join());
        IO.shutdown();
    }
}
```

```output
rendered
Ada | recs=[] | Winter sale
```

Trace it. `profile` and `banner` start at once on the I/O pool. Recommendations start when the profile arrives (about 100 ms) because they need it — `thenCompose`. They fail at about 250 ms; the `exceptionally` directly on that call replaces the failure with an empty list, so the page still renders. The two `thenCombine`s wait for all three pieces, and the page is ready at about 250 ms, well within the 800 ms deadline. `whenComplete` logs the outcome without changing it. Had any piece taken longer than 800 ms, `completeOnTimeout` would have delivered the static page — and, as the cancellation section explains, the slow call would still have been running in the background.

## In real systems

- **Service aggregation.** Backend-for-frontend services fan out to many microservices with `supplyAsync(..., ioExecutor)`, combine with `thenCombine`/`allOf`, and add per-call `completeOnTimeout` fallbacks so that one optional dependency cannot take the page down.
- **Async HTTP and drivers.** `HttpClient.sendAsync` returns a `CompletableFuture<HttpResponse<T>>`; reactive and async database drivers often expose `CompletionStage`. Adapting them is a `thenCompose` away.
- **Spring.** `@Async` methods can return `CompletableFuture<T>`; Spring MVC controllers can return `CompletableFuture<T>` to free the servlet thread while waiting. Configure the `@Async` executor explicitly and add a `TaskDecorator` for MDC and tracing.
- **Observability.** Production chains end in `whenComplete` for latency and error metrics, and run on context-propagating executors so logs and traces from every stage carry the request ID ([[c3-structured-observability]]).

## Trade-offs and alternatives

CompletableFuture's strength is non-blocking composition with explicit, typed error paths, in the standard library. Its costs are real too. Stack traces from a failing stage show the pool thread's frames, not the code that built the chain, so debugging needs good logging. The API is large and easy to misuse (`thenApply` vs `thenCompose`, wrapped exceptions, the common pool). It has no backpressure: a producer can create futures faster than they can be completed, and memory grows. And cancellation does not reach the work.

| Alternative | When it is better |
|---|---|
| Plain `Future` / `invokeAll` | One-shot background tasks with a blocking wait are fine ([[c3-futures]]) |
| Virtual threads + blocking code (Java 21) | Sequential-looking code with `get()` or plain calls, cheap blocking, ordinary stack traces |
| Structured concurrency (preview in 21) | Fan-out where subtasks must be cancelled together and errors handled as a unit |
| Reactive streams (Reactor, RxJava) | Streams of many values, with backpressure and operators for time and retries |

With virtual threads available, many teams now write straightforward blocking code for request handling and keep CompletableFuture for libraries that already return one, or for genuinely graph-shaped workflows.

## Common mistakes

- **`thenApply` with an async function.** Produces `CompletableFuture<CompletableFuture<T>>` and handlers that do not cover the inner call. Use `thenCompose`.
- **Accidental sequencing.** Writing `a.thenCompose(x -> b())` when `b` does not need `x`. Start `b` up front and use `thenCombine`.
- **Blocking I/O on the common pool.** Starves parallel streams and every other default async task. Pass an explicit executor.
- **`join()` inside a stage.** Blocks a pool thread and can deadlock a bounded pool. Compose instead.
- **No terminal error handling.** Exceptions in unobserved chains vanish. End fire-and-forget chains with `whenComplete` or `exceptionally` that logs.
- **Not unwrapping `CompletionException`.** `ex instanceof TimeoutException` fails when the exception is wrapped. Unwrap before testing.
- **Expecting `cancel(true)` or a timeout to stop the work.** It only completes the future. Wire up a flag or the underlying task.
- **Assuming `anyOf` returns the first success, or that `allOf` fails fast.** `anyOf` returns the first completion, failure included; `allOf` waits for every input.
- **Losing trace context.** Async stages run without the caller's ThreadLocals. Use a context-propagating executor.

## Interview perspective

**"CompletableFuture vs Future?"** Future can only be polled or blocked on; CompletableFuture can be completed explicitly and composed with callbacks that run on completion. Mention `CompletionStage` and that `join()` throws unchecked `CompletionException`.

**"thenApply vs thenCompose?"** Map vs flatMap: `thenCompose` is for functions returning a future and avoids nesting. A strong answer adds that only `thenCompose` makes the result wait for the inner call, so timeouts and handlers cover it.

**"How do you combine two independent calls?"** Start both, then `thenCombine`. For N calls, `allOf` and then join each. Follow-up: "What if one fails?" — `allOf` fails but waits for all; use per-call `exceptionally` for partial results.

**"Which thread runs `thenApply`?"** The completing thread, or the caller if already complete. `Async` variants use the given executor or the common pool. Good candidates explain why blocking I/O on the common pool is harmful.

**"How would you add a timeout?"** `orTimeout` or `completeOnTimeout` (Java 9+), noting that the underlying work keeps running.

**"Why are logs missing the request ID in async code?"** ThreadLocal/MDC is per thread; propagate by capturing and restoring around each task, usually via an executor wrapper or a tracing library.

## Practice

1. Write `firstSuccessful(List<CompletableFuture<T>>)` that completes with the first successful value and fails only if every input fails. Test it with one fast failure and one slower success.
2. Take the `ProductPage` example and make the banner call take two seconds. Add a 300 ms `completeOnTimeout` fallback to the banner only, and confirm the page still renders quickly. Then print, from inside the banner supplier, when it finishes, to see that the work continued.
3. Build an `Executor` wrapper that propagates an MDC-like `ThreadLocal<String>` and use it for every async stage of a three-step chain. Verify each stage sees the value and that the pool thread's value is cleared afterwards.
4. Demonstrate common-pool starvation: run 20 `supplyAsync(() -> sleep(1000))` tasks without an executor, then time a parallel-stream sum started immediately after. Repeat with an explicit executor and compare.

```quiz
Q: `getUser(id)` returns `CompletableFuture<User>` and `getOrders(User u)` returns `CompletableFuture<List<Order>>`. What is the type of `getUser(id).thenApply(u -> getOrders(u))`?
- [ ] `CompletableFuture<List<Order>>`
- [x] `CompletableFuture<CompletableFuture<List<Order>>>`
- [ ] `List<Order>`
- [ ] It does not compile
> `thenApply` wraps whatever the function returns, and this function returns a future, so the result is a future of a future. `thenCompose` is the method that flattens it into `CompletableFuture<List<Order>>`. It compiles fine, which is why the mistake is common.
```

```quiz
Q: A `thenApply` callback (not `thenApplyAsync`) is attached to a future that is still running on an executor. Which thread runs the callback?
- [ ] Always a `ForkJoinPool.commonPool()` worker
- [ ] Always the thread that called `thenApply`
- [x] The thread that completes the source future, typically the executor thread that ran the supplier
- [ ] A new thread created for the callback
> Non-async stages are pushed onto the source's stack of dependents and run by whoever completes the source. Only if the source was already complete when `thenApply` was called does the callback run immediately on the calling thread. The common pool is used only by `Async` methods without an explicit executor.
```

```quiz
Q: You call `cf.cancel(true)` on a CompletableFuture whose supplier is sleeping on a pool thread. What happens to the supplier?
- [ ] It is interrupted and throws `InterruptedException`
- [x] It keeps running; the future is completed with `CancellationException` and its result will be discarded
- [ ] The pool thread is terminated
- [ ] `cancel` returns `false` because `CompletableFuture` cannot be cancelled
> For CompletableFuture, `mayInterruptIfRunning` has no effect: the future has no link to the thread doing the work. Cancellation only completes the future exceptionally, which fails dependent stages. Stopping the work needs a flag, the underlying `FutureTask`, or an API with its own cancellation.
```

```quiz
Q: Three futures are passed to `CompletableFuture.allOf`. The first fails after 50 ms; the others succeed after 1 s. When does the `allOf` future complete, and how?
- [ ] After 50 ms, exceptionally
- [x] After about 1 s, exceptionally with the failure
- [ ] After about 1 s, normally, because two of three succeeded
- [ ] Never, because one input failed
> `allOf` completes only when all inputs have completed, and it completes exceptionally if any input failed. It does not fail fast, so the caller waits for the slowest input. Fail-fast behaviour needs a custom combinator or structured concurrency.
```

## Quick revision {#quick-revision}

- `CompletableFuture<T>` = `Future` + `CompletionStage`; completable by anyone (`complete`, `completeExceptionally`); first completion wins.
- Factories: `supplyAsync`, `runAsync`, `completedFuture`, `failedFuture` (9+), `new` + `complete`.
- `join()` throws unchecked `CompletionException`; `get()` throws checked `ExecutionException`.
- Dependents are stored on the source and fired by the completing thread.
- `thenApply` = map (plain value); `thenCompose` = flatMap (function returns a future); `thenAccept`, `thenRun` for side effects.
- Success-only stages are skipped on failure; the exception propagates down the chain.
- `thenCombine` = two independent futures; `allOf` → `Void`, waits for all, fails if any fail (not fail-fast); `anyOf` → `Object`, first completion including failures.
- `exceptionally` = recover on failure; `handle` = always, can transform; `whenComplete` = observe only; `exceptionallyCompose` (12+).
- Handlers often receive `CompletionException`; unwrap `getCause()`.
- `orTimeout` → `TimeoutException`; `completeOnTimeout` → fallback value (both Java 9+, same future returned); timer thread is shared; work keeps running.
- Default async executor = `ForkJoinPool.commonPool()` (parallelism = CPUs − 1); new thread per task if parallelism < 2.
- Non-async stage: completing thread or caller. Pass explicit executors for blocking I/O; virtual-thread executor works well in Java 21.
- ThreadLocal/MDC/trace context do not cross async boundaries: capture → restore → clean up, via executor wrappers (Micrometer, OpenTelemetry, Spring `TaskDecorator`).
- `cancel(mayInterrupt)` ignores the flag; it only completes with `CancellationException`; propagates downstream only; never stops the work.

## Key takeaways {#key-takeaways}

- CompletableFuture turns "wait, then do the next thing" into "when ready, do the next thing", so threads are not blocked between steps.
- Use `thenCompose` when the next step is asynchronous and `thenCombine`/`allOf` when steps are independent; the wrong choice nests types or serialises parallel work.
- Exceptions are stored and propagate down the chain; put `exceptionally` or `handle` where you can produce a fallback and always observe the end of every chain.
- Timeouts and cancellation complete the future, not the work — stopping the computation is your job.
- Know which thread runs each stage: give blocking work its own executor and keep the common pool for short CPU tasks.
- Request context lives in ThreadLocals and must be explicitly carried to every thread that runs a stage.
