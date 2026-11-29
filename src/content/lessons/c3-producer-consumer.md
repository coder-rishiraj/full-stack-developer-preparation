---
summary: The producer-consumer pattern puts a queue between the threads that create work and the threads that do it, so each side can run at its own pace. You will learn how Java's BlockingQueue implements the pattern, how to choose a queue and its methods, how to shut a pipeline down cleanly, and how a bounded queue turns overload into backpressure instead of an OutOfMemoryError.
difficulty: intermediate
minutes: 55
objectives:
  - Explain why a buffer between producers and consumers decouples their rates, and what happens when the buffer is full or empty
  - Implement a producer-consumer pipeline with BlockingQueue, and a bounded buffer by hand with wait/notifyAll
  - Choose between ArrayBlockingQueue, LinkedBlockingQueue and other queue types based on bounds, locking and memory
  - Compare the throwing, returning, blocking and timed queue methods and pick the right one for each situation
  - Design a clean shutdown with poison pills or interruption, and use a bounded queue to apply backpressure
---

## Introduction

Imagine a web service that accepts uploaded images and creates thumbnails. Accepting an upload takes a millisecond; resizing an image takes fifty. If the thread that accepts uploads also resizes them, every upload waits for the previous resize, and a burst of a hundred uploads makes the last user wait five seconds before the server even acknowledges the request.

The fix is to split the work in two. One group of threads, the **producers**, accept uploads and drop a "resize this" job into a shared waiting area. Another group, the **consumers**, take jobs out of that area and do the slow work. The waiting area is a **buffer**, almost always a queue. This arrangement is the **producer-consumer pattern**, and it solves three problems at once:

- **Rate decoupling.** Producers and consumers no longer run in lockstep. A burst of uploads lands in the queue, and the consumers work through it at their own speed.
- **Independent scaling.** If resizing is the bottleneck, you add consumer threads without touching the producer code.
- **Overload control.** If the queue has a maximum size, a full queue tells producers that the system is saturated. They can wait, slow down or refuse work. That signal is called **backpressure**.

The pattern is everywhere in backend systems. Every Java thread pool is a producer-consumer pipeline: the code calling `submit` is the producer, the pool's worker threads are the consumers, and the pool's work queue is the buffer ([[c3-executors]]). Logging frameworks with asynchronous appenders, metrics exporters, web crawlers that separate fetching from parsing, and batch importers all use the same shape. Across processes the buffer becomes a message broker such as Kafka or RabbitMQ, but the reasoning is the same.

This lesson teaches the pattern inside one Java Virtual Machine (JVM): the coordination problem, the `BlockingQueue` interface that solves it, how the two most common implementations differ, every way to insert and remove, how to stop a pipeline, and how bounded queues create backpressure.

## Before you start

- **Threads** — creating, starting and joining a `Thread`. See [[c3-thread-lifecycle]].
- **Race conditions and locks** — why two threads touching a shared collection need coordination. See [[c3-race-conditions]] and [[c3-synchronized]].
- **wait/notify** — the monitor-based way to make a thread sleep until a condition changes. See [[c3-wait-notify]]; this lesson revisits it briefly.
- **Interruption** — how `InterruptedException` asks a blocked thread to stop. See [[c3-interruption]].

## The intuition

Picture a bakery. Bakers (producers) put finished loaves on a shelf; shop assistants (consumers) take loaves from the shelf to customers. The shelf is the buffer.

Two situations need rules. When the **shelf is empty**, an assistant cannot take a loaf; the sensible thing is to wait until a baker puts one down, rather than walk back and forth checking every second. When the **shelf is full**, a baker cannot put down a loaf. The baker can wait for space, give up on that loaf, or put it somewhere else, but cannot pretend there is room.

A shelf with no maximum size sounds friendlier, but it hides a problem. If bakers produce faster than assistants sell for an hour, loaves pile up indefinitely. Nobody notices until the shop is buried. The full shelf is the early warning that tells bakers to slow down. In software, the pile is objects on the heap and the "buried shop" is an `OutOfMemoryError`.

The analogy stops working in one place: real bakers see the shelf. Threads do not see anything. A thread checking `queue.isEmpty()` and then calling `queue.remove()` can be overtaken by another thread between those two steps. That gap is why the pattern needs a queue that does its checks and its waits atomically.

## Why a plain queue is not enough

The obvious first attempt shares an `ArrayList` or `ArrayDeque` between threads. It fails in three separate ways.

First, ordinary collections are not thread-safe. Two producers calling `add` at once can corrupt the internal array or lose an element ([[c3-race-conditions]]).

Second, even with every call synchronized, "check then act" sequences break: a consumer sees `!isEmpty()`, another consumer removes the last item, and the first consumer's `remove()` throws `NoSuchElementException`. This is the [[c3-check-then-act]] problem.

Third, there is no way to wait efficiently. A consumer finding the queue empty can only loop and check again, burning a CPU core (a **busy-wait**), or sleep for a guess at the right time, which adds latency.

The classic hand-written answer uses one monitor lock for the queue and `wait`/`notifyAll` for sleeping until the state changes:

