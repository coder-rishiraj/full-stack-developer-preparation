---
summary: Every system has to decide where its data lives, and the choice between a relational database and the NoSQL families (key-value, document, wide-column, graph) shapes what queries are cheap, which rules the database can enforce for you and how the system grows. This lesson teaches each model from the inside, how to choose from access patterns and invariants rather than labels, and what it really costs to run several databases side by side.
difficulty: intermediate
minutes: 110
objectives:
  - Explain what relational, key-value, document, wide-column and graph databases each store, how they execute a typical query, and which guarantees they give
  - Choose a database for a workload by working from its access patterns, invariants, scale estimates and team constraints, and justify the choice against the alternatives
  - Design a key, document or partition layout that serves a given set of queries without scans, and spot layouts that will create hot partitions or oversized records
  - Estimate request rates and storage for a workload and decide whether one relational node is enough
  - Design how derived stores such as a search index stay in step with a system of record, and explain why dual writes drift
---

## Introduction

Every application eventually asks the same question: where do I put the data, and in what shape? A shop has orders, customers, products and payments. A chat app has conversations and billions of messages. A game has player profiles and a leaderboard. A recommendation engine has people connected to people connected to products. You can store all of these in one kind of database, and at small scale it will work. At larger scale, the shape of the database starts to decide which features are cheap, which rules can be enforced, how much hardware you need and how much of the correctness burden moves into your application code.

For decades the default answer was a **relational database**: tables of rows, a declared schema, the SQL query language and transactions that keep related changes consistent. Around 2008–2010, companies running some of the largest web services published designs that gave up parts of that model to get horizontal scale, very high write rates or more flexible records: Amazon's Dynamo, Google's Bigtable, and the open-source systems they inspired, such as Cassandra, HBase, MongoDB and Redis. The label **NoSQL** (usually read as "not only SQL") was attached to all of them, even though they have little in common except not being classic relational databases.

The label is the first thing to get past. "SQL vs NoSQL" is not one decision but several: what **data model** you want (tables, key-value pairs, documents, wide rows, graphs), what **consistency and transaction** guarantees you need, how the system **scales** past one machine, and what **query flexibility** you will need tomorrow, not only today. This lesson teaches each family well enough that you could explain how it executes a query, then gives you a procedure for choosing, the arithmetic to back the choice, and the real cost of running more than one database at once.

## Before you start

- **Data modelling from access patterns** — listing the reads and writes before drawing tables. See [[d5-data-modeling]] and [[d5-access-patterns]]; this lesson applies that habit to choosing a database.
- **Transactions and ACID** — atomicity, consistency, isolation and durability. See [[c7-acid]] and [[c7-transactions]].
- **Indexes** — a B-tree index turns a full scan into a lookup. See [[c7-indexes]] and [[c7-btrees]].
- **Consistency vocabulary** — strong versus eventual consistency and the CAP trade-off. See [[d4-cap]].
- **Replication and partitioning** — copies of data versus splitting data into pieces. See [[d4-replication]] and [[d4-partitioning]]; this lesson only uses the basic ideas.

## The intuition: four ways to run a records office

Imagine you run the records office of a large company, and you can organise the paperwork in four ways.

The **ledger room** keeps every kind of record in its own bound ledger: one for customers, one for orders, one for order lines, each with ruled columns that must be filled in properly. A clerk refuses to enter an order for a customer who is not in the customer ledger. When an order is placed, the clerk writes the order and reduces stock in the same sitting; if they are interrupted halfway, they tear out the half-written page. Answering a new question ("which customers in Leeds ordered blue items last March?") is slow but always possible, because everything is cross-referenced. This is the relational database.

The **coat check** has numbered hooks. You hand over a ticket and get exactly one thing back, instantly. The attendant never looks inside your coat and cannot tell you "which coats have a red scarf in the pocket". Add more attendants and more racks and it scales to any crowd, as long as everyone has their ticket. This is the key-value store.

The **folder cabinet** keeps one folder per customer, with everything about them inside: addresses, preferences, recent orders, a photo. One pull of the drawer gives the whole picture. Folders can differ: some customers have three addresses, some have none. But if you want to know every order that contains a particular product, you must open every folder, unless you also keep a separate index card box. This is the document database.

The **wall of string** pins every person, product and place to a corkboard and connects them with string: "knows", "bought", "lives in". Following string from one pin to its neighbours is instant, so "friends of friends who bought this" is a natural question. Totalling every order by month is awkward, because the board is not organised for it. This is the graph database.

The fifth family, the **wide-column store**, is a variation of the folder cabinet built for enormous volume: each drawer holds one key's records kept in sorted order (say, every message in one conversation, newest first), drawers are spread over many buildings, and new papers are always added in batches rather than edited in place.

The analogy hides one important fact: real databases are converging. PostgreSQL stores and indexes JSON documents. MongoDB supports multi-document transactions. DynamoDB has transactions. Cassandra has a SQL-like query language. The families are best understood as **default trade-offs**, not walls.

## What the labels really mean

When people say "SQL" and "NoSQL", they usually bundle four separate properties. Pulling them apart makes most comparisons clearer.

| Property | Typical relational database | Typical NoSQL database | Exceptions worth knowing |
|---|---|---|---|
| **Data model** | Tables of typed rows, related by keys | Key-value pairs, documents, wide rows or graphs | PostgreSQL JSONB holds documents; DynamoDB items are document-like |
| **Query language** | SQL: declarative, joins, aggregates, ad-hoc | Per-product APIs; access mostly by key | Cassandra's CQL and DynamoDB's PartiQL look like SQL but only allow key-based access patterns |
| **Transactions** | Multi-row, multi-table ACID | Usually per-record atomicity | MongoDB multi-document transactions (replica sets since 4.0, sharded clusters since 4.2); DynamoDB `TransactWriteItems` |
| **Scaling model** | One writable node, read replicas, sharding added later | Partitioned across many nodes from day one | Distributed SQL ("NewSQL") databases such as Spanner, CockroachDB, YugabyteDB and TiDB partition SQL tables automatically |

So "should we use NoSQL?" really means questions like "do we need multi-record transactions?", "will one writable machine hold our write rate and data?", "are our queries known in advance?" and "is our data shaped like a table, a document, a timeline or a network?". The rest of this lesson answers those one model at a time.

