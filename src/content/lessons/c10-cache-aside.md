---
summary: Cache-aside is the pattern most services use with Redis - the application reads the cache first, loads from the database on a miss, and invalidates the cache on writes. You will learn its read and write paths, the races that make it serve stale data, how it compares with read-through, write-through and write-behind, when caching is the wrong answer, and how to stop a cache stampede.
difficulty: intermediate
minutes: 65
objectives:
  - Implement the cache-aside read and write paths and justify deleting rather than updating on write
  - Calculate hit ratio and explain how hits, misses and miss latency determine the benefit of a cache
  - Compare cache-aside, read-through, write-through and write-behind on consistency, latency and failure behaviour
  - Decide when not to cache, using read-to-write ratio, reuse, staleness tolerance and cost
  - Diagnose a cache stampede and apply single-flight loading, locks, early refresh or stale serving
---

## Introduction

A product page needs the product's name, price and description. Loading them takes a database query of, say, 8 ms, and the page is viewed 5,000 times a second. Most of those queries return exactly the same row as the query a millisecond earlier. The database is doing the same work thousands of times, and when traffic doubles it becomes the bottleneck.

A **cache** keeps a copy of recently used data somewhere faster and cheaper to read than the original — here, in Redis, where a lookup takes well under a millisecond over the network. The original remains the **source of truth**; the cache is a disposable copy.

The question is who moves data between the two. In **cache-aside** (also called **lazy loading**), the application does it. On a read, it asks the cache; if the value is there, done; if not, it reads the database, stores the result in the cache, and returns it. On a write, it updates the database and removes the stale cache entry. The cache sits *aside* the data path: the database knows nothing about it, and the cache knows nothing about the database.

Cache-aside is the default pattern for Redis in backend services because it can be added one method at a time, works with any database, and caches only data that is actually requested. Its weaknesses are just as important to understand: stale data when invalidation goes wrong, races between readers and writers, and load spikes when popular entries expire. This lesson covers all of them, together with the alternative patterns and the cases where you should not cache at all.

## Before you start

- **Redis strings and expiry** — `GET`, `SET key value EX seconds`, `DEL`. See [[c10-strings]] and [[c10-ttl]].
- **Basic SQL access from Java** — what a repository call such as `findById` does. See [[c8-spring-data-jpa-module]].
- **Threads and races** — two threads interleaving reads and writes. See [[c3-race-conditions]].

## The intuition

A chef keeps the ingredients used most often on the counter and everything else in the walk-in fridge. When a recipe needs butter, the chef checks the counter first. If the butter is there, that is a **hit** and costs a second. If not, that is a **miss**: walk to the fridge, take the butter, and leave some on the counter for next time. The counter is small, so things that have not been used for a while get put back.

When the supplier delivers a new batch of butter, the chef puts it in the fridge and throws away the counter portion, rather than trying to cut and arrange a fresh portion on the counter immediately. The next recipe that needs butter will fetch it.

That is cache-aside: check near, fall back to far, populate on the way back, and discard on change. The analogy stops working in one place. In a kitchen, one person does everything in order. In a service, hundreds of threads on dozens of machines do it at once, and the next sections are mostly about what goes wrong when they interleave.

## The cache-aside read and write paths

```mermaid title="Cache-aside: read path and write path"
sequenceDiagram
  participant App
  participant Cache as Redis
  participant DB as Database
  App->>Cache: GET product:1
  alt hit
    Cache-->>App: value
  else miss
    Cache-->>App: nil
    App->>DB: SELECT ... WHERE id = 1
    DB-->>App: row
    App->>Cache: SET product:1 value EX 300
  end
  Note over App,DB: later, on update
  App->>DB: UPDATE product SET ... WHERE id = 1
  App->>Cache: DEL product:1
```

The read path has three steps: try the cache, load from the database on a miss, populate the cache. The write path has two: write the database, then delete the key. The following program implements both with a `HashMap` standing in for Redis and another for the database, so it runs anywhere and you can watch the counters.

```java title="CacheAsideDemo.java"
import java.util.HashMap;
import java.util.Map;

public class CacheAsideDemo {
    static final Map<Long, String> db = new HashMap<>(Map.of(1L, "Keyboard", 2L, "Mouse"));
    static final Map<String, String> cache = new HashMap<>(); // stands in for Redis
    static int hits, misses, dbReads;

    static String getProduct(long id) {
        String key = "product:" + id;
        String cached = cache.get(key);          // 1. try the cache
        if (cached != null) { hits++; return cached; }
        misses++;
        dbReads++;
        String fromDb = db.get(id);              // 2. miss: go to the source of truth
        if (fromDb != null) cache.put(key, fromDb); // 3. populate for next time
        return fromDb;
    }

    static void renameProduct(long id, String name) {
        db.put(id, name);                        // write the database first
        cache.remove("product:" + id);           // then delete, do not update, the entry
    }

    public static void main(String[] args) {
        for (long id : new long[] {1, 1, 2, 1, 2}) System.out.print(getProduct(id) + " ");
        System.out.println();
        renameProduct(1, "Mech Keyboard");
        System.out.println(getProduct(1) + ", " + getProduct(1));
        System.out.printf("hits=%d misses=%d dbReads=%d hitRatio=%.2f%n",
                hits, misses, dbReads, hits / (double) (hits + misses));
    }
}
```