```java title="BoundedBuffer.java"
import java.util.ArrayDeque;
import java.util.Deque;

public class BoundedBuffer {
    private final Deque<Integer> items = new ArrayDeque<>();
    private final int capacity;

    BoundedBuffer(int capacity) { this.capacity = capacity; }

    public synchronized void put(int item) throws InterruptedException {
        while (items.size() == capacity) {   // while, not if: re-check after every wakeup
            wait();
        }
        items.addLast(item);
        notifyAll();                          // wake consumers (and any other waiters)
    }

    public synchronized int take() throws InterruptedException {
        while (items.isEmpty()) {
            wait();
        }
        int item = items.removeFirst();
        notifyAll();                          // a slot opened: wake producers
        return item;
    }

    public static void main(String[] args) throws InterruptedException {
        BoundedBuffer buffer = new BoundedBuffer(3);
        int[] total = new int[1];

        Thread producer = new Thread(() -> {
            try {
                for (int i = 1; i <= 1000; i++) buffer.put(i);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        Thread consumer = new Thread(() -> {
            try {
                for (int i = 1; i <= 1000; i++) total[0] += buffer.take();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });

        producer.start();
        consumer.start();
        producer.join();
        consumer.join();   // join gives main a happens-before edge to total[0]
        System.out.println("sum of taken items = " + total[0]);
    }
}
```

```output
sum of taken items = 500500
```

The buffer holds at most three items, yet a thousand pass through it and none are lost: 1 + 2 + … + 1000 = 500,500. Three details make it correct, and each is a classic interview question.

**The `while` loop around `wait()`.** When a waiting thread wakes, the condition it waited for may no longer hold. Another consumer may have taken the item first, or the thread may have woken for no reason at all (a [[c3-spurious-wakeup]], which the Java specification explicitly allows). With `if`, the thread would continue and call `removeFirst()` on an empty deque. With `while`, it checks again and goes back to waiting.

**`notifyAll` instead of `notify`.** Producers and consumers wait on the same monitor for *different* conditions. `notify` wakes one arbitrary waiter. If a consumer takes an item and its `notify` wakes another consumer instead of a waiting producer, that consumer finds the buffer still empty and waits again, and the producer that could make progress sleeps on. With enough threads, everyone ends up waiting: a lost wakeup. `notifyAll` wakes everyone; the `while` loops send back to sleep those who cannot proceed.

**Everything happens while holding the lock.** `wait` and `notifyAll` must be called inside `synchronized` on the same object (otherwise `IllegalMonitorStateException`), and the check and the action happen atomically, which closes the check-then-act gap. `wait()` releases the lock while sleeping and reacquires it before returning, which is what lets the other side make progress.

This works, but each detail is a bug waiting to happen, and `notifyAll` wakes threads that immediately go back to sleep. The standard library packages a better version of exactly this logic, with separate wait queues for "not empty" and "not full" ([[c3-lock-condition]]). That is `BlockingQueue`.

## BlockingQueue {#c3-blockingqueue}

`java.util.concurrent.BlockingQueue<E>` is a thread-safe queue that can make a thread **wait**: wait for an element to appear when the queue is empty, and wait for space to free up when the queue is full. It is the ready-made buffer for the producer-consumer pattern, and in production Java code it is the default answer whenever threads hand work to each other.

It extends `Queue<E>`, so it has the familiar `add`, `offer`, `poll` and `peek`, and adds the blocking operations `put` (wait for space, then insert) and `take` (wait for an element, then remove), plus timed versions of `offer` and `poll`. The full method family is covered in [[c3-offer-put-poll-take|offer/put & poll/take]].

Here is the bakery as a Java program. The queue holds at most two orders; one producer creates five and then a special "poison" marker that tells the consumer to stop (explained in [[c3-poison-pill|Poison Pill & Shutdown]]).

```java title="Pipeline.java"
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

public class Pipeline {
    // A sentinel compared by identity, so no real order can be mistaken for it.
    private static final String POISON = new String("POISON");

    public static void main(String[] args) throws InterruptedException {
        BlockingQueue<String> queue = new ArrayBlockingQueue<>(2);

        Thread producer = new Thread(() -> {
            try {
                for (int i = 1; i <= 5; i++) {
                    queue.put("order-" + i);   // waits while the queue holds 2 items
                }
                queue.put(POISON);             // "no more work" marker goes last
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "producer");

        Thread consumer = new Thread(() -> {
            try {
                while (true) {
                    String order = queue.take(); // waits while the queue is empty
                    if (order == POISON) break;
                    System.out.println("processed " + order);
                }
                System.out.println("consumer exiting");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "consumer");

        producer.start();
        consumer.start();
        producer.join();
        consumer.join();
        System.out.println("queue empty at end: " + queue.isEmpty());
    }
}
```

```output
processed order-1
processed order-2
processed order-3
processed order-4
processed order-5
consumer exiting
queue empty at end: true
```

Compare it with `BoundedBuffer`. There is no `synchronized`, no `wait`, no `notifyAll`, no `while` loop: the queue does all of that inside `put` and `take`. The output order is deterministic because there is one producer, one consumer and a First-In-First-Out (FIFO) queue, even though how far the producer runs ahead of the consumer varies from run to run.

A possible interleaving shows the blocking at work:

| Step | Producer | Consumer | Queue |
|---|---|---|---|
| 1 | `put(order-1)` | | `[1]` |
| 2 | `put(order-2)` | | `[1, 2]` |
| 3 | `put(order-3)` waits: full | | `[1, 2]` |
| 4 | (waiting) | `take()` returns order-1 | `[2]` |
| 5 | wakes, inserts order-3 | prints order-1 | `[2, 3]` |
| 6 | `put(order-4)` waits | `take()` returns order-2 | `[3]` → `[3, 4]` |
| … | `put(POISON)` | `take()` returns POISON, breaks | `[]` |

Four properties of the interface matter in practice.

