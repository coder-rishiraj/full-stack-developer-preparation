---
summary: Design a distributed in-memory cache that serves about a million reads a second with sub-millisecond latency, holds a 100 GB working set spread over many nodes, keeps serving when nodes die, and protects the database behind it from hot keys and stampedes. The lesson covers requirements, estimates, API, data model and architecture, then goes deep on partitioning, replication and rebalancing, on eviction, hot keys and stampedes, and on consistency and node failure, with runnable simulations of each.
difficulty: advanced
minutes: 100
objectives:
  - Gather requirements for a distributed cache and size its memory, node count, bandwidth and database miss load from stated assumptions
  - Compare modulo hashing, consistent hashing and hash slots, and explain how a cluster rebalances and redirects clients without downtime
  - Choose eviction policies and expiry strategies, and protect the system from hot keys, stampedes, penetration and mass expiry
  - Explain why cache-aside produces stale data under concurrency, and apply invalidation, versioning, leases and TTLs to bound it
  - Trace what happens when a cache node or a whole cache cluster fails, and present the design in a 45-minute interview
---

## Introduction

Reading data from a database is slow compared with reading it from memory: a typical indexed query takes a millisecond or more once network, parsing, planning and disk are counted, while reading a value from an in-memory hash table on a nearby machine takes well under a millisecond. Most applications also read the same data again and again: the same product page, the same user profile, the same top-of-feed posts. A **cache** keeps copies of frequently read data in memory so that most reads never reach the database. A **distributed cache** spreads that memory across many machines so that it can hold more data than one machine has, serve more requests than one machine can, and keep working when a machine dies. Redis Cluster and pools of Memcached servers are the common examples.

An everyday picture: a large library with a busy reference desk. The stacks (the database) hold everything, but fetching a book from them takes minutes. So the desk keeps copies of the books people ask for most on shelves behind the counter, split across several desks by the first letter of the title so no single librarian is swamped. When a shelf is full, the least-requested copy goes back. The analogy fits partitioning, eviction and the speed difference. It breaks on one point that is the source of most cache bugs: when the library gets a new edition, the copy behind the desk does not update itself. Someone has to remember to replace it, and between the change and the replacement, readers get the old edition.

This lesson follows the fixed D10 structure. Its three deep dives are the three nested concepts: partitioning, replication and rebalancing; eviction, hot keys and stampedes; and consistency and node failure. Caching patterns in general (cache-aside, write-through, write-back) are taught in their own lessons; here the focus is designing the cache system itself and using it safely at scale.

## Before you start

- [[d5-caching]] and [[d5-cache-aside-read-through]] explain what a cache is and the read patterns used with one; [[d5-write-back-cache]] covers write-back.
- [[d5-eviction-policies]] introduces LRU, LFU and related policies.
- [[d5-cache-stampede]] and [[d5-cache-invalidation]] cover the two classic cache problems this lesson goes deeper on.
- [[d4-consistent-hashing]], [[d4-virtual-nodes]] and [[d4-resharding]] explain how keys are spread across nodes and moved when nodes change.
- [[d4-replication]], [[d4-sync-async-replication]] and [[d5-replica-failover]] explain primaries, replicas and what failover can lose.
- [[d10-key-value-store]] designs a durable key-value store; a cache is its fast, lossy cousin, and comparing them is a common interview question.

## Requirements

### Functional requirements

1. `GET`, `SET` with a time-to-live (TTL), `DELETE`, and multi-key `MGET` for batches.
2. Atomic operations: `INCR` for counters, set-if-absent (`SET NX`) for locks and leases, and compare-and-set by version for safe updates.
3. Automatic **eviction** when memory is full, under a configurable policy.
4. **Scale out** by adding nodes, with data rebalanced online.
5. Clients route each key to the right node without a central lookup on every request.
6. An **invalidation** path so that writes to the database remove or update cached copies.

### Non-functional requirements

| Requirement | Target | Why |
|---|---|---|
| Latency | p99 under 1 ms for hits within a region | The cache exists to be faster than the database |
| Throughput | 1 million reads per second at peak, 20,000 writes per second | A social feed is extremely read-heavy |
| Hit ratio | 95% or higher on the main read paths | Every miss is a database query; the database is sized for misses, not for all traffic |
| Availability | 99.99%; losing a node causes no outage and no database overload | A cache outage can turn into a database outage |
| Staleness | Bounded: seconds after a write in normal operation, and never longer than the TTL | Users notice old data; some data (prices, permissions) tolerates very little |
| Durability | Not required; the database is the source of truth | Treating the cache as lossy keeps it simple and fast |

The last row is a design decision worth saying aloud in an interview: **a cache may lose data at any time**, and every reader must be able to fall back to the source of truth. That separates it from a key-value store, which must not lose acknowledged writes.

## Scale estimates

Assumptions (state them, then let the interviewer adjust):

- 200 million cached keys, averaging 500 bytes per value (serialised posts, profiles, counters).
- 1 million reads per second at peak, 20,000 writes and invalidations per second.
- Target hit ratio 95%.
- A cache node has 64 GB of RAM; one primary process serves about 100,000 simple operations per second at sub-millisecond p99. (Benchmarks of Redis report more, especially with pipelining; this is a conservative planning figure for realistic values and client counts.)

**Memory.** Values: 200 million × 500 B = 100 GB. Each key also costs metadata: the key string, a hash-table entry, expiry and eviction bookkeeping. For Redis this is very roughly 50 to 100 bytes per key; with 70 bytes, 200 million × 570 B ≈ 114 GB. Memory allocators fragment, so add about 20%: about 137 GB. Keep 30% free for growth, replication buffers and bursts: **about 195 GB** of RAM on primaries.

**Throughput.** 1 million reads plus 20,000 writes per second at 100,000 per primary = about 10 primaries for throughput alone. Memory alone needs 195 / 64 ≈ 4 primaries. **Throughput, not memory, decides the node count here**, a common outcome for hot caches. Plan 16 primaries: about 64,000 operations per second each (room for skew) and about 12 GB of data each.

**Replicas.** One replica per primary, in a different availability zone: **32 nodes** in total. If replicas also serve reads, read capacity roughly doubles, at the price of possibly stale reads (deep dive 3).

**Bandwidth.** 1 million × 500 B = 500 MB/s, about 4 Gbit/s across the cluster, or about 31 MB/s per primary. Modest per node, but a single 1 MB value read 1,000 times a second is 1 GB/s on one node; large values are a hot-spot risk of their own.

**Database load from misses.** At 95% hits, 5% of 1 million = **50,000 queries per second** reach the database. At 80% it is 200,000; at 99% it is 10,000. The hit ratio, not the cache's speed, decides how big the database must be. It also shows the danger of a cold cache: right after a full cache restart the hit ratio is near 0%, and the database would see the whole million.

```quiz
Q: A cache serves 400,000 reads per second with a 97% hit ratio. A bad deploy flushes 40% of the keys, and for the next minutes the hit ratio drops to 60%. By how much does database read load multiply?
- [ ] About 1.6 times
- [ ] About 3 times
- [x] About 13 times
- [ ] About 40 times
> Before: 3% misses × 400,000 = 12,000 database reads per second. After: 40% misses × 400,000 = 160,000 per second. 160,000 / 12,000 ≈ 13.3. A drop in hit ratio from 97% to 60% looks like a 38% change but multiplies the miss rate by more than 13, which is why cold or flushed caches take databases down, and why warming and gradual rollout matter.
```

## API

The cache speaks a small protocol; client libraries add routing and the patterns on top.

