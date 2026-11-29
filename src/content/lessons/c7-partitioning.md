---
summary: Partitioning splits one large PostgreSQL table into smaller physical tables that queries and maintenance can treat separately, while the application still sees a single table. You will learn how declarative partitioning works in PostgreSQL 16, how to choose a strategy and key, how rows are routed and partitions pruned, how indexes and constraints behave, and how to run retention without mass deletes.
difficulty: advanced
minutes: 80
objectives:
  - Explain what a partitioned table is in PostgreSQL and which work it makes cheaper or more expensive
  - Choose between range, list and hash partitioning and pick a partition key from real query patterns
  - Read an EXPLAIN plan to confirm plan-time and run-time partition pruning
  - Design primary keys, unique constraints and indexes that are legal and useful on a partitioned table
  - Run partition lifecycle operations (create ahead, attach, detach concurrently, drop) with the locks they need in mind
---

## Introduction

Imagine an `events` table that receives forty million rows a day and must keep thirteen months of history. After a year it holds well over ten billion rows. Three things start to hurt. Queries for "the last hour" still walk indexes that cover every row ever written. Retention means running `DELETE FROM events WHERE created_at < now() - interval '13 months'`, which marks hundreds of millions of rows dead, produces a flood of write-ahead log, and leaves bloat for `VACUUM` to clean. And every maintenance task — `VACUUM`, `REINDEX`, an index build — must process the whole table in one go.

**Table partitioning** answers all three. You declare one logical table, `events`, and tell PostgreSQL to store its rows in many smaller physical tables called **partitions**, one per month (say). The application keeps writing `INSERT INTO events` and `SELECT … FROM events`; PostgreSQL sends each row to the right partition and, when a query's `WHERE` clause rules partitions out, it does not read them at all. Retention becomes `DROP TABLE events_2024_10`, which removes a month of data almost instantly by deleting files instead of rows.

Partitioning is not a general speed-up. It helps when the data and the queries share a natural dimension — usually time, sometimes tenant or region — and it adds planning cost, constraint restrictions and operational work. This lesson teaches the mechanism precisely enough that you can tell which situation you are in. Everything here describes **PostgreSQL 16**; where a feature arrived in a specific version, the version is named, because older servers are still common.

## Before you start

- **Indexes and B-trees** — what an index is and why its depth grows with table size: [[c7-indexes]] and [[c7-btrees]].
- **Query plans** — reading `EXPLAIN` output, scan nodes and `Append`: [[c7-query-plans]] and [[c7-explain]].
- **Constraints** — primary keys, unique and foreign keys: [[c7-constraints]].
- **Locks** — table lock modes such as `ACCESS EXCLUSIVE` and `SHARE UPDATE EXCLUSIVE`: [[c7-locks]] and [[c7-table-lock-modes]].
- **MVCC and VACUUM** — why `DELETE` leaves dead tuples: [[c7-mvcc]]. Vacuum itself is taught in [[c7-vacuum]].

Partitioning inside one database is different from **sharding**, which splits data across many servers. The system-design view of both is in [[d4-partitioning]]; this lesson stays inside a single PostgreSQL instance.

## The intuition

Picture a filing cabinet for a company's invoices. One huge drawer holding every invoice since the company began works, but finding March's invoices means flipping past everything else, and throwing away invoices older than seven years means pulling out individual sheets one at a time. Now give the cabinet one drawer per month, labelled. A request for March opens one drawer. Retention means taking the oldest drawer out and shredding it whole. Cleaning a drawer does not disturb the others.

Three pieces of that picture map directly onto PostgreSQL:

| Cabinet | PostgreSQL |
|---|---|
| The cabinet as a whole, which you ask for invoices | The **partitioned table** (the parent) — it has no storage of its own |
| Each labelled drawer | A **partition** — an ordinary table with its own files and indexes |
| The label rule "March 2025" | The **partition bound**, derived from the **partition key** |
| Opening only the drawers whose labels match | **Partition pruning** |
| Filing a new invoice in the right drawer | **Tuple routing** |

The analogy stops working in one important place: a filing clerk can look up an invoice by number in any drawer, but PostgreSQL has no single index across all partitions. A lookup that does not mention the partition key must search every partition's index. That one fact drives most of the design rules later in this lesson.

## Declarative Partitioning {#c7-declarative-partitioning}

**Declarative partitioning** is PostgreSQL's built-in syntax for creating a partitioned table: you write `PARTITION BY` on the parent and `PARTITION OF … FOR VALUES …` on each partition, and the server itself enforces the bounds, routes rows and prunes partitions. It arrived in PostgreSQL 10 and became production-ready over versions 11 and 12, which added hash partitioning, default partitions, partitioned indexes, foreign keys and much faster pruning.

### Creating a partitioned table

```sql
CREATE TABLE events (
    id          bigint GENERATED ALWAYS AS IDENTITY,
    created_at  timestamptz NOT NULL,
    account_id  bigint      NOT NULL,
    kind        text        NOT NULL,
    payload     jsonb
) PARTITION BY RANGE (created_at);

CREATE TABLE events_2025_01 PARTITION OF events
    FOR VALUES FROM ('2025-01-01') TO ('2025-02-01');
CREATE TABLE events_2025_02 PARTITION OF events
    FOR VALUES FROM ('2025-02-01') TO ('2025-03-01');
```

Walk through it. The first statement creates `events` as a **partitioned table**. It looks like a table — it has columns, you can query it and insert into it — but it holds no rows itself and has no data files (`relkind = 'p'` in `pg_class`). The `PARTITION BY RANGE (created_at)` clause names the **strategy** (range) and the **partition key** (`created_at`). The next two statements create partitions. Each is a real table (`relkind = 'r'`) that inherits the parent's columns, and each carries a **bound**: rows with `created_at` from `2025-01-01` inclusive up to `2025-02-01` exclusive belong to `events_2025_01`.