**Nulls are forbidden.** Every implementation throws `NullPointerException` on a null element, because `poll` uses `null` to mean "nothing available". That is also why you cannot use `null` as a stop signal.

**Single operations are atomic; bulk ones may not be.** `put`, `take`, `offer` and `poll` are thread-safe and atomic. The bulk `Collection` methods `addAll`, `containsAll`, `retainAll` and `removeAll` are not guaranteed to be atomic unless an implementation says otherwise, so `addAll` can fail halfway after inserting some elements. `drainTo(collection, max)` removes up to `max` available elements in one call, which consumers use to process items in batches.

**The queue publishes objects safely.** The specification guarantees a memory-consistency effect: actions in a thread before it places an object into a `BlockingQueue` [[c3-happens-before|happen-before]] actions after another thread accesses or removes that object. A producer can build an ordinary mutable object, put it on the queue, and the consumer sees every field fully written, with no `volatile` or locks of its own. This is one of the main reasons to prefer a `BlockingQueue` over a home-made structure.

**Some implementations are bounded, some are not.** `remainingCapacity()` reports how many more elements fit; an unbounded queue reports `Integer.MAX_VALUE`.

The JDK ships several implementations. The two you will use most are compared in [[c3-array-vs-linked-blocking|ArrayBlockingQueue vs LinkedBlockingQueue]]; the rest exist for specific jobs:

| Implementation | Bound | Order | Use it for |
|---|---|---|---|
| `ArrayBlockingQueue` | Fixed, required | FIFO | General bounded buffer |
| `LinkedBlockingQueue` | Optional (default `Integer.MAX_VALUE`) | FIFO | High-throughput buffer; executors |
| `SynchronousQueue` | Zero: no storage | Direct handoff | A `put` waits until a `take` receives it |
| `PriorityBlockingQueue` | Unbounded | By priority | Jobs that must run most-urgent-first |
| `DelayQueue` | Unbounded | By delay expiry | Elements available only after their delay |
| `LinkedTransferQueue` | Unbounded | FIFO | `transfer` waits until a consumer receives the element |
| `LinkedBlockingDeque` | Optional | Both ends | Work stealing, LIFO processing |

`BlockingQueue` is the inter-thread version of a queue. For non-blocking concurrent queues such as `ConcurrentLinkedQueue`, which never wait and return `null` when empty, see [[c3-concurrent-queues]].

## ArrayBlockingQueue vs LinkedBlockingQueue {#c3-array-vs-linked-blocking}

`ArrayBlockingQueue` and `LinkedBlockingQueue` are the two general-purpose FIFO implementations of `BlockingQueue`. Both block on `put` when full and on `take` when empty, and both are correct for any producer-consumer pipeline. They differ in how they store elements, how they lock, and whether they have a bound by default, and those differences decide which one you should reach for.

### Storage

`ArrayBlockingQueue` stores elements in a fixed-size array allocated in the constructor, used as a **circular buffer**: a `takeIndex` and a `putIndex` chase each other around the array and wrap to zero at the end. A capacity is mandatory (`new ArrayBlockingQueue<>(1000)`) and can never change. Because the array exists from the start, inserting allocates nothing; the cost is that an `ArrayBlockingQueue` of capacity one million holds a one-million-slot array (about 4 MB of references with compressed pointers) even when empty.

`LinkedBlockingQueue` stores elements in a singly linked list of nodes. Each `put` allocates a node object and each `take` unlinks one, which creates garbage for the collector in proportion to throughput. Memory grows and shrinks with the number of queued elements.

### Locking

`ArrayBlockingQueue` uses **one** `ReentrantLock` for all operations, with two conditions: `notEmpty` (consumers wait on it) and `notFull` (producers wait on it). A producer and a consumer can never be inside the queue at the same moment.

`LinkedBlockingQueue` uses the **two-lock queue** algorithm: a `putLock` guarding the tail and a `takeLock` guarding the head, with the element count kept in an `AtomicInteger` so both sides can read it. A producer appending at the tail and a consumer removing from the head do not contend with each other. Under heavy traffic from both sides this usually gives higher throughput. Producers still contend with producers, and consumers with consumers.

Neither design is always faster. The array version has better memory locality and allocates nothing; the linked version allows more concurrency. Benchmarks vary with thread counts and hardware, so measure if the choice matters.

### Bounds: the important difference

`new LinkedBlockingQueue<>()` with no argument has a capacity of `Integer.MAX_VALUE`, about 2.1 billion. For practical purposes it is **unbounded**: `put` never blocks, and if producers outrun consumers the queue grows until the heap is exhausted. This is the queue inside `Executors.newFixedThreadPool`, which is why that factory is risky under overload ([[c3-work-queues]]). Always pass a capacity unless you have a separate mechanism limiting how much can be queued: `new LinkedBlockingQueue<>(10_000)`.

### Fairness

`ArrayBlockingQueue` has a constructor `ArrayBlockingQueue(capacity, fair)`. With `fair = true`, its lock is a fair `ReentrantLock`, so threads blocked in `put` or `take` are served in FIFO order of arrival rather than whoever wins the race. Fairness prevents a thread from waiting indefinitely but reduces throughput noticeably ([[c3-fairness-throughput]]). `LinkedBlockingQueue` has no fairness option. The default for both is non-fair.

### Choosing

| Question | `ArrayBlockingQueue` | `LinkedBlockingQueue` |
|---|---|---|
| Capacity required? | Yes | No (defaults to `Integer.MAX_VALUE`) |
| Memory when empty | Full array allocated | Almost none |
| Allocation per element | None | One node per `put` |
| Locks | One lock, two conditions | Separate put and take locks |
| Fairness option | Yes | No |
| `size()` cost | Constant time under lock | Constant time (atomic counter) |

