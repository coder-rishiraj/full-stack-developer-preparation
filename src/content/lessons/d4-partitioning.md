---
summary: Partitioning (sharding) splits one dataset across many machines so storage, writes and reads can grow past what a single machine can hold or serve. This lesson teaches how keys are mapped to partitions (by range, by hash, by lookup), how to choose a partition key, how to handle hot keys and skew, how to add machines and move data while the system stays online, how consistent hashing and virtual nodes keep movement small and load even, and what queries, joins and transactions cost once data spans shards.
difficulty: intermediate
minutes: 110
objectives:
  - Compare range, hash, compound and directory partitioning on load balance, range queries and resharding cost, and pick one for a given access pattern
  - Choose a partition key for a workload by checking cardinality, frequency, query locality and monotonicity, and estimate how many shards it needs
  - Diagnose hot keys and skew and apply the right fix (salting, caching, splitting, isolating) with its read and write cost
  - Plan an online resharding with dual writes or change capture, a versioned backfill, verification and cutover
  - Explain consistent hashing, virtual nodes and bounded loads, and calculate how many keys move when nodes join or leave
  - Design around cross-shard queries, joins and transactions using co-location, scatter-gather, global indexes, sagas or two-phase commit
---

## Introduction

Every machine has limits. A database server has a fixed amount of disk, memory and CPU, and a fixed number of writes it can push to disk per second. Replication ([[d4-replication]]) helps with some of this: extra copies serve more reads and survive failures. But every replica holds *all* of the data and must apply *every* write. If your data is 40 TB and the largest sensible machine holds 8 TB, or your application makes 200,000 writes per second and one machine sustains 20,000, more copies of the same data do not help. You have to split the data itself.

**Partitioning** is splitting one logical dataset into pieces, called **partitions**, and storing different pieces on different machines, so that each machine holds and serves only part of the data. When the pieces are spread across separate database servers, the technique is usually called **sharding**, and each piece a **shard**. The two words are used interchangeably in system design; this lesson uses both. Other systems have their own names for the same idea: a *region* in HBase, a *tablet* in Bigtable and Spanner, a *range* in CockroachDB, a *vBucket* in Couchbase, a *chunk* or *range* in MongoDB, a *hash slot* in Redis Cluster.

Splitting is easy to describe and hard to do well, because every later decision depends on one choice: **which piece does a given record belong to?** Get it right and almost every request touches one shard, load spreads evenly, and you can add machines as you grow. Get it wrong and one shard melts while the others idle, simple queries have to ask every shard, and adding a machine means moving most of your data. This lesson works through that choice and its consequences, with simulations you can run to see key movement, hot shards, migration bugs and tail latency for yourself.

## Before you start

- **Replication** — leaders, followers, quorums and failover. Each shard is normally replicated too. See [[d4-replication]].
- **Hashing** — a hash function turns any key into a fixed-size number that looks random, and the same key always gives the same number. See [[a2-hashing]].
- **Scaling vocabulary** — vertical versus horizontal scaling and why stateless tiers scale easily while data tiers do not. See [[d4-horizontal-vs-vertical]] and [[d4-stateless-vs-stateful]].
- **Latency percentiles** — p50, p99 and why the slowest of many parallel calls dominates. See [[d4-latency-percentiles]].
- **Estimation basics** — turning users into requests per second and bytes. See [[d8-qps]] and [[d8-storage]].

## The intuition: one library, many buildings

Picture a city library that has outgrown its building. The council buys four more buildings and must decide which books go where.

One option is to split by title: A to E in building 1, F to K in building 2, and so on. A reader looking for every book whose title starts with "Gar" goes to one building, which is convenient. But if a publisher releases a hundred new books all titled "The ...", building 4 receives all of them, and if a hit book makes everyone ask for titles starting with "H", building 2 has a queue round the block. That is **range partitioning**.

Another option is to give every book a code computed from its title by a fixed scrambling rule, and send it to the building the code points to. New books land evenly across buildings, whatever their titles. But "every book starting with Gar" is now scattered across all five buildings, so that search means visiting each one. That is **hash partitioning**.

Whichever rule you choose, three practical problems follow. Readers need to know which building to visit (**routing**). Some books are so popular that one building's desk is overwhelmed whatever rule you use (**hot keys**). And when a sixth building opens, some books must move, ideally as few as possible and without closing the library (**rebalancing**). The analogy stops working in one place: a library book exists once, but a shard in a real system usually has two or three replicas, so "one building" is really one *group* of identical buildings.

## Why partition, and what it costs

Partition when one machine, even with replicas, cannot keep up. In practice that is one of four triggers:

1. **Data size.** The dataset, plus indexes and headroom, no longer fits comfortably on one machine. "Comfortably" matters: a 10 TB PostgreSQL database may fit on a large disk, but a full restore from backup or building a new replica takes many hours, and vacuum and index builds slow down. Many teams treat a few terabytes per node as a practical ceiling for operations, well before the hardware ceiling.
2. **Write throughput.** Replicas do not add write capacity, because every replica applies every write. Splitting the data gives each shard its own share of the writes.
3. **Read throughput on a working set that does not fit in memory.** Replicas multiply read capacity, but each replica caches the same hot data. Shards each cache a different slice, so total useful memory grows with the number of shards.
4. **Isolation.** A noisy tenant, a regulatory requirement to keep European data in Europe, or a desire to limit the blast radius of a failure to a fraction of users.

The costs are real and permanent:

- **Queries that do not include the partition key must ask every shard** and merge the results.
- **Joins and transactions across shards** lose the database's built-in guarantees, or become slower and more complex protocols.
- **Uniqueness and ordering are per shard.** An auto-increment column on each shard produces duplicate ids across shards; a global unique constraint on email needs a separate design.
- **Operations multiply.** Schema migrations, backups, upgrades and monitoring now happen on every shard, and a resharding is a long, risky project.

> [!IMPORTANT] Partitioning and replication solve different problems and are used together
> Replication puts the *same* data on several machines; partitioning puts *different* data on different machines. A typical production layout has, say, 16 shards, each a leader with two followers in different zones: 48 database processes. Each machine may also host replicas of several shards, so that load spreads when one machine fails. Do not confuse the two in an interview: "add read replicas" does not fix a write ceiling, and "add shards" does not by itself survive a machine failure.

A useful rule before reaching for sharding: exhaust the cheaper options first. Vertical scaling, read replicas, caching, archiving cold data, and splitting unrelated tables into separate databases (**functional partitioning**, where the orders database and the users database live on different servers) are all simpler. Single-node table partitioning, such as PostgreSQL's declarative partitioning ([[c7-partitioning]]), splits a table into pieces on *one* server for easier maintenance and partition pruning; it does not add machines, but it is often the first step.

## The three questions every partitioned system answers

Every sharded design, from a hand-written router in front of eight MySQL servers to DynamoDB, answers the same three questions.

**Placement: which partition does a key belong to?** The function from key to partition: a range table, a hash, or a lookup directory. The next sections compare them.

**Routing: how does a request find the right machine?** There are three common shapes, shown below.

```mermaid title="Three ways to route a request to its shard"
flowchart LR
  subgraph A ["1. Routing tier"]
    C1[Client] --> R["Router (knows the shard map)"]
    R --> S1[(Shard 1)]
    R --> S2[(Shard 2)]
  end
  subgraph B ["2. Any node forwards"]
    C2[Client] --> N1["Node X"]
    N1 -->|"not mine: forward"| N2["Node Y"]
  end
  subgraph D ["3. Partition-aware client"]
    C3["Client with cached map"] --> T1[(Shard 3)]
  end
  M[("Shard map in etcd / ZooKeeper / config DB")] -.-> R
  M -.-> C3
```

What to notice: in every shape *someone* holds the **shard map** (which key ranges or hash ranges live where), and that map must be kept up to date as shards move. In shape 1, a routing tier holds it: Vitess's VTGate, MongoDB's `mongos` (which reads the map from config servers), or a proxy you build. In shape 2, every node knows the map and forwards or redirects requests it does not own: Cassandra nodes learn the token ring by gossip ([[d4-gossip]]), and any node can coordinate a request. In shape 3, the client library caches the map and goes straight to the owner, with a redirect when the map is stale: Redis Cluster replies `MOVED` with the correct node, and smart clients update their slot table. The map itself is small, changes rarely and must be correct, so it is typically stored in a consensus-backed store such as etcd or ZooKeeper ([[d4-consensus]]) or a replicated config database.

**Rebalancing: what happens when nodes are added, removed or overloaded?** Some data must move. A good scheme moves as little as possible, spreads the new load evenly, and keeps serving reads and writes during the move. The resharding and consistent hashing sections answer this.

## Range vs hash partitioning {#d4-range-hash-partitioning}

The placement function decides which partition a key belongs to. There are two basic families, and most real systems use one or a blend of both.

### Range partitioning

**Range partitioning** assigns each partition a contiguous range of keys, like volumes of an encyclopedia: keys from `a` up to `f` in partition 1, `f` up to `m` in partition 2, and so on. Because keys are kept in sorted order within and across partitions, **range scans are cheap**: "all orders with id between 1,200,000 and 1,201,000" or "all events for sensor 42 between 10:00 and 11:00" reads one partition, or a few adjacent ones, sequentially.

The boundaries do not have to be evenly spaced. Real data is not uniform (many more surnames start with S than with X), so boundaries are chosen to split the *data* evenly, either by an administrator or, more usefully, automatically: when a partition grows past a size limit, the system splits it in two at its median key. HBase regions, Bigtable and Spanner tablets, CockroachDB ranges and MongoDB ranged sharding all work this way.

The weakness is **write hot spots on ordered keys**. If the key increases over time (an auto-increment id, a timestamp, a time-ordered identifier), every new write has a key larger than all existing keys, so every new write goes to the *last* partition. The other partitions only serve reads of older data. Splitting the last partition does not help for long, because the new upper half immediately becomes the target of all writes again.

### Hash partitioning