Inserting through the parent works exactly as you would hope, and you can see where rows landed with the hidden `tableoid` column:

```sql
INSERT INTO events (created_at, account_id, kind)
VALUES ('2025-01-15 10:00+00', 42, 'login'),
       ('2025-02-03 09:30+00', 42, 'logout');

SELECT tableoid::regclass AS partition, created_at, kind FROM events;
--    partition    |       created_at       |  kind
-- ----------------+------------------------+--------
--  events_2025_01 | 2025-01-15 10:00:00+00 | login
--  events_2025_02 | 2025-02-03 09:30:00+00 | logout
```

(The timestamps display in the session's time zone; the output above assumes `TimeZone = 'UTC'`. SQL in this lesson was written against the PostgreSQL 16 documentation and not run against a live server while writing, so try it on a scratch database.)

### What the parent shares with its partitions

Partitions must have exactly the parent's columns — you cannot add an extra column to one partition, and you cannot drop a parent column from just one. `NOT NULL` and `CHECK` constraints declared on the parent are inherited by every partition. Identity columns and column defaults defined on the parent apply when you insert *through the parent*. An index created on the parent is created on every partition (see [[c7-partition-indexes-constraints|partitioned indexes]]). Each partition may additionally have its own indexes, its own storage parameters (`fillfactor`, autovacuum settings) and even its own tablespace, which is how old partitions are moved to cheaper disks.

### Inheritance, the older mechanism

Before version 10, people built partitioning by hand with **table inheritance** (`CREATE TABLE child () INHERITS (parent)`), a `CHECK` constraint on each child, a trigger on the parent to redirect inserts, and the `constraint_exclusion` setting so the planner would skip children whose `CHECK` contradicted the query. It worked, but the trigger made inserts slow, nothing stopped overlapping children, and planning scaled badly. You will still meet it in old schemas and in extensions. Declarative partitioning replaces it for new work: bounds are validated so partitions cannot overlap, routing happens in C code without triggers, and pruning uses the bounds directly. Inheritance and declarative partitioning cannot be mixed on the same table.

### Sub-partitioning

A partition can itself be partitioned. Create it with its own `PARTITION BY` clause:

```sql
CREATE TABLE events_2025_03 PARTITION OF events
    FOR VALUES FROM ('2025-03-01') TO ('2025-04-01')
    PARTITION BY HASH (account_id);

CREATE TABLE events_2025_03_h0 PARTITION OF events_2025_03
    FOR VALUES WITH (MODULUS 4, REMAINDER 0);
-- ... remainders 1, 2 and 3 likewise
```

Rows for March are now spread across four hash partitions by account. Sub-partitioning is useful when a single time partition is still too large or too hot, but every level multiplies the number of tables the planner and the operator must deal with. Use it when you can name the specific problem it solves.

## Range, List & Hash Partitioning {#c7-range-list-hash-partitioning}

PostgreSQL offers three **partitioning strategies**. Each answers the question "given a row's key, which partition does it belong to?" differently, and each fits a different shape of data.

### Range partitioning

**Range partitioning** assigns each partition a contiguous interval of key values, written `FOR VALUES FROM (lower) TO (upper)`. The lower bound is **inclusive** and the upper bound is **exclusive**, so adjacent partitions can share a boundary value without overlapping: `TO ('2025-02-01')` on January and `FROM ('2025-02-01')` on February means midnight on 1 February belongs to February. You can use the special values `MINVALUE` and `MAXVALUE` for open-ended ranges.

Range is the natural choice for time-series data — events, logs, orders, metrics — because queries usually ask for a time window and retention usually removes the oldest window. Range keys can have several columns, compared like a tuple:

```sql
CREATE TABLE readings (sensor_id int, day date, value float8)
    PARTITION BY RANGE (day, sensor_id);
CREATE TABLE readings_p1 PARTITION OF readings
    FOR VALUES FROM ('2025-01-01', MINVALUE) TO ('2025-01-01', 1000);
```

Multi-column range bounds compare the first column first and only look at the second when the first is equal, exactly like sorting by `(day, sensor_id)`. That surprises people who expect a grid of independent ranges; if you want "per day, then per sensor group", sub-partition instead.

A range-partitioned table cannot store a row whose key is `NULL` in a range partition; such a row can only go to a default partition.

### List partitioning

**List partitioning** assigns each partition an explicit set of key values:

```sql
CREATE TABLE customers (id bigint, region text NOT NULL, name text)
    PARTITION BY LIST (region);
CREATE TABLE customers_eu   PARTITION OF customers FOR VALUES IN ('de', 'fr', 'nl');
CREATE TABLE customers_us   PARTITION OF customers FOR VALUES IN ('us');
CREATE TABLE customers_apac PARTITION OF customers FOR VALUES IN ('jp', 'sg', 'au');
```

Use list when the key has a small, known set of discrete values and you want to treat groups separately: regions with different data-residency rules, a status column where "archived" rows should live apart, or a few very large tenants each given their own partition. A list partition may include `NULL` in its value list to accept null keys.

### Hash partitioning

**Hash partitioning** (PostgreSQL 11+) spreads rows evenly by hashing the key and taking the remainder modulo a fixed number:

```sql
CREATE TABLE sessions (id uuid, user_id bigint NOT NULL, data jsonb)
    PARTITION BY HASH (user_id);
CREATE TABLE sessions_0 PARTITION OF sessions FOR VALUES WITH (MODULUS 4, REMAINDER 0);
CREATE TABLE sessions_1 PARTITION OF sessions FOR VALUES WITH (MODULUS 4, REMAINDER 1);
CREATE TABLE sessions_2 PARTITION OF sessions FOR VALUES WITH (MODULUS 4, REMAINDER 2);
CREATE TABLE sessions_3 PARTITION OF sessions FOR VALUES WITH (MODULUS 4, REMAINDER 3);
```

Use hash when there is no natural range or list but you still want smaller physical tables — for example to keep each partition's indexes small, to let vacuum work on pieces, or to spread write contention. Hash partitioning gives up the two biggest wins of range: there is no "old" partition to drop, and a range predicate such as `user_id BETWEEN 1 AND 1000` cannot prune hash partitions, only an equality (`user_id = 42`) or `IN` list can. Changing the number of partitions later means moving data; PostgreSQL allows different moduli as long as each is a factor of the next larger one (4 and 8, not 4 and 6), which lets you split one partition at a time, but each split is still a data copy.

### Choosing between them

| Strategy | Bound syntax | Prunes on | Fits | Retention by dropping |
|---|---|---|---|---|
| Range | `FROM (a) TO (b)` | `=`, `<`, `>`, `BETWEEN` on key | Time series, monotonically growing ids | Yes — drop the oldest |
| List | `IN (v1, v2)` | `=`, `IN` on key | Regions, tenants, categories | Yes, per group |
| Hash | `WITH (MODULUS m, REMAINDER r)` | `=`, `IN` on key | Even spread, no natural order | No |

A useful rule: start from what you want to *delete* and what you want to *skip*. If both are time windows, range by time. If both are groups, list. Hash is for size and contention, not for skipping or retention.

## Choosing a Partition Key {#c7-partition-key}

The **partition key** is the column (or columns, or expression) whose value decides which partition a row lives in. It is the most consequential decision in a partitioned design, because it is very hard to change later — changing it means building a new table and moving every row — and because it determines which queries get faster, which get slower and which constraints are even possible.

### Three tests for a key

**1. Do the hot queries filter on it?** Pruning only happens when the planner or executor can compare the query's conditions with the key. If 90% of your queries say `WHERE created_at >= now() - interval '1 day'`, `created_at` is a strong candidate. If most queries say `WHERE id = $1` and nothing else, partitioning by `created_at` forces each of those lookups to probe every partition's index — slower than an unpartitioned table, not faster.

**2. Does retention or archival follow it?** If old data leaves by time, a time key turns retention into dropping partitions. If tenants leave and must be erased, a tenant key lets you drop a tenant's partition (practical only with list partitions for large tenants, or with hash partitions you never drop).

**3. Will it stay balanced and bounded?** Count partitions over the table's lifetime. Monthly partitions for ten years is 120 tables, which is comfortable. Daily partitions for ten years is 3,650 — workable, but planning time and catalog size grow, and every query without a key filter now touches thousands of tables. A key with a few values that hold most of the rows (one tenant that is 60% of traffic) produces one huge partition and many tiny ones.

### The key must appear in unique constraints

PostgreSQL enforces unique constraints with an index *per partition*. It has no global index that could check "is this `id` used in any other partition?", so a primary key or unique constraint on a partitioned table must include **all** partition key columns. Then uniqueness inside each partition implies uniqueness overall, because two rows with equal key columns would land in the same partition.

```sql
ALTER TABLE events ADD PRIMARY KEY (id);
-- ERROR:  unique constraint on partitioned table must include all partitioning columns
-- DETAIL:  PRIMARY KEY constraint on table "events" lacks column "created_at"
--          which is part of the partition key.

ALTER TABLE events ADD PRIMARY KEY (id, created_at);   -- allowed
```

This is often the deciding factor. If the business truly needs `id` to be unique on its own (because other tables reference it by `id` alone), you either rely on the identity sequence to never repeat (true in practice, but not *enforced*), or pick a key that is part of the identifier.

### Expressions as keys

A key can be an expression, for example `PARTITION BY RANGE ((created_at::date))` or `PARTITION BY LIST (lower(region))`. Pruning then only works when the query uses the *same* expression. Keep keys as plain columns unless you have a strong reason.

### Worked decision

An orders service has these access patterns: customers view their own recent orders (`WHERE customer_id = $1 ORDER BY created_at DESC LIMIT 20`), finance runs monthly reports (`WHERE created_at >= $1 AND created_at < $2`), support looks orders up by number (`WHERE id = $1`), and orders older than seven years must be removed.

- `created_at` (range, monthly): finance prunes to one partition, retention is a drop, but customer and support lookups visit all 84 partitions. Fix the support lookup by encoding the month into the order number or by carrying `created_at` in links so the query can say `WHERE id = $1 AND created_at = $2`. Fix the customer query with an index on `(customer_id, created_at)` in every partition and, ideally, an extra `created_at >= now() - interval '1 year'` condition the UI can afford.
- `customer_id` (hash): customer lookups prune to one partition, but finance and retention touch everything.

`created_at` wins because it serves the two expensive operations (reports and retention) and the cheap ones can be repaired. That reasoning — serve the expensive operations, repair the rest — is the general method.

## Tuple Routing & Default Partitions {#c7-partition-routing}

**Tuple routing** is how PostgreSQL decides, for each row written through the parent, which partition receives it. It evaluates the row's partition key, finds the partition whose bound contains that value, and inserts the row there. Routing also runs for `COPY` into the parent and for an `UPDATE` that changes the key.

### How the lookup works

For range partitions, PostgreSQL keeps the bounds in a sorted array and binary searches it ([[a3-binary-search]]), so routing costs O(log P) comparisons for P partitions. For list partitions it binary searches the sorted list of values. For hash partitions it computes the hash of the key, takes the remainder by the greatest modulus, and indexes directly into the partition array. In all three cases routing is cheap compared with the insert itself; what costs more is that a multi-row insert spanning many partitions must open each target partition and its indexes.

The simulation below mirrors range routing so you can see the inclusive-lower, exclusive-upper rule and what happens to unmatched rows:

```js title="routing.mjs"
// Range partitions sorted by lower bound; upper bound is exclusive.
const parts = [
  { name: 'events_2025_01', from: '2025-01-01', to: '2025-02-01' },
  { name: 'events_2025_02', from: '2025-02-01', to: '2025-03-01' },
];
const hasDefault = false;

function route(key) {
  let lo = 0, hi = parts.length - 1;
  while (lo <= hi) {                       // binary search over bounds
    const mid = (lo + hi) >> 1;
    if (key < parts[mid].from) hi = mid - 1;
    else if (key >= parts[mid].to) lo = mid + 1;
    else return parts[mid].name;
  }
  if (hasDefault) return 'events_default';
  throw new Error(`no partition of relation "events" found for row (${key})`);
}

for (const k of ['2025-01-31', '2025-02-01', '2025-03-01']) {
  try { console.log(k, '->', route(k)); }
  catch (e) { console.log(k, '-> ERROR:', e.message); }
}
```

```output
2025-01-31 -> events_2025_01
2025-02-01 -> events_2025_02
2025-03-01 -> ERROR: no partition of relation "events" found for row (2025-03-01)
```

The ISO date strings compare correctly as strings here, which is why the simulation can use `<`. The last line matches the real server's behaviour: with no matching partition and no default, the insert fails with `ERROR: no partition of relation "events" found for row` and a `DETAIL` line naming the key. The whole statement (and, if it is inside one, the transaction) is rolled back.

### Default partitions

A **default partition** (PostgreSQL 11+) receives every row that matches no other partition:

```sql
CREATE TABLE events_default PARTITION OF events DEFAULT;
```

It turns "insert fails at midnight on the first of the month because nobody created the partition" into "insert succeeds and the row lands in the default". That sounds strictly better, but it has costs you should know before adding one:

- **It hides missing partitions.** Rows pile up silently. Monitor its row count and alert when it is not zero (for time-partitioned tables, a non-empty default nearly always means the partition-creation job failed).
- **It makes creating new partitions slower.** When you create or attach a partition for March, PostgreSQL must prove the default contains no March rows, so it scans the default partition while holding a strong lock on it. A large default turns a millisecond operation into a long, blocking one. If March rows *are* in the default, the create fails until you move them out.
- **It blocks `DETACH … CONCURRENTLY`** on the parent — that command is not allowed while the table has a default partition.
- Hash-partitioned tables cannot have a default partition, since every hash value already has a home.

A reasonable policy for time-series data is: no default partition, partitions created well ahead of time by a scheduled job, and monitoring that fails loudly if the furthest-ahead partition is too close. For list partitioning on open-ended values (new country codes arriving), a default partition is often the right call.

### Updates that change the key

Since PostgreSQL 11, an `UPDATE` that changes a row's partition key so that it belongs in another partition is executed as a delete from the old partition and an insert into the new one — called **row movement**. Before 11 it was an error. It is correct but more expensive than an ordinary update, fires the delete and insert row triggers in addition to update triggers, and has a concurrency edge: if another transaction tries to update or lock the same row while it moves, that transaction gets `ERROR: tuple to be locked was already moved to another partition due to concurrent update` instead of following the row. Keys that are set once and never change — creation time, tenant id — avoid the whole issue.

### Inserting directly into a partition

You may also `INSERT INTO events_2025_01` directly. PostgreSQL still checks the bound and rejects rows that do not belong (`new row for relation "events_2025_01" violates partition constraint`). Direct inserts skip routing, which can matter for bulk loads that already know the target, but they also skip anything defined only on the parent's insert path, such as an identity column whose `GENERATED ALWAYS` default lives on the parent. Load through the parent unless you have measured a reason not to.

## Partition Pruning {#c7-partition-pruning}

**Partition pruning** is the optimisation that skips partitions which cannot contain rows matching a query. It is the main reason partitioned tables can be faster to query, and it happens at two different moments.

### Plan-time pruning

When the query's conditions on the key use constants, the planner compares them with the partition bounds and leaves non-matching partitions out of the plan entirely:

```sql
EXPLAIN (COSTS OFF)
SELECT count(*) FROM events
WHERE created_at >= '2025-02-10' AND created_at < '2025-02-11';
```

```output
 Aggregate
   ->  Seq Scan on events_2025_02 events
         Filter: ((created_at >= '2025-02-10 00:00:00+00'::timestamp with time zone)
                  AND (created_at < '2025-02-11 00:00:00+00'::timestamp with time zone))
```

(Plan shape as PostgreSQL 16 prints it for this schema with no index on `created_at`; long lines are wrapped here. Not run while writing.) Only `events_2025_02` appears. Without pruning you would see an `Append` node with one child scan per partition.

### Run-time (execution-time) pruning

Often the comparison values are not known when the plan is built: a prepared statement parameter (`$1`), a value from a subquery, or `now()`, which is *stable* rather than constant. Since PostgreSQL 11 the executor can prune in two further places: once at executor start-up, using parameter values and stable functions, and repeatedly during execution, for example on the inner side of a nested-loop join where each outer row supplies a new key value. The plan then shows how many partitions were removed:

```sql
EXPLAIN (ANALYZE, COSTS OFF, TIMING OFF, SUMMARY OFF)
SELECT count(*) FROM events WHERE created_at >= now() - interval '1 day';
```

```output
 Aggregate (actual rows=1 loops=1)
   ->  Append (actual rows=... loops=1)
         Subplans Removed: 2
         ->  Seq Scan on events_2025_02 events_1 (actual rows=... loops=1)
               Filter: (created_at >= (now() - '1 day'::interval))
         ...
```

(Illustrative and trimmed: the partitions kept and the row counts depend on the date you run it.) `Subplans Removed: N` is the signature of start-up pruning. Partitions pruned during execution instead appear with `(never executed)`.

### What prevents pruning

Pruning needs a condition the server can compare with the bounds. Common reasons it does not happen:

- **No condition on the key at all.** `WHERE account_id = 42` on a table partitioned by `created_at` scans every partition (each can still use its own index on `account_id`, but that is P index probes).
- **The key wrapped in a function.** `WHERE date_trunc('day', created_at) = '2025-02-10'` cannot be compared with bounds on `created_at`. Rewrite as a half-open range on the bare column — the same rule as for index use, see [[c7-sargability]].
- **A type mismatch that adds a cast on the column.** Comparing a `timestamptz` key with a `date` parameter in some drivers produces a cast; prefer parameters of the key's type.
- **Range predicates on a hash key.** Hash pruning works only with equality and `IN`.
- **`enable_partition_pruning = off`.** It is on by default; it exists for debugging.

### Pruning, locking and planning cost

Before PostgreSQL 12, the planner opened and locked every partition before pruning, so a table with thousands of partitions made even a pruned query slow to plan. Since 12, plan-time pruning happens early and only surviving partitions are opened, which is why "how many partitions is too many" moved from hundreds into the low thousands for queries that prune well. Queries that do not prune still pay per-partition planning and locking, and a generic cached plan for a prepared statement must keep all partitions and rely on run-time pruning. If you see planning time dominate in `EXPLAIN (ANALYZE, SUMMARY)`, the partition count or a lack of pruning is a likely cause.

### Partition-wise join and aggregate

Two related optimisations are **off by default**: `enable_partitionwise_join` lets the planner join two tables partitioned identically by joining matching partitions pairwise, and `enable_partitionwise_aggregate` lets it aggregate each partition separately before combining. They can help large analytical queries but raise planning cost and memory use, which is why they are opt-in.

## Partitioned Indexes & Constraints {#c7-partition-indexes-constraints}

A **partitioned index** is an index defined on the partitioned parent. Like the parent table, it has no storage of its own; it is a template that PostgreSQL turns into one real index on every partition, and that it applies automatically to partitions created or attached later. PostgreSQL 11 introduced it; before that, you created indexes on each child yourself.

```sql
CREATE INDEX events_account_created_idx ON events (account_id, created_at);
```

That one statement creates `events_2025_01_account_id_created_at_idx`, `events_2025_02_account_id_created_at_idx` and so on, and attaches each to the parent index. A query for one account in one month prunes to a partition and then uses that partition's small index.

### There is no global index

Every partition's index covers only that partition's rows. A query that cannot prune must probe each partition's index separately, combining results with `Append` (or `Merge Append` to preserve order for an `ORDER BY … LIMIT`). With 100 partitions, a primary-key style lookup by `id` alone does 100 index descents instead of one. This is the cost behind the advice in [[c7-partition-key]].

### Unique and primary keys

As shown earlier, a `PRIMARY KEY` or `UNIQUE` constraint must contain every partition key column. The reason is mechanical: each partition enforces uniqueness only among its own rows, and including the key columns guarantees that two conflicting rows would land in the same partition. The same applies to `INSERT … ON CONFLICT`, which needs a unique index to arbitrate: the conflict target must be a unique index that includes the key.

### Foreign keys

- **From** a partitioned table to an ordinary table (`events.account_id REFERENCES accounts`) is supported since PostgreSQL 11.
- **To** a partitioned table (`refunds (order_id, order_created_at) REFERENCES orders (id, created_at)`) is supported since PostgreSQL 12. The referenced columns must be a unique key, which means they include the partition key, so the referencing table usually has to carry the key column too.

That second point is a frequent design surprise: partitioning `orders` by `created_at` means every table that references an order with a real foreign key must store `order_created_at`.

### Building indexes on a live partitioned table

`CREATE INDEX CONCURRENTLY` is not supported on a partitioned parent in PostgreSQL 16, and a plain `CREATE INDEX` on the parent blocks writes to all partitions while it builds. The standard workaround builds each partition's index concurrently and then stitches them together:

```sql
-- 1. Create the parent index only; it starts out invalid and creates no child indexes.
CREATE INDEX events_kind_idx ON ONLY events (kind);

-- 2. For each partition, build concurrently (allows writes) ...
CREATE INDEX CONCURRENTLY events_2025_01_kind_idx ON events_2025_01 (kind);
-- 3. ... and attach it to the parent index.
ALTER INDEX events_kind_idx ATTACH PARTITION events_2025_01_kind_idx;

-- Repeat 2-3 for every partition. When the last one is attached,
-- the parent index becomes valid automatically.
```

`ON ONLY` means "create the index on this table but not on its partitions". The parent index is marked invalid until every partition has an attached index, so the planner will not rely on it half-built. The same steps apply to unique indexes, with the usual concurrent-build caveats from [[c7-concurrent-index-build]].

### Other constraints and triggers

`CHECK` and `NOT NULL` constraints on the parent are inherited by all partitions and cannot be dropped from an individual partition. Exclusion constraints on partitioned tables are not supported in PostgreSQL 16. Row-level triggers defined on the parent are cloned to partitions; `BEFORE ROW` triggers on partitioned tables (PostgreSQL 13+) must not change the row in a way that would send it to a different partition.

### Statistics on the parent

Each partition gets statistics from autovacuum's `ANALYZE` like any table. The partitioned parent, having no storage, is **never analysed by autovacuum**. The planner uses parent-level statistics for some estimates, such as joins against the whole partitioned table, so run `ANALYZE events;` yourself periodically (for example after creating new partitions); it samples across partitions. Missing parent statistics show up as poor row estimates on queries that do not prune.

## Attach, Detach & Retention {#c7-partition-maintenance}

**Partition maintenance** means the routine operations that keep a partitioned table healthy over its lifetime: creating partitions before data arrives, attaching tables that were loaded separately, detaching partitions that are leaving, and dropping or archiving old data. Done well, these replace expensive row-by-row work with near-instant metadata changes; done carelessly, they take strong locks on a busy table.

### Creating partitions ahead of time

For a time-partitioned table without a default, a missing partition is an outage: inserts fail. Keep several future partitions in place at all times and create them with a scheduled job. The `pg_partman` extension automates both creation and retention and is widely used; managed services typically offer it. A hand-written job is also fine:

```sql
CREATE TABLE IF NOT EXISTS events_2025_06 PARTITION OF events
    FOR VALUES FROM ('2025-06-01') TO ('2025-07-01');
```

`CREATE TABLE … PARTITION OF` takes an `ACCESS EXCLUSIVE` lock on the parent in PostgreSQL 16, briefly blocking all reads and writes of the whole table. On an empty new partition it is quick, but it must wait for any long-running query on the parent to finish, and everything behind it queues. Run it with a `lock_timeout` (say `SET lock_timeout = '3s'`) and retry, so that a long report cannot cause a pile-up — the same discipline as any migration ([[c7-schema-migrations]]).

### Attaching a pre-loaded table

`ATTACH PARTITION` turns an existing table into a partition. It is the gentlest way to bulk-load a month: load into a standalone table, index it, then attach.

```sql
CREATE TABLE events_2025_07 (LIKE events INCLUDING DEFAULTS INCLUDING CONSTRAINTS);
-- load with COPY, build indexes, then:
ALTER TABLE events_2025_07 ADD CONSTRAINT events_2025_07_bound
    CHECK (created_at >= '2025-07-01' AND created_at < '2025-08-01');
ALTER TABLE events ATTACH PARTITION events_2025_07
    FOR VALUES FROM ('2025-07-01') TO ('2025-08-01');
ALTER TABLE events_2025_07 DROP CONSTRAINT events_2025_07_bound;
```

Two details make this cheap. Since PostgreSQL 12, `ATTACH PARTITION` takes only a `SHARE UPDATE EXCLUSIVE` lock on the parent, which does not block reads or writes of other partitions (the table being attached is locked more strongly). And attaching must verify that every row satisfies the bound; that is a full scan of the new table, **unless** a valid `CHECK` constraint already proves it, which is why the example adds a matching `CHECK` first. If the parent has an index for which the new table has a matching index, that index is attached instead of rebuilt. If a default partition exists, it is also scanned to make sure it holds no July rows.

### Detaching

`DETACH PARTITION` turns a partition back into a standalone table that keeps its data. Plain detach needs `ACCESS EXCLUSIVE` on the parent. Since PostgreSQL 14, `ALTER TABLE events DETACH PARTITION events_2024_01 CONCURRENTLY` uses a weaker lock and two transactions so that queries keep running; it cannot run inside a transaction block, and it is not allowed when the table has a default partition. If it is interrupted, finish it with `ALTER TABLE … DETACH PARTITION … FINALIZE`.

### Retention: drop instead of delete

Compare the two ways of removing a month of 1.2 billion rows:

| | `DELETE … WHERE created_at < …` | `DETACH` + `DROP TABLE` |
|---|---|---|
| Work | Marks each row dead, writes WAL for each | Removes the partition's files |
| Duration | Hours | Typically well under a second, plus lock wait |
| Bloat | Leaves dead tuples for `VACUUM` | None |
| Replication | Streams every deleted row to replicas | Streams a small catalog change |
| Undo | Roll back the transaction | Restore from backup (unless detached and kept) |

Detaching first and keeping the table for a while gives you a cheap safety net: you can export it to object storage (`COPY … TO`, or `pg_dump -t`), move it to a slower tablespace with `ALTER TABLE … SET TABLESPACE`, or re-attach it if someone needs it back.

### A retention job

A typical monthly job, run with `lock_timeout` set:

1. Create partitions for the next three months if missing.
2. `ANALYZE` the parent.
3. For each partition older than the retention window: `DETACH … CONCURRENTLY`, export or archive if required, then `DROP TABLE`.
4. Check the default partition (if any) is empty; alert otherwise.

### Inspecting partitions

```sql
-- Every partition and its bound
SELECT c.relname, pg_get_expr(c.relpartbound, c.oid) AS bound
FROM pg_inherits i JOIN pg_class c ON c.oid = i.inhrelid
WHERE i.inhparent = 'events'::regclass
ORDER BY c.relname;

-- The whole tree, including sub-partitions, with sizes (PostgreSQL 12+)
SELECT relid, parentrelid, isleaf, level,
       pg_size_pretty(pg_total_relation_size(relid)) AS size
FROM pg_partition_tree('events');
```

In `psql`, `\d+ events` lists the partitions with their bounds.

## Partitioning Trade-offs {#c7-partitioning-tradeoffs}

**Partitioning trade-offs** are the gains and costs you accept when you split a table: some operations become far cheaper, some become more expensive, and the schema gains rules it did not have before. Partitioning is worth it when the gains land on your most expensive operations.

### What gets better

- **Queries that prune** read only the relevant partitions and smaller indexes. The gain is real but often smaller than people expect for indexed lookups — a B-tree over ten billion rows is only one or two levels deeper than one over a hundred million ([[c7-btrees]]). The large wins are for queries that would otherwise *scan*: a sequential scan of one month instead of thirteen.
- **Retention and archival** become metadata operations instead of mass deletes.
- **Maintenance is divisible.** `VACUUM`, `ANALYZE`, `REINDEX` and freezing ([[c7-freeze-wraparound]]) run per partition, and old partitions that no longer change need almost no vacuuming once frozen.
- **Hot data stays in cache.** Recent partitions and their indexes are small enough to stay in memory.
- **Bulk loads** can go into a standalone table and be attached.

### What gets worse

- **Queries that do not prune** touch every partition: more planning time, more locks, P index probes instead of one.
- **Constraints are restricted**: unique keys must include the partition key, foreign keys to the table must carry it, exclusion constraints are unavailable in 16.
- **Operational work**: future partitions must exist, retention must run, the default partition must be watched, parent statistics need manual `ANALYZE`.
- **More objects**: each partition has its own indexes, statistics and files; thousands of partitions inflate catalogs and memory per backend.
- **Some DDL becomes harder**, such as building indexes without blocking writes.

### Rules of thumb

These are guidelines, not hard limits. Tables under tens of gigabytes rarely need partitioning; an index is usually the better tool. Partition when you can name the operation that is too expensive and show that the key serves it. Prefer fewer, larger partitions (monthly over daily) unless retention or size per partition demands finer grain. Keep the number of partitions a query plans against in the hundreds rather than thousands when it does not prune.

### Alternatives

| Problem | Alternative to consider first |
|---|---|
| Slow queries on recent data | A better index; a partial index on recent rows ([[c7-partial-indexes]]); BRIN on an append-only time column ([[c7-brin-indexes]]) |
| Retention is slow | Batched deletes with a vacuum-friendly pace, if volume is modest |
| One server cannot hold the data or the write load | Sharding across servers ([[d4-partitioning]]), e.g. with Citus |
| Time-series at large scale | TimescaleDB hypertables, which automate time partitioning ("chunks") on top of PostgreSQL |
| Analytics over history | Export old partitions to a columnar warehouse |

## How it works internally

Each partitioned table and each partition is a row in `pg_class`; `relkind` is `p` for a partitioned table or index and `r` for a leaf partition. The partition key is stored in `pg_partitioned_table` (strategy, key columns, operator classes), and each partition's bound is stored as an expression in `pg_class.relpartbound`. The parent–child links are rows in `pg_inherits` — the same catalog the old inheritance feature uses, which is why the two share tooling.

When a backend first uses a partitioned table it builds a **partition descriptor** in its relation cache: the bounds sorted into an array, plus a mapping to partition OIDs. Routing and plan-time pruning both binary search that array. The planner turns a query on the parent into an `Append` (or `Merge Append`) whose children are scans of the surviving partitions; if the parent has a single surviving child, the `Append` is removed altogether, as in the earlier plan. Run-time pruning attaches pruning steps to the `Append` node, evaluated at executor start-up and at each rescan.

```mermaid title="An INSERT and a SELECT on a range-partitioned table"
flowchart LR
  I["INSERT INTO events"] --> R{"Route by created_at"}
  R -->|"2025-01-15"| P1["events_2025_01"]
  R -->|"2025-02-03"| P2["events_2025_02"]
  R -->|"no match, no default"| E["ERROR: no partition found"]
  S["SELECT ... WHERE created_at in Feb"] --> PR{"Prune by bounds"}
  PR -->|"kept"| P2
  PR -.->|"skipped"| P1
```

## In real systems

**Event and audit logs** are the textbook case: range by month or day on creation time, a scheduled job (often `pg_partman`) creating partitions ahead and dropping old ones, BRIN or B-tree indexes on time inside each partition, and queries that always carry a time window. **Multi-tenant SaaS** sometimes list-partitions the largest tenants into their own partitions and hash-partitions the long tail. **Orders and payments** are often range-partitioned by month for reporting and retention, with application code carrying `created_at` alongside the order id so lookups can prune. **Migrating an existing table** is usually done by creating the partitioned table, attaching the old table as one big historical partition (with a `CHECK` constraint to skip validation), and letting new partitions take new data; the history shrinks as old data ages out.

Java services see none of this at the SQL level — JPA entities map to the parent table — but composite primary keys (`@IdClass` or `@EmbeddedId` with `id` and `createdAt`) and the need to pass `createdAt` in lookups do leak into the code ([[c8-orm-foundations]]).

## Common mistakes

> [!MISTAKE] Partitioning by a column the queries do not use
> Partitioning `orders` by `created_at` while the hot path is `WHERE id = $1` makes that path slower: it now probes every partition. Fix by choosing the key from the query log, or by adding the key to the hot queries.

**Forgetting to create next month's partition.** Without a default, inserts start failing at midnight. Create partitions several periods ahead and alert when the furthest one is close.

**Relying on a default partition as a safety net and never looking at it.** It grows silently and makes every future `CREATE … PARTITION OF` scan it under a strong lock. Alert on any rows in it.

**Wrapping the key in a function.** `WHERE created_at::date = '2025-02-10'` does not prune; `WHERE created_at >= '2025-02-10' AND created_at < '2025-02-11'` does.

**Expecting `PRIMARY KEY (id)` to work.** It must include the partition key. Decide early whether `(id, created_at)` is acceptable to every referencing table.

**Running `CREATE INDEX` on the parent of a busy table.** It blocks writes to every partition for the whole build. Use `ON ONLY` plus per-partition `CONCURRENTLY` builds and `ATTACH`.

**Thousands of tiny partitions.** Daily partitions holding a few megabytes each add planning and catalog overhead for no gain. Size partitions so each holds a meaningful amount of data.

**Never analysing the parent.** Autovacuum skips it; run `ANALYZE parent` after partition changes.

## Interview perspective

**"When would you partition a PostgreSQL table?"** A strong answer names a concrete pain — retention by mass delete, scans over full history, maintenance windows on a multi-terabyte table — and a key that matches both the queries and the retention. It also says when not to: small tables, or access patterns that do not filter on any candidate key.

**"Range or hash?"** Range for ordered data with windowed queries and retention by age; hash for even spread when there is no natural range, noting that hash prunes only on equality and offers no drop-the-oldest retention.

**"How do you delete a year of logs?"** Detach (concurrently, version 14+) and drop the monthly partitions, rather than `DELETE`, explaining WAL volume, bloat and replica impact.

**"Why must the primary key include the partition key?"** Because there is no global index; uniqueness is checked per partition, and including the key guarantees conflicting rows would meet in the same partition.

**Follow-ups:** how to confirm pruning (`EXPLAIN`, single partition or `Subplans Removed`); partitioning versus sharding (one server's tables versus many servers, [[d4-partitioning]]); how to convert an existing table (attach the old table as a historical partition).

```quiz
Q: A table is partitioned by RANGE on `created_at`. Which query can be pruned to a single partition at plan time?
- [ ] `WHERE date_trunc('month', created_at) = '2025-02-01'`
- [x] `WHERE created_at >= '2025-02-01' AND created_at < '2025-03-01'`
- [ ] `WHERE id = 1001`
- [ ] `WHERE created_at >= $1` in a generic prepared plan
> The half-open range uses the bare key column with constants, so the planner can compare it with the bounds. Wrapping the key in `date_trunc` hides it from pruning, `id` is not the key, and a parameter in a generic plan can only be pruned at executor start-up, not at plan time.
```

```quiz
Q: Why does `ALTER TABLE events ADD PRIMARY KEY (id)` fail on a table partitioned by `created_at`?
- [ ] Identity columns cannot be primary keys on partitioned tables
- [ ] Primary keys are not supported on partitioned tables
- [x] Uniqueness is enforced per partition, so the key must include `created_at` to guarantee global uniqueness
- [ ] The parent table has no storage, so it cannot hold an index
> Each partition has its own unique index and there is no global index. Including the partition key means two rows with equal key values would be routed to the same partition, where its index catches the duplicate. Primary keys are supported; they just need `(id, created_at)`.
```

```quiz
Q: Your time-partitioned table has a large default partition. What happens when you create next month's partition?
- [ ] Nothing special; defaults are ignored
- [x] PostgreSQL scans the default partition to ensure it holds no rows for the new range, under a strong lock
- [ ] Rows for next month are moved out of the default automatically
- [ ] The default partition is dropped
> A new partition must not overlap rows already stored in the default. PostgreSQL checks this by scanning the default, and the create fails if matching rows exist; nothing moves them for you. A big default therefore makes partition creation slow and blocking.
```

## Practice

1. Design the partitioning for a `page_views` table: 200 million rows a day, 90 days of retention, dashboards that query the last 24 hours by `site_id`, and occasional lookups by `view_id`. State strategy, key, partition size, primary key and indexes, and justify each.
2. Write the SQL to convert an existing 2-terabyte unpartitioned `audit_log` table into a monthly range-partitioned table without copying the historical data. (Hint: attach the old table as one partition with a `CHECK` constraint.)
3. Given a slow query `SELECT * FROM events WHERE created_at::date = current_date`, rewrite it so it prunes and explain why the original did not.
4. On a scratch database, create a table partitioned by hash on `user_id` with 4 partitions, insert 10,000 rows with `generate_series`, and count rows per partition with `tableoid::regclass`. Then run `EXPLAIN` for `user_id = 7` and for `user_id < 100` and explain the difference.
5. Write a retention procedure (pseudo-SQL is fine) that keeps 13 months, detaches concurrently, exports, and drops, with lock timeouts and an empty-default check.

## Quick revision {#quick-revision}

- Partitioned table (`relkind = 'p'`) has no storage; partitions are real tables holding the rows.
- Declarative: `PARTITION BY RANGE|LIST|HASH (key)`; children `PARTITION OF … FOR VALUES …`. PG10+, mature from 11–12.
- Range bounds: lower inclusive, upper exclusive; `MINVALUE`/`MAXVALUE`; multi-column bounds compare like tuples.
- List: explicit values, may include `NULL`. Hash (PG11+): `MODULUS`/`REMAINDER`, prunes only on `=`/`IN`, no default, no drop-oldest retention.
- Key choice: hot queries filter on it, retention follows it, partitions stay balanced and bounded in number.
- PK/unique must include all partition key columns; FKs to partitioned tables PG12+.
- Routing: binary search on bounds; no match and no default → `no partition of relation … found for row`.
- Default partition: hides missing partitions, scanned when adding partitions, blocks `DETACH CONCURRENTLY`.
- Key-changing `UPDATE` moves the row (PG11+) as delete + insert.
- Pruning: plan time (constants), executor start-up (`$1`, `now()`) → `Subplans Removed`, during execution → `(never executed)`. Function on key or wrong type stops it.
- Partitioned index = template per partition; no global index; build live with `ON ONLY` + `CONCURRENTLY` per partition + `ATTACH PARTITION`.
- Autovacuum never analyses the parent; `ANALYZE parent` yourself.
- `CREATE … PARTITION OF` = `ACCESS EXCLUSIVE` on parent; `ATTACH` = `SHARE UPDATE EXCLUSIVE` (PG12+), skip validation with a matching `CHECK`; `DETACH … CONCURRENTLY` PG14+.
- Retention: detach + drop, not `DELETE`.

## Key takeaways {#key-takeaways}

- Partitioning stores one logical table as many physical tables chosen by a partition key; the application still talks to the parent.
- Its big wins are pruned scans, retention by dropping partitions, and maintenance per partition; its costs are non-pruning queries, constraint restrictions and operational work.
- Pick the key from the expensive operations: what you scan by and what you delete by — usually time.
- There is no global index, so unique keys must include the partition key and lookups without it probe every partition.
- Always confirm pruning in `EXPLAIN`, create partitions ahead of time, watch any default partition, and set lock timeouts on partition DDL.
