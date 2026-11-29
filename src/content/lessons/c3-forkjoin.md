---
summary: ForkJoinPool is the JDK's thread pool for divide-and-conquer work, where a task splits itself into smaller tasks and idle threads steal work from busy ones. You will learn how work stealing keeps every core busy, how to write RecursiveTask and RecursiveAction correctly, why the shared common pool and parallel streams need care, and how to stop blocking calls from starving the pool.
difficulty: advanced
minutes: 55
objectives:
  - Explain how work stealing balances load and why owners use their deque LIFO while thieves take FIFO
  - Implement RecursiveTask and RecursiveAction with a sensible threshold and the fork-compute-join pattern
  - Describe the common pool's size, who uses it, and how to configure or avoid it
  - Decide when a parallel stream will be faster and avoid shared-state and ordering bugs
  - Explain how blocking starves a ForkJoinPool and how ManagedBlocker compensates
---

## Introduction

Some problems split naturally into smaller copies of themselves. Summing a billion numbers is summing two halves and adding the results; sorting an array is sorting two halves and merging; walking a directory tree is walking each subdirectory. On a machine with eight cores you would like eight threads working on such a problem at once.

An ordinary fixed thread pool handles this badly. If you cut the array into eight equal pieces up front, one piece may be slower (cache misses, a busy core, uneven data), and seven threads finish early and sit idle while the eighth works. If you instead let a task submit its two halves to the pool and wait on them with `Future.get()`, every waiting parent holds a pool thread, and with enough levels of recursion all threads are waiting and none are computing — a deadlock ([[c3-thread-pool-starvation]]).

**`ForkJoinPool`** (Java 7+) is a thread pool designed for exactly this shape of work. Tasks split themselves into subtasks (**fork**) and later wait for and combine the results (**join**). Each worker thread keeps its own queue of tasks, and a worker with nothing to do **steals** tasks from another worker's queue. A worker that calls `join()` on an unfinished subtask does not simply block; it runs other tasks — often the very subtask it is waiting for — in the meantime. The result is that all cores stay busy with fine-grained tasks and recursive waiting does not exhaust the pool.

You use ForkJoinPool more often than you might think: every **parallel stream** runs on it, `CompletableFuture`'s default async executor is its **common pool** ([[c3-completablefuture]]), and `Arrays.parallelSort` uses it. Understanding it explains why parallel streams sometimes help and sometimes hurt, and why one blocking call can slow down unrelated parts of an application.

## Before you start

- **Thread pools and executors** — workers, queues and task submission. See [[c3-thread-pools]] and [[c3-executors]].
- **Future** — `get()` and why blocking on subtasks in a bounded pool deadlocks. See [[c3-futures]].
- **Recursion and divide and conquer** — splitting a problem into halves and combining results.
- **Streams** — `map`, `filter`, `reduce`, `collect`. See [[c1-streams]].
- **Thread safety** — why unsynchronized shared mutable state is a bug. See [[c3-thread-safety]].

## The intuition

Picture a team clearing a stack of paperwork. Each person has their own pile. When a job is too big, the person splits it, puts one half on top of their own pile, and starts on the other half themselves. They always take the next job from the **top** of their own pile — the most recent, smallest piece, whose context they still remember. When someone's pile is empty, they walk over to a colleague and take a job from the **bottom** of that colleague's pile — the oldest piece, which is usually the largest, since it was split off early.

That last detail is the trick. Stealing from the bottom means a thief takes a big chunk of work, which it will split further on its own pile, so one steal keeps it busy for a while and steals stay rare. And because owner and thief work at opposite ends of the pile, they rarely touch the same job at the same time, so very little coordination is needed.

## Work Stealing {#c3-work-stealing}

**Work stealing** is a scheduling strategy in which each worker thread has its own double-ended queue (**deque**) of tasks, and a worker whose deque is empty takes tasks from the deques of other workers. It is the mechanism that makes ForkJoinPool balance load automatically, without anyone deciding in advance how to divide the work.

### The two ends of the deque

Each `ForkJoinWorkerThread` owns a work queue. When a task running on that worker calls `fork()`, the subtask is pushed onto the **top** of the worker's own deque. When the worker needs its next task, it pops from the same top. So, for its own work, a worker behaves like a **stack (LIFO)**. Thieves take from the **base** of other workers' deques, the **FIFO** end.

| Who | Which end | Order | Why |
|---|---|---|---|
| Owning worker | Top | LIFO | The newest task is the smallest and its data is still in the CPU cache |
| Thief | Base | FIFO | The oldest task is the largest, so one steal brings a lot of work |

