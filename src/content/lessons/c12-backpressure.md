---
summary: Backpressure is how a slow part of a system tells faster parts to slow down, instead of silently buffering work until memory or latency runs out. You will learn bounded queues and rejection policies, how slowness propagates through a pipeline, the demand-signalling protocols of Reactive Streams and Kafka, and why unbounded buffers make overload worse rather than better.
difficulty: intermediate
minutes: 55
objectives:
  - Explain what backpressure is and why every producer–consumer boundary with a speed mismatch needs it
  - Configure a bounded ThreadPoolExecutor and choose a rejection policy for a given workload
  - Trace how a slow consumer's backpressure propagates upstream through queues, TCP and services
  - Implement credit-based demand with the Java Flow API and recognise Reactor and Kafka equivalents
  - Diagnose buffer bloat and replace an unbounded buffer with a bounded, observable one
---

## Introduction

Any system that passes work from one part to another has a **producer** (which creates work) and a **consumer** (which does it). An HTTP server accepts requests and a worker pool processes them; a Kafka consumer reads records and writes them to a database; a service publishes events that another service handles. Producers and consumers almost never run at exactly the same speed. When the producer is faster — a traffic spike, a slow database, a downstream outage — the difference has to go somewhere.

There are only three places it can go. The work can be **buffered** (put in a queue to wait), **dropped or rejected** (refused), or the producer can be **slowed down** (made to wait until the consumer catches up). **Backpressure** is the name for a system's deliberate answer to this question: a signal flowing *backwards*, from consumer to producer, that says "I can't take more right now".

Systems that have no deliberate answer still pick one — usually "buffer, without limit". That choice is invisible on a quiet day and catastrophic on a busy one: the queue grows, latency grows with it, memory fills, the garbage collector struggles, and the process is eventually killed with all its queued work. The point of this lesson is to make that choice explicit at every boundary.

## Before you start

- **Producer–consumer and blocking queues** — `BlockingQueue`, `put`, `offer`, `take`. See [[c3-producer-consumer]] and [[c3-blockingqueue]].
- **Thread pools** — how a `ThreadPoolExecutor` uses its work queue. See [[c3-threadpoolexecutor]].
- **Bulkheads** — bounded compartments; backpressure decides what happens at their edge. See [[c12-bulkheads]].
- **Kafka consumers** — polling, consumer groups and lag. See [[c11-consumer-api]] and [[c11-consumer-lag]].

## The intuition

Picture a kitchen. Waiters (producers) bring order tickets; cooks (consumers) make the dishes. On a busy night orders arrive faster than food leaves. If the waiters keep spiking tickets on the rail without limit, the rail fills with tickets, each one older than the last. Customers wait an hour; many leave, but their dishes are still cooked, because nobody removes their tickets. That is an unbounded buffer.

A well-run kitchen does something else. The rail has room for twenty tickets. When it is full, the host stops seating new tables — customers wait at the door, where they can see the wait and choose to go elsewhere. The kitchen's slowness has been pushed back to the front of the restaurant, where it can be handled honestly. That is backpressure: **limit the buffer, and when it is full, push the problem towards the source**.

The analogy holds for one more lesson: the door is the right place to make people wait, because waiting there costs almost nothing. Waiting *inside* — tables seated but never served — consumes the restaurant's resources. In software, the cheap place to wait or be refused is as close to the original caller as possible.

## Quantifying the mismatch

**Little's law** relates the average number of items in a system to the arrival rate and the average time each spends inside: `items = arrival rate × time in system`. Turned around, the time an item spends in a queue is roughly `queue depth ÷ consumer throughput`.

Suppose workers handle 1,000 jobs per second and the queue holds 50,000 jobs. A job enqueued now waits about 50 seconds before a worker sees it. If the caller times out after 10 seconds, every job in that queue past the first 10,000 will be processed for a caller who has already given up. The queue is not absorbing a burst; it is producing waste. This is why **queue depth is a leading indicator** of overload — it rises before error rates do — and why a sensible queue limit is derived from the latency you can tolerate: `max depth ≈ throughput × acceptable wait`.

