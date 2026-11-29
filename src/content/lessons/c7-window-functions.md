---
summary: Window functions compute rankings, running totals and comparisons with neighbouring rows while keeping every input row. You will learn how OVER, PARTITION BY, ORDER BY and frames define each row's window, and how to use them for top-N per group, gaps and islands, and pivots in PostgreSQL 16.
difficulty: intermediate
minutes: 70
objectives:
  - Explain how a window function differs from GROUP BY and where it runs in a query
  - Choose between ROW_NUMBER, RANK and DENSE_RANK based on how ties should behave
  - Write running totals, moving averages and previous/next comparisons with frames, LAG and LEAD
  - Predict the result of ROWS, RANGE and GROUPS frames when ORDER BY values tie
  - Solve top-N per group, gaps and islands, and pivot problems with window functions and FILTER
---

## Introduction

Suppose a manager asks for a report that lists every employee with their salary *and* the average salary of their department next to it. With only `GROUP BY` you are stuck: grouping by department gives one row per department, and the individual employees disappear. The usual workaround is to compute the averages in a subquery and join them back, which works but doubles the query and gets worse every time someone asks for another column ("and their rank in the department", "and how much more they earn than the person below them").

A **window function** solves this directly. It computes a value for each row from a set of related rows — the row's **window** — but it does not collapse those rows into one. Every input row survives, and gains a new column.

```sql
SELECT name, dept, salary,
       ROUND(AVG(salary) OVER (PARTITION BY dept), 2) AS dept_avg
FROM employees;
```

The `OVER (...)` clause is what turns the ordinary aggregate `AVG` into a window function. That one keyword unlocks a whole family of analytics that otherwise need self-joins or correlated subqueries: ranking rows within groups, running totals, moving averages, comparing a row with the previous one, finding streaks of consecutive days, and picking the latest record per customer.

You will meet window functions in reporting queries, dashboards, data pipelines, deduplication jobs and in many SQL interview questions. This lesson uses PostgreSQL 16 syntax throughout. Window functions are part of the SQL standard (since SQL:2003) and are supported by MySQL 8.0+, SQLite 3.25+, SQL Server and Oracle, with small differences noted where they matter.

## Before you start

- **Aggregates and GROUP BY** — what `SUM`, `COUNT` and `AVG` do and how grouping collapses rows. See [[c7-aggregations]] and [[c7-group-by]].
- **Sorting** — how `ORDER BY` orders a result and how ties behave. See [[c7-order-by]].
- **Subqueries and CTEs** — you will wrap window queries in an outer query to filter them. See [[c7-subqueries]] and [[c7-ctes]].
- **Filtering** — `WHERE` and `HAVING`, and the difference between them. See [[c7-filtering]] and [[c7-having]].

## The sample data

Every example in this lesson uses these small tables, so you can follow each result row by row. The outputs were checked by running the same queries on an equivalent in-memory database (SQLite 3.50, which implements the same standard window semantics); PostgreSQL was not run, so the outputs are written in `psql`'s format by hand.

```sql
CREATE TABLE employees (name text, dept text, salary int);
INSERT INTO employees VALUES
  ('Asha', 'eng', 120), ('Ben', 'eng', 110), ('Chen', 'eng', 110), ('Dara', 'eng', 95),
  ('Eve', 'sales', 90), ('Finn', 'sales', 70), ('Gia', 'sales', 70);

CREATE TABLE daily (day date, revenue int);
INSERT INTO daily VALUES
  ('2026-03-01', 100), ('2026-03-02', 80), ('2026-03-03', 120),
  ('2026-03-04', 60),  ('2026-03-05', 140);

CREATE TABLE logins (user_id int, day date);
INSERT INTO logins VALUES
  (1, '2026-03-01'), (1, '2026-03-02'), (1, '2026-03-03'), (1, '2026-03-06'),
  (1, '2026-03-07'), (2, '2026-03-02'), (2, '2026-03-04'), (2, '2026-03-05');

CREATE TABLE scores (id int, pts int);
INSERT INTO scores VALUES (1, 10), (2, 20), (3, 20), (4, 30);
```

Salaries are in thousands to keep the numbers short. Note the deliberate ties: Ben and Chen both earn 110, Finn and Gia both earn 70, and two scores are 20. Ties are where window functions behave differently from each other, so they need to be in the data.

## The intuition

Picture the query result as a printed sheet of rows. For each row, you lay a transparent frame over the sheet that highlights some other rows — "everyone in my department", or "me and the two rows above me", or "every row before me in date order". The window function looks only through that frame and writes one value into the current row. Then the frame moves to the next row and the function runs again.

`GROUP BY` is different: it cuts the sheet into piles, one per group, and replaces each pile with a single summary card. After grouping, the individual rows are gone. A window function keeps the sheet intact and annotates each line.

