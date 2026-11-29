---
summary: Structured concurrency makes concurrent subtasks behave like a block of code — they start inside a scope, finish before the scope closes, and fail or cancel together. You will learn the JDK 26 preview `StructuredTaskScope` API, how joiners decide success and failure, and why the resulting task tree makes concurrent code easier to reason about and to debug.
difficulty: advanced
minutes: 60
objectives:
  - Explain the problems of unstructured concurrency (leaked threads, lost cancellation, orphaned failures) that structured concurrency removes
  - Implement fan-out/fan-in with `StructuredTaskScope.open`, `fork` and `join` in JDK 26 with preview features enabled
  - Choose the right joiner for a policy such as all-must-succeed, first-success-wins or collect-everything
  - Trace how a failure or timeout in one subtask cancels its siblings and propagates to the parent
  - Compare the JDK 21–24 preview API with the JDK 25–26 redesign and read a structured thread dump
---

## Introduction

A typical backend request handler needs several pieces of data at once: the user's profile, their recent orders and a recommendation list, each from a different service. Fetching them one after another wastes time — if each call takes 100 ms, the handler takes 300 ms when it could take 100. So you run them concurrently.

The usual way to do that in Java is to submit tasks to an `ExecutorService` and wait on the `Future`s. It works on the happy path. The trouble appears when something goes wrong. If the orders call fails after 10 ms, the profile and recommendation calls keep running for their full duration, consuming threads and connections for a result nobody will use. If the handler thread itself is interrupted (the client disconnected), the subtasks do not find out. If a subtask hangs, nothing ties it to the request that started it; in a thread dump it is one more anonymous pool thread. The subtasks have **escaped** the method that created them.

**Structured concurrency** is the principle that concurrent subtasks should obey the same nesting rules as ordinary code: a subtask starts inside a lexical block, and it is guaranteed to have finished when control leaves that block. Failures and cancellation then flow along that nesting, exactly as exceptions flow out of nested method calls. Java implements the idea with `java.util.concurrent.StructuredTaskScope`, designed alongside [[c3-virtual-threads]] so that "one thread per subtask" is cheap enough to be the default.

The API is a **preview feature**: in JDK 26 it is in its sixth preview (JEP 525), and you must compile and run with `--enable-preview`. The ideas are stable; some method names have changed between releases, which this lesson covers in [[c3-preview-api|its own section]]. The in-browser runner on this site uses OpenJDK 21, whose preview API is the older shape, so the JDK 26 programs here will not compile there — the outputs shown were produced on OpenJDK 26.0.1.

## Before you start

- **Threads and interruption** — what `Thread.interrupt()` does and why blocking calls throw `InterruptedException`. See [[c3-interruption]].
- **Futures and executors** — `submit`, `Future.get`, and why cancelling a future is cooperative. See [[c3-futures]] and [[c3-future-cancellation]].
- **Virtual threads** — cheap threads that make one-thread-per-subtask practical. See [[c3-virtual-threads]].
- **try-with-resources** — `AutoCloseable` and the guarantee that `close()` runs when the block exits.

## The intuition

Consider plain sequential code:

```java
Profile p = fetchProfile(id);
List<Order> o = fetchOrders(id);
```

Three properties are so natural you never think about them. When `fetchOrders` returns, all of its work is done — it cannot keep running behind your back. If it throws, the exception arrives at the caller, who decides what to do. And a stack trace shows the chain: `handle` called `fetchOrders` called `httpGet`.

Unstructured concurrency throws all three away. `executor.submit(...)` returns immediately, and the submitted work has no relationship to the code that submitted it besides a `Future` the caller may or may not look at. Structured concurrency restores the three properties for concurrent code:

| Property of sequential code | Structured concurrency equivalent |
|---|---|
| A call finishes before the next line runs | All subtasks finish before the scope's block exits |
| Exceptions propagate to the caller | Subtask failures propagate to the scope owner at `join()` |
| The call stack shows who called whom | Thread dumps show which scope owns which threads |

