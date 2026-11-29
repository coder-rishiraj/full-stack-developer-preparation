---
summary: Virtual threads, final since Java 21, are threads managed by the JVM rather than the operating system, cheap enough to create one for every task. You will learn how they run on a small set of carrier threads, why they let plain blocking code scale to huge numbers of concurrent I/O operations, where they do not help, and how pinning, ThreadLocal and observability change between JDK versions.
difficulty: advanced
minutes: 70
objectives:
  - Explain how virtual threads mount and unmount on carrier threads and why blocking I/O no longer wastes an OS thread
  - Apply the one-virtual-thread-per-task model and limit access to scarce resources with a Semaphore instead of a pool
  - Decide when virtual threads help (blocking I/O) and when they do not (CPU-bound work)
  - Diagnose pinning on JDK 21–23 and explain what JDK 24 (JEP 491) changed
  - Use JFR events and JSON thread dumps to observe virtual threads, and avoid ThreadLocal pitfalls
---

## Introduction

A typical Java web service handles each request on its own thread. The request handler calls a database, waits about 20 ms, calls another service, waits 50 ms, and returns. Almost all of its life is spent waiting. That **thread-per-request** style is easy to write, read and debug, because the code runs top to bottom and a stack trace shows exactly where a request is.

Its weakness is cost. Before Java 21 every `java.lang.Thread` was a **platform thread**: a thin wrapper around an operating-system (OS) thread. OS threads are expensive: each reserves a stack (1 MB of address space by default on 64-bit Linux), creating one is a system call, and the OS scheduler slows down when tens of thousands exist. So servers cap them in a pool of, say, 200. With 200 threads each spending 95% of its time waiting, the server can handle only 200 requests at once, while its CPU sits mostly idle. To go further, teams rewrote code in an asynchronous style (`CompletableFuture` chains, reactive frameworks like WebFlux), which uses few threads but makes code harder to write, debug and profile.

**Virtual threads** remove that trade-off. A virtual thread is a `java.lang.Thread` implemented by the JVM rather than the OS. It costs a few hundred bytes to a few kilobytes of heap, and creating one is about as cheap as creating an ordinary object. When a virtual thread blocks, for example on a socket read, the JVM parks it and reuses the underlying OS thread for other work. You keep the simple blocking style and gain the scalability of asynchronous code. Virtual threads were developed in Project Loom, previewed in Java 19 and 20, and became a final feature in **Java 21** (JEP 444).

This lesson explains how they work, how to use them, and where their limits are. It ends with the version-specific details that matter in production: pinning, which changed substantially in JDK 24, and how to observe millions of threads.

## Before you start

- [[c3-processes-vs-threads]] — what an OS thread is and why context switches cost time.
- [[c3-thread-pools]] and [[c3-executors]] — `ExecutorService`, `submit`, and why platform threads are pooled.
- [[c3-synchronization]] — `synchronized` and monitors, needed for the pinning section.
- [[c3-semaphore]] — permits and `acquire`/`release`, used to limit concurrency.
- [[c3-threadlocal]] — what `ThreadLocal` does, for the ThreadLocal section.

## The intuition

Think of a restaurant. Platform threads are like assigning one waiter to each table for the whole meal: the waiter stands beside the table while the kitchen cooks, doing nothing. You can only seat as many tables as you have waiters. Virtual threads are like waiters who take an order, hand it to the kitchen, and go to serve other tables until the food is ready. The tables (virtual threads) are cheap and numerous; the waiters (OS threads, called **carriers**) are few and always busy with something useful.

The analogy shows the limit too. If every table orders something the waiter has to prepare personally at the table, such as carving a roast, extra tables do not help; you need more waiters. That is CPU-bound work, and virtual threads do not make it faster.

## Creating and running virtual threads

A virtual thread is still a `Thread`. All the usual APIs work: `join`, `interrupt`, `sleep`, `ThreadLocal`, `synchronized`, locks, and stack traces. Only the creation API differs.

```java title="VirtualBasics.java"
public class VirtualBasics {
    public static void main(String[] args) throws InterruptedException {
        Thread vt = Thread.ofVirtual().name("vt-demo").start(() -> {
            Thread me = Thread.currentThread();
            System.out.println("virtual=" + me.isVirtual()
                    + " daemon=" + me.isDaemon()
                    + " priority=" + me.getPriority());
        });
        vt.join();
        Thread pt = Thread.ofPlatform().name("pt-demo").start(() -> {});
        pt.join();
        System.out.println("platform thread virtual=" + pt.isVirtual());
    }
}
```

```output
virtual=true daemon=true priority=5
platform thread virtual=false
```

The output shows two fixed properties. Virtual threads are always **daemon** threads, so they do not keep the JVM alive; that is why the example calls `join()`. Their priority is always `NORM_PRIORITY` (5), and `setPriority` has no effect. Other ways to create them are `Thread.startVirtualThread(runnable)`, `Thread.ofVirtual().factory()` for a `ThreadFactory`, and, most commonly, `Executors.newVirtualThreadPerTaskExecutor()`.

Printing a virtual thread while it runs gives something like `VirtualThread[#30,vt-demo]/runnable@ForkJoinPool-1-worker-1`. The part after `@` names the carrier it is currently running on, which leads to the core mechanism.

## Mounting, Unmounting & Carrier Threads {#c3-vt-carriers}