```text title="Cache operations"
GET key                          -> value | nil
MGET k1 k2 k3                    -> values (all keys must live on one node, or the client splits)
SET key value EX 300             -> OK              (TTL in seconds)
SET key value NX EX 10           -> OK | nil        (only if absent: locks, leases)
SET key value EX 300 IFVER 41    -> OK | STALE      (versioned set; a design choice, see below)
DEL key                          -> 1 | 0
INCR key                         -> new integer value
EXPIRE key 60                    -> 1 | 0
```

`IFVER` is not a Redis command; it stands for "set only if this value's version is newer than what is stored", which Redis users implement with a short Lua script and Memcached users approximate with its `cas` (check-and-set) token. It matters in deep dive 3.

Applications should not call these directly everywhere. A thin **cache client** in each service wraps them with the patterns: key naming and versioning (`user:v3:42`, so a schema change does not read old formats), serialisation, TTLs with jitter, single-flight loading, timeouts (a cache call that takes 50 ms is worse than a miss), and a circuit breaker that bypasses the cache when it is unhealthy.

## Data model

Each node holds a hash table from key to value, plus what is needed to expire and evict:

- **Key and value**, both byte strings. Redis also supports structured values (lists, sets, sorted sets, hashes); Memcached stores opaque bytes up to 1 MB by default.
- **Expiry time**, if a TTL is set. Expired keys are removed in two ways: **lazily**, when someone reads an expired key it is deleted and reported missing; and **actively**, by a background task that samples keys with expiry and deletes those that have passed. Neither alone suffices: lazy alone leaves never-read keys forever, scanning all keys would be too expensive.
- **Eviction metadata**: an access timestamp for LRU or a small access counter for LFU.
- **Version** (optional), for versioned sets and compare-and-set.

The **cluster topology** maps partitions to nodes: in Redis Cluster, which node owns each of 16,384 hash slots, and which nodes are replicas of which. Nodes exchange it by gossip, and clients cache it.

## High-level design

```mermaid title="Distributed cache in front of a database"
flowchart LR
  A1["App pod + L1 cache"] --> CC[Cluster-aware client]
  A2["App pod + L1 cache"] --> CC
  CC --> P1[("Shard 1 primary, zone a")]
  CC --> P2[("Shard 2 primary, zone b")]
  P1 -.->|"async replication"| R1[("Shard 1 replica, zone b")]
  P2 -.-> R2[("Shard 2 replica, zone a")]
  A1 -->|"on miss"| DB[("Database")]
  DB -->|"change stream"| INV[Invalidator]
  INV -->|"DEL keys"| CC
```

What to notice: there is no proxy or lookup service on the read path; the client computes the shard from the key and talks straight to its primary, which is how one hop stays under a millisecond. Each primary's replica sits in a different zone, so losing a zone loses no shard. Invalidation flows from the database's change stream, not from application code paths, so a write made by any service, script or migration still clears the cache.

### Walking one read and one write

1. **Read.** The feed service needs `post:991`. It checks its in-process **L1** cache (a small local cache with a one-second TTL for the hottest keys); miss. The client hashes `post:991` to slot 6,437, owned by shard 2, and sends `GET` to shard 2's primary.
2. **Hit** returns in about 0.3 ms. **Miss**: the client's single-flight layer makes sure only one request in this pod loads `post:991` (deep dive 2); it queries the database, writes the result with `SET post:991 … EX 300` plus up to 30 s of random jitter, and returns.
3. **Write.** The author edits the post. The posts service updates the database row and commits. Nothing else in the request path touches the cache.
4. **Invalidation.** The database's change stream (for example its replication log read by a change-data-capture tool, [[d4-outbox-cdc]]) emits "post 991 changed"; the invalidator maps it to keys (`post:991`, plus any derived keys) and sends `DEL`. The next read misses and loads the new version. Typical delay: tens to hundreds of milliseconds.

### Why each component exists

| Component | Why it exists |
|---|---|
| L1 in-process cache | Absorbs the hottest keys without a network hop; caps load from hot keys on any shard |
| Cluster-aware client | Routes keys to shards with no extra hop; follows redirects; single-flight, timeouts, circuit breaking |
| Shard primaries | Hold the data and serve reads and writes |
| Replicas in other zones | Fast failover target; optional read capacity |
| Invalidator on the change stream | Removes stale entries for every write path, including ones application code forgets |
| Metrics | Hit ratio, latency, evictions, memory, hot keys, per shard |

### How the design evolves

Stage one: an in-process map in each application server. Fast and simple, but every server holds its own copy, data diverges between servers, and memory is wasted on duplicates. Stage two: one shared Redis or Memcached server with cache-aside and TTLs. Shared and consistent across servers, limited by one machine. Stage three: a sharded cluster with replicas and an invalidation path, as above. Stage four: an L1 tier for hot keys, hot-key detection and splitting, and per-region clusters with cross-region invalidation.

## Partition, replicate and rebalance {#d10-cache-partition-replicate}

**Partitioning** (sharding) splits the key space across nodes so that each node holds and serves only part of it. **Replication** keeps a copy of each partition on another node so that a node failure does not lose that partition's data or availability. **Rebalancing** moves partitions between nodes when nodes are added or removed, ideally without stopping traffic and while moving as little data as possible. For a cache, the second and third goals interact in a particular way: every key that moves to a node that does not have it becomes a miss, so a bad rebalancing scheme shows up directly as database load.

### Three ways to map keys to nodes

**Modulo hashing**: `node = hash(key) mod N`. Even and simple. But change N and almost every key maps somewhere else: going from 3 to 4 nodes, a key stays put only if `hash mod 3 == hash mod 4`, which is true for about a quarter of keys. Three quarters of the cache becomes misses at once.

**Consistent hashing**: place nodes at many pseudo-random points on a ring of hash values, and assign each key to the first node point clockwise from the key's hash. Adding a node takes over only the arcs just before its points, so only about `1 / (new N)` of keys move, all of them to the new node. Many points per node (virtual nodes) keep the arcs even. Memcached client libraries commonly use this scheme (the "ketama" algorithm).

**Hash slots**: split the hash space into a fixed number of slots, far more than nodes, and keep an explicit table of which node owns each slot. Redis Cluster uses 16,384 slots: `slot = CRC16(key) mod 16384`. Adding a node means moving some whole slots to it, chosen by the operator or a tool. Like consistent hashing, only the moved share of keys is affected; unlike it, the assignment is an explicit table, so it can be balanced exactly and changed slot by slot.

The program compares how many of 100,000 keys move when a fourth node joins three, and computes Redis Cluster slots, including **hash tags**: if a key contains `{...}`, only the part inside the braces is hashed, so related keys can be forced into the same slot.

