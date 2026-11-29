---
summary: A common table expression (CTE) names a query with WITH so that the rest of the statement can use it like a table. You will learn to break complex SQL into readable steps, walk trees and graphs with WITH RECURSIVE without looping forever, chain data changes with RETURNING, and control whether PostgreSQL inlines or materializes a CTE.
difficulty: intermediate
minutes: 70
objectives:
  - Rewrite nested subqueries as a chain of named WITH queries and explain the scope of each name
  - Trace the execution of a WITH RECURSIVE query step by step using the working-table model
  - Prevent infinite recursion on cyclic data with a path array or the PostgreSQL 14 CYCLE clause
  - Use data-modifying CTEs with RETURNING and predict what each part of the statement can see
  - Predict whether PostgreSQL 12+ inlines or materializes a CTE and choose MATERIALIZED or NOT MATERIALIZED deliberately
---

## Introduction

Subqueries let one SQL statement compute an intermediate result and use it ([[c7-subqueries]]). Once a report needs three or four such steps, nesting them inside each other produces SQL that has to be read from the inside out, with the same derived table sometimes copied twice. A **common table expression (CTE)** fixes this. You write `WITH name AS (query)` before the main statement, and from then on `name` can be used like a table. Several CTEs can be listed in order, each able to use the ones before it, so the statement reads top to bottom like a series of steps.

CTEs also do two things that plain subqueries cannot. With `WITH RECURSIVE`, a CTE can refer to itself, which lets SQL walk hierarchies of unknown depth — an org chart, a category tree, a graph of routes or dependencies. And in PostgreSQL a CTE can contain an `INSERT`, `UPDATE` or `DELETE` with `RETURNING`, so one statement can delete rows and archive them at the same time.

The last piece is performance. Before PostgreSQL 12, every CTE was computed separately and stored — an "optimization fence" that often made CTE queries slower than the equivalent subquery. Since PostgreSQL 12 the planner inlines simple CTEs, and `MATERIALIZED` / `NOT MATERIALIZED` let you choose. Knowing which applies is part of writing CTEs well. Examples use PostgreSQL 16.

## Before you start

- [[c7-subqueries]] — derived tables and correlated subqueries; a CTE is a named derived table.
- [[c7-joins]] — recursive CTEs extend their result with a join on every step.
- [[c7-union-all]] — a recursive CTE combines its parts with `UNION ALL` or `UNION`.
- [[c7-crud]] — `INSERT`, `UPDATE`, `DELETE` and `RETURNING`, used by data-modifying CTEs.

## The intuition

Think of a CTE as a **named intermediate result in a recipe**. "Make the sauce. Make the pasta. Combine the sauce and the pasta." Each step has a name, and later steps refer to earlier ones by name instead of repeating their instructions. The names exist only while this one recipe is being made; they are not stored in the kitchen afterwards. In SQL terms, a CTE lives for exactly one statement — unlike a view ([[c7-views]]), which is stored in the schema, or a temporary table ([[c7-temporary-unlogged-tables]]), which lasts for the session.

The recipe picture suggests that each step is fully finished before the next begins. That is true for meaning, but not always for execution: since PostgreSQL 12 the planner may merge a step into the main query and never build it on its own. The final section explains when.

## WITH queries {#c7-with}

A **WITH query** (non-recursive CTE) attaches one or more named sub-statements to a main statement. The syntax is:

```sql
WITH name1 AS (query1),
     name2 AS (query2)        -- may refer to name1
main_statement;               -- may refer to name1 and name2
```

The examples use the same tables as [[c7-subqueries]]: customers Asha (1, Pune), Ben (2, Leeds), Chen (3, Pune), Dara (4, no city), and orders 10 (Asha, 120), 11 (Asha, 80), 12 (Ben, 300), 13 (Chen, 40), 14 (guest, 55).