Recursive splitting explains why the oldest task is the largest. A task over a million elements forks a half of 500,000, then its own remaining half splits and forks 250,000, then 125,000, and so on. The deque fills with progressively smaller tasks from base to top. A thief taking the 500,000 task gets half of all the remaining work in one operation.

Owner pushes and pops need no lock: the owner is the only thread touching the top. Thieves contend with each other and with the owner (only when one element is left) using compare-and-set operations on the base index. This is why ForkJoinPool can sustain millions of tiny tasks per second where a `ThreadPoolExecutor` with one shared, lock-protected queue would spend much of its time on contention.

### Joining without blocking a thread

The second half of the design is what `join()` does. If the subtask is finished, `join()` returns its result. If not, the joining worker tries to make progress instead of parking:

1. If the subtask is still at the top of its own deque (nobody stole it), the worker pops it and runs it directly.
2. If it was stolen, the worker can **help** the thief by stealing back tasks from the thief's deque that the stolen task forked, and running them.
3. Only if no useful work is found does the worker block — and the pool may then activate a spare worker so that parallelism is maintained.

Step 1 is by far the most common case, which is why the standard fork/join pattern — shown in the next section — forks one half and computes the other directly. The worker almost always finds its forked half still waiting on its own deque when it joins.

```mermaid title="Work stealing between two workers"
sequenceDiagram
    participant W1 as Worker 1 deque
    participant W2 as Worker 2 deque
    Note over W1: sum(0..1M) splits
    W1->>W1: fork sum(0..500K) onto top
    W1->>W1: compute sum(500K..1M), splits again
    W1->>W1: fork sum(500K..750K) onto top
    Note over W2: idle, deque empty
    W2->>W1: steal from base: sum(0..500K)
    W2->>W2: splits and forks onto its own deque
    W1->>W1: join: pops sum(500K..750K) and runs it
    W1->>W2: join sum(0..500K): helps or waits for W2
```

### External submissions

Tasks submitted from outside the pool — `pool.invoke(task)`, `pool.submit(task)` or `execute` from a non-worker thread — go into separate **submission queues** that workers poll and steal from. A non-worker thread that calls `invoke` or `join` may also help by running tasks itself: in a parallel stream, the calling thread (often `main` or a request thread) does part of the work. That is why parallel streams use the common pool's N−1 workers plus the caller.

### When work stealing does not help

Work stealing balances **CPU-bound, splittable** work. It does nothing for a single long task that cannot be split, and it is harmed by tasks that block: a worker stuck in a network call cannot run or help anyone. ForkJoinPool assumes its tasks compute. The [[c3-managed-blocker]] section covers what to do when they cannot.

## RecursiveTask and RecursiveAction {#c3-recursive-task-action}

You do not usually extend `ForkJoinTask` directly. The JDK provides two abstract subclasses that differ only in whether a task returns a value:

- **`RecursiveTask<V>`** — implement `protected V compute()`; `join()` returns the value. Use it for sums, counts, searches, merge results.
- **`RecursiveAction`** — implement `protected void compute()`. Use it when the task works by side effect on its own part of a shared structure, such as transforming an array in place or sorting a range.

