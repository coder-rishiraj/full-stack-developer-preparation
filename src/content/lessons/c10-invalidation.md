---
summary: Cache invalidation is the work of making sure a cache stops serving data after the source of truth has changed. You will learn the main strategies (invalidate-on-write, TTL, event-driven purge, versioned keys, stale-while-revalidate), the races that make each one leak stale data, and how production systems combine them.
difficulty: intermediate
minutes: 50
objectives:
  - Explain why a cache becomes wrong after a write and what a "staleness window" is
  - Implement invalidate-on-write correctly, including the order of database commit and cache delete
  - Trace the cache-aside race that refills a cache with old data, and fix it with versioned keys or short TTLs
  - Choose between delete, update, TTL, events and stale-while-revalidate for a given kind of data
  - Design a layered invalidation scheme that still bounds staleness when one mechanism fails
---

## Introduction

A cache is a copy. The moment you copy a product price from PostgreSQL into Redis, there are two places that claim to know the price, and only one of them, the database, is the **source of truth**. As long as nobody changes the price, the copy is harmless and fast. The trouble starts on the first `UPDATE`: the database now says 80, Redis still says 100, and every request served from Redis returns a wrong answer.

**Cache invalidation** is the set of techniques that make the copy stop lying: deleting it, replacing it, letting it expire, or arranging for readers to look somewhere else. It sounds trivial (delete the key when the row changes) and it is famously not. Writes happen on many code paths; caches exist in many processes, regions and layers (in-process, Redis, CDN, browser); messages get lost; and concurrent readers can put an old value back after you deleted it. Phil Karlton's line, "There are only two hard things in Computer Science: cache invalidation and naming things", is quoted so often because engineers keep rediscovering it.

The consequences are concrete. A stale price means selling at the wrong amount. A stale inventory count means overselling. A stale permission means a user whose access was revoked can still read data, which is a security bug, not a performance bug. That is why every cache you add needs an explicit answer to: *when this data changes, how long can readers keep seeing the old version, and what makes it stop?*

This lesson teaches the four nested concepts of the module: [[c10-invalidate-on-write|invalidate-on-write]], [[c10-versioned-keys|versioned and namespaced keys]], [[c10-stale-while-revalidate|stale-while-revalidate]], and the reasons [[c10-invalidation-hardest|invalidation is hard]]. The system-design view of the same problem lives in [[d7-cache-invalidation]].

## Before you start

- **Cache-aside** — the read path "check cache, on miss load from DB and fill cache". See [[c10-cache-aside]].
- **TTL and expiry** — how `EXPIRE` and `SET ... EX` work in Redis. See [[c10-ttl]].
- **Read-through / write-through** — the alternative where the cache layer itself talks to the DB. See [[c10-read-through-write-through]].
- **Basic Redis commands** — `GET`, `SET`, `DEL`. See [[c10-strings]].

## The intuition

Picture a whiteboard in an office lobby showing today's lunch menu, copied from the kitchen's order system. Visitors read the whiteboard because walking to the kitchen is slow. When the chef swaps the soup, someone has to fix the board. There are only a few ways to do that:

- The chef walks out and **erases** the soup line right after changing it. The next visitor who wants the soup sees a blank and asks the kitchen. That is invalidate-on-write.
- The board says "valid until 12:00" and is wiped at noon regardless. That is a **TTL**: simple, but wrong between the change and noon.
- The chef posts a note on a shared noticeboard, and a runner fixes every board in the building. That is **event-driven invalidation**.
- Instead of erasing, the chef starts a fresh board titled "Menu v8", and everyone is told to read v8. The old v7 board is ignored and eventually thrown away. That is **versioned keys**.
- Visitors may read the board even after noon, but the first one who does so after noon sends a runner to the kitchen to refresh it. That is **stale-while-revalidate**.