One more distinction runs underneath all of them: how the **storage engine** writes to disk. Most relational databases (PostgreSQL, MySQL's InnoDB) and MongoDB's WiredTiger keep data in **B-trees**, sorted page structures updated in place, which give fast point reads and range scans. Cassandra, HBase, ScyllaDB, Bigtable and RocksDB use **log-structured merge trees (LSM trees)**: writes are buffered in memory and flushed as sorted, immutable files that are later merged. LSM trees accept writes very cheaply and turn them into sequential disk writes; the price is that a read may consult several files and background compaction consumes disk bandwidth. Neither is better in general. The wide-column section below builds a tiny LSM tree so you can see it work.

## Relational databases {#d5-relational}

A **relational database** stores data as **tables** (relations) of **rows** with a fixed set of typed **columns**, links tables through **keys**, and lets you query them with **SQL**. PostgreSQL, MySQL, SQL Server, Oracle and SQLite are relational. It is the default choice for most transactional applications, and for good reasons that are worth stating precisely.

### What the model gives you

Each table has a **schema**: column names, types and constraints, declared before data arrives. A **primary key** identifies each row. A **foreign key** says that a value in one table must exist as a key in another, so an `order_items.order_id` cannot point to an order that does not exist. **Unique**, **not null** and **check** constraints add more rules, such as "an email appears once" and "a quantity is positive". The database enforces these rules on every write, from every application, forever. That is the main thing a relational database sells: **invariants held by the database itself**, not by whichever service remembered to check.

Data is usually **normalised**: each fact is stored once. A customer's address lives in the customer row, not copied into every order. To answer questions that span tables, you **join** them at query time. Because joins are cheap and general, you do not need to know every question in advance: tomorrow's report is one more query. That property, **ad-hoc query flexibility**, is what most NoSQL models give up.

```sql title="orders.sql"
CREATE TABLE customers (
  id         bigint PRIMARY KEY,
  email      text NOT NULL UNIQUE,
  city       text NOT NULL
);
CREATE TABLE products (
  id         bigint PRIMARY KEY,
  name       text NOT NULL,
  stock      int  NOT NULL CHECK (stock >= 0)       -- the database refuses negative stock
);
CREATE TABLE orders (
  id          bigint PRIMARY KEY,
  customer_id bigint NOT NULL REFERENCES customers(id),
  created_at  timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE order_items (
  order_id    bigint NOT NULL REFERENCES orders(id),
  product_id  bigint NOT NULL REFERENCES products(id),
  qty         int    NOT NULL CHECK (qty > 0),
  PRIMARY KEY (order_id, product_id)
);
-- A question nobody planned for: top products ordered from Leeds last month.
SELECT p.name, sum(oi.qty) AS units
FROM orders o
JOIN customers c   ON c.id = o.customer_id
JOIN order_items oi ON oi.order_id = o.id
JOIN products p    ON p.id = oi.product_id
WHERE c.city = 'Leeds' AND o.created_at >= date_trunc('month', now()) - interval '1 month'
  AND o.created_at <  date_trunc('month', now())
GROUP BY p.name ORDER BY units DESC LIMIT 10;
```

Notice two things. The `CHECK (stock >= 0)` constraint makes overselling impossible at the storage layer: any transaction that would drive stock below zero fails. And the report query was written without any change to the schema; with suitable indexes it runs in milliseconds, without them it scans, but it always works.

### Transactions protect invariants

A **transaction** groups several statements so they succeed or fail together (atomicity), see a consistent snapshot while other transactions run (isolation) and survive a crash once committed (durability). Transactions matter most when a business rule spans more than one row: "stock never goes negative", "a seat is booked once", "debits equal credits". The classic bug is **check-then-write**: read a value, decide in application code, then write. Two requests can both read "1 seat left" before either writes.

The simulation below replays every possible interleaving of two users booking the last seat, once with check-then-write and once with a single conditional statement (`UPDATE seats SET seats_left = seats_left - 1 WHERE id = ? AND seats_left > 0`), which the database executes atomically, holding a row lock while it checks and writes.

```js title="last-seat.js"
// Two users try to book the last seat at the same moment.
// We replay every possible interleaving of their steps and count double bookings.
function run(order, mode) {
  const db = { seatsLeft: 1, bookings: [] };
  const seen = {};                                  // what each user read in step 1
  for (const [user, step] of order) {
    if (mode === 'check-then-write') {
      if (step === 1) seen[user] = db.seatsLeft;    // SELECT seats_left
      else if (seen[user] > 0) {                     // decide on a possibly stale read
        db.seatsLeft -= 1;                           // UPDATE ... seats_left - 1
        db.bookings.push(user);
      }
    } else {                                         // 'conditional-update'
      if (step === 2 && db.seatsLeft > 0) {          // UPDATE ... WHERE seats_left > 0
        db.seatsLeft -= 1;                           // one atomic statement: check and write
        db.bookings.push(user);
      }
    }
  }
  return db;
}
// All orderings of A1, A2, B1, B2 that keep each user's own steps in order.
const orders = [];
(function gen(a, b, acc) {
  if (a > 2 && b > 2) return orders.push(acc);
  if (a <= 2) gen(a + 1, b, [...acc, ['A', a]]);
  if (b <= 2) gen(a, b + 1, [...acc, ['B', b]]);
})(1, 1, []);
for (const mode of ['check-then-write', 'conditional-update']) {
  let doubles = 0;
  for (const o of orders) {
    const db = run(o, mode);
    if (db.bookings.length > 1) doubles++;
  }
  console.log(`${mode.padEnd(18)} interleavings ${orders.length} | double-booked ${doubles}` +
    ` | final seats in worst case ${Math.min(...orders.map(o => run(o, mode).seatsLeft))}`);
}
```

```output
check-then-write   interleavings 6 | double-booked 4 | final seats in worst case -1
conditional-update interleavings 6 | double-booked 0 | final seats in worst case 0
```

Four of the six interleavings double-book with check-then-write, and the seat count ends at −1, which a `CHECK` constraint would have rejected. The conditional update never double-books, because the check and the write are one indivisible step inside the database. Relational databases give you several tools for this: conditional updates, `SELECT ... FOR UPDATE` row locks, unique constraints and the `SERIALIZABLE` isolation level ([[c7-transactions]]). Many NoSQL stores offer a similar **conditional write** on a single record (DynamoDB condition expressions, Cassandra lightweight transactions, MongoDB's atomic single-document updates). The difference is scope: the relational database applies these guarantees across any number of rows and tables in one transaction.

### Joins, indexes and the query planner

When you send SQL, the database **parses** it, a **planner** chooses an execution plan using statistics about table sizes and value distributions, and the **executor** runs it: index lookups, sequential scans, hash joins, nested-loop joins, sorts. You describe *what* you want; the planner decides *how*. This is powerful and occasionally surprising: a query that was fast at 10,000 rows can switch plans at 10 million. The habit that keeps relational systems healthy is to index the columns your hot queries filter and join on, and to read plans with `EXPLAIN` ([[c7-explain]]).

Indexes are not free. Every index is another B-tree the database must update on every insert and on updates to indexed columns, and it consumes memory and disk. A table with eight indexes does roughly nine tree updates per insert. This **write amplification** is one reason write-heavy systems keep indexes few.

### How a relational database scales

The usual path is worth knowing in order, because each step is cheaper than the next:

1. **Fix queries and indexes.** Most "the database is slow" incidents are a missing index or an N+1 query pattern.
2. **Scale up.** A single modern server with dozens of cores, hundreds of gigabytes of RAM and fast NVMe disks handles thousands to tens of thousands of simple transactions per second and multiple terabytes of data. Exact numbers depend heavily on the workload; treat any single figure as a rough order of magnitude.
3. **Add read replicas** for read-heavy traffic ([[d5-db-replication]]).
4. **Cache** hot reads ([[d5-caching]]).
5. **Partition large tables** inside one server by time or key ([[c7-partitioning]]).
6. **Shard** across servers, by hand or with Vitess (MySQL) or Citus (PostgreSQL), or move to a distributed SQL database ([[d5-sharding]]).

"SQL does not scale" is a misconception. Relational databases scale reads easily and writes with effort. The honest statement is that **one writable relational node has a ceiling, and going beyond it means giving up some of the conveniences** (cheap cross-shard joins, global transactions) that made SQL attractive.

### Where relational databases struggle

- **Write volume beyond one primary**: billions of small writes a day, such as telemetry or chat messages, push you to shard early.
- **Rapidly varying record shapes**: a product catalogue where a laptop, a shirt and a sofa have different attributes. You can model this with JSON columns (PostgreSQL JSONB with GIN indexes is very capable) or attribute tables, but it fights the fixed-schema model.
- **Schema changes on huge tables**: adding a column with a default is fast in modern PostgreSQL (11+) and MySQL 8, but rewriting or re-indexing a billion-row table needs online migration tools ([[d5-online-migrations]]).
- **Deep relationship traversal**: "friends of friends of friends" becomes repeated self-joins; recursive CTEs (`WITH RECURSIVE`) help, but graph databases are built for it.
- **Multi-region writes with low latency**: a single primary lives in one region.

> [!TIP] The default
> For a new transactional product with structured data, start with PostgreSQL or MySQL unless you can name the specific requirement it fails. "We might get big" is not one; "we will store 2 billion messages a day from day one" is.

```quiz
Q: Two services both decrement product stock. One checks `stock > 0` in application code after a SELECT; the other runs `UPDATE products SET stock = stock - 1 WHERE id = ? AND stock > 0`. Which statement is correct under concurrent orders?
- [ ] Both are safe, because the database serialises all statements on the same row
- [x] Only the conditional UPDATE is safe; check-then-write can oversell because both requests can read the same stock before either writes
- [ ] Only the SELECT approach is safe, because the application sees the real value before deciding
- [ ] Neither is safe unless the isolation level is SERIALIZABLE
> The UPDATE evaluates its WHERE clause and writes while holding the row lock, so a second concurrent update waits and then re-checks against the new value. The SELECT approach separates the read from the write; both requests can read 1 and both decide to sell. SERIALIZABLE would also prevent it, but it is not required for the single-statement version.
```

## Key-value stores {#d5-key-value}

A **key-value store** maps a key to a value and offers essentially three operations: get a value by key, put a value under a key, delete a key. The value is opaque to the database or nearly so: you cannot ask "which values contain the word refund?" without extra machinery. In exchange, a lookup by key is very fast, has predictable latency, and spreads naturally across many machines, because the key alone says where the data lives. It is a distributed hash map.

### Two families

Key-value stores fall into two groups that are often confused:

| | In-memory stores | Durable partitioned stores |
|---|---|---|
| Examples | Redis, Memcached, Valkey | DynamoDB, Riak, FoundationDB (as a base layer), etcd for small coordination data |
| Where data lives | RAM, optionally persisted (Redis RDB snapshots and AOF log) | Disk, replicated across nodes and zones |
| Typical latency | Sub-millisecond inside a data centre | Single-digit milliseconds |
| Typical use | Cache, sessions, rate-limit counters, leaderboards, locks, queues | System of record for key-accessed data: profiles, carts, game state, device state |
| Main risk | Data loss on restart or failover if persistence and replication are not configured; memory cost | Hot partitions; query patterns that do not fit the key design |

Redis deserves a special note: its values are **data structures** (strings, hashes, lists, sets, sorted sets, streams), and operations on them are atomic. `INCR` on a counter or `ZADD` on a sorted set is a single atomic step, which is why Redis is the common answer for rate limiters and leaderboards ([[c10-data-structures]]). Because Redis keeps everything in memory, cost scales with data size, and its replication is asynchronous, so a failover can lose recent writes ([[c10-replication]]). Use it as a system of record only when you have configured persistence and accepted that loss window.

### Key design is the schema

In a key-value store, the **key design is the schema**. A key usually concatenates an entity type and identifiers, such as `session:9f2c`, `user:42:profile` or `ratelimit:42:2026-12-18T10`. DynamoDB formalises this with a **composite primary key**: a **partition key**, hashed to choose the partition that stores the item, and an optional **sort key**, which keeps items with the same partition key in sorted order so you can read a range of them in one request. That turns a key-value store into something more useful: "all orders for user 7 in November" is one partition, one sorted range.

The simulation below builds a tiny table in that style: 50 users with 20 orders each, spread over 4 partitions by a hash of the partition key `USER#n`, each user's orders sorted by a sort key that starts with the date. It compares a **query** that uses the key design with a **scan** that filters on a non-key attribute.

```js title="kv-table.js"
// A tiny key-value table in the style of DynamoDB: items are placed on one of
// 4 partitions by hashing the partition key, and kept sorted by the sort key.
function fnv1a(s) {                                  // small, deterministic string hash
  let h = 0x811c9dc5;
  for (const c of s) { h ^= c.charCodeAt(0); h = Math.imul(h, 0x01000193) >>> 0; }
  return h;
}
const PARTITIONS = 4;
const parts = Array.from({ length: PARTITIONS }, () => new Map()); // pk -> sorted items
function put(pk, sk, value) {
  const p = parts[fnv1a(pk) % PARTITIONS];
  const items = p.get(pk) ?? [];
  items.push({ sk, ...value });
  items.sort((a, b) => (a.sk < b.sk ? -1 : 1));
  p.set(pk, items);
}
// Orders for 50 users, 20 orders each, sort key = ISO date + order number.
for (let u = 1; u <= 50; u++)
  for (let i = 1; i <= 20; i++) {
    const day = String(1 + ((u * 7 + i * 3) % 28)).padStart(2, '0');
    put(`USER#${u}`, `2026-11-${day}#${String(i).padStart(3, '0')}`,
        { total: (u * 13 + i * 29) % 200, status: i % 5 === 0 ? 'REFUNDED' : 'PAID' });
  }