(`CountedCompleter` is a third, more advanced variant used inside the JDK's parallel streams; it triggers completion callbacks instead of joins and is rarely written by hand.)

Every `compute()` follows the same shape: if the problem is small enough, solve it directly; otherwise split it, fork part of it, compute the rest, and join.

```java title="SumTask.java"
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;
import java.util.stream.LongStream;

public class SumTask extends RecursiveTask<Long> {
    static final int THRESHOLD = 10_000;
    final long[] a;
    final int lo, hi;                      // half-open range [lo, hi)

    SumTask(long[] a, int lo, int hi) { this.a = a; this.lo = lo; this.hi = hi; }

    @Override
    protected Long compute() {
        if (hi - lo <= THRESHOLD) {        // small enough: plain loop is fastest
            long s = 0;
            for (int i = lo; i < hi; i++) s += a[i];
            return s;
        }
        int mid = (lo + hi) >>> 1;
        SumTask left = new SumTask(a, lo, mid);
        SumTask right = new SumTask(a, mid, hi);
        left.fork();                       // push left onto this worker's deque
        long rightSum = right.compute();   // do right ourselves, no scheduling cost
        long leftSum = left.join();        // usually already done, or stolen and done
        return leftSum + rightSum;
    }

    public static void main(String[] args) {
        long[] data = LongStream.rangeClosed(1, 10_000_000).toArray();
        long total = ForkJoinPool.commonPool().invoke(new SumTask(data, 0, data.length));
        System.out.println("sum = " + total);
        System.out.println("check = " + 10_000_000L * 10_000_001L / 2);
    }
}
```

```output
sum = 50000005000000
check = 50000005000000
```

Walk through `compute()`:

- **Base case.** Ranges of at most 10,000 elements are summed with a plain loop. Below some size, the cost of creating and scheduling a task exceeds the work it saves.
- **Split.** `(lo + hi) >>> 1` computes the midpoint without `int` overflow (the unsigned shift treats an overflowed sum correctly).
- **Fork one, compute the other.** `left.fork()` pushes the left half onto this worker's deque, where an idle worker may steal it. The current thread then computes the right half itself by calling `right.compute()` directly — an ordinary method call, no queueing.
- **Join.** `left.join()` returns the left result. If no one stole `left`, the worker pops it from its own deque and runs it now; if it was stolen, the worker helps or waits.
- **Starting it.** `invoke` submits the root task and waits for its result; the `main` thread may help run tasks.

The order of these calls matters more than it looks:

| Pattern | Effect |
|---|---|
| `left.fork(); right.compute(); left.join();` | Correct: the current thread does useful work while `left` is available to thieves |
| `left.fork(); right.fork(); left.join() + right.join();` | Works, but the current thread forks both and then only waits; one extra task per level |
| `left.fork(); left.join(); right.compute();` | Sequential: `join` waits for `left` before `right` starts. No parallelism |
| `right.compute(); left.fork(); left.join();` | Also sequential, for the same reason |

`invokeAll(t1, t2)` is a helper that does the right thing for you: it forks all but one task, computes that one directly, and joins the rest.

### RecursiveAction

```java title="ScaleAction.java"
import java.util.Arrays;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveAction;

public class ScaleAction extends RecursiveAction {
    final double[] a;
    final int lo, hi;
    final double factor;

    ScaleAction(double[] a, int lo, int hi, double factor) {
        this.a = a; this.lo = lo; this.hi = hi; this.factor = factor;
    }

    @Override
    protected void compute() {
        if (hi - lo <= 2) {                // tiny threshold only so the demo splits
            for (int i = lo; i < hi; i++) a[i] *= factor;
            return;
        }
        int mid = (lo + hi) >>> 1;
        invokeAll(new ScaleAction(a, lo, mid, factor), new ScaleAction(a, mid, hi, factor));
    }

    public static void main(String[] args) {
        double[] prices = {10, 20, 30, 40, 50, 60, 70, 80};
        try (ForkJoinPool pool = new ForkJoinPool(4)) {   // AutoCloseable since Java 19
            pool.invoke(new ScaleAction(prices, 0, prices.length, 2.0));
        }
        System.out.println(Arrays.toString(prices));
    }
}
```

```output
[20.0, 40.0, 60.0, 80.0, 100.0, 120.0, 140.0, 160.0]
```

Each task writes only to its own index range, and the ranges do not overlap, so no locking is needed. The completion of a subtask *happens-before* `join()` (or `invokeAll`) returns, so the parent and, finally, `main` see every write. This example creates its own pool with four workers; since Java 19 `ForkJoinPool` (like every `ExecutorService`) is `AutoCloseable`, and `close()` waits for submitted tasks to finish before the pool shuts down.

### Choosing the threshold

The threshold trades scheduling overhead against load balance. Too large, and there are too few tasks for stealing to even out uneven progress; too small, and creating, pushing and popping tasks dominates. The `ForkJoinTask` Javadoc suggests that a task should perform roughly between 100 and 10,000 basic computational steps. A practical rule is to aim for several times more leaf tasks than cores (say, 4–16 per core), then measure with a benchmark harness such as JMH, because the right value depends on the per-element cost.

### Exceptions and cancellation

If `compute()` throws an unchecked exception, it is recorded in the task and rethrown by `join()` or `invoke()` in the waiting thread — not wrapped in `ExecutionException` as with `get()`. `compute()` cannot throw checked exceptions, so wrap them. `ForkJoinTask.cancel(true)` ignores the interrupt flag, like `CompletableFuture.cancel`: long-running tasks that need to be stoppable should check `isCancelled()` or a shared flag.

## ForkJoin Common Pool {#c3-common-pool}

`ForkJoinPool.commonPool()` is a single, static ForkJoinPool shared by the entire JVM. It is created lazily the first time something uses it, and it is used by default for:

- every **parallel stream** (`parallelStream()`, `.parallel()`);
- `CompletableFuture`'s `...Async` methods called without an executor;
- `Arrays.parallelSort`, `Arrays.parallelPrefix` and `Arrays.parallelSetAll`;
- any `ForkJoinTask` whose `fork()` is called from a thread that is not in a ForkJoinPool, and `ForkJoinTask.invoke` in the same situation.

### Size and configuration

By default its **parallelism** — the target number of active workers — is `Runtime.getRuntime().availableProcessors() - 1`, with a minimum of 1. The "minus one" exists because the thread that starts a parallel operation also helps, so N−1 workers plus the caller use N cores. Since Java 10 the JVM's processor count respects container CPU limits, so in a container limited to 2 CPUs the common pool has a single worker.

The pool is configured with system properties, which must be set before the pool is first used (normally on the command line):

| Property | Effect |
|---|---|
| `java.util.concurrent.ForkJoinPool.common.parallelism` | Target number of workers; `0` disables workers, so callers run tasks themselves |
| `java.util.concurrent.ForkJoinPool.common.threadFactory` | Class name of a `ForkJoinWorkerThreadFactory` |
| `java.util.concurrent.ForkJoinPool.common.exceptionHandler` | Class name of an `UncaughtExceptionHandler` |
| `java.util.concurrent.ForkJoinPool.common.maximumSpares` | Maximum extra threads created to compensate for blocked workers (default 256) |

Common-pool workers are **daemon threads**, so they never keep the JVM alive, and `shutdown()` and `shutdownNow()` have no effect on the common pool. A program that starts work on the common pool and returns from `main` without waiting may exit before that work runs. As noted in the [[c3-cf-executors]] section, when the common pool's parallelism is below 2, `CompletableFuture` stops using it and creates a new thread per async task instead.

### Why "shared" is the important word

The common pool exists to avoid every library creating its own set of CPU threads. That only works if everyone using it submits **short, CPU-bound tasks**. One piece of code that runs a slow, blocking operation on the common pool — a `parallelStream().map(id -> httpClient.get(id))`, or a `supplyAsync(() -> jdbcQuery())` — occupies workers that every other parallel stream and default async task in the JVM is relying on. On a 4-core server the common pool has 3 workers; three concurrent requests doing blocking calls on it are enough to stall all parallel work in the application.

The guidance follows directly:

- Use the common pool only for short computations.
- Give blocking work its own executor (`supplyAsync(task, ioExecutor)`), or a virtual-thread executor in Java 21 ([[c3-virtual-threads]]).
- For large CPU-heavy jobs that should not compete with request handling, create a dedicated `new ForkJoinPool(n)` and run them there.
- Monitor it: `getPoolSize()`, `getActiveThreadCount()`, `getQueuedSubmissionCount()` and `getStealCount()` show whether the pool is saturated ([[c3-pool-metrics]]).

> [!WARNING] A dedicated pool for parallel streams is a workaround
> Running `customPool.submit(() -> list.parallelStream()...).join()` makes the stream run in `customPool`, because a stream started from inside a ForkJoinPool worker uses that pool. This behaviour is widely relied upon but is not part of the documented Stream API contract. Prefer it only as a stopgap; for blocking work, a parallel stream is the wrong tool anyway.

## Parallel Streams {#c3-parallel-streams}

A **parallel stream** is a stream whose pipeline is executed by several threads at once. You get one with `collection.parallelStream()` or by calling `.parallel()` on any stream. The code looks identical to a sequential stream, which is both the appeal and the danger: the same pipeline can become faster, slower, or incorrect depending on the data source, the operations and any shared state.

### How a parallel stream executes

Under the hood, the stream library turns the pipeline into a fork/join computation on the common pool. The source provides a **`Spliterator`**, an iterator that can also split itself in two (`trySplit()`). The library recursively splits the source into chunks, wraps each chunk's processing in a task, runs the tasks with work stealing, and combines partial results — for `reduce` using your combining function, for `collect` using the collector's combiner.

```java title="Streams.java"
import java.util.*;
import java.util.stream.*;

public class Streams {
    public static void main(String[] args) {
        long evens = IntStream.rangeClosed(1, 1_000_000).parallel()
                              .filter(i -> i % 2 == 0).count();
        System.out.println("evens = " + evens);

        List<Integer> unsafe = new ArrayList<>();
        try {
            IntStream.range(0, 100_000).parallel().forEach(unsafe::add); // data race
            System.out.println("unsafe size = " + unsafe.size() + " (expected 100000)");
        } catch (ArrayIndexOutOfBoundsException e) {
            System.out.println("unsafe add crashed: " + e.getClass().getSimpleName());
        }

        List<Integer> safe = IntStream.range(0, 100_000).parallel().boxed().toList();
        System.out.println("safe size = " + safe.size() + ", first = " + safe.get(0)
            + ", last = " + safe.get(safe.size() - 1));

        System.out.print("forEach:        ");
        IntStream.range(0, 8).parallel().forEach(i -> System.out.print(i + " "));
        System.out.print("\nforEachOrdered: ");
        IntStream.range(0, 8).parallel().forEachOrdered(i -> System.out.print(i + " "));
        System.out.println();
    }
}
```

```output
evens = 500000
unsafe size = 16176 (expected 100000)
safe size = 100000, first = 0, last = 99999
forEach:        5 2 6 3 4 1 7 0 
forEachOrdered: 0 1 2 3 4 5 6 7 
```

The second and fourth lines differ from run to run and machine to machine; this is one real run. The unsafe version adds to an `ArrayList` from several threads at once. `ArrayList` is not thread-safe, so concurrent `add` calls overwrite each other's slots and lose elements — or, on some runs, throw `ArrayIndexOutOfBoundsException` during a resize. The safe version lets the stream build the list: each task fills its own partial result, and the library concatenates them **in encounter order**, so the result is complete and ordered. `forEach` on a parallel stream runs the action in whatever order threads reach elements; `forEachOrdered` respects encounter order, at the cost of making that step effectively sequential.

### When parallel is faster

Parallelism has fixed costs: splitting, task scheduling, combining results, and waking threads. It pays off only when the work is large enough and splits well. A useful rough model is **N × Q**: the number of elements times the cost per element. Brian Goetz, the Java language architect, suggested an N × Q of at least about 10,000 as the point where parallelism starts to be worth trying — but treat that as a hint, and measure.

| Factor | Parallel-friendly | Parallel-hostile |
|---|---|---|
| Source | Arrays, `ArrayList`, `IntStream.range`, `HashMap` keys | `LinkedList`, `Stream.iterate`, `BufferedReader.lines()`, I/O sources |
| Per-element work | CPU-heavy, independent | Trivial (an addition), or blocking I/O |
| Operations | `map`, `filter`, `reduce`, `sum`, `collect` with cheap combiners | `limit`, `skip`, `findFirst` on ordered streams; `sorted`; stateful lambdas |
| Data size | Large (tens of thousands of elements and up) | Small collections |
| Boxing | Primitive streams (`IntStream`, `LongStream`) | `Stream<Integer>` with heavy boxing |

The source matters because splitting must be cheap and balanced. An array splits in O(1) into equal halves. A `LinkedList` must be walked to find its middle, and `Stream.iterate(seed, f)` produces each element from the previous one, so it cannot be split meaningfully. Ordered operations such as `limit(n)` and `findFirst()` force the library to track which chunk comes first; calling `.unordered()` (or using `findAny`) removes that cost when you do not need encounter order.

### Rules for correct parallel pipelines

The stream API documents requirements that become essential in parallel:

- **Non-interfering:** do not modify the source while the stream runs.
- **Stateless:** lambdas should not depend on mutable state that changes during the pipeline.
- **Associative reductions:** `reduce` and collector combiners must give the same answer however the elements are grouped. `reduce(0, Integer::sum)` is associative; `reduce(0, (a, b) -> a - b)` is not and gives different answers in parallel. The identity must truly be an identity: `reduce(10, Integer::sum)` adds 10 once *per chunk* in parallel.
- **No side effects into shared structures:** collect results with `collect`, `toList()` or `reduce`, not by `forEach` into a shared collection.

Parallel streams also run on the shared common pool, so everything in the [[c3-common-pool]] section applies: never put blocking calls inside a parallel stream in server code, and remember that a request thread running a parallel stream competes with every other request doing the same.

> [!TIP] Measure before switching
> `.parallel()` is a one-word change, which makes it tempting. On small collections or cheap operations it is often slower than the sequential stream. Benchmark with JMH on realistic data and core counts before keeping it.

## ManagedBlocker and Blocking Hazards {#c3-managed-blocker}

ForkJoinPool keeps about `parallelism` workers active and assumes they spend their time computing. When a worker **blocks** — waiting on I/O, a lock, a `sleep`, a condition — it occupies one of those slots while doing nothing. If enough workers block, the pool has no worker free to run the very tasks that would unblock them, and progress stops. This is the **blocking hazard**, and **`ForkJoinPool.ManagedBlocker`** is the API that lets blocking code tell the pool "I am about to block; add a spare worker if needed."

### Seeing the hazard

The example below uses a pool with a single worker. A reader task waits on a plain monitor for a message; a writer task, submitted afterwards, delivers it. With one worker, the writer can only run if the pool knows the reader is blocked.

```java title="Blocker.java"
import java.util.concurrent.*;

public class Blocker {
    static final Object lock = new Object();
    static String mailbox;                    // guarded by lock

    // Waits on a plain monitor: the pool cannot see this blocking on its own.
    static final class MailboxWait implements ForkJoinPool.ManagedBlocker {
        public boolean block() throws InterruptedException {
            synchronized (lock) {
                while (mailbox == null) lock.wait();
            }
            return true;                      // no further blocking needed
        }
        public boolean isReleasable() {
            synchronized (lock) { return mailbox != null; }
        }
    }

    public static void main(String[] args) throws Exception {
        try (ForkJoinPool pool = new ForkJoinPool(1)) {        // a single worker
            ForkJoinTask<String> reader = pool.submit(() -> {
                ForkJoinPool.managedBlock(new MailboxWait());  // pool adds a spare
                synchronized (lock) { return "reader got " + mailbox; }
            });
            Thread.sleep(100);                // make sure the reader is waiting
            ForkJoinTask<?> writer = pool.submit(() -> {
                synchronized (lock) { mailbox = "hello"; lock.notifyAll(); }
            });
            System.out.println(reader.get(2, TimeUnit.SECONDS));
            writer.get();
        }
    }
}
```

```output
reader got hello
```

`ForkJoinPool.managedBlock(blocker)` first calls `isReleasable()`; if that returns `true`, no blocking is needed. Otherwise the pool **compensates** — it activates or creates a spare worker so that the number of runnable workers stays at the target parallelism — and then calls `block()`. When `block()` returns `true`, the spare is no longer needed and the pool retires it later. Here the spare worker runs the writer, which fills the mailbox and wakes the reader.

Replacing `ForkJoinPool.managedBlock(new MailboxWait())` with a direct `new MailboxWait().block()` changes the outcome completely: when tested (JDK 26 compiling with `--release 21`), the program hung and never printed anything, because the only worker was waiting inside `lock.wait()` and the writer task sat in the queue with no thread to run it.

### Writing a ManagedBlocker

The interface has two methods:

- `boolean isReleasable()` — return `true` if blocking is unnecessary (the condition already holds). It must be cheap and must not block. The pool may call it several times.
- `boolean block() throws InterruptedException` — block until the condition holds (or for a while), and return `true` if no further blocking is necessary. If it returns `false`, the pool calls it again.

`managedBlock` can be called from any thread. When called from a thread that is not a ForkJoinPool worker, it simply loops on `isReleasable()` and `block()` without compensation, so blocking code can use it unconditionally.

### What the JDK already does for you

You rarely need to write a ManagedBlocker for `java.util.concurrent` primitives. In recent JDKs, waiting on a `Condition` from `ReentrantLock` and the classes built on it (`LinkedBlockingQueue.take`, `ArrayBlockingQueue.put` and similar) goes through managed blocking internally when the waiting thread is a ForkJoinPool worker. A version of the example using `LinkedBlockingQueue.take()` instead of a monitor completed normally on both JDK 17 and JDK 26 without any explicit ManagedBlocker. `CompletableFuture.join()` and `get()` called on a ForkJoinPool worker also use managed blocking. The cases that are **not** covered are blocking the pool cannot see: `synchronized`/`Object.wait`, `Thread.sleep`, socket and file I/O, and JDBC calls. Those are exactly the calls typical application code makes.

### Why compensation is not a fix for I/O

ManagedBlocker keeps the pool from deadlocking, but it is a safety valve, not a way to turn a ForkJoinPool into an I/O pool. Each compensation creates or wakes a thread, up to a limit (`maximumSpares`, 256 by default for the common pool); beyond that, `managedBlock` throws `RejectedExecutionException` rather than create more. Thread creation is expensive, and spare threads disappear only after an idle timeout. For workloads that are mostly waiting, use a pool sized for waiting — a bounded `ThreadPoolExecutor` sized by [[c3-pool-sizing]], or virtual threads in Java 21, which are themselves scheduled on a dedicated ForkJoinPool and handle blocking by unmounting from their carrier thread rather than by compensation (with some exceptions, such as blocking inside `synchronized` in Java 21, a limitation removed in Java 24).

> [!IMPORTANT] The rule for ForkJoinPool
> Tasks should compute, not wait. If a task must wait on something the pool cannot see, wrap the wait in a `ManagedBlocker`; if most tasks wait, use a different executor.

## In real systems

- **Bulk CPU work.** Image processing, compression, large in-memory aggregations and simulations use `RecursiveTask`/`RecursiveAction` or parallel streams on a dedicated pool sized for the job.
- **JDK internals.** `Arrays.parallelSort` is a parallel merge sort on the common pool; parallel streams are fork/join computations built from `Spliterator`s and `CountedCompleter`s; virtual threads use a ForkJoinPool as their default scheduler.
- **Server code.** Most production guidance for web services is to avoid parallel streams in request paths, because concurrent requests already use the cores and the shared common pool turns one slow request into many. Batch jobs and offline analytics are where parallel streams shine.
- **Frameworks.** Akka's default dispatcher and Scala's global execution context are built on fork/join-style work-stealing pools.

## Trade-offs and alternatives

| Approach | Strength | Weakness |
|---|---|---|
| ForkJoinPool + `RecursiveTask` | Fine-grained recursive parallelism with automatic balancing | CPU-bound only; tuning the threshold; harder to read than a loop |
| Parallel streams | One-line parallelism for data pipelines | Shared common pool, hidden costs, correctness rules for lambdas |
| `ThreadPoolExecutor` | Bounded queues, rejection policies, good for independent and blocking tasks | Shared queue contention; recursive waiting deadlocks |
| Virtual threads (Java 21) | Many concurrent blocking tasks cheaply | No benefit for CPU-bound work beyond the core count |

Choose ForkJoinPool when the work is CPU-bound and naturally recursive or splittable. Choose a `ThreadPoolExecutor` or virtual threads when tasks are independent requests or spend their time waiting.

## Common mistakes

- **`fork(); join();` before computing the other half.** This serialises the work. Fork one half, compute the other, then join — or use `invokeAll`.
- **No threshold or a tiny threshold.** Creates millions of trivial tasks whose overhead exceeds the work.
- **Blocking I/O in common-pool tasks or parallel streams.** Starves every other user of the pool. Use a separate executor.
- **Mutating shared collections from a parallel stream.** Lost updates or exceptions. Use `collect` or `toList()`.
- **Non-associative reductions or a non-identity seed.** Results change between sequential and parallel runs.
- **Assuming parallel is faster.** Small or cheap workloads and poorly splitting sources are slower in parallel. Measure.
- **Calling `get()` on a ForkJoinTask in a loop of subtasks.** `get()` throws checked exceptions and wraps failures; inside `compute()`, use `join()` or `invokeAll`.
- **Expecting the JVM to wait for common-pool tasks.** Its workers are daemon threads; wait for results before `main` returns.

## Interview perspective

**"What is work stealing?"** Each worker has a deque; it pushes and pops its own tasks at one end (LIFO), and idle workers steal from the other end (FIFO). A strong answer explains why: locality for the owner, large chunks for thieves, and little contention because they use opposite ends.

**"RecursiveTask vs RecursiveAction?"** Returns a value vs works by side effect. Follow-up: write the sum example, with the threshold and fork-compute-join order.

**"Why might a parallel stream be slower?"** Small N × Q, a poorly splitting source like `LinkedList`, boxing, ordered operations such as `limit`, or contention with other users of the common pool.

**"What is the common pool's size and who uses it?"** CPUs − 1 by default; parallel streams, default `CompletableFuture` async methods, `Arrays.parallelSort`. Good candidates mention that blocking on it hurts the whole JVM.

**"What happens if a ForkJoin task blocks?"** It holds a worker; enough of them deadlock the pool. `ManagedBlocker` lets the pool add spare workers; j.u.c locks and queues already use it; I/O and `synchronized` do not.

## Practice

1. Write a `RecursiveTask<Integer>` that counts the primes below 5,000,000 by splitting the range. Time it against a sequential loop with thresholds of 100, 10,000 and 1,000,000, and explain the results.
2. Implement parallel merge sort with `RecursiveAction` and compare it with `Arrays.parallelSort` on 10 million random integers.
3. Compare `IntStream.range(0, n).parallel().sum()` with the same pipeline over a `LinkedList<Integer>` of the same values. Explain the gap using `Spliterator` splitting.
4. Show that `IntStream.rangeClosed(1, 100).parallel().reduce(10, Integer::sum)` does not return 5060 consistently, and fix it.
5. Run 10 tasks that each `Thread.sleep(1000)` in `new ForkJoinPool(2)`, timing the total. Then wrap the sleep in a `ManagedBlocker` and time it again.

```quiz
Q: In a ForkJoinPool, why does an idle worker steal from the base (oldest end) of another worker's deque?
- [ ] Because the owner has locked the top end
- [x] The oldest task is usually the largest unsplit chunk, so one steal brings plenty of work and keeps steals rare
- [ ] Because tasks must be executed in submission order
- [ ] Because stealing from the base guarantees the stolen task is already finished
> Recursive splitting pushes progressively smaller tasks, so the base holds the biggest pieces. Taking one gives the thief work it can split further on its own deque. Using the opposite end from the owner also avoids contention; there is no lock on the top, and order of execution is not guaranteed.
```

```quiz
Q: Which `compute()` body actually runs the two halves in parallel?
- [ ] `left.fork(); left.join(); right.compute();`
- [ ] `right.compute(); left.fork(); left.join();`
- [x] `left.fork(); long r = right.compute(); long l = left.join();`
- [ ] `long l = left.compute(); long r = right.compute();`
> Forking `left` makes it available to other workers while the current thread computes `right`; joining afterwards collects it. In the other options, each half finishes before the other starts, so the work is sequential.
```

```quiz
Q: A web service handles each request with `ids.parallelStream().map(id -> remoteCall(id)).toList()`, where `remoteCall` blocks for 200 ms. What is the main problem under load?
- [ ] Parallel streams cannot call methods that throw exceptions
- [ ] The result list will be in the wrong order
- [x] The blocking calls occupy the shared common pool's few workers, stalling every other parallel stream and default async task in the JVM
- [ ] Each request creates a new thread pool, exhausting memory
> Parallel streams run on `ForkJoinPool.commonPool()`, sized for CPU work (CPUs minus one). Blocking I/O holds those workers, and the pool does not compensate for socket waits. `toList()` preserves encounter order, and no new pool is created. Use an executor sized for I/O or virtual threads instead.
```

## Quick revision {#quick-revision}

- ForkJoinPool = work-stealing pool for divide-and-conquer CPU work; Java 7+.
- Each worker owns a deque: owner pushes/pops top (LIFO, cache-warm); thieves take base (FIFO, biggest chunks); CAS, little contention.
- `join()` helps instead of just blocking: runs its own forked task, or helps the thief; may activate spares.
- External submissions go to submission queues; a caller of `invoke`/parallel stream helps run tasks.
- `RecursiveTask<V>` returns a value; `RecursiveAction` is void; `CountedCompleter` for advanced use.
- Pattern: if small, compute directly; else split, `left.fork()`, `right.compute()`, `left.join()` — or `invokeAll(a, b)`.
- Threshold: roughly 100–10,000 basic steps per leaf; aim for several leaf tasks per core; measure.
- Exceptions rethrown by `join()`/`invoke()`; `cancel(true)` does not interrupt.
- Common pool: parallelism = CPUs − 1 (min 1); container-aware since Java 10; daemon threads; unaffected by shutdown; configured with `java.util.concurrent.ForkJoinPool.common.*` properties.
- Common pool users: parallel streams, default `CompletableFuture` async methods, `Arrays.parallelSort`.
- Parallel streams: `Spliterator` splits source; good with arrays/ranges/large N × Q; bad with `LinkedList`, `iterate`, I/O, small data, ordered `limit`/`findFirst`.
- Lambdas: non-interfering, stateless, associative reductions with true identity; collect instead of mutating shared collections; `forEachOrdered` for order.
- Blocking holds a worker; `ManagedBlocker` (`isReleasable`, `block`) + `managedBlock` lets the pool compensate with spares (limit `maximumSpares`, default 256).
- j.u.c locks/queues and `CompletableFuture.join` already use managed blocking; `synchronized`, `sleep`, socket I/O and JDBC do not.

## Key takeaways {#key-takeaways}

- ForkJoinPool keeps all cores busy on recursive work by letting idle workers steal large tasks from busy ones.
- Write fork/join tasks with a threshold and the fork-one, compute-the-other, join order; anything else wastes parallelism.
- The common pool is a JVM-wide shared resource sized for computation; blocking on it harms unrelated code.
- Parallel streams are fork/join underneath: they help only for large, splittable, CPU-bound pipelines with side-effect-free lambdas.
- When a fork/join task must block on something the pool cannot see, use `ManagedBlocker`; when most work blocks, use a different executor.