**Hash partitioning** runs the key through a hash function and uses the hash to pick the partition. A good hash function spreads even very similar keys (`order:1000`, `order:1001`) across its whole output range, so writes and data spread evenly no matter how skewed the keys are. The hash only needs to be stable and well mixed; it does not need to be cryptographic. Cassandra uses Murmur3 by default, Redis Cluster uses CRC16, and MongoDB's hashed sharding uses its own hash of the field value. Do not use a language's built-in string hash if it can differ between processes or versions (Python randomises `str` hashes per process by default, and Java's `String.hashCode` clusters similar strings).

The price is that **ordering is destroyed**. Adjacent keys land on unrelated partitions, so a range scan must ask every partition and merge the results.

There are two ways to map a hash to a partition. The naive `hash(key) % N`, where N is the number of nodes, moves most keys when N changes, as the resharding section shows. Real systems instead hash into a large, fixed space and assign *ranges of hash values* to partitions: Cassandra assigns token ranges over a 64-bit space, and Redis Cluster maps every key to one of 16,384 slots and assigns slots to nodes.

### Hands-on: where do new writes land, and what does a range scan cost?

The simulation below gives orders increasing ids. Four shards already hold ids 1 to 4,000,000; with range partitioning each owns one million ids, with the last shard owning everything above 3,000,000. It then inserts the next 100,000 orders and counts where they land, and counts how many shards a scan of 1,001 consecutive ids must visit.

```js title="range-vs-hash.js"
// Orders get increasing ids. 4 shards hold ids 1..4,000,000 already.
// Range partitioning: shard i owns a contiguous id range; the last shard owns everything above.
// Hash partitioning: shard = hash(id) % 4. Where do the next 100,000 inserts go,
// and how many shards does "orders with id between 1,200,000 and 1,201,000" touch?
function hash(n) {                         // murmur3 finalizer on a 32-bit integer
  let h = n >>> 0;
  h ^= h >>> 16; h = Math.imul(h, 0x85ebca6b); h ^= h >>> 13;
  h = Math.imul(h, 0xc2b2ae35); h ^= h >>> 16;
  return h >>> 0;
}
const bounds = [1_000_000, 2_000_000, 3_000_000];   // shard 3 owns 3,000,001 and up
const rangeShard = id => { let s = 0; while (s < 3 && id > bounds[s]) s++; return s; };
const hashShard = id => hash(id) % 4;

function distribution(shardOf, from, to) {
  const c = [0, 0, 0, 0];
  for (let id = from; id <= to; id++) c[shardOf(id)]++;
  return c;
}
const fmt = c => c.map(x => String(x).padStart(6)).join(' ');
console.log('next 100,000 inserts (ids 4,000,001..4,100,000), per shard:');
console.log('  range:', fmt(distribution(rangeShard, 4_000_001, 4_100_000)));
console.log('  hash: ', fmt(distribution(hashShard, 4_000_001, 4_100_000)));
const touched = (shardOf) => new Set(
  Array.from({ length: 1001 }, (_, i) => shardOf(1_200_000 + i))).size;
console.log('range scan of 1,001 consecutive ids touches:');
console.log('  range:', touched(rangeShard), 'shard(s)');
console.log('  hash: ', touched(hashShard), 'shard(s)');
```

```output
next 100,000 inserts (ids 4,000,001..4,100,000), per shard:
  range:      0      0      0 100000
  hash:   25058  24917  25047  24978
range scan of 1,001 consecutive ids touches:
  range: 1 shard(s)
  hash:  4 shard(s)
```

The two schemes are mirror images. Range partitioning sends **every** new insert to shard 3, so the cluster's write capacity is that of one machine, but the scan reads one shard. Hash partitioning spreads inserts within a fraction of a percent of perfectly even, but the scan must ask all four shards. Neither is better in general; the access pattern decides.

### Getting both: compound keys

Many workloads want even spreading *across* entities and ordering *within* an entity: "spread users across shards, but keep each user's messages in time order". A **compound key** does this. The first part, the **partition key**, is hashed to choose the partition; the remaining parts, the **clustering** or **sort key**, order rows inside the partition.

Cassandra's primary key `PRIMARY KEY ((user_id), sent_at)` hashes `user_id` and stores each user's rows sorted by `sent_at`, so "the latest 50 messages for user 42" is one partition read in order. DynamoDB's partition key plus sort key is the same idea. The catch is that a range query must fix the partition key: "all messages sent between 10:00 and 11:00 by anyone" is still a scan of every partition.

### Directory and geographic partitioning

Two more placement schemes appear in practice:

- **Directory (lookup) partitioning** stores an explicit mapping from key, or key group, to shard in a lookup table. It is the most flexible scheme: a large tenant can be moved to its own shard by changing one row, and placement can follow any rule. The directory becomes a critical dependency on every request, so it is cached aggressively in routers and clients and stored in a replicated, consistent store. Multi-tenant software-as-a-service systems often use a directory at the tenant level.
- **Geographic partitioning** places data by region, for latency or data-residency law: European users' rows live on shards in Europe. It is really a directory or range scheme keyed by region, and queries spanning regions become cross-shard queries with high latency ([[d7-data-residency]]).

### Comparison

| Scheme | Load balance | Range scans | Adding capacity | Typical use | Choose this when... |
|---|---|---|---|---|---|
| Range | Good for random keys, **hot last partition for ordered keys** | One or a few partitions | Split a large partition; moves only that partition's data | Bigtable, HBase, Spanner, CockroachDB, MongoDB ranged sharding | You need ordered scans and keys are not monotonic, or you can prefix them |
| Hash (into fixed slots or token ranges) | Even for distinct keys | Every partition | Move whole slots or token ranges | Cassandra, DynamoDB, Redis Cluster, MongoDB hashed sharding | Access is by exact key and writes must spread |
| `hash % N` | Even | Every partition | **Moves about (N − 1)/N of all keys** | Small fixed clusters only | The number of shards never changes |
| Compound (hash + sort key) | Even across entities | Within one entity's partition | As hash | Per-user timelines, per-device time series | Queries are "this entity's items, in order" |
| Directory | Whatever placement you choose | Depends on placement | Change mapping rows, move that group | Multi-tenant SaaS, very uneven tenants | Groups vary hugely in size or need special placement |
| Geographic | Follows users per region | Within a region | Per region | Residency rules, regional latency | Law or latency ties data to a place |

```quiz
Q: A metrics service stores readings keyed by timestamp alone, in a range-partitioned store with automatic splitting. Writes are slow even though the cluster has 20 nodes. What is happening, and what is the usual fix?
- [ ] The partitions are too large; lower the split threshold so they split more often
- [x] Every new reading has the largest key so far, so all writes go to the last partition; prefix the key with the sensor id (or a hash of it) so writes spread while each sensor's readings stay ordered
- [ ] Range partitioning cannot spread writes at all; switch to hash partitioning of the timestamp
- [ ] The hash function is poor; use a cryptographic hash
> With a monotonic key, the newest range always receives every insert. Splitting faster only moves the hot spot to the new last partition. Prefixing with the sensor id spreads writes across as many partitions as there are active sensors, and a query for one sensor's time range is still a single ordered scan. Hashing the timestamp alone also spreads writes but makes every time-range query ask every partition, which is usually the main query for metrics.
```

## Choosing a shard key {#d4-shard-key-selection}

The **shard key** (or **partition key**) is the field, or combination of fields, whose value decides which shard a record lives on. It is the most consequential decision in a sharded design, because it is expensive to change later: changing it means moving almost every row. A good key makes the common requests touch exactly one shard and spreads data and load evenly; a bad one creates hot shards, forces scatter-gather queries on hot paths, or both.

### Four properties to check

**1. High cardinality.** The key must have many more distinct values than you will ever have shards. Sharding by `country` gives at most about 200 buckets, wildly uneven ones, and one shard per country at best. Sharding by `user_id` gives hundreds of millions.

**2. Even frequency, for data and for traffic.** Many distinct values are not enough if a few values dominate. Sharding a marketplace by `seller_id` puts the largest seller's millions of listings and most of the traffic on one shard. Check the distribution of both *bytes per key* and *requests per key*; they can differ (a celebrity's profile is small but read constantly).

**3. Query locality.** The most frequent requests, and every request on a latency-sensitive path, should include the shard key so that the router can send them to one shard. Equally, rows that are read or written *together*, especially in one transaction, should share the key so they are **co-located** on the same shard. A shard key is really a statement about which data belongs together.

**4. Not monotonic, and stable.** With range partitioning, an ever-increasing key concentrates writes (previous section). And a key whose value changes (a user's city, an order's status) means moving the row between shards when it changes, a cross-shard operation. Prefer immutable identifiers.

### Worked examples

**Multi-tenant SaaS (invoices, customers, users per company).** Shard by `tenant_id`. Every request is made on behalf of one tenant, all of a tenant's tables join locally, and tenant isolation is easier to enforce. Risk: one tenant may be a thousand times larger than the median. Mitigation: a directory so that giant tenants get dedicated shards, and the long tail is packed together. This is the pattern that Citus and many SaaS products use.

**Chat messages.** Shard by `channel_id` (or conversation id), with message time as the sort key, so "the latest messages in this channel" is one ordered read. A huge public channel accumulates years of messages in one partition, so partitions are often bucketed by time as well, for example `(channel_id, week)`, which bounds partition size while keeping recent messages together.

**E-commerce orders.** Most reads are "my orders" and "this order". Shard by `user_id` so a user's order history is one shard, and make order lookups by id cheap by **embedding the shard in the id**: an id format whose bits include the shard number (Instagram published such a scheme: a timestamp, a logical shard id and a sequence in one 64-bit integer). Without it, `GET /orders/{id}` needs a global lookup table from order id to shard. Merchant-facing queries ("all orders containing my products today") are served from a separate store built from change data capture.

**Social graph "who does X follow" and "who follows X".** One key cannot serve both, because the follow edge (A follows B) is needed under A for the first and under B for the second. Store the edge twice, once sharded by follower and once by followee. Denormalising the write is the price of single-shard reads in both directions.

### Secondary indexes on a sharded table

A shard key gives one fast access path. Anything else needs a **secondary index**, and partitioning forces a choice about where that index lives:

- **Local (document-partitioned) index**: each shard indexes only its own rows. Writes stay on one shard and the index is always consistent with its rows. Reads by the indexed field must ask **every** shard and merge (scatter-gather). MongoDB, Cassandra secondary indexes and Elasticsearch work this way.
- **Global (term-partitioned) index**: the index itself is partitioned by the *indexed value*, so all entries for `email = x@y.com` live in one index partition. A read asks one index partition, then fetches the rows. A write must update the row's shard *and* possibly a different index shard, so either it becomes a cross-shard write or, more often, the index is updated **asynchronously** and may lag. DynamoDB global secondary indexes are updated asynchronously and support only eventually consistent reads.

A global uniqueness constraint ("email must be unique across all users") is a global index used as a lock: insert into the `email → user_id` index partition first with a conditional write, and only then create the user. See [[d5-global-secondary-index]] for more.

### Worked estimate: how many shards?

An order store must handle 50,000 writes per second at peak, holds 10 TB today and grows by 4 TB per year. Assumptions: a tuned PostgreSQL primary on the hardware chosen sustains about 8,000 writes per second with headroom for spikes; the team wants no more than 1.5 TB per shard so that restoring a shard from backup or building a new replica takes a few hours rather than a day; the design should last 2 years before resharding.

