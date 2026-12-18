---
summary: A cache keeps copies of expensive-to-get data somewhere fast so most requests never reach the slow system behind it. This lesson teaches where caches live and how to size them, local versus distributed caches, the read and write patterns (cache-aside, read-through, write-through, write-behind), eviction policies, invalidation and freshness, the failure modes that take systems down (stampedes, penetration, hot keys, cold starts) and how to design around each one.
difficulty: intermediate
minutes: 120
objectives:
  - Calculate hit ratio, effective latency, database load and memory size for a cache from stated assumptions
  - Choose between local, distributed and two-tier caches and between cache-aside, read-through, write-through and write-behind for a given workload, and justify the choice
  - Compare LRU, LFU, FIFO, random and TTL-based eviction and predict how each behaves under scans and shifting popularity
  - Design an invalidation strategy with a stated freshness bound, including the race conditions in cache-aside and how leases or versions close them
  - Diagnose and prevent cache stampedes, penetration, hot keys, avalanches and cold-start overload
---

## Introduction

Most systems answer the same questions again and again. The product page for a popular item is requested thousands of times a minute and changes a few times a day. A user's profile is read on every request they make. The "top stories" list is computed from millions of rows and shown to everyone. Asking the database every time wastes its capacity on work it has already done, and makes every user wait for that work.

A **cache** is a store that keeps copies of data that is expensive to fetch or compute, in a place that is faster to reach, so that repeated requests can be answered from the copy. A request that finds its data in the cache is a **hit**; one that does not is a **miss** and must go to the slower **source of truth** (the database, another service, or a computation). Caching is the single most effective performance tool in system design: a well-placed cache turns a 20 ms database query into a sub-millisecond lookup and lets one database serve a hundred times the traffic it could alone.

It is also a reliable source of bugs. A cache holds a *copy*, and copies go out of date. Users see old prices, deleted posts reappear, private data leaks to the wrong user through a shared key, and when the cache empties all at once the database behind it collapses under load it was never sized for. Everything in this lesson is about getting the speed while controlling those costs: how big a cache must be, where it should live, how reads and writes flow through it, what it throws away when full, how it learns about changes, and how it fails.

## Before you start

- **Latency and throughput** — what a millisecond buys and how load relates to capacity. See [[d4-performance-fundamentals]] and [[d4-memory-vs-latency]].
- **Consistency vocabulary** — strong versus eventual consistency and read-your-writes, because a cache is a replica with no replication protocol. See [[d4-cap]] and [[d4-eventual-consistency]].
- **Partitioning and consistent hashing** — how a distributed cache spreads keys over nodes. See [[d4-partitioning]] and [[d4-consistent-hashing]].
- **Redis basics** — the most common distributed cache; commands such as `GET`, `SET ... EX`, `DEL`. See [[c10-what-is-redis]] and [[c10-cache-aside]] for the hands-on Redis side of this lesson.
- **HTTP caching** — browser and CDN caches use the same ideas through headers. See [[c4-http-caching]]; CDNs get their own lesson in [[d5-cdn]].

## The intuition: the desk drawer and the archive

Picture an office worker whose job is answering questions from files kept in a basement archive. Each trip to the basement takes ten minutes. After a week they notice that most questions concern the same few dozen files, so they keep copies of those in their desk drawer. Now most answers take ten seconds. That drawer is a cache, and every design question in this lesson shows up immediately:

- **The drawer is small.** When it is full, which copy goes back? The one not touched for longest (LRU), the one used least often (LFU), or the oldest one (FIFO)? That is **eviction**.
- **Files in the archive get updated.** If someone revises a contract downstairs, the copy in the drawer is now wrong. The worker can re-check copies older than a day (a **TTL**), or ask colleagues to shout whenever they change a file (**invalidation**).
- **Each worker has their own drawer.** Ten workers keep ten copies, possibly ten different versions. Or the team shares one big filing cabinet in the corridor: one copy, slightly slower to reach. That is **local versus distributed**.
- **The worker goes on holiday and a temp starts with an empty drawer.** Every question becomes a basement trip and the archive's lift jams. That is a **cold start**.
- **A famous file is requested by everyone at once right after its copy was thrown away.** Twenty people run to the basement for the same file. That is a **stampede**.

The analogy breaks in one place: a worker can see that a copy is dog-eared and old. A cache has no idea whether its copy is still correct unless something tells it, which is why freshness has to be designed rather than assumed.

## Why caching works, and the numbers that decide it

Caching works because access is **skewed**. In most real workloads a small fraction of keys receives most of the requests: a few products are bestsellers, a few accounts are celebrities, a few pages are the home page. Popularity often follows something close to a **Zipf distribution**, where the k-th most popular item is requested roughly in proportion to 1/k. Under that shape, caching the top 1% of keys can serve well over half of the traffic. If access were uniform, a cache holding 1% of keys would serve 1% of requests and be nearly useless.

Four formulas cover most cache arithmetic. With hit ratio h:

- **Effective latency** = h × (hit latency) + (1 − h) × (miss latency). A miss usually costs the cache lookup *plus* the source lookup.
- **Load on the source** = (1 − h) × request rate.
- **Memory** = number of cached entries × (average value size + per-entry overhead). Redis adds on the order of 50 to 100 bytes of overhead per small key; budget for it.
- **Working set**: the set of keys requested in a typical window (say an hour). If it fits in memory, the hit ratio is high; if it is ten times larger, no eviction policy will save you.

### Worked estimate: a product API

Assumptions: 100,000 product reads per second at peak, 500 writes per second, 1,000,000 products, product JSON averages 2 KB, a database query takes 15 ms at the 99th percentile when healthy, and the database can comfortably serve 5,000 queries per second. A Redis lookup in the same zone takes about 0.5 ms.

1. **Can we cache everything?** 1,000,000 × 2 KB = 2 GB of values, plus roughly 100 MB of overhead. That fits in one modest cache node, so capacity misses will be rare; misses come from expiry and invalidation.
2. **Database load.** At a 99% hit ratio the database sees 0.01 × 100,000 = **1,000 queries per second**, comfortably under 5,000. At 95% it sees 5,000, at the limit. At 90% it sees 10,000 and falls over. The hit ratio is not a nice-to-have; it is load-bearing.
3. **Latency.** At 99%: 0.99 × 0.5 + 0.01 × (0.5 + 15) ≈ **0.65 ms** average, versus 15 ms uncached.
4. **Network.** 100,000 × 2 KB = 200 MB/s ≈ 1.6 Gbit/s out of the cache tier, which needs a few nodes or replicas for bandwidth, not for memory.

Step 2 is the conclusion interviewers look for: once a cache carries most of the traffic, **the system depends on the cache to stay up**, and every cache failure mode in this lesson becomes a database outage.

### Where caches live

Requests pass through several caching layers, each closer to the user and each with less knowledge of the data:

```mermaid title="Caching layers on a request path"
flowchart LR
  B["Browser cache"] --> CDN["CDN edge cache"]
  CDN --> RP["Reverse proxy cache"]
  RP --> L1["App in-process cache"]
  L1 --> L2[("Distributed cache, e.g. Redis")]
  L2 --> DB[("Database with its buffer pool")]
```

Read the diagram left to right as "cheapest hit first". Every layer that answers stops the request from travelling further, and every layer is one more copy that can be stale. Browser and CDN caches are controlled through HTTP headers and are covered in [[c4-http-caching]] and [[d5-cdn]]. The database has its own cache (PostgreSQL's shared buffers, MySQL's buffer pool) that keeps hot pages in memory. This lesson focuses on the application-controlled layers in the middle, where you decide what to cache and how it stays fresh.

### What to cache

Two granularities are common. **Query-level caching** stores the result of a query under a key derived from the query text, which is easy to add but hard to invalidate: one changed row may affect thousands of cached queries, and you cannot tell which. **Object-level caching** stores assembled domain objects (a product with its price and stock summary, a user profile) under a key such as `product:42`, so a change to product 42 invalidates exactly one key. Object-level caching is the usual choice for that reason. The best candidates are data that is read far more than written, expensive to produce, and tolerant of a stated amount of staleness. Poor candidates are data read once, data that must be exactly current (an account balance at payment time), and data whose key space is so large that the hit ratio would be tiny. [[c10-when-not-to-cache]] covers the "don't" list in more depth.

```quiz
Q: A cache in front of a database serves 50,000 requests per second with a 98% hit ratio. A deploy changes the key format, and the hit ratio drops to 80% for the next hour while the cache refills. By what factor does database load increase?
- [ ] 1.2 times
- [ ] 2 times
- [x] 10 times
- [ ] 18 times
> Database load is (1 − h) × rate. Before: 0.02 × 50,000 = 1,000 queries per second. After: 0.20 × 50,000 = 10,000. Small-looking drops in hit ratio are large relative increases in misses, which is why a key-format change or a cache flush can take down a database that was "only" serving 2% of traffic. Roll out such changes gradually or warm the new keys first.
```

## Local vs Distributed Cache {#d5-local-distributed-cache}

A **local cache** (also called in-process or near cache) lives inside the application process's own memory: a hash map with eviction, such as Caffeine or Guava in Java, or an LRU map in Node.js. A **distributed cache** is a separate service shared by every application instance over the network, such as Redis, Memcached or Valkey. They differ in speed, capacity, consistency and failure behaviour, and many systems use both.

### Local caches

A local lookup is a memory access: tens to hundreds of nanoseconds, no serialisation, no network. Nothing is faster, and nothing else keeps working when the network does not. The costs come from having **one cache per process**:

- **Duplication and lower hit ratio.** With 50 instances behind a load balancer, each one warms its own copy. Each instance sees only 1/50th of the traffic, so a key needs 50 times as many total requests before every instance has it, and memory holds 50 copies of the same hot data.
- **Inconsistency between instances.** When a product changes, instance 7 may still serve the old price for its TTL while instance 12 already shows the new one. A user whose requests alternate between instances sees prices flicker.
- **Lost on restart and limited by heap.** Every deploy empties every local cache. In garbage-collected languages, a large cache also lengthens garbage-collection pauses ([[c10-local-vs-remote-cache]]).

Local caches suit small, very hot, slowly changing data: configuration, feature flags, currency tables, permission lists, the top few thousand products. Keep TTLs short (seconds) so instances converge quickly, or broadcast invalidations to all instances.

### Distributed caches

