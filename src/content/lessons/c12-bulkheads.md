---
summary: A bulkhead divides a service's limited resources — threads, connections, queue capacity, whole deployments — into separate compartments so that one slow dependency or one greedy workload can exhaust only its own share. You will learn the forms bulkheads take, from a semaphore around one client call up to cell-based architectures, and how to size, combine and monitor them.
difficulty: intermediate
minutes: 60
objectives:
  - Explain how a single shared resource pool lets one slow dependency take down unrelated features
  - Implement a semaphore bulkhead in Java and compare it with a thread-pool bulkhead
  - Design connection-pool and queue/consumer isolation for workloads of different criticality
  - Choose a noisy-neighbour containment strategy for multi-tenant systems
  - Describe cell-based architecture and shuffle sharding and the blast radius each gives
  - Size bulkheads from measured load and combine them correctly with timeouts and circuit breakers
---

## Introduction

A Spring MVC service on Tomcat serves every request on a thread from one pool — 200 threads by default. Suppose the service handles product pages, search, checkout and an admin CSV export. One afternoon the payment gateway starts answering in 30 seconds instead of 300 milliseconds. Each checkout request now holds its Tomcat thread for 30 seconds. Checkout traffic is modest, but threads go in faster than they come out: within a minute all 200 threads are waiting on the gateway. Product pages, which never touch the payment gateway, now queue behind them and time out. The whole site is down because *one* dependency got slow.

Nothing was broken in the product-page code. The failure spread through a **shared resource**: the pool of threads that every feature draws from. Whenever many kinds of work share one finite pool, the slowest kind of work decides how much of the pool is free for everyone else.

The **bulkhead pattern** fixes this by splitting the pool into compartments. Checkout may use at most 20 concurrent calls to the gateway; when those 20 are busy, the 21st checkout is rejected immediately instead of taking another Tomcat thread. Product pages keep the remaining capacity. The site is *degraded* — checkout fails fast with a clear error — but not *down*.

The name comes from ships. A hull is divided by watertight walls called bulkheads, so a breach floods one compartment and the ship stays afloat. In software the compartments can be thread pools, semaphores, connection pools, message queues and consumer groups, Kubernetes resource limits, or entire copies of a system called cells. This lesson teaches each of these in turn, because they are the same idea applied at different scales.

## Before you start

- **Thread pools and executors** — what a `ThreadPoolExecutor` is and how its queue works. See [[c3-thread-pools]] and [[c3-threadpoolexecutor]].
- **Semaphores** — a counter of permits that threads acquire and release. See [[c3-semaphore]].
- **Timeouts** — a bulkhead caps how many calls wait; a timeout caps how long each waits. See [[c12-timeouts]].
- **Circuit breakers** — the complementary pattern that stops calling a failing dependency. See [[c12-circuit-breakers]].
- **Connection pooling** — why database connections are pooled at all. See [[c7-connection-pooling]].

## The intuition

Think of a hospital with one shared waiting room and ten doctors. A bus crash brings in forty patients needing long treatments. Every doctor is busy for hours, and someone arriving with a simple prescription question waits all afternoon. Now split it: eight doctors for emergencies, two reserved for quick consultations. The bus crash still overwhelms emergency care, but the prescription question is answered in five minutes.

Two things are worth noticing. First, the split does **not** create capacity; the emergency department is now *worse* off by two doctors. Bulkheads trade peak capacity for **predictability**: each compartment has a guaranteed minimum and a hard maximum. Second, when a compartment is full, the right move is usually to **turn work away quickly** rather than let it pile up in the corridor — a queue in front of a saturated compartment just converts "rejected" into "waited, then failed".

The analogy stops working in one way: doctors cannot be borrowed instantly, but some software bulkheads (a semaphore over a shared pool of virtual threads, for example) cap concurrency without reserving anything. Those give you the *maximum* but not the *guaranteed minimum*. The difference matters when you choose between the two kinds of bulkhead below.

## How a shared pool fails

It helps to put numbers on the opening story. **Little's law** says that in a stable system, the average number of requests in flight equals the arrival rate multiplied by the average time each request spends inside:

`in-flight = arrival rate × latency`

Normally checkout arrives at 5 requests per second and takes 0.3 seconds, so on average 1.5 threads are busy with checkout. When the gateway slows to 30 seconds, the same 5 requests per second need 150 threads. Add the product-page traffic (say 300 requests per second at 0.1 seconds = 30 threads) and the demand is 180 threads — just under 200. If the gateway goes to 40 seconds, checkout alone wants 200 threads and every other feature starves.

The arrival rate did not change at all. **Latency is what consumes concurrency**, which is why a slow dependency is more dangerous than a dead one: a dead dependency fails in milliseconds and releases its thread, while a slow one holds it. A bulkhead puts a ceiling on the left-hand side of Little's law for one kind of work, whatever happens to its latency.