The analogy breaks down in one important place: in real systems many people write to the board at the same time, and a slow runner can arrive with an *old* menu after the chef already erased the line. That race is the heart of why invalidation is hard, and it gets its own section below.

## The staleness window

Every strategy can be measured by its **staleness window**: the time between the source of truth changing and the last reader seeing the old value. You cannot make it zero with a cache that lives on another machine, because the database commit and the cache update are two separate operations on two separate systems with no shared transaction. What you can do is make the window small and, crucially, **bounded**: guarantee that even in the worst case (a lost message, a crashed process) old data dies within some known time.

| Strategy | Typical window | Worst case if something fails |
|---|---|---|
| TTL only | Up to the TTL | Up to the TTL |
| Invalidate-on-write (DEL after commit) | Milliseconds | Forever, unless a TTL is also set |
| Event-driven purge | Consumer lag (ms to seconds) | Forever, unless a TTL is also set |
| Versioned keys | Time to read the new version number | Bounded by how the version is read |
| Stale-while-revalidate | Up to the stale allowance plus refresh time | Bounded by a hard max age |

The middle rows reveal the single most useful rule in this lesson: **active invalidation makes staleness short; a TTL makes it bounded. Use both.** A TTL on every cached mutable entry is the safety net that catches the invalidation you forgot or the event you lost.

## Invalidate-on-Write {#c10-invalidate-on-write}

**Invalidate-on-write** means that the code path which changes data in the database also removes (or replaces) the corresponding cache entries, so the next read loads fresh data. It is the default partner of the [[c10-cache-aside|cache-aside]] read pattern: reads fill the cache lazily, writes clear it.

### Delete, don't update

There are two ways to "fix" the cache on a write. You can **update** it (write the new value into Redis) or **delete** it (`DEL product:42`) and let the next reader reload. Deleting is the usual recommendation, for three reasons.

First, the cached value is often not the row you just wrote. A `ProductView` might join the product, its category, the current discount and the stock level. The code that changes the discount would have to rebuild the whole view to update it correctly; it is easy to write only the changed field and leave the object inconsistent. Deleting forces the next reader to build the whole view from the database, which is the code path that already knows how.

Second, updates race with each other. If two writers set the price to 90 and then 80, their database commits happen in one order, but their cache `SET` calls can arrive in the other order, leaving 90 in the cache permanently. Two `DEL` calls in any order leave the same result: no entry.

Third, you might be caching something nobody reads. Updating spends work populating entries that may never be requested; deleting costs one command.

The price of deleting is one cache miss per write. For a very hot key that miss can turn into a burst of database queries (a **stampede**, covered in [[c10-stampede]]), so hot keys sometimes justify updating in place or using a lock around the refill.

### Commit first, then delete

Order matters. Consider the two options:

1. **Delete, then commit.** Between the `DEL` and the commit, a reader misses, reads the *old* row from the database (the new one is not committed yet) and puts it back in the cache. The cache now holds the old value with no further invalidation coming. This order is broken.
2. **Commit, then delete.** After the commit, the database holds the new value. The `DEL` removes the old copy; the next reader loads the new one. This is the correct order.

In Spring, `@CacheEvict` on a `@Transactional` method needs care here, because by default the eviction runs when the method returns, which can be before the surrounding transaction commits if the transaction was started by an outer caller. A robust pattern is to evict in an after-commit hook:

```java title="ProductService.java"
// Fragment of a Spring Boot 3 service; StringRedisTemplate and the repository are injected.
@Transactional
public void changePrice(long productId, BigDecimal newPrice) {
    productRepository.updatePrice(productId, newPrice);

    // Run the DEL only once the database has really committed the new price.
    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
        @Override
        public void afterCommit() {
            redis.delete("product:" + productId);
        }
    });
}
```

If the transaction rolls back, `afterCommit` never runs, so you do not throw away a perfectly valid cache entry for a write that never happened. If Redis is unreachable when `afterCommit` runs, the delete fails; that is exactly the case the TTL safety net exists for, and many teams also log and retry the delete.

