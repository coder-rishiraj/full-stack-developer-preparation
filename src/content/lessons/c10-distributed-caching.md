---
summary: Distributed caching puts a shared cache such as Redis between many application instances and the database. You will learn when a local in-process cache is enough, how to keep several instances coherent, why a single hot key can melt one node, and how Redis decides what to throw away when memory runs out.
difficulty: intermediate
minutes: 50
objectives:
  - Compare an in-process cache (Caffeine) with a shared Redis cache on latency, consistency and memory
  - Design a two-level cache and explain how local copies are kept coherent after writes
  - Detect and mitigate hot keys and key skew in a Redis deployment
  - Choose a maxmemory policy for a cache, a session store or a queue, and explain approximate LRU and LFU
  - Plan for Redis being slow or down without taking the database down with it
---

## Introduction

When an application runs as a single process, caching is easy: keep a `HashMap` (or better, a bounded cache library) in memory and look things up before hitting the database. Then the application grows to ten instances behind a load balancer, and three problems appear at once. Each instance has its own copy of the cache, so the same data is loaded ten times and held in memory ten times. When one instance updates a product, the other nine keep serving the old version. And every instance restart starts cold, sending its traffic straight to the database.

**Distributed caching** answers those problems by moving the cache out of the application processes into a shared service, most commonly Redis (or a managed version such as Amazon ElastiCache, Azure Cache for Redis, or the Redis-compatible Valkey). Every instance reads and writes the same keys, so a delete in one place is seen by all, data is loaded once, and restarting an app instance does not lose the cache.

That shift has costs: a network round trip on every lookup, a new component that can fail, finite memory that must be managed, and load that is no longer spread evenly. This lesson covers the four nested concepts that capture those trade-offs: [[c10-local-vs-remote-cache|local cache versus Redis]], [[c10-cache-coherence|coherence across instances]], [[c10-hot-keys|hot keys and skew]], and [[c10-memory-eviction|maxmemory and eviction policies]]. The system-design view is in [[d5-caching]] and [[d5-local-distributed-cache]].

## Before you start

- **Cache-aside and hit/miss** — the basic read path and what hit ratio means. See [[c10-cache-aside]] and [[c10-cache-hit-miss]].
- **Cache invalidation** — why a write must remove old entries. See [[c10-invalidation]].
- **Redis replication and cluster basics** — primaries, replicas and hash slots. See [[c10-replication]] and [[c10-cluster]].
- **TTL** — key expiry. See [[c10-ttl]].

## The intuition

Think of a team of chefs (application instances) and a walk-in pantry far away (the database). Each chef can keep a small shelf next to their station (a local cache): instant to reach, but small, and when the head chef changes a recipe, each shelf has to be fixed separately. Or the team can share one large fridge in the middle of the kitchen (Redis): a few steps away from everyone, big, and when a recipe changes there is exactly one place to fix it. Many kitchens use both: the shelf for the handful of things used every minute, the fridge for everything else.

The analogy also shows the other two problems. If every chef reaches for the same jar in the shared fridge at once, they queue at that one shelf even though the rest of the fridge is idle: a **hot key**. And when the fridge is full, someone must decide what to throw out: an **eviction policy**.

## Local Cache vs Redis {#c10-local-vs-remote-cache}

A **local cache** (also called an in-process or L1 cache) lives inside the application's own memory, for example a Caffeine cache in a Java service. A **remote cache** (an L2 cache) such as Redis runs as a separate server that every application instance reaches over the network. They differ mainly in speed, sharing and capacity.

### Speed

A local lookup is a hash-table read in the same process: typically well under a microsecond, with no serialisation because the cached object is already a Java object on the heap. A Redis lookup involves serialising the key, a network round trip, Redis's own processing (very fast, in the microseconds), and deserialising the value. Within one data centre the round trip is usually in the range of a few hundred microseconds to a millisecond. That is still far faster than most database queries, but it is two to three orders of magnitude slower than a local read. For data read thousands of times per request, such as configuration or currency tables, that difference matters.

### Sharing and consistency