A reasonable default: use `ArrayBlockingQueue` when you want a fixed, modest bound and predictable memory; use `LinkedBlockingQueue` **with an explicit capacity** when producers and consumers are both very busy or the bound is large and usually far from full. Never use the no-argument `LinkedBlockingQueue` constructor without deciding that unbounded growth is acceptable.

> [!MISTAKE] "LinkedBlockingQueue is the bounded one"
> Both can be bounded, but only `ArrayBlockingQueue` forces you to choose a bound. Code reviewers regularly find `new LinkedBlockingQueue<>()` in services that later failed with `OutOfMemoryError` during a traffic spike.

## offer/put & poll/take {#c3-offer-put-poll-take}

A `BlockingQueue` offers four different ways to insert and four ways to remove. They do the same thing when the queue has room or has an element. They differ only in what happens when the operation **cannot proceed immediately**: inserting into a full queue, or removing from an empty one. Choosing the method is choosing your failure behaviour.

| What happens if it cannot proceed | Insert | Remove | Examine |
|---|---|---|---|
| Throws an exception | `add(e)` | `remove()` | `element()` |
| Returns a special value | `offer(e)` → `false` | `poll()` → `null` | `peek()` → `null` |
| Blocks until possible | `put(e)` | `take()` | — |
| Blocks up to a timeout | `offer(e, time, unit)` → `false` | `poll(time, unit)` → `null` | — |

This program exercises each row on a queue with capacity two:

```java title="QueueMethods.java"
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

public class QueueMethods {
    public static void main(String[] args) throws InterruptedException {
        BlockingQueue<String> q = new ArrayBlockingQueue<>(2);

        System.out.println("offer a: " + q.offer("a"));
        System.out.println("offer b: " + q.offer("b"));
        System.out.println("offer c: " + q.offer("c"));          // full: false, no wait
        System.out.println("remaining capacity: " + q.remainingCapacity());

        try {
            q.add("c");                                           // full: throws
        } catch (IllegalStateException e) {
            System.out.println("add c threw: " + e.getMessage());
        }

        long start = System.nanoTime();
        boolean accepted = q.offer("c", 100, TimeUnit.MILLISECONDS);
        long waitedMs = (System.nanoTime() - start) / 1_000_000;
        System.out.println("timed offer c: " + accepted + " (waited >= 100 ms: "
                + (waitedMs >= 100) + ")");

        System.out.println("peek: " + q.peek());
        System.out.println("poll: " + q.poll());
        System.out.println("take: " + q.take());                 // an item exists, no wait
        System.out.println("poll on empty: " + q.poll());        // null, no wait
        System.out.println("timed poll on empty: " + q.poll(50, TimeUnit.MILLISECONDS));

        try {
            q.offer(null);
        } catch (NullPointerException e) {
            System.out.println("null element rejected: NullPointerException");
        }
    }
}
```

```output
offer a: true
offer b: true
offer c: false
remaining capacity: 0
add c threw: Queue full
timed offer c: false (waited >= 100 ms: true)
peek: a
poll: a
take: b
poll on empty: null
timed poll on empty: null
null element rejected: NullPointerException
```

Read the output against the table. `offer("c")` on a full queue returns `false` immediately. `add("c")` throws `IllegalStateException` with the message `Queue full`. The timed `offer` waits the full 100 milliseconds for a consumer that never comes and then gives up. On the removal side, `poll()` on an empty queue returns `null` immediately, and the timed `poll` returns `null` after 50 milliseconds. `take()` did not block here only because an element was present; on an empty queue with no producer it would wait forever.

### When to use each

**`put` and `take`** are for pipelines where waiting is the correct behaviour. A consumer thread whose only job is to process items should `take` in a loop: it sleeps without using CPU while there is no work. A producer that must not lose work, such as a file importer reading records, should `put`, so it slows down to the consumers' pace. Both throw `InterruptedException`, which is how another thread can stop them while they wait ([[c3-poison-pill|Poison Pill & Shutdown]]).

**`offer(e)` and `poll()`** never wait. Use `offer` when a full queue means the work should be dropped or handled another way, for example a metrics sampler that would rather lose a sample than stall a request thread. Use `poll` when a thread has other things to do and only wants an item if one is ready. A loop that calls `poll()` repeatedly with nothing else to do is a busy-wait; use `take` or a timed `poll` instead.

**Timed `offer` and `poll`** are the production compromise: wait a little, then take a fallback path. A request handler might call `offer(job, 50, MILLISECONDS)` and return HTTP 503 Service Unavailable if it fails, so a saturated system answers quickly instead of letting requests hang. A consumer might call `poll(1, SECONDS)` so that it wakes up regularly to check a shutdown flag or flush a partial batch.

**`add`, `remove` and `element`** come from the `Collection` and `Queue` interfaces. On a bounded queue, treating "full" as an exception is rarely right, because full is a normal state under load, not a bug. They are mostly useful where a full queue really does indicate a programming error.

> [!MISTAKE] Treating `poll()` like `take()`
> `poll()` with no arguments does not wait. A consumer written as `while (true) { Job j = queue.poll(); process(j); }` passes `null` to `process` the moment the queue is empty, or, with a null check, spins at 100 % CPU. Use `take()`, or `poll(timeout, unit)` if you need to wake periodically.

### Interruption