```js title="partitioning.js"
// Three ways to map keys to cache nodes, and how many of 100,000 keys move when a fourth
// node joins three: modulo hashing, a consistent-hash ring, and Redis-style hash slots.
function crc16(str) {                       // CRC-16/XMODEM, as Redis Cluster uses
  let crc = 0;
  for (const byte of new TextEncoder().encode(str)) {
    crc ^= byte << 8;
    for (let i = 0; i < 8; i++) crc = crc & 0x8000 ? ((crc << 1) ^ 0x1021) & 0xffff : (crc << 1) & 0xffff;
  }
  return crc;
}
function slotOf(key) {                      // hash tags: only the part inside {...} counts
  const open = key.indexOf('{'), close = key.indexOf('}', open + 1);
  if (open >= 0 && close > open + 1) key = key.slice(open + 1, close);
  return crc16(key) % 16384;
}
const hash32 = (s) => {                     // FNV-1a with a final mix
  let h = 0x811c9dc5;
  for (let i = 0; i < s.length; i++) h = Math.imul(h ^ s.charCodeAt(i), 0x01000193) >>> 0;
  h ^= h >>> 16; h = Math.imul(h, 0x85ebca6b) >>> 0; h ^= h >>> 13;
  return h >>> 0;
};

const keys = Array.from({ length: 100_000 }, (_, i) => `user:${i}`);

// 1. Modulo: node = hash mod N
const modMoved = keys.filter((k) => hash32(k) % 3 !== hash32(k) % 4).length;

// 2. Ring with 100 virtual nodes per server
function ring(nodes) {
  const pts = nodes.flatMap((n) => Array.from({ length: 100 }, (_, v) => [hash32(`${n}-${v}`), n]));
  pts.sort((a, b) => a[0] - b[0]);
  return (k) => { const h = hash32(k); return (pts.find((p) => p[0] >= h) ?? pts[0])[1]; };
}
const r3 = ring(['A', 'B', 'C']), r4 = ring(['A', 'B', 'C', 'D']);
const ringMoved = keys.filter((k) => r3(k) !== r4(k)).length;

// 3. Hash slots: 16384 slots split into ranges; D takes a quarter of the slots, a share from each
const owner3 = (s) => (s < 5461 ? 'A' : s < 10923 ? 'B' : 'C');
const owner4 = (s) => {
  if ((s >= 4096 && s < 5461) || (s >= 9557 && s < 10923) || s >= 15019) return 'D';
  return owner3(s);
};
const slotMoved = keys.filter((k) => owner3(slotOf(k)) !== owner4(slotOf(k))).length;

const pct = (n) => `${n} (${(n / 1000).toFixed(1)}%)`;
console.log(`modulo 3 -> 4:      moved ${pct(modMoved)}`);
console.log(`ring 3 -> 4:        moved ${pct(ringMoved)}`);
console.log(`hash slots 3 -> 4:  moved ${pct(slotMoved)}`);
console.log(`slot of user:42 = ${slotOf('user:42')}; of {user:42}:cart = ${slotOf('{user:42}:cart')}` +
  `; of {user:42}:orders = ${slotOf('{user:42}:orders')}`);
console.log(`slot of "foo" = ${slotOf('foo')}`);
```

```output
modulo 3 -> 4:      moved 74921 (74.9%)
ring 3 -> 4:        moved 23153 (23.2%)
hash slots 3 -> 4:  moved 25067 (25.1%)
slot of user:42 = 15880; of {user:42}:cart = 15880; of {user:42}:orders = 15880
slot of "foo" = 12182
```

