---
summary: Aggregation turns many rows into a few summary rows — counts, totals, averages, extremes — computed inside the database instead of in application code. This lesson teaches the aggregate functions, GROUP BY and HAVING, how NULL changes every aggregate, conditional aggregates with FILTER, subtotals with GROUPING SETS, ROLLUP and CUBE, and the everyday string, numeric, date and regular-expression functions you combine with them in PostgreSQL 16.
difficulty: intermediate
minutes: 110
objectives:
  - Predict the result of COUNT, SUM, AVG, MIN and MAX on data that contains NULLs or no rows at all
  - Write GROUP BY queries that obey the grouping rule and explain the error PostgreSQL raises when they do not
  - Choose between WHERE, HAVING and FILTER for a given condition and justify the choice
  - Produce subtotals and grand totals in one query with GROUPING SETS, ROLLUP or CUBE and identify subtotal rows with GROUPING()
  - Apply string, numeric, date and regular-expression functions, including date_trunc, to prepare values for grouping
  - Debug inflated totals caused by joining at the wrong grain
---

## Introduction

So far every query has returned rows that exist in a table: filter some, sort them, pick some columns. Most questions a business asks are not like that. "How much revenue did we make in March?" "Which customers spent more than 200?" "How many orders were cancelled per region?" The answer to each is a number, or a small table of numbers, that summarises many rows. No single row holds it.

You could fetch every order into Java and add the amounts up in a loop. That works for seven rows and fails for seven million: every row crosses the network, the application holds them in memory, and the code that handles `NULL` correctly gets rewritten (slightly differently) in every service. **Aggregation** moves that work into the database. An **aggregate function** takes a set of rows and returns one value, and `GROUP BY` decides which rows go into each set. The database scans the data once, close to where it is stored, and sends back only the answer.

This lesson covers the aggregate functions (`COUNT`, `SUM`, `AVG`, `MIN`, `MAX`), grouping with `GROUP BY`, filtering groups with `HAVING`, the rules NULL follows inside aggregates, conditional aggregates with `FILTER`, and multi-level subtotals with `GROUPING SETS`, `ROLLUP` and `CUBE`. Because real reports almost always group by a *derived* value — the month of a timestamp, the domain of an email address, a rounded price — it also teaches the scalar functions you use to compute those values: string, numeric, date/time and regular-expression functions.

The dialect is **PostgreSQL 16**. Most of this is standard SQL; where PostgreSQL differs from other databases the text says so. The example outputs were derived from the documented behaviour and cross-checked by running the equivalent queries on a small local database, but PostgreSQL itself was not available while writing, so run them yourself in [[c7-psql]].

## Before you start

- [[c7-sql-syntax-types]] — data types (`integer`, `numeric`, `text`, `timestamptz`) and casts; aggregates return types that depend on their input.
- [[c7-null-three-valued-logic]] — what NULL means. Aggregates treat it in a specific way that this lesson builds on.
- [[c7-filtering]] — `WHERE`, `ORDER BY`, `LIMIT` and `CASE`. Aggregation queries use all of them.
- [[c7-joins]] is the next module. It is not required here, but one common mistake below (double counting after a join) previews it.

## The running example

Every example uses this small `orders` table. Seven rows is few enough to check every answer by hand, which is the best way to learn what each function really does.

```sql title="setup.sql"
CREATE TABLE orders (
    id          integer PRIMARY KEY,
    customer    text        NOT NULL,
    region      text        NOT NULL,
    status      text        NOT NULL,
    amount      integer     NOT NULL,   -- whole currency units, to keep sums readable
    discount    integer,                -- NULL means "no discount recorded"
    created_at  timestamptz NOT NULL
);

INSERT INTO orders VALUES
 (1, 'alice', 'EU', 'paid',      120,   10, '2026-03-01 09:15+00'),
 (2, 'alice', 'EU', 'paid',       80, NULL, '2026-03-02 18:40+00'),
 (3, 'bob',   'US', 'paid',      200,   20, '2026-03-02 11:05+00'),
 (4, 'bob',   'US', 'cancelled',  50, NULL, '2026-03-15 08:30+00'),
 (5, 'carol', 'US', 'paid',      300, NULL, '2026-04-03 14:00+00'),
 (6, 'carol', 'EU', 'refunded',  100,    5, '2026-04-10 10:20+00'),
 (7, 'dave',  'US', 'pending',    90, NULL, '2026-04-11 16:45+00');
```

The amounts add up to 940. Four of the seven discounts are NULL. Keep those two facts in mind.

## The intuition

Picture the rows as paper slips on a desk. A query without aggregation hands the slips back, perhaps fewer of them (`WHERE`) or in a different order (`ORDER BY`). An aggregate query does something else: it sorts the slips into piles, then replaces each pile with one summary card. `GROUP BY customer` makes one pile per customer. `SUM(amount)` writes the total of a pile on its card. With no `GROUP BY` at all, every slip goes into a single pile and you get exactly one card.

That picture explains the rules that confuse beginners. Once a pile becomes a card, the individual slips are gone, so you can only write on the card things that are the same for every slip in the pile (the column you grouped by) or summaries of the pile (aggregates). And a filter can run at two different moments: before the piles are made, removing slips (`WHERE`), or after, throwing away whole cards (`HAVING`).

```mermaid title="Logical order of an aggregate query"
flowchart LR
  F["FROM: read rows"] --> W["WHERE: drop rows"]
  W --> G["GROUP BY: form groups"]
  G --> A["Aggregates: one value per group"]
  A --> H["HAVING: drop groups"]
  H --> S["SELECT: compute output columns"]
  S --> O["ORDER BY / LIMIT"]
```

This is the *logical* order — the meaning of the query. The planner may physically do things differently (it may push work around, use an index, or run in parallel) as long as the result is the same.

## COUNT, SUM & AVG {#c7-count-sum-avg}

`COUNT`, `SUM` and `AVG` are the three aggregates behind most reports: how many, how much in total, and how much on average. Each takes a set of rows and returns a single value. Run without `GROUP BY`, they summarise the whole table (after `WHERE`) and return exactly one row:

```sql
SELECT COUNT(*)    AS orders,
       SUM(amount) AS revenue,
       ROUND(AVG(amount), 2) AS avg_order
FROM orders
WHERE status = 'paid';
```

```output
 orders | revenue | avg_order
--------+---------+-----------
      4 |     700 |    175.00
```

Four paid orders (ids 1, 2, 3, 5) totalling 120 + 80 + 200 + 300 = 700, and 700 / 4 = 175. `WHERE` ran first and removed the other three rows; the aggregates only saw what was left.

