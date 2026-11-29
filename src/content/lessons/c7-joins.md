---
summary: Learn how SQL joins combine rows from several tables and how set operations stack the results of whole queries, so you can assemble normalised data correctly, predict exactly which rows come back, and avoid the silent duplicate and missing-row bugs that joins are famous for.
difficulty: intermediate
minutes: 75
objectives:
  - Predict the exact result of INNER, LEFT, RIGHT, FULL, CROSS and self joins on small tables
  - Explain why moving a predicate from ON to WHERE changes an outer join, and choose the right place for it
  - Diagnose duplicated rows and inflated aggregates caused by one-to-many joins, and fix them
  - Use LATERAL joins for per-row subqueries such as "top N per group"
  - Compare UNION, UNION ALL, INTERSECT and EXCEPT, including duplicate handling and type rules
---

## Introduction

A well-designed relational schema stores each fact once. Customers live in `customer`, orders
live in `orders`, and an order points at its customer through a `customer_id` column (a
[[c7-foreign-key|foreign key]]). That is good for correctness — a customer's name is changed in
one place — but no screen in an application shows "an order" without the customer's name next to
it. Somewhere the pieces have to be put back together.

A **join** does that inside the database. You name two tables and a rule for which rows belong
together, and PostgreSQL produces wider rows that contain columns from both. A **set
operation** (`UNION`, `INTERSECT`, `EXCEPT`) does something different: it takes the results of two
whole queries with the same shape and stacks, intersects or subtracts them, producing a taller
result rather than a wider one.

Both are everyday SQL, and both have sharp edges. A join can quietly drop the rows you wanted to
keep, or multiply rows so that a `sum()` doubles. A `UNION` can silently remove duplicates you
meant to count. This lesson teaches each join type and each set operation on one small dataset,
so every result can be checked by eye, and then the bugs that catch working engineers.

All SQL targets PostgreSQL 16. The outputs below were checked by running the same statements on
the same data in SQLite 3.54, which follows the standard semantics for every query shown except
`LATERAL`, `INTERSECT ALL` and `EXCEPT ALL`; those results were worked out by hand from the
PostgreSQL documentation. The output is shown in `psql`'s table format.

## Before you start

- [[c7-select-projection]] and [[c7-where]] — reading a `SELECT ... FROM ... WHERE` query.
- [[c7-null-three-valued-logic]] — `NULL = NULL` is unknown, not true. Outer joins create
  `NULL`s, so this matters throughout.
- [[c7-foreign-key]] — what a foreign key column is.
- [[c7-group-by]] and [[c7-count-sum-avg]] help for the section on duplicate rows.

## The intuition

Think of a join as a two-step thought experiment (the database is far smarter about *how* it
runs it, but the result is always the same as this):

1. Pair **every** row of the left table with **every** row of the right table. With 4 customers
   and 5 orders that is 20 candidate pairs.
2. Keep only the pairs for which the **join condition** — the expression after `ON` — is true.

That is an **inner join**. **Outer joins** add a third step: any row from the preserved side that
found no partner at all is added back once, with `NULL` in every column of the other side.

Set operations are simpler to picture: line up the rows of query A and the rows of query B in one
column, then keep all of them (`UNION ALL`), the distinct ones (`UNION`), the ones in both
(`INTERSECT`) or the ones only in A (`EXCEPT`).

```mermaid title="Joins widen rows; set operations stack them"
flowchart LR
  A["customer rows"] --> J["JOIN ... ON condition"]
  B["orders rows"] --> J
  J --> W["wider rows: customer columns + order columns"]
  Q1["query A rows"] --> S["UNION / INTERSECT / EXCEPT"]
  Q2["query B rows"] --> S
  S --> T["same columns, rows combined"]
```

### The running example

Every example in this lesson uses these tables. Note the awkward cases on purpose: Cy has no
orders, order 104 is a guest checkout with no customer, and Dee's only order is still open.

```sql title="seed.sql"
CREATE TABLE customer (
  id   integer PRIMARY KEY,
  name text NOT NULL
);

CREATE TABLE orders (
  id          integer PRIMARY KEY,
  customer_id integer REFERENCES customer (id),  -- NULL = guest checkout
  total       integer NOT NULL,
  status      text NOT NULL
);

INSERT INTO customer VALUES (1, 'Ana'), (2, 'Ben'), (3, 'Cy'), (4, 'Dee');
INSERT INTO orders VALUES
  (101, 1,    50, 'paid'),
  (102, 1,    20, 'open'),
  (103, 2,    75, 'paid'),
  (104, NULL, 10, 'paid'),
  (105, 4,    40, 'open');
```

| customer | orders it owns |
|---|---|
| 1 Ana | 101 (paid), 102 (open) |
| 2 Ben | 103 (paid) |
| 3 Cy | none |
| 4 Dee | 105 (open) |
| no customer | 104 (paid, guest) |

## INNER JOIN {#c7-inner-join}

An **inner join** returns one combined row for every pair of rows — one from each table — that
satisfies the join condition. Rows that match nothing on the other side do not appear at all.
It is the default kind of join: writing plain `JOIN` means `INNER JOIN`.

```sql title="inner.sql"
SELECT c.name, o.id AS order_id, o.total
FROM customer c
INNER JOIN orders o ON o.customer_id = c.id
ORDER BY o.id;
```

```output
 name | order_id | total
------+----------+-------
 Ana  |      101 |    50
 Ana  |      102 |    20
 Ben  |      103 |    75
 Dee  |      105 |    40
(4 rows)
```

Walk through it. `customer c` and `orders o` give each table a short **alias**, which you then use
to say which table a column comes from (`c.id`, `o.id` — both tables have an `id`, so an
unqualified `id` would be an "ambiguous column" error). The condition `o.customer_id = c.id`
pairs each order with the customer it points to.

Now check what is missing. **Cy** is gone because no order has `customer_id = 3`. **Order 104**
is gone because its `customer_id` is `NULL`, and `NULL = 1` (or any value) is unknown, not true —
`NULL`s never satisfy an equality join condition. And **Ana appears twice**, once per order. A
join does not "attach a list of orders" to a customer; it produces one flat row per matching
pair.

### Join conditions are any boolean expression

Most joins are **equi-joins**: the condition is equality between a foreign key and the key it
references. But `ON` accepts any boolean expression. For example, matching each order to a
discount band by range:

```sql title="non-equi.sql"
SELECT o.id, b.label
FROM orders o
JOIN discount_band b ON o.total BETWEEN b.min_total AND b.max_total;
```

