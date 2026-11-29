---
summary: Query optimization is the measure-first loop of finding the queries that cost the most, understanding their plans, and fixing the root cause with indexes, statistics, rewrites or memory settings. You will learn that loop, plus sargability, safe rewrites, work_mem spills and pg_stat_statements.
difficulty: advanced
minutes: 70
objectives:
  - Apply a measure, diagnose, fix, verify loop to a slow PostgreSQL query
  - Identify unsargable predicates and rewrite them so an index can be used
  - Rewrite queries safely (NOT IN vs NOT EXISTS, OR, pagination, CTEs, outer-join filters) and explain why each helps
  - Diagnose sort and hash spills and choose a safe work_mem strategy
  - Use pg_stat_statements to rank queries by total cost and to verify improvements
---

## Introduction

A query that returned in 5 ms against 10,000 rows can take 5 seconds against 10 million. The SQL
did not change; the data did, and with it the plan. **Query optimization** is the discipline of
making such queries fast again, and keeping them fast, by fixing the cause rather than buying a
bigger server.

The causes are a small set. The planner has no good **access path** (a missing or unusable
index). It has bad **estimates** (stale or naive statistics). The query has a **shape** that
forces extra work (filtering after joining instead of before, offset pagination, a predicate the
index cannot use). Or an operation runs out of **memory** and spills to disk. The skill is to tell
which one you are facing, from evidence, and apply the matching fix.

This lesson builds on two earlier ones: [[c7-query-plans]] explains what the planner chooses and
why, and [[c7-explain]] explains how to read its output. Here we use both to change outcomes.

## Before you start

- [[c7-query-plans]] — scan and join types, cost estimates, statistics.
- [[c7-explain]] — reading `EXPLAIN (ANALYZE, BUFFERS)`, estimates versus actuals, loops.
- [[c7-indexes]] and [[c7-composite-indexes]] — what an index can serve, and the leftmost-prefix
  rule.

## The intuition

Optimization resembles debugging more than tuning. A doctor does not prescribe before measuring:
they find the symptom that matters, run a test that explains it, treat the cause, and check that
the treatment worked. The equivalent here:

```mermaid title="The optimization loop"
flowchart LR
  A["Measure: which queries cost the most?"] --> B["Diagnose: EXPLAIN ANALYZE, BUFFERS"]
  B --> C["Fix the biggest cost node"]
  C --> D["Verify: same EXPLAIN, same parameters"]
  D --> A
```

The first box is the one people skip. A query that takes 2 seconds but runs once a day matters
far less than one that takes 8 ms and runs 3,000 times a second. Optimizing the wrong query is
the most common way to waste a week.

## The workflow