The three functions differ mainly in what they accept and what type they return, and all three share one rule that matters more than anything else in this lesson: **they skip NULL inputs**. The sections below take each in turn, and [[c7-aggregations#c7-aggregate-null|Aggregate NULL Semantics]] gathers the NULL rules in one place.

### COUNT() {#c7-count}

`COUNT` answers "how many?". It comes in three forms that answer three different questions, and confusing them is one of the most common SQL bugs.

- **`COUNT(*)`** counts rows. It does not look at any column, so NULLs are irrelevant; every row that reaches it is counted.
- **`COUNT(expr)`** counts rows where `expr` is **not NULL**.
- **`COUNT(DISTINCT expr)`** counts the number of different non-NULL values of `expr`.

```sql
SELECT COUNT(*)                 AS all_rows,
       COUNT(discount)          AS with_discount,
       COUNT(DISTINCT customer) AS customers
FROM orders;
```

```output
 all_rows | with_discount | customers
----------+---------------+-----------
        7 |             3 |         4
```

Seven rows; only three have a discount (the other four are NULL); four different customers (alice, bob, carol, dave), even though alice, bob and carol each appear twice.

When should you pick which? Ask what you are counting. "How many orders?" is a count of rows: `COUNT(*)`. "How many orders had a discount?" is a count of non-NULL values: `COUNT(discount)`. "How many customers ordered?" is a count of distinct values: `COUNT(DISTINCT customer)`. Writing `COUNT(customer)` for the last one would return 7, because it counts non-NULL values, not different ones.

A few details are worth knowing. `COUNT(1)` behaves exactly like `COUNT(*)` — the literal `1` is never NULL, so every row counts — and in PostgreSQL it is not faster; `COUNT(*)` is the idiomatic spelling and is very slightly cheaper because there is no expression to evaluate. `COUNT` always returns `bigint`, never NULL: counting zero rows gives `0`. And `COUNT(DISTINCT a, b)` is not valid PostgreSQL; to count distinct pairs, write `COUNT(DISTINCT (a, b))`, which counts distinct row values. Be aware that a row value counts even when one of its fields is NULL, which differs from the single-column form.

> [!TIP] Counting a condition
> To count the rows that satisfy a condition without filtering out the others, use `COUNT(*) FILTER (WHERE status = 'paid')`. The older trick, `COUNT(CASE WHEN status = 'paid' THEN 1 END)`, works because the `CASE` yields NULL when the condition fails and `COUNT(expr)` skips NULLs. See [[c7-aggregations#c7-filter-aggregate|FILTER on Aggregates]].

On large tables, remember that `COUNT(*)` on a whole table is not a cheap metadata lookup in PostgreSQL. Because of MVCC (multi-version concurrency control, see [[c7-mvcc]]), different transactions can see different numbers of rows, so the database must actually visit rows (or an index plus the visibility map) to count them. If an approximate number is good enough — a dashboard showing "about 12 million orders" — the planner's estimate in `pg_class.reltuples` is instant.

### SUM() {#c7-sum}

`SUM(expr)` adds up the non-NULL values of a numeric expression. It works on integers, `numeric`, floating-point numbers, `money` and `interval`.

```sql
SELECT SUM(amount) AS revenue, SUM(discount) AS discounts
FROM orders;
```

```output
 revenue | discounts
---------+-----------
     940 |        35
```

`SUM(discount)` is 10 + 20 + 5 = 35; the four NULL discounts were skipped, not treated as zero (the result happens to be the same as if they were zero, which is why the difference only bites with `AVG` and with empty sets).

**The return type is wider than the input** so the total does not overflow. `SUM` of `smallint` or `integer` returns `bigint`; `SUM` of `bigint` returns `numeric`; `SUM` of `numeric` returns `numeric`; `SUM` of `real` or `double precision` returns the same floating type. So summing a billion `integer` values close to two billion each is safe: the result is a `bigint`. Summing floating-point values carries the usual floating-point rounding, which is why money belongs in `numeric` or in integer cents, as [[c7-sql-syntax-types]] explains.

The two surprises are both about NULL. If every input value is NULL, or there are no input rows at all, `SUM` returns **NULL, not 0**:

```sql
SELECT SUM(amount) AS revenue FROM orders WHERE status = 'shipped';
```

```output
 revenue
---------

(1 row)
```

The empty cell is NULL (psql prints NULL as nothing). The SQL standard defines it this way — the sum of nothing is unknown, not zero — but a report usually wants 0, and Java code reading the column with `rs.getLong()` silently turns NULL into 0 while `rs.getObject()` returns `null`. Say what you mean explicitly with `COALESCE(SUM(amount), 0)` (see [[c7-coalesce-nullif]]).

`SUM(DISTINCT expr)` adds each distinct value once. It is rarely what you want for money — two different orders of 100 are two hundred, not one — but it exists.

### AVG() {#c7-avg}

`AVG(expr)` returns the arithmetic mean of the non-NULL values: their sum divided by **how many non-NULL values there were**. That denominator is the source of most AVG bugs.

```sql
SELECT AVG(discount)              AS avg_discount_given,
       AVG(COALESCE(discount, 0)) AS avg_discount_per_order
FROM orders;
```

```output
 avg_discount_given  | avg_discount_per_order
---------------------+------------------------
 11.6666666666666667 |     5.0000000000000000
```

The first column is 35 / 3: the average among the three orders *that have* a discount. The second converts NULL to 0 first, so all seven orders count: 35 / 7 = 5. Both are correct answers to different questions. "What is the typical discount when we give one?" is the first; "what do we give away per order on average?" is the second. If NULL in your data means "zero", convert it; if it means "unknown", skipping it is right.

The result type also deserves attention. `AVG` of any integer type returns **`numeric`**, so it does not truncate the way integer division does (`7 / 2` is `3` in SQL, but `AVG` of 3 and 4 is 3.5). PostgreSQL computes the `numeric` result with at least 16 significant digits, which is why the output above is so long. `AVG` of floating-point input returns `double precision`. For display, round it: `ROUND(AVG(amount), 2)`. As with `SUM`, `AVG` over no non-NULL values returns NULL — dividing by zero values is undefined, and PostgreSQL does not raise an error for it.

An average is a single number that can hide a lot. One order of 10,000 among a hundred orders of 10 makes the average about 109, which describes none of them. When outliers matter, use the median: PostgreSQL's ordered-set aggregate `percentile_cont(0.5) WITHIN GROUP (ORDER BY amount)` returns it, and `percentile_cont(0.95)` gives the 95th percentile that latency dashboards report.

## MIN & MAX {#c7-min-max}

`MIN` and `MAX` return the smallest and largest non-NULL value in a set. Unlike `SUM` and `AVG`, they are not limited to numbers: they work on any type that has an ordering — numbers, text, dates, timestamps, intervals, and more. They return the same type as their input.

```sql
SELECT MIN(amount) AS smallest, MAX(amount) AS largest,
       MIN(created_at) AS first_order, MAX(customer) AS last_name_alphabetically
FROM orders;
```

```output
 smallest | largest |      first_order       | last_name_alphabetically
----------+---------+------------------------+--------------------------
       50 |     300 | 2026-03-01 09:15:00+00 | dave
```

(The timestamp is displayed in the session's `TimeZone`; with `TimeZone = 'UTC'` it prints as shown.)

Like the other aggregates, they skip NULLs and return NULL for an empty set. `MIN(DISTINCT x)` is allowed but pointless — duplicates cannot change a minimum.

### MIN() {#c7-min}

`MIN(expr)` returns the lowest value under the type's ordering. For numbers and dates that is the obvious meaning. For **text, the ordering is the column's collation**, which is language-aware: under a typical `en_US.UTF-8` collation, `'apple'` sorts before `'Banana'` regardless of case, whereas under the `C` collation upper-case letters (byte values 65–90) sort before all lower-case letters, so `'Banana'` would come first. The same query can return different "minimum" strings on two servers with different default collations, which matters when comparing results across environments.

Typical uses: the first event per user (`MIN(created_at)`), the cheapest price in a category, the earliest date in a dataset to start a report from.

`MIN` and `MAX` have a useful performance property. If there is a B-tree index on the column and the query has no `GROUP BY`, PostgreSQL can answer `SELECT MIN(created_at) FROM orders` by reading the first entry of the index instead of scanning the table — the planner rewrites it into the equivalent of `ORDER BY created_at LIMIT 1`. `SUM` and `AVG` have no such shortcut, because they need every value.

### MAX() {#c7-max}

`MAX(expr)` returns the highest value. It is the natural way to ask "latest": the most recent login, the highest version number, the last time a row was touched.

A common question is "which row has the maximum?" — for example, each customer's largest order *and its id*. `MAX` alone cannot answer it, because the aggregate returns a value, not the row it came from:

```sql
-- Wrong idea: id is neither grouped nor aggregated
SELECT customer, id, MAX(amount) FROM orders GROUP BY customer;
```

```output
ERROR:  column "orders.id" must appear in the GROUP BY clause or be used in an aggregate function
```

Writing `MAX(id)` instead would "work" but return the largest id, which has nothing to do with the largest amount. The correct tools are PostgreSQL's `DISTINCT ON` or a window function:

```sql
SELECT DISTINCT ON (customer) customer, id, amount
FROM orders
ORDER BY customer, amount DESC, id;
```

```output
 customer | id | amount
----------+----+--------
 alice    |  1 |    120
 bob      |  3 |    200
 carol    |  5 |    300
 dave     |  7 |     90
```

`DISTINCT ON (customer)` keeps the first row of each customer under the `ORDER BY`, and ordering by `amount DESC` puts the largest first; `id` breaks ties deterministically. This is covered further in [[c7-distinct]] and in [[c7-window-functions]].

For `boolean` columns, `MAX` and `MIN` are not defined in PostgreSQL. Use `bool_or(x)` ("is any true?") and `bool_and(x)` ("are all true?") instead.

## GROUP BY {#c7-group-by}

`GROUP BY` splits the rows into groups that share the same value of one or more expressions, and the aggregates then run **once per group** instead of once for the whole table. The result has one row per group.

```sql
SELECT customer, COUNT(*) AS orders, SUM(amount) AS total
FROM orders
GROUP BY customer
ORDER BY customer;
```

```output
 customer | orders | total
----------+--------+-------
 alice    |      2 |   200
 bob      |      2 |   250
 carol    |      2 |   400
 dave     |      1 |    90
```

Trace it: the seven rows form four groups by `customer`. Alice's group holds orders 1 and 2 (120 + 80 = 200), Bob's holds 3 and 4 (200 + 50 = 250), Carol's 5 and 6 (300 + 100 = 400), Dave's just 7. Each group becomes one output row.

### The grouping rule

Every expression in the `SELECT` list (and in `HAVING` and `ORDER BY`) must be either **an expression you grouped by** or **inside an aggregate**. The reason is the pile-of-slips picture: Alice's group contains two different amounts, 120 and 80, so `SELECT customer, amount ... GROUP BY customer` has no single value to show. PostgreSQL refuses rather than guess:

```output
ERROR:  column "orders.amount" must appear in the GROUP BY clause or be used in an aggregate function
```

MySQL historically allowed this and returned an arbitrary value from the group; since MySQL 5.7 the `ONLY_FULL_GROUP_BY` mode rejects it by default. Code that relied on the old behaviour breaks when moved to PostgreSQL, and it was a bug anyway: "arbitrary" means the answer could change between runs.

There is one standard-sanctioned relaxation that PostgreSQL implements (since 9.1): **functional dependency**. If you group by a table's primary key, every other column of that table is determined by it, so you may select them without listing them:

```sql
SELECT c.id, c.name, c.email, COUNT(o.id)
FROM customers c LEFT JOIN orders o ON o.customer_id = c.id
GROUP BY c.id;          -- name and email are allowed: c.id is the primary key
```

This only works for a primary key (not a unique constraint, and not a column that merely happens to be unique in the data).

### Grouping by several columns and by expressions

Listing several columns creates one group per *combination* that actually occurs:

```sql
SELECT region, status, SUM(amount) AS total
FROM orders
GROUP BY region, status
ORDER BY region, status;
```

```output
 region |  status   | total
--------+-----------+-------
 EU     | paid      |   200
 EU     | refunded  |   100
 US     | cancelled |    50
 US     | paid      |   500
 US     | pending   |    90
```

There is no row for "EU, cancelled", because no such order exists. `GROUP BY` never invents empty groups. If a report needs a row for every month or every status, including zero ones, you must generate the full list (for example with `generate_series`, shown in the date section) and join the data to it.

You can group by any expression, not only a column. Grouping by the month of `created_at` is the classic case:

```sql
SELECT date_trunc('month', created_at) AS month, COUNT(*), SUM(amount)
FROM orders
GROUP BY date_trunc('month', created_at)
ORDER BY month;
```

```output
         month          | count | sum
------------------------+-------+-----
 2026-03-01 00:00:00+00 |     4 |   450
 2026-04-01 00:00:00+00 |     3 |   490
```

PostgreSQL also lets `GROUP BY` refer to an output column by its alias (`GROUP BY month`) or by position (`GROUP BY 1`). Both are PostgreSQL conveniences rather than standard SQL. Positions are handy in ad-hoc queries but fragile in code — insert a column and the meaning changes silently. If an alias has the same name as an input column, `GROUP BY` uses the input column, which is another reason to give derived values distinct names.

NULL forms a group of its own: all rows whose grouping value is NULL land in one group, even though `NULL = NULL` is not true. `GROUP BY` treats NULLs as "not distinct", the same way `DISTINCT` does.

### How PostgreSQL executes GROUP BY

Run `EXPLAIN` on a grouped query (see [[c7-explain]]) and you will see one of two strategies.

| Plan node | How it works | Good when |
|---|---|---|
| `HashAggregate` | Builds a hash table keyed by the group values, updating each group's running state (count, sum, …) as rows stream past | Input is unsorted and the number of groups fits in `work_mem` |
| `GroupAggregate` | Reads rows already sorted by the group key; a group ends when the key changes | Input arrives sorted (from an index or a needed `Sort`), or there are too many groups to hash |

Either way each aggregate keeps a small **transition state** per group — `COUNT` keeps a counter, `AVG` keeps a running sum and count, `MIN` keeps the best value so far — and computes the final value when the group is complete. Since PostgreSQL 13 a hash aggregate that outgrows `work_mem` spills to disk instead of being avoided entirely; `EXPLAIN ANALYZE` reports it as `Disk Usage` and `Batches`. On large tables PostgreSQL can also run a **partial aggregate** in each parallel worker and combine their states in a `Finalize Aggregate` node. `COUNT(DISTINCT ...)` cannot use a hash aggregate for the distinct part and typically sorts, which is why it is one of the more expensive aggregates.

## HAVING vs WHERE {#c7-having}

`WHERE` and `HAVING` both filter, but at different moments. **`WHERE` filters rows before they are grouped. `HAVING` filters groups after the aggregates are computed.** A condition on an individual row's column belongs in `WHERE`; a condition on an aggregate — a count, a total — can only go in `HAVING`, because the value does not exist until the group has been formed.

"Customers whose paid orders total at least 200":

```sql
SELECT customer, SUM(amount) AS paid_total
FROM orders
WHERE status = 'paid'            -- row filter: only paid orders enter the groups
GROUP BY customer
HAVING SUM(amount) >= 200        -- group filter: only big groups leave
ORDER BY paid_total DESC, customer;
```

```output
 customer | paid_total
----------+------------
 carol    |        300
 alice    |        200
 bob      |        200
```

Follow the steps. `WHERE` keeps orders 1, 2, 3 and 5. Grouping gives alice {120, 80} = 200, bob {200} = 200, carol {300} = 300. Dave has no paid order, so he never forms a group. `HAVING` keeps all three groups because each is at least 200. Without the `WHERE`, Bob's cancelled 50 would push his total to 250 and Carol's refund would make hers 400 — a different, wrong answer to the question.

Putting an aggregate in `WHERE` is an error, because `WHERE` runs before the aggregates exist:

```output
ERROR:  aggregate functions are not allowed in WHERE
```

The reverse mistake — putting a plain row condition in `HAVING` — is legal when the column is grouped (`HAVING customer <> 'dave'`), and gives the right answer, but it is wasteful: the database groups and aggregates rows only to throw the group away afterwards. Filter rows as early as possible. (PostgreSQL's planner can move such a condition into the scan itself in simple cases, but do not rely on it; write the intent clearly.)

You also cannot refer to a `SELECT` alias in `HAVING`: `HAVING paid_total >= 200` fails with `column "paid_total" does not exist`, because `HAVING` is evaluated before `SELECT` computes its output names. Repeat the expression; the planner computes it once.

`HAVING` without `GROUP BY` treats the whole filtered table as one group, so the query returns either one row or none: `SELECT COUNT(*) FROM orders HAVING COUNT(*) > 100` returns no rows here.

| | `WHERE` | `HAVING` |
|---|---|---|
| Runs | Before grouping | After grouping and aggregation |
| Filters | Individual rows | Whole groups |
| May use aggregates | No | Yes |
| May use non-grouped columns | Yes | No |
| Can use indexes to skip rows | Yes | Not directly |

## Aggregate NULL Semantics {#c7-aggregate-null}

NULL means "unknown" (see [[c7-null-three-valued-logic]]), and aggregates follow one consistent rule with it: **every aggregate except `COUNT(*)` ignores NULL input values.** Most surprising aggregate results follow from that rule combined with what happens when nothing is left.

| Expression | Non-NULL inputs exist | All inputs NULL | No input rows |
|---|---|---|---|
| `COUNT(*)` | number of rows | number of rows | `0` |
| `COUNT(x)` | number of non-NULL `x` | `0` | `0` |
| `SUM(x)` | sum of non-NULL `x` | NULL | NULL |
| `AVG(x)` | sum / count of non-NULL `x` | NULL | NULL |
| `MIN(x)`, `MAX(x)` | extreme non-NULL value | NULL | NULL |
| `string_agg`, `array_agg` | concatenation / array | NULL (`string_agg`); array of NULLs (`array_agg`) | NULL |

Note that `array_agg` is the exception that keeps NULLs: `array_agg(discount)` on our table returns `{10,NULL,20,NULL,NULL,5,NULL}`.

Three consequences follow, each a real bug in production code.

**AVG divides by the non-NULL count.** Shown earlier: `AVG(discount)` is 35 / 3, not 35 / 7. Decide whether NULL means zero or unknown and write `AVG(COALESCE(x, 0))` when it means zero.

**`SUM` of nothing is NULL.** Arithmetic with NULL gives NULL, so `revenue - SUM(refunds)` becomes NULL for a customer with no refunds, and a report silently shows a blank. Wrap in `COALESCE(SUM(...), 0)`.

**Empty input behaves differently with and without `GROUP BY`.** Without `GROUP BY`, an aggregate query always returns exactly one row, even over zero rows:

```sql
SELECT COUNT(*), SUM(amount), MAX(amount) FROM orders WHERE status = 'shipped';
```

```output
 count | sum | max
-------+-----+-----
     0 |     |
(1 row)
```

With `GROUP BY`, zero input rows produce zero groups, so the result is empty:

```sql
SELECT status, COUNT(*) FROM orders WHERE status = 'shipped' GROUP BY status;
```

```output
 status | count
--------+-------
(0 rows)
```

Code that reads "the first row" of a grouped query must handle the no-rows case; code reading an ungrouped aggregate must handle NULLs in the one row.

`COUNT(*)` versus `COUNT(col)` is the same rule seen from the other side: `COUNT(*)` counts rows and cannot see NULLs, `COUNT(col)` counts values and skips them. A frequent use is counting matches after a `LEFT JOIN`: `COUNT(o.id)` gives 0 for a customer with no orders (the joined `o.id` is NULL), while `COUNT(*)` would give 1, counting the customer's own row.

Finally, remember that NULL grouping values form their own group in `GROUP BY`, and that `COUNT(DISTINCT x)` does not count NULL as a distinct value.

## FILTER on Aggregates {#c7-filter-aggregate}

Often a report wants several counts or totals over *different subsets* of the same rows, side by side: total orders and paid orders per region, or revenue this month and last month. `WHERE` cannot do that, because it removes rows for every aggregate in the query at once. The **`FILTER` clause** attaches a condition to one aggregate only:

```sql
SELECT region,
       COUNT(*)                                   AS orders,
       COUNT(*)    FILTER (WHERE status = 'paid') AS paid_orders,
       SUM(amount) FILTER (WHERE status = 'paid') AS paid_revenue
FROM orders
GROUP BY region
ORDER BY region;
```

```output
 region | orders | paid_orders | paid_revenue
--------+--------+-------------+--------------
 EU     |      3 |           2 |          200
 US     |      4 |           2 |          500
```

For each group, the filtered aggregate sees only the rows that satisfy its condition. EU has three orders, of which orders 1 and 2 are paid (120 + 80 = 200). US has four, with orders 3 and 5 paid (200 + 300 = 500). One scan of the table produces all three columns.

`FILTER` is standard SQL (SQL:2003) and PostgreSQL has supported it since 9.4. It works with any aggregate, including `AVG`, `array_agg` and `string_agg`, and with window functions that are aggregates. It cannot be used on ordinary scalar functions. In databases without it (MySQL, SQL Server), the portable equivalent is a `CASE` inside the aggregate:

```sql
SUM(CASE WHEN status = 'paid' THEN amount END)       -- same as SUM(amount) FILTER (...)
COUNT(CASE WHEN status = 'paid' THEN 1 END)          -- same as COUNT(*) FILTER (...)
```

These work because the `CASE` yields NULL for rows that fail the condition and the aggregate skips NULLs. Be careful not to write `ELSE 0` inside a `COUNT`: zero is not NULL, so every row would be counted. `FILTER` avoids that trap and states the intent directly, which is why PostgreSQL code should prefer it.

The same rules about empty sets apply per aggregate: if no row in a group passes the filter, `COUNT(*) FILTER (...)` is 0 and `SUM(...) FILTER (...)` is NULL.

A common production use is a **pivot** — turning rows into columns. "Revenue by region, with one column per month":

```sql
SELECT region,
       SUM(amount) FILTER (WHERE created_at >= '2026-03-01' AND created_at < '2026-04-01') AS mar,
       SUM(amount) FILTER (WHERE created_at >= '2026-04-01' AND created_at < '2026-05-01') AS apr
FROM orders
GROUP BY region
ORDER BY region;
```

```output
 region | mar | apr
--------+-----+-----
 EU     | 200 | 100
 US     | 250 | 390
```

EU in March: orders 1 and 2 (200); in April: order 6 (100). US in March: orders 3 and 4 (250); in April: 5 and 7 (390). The columns must be known when you write the query; a dynamic set of columns needs the application to build the SQL or a crosstab extension such as `tablefunc`.

## Scalar functions that feed aggregation

Aggregate functions combine many rows into one value. **Scalar functions** work on one value at a time and return one value per row: `lower(email)`, `round(price, 2)`, `date_trunc('month', created_at)`. You meet them everywhere, but they matter particularly in aggregation, because the thing you want to group by is often not a stored column but something computed from one — the domain of an email, the week of a timestamp, a price bucket. The next four sections cover the scalar functions you will use most. The PostgreSQL documentation, chapter "Functions and Operators", is the complete reference.

## String Functions {#c7-string-functions}

String functions transform, measure and search text. These are the ones used daily:

| Function | Example | Result |
|---|---|---|
| `length(s)` | `length('héllo')` | `5` (characters, not bytes) |
| `octet_length(s)` | `octet_length('héllo')` | `6` (bytes in UTF-8) |
| `lower(s)`, `upper(s)` | `upper('ab')` | `AB` |
| `initcap(s)` | `initcap('ada lovelace')` | `Ada Lovelace` |
| `trim(s)`, `ltrim`, `rtrim` | `trim('  hi  ')` | `hi` |
| `substring(s FROM start FOR len)` | `substring('postgres' FROM 1 FOR 4)` | `post` |
| `left(s, n)`, `right(s, n)` | `right('order-42', 2)` | `42` |
| `position(sub IN s)` | `position('@' IN 'a@b.com')` | `2` (1-based; `0` if absent) |
| `replace(s, from, to)` | `replace('a-b-c', '-', '/')` | `a/b/c` |
| `split_part(s, delim, n)` | `split_part('a@b.com', '@', 2)` | `b.com` |
| `lpad(s, len, fill)` | `lpad('7', 3, '0')` | `007` |
| `concat(a, b, ...)` | `concat('a', NULL, 'b')` | `ab` |
| `concat_ws(sep, a, b, ...)` | `concat_ws(', ', 'x', NULL, 'y')` | `x, y` |
| `format(fmt, ...)` | `format('%s has %s', 'bob', 2)` | `bob has 2` |

Positions in SQL strings start at **1**, not 0 as in Java. `split_part` also accepts a negative `n` to count from the end, since PostgreSQL 14.

**NULL handling differs between concatenation methods.** The `||` operator returns NULL if either side is NULL (`'a' || NULL` is NULL), while `concat` and `concat_ws` skip NULL arguments. When building display strings from optional columns such as a middle name, `concat_ws(' ', first, middle, last)` avoids double spaces and NULL results.

String functions earn their place in aggregation when the grouping key is buried inside a value. Counting sign-ups by email domain:

```sql
SELECT lower(split_part(email, '@', 2)) AS domain, COUNT(*)
FROM users
GROUP BY 1
ORDER BY 2 DESC;
```

The `lower` matters: without it, `Gmail.com` and `gmail.com` would be different groups. Normalising case and whitespace before grouping is the most common use of string functions in reports.

The string **aggregate** is `string_agg(expr, delimiter ORDER BY ...)`, which concatenates the values of a group into one string:

```sql
SELECT customer, string_agg(status, ', ' ORDER BY id) AS statuses
FROM orders
GROUP BY customer
ORDER BY customer;
```

```output
 customer |     statuses
----------+-------------------
 alice    | paid, paid
 bob      | paid, cancelled
 carol    | paid, refunded
 dave     | pending
```

The `ORDER BY` inside the call controls the order of the pieces; without it the order is whatever order rows arrived in, which is not guaranteed. `array_agg` is the same idea producing an array.

Two cautions. Functions applied to a column in `WHERE` usually prevent an ordinary index on that column from being used — `WHERE lower(email) = 'a@b.com'` needs an expression index on `lower(email)` (see [[c7-expression-indexes]]). And pattern matching with `LIKE` / `ILIKE` is covered in [[c7-like-ilike]]; regular expressions come later in this lesson.

## Numeric Functions {#c7-numeric-functions}

Numeric functions round, truncate and compute with numbers. They usually appear around aggregates (rounding an average for display) or inside them (bucketing values before grouping).

| Function | Example | Result |
|---|---|---|
| `round(x)` / `round(x, d)` | `round(2.345, 2)` | `2.35` |
| `trunc(x)` / `trunc(x, d)` | `trunc(2.345, 2)` | `2.34` |
| `ceil(x)`, `floor(x)` | `ceil(2.1)`, `floor(-2.1)` | `3`, `-3` |
| `abs(x)` | `abs(-7)` | `7` |
| `mod(a, b)` or `a % b` | `mod(17, 5)` | `2` |
| `div(a, b)` | `div(17, 5)` | `3` (integer quotient) |
| `power(a, b)`, `sqrt(x)` | `power(2, 10)` | `1024` |
| `greatest(...)`, `least(...)` | `greatest(3, 9, 4)` | `9` |
| `random()` | `random()` | a `double precision` in [0, 1) |

`greatest` and `least` look like `MAX` and `MIN` but work **across columns of one row**, not across rows: `greatest(price, minimum_price)` picks the larger of two columns for each row. In PostgreSQL they ignore NULL arguments (some other databases return NULL instead).

**Rounding depends on the type.** For `numeric`, `round` rounds halves away from zero: `round(2.5)` is `3` and `round(-2.5)` is `-3`. For `double precision`, PostgreSQL uses the platform's rounding, which on common platforms rounds halves to even: `round(2.5::float8)` is `2`. And the two-argument form `round(x, d)` exists only for `numeric`; calling it on a `double precision` value fails with `function round(double precision, integer) does not exist`, so cast first: `round(AVG(rating)::numeric, 2)`. (`AVG` of an integer column already returns `numeric`, so `round(AVG(amount), 2)` works directly.)

**Integer division truncates.** `SUM(paid) / COUNT(*)` between two integers gives an integer, so a ratio of 2 out of 3 comes out as 0. Make one side `numeric` first:

```sql
SELECT region,
       ROUND(100.0 * COUNT(*) FILTER (WHERE status = 'paid') / COUNT(*), 1) AS paid_pct
FROM orders GROUP BY region ORDER BY region;
```

```output
 region | paid_pct
--------+----------
 EU     |     66.7
 US     |     50.0
```

`100.0` is a `numeric` literal, which makes the whole expression `numeric`. EU has 2 paid out of 3 (66.67 %), US 2 of 4.

Bucketing with numeric functions turns a continuous value into groups. `floor(amount / 100) * 100` maps 120 and 180 to 100, and 250 to 200, so `GROUP BY floor(amount / 100) * 100` produces a simple histogram of order sizes. For equal-width buckets between bounds, PostgreSQL also has `width_bucket(x, low, high, count)`.

Division by zero raises `ERROR:  division by zero`. When a denominator can be zero (a group with no qualifying rows), `NULLIF(denominator, 0)` turns it into NULL and the result becomes NULL instead of an error.

## Date/Time Functions & date_trunc {#c7-date-functions}

Time is the most common grouping axis in reporting: sales per day, sign-ups per week, errors per minute. PostgreSQL's date/time functions get the current time, pull fields out of timestamps, do calendar arithmetic, and — most importantly for aggregation — **truncate** timestamps to the start of a period so that all rows in the same period share one grouping value. This section assumes the types from [[c7-date-time-types]] and the `timestamp` / `timestamptz` distinction from [[c7-timestamp-time-zone]].

### Current time

`now()` (same as `current_timestamp`) returns the start time of the **current transaction** as `timestamptz`, so every call within one transaction returns the same value — useful for consistent `created_at` values in one batch. `clock_timestamp()` returns the actual time at the moment of the call. `current_date` gives today's date in the session time zone.

### date_trunc

`date_trunc(field, source)` rounds a timestamp **down** to the start of the given unit: `'minute'`, `'hour'`, `'day'`, `'week'`, `'month'`, `'quarter'`, `'year'` and others.

```sql
SELECT date_trunc('month', timestamp '2026-04-11 16:45') AS month_start,
       date_trunc('week',  timestamp '2026-04-11 16:45') AS week_start,
       date_trunc('hour',  timestamp '2026-04-11 16:45') AS hour_start;
```

```output
     month_start     |     week_start      |     hour_start
---------------------+---------------------+---------------------
 2026-04-01 00:00:00 | 2026-04-06 00:00:00 | 2026-04-11 16:00:00
```

Weeks start on **Monday** (ISO 8601); 11 April 2026 is a Saturday, so its week began on Monday 6 April. Because every timestamp in April truncates to the same `2026-04-01 00:00:00`, grouping by `date_trunc('month', created_at)` puts all April rows in one group, as the `GROUP BY` section showed. The result keeps the input type, so it still sorts chronologically — unlike a formatted string such as `'Apr 2026'`, which sorts alphabetically.

**Time zones matter for `timestamptz`.** Truncating a `timestamptz` to a day happens in the session's `TimeZone` setting. An order at `2026-03-01 23:30+00` belongs to 1 March in UTC but to 2 March in Asia/Tokyo. A daily report run from two servers with different `TimeZone` settings can disagree. Since PostgreSQL 12 you can name the zone explicitly: `date_trunc('day', created_at, 'Europe/Berlin')`, or set the session zone deliberately before reporting.

### Extracting fields

`EXTRACT(field FROM source)` returns one component: `year`, `month`, `day`, `hour`, `dow` (day of week, Sunday = 0), `isodow` (Monday = 1 … Sunday = 7), `week`, `quarter`, and `epoch` (seconds since 1970-01-01 00:00 UTC). Since PostgreSQL 14 `EXTRACT` returns `numeric`; the older `date_part(text, source)` returns `double precision`.

`EXTRACT` and `date_trunc` answer different questions. `GROUP BY EXTRACT(month FROM created_at)` merges March 2025 and March 2026 into one group "3" — right for "which month of the year is busiest?", wrong for a timeline. `date_trunc('month', ...)` keeps the year, so it is the right choice for time series.

### Arithmetic and formatting

Adding an `interval` moves a timestamp: `created_at + interval '30 days'`. Subtracting two timestamps gives an `interval`; subtracting two `date`s gives an integer number of days. `age(a, b)` returns a symbolic interval in years, months and days (`age(date '2026-04-11', date '2024-01-01')` is `2 years 3 mons 10 days`). Month arithmetic is calendar-aware: `date '2026-01-31' + interval '1 month'` gives `2026-02-28`.

`to_char(ts, 'YYYY-MM')` formats a timestamp as text for display. Use it in the final `SELECT`, not as the grouping key in a time series, for the sorting reason above.

### Filling gaps

`GROUP BY` produces no row for a day with no orders, so a chart drawn from the result skips days and misleads. Generate the full list of periods with `generate_series` and left-join the aggregate onto it:

```sql
SELECT d::date AS day, COALESCE(t.orders, 0) AS orders
FROM generate_series(timestamptz '2026-03-01', timestamptz '2026-03-05', interval '1 day') AS d
LEFT JOIN (
    SELECT date_trunc('day', created_at) AS day, COUNT(*) AS orders
    FROM orders GROUP BY 1
) t ON t.day = d
ORDER BY day;
```

```output
    day     | orders
------------+--------
 2026-03-01 |      1
 2026-03-02 |      2
 2026-03-03 |      0
 2026-03-04 |      0
 2026-03-05 |      0
```

(With the session `TimeZone` set to UTC.) For efficient time filtering, write half-open ranges on the raw column — `created_at >= '2026-03-01' AND created_at < '2026-04-01'` — rather than `date_trunc('month', created_at) = '2026-03-01'`, because the former can use an index on `created_at` and the latter cannot (without an expression index).

## Regular Expressions {#c7-regex-functions}

A **regular expression** (regex) is a pattern that describes a set of strings: `^[0-9]{5}$` means "exactly five digits", `@example\.com$` means "ends with @example.com". `LIKE` only knows `%` and `_`; regular expressions can express character classes, repetition, alternatives and anchors. PostgreSQL implements POSIX-style regular expressions (with many Perl-like extensions such as `\d` and `\w`).

### Matching operators

| Operator | Meaning | Example |
|---|---|---|
| `~` | matches, case-sensitive | `'ORD-123' ~ '^ORD-\d+$'` is `true` |
| `~*` | matches, case-insensitive | `'ord-123' ~* '^ORD-'` is `true` |
| `!~`, `!~*` | does not match | `'abc' !~ '\d'` is `true` |

Unlike `LIKE`, a regex matches **anywhere in the string** unless you anchor it with `^` (start) and `$` (end). `'abc123' ~ '\d'` is true because a digit appears somewhere. PostgreSQL 15 added `regexp_like(s, pattern)` as a function form of the same test.

### Extracting and replacing

| Function | Example | Result |
|---|---|---|
| `substring(s FROM pattern)` | `substring('order-42-x' FROM '\d+')` | `42` |
| `regexp_match(s, pattern)` | `regexp_match('k=v', '(\w+)=(\w+)')` | `{k,v}` (a `text[]`) |
| `regexp_matches(s, pattern, 'g')` | `regexp_matches('a1b2', '\d', 'g')` | two rows: `{1}`, `{2}` |
| `regexp_replace(s, pattern, repl [, flags])` | `regexp_replace('a  b   c', '\s+', ' ', 'g')` | `a b c` |
| `regexp_split_to_table(s, pattern)` | `regexp_split_to_table('a,b;c', '[,;]')` | rows `a`, `b`, `c` |
| `regexp_count(s, pattern)` (15+) | `regexp_count('banana', 'a')` | `3` |

`substring(s FROM pattern)` returns the part that matched, or, if the pattern contains a parenthesised group, the text of the first group. `regexp_match` (PostgreSQL 10+) returns all capture groups of the first match as an array, or NULL if nothing matched. `regexp_replace` replaces **only the first** match unless you pass the `'g'` (global) flag — forgetting it is the most common regex bug in SQL. The `'i'` flag makes any of these functions case-insensitive.

In aggregation, regexes extract a grouping key from messy text. Counting log lines by HTTP status code:

```sql
SELECT substring(line FROM ' (\d{3}) ') AS status_code, COUNT(*)
FROM access_log
GROUP BY 1
ORDER BY 2 DESC;
```

They are also common in data-quality checks: `SELECT COUNT(*) FROM users WHERE email !~ '^[^@\s]+@[^@\s]+\.[^@\s]+$'` counts addresses that do not even look like an email.

Two cautions. In `E'...'` escape-string literals a backslash must be doubled; in ordinary `'...'` literals (with the default `standard_conforming_strings = on`) write `'\d'` as shown. And a regex predicate in `WHERE` cannot use an ordinary B-tree index; on large tables it scans every row unless you add a trigram index from the `pg_trgm` extension, which supports `~` and `~*`. `SIMILAR TO` is a third, SQL-standard pattern syntax that mixes `LIKE` and regex; it is rarely worth learning when `~` is available.

## GROUPING SETS, ROLLUP & CUBE {#c7-grouping-sets}

Reports often need **subtotals** alongside detail: revenue per region and status, plus a total per region, plus a grand total. With plain `GROUP BY` that takes three queries glued together with `UNION ALL`, scanning the table three times. **Grouping sets** compute several groupings in one query.

### GROUPING SETS

`GROUP BY GROUPING SETS ((a, b), (a), ())` means "group by (a, b), and also by (a) alone, and also by nothing" — each set produces its own rows, and columns not in a set are NULL in those rows. The empty set `()` is the grand total.

```sql
SELECT region, status, SUM(amount) AS total
FROM orders
GROUP BY GROUPING SETS ((region, status), (region), ())
ORDER BY region, status;
```

```output
 region |  status   | total
--------+-----------+-------
 EU     | paid      |   200
 EU     | refunded  |   100
 EU     |           |   300
 US     | cancelled |    50
 US     | paid      |   500
 US     | pending   |    90
 US     |           |   640
        |           |   940
```

The rows with an empty `status` are the region subtotals (EU 200 + 100 = 300; US 50 + 500 + 90 = 640), and the row with both empty is the grand total, 940. (In PostgreSQL, `ORDER BY` puts NULLs last in ascending order by default, which conveniently places each subtotal after its details.)

### ROLLUP

That exact pattern — a hierarchy from most detailed to the grand total — is so common it has a shorthand. `ROLLUP (a, b, c)` means `GROUPING SETS ((a, b, c), (a, b), (a), ())`. The query above can be written `GROUP BY ROLLUP (region, status)` with identical output. The order of the columns matters: `ROLLUP (region, status)` gives region subtotals, while `ROLLUP (status, region)` gives status subtotals. Use `ROLLUP` for natural hierarchies: year → month → day, country → city, category → product.

### CUBE

`CUBE (a, b)` produces **every combination**: `GROUPING SETS ((a, b), (a), (b), ())`. For `CUBE (region, status)` that adds per-status totals across regions to the output above — cancelled 50, paid 700, pending 90, refunded 100 — each with an empty `region`. A cube of *n* columns has 2^n grouping sets, so it grows quickly; use it for cross-tab reports where both dimensions need totals.

### Telling subtotals from real NULLs

There is an ambiguity: an empty `status` could mean "subtotal over all statuses" or "a group of rows whose status really is NULL". The `GROUPING()` function resolves it. `GROUPING(col)` returns 1 if `col` was *not* part of the current row's grouping set (so the NULL is a subtotal placeholder) and 0 if it was. With several arguments it returns a bitmask.

```sql
SELECT CASE WHEN GROUPING(region) = 1 THEN 'ALL' ELSE region END AS region,
       CASE WHEN GROUPING(status) = 1 THEN 'ALL' ELSE status END AS status,
       SUM(amount) AS total
FROM orders
GROUP BY ROLLUP (region, status)
ORDER BY GROUPING(region), region, GROUPING(status), status;
```

```output
 region |  status   | total
--------+-----------+-------
 EU     | paid      |   200
 EU     | refunded  |   100
 EU     | ALL       |   300
 US     | cancelled |    50
 US     | paid      |   500
 US     | pending   |    90
 US     | ALL       |   640
 ALL    | ALL       |   940
```

Ordering by `GROUPING(...)` places the subtotal rows deliberately instead of relying on NULL ordering. You cannot write `COALESCE(status, 'ALL')` safely when the column itself may contain NULLs, which is exactly why `GROUPING()` exists.

Grouping sets have been in PostgreSQL since 9.5. Internally the planner computes them with one or more sort passes or hash tables (`MixedAggregate` in `EXPLAIN`), which is usually much cheaper than separate queries. `HAVING` applies to every grouping set's rows, and aggregates such as `AVG` are computed correctly at each level from the underlying rows — a subtotal of averages is not the average of the averages, and grouping sets get that right automatically.

## In real systems

Aggregation is the backbone of admin dashboards, billing, analytics endpoints and monitoring. A few patterns recur.

**Dashboards and APIs.** An endpoint such as `GET /admin/stats?from=…&to=…` maps to one aggregate query with `WHERE created_at >= ? AND created_at < ?`, `GROUP BY date_trunc('day', created_at)` and several `FILTER`ed counts. In Spring Data JPA this is a `@Query` returning an interface or record projection; with JDBC it is a `ResultSetExtractor`. Return the aggregated rows, never the raw ones.

**Join grain.** The most expensive aggregate bug in production is double counting. Suppose each order has several `order_items`. Joining orders to items and then summing `orders.amount` counts each order once *per item*:

```sql
-- Wrong: an order with 3 items contributes its amount 3 times
SELECT o.customer, SUM(o.amount)
FROM orders o JOIN order_items i ON i.order_id = o.id
GROUP BY o.customer;
```

The join changed the **grain** (what one row represents) from "one order" to "one order item". Fix it by aggregating at the right grain first — sum items per order in a subquery, then join — or by summing a column that lives at the item grain. Whenever a total looks too large, check whether a join multiplied the rows. [[c7-join-cardinality]] covers this in depth.

**Indexes.** Indexes help aggregation mostly through `WHERE`: an index on `(status, created_at)` lets the query read only the relevant rows. A B-tree index on the grouping column can feed a `GroupAggregate` in sorted order, and a covering index (see [[c7-covering-indexes]]) can let PostgreSQL answer from the index alone. An aggregate over most of a large table still reads most of it.

**Precomputation.** When the same heavy aggregate runs on every page load, compute it ahead of time: a [[c7-materialized-views|materialized view]] refreshed on a schedule, a summary table maintained by a job ("daily_revenue"), or an analytics store built for scans. Exact `COUNT(DISTINCT user_id)` over billions of rows is expensive enough that analytics systems use approximate algorithms such as HyperLogLog instead.

## Trade-offs and alternatives

| Approach | Strengths | Costs | Use when |
|---|---|---|---|
| Aggregate in SQL | One scan, little data over the network, consistent NULL rules | Heavy queries compete with transactional load | Almost always, for reports and stats |
| Aggregate in application code | Arbitrary logic, easy to unit test | Moves every row over the network; NULL handling re-implemented | Small data sets, or logic SQL cannot express |
| Materialized view / summary table | Instant reads | Stale between refreshes; refresh cost | Expensive aggregates read often |
| Window functions | Aggregate *alongside* detail rows | Does not reduce row count | Running totals, rankings, "share of group" |
| Analytics database | Built for scans over huge data | Another system to run and sync | Large-scale analytics |

Window functions are the main alternative inside SQL. `SUM(amount) OVER (PARTITION BY customer)` computes the same per-customer total as `GROUP BY customer` but keeps every order row, attaching the total to each. Choose `GROUP BY` when you want one row per group and a window function when you need detail and summary together; see [[c7-window-functions]].

## Common mistakes

> [!MISTAKE] Selecting a column that is neither grouped nor aggregated
> `SELECT customer, amount FROM orders GROUP BY customer` fails because each group has several amounts. Decide what you want — `SUM(amount)`, `MAX(amount)`, or the row with the maximum via `DISTINCT ON` — and write that.

**Aggregate in `WHERE`.** `WHERE SUM(amount) > 200` is an error; aggregates exist only after grouping. Use `HAVING`.

**Filtering rows in `HAVING`.** `HAVING status = 'paid'` either errors (status not grouped) or filters too late. Row conditions belong in `WHERE`, and they change the result: filtering before grouping excludes rows from the totals, filtering after excludes whole groups.

**Assuming `COUNT(col)` counts rows.** It counts non-NULL values. After a `LEFT JOIN`, that is exactly what makes `COUNT(o.id)` correct and `COUNT(*)` wrong.

**Treating NULL as zero in `AVG`.** `AVG` divides by the number of non-NULL values. If missing means zero, use `AVG(COALESCE(x, 0))`.

**Forgetting `SUM` of nothing is NULL.** Wrap in `COALESCE(SUM(x), 0)` before doing arithmetic or showing it to users.

**Integer division in ratios.** `COUNT(*) FILTER (...) / COUNT(*)` is integer division and usually returns 0. Multiply by `100.0` or cast to `numeric` first.

**Grouping by `EXTRACT(month ...)` for a timeline.** It merges the same month of different years. Use `date_trunc('month', ...)`.

**Inflated totals after a join.** Check the grain of the joined rows before summing.

## Interview perspective

**"What is the difference between `WHERE` and `HAVING`?"** `WHERE` filters rows before grouping and cannot reference aggregates; `HAVING` filters groups after aggregation. A strong answer adds that row conditions should go in `WHERE` for efficiency, and walks the logical order FROM → WHERE → GROUP BY → HAVING → SELECT → ORDER BY.

**"`COUNT(*)` versus `COUNT(column)`?"** Rows versus non-NULL values. Mention `COUNT(DISTINCT ...)` and the `LEFT JOIN` case to show you know when it matters.

**"Find the top 3 customers by revenue last month."** `WHERE` with a half-open date range, `GROUP BY customer`, `ORDER BY SUM(amount) DESC LIMIT 3`. Interviewers follow up with ties — `LIMIT 3` drops the fourth customer with an equal total; `FETCH FIRST 3 ROWS WITH TIES` or a `RANK()` window function keeps them.

**"Why might this revenue report be too high?"** The intended answer is join grain: a one-to-many join repeats parent rows. Explain how you would detect it (compare `COUNT(*)` with `COUNT(DISTINCT o.id)`) and fix it (aggregate before joining).

**Follow-ups** often include: how to count several conditions in one pass (`FILTER`), how to get subtotals (`ROLLUP`), how to find the row holding a maximum (`DISTINCT ON` or a window function), and how to speed up a slow aggregate (index the `WHERE` columns, precompute with a materialized view, approximate distinct counts).

## Practice

1. Using the `orders` table, return each region's number of distinct customers and the average order amount rounded to 2 decimals.
2. List customers with at least two orders where at least one is not `paid`. (Hint: `HAVING COUNT(*) >= 2 AND COUNT(*) FILTER (WHERE status <> 'paid') >= 1`.)
3. Predict the output of `SELECT AVG(discount), SUM(discount) / COUNT(*) FROM orders` and explain why the two columns differ (one is `numeric` 35/3; the other is integer division 35/7).
4. Produce monthly revenue per region with region subtotals and a grand total using `ROLLUP`, labelling subtotal rows with `GROUPING()`.
5. Given a `users(email text)` table, count users per lower-cased domain and show only domains with more than 10 users.
6. Write a query that returns one row per day of March 2026 with the number of orders, including days with zero.

```quiz
Q: On the `orders` table, what does `SELECT COUNT(discount), AVG(discount) FROM orders` return, given discounts 10, NULL, 20, NULL, NULL, 5, NULL?
- [ ] 7 and 5
- [x] 3 and about 11.67
- [ ] 7 and about 11.67
- [ ] 3 and 5
> Both aggregates skip NULLs. `COUNT(discount)` counts the three non-NULL values, and `AVG` divides their sum (35) by that same count of three. The answer "7 and 5" would require treating NULL as zero, which aggregates never do on their own.
```

```quiz
Q: Where must the condition "only customers whose total exceeds 200" go?
- [ ] In `WHERE`, because it filters customers
- [x] In `HAVING`, because it tests an aggregate that exists only after grouping
- [ ] In `GROUP BY`, as `GROUP BY customer, SUM(amount) > 200`
- [ ] In `FILTER`, as `SUM(amount) FILTER (WHERE amount > 200)`
> The total is `SUM(amount)` per customer, which is computed after grouping, so only `HAVING` can test it; PostgreSQL rejects aggregates in `WHERE`. The `FILTER` version answers a different question: it sums only individual orders above 200.
```

```quiz
Q: A query has no GROUP BY: `SELECT SUM(amount) FROM orders WHERE status = 'shipped'`. No order is shipped. What comes back?
- [ ] Zero rows
- [ ] One row containing 0
- [x] One row containing NULL
- [ ] An error
> An aggregate without `GROUP BY` always returns exactly one row, and `SUM` over no rows is NULL, not 0. Zero rows is what you get when the same query has a `GROUP BY`, because no groups are formed. Use `COALESCE(SUM(amount), 0)` if you need 0.
```

```quiz
Q: Why use `GROUPING(status)` instead of `COALESCE(status, 'ALL')` to label ROLLUP subtotal rows?
- [ ] `COALESCE` is not allowed in a grouped query
- [x] `status` might genuinely contain NULLs, and `COALESCE` cannot tell those groups from subtotal rows
- [ ] `GROUPING` is faster to evaluate
- [ ] `ROLLUP` rows do not contain NULL
> Subtotal rows show NULL in the columns that were rolled up, but a real group of NULL statuses also shows NULL. `GROUPING(status)` returns 1 only when the column was left out of the grouping set, so it identifies subtotals reliably.
```

## Quick revision {#quick-revision}

- Logical order: FROM → WHERE → GROUP BY → aggregates → HAVING → SELECT → ORDER BY → LIMIT.
- `COUNT(*)` counts rows; `COUNT(x)` counts non-NULL `x`; `COUNT(DISTINCT x)` counts distinct non-NULL values. `COUNT` returns `bigint`, never NULL.
- `SUM(int)` → `bigint`, `SUM(bigint)` → `numeric`; `AVG(int)` → `numeric`. Round for display: `ROUND(AVG(x), 2)`.
- All aggregates except `COUNT(*)` skip NULLs. `AVG` divides by the non-NULL count. `SUM`/`AVG`/`MIN`/`MAX` of nothing → NULL; use `COALESCE(..., 0)`.
- No `GROUP BY` → always one row. `GROUP BY` over no rows → zero rows.
- `MIN`/`MAX` work on any ordered type; text order follows collation; with a B-tree index and no `GROUP BY` they read one index entry. Use `bool_or`/`bool_and` for booleans.
- Grouping rule: selected expressions must be grouped or aggregated; PostgreSQL allows other columns when grouping by the primary key.
- `GROUP BY` never creates empty groups; NULLs form one group. Fill gaps with `generate_series` + `LEFT JOIN`.
- `WHERE` filters rows (no aggregates); `HAVING` filters groups (aggregates allowed, no `SELECT` aliases).
- `agg(...) FILTER (WHERE cond)` — conditional aggregate per column; portable form `SUM(CASE WHEN cond THEN x END)`.
- Strings: positions are 1-based; `||` with NULL gives NULL, `concat`/`concat_ws` skip NULL; `string_agg(x, ', ' ORDER BY y)`.
- Numbers: `round(numeric, d)` only for `numeric`; numeric halves round away from zero; integer division truncates; `NULLIF(d, 0)` avoids division by zero.
- Dates: `date_trunc` for time series (keeps the year, sorts correctly); `EXTRACT` for "month of year"; `timestamptz` truncation uses the session `TimeZone` unless a zone is given (PG 12+).
- Regex: `~`, `~*`, `!~`; unanchored by default; `regexp_replace` needs `'g'` for all matches; `regexp_match` returns `text[]`.
- `ROLLUP(a,b)` = sets (a,b),(a),(); `CUBE(a,b)` adds (b); `GROUPING(col) = 1` marks a subtotal row.
- Joins can multiply rows: check grain before `SUM`.

## Key takeaways {#key-takeaways}

- Aggregation lets the database summarise data in one scan, so the application receives answers, not rows.
- `WHERE` decides which rows enter the groups; `HAVING` decides which groups leave. Put row conditions in `WHERE`.
- Every aggregate except `COUNT(*)` ignores NULLs, and most return NULL for empty input — decide explicitly whether NULL means zero.
- Every selected column must be grouped or aggregated; when you need the row that holds a maximum, use `DISTINCT ON` or a window function.
- `FILTER` computes several conditional aggregates in one pass; `ROLLUP`, `CUBE` and `GROUPING SETS` add subtotals without extra queries.
- Group by derived keys with scalar functions — `date_trunc` for time, `lower`/`split_part` for text, `floor` for buckets — and normalise values before grouping.
- When a total looks too large, suspect a join that changed the grain.