```output
Keyboard Keyboard Mouse Keyboard Mouse 
Mech Keyboard, Mech Keyboard
hits=4 misses=3 dbReads=3 hitRatio=0.57
```

Trace it. The first read of product 1 misses and loads from the database; the second hits. Product 2 misses once, then hits. After `renameProduct`, the cache entry for product 1 is gone, so the next read misses, loads the *new* name, and the read after that hits. Seven reads cost three database reads.

In a real Spring service the same shape looks like this (a fragment: it assumes an injected `RedisTemplate<String, Product>` with a JSON serializer and a Spring Data repository):

```java title="ProductService.java (fragment)"
public Product getProduct(long id) {
    String key = "product:" + id;
    Product cached = redis.opsForValue().get(key);
    if (cached != null) return cached;

    Product p = repo.findById(id).orElseThrow();
    redis.opsForValue().set(key, p, Duration.ofMinutes(5)); // TTL as a safety net
    return p;
}

@Transactional
public void updateProduct(Product p) {
    repo.save(p);
    // run the delete after the transaction commits, or a reader can re-cache old data
    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
        @Override public void afterCommit() { redis.delete("product:" + p.getId()); }
    });
}
```

Spring's `@Cacheable` and `@CacheEvict` annotations generate exactly this pattern around a method when backed by `RedisCacheManager`; they are cache-aside implemented by an aspect, not a different pattern.

### Why delete instead of update on write

It seems more efficient to write the new value into the cache on update, saving the next reader a miss. Deleting is preferred for three reasons.

First, **concurrent writers can leave the cache wrong for good**. Writer A sets the price to 10 and writer B to 12. In the database, B commits last, so the price is 12. But the cache updates can arrive in the opposite order — A's `SET` is delayed by a GC pause — and the cache holds 10 until the TTL expires. A `DEL` has no value to get out of order: whichever arrives last, the key is gone and the next reader loads 12.

Second, **the cached form is often derived**. A product view may join prices, stock and reviews. Recomputing it on every write duplicates the read logic in the write path and wastes work if nobody reads it before the next change.

Third, **writes to rarely read data do not fill the cache**.

Update-on-write is reasonable when the value is simple, writes for a key are serialised (one owner), and a miss is expensive. Otherwise, delete.

### Why write the database first

If you delete the cache *before* writing the database, a reader can slip into the gap: it misses, reads the old row, and caches it — and the write that follows leaves the old value in the cache. Writing the database first and deleting afterwards closes most of that window. Doing the delete **after the transaction commits** matters too: deleting inside the transaction lets a reader load the uncommitted-and-therefore-invisible old row and re-cache it.

### The race that remains

Even with the right order, one interleaving still caches stale data:

| Time | Reader | Writer | Cache | Database |
|---|---|---|---|---|
| t1 | `GET` misses | | empty | price 10 |
| t2 | reads price 10 from DB | | empty | price 10 |
| t3 | (paused) | `UPDATE` price 12, commit | empty | price 12 |
| t4 | | `DEL product:1` | empty | price 12 |
| t5 | `SET product:1` price 10 | | **price 10** | price 12 |

The reader loaded old data before the update and stored it after the invalidation. The cache is now stale until the TTL expires. This needs the reader to be slower than an entire write, so it is rare, but at high traffic rare things happen daily. That is why every cache-aside entry should have a **TTL as a safety net**: it bounds how long any such mistake can last. Stronger fixes include a short **delayed second delete** (delete again a second or so later), storing a version number with the value and refusing to overwrite a newer version (a Lua script compares versions inside Redis), or driving invalidation from the database's change log ([[c10-invalidate-on-write]], [[c10-versioned-keys]]).

> [!IMPORTANT] Cache-aside is eventually consistent
> There is always a window in which the cache and database disagree. Design for a bounded window (invalidation plus TTL) rather than pretending it is zero. Data that cannot tolerate any window should not be read through this cache; see "When Not to Cache".

## Cache Hit & Cache Miss {#c10-cache-hit-miss}