If the arrival rate is *permanently* higher than throughput, no buffer size helps; the queue grows until it hits whatever limit exists. Buffers handle *bursts*. Sustained overload needs more capacity, less work (shedding — [[c12-load-shedding]]), or a slower producer.

## Bounded Queues & Rejection {#c12-bounded-queues}

A **bounded queue** is a buffer with a fixed maximum size; a **rejection policy** is what happens when someone tries to add to it while it is full. Together they are the most basic form of backpressure: the queue absorbs short bursts, and once it is full the producer learns immediately, instead of the queue growing without limit.

### The Java building blocks

`ArrayBlockingQueue(capacity)` is always bounded. `LinkedBlockingQueue` is bounded only if you pass a capacity; its no-argument constructor uses `Integer.MAX_VALUE`, which is unbounded in practice. The `BlockingQueue` methods give three different backpressure behaviours on a full queue: `put` **blocks** the producer until there is room, `offer(e)` **returns `false`** immediately, and `offer(e, timeout, unit)` waits up to a bound and then returns `false`. `add` throws `IllegalStateException`.

The common trap is that `Executors.newFixedThreadPool(n)` and `Executors.newSingleThreadExecutor()` use an unbounded `LinkedBlockingQueue`. They never reject; under sustained overload they accumulate tasks until the heap is exhausted. Production code that may receive more work than it can finish should build a `ThreadPoolExecutor` with an explicit bounded queue.

```java title="BoundedQueueDemo.java"
import java.util.concurrent.*;

public class BoundedQueueDemo {
    public static void main(String[] args) throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        // 1 worker thread, room for 2 waiting tasks, reject the rest.
        ThreadPoolExecutor pool = new ThreadPoolExecutor(
                1, 1, 0, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(2),
                new ThreadPoolExecutor.AbortPolicy());

        for (int i = 1; i <= 5; i++) {
            int id = i;
            try {
                pool.execute(() -> {
                    try {
                        release.await(); // the worker is slow until we release it
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                });
                System.out.println("task " + id + " accepted, queue size "
                        + pool.getQueue().size());
            } catch (RejectedExecutionException e) {
                System.out.println("task " + id + " rejected -> tell caller to back off");
            }
        }
        release.countDown();
        pool.shutdown();
        pool.awaitTermination(1, TimeUnit.SECONDS);
        System.out.println("completed: " + pool.getCompletedTaskCount());
    }
}
```

```output
task 1 accepted, queue size 0
task 2 accepted, queue size 1
task 3 accepted, queue size 2
task 4 rejected -> tell caller to back off
task 5 rejected -> tell caller to back off
completed: 3
```

Task 1 does not enter the queue at all: the executor starts its one core thread with task 1 as that thread's first task. Tasks 2 and 3 fill the two queue slots. Tasks 4 and 5 find the thread busy and the queue full, so the **rejection policy** runs — `AbortPolicy` throws `RejectedExecutionException`, which the caller catches and can turn into a 503 or a retry later. Capacity is exactly `threads + queue capacity` = 3.

One more `ThreadPoolExecutor` rule surprises people: it adds threads beyond `corePoolSize` (up to `maximumPoolSize`) **only when the queue is full**. With an unbounded queue the queue is never full, so `maximumPoolSize` is never used. A pool configured as core 10, max 100, unbounded queue runs on 10 threads forever.

### Choosing a rejection policy

| Policy | Behaviour when full | Good for | Danger |
|---|---|---|---|
| `AbortPolicy` (default) | Throws `RejectedExecutionException` | Request work: map to HTTP 503 / retry later | Exception must be handled, not logged and lost |
| `CallerRunsPolicy` | Submitting thread runs the task itself | Internal pipelines where slowing the producer is the goal | If the submitter is a Tomcat thread, the request slows and holds that thread |
| `DiscardPolicy` | Silently drops the new task | Best-effort work like metrics samples | Silent data loss; count what you drop |
| `DiscardOldestPolicy` | Drops the oldest queued task, retries the new one | "Latest value wins" data such as sensor readings | Drops work someone may be waiting for |

