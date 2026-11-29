---
summary: A subquery is a SELECT placed inside another statement so the outer query can use its answer as a value, a list, a table or a yes/no test. You will learn every shape of subquery in PostgreSQL, how the planner really executes them, the NULL trap in NOT IN, and how to choose between a subquery and a join.
difficulty: intermediate
minutes: 70
objectives:
  - Classify a subquery as scalar, multi-row, table or EXISTS and predict what it returns, including for zero rows
  - Explain the difference between an uncorrelated and a correlated subquery and estimate the cost of each
  - Use EXISTS and NOT EXISTS as semi-joins and anti-joins, and explain why NOT IN breaks when the subquery yields NULL
  - Compare IN, ANY, ALL and EXISTS on the same question and predict their results on edge cases
  - Choose between a subquery and a join based on duplicates, needed columns and the plan PostgreSQL builds
---

## Introduction

Some questions about data need an answer to a smaller question first. "Which orders are bigger than the average order?" needs the average before any order can be compared. "Which customers have never ordered?" needs, for each customer, a check against the orders table. You could run two queries from application code — fetch the average, then send it back in a second query — but that costs an extra round trip, and the two queries might see different data if someone writes in between.

A **subquery** solves this inside one statement. It is a complete `SELECT` written in parentheses inside another statement: in the `WHERE` clause, in the `FROM` clause, in the select list, or inside `INSERT`, `UPDATE` and `DELETE`. The inner query produces something — one value, a column of values, a whole table, or simply "at least one row exists" — and the outer query uses it.

Subqueries are everywhere in real backends: "products never ordered", "users with an unpaid invoice", "delete sessions belonging to banned accounts", "show each customer with their order count". Knowing them well also means knowing their two famous traps — the correlated subquery that silently runs once per row, and `NOT IN` returning nothing because of a single `NULL` — and knowing that PostgreSQL often does not run a subquery the way it is written at all.

All examples use PostgreSQL 16. The core forms are standard SQL and behave the same in other databases; PostgreSQL-specific details are labelled.

## Before you start

- [[c7-crud]] — `SELECT` with `WHERE`, `ORDER BY` and the basic statement shapes.
- [[c7-aggregations]] — `COUNT`, `SUM`, `AVG` and `GROUP BY`, because many subqueries compute an aggregate.
- [[c7-null-three-valued-logic]] — why a comparison with `NULL` is `UNKNOWN`, not false. The `NOT IN` trap depends on it.
- [[c7-joins]] — inner and left joins. The last section compares subqueries to joins.

## The example schema

Every example uses these two tables. Note the deliberate oddities: customer Dara has no city and no orders, and order 14 has no customer (a guest checkout), so its `customer_id` is `NULL`.

```sql title="schema.sql"
CREATE TABLE customers (
  id   integer PRIMARY KEY,
  name text NOT NULL,
  city text
);

CREATE TABLE orders (
  id          integer PRIMARY KEY,
  customer_id integer REFERENCES customers (id),  -- NULL = guest checkout
  total       integer NOT NULL
);

INSERT INTO customers VALUES
  (1, 'Asha', 'Pune'), (2, 'Ben', 'Leeds'), (3, 'Chen', 'Pune'), (4, 'Dara', NULL);

INSERT INTO orders VALUES
  (10, 1, 120), (11, 1, 80), (12, 2, 300), (13, 3, 40), (14, NULL, 55);
```

The five order totals add up to 595, so the average order is 119.

## The intuition

Read a subquery as a **placeholder with a question inside it**. When you write

```sql
SELECT id, total FROM orders WHERE total > (SELECT avg(total) FROM orders);
```

you can mentally replace the parenthesised part with its answer, `119`, and the outer query becomes ordinary: `WHERE total > 119`. The shape of the answer decides where the placeholder can go. A single value fits anywhere a single value fits — after `>`, in the select list, in arithmetic. A list of values fits after `IN`. A whole table fits in `FROM`. A yes/no fits after `EXISTS`.

The substitution picture is a good mental model for *meaning*, and it stops being accurate for *execution* in two ways. First, some subqueries mention a column of the outer query (`WHERE o.customer_id = c.id`), so there is no single answer to substitute — there is a different answer for every outer row. Those are **correlated** subqueries. Second, PostgreSQL's planner is free to rewrite a subquery into a join, run it once and cache it, or run it repeatedly, whichever it estimates is cheapest. The result is always the one the substitution model predicts; the work done can be very different.