### Which keys die?

The hardest part in practice is not the `DEL`, it is knowing *what to delete*. Changing a product's price may affect `product:42`, `category:7:page:1`, `search:shoes:sort=price`, and a CDN URL. Three techniques help:

- **A key catalogue.** Document, per entity type, every key pattern that embeds it. Code reviews check new caches against it.
- **Reverse index sets.** When you cache `category:7:page:1`, also `SADD deps:product:42 category:7:page:1`. On a product write, `SMEMBERS deps:product:42` lists the keys to delete. Never use `KEYS product:*` in production: it scans the whole keyspace while blocking Redis's single command thread ([[c10-keyspace-scan]] covers `SCAN` instead).
- **Versioned namespaces**, described in the next section, which avoid enumerating keys at all.

### Event-driven invalidation

When the service that writes the data is not the service that caches it, the writer cannot call `DEL` on someone else's keys. Instead it publishes a domain event and a consumer does the invalidation:

```mermaid title="Event-driven invalidation across services"
sequenceDiagram
    participant S as Catalog service
    participant DB as PostgreSQL
    participant K as Kafka
    participant W as Cache invalidator
    participant R as Redis
    S->>DB: UPDATE product SET price = 80
    S->>K: ProductUpdated(id=42)
    K->>W: deliver event
    W->>R: DEL product:42
```

Message brokers such as Kafka deliver **at least once**, so the consumer may see the same event twice. `DEL` is naturally idempotent, which is another point in favour of deleting rather than updating. The weak spot is publishing: if the service commits the row and then crashes before sending the event, no invalidation ever happens. The transactional outbox pattern fixes that by writing the event to an outbox table in the same transaction; a TTL on the cache bounds the damage if it is not used. Redis Pub/Sub can also carry invalidation messages, but it is fire-and-forget: a subscriber that is disconnected misses messages permanently ([[c10-pubsub-limits]]).

## Versioned / Namespaced Keys {#c10-versioned-keys}

**Versioned keys** put a version number into the cache key itself, such as `product:42:v8`. When the data changes, the version goes up, so readers start asking for a key that does not exist yet, miss, and load fresh data. Nothing has to be deleted; the old key simply stops being read and expires on its own TTL.

### Why it fixes the refill race

Invalidate-on-write has a gap that commit ordering cannot close. Reader A misses the cache and reads the old row. Before A writes it into Redis, writer B commits a new value and deletes the key. Then A, delayed by a garbage-collection pause or a slow network, writes the *old* value into the cache. B's delete has already happened, so the stale value stays until its TTL.

| Time | Reader A | Writer B | Database | Cache `product:42` |
|---|---|---|---|---|
| t1 | `GET` misses | | price=100 | (empty) |
| t2 | reads row: price=100 | | price=100 | (empty) |
| t3 | | commits price=80 | price=80 | (empty) |
| t4 | | `DEL product:42` | price=80 | (empty) |
| t5 | `SET product:42 price=100` | | price=80 | **price=100** |

With versioned keys, A fills `product:42:v7`, the version it read. After B's commit, the current version is 8, so every reader asks for `product:42:v8`. A's late write lands on a key nobody reads. The program below simulates both interleavings in one thread so the order is deterministic:

```java title="StaleRace.java"
import java.util.HashMap;
import java.util.Map;

public class StaleRace {
    static Map<String, String> db = new HashMap<>();
    static Map<String, String> cache = new HashMap<>();

    public static void main(String[] args) {
        db.put("product:42", "price=100");

        // Reader A misses the cache and reads the database (old value).
        String readByA = db.get("product:42");
        // Writer B commits the new price and deletes the cache key.
        db.put("product:42", "price=80");
        cache.remove("product:42");
        // Reader A, delayed, now fills the cache with what it read earlier.
        cache.put("product:42", readByA);

        System.out.println("db    = " + db.get("product:42"));
        System.out.println("cache = " + cache.get("product:42"));

        // Versioned keys: the key embeds the row version, so A's late write
        // lands on a key nobody reads any more.
        Map<String, Integer> version = new HashMap<>(Map.of("product:42", 7));
        cache.clear();
        int vSeenByA = version.get("product:42");
        String oldValue = "price=100";
        version.put("product:42", 8);          // B commits: version 7 -> 8
        cache.put("product:42:v" + vSeenByA, oldValue);   // A's late fill
        String liveKey = "product:42:v" + version.get("product:42");
        System.out.println("live key " + liveKey + " -> " + cache.get(liveKey));
        System.out.println("orphan   product:42:v7 -> " + cache.get("product:42:v7"));
    }
}
```

```output
db    = price=80
cache = price=100
live key product:42:v8 -> null
orphan   product:42:v7 -> price=100
```

The first half reproduces the stale refill: the database says 80 and the cache says 100. In the second half, the live key is empty, so the next reader will miss and load price=80; the stale value sits on an orphaned key until its TTL removes it.

### Where does the version come from?

The catch is that a reader needs the *current* version before it can build the key. Common sources:

- **A version column** on the row, often the same one JPA uses for optimistic locking (`@Version`). This works when the reader already has the row or a cheap way to read just the version, for example from a list query that returned ids and versions.
- **A version counter in Redis**: `INCR ver:product:42` on every write, and readers `GET ver:product:42` before building the data key. That is two round trips per read (pipelining can merge them) but the counter is tiny and fast. If the counter key is lost, readers fall back to version 0 and could see an old `v0` entry, so give data keys a TTL and keep counters non-evictable or recreate them from the database.
- **Content hashes** for immutable artefacts: `app.3f9a1c.js`. The name changes whenever the content does, so the file can be cached forever. This is how front-end builds make CDN caching safe.

### Namespaced keys: invalidating a whole group

Versioning also solves "delete everything about tenant 9" or "delete every search page" without enumerating keys. Put a **namespace version** in the key prefix:

```text
ns:tenant:9           -> 14            (a counter)
t9:v14:product:42     -> {...}
t9:v14:search:shoes   -> {...}
```

Readers first fetch `ns:tenant:9`, then build keys under `t9:v14:`. To invalidate the entire tenant, `INCR ns:tenant:9`. Every key under `v14` becomes unreachable at once, in one O(1) command, and the old entries expire through their TTLs or get evicted by the memory policy ([[c10-memory-eviction]]). Memory is the trade-off: until those orphans expire, they occupy space, so namespaced versions need TTLs on data keys.

Versioned keys do not remove all races. If a reader fetches version 7, the writer bumps to 8, and the reader then reads the row (already at 8) and stores it under `v7`, no harm is done, because `v7` is never read again. But if the version number itself is cached locally and not refreshed, the reader keeps building old keys. Treat the version lookup as part of the data's freshness budget.

## Stale-While-Revalidate {#c10-stale-while-revalidate}

**Stale-while-revalidate (SWR)** is a policy where, once a cached entry passes its freshness lifetime, the cache keeps serving the old value for a limited extra period while it fetches a new one in the background. Readers get a fast, slightly old answer instead of waiting for the database, and the entry is refreshed without a burst of simultaneous misses.

### The HTTP origin

The name comes from HTTP. RFC 5861 defines a `Cache-Control` extension:

```text
Cache-Control: max-age=60, stale-while-revalidate=30
```

For the first 60 seconds the response is fresh and served from cache. Between 60 and 90 seconds a cache that supports the directive may serve the stale copy immediately and revalidate it with the origin in the background. After 90 seconds the copy may not be served without revalidating first. Browsers and CDNs implement this (support varies by product; this lesson does not test any browser). Front-end data libraries such as SWR and TanStack Query use the same idea in the client.

### Building SWR on Redis