`CallerRunsPolicy` is a neat form of backpressure: while the producer is busy running a task, it cannot submit more, so the input rate falls automatically to what the system can handle. It is the right choice when the producer is a loop reading from a source that can wait (a file, a Kafka partition). It is the wrong choice when the producer is a request thread that should answer quickly.

### Rejecting at the edge

For HTTP services, a rejected task should become a fast **503 Service Unavailable**, ideally with a `Retry-After` header. That tells clients and load balancers that this instance is overloaded, so they can retry elsewhere or later with backoff ([[c12-exponential-backoff]]). Compare the alternative: no limit, every request accepted, every request slow, all of them timing out after 30 seconds. Fast rejection fails some requests quickly and keeps the rest fast; unbounded acceptance fails all of them slowly. Tomcat itself has these bounds — `server.tomcat.threads.max` (default 200) and `server.tomcat.accept-count` (default 100), the operating-system backlog for connections waiting to be accepted.

```quiz
Q: A ThreadPoolExecutor has corePoolSize 4, maximumPoolSize 32 and an unbounded LinkedBlockingQueue. Under heavy load, how many threads run?
- [x] 4, because extra threads are only created when the queue is full
- [ ] 32, because the pool grows to its maximum under load
- [ ] It depends on the number of CPU cores
- [ ] 4 until the queue reaches Integer.MAX_VALUE / 2
> The executor prefers queueing over creating non-core threads. An unbounded queue never reports
> full, so the pool stays at 4 threads and the queue grows. Bound the queue if you want the maximum
> to be reachable — and to get rejection at all.
```

## Slow Consumer Propagation {#c12-slow-consumers}

**Slow consumer propagation** is what happens to a pipeline when its last stage slows down: each stage's buffer fills, then that stage slows or blocks, and the slowness travels upstream stage by stage until it reaches the original producer. Designed well, this is exactly how backpressure is supposed to work. Designed badly, the slowness either gets stuck in an unbounded buffer (where it becomes memory and latency) or bursts out as timeouts everywhere.

### A pipeline under a slow database

Consider: client → API service → Kafka topic → indexing consumer → search database. The search database slows to a quarter of its normal write speed.

1. The indexing consumer's writes take four times longer, so it processes records more slowly.
2. **Kafka absorbs it**: records accumulate in the topic, and consumer lag rises. Kafka's log is on disk and bounded by retention, so this buffer is large and cheap — exactly what you want at an asynchronous boundary.
3. The API service is unaffected, because it only writes to Kafka.

Now replace Kafka with a synchronous HTTP call from the API to an indexing service that holds an in-memory queue. The slow database fills the indexing service's queue; if that queue is bounded, it starts rejecting; the API receives 503s and must decide (retry with backoff, or degrade); clients see errors or slower responses. If the queue is unbounded, the indexing service's heap grows until it is killed and loses every queued item. Same slow database, three different outcomes, decided entirely by **how each boundary handles a full buffer**.

### Propagation through the network

Backpressure also propagates below your code, through **TCP flow control**. The receiver advertises a receive window — how many more bytes it can accept. If an application stops reading from a socket, the kernel's receive buffer fills, the window shrinks to zero, and the sender's kernel stops sending. The sender's send buffer then fills, and the sender's `write` call blocks (or, on a non-blocking socket, reports that it would block). HTTP/2 adds per-stream flow-control windows on top, which gRPC uses for streaming calls. This is why a slow reader on a streaming connection eventually blocks a writer on another machine — backpressure crossing a network without any application code asking for it.

### Kafka: pause instead of buffer

A Kafka consumer pulls records with `poll()`, which by default returns up to `max.poll.records` = 500 records. If the consumer hands records to an internal worker pool, that pool's queue is a buffer between Kafka and the workers. The usual design is:

```java title="Pausing partitions when the work queue is full (fragment)"
while (running) {
    ConsumerRecords<String, Event> records = consumer.poll(Duration.ofMillis(200));
    for (ConsumerRecord<String, Event> r : records) {
        workQueue.put(r); // bounded; workers take from it
    }
    if (workQueue.remainingCapacity() < LOW_WATER) {
        consumer.pause(consumer.assignment());   // stop fetching, keep polling
    } else if (!consumer.paused().isEmpty()
            && workQueue.size() < RESUME_AT) {
        consumer.resume(consumer.paused());
    }
}
```

`pause()` stops fetching for those partitions, but the loop **must keep calling `poll()`** (which returns no records for paused partitions). If the consumer stops polling for longer than `max.poll.interval.ms` (default 5 minutes), it is considered failed and its partitions are reassigned in a rebalance ([[c11-consumer-groups]]). Lag grows while paused — that is the backpressure becoming visible — and the right response to sustained lag is to scale consumers (up to the partition count) or make processing faster, not to remove the pause. Spring Kafka exposes the same idea through `pause()`/`resume()` on listener containers. Offsets must be committed only for records actually processed, or a crash loses the buffered ones.

### Where to absorb, where to reject

The rule that falls out of these examples: **absorb at durable, cheap boundaries and reject at synchronous ones**. A durable log can hold hours of backlog safely. An in-memory queue inside a request path should be short, because every queued item is a waiting caller and a chunk of heap. And synchronous callers should get a fast "no" (503, 429) rather than a long wait, because a waiting synchronous caller is itself holding a thread, a connection and a timeout budget upstream — which is how slowness turns into a cascade ([[c12-retry-amplification]] describes how retries multiply it).

```quiz
Q: A Kafka consumer pauses all its partitions and then stops calling poll() for 10 minutes while workers catch up. What happens?
- [ ] Nothing, pausing tells the broker to wait
- [x] It exceeds max.poll.interval.ms, leaves the group, and its partitions are rebalanced
- [ ] Kafka deletes the unconsumed records
- [ ] The paused partitions are automatically resumed after 5 minutes
> Pausing only stops fetching; the consumer must keep polling to show it is alive. With the default
> 5-minute max.poll.interval.ms, a 10-minute gap triggers a rebalance. Records are kept according
> to retention, not deleted because a consumer is slow.
```

## Reactive / Async Backpressure Signals {#c12-reactive-signals}

**Reactive backpressure** is a protocol in which the consumer explicitly tells the producer how many items it is ready to receive, and the producer must never send more than that. Instead of the producer pushing and hoping, the consumer grants **credit**: "send me up to *n*". This makes backpressure part of the API contract rather than a side effect of a full queue.

### The Reactive Streams contract

The Reactive Streams specification, adopted into Java 9 as the `java.util.concurrent.Flow` interfaces, defines four types: `Publisher`, `Subscriber`, `Subscription` and `Processor`. A subscriber receives a `Subscription` in `onSubscribe`, and calls `subscription.request(n)` to signal demand. The publisher may then call `onNext` at most *n* times in total before more demand arrives. Demand accumulates: `request(2)` followed by `request(3)` permits five items. `cancel()` tells the publisher to stop. The stream ends with exactly one of `onComplete` or `onError`.

The JDK's `SubmissionPublisher` implements the publisher side with a bounded per-subscriber buffer. Its `submit` method **blocks** when a subscriber's buffer is full, and its `offer` methods instead let you drop items (with an optional handler) — the bounded-queue choices again, exposed through a reactive API.