## Thread-Pool / Semaphore Isolation {#c12-thread-pool-isolation}

**Thread-pool and semaphore isolation** are the two ways to cap how many requests may be inside a call to one dependency (or one feature) at the same time. Both answer the question "if this dependency hangs, how many of my threads can it hold?" — they differ in *which* threads do the waiting and what they can and cannot do about it.

### Semaphore isolation

A **semaphore bulkhead** keeps a counter of permits. Before calling the dependency, the request thread tries to take a permit; if none is left it is rejected at once; after the call it returns the permit. The call still runs on the caller's own thread — the semaphore only limits how many callers can be in that section at once.

The program below builds a minimal semaphore bulkhead and shows the property that matters: when the payment compartment is full, payment calls fail fast, and catalog calls are untouched because they count against a different semaphore. Latches make the "stuck gateway" deterministic, so the output is the same on every run.

```java title="BulkheadDemo.java"
import java.util.concurrent.*;

public class BulkheadDemo {
    // A semaphore bulkhead: at most `limit` callers inside at once, no waiting.
    static final class Bulkhead {
        private final String name;
        private final Semaphore permits;
        Bulkhead(String name, int limit) {
            this.name = name;
            this.permits = new Semaphore(limit);
        }
        <T> T call(Callable<T> work) throws Exception {
            if (!permits.tryAcquire()) {
                throw new RejectedExecutionException(name + " bulkhead full");
            }
            try {
                return work.call();
            } finally {
                permits.release(); // always give the permit back, even on failure
            }
        }
        int available() { return permits.availablePermits(); }
    }

    public static void main(String[] args) throws Exception {
        Bulkhead payments = new Bulkhead("payments", 2);
        Bulkhead catalog = new Bulkhead("catalog", 4);
        CountDownLatch gatewayRecovers = new CountDownLatch(1);
        CountDownLatch bothInside = new CountDownLatch(2);
        ExecutorService requestThreads = Executors.newFixedThreadPool(8);

        // Two checkout requests hang on a stuck payment gateway.
        for (int i = 1; i <= 2; i++) {
            int id = i;
            requestThreads.submit(() -> payments.call(() -> {
                bothInside.countDown();
                gatewayRecovers.await(); // simulates a gateway that never answers
                return "charged order " + id;
            }));
        }
        bothInside.await();
        System.out.println("payments permits left: " + payments.available());

        // A third checkout is rejected at once instead of taking another thread.
        try {
            payments.call(() -> "charged order 3");
        } catch (RejectedExecutionException e) {
            System.out.println("order 3: " + e.getMessage() + " -> fail fast");
        }

        // Catalog traffic uses its own compartment and is unaffected.
        for (int i = 1; i <= 3; i++) {
            int id = i;
            System.out.println(catalog.call(() -> "product " + id + " served"));
        }
        System.out.println("catalog permits left: " + catalog.available());

        gatewayRecovers.countDown();
        requestThreads.shutdown();
        requestThreads.awaitTermination(1, TimeUnit.SECONDS);
        System.out.println("payments permits after recovery: " + payments.available());
    }
}
```

```output
payments permits left: 0
order 3: payments bulkhead full -> fail fast
product 1 served
product 2 served
product 3 served
catalog permits left: 4
payments permits after recovery: 2
```

Walk through it. The two stuck checkouts each take a payment permit, so `available()` is 0. The third checkout calls `tryAcquire()`, which returns `false` immediately rather than blocking — that is the **fail-fast** behaviour. Using `acquire()` instead would make order 3 wait behind the stuck calls, and you would be back to threads piling up. The `finally` block is essential: if `work.call()` throws and the permit is not released, the bulkhead leaks a permit on every failure and eventually rejects everything. Catalog calls never look at the payment semaphore, so they succeed. When the gateway recovers, both permits come back.

What a semaphore does **not** do is bound how long the two stuck callers wait. They hold their request threads until the gateway answers. That is why a semaphore bulkhead must always be paired with a timeout on the client call ([[c12-timeouts]]): the bulkhead limits *how many* threads a dependency can hold, the timeout limits *for how long*.

### Thread-pool isolation

A **thread-pool bulkhead** gives each dependency its own `ExecutorService`. The request thread hands the call to that pool and waits on a `Future` — with its own timeout. If the dependency hangs, the threads that are stuck are the *dependency's* threads; the request thread can give up after its timeout and return an error, even though the underlying call is still running.

