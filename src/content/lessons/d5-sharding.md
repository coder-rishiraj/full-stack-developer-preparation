---
summary: Sharding splits one database's data across many independent databases so that writes, storage and load can grow beyond a single machine. This lesson teaches how to decide whether you need it, how to choose a shard key and partitioning scheme, how to find and cool hot shards, how requests find the right shard, how to query by fields other than the shard key, and how to change schemas and move data between shards without downtime.
difficulty: advanced
minutes: 115
objectives:
  - Decide with capacity arithmetic whether a workload needs sharding, and which cheaper steps come first
  - Choose a shard key and a partitioning scheme (range, hash, list, directory) for a workload, and predict its balance, range-query cost and cross-shard traffic
  - Detect hot partitions and apply the right mitigation (key salting, splitting, isolation, caching) with its read-side cost
  - Design shard routing with logical shards, a versioned shard map and stale-map handling
  - Compare local and global secondary indexes, and plan online schema changes and live shard moves with backfill, change capture, verification and cutover
---

## Introduction

Every database server has limits: how many writes per second its disks and CPUs can absorb, how much data its storage can hold, how much of the working set fits in memory, how many connections it can serve. Indexes, bigger hardware, caches and read replicas push those limits a long way. But replicas copy *all* the data and *all* the writes to every machine, so they cannot help when the writes themselves, or the total data, outgrow one primary. At that point the only option is to **split the data**: give each machine responsibility for a part of it.

**Sharding** is splitting a dataset horizontally, by rows, across multiple independent database servers called **shards**, so each holds only a subset of the data and handles only the traffic for that subset. User 17's rows live on shard 3; user 18's on shard 6. Each shard is usually itself replicated for availability ([[d5-db-replication]]). Done well, sharding lets write capacity and storage grow almost linearly with the number of shards. Done badly, it produces one shard on fire while the others idle, queries that must ask every shard, transactions that cannot be atomic and migrations that take months.

The general ideas of partitioning (range versus hash, consistent hashing, rebalancing) are introduced in [[d4-partitioning]]. This lesson is about **sharding a real database in production**: when to do it, how to pick the key that every later decision depends on, how to keep load balanced, how the application finds the right shard, how to support queries on other fields, and how to change the layout while the system keeps running.

## Before you start

- **Partitioning concepts** — range and hash partitioning, consistent hashing, rebalancing. See [[d4-partitioning]], [[d4-range-hash-partitioning]] and [[d4-consistent-hashing]].
- **Replication** — each shard is normally a primary with replicas. See [[d5-db-replication]].
- **Data modelling from access patterns** — the shard key comes from the queries. See [[d5-access-patterns]].
- **Indexes and transactions in one database** — what you lose when data spans databases. See [[c7-indexes]] and [[c7-transactions]].
- **Table partitioning inside one server** — PostgreSQL's declarative partitioning, a cheaper relative of sharding. See [[c7-partitioning]].

## The intuition: a library that outgrew its building

A city library keeps every book in one building. As the collection grows, they add shelves, then a basement, then a mezzanine. Eventually the building is full and the queue at the desk goes out the door. They open branches. Now they must decide **which books go to which branch**.

Option one, **by author surname**: A–F in the north branch, G–M east, and so on. Finding every book by authors starting with "Mc" means one branch. But a hugely popular new author whose name starts with S floods the south branch with visitors, and every new author named Smith adds to the same shelf. That is **range partitioning** and its **hot spots**.

Option two, **by a scrambled code**: each book's catalogue number is put through a formula that assigns a branch at random but repeatably. Every branch gets the same share of books and visitors. But "all books by authors starting with Mc" now means visiting every branch. That is **hash partitioning**.

Option three, **a central catalogue**: a card index in the town hall says which branch holds each book. Books can be moved one at a time, and the popular author can get a branch of their own. But everyone must check the catalogue first, and if the town hall burns down nobody can find anything. That is **directory-based partitioning** and its **metadata dependency**.

Whichever they choose, some questions get harder: "how many books in total are about cooking?" means asking every branch and adding up; "borrow a book from north and return one to east in one transaction" needs both branches to agree. And when a fifth branch opens, some books must move while borrowers keep borrowing. Those are **cross-shard queries**, **cross-shard transactions** and **online resharding**, the rest of this lesson.

## When to shard, and when not yet

Sharding is expensive in engineering time and permanently raises the complexity of everything that touches the database. Before sharding, work through the cheaper steps, roughly in this order: fix slow queries and add the right indexes; scale the primary up; move reads to replicas ([[d5-read-replicas]]); cache hot reads ([[d5-caching]]); archive or move cold data; partition big tables inside the server ([[c7-partitioning]]); split unrelated tables into separate databases by function (**vertical partitioning** or **federation**: users in one database, billing in another). Only when a single logical dataset still outgrows one primary does horizontal sharding pay for itself.

The trigger is almost always one of three numbers:

- **Write throughput**: sustained writes the primary cannot absorb with acceptable latency, even after tuning.
- **Data size**: total data (or its growth rate) beyond what one server holds or can back up and restore within your recovery objectives. Restore time matters: a 20 TB database that takes 30 hours to restore from backup may violate the RTO long before disks are full.
- **Working set**: the hot data no longer fits in memory, and disk reads dominate latency.

### A worked estimate

A messaging product expects, in 18 months, 40 million daily active users, each sending 30 messages and generating 300 other small writes (read receipts, reactions, presence updates). Assume peak traffic is 3 times the daily average, each write about 500 bytes including index overhead, and that a tuned primary on the largest instance the team will run handles about 15,000 sustained writes per second with headroom.

1. Writes per day = 40,000,000 × 330 ≈ 13.2 billion. Average ≈ 13.2 × 10⁹ / 86,400 ≈ 153,000 per second. Peak ≈ 460,000 per second.
2. Shards needed for writes at peak = 460,000 / 15,000 ≈ 31. With headroom for growth and uneven load (target 60% utilisation), about 30.6 / 0.6 ≈ **51 shards**.
3. Storage per day ≈ 13.2 × 10⁹ × 500 bytes = 6.6 TB, before replicas. Even if receipts and presence expire after 30 days, the retained messages alone (40,000,000 × 30 × 500 bytes ≈ 600 GB per day, about 220 TB per year) far exceed one server.

Both numbers say "shard", and say it early. Contrast an online shop with 1 million orders per day: about 12 orders per second on average, a few hundred row writes per second at peak, a few terabytes per year. One primary with replicas is fine for years, and sharding it would be pure cost.

> [!TIP] Shard by arithmetic, not by fear
> If your estimate is under one primary's capacity by a comfortable margin for the next two years, do not shard. Do choose primary keys that would make good shard keys later (for example, globally unique ids rather than per-table auto-increment counters), which keeps the option cheap.

## The anatomy of a sharded database

```mermaid title="A sharded database with a routing layer"
flowchart TB
  APP["Application servers"] --> RT["Router (library, proxy or coordinator)"]
  RT --> MAP[("Shard map: logical shard to database, versioned")]
  RT --> S0["Shard 0: primary + replicas"]
  RT --> S1["Shard 1: primary + replicas"]
  RT --> S2["Shard 2: primary + replicas"]
  RT --> S3["Shard 3: primary + replicas"]
  MAP -.->|"changes pushed or polled"| RT
```

What to notice: the application no longer talks to "the database". It talks to a router that computes, for each query, which shard or shards hold the data, using a shard map stored somewhere highly available. Every shard is a complete, ordinary database with its own replicas, backups and failover. A sharded system is many databases plus the routing and metadata that make them look like one.

The rest of the lesson follows the decisions in this picture: how rows are assigned to shards (partitioning), what happens when that assignment is uneven (hot partitions), how the router works (routing and metadata), how queries on other fields are served (global secondary indexes) and how the assignment changes over time (online migrations).

## Data Partitioning {#d5-data-partitioning}

**Data partitioning** is dividing a dataset into disjoint pieces, called **partitions** (or **shards** when they live on different servers), using a rule that maps each record's **partition key** to exactly one piece. The rule decides almost everything about how a sharded system behaves: which queries touch one partition and which touch all of them, whether load spreads evenly, and how painful it is to add capacity.

### Three words that are often mixed up

- **Partitioning** is the general idea: split data by a key. It can happen inside one database server, where PostgreSQL's `PARTITION BY RANGE (created_at)` splits a table into monthly child tables on the same machine ([[c7-partitioning]]). That improves maintenance (drop a month instead of deleting millions of rows) and lets queries skip irrelevant partitions (**partition pruning**), but adds no capacity.
- **Sharding** is partitioning across servers, for capacity.
- **Replication** is copying the same data to several servers. Sharding and replication are combined: each shard is replicated.

### The partitioning schemes

**Range partitioning** assigns contiguous key ranges to partitions: users A–F, G–M; or orders from January, February. Neighbouring keys live together, so range scans ("orders for customer 42 from last week", "all events between 10:00 and 11:00") touch one or a few partitions. The danger is uneven load: if keys arrive in order, such as timestamps or auto-increment ids, every new write lands in the newest range. HBase, Bigtable, MongoDB's ranged shard keys, CockroachDB and Spanner use range partitioning, splitting ranges automatically when they grow too large or too busy.