Redis has no built-in SWR, but it is easy to model with two timestamps stored alongside the value: a **soft expiry** (after which the value is stale and should be refreshed) and a **hard expiry** (a real Redis TTL, after which the key is gone):

```java title="SwrCache.java"
// Fragment: assumes a Redis client "redis", a JSON codec, a loader and an executor.
record Entry(String value, long softExpiresAt) {}

String get(String key) {
    Entry e = codec.decode(redis.get(key));            // null if hard-expired
    long now = System.currentTimeMillis();
    if (e == null) {
        return loadAndStore(key);                       // true miss: caller waits
    }
    if (now >= e.softExpiresAt()
            && redis.set("refresh:" + key, "1", SetArgs.nx().ex(10))) {
        executor.submit(() -> loadAndStore(key));       // one caller refreshes
    }
    return e.value();                                   // everyone gets the cached value
}

String loadAndStore(String key) {
    String fresh = loader.load(key);
    long soft = System.currentTimeMillis() + 60_000;    // fresh for 60 s
    redis.setex(key, 90, codec.encode(new Entry(fresh, soft)));  // gone after 90 s
    return fresh;
}
```

The `SET refresh:<key> 1 NX EX 10` is the important line. `NX` means only the first caller to notice staleness gets to schedule a refresh; the others keep returning the stale value. Without it, a hot key that goes stale would trigger a refresh from every concurrent request, which is the stampede SWR is meant to prevent. The 10-second expiry on the flag means a refresher that crashes does not block refreshes forever.

### When SWR is appropriate

SWR trades **freshness for latency and stability**. It suits data where a few extra seconds of staleness are harmless and where predictable latency matters: product descriptions, recommendation lists, configuration, rendered pages, exchange rates for display. It is wrong for data where a stale read causes harm: account balances, stock at checkout, permissions, anything security-related. Note also that SWR alone does not react to writes; it is often combined with invalidate-on-write (a write deletes the key, which forces a real miss) so that changes made by your own system show up immediately while SWR handles background refresh of data from slower sources.

## How it works internally

A Redis `DEL` is O(1) per key for strings; deleting a large hash, set or sorted set is O(n) in its elements and can block the server thread, which is why `UNLINK` exists (it removes the key from the keyspace immediately and frees memory in a background thread). For invalidation of big collections prefer `UNLINK`.

Expiry is handled two ways inside Redis: **lazily**, when a command touches an expired key, and **actively**, by a background cycle that samples keys with TTLs and deletes expired ones ([[c10-expiration-strategies]]). That means an expired key is never *returned*, even if its memory has not been reclaimed yet; for correctness you can rely on a TTL, for memory you rely on the background cycle.

In a replicated setup, the primary performs the `DEL` and replicates it. A client reading from a replica can briefly see the old value after the primary deleted it ([[c10-replica-lag]]). If you read from replicas, add replication lag to your staleness window.

## Why Invalidation Is Hard {#c10-invalidation-hardest}

Cache invalidation is hard because a cache creates a **second copy of data that has no transaction with the first**, and the system then has to keep the copies consistent across many writers, many readers, many caches and unreliable networks. Each of those multipliers adds a way to leave stale data behind. Understanding the specific failure modes is what turns "it's hard" into a design you can defend.

**1. No atomic commit across two systems.** PostgreSQL and Redis cannot commit together. Whatever order you pick, there is a moment where one is updated and the other is not, and a crash at that moment leaves them inconsistent. Commit-then-delete minimises the window; it does not remove it. A process that crashes between the commit and the `DEL` leaves stale data until the TTL.

**2. Concurrent readers refill old data.** The race traced in the versioned-keys section happens even with perfect ordering, because a reader's database read and its cache write are also two separate steps. Mitigations: versioned keys, short TTLs, or a "delayed double delete" (delete, then delete again a few hundred milliseconds later to catch late refills), which narrows rather than closes the gap.

