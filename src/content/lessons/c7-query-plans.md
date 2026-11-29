---
summary: A query plan is the tree of operations PostgreSQL chooses to run your SQL. You will learn how the cost-based planner picks scans, joins, sorts and aggregates, what its cost, rows and width numbers mean, and why accurate statistics decide whether the plan is fast or catastrophic.
difficulty: intermediate
minutes: 70
objectives:
  - Explain how PostgreSQL turns SQL into a plan tree and why it compares estimated costs
  - Choose between sequential, index, index-only and bitmap scans for a given selectivity
  - Compare nested loop, hash and merge joins and predict which the planner will pick
  - Interpret startup cost, total cost, rows and width, and reproduce a simple cost by hand
  - Explain what ANALYZE collects in pg_stats and when extended statistics fix bad estimates
---

## Introduction

SQL is **declarative**: you say *which* rows you want, not *how* to find them. The query
`SELECT * FROM orders WHERE customer_id = 42` does not say whether PostgreSQL should read every
page of `orders`, walk an index, or do something cleverer. Someone has to decide, and that
someone is the **planner** (also called the optimizer).

The planner's output is a **query plan**: a tree of operations, called **nodes**, that the
executor runs to produce the result. Leaf nodes read tables (scans); inner nodes combine and
reshape rows (joins, sorts, aggregates); the root hands rows to the client. For any non-trivial
query there are many valid trees — different scan methods, join algorithms and join orders — and
their running times can differ by a factor of a million. The planner's job is to pick a cheap one
*before* running anything, using only what it knows about the data.

This matters to every backend engineer because the same query that takes 2 ms today can take
40 seconds next month, with no code change, because the data grew or the statistics went stale
and the planner switched trees. Reading plans is how you see that happening. This lesson teaches
what the nodes are and how the planner chooses; the next lesson, [[c7-explain]], teaches the
tool you use to look at them, and [[c7-query-optimization]] teaches what to do about a bad one.

## Before you start

- [[c7-indexes]] — what an index is and that it points at rows in the table (the heap).
- [[c7-btrees]] — how a B-tree lookup and range scan work, and why an index entry holds a TID.
- [[c7-joins]] — what an inner and outer join return; here we look at how they are computed.
- [[c7-mvcc]] — that rows have versions, which is why indexes alone often cannot answer a query.

## The intuition

Imagine you need every book by one author in a large library. You could walk every shelf and
check every spine (slow, but predictable and fast per book), or you could look the author up in
the card catalogue and walk to each shelf it names (fast if there are three books, terrible if
there are three thousand scattered across every floor). A sensible librarian decides based on
*how many books they expect to find*. If the catalogue says the author wrote 3 books, use it. If
the author wrote a third of the library, walk the shelves.

The planner is that librarian. It cannot count the books before deciding, so it estimates, using
statistics gathered earlier. Every decision in a plan — scan type, join type, join order, whether
to sort or hash — is driven by an estimated **row count** at that point in the tree. When the
estimate is right, the choice is usually right. When the estimate is wrong by a factor of 1,000,
the choice is frequently wrong in a way that hurts.

## From SQL to plan

A statement goes through four stages inside a PostgreSQL backend process:

```mermaid title="The life of a query inside PostgreSQL"
flowchart LR
  A["SQL text"] --> B["Parser: syntax tree"]
  B --> C["Analyzer + rewriter: views, rules expanded"]
  C --> D["Planner: cheapest plan tree"]
  S["pg_statistic, index definitions, settings"] --> D
  D --> E["Executor: pulls rows node by node"]
  E --> F["Rows to client"]
```

1. The **parser** checks syntax and builds a parse tree.
2. The **analyzer and rewriter** resolve table and column names against the catalog and expand
   views and rules into the query (a view is replaced by its defining query here).
3. The **planner** enumerates candidate plans, estimates the cost of each, and keeps the
   cheapest. For joins of up to `geqo_threshold` tables (default 12) it searches join orders
   with dynamic programming; above that it switches to the **Genetic Query Optimizer (GEQO)**,
   a heuristic search that is faster but may miss the best order.
4. The **executor** runs the tree. Execution is **demand-driven** (the "Volcano" model): the root
   asks its child for a row, which asks its children, and so on down to the scans. Rows flow up
   one at a time, which is why `LIMIT 10` on top of a plan can stop early without reading
   everything — unless some node underneath (a sort, a hash build) must consume all its input
   before it can return its first row.