A helpful picture is a **manager with a team on a deadline**. The manager hands out tasks, waits at one meeting point for the results, and does not leave the office while anyone is still working. If one person reports a blocking failure, the manager tells everyone else to stop. The analogy stops working at one point: in Java "telling them to stop" is interruption, which is cooperative — a subtask that ignores interrupts keeps running, and the scope waits for it.

## StructuredTaskScope {#c3-task-scope}

`StructuredTaskScope` is the class that makes a block of code the owner of a group of concurrent subtasks. You open a scope, **fork** subtasks into it, **join** to wait for them, and close it — normally with try-with-resources so closing cannot be forgotten. Every subtask runs in its own new thread (a virtual thread by default), and the scope guarantees that none of them outlive it.

Here is the profile-and-orders example in JDK 26:

```java title="Checkout.java"
import java.util.concurrent.StructuredTaskScope;
import java.util.concurrent.StructuredTaskScope.Subtask;

public class Checkout {
    static String user() throws InterruptedException {
        Thread.sleep(100);              // stands in for a remote call
        return "alice";
    }

    static int orders() throws InterruptedException {
        Thread.sleep(200);
        return 3;
    }

    public static void main(String[] args) throws InterruptedException {
        try (var scope = StructuredTaskScope.open()) {
            Subtask<String> u = scope.fork(Checkout::user);
            Subtask<Integer> o = scope.fork(Checkout::orders);
            scope.join();               // waits for both; throws if either failed
            System.out.println(u.get() + " has " + o.get() + " orders");
        }
    }
}
```

```output
alice has 3 orders
```

Compile and run it with `javac --release 26 --enable-preview Checkout.java` and `java --enable-preview Checkout`. Walking through it:

1. `StructuredTaskScope.open()` creates a scope with the default policy: **all subtasks must succeed**. The thread that opens the scope is its **owner**; only the owner may fork, join and close.
2. `fork` takes a `Callable` (or a `Runnable`), starts it in a new virtual thread and returns a `Subtask` handle immediately. Both calls are now running concurrently, so the whole block takes about 200 ms, not 300.
3. `join()` blocks the owner until the policy is satisfied: here, until both subtasks have completed, or one has failed.
4. After `join()` returns normally, `Subtask.get()` returns each result. Calling `get()` *before* `join()` throws `IllegalStateException` — the API forces you to wait before you read, which removes a whole class of "read the result before it is ready" bugs.
5. Leaving the `try` block calls `close()`, which cancels any subtasks still running and **waits for their threads to terminate**. After `close()` returns, no thread forked in this scope exists.

A `Subtask` is deliberately not a `Future`. It has `state()` (`UNAVAILABLE`, `SUCCESS` or `FAILED`), `get()` for a successful result and `exception()` for a failure, and nothing else — no `cancel`, no blocking `get` with a timeout. Waiting and cancelling are decisions for the scope as a whole, not for individual subtasks.

### The rules the scope enforces

The scope checks its structure at run time, and violations throw exceptions instead of silently misbehaving:

- **Only the owner thread** may call `fork`, `join` or `close`. Calling `fork` from another thread throws `WrongThreadException`.
- `join()` must be called before `close()`. Closing a scope whose owner forked subtasks but never joined throws `IllegalStateException` (after cancelling and waiting, so threads still do not leak).
- Scopes **nest**. A subtask may open its own scope, but scopes must close in the reverse order they were opened. Closing out of order — possible only if you avoid try-with-resources — throws `StructureViolationException`.

These rules are what turn a convention ("always wait for your subtasks") into a guarantee you can rely on when reading someone else's code.

## Parent–child task trees {#c3-task-tree}

A **task tree** is the parent–child relationship that structured concurrency creates between a scope's owner thread and the subtasks it forks. Because every subtask belongs to exactly one scope, and every scope belongs to exactly one owner thread, the threads of a program form a tree — the same shape as the call tree of a sequential program.

Suppose a request handler opens a scope and forks two subtasks, and the second subtask opens its own scope to query two shards in parallel:

```mermaid title="Task tree for one request"
flowchart TD
    H["handler thread (owner of scope 'request')"]
    H --> U["subtask: fetchUser"]
    H --> S["subtask: search (owner of scope 'shards')"]
    S --> A["subtask: shard A"]
    S --> B["subtask: shard B"]
```