// Query: one partition key, a sort-key range. Touches one partition, reads only matches.
function query(pk, from, to) {
  const items = parts[fnv1a(pk) % PARTITIONS].get(pk) ?? [];
  const hits = items.filter(it => it.sk >= from && it.sk < to);
  return { partitionsTouched: 1, itemsRead: hits.length, hits };
}
// Scan with a filter on a non-key attribute: every partition, every item.
function scan(pred) {
  let itemsRead = 0; const hits = [];
  for (const p of parts) for (const items of p.values())
    for (const it of items) { itemsRead++; if (pred(it)) hits.push(it); }
  return { partitionsTouched: PARTITIONS, itemsRead, hits };
}
const q = query('USER#7', '2026-11-10', '2026-11-20');
console.log(`Query USER#7, 10-19 Nov : partitions ${q.partitionsTouched}, items read ` +
  `${q.itemsRead}, returned ${q.hits.length}`);
const s = scan(it => it.status === 'REFUNDED' && it.total > 150);
console.log(`Scan refunded > 150     : partitions ${s.partitionsTouched}, items read ` +
  `${s.itemsRead}, returned ${s.hits.length}`);
console.log('users per partition     :', parts.map(p => p.size).join(' / '));
```

```output
Query USER#7, 10-19 Nov : partitions 1, items read 6, returned 6
Scan refunded > 150     : partitions 4, items read 1000, returned 50
users per partition     : 12 / 12 / 14 / 12
```

The query reads 6 items from one partition and returns all 6: no wasted work. The scan reads all 1,000 items across every partition to return 50. In DynamoDB a scan is billed for all the data it reads, not for what the filter returns, so here it costs roughly 170 times more than the query, and at production size it is the difference between a millisecond and minutes. The last line shows why hashing the partition key matters: users spread roughly evenly (12, 12, 14, 12).

```mermaid title="How a key reaches its partition"
flowchart LR
  C["Client: get user 7, sort key from 2026-11-10 to 2026-11-20"] --> RT["Request router"]
  RT -->|"hash of user 7 picks the partition"| P2[("Partition 2: user 7 items sorted by sort key")]
  RT -.-> P0[("Partition 0")]
  RT -.-> P1[("Partition 1")]
  RT -.-> P3[("Partition 3")]
```

What to notice: the router never looks inside values. The partition key alone picks one partition, and the sort key turns "a date range for this user" into one contiguous read inside it; the other partitions are not involved at all.

The lessons for key design:

- **Write down every access pattern first**, then design keys so each pattern is a get or a range on one partition key. If a pattern needs a different key, add a **secondary index** (in DynamoDB, a global secondary index is effectively a second copy of the data keyed differently, kept up to date asynchronously; see [[d5-global-secondary-index]]) or write a second item.
- **Choose high-cardinality partition keys** with evenly spread traffic. `status` as a partition key puts every "PENDING" order on one partition. A single global counter key receives every increment. These are **hot keys**; [[d5-hot-partitions]] covers the fixes.
- **Bound item and partition sizes.** DynamoDB items are limited to 400 KB. Very large Redis values block the single command-processing thread while they are serialised.
- **Use TTLs** for data that should expire: sessions, rate-limit windows, idempotency records. Redis `EXPIRE` and DynamoDB's TTL attribute delete expired data without application jobs (DynamoDB deletes expired items in the background, typically within a few days of expiry, so filter them out on read if timing matters).

### Where key-value stores struggle

They cannot answer questions the key design did not plan for, they have no joins, and multi-key atomicity is limited (Redis transactions and Lua scripts run on one node; in Redis Cluster, all keys in one multi-key operation must hash to the same slot; DynamoDB transactions are limited to 100 items). Reporting and analytics need the data copied elsewhere, usually a warehouse.

```quiz
Q: A team stores orders in DynamoDB with partition key `status` (PENDING, PAID, SHIPPED) and sort key `order_id`, so they can list pending orders quickly. What goes wrong as traffic grows?
- [ ] Nothing; DynamoDB adapts partition capacity automatically to any key
- [x] Nearly all writes go to a few partition-key values, so a handful of partitions take all the load and get throttled
- [ ] Queries by status become scans across all partitions
- [ ] The sort key makes items too large
> A partition key with three values can never spread load over more than three partitions' worth of capacity, and most new orders start as PENDING, so one key takes most writes. DynamoDB's adaptive capacity can absorb uneven load for a while but cannot split a single hot key's traffic beyond one partition's limits (about 1,000 write units and 3,000 read units per second per partition). Use a high-cardinality partition key such as `order_id` or `customer_id`, and serve "list pending orders" from a sparse secondary index or a sharded status key.
```

## Document databases {#d5-document}

A **document database** stores records as self-contained **documents**, usually JSON or a binary form of it such as MongoDB's BSON, grouped into **collections**. A document can contain nested objects and arrays, and two documents in the same collection may have different fields. Unlike a key-value store, the database understands the document's structure: you can filter, sort and index on fields deep inside it. MongoDB, Couchbase, Firestore, CouchDB and Amazon DocumentDB are document databases, and PostgreSQL's JSONB columns give a relational database much of the same ability.

### Why documents

Many application objects are naturally tree-shaped. A user profile has a list of addresses, a settings object and a list of linked accounts. A product has variants, each with its own attributes. In a relational schema, that profile spans four tables and a page load needs four lookups or joins. In a document database it is one document, read in one operation, and updating it is **atomic**: a single-document write either fully applies or does not, without a multi-statement transaction. This **locality** is the main performance argument for documents, and the **flexible schema** is the main productivity argument: adding a field does not need a migration.

"Flexible schema" is better described as **schema-on-read**: the structure still exists, but it is enforced by the code that reads the data rather than by the database at write time. Over time, a collection accumulates documents written by many versions of the application, and every reader must handle all of them. MongoDB supports JSON Schema validation rules on a collection, and mature teams use them for core fields.

### Embed or reference

The central modelling decision in a document database is whether related data is **embedded** inside a parent document or stored in its own collection and **referenced** by id. Embedding gives one-read access and atomic updates; referencing keeps documents small and lets the related data be queried on its own. The rule of thumb is: embed data that is owned by the parent, bounded in size and read together with it ("one-to-few"); reference data that grows without bound, is shared between parents, or is queried independently ("one-to-many" and "many-to-many").

The simulation below shows what goes wrong when the rule is broken: a blog post that embeds all its comments, compared with comments in their own collection, indexed by post id and time. The page shows the post and the newest 20 comments.

```js title="embed-or-reference.js"
// Embed comments inside a post document, or reference them from their own collection?
// Measure bytes read to render a post page that shows the newest 20 comments.
const POST_BYTES = 2_000;          // title, body, author summary, tags
const COMMENT_BYTES = 400;         // text, author name, timestamp
const LIMIT = 16 * 1024 * 1024;    // MongoDB's maximum BSON document size (16 MiB)
const PAGE = 20;

function embedded(n) {
  const docBytes = POST_BYTES + n * COMMENT_BYTES;
  // The page loads one document; unless the query projects a slice,
  // the whole comments array travels with it.
  return { reads: 1, bytes: docBytes, fits: docBytes <= LIMIT };
}
function referenced(n) {
  // One read for the post, one indexed range query for its newest 20 comments.
  return { reads: 2, bytes: POST_BYTES + Math.min(n, PAGE) * COMMENT_BYTES, fits: true };
}
console.log('comments | embedded: reads, bytes, fits 16 MiB | referenced: reads, bytes');
for (const n of [5, 50, 1_000, 40_000, 50_000]) {
  const e = embedded(n), r = referenced(n);
  console.log(`${String(n).padStart(8)} | ${e.reads}, ${String(e.bytes).padStart(10)}, ` +
    `${String(e.fits).padEnd(5)}             | ${r.reads}, ${r.bytes}`);
}
console.log('max comments before the embedded post is too large:',
  Math.floor((LIMIT - POST_BYTES) / COMMENT_BYTES));
```

```output
comments | embedded: reads, bytes, fits 16 MiB | referenced: reads, bytes
       5 | 1,       4000, true              | 2, 4000
      50 | 1,      22000, true              | 2, 10000
    1000 | 1,     402000, true              | 2, 10000
   40000 | 1,   16002000, true              | 2, 10000
   50000 | 1,   20002000, false             | 2, 10000