A **cache hit** is a read that finds the requested value in the cache and returns it without touching the source of truth. A **cache miss** is a read that does not find it, so the application must fetch the value from the database (and in cache-aside, store it in the cache afterwards). Every caching decision comes back to how often each happens and what each costs.

### Hit ratio and effective latency

The **hit ratio** is hits divided by total lookups. In the demo above it was 4 / 7 ≈ 0.57. The value of the cache follows from a simple weighted average. If a hit costs `h` and a miss costs `m` (the cache lookup plus the database read plus the cache write), the average read costs:

```text
average latency = hitRatio × h + (1 − hitRatio) × m
```

With `h` = 0.5 ms and `m` = 9 ms:

| Hit ratio | Average latency | Database reads per 10,000 requests |
|---|---|---|
| 0.50 | 4.75 ms | 5,000 |
| 0.90 | 1.35 ms | 1,000 |
| 0.99 | 0.59 ms | 100 |

Two lessons come out of this table. Going from 90% to 99% hits barely changes average latency, but it cuts database load *tenfold* — that is usually the real reason for the cache. And at low hit ratios the cache can make things *worse*: every miss pays the cache round trip on top of the database read, so a cache with a 10% hit ratio adds latency to 90% of requests.

### Kinds of misses

Not all misses are the same, and naming them tells you what to fix.

- **Cold (compulsory) misses** — the first request for a key ever, or after a restart or deploy with an empty cache. Fixed by warming the cache for known-hot keys, or tolerated.
- **Expiry misses** — the key's TTL ran out. Controlled by TTL length, and dangerous when many keys expire together ([[c10-ttl-jitter]]).
- **Invalidation misses** — the key was deleted because the data changed. Expected; the cost of correctness.
- **Capacity (eviction) misses** — Redis hit `maxmemory` and evicted the key under its eviction policy ([[c10-memory-eviction]]). A sign the cache is too small or full of rarely used keys.
- **Misses for data that does not exist** — the database also has nothing. Without care, every request for a non-existent ID goes to the database.

### Negative caching

That last case is both a performance problem and an attack surface: an attacker who requests random product IDs bypasses the cache entirely. **Negative caching** stores a marker meaning "not found" (for example the string `"__none__"`) with a short TTL, such as 30–60 seconds. Later lookups hit the marker and return "not found" without touching the database. Keep the TTL short, because when the item is created the marker must disappear (delete it on create, as with any write). For very large ID spaces, a Bloom filter in front of the cache can reject IDs that cannot exist.

### Measuring

Redis tracks `keyspace_hits` and `keyspace_misses` in `INFO stats`, but those count every key lookup on the server, across all applications and key types. Measure hit ratio in the application, per cache name, alongside miss latency and the database load the cache absorbs. A dashboard that shows only "Redis is up" says nothing about whether the cache is doing its job.

## Read-Through & Write-Through {#c10-read-through-write-through}

**Read-through** and **write-through** are caching patterns in which the *cache layer* (a library or a caching product), rather than your business code, is responsible for talking to the database. In read-through, the application asks only the cache; on a miss, the cache calls a loader to fetch the value from the database, stores it and returns it. In write-through, the application writes to the cache, and the cache synchronously writes to the database before acknowledging the write.

```mermaid title="Read-through and write-through: the cache owns the database calls"
sequenceDiagram
  participant App
  participant Cache as Cache layer
  participant DB as Database
  App->>Cache: get(product:1)
  alt miss
    Cache->>DB: loader(1)
    DB-->>Cache: row
  end
  Cache-->>App: value
  App->>Cache: put(product:1, value)
  Cache->>DB: writer(1, value)
  DB-->>Cache: ok
  Cache-->>App: ok
```

### How they differ from cache-aside

The difference is **who owns the logic**, not what happens on the wire. With cache-aside, every caller writes "check, load, populate" (or uses an annotation that generates it). With read-through, that logic lives once inside the cache abstraction, configured with a loader function. Caffeine's `LoadingCache` is a read-through cache in Java:

```java title="Read-through with Caffeine (fragment)"
LoadingCache<Long, Product> products = Caffeine.newBuilder()
        .maximumSize(10_000)
        .expireAfterWrite(Duration.ofMinutes(5))
        .build(id -> repo.findById(id).orElse(null)); // the loader: called only on a miss

Product p = products.get(42L); // callers never see the miss
```