This is a **non-equi join**. It is legal and sometimes exactly right, but be careful that the
ranges do not overlap, or one order will match several bands and appear several times.

### Three ways to write the same inner join

```sql title="spellings.sql"
-- 1. Explicit ON: the normal form.
SELECT c.name, o.id FROM customer c JOIN orders o ON o.customer_id = c.id;

-- 2. USING: when the column has the same name in both tables.
SELECT name, order_id FROM customer JOIN order_line USING (order_id);

-- 3. Old "comma join": the condition hides in WHERE.
SELECT c.name, o.id FROM customer c, orders o WHERE o.customer_id = c.id;
```

`USING (col)` is shorthand for `ON a.col = b.col`, and it also merges the two columns into one
output column, so `SELECT *` shows `col` only once. It works only when the names are equal,
which in our schema they are not (`customer.id` versus `orders.customer_id`).

There is also `NATURAL JOIN`, which joins on *every* pair of columns that happen to share a name.
Avoid it: adding an unrelated column such as `created_at` to both tables later silently changes
every `NATURAL JOIN` query to require matching timestamps.

The comma form produces the same result for inner joins, and the planner treats it identically.
Prefer explicit `JOIN ... ON` anyway: the join rule sits next to the table it belongs to, and
forgetting the condition is visible instead of silently producing a Cartesian product (see
[[c7-cross-join]]).

> [!NOTE] For inner joins, ON and WHERE are interchangeable
> `JOIN orders o ON o.customer_id = c.id AND o.status = 'paid'` returns exactly the same rows as
> putting `o.status = 'paid'` in `WHERE`. That stops being true for outer joins — the subject of
> [[c7-on-vs-where]].

### Joining more than two tables

Joins chain left to right. Each `JOIN` combines the result so far with one more table:

```sql title="three-tables.sql"
SELECT c.name, o.id AS order_id, p.name AS product
FROM customer c
JOIN orders o      ON o.customer_id = c.id
JOIN order_line l  ON l.order_id = o.id
JOIN product p     ON p.id = l.product_id;
```

The written order does not force an execution order for inner joins; the planner reorders them
freely (up to `join_collapse_limit`, 8 tables by default) to find a cheap plan. How it actually
executes each join — nested loop, hash join or merge join — is covered in
[[c7-nested-loop-hash-merge]].

## LEFT OUTER JOIN {#c7-left-join}

A **left outer join** (`LEFT JOIN` for short; `OUTER` is optional) returns everything an inner
join returns, **plus** every row of the left table that matched nothing, padded with `NULL` for
all of the right table's columns. The left table is the **preserved** side: none of its rows can
disappear because of the join condition.

You need it whenever the related data is optional. "List every customer and their orders" must
include customers who have not ordered yet.

```sql title="left.sql"
SELECT c.name, o.id AS order_id, o.total
FROM customer c
LEFT JOIN orders o ON o.customer_id = c.id
ORDER BY c.id, o.id;
```

```output
 name | order_id | total
------+----------+-------
 Ana  |      101 |    50
 Ana  |      102 |    20
 Ben  |      103 |    75
 Cy   |          |
 Dee  |      105 |    40
(5 rows)
```

The first four matched rows are the inner join result. Cy matched no order, so PostgreSQL adds
one row for Cy with `order_id` and `total` set to `NULL` (`psql` prints `NULL` as blank). Order
104 still does not appear: `orders` is the right side, which is not preserved.

"Left" refers only to the position in the `FROM` clause. `customer LEFT JOIN orders` preserves
customers; `orders LEFT JOIN customer` preserves orders. Swapping the tables changes the answer.

### The anti-join pattern: rows with no match

Because unmatched rows come back with `NULL`s on the right, a `LEFT JOIN` can find "left rows with
no partner":

```sql title="anti-join.sql"
SELECT c.name
FROM customer c
LEFT JOIN orders o ON o.customer_id = c.id
WHERE o.id IS NULL;
```

```output
 name
------
 Cy
(1 row)
```

Test a column that can never be `NULL` in a real match — the right table's primary key is the
safe choice. Testing a nullable column such as `o.shipped_at IS NULL` would also return customers
whose orders simply have not shipped. The same question is often written with `NOT EXISTS`,
which says the intent more directly and is planned as the same **anti-join**; see
[[c7-semi-anti-join]] and [[c7-exists]].

### Chaining left joins

Once a table has been left-joined, every later join that depends on it usually has to be a
`LEFT JOIN` too:

```sql title="chain.sql"
SELECT c.name, o.id, l.product_id
FROM customer c
LEFT JOIN orders o     ON o.customer_id = c.id
JOIN order_line l      ON l.order_id = o.id;   -- inner: undoes the LEFT JOIN
```

For Cy, `o.id` is `NULL`, so `l.order_id = o.id` is unknown and the inner join drops Cy's row.
The query behaves like an inner join from end to end. Make it `LEFT JOIN order_line`, or join
`orders` and `order_line` together inside parentheses first:
`LEFT JOIN (orders o JOIN order_line l ON l.order_id = o.id) ON o.customer_id = c.id`.

> [!MISTAKE] Counting with count(*) after a LEFT JOIN
> `count(*)` counts rows, and Cy's padded row is a row, so Cy gets 1 order. Count a column from
> the right table instead — `count(o.id)` skips `NULL`s and gives Cy 0. See
> [[c7-aggregate-null]].

```sql title="count.sql"
SELECT c.name, count(*) AS rows, count(o.id) AS orders
FROM customer c
LEFT JOIN orders o ON o.customer_id = c.id
GROUP BY c.id, c.name
ORDER BY c.id;
```

```output
 name | rows | orders
------+------+--------
 Ana  |    2 |      2
 Ben  |    1 |      1
 Cy   |    1 |      0
 Dee  |    1 |      1
(4 rows)
```

## RIGHT & FULL OUTER JOIN {#c7-right-full-join}

The SQL standard defines three outer joins, which differ only in which side is preserved:

| Join | Preserves | Unmatched rows padded with NULL on |
|---|---|---|
| `LEFT [OUTER] JOIN` | left table | right side |
| `RIGHT [OUTER] JOIN` | right table | left side |
| `FULL [OUTER] JOIN` | both tables | whichever side had no match |

`RIGHT JOIN` adds nothing that `LEFT JOIN` cannot express: `A RIGHT JOIN B` is `B LEFT JOIN A`
with the column order changed. `FULL JOIN` is genuinely different — it is the only join that can
return unmatched rows from *both* tables at once. The next two sections cover each. The
[[c7-on-vs-where]] rules apply to both: a condition in `ON` decides matching, a condition in
`WHERE` filters afterwards.