**Hash partitioning** applies a hash function to the key and assigns hash values to partitions, so keys scatter evenly regardless of their order. Load and data spread well; range queries over the key now touch every partition. The naive form, `hash(key) mod N`, has a severe problem: changing N moves almost every key (see the migrations section). Real systems hash into a fixed, large number of buckets or use **consistent hashing**, which moves only about 1/N of the keys when a node is added ([[d4-consistent-hashing]]). Cassandra, DynamoDB, Redis Cluster (16,384 hash slots) and Vitess (a hashed "keyspace id" split into ranges) all hash.

**List (or value) partitioning** assigns explicit values to partitions: `region IN ('EU')` to the EU shard. Its most important production use is **geo-partitioning**: placing each user's data in their home region for latency and data-residency rules.

**Directory-based partitioning** stores an explicit mapping from key (or key group) to shard in a lookup table. Any assignment is possible, so a large tenant can be moved alone, but every request needs the mapping (cached, in practice), and the directory becomes critical infrastructure. Most mature sharded systems are a hybrid: hash or range keys into many **logical shards**, then a small directory maps logical shards to physical databases. The routing section develops this.

The simulation below makes the range-versus-hash trade-off concrete. Orders have increasing ids, 100 million so far, split over 4 shards either by id range (25 million ids each) or by a hash of the id. It measures where today's 200,000 new orders land and how many shards a range query over the most recent 10,000 ids touches.

```js title="range-vs-hash.js"
// Orders get increasing ids (100,000,000 so far). Split them over 4 shards two ways:
// by id range, or by a hash of the id. Then look at where today's writes land and
// what a range query ("ids 99,990,000 to 99,999,999") has to touch.
function fnv1a(n) {
  let h = 0x811c9dc5;
  for (const c of String(n)) { h ^= c.charCodeAt(0); h = Math.imul(h, 0x01000193) >>> 0; }
  return h;
}
const SHARDS = 4;
const byRange = id => Math.min(SHARDS - 1, Math.floor(id / 25_000_000)); // 25M ids each
const byHash = id => fnv1a(id) % SHARDS;

const todaysWrites = [];
for (let id = 99_000_000; id < 99_000_000 + 200_000; id++) todaysWrites.push(id);
const rangeQuery = [];
for (let id = 99_990_000; id < 100_000_000; id++) rangeQuery.push(id);

for (const [name, shardOf] of [['range', byRange], ['hash', byHash]]) {
  const load = new Array(SHARDS).fill(0);
  for (const id of todaysWrites) load[shardOf(id)]++;
  const touched = new Set(rangeQuery.map(shardOf)).size;
  const pct = load.map(n => `${Math.round((100 * n) / todaysWrites.length)}%`).join(' ');
  console.log(`${name.padEnd(5)} | share of today's writes per shard: ${pct.padEnd(15)} ` +
    `| shards touched by the range query: ${touched}`);
}
```

```output
range | share of today's writes per shard: 0% 0% 0% 100%   | shards touched by the range query: 1
hash  | share of today's writes per shard: 25% 25% 25% 25% | shards touched by the range query: 4
```

With range partitioning, **100% of today's writes hit one shard**, the one holding the newest range, while the other three handle nothing; the range query touches one shard. With hashing, writes spread 25% to each shard, but the same range query must visit all four. Neither is wrong in general: it depends on which matters more, write balance or range locality. The common resolution is a **compound key**: hash on one part to spread load, and keep a range on another part for locality. For example, partition by `hash(customer_id)` and, inside each customer's data, sort by `created_at`. "Customer 42's orders last week" is then one partition and one range, and new orders from different customers spread across all partitions.

### Choosing the shard key

The shard key is the most consequential decision in a sharded design, because it is expensive to change later. A good shard key has five properties:

1. **High cardinality**: many distinct values, far more than the number of shards, so data can be divided finely. A boolean or a country code cannot spread over 64 shards.
2. **Even distribution of data and traffic**: no single value, and no small set of values, dominates writes or reads.
3. **Alignment with the main access patterns**: the most frequent queries include the key, so they go to one shard. This is the property most often sacrificed by accident.
4. **Colocation of data that is used together**: rows that must be read together or updated in one transaction share the key, so they live on the same shard. If orders, order lines and payments are all keyed by `customer_id`, a customer's checkout is a single-shard transaction.
5. **Stability**: the key of a record does not change. Changing it means moving the record between shards.

Typical choices:

| Workload | Good shard key | Why | What becomes hard |
|---|---|---|---|
| Multi-tenant SaaS | `tenant_id` | Every query is scoped to a tenant; a tenant's data is colocated, so joins and transactions stay local | One huge tenant can outgrow a shard (isolate it); cross-tenant analytics |
| Consumer social or messaging app | `user_id` or `conversation_id` | Most reads are "my data" or "this conversation" | Queries across users (search, global feeds) need other stores |
| E-commerce orders | `customer_id` | "My orders" and checkout are single-shard | Merchant or product views need a secondary index or another store |
| Time series and logs | (`source_id`, time bucket) | Writes spread by source; reads are by source and time range | Global queries across all sources for one minute |
| Location services | Geographic cell (geohash or S2 cell) plus sub-key | Nearby objects are colocated | Dense cities create hot cells |

Bad choices recur in every incident review: `created_at` or an auto-increment id alone (all new writes on one shard), `status` or `country` (too few values, very uneven), a random UUID when the main query is "all items for user X" (perfectly balanced, but every user query scatters), and anything mutable.

### Partitioning within a shard

Sharding and in-server partitioning combine well. A messages table sharded by `conversation_id` can also be partitioned by month *inside* each shard, so old months are detached and archived cheaply, and recent-message queries only scan the current month's partition. Bounding partition sizes with time buckets is also how wide-column stores keep partitions from growing without limit ([[d5-wide-column]]).

```quiz
Q: A ride-hailing service shards its trips table by `city_id`, because most queries filter by city. Within weeks, the shard holding the largest city is overloaded while shards for small cities are idle. What is the best change?
- [ ] Switch to sharding by a random UUID so load is perfectly even
- [x] Shard by a higher-cardinality key such as `trip_id` hashed (or rider/driver id), and serve per-city queries from an index or analytics store
- [ ] Add read replicas to the big city's shard
- [ ] Use range partitioning on `city_id` instead of hash
> City has low cardinality and extreme skew: one city can have a thousand times the trips of another, and no hashing of city_id can split a single city across shards. Hashing a high-cardinality key that real queries use (trip id for trip lookups, rider or driver id for their histories) spreads writes, and per-city views move to a secondary index or analytics store. A random UUID that no query uses would balance load but make every lookup scatter. Replicas do not add write capacity, and range-partitioning city ids keeps the same skew.
```

## Hot Partitions {#d5-hot-partitions}

A **hot partition** (also called a **hot shard** or, when one key causes it, a **hot key**) is a partition that receives far more traffic or data than the others, so it saturates while the rest of the cluster has spare capacity. Sharding only multiplies capacity if load spreads; a cluster of 64 shards where one takes 30% of writes has the write capacity of about 3 shards, not 64. Hot partitions are the most common way sharded systems fail in production.

### Where heat comes from

- **Skewed keys**: real-world popularity follows a power law. A celebrity's profile, a viral post, a flash-sale product, the largest tenant, the default "general" channel.
- **Monotonic keys**: timestamps and sequential ids concentrate all new writes in the newest range under range partitioning, as the simulation above showed.
- **Low-cardinality keys**: a key with few values cannot spread over many partitions.
- **Time-correlated bursts**: every client refreshing at the top of the hour, a scheduled job processing "today's" partition, a sports final.
- **Accidental funnels**: a global counter (`total_signups`), a single "latest" key that every request reads, a lock row taken by every transaction.

### Detecting them

Cluster-wide averages hide hot partitions: a dashboard showing 35% average CPU can contain one shard at 100%. Monitor **per-shard and per-partition** metrics (requests per second, CPU, latency percentiles, throttling, queue depth, storage) and alert on **skew**, the ratio of the busiest shard to the average. Track the **top keys** by request count; Redis has `--hotkeys` (with an LFU eviction policy) and `MONITOR`-based sampling, DynamoDB's CloudWatch Contributor Insights lists the most-accessed keys, and application-level sampling of keys works everywhere. Throttling errors concentrated on one partition key are the classic DynamoDB symptom: each partition serves at most about 3,000 read units and 1,000 write units per second, so a single hot key is capped there no matter how much table capacity you buy.

### Cooling them

The right fix depends on whether the heat is in writes or reads, and on whether one key or a key range is hot.

**Split the key (salting or write sharding).** For a hot *write* key such as a counter, spread its writes over K sub-keys, `likes:42#0` to `likes:42#15`, choosing one at random (or by hashing the writer's id) per write. Reads must now gather all K sub-keys and combine them. The simulation below models 1 million "like" writes to 10,000 posts whose popularity follows a Zipf-like curve, hashed over 8 shards, first as is and then with the 10 hottest posts salted into 16 sub-keys each.