Three practical consequences follow from the tree.

**Lifetimes nest.** The shard subtasks cannot outlive the `search` subtask, because `search` cannot leave its scope until they finish. `search` in turn cannot outlive the handler's scope. So when the handler returns, every thread in the tree is gone. Contrast this with a thread pool, where a submitted task can run long after the method that submitted it has returned, and nothing records that the two were ever related.

**Cancellation flows down.** If the handler's scope is cancelled — because `fetchUser` failed, or because a timeout expired — the scope interrupts its subtask threads. The `search` thread is interrupted while blocked in its own `join()`, which throws `InterruptedException`; leaving its try-with-resources block closes the `shards` scope, which interrupts shard A and B and waits for them. One cancellation at the root reaches every leaf, without the code passing any cancellation token around.

**Failures flow up.** A shard failure is reported to the `search` subtask's `join()`; if `search` lets it propagate, `search` fails, and the handler's `join()` sees that failure. Errors travel up the tree the way exceptions travel up a call stack.

The tree also carries **inherited context**. [[c3-scoped-values|Scoped values]] bound by the handler before opening its scope are visible in every subtask, grandchild included, because the scope captures the bindings at `open()` and the forked threads inherit them. This is covered in [[c3-scoped-inheritance]].

There is one honest limit: the tree is only as structured as your code. A subtask that submits work to a separate `ExecutorService` creates threads outside the tree, and those threads get none of these guarantees. The benefit comes from using scopes all the way down.

## Failure, cancellation and join policies {#c3-failure-cancellation}

The core job of a scope is to decide, while subtasks complete, whether the work as a whole has **succeeded**, **failed**, or can **stop early** — and to cancel the remaining subtasks as soon as the outcome is known. That decision is the scope's **join policy**. This section explains what failure and cancellation mean mechanically; the next section shows the joiners that implement different policies.

### What happens when a subtask fails

With the default policy of `open()`, the first subtask to throw an exception causes three things, in order:

1. The scope is **cancelled**: no new subtasks may start (a later `fork` returns a subtask that never runs), and every unfinished subtask thread is **interrupted**.
2. The owner's `join()` wakes up and throws `StructuredTaskScope.FailedException`, whose cause is the subtask's exception.
3. Closing the scope waits for the interrupted threads to actually finish.

```java title="FailFast.java"
import java.util.concurrent.StructuredTaskScope;

public class FailFast {
    static int slow(String name) throws InterruptedException {
        try {
            Thread.sleep(2000);
            return 1;
        } catch (InterruptedException e) {
            System.out.println(name + " cancelled");
            throw e;                 // honour the interrupt: stop working
        }
    }

    static int failing() throws InterruptedException {
        Thread.sleep(50);
        throw new IllegalStateException("inventory down");
    }

    public static void main(String[] args) throws InterruptedException {
        try (var scope = StructuredTaskScope.open()) {
            scope.fork(() -> slow("orders"));
            scope.fork(FailFast::failing);
            scope.join();
        } catch (StructuredTaskScope.FailedException e) {
            System.out.println("failed: " + e.getCause());
        }
    }
}
```

```output
orders cancelled
failed: java.lang.IllegalStateException: inventory down
```

The program finishes after about 50 ms, not 2 seconds. The sequence is worth tracing on a timeline:

| Time | `orders` thread | `failing` thread | Owner thread |
|---|---|---|---|
| 0 ms | starts, sleeps | starts, sleeps | blocked in `join()` |
| 50 ms | sleeping | throws `IllegalStateException` | — |
| 50 ms | interrupted by scope; prints "cancelled" | done | `join()` throws `FailedException` |
| ~50 ms | done | — | `close()` returns; catch block prints |

The "orders cancelled" line is printed before the "failed" line because `close()` waits for the cancelled thread, and the catch block runs only after `close()`. That ordering is guaranteed, not timing luck.

### Cancellation is cooperative

Cancellation in a scope is **interruption**. Blocking JDK methods — `Thread.sleep`, `BlockingQueue.take`, socket reads on virtual threads, `Future.get` — respond by throwing `InterruptedException`. Code that never blocks and never checks `Thread.currentThread().isInterrupted()` will not stop, and `close()` will wait for it to finish naturally. Two consequences:

- A CPU-bound loop inside a subtask should check the interrupt flag periodically.
- Never swallow `InterruptedException` in a subtask (`catch (InterruptedException e) {}`). It hides the cancellation request and makes the scope wait for work that should have stopped.

### Cancellation from outside: interruption and timeouts

Two other events cancel a scope. If the **owner thread is interrupted** while waiting in `join()`, the scope is cancelled and `join()` throws `InterruptedException` — so cancelling a request handler automatically cancels its whole subtree. And a scope can have a **timeout**, configured when it is opened:

```java
try (var scope = StructuredTaskScope.open(Joiner.<Integer>awaitAll(),
        cf -> cf.withTimeout(Duration.ofMillis(100)))) {
    scope.fork(() -> slowReport());
    scope.join();
} catch (StructuredTaskScope.TimeoutException e) {
    System.out.println("timed out");
}
```

When the deadline passes before `join()` completes, the scope is cancelled (unfinished subtasks are interrupted) and `join()` throws `StructuredTaskScope.TimeoutException`. The deadline covers the whole group, which is what a request budget means — "the page must render in 100 ms" — rather than a separate timeout per call that can add up to far more. In JDK 26 a custom joiner can override `Joiner.onTimeout()` to return a partial result instead of throwing.

> [!IMPORTANT] join() is the only place outcomes arrive
> Subtask exceptions never vanish and never escape on their own: they are delivered through the owner's `join()`. That is why the owner must call `join()` before `close()`, and why there is no way to "fire and forget" a subtask.

## Joiners and fan-out/fan-in {#c3-joiners}

**Fan-out/fan-in** is the pattern of starting several independent subtasks at once (fan-out) and then combining their outcomes into one result (fan-in). In `StructuredTaskScope`, a **joiner** — an object implementing `StructuredTaskScope.Joiner<T, R>` — is the fan-in rule: it watches each subtask complete, decides whether the scope should be cancelled early, and produces the value that `join()` returns. You pass it to `StructuredTaskScope.open(joiner)`.

JDK 26 ships five joiners as static factory methods on `Joiner`:

| Factory | Policy | `join()` returns | Cancels early when |
|---|---|---|---|
| `awaitAllSuccessfulOrThrow()` | All must succeed (the default of `open()`) | `null` (type `Void`); read each `Subtask` | Any subtask fails |
| `allSuccessfulOrThrow()` | All must succeed, results collected | `List<T>` in fork order | Any subtask fails |
| `anySuccessfulOrThrow()` | First success wins | The winning result `T` | Any subtask succeeds |
| `awaitAll()` | Wait for everything, judge later | `null`; inspect each `Subtask` | Never |
| `allUntil(predicate)` | Wait until a condition holds | `List<Subtask<T>>` of all forked subtasks | The predicate returns true for a completed subtask |

The failure-based joiners make `join()` throw `FailedException`; `anySuccessfulOrThrow` throws it only if *every* subtask failed.

### Homogeneous fan-out: collect all results

When all subtasks return the same type, `allSuccessfulOrThrow` saves you holding the `Subtask` handles:

```java title="Squares.java"
import java.util.List;
import java.util.concurrent.StructuredTaskScope;
import java.util.concurrent.StructuredTaskScope.Joiner;

public class Squares {
    public static void main(String[] args) throws InterruptedException {
        try (var scope = StructuredTaskScope.open(Joiner.<Integer>allSuccessfulOrThrow())) {
            for (int i = 1; i <= 3; i++) {
                int n = i;
                scope.fork(() -> n * n);
            }
            List<Integer> results = scope.join();
            System.out.println("squares: " + results);
        }
    }
}
```

```output
squares: [1, 4, 9]
```

The list is in the order the subtasks were **forked**, not the order they finished, so results line up with inputs even when later subtasks finish first.

### Racing replicas: first success wins

A **hedged request** sends the same query to several replicas and takes whichever answers first:

```java
try (var scope = StructuredTaskScope.open(Joiner.<String>anySuccessfulOrThrow())) {
    scope.fork(() -> { Thread.sleep(300); return "mirror-A"; });
    scope.fork(() -> { Thread.sleep(100); return "mirror-B"; });
    System.out.println("winner: " + scope.join());
}
```

```output
winner: mirror-B
```

As soon as mirror-B succeeds, the joiner cancels the scope, mirror-A is interrupted, and `join()` returns `"mirror-B"`. A failure from one replica is ignored as long as another succeeds.

### Collecting everything, including failures

Sometimes partial results are acceptable — a dashboard should show the widgets that loaded and mark the rest as unavailable. `awaitAll()` never cancels and never throws for subtask failures, so you inspect each subtask:

```java
try (var scope = StructuredTaskScope.open(Joiner.<Integer>awaitAll())) {
    Subtask<Integer> a = scope.fork(() -> 7);
    Subtask<Integer> b = scope.fork(() -> { throw new IllegalStateException("inventory down"); });
    scope.join();
    System.out.println(a.state() + " " + b.state() + " " + b.exception().getMessage());
}
```

```output
SUCCESS FAILED inventory down
```

### Writing your own joiner

A custom joiner implements `onComplete(Subtask)` — called in the subtask's thread as it finishes, returning `true` to cancel the scope — and `result()`, called by the owner in `join()`. For example, a "quorum" joiner that succeeds once two of three replicas agree would count successes in `onComplete` and return `true` at the second. Because `onComplete` runs concurrently in different subtask threads, a joiner's state must be thread-safe (an `AtomicInteger` or a concurrent collection). `onFork` is also available, and `onTimeout` (new in JDK 26) lets a joiner turn a timeout into a result.

> [!TIP] Choosing a joiner
> Ask what the caller needs when one subtask fails. "Nothing useful" means `awaitAllSuccessfulOrThrow` or `allSuccessfulOrThrow`. "Any one answer" means `anySuccessfulOrThrow`. "Whatever we got" means `awaitAll` or `allUntil`.

## JDK 26 preview status and API evolution {#c3-preview-api}

`StructuredTaskScope` is a **preview API**: a complete, specified feature shipped in the JDK so developers can try it and give feedback before it becomes permanent. Preview APIs are disabled unless you opt in, and they may change or be removed in the next release. For this API, that has meant real changes — code written for JDK 21 does not compile on JDK 26.

### Enabling preview features

Preview features are tied to one exact release. You compile with the release number and the flag, and run with the flag:

```bash
javac --release 26 --enable-preview Checkout.java
java --enable-preview Checkout
```

A class compiled with preview features on JDK 26 will refuse to load on JDK 27; it must be recompiled. Build tools need the same flags (the compiler's `--enable-preview` argument and the test runner's JVM argument). Running a single source file works too: `java --enable-preview --source 26 Checkout.java`.

### How the API changed

| Release | Status | Shape |
|---|---|---|
| JDK 19, 20 | Incubator (JEPs 428, 437) | `jdk.incubator.concurrent`; `fork` returned `Future` |
| JDK 21–24 | Preview (JEPs 453, 462, 480, 499) | `new StructuredTaskScope.ShutdownOnFailure()` / `ShutdownOnSuccess`; `fork` returns `Subtask` |
| JDK 25 | Fifth preview (JEP 505) | Redesign: `StructuredTaskScope.open(...)` with `Joiner` policies; `join()` throws on failure |
| JDK 26 | Sixth preview (JEP 525) | Refinements: `anySuccessfulResultOrThrow` renamed `anySuccessfulOrThrow`; `allSuccessfulOrThrow` returns a `List` of results; `Joiner.onTimeout()` added |

For comparison, the same fail-fast pattern in the JDK 21 preview looked like this:

```java
// JDK 21-24 preview API (does not compile on JDK 25+)
try (var scope = new StructuredTaskScope.ShutdownOnFailure()) {
    Subtask<String> u = scope.fork(() -> user());
    Subtask<Integer> o = scope.fork(() -> orders());
    scope.join().throwIfFailed();   // join waits; throwIfFailed rethrows as ExecutionException
    System.out.println(u.get() + " " + o.get());
}
```