```java title="FlowDemo.java"
import java.util.concurrent.*;
import java.util.concurrent.Flow.*;

public class FlowDemo {
    public static void main(String[] args) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        ExecutorService exec = Executors.newSingleThreadExecutor();
        // maxBufferCapacity 2: the publisher holds at most 2 undelivered items
        // per subscriber (rounded up to a power of two).
        try (SubmissionPublisher<Integer> pub = new SubmissionPublisher<>(exec, 2)) {
            pub.subscribe(new Subscriber<Integer>() {
                private Subscription sub;
                private int received;
                public void onSubscribe(Subscription s) {
                    sub = s;
                    System.out.println("request(2)");
                    s.request(2); // credit: "send me at most 2 items"
                }
                public void onNext(Integer item) {
                    System.out.println("got " + item);
                    if (++received % 2 == 0) {
                        System.out.println("request(2)");
                        sub.request(2);
                    }
                }
                public void onError(Throwable t) { t.printStackTrace(); }
                public void onComplete() {
                    System.out.println("complete");
                    done.countDown();
                }
            });
            for (int i = 1; i <= 5; i++) {
                pub.submit(i); // blocks while this subscriber's buffer is full
            }
        } // close() signals onComplete after buffered items are delivered
        done.await();
        exec.shutdown();
    }
}
```

```output
request(2)
got 1
got 2
request(2)
got 3
got 4
request(2)
got 5
complete
```

The subscriber never receives an item it has not asked for: after `got 2` its credit is used up, and item 3 is delivered only after the next `request(2)`. Meanwhile, the main thread's `submit` calls block whenever the small buffer is full — the producer is slowed to the subscriber's pace. All subscriber callbacks run on the single executor thread, which is why this output is in the same order on every run. Closing the publisher (here via try-with-resources, since `SubmissionPublisher` is `AutoCloseable`) delivers `onComplete` once the buffer drains.

### Project Reactor and WebFlux

Application code rarely implements `Subscriber` directly. Project Reactor (`Flux`, `Mono`), used by Spring WebFlux ([[c6-webmvc-vs-webflux]]), implements the same protocol and handles demand for you: operators request from upstream as downstream requests from them. Where a source *cannot* slow down — UI events, a timer, a hot message stream — you must choose an **overflow strategy**:

| Reactor operator | When downstream has no demand |
|---|---|
| `onBackpressureBuffer(n)` | Buffer up to *n* items, then error (or a chosen overflow action) |
| `onBackpressureDrop()` | Discard new items until demand returns |
| `onBackpressureLatest()` | Keep only the newest item |
| `onBackpressureError()` | Signal an error immediately |
| `limitRate(n)` | Request from upstream in batches of *n* instead of all at once |

These are the rejection policies from the bounded-queue section under different names — there is no fourth option. `Flux.interval`, for example, cannot slow down a clock; if downstream falls behind it signals an overflow error unless one of these operators is placed in front of it.

### Backpressure across service boundaries

Reactive backpressure is **cooperative and end-to-end only within one protocol**. Between a WebFlux server and its database, demand flows through R2DBC (the reactive database driver API). Across HTTP/1.1, there is no "request(n)" message; the only signals are TCP flow control and status codes. gRPC streaming maps demand onto HTTP/2 flow-control windows, and RSocket carries `request(n)` across the network explicitly. Wherever a boundary has no demand protocol, you are back to bounded buffers and rejection — a reactive pipeline that ends in an unbounded `Sinks.many().multicast().onBackpressureBuffer()` with no limit has simply moved the unbounded buffer.

In ordinary request/response services, the equivalent of demand signals are **HTTP 429 Too Many Requests** (you, specifically, are sending too much — see [[c12-rate-limiting]]) and **503 Service Unavailable** (the service is overloaded for everyone), each optionally with `Retry-After`. Clients that honour them, with backoff and jitter, complete the backpressure loop.

> [!NOTE] Virtual threads and backpressure
> With Java 21 virtual threads, blocking a producer is cheap again, so a bounded `BlockingQueue` with `put` is often a simpler way to get backpressure than a reactive pipeline. What you still need is the *bound*: a million cheap virtual threads blocked on `put` are a million in-flight requests.

```quiz
Q: A subscriber has called request(3) and then request(2), and has received 4 items. How many more may the publisher send before new demand arrives?
- [ ] 0, because the latest request was for 2
- [x] 1, because demand accumulates to 5
- [ ] 2
- [ ] Unlimited until the subscriber cancels
> Each request(n) adds to outstanding demand: 3 + 2 = 5 permitted, 4 delivered, 1 left. Treating
> the latest request as a replacement would make demand signalling lose credit.
```