All four blocking methods (`put`, `take`, timed `offer`, timed `poll`) throw `InterruptedException` if the thread is interrupted while waiting, or was already interrupted when it called them. The right handling depends on who owns the thread. In a `Runnable` that has nowhere to rethrow, restore the flag with `Thread.currentThread().interrupt()` and exit the loop, as all examples here do, so that the code that started the thread can see the interruption. Swallowing it (an empty `catch`) makes the thread impossible to stop.

## Poison Pill & Shutdown {#c3-poison-pill}

A consumer looping on `take()` sleeps whenever the queue is empty. That is exactly right while the program runs, and exactly wrong when it is time to stop: the consumer cannot tell "no work right now" from "no work ever again". A **poison pill** is a special sentinel element that producers put on the queue to mean "there will be no more items; finish and exit". Because it travels through the same FIFO queue as the real work, it arrives after every item put before it, so consumers drain the real work first.

You saw a single pill in `Pipeline` above: the producer puts five orders and then `POISON`, and the consumer breaks out of its loop when it takes `POISON`. Two details in that code are deliberate.

**The pill must be distinguishable from real data.** `Pipeline` creates it with `new String("POISON")` and compares with `==`, so even a real order whose text happened to be `"POISON"` would not stop the consumer. In typed pipelines, a common approach is a dedicated constant of the element type (`static final Task POISON = new Task(...)`), or making the element a sealed interface with a `Stop` variant. You cannot use `null`, because `BlockingQueue` rejects null elements.

**The pill goes in after the last real item, by the producer that knows the work is finished.** If there are several producers, no single producer knows when everyone is finished. Coordinate them first, for example with a `CountDownLatch` or by joining the producer threads ([[c3-countdownlatch]]), and only then put the pills.

### One pill per consumer

A consumer that takes a pill exits without putting it back. With several consumers, each needs its own pill:

```java title="PoisonPerConsumer.java"
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;

public class PoisonPerConsumer {
    private static final Integer POISON = Integer.MIN_VALUE;
    private static final int CONSUMERS = 3;

    public static void main(String[] args) throws InterruptedException {
        BlockingQueue<Integer> queue = new LinkedBlockingQueue<>(10);
        AtomicInteger processed = new AtomicInteger();
        AtomicInteger sum = new AtomicInteger();

        Thread[] workers = new Thread[CONSUMERS];
        for (int w = 0; w < CONSUMERS; w++) {
            workers[w] = new Thread(() -> {
                try {
                    while (true) {
                        Integer n = queue.take();
                        if (n.equals(POISON)) return;    // each consumer eats exactly one pill
                        processed.incrementAndGet();
                        sum.addAndGet(n);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }, "consumer-" + w);
            workers[w].start();
        }

        for (int i = 1; i <= 100; i++) queue.put(i);
        for (int w = 0; w < CONSUMERS; w++) queue.put(POISON); // one pill per consumer

        for (Thread t : workers) t.join();
        System.out.println("processed = " + processed.get());
        System.out.println("sum = " + sum.get());
        System.out.println("all consumers stopped: "
                + java.util.Arrays.stream(workers).noneMatch(Thread::isAlive));
    }
}
```

```output
processed = 100
sum = 5050
all consumers stopped: true
```

Which consumer processes which number changes from run to run, but every number is processed exactly once and all three threads exit. Here the sentinel value `Integer.MIN_VALUE` is assumed never to appear as real data; that is a judgement about the domain, which is why an identity-compared object is safer when values are arbitrary.

Why does every real item get processed before any consumer stops? The pills were put after item 100, and the queue is FIFO, so all pills are behind all items. A consumer may take a pill while another consumer is still processing item 99, but no item remains *in the queue* behind a pill. If you put only one pill with three consumers, one consumer exits and the other two block in `take()` forever, and `join` never returns. An alternative is for a consumer to put the pill back before exiting, so it passes from consumer to consumer; that works but is easy to forget.

### Interruption as the other shutdown signal

A poison pill means **"finish what is queued, then stop"**, a graceful drain. Sometimes you need **"stop now"**: the application is shutting down, or the work has been cancelled. For that, interrupt the consumer threads. `take()` throws `InterruptedException`, the consumer leaves its loop, and any items still in the queue are abandoned (or drained into a list with `drainTo` for logging or retry).

| Signal | Queued work | Needs | Typical use |
|---|---|---|---|
| Poison pill | Processed first | A sentinel value; one per consumer | Batch jobs, pipelines that must finish |
| Interrupt | Abandoned (or drained) | Consumers that respond to interruption | Cancellation, fast shutdown |
| Flag + timed `poll` | Configurable | A `volatile boolean`, a poll timeout | Consumers that also flush on a timer |

When consumers run in an `ExecutorService` rather than raw threads, the executor's lifecycle methods map onto the same choices: `shutdown()` lets queued tasks finish, and `shutdownNow()` interrupts workers and returns the tasks that never started ([[c3-graceful-shutdown]]).

## Bounded Queues & Backpressure {#c3-bounded-backpressure}

A **bounded queue** has a fixed maximum number of elements. **Backpressure** is any mechanism by which a slow downstream stage pushes back on a fast upstream stage, so the upstream slows down or sheds work instead of overwhelming it. A bounded queue is the simplest backpressure mechanism there is: when consumers fall behind, the queue fills, and once it is full, producers cannot add more until consumers catch up.

### Why unbounded queues fail

Suppose producers generate 1,000 jobs per second and consumers finish 800. With an unbounded queue, the backlog grows by 200 jobs every second. Nothing fails at first, which is the danger: after ten minutes the queue holds 120,000 jobs. Two things now go wrong together.