**1. Find the hot queries.** Rank by **total time** (calls × mean time), not by worst single
execution, using [[c7-query-optimization#c7-pg-stat-statements|pg_stat_statements]]; add
application performance monitoring traces and the slow-query log
(`log_min_duration_statement`) for end-to-end and per-request views.

**2. Get the real plan.** Run `EXPLAIN (ANALYZE, BUFFERS)` with **production-like data volume and
real parameter values**. A plan from a small development database is not evidence.

**3. Find the dominant node and classify it.** Common patterns and their usual fixes:

| Symptom in the plan | Likely cause | Usual fix |
|---|---|---|
| Seq Scan, large `Rows Removed by Filter` | No usable index | B-tree on filter columns; partial index; make predicate sargable |
| Estimated rows far from actual | Stale or naive statistics | `ANALYZE`; higher statistics target; extended statistics |
| Nested Loop with huge inner `loops` | Underestimated outer side or missing inner index | Fix estimates; index the inner join key |
| `external merge Disk`, hash `Batches > 1` | Operation exceeded `work_mem` | Fewer/narrower rows; index that provides order; targeted `work_mem` |
| Sort under a `LIMIT` | No index providing the order | Index ending with the `ORDER BY` columns |
| Index Only Scan with many `Heap Fetches` | Visibility map stale | `VACUUM`; tune autovacuum |
| Huge aggregate over history on every request | Recomputing the same answer | Materialized view, summary table, BRIN on time column |

**4. Apply one change, then verify.** Re-run the same EXPLAIN with the same parameters and
compare time and buffers. One change at a time tells you which change worked.

**5. Watch for regressions.** Every new index slows writes and takes space
([[c7-index-write-cost]]); check that the fix did not move cost elsewhere, and drop indexes that
nothing uses (`pg_stat_user_indexes.idx_scan = 0` over a long period).

Some problems are not in the database at all. An ORM that issues 1,000 single-row queries per
page (the **N+1** problem) needs a join or a batched `WHERE id = ANY($1)`, not an index. Too many
connections need pooling ([[c7-connection-pooling]]), not query changes. If each query is fast
and the page is still slow, look at the application.

## Sargability {#c7-sargability}

A predicate is **sargable** (from "Search ARGument ABLE") when the database can use an index to
find the matching rows directly, instead of reading every row and testing it. In practice, a
B-tree index on column `c` can only help with a condition of the form
`c <operator> <something that does not depend on the row>`, where the operator is one the index
supports (`=`, `<`, `<=`, `>`, `>=`, `BETWEEN`, `IN`, `IS NULL`, and anchored `LIKE` under the
right conditions). The column must appear **bare** on one side. The moment you wrap it in a
function, do arithmetic on it, or cast it, the index no longer matches, because the index stores
the values of `c`, not of `f(c)`.

### Why wrapping the column breaks the index

A B-tree on `created_at` is a sorted list of `created_at` values. To answer
`created_at >= '2026-11-01'`, PostgreSQL descends to the first qualifying entry and reads forward.
To answer `date_trunc('day', created_at) = '2026-11-01'`, it would need the entries sorted by
`date_trunc('day', created_at)`, which the index does not have. PostgreSQL does not invert
arbitrary functions, so it falls back to scanning every row and computing the function for each.

### Common unsargable patterns and their fixes

| Unsargable | Sargable rewrite or fix |
|---|---|
| `WHERE date(created_at) = '2026-11-01'` | `WHERE created_at >= '2026-11-01' AND created_at < '2026-11-02'` |
| `WHERE extract(year FROM created_at) = 2026` | `WHERE created_at >= '2026-01-01' AND created_at < '2027-01-01'` |
| `WHERE price * 1.15 > 100` | `WHERE price > 100 / 1.15` |
| `WHERE lower(email) = 'ann@example.com'` | Expression index `ON users (lower(email))`, or a `citext` column |
| `WHERE name LIKE '%smith'` | Trigram index (`pg_trgm`, GIN) or full-text search |
| `WHERE coalesce(deleted_at, 'infinity') > now()` | `WHERE deleted_at IS NULL OR deleted_at > now()`; or a partial index |
| `WHERE id::text = '42'` | `WHERE id = 42` (compare in the column's own type) |

The range rewrite for dates uses a **half-open interval** (`>=` start, `<` next start). It is
exact for `timestamp` and `timestamptz` regardless of fractional seconds, unlike
`BETWEEN '…00:00' AND '…23:59:59'`, which misses `23:59:59.5`. For `timestamptz`, the day
boundaries are interpreted in the session's `TimeZone`; make sure that is the time zone you mean
([[c7-timestamp-time-zone]]).

**Expression indexes** ([[c7-expression-indexes]]) are the fix when you cannot rewrite the
predicate, for example case-insensitive lookups. The query must use exactly the indexed
expression, and you should run `ANALYZE` after creating it so the planner gets statistics on the
expression's values.

### LIKE and collations

`WHERE name LIKE 'smi%'` (a prefix match) can use a B-tree, but only if the index's ordering is
plain byte order. With the `C` collation it works directly. With most other collations (such as
`en_US.UTF-8`, common defaults), the planner cannot turn the pattern into a range, and you need an
index declared with the `text_pattern_ops` operator class:
`CREATE INDEX ON people (name text_pattern_ops);`. A leading wildcard (`'%smi'`) can never use a
B-tree; use `pg_trgm` with a GIN or GiST index.

### Type mismatches and OR

Comparisons across types can make an index unusable when the cast lands on the column side. A
common source is application code binding a parameter with the wrong type — for example a
`numeric` parameter compared to a `bigint` column is resolved as `bigint_col::numeric = $1`, and
the `bigint` index is ignored. Bind parameters in the column's type.

`OR` across *different* columns (`WHERE email = $1 OR phone = $2`) cannot be answered by one
B-tree. PostgreSQL can often combine two indexes with a `BitmapOr`; if it does not, a
`UNION` of two indexed queries is a reliable rewrite (shown in the next section). `OR` on the
*same* column is fine, and `IN (…)` or `= ANY($1)` is cleaner still.

### Seeing it in a plan

The signature of an unsargable predicate is a `Filter:` line (rows tested one by one) where you
expected an `Index Cond:` line (rows found through the index), usually on a Seq Scan with a large
`Rows Removed by Filter`. Changing the predicate to the sargable form and re-running EXPLAIN
should move the condition from `Filter` to `Index Cond`.

## Query Rewriting & Predicate Placement {#c7-query-rewrite}

**Query rewriting** means changing the text of a SQL statement into a different statement that
returns the same result but that PostgreSQL can execute more cheaply. **Predicate placement** is
the part of that concerned with *where* conditions go — in `WHERE`, in `ON`, in a subquery — so
that rows are discarded as early as possible. The planner already performs many rewrites by
itself: it inlines simple views and (since PostgreSQL 12) single-reference CTEs, turns `IN` and
`EXISTS` subqueries into semi-joins, and pushes `WHERE` conditions down towards the scans. Manual
rewrites matter where it cannot, either because the two forms are not actually equivalent under
SQL's rules (usually because of `NULL`), or because the cheaper form needs knowledge the planner
lacks.

The rule for every rewrite: **prove the results are identical**, including for NULLs and
duplicates, before measuring speed.

### NOT IN versus NOT EXISTS

```sql
-- Customers with no orders
SELECT * FROM customers c
WHERE c.id NOT IN (SELECT o.customer_id FROM orders o);

SELECT * FROM customers c
WHERE NOT EXISTS (SELECT 1 FROM orders o WHERE o.customer_id = c.id);
```

These look equivalent and are not. If any `orders.customer_id` is NULL, `c.id NOT IN (…)`
evaluates to NULL (unknown) for every customer not in the list, so the first query returns **no
rows at all** ([[c7-null-three-valued-logic]]). Because of that rule, PostgreSQL cannot plan
`NOT IN (subquery)` as an anti-join; it uses a hashed SubPlan, or for large subqueries a
per-row SubPlan that can be catastrophically slow. `NOT EXISTS` has the intuitive semantics and
is planned as a **Hash Anti Join** or similar. Prefer `NOT EXISTS` in almost all cases
([[c7-semi-anti-join]]).

### Filter before you join

The planner pushes simple `WHERE` conditions below joins on its own, so moving
`WHERE o.created_at > …` into a subquery usually changes nothing. What it cannot do is shrink
rows that your query *requires* it to produce. A common example is aggregating after a join that
multiplies rows:

```sql
-- Slow: joins every order line, then collapses back to one row per customer
SELECT c.id, c.name, sum(l.amount)
FROM customers c
JOIN orders o      ON o.customer_id = c.id
JOIN order_lines l ON l.order_id = o.id
WHERE c.country = 'NZ'
GROUP BY c.id, c.name;
```

Rewriting so the large side is aggregated first can cut the join input dramatically when most
lines belong to customers you keep — or make things worse when most do not, because the
pre-aggregation then processes all customers. That is why rewrites are measured, not assumed.
A related trap: using `DISTINCT` to remove duplicates created by a join you only needed for
filtering. Replace the join with `EXISTS`, which stops at the first match and creates no
duplicates.

### ON versus WHERE in outer joins

For inner joins, a condition in `ON` or in `WHERE` gives the same result. For outer joins it does
not ([[c7-on-vs-where]]):

```sql
-- Every customer, with their 2026 orders if any
SELECT c.id, o.id
FROM customers c
LEFT JOIN orders o ON o.customer_id = c.id AND o.created_at >= '2026-01-01';

-- Only customers who HAVE a 2026 order: the WHERE discards the NULL-extended rows
SELECT c.id, o.id
FROM customers c
LEFT JOIN orders o ON o.customer_id = c.id
WHERE o.created_at >= '2026-01-01';
```

The second form is effectively an inner join, and the planner recognises that and plans it as
one. Usually that means the query is wrong (it was meant to keep all customers), not slow — but
when you see a `LEFT JOIN` whose `WHERE` filters the right side, decide which result you wanted.

### OR across columns to UNION

```sql
SELECT * FROM users WHERE email = $1 OR phone = $2;

SELECT * FROM users WHERE email = $1
UNION
SELECT * FROM users WHERE phone = $2;
```

Each branch uses its own index. `UNION` (not `UNION ALL`) removes the duplicate when one row
matches both conditions, which keeps the result identical to the `OR` version as long as `users`
has no fully duplicate rows (a primary key guarantees that).

### Offset pagination to keyset pagination

`ORDER BY created_at DESC LIMIT 20 OFFSET 100000` must produce and discard 100,000 rows before
returning 20; each page is slower than the last. **Keyset pagination** remembers the last row seen
and asks for rows after it:

```sql
SELECT id, created_at, title
FROM posts
WHERE (created_at, id) < ($1, $2)       -- last row of the previous page
ORDER BY created_at DESC, id DESC
LIMIT 20;
```

With an index on `(created_at DESC, id DESC)` (or `(created_at, id)`, which can be read
backwards) this costs the same on page 5,000 as on page 1. The `id` tie-breaker makes the order
total, so rows with equal timestamps are neither skipped nor repeated. The trade-off: you cannot
jump to an arbitrary page number ([[c7-limit-offset-fetch]]).

### CTEs: inlined or materialized

Before PostgreSQL 12, every CTE was an **optimization fence**: computed in full, then scanned,
with outer conditions unable to reach inside. Since PostgreSQL 12, a non-recursive, side-effect-free
CTE referenced once is inlined, so conditions push into it. You control it explicitly:

```sql
WITH recent AS MATERIALIZED (SELECT ...)      -- compute once, as a fence
WITH recent AS NOT MATERIALIZED (SELECT ...)  -- inline even if referenced twice
```

Use `MATERIALIZED` when an expensive CTE is referenced several times or when you deliberately
want to stop the planner from merging it; otherwise the default is usually right
([[c7-cte-materialization]]).

### Correlated subqueries in SELECT

A scalar subquery in the select list (`SELECT c.*, (SELECT count(*) FROM orders o WHERE
o.customer_id = c.id)`) runs as a SubPlan once per outer row. With an index on the inner key and
a small outer set that is fine. Over many outer rows, a `LEFT JOIN` to a pre-aggregated subquery,
or a `LATERAL` join ([[c7-lateral-join]]), lets the planner choose a hash-based strategy instead.

## work_mem, Sort/Hash Spill {#c7-work-mem-spill}

`work_mem` is the PostgreSQL setting that limits how much memory a single sort or hash operation
may use before it starts writing to temporary files on disk. When an operation exceeds it, the
operation **spills**: it keeps working correctly, but writes and re-reads data from disk, which
can make it several to many times slower. Understanding `work_mem` is a matter of knowing which
operations it governs, how to see a spill, and why raising it globally is dangerous.

### What it governs

The default is **4 MB**. It applies separately to each of these operations in a plan:

- **Sort** nodes (`ORDER BY`, `DISTINCT`, merge-join inputs, window functions, sorted
  aggregates).
- **Hash** tables for hash joins, `HashAggregate`, hashed `SubPlan`s and hashed set operations.
  Hash operations may use `work_mem × hash_mem_multiplier`; the multiplier was added in
  PostgreSQL 13 (default 1.0) and its default became 2.0 in PostgreSQL 15.
- **Bitmap** heap scans (a bitmap larger than `work_mem` becomes lossy rather than spilling).
- **Materialize** and CTE scan buffers.

Index builds, `VACUUM` and `ALTER TABLE ADD FOREIGN KEY` use the separate
`maintenance_work_mem` setting instead.

### Seeing a spill

In `EXPLAIN (ANALYZE, BUFFERS)`:

```text
Sort  (actual time=1830.4..2102.7 rows=2000000 loops=1)
  Sort Key: created_at
  Sort Method: external merge  Disk: 58648kB
  Buffers: shared hit=16 read=14700, temp read=7331 written=7331
```

```text
HashAggregate  (actual time=950.1..1410.3 rows=850000 loops=1)
  Group Key: user_id
  Batches: 21  Memory Usage: 8241kB  Disk Usage: 47000kB
```

`external merge`, `Batches` greater than 1 with `Disk Usage`, and `temp read/written` are all
signs of spilling. (For hash joins the `Hash` node shows `Batches: 8` and the original planned
batches if they changed.) Server-wide, `log_temp_files = 0` logs every temporary file with its
size, and `pg_stat_database.temp_bytes` counts temp-file volume per database; both reveal spills
in queries you are not watching.

### Why not raise it globally

`work_mem` is not a per-connection or per-query budget. A single query can run several sorts and
hashes at once, each entitled to its limit, and each **parallel worker** gets its own. Worst-case
memory is roughly:

```text
connections × operations per query × (1 + parallel workers) × work_mem (× hash multiplier)
```

With 200 connections, a few memory-hungry nodes each, and `work_mem = 256MB`, the theoretical
peak is hundreds of gigabytes. Most of the time few queries spill at once, which is why a large
global value seems fine in testing — until a burst of reports runs together and the operating
system's out-of-memory killer terminates a backend, which forces PostgreSQL to restart all
connections. The global default should stay modest (often 16–64 MB on a dedicated server,
sized with this arithmetic).

### Better fixes, in order

1. **Make the operation smaller.** Select fewer columns (narrower rows), filter earlier, aggregate
   before joining. Halving width halves memory.
2. **Avoid the operation.** An index that already provides the order removes a Sort; keyset
   pagination with a `LIMIT` turns a full sort into a top-N or no sort at all.
3. **Raise it where needed.** For a known heavy reporting query or job:

```sql
BEGIN;
SET LOCAL work_mem = '256MB';      -- reverts automatically at COMMIT/ROLLBACK
SELECT ... ;                       -- the big report
COMMIT;
```

or per role: `ALTER ROLE reporting SET work_mem = '256MB';`. Note that `SET LOCAL` with
transaction-mode connection pooling ([[c7-session-transaction-pooling]]) is safe, while plain
`SET` would leak into whichever client gets the connection next.

4. **Check the estimate.** If the planner expected 10,000 groups and got 850,000, it chose
   `HashAggregate` believing it would fit. Better statistics may switch it to a sorted
   `GroupAggregate`, which streams.

Spilling is not always bad. A nightly batch that spills 2 GB and finishes in 4 minutes may be a
better trade than reserving 2 GB of memory for it. Optimize spills that sit on hot, latency-
sensitive paths.

## pg_stat_statements {#c7-pg-stat-statements}

`pg_stat_statements` is an extension shipped with PostgreSQL that records execution statistics
for every distinct SQL statement the server runs: how many times it was called, total and mean
time, rows returned, and buffer and temp-file usage. It answers the first question of every
optimization effort — **which queries are actually costing us the most?** — from the database's
own point of view, across all applications and clients.

### Setting it up

It must be loaded at server start, then created in the database you query it from:

```text
# postgresql.conf (restart required)
shared_preload_libraries = 'pg_stat_statements'
compute_query_id = auto        # PG 14+; auto is the default and is enabled by the extension
pg_stat_statements.track = top # top-level statements; 'all' includes those inside functions
```

```sql
CREATE EXTENSION IF NOT EXISTS pg_stat_statements;
```

Managed services such as Amazon RDS and Cloud SQL usually preload it already or let you enable
it through a parameter group or flag ([[c7-managed-postgres]]).

### Normalisation

Statements are grouped by a **query id**, computed from the parsed structure with constants
removed. `WHERE id = 5` and `WHERE id = 9` count as one entry, displayed as `WHERE id = $1`. That
is what makes the view useful: thousands of calls of the same query shape add up into one row. It
also means a query built by string concatenation with varying `IN (1,2,3)` list lengths can create
many entries (newer versions collapse some lists; check your version's documentation), and that
the stored text is from the first execution seen.

### The columns you use most

Column names changed in PostgreSQL 13: `total_time` and `mean_time` became `total_exec_time` and
`mean_exec_time`, and planning time got its own columns (`total_plan_time`, populated only when
`pg_stat_statements.track_planning = on`). On PostgreSQL 13 and later:

| Column | Meaning |
|---|---|
| `query` | Normalised statement text |
| `calls` | Number of executions |
| `total_exec_time`, `mean_exec_time`, `max_exec_time`, `stddev_exec_time` | Execution time in ms |
| `rows` | Total rows returned or affected |
| `shared_blks_hit`, `shared_blks_read` | Buffer cache hits and reads |
| `temp_blks_written` | Temp-file pages written: spills |
| `wal_bytes` | WAL generated (PG 13+) |

### Queries to keep at hand

Top queries by total time — where the server's time goes:

```sql
SELECT left(query, 80)                          AS query,
       calls,
       round(total_exec_time::numeric, 0)       AS total_ms,
       round(mean_exec_time::numeric, 2)        AS mean_ms,
       round(100 * total_exec_time
             / sum(total_exec_time) OVER (), 1) AS pct
FROM pg_stat_statements
ORDER BY total_exec_time DESC
LIMIT 10;
```

Other useful orderings: `mean_exec_time` (individually slow queries, often user-facing latency),
`shared_blks_read` (I/O-heavy queries), `temp_blks_written` (spillers), and `rows / calls` (queries
returning far more rows than the application could display). A high `stddev_exec_time` relative
to the mean suggests parameter-dependent plans: fast for most values, slow for some.

### Measuring change

The statistics are cumulative since the last reset. To measure a fix, either compare snapshots
(save the view into a table before and after) or reset and let it collect again:

```sql
SELECT pg_stat_statements_reset();   -- requires superuser or granted permission
```

Resetting erases everyone's history, so on shared systems prefer snapshots. The view stores a
limited number of entries (`pg_stat_statements.max`, default 5,000); the least-used are evicted
when it fills up. `pg_stat_statements` tells you *what* is expensive but not *why*: take the top
entries, get real parameter values (from logs or `auto_explain`), and run EXPLAIN on them.

## How it works internally

Most optimization levers act on a specific stage of query processing. Indexes and sargable
predicates change the set of **paths** the planner can generate for each table. Statistics change
the **row estimates** attached to those paths, and so which path is cheapest. Rewrites change the
**query tree** the planner starts from, which matters when the original form forbids a
transformation (the NULL semantics of `NOT IN`, a materialized CTE). Memory settings change the
**executor's** behaviour inside a chosen node and also the planner's cost model, since the
planner knows a sort that fits in `work_mem` is cheaper than one that spills. Thinking about which
stage a fix acts on tells you how to verify it: a new index should change the plan; a work_mem
change might only change the `Sort Method` line.

## Worked example: an endpoint from 1.8 s to 4 ms

A dashboard endpoint shows the 20 most recent failed payments for a merchant. `pg_stat_statements`
puts it at the top by total time: 41,000 calls a day, mean 1,800 ms.

```sql
SELECT p.id, p.amount, p.created_at, c.email
FROM payments p
JOIN customers c ON c.id = p.customer_id
WHERE p.merchant_id = $1
  AND lower(p.status) = 'failed'
  AND date(p.created_at) >= current_date - 30
ORDER BY p.created_at DESC
LIMIT 20;
```

**Diagnose.** `EXPLAIN (ANALYZE, BUFFERS)` with a real merchant id shows a Seq Scan on `payments`
(12 million rows) with all three conditions in `Filter:`, `Rows Removed by Filter: 11998300`, a
top-N Sort, and a nested loop into `customers` by primary key for the final 20 rows. The join is
cheap; the scan is everything.

**Classify.** There is an index on `merchant_id` alone, but the planner estimated that merchant's
rows at a large fraction and preferred the scan. Two predicates are unsargable: `lower(status)`
and `date(created_at)`.

**Fix the predicates.** Status values are stored lowercase by the application, so `lower()` is
unnecessary; the date filter becomes a range:

```sql
WHERE p.merchant_id = $1
  AND p.status = 'failed'
  AND p.created_at >= current_date - 30
ORDER BY p.created_at DESC
LIMIT 20;
```

Comparing a `timestamptz` column with a `date` casts the *date* (the constant side) to
`timestamptz` at midnight in the session time zone, so the column stays bare and sargable. The
semantics also match the original: `date(created_at) >= d` and `created_at >= d at midnight`
select the same rows when both use the same time zone.

**Fix the access path.** An index with the equality columns first and the order column last lets
PostgreSQL jump to this merchant's failed payments and read them newest-first, stopping after 20:

```sql
CREATE INDEX CONCURRENTLY payments_merchant_status_created_idx
  ON payments (merchant_id, status, created_at DESC);
```

Failed payments are a small fraction of all payments, so a **partial index** is smaller still:
`ON payments (merchant_id, created_at DESC) WHERE status = 'failed'`
([[c7-partial-indexes]]). Choose one, not both.

**Verify.** The new plan is a Limit over a Nested Loop whose outer side is an Index Scan on the
new index (`Index Cond` includes all three conditions, no Sort node) reading a few dozen buffers,
and execution time drops to a few milliseconds. A day later, `pg_stat_statements` confirms the mean
in production, and `pg_stat_user_indexes` shows the old single-column index still used by other
queries, so it stays.

## In real systems

- Teams review the top of `pg_stat_statements` weekly or after each release, and alert on
  regressions in mean time for key queries.
- Index changes go through migrations with `CREATE INDEX CONCURRENTLY` so writes are not blocked
  ([[c7-concurrent-index-build]]), with EXPLAIN output in the pull request.
- Heavy reports run on read replicas ([[c7-read-replicas-lag]]) or against materialized views
  refreshed on a schedule, keeping the primary's latency predictable.
- Partitioning by time ([[c7-partitioning]]) lets the planner prune old partitions for recent-data
  queries, and BRIN indexes ([[c7-brin-indexes]]) give cheap range filtering on append-only time
  columns.
- Hot read paths that cannot be made cheap enough get an application cache such as Redis, with an
  explicit invalidation strategy; that is a design decision, not a substitute for a missing index.

## Trade-offs and alternatives

Fixing access paths and query shape regularly yields 10× to 1,000× improvements, far beyond what a
larger instance can buy, and lowers CPU and I/O for every caller. The costs are real too. Each
index slows inserts and updates and occupies disk and cache; over-indexing gives the planner more
options to misjudge and makes migrations slower. Rewrites can make SQL harder to read and can
become wrong as the schema evolves. Memory tuning risks out-of-memory failures under load. And all
optimization costs engineering time, which is why it should follow measurement. Denormalization,
materialized views, read replicas and caches move cost elsewhere — to writes, staleness or
operational complexity — and are worth it only after the cheaper fixes are exhausted.

## Common mistakes

- **Indexing every column.** Writes slow down, storage grows, and most of the indexes are never
  used. Index for actual query patterns.
- **Optimizing on a tiny dataset.** Plans on 1,000 rows say nothing about 10 million. Use
  production-like volume.
- **Raising `work_mem` globally to fix one query.** Memory use multiplies across operations,
  workers and connections. Raise it per transaction or role.
- **Reaching for `enable_seqscan = off` or hints before running ANALYZE.** Fix estimates first.
- **Rewriting without checking equivalence.** `NOT IN` versus `NOT EXISTS`, `ON` versus `WHERE` in
  outer joins and `UNION` versus `UNION ALL` all change results in edge cases.
- **Tuning SQL while the ORM issues 1,000 queries per request.** Fix the N+1 first.
- **Ranking by worst single run** instead of total time, and fixing a rare query while a frequent
  one burns the server.

## Interview perspective

**"A query is slow. Walk me through what you do."** Confirm it matters (pg_stat_statements total
time, or the user-facing latency), get `EXPLAIN (ANALYZE, BUFFERS)` with real parameters and
data, find the dominant node, classify it (access path, estimate, shape, memory), apply one fix,
verify with the same EXPLAIN. Interviewers reward the measurement steps more than any specific
trick.

**"Why isn't my index used for `WHERE date(created_at) = …`?"** The index stores `created_at`, not
`date(created_at)`; rewrite to a half-open range, or create an expression index if the expression
cannot be avoided. Follow-up: case-insensitive email lookup — expression index on `lower(email)` or
`citext`.

**"Should we just increase work_mem?"** Explain that it is per operation, per worker, per
connection; check whether the operation can be avoided or shrunk; if not, raise it with `SET LOCAL`
or per role for the queries that need it.

**"What is keyset pagination and why?"** `OFFSET` reads and discards all skipped rows; keyset
filters past the last row seen using an index, so every page costs the same. Trade-off: no random
page jumps.

## Practice

1. Rewrite each to be sargable: `WHERE extract(month FROM paid_at) = 11 AND extract(year FROM
   paid_at) = 2026`; `WHERE amount / 100 > 50`; `WHERE upper(code) = 'AB12'` (assume you cannot
   change stored data).
2. A table has a NULL in `blocked_users.user_id`. What does
   `SELECT * FROM users WHERE id NOT IN (SELECT user_id FROM blocked_users)` return, and how do you
   fix it?
3. Convert `ORDER BY score DESC LIMIT 50 OFFSET 5000` on `leaderboard(score, user_id)` to keyset
   pagination, and name the index it needs.
4. A report spills `external merge Disk: 400MB` and runs nightly in 6 minutes. Decide whether to
   fix it, and how.
5. Write a `pg_stat_statements` query that lists the ten statements with the most temp blocks
   written, with their calls and mean time.

```quiz
Q: Which predicate can use a plain B-tree index on `orders(created_at)`?
- [ ] `WHERE date(created_at) = '2026-11-30'`
- [ ] `WHERE created_at::date = '2026-11-30'`
- [x] `WHERE created_at >= '2026-11-30' AND created_at < '2026-12-01'`
- [ ] `WHERE extract(day FROM created_at) = 30`
> The index stores `created_at` values in order, so only conditions on the bare column can be turned into an index range. The other three wrap the column in a function or cast, so every row would have to be computed and tested. The half-open range is also exact for fractional seconds.
```

```quiz
Q: `SELECT * FROM a WHERE a.id NOT IN (SELECT b.a_id FROM b)` returns zero rows even though many `a` rows have no match in `b`. Why?
- [ ] NOT IN only works with literal lists
- [x] At least one `b.a_id` is NULL, so `NOT IN` evaluates to unknown for every non-matching row
- [ ] The planner chose the wrong join method
- [ ] `a.id` must be indexed for NOT IN to work
> `x NOT IN (1, NULL)` means `x <> 1 AND x <> NULL`, and `x <> NULL` is unknown, so the whole condition is never true. `NOT EXISTS` has no such problem and is also planned as an anti-join, which is typically faster.
```

```quiz
Q: A server has 300 connections. One reporting query spills a sort to disk. What is the best first fix?
- [ ] Set `work_mem = '1GB'` in postgresql.conf
- [x] Check whether the sort can be avoided or shrunk, then use `SET LOCAL work_mem` for that query's transaction if still needed
- [ ] Increase `shared_buffers`
- [ ] Increase `maintenance_work_mem`
> work_mem applies per sort or hash operation, per parallel worker, in every connection, so a large global value risks running out of memory under concurrency. Shared buffers is the page cache, and maintenance_work_mem governs index builds and VACUUM, not query sorts.
```

```quiz
Q: In pg_stat_statements, which ordering best finds where the database spends most of its time overall?
- [ ] `ORDER BY max_exec_time DESC`
- [ ] `ORDER BY mean_exec_time DESC`
- [x] `ORDER BY total_exec_time DESC`
- [ ] `ORDER BY calls DESC`
> Total time is calls multiplied by mean time, so it captures both frequent cheap queries and rare expensive ones by their real share of load. Max and mean find individually slow queries; calls alone ignores how long each takes.
```

## Quick revision {#quick-revision}

- Loop: measure (pg_stat_statements total time) → `EXPLAIN (ANALYZE, BUFFERS)` with real data and
  parameters → fix the dominant node → verify with the same EXPLAIN → watch regressions.
- Cause classes: access path (index), estimates (ANALYZE, statistics target, extended stats), query
  shape (rewrites), memory (work_mem). Some problems are app-side: N+1, pooling.
- **Sargable** = bare column vs row-independent value with an index-supported operator. Breakers:
  functions, arithmetic, casts on the column, leading `%`, OR across columns, parameter type
  mismatch. Fixes: half-open ranges, move arithmetic to the constant, expression index, `pg_trgm`,
  `text_pattern_ops` for prefix LIKE under non-C collations.
- Rewrites: `NOT EXISTS` over `NOT IN` (NULL trap, anti-join); `EXISTS` over join + `DISTINCT`;
  `OR` → `UNION` of indexed branches; keyset over `OFFSET`; CTEs inlined since PG 12
  (`MATERIALIZED` / `NOT MATERIALIZED`); outer-join filter in `ON` vs `WHERE` changes results.
- `work_mem` default 4 MB, per sort/hash operation, per worker, per connection; hash gets ×
  `hash_mem_multiplier` (2.0 since PG 15). Spill signs: `external merge Disk`, `Batches > 1`,
  `temp written`, `log_temp_files`. Fix: shrink, avoid, `SET LOCAL`/per role, fix estimates.
- pg_stat_statements: `shared_preload_libraries` + `CREATE EXTENSION`; normalised by query id;
  PG 13+ columns `total_exec_time`, `mean_exec_time`, `calls`, `rows`, `shared_blks_*`,
  `temp_blks_written`, `wal_bytes`; reset with `pg_stat_statements_reset()`.

## Key takeaways {#key-takeaways}

- Optimize what measurement says matters: rank queries by total time, not by the most annoying
  single run.
- Most slow queries have one dominant node; identify whether it is an access-path, estimate, shape
  or memory problem and fix that cause.
- Keep indexed columns bare in predicates; when you cannot, index the expression.
- A rewrite is only valid if it returns the same rows, including with NULLs and duplicates; then
  measure it.
- `work_mem` multiplies across operations, workers and connections, so raise it narrowly.
- Every fix ends with the same EXPLAIN on the same parameters, and later with pg_stat_statements in
  production.