```java title="Thread-pool bulkhead (fragment)"
// 10 threads for the gateway, room for 5 queued calls, then reject.
ExecutorService paymentPool = new ThreadPoolExecutor(
        10, 10, 0, TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(5),
        new ThreadPoolExecutor.AbortPolicy());

Future<Receipt> f = paymentPool.submit(() -> gateway.charge(order)); // may throw RejectedExecutionException
Receipt r = f.get(2, TimeUnit.SECONDS);   // caller stops waiting after 2 s
```

This was the default isolation in Netflix's Hystrix library, now in maintenance mode, and is offered as `ThreadPoolBulkhead` in Resilience4j. Its advantages are real: a hung call cannot block the caller past the `get` timeout, and each dependency gets its own pool metrics. Its costs are also real: every call pays a thread hand-off (context switch and queueing), `ThreadLocal` state such as security context, MDC logging fields or transaction context does not follow the call into the other thread unless you copy it, and a service with eight dependencies now has eight pools whose thread counts add up. Note that the caller giving up does not stop the work — the pool thread is still blocked until the dependency answers or the client's own socket timeout fires.

| | Semaphore bulkhead | Thread-pool bulkhead |
|---|---|---|
| Who runs the call | The caller's thread | A dedicated pool thread |
| Hung call blocks the caller? | Yes, until the client timeout | No, caller can stop waiting on the `Future` |
| Overhead | A counter update | Thread hand-off, extra threads |
| `ThreadLocal` context | Preserved | Must be propagated |
| Reserves capacity? | No — only a maximum | Yes — those threads exist for that dependency |
| Good fit | Non-blocking or well-timed clients, virtual threads | Blocking clients you cannot fully trust |

### Resilience4j in Spring Boot 3

Resilience4j provides both kinds. A semaphore `Bulkhead` has `maxConcurrentCalls` (default 25) and `maxWaitDuration` (default 0, meaning reject immediately). When full, it throws `BulkheadFullException`. Keep `maxWaitDuration` at or near zero: a wait time quietly turns the bulkhead into a queue.

```java title="PaymentClient.java"
Bulkhead bulkhead = Bulkhead.of("paymentGateway", BulkheadConfig.custom()
        .maxConcurrentCalls(20)
        .maxWaitDuration(Duration.ZERO)
        .build());

Supplier<Receipt> guarded =
        Bulkhead.decorateSupplier(bulkhead, () -> gateway.charge(order));
```

With the Spring Boot starter you configure it in YAML and annotate the method:

```yaml title="application.yml"
resilience4j:
  bulkhead:
    instances:
      paymentGateway:
        max-concurrent-calls: 20
        max-wait-duration: 0
  thread-pool-bulkhead:
    instances:
      legacyErp:
        core-thread-pool-size: 4
        max-thread-pool-size: 4
        queue-capacity: 10
```

```java title="CheckoutService.java"
@Bulkhead(name = "paymentGateway", fallbackMethod = "paymentBusy")
public Receipt charge(Order order) { return gateway.charge(order); }

private Receipt paymentBusy(Order order, BulkheadFullException e) {
    throw new ServiceBusyException("Payments are busy, please retry shortly");
}

// THREADPOOL type requires an asynchronous return type.
@Bulkhead(name = "legacyErp", type = Bulkhead.Type.THREADPOOL)
public CompletableFuture<Stock> stock(String sku) {
    return CompletableFuture.completedFuture(erp.stock(sku));
}
```

A rejected call should become a fast, honest response — typically HTTP 503 with a `Retry-After` header, or a degraded page as described in [[c12-graceful-degradation]] — not a generic 500.

### Virtual threads change the trade-off

With Java 21 virtual threads ([[c3-virtual-threads]]), blocked threads are cheap, so the "a hung call eats a scarce platform thread" argument for thread-pool isolation weakens. But the *downstream* resource is still scarce: a million virtual threads can still open a million calls to a gateway that handles fifty. With virtual threads, a **semaphore** is the recommended way to cap concurrency to a resource ([[c3-vt-semaphore]]); pooling virtual threads to limit them is an anti-pattern. The bulkhead idea survives intact; only its usual implementation shifts.

```quiz
Q: A semaphore bulkhead uses `permits.acquire()` instead of `permits.tryAcquire()`. What changes when the dependency hangs?
- [ ] Nothing, both reject when no permit is free
- [x] Extra callers block waiting for a permit, so request threads pile up again
- [ ] Permits are leaked on every exception
- [ ] The bulkhead starts running calls on a separate thread
> `acquire()` waits until a permit frees, so the semaphore turns into an unbounded queue of blocked
> request threads — the exact failure the bulkhead was meant to prevent. `tryAcquire()` fails fast.
> Permit leaks come from a missing `finally`, not from the choice of acquire method.
```

## Connection-Pool Isolation {#c12-connection-pool-isolation}