Modulo moved three quarters of the keys, as predicted. The ring moved 23%, close to the ideal 25% (the new node's share), with the difference coming from the random placement of its 100 points. Hash slots moved exactly the keys in the quarter of slots handed to D, a little over 25% of these keys. The slot function matches Redis: `CRC16("foo") mod 16384` is 12,182, and with hash tags, `{user:42}:cart` and `{user:42}:orders` land in the same slot as `user:42`. (The notes for this topic gave slot 9,842 for `user:42`; the real value is 15,880.) Hash tags matter because Redis Cluster refuses multi-key commands whose keys are in different slots (a `CROSSSLOT` error), so a transaction over a user's cart and orders needs the tag. Overused, tags defeat partitioning: tag every key with `{global}` and the whole data set lands on one node.

### How clients find the node

In Redis Cluster, the client fetches the slot table at startup and routes each command directly. If the table is out of date, the node that receives a command for a slot it no longer owns replies `MOVED 15880 10.0.3.7:6379`; the client sends the command there and refreshes its table. During a slot migration, a node replies `ASK` for keys that have already moved, meaning "try the other node for this one request, but do not update your table yet". This keeps the common path at one hop while topology changes are handled lazily. The alternative is a **proxy tier** (Twemproxy, Envoy, mcrouter for Memcached): clients talk to a proxy that knows the topology. Proxies simplify clients in many languages and can pool connections, at the cost of an extra hop and another tier to scale.

### Replication

Each shard has a primary and one or more replicas. In Redis, the primary acknowledges a write to the client and then streams it to replicas: **asynchronous replication**. It keeps writes fast, and means a primary that fails before its latest writes reach the replica loses them on failover. For a cache this is usually acceptable, since the data can be reloaded from the database; what must not happen is a lost *invalidation* leaving stale data in place, which deep dive 3 addresses. Replicas are placed in a different availability zone from their primary, so a zone failure promotes replicas instead of losing shards.

Replicas can also serve reads (in Redis Cluster a client connection opts in with `READONLY`). That adds read capacity, especially for hot keys, but replica reads may be slightly behind the primary, so a client that just wrote a value may not read it back from a replica.

Memcached has no built-in replication; servers are independent and the client spreads keys over them. A lost server means its share of keys becomes misses until the ring routes around it. Large deployments add replication in the routing layer (for example a proxy writing to two pools) or a spare "gutter" pool that temporarily takes the failed server's traffic, a technique Facebook described in its 2013 paper on scaling Memcache.

### Rebalancing online

Adding a node to Redis Cluster: the new node joins empty; a tool picks slots from existing nodes to give it; for each slot, the source marks it *migrating* and the target *importing*; keys are moved in batches with `MIGRATE`, which copies a key and deletes it from the source atomically; reads for keys still on the source are served there, and for keys already moved the source answers `ASK`; when the slot is empty on the source, the slot table is updated across the cluster and clients start receiving `MOVED`. Each slot moves independently, so the cluster keeps serving throughout. Moves take memory and network on both sides, so they are rate-limited and done off-peak where possible.

A cache has a cheaper alternative: **move ownership, not data**. Reassign slots to the new node empty and let the moved keys miss and reload. That is simpler but costs database load equal to the moved share of the hot set; with 16 shards growing to 17, about 6% of the hot set misses once, usually fine. Growing from 3 to 4 nodes moves a quarter, which may not be. The estimate decides.

| Scheme | Keys moved when N grows | Balance | Complexity | Failure behaviour | Choose this when |
|---|---|---|---|---|---|
| Modulo | Most (about 1 − 1/N) | Even | Lowest | A node change is a near-total cold start | Fixed node count, never resized |
| Consistent hashing with virtual nodes | About 1/N | Good with many points | Client-side only | Lost node's keys spread over neighbours | Client-routed pools (Memcached) |
| Hash slots with a table | Exactly the slots moved | Exact, controllable | Needs a slot table and migration protocol | Slots fail over to replicas | Clustered stores (Redis Cluster), online migration |

```quiz
Q: A team stores each shopping cart as `cart:{user_id}:items` and `cart:{user_id}:total`, and wants to update both atomically in Redis Cluster. What does the hash tag do, and what is the risk if they later tag keys with `{tenant_id}` instead, where one tenant has 40% of all traffic?
- [ ] Hash tags compress the key; no risk
- [ ] Hash tags replicate the key to every node so multi-key commands work anywhere; the risk is memory use
- [x] Only the text inside the braces is hashed, so both keys share one slot and can be used in one transaction; tagging by tenant would put 40% of traffic on one slot, so one shard would take that load
- [ ] Hash tags let a transaction span slots; the risk is slower transactions
> Redis Cluster only allows multi-key operations within one slot, and the hash tag is how related keys are forced together. The tag also decides placement, so its value must have high cardinality and even traffic. A per-user tag spreads well; a per-tenant tag with one dominant tenant creates a hot shard that no amount of added nodes relieves.
```

## Eviction, hot keys and stampede {#d10-cache-eviction-hotkey}

Three problems decide whether a cache keeps its hit ratio and protects the database. **Eviction** is choosing what to remove when memory is full; a good policy keeps the entries that will be read again. **Hot keys** are individual keys read so often that the single node holding them is overloaded, however many nodes the cluster has. A **stampede** (or thundering herd) happens when a popular entry expires or is evicted and many requests miss at the same moment, all querying the database for the same value. Each turns a small effect inside the cache into a large effect on the database.

### Eviction policies

When a node reaches its memory limit, it must remove something to store a new entry (or refuse the write). The main policies:

- **Least recently used (LRU)**: remove the entry not read for the longest time. Works well when recent use predicts future use, which is common. Its weakness is a **scan**: a batch job reading many keys once pushes out entries that are read constantly.
- **Least frequently used (LFU)**: remove the entry read least often. Resists scans, because one-off keys have low counts. Its weakness is history: an entry popular last week keeps a high count, so real LFU implementations make counts decay over time.
- **TTL-based**: remove entries closest to expiry. **Random**: cheap and surprisingly reasonable with good TTLs.

Redis exposes these as `maxmemory-policy`: `allkeys-lru`, `allkeys-lfu`, `volatile-lru` and others (the `volatile-` variants consider only keys with a TTL), and `noeviction`, which is the default and makes writes fail when memory is full; a cache should set an evicting policy explicitly. Redis does not track exact LRU order. It samples a few keys (5 by default, `maxmemory-samples`) and evicts the best candidate among them, which approximates LRU closely at a fraction of the memory; its LFU (since Redis 4.0) uses a small logarithmic counter per key that decays over time. Memcached uses an LRU per slab class (groups of similarly sized items), with segmented LRU refinements in recent versions.

The program replays the same request stream against a 100-entry LRU and LFU cache: a skewed set of 150 popular keys, with a one-off scan of 300 cold keys in the middle.

```js title="eviction.js"
// LRU versus LFU on the same request stream: a stable set of popular keys, plus a one-off
// batch job that scans 300 cold keys once. Cache capacity is 100 entries.
function mulberry32(seed) {
  return () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
class LRU {
  constructor(cap) { this.cap = cap; this.map = new Map(); }
  get(k) {
    if (!this.map.has(k)) return false;
    const v = this.map.get(k); this.map.delete(k); this.map.set(k, v);   // move to newest
    return true;
  }
  set(k) {
    if (this.map.size >= this.cap) this.map.delete(this.map.keys().next().value); // oldest
    this.map.set(k, 1);
  }
}
class LFU {                                   // evict the least-frequently-used entry
  constructor(cap) { this.cap = cap; this.freq = new Map(); }
  get(k) { if (!this.freq.has(k)) return false; this.freq.set(k, this.freq.get(k) + 1); return true; }
  set(k) {
    if (this.freq.size >= this.cap) {
      let victim, min = Infinity;
      for (const [key, f] of this.freq) if (f < min) { min = f; victim = key; }
      this.freq.delete(victim);
    }
    this.freq.set(k, 1);
  }
}
function run(cache) {
  const rand = mulberry32(42);
  let hits = 0, total = 0, hitsAfterScan = 0, totalAfterScan = 0;
  for (let i = 0; i < 20_000; i++) {
    let key;
    if (i >= 10_000 && i < 10_300) key = `cold:${i}`;              // the scan
    else key = `hot:${Math.floor(rand() ** 2 * 150)}`;             // skewed: low ids popular
    const hit = cache.get(key);
    if (!hit) cache.set(key);
    total++; hits += hit;
    if (i >= 10_300 && i < 11_300) { totalAfterScan++; hitsAfterScan += hit; }
  }
  return `hit ratio ${(hits / total * 100).toFixed(1)}%, ` +
    `in the 1,000 requests after the scan ${(hitsAfterScan / totalAfterScan * 100).toFixed(1)}%`;
}
console.log(`LRU: ${run(new LRU(100))}`);
console.log(`LFU: ${run(new LFU(100))}`);
```

```output
LRU: hit ratio 74.5%, in the 1,000 requests after the scan 69.8%
LFU: hit ratio 77.4%, in the 1,000 requests after the scan 77.7%
```

A JavaScript `Map` keeps insertion order, so deleting and re-inserting on every read keeps the least recently used key first; that is the whole LRU. LFU scores higher overall, and the gap is widest right after the scan: the 300 cold keys flushed LRU's popular entries and LRU had to reload them, while under LFU each cold key arrived with a count of 1 and was the first to go. This LFU never decays its counts, which is fine for a stable workload and wrong for one whose popular set shifts; Redis's decaying counter exists for that reason. Which policy wins depends on the workload, so measure hit ratio per policy on real traffic before choosing.

Two practical points. **Size the cache to the working set**: the hit ratio climbs steeply until the cache holds the frequently read set and then flattens, so the useful question is "how much memory to reach 95%?", answered by replaying a sample of real keys at different sizes. **Set TTLs on everything**, so entries for deleted users or old formats leave without relying on eviction, and so the maximum staleness is bounded.

### Hot keys

Partitioning spreads *keys* evenly, not *traffic*. A celebrity's post, a flash-sale product or a global configuration key may receive 200,000 reads a second, all on one shard whose primary handles about 100,000. Adding shards does nothing for that key. Detect hot keys first: sample commands on the server (Redis offers `redis-cli --hotkeys` when an LFU policy is set) or count keys in the client and report the top ones.

Mitigations, from simplest:

- **L1 in-process cache** for keys known or detected to be hot, with a TTL of a second or so. With 500 application pods, a key cached locally for 1 s is fetched from the cache cluster at most 500 times a second, however many times it is read. The cost is up to one second of extra staleness, and memory in every pod.
- **Replicate the key**: store copies as `post:991#0` … `post:991#7`, which hash to different shards; readers pick a random suffix; writers update or delete all copies. Eight copies divide the load by eight. Invalidation must reach every copy.
- **Read from replicas** of the shard, multiplying its read capacity by the number of replicas, with replica staleness.
- **Hot writes** (a counter incremented 100,000 times a second) need a different fix: shard the counter into N sub-counters and sum them on read, or batch increments in the application and flush every 100 ms.

### Stampedes

When `feed:top` expires, every request that arrives before someone refills it misses. If it is read 20,000 times a second and the database query takes 50 ms, about 1,000 requests query the database for the same row in that window. The database slows under the extra load, which lengthens the window, which lets more requests miss: a feedback loop. The fixes:

- **Single-flight** (request coalescing): within a process, the first miss for a key starts the load and later misses wait for that same result. Across processes, a short lock (`SET lock:feed:top <id> NX EX 5`) lets one loader through while others wait briefly or serve the stale value.
- **Stale-while-revalidate**: keep the old value past its soft expiry; the first request after it starts a background refresh, and everyone, including that request, gets the old value immediately.
- **Probabilistic early expiration**: each reader, as expiry approaches, refreshes early with a probability that rises towards expiry, so one reader usually refreshes before the entry expires at all. The "XFetch" formulation (Vattani and others, 2015) chooses the probability using how long a recompute takes.
- **TTL jitter**: write TTLs as `300 s + random(0, 30 s)`, so keys loaded together (after a deploy, after warming) do not all expire in the same second. Mass expiry of many keys at once is sometimes called a **cache avalanche**.
- **Leases**: Facebook's Memcache design hands a lease token to the first client that misses; other clients asking within a few seconds are told to wait and retry instead of all going to the database.

The simulation sends 100 requests within 10 ms for a just-expired key whose database query takes 50 ms:

```js title="stampede.js"
// 100 requests arrive within 10 ms for a popular key that has just expired. The database
// query takes 50 ms. Compare: no protection, single-flight per key, and serving the stale
// value while one request refreshes it in the background.
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function scenario(name, mode) {
  let dbCalls = 0;
  const latencies = [];
  const cache = new Map([['feed:top', { value: 'v1', expiresAt: 0 }]]);   // already expired
  const inflight = new Map();
  const loadFromDb = async () => { dbCalls++; await sleep(50); return 'v2'; };
  const start = Date.now();

  async function get(key) {
    const entry = cache.get(key);
    const fresh = entry && entry.expiresAt > Date.now() - start;
    if (fresh) return entry.value;
    if (mode === 'none') {
      const v = await loadFromDb();
      cache.set(key, { value: v, expiresAt: Date.now() - start + 60_000 });
      return v;
    }
    let p = inflight.get(key);
    if (!p) {                                    // the first caller loads; others share it
      p = loadFromDb().then((v) => {
        cache.set(key, { value: v, expiresAt: Date.now() - start + 60_000 });
        inflight.delete(key);
        return v;
      });
      inflight.set(key, p);
    }
    if (mode === 'stale' && entry) return entry.value;   // answer now, refresh behind
    return p;
  }

  await Promise.all(Array.from({ length: 100 }, async (_, i) => {
    await sleep(i % 10);                          // arrivals spread over 10 ms
    const t0 = Date.now();
    await get('feed:top');
    latencies.push(Date.now() - t0);
  }));
  await sleep(60);
  const max = Math.max(...latencies);
  console.log(`${name.padEnd(22)} database calls: ${String(dbCalls).padStart(3)}, ` +
    `slowest request waited ${max >= 45 ? 'about 50 ms' : 'under 5 ms'}`);
}

(async () => {
  await scenario('no protection', 'none');
  await scenario('single-flight', 'single');
  await scenario('stale-while-revalidate', 'stale');
})();
```

```output
no protection          database calls: 100, slowest request waited about 50 ms
single-flight          database calls:   1, slowest request waited about 50 ms
stale-while-revalidate database calls:   1, slowest request waited under 5 ms
```

Without protection, all 100 requests query the database: they all arrive before the first load finishes. Single-flight stores the in-flight promise in `inflight`, so the 99 later callers await the same promise; one database call, though every caller waits for it. Stale-while-revalidate also makes one call, but answers everyone with `v1` at once, trading a few tens of milliseconds of staleness for no added latency. The latencies come from real timers, so the program prints them in coarse buckets to keep the output the same from run to run. Single-flight here is per process; with 500 pods, a cluster-wide stampede is still up to 500 loads, which is why the distributed lock or lease exists.

### Penetration: misses that can never hit

Requests for keys that do not exist in the database (a deleted product id, or an attacker iterating random ids) always miss, so every one reaches the database. **Negative caching** stores "not found" with a short TTL (say 60 s). A **Bloom filter** of all valid ids, checked before the cache, rejects ids that certainly do not exist, at a small memory cost and with a small false-positive rate ([[d5-bloom-filter]]).

| Problem | Symptom | Fixes | Cost of the fix |
|---|---|---|---|
| Poor eviction | Hit ratio drops after batch jobs | LFU or scan-resistant policy; separate cache for batch traffic | Measurement and tuning |
| Hot key | One shard at 100% CPU, others idle | L1 cache, key copies, replica reads | Extra staleness, write amplification |
| Hot counter | One shard saturated by writes | Sharded counters, batched increments | Reads sum N values; slight lag |
| Stampede | Database spike when a popular key expires | Single-flight, locks or leases, stale-while-revalidate, early expiry | Waiting or staleness |
| Avalanche | Many keys expire together | TTL jitter, warming, gradual rollout | Less predictable expiry |
| Penetration | Steady misses for absent keys | Negative caching, Bloom filter | Short-lived false "not found" after creation |

```quiz
Q: A product page key is read 300,000 times per second during a flash sale. The cache cluster has 20 shards, each handling about 100,000 operations per second, and the application runs on 400 pods. Which change most directly fixes the overload?
- [ ] Add 20 more shards, doubling cluster capacity
- [ ] Switch the eviction policy from LRU to LFU
- [x] Cache the key in each pod's memory for about 1 second, so the cluster sees at most about 400 reads per second for it
- [ ] Shorten the key's TTL so it is refreshed more often
> All reads of one key go to one shard, so adding shards does not help it; eviction policy does not change where reads go; a shorter TTL only adds misses. A one-second L1 cache bounds reads of that key to roughly one per pod per second, at the cost of up to a second of extra staleness, which a product page tolerates. Key copies across shards (`product:7#0..#3`) or replica reads are alternatives when local caching is not possible.
```

## Consistency and node failure {#d10-cache-consistency-failure}

A cache holds *copies*, and copies can disagree with the original. **Cache consistency** is about how stale a cached value can be relative to the database, and how to keep that bound small. **Node failure** is about what the cache and its clients do when a cache node, a shard or the whole cluster goes away. The two are linked: most staleness bugs appear around failures, races and lost invalidations, and most failure plans succeed or fail on whether the database survives the sudden rise in misses.

### What "consistent" can mean for a cache

A cache in front of a database cannot be strongly consistent with it without making writes wait for the cache (and handle its failures) in the same transaction, which defeats much of the point. Practical designs promise **bounded staleness**: a read may return a value that was correct recently, and the bound is the shorter of the invalidation delay (milliseconds to seconds) and the TTL (the backstop if an invalidation is lost). The right bound depends on the data: a like count can be a minute old; a price shown at checkout or a permission check should come from the database or carry a version that is checked.

### The cache-aside race

The standard pattern is **cache-aside**: read from cache; on a miss, read the database and fill the cache; on a write, update the database and then **delete** the cache key (deleting is preferred over updating, because two concurrent updates could write the cache in the opposite order from the database). Even this has a race, with two requests interleaved:

```js title="cache-aside-race.js"
// The classic cache-aside race, replayed step by step. Reader R misses, reads the old row,
// and stalls; writer W updates the row and deletes the cache key; then R writes its old
// value into the cache. Fix: store a version with the value and refuse older versions.
function run(useVersions) {
  const db = { 'price:7': { value: 100, version: 1 } };
  const cache = new Map();
  const log = (s) => console.log('  ' + s);

  const setIfNewer = (key, entry) => {
    const cur = cache.get(key);
    if (useVersions && cur && cur.version >= entry.version) return false;
    cache.set(key, entry);
    return true;
  };
  const tombstone = (key, version) =>                 // remember the version deleted at
    useVersions ? cache.set(key, { value: null, version }) : cache.delete(key);

  log(`R: cache miss on price:7`);
  const stale = { ...db['price:7'] };
  log(`R: reads DB -> ${stale.value} (v${stale.version}), then pauses`);
  db['price:7'] = { value: 80, version: 2 };
  log(`W: updates DB -> 80 (v2)`);
  tombstone('price:7', 2);
  log(`W: invalidates cache`);
  const ok = setIfNewer('price:7', stale);
  log(`R: resumes, sets cache to ${stale.value} (v${stale.version}) -> ${ok ? 'stored' : 'refused'}`);
  const hit = cache.get('price:7');
  const shown = hit && hit.value !== null ? hit.value : `${db['price:7'].value} (miss, from DB)`;
  log(`next reader sees ${shown}; DB has ${db['price:7'].value}`);
}
console.log('plain cache-aside:'); run(false);
console.log('versioned sets:'); run(true);
```

```output
plain cache-aside:
  R: cache miss on price:7
  R: reads DB -> 100 (v1), then pauses
  W: updates DB -> 80 (v2)
  W: invalidates cache
  R: resumes, sets cache to 100 (v1) -> stored
  next reader sees 100; DB has 80
versioned sets:
  R: cache miss on price:7
  R: reads DB -> 100 (v1), then pauses
  W: updates DB -> 80 (v2)
  W: invalidates cache
  R: resumes, sets cache to 100 (v1) -> refused
  next reader sees 80 (miss, from DB); DB has 80
```

In the plain version, the reader's stale write lands *after* the invalidation, so the cache holds 100 until the TTL expires, possibly minutes, while the database says 80. The window is narrow (the reader must stall between its database read and its cache write, exactly across a write), but at a million reads a second narrow windows happen daily. In the versioned version, the invalidation leaves a small **tombstone** recording that version 2 exists, and the reader's set of version 1 is refused; the next reader misses and loads 80. The version can be a row version column, an update timestamp from the database, or the database's log position. Tombstones need a short TTL of their own.

Other fixes for the same race:

- **Leases** (Facebook's Memcache): a miss returns a lease token; the later `SET` succeeds only if the token is still valid, and a `DELETE` in between invalidates it. Same effect as versions, without needing a version in the data.
- **Delayed second delete**: delete on write, then delete again a second or so later, catching most racing fills. Cheap, but probabilistic.
- **Short TTLs** as the backstop that bounds every failure of the above.

### Write-through and write-back

**Write-through** writes the cache and the database together on every write. It keeps hot data fresh in the cache, but it does not by itself give strong consistency: if the database write succeeds and the cache write fails (or the reverse), or two writers interleave, the two disagree. It is best treated as an optimisation for read-after-write freshness, still paired with TTLs and invalidation. **Write-back** acknowledges writes once they are in the cache and writes to the database later in batches. It absorbs huge write rates (counters, view counts) at the price of losing the unflushed writes if a cache node dies, so it fits only data where that loss is acceptable or where the cache is replicated and persisted ([[d5-write-back-cache]], [[d7-cache-consistency]]).

### Invalidation that does not get lost

If invalidation lives in application code ("after updating the user, delete `user:42`"), every new write path must remember it, and a crash between the database commit and the delete leaves stale data until the TTL. Driving invalidation from the database's **change stream** fixes both: every committed change, from any writer, appears in the log; an invalidator consumes it and deletes the affected keys, retrying until it succeeds, and the log position it has processed is its checkpoint. Facebook's design did this with a daemon reading MySQL's commit log and broadcasting deletes. Mapping a row to keys is the hard part when values are derived (a feed page includes 20 posts): either keep the derived entries short-lived, or index which derived keys depend on which rows.

**Multiple regions** multiply the problem. Each region has its own cache; a write in one region must invalidate caches in all. The invalidator in each region consumes its local database replica's change stream, which already arrives in order after replication, so each region's cache is invalidated after its own database copy has the new value. Invalidating a remote cache *before* that region's replica has caught up would let a reader refill the cache with the old value from the lagging replica.

### When a node fails

```mermaid title="A shard primary fails in Redis Cluster"
sequenceDiagram
  participant C as Client
  participant P as Shard 2 primary
  participant R as Shard 2 replica
  participant O as Other primaries
  C->>P: GET post:991
  Note over P: machine dies
  C-xP: timeout after 50 ms, treated as miss
  O->>O: no pings from P for node timeout, majority marks it failed
  R->>O: request votes to replace P
  O-->>R: majority votes granted
  R->>R: promotes itself, takes shard 2 slots
  C->>R: GET post:991 after MOVED or topology refresh
```

What to notice: between the crash and the promotion (the configured node timeout plus an election, typically a few seconds to tens of seconds), the shard's slots are unavailable. Clients must not hang on it: a short timeout turns each request into a miss, which goes to the database, so the database absorbs 1/16 of the cache's hit traffic for that window. With 16 shards and 950,000 hits per second, that is about 60,000 extra queries per second for several seconds, which the database must survive, or the clients must shed it.

Writes the primary acknowledged but had not yet replicated are lost on promotion, because replication is asynchronous. For cached values that only means a few extra misses. For an invalidation (`DEL`) it means the replica still holds the old value: a lost delete becomes stale data until the TTL. Two defences: invalidations are retried from the change stream's checkpoint after a failover (re-deleting is harmless), and TTLs bound the rest. Redis's `WAIT` command makes a client wait until a write has reached a number of replicas; it narrows the window but, as the Redis documentation itself notes, does not make Redis strongly consistent.

**Split brain**: if a primary is cut off from the majority but still reachable by some clients, it may keep accepting writes until its own node timeout tells it to stop, while a replica elsewhere has been promoted. Writes to the old primary during that window are lost when it rejoins as a replica. For a cache, the fix is again that nothing in the cache is the only copy.

### When the whole cache fails

A cache cluster outage, a mistaken `FLUSHALL`, or a deploy that changes every key's format sends 100% of reads to the database. At 1 million reads per second against a database sized for 50,000 misses, the database falls over, and then everything does. Plan for it explicitly:

- **Circuit breaker and load shedding** in the client: if the cache is down, serve only the most important reads from the database, at a rate it can take, and fail or degrade the rest ([[d7-circuit-breakers]], [[d7-load-shedding]]).
- **Warm before switching**: a new or emptied cluster is filled from logs of recent keys or by shadow traffic before it takes full load; key-format changes go out as new key versions (`user:v4:42`) rolled out gradually.
- **Gutter or fallback pool**: a small standby cache that takes over a failed node's keys with short TTLs, so misses are absorbed there rather than at the database.
- **Persistence where restart time matters**: Redis can write snapshots (RDB) or an append-only file (AOF) so that a restarted node comes back warm. Persistence costs disk I/O and, for snapshots, memory for copy-on-write during the fork; many pure caches skip it and rely on replicas.

| Approach | Staleness bound | Write latency | Complexity | Failure behaviour | Choose this when |
|---|---|---|---|---|---|
| TTL only | TTL | None added | Lowest | Self-healing | Data that tolerates minutes of staleness |
| Cache-aside + delete on write | Invalidation delay, TTL on race or lost delete | Small | Low | Lost deletes stale until TTL | Default for most data |
| Plus versions or leases | Invalidation delay | Small | Moderate | Racing stale fills refused | Prices, inventory, anything users act on |
| Change-stream invalidation | Log lag (sub-second) | None in request path | Moderate; needs CDC | Replays after failures | Many writers, multiple regions |
| Write-through | Near zero for successful writes | Higher | Moderate | Partial failures still diverge | Read-after-write freshness on hot data |
| Write-back | N/A (cache is ahead of DB) | Lowest | High | Unflushed writes lost | Counters and metrics where loss is acceptable |
| Read from database, no cache | None | None | None | Database load | Permission checks, payments, anything that must be current |

```quiz
Q: After a Redis primary fails over, users report seeing a product's old price for several minutes. The application deletes the cache key after every price update, and TTLs are 10 minutes. What is the most likely explanation and fix?
- [ ] The replica's clock was wrong; synchronise clocks
- [x] The delete reached the old primary but not the replica before failover, because replication is asynchronous; replay invalidations from the database change stream's checkpoint after failover and keep TTLs as the bound
- [ ] LRU evicted the new price; switch to LFU
- [ ] Hash slots moved during failover, so the key is now on a different shard
> Asynchronous replication can lose the last acknowledged writes, and a lost DEL leaves the old value on the promoted replica until its TTL expires. Driving invalidations from a durable change stream lets the invalidator re-send recent deletes after a failover; re-deleting is harmless. Eviction removes values rather than restoring old ones, failover keeps the same slots on the promoted replica, and clocks do not affect what value is stored.
```

## Scaling and bottlenecks

| Bottleneck | Symptom | Fix |
|---|---|---|
| Per-node throughput | Primary CPU near 100% (command execution in Redis is single-threaded) | More shards; pipelining and `MGET` to cut round trips; Redis 6+ I/O threads for network work |
| Hot key or hot shard | One shard saturated, others idle | L1, key copies, replica reads, better hash tags |
| Large values | Latency spikes for all keys on a node | Keep values small (compress, split); a 5 MB value blocks a single-threaded server while it is sent |
| Connection count | Thousands of pods × shards × connections | Connection pooling, a proxy tier, or fewer, larger pods |
| Cross-slot operations | `CROSSSLOT` errors, or client-side fan-out | Hash tags for keys used together; avoid multi-key transactions across entities |
| Memory fragmentation | Resident memory far above data size | Allocator tuning, active defragmentation, restarts via failover |
| Database on misses | Database CPU tracks cache incidents | Raise hit ratio, coalesce misses, shed load when the cache is down |

## Failure walkthroughs

### One shard primary dies at peak

1. Shard 2's primary in zone a loses power. Clients' requests to it time out after 50 ms; the client treats timeouts as misses and opens a per-shard circuit breaker after a burst of failures, so later requests skip the dead node immediately.
2. Those misses, about 60,000 per second, go to the database through single-flight, which collapses duplicates of hot keys; the database, sized with headroom for this, slows but holds.
3. After the node timeout, the other primaries agree shard 2's primary has failed; its replica in zone b wins the election and takes over the slots.
4. Clients get `MOVED` or refresh their topology and route to the new primary, whose data is warm (it was replicating), so the hit ratio recovers immediately.
5. The invalidator replays the last few seconds of the change stream so any deletes lost in the failover are reapplied. A new replica is created for shard 2 and synchronises from the new primary.

### A whole availability zone fails

Half of the primaries and half of the replicas are in the lost zone. Because every primary's replica is in the other zone, each affected shard promotes its replica; no shard is lost. The cluster now has no replicas for those shards and half the machines, so capacity is the question: it was sized so that one zone can carry peak load, or L1 caches and load shedding carry the difference until replacements arrive.

### Someone runs `FLUSHALL` in production

1. Every key is gone; the hit ratio falls to near zero, and the database sees close to 1 million reads per second.
2. The client's database-protection limiter caps database reads at what it can serve; requests over the cap get degraded responses (cached-at-the-edge pages, partial feeds, "try again").
3. Hot keys refill first, because they are requested most, so the hit ratio rises quickly; single-flight stops each hot key from being loaded thousands of times.
4. Afterwards, dangerous commands are renamed or blocked through access-control lists, and the incident review adds a runbook for warming.

### The invalidator falls behind

The change-stream consumer stalls for 10 minutes. No deletes are sent; staleness grows up to the TTL for changed keys. Monitoring on consumer lag (log position processed versus latest) pages before users notice. Once restarted, it catches up from its checkpoint; deletes are idempotent, so replaying is safe.

## Trade-offs and alternatives

| Choice | Option A | Option B | Guidance |
|---|---|---|---|
| Engine | Redis (rich types, replication, cluster) | Memcached (simple, multi-threaded, no replication) | Redis when you need data structures, replication or atomic operations; Memcached for very large, simple, client-sharded caches |
| Routing | Cluster-aware clients | Proxy tier | Clients for lowest latency; proxies for many languages, connection pooling, central control |
| Local tier | No L1 | L1 with short TTL | Add L1 for hot keys once a hot shard appears; accept a second of extra staleness |
| Invalidation | In application code | From the change stream | Change stream as soon as more than one writer exists |
| Persistence | None (pure cache) | Snapshots or append-only file | Only if warm restarts matter more than write overhead |
| Replica reads | Primary only | Replicas too | Replicas for read scale on hot shards where slight staleness is fine |
| Build or buy | Self-managed | Managed (cloud Redis or Valkey services, Memcached services) | Managed for most teams; self-managed for cost or control at very large scale |

Alternatives to a distributed cache are worth naming. **Database read replicas** scale reads without a consistency model change beyond replication lag, but are much slower per read. A **CDN** caches whole HTTP responses at the edge for public content ([[d5-cdn]]). An **in-process cache only** is fastest and simplest for small, rarely changing data such as configuration. **Embedded data grids** such as Hazelcast run the cache inside application processes, sharded across them.

## In real systems

Redis is the most widely used distributed cache; in 2024 it changed its licence, and the Linux Foundation's Valkey fork (from Redis 7.2) is now offered by several cloud providers as their managed cache engine. Memcached remains common at very large scale; Facebook's 2013 paper "Scaling Memcache at Facebook" describes leases against stale sets and stampedes, gutter pools for failed servers, mcrouter for routing, and invalidation driven by the database's commit log, and is the best-known account of running a cache tier for a huge read-heavy product. Twitter (now X) has described running large Redis and Memcached fleets behind proxies. Most companies' caches look like the design here at smaller scale: a managed Redis or Valkey cluster with cache-aside, TTLs with jitter, and, as they grow, an L1 tier and change-stream invalidation.

## Common mistakes

- **No TTL.** Entries for deleted or changed data live forever, and the cache grows until it evicts at random. Fix: a TTL on every key, with jitter.
- **Updating the cache on write instead of deleting.** Two concurrent writers can leave the older value in the cache. Fix: delete on write; use versions where the race matters.
- **Treating the cache as the source of truth.** A failover or flush loses data. Fix: the database is the truth; the cache can always be rebuilt.
- **No plan for a cold or failed cache.** The database is sized for misses and collapses on a full miss storm. Fix: circuit breakers, load shedding, warming, gradual key-version rollouts.
- **Ignoring hot keys.** Adding shards does nothing for one key. Fix: detection, L1, key copies, replica reads.
- **Long client timeouts.** A dead cache node makes every request wait seconds. Fix: timeouts of tens of milliseconds, treating timeouts as misses.
- **Default `noeviction` in Redis.** When memory fills, writes fail instead of evicting. Fix: set `maxmemory` and an eviction policy explicitly.
- **Caching data that must be current** (permissions, balances at payment time). Fix: read those from the database, or verify a version on use.

## Interview perspective

### A 45-minute walkthrough

| Time | Phase | What to say and draw |
|---|---|---|
| 0-5 min | Clarify | What is cached, read and write rates, value sizes, staleness tolerance per data type, single or multi-region, build the cache or use one |
| 5-10 min | Requirements and estimates | 200M keys × 570 B with fragmentation and headroom ≈ 195 GB; 1M reads/s needs ~10 primaries at 100k each, so throughput decides; 95% hits means 50k/s to the database |
| 10-15 min | API and data model | GET/SET with TTL, SET NX, INCR, versioned set; lazy and active expiry; slot table |
| 15-22 min | High-level design | Cluster-aware clients, sharded primaries with cross-zone replicas, L1, change-stream invalidator; walk a read, a miss and a write |
| 22-35 min | Deep dives | Partitioning (modulo vs ring vs slots, MOVED/ASK, online migration); eviction, hot keys and stampedes; consistency (cache-aside race, versions or leases, change-stream invalidation) |
| 35-42 min | Failures and scale | Primary failover and lost deletes, zone loss, FLUSHALL, invalidator lag, cold start |
| 42-45 min | Wrap up | Redis vs Memcached, metrics (hit ratio, p99, evictions, hot keys, invalidation lag), evolution |

### Questions and follow-ups

- **"How do keys map to nodes, and what happens when you add one?"** Compare modulo, consistent hashing and slots with the share of keys moved; explain migration and redirects.
- **"What happens when a node dies?"** Timeouts as misses, failover by replica promotion, lost async writes, database headroom.
- **"How do you handle a hot key?"** Detection, L1, key copies, replica reads; for writes, sharded counters.
- **"How do you stop a stampede?"** Single-flight, locks or leases, stale-while-revalidate, early expiry, TTL jitter.
- **"How stale can data be?"** Bounded by invalidation delay and TTL; explain the cache-aside race and versions or leases.
- **"Redis or Memcached?"** Data types, replication and persistence versus simplicity and multi-threading.
- **"Multi-region?"** Per-region caches, invalidation from each region's own replicated change stream.

**Strong signals:** sizing by throughput as well as memory, connecting hit ratio to database load, the cache-aside race and a real fix, a plan for full cache loss, and naming hot keys as unsolved by more shards. **Mistakes that cost candidates:** modulo hashing without discussing resizing, no TTLs, write-through presented as strong consistency, and treating the cache as durable.

```quiz
Q: An interviewer asks: "Your cache cluster is completely unavailable for 5 minutes at peak. What happens?" Which answer is strongest?
- [ ] Nothing serious, because the database holds all the data
- [ ] The application waits for the cache to come back, so no extra load reaches the database
- [x] Every read becomes a miss, multiplying database load by the inverse of the miss ratio (20× at 95% hits); clients must time out fast, cap database reads with a breaker and shed or degrade the rest, then warm the cache gradually on recovery
- [ ] Replicas in the same cluster take over automatically, so users see no change
> At 95% hits, the database normally sees 5% of reads; with no cache it sees 100%, twenty times more, which it was not sized for. The strong answer quantifies that and names the protections: short timeouts, a limiter in front of the database, load shedding and degraded responses, then controlled warming. Waiting on the cache blocks every request; replicas are part of the cluster that is down.
```

## Practice

### Easy: choose TTLs and invalidation

For each cached item, choose a TTL, an invalidation approach and whether versioning is needed: (a) a user's public profile (name, avatar); (b) a product's price on its product page; (c) the "trending now" list, recomputed every minute; (d) whether a user is an administrator.

> [!HINT] Hint
> Ask how much harm one minute of staleness does, how often it changes, and who writes it.

**Solution.** (a) TTL of about an hour with jitter; delete on profile update via the change stream; no versioning needed, since briefly stale names are harmless. (b) TTL of minutes; change-stream invalidation; versioned sets or leases, because a stale price shown after a change confuses customers; the checkout must re-read the price from the database anyway. (c) Written by the job that computes it, with a TTL slightly above the refresh interval (say 90 s) and stale-while-revalidate, so it is never missing; no invalidation needed. (d) Do not cache in a shared cache, or cache for seconds at most and re-check against the database for privileged actions; revoking admin rights must take effect immediately.

### Medium: size a cluster

A session store holds 50 million sessions of 2 KB each, with 80 bytes of per-key overhead. Reads are 300,000 per second and writes 30,000 per second. Nodes have 32 GB of RAM, of which you allow 70% for data after 20% fragmentation; one primary handles 80,000 operations per second. Each primary has one replica. (1) How much memory do the data and overhead need? (2) How many primaries are needed for memory and for throughput? (3) How many nodes in total?

> [!HINT] Hint
> Compute memory with fragmentation first, then compare the memory-based and throughput-based primary counts and take the larger.

**Solution.**

1. 50M × (2,048 + 80) B ≈ 106 GB; with 20% fragmentation ≈ 128 GB.
2. Usable per node: 32 × 0.7 = 22.4 GB, so 128 / 22.4 ≈ 5.7, six primaries for memory. Throughput: 330,000 / 80,000 ≈ 4.1, five primaries. Memory decides here (large values), so **6 primaries**, and 8 is a reasonable choice for headroom and a power-of-two slot split.
3. With one replica each: 12 nodes for 6 primaries, 16 for 8. Note that sessions are data users notice losing (a logout), so this store wants replicas in another zone and perhaps persistence, unlike a pure cache.

### Hard: a cache for a flash sale

A flash sale starts at 12:00 for 1,000 products. At 12:00:00, 2 million users load product pages within 10 seconds, and each page reads the product (`product:{id}`) and its remaining stock (`stock:{id}`). Stock changes with every purchase (up to 5,000 per second for the top product). The cache cluster has 32 shards at 100,000 operations per second each; the database can serve 20,000 reads per second. Design the caching so pages load, the database survives, and displayed stock is reasonably current.

> [!HINT] Hint
> Separate the two keys: one is read-hot and almost never changes during the sale, the other is read-hot and write-hot. Think about what happens at 12:00:00 if the caches are empty.

**Solution.**

1. **Load.** 2 million page loads in 10 s = 200,000 per second, two reads each = 400,000 cache reads per second, concentrated on a few products. The top product might get a quarter: 100,000 reads per second for each of its two keys, on one shard each, which saturates them.
2. **Warm before 12:00.** Load all 1,000 product entries and stock values before the sale with TTLs well past the sale window plus jitter; never let 12:00 start cold. A cold start would send up to 400,000 reads per second to a database that takes 20,000.
3. **Product details.** Immutable during the sale. Cache in each application pod's L1 for 30 to 60 seconds (pods load them once); the cluster then sees a few reads per pod per minute. Hot-key copies (`product:{id}#0..#7`) as a second layer.
4. **Stock.** The authoritative count lives in the database (or in a dedicated inventory service, [[d10-ticket-flash-sale]]). For display, a stock-publisher updates `stock:{id}` in the cache about every 500 ms from the inventory service, rather than on every purchase, and pages read it from L1 with a 1-second TTL. Displayed stock is then at most about 1.5 s old, the cache sees one write per product per 500 ms, and the database sees none of the page reads. Purchases check real inventory, so a stale display never oversells.
5. **Stampede protection.** Single-flight in every pod and stale-while-revalidate for both keys, so an expiry never causes a burst; TTL jitter so the warmed keys do not expire together.
6. **Failure plan.** If a shard holding a top product fails, L1 copies carry reads for their TTL while the replica is promoted; a database limiter at 15,000 reads per second and a degraded page ("stock updating") cover the rest.
7. **Measure.** Per-key request rates (hot-key detection), L1 hit ratio, stock-publisher lag, database reads per second, and shard CPU, on a dashboard watched during the sale.

## Quick revision {#quick-revision}

- A distributed cache shards an in-memory key-value store across nodes for capacity, throughput and availability. The database is the source of truth; the cache can lose anything.
- Estimates: memory = keys × (value + per-key overhead) × fragmentation, plus headroom; node count is often set by throughput, not memory; database load = reads × miss ratio, so hit ratio sizes the database.
- Modulo hashing moves about (1 − 1/N) of keys on resize; consistent hashing with virtual nodes and hash slots move about 1/N.
- Redis Cluster: 16,384 slots, `CRC16(key) mod 16384`, hash tags `{...}` for multi-key operations, `MOVED` and `ASK` redirects, slot-by-slot migration.
- Replication is asynchronous: failover can lose acknowledged writes, including deletes. Place replicas in other zones; replica reads add capacity with staleness.
- Eviction: LRU (scan-sensitive), LFU (scan-resistant, needs decay), TTL, random; Redis default is `noeviction` and uses sampled approximations. Expiry is lazy plus active sampling.
- Hot keys: one key on one shard; fix with L1 caches, key copies, replica reads; hot counters with sharded counters or batching.
- Stampede: single-flight, distributed lock or lease, stale-while-revalidate, probabilistic early expiry, TTL jitter. Penetration: negative caching and Bloom filters.
- Cache-aside: read, miss, load, fill; on write, update DB then delete. The race (stale fill after delete) is fixed with versions, tombstones or leases; TTL bounds everything.
- Invalidation from the database change stream covers every writer and replays after failures; in multiple regions, invalidate from each region's own replica stream.
- Whole-cache failure: fast timeouts, circuit breaker, database limiter, load shedding, warming, key versioning.

## Key takeaways {#key-takeaways}

- A distributed cache is sized by working-set memory and by throughput, and its hit ratio decides how big the database behind it must be.
- Use a partitioning scheme that moves only about 1/N of keys when nodes change, and let clients route directly with redirects for topology changes.
- Adding shards never fixes a hot key; local caches, key copies and replica reads do.
- Stampedes and mass expiry turn one miss into thousands; coalesce misses, serve stale while refreshing, and jitter TTLs.
- Cache-aside has a real race; versions or leases close it, change-stream invalidation makes deletes reliable, and TTLs bound whatever is left.
- Plan for the cache to vanish: fast timeouts, a limiter in front of the database, graceful degradation and controlled warming.