```mermaid title="Where a subquery can appear and what it must return"
flowchart LR
  S["Subquery result"] --> V["One value: scalar"]
  S --> L["One column, many rows"]
  S --> T["Rows and columns: table"]
  S --> E["Any rows at all?"]
  V --> V1["WHERE x > (...), select list, SET col = (...)"]
  L --> L1["IN, NOT IN, = ANY, > ALL"]
  T --> T1["FROM (...) AS t, JOIN LATERAL"]
  E --> E1["EXISTS, NOT EXISTS"]
```

## Scalar subqueries {#c7-scalar-subquery}

A **scalar subquery** is a subquery that returns exactly one column and at most one row, and is used as a single value. It can go anywhere an expression can go: a `WHERE` comparison, the select list, a `SET` clause of an `UPDATE`, a `CASE` branch, even a `DEFAULT` for an `INSERT ... SELECT`.

The classic use is comparing against an aggregate:

```sql
SELECT id, total
FROM orders
WHERE total > (SELECT avg(total) FROM orders)
ORDER BY id;
```

```output
 id | total
----+-------
 10 |   120
 12 |   300
(2 rows)
```

The inner query computes 119 once; the outer query keeps the orders above it. You cannot write this with a plain `WHERE total > avg(total)`, because aggregates are not allowed in `WHERE` — `WHERE` filters individual rows before any grouping happens ([[c7-group-by]]). The subquery gives the aggregate its own, separate query.

### The rules: one column, zero or one row

The "scalar" contract has three cases, and PostgreSQL treats each one differently:

| Inner query returns | Value used by the outer query |
|---|---|
| Exactly one row | That row's single column |
| Zero rows | `NULL` |
| Two or more rows | Runtime error: `more than one row returned by a subquery used as an expression` |

Returning more than one *column* is rejected when the statement is parsed (`subquery must return only one column`). The other two cases depend on the data, which is what makes them dangerous. A query can work for months and start failing the day a second matching row appears. The zero-row case is quieter: the value becomes `NULL`, and any comparison with `NULL` is `UNKNOWN`, so a `WHERE x > (empty subquery)` filters out every row without an error.

Here is the zero-row case in the select list. Only Ben has an order over 200:

```sql
SELECT c.name,
       (SELECT o.total FROM orders o
        WHERE o.customer_id = c.id AND o.total > 200) AS big_order
FROM customers c
ORDER BY c.id;
```

```output
 name | big_order
------+-----------
 Asha |
 Ben  |       300
 Chen |
 Dara |
(4 rows)
```

If you lowered the threshold to 50, Asha would have two matching orders (120 and 80) and the whole statement would fail with the "more than one row" error. When a subquery could legitimately match several rows, make the single-row choice explicit — wrap it in an aggregate (`max(o.total)`) or add `ORDER BY ... LIMIT 1` — rather than relying on today's data.

### Scalar subqueries that mention the outer row

The `big_order` subquery above refers to `c.id`, a column of the outer query. That makes it a correlated scalar subquery: there is a different answer per customer. A very common example is a count per row:

```sql
SELECT c.name,
       (SELECT count(*) FROM orders o WHERE o.customer_id = c.id) AS order_count
FROM customers c
ORDER BY c.id;
```

```output
 name | order_count
------+-------------
 Asha |           2
 Ben  |           1
 Chen |           1
 Dara |           0
(4 rows)
```

`count(*)` over zero rows is `0`, not `NULL`, because an aggregate without `GROUP BY` always returns exactly one row. That is why Dara shows `0`. If you used `sum(o.total)` instead, Dara would get `NULL`, and you would write `coalesce(sum(o.total), 0)` ([[c7-coalesce-nullif]]). The cost of this pattern is discussed under correlated subqueries below.

### How PostgreSQL runs a scalar subquery

In an `EXPLAIN` plan ([[c7-explain]]) an uncorrelated scalar subquery appears as an **InitPlan**: a sub-plan that runs once, at most, before its value is first needed, and whose result is reused for every outer row. So `WHERE total > (SELECT avg(total) FROM orders)` scans `orders` twice in total — once for the average, once for the filter — not once per row. A correlated scalar subquery appears instead as a **SubPlan**, which is re-executed for each outer row with that row's values plugged in. Telling these two apart in a plan is the single most useful skill for judging whether a subquery is cheap.

Scalar subqueries also work in data-changing statements. This sets every order's total to at least the cheapest order's total, computing the minimum once:

```sql
UPDATE orders SET total = greatest(total, (SELECT min(total) FROM orders));
```

## Multi-row subqueries {#c7-multirow-subquery}

A **multi-row subquery** returns one column with any number of rows, and the outer query tests a value against that whole list. The operators that accept a list are `IN`, `NOT IN`, and comparisons combined with `ANY` (also spelled `SOME`) or `ALL`.