A distributed cache is one logical copy for the whole fleet. A lookup costs a network round trip, typically 0.2 to 1 ms within a zone, plus serialisation. In exchange, every instance sees the same value, a write or invalidation is visible to everyone at once, the cache survives application deploys, and capacity scales by adding cache nodes rather than application memory. A single Redis node handles on the order of a hundred thousand simple operations per second; larger deployments **shard** keys across nodes. Redis Cluster divides the key space into 16,384 hash slots spread over primaries, each with replicas; client libraries for Memcached usually spread keys with consistent hashing, so adding a node moves only a fraction of keys ([[d4-consistent-hashing]]).

A distributed cache is also a new dependency with its own failure modes: a node failure loses its share of keys (or fails over to a replica that may be slightly behind), and the whole cluster being unreachable sends every request to the database. Design the application to treat cache errors as misses with a timeout of a few milliseconds, never as request failures, and to rate-limit or shed load to the database when the cache is down (see the failure walkthroughs below).

### Two tiers

Large systems commonly combine them: a small local L1 with a TTL of a second or two in front of a shared L2. The L1 absorbs the very hottest keys without any network hop, which also protects individual L2 shards from hot keys, while L2 provides a high shared hit ratio. Invalidation must reach both: delete from L2 and publish an invalidation message (Redis pub/sub, a message bus) that every instance uses to evict its L1 entry. Because pub/sub messages can be lost, the short L1 TTL bounds how long a missed message can leave an instance stale.

```mermaid title="Two-tier cache with invalidation broadcast"
flowchart LR
  subgraph Fleet["Application instances"]
    A1["Instance 1 with L1"]
    A2["Instance 2 with L1"]
    A3["Instance 3 with L1"]
  end
  A1 --> R[("L2: Redis cluster")]
  A2 --> R
  A3 --> R
  R --> DB[("Database")]
  W["Writer"] -->|"1. update"| DB
  W -->|"2. DEL key"| R
  W -->|"3. publish invalidation"| Bus["Pub/sub channel"]
  Bus --> A1
  Bus --> A2
  Bus --> A3
```

The thing to notice is that the write path has three steps and only the first is transactional. If step 3 is lost, the L1 TTL is the only thing that eventually corrects an instance, which is why L1 TTLs are short.

| | Local (in-process) | Distributed (Redis, Memcached) | Two-tier L1 + L2 |
|---|---|---|---|
| Hit latency | ~0.1 µs | ~0.2–1 ms | L1 hit ~0.1 µs, else L2 |
| Consistency across instances | Each instance may differ | One shared value | Instances may differ for up to the L1 TTL |
| Hit ratio | Lower (traffic split across instances) | Highest | High |
| Capacity | Limited by heap per instance | Scales by adding nodes | Both |
| Cost | Free memory, duplicated | Separate cluster to run | Both |
| Failure behaviour | Survives network faults; lost on restart | Network dependency; survives deploys | Degrades to the other tier |
| Choose this when | Small, hot, rarely changing data | Shared data most services read | Very high read rates with hot keys |

```quiz
Q: An API has 40 instances, each with a local cache with a 10-minute TTL for user profiles. Users complain that after editing their display name, it sometimes shows the old name and sometimes the new one for several minutes. What is the best fix?
- [ ] Increase the local TTL so values change less often
- [ ] Use sticky sessions so each user always reaches the same instance
- [x] Move profiles to a shared distributed cache (or keep a short-TTL L1 in front of it) and delete the key on update, broadcasting the invalidation to instances
- [ ] Add more instances so each cache is smaller
> Each instance cached the profile independently, so after the edit some instances hold the old name until their TTL expires; alternating requests show both. A shared cache gives one value that the update can delete; if a local tier stays for speed, a broadcast plus a short TTL bounds the disagreement. A longer TTL makes it worse. Sticky sessions hide it for that user but not for others viewing the profile, and break when instances restart. More instances spread the problem further.
```

## Cache-Aside, Read-Through & Write-Through {#d5-cache-aside-read-through}

These are the three most common ways to decide **who loads data into the cache and who keeps it up to date when data changes**. In **cache-aside** the application does everything itself. In **read-through** the cache (or a cache library) loads missing data on the application's behalf. In **write-through** every write goes through the cache, which updates the source of truth synchronously. They solve the same problem with different divisions of responsibility, and each has a characteristic way to go stale.

### Cache-aside (lazy loading)

The application treats the cache as a side store:

1. **Read**: look up the key in the cache. On a hit, return it. On a miss, read from the database, store the result in the cache with a TTL, and return it.
2. **Write**: update the database, then **delete** the cache key so the next read reloads it.

```mermaid title="Cache-aside: read miss and write"
sequenceDiagram
  participant App
  participant C as Cache
  participant DB
  App->>C: GET product:42
  C-->>App: miss
  App->>DB: SELECT product 42
  DB-->>App: row
  App->>C: SET product:42 EX 300
  Note over App,DB: later, a write
  App->>DB: UPDATE product 42
  App->>C: DEL product:42
```

The two notes to take from the diagram: the cache only ever holds data that someone asked for, and on a write the cache entry is removed, not rewritten.

Cache-aside is the default because it is simple, it only caches what is actually read, and a cache outage degrades to "everything is a miss" rather than to errors. Its costs are that the first read of every key pays the miss latency, and that it has a well-known race.

**Why delete rather than update on write?** If two writers update the database in one order and then write the cache in the other order, the cache keeps the older value indefinitely. Deleting is idempotent and order-independent: whichever delete runs last, the next reader loads the current row. Deleting also avoids computing expensive cache values that may never be read.

**Why update the database first, then delete?** Deleting first opens a window in which a reader misses, loads the *old* row (the update has not happened yet) and caches it after the update commits. Updating first shrinks the window, but does not close it, as the next example shows.

### Hands-on: the cache-aside race and leases

The interleaving below is rare but real under load. Reader A misses and reads the database, then stalls for a moment (a garbage-collection pause, a slow network). Meanwhile writer B updates the row and deletes the key. A then wakes up and stores the value it read *before* B's update. Every later reader now gets the old value until the TTL expires.

One published fix comes from Facebook's memcache deployment: **leases**. On a miss the cache hands the reader a lease token; a delete of that key revokes outstanding leases; a later `SET` is accepted only with a valid token. The program replays the same interleaving with and without leases.

```js title="race.js"
// The classic cache-aside race, replayed with a fixed interleaving.
// Reader A misses, reads the database, then stalls (GC pause, slow network).
// Writer B updates the database and deletes the cache key. A wakes up and fills the
// cache with the value it read before B's write. Which value do later readers get?
class Cache {
  constructor(useLeases) {
    this.data = new Map(); this.leases = new Map();
    this.useLeases = useLeases; this.next = 1;
  }
  get(key) {                                   // on a miss, hand out a lease token
    if (this.data.has(key)) return { hit: true, value: this.data.get(key) };
    const token = this.next++; this.leases.set(key, token);
    return { hit: false, token };
  }
  set(key, value, token) {
    if (this.useLeases && this.leases.get(key) !== token) return false;   // lease was revoked
    this.data.set(key, value); this.leases.delete(key); return true;
  }
  del(key) { this.data.delete(key); this.leases.delete(key); }   // delete also revokes leases
}
function run(useLeases) {
  const db = { price: 100 };
  const cache = new Cache(useLeases);
  const a = cache.get('price');                        // 1. A misses
  const aValue = db.price;                             //    and reads 100, then stalls
  console.log(`A: miss (lease ${a.token}), read ${aValue} from DB, stalls`);
  db.price = 120; cache.del('price');                  // 2. B writes and invalidates
  console.log('B: UPDATE price = 120, DEL price');
  const ok = cache.set('price', aValue, a.token);      // 3. A wakes and fills
  console.log(`A: SET price = ${aValue} -> ${ok ? 'stored' : 'rejected, lease revoked'}`);
  const r = cache.get('price');                        // 4. a later reader
  const served = r.hit ? r.value : db.price;
  console.log(`C: ${r.hit ? 'hit' : 'miss'}, serves ${served}; DB has ${db.price}` +
    (served !== db.price ? '  <- stale until TTL expires or the next write' : ''));
}
console.log('--- plain cache-aside'); run(false);
console.log('--- cache-aside with leases'); run(true);
```

```output
--- plain cache-aside
A: miss (lease 1), read 100 from DB, stalls
B: UPDATE price = 120, DEL price
A: SET price = 100 -> stored
C: hit, serves 100; DB has 120  <- stale until TTL expires or the next write
--- cache-aside with leases
A: miss (lease 1), read 100 from DB, stalls
B: UPDATE price = 120, DEL price
A: SET price = 100 -> rejected, lease revoked
C: miss, serves 120; DB has 120
```

Without leases, reader C gets 100 while the database says 120, and nothing will correct it until the TTL expires or the product is written again. With leases, B's delete revoked A's token, A's late `SET` is rejected, and C misses and loads the current value. The same effect can be had with **versions**: store a version number with each cached value and only overwrite when the incoming version is newer (Redis can do this atomically with a short Lua script or a `WATCH` transaction).

Other ways to shrink the race, from cheapest to strongest: keep a **TTL on every entry** so staleness is bounded even when the race happens; use **delayed double delete** (delete, then delete again a second or so later to catch a straggling fill), which narrows but does not eliminate the window; drive invalidation from the database's change stream so the delete is guaranteed to follow the commit ([[d5-cache-invalidation]]).

### Read-through

In **read-through**, the application only ever asks the cache. On a miss, the cache itself calls a **loader** you registered, stores the result and returns it. In-process libraries such as Caffeine (`LoadingCache`) and Guava work this way; some managed caches and data grids (for example Hazelcast or Oracle Coherence) can call loaders against a database. Writes still go to the database, with invalidation as in cache-aside.

The data flow is the same as cache-aside; what changes is where the logic lives. Read-through puts loading, TTLs and, importantly, **request coalescing** in one place: a good loading cache makes concurrent misses for the same key wait for a single load, which is built-in stampede protection ([[d5-cache-stampede]]). The cost is coupling: the cache layer must know how to load every kind of value, and a misbehaving loader affects every caller.

### Write-through

In **write-through**, writes go to the cache layer, which writes to the database **synchronously** and updates its own copy before acknowledging. A read after a write therefore always hits a current value, and the cache never needs to be invalidated for writes that went through it.