## Unbounded Buffer Bloat {#c12-buffer-bloat}

**Buffer bloat** is the problem of buffers so large (or unbounded) that, under load, items spend most of their time waiting in them. The term comes from networking — routers with oversized packet buffers that turned congestion into seconds of latency instead of dropped packets — but it describes any software queue that hides overload by growing. A bloated buffer feels safe because nothing is rejected, and that is precisely what makes it dangerous.

### What an unbounded buffer does under overload

When arrivals exceed throughput, an unbounded buffer converts the excess into three kinds of damage, in this order:

1. **Latency.** Wait time is depth ÷ throughput. It rises steadily, so every request becomes slow, not just the excess ones.
2. **Wasted work.** Callers time out, but their items are still in the queue and are still processed. At high enough depth, the system spends nearly all its capacity on work nobody is waiting for any more, so *useful* throughput approaches zero even though the workers are fully busy. This is a form of **congestion collapse**.
3. **Memory and garbage collection.** Each queued item holds heap — request objects, payloads, closures. The old generation fills, GC pauses lengthen ([[c2-pause-throughput]]), and throughput falls further, which deepens the queue. Finally the JVM throws `OutOfMemoryError` or the container is OOM-killed, losing everything queued.

The process also loses its ability to signal. With an unbounded queue, the service never rejects, so load balancers keep sending it traffic, autoscalers see only rising latency, and clients see only timeouts. Bounding the queue restores a clear signal (503) early, while the process is still healthy.

### Fixing it

- **Bound every in-memory queue**, and size it from the wait you can accept: `capacity ≈ throughput × acceptable queueing delay`. For a worker pool doing 200 tasks per second where queueing beyond 500 ms is pointless, about 100 slots.
- **Drop work that has already expired.** Carry the caller's deadline with each item ([[c12-deadline-propagation]]) and skip items whose deadline has passed before doing any work.
- **Manage queues by waiting time, not just length.** The CoDel algorithm, from networking, drops when items have been waiting longer than a target for a sustained interval. Some services also switch to **LIFO** (newest first) under overload, because the newest requests are the ones whose callers are still waiting — an approach Facebook has described as adaptive LIFO.
- **Find the hidden buffers.** Unbounded executors (`Executors.newFixedThreadPool`), `CompletableFuture.supplyAsync` chains that pile up tasks on the common pool, in-memory event buses, logging appenders with unbounded async queues, reactive `onBackpressureBuffer()` without a size, client-side retry queues. Each needs a limit and a metric.

### Observability

Every buffer should expose its **depth**, the **age of its oldest item** (or time in queue), and its **rejection or drop count**. Depth and age rise before errors do, so alert on them. For Kafka, lag in records and in time plays the same role ([[c11-consumer-lag-alerting]]).

> [!MISTAKE] "We'll make the queue big enough for the spike"
> A larger buffer helps only if the spike is short and the extra delay is acceptable. If the spike lasts longer than the buffer can cover, a bigger buffer just means a longer outage with more lost work when the process dies. Size buffers for latency, not for the largest burst you can imagine.

```quiz
Q: A worker pool processes 500 jobs/s; callers time out after 2 s. The unbounded queue holds 20,000 jobs. What fraction of the queued jobs will be processed for callers who are still waiting?
- [ ] All of them, the queue preserves order
- [x] About 1,000 of 20,000 — roughly the first 2 seconds' worth
- [ ] About half
- [ ] None, because the queue is too large to drain
> At 500 jobs/s, only items within 2 s of the head (≈ 1,000) will finish before their callers time
> out. The other ~19,000 consume capacity for abandoned requests — the wasted-work effect of
> buffer bloat.
```

## How it works internally

Every backpressure mechanism in this lesson reduces to a **bounded amount of credit** between two stages, and a choice of what the producer does when credit runs out.