A **carrier thread** is a platform thread that the JVM uses to run virtual threads. Running a virtual thread on a carrier is called **mounting** it; taking it off is **unmounting**. A virtual thread is only executing while it is mounted, and a carrier runs only one virtual thread at a time. The relationship is many-to-few: thousands or millions of virtual threads share a handful of carriers.

### The scheduler

The carriers belong to the virtual-thread **scheduler**, which by default is a dedicated `ForkJoinPool` working in first-in-first-out mode (it is not the common pool used by parallel streams). Its parallelism, the number of carriers normally running at once, defaults to the number of available processors. Three system properties tune it: `jdk.virtualThreadScheduler.parallelism`, `jdk.virtualThreadScheduler.maxPoolSize` (default 256, the ceiling when the scheduler temporarily adds carriers, described below) and `jdk.virtualThreadScheduler.minRunnable`. In JDK 21 you cannot plug in your own scheduler.

### What happens when a virtual thread blocks

Here is the life of one virtual thread that makes a blocking socket read:

1. The thread is started and placed in the scheduler's queue.
2. A free carrier takes it and **mounts** it: the virtual thread's stack frames become the frames that the carrier executes.
3. The code calls `socket.getInputStream().read()`. No data has arrived yet.
4. Inside the JDK, the socket is in non-blocking mode. Instead of blocking the OS thread, the JDK registers interest in the socket with an internal poller (built on `epoll` on Linux, `kqueue` on macOS) and **parks** the virtual thread.
5. Parking **unmounts** it: the virtual thread's stack frames are copied from the carrier's stack into a stack-chunk object on the Java heap. The carrier is now free and immediately picks up another virtual thread.
6. When data arrives, the poller **unparks** the virtual thread, which goes back into the scheduler's queue.
7. Some carrier, not necessarily the same one, mounts it again. The frames are copied back (lazily, a few at a time), and `read()` returns as if the thread had blocked normally.

```mermaid title="A virtual thread blocking on a socket read"
sequenceDiagram
    participant VT as Virtual thread
    participant C1 as Carrier 1
    participant P as I/O poller
    participant C2 as Carrier 2
    C1->>VT: mount and run
    VT->>P: read() with no data: register socket
    VT-->>C1: park, frames copied to heap
    Note over C1: Carrier 1 runs other virtual threads
    P->>VT: data ready: unpark
    C2->>VT: mount and continue inside read()
```

From the program's point of view nothing unusual happened: `read()` blocked and returned. From the OS's point of view no OS thread was ever blocked. This is how the JVM turns blocking code into the same non-blocking I/O that asynchronous frameworks use, without changing your code.

### Why virtual threads are cheap

A platform thread's stack is a fixed region of native memory sized for the worst case. A virtual thread's stack lives on the heap as stack-chunk objects that hold only the frames actually in use, and grows and shrinks as the call depth changes. A virtual thread blocked a few frames deep uses well under a kilobyte for its frames plus a small `Thread` object, and the garbage collector reclaims it when it finishes. Starting one involves no system call. That is why creating a million is practical, while a million platform threads would exhaust the OS.

The heavy work is not removed, only shared: the carriers are still platform threads with real stacks, and the copying of frames on unmount and remount costs some CPU. For I/O-bound work this cost is small compared with the waiting it saves.

### When the carrier cannot be released

Not every blocking operation can unmount. Two cases matter:

- **Pinning**: the virtual thread is in a state where its frames cannot be moved off the carrier, so it blocks *with* the carrier. What causes pinning depends on the JDK version; see [[c3-vt-pinning]].
- **Operations the JDK cannot make non-blocking**: on most operating systems, file-system I/O (`FileInputStream.read`, `Files.readAllBytes`) has no readiness notification, so the virtual thread blocks its carrier. The scheduler **compensates** by temporarily adding a carrier, up to `maxPoolSize`, so other virtual threads keep running. `Object.wait()` was handled the same way in JDK 21–23.

Compensation keeps the system running but means carriers can briefly exceed the processor count. If many virtual threads spend time in such operations, you are effectively back to one OS thread per blocked task.

> [!NOTE] Virtual threads and thread identity
> A virtual thread may resume on a different carrier after every blocking call. Code must never depend on which carrier it runs on, and `Thread.currentThread()` always returns the virtual thread, never the carrier.

## One Virtual Thread per Task — Do Not Pool {#c3-vt-per-task}

The **one virtual thread per task** model means you create a fresh virtual thread for every unit of concurrent work, such as each request, each outbound call or each message, and let it end when the task ends. You do not keep a pool of virtual threads and reuse them.

This reverses a habit. Platform threads are pooled because they are expensive to create and because a pool's size limits how many exist. Neither reason applies to virtual threads: creating one costs about as much as allocating a small object, and the number that can exist is limited only by heap. A pool of virtual threads adds a queue and a size limit while saving nothing. Worse, a fixed-size pool brings back exactly the concurrency cap that virtual threads were meant to remove.

The tool for this model is `Executors.newVirtualThreadPerTaskExecutor()`. It looks like an `ExecutorService`, but each `submit` starts a new virtual thread; there is no queue and no worker reuse.

```java title="ManyVirtual.java"
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class ManyVirtual {
    public static void main(String[] args) {
        AtomicInteger done = new AtomicInteger();
        long start = System.nanoTime();
        // One new virtual thread per task; close() waits for all of them to finish.
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 10_000; i++) {
                executor.submit(() -> {
                    Thread.sleep(Duration.ofSeconds(1));   // stands in for a blocking call
                    done.incrementAndGet();
                    return null;
                });
            }
        }
        long ms = (System.nanoTime() - start) / 1_000_000;
        System.out.println("completed: " + done.get());
        System.out.println("finished in under 3 s: " + (ms < 3_000));
    }
}
```