A local cache is private. With ten instances, a product can be cached ten times with ten different ages. An update on instance 1 can delete instance 1's copy, but the other nine have no idea. Redis is shared: one `DEL` removes the only copy, and every instance's next read loads fresh data. Shared state is also what makes Redis useful beyond caching: sessions, rate-limit counters and distributed locks only work if every instance sees the same value.

### Capacity and restarts

A local cache competes with the application for heap. Large caches increase garbage-collection work and are duplicated across instances, so a 2 GB cache on 20 pods costs 40 GB. Redis memory is separate, sized once, and can be sharded across nodes with Redis Cluster. A local cache is empty after every deploy or restart; Redis survives app restarts (and with persistence enabled, Redis restarts too, see [[c10-persistence]]).

| | Local (Caffeine) | Redis |
|---|---|---|
| Latency | Sub-microsecond, no serialisation | Network round trip plus serialisation |
| Shared across instances | No | Yes |
| Invalidation | Must reach every instance | One place |
| Memory | Heap, duplicated per instance | Separate, shardable |
| Survives app restart | No | Yes |
| Failure mode | None beyond the app | Network or Redis outage |

### Two-level caching

Many systems use both: check the local cache, then Redis, then the database. The local tier absorbs very hot reads; Redis provides sharing and a warm second tier.

```mermaid title="Two-level cache read path"
flowchart LR
    R["Request"] --> L{"L1 local hit?"}
    L -- yes --> A["Return"]
    L -- no --> X{"L2 Redis hit?"}
    X -- yes --> F1["Fill L1"] --> A
    X -- no --> DB["Load from DB"] --> F2["Fill Redis and L1"] --> A
```

The rule of thumb: give the L1 tier a **much shorter TTL** than Redis (seconds rather than minutes), keep it small (bounded by size), and use it only for data that tolerates that short staleness or that has a coherence mechanism, described next. In Caffeine that looks like `Caffeine.newBuilder().maximumSize(10_000).expireAfterWrite(Duration.ofSeconds(10)).build()`.

Choose local-only when there is one instance, or when the data is effectively immutable (reference tables, compiled templates). Choose Redis-only when correctness across instances matters more than the last half-millisecond. Choose both when a small set of keys is extremely hot.

## Coherence Across Instances {#c10-cache-coherence}

**Cache coherence** is the property that all copies of a cached item agree with each other and with the source of truth closely enough for the application's needs. With a single shared Redis it is mostly automatic, because there is one copy. It becomes a design problem as soon as there are copies Redis does not control: local L1 caches in each instance, Redis replicas, and caches in other regions.

### The L1 problem

Instance A updates product 42 in the database and deletes `product:42` in Redis. Instance B still has product 42 in its local Caffeine cache and will keep serving it until the L1 entry expires. Three techniques, often combined, keep B coherent:

1. **Short L1 TTL.** The simplest: if L1 entries live 5 seconds, staleness is at most about 5 seconds. No messaging needed. This is often enough.
2. **Invalidation broadcast.** After the write, A publishes the key on a Redis Pub/Sub channel (`PUBLISH cache-invalidate product:42`). Every instance subscribes and evicts that key from its L1. Pub/Sub is fire-and-forget: an instance that is disconnected while the message is sent never receives it ([[c10-pubsub-limits]]). Pair broadcasts with a short TTL so a missed message is bounded. Redis Streams or Kafka give durable delivery if you need it.
3. **Redis client-side caching.** Since Redis 6, the server can track which keys a client has read (`CLIENT TRACKING ON`) and push an invalidation message to that client when any of those keys is modified or expires. In default mode the server remembers keys per client; in broadcasting mode (`BCAST` with `PREFIX`) it notifies clients about all changes to given prefixes without remembering per-client keys. Invalidation messages are delivered over a RESP3 connection, or redirected to a separate RESP2 connection subscribed to the `__redis__:invalidate` channel. Client libraries (for example Lettuce's client-side caching support and the Jedis 5 cache) build L1 caches on top of it. If the connection drops, the client must flush its local cache because it may have missed invalidations.

### Replicas and regions

Reading from Redis replicas spreads load but adds **replication lag**: replication is asynchronous, so a replica can return a value the primary has already deleted ([[c10-replica-lag]]). For data where a user must see their own write, read from the primary right after writing. Across regions, each region usually has its own Redis; a write in one region must send invalidations to all regions (often via the same event stream that carries the data change), and staleness budgets must include cross-region delay.

### A worked coherence timeline

| Time | Instance A | Redis | Instance B L1 (TTL 10 s) | B returns |
|---|---|---|---|---|
| 0 s | | price=100 | price=100 (filled at 0 s) | 100 |
| 2 s | commit price=80, `DEL`, `PUBLISH` | (empty) | evicted on message | |
| 2.1 s | | | miss, reads Redis, misses, loads DB | 80 |
| Lost message case: 2.1 s | | (empty) | price=100 still | 100 |
| Lost message case: 10 s | | | L1 entry expires | 80 on next read |

With the broadcast, B is stale for about 100 ms. Without it (or if the message is lost), B is stale until 10 s. The TTL is what turns "possibly forever" into "at most 10 seconds".

## Hot Keys & Skew {#c10-hot-keys}

A **hot key** is a single key that receives a disproportionate share of traffic, such as the homepage configuration, a celebrity's profile, or a flash-sale product. **Skew** is the more general situation where load or data is spread unevenly across the nodes of a sharded system. Both matter because Redis spreads work by key: whatever node owns a key does all the work for that key.

### Why one key can overload a node

Redis executes commands on a single main thread per instance ([[c10-single-threaded-event-loop]]). In Redis Cluster, every key maps to one of 16,384 hash slots (CRC16 of the key, modulo 16384), and each slot is owned by one primary. Adding nodes spreads *different keys* across more machines, but one key always lives on one node. If `product:flash-sale` receives 300,000 reads per second, that node's thread and network card absorb all of them while the other nodes are idle. Large values make it worse: a 500 KB value read 10,000 times per second is 5 GB/s of network traffic from one node.

Skew also comes from **big keys** (a sorted set with millions of members that dominates one node's memory) and from **hash tags**: `{tenant42}:cart` and `{tenant42}:orders` are forced into the same slot so multi-key operations work, which is useful until tenant 42 is a huge customer.

### Finding hot keys

- `redis-cli --hotkeys` scans the keyspace and reports the most frequently accessed keys. It relies on access-frequency counters, which Redis only maintains when an LFU `maxmemory-policy` is in use.
- `redis-cli --bigkeys` and `--memkeys` find the largest keys.
- `OBJECT FREQ key` shows the LFU counter for one key (again only under an LFU policy).
- Per-node metrics: one node with much higher CPU or network than its peers is the classic sign. Client-side metrics that count requests per key prefix are often the quickest diagnosis.

### Mitigations

1. **Local caching of the hot key.** Put it in each instance's L1 with a short TTL. Ten instances each reading Redis once per second replaces hundreds of thousands of Redis reads. This is the most effective fix for read-hot keys.
2. **Key replication (fan-out copies).** Store N copies, `config:home:0` to `config:home:7`, which hash to different slots, and have each reader pick one at random. Writes must update all copies, so this fits read-heavy, rarely written data.
3. **Read replicas.** Route reads of hot keys to replicas, accepting replication lag.
4. **Split big keys.** Break a giant hash into buckets (`followers:42:0`..`followers:42:63` by hashing the member) so its memory and traffic spread across slots.
5. **Shard write-hot counters.** A like-counter incremented 50,000 times per second can become `likes:42:{0..15}`, incremented at random and summed on read.
6. **Prevent stampedes.** A hot key that expires or is invalidated causes a burst of misses all hitting the database together. Use a lock or request coalescing around the refill, stale-while-revalidate, and TTL jitter ([[c10-stampede]], [[c10-ttl-jitter]]).

## Maxmemory & Eviction Policies {#c10-memory-eviction}

**Eviction** is what Redis does when it reaches its memory limit and needs room for new data: it deletes existing keys according to a configured **eviction policy**. The limit is set with `maxmemory` and the policy with `maxmemory-policy`. Getting these two settings right is the difference between a cache that gracefully drops cold data and one that starts rejecting writes or deletes data you needed.

### What happens at the limit

When `maxmemory` is set and a command would add data while memory use is above the limit, Redis first tries to free memory by evicting keys according to the policy. If the policy is `noeviction` (the default), or no eligible key exists, write commands fail with an `OOM command not allowed when used memory > 'maxmemory'` error while reads keep working. On 64-bit systems the default `maxmemory` is 0, meaning no limit; Redis then grows until the operating system runs out of memory, which can end with the process being killed. Always set `maxmemory` explicitly, leaving headroom for replication buffers, fork copy-on-write during persistence, and fragmentation ([[c10-memory-fragmentation]]).

### The policies

| Policy | Candidates | Chooses |
|---|---|---|
| `noeviction` | none | Rejects writes when full (default) |
| `allkeys-lru` | all keys | Least recently used |
| `allkeys-lfu` | all keys | Least frequently used |
| `allkeys-random` | all keys | Random |
| `volatile-lru` | keys with a TTL | Least recently used |
| `volatile-lfu` | keys with a TTL | Least frequently used |
| `volatile-random` | keys with a TTL | Random |
| `volatile-ttl` | keys with a TTL | Shortest remaining TTL |

(The LFU policies arrived in Redis 4.0. Newer releases may add more; check `CONFIG GET maxmemory-policy` and the documentation for your version.)

### Choosing a policy

- **Pure cache, every key reloadable from the database:** `allkeys-lru` is the usual default; `allkeys-lfu` is better when a stable set of popular keys should survive bursts of one-off reads (a crawler touching every product once would push popular items out under LRU, but not under LFU).
- **Mixed instance, cache plus data that must not disappear (sessions, queues, locks):** `volatile-lru` or `volatile-lfu`, giving cache keys a TTL and leaving persistent keys without one. If the TTL'd keys run out, writes fail as with `noeviction`. Better still, put durable data on a separate instance ([[c10-volatile-vs-persistent-keys]]).
- **Queue or primary datastore:** `noeviction`, so data is never silently lost and the application sees an explicit error it can alert on.

### How Redis approximates LRU and LFU

Redis does not keep a linked list of every key in access order, which would cost memory per key and work on every read. Instead each key carries a small 24-bit field: under LRU a coarse last-access clock, under LFU a logarithmic access counter plus a decay timestamp. When it must evict, Redis samples a few keys (`maxmemory-samples`, default 5) and evicts the best candidate among them, keeping a small pool of good candidates between rounds. Larger samples get closer to true LRU at more CPU cost; at 10 the approximation is very close.

The LFU counter is a probabilistic (Morris-style) counter that fits in 8 bits: increments get less likely as the counter grows, controlled by `lfu-log-factor` (default 10), and the counter decays over time, controlled by `lfu-decay-time` (default 1 minute), so keys that were popular yesterday do not stay forever.

For contrast, here is exact LRU on a single machine, which is what Redis approximates. Java's `LinkedHashMap` in access order keeps entries in recency order and lets you evict the eldest:

```java title="LruDemo.java"
import java.util.LinkedHashMap;
import java.util.Map;

public class LruDemo {
    static class Lru<K, V> extends LinkedHashMap<K, V> {
        private final int capacity;
        Lru(int capacity) {
            super(16, 0.75f, true); // true = access order, the basis of LRU
            this.capacity = capacity;
        }
        @Override
        protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
            return size() > capacity;
        }
    }

    public static void main(String[] args) {
        Lru<String, String> cache = new Lru<>(3);
        cache.put("user:1", "Ana");
        cache.put("user:2", "Ben");
        cache.put("user:3", "Chen");
        cache.get("user:1");            // user:1 becomes most recently used
        cache.put("user:4", "Dara");    // over capacity: evict least recent
        System.out.println(cache.keySet());
    }
}
```

```output
[user:3, user:1, user:4]
```

Reading `user:1` moved it to the most-recent end, so when `user:4` pushed the size to 4, `user:2` was the least recently used and was removed. The linked list that makes this exact costs two pointers per entry and an update on every read; across hundreds of millions of keys Redis chose sampling instead.

### Expiry is not eviction

Keys with a TTL are removed when they expire, whether or not memory is full; eviction happens only at the memory limit. A cache whose keys have TTLs can still hit the limit if data arrives faster than it expires. Monitor `used_memory`, `evicted_keys` and `expired_keys` from `INFO`: a steadily rising `evicted_keys` on a cache means the working set does not fit, which shows up as a falling hit ratio.

## How it works internally

A Java service talks to Redis through a client such as Lettuce (the Spring Boot default) or Jedis. Lettuce multiplexes many concurrent commands over a small number of connections; in Cluster mode it fetches the slot map, routes each command to the owning node, and follows `MOVED` (slot permanently moved) and `ASK` (slot being migrated) redirects. Serialisation (JSON, or a compact binary format) is often a larger share of latency than Redis itself, so large values hurt twice: CPU to encode and network to send.

When a Redis primary fails, Sentinel or Cluster promotes a replica. Writes acknowledged by the old primary but not yet replicated can be lost, and there is a window of seconds where commands fail. The application must treat the cache as **disposable**: the database is the source of truth, and the cache can be rebuilt.

## Worked example: Redis is down

Suppose Redis becomes unreachable at peak. A naive cache-aside implementation turns every request into a database query, and the database, sized for a 95% hit ratio, receives twenty times its normal load and falls over. Redis failing has now taken the whole system down.

A resilient design:

1. **Short client timeouts** (tens of milliseconds) so a slow Redis does not hold request threads.
2. **A circuit breaker** (for example Resilience4j) around cache calls: after repeated failures, skip Redis entirely for a while instead of waiting for timeouts.
3. **L1 as a cushion**: hot keys still serve from the local cache during the outage.
4. **Load shedding or rate limiting** in front of the database so it degrades instead of collapsing.
5. **Warm-up after recovery**: avoid all instances refilling the same keys at once (jittered TTLs, request coalescing).

## In real systems

- **Spring Boot** with `spring-boot-starter-data-redis` and `@EnableCaching` gives a `RedisCacheManager`; per-cache TTLs are configured via `RedisCacheConfiguration.entryTtl`. A Caffeine `CacheManager` can be layered in front for L1.
- **Managed services** (ElastiCache, Memorystore, Azure Cache for Redis) handle replication, failover and patching; you still choose instance size, `maxmemory-policy` and cluster mode.
- **Data grids** such as Hazelcast embed a distributed cache in the application cluster itself, combining local speed for owned partitions with sharing.
- **Netflix's EVCache**, built on memcached, replicates every write to caches in multiple zones so reads stay local.

## Trade-offs and alternatives

A distributed cache buys shared state, one invalidation target and memory that scales independently. It costs a network hop, operational work, and a new failure mode. Alternatives: database read replicas (fresh enough for many reads, no invalidation code), a CDN for public content, materialised views, or simply a local cache when there is one instance or data is immutable. Do not add Redis to compensate for a missing index; fix the query first ([[c10-when-not-to-cache]]).

## Common mistakes

> [!MISTAKE] Leaving `maxmemory` unset on a cache
> With no limit, Redis grows until the OS kills it, and with the default `noeviction` policy a limit alone makes writes fail. A cache needs both a `maxmemory` and an eviction policy such as `allkeys-lru`.

- **Long TTLs on L1 caches** without a broadcast. Instances serve different values for minutes after a write.
- **Treating Redis as the source of truth for cache data.** Evictions and failovers lose keys; the system must be able to rebuild them.
- **Using `volatile-*` policies with keys that have no TTL.** Nothing is eligible, so writes start failing exactly as with `noeviction`.
- **Ignoring hot keys** because the cluster's average CPU is low. One node at 100% is an outage for every key on it.
- **No plan for a Redis outage**, so a cache failure becomes a database failure.

## Interview perspective

**"Local cache or Redis?"** Compare latency, sharing, memory duplication and invalidation; propose L1 with a short TTL for very hot data and Redis as the shared tier. **"How do instances stay consistent?"** Short L1 TTL plus Pub/Sub or client-side-caching invalidation, primary reads after writes, events across regions. **"One key is melting a node, what now?"** Detect (`--hotkeys` under LFU, per-node metrics), then L1 cache it, replicate it under several keys, or split it. **"Which eviction policy?"** Depends on what lives in the instance: `allkeys-lru/lfu` for pure caches, `volatile-*` for mixed, `noeviction` for data that must not vanish; mention sampling-based approximation.

```quiz
Q: Ten app instances each cache `config:home` in a local Caffeine cache with a 10-minute TTL. An admin changes the config, and the service deletes the Redis key. What will users see?
- [ ] The new config everywhere immediately, because Redis was invalidated
- [x] Some instances serve the old config for up to 10 minutes
- [ ] Errors, because the Redis key is missing
- [ ] The new config on all instances within one replication interval
> Deleting the Redis key does nothing to the local copies. Each instance keeps serving its L1 entry until it expires, so staleness is bounded by the 10-minute L1 TTL. A shorter L1 TTL or an invalidation broadcast fixes it.
```

```quiz
Q: A Redis instance holds both cache entries (with TTLs) and session data (no TTL). Which policy protects sessions from eviction?
- [ ] `allkeys-lru`
- [x] `volatile-lru`
- [ ] `allkeys-random`
- [ ] `allkeys-lfu`
> `volatile-*` policies only evict keys that have an expiry, so sessions without a TTL are never chosen. The `allkeys-*` policies can evict any key, sessions included. If the TTL'd keys run out, writes fail instead, which is why separate instances are often better.
```

```quiz
Q: Why does adding more nodes to a Redis Cluster not fix a single hot key?
- [ ] Redis Cluster can only have 3 primaries
- [ ] Hot keys are always stored on replicas
- [x] Each key maps to one hash slot owned by one primary, so all its traffic still goes to one node
- [ ] More nodes increase replication lag
> Sharding spreads different keys across nodes; it never splits one key. Fixes work at the key level: cache it locally, replicate it under several keys that land in different slots, or split it.
```

## Practice

1. Change `LruDemo` to read `user:2` instead of `user:1` before inserting `user:4`. Predict the printed key set, then run it.
2. Sketch a two-level cache for a product catalogue on 20 pods: choose L1 size and TTL, Redis TTL, and the invalidation path for a price change. State the worst-case staleness.
3. A dashboard shows one cluster node at 95% CPU and the rest at 15%. List the commands and metrics you would check, in order, and the fix for each likely cause.
4. Choose `maxmemory-policy` for: (a) a pure product cache, (b) a job queue on Redis lists, (c) a shared instance with cache keys and rate-limit counters. Justify each.

## Quick revision {#quick-revision}

- Local (L1, Caffeine): sub-microsecond, no serialisation, private per instance, heap duplicated, lost on restart.
- Redis (L2): network round trip, shared, one invalidation point, shardable memory, separate failure mode.
- Two-level: L1 short TTL and size-bounded, Redis longer TTL, DB is source of truth.
- Coherence: short L1 TTL; Pub/Sub broadcast (lossy, pair with TTL); Redis 6+ client-side caching (`CLIENT TRACKING`, default or `BCAST` mode; flush L1 on disconnect); replica lag; per-region invalidation.
- Hot key: one key, one slot, one primary, one thread. Detect with `--hotkeys` (needs LFU policy), `--bigkeys`, per-node metrics. Fix: L1 cache, copies across slots, replicas, split big keys, shard counters, stampede protection.
- `maxmemory` default 0 (no limit) on 64-bit; default policy `noeviction` (writes get OOM errors).
- Policies: `allkeys-{lru,lfu,random}`, `volatile-{lru,lfu,random,ttl}`, `noeviction`. LFU since Redis 4.0.
- Approximate LRU/LFU by sampling (`maxmemory-samples` 5); LFU uses a log counter with decay (`lfu-log-factor` 10, `lfu-decay-time` 1).
- Expiry removes keys at TTL; eviction only at the memory limit. Watch `evicted_keys`.
- Plan for Redis down: timeouts, circuit breaker, L1 cushion, protect the DB.

## Key takeaways {#key-takeaways}

- Redis exists in the stack to give many instances one shared, invalidatable copy; a local cache is faster but private.
- Every copy outside Redis (L1, replicas, other regions) needs a coherence plan, and a short TTL is the backstop for all of them.
- Load is distributed per key, so one hot or big key can overload a node no matter how large the cluster is.
- Always set `maxmemory` and pick an eviction policy that matches what the instance stores.
- Treat the cache as disposable and design so that losing it degrades latency, not availability.