| Mechanism | The credit | Out of credit |
|---|---|---|
| `ArrayBlockingQueue` | Free slots | `put` blocks, `offer` returns `false` |
| `ThreadPoolExecutor` | Idle threads + free queue slots | Rejection policy |
| Semaphore / bulkhead | Permits | Fail fast or wait |
| Reactive Streams | Outstanding `request(n)` demand | Publisher must not emit; overflow strategy for hot sources |
| TCP / HTTP/2 | Receive window | Sender stops sending; `write` blocks |
| Kafka consumer | Your own work-queue capacity | `pause()` partitions; lag grows durably in the log |
| HTTP API | Server's capacity | 429 / 503 with `Retry-After` |

```mermaid title="Backpressure propagating upstream through a pipeline"
sequenceDiagram
  participant C as Client
  participant A as API (bounded pool)
  participant W as Worker queue (bounded)
  participant D as Slow database
  D-->>W: writes slow down
  Note over W: queue fills
  W-->>A: offer() returns false
  A-->>C: 503 + Retry-After
  Note over C: backs off with jitter
  D-->>W: recovers, queue drains
  C->>A: retried request succeeds
```

Backpressure and **load shedding** are related but distinct. Backpressure tells the producer to slow down; it assumes the producer *can* (a Kafka consumer can stop fetching; a well-behaved client can back off). Load shedding drops work at the server because the producer cannot or will not slow down — anonymous internet traffic, for example. Bulkheads decide which compartment fills; backpressure decides what happens when it does.

## In real systems

- **Web servers** bound connections and threads (Tomcat's `threads.max`, `accept-count`; Netty's write-buffer high and low water marks, which make `Channel.isWritable()` return `false` when outbound data piles up).
- **Message pipelines** rely on a durable broker as the big buffer, with consumers that pause or limit in-flight work, and autoscaling driven by lag.
- **Streaming frameworks** — Reactor, RxJava, Akka Streams, Flink — have demand or credit-based flow control built in.
- **Node.js streams** signal backpressure when `writable.write()` returns `false`; the producer is expected to wait for the `'drain'` event. `pipe()` and `pipeline()` handle this automatically.
- **Client libraries** honour 429/503 and `Retry-After`, and retry budgets ([[c12-retry-budgets]]) stop clients from turning backpressure into a retry storm.

## Trade-offs and alternatives

Backpressure keeps a system stable and honest under overload: memory stays bounded, latency stays near normal for accepted work, and the overload is visible where it can be handled. The costs are that some work is **rejected or delayed** at the source, that every producer must handle "not now" correctly, and that end-to-end reactive pipelines are harder to write and debug.

Blocking the producer is simplest and loses nothing, but blocks a thread; it is ideal for internal batch pipelines, poor for request threads. Rejection keeps request paths fast but needs clients that retry sensibly. Dropping suits data where only the latest matters. Scaling out consumers fixes a *sustained* mismatch, but has limits (Kafka parallelism is capped by partition count, and scaling consumers may overload the database they write to). In practice systems combine them: a durable log absorbs bursts, bounded in-process queues protect each instance, and the edge rejects quickly when everything is full.

## Common mistakes

- **Unbounded executors in production.** `Executors.newFixedThreadPool` and `newCachedThreadPool` are fine for demos; under overload one grows its queue and the other grows its threads without limit.
- **`CallerRunsPolicy` on request threads.** It slows the request thread instead of rejecting, which moves the pile-up into Tomcat's pool.
- **Blocking producers that are themselves request threads.** A `put` with no timeout inside a request handler means a slow consumer can hold every Tomcat thread.
- **Pausing Kafka and stopping polling.** Keep calling `poll()`, or the consumer is kicked out of the group.
- **Ignoring lag until it is days behind.** Alert on lag growth and on time-lag, not only on errors.
- **Reactive pipelines with unbounded buffers.** `onBackpressureBuffer()` without a size is an unbounded queue with a reactive name.
- **Timeouts everywhere instead of fast 503s.** If overload shows up as 30-second timeouts, the system is buffering somewhere it should be rejecting.