```sql title="schema.sql"
CREATE TABLE customers (id integer PRIMARY KEY, name text NOT NULL, city text);
CREATE TABLE orders (
  id integer PRIMARY KEY,
  customer_id integer REFERENCES customers (id),
  total integer NOT NULL
);
INSERT INTO customers VALUES
  (1, 'Asha', 'Pune'), (2, 'Ben', 'Leeds'), (3, 'Chen', 'Pune'), (4, 'Dara', NULL);
INSERT INTO orders VALUES
  (10, 1, 120), (11, 1, 80), (12, 2, 300), (13, 3, 40), (14, NULL, 55);
```

### From nested to named

"Customers whose total spend is above the average customer spend." As nested subqueries:

```sql
SELECT c.name, s.spend
FROM customers c
JOIN (SELECT customer_id, sum(total) AS spend FROM orders
      WHERE customer_id IS NOT NULL GROUP BY customer_id) s
  ON s.customer_id = c.id
WHERE s.spend > (SELECT avg(spend) FROM
                  (SELECT sum(total) AS spend FROM orders
                   WHERE customer_id IS NOT NULL GROUP BY customer_id) x)
ORDER BY c.id;
```

The per-customer spend is written twice, and you have to read from the middle outward. With CTEs:

```sql
WITH customer_spend AS (
  SELECT customer_id, sum(total) AS spend
  FROM orders
  WHERE customer_id IS NOT NULL      -- guest orders belong to no customer
  GROUP BY customer_id
),
average_spend AS (
  SELECT avg(spend) AS value FROM customer_spend
)
SELECT c.name, s.spend
FROM customer_spend s
JOIN customers c ON c.id = s.customer_id
CROSS JOIN average_spend a
WHERE s.spend > a.value
ORDER BY c.id;
```

```output
 name | spend
------+-------
 Asha |   200
 Ben  |   300
(2 rows)
```

Spends are Asha 200, Ben 300, Chen 40; the average is 180. Each step now has a name that says what it means, `customer_spend` is defined once and used twice, and the main query reads like the English question. Name CTEs by business meaning (`customer_spend`, `active_users`), never `step1`, `t2`.

### Scope rules

- A CTE is visible to the CTEs **after** it in the list and to the main statement. It is not visible to CTEs before it (without `RECURSIVE`), and it is not visible to any other statement.
- A CTE name **shadows** a real table of the same name within the statement. Naming a CTE `orders` hides the `orders` table — legal, and confusing.
- You can list column names after the CTE name: `WITH spend(customer_id, amount) AS (...)`. This renames the output columns and is required when a column would otherwise have no name.
- `WITH` can be attached to `SELECT`, `INSERT`, `UPDATE`, `DELETE` and `MERGE`, and can also appear inside a subquery.

### Data-modifying CTEs

In PostgreSQL the sub-statements in `WITH` can themselves be `INSERT`, `UPDATE` or `DELETE`, usually with `RETURNING` to pass the affected rows onward. Archiving and deleting old sessions in one atomic statement:

```sql
WITH expired AS (
  DELETE FROM sessions
  WHERE expires_at < now()
  RETURNING id, user_id
)
INSERT INTO session_audit (session_id, user_id, action)
SELECT id, user_id, 'expired' FROM expired;
```

The rows deleted are exactly the rows audited — no gap in which another transaction could add or delete a session between two separate statements. The rules that make this predictable are worth learning precisely:

1. Each data-modifying sub-statement runs **exactly once**, to completion, whether or not the main query reads its output.
2. All sub-statements and the main statement run against the **same snapshot**. They cannot see each other's changes to the tables; the only way to pass changed data along is `RETURNING`.
3. Because of rule 2, the order in which the sub-statements run is unpredictable, and two sub-statements must not modify the same row (the result would be undefined).

So `WITH d AS (DELETE FROM orders WHERE id = 10 RETURNING *) SELECT count(*) FROM orders;` still counts order 10: the main `SELECT` sees the snapshot from before the delete. The [[c7-crud]] lesson shows more examples.

## WITH RECURSIVE {#c7-recursive-cte}

A **recursive CTE** is a CTE that refers to itself, introduced with `WITH RECURSIVE`. It is how SQL answers questions whose depth is not known in advance: everyone below a manager however many levels down, every subcategory of a category, every city reachable from a start city. A fixed number of self-joins ([[c7-self-join]]) can only go a fixed number of levels; recursion goes until there is nothing left to find.