### IN: is the value in the list?

```sql
SELECT name
FROM customers
WHERE id IN (SELECT customer_id FROM orders WHERE total >= 100)
ORDER BY id;
```

```output
 name
------
 Asha
 Ben
(2 rows)
```

The inner query returns customer ids `1` and `2` (orders 10 and 12). The outer query keeps customers whose `id` is in that list. Note that each customer appears once even if the list contained their id several times: `IN` asks a yes/no question per outer row, so duplicates in the list never duplicate output rows. This is the key difference from a join, covered in [[c7-subquery-vs-join|the last section]].

`x IN (subquery)` is defined as "`x = v` is true for at least one `v` in the result". That definition matters when `NULL` is involved:

- If some `v` equals `x`, the result is true.
- If no `v` equals `x` but the list contains a `NULL`, the result is `UNKNOWN` (because `x = NULL` might have been true).
- If no `v` equals `x` and there are no `NULL`s, the result is false.

For `IN` inside a `WHERE`, `UNKNOWN` and false both drop the row, so the `NULL` case rarely surprises anyone. For `NOT IN` it is a disaster.

### The NOT IN trap

"Which customers have never placed an order?" The obvious query:

```sql
SELECT name
FROM customers
WHERE id NOT IN (SELECT customer_id FROM orders);
```

```output
 name
------
(0 rows)
```

Dara has no orders, yet nothing comes back. The subquery returns `1, 1, 2, 3, NULL` — the `NULL` from guest order 14. `NOT IN` means "`x <> v` for every `v`". For Dara that is `4 <> 1 AND 4 <> 1 AND 4 <> 2 AND 4 <> 3 AND 4 <> NULL`, which is `true AND ... AND UNKNOWN`, which is `UNKNOWN`. `WHERE` keeps only true, so Dara is dropped — and so is every other customer, for the same reason. One `NULL` in the list makes `NOT IN` return no rows at all.

There are two fixes. Filtering the `NULL`s out (`WHERE customer_id IS NOT NULL` inside the subquery) works, but you have to remember it every time and keep remembering it when someone later makes a column nullable. The robust fix is `NOT EXISTS`, which does not have the problem at all; it is taught in [[c7-semi-anti-join|EXISTS as semi/anti join]]. The topic [[c7-in-not-in]] covers `IN` lists in general.

> [!WARNING] NOT IN with a nullable column
> `WHERE x NOT IN (SELECT col ...)` returns zero rows as soon as `col` produces a single `NULL`. Unless the column is declared `NOT NULL`, write `NOT EXISTS` instead.

### ANY and ALL

`ANY` and `ALL` generalise `IN` to any comparison operator.

- `x op ANY (subquery)` is true if `x op v` is true for **at least one** `v`.
- `x op ALL (subquery)` is true if `x op v` is true for **every** `v`.

So `= ANY` is exactly `IN`, and `<> ALL` is exactly `NOT IN` (with the same `NULL` trap). The other operators give useful shortcuts. "Orders bigger than every order Asha placed":

```sql
SELECT id, total
FROM orders
WHERE total > ALL (SELECT total FROM orders WHERE customer_id = 1)
ORDER BY id;
```

```output
 id | total
----+-------
 12 |   300
(1 row)
```

Asha's totals are 120 and 80, so `> ALL` means "greater than 120". Two edge cases are worth knowing because they follow from the definitions, not from intuition. Over an **empty** list, `ALL` is true (there is no `v` that fails) and `ANY` is false (there is no `v` that succeeds). So if customer 1 had no orders, `total > ALL (...)` would keep every order. And `> ALL` is not quite the same as `> (SELECT max(...))`: over an empty list `max` is `NULL`, so the `max` version keeps nothing while the `ALL` version keeps everything. Pick the one whose empty-case behaviour you actually want.

In PostgreSQL, `ANY` and `ALL` also accept an **array** instead of a subquery: `WHERE id = ANY($1)` with an `integer[]` parameter. That is the standard way to pass a variable-length list from application code through a single bind parameter ([[c7-bind-parameters]]).

### Row subqueries

A subquery can also return several columns and be compared as a row. `WHERE (customer_id, total) IN (SELECT customer_id, max(total) FROM orders GROUP BY customer_id)` finds each customer's largest order: the pair on the left is compared to each pair in the list. Row comparisons follow the same rules as single values, column by column.

### Execution