The analogy stops working in one place: the database does not literally rescan the table for every row. It sorts the rows once and slides along them, as described in [How it works internally](#how-it-works-internally).

## OVER, PARTITION BY & ORDER BY {#c7-over-partition-order}

The **OVER clause** marks a function call as a window function and describes the window each row sees. It has three optional parts, always in this order:

```sql
function(args) OVER (
  PARTITION BY ...   -- split rows into independent groups
  ORDER BY ...       -- order rows inside each group
  frame_clause       -- which ordered rows count for this row
)
```

### OVER () — the whole result as one window

With empty parentheses, every row's window is the entire result set. That is how you put a grand total next to each row:

```sql
SELECT name, salary, COUNT(*) OVER () AS total_staff
FROM employees;
```

Every row gets `total_staff = 7`. Compare that with `SELECT COUNT(*) FROM employees`, which returns a single row. The window version keeps all seven rows.

### PARTITION BY — separate windows per group

**PARTITION BY** splits the rows into groups, called **partitions**, using the listed expressions — just like the keys of `GROUP BY`. Each row's window is limited to its own partition, and a calculation in one partition never sees rows from another.

```sql
SELECT name, dept, salary,
       ROUND(AVG(salary) OVER (PARTITION BY dept), 2) AS dept_avg,
       COUNT(*) OVER () AS total_staff
FROM employees
ORDER BY dept, salary DESC, name;
```

```output
 name | dept  | salary | dept_avg | total_staff
------+-------+--------+----------+-------------
 Asha | eng   |    120 |   108.75 |           7
 Ben  | eng   |    110 |   108.75 |           7
 Chen | eng   |    110 |   108.75 |           7
 Dara | eng   |     95 |   108.75 |           7
 Eve  | sales |     90 |    76.67 |           7
 Finn | sales |     70 |    76.67 |           7
 Gia  | sales |     70 |    76.67 |           7
```

The engineering average is (120 + 110 + 110 + 95) / 4 = 108.75, and every engineering row shows it. The two window functions in the same `SELECT` use different windows — one partitioned, one not — and that is fine: each call has its own `OVER`.

If you leave out `PARTITION BY`, the whole result is one partition. That is a common bug when someone means "rank within each department" and gets a company-wide rank instead.

### ORDER BY inside OVER

**ORDER BY inside OVER** orders the rows within each partition. It does two separate jobs:

1. It gives meaning to order-sensitive functions. `ROW_NUMBER()` numbers rows in this order; `LAG()` looks at the row before the current one in this order.
2. It changes the default **frame** for aggregates. Without `ORDER BY`, `SUM(x) OVER (PARTITION BY p)` adds up the whole partition. With `ORDER BY`, the default frame becomes "from the start of the partition up to the current row and its ties", so the same `SUM` becomes a running total.

The second point surprises almost everyone the first time:

```sql
SELECT day, revenue,
       SUM(revenue) OVER ()             AS grand_total,
       SUM(revenue) OVER (ORDER BY day) AS running_total
FROM daily;
```

`grand_total` is 500 on every row, but `running_total` goes 100, 180, 300, 360, 500. The only difference is the `ORDER BY`. Frames are explained fully in [[c7-window-frames]].

The `ORDER BY` inside `OVER` is unrelated to the query's final `ORDER BY`. The window ordering controls the calculation; the final `ORDER BY` controls how the result is displayed. If you want the output sorted, you still need the outer `ORDER BY` — PostgreSQL often happens to return rows in window order, but nothing guarantees it.

### Where window functions run in a query

Window functions are evaluated **after** `FROM`, `WHERE`, `GROUP BY` and `HAVING`, and **before** `DISTINCT`, the final `ORDER BY` and `LIMIT`.

```mermaid title="Logical order of a SELECT with window functions"
flowchart LR
  A[FROM and JOIN] --> B[WHERE]
  B --> C[GROUP BY]
  C --> D[HAVING]
  D --> E["Window functions"]
  E --> F["SELECT list, DISTINCT"]
  F --> G["ORDER BY, LIMIT"]
```

This order has three practical consequences:

- **You cannot use a window function in `WHERE`, `GROUP BY` or `HAVING`**, because those clauses run before window functions exist. To filter on a window result, compute it in a subquery or CTE and filter in the outer query. This is the core of [[c7-top-n-per-group]].
- **`WHERE` shrinks the windows.** If `WHERE dept = 'eng'` removes the sales rows, `COUNT(*) OVER ()` counts only the remaining rows.
- **You can apply a window function to a grouped result.** After `GROUP BY`, each group is one row, and a window function can run over those rows. `SUM(SUM(revenue)) OVER (ORDER BY month)` is valid: the inner `SUM` is the group aggregate, the outer one is the window aggregate making a running total of monthly sums.

## ROW_NUMBER, RANK & DENSE_RANK {#c7-row-number-rank}

These three **ranking functions** assign a position to each row within its partition, according to the window's `ORDER BY`. They take no arguments, and they differ only in how they handle **ties** — rows with equal `ORDER BY` values, also called **peers**.

- **`ROW_NUMBER()`** gives every row a distinct number 1, 2, 3, … Ties are broken arbitrarily.
- **`RANK()`** gives peers the same number and then *skips* ahead, like a sports podium: two people tied for second, next person is fourth.
- **`DENSE_RANK()`** gives peers the same number and does *not* skip: two tied for second, next person is third.

```sql
SELECT name, dept, salary,
       ROW_NUMBER() OVER w AS row_number,
       RANK()       OVER w AS rank,
       DENSE_RANK() OVER w AS dense_rank
FROM employees
WINDOW w AS (PARTITION BY dept ORDER BY salary DESC)
ORDER BY dept, salary DESC, name;
```

```output
 name | dept  | salary | row_number | rank | dense_rank
------+-------+--------+------------+------+------------
 Asha | eng   |    120 |          1 |    1 |          1
 Ben  | eng   |    110 |          2 |    2 |          2
 Chen | eng   |    110 |          3 |    2 |          2
 Dara | eng   |     95 |          4 |    4 |          3
 Eve  | sales |     90 |          1 |    1 |          1
 Finn | sales |     70 |          2 |    2 |          2
 Gia  | sales |     70 |          3 |    2 |          2
```

(The `WINDOW w AS (...)` clause defines the window once and reuses it; see [[c7-named-windows]].)

Read the engineering rows. Ben and Chen tie at 110. `ROW_NUMBER` still has to give them different numbers, so one gets 2 and the other 3. `RANK` gives both 2, and Dara gets 4 — her rank is "one more than the number of people ahead of her". `DENSE_RANK` gives both 2 and Dara gets 3 — her rank is "the third-highest distinct salary". Numbering restarts at 1 in sales because of `PARTITION BY dept`.

### Which one to use

The choice is a business question about ties:

| Question | Function |
|---|---|
| "Exactly one row per group" (latest order per user, dedupe) | `ROW_NUMBER` |
| "Competition ranking" (leaderboard positions, tied athletes share a place) | `RANK` |
| "The top 3 distinct values" (third-highest salary, including everyone who earns it) | `DENSE_RANK` |

### ROW_NUMBER is non-deterministic on ties

In the output above, Ben got 2 and Chen got 3, but the database was free to do the reverse. Nothing in `ORDER BY salary DESC` distinguishes them. Different runs, plans or PostgreSQL versions can swap them. When you use `ROW_NUMBER` to pick one row — for example, to delete duplicates — that non-determinism means you might keep a different row each time.

The fix is to add a **tie-breaker** that makes the order unique, usually the primary key: `ORDER BY salary DESC, id`. Then the numbering is repeatable.

### Distribution functions

Four related functions express position as a bucket or fraction:

- **`NTILE(n)`** splits the partition into `n` buckets as evenly as possible, numbered 1 to `n`. `NTILE(4)` gives quartiles. When rows do not divide evenly, the earlier buckets get one extra row.
- **`PERCENT_RANK()`** is `(rank - 1) / (rows in partition - 1)`, from 0 to 1.
- **`CUME_DIST()`** is "fraction of rows at or before this row, counting peers", from just above 0 to 1.

These are useful for "top 10% of customers" style reports. Like `RANK`, `PERCENT_RANK` and `CUME_DIST` treat peers equally; `NTILE` does not, so tied rows can land in different buckets.

## LAG & LEAD {#c7-lag-lead}

**`LAG`** returns a value from a row *before* the current row in the window's order, and **`LEAD`** returns a value from a row *after* it. They let one row look at its neighbour, which is how you compute day-over-day changes, the time between events, or detect when a status changed.

The full form is:

```sql
LAG(expression [, offset [, default]]) OVER (PARTITION BY ... ORDER BY ...)
```

- `offset` is how many rows back (or forward, for `LEAD`) to look. The default is 1.
- `default` is returned when that row does not exist — before the first row or after the last row of the partition. Without it, the result is `NULL`.

```sql
SELECT day, revenue,
       LAG(revenue) OVER (ORDER BY day)            AS prev,
       revenue - LAG(revenue) OVER (ORDER BY day)  AS change,
       LEAD(revenue, 1, 0) OVER (ORDER BY day)     AS next_or_0
FROM daily
ORDER BY day;
```

```output
    day     | revenue | prev | change | next_or_0
------------+---------+------+--------+-----------
 2026-03-01 |     100 |      |        |        80
 2026-03-02 |      80 |  100 |    -20 |       120
 2026-03-03 |     120 |   80 |     40 |        60
 2026-03-04 |      60 |  120 |    -60 |       140
 2026-03-05 |     140 |   60 |     80 |         0
```

The first row has no previous row, so `prev` is `NULL` (shown blank) and `change` is `NULL` too, because any arithmetic with `NULL` gives `NULL`. The last row has no next row, so `LEAD(revenue, 1, 0)` returns the supplied default 0. Whether to use a default depends on meaning: treating "no previous day" as zero revenue would make the first change +100, which is misleading, so `NULL` is better there.

### Why not a self-join?

Before window functions, "previous row" meant joining the table to itself on something like `b.day = a.day - 1`. That breaks as soon as there are gaps (a missing day means no match), and for "previous order of the same user" it needs a correlated subquery to find the largest earlier date. `LAG` follows the *row order*, not a computed key, so it finds the actual previous row whatever the gap. It also reads the data once instead of probing it once per row.

### LAG and LEAD with PARTITION BY

With `PARTITION BY`, the neighbour is always from the same partition. In an orders table, `LAG(created_at) OVER (PARTITION BY user_id ORDER BY created_at)` gives each order the time of the same user's previous order, and `NULL` for each user's first order. Subtracting the two gives the gap between orders — the starting point of **sessionization**, where a new session begins whenever the gap exceeds, say, 30 minutes:

```sql
SELECT user_id, event_at,
       CASE WHEN event_at - LAG(event_at) OVER (PARTITION BY user_id ORDER BY event_at)
                 <= interval '30 minutes'
            THEN 0 ELSE 1 END AS starts_session
FROM events;
```

The first event per user has a `NULL` gap; the comparison is then `NULL`, the `CASE` falls to `ELSE`, and the event correctly starts a session. A running `SUM(starts_session)` over the same window then numbers the sessions — the same technique as [[c7-gaps-islands]].

`LAG` and `LEAD` ignore any frame clause: they always count physical rows in the partition.

## FIRST_VALUE, LAST_VALUE & NTH_VALUE {#c7-first-last-nth}

These **value functions** return a value from a specific position in the current row's **frame**:

- **`FIRST_VALUE(expr)`** — from the first row of the frame.
- **`LAST_VALUE(expr)`** — from the last row of the frame.
- **`NTH_VALUE(expr, n)`** — from the `n`-th row of the frame (counting from 1), or `NULL` if the frame has fewer than `n` rows.

Unlike `LAG` and `LEAD`, which count rows relative to the current one, these depend on the frame. That makes the frame default matter a great deal, as the next example shows.

```sql
SELECT name, dept, salary,
  FIRST_VALUE(name) OVER (PARTITION BY dept ORDER BY salary DESC) AS top_earner,
  LAST_VALUE(name)  OVER (PARTITION BY dept ORDER BY salary DESC) AS last_default,
  LAST_VALUE(name)  OVER (PARTITION BY dept ORDER BY salary DESC
                          ROWS BETWEEN UNBOUNDED PRECEDING
                                   AND UNBOUNDED FOLLOWING)       AS last_full,
  NTH_VALUE(name, 2) OVER (PARTITION BY dept ORDER BY salary DESC
                           ROWS BETWEEN UNBOUNDED PRECEDING
                                    AND UNBOUNDED FOLLOWING)      AS second
FROM employees
ORDER BY dept, salary DESC, name;
```

```output
 name | dept  | salary | top_earner | last_default | last_full | second
------+-------+--------+------------+--------------+-----------+--------
 Asha | eng   |    120 | Asha       | Asha         | Dara      | Ben
 Ben  | eng   |    110 | Asha       | Chen         | Dara      | Ben
 Chen | eng   |    110 | Asha       | Chen         | Dara      | Ben
 Dara | eng   |     95 | Asha       | Dara         | Dara      | Ben
 Eve  | sales |     90 | Eve        | Eve          | Gia       | Finn
 Finn | sales |     70 | Eve        | Gia          | Gia       | Finn
 Gia  | sales |     70 | Eve        | Gia          | Gia       | Finn
```

`FIRST_VALUE` works as expected: the first row of every frame is the top earner, because the default frame always starts at the beginning of the partition.

`last_default` looks broken. With an `ORDER BY` and no explicit frame, the frame is `RANGE BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW` — it ends at the current row *and its peers*. So for Asha the last row of her frame is Asha. For Ben, the frame includes his peer Chen, so the last row is Chen (which of the two comes last is itself arbitrary). `LAST_VALUE` with the default frame almost never gives "the last row of the partition".

`last_full` fixes it by extending the frame to `UNBOUNDED FOLLOWING`, so every row's frame is the whole partition. `NTH_VALUE(name, 2)` uses the same full frame to return the second-highest earner. Note that Ben versus Chen as "second" is again a tie resolved arbitrarily; add a tie-breaker to the `ORDER BY` if it matters.

A common alternative to `LAST_VALUE` with a full frame is `FIRST_VALUE` with the order reversed: `FIRST_VALUE(name) OVER (PARTITION BY dept ORDER BY salary ASC)`. It needs no frame clause because the default frame always contains the first row.

PostgreSQL 16 does not support the standard `IGNORE NULLS` / `RESPECT NULLS` options for these functions or for `LAG`/`LEAD` (Oracle, SQL Server 2022 and others do), and it does not support `FROM LAST` for `NTH_VALUE`. To skip nulls in PostgreSQL, filter or use the grouping trick from [[c7-gaps-islands]].

## Running & Moving Aggregates {#c7-window-aggregates}

Any ordinary aggregate — `SUM`, `COUNT`, `AVG`, `MIN`, `MAX`, `bool_and`, `string_agg` and so on — becomes a **window aggregate** when you add `OVER`. It is then computed over each row's frame instead of over a group. Three patterns cover most real uses:

- A **running total** (cumulative sum): the frame grows from the start of the partition to the current row.
- A **moving aggregate** (sliding window): the frame is a fixed number of rows or a fixed time span around the current row, such as a 7-day average.
- A **share of total**: the frame is the whole partition, and you divide the row's value by it.

```sql
SELECT day, revenue,
  SUM(revenue) OVER (ORDER BY day)                         AS running_total,
  ROUND(AVG(revenue) OVER (ORDER BY day
        ROWS BETWEEN 2 PRECEDING AND CURRENT ROW), 2)      AS avg_3day,
  ROUND(100.0 * revenue / SUM(revenue) OVER (), 1)         AS pct_of_total
FROM daily
ORDER BY day;
```

```output
    day     | revenue | running_total | avg_3day | pct_of_total
------------+---------+---------------+----------+--------------
 2026-03-01 |     100 |           100 |   100.00 |         20.0
 2026-03-02 |      80 |           180 |    90.00 |         16.0
 2026-03-03 |     120 |           300 |   100.00 |         24.0
 2026-03-04 |      60 |           360 |    86.67 |         12.0
 2026-03-05 |     140 |           500 |   106.67 |         28.0
```

Walk through `avg_3day`. On 2026-03-04 the frame is the current row and the two before it: 80, 120 and 60, whose average is 260 / 3 = 86.67. On the first two days there are not yet two preceding rows, so the frame is shorter: the first day averages one value (100), the second averages two (90). That **warm-up** effect is real; if a partial window would mislead, hide those rows with `CASE WHEN COUNT(*) OVER (same window) = 3 THEN ... END`.

`pct_of_total` uses `OVER ()`, so the denominator is the grand total 500 on every row. The `100.0` makes the division numeric; `100 * revenue / 500` with integers would truncate.

### Running totals over grouped data

Often the raw table has many rows per day. You first aggregate per day with `GROUP BY`, then run the window over the grouped rows:

```sql
SELECT created_at::date AS day,
       SUM(total_cents) AS daily,
       SUM(SUM(total_cents)) OVER (ORDER BY created_at::date) AS running_total
FROM orders
GROUP BY created_at::date
ORDER BY day;
```

This works because window functions run after `GROUP BY`. The inner `SUM` produces one value per day; the outer `SUM ... OVER` accumulates them.

### Replacing a correlated subquery

"How far is each order from that user's average?" used to be written with a subquery evaluated per row. A window aggregate expresses it in one pass:

```sql
SELECT id, user_id, total_cents,
       total_cents - AVG(total_cents) OVER (PARTITION BY user_id) AS diff_from_avg
FROM orders;
```

### DISTINCT is not allowed

PostgreSQL 16 rejects `COUNT(DISTINCT x) OVER (...)` with "DISTINCT is not implemented for window functions". To count distinct values per partition, either aggregate in a subquery and join back, or use the trick `DENSE_RANK() OVER (PARTITION BY p ORDER BY x) + DENSE_RANK() OVER (PARTITION BY p ORDER BY x DESC) - 1`, which equals the number of distinct non-null `x` in the partition when `x` has no nulls.

## ROWS, RANGE & GROUPS Frames {#c7-window-frames}

A **frame** is the subset of the partition that a window aggregate or value function (`FIRST_VALUE`, `LAST_VALUE`, `NTH_VALUE`) sees for the current row. Ranking functions and `LAG`/`LEAD` ignore frames. The frame clause has this form:

```sql
{ ROWS | RANGE | GROUPS } BETWEEN frame_start AND frame_end [ EXCLUDE ... ]
```

where each bound is one of `UNBOUNDED PRECEDING`, `n PRECEDING`, `CURRENT ROW`, `n FOLLOWING` or `UNBOUNDED FOLLOWING`. The **frame mode** decides what `n` and `CURRENT ROW` mean:

- **`ROWS`** counts physical rows. `2 PRECEDING` means "the two rows before this one", whatever their values. `CURRENT ROW` means exactly this row.
- **`RANGE`** works on the *value* of the single `ORDER BY` column. `10 PRECEDING` means "rows whose value is between mine minus 10 and mine". `CURRENT ROW` means this row *and all its peers*.
- **`GROUPS`** (PostgreSQL 11+) counts **peer groups** — sets of rows with equal `ORDER BY` values. `1 PRECEDING` means "the previous group of tied rows". `CURRENT ROW` means this row's peer group.

### The default frame

If you write no frame clause:

- **With** `ORDER BY` in the window: `RANGE BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW` — start of partition up to the current row's last peer.
- **Without** `ORDER BY`: the whole partition (every row is a peer of every other).

That default is why `SUM(...) OVER (ORDER BY ...)` is a running total, and why it can jump on ties, as shown next.

### Seeing the difference on ties

The `scores` table has two rows with 20 points.

```sql
SELECT id, pts,
  SUM(pts) OVER (ORDER BY pts ROWS   BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW) AS rows_sum,
  SUM(pts) OVER (ORDER BY pts RANGE  BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW) AS range_sum,
  SUM(pts) OVER (ORDER BY pts GROUPS BETWEEN 1 PRECEDING AND CURRENT ROW)         AS groups_sum,
  SUM(pts) OVER (ORDER BY pts RANGE  BETWEEN 10 PRECEDING AND CURRENT ROW)        AS range10
FROM scores
ORDER BY pts, id;
```

```output
 id | pts | rows_sum | range_sum | groups_sum | range10
----+-----+----------+-----------+------------+---------
  1 |  10 |       10 |        10 |         10 |      10
  2 |  20 |       30 |        50 |         50 |      50
  3 |  20 |       50 |        50 |         50 |      50
  4 |  30 |       80 |        80 |         70 |      70
```

Trace row 2 (pts 20):

| Column | Frame for row 2 | Sum |
|---|---|---|
| `rows_sum` | rows 1 and 2 physically | 10 + 20 = 30 |
| `range_sum` | everything up to the last row with pts = 20 (rows 1, 2, 3) | 50 |
| `groups_sum` | previous peer group {10} plus own group {20, 20} | 50 |
| `range10` | rows with pts between 10 and 20 | 50 |

And row 4 (pts 30): `groups_sum` is the previous group {20, 20} plus {30} = 70, and `range10` is rows with pts between 20 and 30, also 70.

The `ROWS` running sum is 30 then 50 for two rows with identical values — and which of rows 2 and 3 gets 30 depends on an arbitrary tie order. The `RANGE` running sum treats tied rows as arriving together, so both show 50. Neither is wrong; they answer different questions. If you want a strictly row-by-row running total, either use `ROWS` or make the `ORDER BY` unique (add `id`), in which case `ROWS` and `RANGE` agree.

### RANGE with offsets

`RANGE` with a numeric offset requires exactly one `ORDER BY` column whose type supports adding and subtracting the offset: numbers, or date/timestamp columns with an `interval` offset (PostgreSQL 11+). This is the right tool for time-based windows over irregular data:

```sql
SELECT day, revenue,
       SUM(revenue) OVER (ORDER BY day
                          RANGE BETWEEN interval '6 days' PRECEDING AND CURRENT ROW)
         AS last_7_days
FROM daily;
```

If some days are missing, `ROWS BETWEEN 6 PRECEDING AND CURRENT ROW` would silently cover more than seven calendar days, because it counts rows. `RANGE` with an interval always covers seven calendar days.

### Frame exclusion

PostgreSQL 11+ also supports `EXCLUDE CURRENT ROW`, `EXCLUDE GROUP` (the current row and its peers), `EXCLUDE TIES` (peers but not the current row) and the default `EXCLUDE NO OTHERS`. `AVG(salary) OVER (PARTITION BY dept ROWS BETWEEN UNBOUNDED PRECEDING AND UNBOUNDED FOLLOWING EXCLUDE CURRENT ROW)` gives "average of my colleagues, excluding me".

Two rules the parser enforces: the frame start cannot be `UNBOUNDED FOLLOWING`, and the end cannot be `UNBOUNDED PRECEDING`; and the start cannot come after the end (`CURRENT ROW AND 1 PRECEDING` is an error).

## Named Windows {#c7-named-windows}

When several window functions in one query share the same partitioning and ordering, repeating the `OVER (...)` text is noisy and easy to get subtly wrong. A **named window** defines the window once in a `WINDOW` clause, placed after `HAVING` and before `ORDER BY`, and each function refers to it by name:

```sql
SELECT name, dept, salary,
       ROW_NUMBER() OVER w                     AS rn,
       salary - LAG(salary) OVER w             AS gap_to_above,
       SUM(salary) OVER (w ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW)
                                               AS cumulative
FROM employees
WINDOW w AS (PARTITION BY dept ORDER BY salary DESC, name)
ORDER BY dept, rn;
```

`OVER w` uses the window exactly. `OVER (w ROWS ...)` takes `w` as a base and adds a frame. The rules for extending a named window are strict: the new definition may add an `ORDER BY` only if the base has none, may add a frame, but may not add or change `PARTITION BY`, and the base must not have its own frame clause. Several windows can be defined in one clause, and one can build on another: `WINDOW p AS (PARTITION BY dept), o AS (p ORDER BY salary DESC)`.

Named windows also help performance in a small way: when functions share an identical window, PostgreSQL evaluates them in the same pass over one sort. That happens for textually identical `OVER` clauses too, but a named window makes the sharing obvious and prevents accidental differences (one call with `ORDER BY salary DESC`, another with `ORDER BY salary DESC, name`) that would force an extra sort.

## Top-N per Group {#c7-top-n-per-group}

**Top-N per group** means returning the first N rows of each group by some order: the 3 most recent orders per customer, the highest-paid employee per department, the latest status row per device. It is one of the most frequent real uses of window functions and a standard interview question.

The pattern has two steps, because a window function cannot appear in `WHERE`:

1. In an inner query, number the rows within each group.
2. In the outer query, keep the rows whose number is at most N.

```sql
SELECT dept, name, salary
FROM (
  SELECT name, dept, salary,
         ROW_NUMBER() OVER (PARTITION BY dept ORDER BY salary DESC, name) AS rn
  FROM employees
) ranked
WHERE rn <= 2
ORDER BY dept, rn;
```

```output
 dept  | name | salary
-------+------+--------
 eng   | Asha |    120
 eng   | Ben  |    110
 sales | Eve  |     90
 sales | Finn |     70
```

Writing `WHERE ROW_NUMBER() OVER (...) <= 2` directly is an error ("window functions are not allowed in WHERE"), and so is `WHERE rn <= 2` at the same level, because the `rn` alias does not exist yet when `WHERE` runs. A CTE is an equally good wrapper.

The `name` tie-breaker makes the result repeatable: without it, Chen and Ben would compete for second place arbitrarily.

### Handling ties

`ROW_NUMBER` returns exactly N rows per group and cuts through ties. If the business rule is "the top 2 salary levels, including everyone at them", use `DENSE_RANK`; if it is "everyone who placed in the top 2 positions, counting ties as taking places", use `RANK`:

```sql
SELECT dept, name, salary
FROM (
  SELECT name, dept, salary,
         DENSE_RANK() OVER (PARTITION BY dept ORDER BY salary DESC) AS dr
  FROM employees
) ranked
WHERE dr <= 2
ORDER BY dept, salary DESC, name;
```

```output
 dept  | name | salary
-------+------+--------
 eng   | Asha |    120
 eng   | Ben  |    110
 eng   | Chen |    110
 sales | Eve  |     90
 sales | Finn |     70
 sales | Gia  |     70
```

Chen and Gia now appear, because they share the second-highest salary of their department. With `RANK() <= 2` the result here would be the same; the difference appears for the next position (Dara is rank 4 but dense rank 3).

### Deduplication: keep one row per key

The N = 1 case is how duplicates are removed: number rows per key, keep `rn = 1`, delete the rest.

```sql
DELETE FROM customers
WHERE id IN (
  SELECT id FROM (
    SELECT id, ROW_NUMBER() OVER (PARTITION BY email ORDER BY created_at, id) AS rn
    FROM customers
  ) d
  WHERE rn > 1
);
```

This keeps the oldest row for each email. The `id` tie-breaker matters here more than anywhere: without it, two rows created in the same instant could be numbered differently on a rerun.

### Alternatives in PostgreSQL

For N = 1, PostgreSQL's non-standard **`DISTINCT ON`** is shorter: `SELECT DISTINCT ON (dept) name, dept, salary FROM employees ORDER BY dept, salary DESC, name` keeps the first row of each `dept` in that order. For small N with an index and few groups, a **`LATERAL`** join (see [[c7-lateral-join]]) that runs `ORDER BY ... LIMIT N` per group can beat the window approach, because it reads only N index entries per group instead of sorting every row. The window version reads and numbers all rows before filtering, which is fine for moderate tables and is the most portable choice. PostgreSQL 15+ can stop numbering a partition early when the outer filter is on `ROW_NUMBER`, `RANK` or `DENSE_RANK` with `<`/`<=` (shown as a "Run Condition" in `EXPLAIN`), which reduces, but does not remove, that cost.

## Gaps & Islands {#c7-gaps-islands}

**Gaps and islands** is the family of problems about runs of consecutive values. An **island** is a maximal run of consecutive values (login days in a row, consecutive ticket numbers, sensor readings in the same state); a **gap** is a missing stretch between islands. Typical questions: "what is each user's longest login streak?", "which invoice numbers are missing?", "for how long was each machine in the ERROR state?".

### Finding gaps with LEAD

Gaps are the easier half: compare each row with the next one.

```sql
SELECT user_id, day AS gap_after, next_day
FROM (
  SELECT user_id, day, LEAD(day) OVER (PARTITION BY user_id ORDER BY day) AS next_day
  FROM logins
) t
WHERE next_day - day > 1;
```

Subtracting two `date` values in PostgreSQL gives an integer number of days. For user 1 this reports a gap after 2026-03-03 (next login 2026-03-06); for user 2, a gap after 2026-03-02.

### Finding islands: the difference trick

For islands, the classic technique subtracts a row number from the value. Number each user's login days in date order. Within an unbroken run, both the date and the row number go up by exactly one per row, so **date minus row number is constant** across the run. When a gap occurs, the date jumps by more than one while the row number still goes up by one, so the difference changes. That difference is a group key for the island.

For user 1:

| day | row number | day − row number |
|---|---|---|
| 2026-03-01 | 1 | 2026-02-28 |
| 2026-03-02 | 2 | 2026-02-28 |
| 2026-03-03 | 3 | 2026-02-28 |
| 2026-03-06 | 4 | 2026-03-02 |
| 2026-03-07 | 5 | 2026-03-02 |

The resulting date means nothing on its own; only its equality across a run matters. Now group by it:

```sql
WITH numbered AS (
  SELECT user_id, day,
         day - (ROW_NUMBER() OVER (PARTITION BY user_id ORDER BY day))::int AS grp
  FROM logins
)
SELECT user_id, MIN(day) AS streak_start, MAX(day) AS streak_end, COUNT(*) AS days
FROM numbered
GROUP BY user_id, grp
ORDER BY user_id, streak_start;
```

```output
 user_id | streak_start | streak_end | days
---------+--------------+------------+------
       1 | 2026-03-01   | 2026-03-03 |    3
       1 | 2026-03-06   | 2026-03-07 |    2
       2 | 2026-03-02   | 2026-03-02 |    1
       2 | 2026-03-04   | 2026-03-05 |    2
```

`date - integer` gives a date in PostgreSQL; the `::int` cast is needed because `ROW_NUMBER()` returns `bigint`, and there is no `date - bigint` operator. The trick assumes each day appears once per user. If a user can log in twice on one day, deduplicate first (`SELECT DISTINCT user_id, day`), or use `DENSE_RANK` in place of `ROW_NUMBER`, since dense rank gives duplicate days the same number. The longest streak per user is then a top-N per group over this result.

### Islands of a state: the flag-and-sum trick

When the "run" is defined by a value staying the same, rather than by consecutive numbers, use a second technique: mark each row where a new island starts, then take a running sum of the marks.

```sql
WITH flagged AS (
  SELECT machine_id, read_at, state,
         CASE WHEN state IS DISTINCT FROM
                   LAG(state) OVER (PARTITION BY machine_id ORDER BY read_at)
              THEN 1 ELSE 0 END AS is_start
  FROM readings
),
grouped AS (
  SELECT *, SUM(is_start) OVER (PARTITION BY machine_id ORDER BY read_at) AS island
  FROM flagged
)
SELECT machine_id, state, MIN(read_at) AS from_ts, MAX(read_at) AS to_ts
FROM grouped
GROUP BY machine_id, island, state
ORDER BY machine_id, from_ts;
```

`IS DISTINCT FROM` treats `NULL` as a comparable value, so the first row (whose `LAG` is `NULL`) counts as a start. The running sum gives every row of the first island 1, the second island 2, and so on. This is the same structure as sessionization in [[c7-lag-lead]]. It requires that `read_at` is unique per machine; with duplicate timestamps the running sum under the default `RANGE` frame would merge peers, so add a tie-breaker.

## Pivoting with FILTER/crosstab {#c7-pivot-crosstab}

**Pivoting** turns rows into columns: from one row per (department, salary band) to one row per department with a column per band. Reports and spreadsheets want this shape; normalized tables store the other one. Pivoting is not itself a window function, but it sits in the same analytics toolkit and is often combined with them.

### Conditional aggregation with FILTER

The portable way to pivot is **conditional aggregation**: one aggregate per output column, each counting only the rows that belong to that column. PostgreSQL (9.4+) supports the standard **`FILTER (WHERE ...)`** clause on aggregates, which states that condition directly (see also [[c7-filter-aggregate]]):

```sql
SELECT dept,
       COUNT(*)    FILTER (WHERE salary >= 100) AS high,
       COUNT(*)    FILTER (WHERE salary <  100) AS low,
       SUM(salary) FILTER (WHERE salary >= 100) AS high_total
FROM employees
GROUP BY dept
ORDER BY dept;
```

```output
 dept  | high | low | high_total
-------+------+-----+------------
 eng   |    3 |   1 |        340
 sales |    0 |   3 |
```

Each `FILTER` gives its aggregate a private `WHERE`. `COUNT` over no rows is 0, but `SUM` over no rows is `NULL` — that is why `high_total` is blank for sales. Wrap it in `COALESCE(..., 0)` if a zero is wanted.

Databases without `FILTER` (MySQL, SQL Server) use `SUM(CASE WHEN salary >= 100 THEN 1 ELSE 0 END)`, which gives the same result. `FILTER` is clearer and lets PostgreSQL skip non-matching rows for that aggregate without evaluating a `CASE`.

`FILTER` also works on window aggregates: `COUNT(*) FILTER (WHERE status = 'failed') OVER (PARTITION BY job_id ORDER BY run_at)` is a running count of failures per job.

### crosstab from tablefunc

PostgreSQL also ships a **`crosstab`** function in the `tablefunc` extension (`CREATE EXTENSION tablefunc;`). It takes a query returning (row key, category, value) triples and spreads categories across columns:

```sql
SELECT *
FROM crosstab(
  $$ SELECT dept, band, COUNT(*) FROM emp_bands GROUP BY 1, 2 ORDER BY 1, 2 $$,
  $$ VALUES ('high'), ('low') $$
) AS ct(dept text, high bigint, low bigint);
```

The second argument lists the categories so that missing combinations become `NULL` in the right column; the one-argument form fills columns left to right and misplaces values when a category is missing. You must declare the output columns and their types in the `AS` clause, because SQL needs to know the result's shape before running it. That is the real limitation of every pivot in SQL: **the set of columns is fixed when the query is written**. If categories change at run time ("one column per month"), you either generate the SQL dynamically, return the long format and pivot in the application, or aggregate into a `jsonb` object with `jsonb_object_agg(category, value)`.

In most codebases `FILTER` is preferred over `crosstab`: it needs no extension, it is easier to read, and it works when columns have different aggregates.

## How it works internally

When you run `EXPLAIN` on a query with window functions, PostgreSQL shows a **WindowAgg** node. A typical plan for the ranking query looks like this:

```output
WindowAgg
  ->  Sort
        Sort Key: dept, salary DESC
        ->  Seq Scan on employees
```

The steps are:

1. **Produce input rows** — scan, join, filter and group as usual.
2. **Sort** by the `PARTITION BY` columns followed by the window `ORDER BY` columns. If an index already delivers rows in that order (an index on `(dept, salary DESC)`), the plan uses an Index Scan and skips the Sort node.
3. **WindowAgg** walks the sorted rows once. It recognises a partition boundary when the partition key changes, resets its state there, and for each row computes the function over the frame. Ranking functions keep a counter. Running aggregates keep a running state and add one row at a time. For a sliding frame, aggregates that have an inverse transition function (such as `SUM` and `COUNT` on most types) remove the row leaving the frame instead of recomputing; others (`MIN`, `MAX`) recompute over the frame, which is slower for wide frames.
4. Rows the frame might need to look back or ahead at are kept in a tuplestore buffer, which spills to disk when it exceeds `work_mem`.

If a query has windows with different orderings, PostgreSQL stacks several WindowAgg nodes with a Sort between each. Windows that share a sort order share a node. The cost is therefore dominated by sorting: roughly O(n log n) for n input rows per distinct ordering, plus O(n) for the walk. A Sort node reporting `Sort Method: external merge  Disk: ...` in `EXPLAIN ANALYZE` means the sort did not fit in `work_mem`. See [[c7-explain]] for reading plans.

PostgreSQL does not run the WindowAgg node itself in parallel workers; the scan below it can be parallel, with the rows gathered before the window step.

## In real systems

- **Dashboards and reporting** — running revenue, 7-day moving averages and week-over-week change (`LAG` with a 7-row offset over daily data) are standard analytics queries. They usually run against a read replica or a warehouse.
- **Latest row per entity** — "current price per product", "last known location per vehicle", "latest status per order" from an append-only history table. Teams use `ROW_NUMBER() ... = 1`, `DISTINCT ON`, or `LATERAL` depending on data size and indexes.
- **Deduplication** in data pipelines before adding a unique constraint, as shown in [[c7-top-n-per-group]].
- **Sessionization and funnel analysis** — splitting event streams into sessions with `LAG` and a running sum, and measuring time between steps.
- **Pagination over ranked data** — a leaderboard page "ranks 51–100" uses `RANK()` in a subquery. For deep pages, keyset pagination is faster than `OFFSET` (see [[c7-limit-offset-fetch]]).
- **Java backends** — with Spring Data JPA, window functions are written as native queries (`@Query(nativeQuery = true)`) or with jOOQ, which has a typed API for `rowNumber().over(partitionBy(...).orderBy(...))`. Hibernate 6's HQL also supports window functions.

For performance, the two levers are reducing the rows that reach the window step (filter in `WHERE` first, since windows run after it) and providing an index whose column order matches `PARTITION BY` then `ORDER BY` (see [[c7-composite-indexes]]), which can remove the sort.

## Trade-offs and alternatives

| Approach | Good for | Costs |
|---|---|---|
| Window function | Per-row analytics: ranks, running totals, neighbours | Sort per distinct ordering; must wrap to filter |
| `GROUP BY` | One summary row per group | Loses the detail rows |
| `GROUP BY` + join back | Simple per-group aggregates in old databases | Two passes, longer SQL |
| Correlated subquery | Rare one-off lookups | Re-evaluated per row; usually slowest |
| `DISTINCT ON` / `LATERAL ... LIMIT` | Top-1 / small top-N in PostgreSQL | Non-portable (`DISTINCT ON`); `LATERAL` needs an index to shine |
| Application code | Tiny result sets, very custom logic | Transfers all rows; logic duplicated outside the database |

Use window functions when each output row needs context from related rows. Do not use them for a plain total (`GROUP BY` or a bare aggregate is clearer and cheaper), and be wary of very large partitions with sliding `MIN`/`MAX` frames, which are computed less efficiently.

## Common mistakes

> [!MISTAKE] Filtering on a window function in WHERE
> `SELECT ..., ROW_NUMBER() OVER (...) AS rn FROM t WHERE rn = 1` fails, because `WHERE` runs before window functions and the alias does not exist yet. Compute the window in a subquery or CTE, filter in the outer query.

- **Expecting GROUP BY behaviour.** A window function never reduces the row count. If you see "duplicates" of the department average on every employee row, that is the intended result; use `GROUP BY` if you want one row per department.
- **Forgetting PARTITION BY.** `RANK() OVER (ORDER BY salary DESC)` ranks across the whole company. Add `PARTITION BY dept` for per-department ranks.
- **Non-unique ORDER BY with ROW_NUMBER.** Tied rows get arbitrary numbers, so dedupe and top-1 queries can pick different rows on different runs. Add the primary key as a tie-breaker.
- **LAST_VALUE with the default frame.** It returns the current row (or its last peer), not the partition's last row. Use `ROWS BETWEEN UNBOUNDED PRECEDING AND UNBOUNDED FOLLOWING`, or `FIRST_VALUE` with reversed order.
- **Running totals that jump on ties.** The default `RANGE` frame adds all peers at once. Use `ROWS` or a unique `ORDER BY` if each row should add only itself.
- **`ROWS n PRECEDING` for time windows over sparse data.** With missing days it spans more time than intended. Use `RANGE` with an `interval`.
- **Joins that multiply rows before the window.** Joining orders to order items before `COUNT(*) OVER (PARTITION BY user_id)` counts items, not orders. Aggregate or deduplicate before the window.
- **Missing outer ORDER BY.** The window's `ORDER BY` does not sort the output.

## Interview perspective

**"What is the difference between a window function and GROUP BY?"** Say that `GROUP BY` collapses each group into one row while a window function computes over a set of rows but returns a value for every input row. Then give an example where you need both detail and aggregate — salary next to department average — and mention that windows run after `GROUP BY`, so they can be applied to grouped results.

**"Get the highest-paid employee in each department."** Write the two-level query with `ROW_NUMBER() OVER (PARTITION BY dept ORDER BY salary DESC)` and `WHERE rn = 1` in the outer query. Strong answers ask how ties should be handled and switch to `RANK`/`DENSE_RANK` if all tied people should be returned, add a tie-breaker otherwise, and mention `DISTINCT ON` or `LATERAL` as PostgreSQL alternatives.

**"ROW_NUMBER vs RANK vs DENSE_RANK?"** Use a tie example: values 120, 110, 110, 95 give 1,2,3,4 / 1,2,2,4 / 1,2,2,3.

**"Find the second-highest salary."** `DENSE_RANK() ... = 2` in a subquery handles ties and returns nothing (rather than a wrong value) if there is no second distinct salary.

**Follow-ups to expect:** the frame clause and the `ROWS` vs `RANGE` difference on ties; why `LAST_VALUE` looks wrong; computing login streaks (gaps and islands with `date - ROW_NUMBER()`); sessionization with `LAG`; and how the database executes windows (sort, then a single pass) and how an index on the partition and order columns helps.

> [!INTERVIEW] Strong signal
> Mention the logical evaluation order unprompted when you wrap a window query in a subquery. It shows you know *why* the wrapper is needed, not just that it is.

## Practice

1. For each employee, show their salary, the department's maximum salary, and the difference between them.
2. Return the third-highest distinct salary in the company, or no row if there is none.
3. Using `daily`, show each day with the percentage change from the previous day, rounded to one decimal place.
4. Compute a running count of orders per user, and show only each user's third order.
5. In `logins`, find the longest streak per user (return one row per user, ties broken by the earliest streak).
6. Rewrite `SUM(revenue) OVER (ORDER BY day)` so that it gives the same result as the default but states the frame explicitly; then change it so ties on `day` would not be added together.
7. Pivot `employees` into one row per department with a column counting employees earning at least 100 and a column with the average salary of everyone else, using `FILTER`.

> [!HINT] Hint for exercise 5
> Build the islands with the date-minus-row-number trick, then apply `ROW_NUMBER() OVER (PARTITION BY user_id ORDER BY days DESC, streak_start)` to the island rows and keep number 1.

```quiz
Q: A query has `WHERE dept = 'eng'` and selects `COUNT(*) OVER ()`. What does that column show?
- [ ] 7, the number of rows in the table
- [x] 4, the number of rows left after WHERE
- [ ] 1 for each row
> Window functions run after `WHERE`, so the window only contains the four engineering rows. `OVER ()` makes the whole (filtered) result one window, so every row shows 4, not 1 and not the table size.
```

```quiz
Q: Salaries 120, 110, 110, 95 are ranked in descending order. What does `DENSE_RANK()` give Dara (95)?
- [ ] 4
- [x] 3
- [ ] 2
> `DENSE_RANK` gives tied rows the same rank and does not skip numbers, so 120 is 1, both 110s are 2, and 95 is 3. `RANK` would give 4 because it skips the position taken by the second tied row.
```

```quiz
Q: Why does `LAST_VALUE(name) OVER (PARTITION BY dept ORDER BY salary DESC)` usually not return the lowest-paid employee?
- [ ] LAST_VALUE ignores ORDER BY
- [ ] It needs a GROUP BY to work
- [x] The default frame ends at the current row and its peers, not at the end of the partition
> With an `ORDER BY` and no frame clause, the frame is `RANGE BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW`. The last row of that frame is the current row or its last peer. Extending the frame to `UNBOUNDED FOLLOWING` fixes it; ordering and grouping have nothing to do with the problem.
```

```quiz
Q: Points are 10, 20, 20, 30. What does `SUM(pts) OVER (ORDER BY pts)` show for the two rows with 20?
- [ ] 30 and 50
- [x] 50 and 50
- [ ] 20 and 20
> The default frame uses `RANGE`, whose `CURRENT ROW` includes all peers, so both tied rows see 10 + 20 + 20 = 50. Only an explicit `ROWS` frame would give 30 and 50, and then which row gets 30 would be arbitrary.
```

```quiz
Q: In the gaps-and-islands trick, why is `day - ROW_NUMBER()` constant within a streak?
- [ ] ROW_NUMBER restarts at each new streak
- [x] Within a streak both the day and the row number increase by exactly one per row
- [ ] Dates are stored as row numbers internally
> `ROW_NUMBER` restarts only per partition (per user), not per streak. Inside a run of consecutive days, both values step by one, so their difference stays the same; a gap makes the day jump further than the row number, changing the difference and starting a new group.
```

## Quick revision {#quick-revision}

- `f(...) OVER (PARTITION BY ... ORDER BY ... frame)`: computes per row over a window; never removes rows.
- Evaluation order: FROM → WHERE → GROUP BY → HAVING → **windows** → SELECT/DISTINCT → ORDER BY → LIMIT. No window functions in WHERE/HAVING; wrap in a subquery or CTE.
- `OVER ()` = whole result; `PARTITION BY` = separate windows; no `PARTITION BY` = one global window.
- `ORDER BY` in `OVER` orders the calculation and switches aggregates to the running default frame; it does not sort the output.
- Ties (peers): `ROW_NUMBER` 1,2,3,4 (arbitrary on ties); `RANK` 1,2,2,4; `DENSE_RANK` 1,2,2,3. Add a unique tie-breaker for repeatable `ROW_NUMBER`.
- `NTILE(n)` buckets; `PERCENT_RANK`, `CUME_DIST` fractions.
- `LAG/LEAD(expr, offset=1, default=NULL)`: neighbour by physical row in the partition; ignore frames.
- `FIRST_VALUE`, `LAST_VALUE`, `NTH_VALUE` use the frame; `LAST_VALUE` needs `UNBOUNDED FOLLOWING`.
- Default frame: with ORDER BY `RANGE UNBOUNDED PRECEDING TO CURRENT ROW` (includes peers); without, whole partition.
- `ROWS` counts rows; `RANGE` uses values (one ORDER BY column, offsets incl. intervals); `GROUPS` counts peer groups; `EXCLUDE CURRENT ROW | GROUP | TIES`.
- No `DISTINCT` in window aggregates in PostgreSQL 16; no `IGNORE NULLS`.
- `WINDOW w AS (...)`; `OVER w` or `OVER (w ROWS ...)`; cannot override PARTITION BY.
- Top-N: `ROW_NUMBER`/`RANK`/`DENSE_RANK` in a subquery, `WHERE rn <= N` outside; `DISTINCT ON`, `LATERAL` alternatives.
- Islands: `value - ROW_NUMBER()` as group key; state runs: flag starts with `LAG`, running `SUM` of flags.
- Pivot: `agg(...) FILTER (WHERE ...)` per column; `crosstab` from `tablefunc`; columns fixed at query-writing time.
- Execution: Sort by partition + order keys, then WindowAgg single pass; index on those columns can remove the sort.

## Key takeaways {#key-takeaways}

- A window function annotates each row with a value computed over related rows, keeping every row — the key difference from `GROUP BY`.
- Windows are computed after `WHERE`, `GROUP BY` and `HAVING`, so filtering on them always needs an outer query.
- `PARTITION BY` decides which rows belong together; `ORDER BY` decides their order and turns aggregates into running aggregates through the default frame.
- Ties drive most surprises: choose `ROW_NUMBER`, `RANK` or `DENSE_RANK` deliberately, add tie-breakers, and know that `RANGE` frames include peers.
- `LAG` and `LEAD` replace self-joins for neighbour comparisons and are the basis of change detection, sessionization and gaps-and-islands.
- State the frame explicitly whenever it matters, especially for `LAST_VALUE` and moving averages.
- The cost of window functions is mostly sorting; filter early and index the partition and order columns.