max comments before the embedded post is too large: 41938
```

With 5 comments, embedding is ideal: one read, the same bytes. At 1,000 comments the embedded design reads 402 KB to show 20 comments, 40 times more than needed, and every new comment rewrites a growing document. Past about 41,900 comments the document exceeds MongoDB's 16 MiB limit and writes fail outright. The referenced design stays at two small reads whatever the count. This is the **unbounded array** anti-pattern. A common hybrid is to embed a small, bounded summary (the latest three comments and a count) for the common page view and keep the full list in its own collection.

### Indexes, queries and transactions

Document databases index fields, including fields inside nested objects and arrays (a **multikey index** in MongoDB indexes each array element). Compound indexes must match the query's filter and sort order, just as in a relational database. Aggregation pipelines provide grouping and even a join-like `$lookup`, but joins across collections are slower and less optimised than relational joins, and on sharded collections they are restricted. If your design needs `$lookup` on its hot path, the data probably wants a relational model or more denormalisation.

MongoDB has supported multi-document ACID transactions on replica sets since version 4.0 and on sharded clusters since 4.2. They work, but they cost more than single-document writes and have time limits (60 seconds by default), so the design goal remains to keep each business operation inside one document where possible. Write concern (`w: "majority"`, the default since 5.0) and read concern control durability and consistency per operation.

Sharded document databases split a collection by a **shard key**. That key is hard to change later (MongoDB 5.0 added online resharding, but it copies the whole collection), and a monotonically increasing key such as a timestamp-based `_id` sends every insert to the shard holding the highest range. [[d5-sharding]] covers shard keys in depth.

### Where document databases fit

They fit content management, catalogues with varied attributes, user profiles and settings, event payloads, and any aggregate that is read and written as a whole. They fit less well when data is highly connected and queried from many angles (orders by customer, by product, by warehouse, by day), when many-to-many relationships dominate, or when invariants span documents. A useful test: if you find yourself copying the same fact into many documents and writing code to keep the copies consistent, you are hand-building what a relational database does for you.

```quiz
Q: A messaging app stores each conversation as one MongoDB document with all of its messages in an embedded array. Which problem appears first as popular group chats grow?
- [ ] Queries for one conversation need a join
- [x] Large conversations make every read and write move a huge document, and very large ones hit the 16 MiB document limit
- [ ] MongoDB cannot index fields inside arrays
- [ ] Messages become eventually consistent
> One conversation is a single document, so reading the last 50 messages fetches or scans the whole array, and appending a message rewrites a growing document. Busy conversations become slow long before they hit the hard 16 MiB limit. Store messages in their own collection keyed by conversation id and time (or bucket them into documents of, say, 100 messages each) and keep only summary fields in the conversation document. MongoDB can index array elements with multikey indexes, so that option is wrong.
```

## Wide-column stores {#d5-wide-column}

A **wide-column store** (also called a column-family store) organises data as **partitions** identified by a **partition key**, where each partition holds many rows kept sorted by **clustering columns**. Apache Cassandra, ScyllaDB, HBase and Google Cloud Bigtable are the main examples. The name is confusing: these are not the "columnar" databases used for analytics (such as ClickHouse, BigQuery or Redshift, which store each column separately to scan it fast). "Wide" refers to how a single partition can hold a very large number of sorted rows or columns, for example every reading from one sensor for one day.

### The data model

Think of a two-level sorted map: **partition key → (clustering key → row)**. In Cassandra's CQL:

```sql title="messages.cql"
CREATE TABLE messages_by_conversation (
  conversation_id uuid,
  day             date,          -- bucket: one partition per conversation per day
  sent_at         timeuuid,      -- clustering column: sorted within the partition
  sender_id       uuid,
  body            text,
  PRIMARY KEY ((conversation_id, day), sent_at)
) WITH CLUSTERING ORDER BY (sent_at DESC);

-- The query the table was designed for: newest 50 messages of a conversation today.
SELECT sender_id, body FROM messages_by_conversation
WHERE conversation_id = ? AND day = ? LIMIT 50;
```

The double parentheses make `(conversation_id, day)` the partition key: it is hashed to decide which nodes store the partition. `sent_at` is the clustering column: within the partition, rows are stored on disk in descending time order, so "newest 50" is a sequential read from the start of one partition. Queries must supply the full partition key; filtering on `sender_id` alone is rejected unless you add an index or explicitly allow a full scan.

That gives the modelling rule for wide-column stores: **one table per query**. If you also need "messages sent by a user", you create `messages_by_sender` and write each message twice. Writes are cheap, so duplication is the normal way to support more queries; joins do not exist.

The `day` in the partition key is **bucketing**: it stops one busy conversation from growing a single unbounded partition. Cassandra operators commonly aim to keep partitions below roughly 100 MB and well under a few hundred thousand rows; very large partitions slow reads, repairs and compaction. The right bucket (hour, day, month) comes from arithmetic: expected rows per key per period multiplied by row size.

### The write path: why writes are so cheap

Wide-column stores are built on LSM trees. A write appends to a **commit log** on disk (for durability) and inserts into an in-memory sorted table, the **memtable**. When the memtable fills, it is flushed to disk as an immutable sorted file, an **SSTable** (sorted string table). Nothing is updated in place: an update is a newer version of the cell, and a delete is a special marker called a **tombstone**. Reads merge the memtable and the SSTables, newest version wins. In the background, **compaction** merges SSTables, keeping only the newest version of each cell and eventually dropping tombstones.

```mermaid title="LSM write and read path"
flowchart LR
  W["Write"] --> CL["Commit log (append, for crash recovery)"]
  W --> MT["Memtable (sorted, in memory)"]
  MT -->|"flush when full"| S2["SSTable 2 (newest)"]
  S1["SSTable 1 (older)"] --> C["Compaction merges and drops old versions"]
  S2 --> C
  R["Read"] --> MT
  R --> S2
  R --> S1
```

What to notice: writes touch only an append-only log and memory, which is why they are cheap; reads may have to look in several places, which is the price, and compaction exists to keep that number small.

The simulation below is that write path in miniature, with a memtable that holds three entries.

```js title="lsm-write-path.js"
// The write path of a wide-column store (Cassandra, HBase, Bigtable) in miniature:
// writes go to an in-memory memtable; when it fills, it is flushed as an immutable,
// sorted SSTable. Reads check the memtable, then SSTables from newest to oldest.
const MEMTABLE_LIMIT = 3;
let memtable = new Map();
let sstables = [];                       // newest last; each a sorted [key, value] list
let ts = 0;
const TOMBSTONE = 'tombstone';

function flush() {
  const sorted = [...memtable.entries()].sort(([a], [b]) => (a < b ? -1 : 1));
  sstables.push(sorted);
  memtable = new Map();
}
function write(key, value) {
  memtable.set(key, { value, ts: ++ts });   // never update in place: append a new version
  if (memtable.size >= MEMTABLE_LIMIT) flush();
}
const del = key => write(key, TOMBSTONE);   // a delete is a write of a marker
function read(key) {
  let looked = 1;
  if (memtable.has(key)) return { ...memtable.get(key), looked };
  for (let i = sstables.length - 1; i >= 0; i--) {
    looked++;
    const hit = sstables[i].find(([k]) => k === key);  // real engines use a Bloom filter
    if (hit) return { ...hit[1], looked };              // and an index, not a scan
  }
  return { value: undefined, looked };
}
function compact() {                     // merge all SSTables, keep the newest version,
  const merged = new Map();              // and drop tombstones (safe here: one replica)
  for (const t of sstables) for (const [k, v] of t)
    if (!merged.has(k) || merged.get(k).ts < v.ts) merged.set(k, v);
  for (const [k, v] of merged) if (v.value === TOMBSTONE) merged.delete(k);
  sstables = [[...merged.entries()].sort(([a], [b]) => (a < b ? -1 : 1))];
}
const show = label => console.log(label.padEnd(26), '| sstables', sstables.length,
  '| sizes', sstables.map(t => t.length).join(',') || '-', '| memtable', memtable.size);