PostgreSQL usually turns `x IN (subquery)` into a **semi-join** (explained in the EXISTS section), often a Hash Semi Join: it builds a hash table from the subquery's rows and probes it once per outer row. `NOT IN` cannot be turned into an anti-join, precisely because of its `NULL` semantics — an anti-join would wrongly return Dara. As of PostgreSQL 16 it is executed as a filter with a **hashed SubPlan** when the list fits in `work_mem`, and as a plain SubPlan rescanned per outer row when it does not, which can be very slow on large tables. That is a second, performance-based reason to prefer `NOT EXISTS`.

## Correlated subqueries {#c7-correlated-subquery}

A **correlated subquery** is a subquery that refers to a column of the outer query. Because of that reference it cannot be answered once for the whole statement; logically it is evaluated again for every row of the outer query, with that row's values filled in. An **uncorrelated** subquery, by contrast, stands alone — you could copy it out and run it by itself.

"Orders that are bigger than that same customer's average order":

```sql
SELECT o.id, o.customer_id, o.total
FROM orders o
WHERE o.total > (
  SELECT avg(o2.total)
  FROM orders o2
  WHERE o2.customer_id = o.customer_id   -- o comes from the outer query
)
ORDER BY o.id;
```

```output
 id | customer_id | total
----+-------------+-------
 10 |           1 |   120
(1 row)
```

The two aliases are essential. `orders` appears twice, and `o2` names the inner copy while `o` names the outer one. Inside the subquery, `o.customer_id` reaches out to the current outer row. Trace it:

| Outer row | Inner query becomes | Inner result | `total > result`? |
|---|---|---|---|
| 10 (cust 1, 120) | avg of cust 1's orders | 100 | 120 > 100: true |
| 11 (cust 1, 80) | avg of cust 1's orders | 100 | false |
| 12 (cust 2, 300) | avg of cust 2's orders | 300 | false |
| 13 (cust 3, 40) | avg of cust 3's orders | 40 | false |
| 14 (no cust, 55) | `WHERE o2.customer_id = NULL` | `NULL` (no rows) | `UNKNOWN`: dropped |

The last row shows the `NULL` rule again: `o2.customer_id = NULL` matches nothing, `avg` over nothing is `NULL`, and the comparison is `UNKNOWN`.

### Name resolution

When an unqualified column name appears inside a subquery, SQL looks for it in the subquery's own `FROM` first and then in the enclosing queries, innermost first. This creates an easy, silent bug: if you misspell a column that exists only in the outer table, the subquery becomes accidentally correlated. For example, `WHERE id IN (SELECT id FROM orders_archive)` where `orders_archive` has no `id` column does not fail — `id` resolves to the outer table, the subquery becomes "is `id` equal to itself", and every row matches. Qualify columns with aliases in every subquery and this cannot happen.

### What it costs

Taken literally, a correlated subquery over an outer table of *n* rows runs *n* times. If each run scans an inner table of *m* rows, that is *n × m* work — a million customers times a full scan of orders is not going to finish. In practice it is often fine, for two reasons:

1. **An index makes each run cheap.** With an index on `orders (customer_id)`, each execution of the count-per-customer subquery is an index lookup touching a few rows, so the total is closer to *n × log m*. The SubPlan still executes *n* times, but each time is small.
2. **The planner rewrites many forms.** Correlated `EXISTS` and `IN` are converted into semi-joins and anti-joins, which run as a single hash or merge join instead of *n* separate lookups.

Correlated *scalar* subqueries — in the select list or compared with `>` — are generally not rewritten in PostgreSQL 16; they remain SubPlans. In `EXPLAIN ANALYZE` you will see `SubPlan 1` with `loops=` equal to the number of outer rows. If that number is large and there is no index for the inner lookup, rewrite the query: aggregate once with `GROUP BY` and join the result (shown below), or use a window function ([[c7-window-functions]]). The per-customer-average query above becomes:

```sql
SELECT id, customer_id, total
FROM (
  SELECT o.*, avg(total) OVER (PARTITION BY customer_id) AS cust_avg
  FROM orders o
) t
WHERE total > cust_avg
ORDER BY id;
```