The costs: every write pays both latencies; the cache fills with data that was written but may never be read (often paired with a TTL to limit that); and if the write path is "application writes database, then writes cache", it is really a **dual write**, two separate operations that can be interleaved or half-fail. If the database write succeeds and the cache write fails, the cache is stale; if two writers interleave, the cache can end up with the older value. True write-through needs one component that owns both writes in order. Many teams who say "write-through" actually do cache-aside with an update instead of a delete, and inherit its races.

### Refresh-ahead

A fourth pattern, **refresh-ahead**, reloads popular entries *before* they expire, so readers never pay the miss. It works well for a known set of hot keys with predictable access, such as a home-page feed recomputed every 30 seconds. It wastes work on keys that stop being popular, so it is usually applied selectively, or probabilistically as in the stampede section.

| Pattern | Read path | Write path | Staleness risk | Complexity | Choose this when |
|---|---|---|---|---|---|
| Cache-aside | App checks cache, loads DB on miss, fills | App writes DB, deletes key | Race on concurrent miss + write; bounded by TTL | Low | The default for most read-heavy data |
| Read-through | Cache calls a loader on miss | App writes DB, invalidates | Same as cache-aside | Moderate (loader per type) | You want loading and coalescing centralised, e.g. in-process caches |
| Write-through | Always hits after a write | Cache layer writes DB then cache, synchronously | Low if one component orders both writes | Moderate to high | Data is read soon after it is written and must be current |
| Write-behind | Reads from cache | Cache acknowledges, flushes DB later | Cache is current; DB lags and can lose data | High | Very high write rates that can tolerate loss or have a durable log |
| Refresh-ahead | Hits even at expiry | Unchanged | Bounded by refresh interval | Moderate | A small, known hot set with predictable reads |

```quiz
Q: A service implements "write-through" as: UPDATE the database, then SET the new value in Redis. Under load, some products show an older price for minutes after an update. Two admins sometimes edit the same product at nearly the same time. What is the most likely cause?
- [ ] Redis evicted the key because memory was full
- [x] The two requests' database updates and cache sets interleaved in different orders, so the earlier update's SET landed last
- [ ] The database is using an isolation level weaker than serializable
- [ ] The TTL on the key is too short
> Admin 1 updates the database, admin 2 updates it after, then admin 2's SET runs, then admin 1's delayed SET overwrites it with the older price. The database holds the newer value; the cache holds the older one until TTL or the next write. This is the classic dual-write ordering problem. Deleting instead of setting, versioned conditional sets, or invalidation driven by the database's change stream fix it. Eviction would cause a miss, not an old value; a short TTL would make the problem shorter, not cause it.
```

## Write-Back / Write-Behind {#d5-write-back-cache}

In a **write-back** cache (also called **write-behind**), a write is applied to the cache and acknowledged immediately; the cache writes it to the source of truth **later**, usually in batches. The cache holds data that the database does not have yet, called **dirty** entries. This is how CPU caches and an operating system's page cache work, and it can turn a flood of small writes into a trickle of large ones. The price is that the cache is no longer a disposable copy: while entries are dirty, losing the cache loses data.

### Why use it

Write-behind earns its risk in three situations:

- **Write coalescing.** A like counter incremented 5,000 times a second does not need 5,000 database updates a second. If the cache accumulates increments and flushes one `UPDATE posts SET likes = likes + n` per post per second, the database sees a few hundred writes instead of thousands.
- **Absorbing bursts.** A flash sale or a sensor fleet reconnecting can produce write spikes far above what the database sustains. The cache absorbs the spike and the flusher drains it at a safe rate.
- **Write latency.** The client gets an acknowledgement at memory speed.

### Hands-on: coalescing versus the crash window

The simulation sends 5,000 like-increments per second across 50 posts. The cache node crashes at 7.5 seconds. It compares write-through (every increment written to the database) with write-behind flushing every 100 ms and every second.

```js title="writeback.js"
// Write-behind: like counters are incremented in the cache and flushed to the database
// in batches. 5,000 increments per second over 50 posts for 10 seconds. The cache node
// crashes at t = 7.5 s. Compare write-through with write-behind at two flush intervals.
function rng(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6D2B79F5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const RATE = 5000, SECONDS = 10, CRASH_MS = 7500, POSTS = 50;
function run(mode, flushMs) {
  const rand = rng(1);
  let dbWrites = 0, acked = 0, durable = 0;
  const dirty = new Map();                        // post -> increments not yet in the DB
  let nextFlush = flushMs;
  const flush = () => {
    for (const n of dirty.values()) { dbWrites++; durable += n; }   // one UPDATE per post
    dirty.clear();
  };
  for (let i = 0; i < RATE * SECONDS; i++) {
    const t = i * 1000 / RATE;
    if (t >= CRASH_MS) break;                     // the cache node dies; dirty data is gone
    if (mode === 'write-behind' && t >= nextFlush) { flush(); nextFlush += flushMs; }
    const post = Math.floor(rand() * POSTS);
    acked++;                                      // the client was told "liked"
    if (mode === 'write-through') { dbWrites++; durable++; }
    else dirty.set(post, (dirty.get(post) ?? 0) + 1);
  }
  const lost = acked - durable;
  const label = mode === 'write-through' ? mode : `${mode} every ${flushMs} ms`;
  console.log(`${label.padEnd(27)} | DB writes ${String(dbWrites).padStart(5)} | ` +
    `acked ${acked} | lost on crash ${lost}`);
}
run('write-through');
run('write-behind', 100);
run('write-behind', 1000);
```

```output
write-through               | DB writes 37500 | acked 37500 | lost on crash 0
write-behind every 100 ms   | DB writes  3700 | acked 37500 | lost on crash 500
write-behind every 1000 ms  | DB writes   350 | acked 37500 | lost on crash 2500
```

The trade-off is in plain numbers. Write-through issues one database write per like, 37,500 before the crash, and loses nothing. Flushing every 100 ms cuts database writes tenfold to 3,700 (one per dirty post per flush) and loses the 500 likes received since the last flush. Flushing every second cuts writes more than a hundredfold to 350 and loses 2,500 acknowledged likes. The **loss window** equals write rate × flush interval, exactly like asynchronous replication ([[d4-sync-async-replication]]).

### Making write-behind safe enough

For like counters, losing a second of increments is acceptable. For orders or payments it is not, and you should not use write-behind for them at all. In between, these measures shrink the risk:

- **Make the cache durable.** Redis with an append-only file (`appendfsync everysec`) and a replica loses at most about a second on a single-node failure, but it is now a database you must operate like one.
- **Put a durable log in front instead.** Write each change to a log such as Kafka (acknowledged once replicated), update the cache, and let a consumer apply the log to the database. The cache stays fast and the log is the safety net; this is the shape of most "high write rate" designs ([[d5-queues]]).
- **Flush in order and idempotently.** If two writes to the same key can be flushed out of order, the database can end up with the older one. Flush per key in sequence, or flush absolute values with version numbers rather than blind overwrites.
- **Bound the dirty set.** If the database is down, dirty entries pile up. Cap them and apply back-pressure to writers rather than silently growing until memory runs out.
- **Remember readers that bypass the cache.** Reports, search indexing and other services reading the database directly see data that is up to one flush interval old.

```quiz
Q: A game server keeps player scores in a write-behind cache, flushing to the database every 2 seconds. It handles 30,000 score updates per second spread over 100,000 active players. If the cache process crashes, about how many acknowledged updates can be lost, and roughly how many database writes per second does the flusher perform?
- [ ] 30,000 lost; 30,000 writes per second
- [x] Up to about 60,000 lost; somewhat fewer than 30,000 writes per second, because each flush writes each changed player once
- [ ] Nothing is lost because the flusher retries; 15,000 writes per second
- [ ] 2 updates lost; 1 write per second
> The loss window is rate × interval = 30,000 × 2 = 60,000 updates. Each flush writes one row per player changed since the last flush. 60,000 updates spread over 100,000 players touch about 100,000 × (1 − e^−0.6) ≈ 45,000 distinct players, so a flush writes about 45,000 rows, roughly 22,500 writes per second instead of 30,000. Coalescing saves a lot only when updates concentrate on few keys (like counters on a few viral posts); with many keys and few updates each, write-behind mostly buys latency, not fewer writes. Retries cannot recover data that existed only in the crashed process's memory.
```

## LRU, LFU, FIFO & TTL {#d5-eviction-policies}

A cache has a fixed amount of memory. When it is full and a new entry arrives, an **eviction policy** chooses which existing entry to remove. Separately, a **time to live (TTL)** removes entries after a fixed time whether or not memory is full. Eviction is about *space*; TTL is about *freshness*. A good policy keeps the entries most likely to be requested again, and the right one depends on the access pattern.

### The policies

**FIFO (first in, first out)** evicts the entry that was inserted earliest, regardless of how often it is used. It is trivial to implement with a queue and does no work on hits, but it happily evicts the hottest key in the cache only because it was loaded early.

**LRU (least recently used)** evicts the entry whose last access is oldest. The bet is that recently used data will be used again soon, which holds for most interactive workloads. A classic LRU uses a hash map plus a doubly linked list: every hit moves the entry to the front in O(1), and eviction removes the tail in O(1). Its weakness is **scans**: a one-off job that reads many cold keys once each pushes every hot key out of the cache, because each cold key is "recently used" at the moment it arrives.

**LFU (least frequently used)** evicts the entry with the fewest accesses. It protects keys that are popular over time and ignores one-off scans. Its weakness is **stale popularity**: a key that was very hot yesterday keeps its high count and occupies space long after nobody wants it, while today's newly hot keys, with low counts, are evicted first. Practical LFU implementations therefore **age** counts, halving or decaying them over time.

**Random** evicts a random entry. It sounds naive but costs no bookkeeping, avoids pathological patterns, and performs surprisingly close to FIFO.

Modern caches mostly use refined hybrids. **Segmented LRU** (used by Memcached, with hot, warm and cold segments) makes a key prove itself with a second hit before it can displace established entries, which resists scans. **ARC** (Adaptive Replacement Cache) balances recency and frequency automatically. **W-TinyLFU**, used by Java's Caffeine, admits a new key only if a compact frequency sketch says it is requested more often than the key it would evict, with a small LRU window for brand-new keys. Redis approximates LRU and LFU by **sampling**: on eviction it samples a few keys (`maxmemory-samples`, default 5) and evicts the best candidate among them, which avoids the memory cost of a full linked list; its LFU uses small logarithmic counters that decay over time.