```output
completed: 10000
finished in under 3 s: true
```

Ten thousand tasks that each block for one second finish in a little over one second in total, because all 10,000 wait at the same time while a few carriers handle the brief bursts of work. With a fixed pool of 200 platform threads, the same program would take about 50 seconds (10,000 / 200 batches of one second each). The `try`-with-resources block matters: `ExecutorService` is `AutoCloseable` since Java 19, and `close()` waits for all submitted tasks to finish, so the counts are read only after every task has completed.

The lambda returns `null` so that it is a `Callable`, whose `call()` may throw checked exceptions such as the `InterruptedException` from `sleep`. A `Runnable` lambda would have to catch it.

### What changes in your design

If threads no longer limit concurrency, something else must, and you have to make it explicit:

- **Limits move to the resources.** Pool size used to cap how many concurrent database calls you made, by accident. With virtual threads, 10,000 concurrent requests can mean 10,000 concurrent database calls unless something stops them. Use a connection pool size, a `Semaphore`, or a rate limiter; see [[c3-vt-semaphore]].
- **Configuration becomes simpler.** Spring Boot 3.2 and later run request handling, `@Async` methods and several other executors on virtual threads when `spring.threads.virtual.enabled=true` is set (on Java 21+). Tomcat and Jetty then create a virtual thread per request.
- **Structure lifetimes.** One virtual thread per subtask works best with a clear owner that waits for subtasks and cancels them on failure. That is the job of structured concurrency (a preview API through JDK 26); see [[c3-structured-concurrency]].

You can still use a `ThreadFactory` from `Thread.ofVirtual().name("worker-", 0).factory()` if you want named virtual threads with an existing executor type, for example `Executors.newThreadPerTaskExecutor(factory)`. What you should not do is pass a virtual-thread factory to `Executors.newFixedThreadPool(n, factory)` as a way to limit concurrency: it caps the number of tasks in progress at n, queues the rest, and throws away the main benefit.

> [!MISTAKE] Pooling virtual threads to "save" them
> A fixed pool of virtual threads adds a queue and a concurrency cap and saves nothing, because creating a virtual thread is cheap. Create one per task and limit the scarce resource directly.

## Blocking I/O with Synchronous Code {#c3-vt-blocking-io}

The practical promise of virtual threads is that **plain synchronous blocking code scales**. You write a request handler as a straight sequence of calls, each of which blocks until its result is ready, and the JVM makes the waiting cheap. You do not need callbacks, `CompletableFuture` chains or reactive operators to handle high concurrency.

Compare two versions of the same handler that fetches a user and their orders from two services. The asynchronous version, written to avoid blocking scarce platform threads:

```java title="AsyncStyle.java (fragment)"
CompletableFuture<Page> page(long id) {
    return client.fetchUserAsync(id)
            .thenCompose(user -> client.fetchOrdersAsync(user.accountId())
                    .thenApply(orders -> new Page(user, orders)))
            .exceptionally(ex -> Page.error(ex));
}
```

The synchronous version, run on a virtual thread:

```java title="BlockingStyle.java (fragment)"
Page page(long id) {
    try {
        User user = client.fetchUser(id);                  // blocks; carrier is released
        List<Order> orders = client.fetchOrders(user.accountId());
        return new Page(user, orders);
    } catch (IOException e) {
        return Page.error(e);
    }
}
```

Both fragments assume a `client` with blocking and asynchronous variants of the same calls. The second is ordinary Java: `try`/`catch` works, a debugger steps through it line by line, a stack trace on failure shows `page` calling `fetchOrders`, and a profiler attributes time to the right method. With virtual threads, the two versions handle comparable concurrency for I/O-bound work, because the blocking calls unmount the virtual thread instead of holding an OS thread.

### Which blocking operations unmount

For this to work, the blocking call must be one the JDK can turn into a park. In current JDKs that includes:

- Socket and network I/O in `java.net` and `java.nio.channels` (`Socket`, `ServerSocket`, `SocketChannel`, datagram sockets), which also covers `java.net.http.HttpClient` and JDBC drivers that talk over sockets.
- `Thread.sleep`, `LockSupport.park`, and everything built on them: `ReentrantLock`, `Semaphore`, `CountDownLatch`, `BlockingQueue.take`, `Future.get`, `CompletableFuture.join`.
- `synchronized` and `Object.wait()` from JDK 24 onwards (JEP 491). On JDK 21–23 these pin; see [[c3-vt-pinning]].

Operations that still hold the carrier include file I/O on most platforms (compensated by an extra carrier, as described in [[c3-vt-carriers]]), native methods and foreign-function calls that block, and code in a class initialiser.

### JDBC and libraries

JDBC is blocking by design, which makes it a good fit: each query blocks a virtual thread, not a carrier. Two caveats apply. First, on JDK 21–23, drivers or connection pools that block inside `synchronized` blocks pin carriers; several popular drivers and pools released versions that replaced `synchronized` with `ReentrantLock` for this reason, so on those JDK versions keep libraries current. Second, the connection pool still limits concurrency: with a pool of 20 connections, at most 20 queries run at once and the other virtual threads wait for a connection, cheaply. That is usually what you want, because the database is the real bottleneck.

### Virtual threads versus reactive code