- **For writes**: 50,000 / 8,000 ≈ 6.3, so at least **7 shards**.
- **For storage in 2 years**: 10 + 2 × 4 = 18 TB. 18 / 1.5 = **12 shards**.
- **Pick the larger and round up to a power of two**: **16 shards**. That leaves write headroom (50,000 / 16 ≈ 3,100 writes per second each) and lets each shard later split in two cleanly.
- **Per shard today**: 10 TB / 16 ≈ 625 GB, and with one leader and two followers per shard, 48 database instances in total.

Note how data size, not throughput, decided the count. That is common; check both. Also note what the estimate assumes: an even spread. If the largest 1% of users generate 20% of orders, check that no single user's data and traffic exceed one shard's share (the next section).

> [!TIP] Logical shards decouple the key from the machines
> Rather than mapping keys straight to 16 servers, map them to many more **logical shards** (say 1,024) and map logical shards to servers. Today each server holds 64 logical shards; later, moving a logical shard to a new server is a self-contained copy, and the key-to-logical-shard function never changes. This is the "fixed number of partitions" strategy explained under resharding.

```quiz
Q: A ride-hailing app shards its trips table by city_id. Which problem is it most likely to hit first?
- [ ] Too many distinct shard key values for the router to track
- [x] A few large cities hold most of the data and traffic, so their shards become hot while others idle, and one city cannot be split across shards
- [ ] Range scans by time become impossible
- [ ] Cross-shard joins on every request, because trips and drivers are never in the same city
> City has low cardinality and a very uneven distribution: one big city can carry more trips than hundreds of small ones combined, and because the key cannot be subdivided, that city's load can never spread beyond one shard. A better key is trip_id or rider_id hashed, with city kept as an indexed attribute, or a compound key such as (city_id, geo_cell) that splits a big city into many partitions.
```

## Hot keys, the celebrity problem and skew {#d4-hot-partitions}

**Skew** means that data or load is unevenly spread across partitions, so one partition does much more work than the average. A **hot partition** (or hot shard) is one that receives a disproportionate share; a **hot key** is a single key that does. Skew matters because a partitioned system is only as fast as its busiest partition: if one shard handles three times the average load, it saturates when the cluster as a whole is at a third of its capacity.

Skew has several sources, and it helps to name which one you face:

- **Data skew**: some keys own far more data (the giant tenant, the channel with ten years of messages).
- **Load skew on one key**: the **celebrity problem**. A pop star's profile, the hottest product during a flash sale, the live score of the final, the shared configuration row everyone reads. No placement function can spread one key, because by definition one key lives on one partition. Hashing does nothing here.
- **Temporal skew**: monotonic keys in range partitions (the newest partition takes all writes), or traffic that clusters at the hour.
- **Unlucky placement**: with few partitions per node, random hashing alone leaves some nodes with noticeably more data (see [[d4-virtual-nodes]]).

### Hands-on: one celebrity key on eight shards

The simulation sends 100,000 requests to 8 hash-partitioned shards. A quarter of them are for one key, `celebrity`; the rest are spread over 50,000 ordinary keys. It then **salts** the hot key: requests for it pick one of 8 sub-keys, `celebrity#0` to `celebrity#7`, which hash to different shards.

```js title="hot-key-salting.js"
// 8 shards, 100,000 requests. One celebrity key gets 25% of them; the rest spread over
// 50,000 ordinary keys. Compare shard load before and after splitting the hot key
// into 8 salted sub-keys ("celebrity#0" .. "celebrity#7").
function mulberry32(seed) {                // small seeded PRNG: same numbers on every run
  return () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
function hash(str) {
  let h = 0x811c9dc5;
  for (let i = 0; i < str.length; i++) { h ^= str.charCodeAt(i); h = Math.imul(h, 0x01000193); }
  h ^= h >>> 16; h = Math.imul(h, 0x85ebca6b); h ^= h >>> 13;
  h = Math.imul(h, 0xc2b2ae35); h ^= h >>> 16;
  return h >>> 0;
}
const SHARDS = 8;
function run(salt) {
  const rand = mulberry32(42);
  const load = new Array(SHARDS).fill(0);
  for (let i = 0; i < 100_000; i++) {
    let key;
    if (rand() < 0.25) key = salt ? `celebrity#${Math.floor(rand() * SALTS)}` : 'celebrity';
    else key = `user:${Math.floor(rand() * 50_000)}`;
    load[hash(key) % SHARDS]++;
  }
  const max = Math.max(...load), mean = 100_000 / SHARDS;
  console.log(`${salt ? 'salted ' : 'plain  '} ${load.map(x => String(x).padStart(6)).join(' ')}` +
    ` | hottest shard = ${(max / mean).toFixed(2)}x the average`);
}
const SALTS = 8;
run(false);
run(true);
```

```output
plain     9340   9516   9459   9239   9115   9592  34382   9357 | hottest shard = 2.75x the average
salted   15346   9568   9572   9295  15564   9472  15580  15603 | hottest shard = 1.25x the average
```

Two lessons are in this output. First, salting works: the hottest shard drops from 2.75 times the average to 1.25 times. Second, it works *less well than you might expect*: eight sub-keys hashed onto eight shards did not land one per shard. They landed two each on four shards, because independent hashes collide (like birthdays). If you need a hot key spread over specific shards, choose the sub-keys' placement deliberately, for example by using a range of slots known to sit on different nodes, or use many more sub-keys than shards so that collisions average out.

### The fixes, and what each costs

**Split the key (salting, sub-keys).** Append a suffix so one logical key becomes k physical keys on different shards. For **writes** this is ideal: a counter of likes becomes k sub-counters, each write increments a random one, and nobody contends. For **reads** it costs a fan-out: reading the total means reading all k sub-keys and adding them up. So salt write-hot keys freely, and be careful with read-hot keys. Only salt keys you *know* are hot (a small, tracked list), because salting every key multiplies every read.

**Cache and replicate the read.** For read-hot keys, the usual fix is not in the database at all: put the value in a cache layer ([[d5-caching]]), and for extreme keys keep copies in several cache nodes, or in each application server's local memory for a short time, so no single cache node takes all the reads. Combine with **request coalescing** so that when the cached value expires, one request refreshes it while the others wait ([[d5-cache-stampede]]).

**Absorb writes before they reach the shard.** Buffer increments in memory or a stream and write an aggregate every second ("+1,742 likes") instead of 1,742 single writes. This trades a little freshness for a large drop in write rate, and is the standard way to count views and likes.

**Split or isolate the partition.** When the skew is a large *partition* rather than one key (a giant tenant, a big channel), split it by a finer key ((tenant, sub-account), (channel, week)) or move it to a dedicated shard via a directory. DynamoDB does a version of this automatically: it can split a partition that receives sustained high traffic on different keys, though no split can divide one single hot item.

**Admission control.** Rate-limit or shed load per key so a single key cannot starve a shard's other tenants ([[d7-load-shedding]]).

**Change the design.** The celebrity problem in feeds is a design question, not only a storage one: instead of writing a celebrity's post into a hundred million follower timelines, read celebrity posts at view time and merge them in ([[d10-feed-celebrity]]).

### Detecting hot keys

You cannot fix what you cannot see. Per-shard metrics (requests per second, CPU, p99 latency, disk use) show *which shard* is hot; finding *which key* needs sampling. Common approaches: log a sample of requests with their keys and count the top keys per minute; keep a small top-k sketch in each router (a count-min sketch or space-saving counter); use the database's own tools, such as `redis-cli --hotkeys` (which needs an LFU eviction policy) or the key-level diagnostics that managed databases offer. Alert when one shard's load exceeds, say, twice the median for several minutes.

### Worked estimate: how many copies does a celebrity need?

A celebrity's profile is viewed 600,000 times per second during a live event. One cache node serves about 100,000 reads per second for a small value, and you want to run each node below 60% of its capacity.

- Usable capacity per node: 100,000 × 0.6 = 60,000 reads per second.
- Copies needed: 600,000 / 60,000 = **10 copies** of the key, on 10 different cache nodes, each picked at random by readers (`profile:123#0` to `profile:123#9`).
- An update to the profile must now refresh 10 copies, or each copy expires after a short time-to-live, say 5 seconds, and readers accept up to 5 seconds of staleness for this key.
- Alternatively, cache it in each of 200 application servers for 1 second: each server sees 3,000 requests per second for the key and fetches it once per second, so the cache tier sees 200 reads per second for it.

```quiz
Q: A "likes" counter for a viral post receives 80,000 increments per second, all on one key, and the shard holding it is overloaded. Reads of the count are 2,000 per second. Which fix fits best?
- [ ] Add read replicas to that shard
- [ ] Move the key to a shard with a faster disk
- [x] Split the counter into, say, 32 sub-counters written at random, and sum them on read (or buffer increments and write aggregates)
- [ ] Switch the table from hash to range partitioning
> The problem is write load on one key, which replicas cannot help (every replica applies every write) and placement cannot spread (one key is on one shard whatever the scheme). Splitting the key spreads writes across shards; the cost is that each read sums 32 values, which is cheap at 2,000 reads per second. Buffering increments and writing one aggregate per second per server cuts the write rate even more, at the cost of the count lagging by about a second.
```

## Resharding and online data movement {#d4-resharding}

**Resharding** (or **rebalancing**) is changing how data is divided or placed: adding shards when data or traffic grows, removing them when it shrinks, splitting a partition that grew too large or hot, or moving partitions off a failing or overloaded machine. It is one of the riskiest operations in a data system, because it moves large amounts of data while users keep reading and writing it, and a mistake can silently lose or corrupt records.

A good rebalancing scheme has three properties: it **moves only the data it must**, it leaves load **even** afterwards, and the system **keeps serving reads and writes** throughout.

### Why `hash(key) % N` fails

The obvious scheme, `shard = hash(key) % N`, breaks the first property badly. Going from N to N + 1 shards changes the remainder for almost every key: a key stays put only if `hash % N` happens to equal `hash % (N + 1)`, which is true for about 1 in N + 1 keys. Going from 4 to 5 shards moves about 80% of the data, when only 20% needed to move to fill the new shard. For a cache, that means 80% misses at once and a stampede on the database; for a database, it means copying most of the dataset over the network. The consistent hashing section shows this in a simulation.

### Strategy 1: many fixed partitions, few nodes

Create many more partitions than nodes at the start, for example 1,024 partitions for 8 nodes (128 each), and **never change the key-to-partition function**. When a ninth node joins, it takes whole partitions from the existing nodes until everyone holds about 1,024 / 9 ≈ 114. Only those partitions move, and each move is a self-contained copy of one partition. Removing a node is the reverse.

Redis Cluster (16,384 fixed slots), Couchbase (1,024 vBuckets), Elasticsearch (a fixed number of primary shards per index), Riak and the logical-shard pattern in hand-built systems all work this way. The cost is choosing the number up front: too few and partitions grow huge and you cannot spread over many nodes; too many and per-partition overhead (files, connections, metadata) adds up. Elasticsearch shows the edge: an index's primary shard count is fixed at creation, and changing it later means the split or shrink APIs (which multiply or divide by a factor) or reindexing into a new index.