### The structure

```sql
WITH RECURSIVE name AS (
  anchor_query          -- non-recursive: the starting rows
  UNION ALL
  recursive_query       -- refers to name once: rows derived from the previous step
)
SELECT ... FROM name;
```

The smallest example counts from 1 to 5:

```sql
WITH RECURSIVE n(i) AS (
  SELECT 1
  UNION ALL
  SELECT i + 1 FROM n WHERE i < 5
)
SELECT i FROM n;
```

```output
 i
---
 1
 2
 3
 4
 5
(5 rows)
```

### How it really runs: the working table

"Refers to itself" sounds like a function calling itself, but the execution is a loop, and seeing the loop is what makes recursive CTEs easy to reason about. PostgreSQL keeps a **working table** holding only the rows produced by the previous step:

1. Run the anchor. Put its rows in the result and in the working table.
2. Run the recursive query, where the self-reference `n` means *only the working table* — not the whole result so far.
3. If it produced no rows, stop. Otherwise, add them to the result, make them the new working table, and go back to step 2.

| Iteration | Working table (`n`) | Recursive query produces |
|---|---|---|
| anchor | — | `1` |
| 1 | `1` | `2` |
| 2 | `2` | `3` |
| 3 | `3` | `4` |
| 4 | `4` | `5` |
| 5 | `5` | nothing (`5 < 5` is false): stop |

Termination therefore depends on one thing: eventually a step must produce **no new rows**. Here the `WHERE i < 5` ensures it. Remove it and the query never ends.

### Walking a hierarchy

An org chart stored as an adjacency list — each employee points at their manager:

```sql
CREATE TABLE employees (id integer PRIMARY KEY, name text, manager_id integer);
INSERT INTO employees VALUES
  (1, 'Mira', NULL), (2, 'Omar', 1), (3, 'Lena', 1),
  (4, 'Kofi', 2), (5, 'Ines', 2), (6, 'Ravi', 4);
```

Everyone in Omar's part of the organisation, with their depth below him:

```sql
WITH RECURSIVE team AS (
  SELECT id, name, manager_id, 0 AS depth
  FROM employees
  WHERE id = 2                                  -- anchor: Omar
  UNION ALL
  SELECT e.id, e.name, e.manager_id, t.depth + 1
  FROM employees e
  JOIN team t ON e.manager_id = t.id            -- people whose manager was found last step
)
SELECT id, name, depth FROM team ORDER BY depth, id;
```

```output
 id | name | depth
----+------+-------
  2 | Omar |     0
  4 | Kofi |     1
  5 | Ines |     1
  6 | Ravi |     2
(4 rows)
```

Iteration 1 finds Omar's reports (Kofi, Ines); iteration 2 finds their reports (Ravi); iteration 3 finds nobody reporting to Ravi and stops. The `depth` column is carried and incremented on each step — the standard way to know how far you are from the anchor, and to cap depth with `WHERE t.depth < 10`.

Walking **upward** — Ravi's chain of managers — swaps the join direction to `JOIN chain c ON e.id = c.manager_id`, giving Ravi, Kofi, Omar, Mira. Carry a depth column and `ORDER BY` it: a CTE's output, like any query result, has no guaranteed order without `ORDER BY`.

### Rules for the recursive part

PostgreSQL enforces several restrictions, all of which follow from the working-table model:

- The recursive reference may appear **only once** in the recursive query, and not inside a subquery that would need the whole result.
- The recursive query cannot use aggregates, `GROUP BY`, window functions over the self-reference, `ORDER BY ... LIMIT` or `DISTINCT`, because each iteration sees only one step's rows.
- The self-reference cannot be on the nullable side of an outer join.
- Column types of the anchor fix the types of the CTE. A text anchor `'A'` grows by concatenation fine, but a `varchar(5)` anchor would reject longer values; cast the anchor (`'A'::text`) when values grow.

Each iteration's join should be indexed: here `employees (manager_id)`. A tree with a million nodes executes the recursive query once per level, each time joining the new frontier.

