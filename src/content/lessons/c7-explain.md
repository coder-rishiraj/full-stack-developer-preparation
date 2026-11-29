---
summary: EXPLAIN shows the plan PostgreSQL would use for a statement; EXPLAIN ANALYZE runs it and reports what actually happened at every node. You will learn to read both, spot the red flags that explain slow queries, and use BUFFERS, WAL, SETTINGS and timing options safely.
difficulty: intermediate
minutes: 55
objectives:
  - Read EXPLAIN output as a tree and identify the node that dominates a query's time
  - Compare estimated and actual rows, including per-loop values, to find bad estimates
  - Run EXPLAIN ANALYZE on data-modifying statements without changing data
  - Interpret BUFFERS output to tell cache hits from disk reads and temp-file spills
  - Choose the right EXPLAIN options (WAL, SETTINGS, TIMING, FORMAT, GENERIC_PLAN) for a diagnosis
---

## Introduction

When a query is slow, the temptation is to guess: add an index, rewrite a join, raise a memory
setting. Guessing wastes time and sometimes makes things worse. `EXPLAIN` replaces guessing with
evidence. It prints the **query plan** — the tree of operations PostgreSQL will run — and, with
the `ANALYZE` option, runs the query and annotates every node with what really happened: how many
rows it produced, how long it took, how many times it ran, and (with `BUFFERS`) how much data it
read from cache or disk.

The core skill this lesson builds is comparing two numbers at every node: what the planner
**expected** and what **actually** happened. Most slow queries come down to one node where those
two disagree badly, or one node that does far more work than the rest. Once you can find that
node, the fix is usually clear.

## Before you start

- [[c7-query-plans]] — the node types (Seq Scan, Hash Join, Sort…) and what `cost`, `rows` and
  `width` mean. This lesson assumes you can recognise them.
- [[c7-transactions]] — `BEGIN` and `ROLLBACK`, which you need to run EXPLAIN ANALYZE on writes
  safely.
- [[c7-psql]] — a client to run statements in; any client works.

## The intuition

Plain `EXPLAIN` is an architect's drawing: it shows what will be built and the estimated cost,
but nothing has been built yet. `EXPLAIN ANALYZE` builds it and hands you the inspection report
next to the drawing: this wall was estimated at 2 days and took 20. You do not need to inspect
every brick. You scan the report for the line where the estimate and the reality diverge, or the
line that took most of the time, and investigate there.

## EXPLAIN: the estimated plan

`EXPLAIN` followed by a statement plans it without running it:

```sql
EXPLAIN
SELECT o.id, o.total
FROM orders o
WHERE o.customer_id = 42
ORDER BY o.created_at DESC
LIMIT 10;
```

```text
Limit  (cost=40.81..40.84 rows=10 width=20)
  ->  Sort  (cost=40.81..40.88 rows=27 width=20)
        Sort Key: created_at DESC
        ->  Index Scan using orders_customer_id_idx on orders o  (cost=0.42..40.23 rows=27 width=20)
              Index Cond: (customer_id = 42)
```

The plans in this lesson are representative examples written for teaching, not output captured
from a live server; the shapes and fields are what PostgreSQL 16 prints, but your numbers will
differ.

**Reading the tree.** Each line beginning with `->` is a node, and its children are the
more-indented lines below it. The top line is the root. Execution starts at the leaves: here the
index scan finds the 27 estimated orders for customer 42, the sort orders them by date, and the
limit keeps 10. Lines without `->` (such as `Index Cond:` or `Sort Key:`) are details of the node
above them.

**Reading a node.** `cost=40.81..40.88` is startup and total cost in planner units (not
milliseconds), `rows=27` is the estimated output rows, `width=20` the estimated bytes per row.
Costs include the children's costs.

Because plain EXPLAIN does not run anything, it is instant and safe on any statement, including
`DELETE`. Its weakness is that everything in it is an estimate. If statistics are wrong, the
EXPLAIN output is confidently wrong too.

## EXPLAIN ANALYZE: what actually happened

Adding `ANALYZE` executes the statement, discards the result rows (they are not sent to the
client), and adds actual measurements:

```sql
EXPLAIN (ANALYZE)
SELECT c.name, count(*)
FROM customers c
JOIN orders o ON o.customer_id = c.id
WHERE c.country = 'NZ'
GROUP BY c.name;
```

```text
HashAggregate  (cost=20169.10..20174.98 rows=488 width=22) (actual time=212.4..212.6 rows=495 loops=1)
  Group Key: c.name
  Batches: 1  Memory Usage: 105kB
  ->  Hash Join  (cost=36.10..20143.60 rows=5100 width=14) (actual time=0.41..209.9 rows=5214 loops=1)
        Hash Cond: (o.customer_id = c.id)
        ->  Seq Scan on orders o  (cost=0.00..17353.00 rows=1000000 width=8) (actual time=0.01..96.3 rows=1000000 loops=1)
        ->  Hash  (cost=30.00..30.00 rows=488 width=14) (actual time=0.37..0.37 rows=495 loops=1)
              Buckets: 1024  Batches: 1  Memory Usage: 32kB
              ->  Seq Scan on customers c  (cost=0.00..30.00 rows=488 width=14) (actual time=0.01..0.30 rows=495 loops=1)
                    Filter: (country = 'NZ'::text)
                    Rows Removed by Filter: 9505
Planning Time: 0.31 ms
Execution Time: 212.9 ms
```

Each node now has a second parenthesis:

- **`actual time=0.41..209.9`** — milliseconds until the node returned its first row, and until
  it returned its last row. Like costs, times include children.
- **`rows=5214`** — rows actually returned.
- **`loops=1`** — how many times the node was executed.

At the bottom, **Planning Time** is time spent choosing the plan and **Execution Time** is time
spent running it, excluding sending rows to the client and network transfer.

This plan is healthy. Estimates are close to actuals everywhere (488 vs 495, 5,100 vs 5,214).
Where did the time go? The Hash Join finished at 209.9 ms, and its outer child, the Seq Scan on
`orders`, finished at 96.3 ms; so about half the time was spent scanning a million orders and the
other half probing the hash table for each one. If this query had to be faster, the target is the
million-row scan — for example an index on `orders(customer_id)` would allow the planner to look
up only NZ customers' orders, which it might choose if few customers matched.

### Loops: the number people misread

For a node executed more than once — typically the inner side of a nested loop — `actual time`
and `rows` are **averages per loop**. To get the totals, multiply by `loops`.

```text
Nested Loop  (cost=0.85..1250.00 rows=100 width=40) (actual time=0.05..1845.2 rows=480000 loops=1)
  ->  Seq Scan on tickets t  (cost=0.00..820.00 rows=100 width=16) (actual time=0.01..35.1 rows=48000 loops=1)
        Filter: (status = 'open'::text)
  ->  Index Scan using comments_ticket_id_idx on comments c  (cost=0.42..4.29 rows=1 width=28) (actual time=0.003..0.035 rows=10 loops=48000)
        Index Cond: (ticket_id = t.id)
```

The inner index scan shows `rows=10` and `0.035` ms, which looks harmless. But it ran 48,000
times: 480,000 rows and about 1,680 ms in total — almost all of the query. The root cause is one
level down: the planner expected 100 open tickets and found 48,000, so it chose a nested loop that
would have been perfect for 100. Stale statistics on `tickets.status` are the likely culprit;
`ANALYZE tickets` would probably produce a hash join.

### Red flags to scan for

| What you see | What it usually means |
|---|---|
| Estimated `rows` off from actual by 10× or more | Stale or insufficient statistics, correlated predicates, or an unsargable expression |
| High `loops` on an inner node | Nested loop over an underestimated outer side |
| `Rows Removed by Filter` much larger than `rows` | Reading many rows to keep few: a missing or unusable index |
| `Sort Method: external merge  Disk: …` | Sort exceeded `work_mem` and spilled to temp files |
| Hash or HashAggregate with `Batches:` greater than 1 | Hash table exceeded memory and spilled |
| Seq Scan on a large table under a selective filter | No suitable index, or the predicate cannot use it |
| `Heap Fetches` high on an Index Only Scan | Visibility map out of date; VACUUM the table |
| Planning Time comparable to Execution Time | Very many joins or partitions; consider prepared statements |