The redesign moved policy out of subclasses and into joiners, made the scope constructible only through `open` (so the structure checks always apply), and made `join()` itself throw, so forgetting `throwIfFailed()` is no longer possible.

### Should you use it in production?

That is a team decision. Preview means the API is fully supported in that release but tied to it: upgrading the JDK may require code changes, and every build and runtime must pass `--enable-preview`. Many teams wrap scope usage in a small internal helper so that an API change touches one file. The concepts — owned subtasks, joined before exit, cancellation on failure — are stable and worth learning now; they also appear in Kotlin coroutines (`coroutineScope`), Swift's task groups and Python's `asyncio.TaskGroup` (Python 3.11+).

## Structured thread dumps {#c3-structured-observability}

A **structured thread dump** is a thread dump that groups threads by the scope that owns them, so you can see the task tree of a running program rather than a flat list of threads. It answers the question that unstructured code makes hard: "this thread is stuck — which request started it, and who is waiting for it?"

The classic `jstack` format lists platform threads and does not show the relationships. Since JDK 21, `jcmd` can write a JSON dump that includes virtual threads and **thread containers**:

```bash
jcmd <pid> Thread.dump_to_file -format=json /app/threads.json
```

Each `StructuredTaskScope` is a thread container. Its entry records its name, its **parent** container, its **owner** (the thread id of the thread that opened it) and the threads it contains. Giving a scope a name makes it easy to find:

```java
try (var scope = StructuredTaskScope.open(Joiner.<String>awaitAll(),
        cf -> cf.withName("checkout"))) {
    scope.fork(() -> { Thread.sleep(4000); return "x"; });
    scope.fork(() -> { Thread.sleep(4000); return "y"; });
    scope.join();
}
```

Dumping this program while it sleeps and printing the non-empty containers gives (trimmed; identity hash codes vary per run):

```output
<root> | parent: None | owner: None | threads: [('3', 'main'), ('15', 'Reference Handler'), ...]
ForkJoinPool-1/... | parent: <root> | owner: None | threads: [('28', 'ForkJoinPool-1-worker-1'), ...]
checkout/...ThreadFlock$ThreadContainerImpl@566f5cf3 | parent: <root> | owner: 3 | threads: [('27', '(unnamed)'), ('29', '(unnamed)')]
```

Read the last line: a container named `checkout`, owned by thread 3 (`main`), contains two virtual threads (virtual threads are unnamed by default). The `ForkJoinPool-1` workers are the carrier threads that run virtual threads — see [[c3-vt-carriers]]. Each thread entry in the JSON also has a stack trace, so you see that both subtasks are in `Thread.sleep`, and the owner's stack shows it waiting in `join()`. In a nested scope, the child container's `parent` points at the enclosing scope, so the whole tree can be reconstructed. Tools such as JDK Mission Control and IDE debuggers can read the same information.

Two practical habits make dumps useful: name scopes after the operation (`withName("checkout")`), and use a `ThreadFactory` via `withThreadFactory` if you need named subtask threads. Neither changes behaviour; both make an incident at 3 a.m. shorter. For virtual-thread observability more generally, see [[c3-vt-observability]].

## How it works internally

`StructuredTaskScope` is built on an internal JDK class, `jdk.internal.misc.ThreadFlock` — visible in the dump above. A flock is a container of threads with an owner; it records each thread it starts, tracks how many are still alive, and lets the owner wait until the count reaches zero. `fork` asks the scope's `ThreadFactory` (virtual threads by default) for a new thread and starts it in the flock; the thread runs the callable, stores the result or exception in the `Subtask`, then calls the joiner's `onComplete`. If that returns `true`, the scope is cancelled: the flock is shut down (later forks are not started) and every thread in it is interrupted. `join()` is the owner waiting on the flock — until it is shut down or empty — then asking the joiner for `result()`. `close()` shuts the flock down, interrupts what remains and waits until it is empty.

The structure checks rely on a per-thread stack of open flocks, which is also how scoped-value bindings are captured: at `open()`, the scope records the owner's current bindings, and forked threads start with those bindings. If the owner's bindings change between `open()` and `fork()` in a way that breaks nesting, `fork` throws `StructureViolationException`.