### Hands-on: how the policies react to scans and shifts

The simulation sends 100,000 requests over 10,000 keys with Zipf popularity to a cache of 500 entries. Two events interrupt it: at the 50,000th request a batch job scans 2,000 cold keys once each, and at the 75,000th request popularity shifts so a different set of keys becomes hot. Hit ratios are reported for a stable period, for the 500 requests right after the scan, for 5,000 requests after the shift, and overall.

```js title="eviction.js"
// Compare eviction policies on the same request stream: 10,000 keys with Zipf popularity
// (a few keys are hot, most are rare) and a cache that holds 500 of them. Two events:
// at request 50,000 a batch job scans 2,000 cold keys once each; at request 75,000
// popularity shifts (yesterday's hot keys go quiet, a new set becomes hot).
function rng(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6D2B79F5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const N = 10_000, CAP = 500, rand = rng(11);
const cdf = []; let sum = 0;
for (let i = 1; i <= N; i++) { sum += 1 / i; cdf.push(sum); }   // Zipf, exponent 1
function zipf() {
  const x = rand() * sum; let lo = 0, hi = N - 1;
  while (lo < hi) { const mid = (lo + hi) >> 1; if (cdf[mid] < x) lo = mid + 1; else hi = mid; }
  return lo;
}
const stream = [];
for (let i = 0; i < 100_000; i++) {
  if (i === 50_000) for (let k = 0; k < 2_000; k++) stream.push({ key: 8_000 + k, scan: true });
  const z = zipf();
  stream.push({ key: i < 75_000 ? z : (z + 5_000) % N, scan: false });
}

// Each policy: has(key) and admit(key). A Map keeps insertion order, which FIFO and LRU use.
const policies = {
  FIFO() {
    const m = new Map();
    return { has: k => m.has(k), touch() {},
      admit(k) { if (m.size >= CAP) m.delete(m.keys().next().value); m.set(k, 1); } };
  },
  LRU() {
    const m = new Map();
    return { has: k => m.has(k), touch(k) { m.delete(k); m.set(k, 1); },
      admit(k) { if (m.size >= CAP) m.delete(m.keys().next().value); m.set(k, 1); } };
  },
  LFU() {
    const count = new Map();                 // resident key -> hit count
    return { has: k => count.has(k), touch(k) { count.set(k, count.get(k) + 1); },
      admit(k) {
        if (count.size >= CAP) {             // evict the least frequently used (O(n) is fine here)
          let victim, min = Infinity;
          for (const [key, c] of count) if (c < min) { min = c; victim = key; }
          count.delete(victim);
        }
        count.set(k, 1);
      } };
  },
  Random() {
    const keys = [], pos = new Map(), r = rng(5);
    return { has: k => pos.has(k), touch() {},
      admit(k) {
        if (keys.length >= CAP) {
          const i = Math.floor(r() * keys.length), victim = keys[i], last = keys.pop();
          pos.delete(victim);
          if (i < keys.length) { keys[i] = last; pos.set(last, i); }
        }
        pos.set(k, keys.length); keys.push(k);
      } };
  },
};
const pct = (h, t) => `${(100 * h / t).toFixed(1)}%`.padStart(6);
console.log('policy | before events | 500 after scan | 5,000 after shift | overall');
for (const [name, make] of Object.entries(policies)) {
  const c = make(); const w = { pre: [0, 0], scan: [0, 0], shift: [0, 0], all: [0, 0] };
  let n = 0;                                    // index among normal (non-scan) requests
  for (const { key, scan } of stream) {
    const hit = c.has(key);
    if (hit) c.touch(key); else c.admit(key);
    if (scan) continue;
    const add = b => { b[1]++; if (hit) b[0]++; };
    add(w.all);
    if (n >= 40_000 && n < 50_000) add(w.pre);
    if (n >= 50_000 && n < 50_500) add(w.scan);
    if (n >= 75_000 && n < 80_000) add(w.shift);
    n++;
  }
  console.log(`${name.padEnd(6)} | ${pct(...w.pre).padStart(13)} | ${pct(...w.scan).padStart(14)} | ` +
    `${pct(...w.shift).padStart(17)} | ${pct(...w.all)}`);
}
```

```output
policy | before events | 500 after scan | 5,000 after shift | overall
FIFO   |         54.2% |          42.0% |             53.0% |  53.7%
LRU    |         58.9% |          42.0% |             56.8% |  58.2%
LFU    |         66.8% |          66.0% |             23.0% |  55.6%
Random |         54.1% |          39.0% |             52.8% |  53.3%
```

Each column tells a story.

- **Stable period**: LFU wins (66.8%) because with fixed popularity, counting is exactly the right signal; LRU is next (58.9%); FIFO and random trail.
- **After the scan**: LRU, FIFO and random all drop to about 40%, because 2,000 scanned keys flushed the 500-entry cache and the hot keys had to be reloaded. LFU barely notices (66.0%): scanned keys have a count of 1 and are evicted first.
- **After the shift**: LFU collapses to 23.0%. Its cache is full of yesterday's favourites with large counts, and today's hot keys keep getting evicted before they can accumulate counts. LRU adapts within a few thousand requests (56.8%).
- **Overall**, LRU edges out LFU here because this LFU never ages its counts. That is the reason production LFU implementations decay counts, and why hybrids such as W-TinyLFU exist: they want LFU's scan resistance without its memory of stale popularity.