**3. Many write paths.** The admin UI, the bulk import job, a database migration, a support engineer's SQL fix and a second microservice can all change the same row. Each one that forgets to invalidate becomes a bug that shows up weeks later as "prices are sometimes wrong". Centralising writes behind one service, or invalidating from the database's change stream (change data capture with tools such as Debezium), catches writes that bypass application code.

**4. Many derived keys.** One row feeds many cached views (lists, searches, aggregates, rendered pages). Knowing all dependents is a dependency-tracking problem. Over-invalidating ("flush everything on any write") is safe but can empty the cache and overload the database; under-invalidating serves stale data.

**5. Many cache layers.** A request can hit a browser cache, a CDN, an in-process cache like Caffeine and Redis before the database. Deleting the Redis key does nothing to the other three. Each layer needs its own mechanism: HTTP headers and CDN purge APIs, local eviction via Pub/Sub ([[c10-cache-coherence]]), and the Redis delete.

**6. Many regions and replicas.** A global system might run a Redis per region. Deleting in `us-east` leaves `eu-west` stale unless the invalidation event is fanned out to every region, and replicas lag behind primaries.

**7. Unreliable delivery.** Events can be lost (Pub/Sub), duplicated (Kafka at-least-once) or reordered. Invalidation must be idempotent (delete is) and must have a backstop (TTL).

**8. The cure can hurt more than the disease.** Invalidating a hot key causes a burst of misses; invalidating a namespace causes a cold cache. Invalidation design includes protecting the database afterwards: request coalescing, locks around refill, SWR, and [[c10-ttl-jitter|TTL jitter]] so entries do not all expire together.

The practical response is defence in depth rather than one perfect mechanism:

```mermaid title="Layered invalidation"
flowchart LR
    W["Write commits"] --> D["DEL after commit"]
    W --> E["Domain event or CDC"]
    E --> F["Fan-out: other services, regions, local caches"]
    D --> T["TTL on every mutable entry"]
    F --> T
    T --> M["Staleness bounded even if a step fails"]
```

And a classification step before any of it: decide per data type how stale it may be. Inventory at checkout and permissions might allow zero, so read them from the database (or skip caching them, see [[c10-when-not-to-cache]]); product descriptions might allow minutes; a blog post might allow hours.

## Worked example: designing invalidation for a product page

Requirements: a product page shows name, description, price and stock. Prices change a few times a day from an admin tool and from a pricing service; stock changes on every order; descriptions change weekly.

1. **Split by staleness tolerance.** Description and name: cache as `product:{id}:info`, TTL 1 hour, invalidate-on-write from the admin tool. Price: `product:{id}:price`, TTL 5 minutes, invalidated by a `PriceChanged` event that both the admin tool and the pricing service publish. Stock: do not cache the authoritative number; show a cached "in stock / low / out" badge with a 30-second TTL, and check real stock in the database at checkout.
2. **Order of operations.** Every writer commits first, then publishes (via an outbox table) the event. The invalidator consumes it and `DEL`s the price key in every region.
3. **Backstop.** The 5-minute TTL bounds staleness if an event is lost. Add ±10% jitter so prices of products updated in a bulk import do not all expire in the same second.
4. **Hot products.** For the top sellers, the refill after a delete uses a short `SET NX` lock so only one request queries the database.
5. **CDN.** The rendered HTML is cached at the CDN with `max-age=30, stale-while-revalidate=30`, so CDN staleness is bounded at about a minute without purge calls.

The result: price staleness is usually milliseconds, never more than about five minutes; checkout never sells stock that does not exist; and a lost event or crashed process degrades freshness rather than correctness.

## In real systems