## RIGHT JOIN {#c7-right-join}

A **right outer join** returns every matched pair plus every row of the **right** table that
matched nothing, with `NULL`s for the left table's columns.

```sql title="right.sql"
SELECT c.name, o.id AS order_id, o.total
FROM customer c
RIGHT JOIN orders o ON o.customer_id = c.id
ORDER BY o.id;
```

```output
 name | order_id | total
------+----------+-------
 Ana  |      101 |    50
 Ana  |      102 |    20
 Ben  |      103 |    75
      |      104 |    10
 Dee  |      105 |    40
(5 rows)
```

Now every order appears, including guest order 104 with an empty `name`, and Cy (who has no
order) is absent. The rows are identical to:

```sql title="as-left.sql"
SELECT c.name, o.id AS order_id, o.total
FROM orders o
LEFT JOIN customer c ON c.id = o.customer_id
ORDER BY o.id;
```

Most teams write only `LEFT JOIN`. Reading a query top to bottom, the first table is "the thing
we are listing", and every `LEFT JOIN` after it attaches optional details. Mixing `LEFT` and
`RIGHT` in one query forces the reader to track which side is preserved at each step. `RIGHT
JOIN` is occasionally handy when you append one more table to the end of a long existing query
and want it to be the preserved side without rewriting the `FROM` clause — but rewriting is
usually clearer.

## FULL JOIN {#c7-full-join}

A **full outer join** returns every matched pair, plus every unmatched row from the left table
(padded on the right) **and** every unmatched row from the right table (padded on the left). No
row from either table is lost.

```sql title="full.sql"
SELECT c.name, o.id AS order_id, o.total
FROM customer c
FULL JOIN orders o ON o.customer_id = c.id
ORDER BY c.id, o.id;
```

```output
 name | order_id | total
------+----------+-------
 Ana  |      101 |    50
 Ana  |      102 |    20
 Ben  |      103 |    75
 Cy   |          |
 Dee  |      105 |    40
      |      104 |    10
(6 rows)
```

Both awkward cases appear: Cy with no order and order 104 with no customer. (Ascending order puts
`NULL` last by default in PostgreSQL, which is why the guest order comes at the end.)

### Where full joins earn their place: reconciliation

`FULL JOIN` is rare in application queries but valuable for **comparing two data sets** — the
billing system's invoices against the payment provider's settlement file, yesterday's snapshot
against today's, a source table against its replica. You want three kinds of rows: in both, only
in A, only in B.

```sql title="reconcile.sql"
SELECT coalesce(i.ref, s.ref)  AS ref,
       i.amount                AS invoiced,
       s.amount                AS settled,
       CASE
         WHEN i.ref IS NULL THEN 'missing invoice'
         WHEN s.ref IS NULL THEN 'not settled'
         WHEN i.amount <> s.amount THEN 'amount differs'
         ELSE 'ok'
       END AS verdict
FROM invoice i
FULL JOIN settlement s ON s.ref = i.ref
WHERE i.ref IS NULL OR s.ref IS NULL OR i.amount <> s.amount;
```

[[c7-coalesce-nullif|`coalesce`]] picks whichever side's key is present, because on an unmatched
row one of them is `NULL`. The `WHERE` keeps only the problems. Two restrictions to know:
PostgreSQL supports `FULL JOIN` only with conditions it can run as a merge join or hash join —
in practice, equality conditions (combined with `AND`). A condition such as
`ON a.x < b.y` raises `FULL JOIN is only supported with merge-joinable or hash-joinable join
conditions`. And `FULL JOIN` cannot use a nested-loop plan, so on large inputs it needs memory
or a sort.

## CROSS JOIN {#c7-cross-join}

A **cross join** pairs every row of the left table with every row of the right table, with no
condition at all. The result is the **Cartesian product**: with *m* rows on one side and *n* on
the other, you get *m × n* rows.

```sql title="cross.sql"
CREATE TABLE size   (s text);
CREATE TABLE colour (c text);
INSERT INTO size   VALUES ('S'), ('M');
INSERT INTO colour VALUES ('red'), ('blue');

SELECT s, c
FROM size
CROSS JOIN colour
ORDER BY s, c;
```

```output
 s |  c
---+------
 M | blue
 M | red
 S | blue
 S | red
(4 rows)
```

Two sizes times two colours gives four product variants. That is the legitimate use: generating
**combinations** on purpose. Other common ones:

- Building a full grid for a report, e.g. every store × every day, then `LEFT JOIN`ing actual
  sales onto it so days with no sales show as zero instead of disappearing:
  `FROM store CROSS JOIN generate_series(date '2026-11-01', date '2026-11-30', '1 day') AS d(day)`.
- Attaching a one-row result (a configuration value, an overall total) to every row:
  `FROM orders CROSS JOIN (SELECT sum(total) AS grand FROM orders) t` lets each row compute its
  share `total * 100.0 / grand`.

`CROSS JOIN` is equivalent to `INNER JOIN ... ON true` and to the comma form `FROM a, b` with no
`WHERE` condition linking them.

> [!WARNING] Accidental Cartesian products
> Forgetting a join condition in the comma form, or writing `ON true` by mistake, turns a join
> into a cross join. Two tables of 100,000 rows produce 10 billion rows. The query does not fail;
> it runs for a very long time, may fill temporary disk, and if it feeds an aggregate the numbers
> are wildly wrong. In `EXPLAIN`, a `Nested Loop` with no `Join Filter` or index condition between
> two large inputs is the giveaway.

## Self Join {#c7-self-join}

A **self join** joins a table to itself. Nothing about the syntax is special — you list the same
table twice with two different aliases, and from then on the database treats them as two
separate inputs that happen to contain the same rows.

You need it when rows in one table refer to other rows in the same table. The classic case is an
employee table where `manager_id` points at another employee:

```sql title="self.sql"
CREATE TABLE employee (
  id         integer PRIMARY KEY,
  name       text NOT NULL,
  manager_id integer REFERENCES employee (id)
);
INSERT INTO employee VALUES (1, 'Mia', NULL), (2, 'Raj', 1), (3, 'Lena', 1), (4, 'Tom', 2);

SELECT e.name AS employee, m.name AS manager
FROM employee e
LEFT JOIN employee m ON m.id = e.manager_id
ORDER BY e.id;
```