Reactive stacks (Project Reactor, WebFlux, RxJava) achieve the same I/O scalability with a small fixed set of threads and an event-driven API. Virtual threads make that scalability available to ordinary blocking code, so for a new I/O-bound service the simpler style is usually the better choice. Reactive libraries still offer things virtual threads do not: built-in backpressure for streams, operators for combining event streams, and a mature ecosystem for streaming protocols. Virtual threads do not make a reactive codebase obsolete overnight, but they remove the main reason most services adopted one.

## Semaphore for Resource Concurrency Limits {#c3-vt-semaphore}

With virtual threads, a **`Semaphore` is the standard way to limit how many tasks use a scarce resource at the same time**. The resource might be a downstream service that tolerates 10 concurrent calls, a licence that allows 5 sessions, or a memory-hungry operation you can afford only 4 of at once. A semaphore holds a fixed number of permits; `acquire()` takes one, waiting if none are free, and `release()` returns it. The general API is covered in [[c3-semaphore]].

With platform threads, a bounded pool did this job as a side effect: a pool of 10 threads could make at most 10 calls at once. With one virtual thread per task, there is no such cap, so the limit must be written down explicitly, next to the resource it protects. That is an improvement: the limit now describes the resource, not the thread pool, and different resources can have different limits within the same request.

```java title="LimitedCalls.java"
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;

public class LimitedCalls {
    // The downstream service tolerates at most 10 concurrent calls.
    static final Semaphore permits = new Semaphore(10);
    static final AtomicInteger inFlight = new AtomicInteger();
    static final AtomicInteger maxSeen = new AtomicInteger();

    public static void main(String[] args) {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 1_000; i++) {
                executor.submit(LimitedCalls::callDownstream);
            }
        }
        System.out.println("tasks: 1000, max concurrent calls: " + maxSeen.get());
    }

    static Void callDownstream() throws InterruptedException {
        permits.acquire();          // the virtual thread unmounts while it waits
        try {
            int now = inFlight.incrementAndGet();
            maxSeen.accumulateAndGet(now, Math::max);
            Thread.sleep(20);       // stands in for the remote call
            inFlight.decrementAndGet();
        } finally {
            permits.release();
        }
        return null;
    }
}
```

```output
tasks: 1000, max concurrent calls: 10
```

All 1,000 tasks start immediately as virtual threads, but only 10 are ever inside the protected section. The other 990 wait in `acquire()`, which parks them, so they hold no carrier and cost only their small heap footprint. The maximum is exactly 10 because the semaphore guarantees it can never exceed 10, and with 20 ms calls the waiting tasks quickly fill all 10 slots. `release()` is in `finally` so that a failed call still returns its permit; a leaked permit permanently shrinks the limit.

### Why not use a pool for this?

A fixed pool of 10 platform threads gives the same concurrency limit, but each waiting task sits in the pool's queue instead of in its own thread, so it has no stack and no context. The calling code has to deal with `Future`s and lose the straight-line style. A semaphore keeps every task as an ordinary blocking thread, and you can apply different limits at different points in the same call path.

### Practical details

- **Bound the wait.** `tryAcquire(timeout, unit)` returns `false` if no permit becomes free in time. In services this is usually better than waiting indefinitely: return an error or a fallback rather than letting thousands of virtual threads pile up. Thousands of parked virtual threads are cheap, but each one is probably a user waiting for a response.
- **Fairness.** `new Semaphore(10, true)` hands permits out in arrival order, which bounds the wait of each task at some throughput cost; see [[c3-fairness-throughput]].
- **Connection pools already are semaphores.** A JDBC connection pool of size 20 limits concurrent queries to 20. You do not need an extra semaphore in front of it unless you want a different limit or a shorter timeout.
- **Limit concurrency, not rate.** A semaphore caps calls in progress, not calls per second. If a service has a rate limit, use a rate limiter.

## Why Virtual Threads Do Not Speed CPU Work {#c3-vt-cpu-bound}

Virtual threads make **waiting** cheap. They do not make **computing** faster, and they do not add CPU capacity. A task that spends its time calculating, such as resizing images, parsing large documents, hashing, compressing or running a numeric simulation, needs a CPU core for the whole of its run, and the machine has a fixed number of cores.

The reasoning is a matter of counting. The scheduler runs at most about as many virtual threads at once as there are carriers, which defaults to the number of processors. On an 8-core machine, 8 CPU-bound tasks keep all 8 cores busy whether they run on 8 platform threads or 8 virtual threads. Starting 10,000 CPU-bound virtual threads does not run 10,000 computations at once; it runs 8 at a time while the others wait in the scheduler's queue, and the total time is the same as running them on a fixed pool of 8 platform threads, or slightly worse because of extra scheduling overhead.

There is also a fairness problem. The virtual-thread scheduler does not **time-slice**: a mounted virtual thread keeps its carrier until it blocks or finishes. The OS scheduler, by contrast, preempts platform threads every few milliseconds. If CPU-bound virtual threads occupy all carriers for seconds at a time, I/O-bound virtual threads that became ready, for example because a database response arrived, wait for a carrier and their latency suffers. In a mixed service, long computations on virtual threads can therefore hurt the latency of the I/O work that virtual threads are meant to help.

The right tools for CPU-bound work remain those designed for it:

- A **fixed pool of platform threads**, sized near the number of cores; see [[c3-pool-sizing]].
- **`ForkJoinPool`** and parallel streams for divide-and-conquer computations, which split work into chunks and balance them by work stealing; see [[c3-forkjoin]].