### Strategy 2: dynamic splitting

Range-partitioned stores split a partition in two when it passes a size threshold (or receives too much load), and merge small neighbours. The number of partitions follows the data size, and a new node receives some of the split halves. HBase regions, Bigtable and Spanner tablets, CockroachDB ranges (split by default at 512 MiB in recent versions) and MongoDB ranges (128 MB by default since version 6.0) work this way. An empty database starts with one partition, so bulk loads into a new table are often **pre-split** to avoid all early writes landing on one node.

### Strategy 3: partitions proportional to nodes

Cassandra gives each node a fixed number of token ranges (virtual nodes). When a node joins, it picks new tokens, splitting some existing ranges and taking half of each. The number of partitions grows with the number of nodes. This is consistent hashing with virtual nodes, covered below.

### Automatic or manual?

Automatic rebalancing is convenient but dangerous when combined with automatic failure detection. A node that is slow (not dead) gets declared dead, the system starts moving its partitions elsewhere, the move adds network and disk load to an already struggling cluster, more nodes slow down, and the rebalancing cascades. Many operators keep a human in the loop for *when* to rebalance even when the *how* is automated, and every system throttles how fast data moves.

### Moving data online, step by step

Rebalancing inside a database that supports it (Cassandra, CockroachDB, MongoDB, Vitess) is handled for you. When you shard at the application layer, or move from one sharding scheme to another, you run the migration yourself, and the pattern is always the same.

```mermaid title="Online migration of a key range from the old shard to the new one"
sequenceDiagram
  participant App as Application
  participant Old as Old shard
  participant New as New shard
  participant BF as Backfill job
  Note over App,New: Phase 1: start copying changes
  App->>Old: write (source of truth)
  App->>New: same write (dual write or CDC)
  Note over BF,New: Phase 2: backfill existing rows
  BF->>Old: read batch with versions
  BF->>New: conditional put: only if newer
  Note over App,New: Phase 3: verify, then switch reads
  App->>New: reads (shadow-compare first)
  Note over App,New: Phase 4: switch writes, stop old, clean up
```

What to notice: the new shard receives *ongoing* changes before the *bulk copy* begins, so nothing written during the copy is missed; and the bulk copy must never overwrite a newer value with an older one.

1. **Capture ongoing changes.** Every write to the moving range is applied to the new location as well as the old one. Either the application **dual-writes** (write old, then write new, with the old as the source of truth), or, more robustly, a **change data capture (CDC)** stream tails the old shard's replication log and applies each change to the new location ([[d4-outbox-cdc]]). CDC is preferred because it cannot miss a write made by another code path, a script or a console session, and it does not add latency to user writes.
2. **Backfill.** A job copies existing rows in batches, throttled so it does not starve live traffic. Because live changes are flowing at the same time, the copy must be **version-aware**: write a row only if the new location does not already hold a newer version (a conditional put on a version number or an update timestamp from the source), or replay changes in log order after a consistent snapshot.
3. **Verify.** Compare row counts and checksums per key range between old and new; run **shadow reads** that query both and log differences, without serving the new result yet.
4. **Cut over reads, then writes.** Flip the shard map for reads, watch error rates and latency, then flip writes. Writes are usually paused for a few seconds at the switch, or fenced with a version check on the shard map, so that no write lands on the old location after the new one becomes the source of truth.
5. **Keep a way back, then clean up.** Keep replicating new to old for a while so you can roll back. Once confident, stop, and delete the moved data from the old shard.

### Hands-on: three ways to copy a live shard

The simulation copies 1,000 keys from an old shard to a new one while 20 random writes per tick keep arriving. The backfill copies 100 keys per tick; like a real job, it reads a batch in one tick and writes it in the next, so a live write can land between the read and the write. After the last tick, it compares the new shard with the old one.

```js title="online-migration.js"
// Moving 1,000 keys from an old shard to a new one while 20 writes per tick keep arriving.
// The backfill copies 100 keys per tick: it reads a batch in one tick and writes it the next,
// so a write can land in between. After cutover, how many keys on the new shard are wrong?
function mulberry32(seed) {
  return () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
function migrate(strategy) {
  const rand = mulberry32(7);
  const oldS = new Map(), newS = new Map();       // key -> { v: version }
  for (let k = 0; k < 1000; k++) oldS.set(k, { v: 1 });
  let pending = [];                               // batch read last tick, written this tick
  for (let tick = 0; tick <= 10; tick++) {
    for (const [k, rec] of pending) {             // write the batch read one tick ago
      if (strategy === 'versioned') {             // conditional put: never overwrite newer
        const cur = newS.get(k);
        if (!cur || cur.v < rec.v) newS.set(k, rec);
      } else newS.set(k, rec);                    // blind put
    }
    pending = [];
    for (let k = tick * 100; k < tick * 100 + 100 && k < 1000; k++)
      pending.push([k, { ...oldS.get(k) }]);      // read the next batch from the old shard
    for (let i = 0; i < 20; i++) {                // live writes during this tick
      const k = Math.floor(rand() * 1000);
      const rec = { v: oldS.get(k).v + 1 };
      oldS.set(k, rec);
      if (strategy !== 'copy-then-switch') newS.set(k, { ...rec });   // dual write
    }
  }
  let wrong = 0;
  for (const [k, rec] of oldS) if (!newS.has(k) || newS.get(k).v !== rec.v) wrong++;
  console.log(`${strategy.padEnd(17)} keys wrong on the new shard after cutover: ${wrong}`);
}
migrate('copy-then-switch');
migrate('dual-write-blind');
migrate('versioned');
```

```output
copy-then-switch  keys wrong on the new shard after cutover: 113
dual-write-blind  keys wrong on the new shard after cutover: 18
versioned         keys wrong on the new shard after cutover: 0
```

- **Copy then switch** misses every write made to a key after that key was copied: 113 of 1,000 keys would come back with old values after the cutover. This is the mistake behind most "we lost some updates during the migration" incidents.
- **Dual write with a blind backfill** is far better but still wrong for 18 keys. Each is a race: the backfill read version 1, a live write put version 2 on both shards, and then the backfill wrote its stale version 1 over it.
- **Dual write with a versioned (conditional) backfill** is exact. The backfill never replaces a newer version, so ordering between the two writers stops mattering.

Real migrations add more traps (a dual write that succeeds on the old shard and fails on the new one, deletes the backfill cannot see without tombstones), which is why change capture from the source's log is preferred. But the three numbers above are the core of why the steps are in that order.

### Worked estimate: how long does a reshard take?

You split 16 shards into 32: each old shard sends half its data, about 400 GB, to a new shard. The copy is throttled to 100 MB/s per pair so that user traffic keeps its disk and network headroom, and all 16 pairs copy in parallel.

- Copy time per pair: 400 GB / 100 MB/s = 400,000 MB / 100 MB/s = 4,000 s ≈ **67 minutes**.
- Change capture must also keep up: if each old shard takes 3,000 writes per second of about 1 KB, that is 3 MB/s of changes, small next to the copy, so the new shard catches up within seconds after the backfill finishes.
- Add verification (checksums over 400 GB at, say, 300 MB/s ≈ 22 minutes), staged cutover and a watch period of a day or more before cleanup. The calendar time is dominated by caution, not copying.
- Network check: 16 pairs × 100 MB/s = 1.6 GB/s ≈ 12.8 Gbit/s across the cluster, which must fit in the data centre's spare capacity alongside user traffic.

```quiz
Q: During an application-level migration, the team dual-writes to old and new shards and runs a backfill that copies rows with plain INSERT ... ON CONFLICT DO UPDATE. Verification finds a small number of rows on the new shard with older values than the old shard. What is the cause and the fix?
- [ ] Dual writes are inherently unsafe; stop writes for the whole migration
- [ ] The backfill is too slow; run it with more parallelism
- [x] The backfill read some rows, a newer dual write landed, then the backfill overwrote it with its stale copy; make the backfill's write conditional on a version (only update if the incoming version is newer)
- [ ] The hash function changed between old and new shards
> A blind upsert lets a stale backfill copy overwrite a newer live write that arrived between the backfill's read and its write. Making the backfill's write conditional, for example `ON CONFLICT ... DO UPDATE ... WHERE target.version < excluded.version`, makes the order of the two writers irrelevant. Stopping all writes would work but defeats the point of an online migration, and more parallelism widens the race rather than closing it.
```

## Consistent hashing {#d4-consistent-hashing}

**Consistent hashing** is a way to assign keys to nodes so that when a node is added or removed, only the keys that must move do move: on average about 1/N of them, instead of almost all of them as with `hash % N`. It was introduced for distributed web caches in 1997 and is used today in Cassandra, DynamoDB's original design (described in the 2007 Dynamo paper), Riak, many caching client libraries, and load balancers that need sticky placement.

### The ring

Picture the output range of a hash function, say 0 to 2³² − 1, bent into a circle so that the largest value is followed by 0. Each node is hashed (by its name or address) to a position on this **ring**; these positions are called **tokens**. Each key is hashed to a position too, and belongs to the **first node clockwise** from it. Equivalently, each node owns the arc between its predecessor's token and its own.

```mermaid title="A hash ring with three nodes and two keys"
flowchart LR
  K1(["key k1: position 1,200"]) -->|"clockwise to next token"| B["Node B: token 2,000"]
  B --> C["Node C: token 3,100"]
  K2(["key k2: position 3,500"]) -->|"clockwise, wraps past the top"| A["Node A: token 700"]
  C --> A
  A --> B
```

What to notice: ownership is decided by the *next* token clockwise, and the arc past the highest token wraps round to the lowest. Node B owns everything from 701 to 2,000, node C from 2,001 to 3,100, and node A everything from 3,101 round to 700.

### What happens when a node joins or leaves

- **A node joins** with a token, say D at 2,600. It takes the arc from 2,001 to 2,600, which used to belong to C. Only keys in that arc move, and they move only from C to D. No other node is affected.
- **A node leaves** (or fails). Its arc is absorbed by the next node clockwise. Only the departing node's keys move.

With N nodes and K keys, a single join or leave moves about K/N keys (more precisely, the new node in a cluster of N + 1 receives about K/(N + 1)). Compare that with `hash % N`, which moves about K × N/(N + 1).

### Implementing it

A sorted map from token to node is all you need: lookup is "the first entry at or after the key's hash, wrapping to the first entry". In Java, `TreeMap.ceilingEntry` does exactly that in O(log T) for T tokens. The program below builds a ring of three cache servers with 50 tokens each, places 3,000 session keys, removes one server and checks which keys moved.