```output
 employee | manager
----------+---------
 Mia      |
 Raj      | Mia
 Lena     | Mia
 Tom      | Raj
(4 rows)
```

Read the aliases as roles: `e` is "the employee we are listing", `m` is "the row that is that
employee's manager". The condition `m.id = e.manager_id` finds, for each `e`, the row whose `id`
equals `e`'s `manager_id`. A `LEFT JOIN` keeps Mia, who has no manager; an inner join would drop
the head of the company.

The aliases are mandatory here: with `employee` twice and no aliases, every column reference
would be ambiguous.

Other self-join shapes:

- **Comparing rows within a table** — pairs of customers in the same city:
  `FROM customer a JOIN customer b ON a.city = b.city AND a.id < b.id`. The `a.id < b.id` part
  stops a row from pairing with itself and stops each pair appearing twice (as `(Ana, Ben)` and
  `(Ben, Ana)`).
- **Finding duplicates** — rows that share an email but have different ids.
- **Previous/next row** comparisons, such as each reading against the reading before it. These
  were once done with self joins; [[c7-lag-lead|`lag()` and `lead()`]] do it in one pass and are
  usually better.

A self join follows **one** level of a hierarchy per join. "All of Mia's reports, however deep"
needs a recursive query; see [[c7-recursive-cte]].

## ON vs WHERE in Outer Joins {#c7-on-vs-where}

In an outer join, the `ON` clause and the `WHERE` clause do different jobs, and moving a
predicate from one to the other changes the result:

- **`ON` decides which rows match.** A row on the preserved side that matches nothing is still
  kept, padded with `NULL`s.
- **`WHERE` filters the joined result afterwards.** A row that fails the `WHERE` test is removed,
  whichever side it came from.

Here is the same question asked both ways — "every customer, with their paid orders":

```sql title="on.sql"
SELECT c.name, o.id AS order_id
FROM customer c
LEFT JOIN orders o ON o.customer_id = c.id AND o.status = 'paid'
ORDER BY c.id;
```

```output
 name | order_id
------+----------
 Ana  |      101
 Ben  |      103
 Cy   |
 Dee  |
(4 rows)
```

```sql title="where.sql"
SELECT c.name, o.id AS order_id
FROM customer c
LEFT JOIN orders o ON o.customer_id = c.id
WHERE o.status = 'paid'
ORDER BY c.id;
```

```output
 name | order_id
------+----------
 Ana  |      101
 Ben  |      103
(2 rows)
```

Trace the first query. The match rule is "the order belongs to this customer **and** is paid".
Ana's open order 102 fails that rule, so it is simply not a match; her paid order 101 is. Dee's
only order is open, so Dee has no match and is kept with `NULL`s. Every customer appears — which
is what the `LEFT JOIN` was for.

Trace the second. The join first produces the five-row result from the [[c7-left-join]] section.
Then `WHERE o.status = 'paid'` runs on each row. On Cy's padded row `o.status` is `NULL`, and
`NULL = 'paid'` is unknown, so the row is removed. Dee's row has `status = 'open'` and is
removed too. Any `WHERE` predicate that cannot be true when the right side is `NULL` — called
**null-rejecting** — throws away every padded row, so the `LEFT JOIN` behaves exactly like an
inner join. PostgreSQL's planner notices this and actually rewrites the plan into an inner join.

### The rule of thumb

- Conditions about **the optional (non-preserved) table** that define *which* related rows you
  want go in `ON`.
- Conditions about **the preserved table** — "only customers in India" — go in `WHERE`. Putting
  `c.country = 'IN'` in the `ON` of a `LEFT JOIN` does *not* filter customers; it only stops
  non-Indian customers from matching orders, and they all still appear with `NULL` orders.
- Conditions that are meant to inspect the padding — `WHERE o.id IS NULL` for the anti-join — go
  in `WHERE`, because the padding only exists after the join.

> [!MISTAKE] Patching it with "OR IS NULL"
> A common fix for the `WHERE` version is `WHERE o.status = 'paid' OR o.id IS NULL`. It brings Cy
> back, but not Dee: Dee did have a match in the join (order 105), so her row is not padded, and
> `'open' = 'paid'` removes it. The query now answers a strange question — "customers with paid
> orders, or with no orders at all". Move the condition into `ON` instead.

For `INNER JOIN` the two placements are equivalent, because there is no padding to protect; put
the join rule in `ON` and filters in `WHERE` for readability. For `FULL JOIN`, both sides are
preserved, so a `WHERE` test on *either* side's columns can remove padded rows.

```quiz
Q: `SELECT c.name, o.id FROM customer c LEFT JOIN orders o ON o.customer_id = c.id WHERE c.name <> 'Ben'` — which customers appear?
- [ ] Only customers with at least one order, except Ben
- [x] Ana, Cy and Dee
- [ ] All four, with Ben's order set to NULL
> The `WHERE` predicate is about the preserved table, so it filters customers as you would expect
> and does not touch the padding: Cy still appears with a `NULL` order. Only conditions on the
> *optional* table's columns in `WHERE` turn the outer join into an inner join. Putting the same
> test in `ON` would instead keep Ben with a `NULL` order.
```

## Join Cardinality & Duplicate Rows {#c7-join-cardinality}

**Join cardinality** is how many rows on one side can match a single row on the other. It
decides how many rows a join returns, and it is the cause of most "my numbers are too big" bugs.

| Relationship | Example | Rows returned per left row |
|---|---|---|
| many-to-one | order → its customer | exactly 1 (or 0) |
| one-to-many | customer → their orders | 0, 1 or many |
| many-to-many (via a link table) | order → products via `order_line` | 0, 1 or many |

Joining **towards the "one" side** never adds rows: each order has at most one customer, so
`orders JOIN customer` returns at most as many rows as there are orders. Joining **towards the
"many" side** repeats the left row once per match — that is why Ana appeared twice earlier. This
is correct behaviour, not a bug. It becomes a bug when you forget it and then aggregate, or join
two "many" sides at once.

### Fan-out: joining two one-to-many relationships

Suppose orders can have several payments and several shipments:

```sql title="fan-out.sql"
CREATE TABLE payment  (order_id integer, amount integer);
CREATE TABLE shipment (order_id integer, carrier text);
INSERT INTO payment  VALUES (101, 30), (101, 20), (103, 75);
INSERT INTO shipment VALUES (101, 'DHL'), (101, 'UPS');

SELECT o.id, sum(p.amount) AS paid
FROM orders o
JOIN payment  p ON p.order_id = o.id
JOIN shipment s ON s.order_id = o.id
GROUP BY o.id;
```