```js title="salting.js"
// 1,000,000 "like" writes spread over 10,000 posts, 8 shards, hashed by post id.
// Popularity follows a Zipf-like curve: post 1 is far more popular than post 1,000.
// Then the hottest posts' like counters are split into 16 salted sub-keys.
function mulberry32(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
function fnv1a(s) {
  let h = 0x811c9dc5;
  for (const c of s) { h ^= c.charCodeAt(0); h = Math.imul(h, 0x01000193) >>> 0; }
  return h;
}
const POSTS = 10_000, SHARDS = 8, WRITES = 1_000_000;
// Zipf weights 1/rank^1.1, turned into a cumulative table for sampling.
const cum = []; let total = 0;
for (let r = 1; r <= POSTS; r++) { total += 1 / r ** 1.1; cum.push(total); }
function samplePost(rand) {
  const x = rand() * total; let lo = 0, hi = POSTS - 1;
  while (lo < hi) { const m = (lo + hi) >> 1; if (cum[m] < x) lo = m + 1; else hi = m; }
  return lo + 1;
}
function run(saltTop, buckets) {
  const rand = mulberry32(99);             // the same workload in both runs
  const saltRand = mulberry32(5);          // separate stream for choosing a sub-key
  const load = new Array(SHARDS).fill(0);
  const counts = new Map();
  for (let i = 0; i < WRITES; i++) {
    const post = samplePost(rand);
    // Hot posts: pick one of `buckets` sub-keys at random, e.g. likes:1#7
    const key = post <= saltTop
      ? `likes:${post}#${Math.floor(saltRand() * buckets)}`
      : `likes:${post}`;
    load[fnv1a(key) % SHARDS]++;
    counts.set(key, (counts.get(key) ?? 0) + 1);
  }
  const max = Math.max(...load), avg = WRITES / SHARDS;
  // Reading post 1's total now means summing its sub-keys.
  let post1 = 0, keysRead = 0;
  for (const [k, v] of counts) if (k === 'likes:1' || k.startsWith('likes:1#')) {
    post1 += v; keysRead++;
  }
  return { max, ratio: (max / avg).toFixed(2), post1, keysRead,
           share: (load.map(n => (100 * n / WRITES).toFixed(0) + '%')).join(' ') };
}
const plain = run(0, 1), salted = run(10, 16);
console.log(`no salting : busiest/average ${plain.ratio} | per shard ${plain.share}`);
console.log(`             post 1 = ${plain.post1} likes, read from ${plain.keysRead} key`);
console.log(`salt top 10: busiest/average ${salted.ratio} | per shard ${salted.share}`);
console.log(`             post 1 = ${salted.post1} likes, read from ${salted.keysRead} keys`);
```

```output
no salting : busiest/average 1.93 | per shard 9% 11% 24% 10% 12% 9% 11% 14%
             post 1 = 151533 likes, read from 1 key
salt top 10: busiest/average 1.10 | per shard 11% 14% 13% 11% 13% 13% 13% 13%
             post 1 = 151533 likes, read from 16 keys
```

Without salting, the busiest shard takes 24% of all writes, 1.93 times its fair share of 12.5%, because post 1 alone receives about 15% of all likes and hashes to that shard. With the hottest posts salted, the busiest shard falls to 1.10 times average. The cost is on the read side: post 1's count now needs 16 key reads summed, though the total, 151,533, is unchanged. Salting is a trade: **cheaper writes for more expensive reads**, worthwhile when writes dominate (counters, append logs) and wasteful when reads dominate. Salt only the keys that need it, and remember that salting destroys per-key ordering: if events for post 1 must be processed in order, spreading them over 16 partitions breaks that.

**Aggregate before writing.** Buffer increments in application memory or a queue and write one combined update per second per key. A counter receiving 50,000 increments per second becomes one write per second per application server.

**Cache hot reads.** For a key that is read far more than written (a celebrity's profile, a product page during a sale), put it in a cache or CDN ([[d5-cache-stampede]] covers protecting the source when it expires), or replicate it to several cache nodes so no single node holds it.

**Split hot ranges.** For range-partitioned systems, split a busy range at its midpoint and move half to another node. Bigtable, HBase, CockroachDB and Spanner split ranges automatically based on load as well as size; MongoDB splits chunks and its balancer moves them.

**Isolate the whale.** Give the largest tenant or the hottest key a dedicated shard (directory-based routing makes this a metadata change), or sub-shard that tenant by a second key.

**Change the key.** If heat comes from a monotonic key, add a hashed prefix or choose a different key. If writes are naturally time-ordered, a compound key such as (`device_id`, time) spreads writes across devices.

**Limit and shed.** Rate-limit abusive or runaway clients per key, and degrade gracefully for one hot entity ("like counts are delayed") rather than letting it take down the shard that also serves thousands of normal users.

```quiz
Q: A leaderboard stores each game's top scores in one Redis sorted set per game, and the launch-day game's key receives 120,000 updates per second, overloading one Redis Cluster node. Which fix fits best?
- [ ] Add more nodes to the Redis Cluster so slots are spread more widely
- [x] Split the game's sorted set into several sub-sets (for example by player-id hash), each holding its own top N, and merge the per-sub-set top N on read
- [ ] Switch the key to a hash tag so all game keys go to the same slot
- [ ] Increase the key's TTL so it is evicted less often
> A single key lives in one hash slot on one node, so adding nodes cannot split it. Sharding the sorted set by player spreads updates over several keys on different nodes; the global top 100 is the top 100 of the union of each sub-set's top 100, which is a cheap merge on read. Hash tags force keys onto the same slot, the opposite of what is needed, and TTL is unrelated to write load.
```

## Shard Routing & Metadata {#d5-shard-router}

**Shard routing** is the step that takes a query, works out from its shard key which shard (or shards) hold the data, and sends it there. The router depends on **shard metadata**: the authoritative mapping from keys to shards, plus each shard's current primary and replicas. Routing is invisible when it works and catastrophic when it is wrong: a write sent to the wrong shard silently creates data that later reads never find.

### Where routing happens

| Approach | How it works | Examples | Pros | Cons |
|---|---|---|---|---|
| **Client library** | The application computes the shard and connects directly | Custom libraries in many large companies; Redis Cluster clients (`MOVED` redirects teach the client) | No extra hop; simple to start | Every service, language and script must share the logic and the map; map updates reach many clients |
| **Proxy** | Clients connect to a proxy that speaks the database protocol and routes | Vitess `vtgate` (MySQL), ProxySQL, MongoDB `mongos`, Twemproxy | Applications see one database; central control of routing and resharding | An extra network hop; the proxy tier must scale and be highly available |
| **Coordinator node** | A database node plans the query and fans it out to shards | Citus coordinator (PostgreSQL), distributed SQL databases | Full SQL, including distributed joins and transactions | Coordinator capacity; cross-shard queries are easy to write and expensive to run |
| **Built into the database** | Every node can route; clients connect anywhere | Cassandra (token-aware drivers send directly to a replica), CockroachDB, DynamoDB | Transparent to applications | Less control; the database's own partitioning rules apply |

### Logical shards and the shard map

The most important routing design pattern is the **two-level map**: keys map to a fixed, large number of **logical shards** (also called buckets, virtual shards, slots or vnodes), and a small table maps logical shards to physical databases.

**logical shard = hash(key) mod L**, where L is fixed forever (for example 1,024 or 4,096), and **physical database = shard_map[logical shard]**.

Because L never changes, a key's logical shard never changes. Adding capacity means moving whole logical shards from one database to another and updating the map, without recomputing anything for individual keys. Instagram's early PostgreSQL sharding used several thousand logical shards on a few physical servers; Notion's 2021 sharding of PostgreSQL used 480 logical shards over 32 physical databases; Redis Cluster's 16,384 hash slots and Vitess's keyspace-id ranges are the same idea. Choose L large enough to allow growth to the largest number of physical databases you can imagine, with several logical shards per database for balancing, and small enough that per-logical-shard overhead (separate schemas or tables, if you implement them that way) stays manageable.

The shard map lives in a strongly consistent, highly available store: etcd, ZooKeeper or Consul, MongoDB's config server replica set, Vitess's topology server. Routers cache it, because looking it up on every query would make the metadata store a bottleneck and a single point of failure.

### Stale maps

Caching creates the central routing problem: when a logical shard moves, some routers still have the old map. The standard solution has three parts:

1. **Version the map**: every change increments a version (an "epoch").
2. **Make shards authoritative about what they own**: a database rejects requests for logical shards it does not currently own, with an error that says so. MongoDB shards answer `StaleConfig`; Redis Cluster nodes answer `MOVED` with the new location.
3. **Refresh and retry**: a router that is rejected refreshes its map and retries, once or a few times.

The simulation below implements that protocol: 16 logical shards on two databases, two routers with cached maps, and a move of one logical shard to a new database.

```js title="versioned-shard-map.js"
// Shard routing with a versioned map. Keys hash to one of 16 logical shards; the map
// says which physical database holds each logical shard. Routers cache the map.
// An operator moves one logical shard to a new database, db-c; routers that cached
// the old map must find out.
function fnv1a(s) {
  let h = 0x811c9dc5;
  for (const c of s) { h ^= c.charCodeAt(0); h = Math.imul(h, 0x01000193) >>> 0; }
  return h;
}
const LOGICAL = 16;
const logicalOf = key => fnv1a(key) % LOGICAL;