The practical defaults: **LRU** (or Redis's `allkeys-lru`) for general-purpose caches, **LFU with decay** (`allkeys-lfu`) when popularity is stable and scans are common, and keep bulk jobs out of the serving cache (or have them bypass it) whatever policy you choose.

### Hands-on: an LRU cache with TTL in Java

`LinkedHashMap` with access order is a complete LRU in a few lines: it keeps entries in a linked list ordered by last access, and its `removeEldestEntry` hook lets you evict the least recently used entry after each insertion. The program adds a lazy TTL check on read.

```java title="Main.java"
import java.util.LinkedHashMap;
import java.util.Map;

// An in-process LRU cache with a per-entry time to live, built on LinkedHashMap.
// accessOrder = true moves an entry to the end on every get, so the first entry is
// always the least recently used, and removeEldestEntry evicts it when we are full.
public class Main {
    static long now = 0;                                   // fake clock, in seconds

    record Entry<V>(V value, long expiresAt) {}

    static class LruTtlCache<K, V> {
        private final int capacity;
        private final LinkedHashMap<K, Entry<V>> map;
        int hits, misses, expired, evicted;

        LruTtlCache(int capacity) {
            this.capacity = capacity;
            this.map = new LinkedHashMap<>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<K, Entry<V>> eldest) {
                    boolean full = size() > LruTtlCache.this.capacity;
                    if (full) evicted++;
                    return full;
                }
            };
        }

        V get(K key) {
            Entry<V> e = map.get(key);
            if (e == null) { misses++; return null; }
            if (now >= e.expiresAt()) {                    // lazy expiry: checked on read
                map.remove(key); expired++; misses++; return null;
            }
            hits++;
            return e.value();
        }

        void put(K key, V value, long ttlSeconds) {
            map.put(key, new Entry<>(value, now + ttlSeconds));
        }

        String keys() { return map.keySet().toString(); }
    }

    public static void main(String[] args) {
        LruTtlCache<String, String> cache = new LruTtlCache<>(3);
        cache.put("a", "A", 60);
        cache.put("b", "B", 60);
        cache.put("c", "C", 5);
        cache.get("a");                                    // a becomes most recent
        cache.put("d", "D", 60);                           // full: evicts b, the LRU entry
        System.out.println("after d:  " + cache.keys());
        now = 10;                                          // c's 5-second TTL has passed
        System.out.println("get c:    " + cache.get("c"));
        System.out.println("get b:    " + cache.get("b"));
        System.out.println("get a:    " + cache.get("a"));
        System.out.println("now:      " + cache.keys());
        System.out.printf("hits=%d misses=%d expired=%d evicted=%d%n",
            cache.hits, cache.misses, cache.expired, cache.evicted);
    }
}
```

```output
after d:  [c, a, d]
get c:    null
get b:    null
get a:    A
now:      [d, a]
hits=2 misses=2 expired=1 evicted=1
```

Trace it. With capacity 3, inserting `a`, `b`, `c` fills the cache. Reading `a` moves it to the most-recent end, so when `d` arrives the eldest entry is `b`, which is evicted, leaving `[c, a, d]` in recency order. At time 10, `c` is still present but its 5-second TTL has passed, so `get` removes it and reports a miss: this is **lazy expiry**, checked only when an entry is touched. `b` misses because it was evicted. `a` hits. Expired entries that are never read again would sit in memory forever under lazy expiry alone, which is why real caches also sweep: Redis combines lazy expiry with an **active** cycle that samples keys with TTLs several times a second and deletes expired ones. In production Java code you would use Caffeine, which adds thread safety, W-TinyLFU admission and timer-wheel expiry.

### TTL design

A TTL is a **freshness bound**: an entry is never served more than TTL seconds after it was loaded, even if every invalidation is lost. Choosing one is a trade-off between staleness and hit ratio, and a few rules help:

- **Derive it from the requirement.** "A price may be up to 5 seconds stale" means a TTL of at most 5 seconds unless explicit invalidation carries the guarantee and the TTL is only a safety net.
- **Add jitter.** If 100,000 keys are loaded at the same moment with a 300-second TTL, they expire at the same moment and the database gets them all back at once (an **avalanche**). A TTL of 300 ± 30 seconds, chosen randomly per key, spreads the reloads.
- **Absolute versus sliding.** An absolute TTL expires a fixed time after loading. A sliding TTL resets on every access, which keeps hot keys forever and therefore needs invalidation to stay correct. Sessions use sliding expiry; data copies should use absolute expiry.
- **Every entry gets one.** A key without a TTL is a key whose staleness has no bound and whose memory is never reclaimed if invalidation misses it.

In Redis, the eviction policy only applies when memory reaches `maxmemory`. The `volatile-*` policies (such as `volatile-lru` and `volatile-ttl`) evict only keys that have a TTL; the `allkeys-*` policies consider every key; `noeviction` rejects writes when memory is full, which is right for Redis used as a database and wrong for Redis used as a cache.

```quiz
Q: A recommendation service caches item details in Redis with allkeys-lru. Every night at 2 a.m. an export job reads every item through the same cache code path, and every morning p99 latency is high for about ten minutes. What is the best change?
- [ ] Switch to FIFO so the export's keys are evicted first
- [ ] Double the TTL on all keys
- [x] Make the export bypass the cache (read the database or a replica directly), or switch to an LFU-style policy that resists scans
- [ ] Use volatile-ttl so keys with the shortest TTL are evicted first
> The export is a scan: under LRU each exported item becomes "most recently used" and pushes the genuinely hot keys out, so morning traffic misses until the cache refills. Bulk jobs should not pass through the serving cache at all; if they must, a frequency-aware policy (Redis `allkeys-lfu`, or W-TinyLFU in-process) keeps single-use keys from displacing popular ones. FIFO is equally vulnerable; TTL changes do not address eviction; `volatile-ttl` evicts by remaining TTL, unrelated to popularity.
```

## Invalidation, Versioned Keys & Freshness {#d5-cache-invalidation}

**Cache invalidation** is how a cache learns that its copy no longer matches the source of truth and stops serving it. **Freshness** is the guarantee you can state about how old a served value may be. Phil Karlton's well-known remark lists cache invalidation as one of the two hard things in computer science, and the difficulty is real: the database and the cache are two systems with no shared transaction, so every invalidation scheme is a way of bounding, not eliminating, the time they disagree. Start any design by writing down the **freshness budget** for each kind of data ("prices: at most 5 seconds stale; product descriptions: 10 minutes; a user's own profile edits: visible to them immediately") and then pick the cheapest mechanism that meets it.

### Four mechanisms

**1. Expiry only (TTL).** Every entry expires after T seconds. Nothing else is needed, and the staleness bound is exactly T. This is the right answer more often than people expect: for a trending list recomputed every minute, a 60-second TTL *is* the design. It fails when the budget is short (a 2-second TTL on 100,000 requests per second makes the database do a lot of reloading) or when correctness matters right after a change.

**2. Explicit delete on write.** The code that changes data deletes the affected keys after committing, as in cache-aside. Staleness is usually milliseconds. The weaknesses: every writer must remember to do it, including scripts, migrations and other services that write the same tables; a crash between commit and delete leaves the stale entry until its TTL; and you must know *which* keys a change affects. A product price change may affect `product:42`, a category listing, a search results page and a recommendation block.

**3. Event-driven invalidation from the change stream.** Instead of trusting every writer, read the database's own log of committed changes through **change data capture (CDC)**, for example Debezium reading PostgreSQL's logical replication stream or MySQL's binary log, and turn each change into invalidations. Every committed write is seen, in commit order, regardless of which program made it, and a consumer that crashes resumes from its last position, so invalidations are not lost, only delayed. Facebook's memcache system did this at scale, with daemons tailing MySQL's commit log and broadcasting deletes ([[d4-outbox-cdc]]).

```mermaid title="Invalidation driven by the database change stream"
flowchart LR
  W1["API writes"] --> DB[("Database")]
  W2["Batch jobs and scripts"] --> DB
  DB -->|"commit log"| CDC["CDC reader"]
  CDC --> T["Change topic"]
  T --> INV["Invalidator: maps row changes to cache keys"]
  INV -->|"DEL keys"| R[("Distributed cache")]
  INV -->|"broadcast"| L1["Instance L1 caches"]
```

What to notice: writers no longer touch the cache at all, so a forgotten invalidation in a script is impossible; the price is a pipeline whose lag (usually well under a second) becomes part of your staleness bound, and which you must monitor.

**4. Versioned keys.** Instead of deleting an entry, change the *key* readers use. Store a version number with the record (`products.version`, incremented on every update) and cache under `product:42:v7`. A reader that knows the current version asks for the right key; an old entry is never read again and ages out by TTL or eviction. Two variants are especially useful:

- **Namespace or generation keys.** To invalidate a whole group at once, keep a counter such as `catalog:gen = 15` and include it in every key (`catalog:15:product:42`). Incrementing the counter to 16 invalidates every catalog entry in one write, without listing or deleting them.
- **Content-addressed values.** Static assets named by a hash of their content (`app.3f9a1c.js`) never need invalidation at all, which is the cornerstone of CDN caching ([[d5-cdn-ttl-invalidation]]).

Versioned keys turn invalidation into a lookup of the current version, which itself must be fresh (cheap if the version comes with something the reader already loaded, such as the product row in a listing, or from a tiny, short-TTL key). The cost is memory held by unreachable old versions until they are evicted.

### Freshness patterns that come up constantly

- **Read-your-writes.** After a user edits their profile, *they* must see the edit, even if others may see the old one briefly. Options: delete the key synchronously in the request that made the change (so the user's next read misses and reloads); return the new value in the write response and have the client use it; or route that user's reads to the source for a few seconds after a write ([[d5-read-after-write]]).
- **Negative results.** "User 999 does not exist" can be cached too, with a short TTL, so that repeated lookups of missing keys do not hit the database. Remember to invalidate it when the record is created.
- **Derived and aggregated data.** A cached "top 10 products in Shoes" depends on many rows. Explicit invalidation would have to fan out from every product change; usually a short TTL or periodic recomputation is the better design.
- **Multiple regions.** Each region usually has its own cache. Invalidations must be delivered to every region, typically by replicating the change stream and running an invalidator per region; the staleness bound now includes cross-region replication lag ([[d5-multi-region-replication]]).
- **Security-sensitive data.** Permission changes and account suspensions must not wait for a 10-minute TTL. Either do not cache them, cache them with a TTL of seconds, or make their invalidation synchronous and monitored.

| Mechanism | Staleness | Cost | Complexity | Failure behaviour | Choose this when |
|---|---|---|---|---|---|
| TTL only | Up to the TTL | Reloads every TTL per key | Lowest | Always converges | Staleness budget ≥ TTL; aggregated data |
| Delete on write | Milliseconds, but missed deletes last until TTL | Low | Low, but every writer must cooperate | Lost delete = stale until TTL | One service owns all writes |
| CDC-driven | Pipeline lag, typically sub-second | A streaming pipeline | Moderate to high | Delayed, not lost, invalidations | Many writers or strict freshness |
| Versioned keys | None for readers who know the version | Memory for old versions | Moderate | Old versions age out harmlessly | Groups of keys, immutable data, assets |

```quiz
Q: An e-commerce site caches product pages for 10 minutes and deletes the key when the admin tool changes a price. Prices are also changed by a nightly repricing job that updates the database directly, and customers complain about wrong prices every morning. Which change fixes the cause rather than the symptom?
- [ ] Reduce the TTL to 1 minute
- [ ] Add a cache delete call to the repricing job
- [x] Drive invalidation from the database's change stream so every committed price change deletes the affected keys, whichever program made it
- [ ] Switch the page cache to write-through
> The cause is that invalidation depends on every writer remembering to do it, and one writer does not. Adding a delete to this job fixes it until the next script or service forgets. Reading committed changes from the database log invalidates for all writers. A 1-minute TTL shortens the wrong-price window but still serves wrong prices and multiplies database reloads. Write-through only covers writes that go through the cache layer, which the job does not.
```

## Stampede, Penetration & Hot Keys {#d5-cache-stampede}

Three failure patterns let traffic punch through a cache that is otherwise working. A **cache stampede** (also called **dogpile** or **thundering herd**) happens when a popular entry expires or is evicted and many concurrent requests miss at once, all rebuilding the same value. **Cache penetration** happens when requests ask for keys that do not exist anywhere, so every one misses the cache and hits the database. A **hot key** is a single key so popular that the one cache node holding it becomes a bottleneck. A fourth, the **avalanche**, is many keys expiring together or the whole cache failing. Each has well-known defences.

### Stampedes

Suppose a key is requested 2,000 times a second and rebuilding it takes a 300 ms database query. When it expires, every request in the next 300 ms misses: 600 identical expensive queries arrive at once. If the database slows under that load, the rebuild takes longer, so even more requests miss, and the stampede feeds itself. Four defences:

- **Single-flight (request coalescing or locking).** Only the first missing request rebuilds; the others wait for its result. In-process this is a per-key promise or future (Go's `singleflight`, Caffeine's loading cache). Across instances it is a short lock in the cache, such as `SET lock:key token NX PX 5000`, with others briefly waiting or serving stale data. Locks need a timeout so a crashed rebuilder does not block everyone ([[c10-setnx-lock]]).
- **Stale-while-revalidate.** Keep the old value past its soft expiry. The first request after expiry triggers one background rebuild; everyone, including that request, gets the stale value instantly until the new one lands. Users never wait, at the cost of a short period of serving known-old data. HTTP caches support the same idea with the `stale-while-revalidate` directive (RFC 5861).
- **Probabilistic early refresh.** Each request near expiry decides, with a probability that rises as expiry approaches and with the cost of recomputation, to refresh early. The technique published as XFetch (Vattani, Chierichetti and Lowenstein, 2015) uses `now + rebuildTime × β × −ln(random) ≥ expiry`. One request usually refreshes slightly before expiry, so the key never actually expires under load, without any locks.
- **TTL jitter** spreads expiries of *different* keys, which prevents many stampedes from coinciding.

The simulation below models a 2,000 requests-per-second key with a 60-second TTL and a 300 ms rebuild over three minutes, and counts database queries and the worst wait after the cache was first filled.

```js title="stampede.js"
// A hot key expires while 2,000 requests per second want it. Rebuilding it takes 300 ms
// of database work. How many database queries does each strategy cause, and how slow
// is the slowest request once the cache has been filled the first time?
// Virtual time in milliseconds; arrivals are evenly spaced.
const RATE = 2000, REBUILD = 300, TTL = 60_000, END = 180_000;
function rng(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6D2B79F5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
function simulate(strategy) {
  const rand = rng(99);
  let value = { expiresAt: 0 };      // cold: the first request misses
  let inflight = null;               // finish time of the one rebuild in progress
  let dbQueries = 0, worst = 0, staleServed = 0, warm = false;
  for (let i = 0; i < END * RATE / 1000; i++) {
    const t = i * 1000 / RATE;
    if (inflight !== null && t >= inflight) {          // a background/locked rebuild landed
      value = { expiresAt: inflight + TTL, builtAt: inflight }; inflight = null; warm = true;
    }
    const fresh = t < value.expiresAt;
    if (strategy === 'none') {
      if (fresh) continue;
      dbQueries++; if (warm) worst = Math.max(worst, REBUILD); // each miss rebuilds
      if (inflight === null) inflight = t + REBUILD;   // the first rebuild to finish wins
    } else if (strategy === 'single-flight') {
      if (fresh) continue;
      if (inflight === null) { inflight = t + REBUILD; dbQueries++; }
      if (warm) worst = Math.max(worst, inflight - t); // waiters block until it lands
    } else if (strategy === 'stale-while-revalidate') {
      if (fresh) continue;
      if (value.builtAt === undefined) {               // nothing stale to serve yet
        if (inflight === null) { inflight = t + REBUILD; dbQueries++; }
        continue;
      }
      staleServed++;                                   // serve the old value instantly
      if (inflight === null) { inflight = t + REBUILD; dbQueries++; }
    } else if (strategy === 'probabilistic early refresh') {
      // XFetch: refresh early with a probability that rises as expiry approaches.
      if (fresh && inflight === null) {
        const BETA = 1;
        const early = REBUILD * BETA * -Math.log(rand());
        if (t + early >= value.expiresAt) { inflight = t + REBUILD; dbQueries++; }
        continue;
      }
      if (fresh) continue;
      if (inflight === null) { inflight = t + REBUILD; dbQueries++; }
      if (warm) worst = Math.max(worst, inflight - t);
    }
  }
  return { dbQueries, worst, staleServed };
}
console.log('strategy                    | DB queries in 3 min | worst wait | stale responses');
for (const s of ['none', 'single-flight', 'stale-while-revalidate', 'probabilistic early refresh']) {
  const r = simulate(s);
  console.log(`${s.padEnd(27)} | ${String(r.dbQueries).padStart(19)} | ` +
    `${(r.worst.toFixed(0) + ' ms').padStart(10)} | ${r.staleServed}`);
}
```

```output
strategy                    | DB queries in 3 min | worst wait | stale responses
none                        |                1800 |     300 ms | 0
single-flight               |                   3 |     300 ms | 0
stale-while-revalidate      |                   3 |       0 ms | 1200
probabilistic early refresh |                   4 |       0 ms | 0
```

With no protection, each expiry sends 600 identical queries (2,000 per second × 0.3 s), 1,800 in three minutes, any of which could tip a struggling database over. Single-flight reduces that to one query per expiry, but the requests arriving during the rebuild still wait up to 300 ms. Stale-while-revalidate also needs one query per expiry and nobody waits, at the price of 1,200 responses that were up to 300 ms past their TTL. Probabilistic early refresh refreshes shortly before expiry, so nobody waits and nothing stale is served; its fourth query is the third refresh starting a fraction of a second before the run ended. Production systems often combine single-flight across instances with stale-while-revalidate within them.

### Penetration

Requests for keys that do not exist, whether from bugs, scrapers enumerating IDs or deliberate attacks, always miss: there is nothing to cache. At 10,000 such requests a second, the database answers 10,000 "not found" queries a second. Defences:

- **Negative caching.** Cache the absence (`user:999 → NOT_FOUND`) with a short TTL, say 30 to 60 seconds, so repeated lookups are absorbed. Keep it short so newly created records appear quickly, or invalidate the negative entry on creation.
- **A Bloom filter of existing keys.** A Bloom filter answers "definitely not present" or "possibly present" using a few bits per key ([[d5-bloom-filter]]). Check it before the cache: a "definitely not" answer is returned without touching the cache or the database. Ten million IDs at a 1% false-positive rate need about 12 MB.
- **Validate input and rate-limit.** Reject malformed IDs at the edge and rate-limit clients that generate many misses ([[d6-rate-limiting]]). Random IDs also make enumeration pointless.

### Hot keys

A distributed cache shards keys across nodes, so one key lives on one node (and its replicas). A single Redis node handles on the order of 100,000 simple operations a second; a celebrity's profile or a flash-sale item requested 500,000 times a second will saturate its node's CPU or network no matter how many other nodes exist. Defences:

- **A local L1 for hot keys.** Even a one-second in-process cache on 200 instances turns 500,000 requests a second into at most 200 cache reads a second for that key. This is usually the first and best fix.
- **Key replication.** Store copies under `item:42#0` to `item:42#9`, which hash to different nodes, and have readers pick a random suffix. Writes and invalidations must update all copies.
- **Read from replicas.** Send reads of hot keys to replicas of the shard as well as the primary.
- **Detect them.** Hot keys are often unpredictable (a post goes viral). Track per-key request rates in the client or sample commands on the cache nodes (Redis offers `--hotkeys` sampling when LFU is enabled) and promote hot keys to the L1 automatically.

A related problem is the **big key**: a single 50 MB value (a huge list or hash) that takes milliseconds to serialise and blocks a single-threaded node for everyone. Split big values into pages or fields.

### Avalanche

An **avalanche** is many misses at once across many keys: a cache cluster restarts empty, a deploy changes the key format, or a large batch of keys was loaded together with the same TTL and expires together. The defences are TTL jitter, warming before traffic arrives ([[d5-cold-warm-cache]]), and protecting the database itself: a circuit breaker or concurrency limit in front of it ([[c12-circuit-breakers]]), and the willingness to serve stale data or degrade a feature rather than queue requests until everything times out ([[c12-stale-cache-fallback]]).

```quiz
Q: A news site's home page is cached for 30 seconds and requested 5,000 times per second; building it takes 2 seconds of database work. Every 30 seconds the database CPU spikes and some page loads take over 10 seconds. Which change gives the largest improvement with the least staleness?
- [ ] Increase the TTL to 300 seconds
- [ ] Add more database replicas
- [x] Rebuild the page with single-flight and serve the previous version while the rebuild runs (stale-while-revalidate), or refresh it in the background before expiry
- [ ] Add TTL jitter of ±5 seconds to the home page key
> Each expiry causes up to 5,000 × 2 = 10,000 concurrent rebuilds of the same page, which overloads the database and makes rebuilds slower still. One rebuild at a time with the old page served meanwhile removes the spike and keeps staleness to about the 2-second rebuild time. A 300-second TTL makes stampedes rarer but not smaller, and makes the page ten times staler. Replicas absorb some load but 10,000 identical heavy queries is still waste. Jitter spreads expiries of *many* keys; with a single key it only moves the spike.
```

## Cold Starts, Warming & Precomputation {#d5-cold-warm-cache}

A **cold cache** is an empty one: after a cache node restarts, a new cluster is created, a region is brought up, or a key-format change makes every existing entry unreachable. Every request misses until the cache fills, so the source of truth briefly receives traffic it was never sized for. **Warming** means filling the cache before (or while) real traffic arrives, and **precomputation** means building expensive values ahead of time instead of on the first request. Both turn a dangerous transient into a non-event.

### How bad is a cold start?

The simulation restarts a cache that holds 200,000 of 1,000,000 keys, in front of a database that can serve 5,000 queries per second, at 20,000 requests per second with Zipf popularity. It compares an empty start with starts pre-loaded with the 100,000 and 200,000 previously hottest keys.

```js title="coldstart.js"
// A cache node restarts empty in front of a database that can take 5,000 queries/s.
// Traffic: 20,000 requests/s over 1,000,000 keys with Zipf popularity; the cache holds
// 200,000 keys (LRU). Compare an empty start with a start pre-warmed from a hot-key list.
function rng(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6D2B79F5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const N = 1_000_000, CAP = 200_000, RPS = 20_000, DB_LIMIT = 5_000;
const cdf = new Float64Array(N); let sum = 0;
for (let i = 0; i < N; i++) { sum += 1 / (i + 1); cdf[i] = sum; }
function sampler(seed) {
  const rand = rng(seed);
  return () => {
    const x = rand() * sum; let lo = 0, hi = N - 1;
    while (lo < hi) { const m = (lo + hi) >> 1; if (cdf[m] < x) lo = m + 1; else hi = m; }
    return lo;
  };
}
function run(label, warmKeys) {
  const cache = new Map();
  for (let k = warmKeys - 1; k >= 0; k--) cache.set(k, 1);  // hottest keys loaded last
  const next = sampler(7);
  const perSecond = [];
  for (let s = 0; s < 12; s++) {
    let misses = 0;
    for (let i = 0; i < RPS; i++) {
      const k = next();
      if (cache.has(k)) { cache.delete(k); cache.set(k, 1); continue; }
      misses++;
      if (cache.size >= CAP) cache.delete(cache.keys().next().value);
      cache.set(k, 1);
    }
    perSecond.push(misses);
  }
  const over = perSecond.filter(m => m > DB_LIMIT).length;
  console.log(`${label}: seconds over ${DB_LIMIT} queries/s: ${over}`);
  console.log(`  DB queries per second: ${perSecond.join(' ')}`);
}
run('cold start', 0);
run('pre-warmed 100k', 100_000);
run('pre-warmed 200k', 200_000);
```

```output
cold start: seconds over 5000 queries/s: 11
  DB queries per second: 9632 7699 7100 6548 6333 5983 5749 5553 5320 5227 5174 4998
pre-warmed 100k: seconds over 5000 queries/s: 0
  DB queries per second: 3040 3135 3235 3139 3226 3119 3149 3048 2977 3038 3069 3041
pre-warmed 200k: seconds over 5000 queries/s: 0
  DB queries per second: 2131 2267 2312 2275 2289 2263 2372 2266 2221 2345 2365 2351
```

The empty cache sends almost 10,000 queries in the first second, twice what the database can take, and is still above the limit eleven seconds later; with a real database that would mean queueing, timeouts and retries that make it worse. Pre-loading the 100,000 hottest keys keeps the database near 3,000 queries a second from the first second; pre-loading all 200,000 brings it close to steady state at about 2,300. Notice the shape too: even the cold start would recover *eventually*, but the first seconds are what take systems down.

### Warming techniques

- **Replay a hot-key list.** Periodically record the most requested keys (from cache statistics or access logs). After a restart, load them from the database at a controlled rate before the node takes traffic.
- **Restore a snapshot.** Redis can persist RDB snapshots or an append-only file and reload them on restart. The data may be stale, so pair it with short TTLs or a version check; it is a warm start, not a correct one.
- **Shift traffic gradually.** Bring a new cache node or cluster into service by sending it a small percentage of traffic and increasing it as its hit ratio climbs, or by reading from the new cluster and falling back to the old one on misses during a migration.
- **Add nodes with consistent hashing.** Adding one node to a ten-node cluster should move about a tenth of the keys, not all of them. A modulo scheme (`hash(key) % nodes`) remaps almost every key when the node count changes and turns every resize into a cold start ([[d4-consistent-hashing]]).
- **Roll restarts one node at a time.** Never restart every cache node at once, and space restarts out until each node's hit ratio recovers.

### Precomputation

Some values are too expensive to compute on a miss at all: a personalised feed merging hundreds of followed accounts, a leaderboard over millions of scores, a dashboard aggregating a day of events. Instead, compute them **ahead of time** and write the result into the cache (or a store designed for it), so reads are always hits. Examples: **fan-out on write** for news feeds, where posting a message pushes it into each follower's cached feed ([[d10-news-feed]]); a stream processor that maintains leaderboard counts in a sorted set; a materialised view refreshed every minute. Precomputation moves cost from read time to write time and spends work on data that may never be read, so it suits values that are read far more often than their inputs change.

A precomputed cache sometimes becomes the only copy of a value, which changes its nature: if it is lost, reads cannot fall back to a cheap query, so it needs persistence, replication or a rebuild procedure with a known duration. Be explicit about whether a cache is **disposable** (any entry can be dropped and reloaded) or **load-bearing** (rebuilding it takes hours); the second kind is a database and should be run like one.

```quiz
Q: A team plans to grow their Memcached tier from 8 to 10 nodes during peak hours. Clients choose a node with hash(key) % numberOfNodes. What happens, and what should they do?
- [ ] About 20% of keys move to the two new nodes, which is acceptable
- [x] About 80% of keys map to a different node, so the hit ratio collapses; they should switch clients to consistent hashing and add nodes off-peak
- [ ] Nothing moves until existing entries expire
- [ ] Memcached rebalances data between nodes automatically
> With modulo placement, a key stays on the same node only if hash % 8 equals hash % 10, which holds for about 8 in 40 residues mod 40, so roughly 80% of keys now map to nodes that do not have them: effectively a cold start for most of the cache, at peak. Consistent hashing moves only the keys that belong to the new nodes, about 2/10 of them. Memcached servers do not move data between themselves; placement lives entirely in the clients.
```

## Failure walkthroughs

### One distributed-cache node dies

1. Clients get connection errors or timeouts for keys on that node. Well-configured clients treat cache errors as misses with a timeout of a few milliseconds, so requests fall through to the database instead of failing.
2. If the node has a replica (Redis Cluster), the replica is promoted within seconds; writes acknowledged by the old primary but not yet replicated are lost, which for a cache only means a few extra misses.
3. Without replicas, the node's share of keys (say 1/10) misses until clients route those keys elsewhere. With consistent hashing, only that tenth moves.
4. The database sees a jump of about (1/10) × hit traffic. If that exceeds its headroom, this single-node failure becomes a database incident, which is why the database must be sized, or protected by a concurrency limit, for the loss of one cache node.

### The whole cache cluster is unreachable

1. Every request misses. Database load jumps from (1 − h) × rate to the full rate: at 100,000 requests per second and a 99% hit ratio, from 1,000 to 100,000 queries per second.
2. Without protection, database latency rises, application threads pile up waiting, timeouts trigger retries, and everything falls over together.
3. With protection: a circuit breaker opens on the cache so requests stop waiting for cache timeouts; a concurrency limit admits only what the database can serve (say 5,000 queries per second); the rest get a degraded response (a stale value from the local L1, a simplified page, or a fast "try again" error). Critical paths such as checkout are prioritised over browsing.
4. When the cache returns it is cold, so traffic is restored gradually and the warming steps above apply.

### An invalidation message is lost

1. A price is updated; the application deletes the Redis key but the pub/sub broadcast to instance L1 caches is dropped during a network blip.
2. Instances that had the old price in L1 serve it until the L1 TTL expires (two seconds in a typical design), then reload from Redis and converge.
3. If invalidations came only by pub/sub and L1 had no TTL, those instances would serve the wrong price indefinitely. The TTL is the backstop for every invalidation path that can lose messages.

### A cache-aside fill races with a write

1. Reader A loads the old row and stalls; writer B commits and deletes; A stores the old value, as in the race simulation.
2. Every reader is served the old value until the entry's TTL expires. With a 10-minute TTL, that is a 10-minute wrong price.
3. Leases or version-checked sets reject A's late fill; failing that, a short TTL bounds the damage. This is why "add a TTL to everything" is the first rule even when explicit invalidation exists.

## Worked example: caching a product catalogue

**Problem.** A product API serves 100,000 reads per second at peak and 500 writes per second (price and stock updates) from PostgreSQL. Requirements: p99 read latency under 20 ms; a price change visible everywhere within 5 seconds; the API must survive a cache outage without falling over.

**Estimates** (from the earlier calculation): 1,000,000 products × 2 KB ≈ 2 GB, so the whole catalogue fits in cache; at a 99% hit ratio the database sees about 1,000 reads per second plus 500 writes; cache egress is about 1.6 Gbit/s, so use a Redis cluster of three primaries with one replica each, sized for bandwidth and failure, not memory.

**Design.**

```mermaid title="Product catalogue caching"
flowchart LR
  Client --> API["Product API instances, each with a 2 s L1"]
  API --> R[("Redis cluster, product:{id}, TTL 10 min ± jitter")]
  API --> PG[("PostgreSQL")]
  Admin["Admin and repricing jobs"] --> PG
  PG -->|"logical replication"| CDC["CDC invalidator"]
  CDC -->|"DEL + broadcast"| R
  CDC --> API
```

Notice that the only writers to the cache are readers filling misses and the CDC invalidator; no writer of business data touches the cache.

- **Reads**: L1 (in-process, 10,000 entries, 2-second TTL) → Redis (cache-aside with single-flight per instance and lease-protected fills) → PostgreSQL.
- **Writes**: go to PostgreSQL only. A CDC consumer reads committed changes, deletes `product:{id}` in Redis, and publishes the ID so instances evict their L1 entry.
- **Freshness**: CDC lag (typically under a second) + L1 TTL (2 s) keeps prices within the 5-second budget even if a broadcast is lost. The 10-minute Redis TTL with jitter is only a safety net.
- **Hot items**: a flash-sale item is absorbed by the L1, so each instance reads it from Redis at most once every 2 seconds.
- **Failure**: cache calls have a 5 ms timeout and a circuit breaker; on Redis failure, a concurrency limit admits 4,000 database reads per second and the rest are served from L1 (possibly stale) or with a lightweight error for uncached products.
- **Prices at checkout** are read from the database, not the cache: the cache serves browsing, and the payment path uses the source of truth.

## In real systems

- **Redis** (and its open-source fork **Valkey**) is the default distributed cache: rich data types, TTLs, LRU/LFU eviction, replication and Redis Cluster sharding. **Memcached** is simpler, multi-threaded and purely a cache, still used at very large scale.
- **Facebook's memcache** deployment (described in "Scaling Memcache at Facebook", NSDI 2013) introduced leases against stale sets and thundering herds, CDC-driven invalidation from MySQL commit logs, and regional pools; it remains the best public reference for caching at scale.
- **Caffeine** is the standard in-process cache on the JVM (W-TinyLFU admission, loading caches with coalescing, refresh-after-write); Spring's caching abstraction can sit on top of it or Redis.
- **Netflix's EVCache** replicates Memcached data across zones so that a zone failure does not cold-start the cache.
- **CPU caches and the OS page cache** are write-back caches with the same trade-offs at nanosecond scale; databases rely on the page cache and their own buffer pools.
- Managed services such as **Amazon ElastiCache**, **Google Memorystore** and **Azure Cache for Redis** run Redis or Memcached for you ([[c15-elasticache-overview]]).

## Trade-offs and alternatives

| Option | Latency | Consistency | Cost | Complexity | Failure behaviour | Choose this when |
|---|---|---|---|---|---|---|
| No cache, bigger database | Query latency | Strong | Database scaling cost | Lowest | Database is the only dependency | Reads are already fast enough or must be exact |
| Read replicas | Query latency | Replication lag | More database nodes | Low | Replica lag, failover | Reads are varied (hard to cache) but tolerate lag ([[d5-read-replicas]]) |
| Distributed cache, cache-aside | Sub-ms on hit | Bounded by invalidation + TTL | Cache cluster | Moderate | Outage sends full load to the database | Repeated reads of the same objects |
| Two-tier L1 + L2 | Microseconds for hot keys | Instances differ up to L1 TTL | Moderate | Higher | Degrades gracefully | Very hot keys, very high read rates |
| Write-behind | Memory-speed writes | DB lags; loss window | Low DB write load | High | Data loss on cache failure | Counters, metrics, tolerant high write rates |
| Precomputed / materialised | Always a hit | As fresh as the last rebuild | Work spent on unread data | Moderate | Rebuild time if lost | Expensive aggregates read far more than inputs change |

## Common mistakes

**No TTL "because we invalidate".** Invalidation fails silently (a lost message, a script that writes directly, a race). Without a TTL the stale entry lives forever. Give every entry a TTL as a backstop.

**Treating the cache as required.** If a cache timeout fails the request, the cache's availability caps the system's. Treat cache errors as misses with tight timeouts, and protect the database for when the cache is gone.

**Caching per-user data under a shared key.** Caching `GET /account` under `account` instead of `account:{userId}` shows one user's data to another. Include every input that changes the response in the key, and be especially careful with responses that depend on authentication.

**Setting instead of deleting on write.** Concurrent writers interleave their sets and leave the older value cached. Delete, or use version-checked sets.

**Identical TTLs for bulk-loaded keys.** Everything loaded at 9:00 expires at 9:05. Add jitter.

**Letting batch jobs read through the serving cache.** Scans evict hot data under LRU. Bypass the cache or use a scan-resistant policy.

**Caching what is never re-read.** Hit ratios under 50% often mean the cache only adds latency and memory. Measure hit ratio per key prefix and remove caches that do not earn their place.

**Restarting all cache nodes together, or resizing with modulo hashing.** Both are self-inflicted cold starts at full traffic.

## Interview perspective

Caching comes up in almost every design, usually right after the first diagram: "reads are 100 times writes; how do you make this fast?" Interviewers then probe whether you understand what the cache costs you.

> [!INTERVIEW] What a strong answer sounds like
> "Product reads are 100,000 per second and the catalogue is only about 2 GB, so I'll cache all of it in a Redis cluster with cache-aside. At a 99% hit ratio the database sees about 1,000 reads per second. The price must be correct within 5 seconds, so a TTL alone isn't enough: I'll invalidate from the database's change stream, keep a 10-minute TTL with jitter as a backstop, and add a 2-second in-process cache for hot items. Misses use single-flight so an expiring hot key causes one query, not hundreds. If Redis goes down, cache errors count as misses, and a concurrency limit keeps the database at what it can serve. Checkout reads prices from the database."

Questions to expect, and what a strong answer covers:

- **"Where would you add a cache, and what would you cache?"** The layers; object-level keys; data that is read-heavy, expensive and staleness-tolerant; the hit-ratio and memory arithmetic.
- **"Cache-aside or write-through?"** Who loads and who updates; delete versus set; the race and how to close it.
- **"How do you keep the cache consistent?"** A stated freshness budget, TTLs, explicit and CDC-driven invalidation, versioned keys, read-your-writes.
- **"What eviction policy?"** LRU versus LFU, scans and popularity shifts, Redis policies, TTL jitter.
- **"What happens when the cache goes down?"** Database load arithmetic, circuit breakers, concurrency limits, degraded responses, warming on recovery.
- **"A celebrity posts and one key gets 1 million reads a second."** Hot-key mitigation: L1, replicated keys, replicas.

Follow-ups interviewers push on: "What's your hit ratio and how did you get it?", "How stale can a price be, exactly?", "What if the invalidation message is lost?", "Two writers update the same row: what's in the cache?", "How do you add cache nodes without a cold start?" and "Would you cache this at all?".

Mistakes that cost candidates: "add Redis" with no numbers, no TTL and no invalidation story; claiming a cache makes the system strongly consistent; ignoring what happens when the cache is empty or down; caching payment-critical reads; and never mentioning stampedes for hot keys.

## Practice

### Easy: size a session cache

A web app has 2 million daily active users, of whom at most 300,000 are active at the same time. Each session is 1.5 KB of serialised data with about 100 bytes of cache overhead, and sessions expire after 30 minutes of inactivity. Each page view reads the session once; peak traffic is 40,000 page views per second. How much memory does the session cache need, what TTL style should it use, what read rate must it sustain, and what happens if it is lost?

> [!HINT] Hint
> Size by concurrent sessions, not daily users. Think about whether a lost session is a correctness or a convenience problem.

> [!HINT] Solution
> Memory: 300,000 × (1,500 + 100) bytes ≈ 480 MB; with headroom for growth and fragmentation, about 1 GB, which one Redis node with a replica handles. TTL: **sliding** 30 minutes (reset on each access), because the requirement is "30 minutes of inactivity"; this is one of the few cases where sliding expiry is right, because the cache *is* the source of truth for sessions rather than a copy. Read rate: 40,000 per second, within one node's capacity but worth a replica for failover. Loss: users are logged out, which is a bad experience but not data corruption; with a replica and append-only persistence a node failure loses at most a second of session updates. Because the sessions live only here, this cache is load-bearing: run it as a small database with persistence, not as a disposable cache.

### Medium: fix a stale-price incident

An online store uses cache-aside with Redis (TTL 1 hour) for product pages. Writes update PostgreSQL and then `SET` the new page into Redis. Three symptoms: (1) after bulk price updates, some products show old prices for up to an hour; (2) every hour on the hour the database CPU spikes; (3) the "Deal of the Day" page occasionally takes 8 seconds to load. Explain each cause and propose fixes with a freshness bound.

> [!HINT] Hint
> Consider concurrent writers and fills; how the cache was originally filled; and how many requests hit one popular key when it expires.

> [!HINT] Solution
> (1) **Dual-write ordering and the fill race.** During bulk updates, writers' `SET`s interleave so an older page lands last, and readers that loaded before a commit fill the cache after the writer's update. With a 1-hour TTL the wrong page lives up to an hour. Fix: switch writes to `DEL` (or version-checked sets); drive invalidation from the change stream so bulk jobs are covered; use lease-protected fills; cut the TTL to 10 minutes as a backstop. Freshness bound: CDC lag plus any L1 TTL, a few seconds.
>
> (2) **Synchronised expiry.** The cache was warmed (or flushed and refilled) at one moment, so entries share expiry times on the hour: an avalanche. Fix: TTL jitter (for example 10 minutes ± 20%) so expiries spread out.
>
> (3) **Stampede on a hot key.** When "Deal of the Day" expires, thousands of concurrent requests rebuild it; the database slows and the page takes seconds. Fix: single-flight across instances (a short lock) plus stale-while-revalidate, or refresh it in the background on a schedule since it changes once a day, and put it in a short L1 cache.

### Hard: design caching for a social timeline

A social app serves home timelines: 50 million daily users, 500,000 timeline reads per second at peak, each timeline the latest 200 post IDs from followed accounts, about 1,000 posts written per second on average, and a few celebrity accounts with tens of millions of followers. Design the caching: what is cached and where, how timelines are built (precomputed or on read), the memory needed, invalidation and freshness, hot-key handling for celebrities, and behaviour when a cache shard fails.

> [!HINT] Hint
> Separate "which post IDs are in my timeline" from "what does post 123 say". Fan-out on write is cheap for most users and terrible for celebrities. Estimate memory for 50 million timelines of 200 IDs.

> [!HINT] Solution
> **Two caches.** (a) A *timeline cache*: per user, a list of the latest 200 post IDs (Redis list or sorted set by time). (b) A *post cache*: `post:{id}` → post content and counts, cache-aside with CDC invalidation on edits and deletes. A timeline read fetches 200 IDs, then the first page of posts with a multi-get from the post cache.
>
> **Building timelines: hybrid fan-out.** For ordinary authors, **fan-out on write**: when they post, a worker pushes the post ID into each follower's timeline list and trims it to 200. At 1,000 posts per second and an average of about 200 followers, that is roughly 200,000 list pushes per second, fine for a sharded cluster. For celebrities (say above 100,000 followers), fan-out would mean tens of millions of writes per post, so **fan-out on read**: their recent posts are kept in a per-author list, and at read time the service merges the user's precomputed timeline with the recent posts of the few celebrities they follow.
>
> **Memory.** Only active users need precomputed timelines: keep them for users active in the last 7 days, say 100 million at most. 200 IDs × 8 bytes = 1.6 KB plus list overhead, call it 2.5 KB: 100 million × 2.5 KB = **250 GB**, spread over a Redis cluster of, for example, 20 shards of about 16 GB with replicas. Inactive users' timelines are rebuilt on demand from the follow graph and author lists (a cold-start path with a rate limit).
>
> **Freshness.** New posts appear after the fan-out worker's lag, a few seconds, which is acceptable for timelines. Deleted posts: remove the post from the post cache immediately (CDC) and filter missing posts at read time instead of removing IDs from millions of lists.
>
> **Hot keys.** A celebrity's post ID is in nobody's list, but `post:{id}` for a viral post is read by millions: serve it from a short-TTL L1 in every timeline service instance and replicate the key across shards (`post:{id}#k`). The celebrity's author list is also hot: replicate it and cache it in L1 for a second.
>
> **Shard failure.** A failed timeline shard's replica is promoted; if both are lost, those users' timelines are rebuilt on read from author lists at a limited rate, with a degraded "recent posts from people you follow" view until rebuilt. The post cache degrades to the database with a concurrency limit. Neither failure loses data, because the database and the post store remain the sources of truth.

## Quick revision {#quick-revision}

- Hit ratio h: effective latency = h × hit + (1 − h) × miss; source load = (1 − h) × rate; memory = entries × (value + overhead). Skewed (Zipf) access is why caches work. A drop from 99% to 90% is 10× database load.
- Layers: browser → CDN → reverse proxy → in-process → distributed → database buffer pool. Prefer object-level keys over query-level caching.
- Local cache: ~0.1 µs, per-instance copies, lower hit ratio, inconsistent across instances, lost on deploy. Distributed: ~0.5 ms, one shared copy, sharded (Redis Cluster 16,384 slots, consistent hashing), a dependency. Two-tier: short-TTL L1 + L2, invalidation broadcast.
- Cache-aside: read miss → load → set with TTL; write → update DB → delete key. Race: stale fill after delete; fix with leases or versioned sets, bound with TTL. Read-through: cache calls a loader, centralises coalescing. Write-through: synchronous write to DB and cache by one component; beware dual writes. Refresh-ahead for known hot keys.
- Write-behind: acknowledge in cache, flush later; coalesces writes; loss window = write rate × flush interval. Use for tolerant data or with a durable log.
- Eviction: FIFO (simple, ignores use), LRU (default, scan-vulnerable), LFU (scan-resistant, stale popularity unless aged), random. Hybrids: segmented LRU, ARC, W-TinyLFU. Redis samples (`maxmemory-samples`); `allkeys-lru`, `allkeys-lfu`, `volatile-*`, `noeviction`.
- TTL is a freshness bound and a backstop: every entry gets one; add jitter; absolute for copies, sliding for sessions. Redis expires lazily plus active sampling.
- Invalidation: TTL only; delete on write; CDC-driven from the commit log (all writers, in order); versioned or generation keys; content-addressed immutable values. Write down a freshness budget per data type. Read-your-writes, negative caching, multi-region delivery.
- Stampede: single-flight/locks, stale-while-revalidate, probabilistic early refresh (XFetch), jitter. Penetration: negative caching, Bloom filter, validation and rate limits. Hot keys: L1, replicated keys, replica reads, detection. Big keys: split. Avalanche: jitter, warming, circuit breakers, concurrency limits, degradation.
- Cold start: warm from hot-key lists or snapshots, shift traffic gradually, consistent hashing, rolling restarts. Precompute expensive values (fan-out on write); know whether a cache is disposable or load-bearing.

## Key takeaways {#key-takeaways}

- A cache is a copy, and every caching decision is a trade between speed and how wrong that copy may be; write the freshness budget down before choosing a mechanism.
- Hit ratio arithmetic decides whether a design works: once a cache carries most of the reads, the database depends on it, and a cache failure is a database failure unless you plan for it.
- Cache-aside with delete-on-write and a TTL on every key is the default; leases, versions or change-stream invalidation close the races that remain.
- Eviction policies encode a bet about the future: LRU bets on recency, LFU on frequency; scans and popularity shifts are where each loses.
- Write-behind buys write throughput with a data-loss window; use it only where losing that window is acceptable or a durable log covers it.
- The dangerous moments are expiries of hot keys, floods of missing keys, single overloaded shards and empty caches; single-flight, stale serving, negative caching, local tiers, jitter and warming each target one of them.