## Interview perspective

**"What is backpressure?"** A mechanism for a slower consumer to make a faster producer slow down, by blocking, rejecting or signalling demand, instead of buffering without bound. Mention that the three options for excess work are buffer, drop or slow the producer, and that backpressure means choosing deliberately.

**"How do you handle a slow consumer?"** Bounded queue between stages; when full, reject (503) for synchronous callers or pause/block for asynchronous producers; durable broker as the main buffer; scale consumers on lag; drop expired work; monitor depth, age and rejections.

**"Backpressure in microservices?"** Within a reactive stack, `request(n)` demand; across HTTP, status codes (429/503 with `Retry-After`) plus well-behaved clients with backoff and budgets; across Kafka, pause/resume and lag-based scaling; underneath, TCP and HTTP/2 flow control.

**Follow-ups:** backpressure versus load shedding (who acts: the producer slows down, or the server drops); why `maximumPoolSize` is ignored with an unbounded queue; why a bigger buffer makes an outage worse; what Reactor does when a hot source outruns its subscriber.

## Practice

1. Change `BoundedQueueDemo` to use `CallerRunsPolicy`. Which thread runs tasks 4 and 5, and how does the loop's behaviour change? Print `Thread.currentThread().getName()` inside the task to check.
2. Modify `FlowDemo` so the subscriber requests one item at a time and sleeps 50 ms in `onNext`, and print a timestamp before each `submit`. Explain how the timestamps show the producer being slowed.
3. A worker pool handles 300 jobs per second; callers time out after 1.5 seconds. Choose a queue capacity and justify it. What should happen to a job whose caller's deadline has passed?
4. List every buffer between a mobile client and a PostgreSQL write in a Spring Boot service that publishes to Kafka and is consumed by a writer service. For each, say whether it is bounded and what happens when it is full.
5. Your Kafka consumer's lag grows every day between 18:00 and 22:00 and recovers overnight. Propose two fixes and the trade-off of each.

## Quick revision {#quick-revision}

- Excess work can only be buffered, dropped/rejected, or the producer slowed; backpressure = choosing deliberately and signalling upstream.
- Queue wait ≈ depth ÷ throughput; size queues for acceptable delay: capacity ≈ throughput × max wait.
- `ArrayBlockingQueue` bounded; `LinkedBlockingQueue()` effectively unbounded; `Executors.newFixedThreadPool` uses an unbounded queue.
- `ThreadPoolExecutor` grows past core only when the queue is full; capacity = max threads + queue size.
- Policies: Abort (throw → 503), CallerRuns (slow producer), Discard, DiscardOldest.
- Slowness propagates upstream stage by stage; absorb at durable boundaries (Kafka), reject at synchronous ones.
- Kafka: `pause()`/`resume()`, keep polling within `max.poll.interval.ms` (default 5 min); scale on lag.
- Reactive Streams / `java.util.concurrent.Flow`: `request(n)` credit accumulates; never emit beyond demand; Reactor `onBackpressureBuffer/Drop/Latest/Error`, `limitRate`.
- TCP receive window and HTTP/2 windows propagate backpressure across the network.
- Buffer bloat: latency → wasted work on abandoned requests → GC/OOM; bound queues, drop expired work, monitor depth, age, rejects.

## Key takeaways {#key-takeaways}

- Every producer–consumer boundary needs an explicit answer to "what happens when the consumer is slower?"
- Bounded buffers absorb bursts; only more capacity or less work fixes sustained overload.
- Fast rejection (503/429) keeps accepted work fast; unbounded acceptance makes all work slow and then fails it.
- Demand-based protocols (Reactive Streams, TCP, HTTP/2, Kafka pull) make backpressure part of the contract; across plain HTTP, status codes and well-behaved clients complete the loop.
- An unbounded queue does not prevent overload; it delays the symptom, adds waste, and ends in an out-of-memory crash.