// The authoritative map lives in a metadata store (etcd, ZooKeeper, a config DB).
const metadata = { version: 7, owner: {} };
for (let s = 0; s < LOGICAL; s++) metadata.owner[s] = ['db-a', 'db-b'][s % 2];

// Each database knows which logical shards it currently owns and at which map version.
const dbs = { 'db-a': new Set(), 'db-b': new Set(), 'db-c': new Set() };
for (const [s, db] of Object.entries(metadata.owner)) dbs[db].add(Number(s));

function makeRouter(name) {
  let cache = structuredClone(metadata);
  return function route(key) {
    const s = logicalOf(key);
    for (let attempt = 1; attempt <= 2; attempt++) {
      const db = cache.owner[s];
      if (dbs[db].has(s))
        return `${name}: ${key} -> logical ${s} -> ${db} (map v${cache.version}` +
          `${attempt > 1 ? ', after refresh' : ''})`;
      // The database rejects a shard it no longer owns ("stale routing").
      // The router refreshes its map and retries once.
      cache = structuredClone(metadata);
    }
    return `${name}: ${key} -> failed`;
  };
}
const r1 = makeRouter('router-1'), r2 = makeRouter('router-2');
const key = 'user:42', moving = logicalOf(key), from = metadata.owner[moving];
console.log(r1(key));
// Move the logical shard: copy its data to db-c (not shown), then flip ownership.
dbs[from].delete(moving); dbs['db-c'].add(moving);
metadata.owner[moving] = 'db-c'; metadata.version = 8;
console.log(r2(key));        // router-2 still caches v7, is rejected, refreshes
console.log(r1(key));        // router-1 also refreshes on its next request
console.log(r2('user:7'));   // other logical shards were never affected
```

```output
router-1: user:42 -> logical 2 -> db-a (map v7)
router-2: user:42 -> logical 2 -> db-c (map v8, after refresh)
router-1: user:42 -> logical 2 -> db-c (map v8, after refresh)
router-2: user:7 -> logical 13 -> db-b (map v8)
```

Router 1 routes `user:42` to logical shard 2 on db-a using map version 7. The operator then copies logical shard 2 to db-c and flips ownership, publishing version 8. Router 2 still holds version 7, sends the request to db-a, is rejected because db-a no longer owns shard 2, refreshes and succeeds against db-c. Router 1 does the same on its next request. A key on an unaffected logical shard (`user:7` on shard 13) is untouched. No router ever writes to a database that does not own the data, because **ownership is checked at the shard, not trusted from the cache**. Without that check, a stale router would happily write `user:42`'s new rows to db-a, where nothing will ever read them.

### The metadata store is critical infrastructure

If the shard map is unavailable, routers can continue from their caches, but no shard can move and new routers cannot start. If it is wrong, data goes missing. Treat it accordingly: run it as a replicated consensus group, back it up, version every change, make changes through tooling with review rather than hand edits, and test routing with a suite that checks known keys resolve to the expected shards.

```quiz
Q: A team routes with `hash(user_id) mod 12` directly to 12 physical databases and wants to add 4 more next quarter. What should they have done instead, and why?
- [ ] Used range partitioning, because ranges never need to move
- [x] Hashed into a fixed, large number of logical shards (say 1,024) mapped to physical databases by a shard map, so growth moves whole logical shards and only about a quarter of the data
- [ ] Used `mod 16` from the start, because 16 is a power of two
- [ ] Stored the physical database number inside each row so it never changes
> With mod 12 → mod 16, most keys change database, so most data must move. With fixed logical shards, each key's logical shard never changes; adding 4 databases to 12 means reassigning about 4/16 of the logical shards and updating the map. Starting at 16 only postpones the same problem to the next change. Range partitioning also needs splits and moves as data grows, and storing a database number in each row bakes the physical layout into the data.
```

## Cross-shard queries, joins and transactions

Once data is split, any operation that needs data from several shards becomes more expensive, and some guarantees disappear. These costs are the main reason to choose the shard key carefully.

**Scatter-gather queries.** A query without the shard key must be sent to every shard and the results merged: "find orders over $10,000 this week" on an orders table sharded by customer. Its latency is the latency of the **slowest** shard, so it degrades as shards are added (the global-index section measures this), and its cost is multiplied by the number of shards. Pagination and sorting across shards need care: to return the global top 20 by date, the router asks each shard for its top 20 and merges, and deep pages get expensive (fetching page 50 means each shard returns 1,000 rows). Use cursor-based pagination ([[d6-offset-vs-cursor]]) and avoid scatter-gather on hot paths.

**Cross-shard joins.** Joining tables sharded on different keys means moving data between shards. Avoid them by colocating related tables on the same key (all of a tenant's tables by `tenant_id`), by replicating small, slowly changing tables to every shard (Citus calls these **reference tables**: currencies, countries, plans), and by denormalising what reads need.

**Cross-shard transactions.** A transfer between two users on different shards cannot be one local transaction. The options are two-phase commit across shards (correct but blocking and slower; [[d4-2pc]]), a saga of local steps with compensations ([[d4-saga]]), designing so that invariants stay inside one shard, or a distributed SQL database that runs consensus-backed distributed transactions for you. Choose the shard key so that the operations needing atomicity are single-shard.

**Globally unique ids.** Per-shard auto-increment counters collide: two shards both produce order 1001. Use UUIDs (version 7 UUIDs are time-ordered, which helps B-tree locality), or a **Snowflake-style id**: a 64-bit number of a millisecond timestamp, a generator or shard id and a per-millisecond sequence (Twitter's original layout used 41, 10 and 12 bits). Embedding the logical shard in the id, as Instagram did, lets the router find a record's shard from its id alone ([[d10-unique-id]]).

**Global constraints.** "Usernames are unique across all users" cannot be enforced by a unique index on each shard. It needs a separate table sharded by username, which is a global secondary index, the next section's topic.

## Global Secondary Indexes {#d5-global-secondary-index}

A **secondary index** lets you find records by a field other than the primary or shard key. In a sharded database there are two ways to build one, and the difference determines whether a query by that field goes to one shard or to all of them. A **local secondary index** (also called document-partitioned) is kept by each shard for its own rows only. A **global secondary index** (also called term-partitioned) is itself partitioned by the indexed field, independently of the base data, so every entry for a given value, such as one email address, lives in one index partition.

```mermaid title="Local versus global secondary index for email lookups"
flowchart LR
  subgraph Local ["Local indexes: every shard indexes its own users"]
    QL["find email = ada@x"] --> L0["Shard 0 index"]
    QL --> L1["Shard 1 index"]
    QL --> L2["Shard 2 index"]
    QL --> L3["Shard 3 index"]
  end
  subgraph Global ["Global index: partitioned by email"]
    QG["find email = ada@x"] --> GI["Index partition for hash(ada@x)"]
    GI -->|"user_id 42"| B2["Shard holding user 42"]
  end