Because each subtask is a new virtual thread, forking costs roughly a small object allocation plus scheduling — microseconds, not the milliseconds of creating a platform thread. That is what makes "always fork a fresh thread" a reasonable design rather than a reason to pool.

## In real systems

- **Request aggregation.** API gateways and backend-for-frontend services fan out to several downstream services per request; a scope with `awaitAllSuccessfulOrThrow` plus a timeout gives a clean "all or error within budget" behaviour.
- **Hedging and replica races.** Querying two replicas and taking the faster answer cuts tail latency; `anySuccessfulOrThrow` cancels the loser automatically, freeing its connection.
- **Partial pages.** Dashboards and home pages use `awaitAll` to render what loaded and degrade the rest.
- **Batch jobs.** Splitting a batch into chunks processed concurrently, with a failure in one chunk stopping the job, is the default policy.

Frameworks are adopting these patterns as virtual threads spread, but as of JDK 26 the API is preview, so most production code still uses `CompletableFuture` ([[c3-completablefuture]]) or executors, sometimes wrapped in a helper that imitates the structure.

## Trade-offs and alternatives

| Approach | Strengths | Weaknesses |
|---|---|---|
| `ExecutorService` + `Future` | Stable, familiar, works on any JDK | No automatic cancellation of siblings; tasks can leak; no task tree |
| `CompletableFuture` | Rich composition, async callbacks, stable | Cancellation does not interrupt the running work; errors can be lost in chains; harder stack traces |
| `StructuredTaskScope` | Guaranteed lifetimes, automatic cancellation, structured dumps, plain blocking code | Preview (flags, API churn); subtasks must respond to interruption; work must fit a block shape |

Structured concurrency is a poor fit for work that genuinely outlives its creator — a background cache refresher, a long-lived consumer loop. Those belong to a service-level executor with its own lifecycle and [[c3-graceful-shutdown]]. It is also not a tool for CPU-parallel data processing; for that see [[c3-forkjoin]] and [[c3-parallel-streams]].

## Common mistakes

**Calling `Subtask.get()` before `join()`.** It throws `IllegalStateException`. Always join first; the result does not exist yet.

**Swallowing `InterruptedException` inside a subtask.** The scope cancels by interrupting. If the subtask catches the interrupt and carries on, `close()` waits for the full duration. Rethrow it, or restore the flag with `Thread.currentThread().interrupt()` and return.

**Forking from inside a subtask into the parent scope.** Only the owner may fork. A subtask that needs its own fan-out opens its own nested scope.

**Using a per-call timeout instead of a scope timeout.** Three calls with 100 ms timeouts each can take 300 ms in sequence. `withTimeout` bounds the whole group.

**Expecting `anySuccessfulOrThrow` to report the first failure.** It ignores failures while any subtask can still succeed and throws only when all have failed.

**Forgetting `--enable-preview` in tests or at runtime.** The symptom is a compile error ("is a preview API and is disabled by default") or `UnsupportedClassVersionError` mentioning preview features at load time.

## Interview perspective

**"What problem does structured concurrency solve that `ExecutorService` does not?"** A strong answer names the three properties: subtasks cannot outlive their scope (no leaks), a failure cancels siblings and propagates to the owner (no orphaned work, no lost errors), and the parent–child relationship is visible in thread dumps. Mention that cancellation is still interrupt-based and therefore cooperative.

**"How would you fetch from three services, fail if any fails, and enforce a 200 ms budget?"** `StructuredTaskScope.open(Joiner.awaitAllSuccessfulOrThrow(), cf -> cf.withTimeout(Duration.ofMillis(200)))`, fork three, `join()`, handle `FailedException` and `TimeoutException`. Follow-up: how would you return partial results? Use `awaitAll` and inspect states, or a custom joiner with `onTimeout`.

**"Is it production-ready?"** Explain preview status honestly: complete and supported in its release, but requires `--enable-preview` and has changed shape between JDK 21 and 25. The underlying ideas are stable.

## Practice