Redis itself does not call your database. Plain Redis is therefore used in cache-aside style, and "read-through with Redis" means a library in your application (Redisson's `RMapCache` with a `MapLoader`, or a JCache provider with a `CacheLoader`) that performs the loading on Redis's behalf. Products such as Hazelcast, Apache Ignite and Amazon DynamoDB Accelerator (DAX) run the loader inside the caching tier.

A practical benefit of read-through libraries is that they usually **coalesce concurrent misses**: Caffeine's `get` runs the loader once per key while other callers for that key wait, which prevents stampedes inside one process.

### Write-through

On a write-through `put`, the cache layer writes the database and the cache together and returns only when both succeeded. Reads that follow find fresh data in the cache, so the cache is always warm for recently written keys and is never stale *because of that write*.

The costs are real. Every write pays the database latency *and* the cache latency. Data that is written but never read still occupies cache memory (usually combined with a TTL). And "both succeeded" is not a transaction: if the database write succeeds and the cache write fails, or the process crashes between them, the two disagree, so write-through implementations either write the database first and treat the cache write as best-effort with invalidation on failure, or rely on a caching product that coordinates both. Write-through also does not help with changes made to the database by other paths (batch jobs, admin SQL), which bypass the cache entirely.

| | Cache-aside | Read-through | Write-through |
|---|---|---|---|
| Who calls the database | Application | Cache layer (loader) | Cache layer (writer) |
| Cache contents | Only data that was read | Only data that was read | Data that was written (plus read-through for misses) |
| Freshness after a write | Stale until invalidated or expired | Same as cache-aside, unless paired with write-through | Fresh for writes that go through the cache |
| Write latency | Database + `DEL` | Unchanged | Database + cache, synchronous |
| Typical Java tools | `RedisTemplate`, `@Cacheable` | Caffeine `LoadingCache`, JCache loader | JCache writer, Redisson `MapWriter` |

Read-through and write-through are often used together, giving a cache that is both the read and write entry point. Choose them when you want the caching logic in one place and the cache library supports your database; choose cache-aside when you want explicit control, any database, and the simplest failure behaviour (if Redis is down, read the database).

## Write-Behind / Write-Back {#c10-write-behind}

**Write-behind** (also called **write-back**) is a pattern in which the application writes to the cache, gets an immediate acknowledgement, and the cache layer writes the change to the database **later**, asynchronously, often batching or merging many changes into fewer database writes. The cache temporarily holds data that the database does not have yet.

```mermaid title="Write-behind: acknowledge first, persist later"
sequenceDiagram
  participant App
  participant Cache as Cache layer
  participant Q as Pending writes
  participant DB as Database
  App->>Cache: put(views:9, +1)
  Cache->>Q: record change
  Cache-->>App: ok (fast)
  Note over Q,DB: every second, or every N changes
  Q->>DB: UPDATE ... (batched, coalesced)
```

### Why anyone accepts the risk

Write-behind exists for write-heavy workloads where the database cannot keep up with one write per event, or where write latency matters more than immediate durability. Consider a video's view counter incremented 20,000 times a second. Writing each increment to PostgreSQL would need 20,000 row updates a second on one hot row, each taking a row lock. With write-behind, each view is an `INCR` in Redis, and a background job reads the counter once a second and writes the total to the database: twenty thousand writes become one. That is **write coalescing**, and it is the main benefit, together with absorbing bursts that the database could not take directly.

The same idea appears inside every database and operating system: dirty pages in a buffer pool or page cache are written to disk later, in batches. CPU caches call it write-back as well.

### What it costs

The cache becomes, for a while, the **only copy** of acknowledged writes. If the cache node crashes before flushing, those writes are lost unless the cache itself is durable (Redis persistence with `appendfsync always` is slow; `everysec`, the common setting, can lose about a second of writes; see [[c10-persistence]]). Other consequences follow:

- **The database is stale.** Reports, other services and anything that reads the database directly see old data until the flush.
- **Ordering and failures need care.** If a flush fails, the pending changes must be retried without reordering, and without applying an increment twice.
- **Constraints are checked late.** A write the database would reject (a unique constraint, a foreign key) has already been acknowledged to the user.
- **Operations are harder.** Shutting down, scaling and failing over must drain or hand off pending writes.

A pattern that keeps the benefit while reducing the risk is to make the buffered data easy to rebuild or acceptable to lose: approximate counters, analytics, "last seen" timestamps, likes. Money, orders and anything with legal weight should be written to a durable store first; if you need asynchronous fan-out of those writes, use a durable log (Kafka, Redis Streams with persistence, or a transactional outbox) rather than a cache buffer.

| Pattern | Write acknowledged after | Data at risk if the cache dies | Good for |
|---|---|---|---|
| Cache-aside | Database commit | None (cache is a copy) | General reads |
| Write-through | Database and cache write | None beyond in-flight requests | Read-after-write freshness |
| Write-behind | Cache write only | Everything not yet flushed | High-rate counters, metrics |

> [!WARNING] Write-behind changes what "saved" means
> Once you adopt write-behind, an acknowledged write is no longer durable in the database. Make that explicit in the design, decide how much loss is acceptable, and monitor the size and age of the pending-write backlog.

## When Not to Cache {#c10-when-not-to-cache}

**Knowing when not to cache** means recognising the data and access patterns for which a cache costs more than it saves: in latency, in hardware, in operational complexity, or in correctness. A cache is a trade: you accept possibly stale data and an extra moving part in return for cheaper reads. When the reads are not repeated, not expensive, or not allowed to be stale, the trade is bad.

### The checklist

A read path is a good caching candidate when all of these hold:

1. **The same data is read many times between changes.** A high read-to-write ratio and high key reuse produce a high hit ratio.
2. **Staleness is tolerable** for some defined window, or invalidation is reliable enough to keep the window tiny.
3. **The miss is expensive** compared with a cache lookup: a slow query, a remote call, a computation.
4. **The hot set fits in memory.** A small fraction of keys gets most of the traffic.

When one of these fails, consider the cases below.

### Cases where caching hurts

**Data that must be strongly consistent.** An account balance used to approve a payment, stock levels during a flash sale, a seat in a booking system. A stale read here is a business error, not a cosmetic one. Read these from the database inside a transaction, with row locks or optimistic version checks ([[c8-optimistic-locking]], [[c7-row-locks]]). You may still cache a *display* copy, clearly separated from the copy used for decisions.

**Highly volatile data.** A live auction's current bid changes many times a second. Every change invalidates the entry, so the hit ratio collapses and you pay for invalidation traffic on top. Push the updates to clients instead, or read from a store built for it.

**Low reuse.** Long-tail search queries, one-off reports, per-request unique computations. The hit ratio is near zero, and every miss pays an extra round trip. Worse, those one-off keys fill memory and evict hot keys, a problem called **cache pollution**.

**Reads that are already cheap.** A primary-key lookup on an indexed table, with the data in the database's buffer pool, can take well under a millisecond inside the database. Adding Redis adds serialisation and a network hop for a small gain, plus staleness. Tune the query, the index or the connection pool first.

**Read-your-own-writes paths.** A user updates their profile and is redirected to it. If the profile page reads a cache that has not yet been invalidated (or that a race re-populated), they see the old data and assume the save failed. Bypass the cache for that user for a short time after a write, or read from the primary.

**Sensitive data.** Credentials, full payment details and personal data that each request uses once gain nothing from caching and increase the number of places a breach can expose. If personal data must be cached, key it per user, give it short TTLs, and never under a shared key that another tenant could read.

**Large blobs.** Images, videos and big files belong in object storage behind a Content Delivery Network (CDN), not in Redis memory.

**Write-heavy data with constant invalidation.** If every write deletes the entry and writes outnumber reads, the cache mostly holds data that is about to be thrown away.

### Alternatives worth considering first

Before adding a cache, ask whether the database can answer fast enough with a better index, a covering index or a rewritten query. A **read replica** serves read-heavy traffic with replica lag measured in milliseconds to seconds and no invalidation code at all. A **materialised view** or precomputed table handles expensive aggregations. A search engine handles text search. HTTP caching and CDNs handle public, cacheable responses closer to the user ([[c4-http-caching]]).

### Measure, then decide

The decision should come from numbers: measure the hit ratio per cache, the miss latency, and how much database load the cache removes. A cache whose hit ratio stays low after warm-up is overhead; remove it or narrow it to the keys that are actually hot. Treat each cache as a feature with a cost, not as a free speed-up.

> [!MISTAKE] "Add Redis" as the first response to a slow endpoint
> A slow query cached behind Redis is still slow on every miss, and now it is also inconsistent. Profile first: an `EXPLAIN` that shows a sequential scan is usually fixed by an index, with no new failure modes.

## Cache Stampede / Thundering Herd {#c10-stampede}

A **cache stampede** (also called a **thundering herd** or **dog-piling**) happens when a popular cache entry is missing — because it expired, was invalidated, or the cache restarted — and many concurrent requests all miss at the same moment and all go to the database to rebuild the same value. The database receives, in a fraction of a second, the load the cache normally absorbs. It slows down, so rebuilds take longer, so even more requests pile up behind the miss.

### Seeing it happen

The program below releases 50 threads at once against an empty cache, the situation right after a hot key expires. The database load takes 200 ms. The naive version lets every miss load; the **single-flight** version lets only the first caller load while the others wait for its result.

```java title="StampedeDemo.java"
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class StampedeDemo {
    static final ConcurrentHashMap<String, String> cache = new ConcurrentHashMap<>();
    static final ConcurrentHashMap<String, CompletableFuture<String>> inFlight =
            new ConcurrentHashMap<>();
    static final AtomicInteger dbLoads = new AtomicInteger();

    static String loadFromDb(String key) {
        dbLoads.incrementAndGet();
        try { Thread.sleep(200); } catch (InterruptedException e) { throw new RuntimeException(e); }
        return "value-of-" + key;
    }

    static String naiveGet(String key) {
        String v = cache.get(key);
        if (v != null) return v;
        v = loadFromDb(key);           // every concurrent miss reaches the database
        cache.put(key, v);
        return v;
    }

    static String singleFlightGet(String key) {
        String v = cache.get(key);
        if (v != null) return v;
        // only the first caller creates the future; the rest wait on the same one
        CompletableFuture<String> f = inFlight.computeIfAbsent(key, k ->
                CompletableFuture.supplyAsync(() -> {
                    String loaded = loadFromDb(k);
                    cache.put(k, loaded);
                    return loaded;
                }));
        try { return f.join(); } finally { inFlight.remove(key, f); }
    }

    static int run(java.util.function.Function<String, String> getter) throws Exception {
        cache.clear();
        dbLoads.set(0);
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(50)) {
            for (int i = 0; i < 50; i++) pool.submit(() -> { start.await(); return getter.apply("hot"); });
            start.countDown(); // release all 50 requests at once, as when a hot key expires
        }
        return dbLoads.get();
    }

    public static void main(String[] args) throws Exception {
        System.out.println("naive:        " + run(StampedeDemo::naiveGet) + " DB loads");
        System.out.println("single-flight: " + run(StampedeDemo::singleFlightGet) + " DB loads");
    }
}
```

```output
naive:        50 DB loads
single-flight: 1 DB loads
```

The naive count depends on thread scheduling; with a 200 ms load and all threads released together it was 50 in every run on a JDK 21 machine, and it can be slightly lower if some threads start late enough to find the cached value. The single-flight count is always 1. `ConcurrentHashMap.computeIfAbsent` runs its function at most once per absent key, so exactly one `CompletableFuture` is created; the other 49 callers `join` the same future. Removing the entry in `finally` with `remove(key, f)` lets a later miss start a fresh load, and only removes *this* future, not a newer one. (`ExecutorService` became `AutoCloseable` in Java 19; the try-with-resources waits for all tasks.)

### Mitigations

Single-flight inside one JVM removes duplicates *per process*. With 40 application instances, the database can still see 40 simultaneous loads. The mitigations below are usually combined.

**1. Request coalescing in each process.** The code above, or `@Cacheable(sync = true)` in Spring, or Caffeine's `LoadingCache`. Cheap and always worth having for hot keys.

**2. A distributed rebuild lock.** The first instance to miss acquires a short lock in Redis and rebuilds; the others wait briefly and re-read the cache, or serve a stale copy.

```text title="Rebuild lock in Redis (pseudo-flow)"
SET lock:product:1 <random-token> NX PX 5000
  -> OK   : this caller rebuilds, SETs product:1, then releases the lock
            (release only if the value is still <random-token>, using a Lua script)
  -> nil  : another caller is rebuilding; sleep 50 ms and GET product:1 again,
            or return the stale copy
```

The `PX` expiry ensures a crashed rebuilder does not hold the lock forever; the random token stops one caller from deleting another's lock ([[c10-setnx-lock]]). The cost is added latency for the waiting callers.

**3. Serve stale while revalidating.** Store the value with a *logical* expiry inside it (or keep a second copy with a longer TTL). When the logical expiry passes, one caller refreshes in the background while everyone else keeps getting the slightly old value. No request waits on the database. This is the best experience when brief staleness is acceptable ([[c10-stale-while-revalidate]]).

**4. Probabilistic early expiration.** Each reader, as an entry approaches expiry, refreshes it early with a probability that rises as the expiry gets closer. With many readers, one of them refreshes shortly before expiry, so the entry never actually disappears under load. A widely cited formula (from the paper "Optimal Probabilistic Cache Stampede Prevention", known as XFetch) refreshes when `now − delta × beta × ln(random()) ≥ expiry`, where `delta` is how long the rebuild takes and `beta` (default 1) tunes eagerness.

**5. Jittered TTLs.** If thousands of keys are written at the same time with the same TTL (after a deploy or a bulk warm-up), they all expire in the same second: a stampede across many keys rather than one. Adding random jitter to TTLs spreads the expiries ([[c10-ttl-jitter]]).

**6. Never expire the hottest keys; refresh them.** For a handful of keys known to be hot (the home page, a configuration document), a background job can refresh them on a schedule, and readers never see a miss.

**7. Protect the database anyway.** Bulkheads, connection-pool limits and circuit breakers make sure that if a stampede gets through, the database degrades gracefully instead of falling over and taking every other feature with it.

| Technique | Stops duplicates across | Readers wait? | Serves stale data? |
|---|---|---|---|
| In-process single-flight | One process | Yes, for one load | No |
| Distributed lock | All processes | Yes, or fall back to stale | Optional |
| Stale-while-revalidate | All processes (with a lock for the refresh) | No | Yes, briefly |
| Probabilistic early refresh | All processes, probabilistically | No | No |
| TTL jitter | Many keys expiring together | — | No |

### The Redis-restart case

A stampede across *all* keys happens when the cache comes back empty: Redis restarts without persistence, a failover promotes an empty replica, or a new cluster replaces the old one. Plan for it: warm the hottest keys before sending traffic, ramp traffic gradually, and make sure the database can survive the cold-start miss rate for the time it takes to warm up.

> [!INTERVIEW] "A hot key expires and the database falls over. What do you do?"
> Explain the mechanism (concurrent misses all rebuilding), then layer fixes: single-flight per instance, a Redis `SET NX PX` rebuild lock or stale-while-revalidate across instances, jittered TTLs to avoid synchronised expiry, and database-side protection. Mention measuring the miss rate and rebuild time, since they decide which fix is enough.

## In real systems

Most Spring Boot services start with `spring-boot-starter-data-redis` and `spring-boot-starter-cache`, annotate read methods with `@Cacheable("products")` and writes with `@CacheEvict`, and configure `RedisCacheConfiguration.defaultCacheConfig().entryTtl(Duration.ofMinutes(10))` with a JSON serializer. Two settings deserve attention: `@Cacheable(sync = true)` coalesces misses within one instance, and `disableCachingNullValues()` versus caching nulls decides whether you get negative caching. Teams then add hit-ratio metrics per cache through Micrometer.

At larger scale, invalidation moves out of the request path: services publish change events, or a change-data-capture pipeline (Debezium reading the database log) deletes cache keys after every commit, which also catches writes that bypass the service. Very hot data is cached twice, in a small in-process cache (Caffeine) in front of Redis, with short TTLs to limit staleness ([[c10-local-vs-remote-cache]]).

The cache must also fail safely. If Redis is down or slow, cache-aside reads should time out quickly (tens of milliseconds) and fall back to the database, ideally behind a circuit breaker, without the fallback itself overloading the database.

## Trade-offs and alternatives

Cache-aside is simple, explicit, works with any database and caches only what is read. It survives cache outages gracefully, since the database is always the authority. Its costs are that every caller must handle misses and invalidation correctly, that a stale window always exists, and that cold starts and expiries cause load spikes. Read-through moves the loading logic into a library; write-through improves freshness at the price of write latency; write-behind buys write throughput by risking data loss. And the cheapest cache is often no cache, when an index or a replica solves the problem.

## Common mistakes

**Forgetting to invalidate on one write path.** The admin tool or a batch job updates the table directly, and the cache serves old data until TTL. Centralise writes, or invalidate from the database change stream.

**No TTL.** Without expiry, any missed invalidation or race leaves an entry wrong forever, and unused entries pile up until eviction. Always set a TTL.

**Updating the cache on write under concurrency.** Out-of-order `SET`s leave an old value cached. Delete instead, or version the values.

**Deleting before the transaction commits.** A reader re-caches the old row. Delete after commit.

**Not caching "not found".** Requests for missing IDs all reach the database. Cache a short-lived negative marker.

**Letting a Redis outage take the service down.** Long client timeouts and no fallback turn a cache problem into a full outage. Use short timeouts, a circuit breaker and a database fallback with its own limits.

**Inconsistent keys.** Two code paths build `product:1` and `products:1`, so invalidation deletes the wrong one. Build keys in one place ([[c10-key-naming]]).

## Interview perspective

**"Walk me through cache-aside."** Read: `GET`; on miss, query, `SET` with TTL, return. Write: update the database, commit, then `DEL`. Then volunteer the weaknesses: the stale-set race, the need for a TTL, stampedes, and fallbacks when Redis is down.

**"Why delete and not update the cache on write?"** Concurrent writers can apply cache updates out of order and leave a wrong value; deletes are order-independent and avoid recomputing derived values.

**"Compare write-through and write-behind."** Write-through acknowledges after both stores are written: fresh, slower writes, no extra data loss. Write-behind acknowledges after the cache only: fast and coalesced, but the database lags and unflushed writes can be lost.

**"When would you not cache?"** Strongly consistent decision data, highly volatile data, low-reuse keys, already-fast queries, sensitive data. Strong candidates quantify: hit ratio, miss cost, staleness budget.

**"What is a thundering herd and how do you prevent it?"** Concurrent misses on a hot key all hitting the database; fix with single-flight, a distributed rebuild lock, stale-while-revalidate, early refresh and TTL jitter.

## Practice

1. Extend `CacheAsideDemo` with negative caching: a lookup for a missing ID should hit the database once, then return "not found" from the cache until the marker expires or the product is created.
2. Draw the interleaving that leaves a stale value when the cache is deleted *before* the database update, and show how deleting after commit changes it.
3. Your product cache has a 35% hit ratio. List four questions you would ask before deciding whether to tune it or remove it.
4. Modify `StampedeDemo` so that, while a load is in flight, callers receive the previous value instead of waiting (stale-while-revalidate).
5. A page-view counter receives 20,000 increments a second. Sketch a write-behind design with Redis and PostgreSQL, and state exactly what is lost if Redis crashes.

```quiz
Q: In cache-aside, why should the write path delete the cache entry after the database commit rather than before the update?
- [ ] Deleting first is slower because Redis must find the key
- [x] If you delete first, a concurrent reader can miss, load the old row and re-cache it before the update lands
- [ ] Redis rejects DEL on keys that are being read
- [ ] Deleting after commit guarantees the cache can never be stale
> Deleting before the write opens a gap in which a reader repopulates the cache with the old value, which then stays until the TTL. Deleting after commit closes most of that window, but not all of it: a slow reader can still re-cache old data, which is why a TTL is kept as a safety net.
```

```quiz
Q: A cache hit costs 0.5 ms and a miss costs 9 ms. What happens to database load when the hit ratio rises from 90% to 99%?
- [ ] It halves
- [x] It drops to one tenth
- [ ] It stays the same, because only latency changes
- [ ] It rises, because more data is cached
> Database reads equal the miss count: 10% of requests at 90% hits, 1% at 99% hits, a tenfold reduction. Average latency improves only from 1.35 ms to 0.59 ms, which is why database offload is usually the main benefit of a high hit ratio.
```

```quiz
Q: Which pattern acknowledges a write before the database has it?
- [ ] Cache-aside
- [ ] Write-through
- [x] Write-behind
- [ ] Read-through
> Write-behind writes to the cache, acknowledges, and flushes to the database later, so unflushed writes are lost if the cache fails. Cache-aside and write-through both acknowledge only after the database write; read-through describes reads, not writes.
```

```quiz
Q: Forty application instances each use in-process single-flight for a hot key. When the key expires under heavy load, how many database loads can still happen at once?
- [ ] Exactly one
- [x] Up to forty, one per instance
- [ ] Zero, because single-flight serves stale data
- [ ] One per request
> In-process coalescing only deduplicates within one JVM, so each instance can still issue one load. A distributed lock in Redis, stale-while-revalidate or early refresh is needed to reduce that to one across the fleet.
```

## Quick revision {#quick-revision}

- **Cache-aside**: read = `GET` → on miss query DB → `SET ... EX ttl` → return. Write = update DB → commit → `DEL`.
- Delete rather than update on write: deletes are order-independent and avoid recomputation. Delete after commit, never before the update.
- A stale-set race remains (slow reader re-caches old data after the delete); always keep a TTL; stronger fixes are delayed double delete, versioned values, change-data-capture invalidation.
- **Hit ratio** = hits / lookups; average latency = r·h + (1−r)·m; database load = miss count. 90% → 99% hits cuts DB reads 10×.
- Miss kinds: cold, expiry, invalidation, eviction, non-existent data (fix with **negative caching**, short TTL, or a Bloom filter).
- **Read-through**: the cache layer calls a loader on miss (Caffeine `LoadingCache`, JCache). **Write-through**: the cache layer writes DB and cache synchronously; fresher reads, slower writes.
- **Write-behind**: acknowledge after the cache, flush later in batches; coalesces writes; risks losing unflushed writes; good for counters and metrics, not money.
- **Don't cache**: strongly consistent decision data, volatile data, low reuse, already-fast reads, read-your-writes paths, sensitive data, large blobs. Consider indexes, replicas, materialised views first.
- **Stampede**: many concurrent misses rebuild one hot key. Fix with single-flight (`@Cacheable(sync = true)`), `SET NX PX` rebuild lock, stale-while-revalidate, probabilistic early refresh, TTL jitter, background refresh, DB protection.

## Key takeaways {#key-takeaways}

- Cache-aside keeps the database as the source of truth and the cache as a disposable copy that the application fills on misses and deletes on writes.
- It is eventually consistent; invalidation after commit plus a TTL bounds the stale window but cannot make it zero.
- Hit ratio decides whether a cache helps; its main payoff at high hit ratios is database offload.
- Read-through and write-through move cache logic into a library; write-behind trades durability for write throughput.
- Some data should not be cached at all; measure before adding a cache and remove caches that do not earn their cost.
- Stampedes come from concurrent misses on hot keys and need coalescing across processes, not just within one.