```output
 id  | paid
-----+------
 101 |  100
(1 row)
```

Order 101 was paid 30 + 20 = 50, but the query says 100. Before grouping, order 101 has 2
payments × 2 shipments = 4 joined rows, so each payment amount is counted twice. This is called
**fan-out** (or a "chasm trap"): joining a row to two independent one-to-many children produces
the product of their counts. Order 103 has also vanished, because it has no shipment and these
are inner joins.

Adding `DISTINCT` — `sum(DISTINCT p.amount)` — looks like a fix and is wrong: two separate
payments of 25 would collapse into one. The reliable fix is to **aggregate each child before
joining**, so every join is many-to-one:

```sql title="pre-aggregate.sql"
SELECT o.id,
       (SELECT sum(amount) FROM payment  p WHERE p.order_id = o.id) AS paid,
       (SELECT count(*)    FROM shipment s WHERE s.order_id = o.id) AS shipments
FROM orders o
WHERE o.id IN (101, 103)
ORDER BY o.id;
```

```output
 id  | paid | shipments
-----+------+-----------
 101 |   50 |         2
 103 |   75 |         0
(2 rows)
```

The same idea can be written as `LEFT JOIN (SELECT order_id, sum(amount) ... GROUP BY order_id)`
derived tables, or with `LATERAL` (next section). Each subquery returns at most one row per order,
so nothing multiplies.

### Spotting and preventing duplicates

- **Know the key.** Before joining, ask: "is the join column unique on the other side?" If you
  join on the other table's primary key or a [[c7-unique-constraint|unique]] column, rows cannot
  multiply. If not, they can.
- **Compare counts.** `SELECT count(*)` before and after adding a join. If joining a lookup
  table increases the count, the "lookup" key is not unique.
- **Joins on non-key columns** — names, emails without a unique constraint, dates — are the usual
  source of surprise duplicates.
- **Do not reach for `SELECT DISTINCT` to hide duplicates.** It removes the symptom, costs a sort
  or hash over the whole result, and still leaves inflated aggregates. If you only need "rows of
  A that have some match in B", use a **semi-join** (`WHERE EXISTS (...)`), which never
  duplicates A's rows; see [[c7-semi-anti-join]].

> [!INTERVIEW] "Why is my revenue doubled?"
> A strong answer names fan-out: an aggregate over a join where some row matched several rows on
> another one-to-many path. Then the fix — pre-aggregate each child to one row per key, or use
> `EXISTS` when you only need existence — and why `DISTINCT` is not a fix.

## LATERAL Joins {#c7-lateral-join}

A **lateral join** lets a subquery in the `FROM` clause refer to columns of tables that appear
before it. Think of it as a loop: for each row on the left, run the subquery with that row's
values, and join the left row to whatever the subquery returns.

Without `LATERAL`, a subquery in `FROM` is evaluated independently and cannot see its
neighbours. This fails:

```sql title="not-lateral.sql"
SELECT c.name, t.id
FROM customer c
JOIN (SELECT o.id FROM orders o WHERE o.customer_id = c.id LIMIT 2) t ON true;
```

```output
ERROR:  invalid reference to FROM-clause entry for table "c"
HINT:  There is an entry for table "c", but it cannot be referenced from this part of the query.
```

Adding the keyword makes the reference legal. Here is the classic use, **top N per group** —
each customer's two largest orders:

```sql title="lateral.sql"
SELECT c.name, t.id AS order_id, t.total
FROM customer c
LEFT JOIN LATERAL (
  SELECT o.id, o.total
  FROM orders o
  WHERE o.customer_id = c.id
  ORDER BY o.total DESC
  LIMIT 2
) t ON true
ORDER BY c.id, t.total DESC;
```

```output
 name | order_id | total
------+----------+-------
 Ana  |      101 |    50
 Ana  |      102 |    20
 Ben  |      103 |    75
 Cy   |          |
 Dee  |      105 |    40
(5 rows)
```

How to read it: for Ana (`c.id = 1`), the subquery returns orders 101 and 102, so two rows are
joined; for Ben, one; for Cy, none. `LEFT JOIN LATERAL ... ON true` keeps Cy with `NULL`s — the
`ON true` is there because the matching was already done inside the subquery, but the syntax
still requires an `ON`. Writing `CROSS JOIN LATERAL (...)` (or `, LATERAL (...)`) instead would
drop Cy, like an inner join.

### Why not something simpler?

- A **correlated scalar subquery** in the `SELECT` list can return only one column and one row.
  `LATERAL` returns any number of rows and columns.
- A **window function** with `row_number()` ([[c7-top-n-per-group]]) also solves top-N, but it
  numbers *every* order of every customer and then filters. With an index on
  `orders (customer_id, total DESC)`, the lateral version can read just the first two index
  entries per customer, which is much faster when customers have thousands of orders each and
  you want only a few. When you want most rows anyway, the window version is often cheaper.

### Other uses

- **Calling a set-returning function per row.** Functions in `FROM` are implicitly lateral, so
  `FROM orders o, jsonb_array_elements(o.items) AS item` expands each order's JSON array into
  rows without writing the keyword.
- **Reusing a computed value** in several places without repeating the expression:
  `CROSS JOIN LATERAL (SELECT o.total * 1.18 AS gross) g` then use `g.gross` in `SELECT`,
  `WHERE` and `ORDER BY`.
- **Pre-aggregating a child** per row, as in the fan-out fix:
  `LEFT JOIN LATERAL (SELECT sum(amount) AS paid FROM payment p WHERE p.order_id = o.id) pay ON true`.

> [!TIP] Lateral is a loop — index the inner lookup
> The planner usually runs a lateral subquery as a nested loop: once per outer row. Make sure the
> subquery's `WHERE` can use an index (here, on `orders.customer_id`), or each iteration scans the
> whole table.

## Set operations: combining whole queries

Joins put columns side by side. **Set operations** combine the *rows* of two queries that return
the same number of columns with compatible types. We use two small lists of cities:

```sql title="cities.sql"
CREATE TABLE store     (city text);
CREATE TABLE warehouse (city text);
INSERT INTO store     VALUES ('Pune'), ('Delhi'), ('Pune'), ('Goa');
INSERT INTO warehouse VALUES ('Pune'), ('Mumbai'), ('Delhi');
```

Note that Pune appears twice in `store` (two branches in one city).