**Latency grows without limit.** A new job waits behind the whole backlog. At 800 jobs per second, 120,000 queued jobs means a new job waits 150 seconds before a consumer even sees it. Long before that, the client that requested the work has timed out, so the system spends its capacity on jobs nobody is waiting for.

**Memory grows without limit.** Every queued job is a live object, plus whatever it references. Eventually the heap fills, garbage collection runs constantly and frees nothing, and the JVM fails with `OutOfMemoryError`, taking down every other feature in the process.

A queue can absorb a temporary burst. It cannot fix a sustained rate mismatch. Only two things fix that: make consumers faster, or make producers slower. Backpressure is the second.

### What a full bounded queue lets you do

When the queue is full, the producer must choose, and the method it calls encodes the choice:

| Strategy | Method | Effect on the producer | Good for |
|---|---|---|---|
| Block | `put` | Waits until space appears; runs at consumer speed | Batch imports, internal pipelines where nothing may be lost |
| Shed load | `offer` | Drops or rejects immediately | Telemetry, best-effort work |
| Bounded wait, then shed | `offer(e, t, unit)` | Waits briefly, then takes the fallback | Request handling with a latency budget |
| Run it yourself | Thread pools' `CallerRunsPolicy` | Submitting thread does the work, so it cannot submit more | Executors ([[c3-rejection-policies]]) |

This program shows shedding and blocking. A burst of six jobs meets a queue of capacity three, and the consumer is deliberately slow (200 ms per job) and starts only after the burst:

```java title="Backpressure.java"
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

public class Backpressure {
    public static void main(String[] args) throws InterruptedException {
        BlockingQueue<Integer> queue = new ArrayBlockingQueue<>(3);

        // Slow consumer: one item every 200 ms, started only after the burst.
        Thread consumer = new Thread(() -> {
            try {
                while (true) {
                    Integer job = queue.take();
                    if (job < 0) return;
                    Thread.sleep(200);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });

        int accepted = 0, shed = 0;
        for (int job = 1; job <= 6; job++) {
            // Wait at most 20 ms for space; if none, shed the job instead of piling up.
            if (queue.offer(job, 20, TimeUnit.MILLISECONDS)) {
                accepted++;
            } else {
                shed++;
                System.out.println("job " + job + " shed: queue full");
            }
        }
        System.out.println("accepted=" + accepted + " shed=" + shed);

        consumer.start();
        queue.put(-1);          // blocks until the consumer frees a slot: put waits
        consumer.join();
        System.out.println("drained, queue size = " + queue.size());
    }
}
```

```output
job 4 shed: queue full
job 5 shed: queue full
job 6 shed: queue full
accepted=3 shed=3
drained, queue size = 0
```

The first three jobs fill the queue. Jobs four to six each wait 20 ms for space that never comes and are shed: the producer learns about overload within milliseconds and can report it (in a web service, as HTTP 503 or 429 Too Many Requests). Then `put(-1)` demonstrates the blocking strategy: the queue is still full when `put` is called, so the main thread waits until the consumer has taken job 1 and frees a slot. The producer is held to the consumer's pace.

### Choosing the capacity

A bound is useful only if its size means something. Two ways to reason about it:

- **From latency.** If consumers process `r` items per second and an item may wait at most `t` seconds before it is useless, the queue should hold no more than about `r × t` items. With 800 jobs per second and a 2-second budget, a capacity of around 1,600 means anything accepted can still be served in time. This is Little's Law (items in the system = arrival rate × time in the system) applied to the queue.
- **From memory.** If each queued job holds 50 KB (say, an uploaded payload), 10,000 queued jobs is 500 MB. The bound must fit inside the heap you can spare.

Take the smaller of the two, then confirm with load tests and a metric on queue depth ([[c3-pool-metrics]]). A queue that is usually near full means consumers are under-provisioned; a queue that is always empty is fine, and its bound simply never matters.

### Backpressure across a whole system

A bounded queue only pushes back on the thread that writes to it. For the pressure to reach the real source, every stage must propagate it. If an HTTP handler blocks in `put` forever, the server's request threads all end up blocked, and the server stops accepting connections. That is backpressure too, but a crude one. Usually it is better to reject with a timed `offer` and let clients retry with backoff.

Other tools apply the same idea at other levels: reactive streams (Project Reactor, RxJava, the `java.util.concurrent.Flow` API since Java 9) make the consumer *request* `n` items so the producer never sends more than requested; message brokers let consumers pull at their own pace; TCP's receive window slows the sender when the receiver's buffer fills. The bounded `BlockingQueue` is the in-process version of the same principle.

> [!IMPORTANT] A queue is a shock absorber, not a capacity increase
> Buffers smooth out bursts shorter than the time it takes to fill them. If the average arrival rate exceeds the average processing rate, every queue eventually fills. Size the queue for the burst, and size the consumers for the average.

## How it works internally

All the blocking behaviour reduces to the lock-and-condition mechanism from [[c3-lock-condition]]. Simplified, `ArrayBlockingQueue.put` looks like this (the real code is in the JDK source of `java.util.concurrent.ArrayBlockingQueue`):

```java title="ArrayBlockingQueue (simplified)"
public void put(E e) throws InterruptedException {
    Objects.requireNonNull(e);
    lock.lockInterruptibly();                 // interruptible even while acquiring
    try {
        while (count == items.length) {
            notFull.await();                  // release lock, sleep until signalled
        }
        enqueue(e);                           // store, advance putIndex, count++
        notEmpty.signal();                    // wake one waiting consumer
    } finally {
        lock.unlock();
    }
}
```