- **Spring Cache** offers `@Cacheable`, `@CachePut` and `@CacheEvict`; `@CacheEvict(allEntries = true)` clears a whole named cache, which in Redis-backed setups can mean scanning many keys, so use it sparingly.
- **Change data capture** (Debezium reading the PostgreSQL write-ahead log) is a popular way to drive invalidation, because it sees every committed change regardless of which code path made it.
- **CDNs** expose purge-by-URL and purge-by-tag (surrogate keys) APIs; product updates often call both the Redis delete and a CDN tag purge.
- **Asset fingerprinting** (`main.3f9a1c.js`) is versioned keys applied to static files and is why front-end bundles can be cached for a year.
- **Facebook's memcache paper** (2013) describes "leases", a token given on miss that lets the cache reject a late refill after an invalidation, which addresses the same stale-refill race at very large scale.

## Trade-offs and alternatives

| Approach | Strength | Cost | Good for |
|---|---|---|---|
| TTL only | No write-path code | Guaranteed staleness up to TTL | Low-stakes data, data owned elsewhere |
| Delete on write | Fresh quickly, simple | Miss after each write, must cover every path | Most mutable entities |
| Update on write (write-through) | No miss after write | Update races, partial objects | Hot keys with one writer |
| Event-driven | Works across services | Broker, lag, lost-publish risk | Microservices |
| Versioned keys | Closes refill race, group invalidation | Extra lookup, orphaned memory | Lists, tenants, assets |
| Stale-while-revalidate | Stable latency, no stampede | Serves known-stale data | Display data, pages |

Alternatives to invalidation altogether: do not cache mutable data that must be exact; cache only immutable data (content-addressed); or use a materialised view refreshed on a schedule, which turns invalidation into a periodic rebuild.

## Common mistakes

> [!MISTAKE] Deleting before committing
> Calling `DEL` before the transaction commits lets a concurrent reader reload the old row and cache it with nothing left to remove it. Delete after the commit, ideally from an after-commit hook.

- **No TTL because "we invalidate on write".** One forgotten code path or lost event then serves stale data forever. Every mutable cached entry gets a TTL.
- **Updating the cached object field by field.** The cache ends up with a mix of new and old fields. Delete and let the read path rebuild the full object.
- **`KEYS pattern` to find keys to delete.** It blocks Redis while it walks the entire keyspace. Track dependents in sets or use namespace versions.
- **Invalidating only the local region or only Redis.** Replicas, other regions, in-process caches and CDNs still hold the old data.
- **Flushing everything on every deploy or write.** The cold cache sends full traffic to the database at the worst moment.
- **Caching permissions with a long TTL.** Revocation then takes effect late. Keep authorisation data uncached or invalidated synchronously with a short TTL.

## Interview perspective

**"Why is cache invalidation hard?"** A strong answer names concrete causes: no atomic commit between DB and cache, the read-refill race, many write paths, derived keys, multiple layers and regions, lossy delivery. Then gives the response: delete after commit, TTL as a backstop, events or CDC for cross-service writes, versioned keys for races and groups.

**"Delete or update the cache on write?"** Delete: idempotent, order-independent, rebuilds the whole object correctly. Update only for hot keys with a single writer, accepting the race risk.

**"Walk me through the cache-aside race."** Draw the five-step timeline: A misses, A reads old, B commits, B deletes, A writes old. Fixes: versioned keys, leases, short TTL, delayed double delete. Interviewers look for whether you know commit ordering alone does not fix it.

**"How would you invalidate across microservices and regions?"** Outbox plus domain events (or CDC), an idempotent invalidator per region, TTL as safety net, and a plan for the miss storm.

```quiz
Q: A service commits a price change and then runs `DEL product:42`. A user still sees the old price for the next five minutes, until the key's TTL expires. Which explanation fits best?
- [ ] Redis `DEL` is asynchronous and took five minutes to apply
- [x] A reader that loaded the old row before the commit wrote it back into the cache after the `DEL`
- [ ] Commit-then-delete is the wrong order; it should be delete-then-commit
- [ ] The TTL prevented the `DEL` from removing the key
> This is the cache-aside refill race: the reader's database read happened before the commit, and its cache write happened after the delete, so the stale value survives until the TTL. `DEL` is synchronous, and delete-then-commit is worse, not better. Versioned keys or leases close this gap.
```