| Operator | Keeps | Removes duplicates? |
|---|---|---|
| `UNION` | rows in A or B | yes |
| `UNION ALL` | every row of A and every row of B | no |
| `INTERSECT` | rows in both A and B | yes |
| `EXCEPT` | rows in A that are not in B | yes |
| `INTERSECT ALL` / `EXCEPT ALL` | same, counting duplicates | no (multiset rules) |

Unlike joins, set operations compare **whole rows**, and when comparing they treat two `NULL`s
as equal (the "is not distinct from" rule), so duplicate `NULL` rows collapse under `UNION`.

## UNION vs UNION ALL {#c7-union}

`UNION` returns every row that appears in the first query or the second, with **duplicates
removed** — including duplicates that were inside one input. `UNION ALL` returns every row of
both inputs as they are.

```sql title="union.sql"
SELECT city FROM store
UNION
SELECT city FROM warehouse
ORDER BY city;
```

```output
  city
--------
 Delhi
 Goa
 Mumbai
 Pune
(4 rows)
```

Pune occurs three times across the inputs (twice in `store`, once in `warehouse`) and Delhi
twice; each comes out once. The answer is "the set of cities where we have any site".

To remove duplicates, PostgreSQL must sort or hash the entire combined result (`HashAggregate`
or `Unique` over a `Sort` in `EXPLAIN`). On large inputs that costs memory, possibly a spill to
disk, and it means no row can be returned until both inputs have been read completely.

### Which one to choose

The difference is not a performance detail; the two return different answers. Choose by meaning:

- Use **`UNION`** when the question is about distinct values: "which cities have a site".
- Use **`UNION ALL`** when every row matters, or when duplicates are impossible. Combining this
  year's and last year's partitions of an events table, or `active_user` and `archived_user`
  rows that cannot overlap, should be `UNION ALL`: `UNION` would only add a pointless sort — or
  worse, silently merge two genuinely separate events that happen to have identical columns.

A useful habit: write `UNION ALL` by default, and change it to `UNION` only when you have a reason
to remove duplicates.

### Ordering and limiting

`ORDER BY` and `LIMIT` at the end apply to the **whole** combined result, not to the last query.
`ORDER BY` can name only output columns (by name or position), whose names come from the
**first** query. To sort or limit one branch, wrap it in parentheses:

```sql title="branch-limit.sql"
(SELECT city FROM store ORDER BY city LIMIT 1)
UNION ALL
(SELECT city FROM warehouse ORDER BY city LIMIT 1);
```

This returns `Delhi` from each table: two rows.

## UNION ALL {#c7-union-all}

`UNION ALL` appends the rows of the second query to the rows of the first, keeping every row,
duplicates included. It does no comparison at all, so it is the cheapest set operation: it can
stream rows from the first input before the second has even started.

```sql title="union-all.sql"
SELECT city FROM store
UNION ALL
SELECT city FROM warehouse
ORDER BY city;
```

```output
  city
--------
 Delhi
 Delhi
 Goa
 Mumbai
 Pune
 Pune
 Pune
(7 rows)
```

Seven rows: four from `store` plus three from `warehouse`. Without the `ORDER BY`, PostgreSQL
happens to return the first query's rows and then the second's, but SQL guarantees no order
without `ORDER BY`, so do not rely on it.

A very common pattern is to **tag each branch** with a literal so you still know where each row
came from:

```sql title="tagged.sql"
SELECT 'store' AS source, city FROM store
UNION ALL
SELECT 'warehouse', city FROM warehouse
ORDER BY city, source;
```

```output
  source   |  city
-----------+--------
 store     | Delhi
 warehouse | Delhi
 store     | Goa
 warehouse | Mumbai
 store     | Pune
 store     | Pune
 warehouse | Pune
(7 rows)
```

Only the first branch names the column `source`; the second branch's column names are ignored.
Tagged `UNION ALL` is how you build a single activity feed from separate tables (orders,
comments, logins), or a combined report from tables with the same shape. Wrapping it in a
subquery lets you aggregate across the branches:
`SELECT city, count(*) FROM (... UNION ALL ...) s GROUP BY city`.

> [!NOTE] Partitioning and views
> A `UNION ALL` view over several same-shaped tables was the pre-PostgreSQL 10 way to fake
> partitioning. [[c7-declarative-partitioning]] replaced it, but the planner still appends
> partitions with an `Append` node — the same node it uses for `UNION ALL`.

## INTERSECT & EXCEPT {#c7-intersect-except}

`INTERSECT` returns the rows that appear in **both** queries. `EXCEPT` returns the rows of the
first query that do **not** appear in the second (some databases, such as Oracle before 21c,
call it `MINUS`). Both remove duplicates unless you add `ALL`.

```sql title="intersect.sql"
SELECT city FROM store
INTERSECT
SELECT city FROM warehouse
ORDER BY city;
```

```output
 city
-------
 Delhi
 Pune
(2 rows)
```

```sql title="except.sql"
SELECT city FROM store
EXCEPT
SELECT city FROM warehouse
ORDER BY city;
```

```output
 city
------
 Goa
(1 row)
```

Cities with both a store and a warehouse: Delhi and Pune. Cities with a store but no warehouse:
Goa. `EXCEPT` is **not symmetric** — swapping the inputs, `warehouse EXCEPT store`, returns
`Mumbai`. To get the rows in either-but-not-both, combine both directions with `UNION`, or use
the `FULL JOIN` reconciliation pattern from [[c7-full-join]].

### The ALL variants

`INTERSECT ALL` and `EXCEPT ALL` treat inputs as **multisets** (bags) and count copies. If a row
appears *m* times in A and *n* times in B:

- `INTERSECT ALL` returns it `min(m, n)` times.
- `EXCEPT ALL` returns it `max(m − n, 0)` times.

Pune is in `store` twice and `warehouse` once, so `store INTERSECT ALL warehouse` returns Delhi
and Pune once each, and `store EXCEPT ALL warehouse` returns Goa and **one** Pune — one store
branch in Pune is "left over". (SQLite does not support the `ALL` variants, so these results
follow from the rules above rather than from a run.)

### When to use them versus joins

`EXCEPT` and `NOT EXISTS` can answer the same question. Their differences:

| | `EXCEPT` | `NOT EXISTS` / anti-join |
|---|---|---|
| Compares | entire rows (all selected columns) | whatever columns you name in the condition |
| Output | only the compared columns, deduplicated | any columns of the outer table, no dedup |
| `NULL` handling | `NULL` equals `NULL` | `NULL = NULL` is unknown, so no match |