write('sensor:1', 20); write('sensor:2', 31); write('sensor:3', 18);   // flush #1
write('sensor:1', 21); write('sensor:4', 40); write('sensor:2', 32);   // flush #2
del('sensor:3'); write('sensor:1', 22);
show('after 8 writes');
for (const k of ['sensor:1', 'sensor:2', 'sensor:3', 'sensor:5']) {
  const r = read(k);
  console.log(`read ${k}: ${String(r.value).padEnd(9)} places checked ${r.looked}`);
}
flush(); compact();
show('after flush + compaction');
for (const k of ['sensor:1', 'sensor:3']) {
  const r = read(k);
  console.log(`read ${k}: ${String(r.value).padEnd(9)} places checked ${r.looked}`);
}
```

```output
after 8 writes             | sstables 2 | sizes 3,3 | memtable 2
read sensor:1: 22        places checked 1
read sensor:2: 32        places checked 2
read sensor:3: tombstone places checked 1
read sensor:5: undefined places checked 3
after flush + compaction   | sstables 1 | sizes 3 | memtable 0
read sensor:1: 22        places checked 2
read sensor:3: undefined places checked 2
```

Follow the reads. `sensor:1` was written three times; the newest value, 22, is in the memtable, so one place is checked. `sensor:2`'s newest value is in the second SSTable, two places. `sensor:3` was deleted: the tombstone in the memtable answers the read, and the older value 18 in the first SSTable is shadowed rather than removed. `sensor:5` never existed, so the read checks everywhere; real engines avoid most of that cost with a **Bloom filter** per SSTable, which can say "definitely not here" without reading the file ([[d5-bloom-filter]]). After compaction, one SSTable remains, the old versions and the tombstone are gone, and reads are cheaper.

Two production consequences follow. First, **heavy deletes are dangerous**: until compaction removes them, tombstones must be read and skipped, and a query that scans thousands of tombstones becomes slow or fails (Cassandra warns and eventually aborts such reads). In a replicated cluster, tombstones are kept for `gc_grace_seconds` (10 days by default) so a replica that missed the delete does not resurrect the data during repair. Queue-like tables, where rows are inserted and soon deleted, are the classic victim. Second, **compaction competes with live traffic** for disk bandwidth, and choosing a compaction strategy (size-tiered for write-heavy, leveled for read-heavy, time-window for time series with TTLs) is a real tuning decision.

### Tunable consistency and scale

Cassandra replicates each partition to a configurable number of nodes (a **replication factor**, typically 3) with no leader, and each query chooses a **consistency level**: `ONE`, `QUORUM`, `LOCAL_QUORUM` (a majority in the local data centre), `ALL`. Writing and reading at `QUORUM` with replication factor 3 makes a read overlap the latest successful write in the normal case ([[d4-quorums]]). For conditional writes ("insert if not exists"), Cassandra offers **lightweight transactions** built on Paxos; they need several round trips and should be used sparingly. HBase and Bigtable take a different route: each range of rows is served by exactly one server at a time, which gives strongly consistent single-row operations.

Adding nodes adds capacity roughly linearly, and multi-data-centre replication is built in. That combination, high write throughput, linear scale and multi-region availability, is why wide-column stores hold messaging histories, time series, activity feeds, IoT readings and audit logs at very large companies.

### Where wide-column stores struggle

Every query must be designed in advance, ad-hoc analytics need the data exported, there are no joins and no multi-partition transactions, and the operational surface (repairs, compaction, tombstones, node replacement) is larger than a managed relational database's. Choosing Cassandra for an application whose data fits on one PostgreSQL server trades a lot of flexibility for scale you do not need.

```quiz
Q: A Cassandra table is used as a job queue: workers insert a row per job and delete it when done, and a poller reads `SELECT ... FROM jobs WHERE queue = 'email' LIMIT 100`. After a busy week, the poll becomes very slow. Why?
- [ ] Cassandra cannot use LIMIT on a partition
- [ ] The partition key is missing from the query
- [x] Deleted rows leave tombstones that each read must scan past until compaction removes them after gc_grace_seconds
- [ ] Inserts are slow because each one updates a B-tree in place
> Deletes in an LSM-based store write tombstones; the poll reads the 'email' partition from its start and must skip every tombstone of every completed job before it finds 100 live rows. Tombstones are kept at least gc_grace_seconds (10 days by default) so replicas cannot resurrect deleted data. Queues belong in a queue system ([[d5-queues]]); if you must use Cassandra, bucket by time so old buckets are never read. The query does include the partition key, and inserts in an LSM tree are appends, not B-tree updates.
```

## Graph databases {#d5-graph-databases}

A **graph database** stores **nodes** (entities, such as people, products and accounts) and **edges** (relationships, such as FOLLOWS, BOUGHT and TRANSFERRED_TO), both of which can carry properties. Its queries are **traversals**: start at some nodes and follow edges, possibly for a variable number of hops. Neo4j, Amazon Neptune, TigerGraph, Memgraph and JanusGraph are graph databases. Most use the **property graph** model, queried with Cypher (and the new ISO standard GQL, published in 2024, which is based on it) or Gremlin. A second family, **RDF triple stores**, stores subject–predicate–object triples and is queried with SPARQL; it is common in knowledge graphs and linked data.

### Why a separate model

In a relational database, a relationship is a join. Following one relationship is cheap with an index. Following a chain of them, "accounts within four transfers of this flagged account", means joining a table to itself four times, or writing a recursive CTE, and each hop is an index lookup whose cost grows slowly with table size. Many graph databases store each node's edges alongside the node (**index-free adjacency**), so a hop is following a pointer rather than searching an index. More importantly, the query language expresses variable-length paths directly:

```text title="fraud-ring.cypher"
// Accounts reachable from a flagged account in 1 to 4 transfers, with the path.
MATCH path = (a:Account {id: $flagged})-[:TRANSFERRED_TO*1..4]->(b:Account)
WHERE b.created_at > date() - duration('P30D')
RETURN b.id, length(path) AS hops
ORDER BY hops LIMIT 100;
```

### How fast traversals grow

Before choosing a graph database, understand the shape of graph queries. The simulation below builds a seeded random social graph of 20,000 users with about 19 friends each, then walks outwards from one user, one hop at a time.

```js title="friend-hops.js"
// How fast does "friends of friends of ..." grow? A seeded random social graph.
function mulberry32(seed) {               // small deterministic PRNG
  return () => {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = mulberry32(42);
const USERS = 20_000, FRIENDS = 15;       // each user adds 15 friendships (undirected)
const adj = Array.from({ length: USERS }, () => new Set());
for (let u = 0; u < USERS; u++)
  while (adj[u].size < FRIENDS) {
    const v = Math.floor(rand() * USERS);
    if (v !== u) { adj[u].add(v); adj[v].add(u); }
  }
// Breadth-first search from user 0, recording what each extra hop costs.
const dist = new Map([[0, 0]]);
let frontier = [0], edgesWalked = 0;
console.log('hops | new people reached | total reached | edges walked so far');
for (let hop = 1; hop <= 4; hop++) {
  const next = [];
  for (const u of frontier) for (const v of adj[u]) {
    edgesWalked++;                        // one "follow a pointer" step per edge
    if (!dist.has(v)) { dist.set(v, hop); next.push(v); }
  }
  frontier = next;
  console.log(`${String(hop).padStart(4)} | ${String(next.length).padStart(18)} | ` +
    `${String(dist.size - 1).padStart(13)} | ${String(edgesWalked).padStart(19)}`);
}
const avgDegree = adj.reduce((s, a) => s + a.size, 0) / USERS;
console.log(`average friends per user: ${avgDegree.toFixed(1)}`);
```

```output
hops | new people reached | total reached | edges walked so far
   1 |                 28 |            28 |                  28
   2 |                522 |           550 |                 582
   3 |               7359 |          7909 |               10595
   4 |              12085 |         19994 |              153137
average friends per user: 19.0
```

One hop reaches 28 people. Two hops reach 550, three reach about 7,900, and four reach almost all 20,000 users, after walking over 150,000 edges. This is the **small-world** property of social graphs, and it teaches two things. Two or three hops are cheap and useful ("people you may know", "products bought by people who bought this"); a graph database answers them in milliseconds. Unbounded or deep traversals touch most of the graph whatever database you use, so production queries always limit depth, filter early and cap results. The cost of a traversal depends on how many edges it touches, not on the total graph size, which is the real advantage over repeated index lookups.

### When to use one, and when not

Graph databases earn their place when **the relationships are the data** and queries traverse them in ways you cannot fix in advance: fraud and money-laundering rings, recommendation by collaborative paths, access-control graphs ("can this user reach this document through any group?"), network and dependency topology, knowledge graphs.

They are a poor fit for simple lookups, for aggregations over everything (sales per month), and for very high write volumes. Sharding a graph is genuinely hard, because any partitioning cuts edges and turns cheap hops into network calls; many graph databases scale reads with replicas but keep the full graph on each machine. That makes them a common **secondary** store: the system of record stays relational, and the graph is built or updated from it.

Two cheaper alternatives cover many cases. **Recursive CTEs** in PostgreSQL handle shallow hierarchies (org charts, category trees, bill of materials) well. And **adjacency lists in a key-value store** (a Redis set of follower ids per user) serve one-hop questions at huge scale, which is how most social networks store "who follows whom"; multi-hop questions are then computed offline in batch.

```quiz
Q: A social network with 500 million users wants to show "followers you know" (people you follow who also follow this profile) on every profile view. Which storage design fits best?
- [ ] A graph database holding the whole follower graph, queried with a two-hop traversal per page view
- [x] Follower and following lists stored per user in a partitioned key-value or wide-column store, intersected for the two users being viewed
- [ ] A relational table of follows with a self-join per page view on a single primary
- [ ] A document per user containing every follower embedded
> The question needs exactly two sets, "whom I follow" and "who follows this profile", and their intersection. Storing each user's lists under their own key spreads 500 million users across many nodes and answers each view with two key reads. A single graph database holding a graph of this size on every machine is hard to scale for page-view traffic; a self-join on one primary will not keep up; and embedding every follower in one document creates unbounded documents for popular accounts.
```

## Polyglot persistence and its cost {#d5-polyglot-persistence}

**Polyglot persistence** means using several kinds of database in one system, each for the data and queries it handles best. A typical e-commerce platform keeps orders and payments in PostgreSQL, sessions and carts in Redis, product search in Elasticsearch or OpenSearch, images in object storage, clickstream events in a log such as Kafka and analytics in a warehouse. Each choice is sensible on its own. The cost appears where the stores meet.

### System of record and derived data

The first rule of polyglot design is to name, for every piece of data, its **system of record**: the one store whose copy is authoritative. Everything else is **derived data**: a search index, a cache, a materialised view, a warehouse table, a recommendation graph. Derived data can always be rebuilt from the system of record. If two stores both believe they are authoritative for the same fact, you will eventually have two different answers and no way to know which is right.

```mermaid title="One system of record, several derived stores"
flowchart LR
  API["Order API"] --> PG[("PostgreSQL: orders, payments (system of record)")]
  PG -->|"outbox / CDC"| K["Kafka change stream"]
  K --> ES[("Search index")]
  K --> WH[("Warehouse")]
  K --> RC[("Redis read cache")]
  API --> RS[("Redis: sessions, carts")]
```

What to notice: writes for orders go to exactly one place, PostgreSQL. The search index, warehouse and cache are fed from its change stream, never written by the API directly. Sessions live only in Redis because they are their own system of record (losing them logs people out, which is acceptable).

### Keeping derived stores in step

The tempting way to update a search index is a **dual write**: the application commits to the database, then calls the search engine. It looks fine in testing, and it drifts in production, because the two writes are not atomic. The process can crash between them, the second call can time out (did it apply or not?), and two concurrent updates to the same record can reach the two stores in different orders. The simulation below runs 100,000 price updates for 5,000 products with a 0.2% indexing failure rate and a 0.05% chance of crashing between the writes, and compares it with a **transactional outbox**: the order row and an "event" row are written in one database transaction, and a separate relay delivers events to the index, retrying until each succeeds, using idempotent upserts keyed by product id.

```js title="dual-write-vs-outbox.js"
// Keeping a search index in step with the system of record.
// Dual write: the app writes PostgreSQL, then Elasticsearch, as two separate steps.
// Outbox: the app writes the row and an outbox event in ONE transaction; a relay
// retries delivery to the index until it succeeds, using idempotent upserts.
function mulberry32(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const N = 100_000;                 // product updates
const P_INDEX_FAIL = 0.002;        // index call times out or errors
const P_CRASH_BETWEEN = 0.0005;    // app process dies after the DB commit, before indexing

function dualWrite(rand) {
  const db = new Map(), index = new Map();
  for (let i = 0; i < N; i++) {
    const id = i % 5_000, price = i;            // 5,000 products, each updated 20 times
    db.set(id, price);                          // step 1 commits
    if (rand() < P_CRASH_BETWEEN) continue;     // step 2 never happens
    if (rand() < P_INDEX_FAIL) continue;        // step 2 fails; app logs and moves on
    index.set(id, price);
  }
  return { db, index };
}
function outbox(rand) {
  const db = new Map(), index = new Map(), box = [];
  let deliveryAttempts = 0;
  for (let i = 0; i < N; i++) {
    const id = i % 5_000, price = i;
    db.set(id, price); box.push({ id, price }); // same transaction: both or neither
  }
  for (const ev of box) {                       // relay: retry until delivered
    do { deliveryAttempts++; } while (rand() < P_INDEX_FAIL);
    index.set(ev.id, ev.price);                 // upsert by id is safe to repeat
  }
  return { db, index, deliveryAttempts };
}
function drift({ db, index }) {
  let missing = 0, stale = 0;
  for (const [id, price] of db) {
    if (!index.has(id)) missing++;
    else if (index.get(id) !== price) stale++;
  }
  return { missing, stale };
}
const d = drift(dualWrite(mulberry32(7)));
const o = outbox(mulberry32(7));
const od = drift(o);
console.log(`dual write: products wrong in search = ${d.missing + d.stale} ` +
  `(missing ${d.missing}, stale price ${d.stale}) of 5000`);
console.log(`outbox    : products wrong in search = ${od.missing + od.stale}; ` +
  `delivery attempts ${o.deliveryAttempts} for ${N} events`);
```

```output
dual write: products wrong in search = 7 (missing 0, stale price 7) of 5000
outbox    : products wrong in search = 0; delivery attempts 100216 for 100000 events
```

Seven products show the wrong price in search, with no error anywhere to tell anyone, and they will stay wrong until someone happens to edit them again. The outbox version ends with zero drift at the cost of about 0.2% extra delivery attempts and some delay between commit and index update. The same effect is available with **change data capture (CDC)**, which reads the database's own replication log (for example, Debezium reading the PostgreSQL write-ahead log or MySQL binlog) and publishes every committed change. Both are taught in [[d4-outbox-cdc]], and building views from a change stream is covered in [[d5-cdc-materialized-views]].

### The real costs

Each additional database brings costs that are easy to underestimate:

- **Operations**: backups, restores, upgrades, monitoring, capacity planning, security patching and on-call knowledge, per engine. A managed service removes some of this, not all.
- **Consistency gaps**: derived stores lag. A user who edits a product and immediately searches may not see the edit. You must decide, per feature, whether that lag is acceptable and design around it.
- **Failure coupling**: the request path now depends on several systems. If the page needs PostgreSQL *and* Redis *and* search to render, its availability is roughly the product of theirs ([[d4-availability]]).
- **Data duplication and privacy**: deleting a user's data (for GDPR, for example) now means deleting it from every store and every backup.
- **Skills**: each engine has its own failure modes. Five databases run by a team of four means nobody is an expert in any of them.

The usual guidance is **one store per bounded context, not per feature**, and a high bar for adding a new engine: name the requirement the existing store cannot meet, at the scale you will actually have. PostgreSQL alone covers relational data, JSON documents (JSONB), basic full-text search, geospatial queries (PostGIS), and queues for moderate volumes (`SELECT ... FOR UPDATE SKIP LOCKED`). For many products, "Postgres plus Redis plus object storage" is the whole architecture for years.

```quiz
Q: A team updates PostgreSQL and then, in the same request handler, writes the same change to Elasticsearch. Occasionally search results show old data that never gets corrected. What is the most robust fix?
- [ ] Write to Elasticsearch first, then PostgreSQL
- [ ] Wrap both calls in a database transaction
- [x] Write the change and an outbox event in one PostgreSQL transaction (or use CDC), and let a relay apply events to the index with retries and idempotent upserts
- [ ] Rebuild the whole index from PostgreSQL every night
> Reordering the writes only changes which store is wrong after a failure. A database transaction cannot include the external Elasticsearch call. A nightly rebuild bounds how long drift lasts but leaves up to a day of wrong results. The outbox (or CDC) makes the database commit the single source of truth and turns indexing into a retryable, at-least-once process; idempotent upserts by id make duplicates harmless.
```

## Choosing a database: a procedure

Choosing well is mostly asking questions in the right order. The flowchart summarises the procedure; the list below explains each step.

```mermaid title="A first-pass decision procedure"
flowchart TD
  A["List access patterns and invariants"] --> B{"Invariants across many records? (money, stock, bookings)"}
  B -->|yes| R["Relational (or distributed SQL if it outgrows one primary)"]
  B -->|no| C{"Access always by a known key?"}
  C -->|"yes, tiny records, cache or ephemeral"| KV1["In-memory key-value (Redis)"]
  C -->|"yes, durable, huge scale"| KV2["Partitioned key-value (DynamoDB)"]
  C -->|no| D{"Shape of the data and queries?"}
  D -->|"self-contained aggregates"| DOC["Document store, or JSONB in Postgres"]
  D -->|"huge append-heavy time-ordered data"| WC["Wide-column store"]
  D -->|"multi-hop relationships"| G["Graph store, often secondary"]
  D -->|"text relevance"| S["Search engine as a derived store"]
```

What to notice: the first question is about invariants, not scale. Scale changes *which* relational or NoSQL product you pick; invariants decide whether you can afford to lose multi-record transactions at all.

1. **List access patterns and invariants.** Every read and write, with its frequency and latency target, and every rule that must never be violated. This is the input to everything else ([[d5-access-patterns]]).
2. **Classify the invariants.** Rules that span many records (double-entry balances, stock, seat booking, unique usernames across the system) want a database that enforces them in one transaction. Rules confined to one record (a profile's fields are valid) work in any model with conditional writes.
3. **Estimate scale.** Peak reads and writes per second, data volume after three years, growth rate. Do the arithmetic (next section). Most products fit one relational primary for a long time.
4. **Match query shape to model.** Known key lookups: key-value. Self-contained aggregates: document. Huge, time-ordered, append-mostly data read by key and range: wide-column. Deep relationships: graph. Relevance-ranked text: a search engine. Everything else, and anything with ad-hoc reporting: relational.
5. **Weigh consistency needs per feature.** Which reads must see the latest write, and which tolerate seconds of lag ([[d4-cap]])?
6. **Count the operational cost.** Managed or self-hosted, team experience, backup and restore story, cost at your scale, vendor lock-in (DynamoDB's API, for example, exists only on AWS).
7. **Prefer fewer engines.** Add a store only when you can name what the existing one cannot do.

## Worked estimates

Three workloads, each with stated assumptions, show how the arithmetic drives the choice.

**1. An online shop's orders.** Assume 1 million orders per day, peak traffic 10 times the daily average, each order writing about 6 rows (order, 4 lines, a payment) of about 300 bytes, plus indexes doubling storage.

- Average orders per second = 1,000,000 / 86,400 ≈ 11.6. Peak ≈ 116 orders per second ≈ 700 row writes per second.
- Storage per day ≈ 1,000,000 × 6 × 300 bytes = 1.8 GB; with indexes ≈ 3.6 GB per day ≈ 1.3 TB per year.
- **Verdict**: a single PostgreSQL primary handles a few hundred transactions per second comfortably, and a few terabytes fit one server. Orders need multi-row transactions. Relational, with read replicas for browsing traffic and time-partitioned tables for old orders.

**2. A chat app's messages.** Assume 50 million daily active users sending 40 messages each, peak 3 times the average, 300 bytes per message including metadata, replication factor 3.

- Messages per day = 50,000,000 × 40 = 2 billion. Average ≈ 2,000,000,000 / 86,400 ≈ 23,000 per second; peak ≈ 70,000 writes per second.
- Raw storage per day ≈ 2 × 10⁹ × 300 bytes = 600 GB; per year ≈ 219 TB; with three replicas ≈ 660 TB.
- **Verdict**: no single relational primary absorbs 70,000 inserts per second plus 660 TB per year. Reads are "latest messages of one conversation", a partition key plus a time range, and there are no invariants across conversations. A wide-column store (Cassandra, ScyllaDB, Bigtable) partitioned by conversation and time bucket fits exactly. Conversation membership and user accounts, which are small and relational, can still live in PostgreSQL.

**3. Web sessions.** Assume 10 million concurrent sessions of 1 KB each, read on every request at 50,000 requests per second, written on login and occasionally updated, expiring after 30 minutes of inactivity.

- Memory ≈ 10,000,000 × 1 KB = 10 GB, plus overhead (Redis per-key overhead is tens of bytes, so budget about 12–15 GB).
- 50,000 reads per second is within one Redis node's capacity for small values (a single node commonly serves around 100,000 simple operations per second; this varies with hardware and command mix), and a cluster of a few shards leaves headroom.
- **Verdict**: an in-memory key-value store with TTLs, replicated so a node failure does not log everyone out. Losing a few seconds of session updates on failover is acceptable, which is exactly the trade Redis makes.

```quiz
Q: A metrics service ingests 200,000 data points per second, each 50 bytes, kept for 90 days. Roughly how much raw data does it hold, before replication and compression?
- [ ] About 7.8 TB
- [x] About 78 TB
- [ ] About 780 GB
- [ ] About 780 TB
> 200,000 × 50 bytes = 10 MB per second. One day is 86,400 seconds, so 864 GB per day. Ninety days is about 77.8 TB. The 7.8 TB answer drops a factor of ten (it is roughly nine days). That volume and write rate point to a time-series or wide-column store with time-bucketed partitions and TTL-based expiry, and in practice compression typically shrinks time-series data several-fold.
```

## Trade-offs and alternatives

| Model | Read latency for its main pattern | Consistency | Cost at scale | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Relational (single primary + replicas) | Low for indexed lookups and joins | Strong on the primary; replicas lag | Low to moderate; scale-up hardware gets expensive at the top | Low to start; sharding is hard | Primary failover takes seconds to minutes; replicas keep serving reads | Data is structured and related, invariants span rows, queries will evolve |
| Distributed SQL (Spanner, CockroachDB, YugabyteDB, TiDB) | Low for single-range reads; higher for writes (consensus round trips) | Strong, serialisable transactions across shards | High (more nodes, premium licences or cloud pricing) | Moderate to run, low for application developers | Survives node and zone loss automatically; minority side unavailable | You need SQL and transactions beyond one primary's write capacity or across regions |
| In-memory key-value (Redis) | Sub-millisecond | Single-key atomic; async replication can lose writes on failover | RAM is the cost driver | Low | Failover loses recent writes unless configured otherwise; restart without persistence loses everything | Caches, sessions, counters, rate limits, leaderboards |
| Durable key-value (DynamoDB) | Single-digit ms at any scale | Per-item; eventual by default, strong reads optional on the base table | Pay per request and storage; cheap at moderate scale, can be costly for heavy scans | Low to operate, high to model well | Multi-zone replication built in; hot keys throttle | Known key-based access, spiky or huge scale, minimal operations |
| Document (MongoDB, Firestore) | Low for whole-aggregate reads | Per-document atomic; multi-document transactions available at extra cost | Moderate | Moderate | Replica-set election takes seconds; majority write concern prevents loss | Self-contained aggregates with varied shapes and evolving fields |
| Wide-column (Cassandra, Bigtable) | Low for partition-key + range reads | Tunable per query (Cassandra); strong per row (Bigtable, HBase) | Efficient per byte at very large scale | High: query-first modelling, compaction, repairs | Leaderless: keeps serving through node loss at suitable consistency levels | Huge append-heavy datasets read by key and time range, multi-region writes |
| Graph (Neo4j, Neptune) | Low for short traversals | Usually ACID on one machine or cluster | Moderate; hard to shard | Moderate; new query language | Typically leader-based clusters | Relationship-centric queries of variable depth |
| Search engine (Elasticsearch, OpenSearch) | Low for relevance and faceted queries | Near-real-time (refresh about every second by default) | Moderate to high (memory, replicas) | Moderate | Not a system of record; rebuildable from source | Full-text, fuzzy and faceted search over data owned elsewhere |

Two broader alternatives deserve a sentence each. **PostgreSQL as a multi-model database** (JSONB, full-text search, PostGIS, extensions such as pgvector for embeddings) delays polyglot complexity for a long time. **Event sourcing** stores every change as an immutable event and derives all views from the log, making polyglot projections a first-class design rather than a synchronisation problem, at the cost of a much less familiar programming model ([[d5-event-sourcing]]).

## Failure walkthroughs

### The schemaless collection that became unreadable

1. A team launches with a document database and no validation. The first version writes `{ "name": "Ada Lovelace" }`.
2. Version 2 splits names: `{ "firstName": "Ada", "lastName": "Lovelace" }`. Old documents are not migrated.
3. Version 3 renames `lastName` to `surname` in one service but not another, which still writes `lastName`.
4. A year later, the collection holds four shapes. Every reader carries code for all of them; a new report silently skips documents without `surname`; a marketing export sends "Dear undefined".
5. **Fix**: version documents (`schemaVersion`), add collection validation for core fields, migrate lazily on read-and-write or with a backfill job, and treat the schema as a contract even though the database does not force you to. "Schemaless" moves the schema into code; it does not remove it.

### A Redis node restarts without persistence

1. Redis holds sessions and rate-limit counters, with persistence turned off "for speed" and no replica.
2. The host is patched and rebooted. Redis starts empty.
3. Every user is logged out at once and logs back in, a login spike that hits the user database at many times normal load. Rate-limit counters reset, so an abusive client gets a fresh allowance.
4. **Fix**: decide per use whether the data may be lost. For sessions, run a replica with automatic failover (Redis Sentinel or a managed service) and enable AOF with `appendfsync everysec`, which bounds loss to about a second of writes. Protect the backing database from login stampedes with admission control ([[d5-cache-stampede]]).

### A Cassandra node fails during peak

1. A 12-node Cassandra cluster with replication factor 3 serves reads and writes at `LOCAL_QUORUM`. One node's disk fails.
2. Every partition that had a replica on the failed node now has 2 of 3 replicas available. `LOCAL_QUORUM` needs 2, so all reads and writes still succeed. Writes destined for the dead node are stored as **hints** on coordinators for a limited window (3 hours by default).
3. Latency rises slightly: the surviving replicas of those partitions serve more traffic.
4. If a *second* node holding replicas of the same partitions fails, those partitions drop to 1 replica and `LOCAL_QUORUM` operations on them fail, while partitions elsewhere are unaffected.
5. The node is replaced; it streams its data from the surviving replicas, and a **repair** reconciles anything hints did not cover. Without regular repairs, replicas slowly diverge.

### The search index that quietly drifted

1. Product prices are dual-written to PostgreSQL and the search engine, as in the simulation above.
2. During a deploy, pods are killed mid-request a few hundred times. Each kill between the two writes leaves the index with an old price.
3. Customers see one price in search and another at checkout. Support tickets trickle in; no alert fires, because nothing errored.
4. **Fix**: switch to outbox or CDC; add a nightly reconciliation job that compares a checksum per product between the system of record and the index and re-indexes mismatches. Reconciliation is the safety net for every derived store.

## In real systems

- **PostgreSQL** is the default relational choice for new products: strict, extensible, strong JSONB support. **MySQL** powers many of the largest web companies, often sharded with **Vitess** (originally built at YouTube). Managed variants such as Amazon Aurora and Google AlloyDB separate storage from compute to speed up replicas and failover.
- **DynamoDB** grew from the ideas of Amazon's 2007 Dynamo paper, though its internals today differ (it uses leader-based replication per partition). It is widely used for shopping carts, gaming state and serverless back ends, and its design guidance recommends modelling many entity types in one table around access patterns ("single-table design").
- **Cassandra** grew out of Facebook's inbox search and is used for messaging, time series and activity data at large scale; **ScyllaDB** is a compatible C++ reimplementation. **Bigtable** underlies many Google services and is available on Google Cloud; **HBase** is its open-source counterpart on Hadoop.
- **MongoDB** is the most widely used document database, common for content, catalogues and mobile back ends; **Firestore** offers documents with real-time sync to clients.
- **Redis** (and its open-source fork **Valkey**, created in 2024 after Redis changed its licence) is the standard cache, session store, rate limiter and leaderboard.
- **Neo4j** and **Amazon Neptune** serve fraud detection, recommendations and knowledge graphs, usually alongside a relational system of record.
- **Spanner** and **CockroachDB** provide SQL with serialisable transactions across regions, using consensus replication and, in Spanner's case, tightly synchronised clocks.

## Common mistakes

**Choosing NoSQL because "SQL does not scale".** Relational databases scale reads with replicas and run very large workloads on one primary. Choose a NoSQL store when you can name the requirement, such as 70,000 writes per second of append-only data, not as a precaution.

**Choosing a database before listing the queries.** Key-value and wide-column stores only serve queries their keys were designed for. List the access patterns first, then pick the model.

**Treating "schemaless" as "no schema".** The schema moves into application code, spread across versions. Version documents, validate core fields, and plan migrations.

**Moving money or inventory into a store without multi-record transactions, then rebuilding them by hand.** If the invariant spans records, either keep it in a store that enforces it, or redesign so the invariant lives inside one record with conditional writes.

**Using `KEYS *` or full scans in production.** Redis `KEYS` blocks the server while it walks every key; use `SCAN`. DynamoDB scans read and bill every item.

**Embedding unbounded arrays in documents.** Comments, messages, events and followers grow without limit; put them in their own collection.

**Dual-writing derived stores.** It drifts silently. Use an outbox or CDC, with reconciliation as a safety net.

**Adding a database per feature.** Every engine adds backups, monitoring, upgrades and on-call knowledge. Prefer one store per bounded context and a high bar for new engines.

**Assuming a NoSQL store is always faster.** A key lookup in PostgreSQL with a primary key index takes well under a millisecond on a warm cache. NoSQL stores are faster at *their* access pattern at *their* scale, and often slower at everything else.

## Interview perspective

Database choice comes up in almost every design interview, usually right after the requirements and estimates: "what would you store this in?". Interviewers are not looking for a favourite database; they want to hear the choice derived from access patterns, invariants and numbers, and the trade-off acknowledged.

> [!INTERVIEW] What a strong answer sounds like
> "Orders and payments need multi-row transactions and the volume is about 120 writes per second at peak, so PostgreSQL with a synchronous standby and a couple of read replicas. Product search goes to OpenSearch, fed from Postgres through CDC, so search may lag by a second or two, which is fine. Carts and sessions in Redis with TTLs. If order volume grew a hundredfold, I'd first partition orders by time, then shard by customer id with Vitess or Citus, before considering a different engine."

Questions you should expect, and what a strong answer covers:

- **"SQL or NoSQL for this?"** Start from access patterns and invariants, give the numbers, name the specific requirement that tips the choice, and say what you give up.
- **"Why not just use MongoDB for everything?"** Cross-document invariants, ad-hoc queries and reporting, unbounded arrays, and the operational benefit of a well-understood relational core; then where documents genuinely help.
- **"How would you model this in DynamoDB / Cassandra?"** Partition key from the main access pattern, sort or clustering key for ranges, one table (or index) per extra query, bucketing to bound partition size, and the hot-key risk.
- **"How do you keep the search index in sync?"** Outbox or CDC, idempotent consumers, ordering per key, reconciliation, and acceptance of lag.
- **"When would you use a graph database?"** Variable-depth relationship queries (fraud rings, recommendations, permissions); usually as a secondary store; and why sharding a graph is hard.
- **"What's NewSQL?"** Distributed SQL with consensus replication: SQL and serialisable transactions across shards and regions, paying in write latency and cost.

Follow-ups interviewers push on: "What is the write rate in numbers?", "Which queries does your key design not support?", "What happens to the search index if the consumer is down for an hour?", "How would you migrate if your choice turns out wrong?" and "What does the user see while the derived store lags?".

Mistakes that cost candidates: naming a database before stating requirements; picking Cassandra or MongoDB for a small transactional workload "for scale"; forgetting that Redis is in-memory and asynchronously replicated; proposing dual writes; claiming NoSQL databases have no schema or no transactions at all; and listing five databases without explaining how they stay consistent.

## Practice

### Easy: match the workload to the store

For each workload, pick a database family and give one reason: (a) a bank's double-entry ledger; (b) a per-user API rate limiter allowing 100 requests per minute; (c) a news site's articles, each with a different set of embedded media, author boxes and related links, edited by journalists; (d) temperature readings from 2 million sensors every 10 seconds, queried as "last 24 hours of sensor X"; (e) "which of my colleagues can approve this expense, through any chain of delegation?".

> [!HINT] Hint
> For each, ask: is there an invariant across records, what is the access key, and how much data arrives per second?

> [!HINT] Solution
> (a) **Relational**: every transfer must debit and credit atomically, and balances must reconcile; multi-row ACID and constraints are the point. (b) **In-memory key-value** (Redis): a counter per user per minute with `INCR` and a TTL; atomic, sub-millisecond, and losing it briefly on failover is acceptable. (c) **Document** (or PostgreSQL JSONB): each article is a self-contained aggregate with a varying structure, read and edited as a whole. (d) **Wide-column or time-series store**: 2,000,000 / 10 = 200,000 writes per second, append-only, read by sensor and time range; partition by (sensor, day) with readings clustered by time, and expire old data with TTLs. (e) **Graph** (or a recursive CTE if the delegation chains are short and the data is small): a variable-depth traversal over delegation edges.

### Medium: model a ride-hailing trip store

A ride-hailing app records trips. Access patterns: (1) get a trip by id (rider app, driver app, support); (2) list a rider's trips, newest first, 20 per page; (3) list a driver's trips for a given week, for payouts; (4) update a trip's status as it progresses, without two drivers ever accepting the same trip. Volume: 20 million trips per day, each trip updated about 8 times, 1 KB per trip. Choose a store, design the keys or tables, and explain how pattern (4) is made safe.

> [!HINT] Hint
> Compute the write rate first. Then design one table or index per access pattern. For (4), look for a conditional write on a single record.

> [!HINT] Solution
> **Numbers**: 20,000,000 × 9 writes (1 insert + 8 updates) / 86,400 ≈ 2,100 writes per second on average, perhaps 6,000–8,000 at peak. Storage ≈ 20 GB per day, about 7 TB per year. This is at the edge of one relational primary for writes and beyond it for long-term storage, and the access patterns are all key-based, so a partitioned key-value or wide-column store fits; a sharded relational database is also defensible.
>
> **Design (DynamoDB style)**: base table with partition key `TRIP#<trip_id>`, holding the current trip state: pattern (1) is a get. A global secondary index with partition key `RIDER#<rider_id>` and sort key `created_at` serves pattern (2) with a descending query and a page cursor. A second index with partition key `DRIVER#<driver_id>#<iso_week>` and sort key `created_at` serves pattern (3); including the week bounds each partition. In Cassandra, the same idea is three tables (`trips_by_id`, `trips_by_rider`, `trips_by_driver_week`) written together, ideally from a change stream so they cannot drift.
>
> **Pattern (4)**: driver acceptance is a conditional write on the single trip item: `UPDATE ... SET status = 'ACCEPTED', driver_id = :d WHERE status = 'REQUESTED'` (a DynamoDB condition expression, or a Cassandra lightweight transaction). Exactly one driver's update succeeds; the others get a condition failure and are told the trip is taken. Because the invariant ("one driver per trip") lives inside one record, no multi-record transaction is needed. Payments, which span rider, driver and ledger accounts, go to a relational ledger.

### Hard: choose storage for a marketplace and defend it

Design the storage for a second-hand marketplace: 30 million listings with photos, free-text search with filters (price, category, location radius), sellers' inventories, buyers' saved searches with alerts when matching items appear, offers and checkout with escrow payments, and messages between buyers and sellers (5 million messages per day). Name every store, its system-of-record responsibilities, how derived stores are updated, what consistency each user-facing feature gets, and what you would *not* add at launch.

> [!HINT] Hint
> Separate data that needs transactions (money, listing state during checkout) from data that needs search, data that needs huge append-only storage, and data that is only files. Then decide which of those really need their own engine at launch.

> [!HINT] Solution
> **System of record: PostgreSQL** for users, listings (structured fields plus a JSONB column for category-specific attributes), offers, orders, escrow ledger and saved searches. Checkout runs in one transaction: mark the listing `SOLD` with a conditional update (`WHERE status = 'AVAILABLE'`), create the order and write ledger entries, so an item can never be sold twice and money always balances. Expected writes are hundreds per second; one primary with a synchronous standby and read replicas suffices, with listings partitioned by creation month for maintenance.
>
> **Photos: object storage** with a CDN; the database stores only object keys.
>
> **Search: OpenSearch as a derived store**, fed by CDC from the listings table through Kafka, indexing text, price, category and a geo-point. Consistency: a new listing appears in search within a few seconds; a sold listing may appear briefly, so the listing page and checkout always re-read PostgreSQL and show "sold". A nightly reconciliation compares listing versions.
>
> **Saved-search alerts**: a consumer of the same change stream matches new listings against saved searches (OpenSearch's percolator does exactly this, or a simple category-and-price prefilter in the consumer) and enqueues notifications. Alerts are eventually consistent by nature.
>
> **Messages**: 5 million per day is about 58 per second on average, a few hundred at peak, and about 1.5 GB per day at 300 bytes. That fits PostgreSQL comfortably for years, in a table partitioned by month and indexed by conversation and time. A wide-column store is the planned next step if volume grows a hundredfold, not a launch requirement.
>
> **Not at launch**: a graph database (recommendations can start as "similar category and price" from search), a separate document database (JSONB covers variable attributes), a separate time-series store. Redis only for sessions and rate limits. Total engines: PostgreSQL, Redis, OpenSearch, object storage, Kafka (or the outbox table polled directly at first). Each added engine is justified by a requirement PostgreSQL cannot meet: relevance-ranked geo search, file storage and sub-millisecond ephemeral data.

## Quick revision {#quick-revision}

- "SQL vs NoSQL" bundles four choices: data model, query language, transaction scope and scaling model. Decide each separately.
- Relational: tables, schema, constraints, joins, multi-row ACID, ad-hoc queries. Scale path: queries and indexes → scale up → read replicas → cache → partition tables → shard or distributed SQL.
- Check-then-write races; conditional updates, row locks, unique constraints or serialisable isolation fix them.
- Key-value: get/put/delete by key; Redis (in-memory, data structures, async replication) vs DynamoDB (durable, partition key + sort key, 400 KB items). Key design is the schema; scans read everything.
- Document: self-contained JSON aggregates, schema-on-read, single-document atomicity, MongoDB 16 MiB limit. Embed bounded owned data; reference unbounded or shared data.
- Wide-column: partition key → sorted clustering rows; one table per query; bucket partitions (aim well under ~100 MB); LSM write path (commit log, memtable, SSTables, compaction); tombstones make delete-heavy tables slow; tunable consistency.
- Graph: nodes and edges, traversals of variable depth; 2–3 hops cheap, deep hops touch most of the graph; hard to shard; often a secondary store.
- Polyglot: one system of record per fact; derived stores updated by outbox or CDC, never dual writes; reconcile; every engine adds ops, consistency gaps and failure coupling.
- Procedure: access patterns and invariants → scale estimate → model fit → consistency per feature → operational cost → fewest engines.
- Numbers: ~1M orders/day ≈ 12/s average; 2B messages/day ≈ 23k/s average; 10M × 1 KB sessions ≈ 10 GB of RAM.

## Key takeaways {#key-takeaways}

- Choose storage from access patterns, invariants and numbers, not from labels; the first question is whether rules span many records.
- Relational databases are the right default for structured transactional data, and they scale further than their reputation suggests.
- Key-value, document and wide-column stores trade query flexibility and multi-record transactions for predictable key-based access and horizontal scale; their key design is their schema.
- Graph databases are for relationship-heavy, variable-depth queries and usually sit beside a relational system of record.
- Every extra database needs a reason, an owner and a synchronisation strategy; derived stores are fed by outbox or CDC and checked by reconciliation.
- Do the arithmetic: most products fit one relational primary for years, and the workloads that do not are usually obvious from the estimates.