This is the hand-written `BoundedBuffer` with two improvements. There are **two condition queues**: producers wait on `notFull` and consumers on `notEmpty`, so a `put` can wake exactly one consumer with `signal()` instead of waking every thread with `notifyAll()`. And the lock is acquired with `lockInterruptibly`, so an interrupt can stop a thread even before it gets the lock. `take` is the mirror image: wait on `notEmpty` while `count == 0`, dequeue, `notFull.signal()`.

Underneath, `ReentrantLock` and its conditions are built on `AbstractQueuedSynchronizer` ([[c3-aqs]]), and a waiting thread is parked with `LockSupport.park` ([[c3-locksupport]]). A blocked thread is in the `WAITING` or `TIMED_WAITING` state ([[c3-thread-states]]) and uses no CPU. In a thread dump, a consumer idling on an empty queue appears as `WAITING (parking)` inside `ArrayBlockingQueue.take`, which is normal and not a sign of a problem.

`LinkedBlockingQueue` follows the same pattern with two locks. One subtlety: after a `put`, the producer only holds the put lock, so to wake a consumer it briefly takes the take lock to signal `notEmpty`. To keep that rare, it signals only when the queue goes from empty to non-empty, and a consumer that takes an element and sees more remaining signals the next consumer itself (a cascading notify).

## In real systems

**Thread pools.** `ThreadPoolExecutor` is a producer-consumer pipeline with a `BlockingQueue` in the middle. Workers loop on `take()` (or `poll(keepAlive)` for non-core threads), and `execute` calls `offer` on the queue, not `put`, so a full queue triggers the pool's rejection policy instead of blocking the caller. Choosing that queue is the most important configuration decision for a pool ([[c3-work-queues]]).

**Asynchronous logging.** Logback's `AsyncAppender` puts log events on an `ArrayBlockingQueue` (default size 256) and a single worker thread writes them to the real appender. By default, when the queue is 80 % full it discards events at level INFO and below, and when completely full it blocks the logging thread unless `neverBlock` is set. These are exactly the shedding and blocking strategies above, configured per application. Log4j 2's asynchronous loggers use the LMAX Disruptor, a pre-allocated ring buffer that avoids locks on the hot path, for lower latency.

**Batch consumers.** Database writers commonly `take()` one item, then `drainTo(batch, 499)` to grab up to 499 more already queued, and write all of them in one batch insert. This keeps latency low when traffic is light and throughput high when it is heavy.

**Between services.** When producer and consumer are different processes, the in-memory queue becomes a broker (Kafka, RabbitMQ, SQS) that persists messages and survives restarts. The design questions stay the same: what happens when consumers fall behind, how big can the backlog get, and how do consumers stop cleanly.

## Trade-offs and alternatives

The pattern buys decoupling and burst absorption, and costs some latency (an item waits in the queue), memory (the backlog), and a little complexity in shutdown. Its main risk is that a queue hides problems: consumer lag is invisible until the queue fills, so production systems monitor queue depth.

| Approach | Strengths | Weaknesses |
|---|---|---|
| `BlockingQueue` | Correct, simple, safe publication included | One queue's lock can become a bottleneck at millions of operations per second |
| `wait`/`notifyAll` by hand | Teaches the mechanism; no dependencies | Easy to get subtly wrong; wakes threads needlessly |
| `SynchronousQueue` | No buffer: producer and consumer meet directly | No burst absorption at all |
| LMAX Disruptor | Very low latency; no allocation per event | More complex API; fixed-size ring |
| Reactive streams (`Flow`, Reactor) | Demand-based backpressure across async stages | Heavier programming model |
| Message broker | Durable, cross-process, replayable | Network hop; operational overhead |

Use an in-process `BlockingQueue` for handing work between threads in one JVM. Do not use it when losing the queued work on a crash is unacceptable (an in-memory queue disappears with the process) or when the producer genuinely needs the result synchronously, in which case a direct call or a `Future` is simpler ([[c3-futures]]).

## Common mistakes

**`if` instead of `while` around `wait()`.** A thread woken by `notifyAll` or a spurious wakeup proceeds even though the condition is false and fails on an empty buffer. Always loop: the condition is re-checked while holding the lock.

**`notify()` with producers and consumers on one monitor.** It can wake a thread of the wrong kind, which goes back to sleep and leaves the thread that could proceed asleep too. Use `notifyAll()`, or better, a `BlockingQueue` or separate `Condition`s.

**The no-argument `LinkedBlockingQueue`.** It is effectively unbounded. Pass a capacity.

**Polling in a loop.** `poll()` without a timeout returns `null` immediately. Loops built on it either crash on `null` or spin a CPU core. Use `take()` or a timed `poll`.

**One poison pill for several consumers.** Only one consumer exits; the rest wait forever and the program never terminates. Put one pill per consumer.

**Swallowing `InterruptedException`.** An empty `catch` keeps the loop running after someone asked it to stop. Restore the interrupt flag and exit.

**Checking `size()` or `isEmpty()` before acting.** Between the check and the action, another thread may change the queue. Use the atomic methods: `offer` tells you whether it inserted, `poll` tells you whether it removed.

## Interview perspective

**"Implement producer-consumer in Java."** Interviewers often want two answers. First, the production answer: a bounded `ArrayBlockingQueue`, producers calling `put`, consumers calling `take`, and a poison-pill or interrupt-based shutdown. Then, if asked to do it without `java.util.concurrent`, the `wait`/`notifyAll` bounded buffer. A strong answer explains the `while` loop (spurious wakeups and competing consumers), `notifyAll` (two conditions on one monitor), and that `wait` releases the lock.