```java title="ConsistentHashRing.java"
import java.util.Map;
import java.util.TreeMap;

public class ConsistentHashRing {
    private final TreeMap<Integer, String> ring = new TreeMap<>(); // position -> node
    private final int tokensPerNode;

    ConsistentHashRing(int tokensPerNode) { this.tokensPerNode = tokensPerNode; }

    // String.hashCode() clusters similar strings, so mix its bits (murmur3 finalizer).
    static int hash(String s) {
        int h = s.hashCode();
        h ^= h >>> 16; h *= 0x85ebca6b; h ^= h >>> 13; h *= 0xc2b2ae35; h ^= h >>> 16;
        return h;
    }

    void addNode(String node) {
        for (int t = 0; t < tokensPerNode; t++) ring.put(hash(node + "#" + t), node);
    }

    void removeNode(String node) {
        for (int t = 0; t < tokensPerNode; t++) ring.remove(hash(node + "#" + t));
    }

    String nodeFor(String key) {
        // First token at or after the key's position; wrap to the start of the ring.
        Map.Entry<Integer, String> e = ring.ceilingEntry(hash(key));
        return (e != null ? e : ring.firstEntry()).getValue();
    }

    public static void main(String[] args) {
        ConsistentHashRing r = new ConsistentHashRing(50);
        for (String n : new String[] {"cache-a", "cache-b", "cache-c"}) r.addNode(n);
        String[] keys = new String[3000];
        String[] before = new String[keys.length];
        for (int i = 0; i < keys.length; i++) {
            keys[i] = "session:" + i;
            before[i] = r.nodeFor(keys[i]);
        }
        r.removeNode("cache-b");                 // cache-b crashes
        int moved = 0, movedFromOthers = 0;
        Map<String, Integer> load = new TreeMap<>();
        for (int i = 0; i < keys.length; i++) {
            String now = r.nodeFor(keys[i]);
            load.merge(now, 1, Integer::sum);
            if (!now.equals(before[i])) {
                moved++;
                if (!before[i].equals("cache-b")) movedFromOthers++;
            }
        }
        System.out.println("keys that moved: " + moved);
        System.out.println("moved although their node did not fail: " + movedFromOthers);
        System.out.println("load after removal: " + load);
    }
}
```

```output
keys that moved: 1098
moved although their node did not fail: 0
load after removal: {cache-a=1648, cache-c=1352}
```

Walk through it. Each server is placed on the ring 50 times, at the hashes of `cache-a#0` to `cache-a#49` and so on, which are the **virtual nodes** of the next section. `nodeFor` hashes the key and asks the `TreeMap` for the first token at or after it; `ceilingEntry` returns `null` past the highest token, which is the wrap-around. When `cache-b` is removed, exactly the 1,098 keys it held move, and **zero** keys move between the two surviving servers. That is the defining property. Java's `int` arithmetic wraps on overflow, which is what the bit-mixing step relies on; negative hashes are fine because the map only needs a consistent order. The load after removal is uneven (1,648 against 1,352), which is the balance problem the next section addresses.

### Hands-on: `% N` against the ring

This JavaScript version places 10,000 keys on 4 nodes, adds a fifth, and counts movement for `hash % N`, a ring with one token per node and a ring with 100 tokens per node.

```js title="ring-vs-modulo.js"
// Where do 10,000 keys live on 4 nodes, and how many move when a 5th node joins?
// Compares hash(key) % N with a consistent-hashing ring (1 token and 100 tokens per node).
function hash(str) {                      // FNV-1a, then a murmur3 finalizer to mix bits
  let h = 0x811c9dc5;
  for (let i = 0; i < str.length; i++) { h ^= str.charCodeAt(i); h = Math.imul(h, 0x01000193); }
  h ^= h >>> 16; h = Math.imul(h, 0x85ebca6b); h ^= h >>> 13;
  h = Math.imul(h, 0xc2b2ae35); h ^= h >>> 16;
  return h >>> 0;                         // unsigned 32-bit position on the ring
}
const keys = Array.from({ length: 10000 }, (_, i) => `user:${i}`);

function modN(n) { return k => `node${hash(k) % n}`; }

function ring(n, tokensPerNode) {
  const points = [];
  for (let i = 0; i < n; i++)
    for (let t = 0; t < tokensPerNode; t++) points.push([hash(`node${i}#${t}`), `node${i}`]);
  points.sort((a, b) => a[0] - b[0]);
  return k => {                           // first token clockwise from the key (binary search)
    const h = hash(k);
    let lo = 0, hi = points.length;
    while (lo < hi) { const mid = (lo + hi) >> 1; if (points[mid][0] < h) lo = mid + 1; else hi = mid; }
    return points[lo % points.length][1];
  };
}

function report(name, before, after) {
  let moved = 0;
  const load = {};
  for (const k of keys) {
    const a = after(k);
    if (before(k) !== a) moved++;
    load[a] = (load[a] || 0) + 1;
  }
  const counts = Object.values(load);
  console.log(`${name.padEnd(22)} moved ${String(moved).padStart(5)} ` +
    `(${(moved / 100).toFixed(1).padStart(4)}%) | after: min ${Math.min(...counts)}, ` +
    `max ${Math.max(...counts)} keys per node`);
}
report('hash % N', modN(4), modN(5));
report('ring, 1 token/node', ring(4, 1), ring(5, 1));
report('ring, 100 tokens/node', ring(4, 100), ring(5, 100));
console.log('ideal: 2000 keys move (20%), 2000 per node');
```

```output
hash % N               moved  7961 (79.6%) | after: min 1948, max 2032 keys per node
ring, 1 token/node     moved  1546 (15.5%) | after: min 731, max 3893 keys per node
ring, 100 tokens/node  moved  2122 (21.2%) | after: min 1744, max 2122 keys per node
ideal: 2000 keys move (20%), 2000 per node
```

- `hash % N` balances perfectly but moves **79.6%** of keys, matching the 4/5 prediction.
- The ring with one token per node moves only 15.5%, but the balance is poor: one node holds 731 keys and another 3,893, more than five times as many, because five random points divide a circle into very unequal arcs. The new node also received less than its fair share.
- With 100 tokens per node, movement is close to the ideal 20% and every node holds between 1,744 and 2,122 keys. Many small arcs average out.

### Replication on the ring

To store R copies, a key is written to the first R *distinct physical* nodes clockwise from its position, called its **preference list** in the Dynamo design. With virtual nodes, the walk must skip tokens belonging to a physical node already chosen, and production systems also skip nodes in the same rack or availability zone so that the copies fail independently. When a node fails, its successors already hold copies, which is why reads can continue ([[d4-quorums]]).

### Alternatives worth knowing

- **Fixed hash slots.** Redis Cluster hashes each key with CRC16 and takes the result modulo 16,384 to choose a **slot**, and the cluster assigns slots to nodes. It is not a ring, but it gives the same minimal-movement property by moving whole slots. Keys with the same `{hash tag}` in braces, such as `user:{42}:cart` and `user:{42}:profile`, land in the same slot, which is how multi-key operations stay on one node.
- **Rendezvous (highest random weight) hashing.** For each key, compute a score `hash(key, node)` for every node and pick the highest. Adding or removing a node moves only the keys whose winner changes, balance is good without virtual nodes, and taking the top R scores gives R replicas. The cost is O(N) work per lookup, fine for tens of nodes.

```quiz
Q: A cache cluster uses consistent hashing with no virtual nodes. One of 10 nodes crashes. What happens to load?
- [ ] Load spreads evenly over the 9 survivors because each takes about 1/9 of the lost keys
- [x] The failed node's entire arc goes to its one clockwise successor, which suddenly handles roughly double its load while the others are unaffected
- [ ] Every key is remapped, causing a cache-wide miss storm
- [ ] Nothing moves until an administrator rebalances the ring
> With one token per node, the failed node's whole range is absorbed by the single next node on the ring, so that neighbour's load can double, and it may then fail too, cascading round the ring. Virtual nodes fix this: a failed node's many small arcs have many different successors, so its load spreads across most survivors. Remapping everything is the behaviour of `hash % N`, not of a ring.
```

## Virtual nodes and bounded loads {#d4-virtual-nodes}

A **virtual node** (vnode) is one of several positions, or tokens, that a single physical node occupies on a consistent-hashing ring. Instead of placing each server once, the system places it many times (at `hash("node-a#0")`, `hash("node-a#1")`, ...), so each server owns many small, scattered arcs instead of one large one. Virtual nodes fix the three weaknesses of the basic ring: uneven load from a few random points, a single successor absorbing a failed node's entire load, and treating machines of different sizes as equals.

### Why many small arcs balance load

With one token per node, the arcs between N random points on a circle vary a lot in length; the largest is typically several times the average. With T tokens per node, each node's share is the sum of T arcs, and sums of many random pieces cluster near their average. The imbalance shrinks roughly in proportion to 1/√T. The simulation below places 100,000 keys on 10 nodes for several token counts.

```js title="vnodes-and-bounded-loads.js"
// 10 nodes, 100,000 keys. (1) How even is the load as tokens per node grow?
// (2) With only 8 tokens per node, what does a load bound (capacity = c x average) do?
function hash(str) {
  let h = 0x811c9dc5;
  for (let i = 0; i < str.length; i++) { h ^= str.charCodeAt(i); h = Math.imul(h, 0x01000193); }
  h ^= h >>> 16; h = Math.imul(h, 0x85ebca6b); h ^= h >>> 13;
  h = Math.imul(h, 0xc2b2ae35); h ^= h >>> 16;
  return h >>> 0;
}
const N = 10, KEYS = 100_000, avg = KEYS / N;
function buildRing(tokens) {
  const pts = [];
  for (let n = 0; n < N; n++) for (let t = 0; t < tokens; t++) pts.push([hash(`n${n}-${t}`), n]);
  return pts.sort((a, b) => a[0] - b[0]);
}
function firstIndex(pts, h) {
  let lo = 0, hi = pts.length;
  while (lo < hi) { const m = (lo + hi) >> 1; if (pts[m][0] < h) lo = m + 1; else hi = m; }
  return lo % pts.length;
}
console.log('tokens/node   max/avg   min/avg');
for (const tokens of [1, 8, 64, 256]) {
  const pts = buildRing(tokens), load = new Array(N).fill(0);
  for (let k = 0; k < KEYS; k++) load[pts[firstIndex(pts, hash(`key${k}`))][1]]++;
  console.log(`${String(tokens).padStart(10)}   ${(Math.max(...load) / avg).toFixed(2).padStart(7)}` +
    `   ${(Math.min(...load) / avg).toFixed(2).padStart(7)}`);
}
console.log('\n8 tokens/node with a load bound:');
for (const c of [Infinity, 1.25, 1.1]) {
  const pts = buildRing(8), load = new Array(N).fill(0);
  const cap = Math.ceil(c * avg);
  let displaced = 0;
  for (let k = 0; k < KEYS; k++) {
    let i = firstIndex(pts, hash(`key${k}`)), first = true;
    while (load[pts[i][1]] >= cap) { i = (i + 1) % pts.length; first = false; } // skip full nodes
    load[pts[i][1]]++;
    if (!first) displaced++;
  }
  console.log(`  c = ${String(c).padEnd(8)} max/avg ${(Math.max(...load) / avg).toFixed(2)}` +
    ` | keys not on their first choice: ${displaced}`);
}
```

```output
tokens/node   max/avg   min/avg
         1      1.95      0.23
         8      1.54      0.48
        64      1.25      0.77
       256      1.07      0.87