`EXCEPT` shines for **comparing whole rows** of two same-shaped results — "which rows changed
between the staging table and production?" — `SELECT * FROM staging EXCEPT SELECT * FROM prod`
finds new and modified rows, including differences in columns that hold `NULL`, without writing a
long `ON` condition. When you need other columns of the outer table, or the comparison is on a
key only, `NOT EXISTS` is the natural tool ([[c7-semi-anti-join]]).

### Precedence

`INTERSECT` binds more tightly than `UNION` and `EXCEPT`, and `UNION` and `EXCEPT` are evaluated
left to right. So `A UNION B INTERSECT C` means `A UNION (B INTERSECT C)`. Use parentheses
whenever you mix operators; nobody should have to remember the rule.

## Set Operation Type Compatibility {#c7-set-compatibility}

For a set operation to work, the two queries must be **union-compatible**: the same number of
columns, and each pair of corresponding columns must have types PostgreSQL can resolve to one
common type. Columns are matched **by position**, never by name.

Different column counts fail immediately:

```sql title="count-mismatch.sql"
SELECT id, name FROM customer
UNION
SELECT id FROM orders;
```

```output
ERROR:  each UNION query must have the same number of columns
LINE 3: SELECT id FROM orders;
               ^
```

Types with no common type also fail:

```sql title="type-mismatch.sql"
SELECT id FROM customer
UNION
SELECT name FROM customer;
```

```output
ERROR:  UNION types integer and text cannot be matched
LINE 3: SELECT name FROM customer;
               ^
```

### How the result type is chosen

PostgreSQL applies its `UNION`/`CASE` type-resolution rules column by column (the same rules
used for the branches of a `CASE` expression and the values of a `VALUES` list):

1. If all inputs have the same type, that is the result type.
2. Untyped literals such as `'abc'` or `NULL` take on the type of the other inputs; if every
   input is an untyped literal, the result is `text`.
3. Otherwise PostgreSQL picks a type all inputs can be **implicitly** cast to, preferring the
   "preferred" type in the category. `integer` and `numeric` resolve to `numeric`; `varchar` and
   `text` resolve to `text`.
4. Inputs from different categories — number and text, date and boolean — cannot be matched, and
   you get the error above.

```sql title="widening.sql"
SELECT 1 AS n
UNION ALL
SELECT 2.5;
```

```output
  n
-----
   1
 2.5
(2 rows)
```

The result column is `numeric`, so the integer `1` is converted. The fix for a genuine mismatch
is an explicit [[c7-casts-conversion|cast]] in one branch — `SELECT id::text FROM customer` — but
first ask whether those two columns really belong in the same output column. Matching by position
also means a query that lists columns in a different order in each branch
(`SELECT name, city ... UNION SELECT city, name ...`) runs without error when both are `text` and
produces garbage. Line the columns up deliberately and give them names in the first branch.

A few more rules worth knowing:

- **Column names** of the result come from the first query only.
- **`NULL` placeholders** fill columns that one branch lacks:
  `SELECT id, total, NULL AS note FROM orders UNION ALL SELECT id, NULL, note FROM refund`. An
  untyped `NULL` adopts the type of the other branch; `NULL::integer` makes the intent explicit
  if neither side is typed.
- **Types that cannot be compared for equality** — `json` (as opposed to `jsonb`), for example —
  work with `UNION ALL` but fail with `UNION`, `INTERSECT` and `EXCEPT`, because duplicate removal
  needs an equality operator.

## How it works internally

The database never builds the full "every pair" product described in the intuition section
unless you ask for a cross join. The planner picks one of three **join algorithms** for each join,
based on table sizes, indexes and statistics:

| Algorithm | How it works | Good when |
|---|---|---|
| Nested loop | for each outer row, look up matching inner rows (ideally via an index) | outer side small, inner side indexed; also lateral joins |
| Hash join | build a hash table on the smaller input's join key, probe it with each row of the other | large equi-joins with no useful index |
| Merge join | read both inputs sorted on the join key and walk them together | inputs already sorted (index scans) or very large |

Outer joins use the same algorithms with extra bookkeeping to emit unmatched rows. The planner may
also reorder inner joins, turn a `LEFT JOIN` into an inner join when a `WHERE` predicate rejects
nulls, and remove a `LEFT JOIN` entirely when its table is joined on a unique key and none of its
columns are used. Set operations become an `Append` node (for `UNION ALL`), plus a
`HashAggregate`, `Unique`, or `HashSetOp`/`SetOp` node to remove or count duplicates. See
[[c7-nested-loop-hash-merge]] and [[c7-explain]] to read these plans.

## In real systems

- **ORMs and the N+1 problem.** Fetching 100 orders and then each order's customer separately
  runs 101 queries. One join (or a JPA fetch join, [[c8-fetch-joins]]) runs one. But fetch-joining
  two collections at once causes exactly the fan-out described above.
- **Index foreign key columns.** PostgreSQL indexes primary keys automatically but not foreign
  keys. `orders.customer_id` needs its own index for "orders of this customer" nested-loop joins
  and lateral lookups to be fast.
- **Reporting** uses `LEFT JOIN` against a generated calendar or dimension (`CROSS JOIN` for the
  grid) so zero rows show as zero rather than disappearing.
- **Data pipelines** use `FULL JOIN` or `EXCEPT` to reconcile systems and `UNION ALL` to merge
  feeds.
- **Database per service** architectures cannot join across services' databases at all; the join
  moves into application code or a read model.

## Trade-offs and alternatives

| Need | Use | Avoid |
|---|---|---|
| Related optional data | `LEFT JOIN`, filters on optional side in `ON` | `RIGHT JOIN`; filters on it in `WHERE` |
| "Has at least one" | `EXISTS` semi-join | `JOIN` + `DISTINCT` |
| "Has none" | `NOT EXISTS` or `LEFT JOIN ... IS NULL` | `NOT IN` on a nullable column |
| Totals from two child tables | pre-aggregate each, then join | joining both children then `sum` |
| Top N per parent | `LATERAL ... LIMIT N` (indexed) or `row_number()` | correlated subquery per column |
| Combine same-shaped results | `UNION ALL` | `UNION` unless you need dedup |
| Whole-row diff | `EXCEPT` / `FULL JOIN` | hand-written `OR` chains |

`NOT IN (SELECT col ...)` deserves a word: if the subquery returns even one `NULL`, `x NOT IN
(...)` is never true and the query returns nothing. `NOT EXISTS` has no such trap; see
[[c7-in-not-in]].

## Common mistakes