**Connection-pool isolation** means giving different workloads separate pools of connections — to a database, a cache or an HTTP dependency — so that one workload cannot borrow every connection and leave the others waiting. A connection pool is already a bulkhead around the *server* (it caps how many connections you open); the question here is whether different kinds of work inside your service share one pool or each get their own.

### Why a shared database pool is dangerous

HikariCP, Spring Boot's default pool, has `maximumPoolSize` 10 and `connectionTimeout` 30 seconds by default. Imagine one pool shared by checkout queries (5 ms each) and a reporting endpoint whose query scans a large table for 20 seconds. Ten analysts open the report page. All ten connections are now held for 20 seconds. Every checkout request asks the pool for a connection and waits — up to 30 seconds — before failing with `SQLTransientConnectionException`. The database itself is not overloaded; the *pool* is exhausted by one workload.

The fix is two pools:

```java title="DataSourceConfig.java"
@Bean @Primary
DataSource oltpDataSource() {
    HikariConfig c = new HikariConfig();
    c.setJdbcUrl("jdbc:postgresql://primary:5432/shop");
    c.setPoolName("oltp");
    c.setMaximumPoolSize(20);
    c.setConnectionTimeout(2_000); // checkout should fail in 2 s, not 30 s
    return new HikariDataSource(c);
}

@Bean
DataSource reportingDataSource() {
    HikariConfig c = new HikariConfig();
    c.setJdbcUrl("jdbc:postgresql://replica:5432/shop"); // reports read a replica
    c.setPoolName("reporting");
    c.setMaximumPoolSize(3);
    c.setConnectionTimeout(10_000);
    c.setReadOnly(true);
    return new HikariDataSource(c);
}
```

Reports can now hold at most three connections, on a different server entirely, and the OLTP (online transaction processing) pool is reserved for user-facing work. Notice the deliberately short `connectionTimeout` on the critical pool: waiting 30 seconds for a connection is itself a way for threads to pile up.

Common splits are: **read versus write** (writes to the primary, reads to replicas, see [[c7-read-replicas-lag]] for the staleness this introduces), **interactive versus batch** (batch jobs get a small pool or their own service), and **per tenant tier** in multi-tenant systems.

### The database is the shared resource behind your pools

Splitting pools inside one service does not help if the total exceeds what the database can serve. PostgreSQL's `max_connections` defaults to 100, and each connection is a backend process with its own memory. Twenty service instances with a pool of 20 each is 400 connections. So connection-pool isolation must be planned **across the fleet**: per-service pool size × instance count, summed across services, must stay under the server's limit with headroom for administration. A server-side pooler such as PgBouncer ([[c7-session-transaction-pooling]]) and per-role connection limits (`ALTER ROLE reporting CONNECTION LIMIT 5`) enforce the split on the database side, where a misconfigured client cannot override it. Statement timeouts (`SET statement_timeout`) on the reporting role stop one runaway query from holding a connection forever.

### HTTP client pools

The same applies to outbound HTTP. If every downstream call goes through one Apache HttpClient pool with 20 connections per route and 50 total, a slow downstream can hold all 50 and block calls to healthy downstreams. Give each important dependency its own client instance and pool ([[c4-httpclient-pooling]]), with its own connect, read and pool-acquire timeouts. Redis clients are similar ([[c10-connection-pooling-redis]]).

> [!WARNING] Bigger pools are not isolation
> Raising one shared pool from 10 to 100 connections only delays exhaustion, and moves the overload onto the database, which slows every query. Isolation is about *separate limits*, not larger ones.

```quiz
Q: A service has a reporting pool (3 connections) and an OLTP pool (20), 30 instances, and the database allows 300 connections. What is the problem?
- [ ] The reporting pool is too small to be useful
- [x] 30 × 23 = 690 possible connections exceeds the database limit
- [ ] Two pools in one service always deadlock
- [ ] HikariCP cannot point two pools at the same database
> Pool limits are per instance, so the fleet total is instances × (sum of pool sizes). At 690, the
> database refuses connections under load. Shrink the pools, put a pooler in front, or add per-role
> limits on the server.
```

## Queue & Consumer Isolation {#c12-queue-isolation}

**Queue and consumer isolation** applies the bulkhead idea to asynchronous work: different kinds of messages travel on separate queues or topics and are processed by separate consumers, so a flood or a poison message of one kind cannot delay the others. It matters because a queue looks like a shock absorber, but a single shared queue is a single shared resource — first-in, first-out means urgent work waits behind whatever arrived first.

### The shared-queue failure

An email service consumes one queue containing password-reset emails (a few per minute, users waiting) and marketing campaign emails (millions, queued in one burst at 9:00). At 9:00 the campaign enqueues two million messages. The consumers work through them at 2,000 per second, so a password-reset email enqueued at 9:01 sits behind roughly 17 minutes of campaign mail. Nothing failed, but a time-sensitive feature is effectively down. The same happens with a **poison message** — one that crashes the consumer on every attempt — when it blocks the head of a strictly ordered queue.