A useful habit: find the node with the largest *exclusive* time (its total time minus its
children's), and separately find the lowest node where estimates go wrong. Errors propagate
upward, so fixing the lowest bad estimate often fixes everything above it.

### EXPLAIN ANALYZE runs the statement

This is the rule that bites people: `EXPLAIN ANALYZE` **really executes** the statement. For a
`SELECT` that means real load on the server. For `INSERT`, `UPDATE` or `DELETE`, it means the
rows really change, and triggers really fire. Wrap data-modifying statements in a transaction and
roll back:

```sql
BEGIN;
EXPLAIN (ANALYZE, BUFFERS)
DELETE FROM sessions WHERE last_seen < now() - interval '30 days';
ROLLBACK;
```

The rollback undoes the delete, but not everything: sequence values consumed by an `INSERT` stay
consumed, and the statement still took its row locks for the duration, blocking other writers
until the rollback. On a busy production primary, run heavy EXPLAIN ANALYZE on a replica or a
staging copy with production-like data instead.

## Other options

EXPLAIN takes a parenthesised option list (the older `EXPLAIN ANALYZE VERBOSE` form without
parentheses works only for those two options):

| Option | Since | What it adds |
|---|---|---|
| `ANALYZE` | — | Executes; adds actual time, rows, loops |
| `VERBOSE` | — | Output column lists, schema-qualified names, per-worker details |
| `COSTS` | — | On by default; `COSTS OFF` hides estimates (handy for comparing plan shapes) |
| `BUFFERS` | 9.0 | Page cache hits, reads, dirtied and written pages, temp I/O per node |
| `SETTINGS` | 12 | Planner-related settings that differ from defaults |
| `WAL` | 13 | Write-Ahead Log records and bytes generated (needs ANALYZE) |
| `TIMING` | — | On with ANALYZE; `TIMING OFF` keeps row counts but skips per-node clocks |
| `SUMMARY` | 10 | Planning/Execution Time lines |
| `FORMAT` | 9.0 | `TEXT` (default), `JSON`, `XML`, `YAML` |
| `GENERIC_PLAN` | 16 | Plan a statement containing `$1` placeholders without values |

PostgreSQL 17 added `SERIALIZE` (measure the cost of converting result rows to wire format,
which plain ANALYZE skips) and `MEMORY` (planner memory use). In PostgreSQL 18, `BUFFERS` is
included automatically whenever `ANALYZE` is used. The details of the most useful options follow.

**`FORMAT JSON`** is meant for tools. Visualisers such as explain.dalibo.com (pev2) and
explain.depesz.com accept text or JSON plans and highlight the slowest nodes; they help with
plans hundreds of lines long. Do not paste plans containing sensitive literals into public sites.

**`GENERIC_PLAN`** answers "what plan will my application's prepared statement get?" An ORM
sends `WHERE customer_id = $1`, not `= 42`, and after a few executions PostgreSQL may switch to a
generic plan that ignores the actual value ([[c7-prepared-statements]]). The planner's choice for
a literal can differ from the one for a placeholder, especially for skewed columns, so test with
real parameter values and with `GENERIC_PLAN` when a query is slow only from the application.

## BUFFERS, WAL, SETTINGS & Timing {#c7-explain-buffers}

`EXPLAIN (ANALYZE)` tells you *how long* each node took. The options in this section tell you
*why*: how much data it touched and where that data came from (`BUFFERS`), how much log it wrote
(`WAL`), what non-default configuration shaped the plan (`SETTINGS`), and how much the
measurement itself distorted the timings (`TIMING`). They are the second layer of plan reading,
and `EXPLAIN (ANALYZE, BUFFERS)` is the standard starting command for a slow-query
investigation.

### BUFFERS: where the pages came from

PostgreSQL reads and writes data in 8 kB pages through its own cache, **shared buffers**. With
`BUFFERS`, each node reports page counts:

```text
Index Scan using orders_customer_id_idx on orders  (actual time=0.03..12.8 rows=2400 loops=1)
  Index Cond: (customer_id = 7)
  Buffers: shared hit=310 read=2105
```

- **`shared hit`** — pages found in shared buffers. Fast, no I/O.
- **`shared read`** — pages not in shared buffers, requested from the operating system. They may
  come from the OS page cache (still fast) or from disk (slow); PostgreSQL cannot tell which
  without timing.
- **`shared dirtied`** — pages this query modified that were clean before (writes, and also
  reads that set hint bits on newly committed rows).
- **`shared written`** — dirty pages this query had to write out itself to free buffer space,
  a sign of cache pressure.
- **`local …`** — the same for temporary tables, which use backend-local buffers.
- **`temp read/written`** — pages of temporary files used by sorts, hashes and materialisations
  that spilled past `work_mem`.

Counts, like times, include children, and for nodes with `loops > 1` they are totals across all
loops (unlike rows and time, which are per-loop averages).

What BUFFERS tells you that timing cannot:

- **Total work, independent of cache state.** `hit + read` is the number of pages the node
  touched. Timing changes with cache warmth; page counts do not. A query touching 2,415 pages to
  return 2,400 rows is reading about one page per row — the rows are scattered, and a cold cache
  will make it slow. Comparing two candidate plans by buffers is fairer than by milliseconds.
- **Cold versus warm cache.** The first run of a query often shows many `read`s; the second shows
  `hit`s and runs much faster. Neither alone is "the" speed. Production sees whatever its cache
  holds, so think about whether the data is usually hot.
- **Spills.** `temp written=6400` on a Sort node is 50 MB of temporary file I/O, the evidence
  that `work_mem` was too small for it ([[c7-query-optimization#c7-work-mem-spill|work_mem
  spills]]).

Since PostgreSQL 13, BUFFERS also reports buffers used during **planning**, which can be large on
first access to many tables or partitions.

With `track_io_timing = on` (off by default because reading the clock can be expensive on some
platforms; check it with the `pg_test_timing` tool), nodes also show `I/O Timings: shared
read=…`, splitting time spent waiting on reads from CPU time. That answers "is this query slow
because of disk?" directly.

### WAL: what a write costs

Every data change in PostgreSQL is first recorded in the **Write-Ahead Log (WAL)**
([[c7-wal]]). `EXPLAIN (ANALYZE, WAL)` (PostgreSQL 13+) reports per node:

```text
Update on accounts  (actual time=85.2..85.2 rows=0 loops=1)
  WAL: records=20012  fpi=1450  bytes=13254880
```

- **`records`** — number of WAL records generated.
- **`fpi`** — **full-page images**: the first time a page is modified after a checkpoint,
  PostgreSQL logs the entire 8 kB page so a crash cannot leave it half-written. Many FPIs make
  WAL volume balloon.
- **`bytes`** — total WAL bytes generated.

WAL volume matters because it drives replication lag, archive storage and backup size. It helps
to compare approaches to a bulk change — for example updating 10 million rows in one statement
versus batches, or the WAL saved when an update touches no indexed column and qualifies as a
**HOT** (heap-only tuple) update that does not write index entries.

### SETTINGS: what shaped the plan

`EXPLAIN (SETTINGS)` (PostgreSQL 12+) appends planner-relevant settings that differ from their
built-in defaults:

```text
Settings: random_page_cost = '1.1', work_mem = '64MB', effective_cache_size = '12GB'
```

This matters when a plan differs between two environments, or when you share a plan with a
colleague: "it uses a bitmap scan on staging but a seq scan in production" is often explained by
a different `random_page_cost`, not by the data. It also catches a session-level `SET` you forgot
about, such as `enable_nestloop = off` left over from an experiment.

### Timing: the observer effect

`EXPLAIN ANALYZE` reads the system clock at least twice for every row passing through every node.
On modern Linux with a fast clock source that costs tens of nanoseconds per call, but for a
query pushing tens of millions of rows through several nodes it adds up, and on systems with a
slow clock it can make EXPLAIN ANALYZE several times slower than the real query. Two practical
consequences:

1. Treat per-node times as relative weights, not exact figures. The **Execution Time** of an
   EXPLAIN ANALYZE run can be noticeably larger than the same query's time when run normally.
2. Use `EXPLAIN (ANALYZE, TIMING OFF, BUFFERS)` when you only need actual row counts and page
   counts. It still reports total Execution Time, without per-node clock overhead.

Also remember what Execution Time excludes: sending rows to the client, the network, and (before
PostgreSQL 17's `SERIALIZE`) converting rows to text. A query that returns 500,000 wide rows can
show 200 ms in EXPLAIN ANALYZE and take 3 seconds in the application, because most of the cost is
transfer. If those numbers disagree, the problem is not the plan.

### Putting it together

A good default investigation command, and a good thing to paste into a ticket:

```sql
EXPLAIN (ANALYZE, BUFFERS, SETTINGS, VERBOSE)
SELECT ...;
```

Add `WAL` for writes (inside `BEGIN … ROLLBACK`), `TIMING OFF` for very large row counts, and
`FORMAT JSON` when feeding a visualiser.

## How it works internally

Plain EXPLAIN runs the parser, rewriter and planner, then prints the plan tree instead of handing
it to the executor. EXPLAIN ANALYZE hands it to the executor with **instrumentation** enabled:
each node is wrapped so that every call for a row records the clock before and after, counts the
rows returned, counts executions (loops), and snapshots buffer and WAL counters. When execution
finishes, the tree is printed with those numbers. The result rows are produced but sent to a
"discard" destination rather than the client, which is why serialisation and network costs are
missing.

In parallel plans, a **Gather** node starts worker processes that each run a copy of the subtree
below it. Their nodes report `loops` equal to the number of processes (workers plus the leader),
with rows and time averaged per process; `VERBOSE` shows each worker's own numbers. Planned versus
launched workers (`Workers Planned: 4  Workers Launched: 2`) reveals when the server ran out of
`max_parallel_workers`.

For capturing plans you cannot reproduce interactively, the **`auto_explain`** extension logs the
plan of any statement slower than `auto_explain.log_min_duration`, optionally with
`log_analyze` and `log_buffers`. Logging actual plans adds instrumentation overhead to every
statement, so production setups usually log estimated plans or sample a fraction of statements
(`auto_explain.sample_rate`).

## Worked example: reading a slow plan end to end

An endpoint lists a customer's recent shipped orders and has degraded to about 900 ms. The query:

```sql
EXPLAIN (ANALYZE, BUFFERS)
SELECT id, total, created_at
FROM orders
WHERE customer_id = 1817 AND status = 'shipped'
ORDER BY created_at DESC
LIMIT 20;
```

```text
Limit  (actual time=905.1..905.1 rows=20 loops=1)
  Buffers: shared hit=1204 read=17120
  ->  Sort  (actual time=905.1..905.1 rows=20 loops=1)
        Sort Key: created_at DESC
        Sort Method: top-N heapsort  Memory: 27kB
        Buffers: shared hit=1204 read=17120
        ->  Seq Scan on orders  (cost=0.00..21353.00 rows=3 width=24) (actual time=0.9..904.6 rows=3100 loops=1)
              Filter: ((customer_id = 1817) AND (status = 'shipped'::text))
              Rows Removed by Filter: 996900
              Buffers: shared hit=1204 read=17120
Planning Time: 0.2 ms
Execution Time: 905.2 ms
```

Estimated costs are trimmed from most lines to keep them readable; the real output prints
them on every node. Step by step:

1. **Where is the time?** The Seq Scan ends at 904.6 ms of 905.2 total. Everything else is noise.
2. **What did it read?** 18,324 pages, 17,120 of them from outside shared buffers: the whole
   table, mostly cold. That is the cost of a full scan.
3. **How selective was it?** 3,100 rows kept, 996,900 removed by the filter. Reading a million
   rows to keep 0.3% of them is the textbook case for an index.
4. **Is the estimate right?** Estimated 3 rows, actual 3,100: off by 1,000×. Customer 1817 may be
   a new large customer that the statistics have not seen; checking `last_autoanalyze` and running
   `ANALYZE orders` would correct the estimate. But even with a perfect estimate there is no index
   to use, so the plan cannot get much better.
5. **Fix.** An index matching the equality columns first and the sort column last serves the
   filter *and* the order, so the planner can read the 20 newest matching rows and stop:

```sql
CREATE INDEX CONCURRENTLY orders_cust_status_created_idx
  ON orders (customer_id, status, created_at DESC);
ANALYZE orders;
```

6. **Verify.** Re-run the same EXPLAIN. Expect an `Index Scan using
   orders_cust_status_created_idx` under the `Limit`, no Sort node, a few dozen buffers, and an
   execution time in single-digit milliseconds or less. Verifying matters: if the new plan still
   sorts or still scans, the index columns or their order are wrong for this query
   ([[c7-composite-indexes]]).

## In real systems

- Teams attach `EXPLAIN (ANALYZE, BUFFERS)` output to performance tickets and pull requests that
  add indexes, as before-and-after evidence.
- ORM users log the actual SQL with real parameter values (or capture it in
  [[c7-query-optimization#c7-pg-stat-statements|pg_stat_statements]]) and run EXPLAIN on that,
  because the ORM's query often differs from what developers imagine.
- `auto_explain` with a threshold such as 500 ms captures plans of intermittent slow queries,
  including ones that are slow only for particular parameter values.
- Production-scale testing happens on a restored snapshot or a replica. EXPLAIN on a laptop
  database with 1,000 rows tells you almost nothing about a 100-million-row table.
- Hypothetical-index extensions such as HypoPG let you ask plain EXPLAIN whether the planner
  *would* use an index before you spend time building it.

## Trade-offs and alternatives

Plain EXPLAIN is free and safe but shows only estimates. EXPLAIN ANALYZE gives the truth at the
cost of running the query (load, side effects, locks) and some timing distortion. BUFFERS and
WAL add negligible overhead and much insight, so there is rarely a reason to omit BUFFERS.

EXPLAIN examines one statement at a time. To decide *which* statements deserve attention, use
aggregate tools: `pg_stat_statements` for totals across all calls, application performance
monitoring (APM) traces for end-to-end latency, and the slow-query log
(`log_min_duration_statement`). The usual workflow combines them: aggregate tools to find the
query, EXPLAIN to understand it.

## Common mistakes

- **Trusting plain EXPLAIN when the question is "why is it slow".** Estimates may be wrong; that
  is often the bug. Use ANALYZE.
- **Running `EXPLAIN ANALYZE DELETE …` on production without a transaction.** The rows are
  deleted. Use `BEGIN; … ROLLBACK;`, and prefer a staging copy.
- **Reading inner-node rows and time without multiplying by `loops`.** A 0.03 ms node with
  `loops=50000` costs 1.5 seconds.
- **Testing with different parameters than production.** A popular value and a rare value can
  get entirely different plans. Use real values, and `GENERIC_PLAN` for prepared statements.
- **Ignoring `Rows Removed by Filter`.** It is the hidden cost of a scan that keeps few rows.
- **Missing spills because BUFFERS was off.** `temp written` and `external merge` are the
  evidence that memory was too small.
- **Judging by one cold or one warm run.** Run twice, and compare page counts rather than only
  milliseconds.

## Interview perspective

**"What's the difference between EXPLAIN and EXPLAIN ANALYZE?"** EXPLAIN shows the estimated plan
without running it; ANALYZE executes the statement and adds actual times, rows and loops per
node. Mention immediately that ANALYZE runs writes for real and that you wrap them in a rolled-back
transaction — interviewers look for that.

**"How do you read a plan to find the problem?"** Read bottom-up; find the node with the most
exclusive time; compare estimated and actual rows, remembering per-loop averages; look for
spills, large `Rows Removed by Filter`, and high loop counts. Follow-up: "Estimates are off by
1000× — now what?" Check when the table was last analyzed, run ANALYZE, consider a higher
statistics target or extended statistics, and check whether the predicate is sargable.

**"What does BUFFERS add?"** Page-level work per node: shared hits (cache), reads (outside shared
buffers), dirtied/written, and temp-file I/O. It separates "slow because cold cache" from "slow
because it touches too much data", and it exposes spills.

## Practice

1. Take any query you use often, run `EXPLAIN (ANALYZE, BUFFERS)` twice, and explain the
   difference in `shared read` between the runs.
2. In the nested-loop plan above, compute the total time and rows of the inner index scan.
3. Write the statements to measure an `UPDATE` of 10,000 rows with WAL statistics without
   keeping the change.
4. A Sort shows `Sort Method: external merge  Disk: 81920kB`. What does it mean, and what two
   different fixes could remove it?
5. The same query runs 40 ms in psql with a literal and 2 s from the application. List three
   things you would check.

```quiz
Q: An inner Index Scan under a Nested Loop shows `actual time=0.004..0.020 rows=3 loops=200000`. Roughly how much time and how many rows does it account for in total?
- [ ] 0.02 ms and 3 rows
- [ ] 0.02 ms and 600,000 rows
- [x] About 4 seconds and about 600,000 rows
- [ ] It cannot be known from EXPLAIN ANALYZE output
> For nodes with loops greater than 1, actual time and rows are per-loop averages. Multiply by loops: 0.020 ms × 200,000 = 4,000 ms, and 3 × 200,000 = 600,000 rows. The tempting first answer reads the averages as totals.
```

```quiz
Q: What is the safe way to see the real plan and timing of a large DELETE on a database you care about?
- [ ] `EXPLAIN DELETE ...` — it shows actual times without running
- [x] `BEGIN; EXPLAIN (ANALYZE, BUFFERS) DELETE ...; ROLLBACK;`, preferably on a staging copy
- [ ] `EXPLAIN (ANALYZE, COSTS OFF) DELETE ...` — COSTS OFF prevents execution
- [ ] `EXPLAIN (ANALYZE, TIMING OFF) DELETE ...` — TIMING OFF prevents execution
> ANALYZE always executes the statement; COSTS and TIMING only change what is printed. Plain EXPLAIN does not run it but gives only estimates. Rolling back undoes the delete, though locks are held until then and sequence values are not returned.
```

```quiz
Q: A Sort node reports `Buffers: temp read=6400 written=6400`. What does that indicate?
- [ ] The sorted table was read from disk instead of cache
- [x] The sort did not fit in work_mem and spilled about 50 MB to temporary files
- [ ] The query wrote 6,400 rows to a temporary table
- [ ] WAL was generated for the sort
> Temp buffers count 8 kB pages of temporary files used by sorts, hashes and materialisations that exceed memory: 6,400 × 8 kB ≈ 50 MB. Reads of table data appear as shared hit/read, not temp. Sorts generate no WAL.
```

## Quick revision {#quick-revision}

- `EXPLAIN` = estimated plan, not executed. `EXPLAIN (ANALYZE)` = executed; adds `actual time=
  first..last` (ms), `rows`, `loops`, Planning Time, Execution Time.
- Read bottom-up; children are indented under `->`. Times and costs include children.
- For `loops > 1`, rows and time are per-loop averages: multiply. Buffers are totals.
- Red flags: rows off 10×+, high inner loops, big `Rows Removed by Filter`, `external merge Disk`,
  `Batches > 1`, seq scan with selective filter, high `Heap Fetches`.
- Writes really happen under ANALYZE: `BEGIN; EXPLAIN ANALYZE …; ROLLBACK;` (locks and sequence
  values are not undone).
- BUFFERS: shared hit (cache), read (outside shared buffers), dirtied, written, temp read/written
  (spills). `track_io_timing` adds I/O time. Default with ANALYZE in PG 18.
- WAL (PG 13): records, fpi (full-page images), bytes. SETTINGS (PG 12): non-default planner
  settings. GENERIC_PLAN (PG 16): plan with `$1`. SERIALIZE, MEMORY (PG 17).
- TIMING OFF removes per-node clock overhead; Execution Time excludes client transfer.
- `auto_explain` logs plans of slow statements automatically.

## Key takeaways {#key-takeaways}

- EXPLAIN shows the planner's intentions; EXPLAIN ANALYZE shows what happened, and the gap between
  them is where most performance bugs live.
- Find the node with the most exclusive time and the lowest node with a bad row estimate; fixing
  the lowest bad estimate often fixes the whole plan.
- Always account for loops: per-loop numbers on inner nodes hide enormous totals.
- EXPLAIN ANALYZE runs the statement, including writes, so use a rolled-back transaction or a
  staging copy.
- BUFFERS turns timing into page counts, revealing cold caches, scattered reads and spills; make
  `EXPLAIN (ANALYZE, BUFFERS)` your default.
- Verify every fix by re-running the same EXPLAIN with the same parameters.