A common structure is to handle requests on virtual threads and hand heavy computations to a bounded platform pool, waiting on the result:

```java title="MixedWork.java (fragment)"
// Sized for the CPU, shared by all requests.
static final ExecutorService cpuPool =
        Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());

Thumbnail handle(Request req) throws Exception {
    byte[] original = storage.download(req.imageId());      // I/O: cheap wait
    Future<Thumbnail> resized = cpuPool.submit(() -> Images.resize(original));
    return resized.get();                                   // virtual thread parks here
}
```

The virtual thread downloads the image (I/O, so it unmounts while waiting), hands the resize to a CPU pool, and parks on `get()`. The CPU pool keeps the number of concurrent resizes equal to the number of cores, and the carriers stay free for other requests' I/O.

How do you tell which kind of work you have? Profile it, or measure the ratio of wait time to compute time per task. Brian Goetz's pool-sizing formula expresses the same idea: useful threads ≈ cores × (1 + wait time / compute time). When wait time dominates, the ideal thread count is very large, and virtual threads provide it. When compute time dominates, the ideal count is close to the number of cores, and extra threads of any kind add nothing.

## ThreadLocal Cost & Context {#c3-vt-threadlocal}

A **`ThreadLocal`** gives each thread its own copy of a value. Virtual threads support `ThreadLocal` and `InheritableThreadLocal` fully, so existing code keeps working. What changes is the **cost model**: patterns that made sense with a few hundred long-lived pooled threads become wasteful, or harmful, with millions of short-lived ones.

### Per-thread caches no longer cache

A common pre-Loom idiom uses a `ThreadLocal` to reuse an expensive object, such as a `SimpleDateFormat`, a large buffer or a parser, across all tasks that run on the same pooled thread. With 200 pool threads, you create 200 objects and reuse each one thousands of times. With one virtual thread per task, every task has a brand-new thread, so every task creates its own object and throws it away.

```java title="ThreadLocalCost.java"
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class ThreadLocalCost {
    static final AtomicInteger buffersCreated = new AtomicInteger();
    // A per-thread cache: sensible with 200 pooled threads, useless with one thread per task.
    static final ThreadLocal<byte[]> BUFFER = ThreadLocal.withInitial(() -> {
        buffersCreated.incrementAndGet();
        return new byte[64 * 1024];
    });

    public static void main(String[] args) {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 10_000; i++) {
                executor.submit(() -> BUFFER.get().length);
            }
        }
        System.out.println("tasks: 10000, 64 KiB buffers allocated: " + buffersCreated.get());
    }
}
```

```output
tasks: 10000, 64 KiB buffers allocated: 10000
```

The "cache" allocated 10,000 buffers, about 640 MB in total over the run, and reused none of them. If many of these virtual threads are alive at once, for instance blocked on I/O, all their buffers are alive too, which can exhaust the heap. The fixes are to drop the cache (allocation of short-lived objects is cheap for a modern GC), to use a thread-safe shared object (`DateTimeFormatter` instead of `SimpleDateFormat`), or to keep a small explicit object pool if the object really is expensive.

### Context propagation