```

What to notice: the local design writes cheaply (a user's row and its index entry are on the same shard, updated in one local transaction) but every lookup by email visits every shard. The global design reads with two targeted requests but every write to a user's email must also update an index partition that is usually on a different shard.

### How the read cost scales

The simulation below compares the two for looking up a user by email when users are sharded by `user_id`. Each shard request usually takes 2–8 ms, but 2% of requests are slow (20–80 ms), as happens with garbage-collection pauses, busy disks or noisy neighbours.

```js title="local-vs-global-index.js"
// Find a user by email when users are sharded by user_id.
// Local indexes: every shard indexes its own users, so the query asks every shard
// and waits for the slowest. Global index: one lookup on the index shard that owns
// that email, then one read on the user's shard.
function mulberry32(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = mulberry32(11);
// One shard request: usually 2-8 ms; 2% of the time a slow one of 20-80 ms
// (a garbage-collection pause, a busy disk, a noisy neighbour).
const call = () => (rand() < 0.02 ? 20 + rand() * 60 : 2 + rand() * 6);
const pct = (xs, p) => [...xs].sort((a, b) => a - b)[Math.floor(p * (xs.length - 1))];
const QUERIES = 20_000;
console.log('shards | local: p50 / p90 / p99 ms, requests ' +
  '| global: p50 / p90 / p99 ms, requests');
for (const shards of [4, 16, 64]) {
  const local = [], global = [];
  for (let q = 0; q < QUERIES; q++) {
    let slowest = 0;
    for (let s = 0; s < shards; s++) slowest = Math.max(slowest, call());
    local.push(slowest);                 // scatter-gather: wait for every shard
    global.push(call() + call());        // index shard, then the user's shard
  }
  const f = xs => [0.5, 0.9, 0.99].map(p => pct(xs, p).toFixed(1).padStart(4)).join(' / ');
  console.log(`${String(shards).padStart(6)} | ${f(local)}, ${String(shards).padStart(2)}` +
    `          | ${f(global)}, 2`);
}
```

```output
shards | local: p50 / p90 / p99 ms, requests | global: p50 / p90 / p99 ms, requests
     4 |  7.1 /  8.0 / 72.8,  4          | 10.1 / 13.9 / 69.6, 2
    16 |  7.9 / 60.4 / 78.1, 16          | 10.2 / 13.9 / 71.8, 2
    64 | 47.7 / 74.9 / 79.5, 64          | 10.1 / 13.9 / 70.2, 2
```

With 4 shards, the local index looks fine at the median (7.1 ms). At 16 shards, its 90th percentile jumps to 60 ms, because a query that waits for 16 requests is likely to hit at least one slow one (the chance that all 16 are fast is 0.98¹⁶ ≈ 72%). At 64 shards even the median is 48 ms, since 0.98⁶⁴ ≈ 27% of queries avoid every slow shard. The global index stays flat at 10 ms median and 14 ms at the 90th percentile however many shards exist, and it sends 2 requests per query instead of 64, which matters as much: scatter-gather multiplies the **load** of every lookup by the number of shards. This is **tail-latency amplification**, and it is why fan-out queries do not belong on hot paths in large clusters.

### The write side: keeping a global index up to date

The price of a global index is paid on writes. When a user changes their email from `ada@old` to `ada@new`, three things must happen: update the user row on its shard, delete the index entry for `ada@old` from one index partition and insert the entry for `ada@new` into possibly another. There are two ways to do it:

- **Synchronously**, in a distributed transaction across the base shard and the index partitions. Reads of the index are then always consistent, but every indexed write becomes a cross-shard transaction. Distributed SQL databases (CockroachDB, Spanner, YugabyteDB) do this: their secondary indexes are global and transactionally consistent, paid for with consensus round trips.
- **Asynchronously**, by applying base-table changes to the index from a change stream. Writes stay fast and single-shard, but the index **lags**: a query by the new email may briefly find nothing, or find the old record. DynamoDB's global secondary indexes work this way; they support only eventually consistent reads, and an under-provisioned index can throttle (back-pressure) writes to the base table. DynamoDB's **local** secondary indexes, by contrast, share the base table's partition key, support strongly consistent reads, and limit each partition key's data (an "item collection") to 10 GB.

Every global index also multiplies writes (**write amplification**): a table with three global indexes performs up to four writes for every change to indexed fields. Index only the fields that real queries need.

### Global indexes for uniqueness and lookups

A global index sharded by the unique value is how sharded systems enforce global uniqueness. To register username `ada`, first insert `ada → user_id` into the username index with an "insert if not exists" (a conditional write on the index partition that owns `ada`); only if it succeeds create the user. If the user creation then fails, delete or expire the reservation. Vitess implements this as a **lookup vindex**: a table, itself sharded, that maps a non-shard-key column to the keyspace id, maintained by vtgate on insert and used to route queries by that column to a single shard.

### Alternatives

Not every "query by another field" needs a global index. If the query is rare (an admin search), scatter-gather is acceptable. If it is a full-text or multi-field search, feed a search engine from a change stream ([[d5-search]]). If it is analytical, use a warehouse. If one alternative key dominates, a second copy of the data sharded by that key (a materialised view) may be simpler than an index.

```quiz
Q: Users are sharded by user_id across 128 shards. Login looks users up by email, 20,000 times per second. Each shard request has a 1% chance of taking 50 ms instead of 3 ms. Why is scatter-gather with local indexes a poor choice, and what replaces it?
- [ ] It is fine, because each shard only scans its own small index
- [x] Each login sends 128 requests (2.56 million per second in total) and about 72% of logins wait for at least one slow shard; a global email index sharded by email gives two targeted requests
- [ ] It fails because local indexes cannot index strings
- [ ] Only 1% of logins are slow, so it meets any reasonable target
> The chance that all 128 requests are fast is 0.99^128 ≈ 0.28, so about 72% of logins see the 50 ms tail. And the cluster performs 128 × 20,000 = 2.56 million index lookups per second for 20,000 logins. A global index (email → user_id), maintained asynchronously or transactionally, turns each login into one index read and one base read. The 1% figure applies to a single request, not to a query that waits for 128 of them.
```

## Online Schema & Shard Migrations {#d5-online-migrations}

An **online migration** changes how data is stored, either its **schema** (columns, types, indexes, constraints) or its **placement** (which shard holds which rows), while the application keeps reading and writing it, with no downtime or only a pause of seconds. Large sharded systems change constantly: new columns, new indexes, more shards, a big tenant moved to its own hardware. At this scale, "take the site down for a weekend" is not an option, so every change is designed as a sequence of small, reversible, online steps.

### Online schema changes

Two problems make schema changes dangerous on large tables: some operations **rewrite the whole table** (changing a column type, adding a column with a volatile default), which can take hours; and many operations take a **lock** that blocks reads or writes while they run, or while they wait behind a long transaction. In a sharded system, every change runs on every shard, and the shards may be mid-way through different versions at once.

The techniques:

- **Expand and contract** (also called parallel change). Never make a change that breaks the running code. To rename `fullname` to `display_name`: (1) **expand**: add `display_name` (nullable); (2) deploy code that writes both columns and reads the old one; (3) **backfill** `display_name` for existing rows in small batches; (4) deploy code that reads the new column; (5) stop writing the old column; (6) **contract**: drop `fullname` later. Each step is safe to roll back, and old and new application versions can run side by side during deploys.
- **Know which operations are cheap.** In PostgreSQL 11 and later, adding a nullable column or one with a constant default is a metadata-only change. `CREATE INDEX CONCURRENTLY` builds an index without blocking writes (it takes longer and can leave an invalid index if it fails, which must be dropped and retried). A foreign key or check constraint can be added `NOT VALID` (instant, enforced for new rows) and then validated separately with `VALIDATE CONSTRAINT`, which does not block writes. MySQL 8.0 supports `ALGORITHM=INSTANT` for adding columns and other metadata changes.
- **Set a lock timeout.** Even a fast DDL statement needs a brief exclusive lock; if it queues behind a long-running transaction, every query behind *it* queues too. `SET lock_timeout = '2s'` makes the migration fail fast and retry instead of freezing the table.
- **Use shadow-table tools for heavy changes.** For changes that would rewrite a large MySQL table, tools such as **gh-ost** (which reads the binlog) and **pt-online-schema-change** (which uses triggers) create a new table with the desired schema, copy rows in batches while capturing ongoing changes, and atomically swap the tables at the end. Vitess and PlanetScale run this kind of migration across all shards as a managed workflow.
- **Roll across shards gradually.** Apply the change to one shard, watch it, then the rest in waves. Application code must tolerate both schema versions while the rollout is in progress.

### Resharding: how much data has to move?

Adding shards means moving data. How much depends on the partitioning scheme. The simulation below counts how many of 100,000 keys change server when a cluster grows from 4 servers to 5, under `hash mod N`, consistent hashing with 100 virtual nodes per server, and 256 fixed logical shards reassigned to give the new server its share.

```js title="keys-moved.js"
// Growing from 4 to 5 database servers. What fraction of 100,000 keys must move?
function fnv1a(s) {
  let h = 0x811c9dc5;
  for (const c of s) { h ^= c.charCodeAt(0); h = Math.imul(h, 0x01000193) >>> 0; }
  return h;
}
const keys = Array.from({ length: 100_000 }, (_, i) => `user:${i}`);

// 1. hash(key) mod N, where N is the number of servers.
const modN = n => k => fnv1a(k) % n;

// 2. Consistent hashing: 100 virtual points per server on a ring of 2^32 positions.
function ring(servers) {
  const pts = [];
  for (const s of servers) for (let v = 0; v < 100; v++) pts.push([fnv1a(`${s}#${v}`), s]);
  pts.sort((a, b) => a[0] - b[0]);
  return k => {
    const h = fnv1a(k);
    let lo = 0, hi = pts.length;               // first point clockwise from h
    while (lo < hi) { const m = (lo + hi) >> 1; if (pts[m][0] < h) lo = m + 1; else hi = m; }
    return pts[lo % pts.length][1];
  };
}
// 3. 256 fixed logical shards; only whole logical shards are reassigned.
const LOGICAL = 256;
function logical(nServers, prev) {
  // Keep every assignment that still fits; hand the new server an even share.
  const owner = prev ? [...prev] : Array.from({ length: LOGICAL }, (_, s) => s % nServers);
  const target = Math.floor(LOGICAL / nServers);
  const counts = new Array(nServers).fill(0);
  owner.forEach(o => counts[o]++);
  for (let s = 0; s < LOGICAL && counts[nServers - 1] < target; s++) {
    const o = owner[s];
    if (o !== nServers - 1 && counts[o] > target) {
      counts[o]--; owner[s] = nServers - 1; counts[nServers - 1]++;
    }
  }
  return owner;
}
const moved = (a, b) => keys.filter(k => a(k) !== b(k)).length;
const pct = n => `${(100 * n / keys.length).toFixed(1)}%`;
console.log('mod N            :', pct(moved(modN(4), modN(5))));
const four = ['db0', 'db1', 'db2', 'db3'];
console.log('consistent hash  :', pct(moved(ring(four), ring([...four, 'db4']))));
const l4 = logical(4), l5 = logical(5, l4);
const viaLogical = owner => k => owner[fnv1a(k) % LOGICAL];
console.log('256 logical      :', pct(moved(viaLogical(l4), viaLogical(l5))),
  `(${l5.filter((o, s) => o !== l4[s]).length} logical shards moved)`);
console.log('ideal minimum    :', pct(keys.length / 5));
```

```output
mod N            : 80.0%
consistent hash  : 17.0%
256 logical      : 19.6% (51 logical shards moved)
ideal minimum    : 20.0%
```

The ideal is 20%: the new server should end up with a fifth of the data, and nothing else needs to move. `hash mod N` moves **80%** of all keys, because changing the divisor changes almost every remainder; it turns adding one server into copying nearly the whole dataset. Consistent hashing moves 17% (close to ideal; the exact figure varies with where the new server's points land). Fixed logical shards move 19.6%, 51 whole logical shards, each a self-contained unit that can be copied, verified and switched independently. That last property, moving **well-defined units** rather than scattered keys, is why logical shards are the dominant design for sharded relational databases.

### Moving a shard online

Whatever the unit, moving it while it is being written follows the same pattern, used by Vitess's `Reshard` and `MoveTables` workflows, MongoDB's chunk migrations and most home-grown tools:

```mermaid title="Moving a logical shard without downtime"
flowchart LR
  A["1. Record change-log position"] --> B["2. Backfill: copy rows in batches"]
  B --> C["3. Catch up: replay changes since the position"]
  C --> D["4. Verify: row counts and checksums"]
  D --> E["5. Cutover: brief write freeze, replay tail, flip shard map"]
  E --> F["6. Old copy kept read-only, then deleted"]
  E -.->|"problem found"| R["Roll back: flip map back"]
```

What to notice: the copy and the catch-up happen while writes continue, so they can take hours without any downtime. Only step 5 pauses writes for the moved shard, for as long as it takes to replay the last few seconds of changes and update the map, typically seconds. The old copy remains until the new one is trusted, which keeps rollback cheap.

1. **Record a position** in the source's change log (binlog GTID, WAL LSN or oplog timestamp) *before* starting the copy.
2. **Backfill**: copy existing rows to the target in batches, throttled so the source stays healthy.
3. **Catch up**: replay every change since the recorded position, continuously, until the target is only seconds behind. Replay must be **idempotent and in log order**, so applying a change to a row that the backfill already copied with the newer value is harmless.
4. **Verify**: compare row counts and checksums per range (Vitess calls this `VDiff`). Fix differences before going further.
5. **Cut over**: stop writes for the moving unit (reject or queue them briefly), replay the last changes, verify again, flip ownership in the shard map, resume writes. Routers learn the new owner through the stale-map protocol above.
6. **Keep the old copy** read-only for a while, sometimes with reverse replication from the new owner, so you can roll back if problems appear; then delete it.

The simulation below contrasts the naive approach, copying rows and then switching, with copy plus change-log replay, for one logical shard of 10,000 rows receiving updates throughout the copy.

```js title="move-a-shard.js"
// Move one logical shard (10,000 rows) to a new database while writes keep arriving.
// Naive: copy rows in batches, then switch. Better: note the change-log position first,
// copy, replay every change since that position, briefly block writes, replay the rest,
// compare checksums, then switch.
function mulberry32(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
function checksum(m) {               // order-independent: sum of per-row hashes
  let h = 0;
  for (const [k, v] of m) h = (h + Math.imul(k + 1, 2654435761) ^ v) >>> 0;
  return h;
}
function migrate(withChangeLog) {
  const rand = mulberry32(3);
  const source = new Map(), log = [];
  for (let id = 0; id < 10_000; id++) source.set(id, 1);
  const write = () => {                // the application keeps updating rows
    const id = Math.floor(rand() * 10_000), v = Math.floor(rand() * 1e6);
    source.set(id, v); log.push([id, v]);
  };
  const target = new Map();
  const start = log.length;            // change-log position before the copy starts
  for (let from = 0; from < 10_000; from += 500) {       // backfill in batches of 500
    for (let id = from; id < from + 500; id++) target.set(id, source.get(id));
    for (let i = 0; i < 40; i++) write();                 // 40 writes land per batch
  }
  let replayed = 0;
  if (withChangeLog) {
    let pos = start;
    const catchUp = () => {             // replaying in log order is safe to repeat
      for (; pos < log.length; pos++, replayed++) target.set(...log[pos]);
    };
    catchUp();                          // most changes, while writes continue
    for (let i = 0; i < 25; i++) write();
    catchUp();                          // write freeze begins: replay the short tail
  }
  const same = checksum(source) === checksum(target);
  let wrong = 0;
  for (const [k, v] of source) if (target.get(k) !== v) wrong++;
  return { same, wrong, replayed };
}
for (const [name, cl] of [['copy then switch', false], ['copy + change log', true]]) {
  const r = migrate(cl);
  console.log(`${name.padEnd(17)} | checksums match: ${String(r.same).padEnd(5)} | ` +
    `rows wrong on target: ${String(r.wrong).padStart(3)} | changes replayed: ${r.replayed}`);
}
```

```output
copy then switch  | checksums match: false | rows wrong on target: 402 | changes replayed: 0
copy + change log | checksums match: true  | rows wrong on target:   0 | changes replayed: 825
```

Copying and switching leaves **402 rows wrong** on the target: every row that was updated after its batch had been copied. Nothing errors; the data is simply old, and after the switch the newer values are gone. With the change log, the 825 changes made during and after the copy are replayed in order, the checksums match and no row is wrong. A naive copy also has the opposite race if it is restarted halfway: rows deleted on the source after being copied reappear on the target. Change-log replay handles deletes as well.

**Dual writes** (the application writing to both old and new locations during the move) are sometimes used instead of change capture. They suffer the same problems described for derived stores in [[d5-polyglot-persistence]]: partial failures and reordering leave the copies different. If you use them, the verification step is mandatory, and the source of truth must be explicit at every moment.

### From one database to sharded

The hardest migration is the first: from one unsharded database to a sharded one. It needs every query audited for the shard key, cross-shard queries rewritten or moved to other stores, globally unique ids in place before the split, and usually a phase where the application routes through a sharding layer that still has one shard, so routing can be tested before data moves. Then data moves shard by shard using the steps above. Teams that have done it publicly (Notion, Figma and others) describe it in months, not weeks, which is the strongest argument for designing shard-friendly keys from the beginning even if you do not shard yet.

```quiz
Q: During a shard move, a team copies rows in batches over two hours, then flips the shard map. A day later, customers report recent profile changes have been reverted. What went wrong, and what step was missing?
- [ ] The shard map was cached, so routers kept sending traffic to the old shard
- [x] Changes made to already-copied rows during the two-hour copy were never applied to the target; the move needed change-log capture from a recorded position plus a catch-up and verification before cutover
- [ ] The checksums were computed on the wrong shard
- [ ] Batches were too large, so the copy timed out
> A batch copy snapshots each row when its batch runs. Any later update to that row is missing on the target, and after the flip the target becomes authoritative, so the update is lost. Recording a log position before the copy and replaying every change since then, then verifying with checksums and freezing writes briefly for the tail, closes the gap. Stale routing would send traffic to the old shard rather than reverting data, and with ownership checks it would be rejected.
```

## Worked example: sharding a multi-tenant SaaS database

A project-management SaaS has 60,000 tenant organisations on one PostgreSQL primary of 9 TB, growing 40% a year, with 12,000 writes per second at peak and rising. The largest tenant holds 4% of all data and traffic; the top 100 tenants hold 35%. Every query is scoped to a tenant. Restoring the 9 TB backup takes 14 hours, above the 4-hour RTO for a full loss.

**Key.** `tenant_id`: every query includes it, all of a tenant's tables (projects, tasks, comments, attachments metadata) colocate, so joins and transactions stay single-shard.

**Layout.** 1,024 logical shards, `logical = hash(tenant_id) mod 1024`, mapped to 16 physical PostgreSQL clusters to start (64 logical shards each), each a primary with a synchronous standby and a read replica. Average per cluster: 9 TB / 16 ≈ 560 GB, 750 writes per second. Restore of one cluster takes under an hour, inside the RTO.

**Whales.** Each of the 16 clusters carries about 6.25% of all data and traffic, so the 4% tenant alone would fill about 64% of whichever cluster it hashed to, squeezing every other tenant there. Directory override: the shard map maps that tenant explicitly to a dedicated cluster. Any tenant crossing 2% gets the same treatment, a metadata change plus a shard move.

**Ids.** Switch from `bigserial` to UUIDv7 (or Snowflake ids) before the split, so ids never collide across clusters.

**Cross-tenant needs.** Global admin search and analytics move to a warehouse and a search index fed by change data capture. Global uniqueness (workspace subdomains) uses a small global table keyed by subdomain.

**Routing.** A proxy layer (Citus, or a home-grown router in the data-access library with a versioned map in etcd) and ownership checks on every shard.

**Migration.** Introduce routing with one shard; audit and fix queries lacking `tenant_id`; then move logical shards off the original database in batches using recorded positions, backfill, catch-up, checksums and a per-shard cutover of a few seconds.

## Failure walkthroughs

### One shard's primary fails

1. Shard 7's primary loses power. Its synchronous standby is promoted in about 30 seconds ([[d5-replica-failover]]).
2. During those 30 seconds, writes for the 1/16 of tenants on shard 7 fail and retry; every other shard is unaffected. That containment of failures, a smaller **blast radius**, is a real benefit of sharding.
3. Scatter-gather queries that include shard 7 fail or return partial results during the window. Decide in advance whether a partial answer is acceptable (a search page) or not (a financial total), and label partial results.

### The shard map points to the wrong place

1. An operator edits the shard map by hand to move logical shard 300, flipping it before the data copy finished.
2. Routers send shard 300's reads to the new database, which holds half its data; users see missing projects. Writes land on the new database, diverging from the old copy.
3. **Fix**: map changes only through tooling that enforces the copy–verify–cutover sequence; shards check ownership; a routing test suite checks sample keys after every map change; the old copy stays available so the map can be flipped back and the divergent writes reconciled.

### A hot tenant during a launch

1. A large customer runs an import of 20 million tasks during business hours. Its shard's write latency climbs from 5 ms to 900 ms, and every other tenant on that shard suffers.
2. **Immediate fix**: per-tenant rate limits on bulk endpoints; queue the import and drain it at a throttled rate.
3. **Lasting fix**: move the tenant to a dedicated shard; offer an import API that writes in throttled batches; alert on per-tenant write rates, not only per-shard.

### The metadata store goes down

1. The etcd cluster holding the shard map loses quorum after two of its three nodes are rebooted together.
2. Routers continue routing from their cached maps; traffic is unaffected. No shard moves can proceed, and newly started routers cannot load the map, so a deploy that restarts routers turns this into an outage.
3. **Fix**: run five metadata nodes across zones, never restart a majority together, let routers persist the last known map locally for startup, and pause deploys while the metadata store is unhealthy.

## In real systems

- **Vitess** (originally built at YouTube, used by Slack, GitHub and others for MySQL) routes through `vtgate` using **vindexes** to compute a keyspace id, splits keyspace-id ranges into shards, keeps topology in etcd or ZooKeeper, and performs resharding and table moves with **VReplication**, including verification and cutover.
- **Citus** turns PostgreSQL into a distributed database with a coordinator, distributed tables colocated by a distribution column, reference tables replicated to every node, and shard rebalancing.
- **MongoDB** shards collections by ranged or hashed shard keys into chunks, routes through `mongos` using metadata on config servers, moves chunks with a balancer, and supports refining shard keys (4.4) and full online resharding (5.0).
- **DynamoDB** partitions by hashed partition key, splits partitions automatically as they grow or get hot (adaptive capacity), and offers local and global secondary indexes with the trade-offs described above.
- **Cassandra** places partitions on a token ring with virtual nodes and token-aware clients; **Redis Cluster** hashes keys into 16,384 slots and redirects clients with `MOVED` and `ASK` during slot migration.
- **CockroachDB, Spanner, YugabyteDB and TiDB** range-partition automatically, split and merge ranges by size and load, and keep secondary indexes global and transactional; sharding becomes the database's job, paid for with consensus latency.

## Trade-offs and alternatives

| Approach | Latency | Consistency | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| One primary + replicas, no sharding | Lowest for any query | Strong on the primary, transactions anywhere | Lowest until hardware tops out | Lowest | Whole dataset shares one failure domain | The arithmetic fits one primary for the next couple of years |
| Vertical partitioning (separate databases per domain) | Low; cross-domain joins move to the application | Strong within each database | Low | Low to moderate | Failures contained per domain | Unrelated domains compete for one server |
| Hash sharding with logical shards | Low for shard-key queries; scatter-gather for others | Strong within a shard; cross-shard needs sagas or 2PC | Moderate (many clusters) | High: routing, ids, migrations | Blast radius of one shard | Writes or data exceed one primary and most queries carry a natural key |
| Range sharding with automatic splits | Low; efficient range scans | Strong within a range | Moderate | High (or bought in a product) | Hot newest range unless keys are spread | Range queries dominate and keys are not monotonic, or the database splits by load |
| Directory-based placement | One cached lookup extra | As above | Moderate | High: the directory is critical | Directory outage stops moves and new routers | Very uneven tenants that need individual placement |
| Distributed SQL (CockroachDB, Spanner, YugabyteDB, TiDB) | Higher write latency (consensus) | Serialisable, global indexes, cross-shard transactions | High | Low for developers, moderate to operate | Automatic failover and rebalancing | You need SQL semantics at sharded scale and accept the latency and cost |
| NoSQL with built-in partitioning (DynamoDB, Cassandra) | Low for key access | Per-item or tunable | Moderate | Moderate: modelling around keys | Built-in replication; hot keys throttle | Access patterns are key-based and known in advance |

## Common mistakes

**Sharding too early.** It multiplies operational work and removes joins and transactions. Do the arithmetic; exhaust cheaper steps first.

**Choosing a shard key from the data model instead of the queries.** If the most frequent queries lack the key, they scatter. List access patterns first.

**Monotonic or low-cardinality keys.** Timestamps and sequential ids send all new writes to one range; status or country fields cannot spread load.

**`hash mod N` straight to servers.** Changing N moves almost all data. Hash into fixed logical shards with a map.

**Per-shard auto-increment ids.** They collide. Use UUIDv7 or Snowflake-style ids before the first split.

**Trusting cached shard maps.** Without ownership checks on the shards, a stale router writes data where it will never be found.

**Copying data without change capture.** Rows updated during the copy are silently lost at cutover. Record a log position, replay, verify, then cut over.

**Global queries on the hot path.** Scatter-gather latency is the slowest shard's latency and its load is multiplied by the shard count. Use global indexes, denormalisation or a separate store.

**Watching cluster averages.** Average CPU hides the one shard at 100%. Monitor per-shard skew and top keys.

**Forgetting operational multiplication.** Sixteen shards means sixteen clusters to back up, upgrade, monitor and migrate. Automate before scaling the count.

## Interview perspective

Sharding comes up once the estimates exceed one database: "you have 500,000 writes per second, how do you store them?". Interviewers want the shard key justified by access patterns, an answer for hot keys, a plan for growth, and awareness of what sharding breaks.

> [!INTERVIEW] What a strong answer sounds like
> "At about 460,000 writes per second at peak and roughly 600 GB a day, one primary is out, so I'd shard. Almost every query is 'messages in a conversation', so the shard key is conversation_id, hashed into 4,096 logical shards mapped to about 50 physical clusters by a versioned map in etcd, with each shard replicated. Message ids are Snowflake-style so they're unique and time-ordered. Huge group chats are the hot-key risk: I'd bucket them by time and isolate the largest ones. 'Find a user's conversations' would scatter, so I'd keep a separate user-to-conversations table sharded by user_id, fed from the message stream. Growth means moving whole logical shards with backfill plus change-log catch-up and a seconds-long cutover."

Questions you should expect, and what a strong answer covers:

- **"When would you shard?"** The cheaper steps first, then arithmetic on writes, data size and restore time.
- **"How do you choose a shard key?"** Cardinality, even distribution, alignment with main queries, colocation for transactions, stability; examples of bad keys.
- **"Range or hash?"** Range locality versus write balance; compound keys that get both; which databases do which.
- **"What about hot keys?"** Detection per shard, salting with read-side merge, aggregation, caching, splitting, isolation, rate limiting.
- **"How does a request find its shard?"** Client library, proxy or coordinator; logical shards and a versioned map; stale maps and ownership checks.
- **"How do you query by another field?"** Local versus global indexes, tail latency of scatter-gather, synchronous versus asynchronous index maintenance, search engines.
- **"How do you add shards?"** Why `mod N` fails, consistent hashing or logical shards, the copy–catch-up–verify–cutover sequence.

Follow-ups interviewers push on: "What happens to a transaction that spans two shards?", "How do you paginate a cross-shard query?", "How do you enforce a unique username?", "What if one tenant is bigger than a shard?" and "What breaks if the metadata store is down?".

Mistakes that cost candidates: sharding a workload that fits on one machine; a shard key that the main query does not use; ignoring hot keys; `hash mod N` with no growth plan; auto-increment ids across shards; and hand-waving data movement as "we'll migrate the data".

## Practice

### Easy: pick and criticise shard keys

For each table and its main query, choose a shard key and name one query that becomes cross-shard: (a) `tweets`, main query "a user's recent tweets"; (b) `invoices` in a B2B SaaS, main query "a customer company's invoices this year"; (c) `page_views`, main query "views of page X per hour for the last week"; (d) `payments`, main query "a payment by id" and "a merchant's payments today".

> [!HINT] Hint
> Put the field the main query filters on into the key; add a time bucket where one key could grow without limit.

> [!HINT] Solution
> (a) `user_id` (hashed); per-user timelines are single-shard. Cross-shard: "all tweets containing a hashtag" or a home timeline built from many authors, which is why feeds are precomputed ([[d10-news-feed]]). (b) `tenant_id`; everything for a customer company colocates, including line items and payments, so invoicing transactions stay local. Cross-shard: revenue across all customers, which goes to a warehouse. (c) (`page_id`, day) hashed: spreads writes across pages and bounds each partition; the weekly query reads 7 partitions for one page. Cross-shard: "top pages in the last hour", which needs a separate aggregation pipeline. A hugely popular page is a hot key: aggregate counts in memory before writing. (d) `merchant_id` makes "a merchant's payments today" single-shard; "payment by id" is single-shard too if the payment id embeds the merchant's logical shard, or via a global index from payment id to merchant. Cross-shard: a customer's payments across merchants.

### Medium: plan a resharding

A key-value service stores 12 TB over 6 physical databases using `hash(key) mod 6`, at 30,000 writes per second. It must grow to 9 databases. (1) Roughly how much data moves with the current scheme, and with 1,024 logical shards? (2) Describe the migration steps for one logical shard, including what happens to writes during cutover. (3) How would you change the design so the next growth is easier?

> [!HINT] Hint
> Under mod N, a key stays only if hash mod 6 equals hash mod 9. Under logical shards, only the new servers' share moves.

> [!HINT] Solution
> (1) A key keeps its server only when h mod 6 = h mod 9, which happens for h mod 18 ∈ {0, 1, 2, 3, 4, 5}, that is 6 of every 18 values: one third. So about **two thirds, ~8 TB, must move**. With logical shards, the 3 new databases should end up with 3/9 of the data, so about **one third, ~4 TB**, moves, as whole logical shards (about 341 of 1,024). (Moving from mod 6 to a logical-shard layout is itself a migration; done once, it pays off every later time.)
>
> (2) For each logical shard: record the source's log position; copy its keys to the target in throttled batches; replay changes since the position continuously until the target is seconds behind; verify counts and checksums; freeze writes for that logical shard only (writes fail fast with a retryable error, or queue for a few seconds), replay the tail, flip the shard map version, release the freeze; routers that still route to the old database are rejected by its ownership check and refresh. Keep the old copy read-only for a day for rollback. At 30,000 writes per second spread over 1,024 logical shards, each holds about 30 writes per second, so a 2-second freeze affects about 60 writes, retried by clients.
>
> (3) Keep the 1,024 logical shards (or more) permanently, store the map in a consensus store with versions, add ownership checks to every database, and automate the move workflow so adding capacity is a routine operation rather than a project.

### Hard: design storage for a global marketplace's orders

A marketplace has 80 million buyers, 2 million sellers and 15,000 orders per second at peak, growing 60% a year. Queries: a buyer's order history (very frequent); a seller's open orders to ship (frequent, sellers range from 1 order a month to 50,000 a day); order by id (support, payments callbacks); global fraud analytics (near real time). Checkout must atomically create the order and reserve stock, where stock belongs to the seller. Choose shard keys, indexes and stores, handle the giant sellers, and explain how checkout stays correct.

> [!HINT] Hint
> There are two natural keys (buyer and seller) pulling in different directions, and the atomic operation involves the seller's stock. Consider which side the transaction needs, and serve the other side from a second copy.

> [!HINT] Solution
> **The transactional core is keyed by seller.** Checkout must atomically reserve the seller's stock and create the order, so orders and inventory are sharded by `seller_id` (hashed into 4,096 logical shards), colocating them: checkout is a single-shard transaction with a conditional stock decrement. A basket with items from several sellers becomes one order per seller, each atomic on its own shard, coordinated by a short saga that releases reservations if a later step fails ([[d4-saga]]).
>
> **Giant sellers are hot keys.** A seller with 50,000 orders a day (about 0.6 per second on average, much more during sales) and large inventory gets a dedicated shard via a directory override. For flash sales on a single product, the stock counter itself is the hot key: pre-split stock into K buckets (each holding a share of the units) and decrement a random bucket with a conditional update, falling back to other buckets when one runs out, which keeps "never oversell" while spreading writes.
>
> **Buyer history is a second copy keyed by buyer.** A `orders_by_buyer` table sharded by `buyer_id`, fed asynchronously from the order change stream (outbox or CDC), serves order history as a single-shard range query. It lags by a second or two, so right after checkout the confirmation page reads the order from the seller shard by id, and the history page merges any order ids held in the buyer's session that the copy has not caught up on.
>
> **Order by id.** Order ids are Snowflake-style with the seller's logical shard embedded, so the router finds the shard from the id alone; no global index is needed. Payment callbacks carry the order id.
>
> **Fraud analytics** consume the same change stream into a streaming pipeline and an analytical store; nothing scatters over the transactional shards.
>
> **Capacity.** 15,000 orders per second, each with about 5 row writes plus the buyer copy, is about 90,000 writes per second; at 3,000 to 5,000 per second per shard cluster with headroom, roughly 20 to 30 physical clusters to start, with the 4,096 logical shards allowing growth to hundreds without changing keys. Growth of 60% a year means moving logical shards routinely, with the automated copy–catch-up–verify–cutover workflow.

## Quick revision {#quick-revision}

- Sharding = horizontal split of rows across independent databases for write and storage capacity; each shard is replicated. Exhaust cheaper steps first: queries, indexes, scale up, replicas, caching, archiving, in-server partitioning, vertical split.
- Shard when arithmetic says so: peak writes, total data, working set, restore time versus RTO.
- Schemes: range (locality, hot newest range), hash (balance, scatter for ranges), list/geo (residency), directory (flexible, critical lookup). Compound keys: hash for spread + sort key for ranges.
- Good shard key: high cardinality, even load, matches main queries, colocates what is used together, immutable. Bad: timestamps, auto-increment, status, country, random ids unrelated to queries.
- Hot partitions: power-law popularity, monotonic keys, few values, bursts, global counters. Detect per-shard skew and top keys. Fix: salt (writes cheap, reads gather K keys, ordering lost), aggregate before writing, cache reads, split ranges, isolate whales, change the key, rate-limit. DynamoDB partition caps ≈ 3,000 RCU / 1,000 WCU.
- Routing: client library, proxy (vtgate, mongos), coordinator (Citus), or built in. Logical shards = hash(key) mod L (fixed), map to physical databases; map versioned in a consensus store; shards check ownership; stale routers refresh and retry (StaleConfig, MOVED).
- Cross-shard: scatter-gather latency = slowest shard; joins avoided by colocation, reference tables, denormalisation; transactions via 2PC, sagas or distributed SQL; ids via UUIDv7 or Snowflake.
- Indexes: local (cheap writes, scatter reads, tail latency grows with shard count) vs global (2 targeted reads, extra cross-shard writes, sync = consistent but slow, async = lag; DynamoDB GSIs eventual, LSIs strong with 10 GB item collections). Global index = how to enforce uniqueness.
- Schema changes: expand/contract, metadata-only operations, CONCURRENTLY, NOT VALID + VALIDATE, lock_timeout, gh-ost / pt-osc, shard-by-shard rollout.
- Resharding moves: `hash mod N` moves about N/(N+1) of keys when one server is added (80% for 4 → 5); consistent hashing ≈ the ideal 1/(N+1); logical shards ≈ ideal, in whole units. Move = record position → backfill → catch up → verify → brief freeze, replay tail, flip map → keep old copy for rollback.

## Key takeaways {#key-takeaways}

- Shard only when the numbers for writes, data or recovery time exceed one primary; until then, keep keys shard-friendly so the option stays cheap.
- The shard key decides which queries are cheap, where load lands and which transactions stay atomic; choose it from the dominant access patterns and colocate what is used together.
- Load must spread for sharding to add capacity; watch per-shard skew and split, salt, cache or isolate hot keys deliberately, accepting their read-side cost.
- Route through fixed logical shards and a versioned map, and let shards reject what they do not own, so data can move safely.
- Queries on non-key fields need a global index, a second copy or another store; scatter-gather's tail latency and load grow with every shard you add.
- Every schema change and shard move is a sequence of small online steps: expand and contract for schemas; backfill, change-log catch-up, verification and a brief cutover for data.