1. **Filtering the optional table in `WHERE`** after a `LEFT JOIN`, silently making it an inner
   join. Move the condition into `ON`.
2. **Inner join after a left join** on the optional table, which drops the padded rows again.
3. **`count(*)` after a `LEFT JOIN`**, counting padded rows as 1. Use `count(right.pk)`.
4. **Fan-out**: joining two one-to-many tables and aggregating. Pre-aggregate.
5. **Hiding duplicates with `DISTINCT`** instead of understanding the cardinality.
6. **Missing join condition**, creating a Cartesian product.
7. **Expecting `NULL` keys to join.** They never match with `=`; use `IS NOT DISTINCT FROM` if you
   truly want nulls to pair (it cannot use ordinary hash or merge joins efficiently).
8. **`UNION` where `UNION ALL` was meant**, losing legitimate duplicate rows and paying for a sort.
9. **Misaligned columns in a set operation** that happen to share a type.

## Interview perspective

Interviewers use joins to see whether you can predict results precisely, not just recite names.

- Draw INNER, LEFT and FULL results for two tiny tables, including the unmatched rows.
- Explain ON versus WHERE in a left join, with a null-rejecting predicate.
- Explain why a join can return more rows than either table (one-to-many, many-to-many, fan-out).
- "Customers who never ordered" three ways: `LEFT JOIN ... IS NULL`, `NOT EXISTS`, `EXCEPT` on
  ids — and why `NOT IN` is risky.
- `UNION` versus `UNION ALL`: semantics first, cost second.
- Self join for employee/manager; know when a recursive CTE is needed instead.
- Senior follow-up: name the three join algorithms and when the planner picks each; explain a
  `LATERAL` top-N query and the index it needs.

## Practice

1. Using the running example, write a query that lists every customer with the number of paid
   orders and their paid total, showing `0` (not `NULL`) for customers with none. (Hint:
   [[c7-coalesce-nullif|`coalesce`]] and where the status test must go.)
2. Write "orders whose customer no longer exists or never existed" two ways, and state which
   rows each returns for order 104.
3. A `product` has many `review`s and many `order_line`s. Write a query returning each product's
   average rating and units sold, and explain why the obvious two-join version is wrong.
4. Using `LATERAL`, return each customer's most recent order and its `status`. What index makes
   this fast?
5. Two tables `price_today(sku, price)` and `price_yesterday(sku, price)`: list added, removed and
   changed SKUs with one `FULL JOIN`. Then find only added-or-changed rows with `EXCEPT`.

```quiz
Q: `customer` has 4 rows. `orders` has 5 rows, one of which has `customer_id` NULL. How many rows can `customer c CROSS JOIN orders o` return?
- [ ] 4
- [ ] 16, because the NULL order is excluded
- [x] 20
> A cross join has no condition, so nothing is compared and nothing is excluded: every one of the
> 4 customers pairs with every one of the 5 orders, `NULL` foreign key or not. `NULL`s only stop
> rows from matching when a condition such as `o.customer_id = c.id` is evaluated.
```

```quiz
Q: Each order has 3 payment rows and 2 shipment rows. A query joins orders to both and computes `sum(payment.amount)` per order. By what factor is the sum wrong?
- [ ] It is correct
- [ ] 3
- [x] 2
> Each order produces 3 × 2 = 6 joined rows, so each payment row appears once per shipment — twice.
> The sum is doubled. Multiplying by 3 would be the error in `count(shipment)`, which is inflated
> by the number of payments. Pre-aggregate each child before joining.
```

```quiz
Q: What does `SELECT x FROM a UNION SELECT x FROM b` return if `a` contains the value 7 twice and `b` does not contain 7?
- [ ] 7 twice, because `UNION` only removes rows found in both inputs
- [x] 7 once
- [ ] Nothing for 7, because it is not in both
> `UNION` removes all duplicate rows from the combined result, including duplicates that came
> from the same input. Only `UNION ALL` would keep both copies. "In both" describes `INTERSECT`.
```

```quiz
Q: Which statement about `SELECT a, b FROM t1 UNION ALL SELECT c, d FROM t2` is true?
- [ ] Columns are matched by name, so `c` and `d` must be renamed to `a` and `b`
- [x] Columns are matched by position, and the result columns are named `a` and `b`
- [ ] The query fails unless the column types are identical
> Set operations line columns up by position and take names from the first query. Types need only
> resolve to a common type (for example `integer` and `numeric` become `numeric`); they do not
> have to be identical.
```

## Quick revision {#quick-revision}

- `INNER JOIN` (= `JOIN`): matched pairs only; `NULL` keys never match; one row per matching pair.
- `LEFT JOIN`: matches + unmatched left rows padded with `NULL`; anti-join via `WHERE right.pk IS NULL`.
- `RIGHT JOIN` = mirrored `LEFT JOIN`; prefer `LEFT`. `FULL JOIN`: unmatched from both sides; reconciliation; equality conditions only in PostgreSQL.
- `CROSS JOIN`: m × n rows; intentional grids and combinations; accidental when a condition is missing.
- Self join: same table, two aliases with roles; one hierarchy level per join; recursion needs a recursive CTE.
- Outer joins: `ON` decides matching, `WHERE` filters after; a null-rejecting `WHERE` on the optional side makes it an inner join.
- Joins towards "many" repeat rows; two one-to-many paths multiply (fan-out); pre-aggregate, use `EXISTS`, do not paper over with `DISTINCT`.
- `LATERAL`: subquery sees earlier `FROM` items; runs per row; top-N per group with `LIMIT`; `LEFT JOIN LATERAL ... ON true` keeps empties.
- `UNION` dedups (sort/hash), `UNION ALL` appends (cheap, keeps every row); default to `UNION ALL`.
- `INTERSECT` / `EXCEPT` dedup; `ALL` variants use min(m,n) and max(m−n,0); `EXCEPT` is not symmetric; `INTERSECT` binds tighter.
- Set operations: same column count, positional matching, common type via `UNION`/`CASE` rules, names from first query, `ORDER BY`/`LIMIT` apply to the whole result.

## Key takeaways {#key-takeaways}

- A join produces one row per matching pair; know the cardinality of every join you write before trusting its numbers.
- Choose the preserved side with `LEFT JOIN`, and put conditions on the optional table in `ON`.
- Aggregates over multiple one-to-many joins are wrong by construction; aggregate first, then join.
- `LATERAL` turns a subquery into a per-row function, ideal for top-N per group with a matching index.
- Set operations stack whole queries; pick `UNION ALL` unless you mean "distinct", and line columns up by position.