### Separate queues, separate consumers

The fix is to route by workload: `email.transactional` and `email.bulk` as separate queues (or Kafka topics), each with its own consumer group, its own concurrency and its own scaling policy. Now the campaign can only consume bulk consumers' capacity.

```mermaid title="Isolating transactional from bulk work"
flowchart LR
  API["Account service"] -->|"reset email"| T["email.transactional"]
  CMP["Campaign service"] -->|"2M emails"| B["email.bulk"]
  T --> CT["Transactional consumers x4"]
  B --> CB["Bulk consumers x20"]
  CT --> SMTP["Mail provider"]
  CB -->|"rate-limited"| SMTP
```

Several details make the isolation real rather than nominal:

- **Separate consumer pools, not just separate queues.** If one listener container with one thread pool reads both queues, a slow bulk handler still occupies the shared threads. In Spring Kafka or Spring AMQP, give each listener its own container factory and concurrency.
- **Shared downstream limits.** Both consumer groups may hit the same mail provider. If the bulk consumers use the provider's entire rate limit, transactional mail is throttled anyway. Reserve part of the downstream budget — for example by rate limiting the bulk consumers ([[c12-rate-limiting]]).
- **Dead-letter queues per workload.** A message that keeps failing should be moved aside after a few attempts ([[c11-dlq]]) so it cannot block its partition or queue forever.
- **Kafka partition semantics.** Within a Kafka consumer group each partition is read by one consumer ([[c11-one-partition-one-consumer]]), so one slow message delays everything behind it *in that partition*. Separate topics isolate workloads; more partitions spread the damage of one slow key.

Priority within one queue is a weaker alternative. RabbitMQ supports priority queues, but a priority queue still shares consumers, and a burst of high-priority messages starves low priority completely. Separate queues with explicit capacity per class make the worst case for each class predictable. This is the asynchronous version of [[c12-priority-lanes]].

Monitor each queue's depth and age of oldest message separately; Kafka's equivalent is consumer lag per group ([[c11-consumer-lag]]). An aggregate "messages waiting" number hides exactly the starvation that isolation is supposed to prevent.

```quiz
Q: Transactional and bulk emails now use separate topics, but one `@KafkaListener` container with 4 threads consumes both. Is that isolated?
- [ ] Yes, separate topics are enough
- [x] No, slow bulk handling can still occupy all 4 shared consumer threads
- [ ] No, Kafka cannot consume two topics in one container
- [ ] Yes, as long as each topic has a dead-letter topic
> Isolation needs separate capacity, not just separate names. If the processing threads are shared,
> the bulk backlog still decides how quickly transactional messages are handled.
```

## Noisy-Neighbor Containment {#c12-noisy-neighbor}

A **noisy neighbour** is a tenant, customer, job or co-located service that uses so much of a shared resource that others on the same infrastructure suffer, even though nothing is broken. **Noisy-neighbour containment** is the set of limits that cap each neighbour's share so the damage stays with the one causing it. Where the earlier sections isolate *dependencies* and *workloads*, this one isolates *who is asking*.

### Where neighbours collide

In a multi-tenant SaaS application, every customer's requests share the same service instances, database and caches. One customer runs a script that hits the search API 500 times per second, or imports a ten-million-row file. Other customers see slow pages. At the infrastructure level, pods on one Kubernetes node share CPU, memory, disk and network; one pod with a memory leak or a CPU-heavy loop slows its neighbours.

### Containment tools, by layer

| Layer | Mechanism | What it caps |
|---|---|---|
| API edge | Per-tenant rate limits and quotas ([[c12-rate-limiting]]) | Request rate per customer |
| Application | Per-tenant concurrency limits (a semaphore per tenant or per tier) | In-flight work per customer |
| Async work | Per-tenant queues or fair scheduling across tenants | Backlog one tenant can create |
| Database | Per-tenant statement timeouts, row limits, separate databases for large tenants | Query cost |
| Container | Kubernetes CPU and memory `requests`/`limits`, namespace `ResourceQuota` | Node resources per pod or team |