That last point gives the plan its two cost numbers, explained in
[[c7-query-plans#c7-cost-estimates|Planner Costs, Rows & Width]]: **startup cost** (work before
the first row can come out) and **total cost** (work to return all rows).

Here is a small plan, as printed by `EXPLAIN`, for a join with a filter. Indentation shows the
tree: each `->` is a child of the nearest less-indented node above it.

```sql
EXPLAIN
SELECT c.name, o.total
FROM customers c
JOIN orders o ON o.customer_id = c.id
WHERE c.country = 'NZ';
```

```text
Hash Join  (cost=36.10..20143.60 rows=5100 width=18)
  Hash Cond: (o.customer_id = c.id)
  ->  Seq Scan on orders o  (cost=0.00..17353.00 rows=1000000 width=12)
  ->  Hash  (cost=30.00..30.00 rows=488 width=14)
        ->  Seq Scan on customers c  (cost=0.00..30.00 rows=488 width=14)
              Filter: (country = 'NZ'::text)
```

This is representative output (it was not run for this lesson; your numbers depend on your data
and settings). Read it bottom-up: scan `customers` keeping the NZ rows, build a hash table from
them, then scan `orders` and probe the hash table for each order. The rest of the lesson explains
every word in it.

## Sequential, Index & Bitmap Scans {#c7-sequential-index-scan}

A **scan node** is a leaf of the plan that reads rows from one table. PostgreSQL has four main
ways to do it, and choosing between them is the single most common planner decision. The right
choice depends on **selectivity**: the fraction of the table's rows the query will keep.

### Sequential scan

A **Seq Scan** reads every page of the table's heap file from start to end and tests each row
against the `WHERE` clause (shown as `Filter:`). It touches every row, but it reads pages in
physical order, which is the cheapest way to read from disk: operating systems and storage
prefetch sequential reads, and each 8 kB page is read exactly once.

```text
Seq Scan on orders  (cost=0.00..19853.00 rows=330000 width=40)
  Filter: (status = 'shipped'::text)
```

A sequential scan is the right choice when the query keeps a large fraction of the table (here a
third of it) or the table is small enough to fit in a few pages. It is not a failure; on a
200-row lookup table an index would be slower.

### Index scan

An **Index Scan** walks a B-tree (or other index) to find the matching keys, and for each match
follows the stored **TID** (tuple identifier: page number plus slot) into the heap to fetch the
row. The heap visit is needed because the index does not hold the other columns, and because only
the heap row says whether that version is visible to your transaction ([[c7-mvcc]]).

```text
Index Scan using orders_customer_id_idx on orders  (cost=0.42..36.60 rows=10 width=40)
  Index Cond: (customer_id = 42)
```

`Index Cond` is the part of the predicate the index can search on. Each heap visit is potentially
a **random read** — page 9,012, then page 3, then page 70,455 — and random reads are what the
planner charges extra for. That is why an index scan wins for a handful of rows and loses badly
for hundreds of thousands. Index scans also return rows in index order, so they can satisfy an
`ORDER BY` and let a `LIMIT` stop early with no sort at all.

### Index-only scan

If every column the query needs is in the index, PostgreSQL can try an **Index Only Scan** and
skip the heap. The catch is visibility: the index does not know whether a row version is visible.
PostgreSQL consults the **visibility map**, a small bitmap with one bit per heap page meaning
"every row on this page is visible to everyone". For pages with that bit set, no heap visit is
needed; for others, it still fetches the heap row. EXPLAIN ANALYZE reports these as
`Heap Fetches`. The visibility map is maintained by VACUUM ([[c7-vacuum]]), so an index-only scan
on a heavily updated table that has not been vacuumed recently behaves much like an index scan.
[[c7-covering-indexes]] shows how `INCLUDE` columns make more queries eligible.

### Bitmap scans

Between "a few rows" and "most of the table" is a middle ground where both previous methods are
poor: too many rows for random heap visits, too few to read everything. PostgreSQL's answer is a
two-node **bitmap scan**:

```text
Bitmap Heap Scan on orders  (cost=95.30..9100.20 rows=5000 width=40)
  Recheck Cond: (created_at >= '2026-11-01'::date)
  ->  Bitmap Index Scan on orders_created_at_idx  (cost=0.00..94.05 rows=5000 width=0)
        Index Cond: (created_at >= '2026-11-01'::date)
```

The **Bitmap Index Scan** walks the index and, instead of visiting the heap, sets bits in an
in-memory bitmap of matching TIDs. The **Bitmap Heap Scan** then visits the heap pages *in
physical order*, each page once, however many matches it holds. Random reads become something
close to a sorted, skip-ahead sequential read.

Bitmaps have two further strengths. Several can be combined with `BitmapAnd` and `BitmapOr`
nodes, so a query with `WHERE a = 1 OR b = 2` can use two separate single-column indexes. And if
the bitmap would exceed `work_mem`, PostgreSQL makes it **lossy**: it remembers only which
*pages* contain matches, not which rows. That is why the heap node has a `Recheck Cond`: on
lossy pages every row must be re-tested. EXPLAIN ANALYZE shows `Heap Blocks: exact=… lossy=…`.
Bitmap scans do not return rows in index order, so they cannot feed an `ORDER BY` directly.

### How the planner chooses

| Fraction of rows kept | Usual choice | Why |
|---|---|---|
| Tiny (a few rows) | Index Scan / Index Only Scan | Few random reads, no wasted rows |
| Small to moderate | Bitmap Index + Bitmap Heap Scan | Each heap page read once, in order |
| Large (often above roughly 5–20%) | Seq Scan | Sequential reads beat many random ones |

The crossover is not a fixed percentage. It depends on `random_page_cost` versus
`seq_page_cost`, on the column's **correlation** (how closely the index order matches the
physical row order — a highly correlated index makes index scans read nearly sequential pages),
and on row width. A common surprise: after you create an index, the planner still chooses a
sequential scan. Usually that is correct, because the predicate is not selective; occasionally it
is because statistics are wrong, which [[c7-query-plans#c7-statistics-analyze|Statistics & ANALYZE]]
covers.

> [!MISTAKE] "The index exists, so it should be used"
> An index is an option the planner considers, not an instruction. For `WHERE status = 'active'`
> where 90% of rows are active, a Seq Scan is faster, and the planner is right to ignore the
> index. Check the estimated and actual row counts before concluding the planner is wrong.

## Nested Loop, Hash & Merge Joins {#c7-nested-loop-hash-merge}

A **join node** combines rows from two child nodes, called the **outer** (first child, printed
first) and the **inner** (second child). PostgreSQL has three join algorithms. Each one can
compute any join type (inner, left, semi, anti and so on, with some restrictions for full joins);
they differ in cost profile and in which join conditions they support.

### Nested loop

A **Nested Loop** takes each row from the outer side and, for that row, scans the inner side for
matches:

```text
for each row r in outer:
    for each row s in inner matching r:
        emit (r, s)
```

Written that way it is O(outer × inner), which sounds awful, but the inner side is usually an
**index scan parameterised by the outer row**:

```text
Nested Loop  (cost=0.85..120.40 rows=10 width=52)
  ->  Index Scan using customers_pkey on customers c  (cost=0.42..8.44 rows=1 width=14)
        Index Cond: (id = 42)
  ->  Index Scan using orders_customer_id_idx on orders o  (cost=0.42..111.86 rows=10 width=38)
        Index Cond: (customer_id = c.id)
```

One customer, then one index lookup into `orders`: a few page reads in total. Nested loop has
near-zero startup cost, so it is ideal for small outer inputs and for `LIMIT` queries. It is also
the only algorithm that handles **non-equality conditions** such as `ON a.ts BETWEEN b.start AND
b.end` without an index. Its danger is a wrong outer estimate: a plan built for 10 outer rows
that meets 2 million executes the inner side 2 million times. In EXPLAIN ANALYZE that shows up as
`loops=2000000` on the inner node.

Two helper nodes appear under nested loops. **Materialize** stores the inner side's output in
memory (spilling to disk if large) so rescanning it is cheap. **Memoize** (PostgreSQL 14+)
caches inner results keyed by the outer join value, so repeated outer values skip the lookup.

### Hash join

A **Hash Join** works in two phases. First it reads the entire inner side (shown under a `Hash`
node) and builds an in-memory hash table keyed on the join column. Then it reads the outer side
and, for each row, looks up matches in the hash table.

```text
Hash Join  (cost=36.10..20143.60 rows=5100 width=18)
  Hash Cond: (o.customer_id = c.id)
  ->  Seq Scan on orders o  (cost=0.00..17353.00 rows=1000000 width=12)
  ->  Hash  (cost=30.00..30.00 rows=488 width=14)
        ->  Seq Scan on customers c  (cost=0.00..30.00 rows=488 width=14)
```

The planner puts the **smaller** input on the build side. Cost is roughly linear in the sum of
both inputs, which makes hash join the workhorse for joining large unindexed sets. It needs an
**equality** condition (`=`), and it has a startup cost: the whole build side must be consumed
before the first output row. The hash table must fit within `work_mem × hash_mem_multiplier`
(the multiplier defaults to 2.0 since PostgreSQL 15); if it does not, the join splits into
**batches** written to temporary files, which is much slower. EXPLAIN ANALYZE shows
`Buckets: … Batches: … Memory Usage: …`; more than one batch means it spilled
([[c7-query-optimization#c7-work-mem-spill|work_mem and spills]]).

### Merge join

A **Merge Join** needs both inputs sorted on the join key. It then walks them together like the
merge step of merge sort: advance whichever side has the smaller key, emit pairs when keys match.

```text
Merge Join  (cost=0.85..95000.00 rows=1000000 width=52)
  Merge Cond: (o.customer_id = c.id)
  ->  Index Scan using orders_customer_id_idx on orders o  (...)
  ->  Index Scan using customers_pkey on customers c  (...)
```

The merge itself is linear and uses little memory. The cost is getting sorted input: if both
sides already come sorted from indexes (as above), merge join is excellent for joining two large
tables; if both must be sorted explicitly, a hash join is usually cheaper. Merge join also
produces output sorted by the join key, which can satisfy a later `ORDER BY`. It supports
equality conditions only (on merge-joinable operators).

### Choosing

| | Nested Loop | Hash Join | Merge Join |
|---|---|---|---|
| Best when | Small outer, indexed inner, `LIMIT` | Large unsorted inputs, equality | Both inputs already sorted |
| Join conditions | Any | Equality only | Equality only |
| Startup cost | Near zero | Build whole inner side | Sort inputs (unless pre-sorted) |
| Memory | Low | Hash table (`work_mem`) | Low (plus any sorts) |
| Failure mode | Huge outer, many inner loops | Spill to batches | Expensive explicit sorts |

The planner also chooses **join order**. For `A JOIN B JOIN C` it can join A–B first or B–C
first, and the estimated size of each intermediate result drives the decision. The estimate for a
join's output size is described in [[c7-join-cardinality]]; an underestimate early in the tree
compounds as it flows up.

## Sort, Aggregate & Materialize Nodes {#c7-sort-aggregate-nodes}

Above scans and joins sit nodes that reorder, group or buffer rows. They are where a query's
`ORDER BY`, `GROUP BY`, `DISTINCT` and window functions turn into work.

### Sort and its variants

A **Sort** node reads all of its input, sorts it on the `Sort Key`, then returns rows. It is a
**blocking** node: its startup cost is nearly its total cost, because no row can be returned until
the last input row has been seen. EXPLAIN ANALYZE reports the method used:

- `Sort Method: quicksort  Memory: 2048kB` — the data fit in `work_mem` and was sorted in memory.
- `Sort Method: top-N heapsort  Memory: 27kB` — the query had a `LIMIT`, so only the best N rows
  were kept in a heap. Much cheaper than sorting everything.
- `Sort Method: external merge  Disk: 51200kB` — the data exceeded `work_mem`, so sorted runs were
  written to temporary files and merged. Correct, but far slower.

**Incremental Sort** (PostgreSQL 13+) appears when input is already sorted on a prefix of the
required keys — for example, rows arrive ordered by `customer_id` from an index and the query
wants `ORDER BY customer_id, created_at`. It sorts each group of equal prefix values separately,
which needs little memory and can return rows early.

The cheapest sort is none: if an index already provides the order, the planner can use an index
scan and drop the Sort node entirely, which is why an index on `(created_at)` makes
`ORDER BY created_at DESC LIMIT 20` fast.

### Aggregate nodes

`GROUP BY`, `DISTINCT` and aggregate functions run in one of these nodes:

| Node | How it works | Needs |
|---|---|---|
| `Aggregate` | One group: the whole input (e.g. `SELECT count(*) FROM t`) | Nothing |
| `GroupAggregate` | Input sorted by group key; emits a group each time the key changes | Sorted input |
| `HashAggregate` | Builds a hash table with one entry per group | Memory for all groups |
| `MixedAggregate` | Combination used for `GROUPING SETS`, `ROLLUP`, `CUBE` | Varies |

`GroupAggregate` streams: it holds one group at a time and can emit early. `HashAggregate` needs
no sort but holds every group in memory; since PostgreSQL 13 it spills to disk if it exceeds the
hash memory limit (shown as `Batches` and `Disk Usage` in EXPLAIN ANALYZE). The planner picks
based on the estimated number of groups — which comes from the column's `n_distinct` statistic,
and is often badly wrong for groupings on several correlated columns
([[c7-query-plans#c7-extended-statistics|Extended Statistics]] fixes that).

For parallel plans you will see **Partial Aggregate** in each worker, a **Gather** (or **Gather
Merge**, which preserves sort order) collecting the partial results, and a **Finalize
Aggregate** combining them.

### Materialize, Limit and friends

A **Materialize** node stores its child's output so a parent can read it more than once without
re-running the child — typically the inner side of a nested loop or merge join. **CTE Scan**
reads a common table expression that was computed once; since PostgreSQL 12, a non-recursive CTE
referenced once is inlined into the main query instead, unless you write `MATERIALIZED`
([[c7-cte-materialization]]). Other nodes you will meet: **Limit** (stops pulling rows after N),
**Unique** (removes adjacent duplicates from sorted input), **WindowAgg** (window functions over
sorted input), **Append** (concatenates children, used for `UNION ALL` and partitions), and
**SubPlan** / **InitPlan** (subqueries executed per row or once, respectively).

## Planner Costs, Rows & Width {#c7-cost-estimates}

Every node in `EXPLAIN` output carries four estimates:

```text
Seq Scan on orders  (cost=0.00..18870.00 rows=333333 width=40)
```

- **Startup cost** (`0.00`): estimated cost before this node can return its first row.
- **Total cost** (`18870.00`): estimated cost to return all its rows. Costs are cumulative: a
  node's cost includes its children's.
- **rows** (`333333`): estimated number of rows this node will output (per execution).
- **width** (`40`): estimated average size in bytes of each output row.

### What a cost unit is

Costs are **not milliseconds**. They are arbitrary units defined by planner settings, by
convention scaled so that reading one page sequentially costs 1.0. The defaults are:

| Setting | Default | Meaning |
|---|---|---|
| `seq_page_cost` | 1.0 | Read one page as part of a sequential scan |
| `random_page_cost` | 4.0 | Read one page non-sequentially |
| `cpu_tuple_cost` | 0.01 | Process one row |
| `cpu_index_tuple_cost` | 0.005 | Process one index entry |
| `cpu_operator_cost` | 0.0025 | Evaluate one operator or function call |

### Computing a cost by hand

The sequential scan formula is simple enough to check. Suppose `orders` has 1,000,000 rows in
6,370 pages (the planner reads these from `pg_class.reltuples` and `relpages`). Without a filter:

```text
cost = relpages × seq_page_cost + reltuples × cpu_tuple_cost
     = 6370 × 1.0 + 1000000 × 0.01
     = 6370 + 10000 = 16370.00
```

Add `WHERE status = 'shipped'` and every row also pays one operator evaluation:

```text
cost = 16370 + 1000000 × 0.0025 = 18870.00
```

The cost does not drop when the filter removes rows, because every row is still read and tested.
What drops is `rows`: if statistics say a third of orders are shipped, the estimate becomes
333,333. Index scan costs are more involved (they model B-tree descent, per-entry CPU, and heap
page fetches adjusted by correlation and `effective_cache_size`), but they follow the same idea.

### Why the units matter

The planner compares total costs and keeps the lowest, so only the *ratios* between settings
matter. The default `random_page_cost = 4.0` models spinning disks where random reads are much
slower than sequential. On SSDs, and on databases whose working set is mostly cached, random
reads are close to sequential ones, and many teams lower it to about 1.1–2.0. That makes index
and bitmap scans look cheaper and is one of the few planner settings worth tuning globally.
`effective_cache_size` (an estimate of how much of the database the OS and PostgreSQL caches can
hold — it allocates nothing) has a similar effect on index costs.

### Rows and width

`rows` is the most important number on the line, because every parent node's cost is built from
its children's row estimates. A scan estimating 10 rows makes a nested loop look cheap above it;
if the true number is 100,000, every cost above it is fiction. `width` matters for memory: a
hash table or sort of 1,000,000 rows × 200 bytes needs roughly 200 MB plus overhead, which
determines whether it fits in `work_mem`. Selecting only the columns you need reduces width.

> [!NOTE] Costs across different queries
> Costs are comparable between alternative plans for the *same* query. A plan costing 50,000 is
> not necessarily slower than another query's plan costing 20,000. Use EXPLAIN ANALYZE timings
> to compare real speed.

## Statistics & ANALYZE {#c7-statistics-analyze}

The planner's row estimates come from **statistics**: summaries of each column's data, collected
by the `ANALYZE` command and stored in the catalog table `pg_statistic`. The readable view over it
is `pg_stats`. Without good statistics, every cost in the previous section is built on guesses.

### What ANALYZE collects

`ANALYZE` reads a **random sample** of the table rather than the whole thing: 300 ×
`default_statistics_target` rows, which with the default target of 100 is 30,000 rows. From the
sample it computes, per column:

| `pg_stats` column | What it records | Used for |
|---|---|---|
| `null_frac` | Fraction of NULLs | `IS NULL` predicates |
| `avg_width` | Average value size in bytes | Row width |
| `n_distinct` | Number of distinct values (negative means a fraction of rows) | `GROUP BY` sizes, join estimates |
| `most_common_vals` / `most_common_freqs` | The most frequent values and their frequencies (the MCV list) | Equality on common values |
| `histogram_bounds` | Values dividing the remaining (non-MCV) data into equal-population buckets | Ranges, rarer values |
| `correlation` | How closely physical row order matches sorted column order (−1 to 1) | Index scan cost |

It also updates `pg_class.reltuples` and `relpages`.

You can look at them directly:

```sql
SELECT attname, null_frac, n_distinct, most_common_vals, most_common_freqs
FROM pg_stats
WHERE tablename = 'orders' AND attname = 'status';
```

### How estimates are made

For `WHERE status = 'shipped'`, if `'shipped'` is in the MCV list with frequency 0.33, the
estimate is `0.33 × reltuples`. For a value not in the MCV list, the planner spreads the remaining
frequency evenly over the remaining distinct values. For `WHERE amount > 500`, it finds where 500
falls in the histogram: if it lands 70% of the way through the buckets, about 30% of the
non-MCV rows qualify.

For several conditions combined with `AND`, the planner by default **assumes the columns are
independent** and multiplies the selectivities. `city = 'Auckland'` (1%) and `country = 'NZ'`
(1.2%) give 0.012% — but every Auckland row is in NZ, so the true answer is 1%, about 80 times
more. That underestimate is a classic cause of a nested loop that should have been a hash join,
and it is what extended statistics exist to fix.

### Keeping statistics fresh

Statistics describe the data *when ANALYZE last ran*. The **autovacuum** daemon ([[c7-autovacuum]])
runs ANALYZE automatically once the number of rows changed since the last analyze exceeds
`autovacuum_analyze_threshold + autovacuum_analyze_scale_factor × reltuples` (defaults 50 rows +
10%). On a 100-million-row table that is 10 million changes, so a recently loaded day of data can
be invisible to the planner for a long time — `WHERE created_at > now() - interval '1 hour'` gets
estimated from a histogram whose last bucket ends yesterday.

Run `ANALYZE` yourself after bulk loads, after large deletes, after creating an expression index
(whose expression gets its own statistics), and after `pg_upgrade` (which does not carry
statistics over in PostgreSQL 16 and earlier; PostgreSQL 18 can preserve them). ANALYZE takes a
`SHARE UPDATE EXCLUSIVE` lock, so it does not block reads or writes.

```sql
ANALYZE orders;                          -- whole table
ANALYZE orders (status, created_at);     -- just these columns

-- More detail for a skewed column: bigger MCV list and histogram (max 10000)
ALTER TABLE orders ALTER COLUMN merchant_id SET STATISTICS 1000;
ANALYZE orders;
```

Raising the per-column target helps when a column has many moderately common values that do not
fit in a 100-entry MCV list. It makes ANALYZE slower and planning slightly slower, so raise it
only where you have seen bad estimates. `pg_stat_user_tables.last_analyze` and
`last_autoanalyze` tell you when statistics were last refreshed ([[c7-system-catalogs-stats]]).

## Extended Statistics {#c7-extended-statistics}

Ordinary statistics describe each column on its own. **Extended statistics** are objects you
create with `CREATE STATISTICS` to describe relationships *between* columns of one table, so the
planner can stop assuming independence. They exist since PostgreSQL 10, and ANALYZE only builds
them for the column combinations you declare.

### The problem they solve

Correlated columns are everywhere: city and country, model and manufacturer, `status` and
`shipped_at IS NOT NULL`. With per-column statistics alone, the planner multiplies selectivities
and underestimates combined predicates, and it overestimates the number of groups in
`GROUP BY city, country` (it multiplies the distinct counts). Both errors feed bad join and
aggregation choices.

### The three kinds

```sql
CREATE STATISTICS addresses_city_country (dependencies, ndistinct, mcv)
  ON city, country FROM addresses;

ANALYZE addresses;   -- the statistics object is empty until ANALYZE runs
```

- **`dependencies`** (PG 10) — functional dependency degrees: "knowing `city` determines
  `country` 98% of the time". Applied to equality conditions such as
  `city = 'Auckland' AND country = 'NZ'`, it stops the second condition from shrinking the
  estimate.
- **`ndistinct`** (PG 10) — the number of distinct *combinations*. Used to estimate group counts
  for `GROUP BY city, country` and `DISTINCT` over those columns.
- **`mcv`** (PG 12) — a most-common-values list of *combinations* with their frequencies. The most
  precise kind: it handles combinations that are common, combinations that never occur, and some
  range and `OR` conditions that dependencies cannot.

Since PostgreSQL 14 you can also create statistics on an **expression**, for example
`CREATE STATISTICS ON (lower(email)) FROM users`, which gives the planner a histogram for an
expression you filter on without needing an expression index.

### Seeing the effect

The workflow is: find a node where EXPLAIN ANALYZE shows `rows=` estimated far below or above the
actual, check whether its predicate combines correlated columns, create statistics, ANALYZE, and
re-check. You can inspect what was built:

```sql
SELECT statistics_name, attnames, n_distinct, dependencies
FROM pg_stats_ext
WHERE tablename = 'addresses';
```

Extended statistics have limits worth knowing. They cover columns of **one table**, so they do
not fix join-size misestimates across tables. Dependencies help only equality conditions.
Each object adds ANALYZE time and catalog space, so create them for column groups you actually
filter or group on together, not for every pair.

## How it works internally

The planner works bottom-up. For each base table it builds a list of **paths** — candidate ways
to produce its rows (seq scan, each usable index scan, bitmap combinations) — each with an
estimated cost, row count, and sort order. It prunes paths that are worse in every respect than
another, but keeps a more expensive path if it offers something useful, such as rows sorted in an
order a later merge join or `ORDER BY` could use. It then builds paths for joins of two tables,
then three, combining surviving paths with each join method, until it has paths for the whole
query. Sorts, aggregates and limits are added on top, and the cheapest complete path becomes the
plan.

**Prepared statements** add a twist. A statement prepared with parameters (`WHERE customer_id =
$1`) can be planned with the actual value each time (a **custom plan**) or once with a placeholder
(a **generic plan**). By default (`plan_cache_mode = auto`) PostgreSQL builds custom plans for the
first five executions, then switches to the generic plan if its estimated cost is not much worse
than the average custom plan. This is usually a good trade, but for skewed data — one customer
with 40% of all orders — the generic plan can be wrong for some values. See
[[c7-prepared-statements]]. Cached plans are invalidated when the table's schema or statistics
change.

## Worked example: a plan that changes with the data

Consider a table of support tickets and a query for open tickets of one priority.

```sql
CREATE TABLE tickets (
  id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  status     text NOT NULL,      -- 'open' or 'closed'
  priority   int  NOT NULL,      -- 1 (urgent) .. 4 (low)
  created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX tickets_status_priority_idx ON tickets (status, priority);

-- 1,000,000 tickets: about 2% open, priority spread evenly
INSERT INTO tickets (status, priority)
SELECT CASE WHEN random() < 0.02 THEN 'open' ELSE 'closed' END,
       1 + (random() * 3)::int
FROM generate_series(1, 1000000);
ANALYZE tickets;
```

`(random() * 3)::int` rounds, so priorities 1 and 4 are each about 1/6 of rows and 2 and 3 about
1/3 each. That detail does not change the lesson, but it is the kind of skew statistics capture.

Now three queries and the plans you should expect (shapes are what matter; exact numbers vary):

**Open urgent tickets** — about 2% × 1/6 ≈ 3,300 rows. Too many for thousands of random heap
reads to be ideal, but a small fraction of pages: expect a **Bitmap Index Scan** on the composite
index feeding a **Bitmap Heap Scan**.

**Closed tickets of any priority** — about 98% of the table. Expect a **Seq Scan** with a
`Filter`, even though the index's leading column matches. Reading 980,000 rows through an index
would cost far more random I/O.

**One ticket by id** — `WHERE id = 123456` returns at most one row. Expect an **Index Scan** on
`tickets_pkey`, with cost in single digits.

Now imagine a bad night: a bug reopens 600,000 tickets, and autovacuum has not re-analyzed yet.
Statistics still say 2% are open. The first query's estimate stays near 3,300 while the actual
count is around 100,000, and anything joined above it (say, a nested loop into a `comments`
table) is planned for 3,300 loops and executes 100,000. Running `ANALYZE tickets` updates the
MCV frequency for `'open'`, and the planner switches strategy. This is the most common real-world
story behind "it got slow overnight".

## In real systems

Production teams treat plans as something that drifts. Data grows, distributions shift, a new
customer is ten times bigger than the rest, and a plan that was right last quarter flips. Common
practices:

- Find expensive queries with [[c7-query-optimization#c7-pg-stat-statements|pg_stat_statements]]
  and look at their plans, rather than guessing.
- Enable the `auto_explain` extension with `auto_explain.log_min_duration` (for example `500ms`)
  so plans of slow statements are written to the log as they happen, including ones you cannot
  reproduce later.
- Run `ANALYZE` as the last step of bulk-load and migration jobs.
- Lower `random_page_cost` on SSD storage, once, globally; leave the other cost constants alone.
- Use `SET enable_seqscan = off` (or `enable_hashjoin`, `enable_nestloop`) **only in a test
  session** to ask "what would the alternative plan cost?". These settings do not forbid a method;
  they add a huge cost penalty. Turning them off globally harms every other query.
- PostgreSQL has no built-in optimizer hints. The `pg_hint_plan` extension adds them, and some
  teams keep it for emergencies, but the usual fix is better statistics, a better index, or a
  rewritten query.

## Trade-offs and alternatives

A cost-based planner adapts automatically to data size and shape, and it means application code
rarely needs to say how to execute a query. The price is opacity and occasional instability: a
plan is only as good as its estimates, estimates come from samples and independence assumptions,
and a plan can change after an ANALYZE or a version upgrade. When the planner is wrong, it can
be wrong by orders of magnitude, most often by choosing a nested loop over a badly underestimated
input.

The alternatives are partial. Hints (via `pg_hint_plan`) pin a plan but stop it adapting when the
data changes. Materialized views ([[c7-materialized-views]]) precompute an expensive result so
there is less to plan. Rewriting a query ([[c7-query-optimization#c7-query-rewrite|query
rewriting]]) can give the planner a shape it estimates better. In practice, fixing statistics and
indexes solves most plan problems, and the other tools are for the remainder.

## Common mistakes

- **Reading cost as milliseconds.** Costs are relative units for comparing plans of one query. To
  learn how long something takes, use `EXPLAIN ANALYZE`.
- **Assuming the planner sees the data.** Plain `EXPLAIN` uses only estimates. If statistics are
  stale, the plan is built for a table that no longer exists.
- **Planning on an empty development database.** With 1,000 rows everything is a sequential scan
  and every plan is fast. Test with production-like volumes and distributions.
- **Disabling a node type globally** (`enable_seqscan = off` in `postgresql.conf`) because one
  query picked it. It masks the real problem — usually statistics — and harms other queries.
- **Ignoring correlated predicates.** Two equality conditions on related columns are
  underestimated by default; extended statistics fix it.
- **Expecting a fixed plan forever.** Data growth changes selectivity. Recheck hot queries after
  big data changes, index changes and upgrades.
- **Wrapping an indexed column in a function** (`WHERE lower(email) = …`) and expecting the plain
  index to be used. See [[c7-query-optimization#c7-sargability|Sargability]].

## Interview perspective

**"How does PostgreSQL choose a plan?"** A strong answer names the pipeline (parse, rewrite,
plan, execute), says the planner enumerates alternative paths and estimates each one's cost from
statistics in `pg_statistic` and constants like `random_page_cost`, and keeps the cheapest. Then
the key insight: the estimates rest on row counts, so stale or independent-column statistics are
the main source of bad plans.

**"When does a sequential scan beat an index scan?"** When the query keeps a large fraction of
rows, because an index scan does a random heap read per row while a sequential scan reads each
page once in order. Mention bitmap scans as the middle ground, and that low correlation makes
index scans worse.

**"Explain nested loop vs hash join."** Nested loop: for each outer row, probe the inner,
excellent with a small outer side and an index on the inner; works for any condition. Hash join:
build a hash table on the smaller input, probe with the other; linear, equality only, needs
memory. Follow-up: "What goes wrong?" — an underestimated outer side turns a nested loop into
millions of inner scans; a hash table larger than `work_mem` spills into batches.

**"A query got slow overnight with no deploy. What do you check?"** Compare estimated versus
actual rows in `EXPLAIN (ANALYZE, BUFFERS)`, check `last_autoanalyze`, run ANALYZE, and look for
a plan change. Do not reach for hints first.

## Practice

1. A table has 2,000 pages and 150,000 rows. Compute the default-cost estimate for a sequential
   scan with one `WHERE` condition. (Answer: 2000 + 1500 + 375 = 3875.00.)
2. For `orders(customer_id)` with an index, predict the scan type for: one customer with 10
   orders; one customer with 40% of all orders; `WHERE customer_id IS NOT NULL`.
3. You join a 50-row `regions` table to a 10-million-row `sales` table on `region_id`, with an
   index on `sales.region_id`. Which join method and which side is outer for a query that keeps
   one region? For one that keeps all regions?
4. A query filters `WHERE make = 'Toyota' AND model = 'Corolla'` and EXPLAIN ANALYZE shows
   `rows=40` estimated, `rows=9000` actual. Write the statement that fixes the estimate.
5. Explain why `SELECT * FROM events ORDER BY created_at DESC LIMIT 20` has no Sort node when an
   index on `created_at` exists, and a Sort node with `top-N heapsort` when it does not.

```quiz
Q: A query keeps about 3% of a large table's rows, and an index exists on the filtered column. Which plan shape is most likely?
- [ ] Index Scan, because any index use beats reading the table
- [x] Bitmap Index Scan feeding a Bitmap Heap Scan
- [ ] Seq Scan, because indexes are only used for unique lookups
- [ ] Hash Join, because the planner hashes the filter values
> A few percent is the middle ground: too many rows for one random heap read each, too few to read every page. A bitmap scan collects matching TIDs, then visits heap pages once each in physical order. A plain index scan would do a random read per row; a seq scan would read every page.
```

```quiz
Q: In `EXPLAIN` output, `cost=0.00..18870.00` on a Seq Scan means what?
- [ ] The scan will take 18.87 seconds
- [ ] The scan will read 18,870 pages
- [x] Estimated startup cost 0 and total cost 18,870 in planner units, where a sequential page read is 1.0
- [ ] 18,870 rows will be returned
> Costs are arbitrary units built from settings such as `seq_page_cost` and `cpu_tuple_cost`, not time or pages. The row estimate is the separate `rows=` field. Costs only compare alternative plans for the same query.
```

```quiz
Q: The planner estimates 15 rows for `city = 'Auckland' AND country = 'NZ'`, but 12,000 rows match. What is the most likely cause and fix?
- [ ] The index is corrupt; run REINDEX
- [ ] work_mem is too small; raise it
- [x] The planner multiplied the two columns' selectivities as if independent; create extended statistics on (city, country) and ANALYZE
- [ ] The planner never uses statistics for text columns
> Per-column statistics are combined assuming independence, so correlated columns are underestimated. `CREATE STATISTICS ... (dependencies, mcv) ON city, country` followed by ANALYZE tells the planner how the columns relate. REINDEX and work_mem do not affect row estimates.
```

```quiz
Q: Which join method can handle `ON e.ts BETWEEN w.start_ts AND w.end_ts` with no equality condition?
- [x] Nested Loop
- [ ] Hash Join
- [ ] Merge Join
- [ ] All three equally
> Hash and merge joins require an equality (hashable or merge-joinable) operator. A nested loop can evaluate any condition for each outer/inner pair, ideally with an index range scan on the inner side.
```

## Quick revision {#quick-revision}

- Pipeline: parse → analyze/rewrite (views expanded) → plan (cheapest estimated cost) → execute
  (rows pulled up the tree one at a time).
- Scans: **Seq Scan** (all pages, in order) for low selectivity; **Index Scan** (B-tree + random
  heap fetch) for few rows, gives order; **Index Only Scan** skips heap on all-visible pages
  (`Heap Fetches`); **Bitmap Index + Heap Scan** for the middle, each page once, can be lossy
  (`Recheck Cond`), combines with BitmapAnd/Or.
- Joins: **Nested Loop** (small outer, indexed inner, any condition, `loops=`); **Hash Join**
  (build smaller side, equality only, spills to batches past `work_mem × hash_mem_multiplier`);
  **Merge Join** (sorted inputs, equality, linear).
- Sort: quicksort in memory, top-N heapsort with LIMIT, external merge on disk; Incremental Sort
  (PG 13+). Aggregates: Aggregate, GroupAggregate (sorted), HashAggregate (spills since PG 13).
- Cost line: `cost=startup..total rows=N width=bytes`; units, not ms. Defaults: seq page 1.0,
  random page 4.0, tuple 0.01, index tuple 0.005, operator 0.0025.
- Seq scan cost = pages × 1.0 + rows × 0.01 (+ rows × 0.0025 per condition).
- `ANALYZE` samples 300 × `default_statistics_target` rows; `pg_stats` holds null_frac,
  n_distinct, MCVs, histogram, correlation. Autoanalyze after 50 + 10% of rows change.
- AND conditions assumed independent; `CREATE STATISTICS (dependencies, ndistinct, mcv)` fixes
  correlated columns within one table; run ANALYZE after creating.
- Generic vs custom plans for prepared statements; `enable_*` settings are for experiments only.

## Key takeaways {#key-takeaways}

- A query plan is a tree of scan, join, sort and aggregate nodes; the planner picks the tree with
  the lowest *estimated* cost.
- Every choice depends on estimated row counts, so the quality of a plan is the quality of the
  statistics behind it.
- Sequential, bitmap and index scans each win at different selectivities; an unused index is
  often the right call.
- Nested loops are excellent for small inputs and disastrous for underestimated large ones; hash
  joins handle big equality joins; merge joins exploit sorted input.
- Cost units are relative, not milliseconds; use them to compare alternatives, and use EXPLAIN
  ANALYZE for real time.
- Keep statistics fresh with ANALYZE after bulk changes, and add extended statistics where columns
  are correlated.