```quiz
Q: Why do namespaced version keys (`t9:v14:...`) make "invalidate all of tenant 9" cheap?
- [ ] They make `KEYS t9:*` run in constant time
- [ ] Redis deletes all keys sharing a prefix automatically
- [x] One `INCR` of the namespace counter makes readers build new keys, so old ones are never read again
- [ ] They store the whole tenant in a single hash that can be deleted at once
> Readers fetch the namespace version before building keys, so after `INCR` they look under `v15` and miss. Nothing is enumerated or deleted; old keys expire via TTL or eviction. Redis has no prefix delete, and `KEYS` is always O(N).
```

```quiz
Q: For which data is stale-while-revalidate the weakest fit?
- [ ] A product description
- [ ] A rendered marketing page
- [x] A user's role and permissions
- [ ] A list of recommended articles
> SWR deliberately serves data known to be stale. That is fine for display content, but serving old permissions means a revoked user keeps access during the stale window, which is a security bug.
```

## Practice

1. Take the `StaleRace` program and add a "delayed double delete": after A's late `put`, delete the key again. Print the cache. Then explain in two sentences why the delay must be longer than a typical reader's database round trip, and why this still does not fully close the race.
2. Design the keys and invalidation for a blog where posts belong to authors and tags, and pages list "latest posts by tag". Which writes invalidate which keys? Where would a namespace version help?
3. Write the after-commit eviction for a Spring service that changes a user's email, where the user is cached both as `user:{id}` and `user:by-email:{email}`. Remember the old email key.
4. For a CDN-cached API response, choose `max-age` and `stale-while-revalidate` values for (a) a weather forecast, (b) a stock ticker for display, (c) a shopping cart. Justify each, including "do not cache".

## Quick revision {#quick-revision}

- Cache = second copy with no shared transaction with the DB; invalidation makes it stop serving old data.
- Staleness window: time readers can see old data. Active invalidation makes it short; TTL makes it bounded. Use both.
- Invalidate-on-write: commit first, then `DEL` (after-commit hook). Prefer delete over update: idempotent, order-independent, rebuilds whole object.
- Delete-before-commit lets a reader re-cache the old row.
- Refill race: reader reads old, writer commits and deletes, reader writes old. Fix: versioned keys, leases, short TTL, delayed double delete.
- Versioned keys: `product:42:v8`; version from row column, Redis `INCR` counter or content hash. Old keys orphaned until TTL.
- Namespace version: `INCR ns:tenant:9` invalidates a whole group in O(1).
- Event-driven: domain event or CDC to invalidator; at-least-once is fine because `DEL` is idempotent; outbox avoids lost publishes; Pub/Sub is lossy.
- SWR: serve stale after soft expiry, refresh once in background (`SET NX` flag), hard TTL caps it. HTTP: `max-age=60, stale-while-revalidate=30` (RFC 5861).
- Never `KEYS` in production; use dependency sets, namespaces, `SCAN`; `UNLINK` for big values.
- Every layer (browser, CDN, local, Redis, replicas, regions) needs its own invalidation.

## Key takeaways {#key-takeaways}

- Every cache needs a stated staleness tolerance and a mechanism that enforces it.
- Commit to the database first, then delete the cache entry; deleting is safer than updating.
- Commit ordering does not stop a slow reader from re-caching old data; versioned keys and short TTLs do.
- A TTL on every mutable entry is the safety net for forgotten paths and lost events.
- Stale-while-revalidate trades a bounded amount of staleness for stable latency and no stampedes; never use it for security-sensitive data.
- Invalidation is hard because of many writers, keys, layers and regions over unreliable delivery, so design in layers rather than trusting one mechanism.