8 tokens/node with a load bound:
  c = Infinity max/avg 1.54 | keys not on their first choice: 0
  c = 1.25     max/avg 1.25 | keys not on their first choice: 6962
  c = 1.1      max/avg 1.10 | keys not on their first choice: 13402
```

With one token per node, the busiest node holds almost twice the average and the quietest under a quarter. At 256 tokens per node the spread is within about 7% above and 13% below. Since the cluster must be sized for its busiest node, going from 1.95 to 1.07 times the average means needing roughly 45% fewer machines for the same peak.

### The other benefits

- **Failure spreads.** A failed node's many arcs have many different successors, so its load is shared by most survivors instead of doubling one neighbour.
- **Heterogeneous machines.** Give a machine with twice the disk and CPU twice as many tokens, and it receives about twice the keys.
- **Faster recovery.** Rebuilding a replaced node streams small ranges from many peers in parallel, instead of one large range from one or two neighbours.

### The costs, and why Cassandra lowered its default

More tokens mean more ranges to track, gossip and repair. In Cassandra, anti-entropy repair works range by range, so 256 tokens per node made repairs slower and more expensive. There is also a subtle **availability** cost: with many tokens, every node shares some range with almost every other node, so with replication factor 3, the loss of *any* two nodes at once makes some range lose a majority of its replicas. With few tokens, many pairs of failures affect no range. Cassandra's default `num_tokens` was 256 until version 4.0, which lowered it to 16 and paired it with a token-allocation algorithm that picks token positions deliberately rather than randomly, getting good balance from few tokens. The lesson: random placement needs many tokens; smart placement needs few.

### Bounded loads

Virtual nodes even out *key ownership*. They do not help when *requests* are unevenly spread over time, and they still leave some imbalance with modest token counts. **Consistent hashing with bounded loads**, from a 2016 paper by Mirrokni, Thorup and Zadimoghaddam, adds a capacity cap: no node may hold more than c times the average load (c = 1.25, say). A key goes to its first node clockwise as usual, *unless that node is full*, in which case it continues clockwise to the next node with room.

The second half of the simulation shows the effect with only 8 tokens per node. Without a bound, the busiest node holds 1.54 times the average. With c = 1.25, no node exceeds 1.25 times, at the cost of about 7% of keys being placed on a node other than their first choice; with c = 1.1 the bound is tighter and about 13% of keys are displaced. Displaced keys are the price: a key's location now depends on the current load, so it can change when load changes, which costs cache hits. The idea is used mostly for **request routing** (where "load" is in-flight requests and the goal is to keep a cache-friendly affinity without overloading any server); HAProxy, for example, offers it through its `hash-balance-factor` setting for consistent-hash load balancing.

### Choosing a token count

| Tokens per node | Balance | Repair and metadata cost | Tolerance of simultaneous failures | Choose this when... |
|---|---|---|---|---|
| 1 (plain ring) | Poor unless tokens are placed by hand | Lowest | Best (few nodes share ranges) | Tiny clusters with manually assigned tokens |
| 8–32 with a smart allocator | Good | Low | Good | Modern Cassandra-style databases (default 16 in Cassandra 4.0) |
| 100–256, random | Good | Higher (more ranges to repair and track) | Worse (most node pairs share a range) | Client-side cache sharding, where tokens are cheap and there is no repair |
| Fixed slots (Redis 16,384) | Depends on slot assignment, which the operator or tooling balances | Low | Depends on replica placement | When you want explicit, movable units |

```quiz
Q: A team runs a 12-node cache with consistent hashing and 4 tokens per node. Monitoring shows the busiest node at 1.6 times the average key count. What change most directly fixes this, and what does it cost?
- [ ] Switch to hash % 12, which is perfectly balanced; the cost is nothing because the cluster size is stable
- [x] Raise tokens per node to around 100 or more; the cost is a larger ring to store and search, which is negligible for a client-side cache
- [ ] Add a bounded-load cap of 1.0 so every node holds exactly the average
- [ ] Use a cryptographic hash such as SHA-256 for better randomness
> Imbalance with few tokens comes from a few random arcs being uneven, not from a poor hash function, so more tokens per node is the direct fix; for a cache ring kept in each client, a few thousand entries in a sorted array costs almost nothing. `hash % 12` would balance but move about 92% of keys the next time a node is added or fails. A bound of exactly 1.0 leaves no slack, so many keys would be displaced from their first choice, destroying cache affinity.
```

## Cross-shard queries, joins and transactions {#d4-cross-shard-queries}

A **cross-shard operation** is any query, join or transaction that needs data from more than one shard. Partitioning makes single-key operations scale almost linearly, and it makes everything else harder: the database on each shard knows only its own rows, so combining rows from several shards becomes the job of a router, a coordinator or your application. Good sharded designs keep cross-shard work off hot paths; this section covers what to do when it cannot be avoided.

### Scatter-gather and its tail latency

When a query does not include the shard key (search all orders with status `FAILED`, the 20 most recent posts across all users, a count of today's signups), the router sends it to every shard and merges the answers. This is **scatter-gather**. It works, and it is how local secondary indexes are read, but it has two costs.

The first is **load**: a query sent to 64 shards costs 64 shard queries. If every page view does one, total database work grows with the number of shards, which defeats the reason for sharding.

The second is **tail latency**. The merged answer is only ready when the slowest shard replies, so the query's latency is the *maximum* of all the shard latencies. Even rare slow responses become common when you wait for many of them.

```mermaid title="Scatter-gather: the answer waits for the slowest shard"
flowchart LR
  Q["Query without shard key"] --> R[Router]
  R --> S1[("Shard 1: 5 ms")]
  R --> S2[("Shard 2: 4 ms")]
  R --> S3[("Shard 3: 100 ms (GC pause)")]
  R --> S4[("Shard 4: 6 ms")]
  S1 --> M["Merge: ready after 100 ms"]
  S2 --> M
  S3 --> M
  S4 --> M