### UNION vs UNION ALL

With `UNION ALL`, every row produced is kept. With `UNION`, rows that duplicate any row already in the result are discarded before they enter the working table. The next section shows why that matters for cyclic data, and why it is not a complete answer.

## Recursive CTE cycle handling {#c7-recursive-cycle}

A **cycle** is a path in the data that leads back to where it started. Trees have no cycles, but many real structures do: flight routes, social graphs, service dependencies, and also hierarchies corrupted by a bad update (an employee made their own manager's manager). A recursive CTE following such data keeps finding "new" rows forever — the working table never empties — and the query runs until it fills the disk with temporary data or someone cancels it.

Example routes, where A → B → C → A is a cycle and C → D exits it:

```sql
CREATE TABLE routes (src text, dst text);
INSERT INTO routes VALUES ('A','B'), ('B','C'), ('C','A'), ('C','D');
```

A naive "all places reachable from A" with `UNION ALL` never ends: it finds A, B, C, A, B, C, ... forever.

### Defence 1: UNION, when rows really repeat

```sql
WITH RECURSIVE reach(node) AS (
  SELECT 'A'::text
  UNION
  SELECT r.dst FROM routes r JOIN reach ON r.src = reach.node
)
SELECT node FROM reach ORDER BY node;
```

```output
 node
------
 A
 B
 C
 D
(4 rows)
```

When the recursion returns to A, the row `('A')` is already in the result, so `UNION` discards it, the working table empties, and the query stops. This works only because the row is *exactly* the same as before. Add a `depth` or `path` column — which you usually want — and every revisit is a different row, so `UNION` no longer protects you.

### Defence 2: carry the path and refuse to revisit

The general technique is to carry the list of nodes visited so far in an array and stop extending a path when the next node is already in it:

```sql
WITH RECURSIVE paths(node, path) AS (
  SELECT 'A'::text, ARRAY['A'::text]
  UNION ALL
  SELECT r.dst, p.path || r.dst
  FROM routes r
  JOIN paths p ON r.src = p.node
  WHERE r.dst <> ALL (p.path)          -- not already on this path
)
SELECT node, path FROM paths ORDER BY cardinality(path), node;
```

```output
 node |   path
------+-----------
 A    | {A}
 B    | {A,B}
 C    | {A,B,C}
 D    | {A,B,C,D}
(4 rows)
```

At C, the route to A is rejected because A is in `{A,B,C}`, and the route to D is accepted. `<> ALL` is the `ALL` comparison from [[c7-multirow-subquery]]; with an array it means "different from every element". Checking membership is linear in the path length, which is fine for paths of tens of nodes. On graphs with many routes between the same nodes, path-tracking still enumerates every simple path, which can be exponential; add a depth limit as well (`WHERE cardinality(p.path) < 8`).

### Defence 3: the CYCLE clause (PostgreSQL 14+)

PostgreSQL 14 added the SQL-standard `CYCLE` clause, which does the path bookkeeping for you:

```sql
WITH RECURSIVE reach(node) AS (
  SELECT 'A'::text
  UNION ALL
  SELECT r.dst FROM routes r JOIN reach ON r.src = reach.node
) CYCLE node SET is_cycle USING path
SELECT node, is_cycle FROM reach ORDER BY node, is_cycle;
```

```output
 node | is_cycle
------+----------
 A    | f
 A    | t
 B    | f
 C    | f
 D    | f
(5 rows)
```

`CYCLE node` names the column(s) that identify a node. PostgreSQL adds a hidden-by-default path column (`path`, an array of the node values) and a boolean `is_cycle`. When a row would revisit a node already on its path, it is emitted once with `is_cycle = true` and not extended further. That is why A appears twice: once as the start, once as the detected cycle. Filter `WHERE NOT is_cycle` to drop those rows, or keep them to report the cycles — useful for finding corrupt hierarchies.

The companion `SEARCH` clause (also 14+) adds an ordering column: `SEARCH DEPTH FIRST BY node SET ord` or `SEARCH BREADTH FIRST BY node SET ord`, then `ORDER BY ord` to list results in that traversal order.

This lesson's PostgreSQL-only syntax (arrays, `CYCLE`) was checked against the PostgreSQL 16 documentation; the outputs shown follow from those rules, and the path logic was confirmed with an equivalent string-based query in SQLite, not on a PostgreSQL server.

> [!WARNING] Statement timeout as a last line of defence
> Set `statement_timeout` for application roles. A recursive CTE with a missing cycle guard otherwise runs until it exhausts temporary disk space.

## CTE inlining and MATERIALIZED {#c7-cte-materialization}

**Materializing** a CTE means computing its full result once and storing it in memory (spilling to disk if large), then reading that stored copy wherever the CTE is referenced. **Inlining** means substituting the CTE's query into the main query as if it were a subquery, so the planner can optimize the whole thing together — for example, pushing a `WHERE` condition from the main query down into the CTE so an index can be used.

### The history matters

Until PostgreSQL 11, every CTE was materialized. A query like

```sql
WITH recent AS (SELECT * FROM orders)
SELECT * FROM recent WHERE id = 12;
```

scanned and stored all of `orders`, then filtered the copy; the index on `orders.id` could not be used. This made CTEs an **optimization fence**, and some people deliberately used them as one. Much advice online still says "CTEs are slow in PostgreSQL" because of this.

Since PostgreSQL 12 the default is:

| CTE | Default behaviour |
|---|---|
| Non-recursive, no side effects, referenced **once** | Inlined |
| Referenced **two or more** times | Materialized (computed once, read twice) |
| Recursive (`WITH RECURSIVE` self-reference) | Always materialized |
| Data-modifying (`INSERT`/`UPDATE`/`DELETE`) | Always executed once, materialized |
| Contains volatile functions (`random()`, `nextval()`) | Not inlined |

So in PostgreSQL 12+, the query above becomes `SELECT * FROM orders WHERE id = 12` and uses the primary-key index.

### Overriding the default

```sql
WITH recent AS MATERIALIZED (SELECT ...)       -- force compute-once
WITH recent AS NOT MATERIALIZED (SELECT ...)   -- force inlining
```

Use `MATERIALIZED` when a CTE is expensive and inlining would make the planner evaluate it many times, or when you want a fixed result (for example, to keep a costly function call from being pushed into a join and run per row). Use `NOT MATERIALIZED` when a CTE is referenced twice but each reference is filtered differently: inlining each copy lets each one use an index, which can beat building one large intermediate result. `NOT MATERIALIZED` is ignored where inlining is impossible (recursive or data-modifying CTEs).

### Seeing which you got

In `EXPLAIN` ([[c7-explain]]), a materialized CTE appears as a `CTE name` sub-plan, with `CTE Scan on name` nodes reading it. An inlined CTE leaves no trace: its tables appear directly in the plan, as if you had written a subquery. A materialized CTE has no indexes and no statistics beyond a row estimate, so a big materialized CTE joined to other tables can lead to poor join choices — another reason the PostgreSQL 12 change was welcome. Plans were not run for this lesson; check them on your own data.

> [!NOTE] Other databases
> Inlining rules differ by product and version. SQL Server and Oracle generally inline CTEs; MySQL 8.0 may merge or materialize them. Do not carry PostgreSQL 11 folklore to them, or to PostgreSQL 12+.

## How it works internally

The parser turns each CTE into a named sub-query attached to the statement. The planner then decides, per CTE, using the rules above: inline it into the main query's tree (after which it is optimized exactly like a subquery, including pushdown and join reordering), or plan it as a separate sub-plan whose output is stored in a tuple store and read by `CTE Scan` nodes. A recursive CTE becomes a `Recursive Union` node with a `WorkTable Scan` inside it — the working table from the model above. Everything runs within the statement's single snapshot ([[c7-mvcc]]).

```mermaid title="Planner decision for one CTE in PostgreSQL 12+"
flowchart TB
  C["CTE"] --> R{"Recursive or data-modifying?"}
  R -->|yes| M["Materialize"]
  R -->|no| H{"MATERIALIZED / NOT MATERIALIZED given?"}
  H -->|MATERIALIZED| M
  H -->|"NOT MATERIALIZED"| I["Inline"]
  H -->|neither| N{"Referenced once and no volatile functions?"}
  N -->|yes| I
  N -->|no| M
```

## In real systems

- **Reporting and analytics** queries are often a chain of CTEs: filter the population, aggregate, rank, then join labels.
- **Category trees, comment threads, org charts and bill-of-materials** use recursive CTEs over adjacency lists. Alternatives — `ltree` paths, nested sets, closure tables — trade write complexity for faster reads.
- **Dependency and permission graphs** (role inherits role) use recursion with `CYCLE` or path guards, since an admin can create a loop.
- **Batch cleanup**: `WITH moved AS (DELETE ... RETURNING *) INSERT INTO archive SELECT * FROM moved` moves data atomically. Combine with `LIMIT` inside a subquery to move in batches.
- **ORMs**: Hibernate 6 supports CTEs in HQL; many teams write recursive queries as native SQL in a Spring Data `@Query(nativeQuery = true)`.

## Trade-offs and alternatives

A CTE improves readability and avoids repeating a subquery; it does not by itself make a query faster. Compared with a derived table, it is equivalent in meaning and, in PostgreSQL 12+, usually in plan. Compared with a **view**, it is not stored and not reusable across statements. Compared with a **temporary table**, it cannot be indexed or analysed and disappears after one statement; when an intermediate result is large and used by several statements, a temp table with an index and `ANALYZE` can be much faster. For per-row aggregates next to detail rows, a window function ([[c7-window-functions]]) is often simpler than a CTE plus join.

## Common mistakes

- **Recursive CTE without a termination condition.** The working table never empties. Add a `WHERE` that eventually stops, a depth cap, and `statement_timeout`.
- **Relying on `UNION` to stop cycles while carrying a depth or path column.** Rows are no longer identical, so `UNION` removes nothing. Use a path array or `CYCLE`.
- **Expecting CTE output in insertion or traversal order.** Without `ORDER BY` there is no guaranteed order. Carry `depth` or use `SEARCH`.
- **Assuming a CTE is always a fence (or never is).** It depends on version and references. Check `EXPLAIN`, and state your intent with `MATERIALIZED` / `NOT MATERIALIZED`.
- **Expecting the main query to see a data-modifying CTE's changes.** It sees the old snapshot; use the `RETURNING` output instead.
- **Anchor type too narrow.** `varchar(10)` or `integer` anchors reject values that grow beyond them in later iterations; cast the anchor.

## Interview perspective

**"What is a CTE and why use one?"** A named sub-query scoped to one statement. It improves readability, allows reuse within the statement, enables recursion, and in PostgreSQL enables DML pipelines with `RETURNING`.

**"Write a recursive query for all reports of a manager."** Anchor selects the manager, `UNION ALL`, recursive part joins `employees.manager_id` to the CTE's `id`, with a depth column. Strong answers explain the working-table loop, mention an index on `manager_id`, and bring up cycles unprompted.

**"How do you prevent infinite recursion?"** Path array with `<> ALL`, the `CYCLE` clause in PostgreSQL 14+, a depth limit, and `statement_timeout` as a safety net. Explain why `UNION` alone is insufficient.

**"Are CTEs slower than subqueries in PostgreSQL?"** Not since 12 for single-reference CTEs, which are inlined. Multi-reference, recursive and data-modifying CTEs are materialized. `MATERIALIZED` / `NOT MATERIALIZED` override the default.

**"CTE vs temp table?"** CTE: one statement, no indexes or statistics. Temp table: session scope, indexable, `ANALYZE`-able, costs a write.

## Practice

1. Rewrite the subquery lesson's derived-table query (customer order count and spend) as a CTE, then add a second CTE that keeps only customers in Pune.
2. Using `employees`, list Ravi's management chain with each manager's distance from Ravi, ordered nearest first.
3. Add the route `('D','B')` and predict the output of the path-array and `CYCLE` queries before reasoning through them.
4. Write a statement that deletes orders under 50 and returns the number deleted per customer, using one data-modifying CTE.

```quiz
Q: In a recursive CTE, what does the self-reference inside the recursive query read on each iteration?
- [ ] The entire result accumulated so far
- [x] Only the rows produced by the previous iteration (the working table)
- [ ] Only the anchor rows
- [ ] The underlying table the CTE was built from
> PostgreSQL evaluates recursion as a loop over a working table that holds the last step's new rows. That is why aggregates over the self-reference are not allowed and why recursion stops as soon as an iteration produces no rows. Reading the whole result each time would re-derive old rows forever.
```

```quiz
Q: A recursive CTE over a graph with cycles uses UNION (not UNION ALL) and also carries a `depth` column. What happens?
- [ ] UNION removes revisited nodes, so it terminates
- [x] It may never terminate, because rows with different depths are not duplicates
- [ ] PostgreSQL rejects UNION in recursive CTEs
- [ ] The CYCLE clause is applied automatically
> UNION removes only rows identical in every column. A revisited node with a larger depth is a new row, so the working table never empties. Use a path array with `<> ALL`, the `CYCLE` clause (PostgreSQL 14+), or a depth cap.
```

```quiz
Q: In PostgreSQL 16, `WITH r AS (SELECT * FROM orders) SELECT * FROM r WHERE id = 12` — what does the planner do by default?
- [ ] Materializes all orders, then filters the copy
- [x] Inlines the CTE so the filter can use the index on `orders.id`
- [ ] Rejects the query because the CTE is unnecessary
- [ ] Materializes it because CTEs are always optimization fences
> Since PostgreSQL 12, a side-effect-free, non-recursive CTE referenced once is inlined. Materializing every CTE was the behaviour up to PostgreSQL 11 and is still what `AS MATERIALIZED` requests.
```

```quiz
Q: `WITH d AS (DELETE FROM orders WHERE id = 10 RETURNING *) SELECT count(*) FROM orders;` runs on a table of 5 orders. What does it return?
- [ ] 4, because the delete runs first
- [x] 5, because the main query sees the snapshot taken before the delete
- [ ] An error, because DELETE cannot appear in WITH
- [ ] 0, because the CTE is never referenced
> All parts of the statement share one snapshot, so the main SELECT does not see the deletion; only `RETURNING` passes changed rows along. The delete still runs exactly once even though `d` is not referenced, and the row is gone after the statement.
```

## Quick revision {#quick-revision}

- `WITH a AS (...), b AS (... FROM a) SELECT ... FROM b` — named steps, scoped to one statement; later CTEs see earlier ones.
- CTE vs view (stored) vs temp table (session, indexable).
- Data-modifying CTEs: run once, same snapshot, pass rows via `RETURNING`; don't modify the same row twice.
- `WITH RECURSIVE`: anchor `UNION ALL` recursive part; self-reference = working table (last step only); stops when a step adds no rows.
- Carry `depth`; index the join column; no aggregates/`LIMIT`/`DISTINCT` on the self-reference; cast anchor types.
- Cycles: `UNION` works only if rows repeat exactly; path array + `<> ALL`; `CYCLE col SET is_cycle USING path` (PG 14+); `SEARCH DEPTH|BREADTH FIRST` for order; depth cap + `statement_timeout`.
- PG ≤ 11: every CTE materialized (fence). PG 12+: single-reference, side-effect-free → inlined; multi-reference, recursive, DML, volatile → materialized.
- `AS MATERIALIZED` / `AS NOT MATERIALIZED` override; `CTE Scan` in EXPLAIN = materialized.

## Key takeaways {#key-takeaways}

- A CTE is a named sub-query for one statement; use it to make multi-step SQL read top to bottom.
- Recursive CTEs are loops over a working table; reason about termination as "a step eventually adds no rows".
- Any recursion over data that might contain cycles needs a path guard or `CYCLE`, not just `UNION`.
- Data-modifying CTEs give atomic multi-step changes, but every part sees the same pre-statement snapshot.
- In PostgreSQL 12+, CTEs are inlined or materialized by clear rules; check `EXPLAIN` and use the hints to state intent.