1. Write a program that forks three subtasks sleeping 100, 200 and 300 ms, uses `allSuccessfulOrThrow`, and prints the elapsed time. Predict the time before running.
2. Make the 200 ms subtask throw. Add `catch (InterruptedException e)` printing in the 300 ms subtask, and confirm it is cancelled. What happens to the elapsed time?
3. Replace the policy with `awaitAll()` and print each subtask's state.
4. Write a custom joiner that returns as soon as two of three subtasks succeed and returns their results as a list. Keep its state thread-safe.
5. Run a long-sleeping scope named with `withName`, take a JSON dump with `jcmd`, and find the scope's container and owner.

```quiz
Q: With `StructuredTaskScope.open()` (the default policy), one subtask throws after 50 ms while another is sleeping for 2 seconds and correctly rethrows `InterruptedException`. When does the try-with-resources block finish?
- [ ] After about 2 seconds, because `close()` waits for every subtask to finish its work
- [x] After about 50 ms, because the failure cancels the scope and the sleeping subtask is interrupted
- [ ] Immediately, because `join()` returns as soon as any subtask completes
> The default policy cancels the scope on the first failure, which interrupts the sleeping subtask; it stops at once, so `close()` waits only briefly. `close()` does wait for threads to end, but cancellation makes that quick. `join()` does not return on any completion — it waits until the policy's outcome is known.
```

```quiz
Q: Which joiner fits "query three replicas and use whichever answers first"?
- [ ] `allSuccessfulOrThrow()`
- [ ] `awaitAll()`
- [x] `anySuccessfulOrThrow()`
> `anySuccessfulOrThrow` cancels the scope on the first success and returns that result. `allSuccessfulOrThrow` waits for all three, and `awaitAll` never cancels, so both would wait for the slowest replica.
```

```quiz
Q: Why does code written for the JDK 21 `StructuredTaskScope` not compile on JDK 26?
- [ ] Structured concurrency was removed in JDK 25
- [x] The preview API was redesigned in JDK 25 around `open(...)` and joiners, replacing `ShutdownOnFailure`
- [ ] JDK 26 made the API final and renamed the package
> Preview APIs may change between releases. JDK 25 (JEP 505) replaced the `ShutdownOnFailure`/`ShutdownOnSuccess` subclasses with static `open` methods and `Joiner` policies; JDK 26 is still a preview (JEP 525), not final.
```

## Quick revision {#quick-revision}

- Structured concurrency: subtasks start in a scope and finish before it closes; failures and cancellation follow the nesting.
- JDK 26: `StructuredTaskScope` is a preview API (sixth preview, JEP 525) — compile and run with `--enable-preview`.
- Pattern: `try (var scope = StructuredTaskScope.open(joiner)) { fork...; join(); }`.
- `fork` starts a virtual thread and returns a `Subtask`; `get()` is legal only after `join()`.
- Only the owner thread may fork, join, close; scopes nest and must close in reverse order.
- Default policy: all succeed; first failure cancels siblings (interrupt) and `join()` throws `FailedException`.
- `withTimeout(Duration)` cancels the scope and makes `join()` throw `TimeoutException`.
- Joiners: `awaitAllSuccessfulOrThrow`, `allSuccessfulOrThrow` (List in fork order), `anySuccessfulOrThrow`, `awaitAll`, `allUntil(predicate)`.
- Cancellation is cooperative: subtasks must respond to interruption.
- Older API (JDK 21–24): `ShutdownOnFailure`, `join().throwIfFailed()`.
- `jcmd <pid> Thread.dump_to_file -format=json` shows scopes as thread containers with owner and parent; name scopes with `withName`.

## Key takeaways {#key-takeaways}

- Structured concurrency gives concurrent code the guarantees of sequential code: bounded lifetimes, propagated errors and a visible call tree.
- A `StructuredTaskScope` owns its subtasks; `close()` never returns while one of its threads is alive.
- The joiner is the policy: it decides when to cancel early and what `join()` returns.
- Cancellation is interruption, so subtasks must not swallow `InterruptedException`.
- The API is a preview in JDK 26 and changed shape in JDK 25; the concepts are stable even where the method names are not.
- Named scopes and JSON thread dumps turn a flat list of threads into a readable task tree.