```

What to notice: three shards answered within 6 ms, but the user waits 100 ms because of one shard's pause. The simulation below makes this quantitative. Each shard answers in about 5 ms, except 1 request in 100, which takes about 100 ms.

```js title="scatter-gather-tail.js"
// Each shard answers in about 5 ms, but 1 request in 100 takes about 100 ms (a GC pause,
// a cold cache). A scatter-gather query waits for the slowest shard it asks.
function mulberry32(seed) {
  return () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = mulberry32(2024);
const shardLatency = () => (rand() < 0.01 ? 100 : 4) + rand() * 2;   // ms
const pct = (sorted, p) => sorted[Math.min(sorted.length - 1, Math.floor(p * sorted.length))];
console.log('shards asked   p50 ms   p99 ms   share of queries >= 100 ms');
for (const fanout of [1, 4, 16, 64]) {
  const samples = [];
  for (let q = 0; q < 20_000; q++) {
    let worst = 0;
    for (let s = 0; s < fanout; s++) worst = Math.max(worst, shardLatency());
    samples.push(worst);
  }
  samples.sort((a, b) => a - b);
  const slow = samples.filter(x => x >= 100).length / samples.length;
  console.log(`${String(fanout).padStart(12)}   ${pct(samples, 0.5).toFixed(1).padStart(6)}   ` +
    `${pct(samples, 0.99).toFixed(1).padStart(6)}   ${(slow * 100).toFixed(1).padStart(5)}%`);
}
```

```output
shards asked   p50 ms   p99 ms   share of queries >= 100 ms
           1      5.0      6.0     0.9%
           4      5.7    101.5     3.8%
          16      5.9    101.9    14.8%
          64      6.0    102.0    48.4%
```

With one shard, slow responses are about 1% of queries (0.9% in this sample, slightly under the 99th percentile, so p99 still reads 6 ms). Asking 4 shards makes about 4% of queries slow, 16 shards about 15%, and 64 shards almost half. The formula behind it: if each shard is slow with probability p, a query to n shards is slow with probability 1 − (1 − p)ⁿ, which is 1 − 0.99⁶⁴ ≈ 47% for p = 1% and n = 64. The median barely moves; the tail explodes.

Mitigations: avoid scatter-gather on hot paths by choosing the shard key for them; set a deadline and return partial results where that is acceptable (search often does: "results from 63 of 64 shards"); send **hedged requests** to a second replica of a shard that has not answered by its p95 time; and keep fan-out small by grouping shards. See [[d4-latency-percentiles]].

### Pagination and top-k across shards

"The 20 newest posts across all shards" cannot be answered by asking each shard for its 20 newest and taking the first 20 overall, unless you merge correctly: each shard must return its own top 20, and the router merges the n sorted lists (a k-way merge) and keeps the overall top 20. Page 2 is harder: `OFFSET 20` on every shard is wrong, because the 21st overall item may be any shard's 1st to 21st. The fix is **cursor pagination** ([[d6-offset-vs-cursor]]): page 2 asks every shard for its top 20 items *older than the last item returned*, then merges again. Deep pages with offsets would require every shard to return offset + limit rows each time, which is why large systems avoid offset pagination across shards.

### Joins

Joining rows that live on different shards is not something one shard's database can do. The options, from best to worst:

1. **Co-locate.** Choose shard keys so that rows joined together share a shard: orders and order items both sharded by `user_id`, every table of a tenant sharded by `tenant_id`. The join is then an ordinary local join. Citus calls tables sharded on the same column with the same shard count **co-located** and pushes joins between them down to the shards.
2. **Replicate small reference tables everywhere.** Countries, currencies, product categories: small, rarely changed tables can be copied in full to every shard (Citus **reference tables**, or a broadcast join in analytics engines), so any shard can join against them locally.
3. **Denormalise.** Store the data needed for the read inside the row you read (the author's display name inside each comment), and update the copies asynchronously when the source changes. Fast reads, more complex writes, possible staleness.
4. **Join in the application.** Fetch from one shard, collect the foreign keys, batch-fetch from other shards (a parallel `WHERE id IN (...)` per shard), and combine. Works for small result sets, adds round trips.
5. **Move the query elsewhere.** Reporting, ad-hoc analysis and joins across everything belong in a data warehouse or OLAP store fed by change data capture, not in the sharded transactional store ([[d5-cdc-materialized-views]]).

### Aggregates

Count, sum, min and max combine easily from per-shard answers. An average must be combined as total sum over total count, never as the average of shard averages. Distinct counts and percentiles cannot be merged exactly; use mergeable sketches (HyperLogLog, t-digest) or compute them in the warehouse.

### Transactions across shards

Within one shard, the database gives you ACID transactions. Across shards, you have four choices, discussed fully in [[d4-distributed-transactions]]:

- **Avoid them by design.** The best answer most of the time. If a transfer moves money between two users on different shards, ask whether the business operation can be modelled as events on each side instead.
- **Two-phase commit (2PC).** A coordinator asks every shard to *prepare* (make the change durable but not visible, and hold its locks), then tells them all to *commit*. It gives atomicity across shards, but costs extra round trips, holds locks across them, and blocks participants if the coordinator fails at the wrong moment ([[d4-2pc]]). Vitess supports it as an option, and databases such as Spanner and CockroachDB run a commit protocol of this kind over consensus-replicated shards so the coordinator's failure does not block them.
- **Saga.** Split the operation into local transactions on each shard, each with a compensating action that undoes it; if step 3 fails, run the compensations for steps 2 and 1. No cross-shard locks and no blocking, but intermediate states are visible and you must design the compensations ([[d4-saga]]).
- **A distributed SQL database.** Spanner, CockroachDB, YugabyteDB and TiDB give serializable transactions across shards by combining consensus per shard with a distributed commit protocol and careful timestamps. The cost is latency (a transaction spanning regions waits on cross-region round trips) and buying into that system.

### Choosing an approach

| Need | Approach | Latency | Consistency | Cost and complexity | Failure behaviour |
|---|---|---|---|---|---|
| Hot-path read by a non-key field | Global index, updated asynchronously | One extra lookup | Index may lag | Index storage and pipeline | Lagging index returns stale matches |
| Occasional read by a non-key field | Scatter-gather over local indexes | Max of n shard latencies | Each shard's own | Load × n | One slow or down shard slows or fails the query |
| Join of related entities | Co-locate by a shared key | Local join | Full ACID | Design effort up front | Same as one shard |
| Analytics across everything | Warehouse via CDC | Seconds to minutes stale | Eventual | Separate system | OLTP unaffected by heavy queries |
| Atomic multi-shard write, rare | 2PC | Several round trips, locks held | Atomic | Coordinator and recovery logic | Blocks if coordinator dies at the wrong moment, unless it is replicated |
| Multi-step business process | Saga | Each step local | Eventually consistent, intermediate states visible | Compensations to design and test | Failed steps compensated; partial states visible |

```quiz
Q: An order service is sharded by user_id across 32 shards. The admin dashboard shows "the 50 most recent orders platform-wide" and refreshes every few seconds for 200 support agents. Database CPU is climbing on every shard. What is the best fix?
- [ ] Add OFFSET-based pagination so each shard returns fewer rows
- [ ] Re-shard by created_at so recent orders are on one shard
- [x] Serve the dashboard from a separate store fed by change data capture (or a small "recent orders" stream kept by a consumer), so the sharded store no longer receives a 32-way scatter-gather on every refresh
- [ ] Increase the number of shards to 64 so each does less work
> Every refresh asks all 32 shards, so the dashboard costs 32 queries per refresh times 200 agents. More shards makes that worse, and sharding by created_at would put every new order's write on one shard. A materialised "recent orders" view, maintained once from the change stream, answers the dashboard with one cheap read and removes the load from the transactional shards.
```

## Failure walkthroughs

### One shard's leader fails

Setup: 16 shards, each a leader with two followers in different zones, users hash-sharded by `user_id`, automatic failover with a 10-second detection timeout.

1. **t = 0** — Shard 7's leader machine dies. About 1/16 ≈ 6% of users have their data there.
2. **t = 0–10 s** — Writes for those users fail or wait; reads continue on shard 7's followers if the application allows slightly stale reads. The other 15 shards are entirely unaffected: this is the **blast-radius** benefit of sharding.
3. **t ≈ 10–15 s** — Shard 7's failover elects a follower, fences the old leader and updates the shard map entry (or the service address) for shard 7.
4. **t ≈ 15 s** — Routers that cached the old address get connection errors or a "not leader" reply, refresh their map and retry. Requests with idempotency keys retry safely.
5. **Afterwards** — A replacement follower is built for shard 7. If asynchronous replication was used, any writes acknowledged in the last moments before the crash may be lost ([[d4-replication]]).

What a scatter-gather query did during those 15 seconds matters too: any query that needed shard 7 failed or returned partial results, so 100% of those queries were affected even though only 6% of users were.

### A hot shard during a live event

1. A football final starts. The match's live page key and its comment thread are on shard 12. Requests to shard 12 jump to five times its normal rate.
2. Shard 12's CPU hits 100%, its p99 latency goes from 8 ms to 900 ms, and connection pools in the application fill with waiting requests for shard 12.
3. **Without isolation**, the application's shared connection pool fills with shard 12 requests, and requests for every other shard queue behind them: a hot shard becomes a whole-site outage. **With per-shard pools or bulkheads** ([[d7-bulkheads]]), only shard 12's requests slow down.
4. Mitigation in the moment: cache the live page with a 1-second lifetime and request coalescing, so the database sees about one read per second per cache node; rate-limit comment writes per match; and move the comment thread to salted sub-keys for the rest of the event.

### Resharding with a stale shard map

1. A migration moves key range R from shard 3 to new shard 17 and flips the shard map in the config store.
2. Router instance X missed the change notification (its watch connection had dropped) and keeps sending writes for R to shard 3.
3. Shard 3 accepts them, because nothing tells it that it no longer owns R. These writes are not on shard 17, the new source of truth. Users see their changes vanish.
4. **The fix is to make ownership checkable at the shard**: each shard stores which ranges it owns, with a version number (an epoch). The router sends its map version with each request; the shard rejects requests for ranges it no longer owns, or with an older epoch, returning a "moved" error that makes the router refresh. Redis Cluster's `MOVED` and Vitess's and MongoDB's version checks on routing metadata are this idea. It is the same principle as fencing tokens ([[d4-split-brain-fencing]]): never trust that the sender's view is current.

## In real systems

- **PostgreSQL** partitions tables within one server (range, list, hash) with partition pruning ([[c7-partitioning]]); it does not shard across servers by itself. **Citus** extends it into a sharded database with a distribution column, co-located tables, reference tables and distributed query planning.
- **Vitess** shards MySQL behind VTGate routers. A **vindex** maps a column to a keyspace id that picks the shard; resharding and table moves run online through VReplication with explicit traffic-switching steps. It was built at YouTube and is used by large MySQL users.
- **MongoDB** shards collections by a shard key, either ranged or hashed, into ranges (chunks) placed on shards by a balancer; `mongos` routers read the map from config servers. Since version 5.0 you can change a collection's shard key online (resharding), and since 4.4 you can refine a key by adding a suffix field.
- **Cassandra and ScyllaDB** hash the partition key (Murmur3 by default) onto a token ring with virtual nodes; the clustering columns order rows inside a partition. Large partitions (tens or hundreds of megabytes and up) are a well-known operational problem, so keys are often bucketed by time.
- **DynamoDB** hashes the partition key to internal partitions and splits them automatically as data and throughput grow. Each partition has documented throughput limits (about 3,000 read units and 1,000 write units per second at the time of writing), so a single hot key is throttled no matter how much table capacity is provisioned; adaptive capacity can shift capacity to busy partitions and isolate frequently accessed items, but cannot split one item.
- **Redis Cluster** maps keys to 16,384 hash slots with CRC16, assigns slots to primaries, redirects clients with `MOVED` and `ASK` during resharding, and supports hash tags for co-location.
- **Kafka** partitions each topic; the default partitioner hashes the message key modulo the partition count. Adding partitions is allowed but changes where existing keys map, breaking per-key ordering across the change, so topics are often created with room to grow ([[d5-ordering-partitions]]).

## Trade-offs and alternatives

| Option | Latency | Consistency | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Bigger single machine plus replicas | Lowest (everything local) | Full ACID on the leader | Rises steeply at the top end | Lowest | Leader failover affects everyone | Data and writes still fit; try this first |
| Functional partitioning (separate databases per domain) | Local within a domain | ACID within a domain | Moderate | Low | A domain's database fails alone | Different domains (users, orders, catalogue) load different tables |
| Application-level hash sharding | Single-shard for keyed requests | ACID per shard only | Moderate | High: routing, resharding, cross-shard work are yours | One shard down affects its key range | You need scale now on a familiar database and can own the tooling |
| Sharding middleware (Vitess, Citus) | As above, plus a router hop | Per shard; optional 2PC | Moderate | Moderate | Router tier must be redundant | MySQL or PostgreSQL at large scale with a team to run it |
| Managed partitioned NoSQL (DynamoDB, Cassandra) | Single-digit milliseconds by key | Per item or per partition; tunable | Pay per use or per node | Low to moderate for keyed access; high for anything relational | Partition-level throttling; automatic replica failover | Access patterns are known and key-based |
| Distributed SQL (Spanner, CockroachDB) | Consensus round trip per write; more across regions | Serializable across shards | Higher | Low for developers, moderate to operate | Minority side unavailable; automatic | You need relational transactions across shards and can pay the latency |

## Common mistakes

**Sharding too early.** A sharded system is permanently more complex. A single well-indexed database with replicas, a cache and archiving serves far more than most products need. Shard when an estimate shows you must, not because a diagram looks more impressive.

**Picking a shard key without listing the queries.** The key must come from the most frequent and most latency-sensitive access paths. Write the top ten queries first, then choose the key that makes most of them single-shard.

**Using a monotonic key in range partitions.** Auto-increment ids or timestamps as the range key send all writes to one shard. Hash them, prefix them with a spreading field, or use a compound key.

**Assuming hashing fixes hot keys.** Hashing spreads *distinct* keys; one celebrity key still lands on one shard. Hot keys need splitting, caching or design changes.

**Copying data and then switching.** Writes made during the copy are lost. Capture changes first, backfill with version checks, verify, then cut over.

**Letting shards trust a stale router.** After a move, the old owner must reject requests for ranges it no longer owns, or stale routers will write to the wrong place.

**Per-shard auto-increment ids.** Each shard generates 1, 2, 3, ... and ids collide across shards. Use globally unique ids: UUIDs, Snowflake-style ids, or ids that embed the shard number ([[d10-unique-id]]).

**One shared connection pool for all shards.** One slow shard can then exhaust the pool and stall every request. Isolate pools or limits per shard.

## Interview perspective

Partitioning comes up in almost every design that stores a lot: "your database can't keep up, what now?", "how would you shard this?", "what's your partition key?", "what happens when a celebrity posts?", "how do you add a shard without downtime?".

> [!INTERVIEW] What a strong answer sounds like
> "Orders are about 50,000 writes a second at peak and 10 TB growing 4 TB a year, which is beyond one primary, so I'd shard. The main queries are 'my orders' and 'this order', so I'd shard by user_id, hashed into 1,024 logical shards spread over 16 physical ones to start, and embed the logical shard in the order id so lookups by id go straight to the right place. Orders and order items share the key, so checkout stays a single-shard transaction. Merchant reporting doesn't include user_id, so it comes from a warehouse fed by CDC instead of scatter-gather. To grow, I move logical shards: change capture first, versioned backfill, verify, then flip the map, with shards rejecting requests for ranges they no longer own. Hot keys aren't a big risk for orders, but I'd still alert on any shard at twice the median load."

Questions you should expect, and what a strong answer covers:

- **"Range or hash?"** Access pattern first: range for ordered scans, hash for even writes, compound keys for both; name the monotonic-key trap.
- **"What's your shard key, and why?"** Cardinality, even distribution, query locality and co-location, immutability; show the top queries are single-shard; say what becomes scatter-gather and how you handle it.
- **"How do you add shards?"** Not `% N`; fixed logical partitions or consistent hashing; the online migration steps; throttling; how routers learn the new map.
- **"Explain consistent hashing."** The ring, clockwise ownership, about K/N keys moving, virtual nodes for balance and failure spread, replicas on successive distinct nodes, and a mention of hash slots or rendezvous hashing as alternatives.
- **"What about hot keys?"** Hashing does not help; split write-hot keys, cache and replicate read-hot keys, buffer counters, isolate big tenants, and detect them with per-key sampling.
- **"How do you query by another field / join / transact across shards?"** Local versus global secondary indexes, scatter-gather and its tail latency, co-location, reference tables, warehouses, and sagas or 2PC with their costs.

Follow-ups interviewers push on: "How many shards, in numbers?", "How long does adding a shard take?", "What does a user on the failed shard see?", "How does a request for an order id find its shard?", "What if one tenant is 30% of your data?" and "How do you keep email unique across shards?".

Mistakes that cost candidates: saying "shard the database" with no key; choosing a key that makes the main query scatter-gather; proposing `hash % N` and then adding nodes; claiming consistent hashing solves hot keys; ignoring how data moves during resharding; and confusing partitioning with replication.

## Practice

### Easy: how much moves?

A cache cluster has 9 nodes holding 18 million keys. (a) With `hash(key) % N`, roughly how many keys move when a tenth node is added? (b) With a consistent-hashing ring and enough virtual nodes for good balance? (c) With the ring, a node fails instead. How many keys move, and where to?

> [!HINT] Hint
> With modulo, a key stays only if its remainder is unchanged, about 1 in N + 1 of the time. With a ring, only the new node's share, or the failed node's share, moves.

> [!HINT] Solution
> (a) About 9/10 of the keys move: 18M × 0.9 ≈ **16.2 million**. (b) The new node should end up with 1/10 of the keys, and only those move: **about 1.8 million**, all of them coming from the existing nodes and going to the new one. (c) The failed node held about 18M / 9 = **2 million** keys; only those move, and with virtual nodes they spread across the 8 survivors, roughly 250,000 each, rather than all landing on one neighbour. No other key changes node.

### Medium: shard a chat service

A chat app has 50 million daily users, 2 billion messages per day, an average message of 300 bytes including metadata, and keeps messages forever. The main queries are "the latest 50 messages in this conversation" and "older messages in this conversation, page by page". Some group conversations have a million members and decades-long histories are expected. (1) Choose a partition key and sort key. (2) Estimate storage growth per year and the number of shards needed after 3 years if each shard should hold at most 2 TB and has 3 replicas. (3) What problem does a very large conversation cause, and how do you fix it?

> [!HINT] Hint
> Both queries fix the conversation and want time order. Remember replication when counting machines, and look at the partition, not only the shard, for the large conversation.

> [!HINT] Solution
> (1) Partition key `conversation_id` (hashed), sort key message time or a time-ordered message id, descending. Both queries become a single-partition ordered read: the latest 50, then "older than this cursor".
>
> (2) 2 × 10⁹ messages × 300 B = 600 GB per day; × 365 ≈ **219 TB per year**, about 657 TB after 3 years (ignoring compression and indexes, which roughly cancel in a first estimate). At 2 TB per shard: 657 / 2 ≈ 329, so plan about **350–400 shards** (round up for headroom and growth), each with 3 replicas, so about 1,000–1,200 storage nodes' worth of shard replicas. Write rate: 2 × 10⁹ / 86,400 ≈ 23,000 messages per second on average, perhaps 70,000 at peak, which is tiny per shard; storage drives the count.
>
> (3) A huge, long-lived conversation makes one *partition* enormous: it cannot be split across shards, compaction and repair of it are slow, and its reads and writes all hit one replica set. Fix it by **bucketing**: partition key `(conversation_id, time_bucket)`, for example one bucket per week (or per fixed number of messages for busy conversations). The latest messages are in the current bucket; paging back walks to earlier buckets. Partitions now stay bounded in size, and old buckets for one conversation spread across shards. For read load on a huge group's latest messages, add a cache of the recent page.

### Hard: reshard a live payments ledger

A payments service stores account balances and ledger entries in 8 MySQL shards using `shard = account_id % 8`, at 12,000 writes per second. You must move to 32 shards without downtime and without ever losing or double-applying a ledger entry. Transfers between two accounts on different shards currently use a saga. Design the migration: the new placement scheme, the order of steps, how you guarantee ledger correctness during the move, how routers switch, how you would detect a problem and roll back, and how you will avoid repeating this pain next time.

> [!HINT] Hint
> Pick a scheme that makes this the last time the key-to-partition function changes. Ledger entries are append-only with ids, which helps. Think about what makes a write to the old shard after cutover impossible, and what you compare to prove the copy is right.

> [!HINT] Solution
> **New scheme**: hash `account_id` into 4,096 logical shards (a fixed function that never changes again) and map logical shards to 32 physical shards in a versioned shard map in etcd. Future growth moves logical shards; the key function stays.
>
> **Order of steps**: (1) Stand up the 32 new shards with the schema. (2) Start **change data capture** from each old shard's binary log into a migrator that applies each row change to the new shard computed by the new scheme. CDC rather than application dual writes, because ledger writes may come from several code paths and must not be missed. (3) **Backfill** from a consistent snapshot of each old shard, recording the binary log position of the snapshot, then apply CDC changes from that position onward, so every change is applied exactly once in log order. Ledger entries are inserted with their original primary keys, so a replayed insert is a duplicate-key no-op (idempotent), and balance rows carry a version so older updates never overwrite newer ones. (4) **Verify continuously**: per account, the balance must equal the sum of its ledger entries on the new shard; per logical shard, row counts and checksums over ledger entry ids must match the old side; shadow-read balances from both sides and alert on any difference.
>
> **Cutover**: move a few logical shards at a time, starting with internal test accounts. For each batch: pause writes to those accounts briefly (a few hundred milliseconds, with clients retrying under idempotency keys), wait until CDC has applied everything up to the current log position, bump the epoch for those logical shards in the shard map, and resume. Each physical shard stores the logical shards and epochs it owns and **rejects** writes carrying an older epoch, so a router with a stale map cannot write to the old location. Reads switch with writes, since balances must be read where they are written.
>
> **Sagas in flight**: make every saga step idempotent with a step id, so a step retried after cutover is recognised on the new shard; pause new sagas for an account during its brief cutover.
>
> **Rollback and next time**: keep reverse CDC from new to old for a week so flipping the map back is safe, and roll back automatically if the balance-equals-ledger check fails. With fixed logical shards and a versioned map, future growth is moving logical shards with the same tooling, never changing the key function again.

## Quick revision {#quick-revision}

- Partitioning (sharding) splits data so each machine holds and serves a subset; replication copies the same data. Real systems do both: each shard is a replica set.
- Shard only when one machine plus replicas, caching and archiving cannot cope (data size, write rate, working set, isolation). Costs: scatter-gather queries, cross-shard joins and transactions, per-shard uniqueness, multiplied operations.
- Three questions: placement (key to partition), routing (routing tier, any node forwards, or partition-aware client; shard map in a consistent store, cached), rebalancing.
- Range: ordered scans cheap; monotonic keys make the last partition hot; split dynamically. Hash: even spread; range scans hit every shard. Compound key: hash the partition key, sort by the clustering key. Directory: flexible, a cached dependency. Geographic: residency and latency.
- Shard key: high cardinality, even data and traffic, main queries include it, co-locate what is read or transacted together, immutable, not monotonic for range. Local secondary index = scatter-gather reads; global index = extra write, often asynchronous.
- Hot keys: hashing cannot spread one key. Split write-hot keys into sub-keys (reads must sum them; sub-keys can collide); cache and replicate read-hot keys; buffer counters; isolate giant tenants; detect with per-key sampling.
- `hash % N` moves about N/(N + 1) of keys on resize. Use fixed logical partitions (slots), dynamic splitting, or consistent hashing.
- Online migration: capture changes first (CDC preferred over dual writes), versioned backfill, verify (counts, checksums, shadow reads), cut over reads then writes with epochs, keep a way back, clean up.
- Consistent hashing: key goes to first token clockwise; join or leave moves about K/N keys; replicas on next distinct nodes. Alternatives: Redis 16,384 slots with CRC16 and hash tags, rendezvous hashing, jump hash.
- Virtual nodes: many tokens per node; imbalance falls roughly as 1/√T; spreads a failed node's load; weights heterogeneous machines. Costs: more ranges to repair and worse tolerance of simultaneous failures; Cassandra 4.0 default 16 tokens with a smart allocator. Bounded loads cap any node at c × average by skipping full nodes.
- Scatter-gather latency = slowest shard: P(slow) = 1 − (1 − p)ⁿ. Merge top-k per shard; use cursors, not offsets. Combine sums and counts, not averages.
- Cross-shard writes: avoid by co-location, else saga, 2PC or distributed SQL.

## Key takeaways {#key-takeaways}

- Partitioning is how a data system grows past one machine for storage and writes; it is a permanent complexity cost, so estimate before you shard.
- The shard key decides almost everything: choose it from the main queries so they hit one shard and so related data is co-located.
- Range partitioning favours ordered scans and risks hot tails; hash partitioning spreads load and gives up ordering; compound keys combine them.
- Hot keys are a per-key problem no placement scheme solves; split, cache, buffer or redesign.
- Never resize with `hash % N`; use fixed logical partitions or consistent hashing with virtual nodes, and move data with change capture, versioned backfill, verification and fenced cutover.
- Anything that crosses shards (secondary lookups, joins, aggregates, transactions) costs load, tail latency or consistency; design hot paths to avoid it and send the rest to specialised stores.