The other use of `ThreadLocal` is carrying request context, such as a user id, a transaction or a trace id, down the call stack without passing it as a parameter. Frameworks rely on this heavily (Spring Security's `SecurityContextHolder`, logging Mapped Diagnostic Context (MDC), transaction synchronisation). This works on virtual threads because each request runs on its own virtual thread, but there are costs and pitfalls:

- **Mutability and leaks.** A `ThreadLocal` can be changed by any code at any depth, and must be cleaned up with `remove()`. On pooled threads, forgetting `remove()` leaked one request's context into the next; on per-task virtual threads the context dies with the thread, which removes that leak but not the mutability problem.
- **Inheritance copies.** An `InheritableThreadLocal` is copied into every child thread at creation. With fan-out of many subtasks per request, that copying is repeated many times. Virtual threads inherit inheritable thread-locals by default; `Thread.ofVirtual().inheritInheritableThreadLocals(false)` turns it off for threads that do not need it.
- **Memory at scale.** Each thread with thread-locals has its own map. A million virtual threads each holding a few context entries is a million maps.

**Scoped values** are the replacement designed for virtual threads. A `ScopedValue` is bound for the duration of a method call, is immutable within that call, is automatically unbound when the call returns, and is shared cheaply with child threads created by structured concurrency. They were previewed from Java 21 and became final in **Java 25** (JEP 506). See [[c3-scoped-values]] and [[c3-scoped-vs-threadlocal]].

```java title="ScopedValueExample.java (Java 25+, fragment)"
static final ScopedValue<String> REQUEST_ID = ScopedValue.newInstance();

void handle(Request req) {
    ScopedValue.where(REQUEST_ID, req.id()).run(() -> service.process(req));
}
// Anywhere below process(): REQUEST_ID.get() returns the id; outside run() it is unbound.
```

For code on Java 21 to 24, keep `ThreadLocal` for context, call `remove()` in `finally` where a thread may be reused, avoid large values, and avoid thread-local caches.

## Pinning: JDK 21–23 vs JDK 24+ {#c3-vt-pinning}

A virtual thread is **pinned** when it is in a state where the JVM cannot unmount it, so if it blocks, it blocks its carrier too. A pinned virtual thread behaves like a platform thread for the duration of the block: the carrier is unavailable to every other virtual thread. A small amount of short pinning is harmless. Frequent or long pinning under load can occupy every carrier, at which point all other virtual threads stop making progress, even those whose I/O is complete. In the worst case this looks like a deadlock: carriers are all held by pinned threads waiting for something that only an unmounted virtual thread can provide.

What causes pinning changed significantly between JDK versions, and advice written for Java 21 is partly obsolete on current JDKs.

### JDK 21–23: synchronized pins

In JDK 21, 22 and 23, a virtual thread is pinned when:

1. It runs inside a `synchronized` block or method, or calls `Object.wait()`; or
2. It runs a native method or a foreign function.

The first case was the important one. The JVM's monitor implementation recorded the owner of a monitor as the OS thread, so a virtual thread holding a monitor could not be moved to another carrier. Code like this pinned its carrier for the full duration of the network call:

```java title="PinnedOnJdk21.java (fragment)"
synchronized Response fetch(Request r) throws IOException {
    return httpClientBlockingCall(r);   // JDK 21-23: carrier blocked while waiting
}
```

The standard advice for those versions was: avoid blocking I/O while holding a monitor on hot paths, and where that is impossible, replace `synchronized` with `ReentrantLock`, which parks and unmounts normally. Many libraries (JDBC drivers, connection pools, HTTP clients) did exactly that. To find pinning, JDK 21–23 offered the system property `-Djdk.tracePinnedThreads=full` (or `=short`), which printed a stack trace when a pinned thread blocked, and the JFR event `jdk.VirtualThreadPinned` (see [[c3-vt-observability]]).

### JDK 24 and later: JEP 491

JDK 24 shipped **JEP 491, "Synchronize Virtual Threads without Pinning"**. The JVM's monitor implementation was changed to track virtual threads as monitor owners, so a virtual thread can now unmount while it holds a monitor, while it is blocked trying to enter one, and while it is in `Object.wait()`. In nearly all cases, `synchronized` no longer pins.

Consequences for code on JDK 24 and later:

- **Do not replace `synchronized` with `ReentrantLock` only for virtual threads.** Choose a lock for its features (timeouts, interruptibility, fairness, multiple conditions), as you would anyway; see [[c3-locks]].
- **`jdk.tracePinnedThreads` was removed** in JDK 24. Use the JFR event instead.
- **Pinning still happens** when a virtual thread blocks while a native frame is on its stack: inside a native method (JNI) or a foreign function called through the Foreign Function & Memory API that calls back into Java and blocks. It also happens when a virtual thread blocks inside a class initialiser, or waits for another thread to finish initialising a class. These cases are rare in typical service code.

| | JDK 21–23 | JDK 24+ |
|---|---|---|
| Blocking inside `synchronized` | Pins | Unmounts (nearly all cases) |
| `Object.wait()` | Pins; scheduler compensates with an extra carrier | Unmounts |
| Native method or foreign function on the stack | Pins | Pins |
| Blocking in a class initialiser | Pins | Pins |
| Diagnosing | `jdk.tracePinnedThreads`, JFR `jdk.VirtualThreadPinned` | JFR `jdk.VirtualThreadPinned` |

### Living with pinning

If you are on JDK 21 (a long-term-support release, so many production systems are), audit hot paths that block while holding monitors, upgrade libraries to virtual-thread-friendly versions, and check JFR for pinned events under load before rolling out virtual threads broadly. Upgrading to JDK 25, the next long-term-support release after 21, removes most of that work. On any version, treat a sudden throughput collapse on virtual threads, with all carriers busy and many virtual threads runnable, as a sign of pinning or of a saturated downstream resource.

> [!WARNING] Version-specific advice
> "Replace `synchronized` with `ReentrantLock` for virtual threads" was correct for JDK 21–23 and is obsolete on JDK 24+. When you read virtual-thread guidance, check which JDK it was written for.

## JFR & Thread-Dump Observability {#c3-vt-observability}

**Observability** for virtual threads means being able to see what they are doing in production: which are blocked and where, which pin their carriers, and whether the scheduler is keeping up. The classic tools were designed for a few hundred threads, so some of them behave differently with millions.

### Thread dumps

`jstack` and `jcmd <pid> Thread.print` list **platform threads only**. A virtual thread appears in them only indirectly, while it is mounted, through its carrier's stack. With a million virtual threads, a traditional text dump would be unreadable anyway.

The tool for virtual threads, added in JDK 21, is:

```bash
jcmd <pid> Thread.dump_to_file -format=json /app/threads.json
```

It writes all threads, including virtual threads, to a file (`-format=text` is the default; JSON is easier to process with tools). Virtual threads created through an executor such as `newVirtualThreadPerTaskExecutor()`, or a structured-concurrency scope, are grouped under that executor or scope in the output, so you can see, for example, that 9,500 threads in the request executor are parked in `SocketInputStream.read` and 500 are waiting in `Semaphore.acquire`. Grouping identical stacks and counting them is the main way to read such a dump. On JDK 21 the dump contains stacks but less lock information than a classic dump, so the deadlock section described in [[c3-deadlock-detection]] does not cover virtual threads.

Naming helps here as much as with platform threads. `Thread.ofVirtual().name("order-", 0)` produces `order-0`, `order-1`, and so on; unnamed virtual threads have an empty name and are identified only by their id.

### Java Flight Recorder events

Java Flight Recorder (JFR) is the JVM's built-in low-overhead event recorder. Start it with `-XX:StartFlightRecording` or `jcmd <pid> JFR.start`, and read recordings with `jfr print` or JDK Mission Control. The virtual-thread events are:

| Event | Default | What it records |
|---|---|---|
| `jdk.VirtualThreadPinned` | Enabled, threshold 20 ms | A virtual thread blocked while pinned, with the stack trace showing why |
| `jdk.VirtualThreadSubmitFailed` | Enabled | Starting or unparking a virtual thread failed, usually from resource exhaustion |
| `jdk.VirtualThreadStart` / `jdk.VirtualThreadEnd` | Disabled | Every start and end; high volume, enable briefly when needed |

`jdk.VirtualThreadPinned` is the most useful. Each event's stack trace points at the frame that caused the pin: a `synchronized` method on JDK 21–23, or a native frame on any version. For example:

```bash
jfr print --events jdk.VirtualThreadPinned /app/recording.jfr
```

Ordinary JFR events also work on virtual threads: method profiling samples, lock contention (`jdk.JavaMonitorEnter`, `jdk.ThreadPark`), socket reads and writes, and exceptions are attributed to the virtual thread that caused them. That is a real advantage over asynchronous code, where a profiler sees time spent in a callback but not which request it belonged to.

### What to monitor

- **Pinned events** by stack trace, especially on JDK 21–23.
- **Downstream saturation**: connection-pool wait time, semaphore wait time, and latency of outbound calls. With virtual threads, these become the limits, not thread counts.
- **Scheduler health**: if carriers are all busy and latency rises while CPU is low, suspect pinning or compensation from file I/O; if CPU is high, suspect CPU-bound work on virtual threads ([[c3-vt-cpu-bound]]).
- **Heap**: millions of parked virtual threads and their stacks and thread-locals live on the heap; a growing number of live virtual threads usually means a downstream dependency is slow and requests are piling up.

Metrics that counted threads lose their meaning: "active threads in the request pool" was a saturation signal for platform pools, but a virtual-thread-per-task executor has no fixed size to saturate. Replace such dashboards with measurements of the resources the threads are waiting for.

## In real systems

- **Web servers**: Spring Boot 3.2+ with `spring.threads.virtual.enabled=true` on Java 21 runs each request on a virtual thread in Tomcat or Jetty. Helidon 4's web server is built on virtual threads.
- **Outbound fan-out**: a request that calls five services can start five virtual threads and join them, a pattern that structured concurrency formalises.
- **Migration**: teams typically enable virtual threads, load-test, check JFR for pinning (on JDK 21–23), then add explicit limits on downstream resources that pool sizes used to protect implicitly.
- **Where teams keep platform threads**: CPU-heavy pools, threads that need a specific priority or must be non-daemon, and code that calls blocking native libraries.

## Trade-offs and alternatives

| Approach | Strengths | Weaknesses |
|---|---|---|
| Virtual threads | Simple blocking code; huge I/O concurrency; normal stack traces and profiling | No help for CPU work; pinning on JDK 21–23; resource limits must be explicit; thread-local caches stop working |
| Platform thread pool | Mature, bounded, time-sliced by the OS | Concurrency capped by thread count; memory per thread |
| `CompletableFuture` async | Few threads; composable | Harder to read, debug and profile; checked exceptions awkward |
| Reactive (Reactor, WebFlux) | Backpressure and stream operators; few threads | Steep learning curve; everything must be non-blocking; stack traces hard to read |

## Common mistakes

**Pooling virtual threads.** A fixed pool of virtual threads reintroduces the cap and queue they remove. Use one per task.

**Removing the implicit limits without replacing them.** A 200-thread pool used to cap concurrent database calls at 200. With virtual threads, add a semaphore or rely on a correctly sized connection pool.

**Running CPU-bound work on virtual threads.** It does not go faster and it can delay I/O-bound threads, because there is no time slicing. Use a platform pool sized to the cores.

**Thread-local caches of expensive objects.** Each task gets a new thread, so nothing is reused. Share a thread-safe object or drop the cache.

**Applying JDK 21 pinning advice on JDK 24+.** `synchronized` no longer pins in nearly all cases; do not rewrite locks only for that reason.

**Expecting virtual threads in `jstack`.** Use `jcmd <pid> Thread.dump_to_file`.

**Assuming virtual threads keep the JVM alive.** They are always daemon threads; join them or close the executor.

## Interview perspective

**"What is a virtual thread and how does it differ from a platform thread?"** A JVM-managed `Thread` scheduled onto a few carrier platform threads; cheap to create; unmounts on blocking. Platform threads wrap OS threads and are expensive. Mention daemon status and fixed priority for extra precision.

**"What happens when a virtual thread does a blocking socket read?"** The JDK registers the socket with a poller, parks the virtual thread, copies its frames to the heap, and frees the carrier; when data arrives, it is rescheduled, possibly on another carrier.

**"Should we pool virtual threads?"** No: creation is cheap and pooling caps concurrency. Limit resources with semaphores or connection pools.

**"What is pinning?"** Blocking while the virtual thread cannot unmount. On JDK 21–23 caused by `synchronized` and native frames; JEP 491 in JDK 24 removed monitor pinning in nearly all cases; native and foreign calls still pin. Detect with JFR `jdk.VirtualThreadPinned`.

**"Do virtual threads make CPU work faster?"** No: the number of cores bounds compute throughput, and the scheduler does not time-slice.

**Follow-up: "Virtual threads or reactive?"** Virtual threads for straightforward request/response I/O with simpler code; reactive where stream operators and backpressure are central.

```quiz
Q: A service on JDK 21 with virtual threads enabled shows low CPU, all carrier threads busy, and rising latency. Most request code calls a remote service inside a `synchronized` method. What is the most likely cause?
- [ ] The virtual-thread scheduler has run out of heap for stack chunks
- [x] The virtual threads are pinned: blocking inside `synchronized` holds the carrier on JDK 21-23
- [ ] Virtual threads cannot perform network I/O
- [ ] The service needs a larger fixed pool of virtual threads
> On JDK 21-23, a virtual thread blocking while it holds a monitor cannot unmount, so each blocked request occupies a carrier and the few carriers run out. JDK 24's JEP 491 removed this in nearly all cases. Network I/O normally unmounts, and pooling virtual threads would add a cap, not remove one.
```

```quiz
Q: You must ensure no more than 20 concurrent calls reach a fragile downstream API from a service that uses `newVirtualThreadPerTaskExecutor()`. What is the recommended approach?
- [ ] Replace the executor with `Executors.newFixedThreadPool(20, Thread.ofVirtual().factory())`
- [x] Guard the call with a `Semaphore` of 20 permits, acquired before and released in `finally` after the call
- [ ] Set `jdk.virtualThreadScheduler.parallelism=20`
- [ ] Use `Thread.setPriority` to slow down extra threads
> A semaphore limits exactly the resource that is scarce, and waiting virtual threads park cheaply. A fixed pool caps all work, not just these calls. Scheduler parallelism limits how many virtual threads run on CPU at once, not how many calls are in flight, since blocked threads unmount. Priorities have no effect on virtual threads.
```

```quiz
Q: Why does running 10,000 CPU-bound tasks on virtual threads not finish faster than running them on a fixed pool sized to the number of cores?
- [ ] Virtual threads run on a single carrier thread
- [ ] Virtual threads are interpreted rather than JIT-compiled
- [x] Compute throughput is limited by the number of cores, and carriers default to that number, so the extra threads only wait
- [ ] Virtual threads are time-sliced too often
> Each computation needs a core for its whole run; at most about one virtual thread per core is mounted at once, so the rest queue. Virtual threads are JIT-compiled like other code, there are several carriers, and the scheduler does not time-slice at all, which is why long computations can delay I/O work.
```

## Practice

1. Change `ManyVirtual` to use `Executors.newFixedThreadPool(200)` and measure how long 10,000 one-second tasks take. Explain the result with arithmetic.
2. Add a 50 ms `tryAcquire` timeout to `LimitedCalls` and count how many calls are rejected when each call takes 20 ms and when it takes 200 ms.
3. On JDK 21, write a program in which 1,000 virtual threads each call `Thread.sleep(100)` inside a `synchronized` block on their own object. Record it with `-XX:StartFlightRecording` and find the `jdk.VirtualThreadPinned` events. Repeat on JDK 24 or later and compare.
4. Replace the `ThreadLocal` buffer in `ThreadLocalCost` with a design that allocates at most a fixed number of buffers, and explain your choice.
5. Take a `jcmd <pid> Thread.dump_to_file -format=json` dump of `LimitedCalls` while it runs (add a longer sleep), and count how many virtual threads are waiting in `Semaphore.acquire`.

## Quick revision {#quick-revision}

- Virtual threads: final in Java 21 (JEP 444); `java.lang.Thread` implemented by the JVM; cheap (heap-allocated stack chunks, no system call); always daemon, priority fixed at 5.
- Create with `Thread.ofVirtual().start(r)`, `Thread.startVirtualThread(r)`, or `Executors.newVirtualThreadPerTaskExecutor()` (close() waits for tasks).
- Carriers: platform threads in a dedicated FIFO `ForkJoinPool`; parallelism defaults to available processors; `maxPoolSize` default 256 for compensation.
- Blocking socket I/O, sleep, and `j.u.c` waits park the virtual thread: frames copied to the heap, carrier freed, resumed later possibly on another carrier. File I/O usually holds the carrier, with compensation.
- One virtual thread per task; never pool them. Limits move to resources: `Semaphore`, connection pool size, rate limiters.
- No speed-up for CPU work: cores bound throughput; no time slicing, so long computations delay I/O threads. Use platform pools or `ForkJoinPool`.
- ThreadLocal works but per-thread caches stop caching; inheritance copies cost; scoped values (final in Java 25) are the replacement.
- Pinning: JDK 21–23 `synchronized`/`Object.wait()` and native frames; JDK 24+ (JEP 491) monitors no longer pin; native/foreign frames and class initialisers still do. `jdk.tracePinnedThreads` removed in 24.
- Observability: `jstack`/`Thread.print` show platform threads only; use `jcmd <pid> Thread.dump_to_file -format=json`; JFR `jdk.VirtualThreadPinned` (20 ms threshold), `jdk.VirtualThreadSubmitFailed`.

## Key takeaways {#key-takeaways}

- Virtual threads let plain blocking code scale to very high concurrency because blocking unmounts the virtual thread and frees its carrier.
- They are cheap enough to create one per task; pooling them is a mistake, and limits belong on the scarce resources themselves.
- They help I/O-bound work only; CPU-bound work still needs a pool sized to the cores.
- Pinning advice depends on the JDK: on 21–23 avoid blocking inside `synchronized` on hot paths, on 24+ only native frames and class initialisation remain a concern.
- Reassess `ThreadLocal` usage, and move context to scoped values where the JDK allows.
- Observe virtual threads with JSON thread dumps and JFR, and watch the downstream resources, since thread counts no longer signal saturation.