**"Why bounded?"** Because a bound turns overload into a signal. Describe what happens with an unbounded queue under a sustained rate mismatch: latency and memory grow until timeouts and `OutOfMemoryError`. Then name the producer's options when the queue is full: block, shed, or timed wait.

**"`ArrayBlockingQueue` or `LinkedBlockingQueue`?"** One lock versus two locks, pre-allocated array versus per-node allocation, mandatory versus optional bound, and the trap of the default `Integer.MAX_VALUE` capacity.

**Follow-ups.** "How do you stop consumers?" (poison pill per consumer, or interrupt.) "How does the consumer see the producer's writes to the object?" (the `BlockingQueue` happens-before guarantee.) "Where else is this pattern?" (every `ThreadPoolExecutor`; async loggers; brokers.)

## Practice

1. Modify `Pipeline` to use two producers that each put five orders. Make sure exactly one poison pill is put, and only after both producers finish. (Hint: `join` both producer threads from `main`, then put the pill from `main`.)
2. Write a consumer that processes items in batches: `take()` one item, then `drainTo` up to nine more, and print each batch size. Feed it 25 items quickly and observe the batch sizes, which will vary with timing.
3. Replace `notifyAll()` with `notify()` in `BoundedBuffer` and run it with two producers and two consumers on capacity 1. Explain why it can hang, even if your runs happen not to.
4. A service receives 500 requests per second; each takes 4 ms on one of 4 worker threads, and a request is useless after 1 second. Is the system stable? What queue capacity would you choose, and why?

```quiz
Q: A consumer loop calls `queue.poll()` (no arguments) and processes the result. What happens when the queue becomes empty?
- [ ] The consumer blocks until a producer adds an item
- [x] `poll()` returns `null` immediately, so the loop either processes `null` or spins
- [ ] `poll()` throws `NoSuchElementException`
- [ ] The queue waits for a default timeout of one second
> `poll()` is the "special value" method: it returns `null` at once when nothing is available. Waiting is
> what `take()` does, and the timed `poll(time, unit)` waits up to a limit. Throwing on empty is
> `remove()`'s behaviour.
```

```quiz
Q: Three consumers loop on `take()` and exit on a poison pill. The producer puts 100 items and then one pill. What is the result?
- [ ] All three consumers exit after the 100 items
- [x] One consumer exits; the other two block in `take()` forever
- [ ] The pill is delivered to all three consumers at once
- [ ] The queue throws an exception because pills must equal the consumer count
> A queue delivers each element to exactly one taker. The consumer that takes the pill exits; the other two
> keep waiting for items that will never come. Put one pill per consumer, or have each consumer re-insert the
> pill before exiting.
```

```quiz
Q: Why can `new LinkedBlockingQueue<>()` cause an `OutOfMemoryError` under overload?
- [ ] It allocates its whole array up front
- [ ] It leaks nodes after `take()`
- [x] Its default capacity is `Integer.MAX_VALUE`, so `put` never blocks and the backlog can grow until the heap is full
- [ ] It does not support `put`, only `offer`
> Without a capacity argument the bound is about 2.1 billion, which is unbounded in practice. Producers are
> never slowed down, so a sustained rate mismatch grows the queue until memory runs out. Pre-allocating an
> array is `ArrayBlockingQueue`'s behaviour, and it can never grow.
```

## Quick revision {#quick-revision}

- Producer-consumer: producers put work into a buffer; consumers take it out. Decouples rates, absorbs bursts, scales each side independently.
- `BlockingQueue`: `put` waits for space, `take` waits for an element. No nulls. Happens-before from put to take gives safe publication.
- Method families on full/empty: `add`/`remove`/`element` throw; `offer`/`poll`/`peek` return `false`/`null`; `put`/`take` block; timed `offer`/`poll` wait then give up.
- `ArrayBlockingQueue`: fixed array, capacity required, one lock with `notEmpty`/`notFull`, optional fairness.
- `LinkedBlockingQueue`: linked nodes, separate put and take locks, default capacity `Integer.MAX_VALUE` (effectively unbounded): always pass a capacity.
- Others: `SynchronousQueue` (no storage), `PriorityBlockingQueue` and `DelayQueue` (unbounded, ordered), `LinkedTransferQueue`, `LinkedBlockingDeque`.
- Hand-written buffer: `synchronized`, `while (condition) wait()`, `notifyAll()`.
- Shutdown: poison pill after the last item, one per consumer, distinguishable from real data; interrupt for "stop now".
- Bounded queue = backpressure. When full: block (`put`), shed (`offer`), or wait briefly then shed (timed `offer`).
- Capacity ≈ min(processing rate × latency budget, memory budget ÷ item size). Monitor queue depth.

## Key takeaways {#key-takeaways}

- A queue between producers and consumers lets each side run at its own pace, but it only absorbs bursts; it cannot fix a sustained rate mismatch.
- Use a `BlockingQueue` rather than hand-written `wait`/`notifyAll`: it is atomic, efficient and publishes objects safely between threads.
- Pick the insert and remove methods by what should happen when the queue is full or empty: wait, fail fast, or wait with a deadline.
- Always bound the queue, and size the bound from latency and memory budgets; the default `LinkedBlockingQueue` is unbounded.
- Plan shutdown up front: a poison pill per consumer to drain, interruption to stop immediately.
- The same pattern sits inside every thread pool, which is where you will configure it most often.