The application-level limit is often overlooked. A rate limit of 100 requests per second does not stop a tenant whose requests each take 10 seconds from holding 1,000 concurrent threads (Little's law again). A **per-tenant concurrency cap** — "at most 10 in-flight requests per tenant", implemented as a `Semaphore` in a `ConcurrentHashMap<TenantId, Semaphore>`, or in the gateway — bounds that directly.

### Kubernetes requests and limits

In Kubernetes, a container's `requests` are what the scheduler reserves for it when choosing a node; `limits` are a hard ceiling enforced by the kernel. The two resources behave differently at the limit, and this is a common interview trap: a container over its **CPU limit** is *throttled* (it gets fewer CPU time slices and becomes slower), while a container over its **memory limit** is *killed* by the out-of-memory (OOM) killer and restarted. For a JVM this means the heap and off-heap memory must fit under the memory limit; modern JVMs read the container limit and size the default heap from it (`-XX:MaxRAMPercentage` controls the fraction). A namespace `ResourceQuota` caps the total a team can request, so one team's deployment cannot claim the whole cluster.

### Fairness versus strict partitioning

Strict per-tenant partitions waste capacity — a quiet tenant's reserved share sits idle. Many systems use **fair sharing** instead: everyone may use spare capacity, but under contention each tenant gets a weighted share, and the heaviest users are throttled first. A practical combination is a generous per-tenant hard cap (so no single tenant can take everything) plus fair queuing below it. Very large tenants are often moved to dedicated infrastructure — the "silo" model — which is effectively a cell of their own (next section).

> [!TIP] Make the limit visible
> Return HTTP 429 with a `Retry-After` header and expose per-tenant usage. A tenant who can see they hit a limit adjusts their script; one who sees random 500s opens a support ticket.

```quiz
Q: A pod with a 2 GiB memory limit and a 1 CPU limit exceeds both. What happens?
- [ ] Both are throttled
- [ ] Both cause the container to be killed
- [x] CPU use is throttled; exceeding memory gets the container OOM-killed
- [ ] The scheduler moves the pod to a larger node
> CPU is compressible — the kernel can give the container fewer time slices. Memory is not: it
> cannot be taken back without killing the process. The scheduler never moves running pods to fix
> limits.
```

## Cell / Shard Isolation {#c12-cell-architecture}

**Cell-based architecture** takes the bulkhead to its largest scale: instead of isolating pools inside one deployment, you run several complete, independent copies of the whole stack — called **cells** — and assign each customer to exactly one. A cell has its own service instances, its own database, its own queues. A bad deployment, a poison request or an overloaded database then affects only the customers in that cell. Shard isolation is the same idea applied to data: each shard serves a subset of keys, so a failing shard affects only those keys.

### Why compartments inside one deployment are not enough

Thread and connection bulkheads protect against slow dependencies, but some failures hit every compartment at once: a configuration change pushed to all instances, a code bug triggered by one unusual request that every instance can receive, a database whose storage fills up. In a single global deployment these have a **blast radius** — the share of users affected — of 100%. Cells cap it at roughly one cell's share: with 20 cells, about 5%.

### How a cell-based system is built

```mermaid title="Cells behind a thin routing layer"
flowchart TB
  U["Client"] --> R["Cell router: customerId to cell"]
  R --> C1["Cell 1: services + DB + queues"]
  R --> C2["Cell 2: services + DB + queues"]
  R --> C3["Cell 3: services + DB + queues"]
  M["Cell mapping store"] -.-> R
```

The **cell router** is the only shared component. It looks up which cell owns a customer (a mapping table, or a hash of the customer id) and forwards the request. Because it is shared, it must be as simple as possible: no business logic, heavily cached mappings, and a design that keeps routing even if the mapping store is briefly unavailable. Cells have a **fixed maximum size**; when they fill up, you add a new cell rather than growing an existing one, so every cell runs at a size that has been load-tested.

Deployments roll out **cell by cell**: first to one cell (often one holding internal or low-risk customers), watch its error rate, then the next. A bad release is caught while it affects one cell. AWS describes this approach in its Builders' Library and Well-Architected guidance, and uses cells and shuffle sharding inside several of its own services.

### Shuffle sharding

Plain sharding puts each customer on one shard. If a customer sends a poison request that crashes workers, they crash their whole shard and every other customer on it. **Shuffle sharding** assigns each customer a small random *combination* of workers instead — say 2 out of 8. Two customers share a worker often, but share *both* workers rarely: with 8 workers and pairs, there are 28 possible combinations, so a randomly chosen other customer has exactly the same pair with probability 1/28. If the poison customer takes down their two workers, most other customers still have at least one healthy worker, and clients that retry on the other worker of their pair keep working. Larger pools and combinations make full overlap very rare.

### Costs

Cells are expensive in operational terms. Every cell needs its own databases and capacity headroom, so total cost rises. Cross-cell operations — a global search, an admin report across all customers, moving a customer to another cell — become distributed problems. Data that is genuinely global (product catalogue, pricing) must be replicated into cells or served by a separate, carefully protected service. Cells pay off for large multi-tenant platforms where a full outage is very costly; a small service is better served by the in-process bulkheads earlier in this lesson.

```quiz
Q: What is the main reason a cell router must stay thin?
- [ ] Routers cannot be scaled horizontally
- [x] It is shared by all cells, so any bug or overload in it has a 100% blast radius
- [ ] Cells cannot accept requests that pass through business logic
- [ ] Thin routers allow cells to share one database
> The whole point of cells is that nothing shared can take everyone down. The router is the
> exception, so it must have the fewest reasons to fail: little code, cached mappings, no
> dependency on the cells' own databases.
```

## How it works internally

Every bulkhead in this lesson is the same mechanism: **a counter checked before work starts, plus a decision about what to do when the counter is at its limit**. For a semaphore it is `availablePermits`; for a thread pool it is the number of busy threads plus the queue length; for HikariCP it is the count of connections lent out; for Kafka it is partitions per consumer; for a Kubernetes pod it is the cgroup's CPU quota and memory limit; for a cell it is the cell's customer count.

The decision at the limit has only three options: **reject** (fail fast), **wait** (queue, ideally with a short bound), or **degrade** (do something cheaper). The bulkheads that fail in production almost always chose "wait, unbounded" by accident — an `acquire()` without timeout, an unbounded `LinkedBlockingQueue` in an executor, a 30-second pool timeout. That is why bulkheads and backpressure ([[c12-backpressure]]) are taught together: a bulkhead creates the boundary; backpressure decides what crosses it when it is full.

Bulkheads work together with the other resilience patterns in a fixed order around a single outbound call:

```mermaid title="Typical order of protections around one dependency call"
flowchart LR
  A["Request"] --> B["Bulkhead: free slot?"]
  B -->|"no"| F["Fail fast / fallback"]
  B -->|"yes"| C["Circuit breaker: closed?"]
  C -->|"open"| F
  C -->|"closed"| D["Call with timeout"]
  D -->|"error or timeout"| F
  D -->|"ok"| E["Response"]
```

The bulkhead limits **concurrency always**, healthy or not. The circuit breaker ([[c12-circuit-breakers]]) reacts to **failure rates** and stops calls entirely while the dependency is unhealthy. The timeout bounds **each call's duration**. Each covers a gap in the others: without a timeout, bulkhead slots are held forever; without a bulkhead, a slow-but-not-failing dependency never trips the breaker yet absorbs every thread; without a breaker, a dead dependency keeps receiving (bounded) traffic.

## In real systems

- **Per-dependency bulkheads** on every outbound integration of a service — payment, shipping, fraud scoring, email — each sized separately, are the most common production use. Resilience4j exposes metrics such as `resilience4j_bulkhead_available_concurrent_calls` through Micrometer; alert when a compartment is often at zero.
- **Separate deployments for different workloads** — an API deployment and a worker deployment of the same codebase, or a separate service for heavy exports — are physical bulkheads. They are simpler to reason about than many pools in one JVM.
- **Database role separation**: reporting users with connection limits and statement timeouts, read replicas for analytics.
- **Kubernetes**: requests and limits on every container, `ResourceQuota` per namespace, `PodDisruptionBudget`s and spreading across availability zones so that an infrastructure failure takes only part of the capacity.
- **Cells and shuffle sharding** at large multi-tenant providers, where a global outage is unacceptable.

## Trade-offs and alternatives

Bulkheads buy **blast-radius containment** and **predictable degradation**: you can say in advance which features fail when a given dependency is slow. The costs are tuning effort (every compartment needs a size), reserved capacity that sits idle when a workload is quiet, more threads in total for thread-pool bulkheads, and more configuration to keep consistent.

**Sizing.** Start from Little's law with measured numbers: peak arrival rate × p99 latency under normal conditions, plus headroom (often 1.5–2×). A payment call at 40 requests per second with p99 of 250 ms needs about 10 concurrent slots; 20 gives headroom. Then load-test: a bulkhead that rejects during normal peaks is too small; one that never rejects even when the dependency is slowed to its timeout is too large to protect anything. Check that the sum of compartments fits within the resources they are carved from (Tomcat threads, database connections).

**Alternatives.** A circuit breaker alone stops calls only after failures accumulate, and a slow dependency may never cross the failure threshold. Adaptive concurrency limits (as in Netflix's `concurrency-limits` library) adjust the limit automatically from observed latency, at the cost of less predictable behaviour. Load shedding ([[c12-load-shedding]]) protects a whole service but does not choose *which* workload to protect. For a small application with one dependency, a timeout and a single pool limit may be enough.

## Common mistakes

- **Adding a queue to the bulkhead.** `maxWaitDuration` of several seconds, or a thread-pool bulkhead with `queueCapacity` 1000, means requests wait instead of being rejected, and callers' threads pile up behind it. Keep waits short or zero.
- **No timeout on the guarded call.** The bulkhead caps how many calls hang, but they hang forever and the compartment stays full. Always set client timeouts.
- **Leaking permits.** Releasing outside a `finally`, or releasing only on success, slowly shrinks the bulkhead to zero.
- **"Just this one call" on the shared pool.** A new integration added without its own bulkhead becomes the next thing that can drain every thread.
- **Sizing by guesswork.** Numbers copied from another service ignore its traffic and latency. Use measured rates and load tests.
- **Ignoring the downstream total.** Per-instance pools multiplied by instance count can exceed what the database or partner API allows.
- **Treating the bulkhead as a breaker.** A bulkhead does not stop traffic to a dead dependency; it only caps concurrency. Use both.

## Interview perspective

**"What is the bulkhead pattern?"** Name the ship metaphor, then the mechanism: a separate, bounded pool of a resource per dependency or workload, and fail fast when it is full. Give the Tomcat-thread example, because it shows *why* it is needed.

**"Bulkhead versus circuit breaker?"** Strong answers say they are complementary: the bulkhead limits concurrent use all the time; the breaker reacts to error and slow-call rates and stops calls while open. A slow dependency with few errors is caught by the bulkhead first.

**"Design bulkheads for a monolith calling five external APIs."** A dedicated semaphore (or pool) per API, sized from traffic × p99 latency; the critical path (payments) gets more slots; each call has a timeout; rejection maps to a fallback or 503; metrics for available slots and rejections per compartment; a separate pool or service for batch jobs.

**Follow-ups to expect:** semaphore versus thread-pool isolation and what virtual threads change; how Kubernetes limits act as bulkheads (CPU throttled, memory OOM-killed); what a cell is and what the shared router must not do; how shuffle sharding reduces blast radius.

> [!INTERVIEW] The phrase that signals depth
> "Latency consumes concurrency." Explaining with Little's law why a *slow* dependency is more dangerous than a *dead* one shows you understand why bulkheads exist, not only what they are.

## Practice

1. Change `BulkheadDemo` so the payment bulkhead waits up to 100 ms for a permit using `tryAcquire(100, TimeUnit.MILLISECONDS)`. Predict the output, then run it. When would a short wait be worth having?
2. A service receives 120 requests per second for a fraud-scoring API with p99 latency 150 ms, and the API's timeout is 1 second. Compute the bulkhead size for normal operation, and how many threads would be held without a bulkhead if the API started timing out on every call.
3. Design connection pools for a service with 12 instances, an OLTP workload and nightly exports, against a PostgreSQL server with `max_connections = 200`. State each pool size and timeout and justify them.
4. Sketch a cell-based design for a B2B SaaS with 4,000 customers, three of which produce 30% of traffic. Where do the three large customers go, and how do you roll out a release?
5. With 10 workers and each customer assigned 3, how many distinct shuffle shards exist, and what is the chance two random customers share all three workers?

## Quick revision {#quick-revision}

- Bulkhead = separate bounded pool per dependency/workload; failure or slowness drains only its compartment.
- Latency consumes concurrency: in-flight = arrival rate × latency (Little's law); slow is worse than dead.
- Semaphore bulkhead: cap concurrent callers on the caller's thread; cheap; needs a client timeout; preferred with virtual threads.
- Thread-pool bulkhead: dedicated executor; caller can stop waiting; costs hand-offs, more threads, lost `ThreadLocal` context.
- Resilience4j: `Bulkhead` (`maxConcurrentCalls` default 25, `maxWaitDuration` default 0), `ThreadPoolBulkhead`; full → `BulkheadFullException`.
- Connection pools: split OLTP vs reporting/batch, read vs write; short acquire timeouts on critical pools; fleet total under DB `max_connections`.
- Queues: separate queues *and* consumer capacity per workload; per-workload DLQ; watch lag per group.
- Noisy neighbours: per-tenant rate *and* concurrency limits; K8s CPU limit throttles, memory limit OOM-kills; `ResourceQuota` per namespace.
- Cells: full independent stacks, customer pinned to one; thin shared router; cell-by-cell deploys; shuffle sharding shrinks overlap.
- Order around a call: bulkhead → circuit breaker → timeout → fallback.

## Key takeaways {#key-takeaways}

- Any finite resource shared by work of different criticality lets the slowest work decide availability for everything; bulkheads split it.
- A bulkhead should reject quickly when full; a queue in front of it reintroduces the pile-up it was meant to stop.
- Bulkheads cap *how many*, timeouts cap *how long*, circuit breakers decide *whether at all*; production calls need all three.
- The same idea scales from a semaphore around one client to separate pools, queues, tenants, containers and whole cells.
- Size compartments from measured traffic and latency, verify with load tests, and check that the sum fits the shared resource underneath.