This scans `orders` once, sorts or hashes it by customer, and computes every average in one pass. It returns the same single row, order 10. (Order 14's partition is the group of `NULL` customer ids, whose average is 55, so `55 > 55` is false and it is still excluded — the same answer, for a different reason.)

### LATERAL: correlation in FROM

A subquery in `FROM` normally cannot see the other tables in the same `FROM` list. The keyword `LATERAL` lifts that restriction, giving a correlated subquery that can return many rows and many columns per outer row. "Each customer's two most recent orders" is the textbook case:

```sql
SELECT c.name, recent.id, recent.total
FROM customers c
CROSS JOIN LATERAL (
  SELECT o.id, o.total
  FROM orders o
  WHERE o.customer_id = c.id
  ORDER BY o.id DESC
  LIMIT 2
) AS recent
ORDER BY c.id, recent.id;
```

```output
 name | id | total
------+----+-------
 Asha | 10 |   120
 Asha | 11 |    80
 Ben  | 12 |   300
 Chen | 13 |    40
(4 rows)
```

`CROSS JOIN LATERAL` drops customers for whom the subquery returns nothing (Dara); `LEFT JOIN LATERAL (...) ON true` would keep her with `NULL`s. LATERAL is taught fully in [[c7-lateral-join]] and is the standard tool for top-N-per-group ([[c7-top-n-per-group]]).

## EXISTS as semi-join and anti-join {#c7-semi-anti-join}

`EXISTS (subquery)` is true if the subquery returns at least one row and false if it returns none. It never returns `UNKNOWN`. It does not care what the rows contain — only whether there are any — which is why the select list is conventionally written `SELECT 1`. `NOT EXISTS` is its negation. The general topic is [[c7-exists]]; this section is about what `EXISTS` means relationally and how PostgreSQL executes it.

### Semi-join

"Customers who have at least one order":

```sql
SELECT c.name
FROM customers c
WHERE EXISTS (SELECT 1 FROM orders o WHERE o.customer_id = c.id)
ORDER BY c.id;
```

```output
 name
------
 Asha
 Ben
 Chen
(3 rows)
```

Asha has two orders but appears once. This operation — keep each row of the left table **at most once** if it has at least one match on the right, and return only the left table's columns — is called a **semi-join**. It is different from an inner join, which returns one output row per *matching pair* and so would list Asha twice. SQL has no `SEMI JOIN` keyword; `EXISTS` and `IN` are how you ask for one.

A semi-join can also stop early. Once one matching order is found for Asha, there is no reason to look for a second, and the executor does not. That makes `EXISTS` cheaper than counting: `WHERE (SELECT count(*) ...) > 0` must count every match, while `EXISTS` stops at the first.

### Anti-join

"Customers who have never ordered":

```sql
SELECT c.name
FROM customers c
WHERE NOT EXISTS (SELECT 1 FROM orders o WHERE o.customer_id = c.id)
ORDER BY c.id;
```

```output
 name
------
 Dara
(1 row)
```

This is an **anti-join**: keep each left row that has *no* match on the right. Compare it with the `NOT IN` query that returned zero rows. The `NULL` in order 14 does not matter here: for Dara the subquery asks for orders where `o.customer_id = 4`; order 14's comparison `NULL = 4` is `UNKNOWN`, so order 14 is simply not a match, the subquery returns no rows, and `NOT EXISTS` is true. `EXISTS` turns "unknown" into "not found" at the row level, which is exactly the meaning you wanted.

The third way to write an anti-join is a left join that keeps the unmatched rows:

```sql
SELECT c.name
FROM customers c
LEFT JOIN orders o ON o.customer_id = c.id
WHERE o.id IS NULL;     -- test a column that is NOT NULL in orders
```

This returns Dara too, and PostgreSQL usually plans it as the same anti-join. Test a column that can never be `NULL` in a real match (the primary key is ideal); testing a nullable column would also keep rows that matched an order whose value happened to be `NULL`. `NOT EXISTS` states the intent directly and has no such subtlety, which is why it is the usual recommendation.

| Form | Correct with NULLs in the subquery column? | Typical PostgreSQL 16 plan |
|---|---|---|
| `NOT EXISTS (correlated)` | Yes | Hash Anti Join / Merge Anti Join / Nested Loop Anti Join |
| `LEFT JOIN ... WHERE pk IS NULL` | Yes | Anti join (same as above) |
| `NOT IN (subquery)` | No — returns nothing if any `NULL` | Filter with hashed SubPlan, or SubPlan per row |

### How PostgreSQL executes EXISTS

The planner "pulls up" a correlated `EXISTS` or `IN` from `WHERE` into the join tree, turning it into a semi-join, and a `NOT EXISTS` into an anti-join. It can then pick any join algorithm ([[c7-nested-loop-hash-merge]]):

- **Hash Semi/Anti Join** — build a hash table of `orders.customer_id`, probe it once per customer. Good when both sides are large.
- **Nested Loop Semi/Anti Join** with an index on `orders (customer_id)` — for each customer, one index probe that stops at the first hit. Good when the outer side is small.
- **Merge Semi/Anti Join** — both sides sorted on the key.

The pull-up only happens when the subquery is simple enough: a plain `EXISTS` (or `NOT EXISTS`) directly in the `WHERE` clause, combined with `AND`, whose correlation is through ordinary conditions. If you hide it inside an `OR`, or the subquery contains aggregates or `LIMIT` that change its meaning, it stays a SubPlan executed per row. `EXPLAIN` will tell you which you got.

> [!TIP] Index the inner side
> Whatever form you use, a semi-join or anti-join on `orders.customer_id` needs an index on that column to be fast for small outer sets. PostgreSQL does not create indexes on foreign-key columns automatically.

## Subquery vs join {#c7-subquery-vs-join}

Many questions can be written either as a subquery or as a join, and choosing between them is one of the most common practical decisions in SQL. The two are not interchangeable: they can return different rows, and they are suited to different jobs.

### The difference that changes results: duplicates

An inner join returns one row per matching pair. A semi-join (`IN` or `EXISTS`) returns each outer row once. With our data:

```sql
SELECT c.name
FROM customers c
JOIN orders o ON o.customer_id = c.id
ORDER BY c.id;
```

```output
 name
------
 Asha
 Asha
 Ben
 Chen
(4 rows)
```

Asha appears twice because she has two orders. The `EXISTS` version returned her once. People often "fix" the join by adding `DISTINCT`, which gives the same names here but is not the same thing: `DISTINCT` removes duplicates across *all* selected columns after the join has produced them, so it also collapses two genuinely different customers who share a name, and it does extra sorting or hashing work to remove rows that a semi-join never created. If the question is "which rows of A have a match in B", use `EXISTS` or `IN`.

### The difference that changes what you can select

A subquery in `WHERE` can only filter; its columns are not visible to the outer select list. If you need data from the other table — the order total next to the customer name — you need a join (or a derived table joined in `FROM`, below). Use this rule:

| You need | Use |
|---|---|
| Rows of A that have / lack a match in B, no columns from B | `EXISTS` / `NOT EXISTS` (or `IN` with a non-null column) |
| Columns from both A and B, one row per pair | `JOIN` |
| A per-row aggregate of B next to each row of A | Join to a pre-aggregated derived table, a window function, or a correlated scalar subquery for small A |
| Comparison against one global value | Scalar subquery |

### Derived tables: a subquery used as a table

A subquery in `FROM` is called a **derived table**. It is how you join to an aggregate. "Each customer's order count and spend":

```sql
SELECT c.name, t.order_count, t.spend
FROM customers c
JOIN (
  SELECT customer_id, count(*) AS order_count, sum(total) AS spend
  FROM orders
  GROUP BY customer_id
) AS t ON t.customer_id = c.id
ORDER BY t.spend DESC;
```

```output
 name | order_count | spend
------+-------------+-------
 Ben  |           1 |   300
 Asha |           2 |   200
 Chen |           1 |    40
(3 rows)
```

Aggregating first and joining second means the join meets one row per customer, so nothing is multiplied. The alternative — join first, then `GROUP BY c.name` — is fine for one child table, but if you join *two* child tables (orders and, say, support tickets) before grouping, every order pairs with every ticket and both sums are inflated. Pre-aggregating each child in its own derived table is the standard fix ([[c7-join-cardinality]]). Before PostgreSQL 16 a derived table required an alias (`AS t`); from 16 the alias is optional, but you need one anyway to refer to its columns.

When a query grows several derived tables, a `WITH` clause names them and reads top to bottom; that is the subject of [[c7-ctes]].

### Performance: usually the same plan

A common myth says "joins are faster than subqueries" (or the reverse). In PostgreSQL 16 the planner converts `IN` and `EXISTS` into semi-joins, `NOT EXISTS` into anti-joins, and flattens simple derived tables into the outer query, so equivalent formulations usually produce the same plan. The real performance differences are the ones described above: correlated scalar subqueries that remain per-row SubPlans, `NOT IN` that cannot become an anti-join, and `DISTINCT` doing work a semi-join avoids. Write the form that states the question correctly, then check `EXPLAIN ANALYZE` if it matters.

## How it works internally

When PostgreSQL receives a statement with subqueries, the steps are the same as for any query — parse, rewrite, plan, execute — with subquery-specific work in the planner:

```mermaid title="What the planner does with each kind of subquery"
flowchart TB
  P["Parsed query with subqueries"] --> A{"Kind?"}
  A -->|"simple FROM subquery"| F["Flattened into outer join tree"]
  A -->|"EXISTS / IN in WHERE"| SJ["Pulled up as semi-join"]
  A -->|"NOT EXISTS in WHERE"| AJ["Pulled up as anti-join"]
  A -->|"uncorrelated scalar"| IP["InitPlan: run once, reuse value"]
  A -->|"correlated scalar, NOT IN, inside OR"| SP["SubPlan: run per outer row (hashed if possible)"]
  F --> J["Join order and algorithm chosen by cost"]
  SJ --> J
  AJ --> J
```

Each path has a recognisable signature in `EXPLAIN`: a join node with `Semi` or `Anti` in its name, an `InitPlan` line evaluated once, or a `SubPlan` whose `loops` in `EXPLAIN ANALYZE` equal the number of outer rows. Plans depend on table statistics, so a query that uses a semi-join on a large table may use a different strategy on a tiny one. The plan output was not reproduced in this lesson; run `EXPLAIN ANALYZE` on your own data to see it ([[c7-query-plans]]).

All subqueries in one statement see the same snapshot of the data under MVCC ([[c7-mvcc]]), so the average computed by an inner query is consistent with the rows the outer query reads. That is the atomicity you lose by splitting the work into two round trips from the application.

## In real systems

- **Existence checks in authorisation**: `WHERE EXISTS (SELECT 1 FROM memberships m WHERE m.org_id = d.org_id AND m.user_id = $1)` returns only documents the current user may see, without duplicating documents for users with several roles.
- **Cleanup jobs**: `DELETE FROM sessions s WHERE NOT EXISTS (SELECT 1 FROM users u WHERE u.id = s.user_id)` removes orphans. `DELETE ... WHERE user_id IN (SELECT id FROM users WHERE banned)` removes a banned set.
- **Lists from the application**: `WHERE id = ANY($1::bigint[])` passes a list of ids as one parameter instead of building a different SQL string for every list length, which keeps prepared-statement caching effective.
- **ORMs**: JPA's Criteria API and Hibernate generate `EXISTS` subqueries for collection predicates and `IN (subquery)` for many filters. Reading the generated SQL with the subquery rules above tells you whether a slow page is a per-row SubPlan.

## Trade-offs and alternatives

Subqueries keep a filter close to the condition it expresses, avoid duplicate rows, and let one statement compute and use an intermediate value atomically. Their costs are readability once they nest more than one level deep, and the hidden per-row cost of correlated scalar subqueries. Alternatives each fix one of those: a `JOIN` when you need columns from both sides; a `WITH` clause ([[c7-ctes]]) when there are several steps; a window function when you need a per-group aggregate next to each row; `LATERAL` when you need several rows per outer row.

## Common mistakes

- **`NOT IN` over a nullable column.** Returns zero rows when any value is `NULL`. Use `NOT EXISTS`.
- **A scalar subquery that can match several rows.** Works until the data changes, then fails with "more than one row returned". Use an aggregate or `ORDER BY ... LIMIT 1` to state which row you mean.
- **Assuming an empty scalar subquery gives 0.** It gives `NULL`; only `count` is guaranteed to return 0. Wrap sums in `coalesce`.
- **Unqualified columns in subqueries.** A typo can resolve to the outer table and turn the filter into "always true". Alias every table and qualify every column.
- **Joining to test existence.** `JOIN` duplicates the outer row per match; `DISTINCT` hides the symptom at extra cost. Use `EXISTS`.
- **Leaving a correlated subquery over a big table without an index.** Each outer row scans the inner table. Add the index, or rewrite as a join to a pre-aggregated table or a window function.

## Interview perspective

**"What is the difference between IN and EXISTS?"** Both express a semi-join and PostgreSQL usually plans them the same way. `IN` compares a value against a list; `EXISTS` tests whether a correlated subquery has any rows and can involve several columns and arbitrary conditions. The real difference is in the negations: `NOT IN` returns nothing if the list contains a `NULL`, while `NOT EXISTS` is unaffected — and `NOT IN` cannot be planned as an anti-join.

**"What is a correlated subquery and why can it be slow?"** It references the outer row, so logically it runs once per outer row. Without an index or a planner rewrite that is *n × m* work. A strong answer names `SubPlan` with high `loops` in `EXPLAIN ANALYZE` as the symptom, and gives two rewrites: join to a `GROUP BY` derived table, or a window function.

**"Rewrite this NOT IN query safely."** Show `NOT EXISTS`, explain the three-valued-logic reason, and mention `LEFT JOIN ... WHERE pk IS NULL` as an equivalent.

**Follow-up: "Is a join always faster than a subquery?"** No. In PostgreSQL equivalent semi-joins and joins usually get the same plan; the form should be chosen for correct semantics (duplicates, needed columns), then verified with `EXPLAIN`.

## Practice

1. Using the example schema, list orders whose total is below the average total of orders from customers in Pune. Predict the result before running it.
2. Write "customers whose every order is over 50" with `ALL`. What does Dara's row do, and why? Then write it with `NOT EXISTS` and compare.
3. Change the `NOT IN` query so it returns Dara without using `EXISTS`.
4. Write a query that returns each customer's largest order total, three ways: correlated scalar subquery, derived table with `GROUP BY`, and `LATERAL`. Which one keeps Dara?

```quiz
Q: A query `SELECT name FROM customers WHERE id NOT IN (SELECT customer_id FROM orders)` returns zero rows even though some customers have no orders. What is the most likely cause?
- [ ] `NOT IN` cannot be used with a subquery in PostgreSQL
- [x] At least one `orders.customer_id` is NULL, so every `NOT IN` test is UNKNOWN
- [ ] The subquery returns duplicate customer ids
- [ ] The planner converted it to an anti-join that drops unmatched rows
> `NOT IN` means `id <> v` for every `v`; comparing with a NULL is UNKNOWN, so the whole condition is UNKNOWN and `WHERE` drops the row. Duplicates in the list do not matter, and PostgreSQL deliberately does not plan `NOT IN` as an anti-join because of this NULL behaviour.
```

```quiz
Q: A scalar subquery in the select list finds no matching row for some outer row. What happens?
- [ ] The statement fails with an error
- [ ] The value is 0
- [x] The value is NULL for that row
- [ ] The outer row is removed from the result
> Zero rows from a scalar subquery yield NULL; only two or more rows raise an error. A value of 0 appears only when the subquery itself is an aggregate like `count(*)`, which always returns one row. A select-list subquery never filters rows.
```

```quiz
Q: Why does `SELECT c.* FROM customers c WHERE EXISTS (SELECT 1 FROM orders o WHERE o.customer_id = c.id)` return each customer once, while an inner join on the same condition can return a customer several times?
- [ ] EXISTS applies DISTINCT to the outer query automatically
- [x] EXISTS is a semi-join: each outer row is kept at most once if any match exists
- [ ] The subquery's `SELECT 1` collapses the matches into one row
- [ ] Inner joins always produce duplicates
> A semi-join answers a yes/no question per outer row and can stop at the first match. No DISTINCT step runs, and `SELECT 1` is irrelevant because EXISTS ignores the select list. An inner join returns one row per matching pair, which duplicates only when a row has several matches.
```

```quiz
Q: In `EXPLAIN ANALYZE`, you see `SubPlan 1` under a scan of `customers` with `loops=1000000`. What does it tell you?
- [ ] The subquery ran once and was cached
- [x] A correlated subquery is being re-executed for each of a million outer rows
- [ ] The planner converted the subquery to a hash semi-join
- [ ] The subquery is an InitPlan
> A SubPlan is re-run per outer row, and `loops` counts the runs. An InitPlan runs once, and a semi-join appears as a join node rather than a SubPlan. Fix it with an index on the inner lookup column, or a join or window-function rewrite.
```

## Quick revision {#quick-revision}

- Subquery = `SELECT` in parentheses inside another statement; result shape decides where it can go.
- **Scalar**: one column, ≤ 1 row. 0 rows → `NULL`; 2+ rows → runtime error. Uncorrelated → `InitPlan` (once).
- **Multi-row**: `IN`, `NOT IN`, `op ANY`, `op ALL`. `= ANY` ≡ `IN`; `<> ALL` ≡ `NOT IN`. Empty list: `ALL` true, `ANY` false.
- **NOT IN + NULL** in the list → zero rows. Use `NOT EXISTS`. `NOT IN` is never an anti-join.
- **Correlated**: references the outer row; logically once per row (`SubPlan`, `loops` = outer rows). Index the inner lookup or rewrite with join / window function.
- **EXISTS** = semi-join (each outer row once, stops at first match); **NOT EXISTS** = anti-join, NULL-safe. PostgreSQL pulls both up into Hash/Merge/Nested Loop Semi/Anti Join.
- `LATERAL` = correlated subquery in `FROM`, many rows per outer row.
- Join vs subquery: join multiplies rows and exposes columns; semi-join filters without duplicates. `DISTINCT` is not a semi-join.
- Derived table: aggregate first, join second, to avoid inflated sums.
- `ANY($1::int[])` passes lists as one bind parameter.

## Key takeaways {#key-takeaways}

- A subquery lets one statement compute and use an intermediate answer atomically, in the same snapshot.
- Know the scalar contract: zero rows is `NULL`, more than one row is an error that appears only when the data changes.
- Prefer `EXISTS` / `NOT EXISTS` for "has / has no related rows"; never use `NOT IN` against a nullable column.
- Correlated subqueries are not automatically slow, but a per-row `SubPlan` with no index is; read `EXPLAIN ANALYZE`.
- Choose between subquery and join by meaning — duplicates and needed columns — not by folklore about speed.
