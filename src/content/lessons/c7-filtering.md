---
summary: Almost every real query asks for some rows, not all of them, in a particular order, often with values relabelled on the way out. This lesson teaches the PostgreSQL tools for that — WHERE and its predicates (LIKE, IN, BETWEEN, IS NULL, EXISTS, ANY/ALL), conditional expressions (CASE, COALESCE, NULLIF), sorting, row limits and aliases — with special attention to the NULL traps that make queries silently return the wrong rows.
difficulty: beginner
minutes: 90
objectives:
  - Write WHERE clauses that combine comparison, pattern, list, range and NULL predicates and predict exactly which rows they keep
  - Explain why NOT IN returns no rows when its list or subquery contains NULL, and rewrite it with NOT EXISTS
  - Choose between EXISTS, IN, ANY and ALL for a subquery condition, including their behaviour on empty results
  - Use CASE, COALESCE and NULLIF to derive values, supply defaults and avoid division by zero
  - Sort results deterministically with ORDER BY, NULLS FIRST/LAST and tie-breakers, and paginate with LIMIT/OFFSET, FETCH or keyset pagination
  - Explain the logical processing order of a SELECT and use it to predict where column and table aliases are visible
---

## Introduction

A table in a real system holds thousands or millions of rows. A screen shows twenty of them: the in-stock products in one category, cheapest first, with a friendly label for anything running low. Getting from the table to that screen is the job of the clauses in this lesson. `WHERE` decides **which rows** survive. `CASE`, `COALESCE` and `NULLIF` decide **what values** each row shows. `ORDER BY` decides the **order**, and `LIMIT` or `FETCH` decides **how many** rows come back. Aliases give the pieces readable names.

Each of these looks simple, and each has a trap that produces wrong answers without an error. `NOT IN` returns nothing when a `NULL` sneaks into its list. `BETWEEN` on timestamps loses almost a whole day of data. `LIKE '%50%%'` does not mean what it looks like. A page of results without a tie-breaker in `ORDER BY` can show the same row twice across two pages. The lesson builds each tool from its definition and then shows the trap with real rows, so you learn to see it before production does.

The dialect is **PostgreSQL 16**. Most of what follows is standard SQL; where PostgreSQL adds something of its own (`ILIKE`, the default position of NULLs when sorting, `LIMIT`), the text says so. The row results in this lesson were cross-checked by running the portable queries against an equivalent dataset; no PostgreSQL server was available while writing, so the PostgreSQL-only features and the error messages are shown as the PostgreSQL 16 documentation describes them. Run them yourself in [[c7-psql]].

## Before you start

- [[c7-sql-syntax-types]] — the grammar of SQL: literals, types, operators and casts. You need it to read the expressions inside `WHERE`.
- [[c7-null-three-valued-logic]] — the single most important prerequisite. `WHERE` keeps a row only when its condition is **true**; unknown is dropped just like false. Every NULL trap in this lesson follows from that rule.
- [[c7-crud]] — the basic `SELECT … FROM …` statement this lesson extends.
- [[c7-logical-operators]] — how `AND`, `OR` and `NOT` combine conditions, and why `AND` binds tighter than `OR` ([[c7-operator-precedence]]).

### The example data

Every example uses the same two small tables, so you can check each result by eye. Create them in any PostgreSQL database to follow along.

```sql title="setup.sql"
CREATE TABLE products (
    id              integer PRIMARY KEY,
    name            text    NOT NULL,
    category        text,                 -- NULL: not yet categorised
    price           numeric(8,2) NOT NULL,
    stock           integer NOT NULL,
    discontinued_on date                  -- NULL: still sold
);

INSERT INTO products VALUES
    (1, 'Desk Lamp',       'lighting',    24.99,  40, NULL),
    (2, 'Floor Lamp',      'lighting',    89.00,   0, NULL),
    (3, 'Oak Desk',        'furniture',  349.00,   5, NULL),
    (4, 'desk mat',        'accessories', 19.50, 120, NULL),
    (5, 'Office Chair',    'furniture',  199.00,  12, '2024-03-01'),
    (6, 'Cable Tray',      NULL,          15.00,  60, NULL),
    (7, '50% Off Sticker', 'accessories',  0.00, 500, NULL);

CREATE TABLE orders (
    id          integer PRIMARY KEY,
    product_id  integer,                  -- NULL: custom item, no catalogue product
    customer    text    NOT NULL,
    quantity    integer NOT NULL,
    ordered_at  timestamp NOT NULL,
    coupon      text
);

INSERT INTO orders VALUES
    (101, 1,    'ana',   2, '2024-05-01 09:15:00', 'SPRING'),
    (102, 3,    'ben',   1, '2024-05-01 18:40:00', NULL),
    (103, 1,    'chloe', 1, '2024-05-02 00:00:00', NULL),
    (104, 4,    'ana',   3, '2024-05-02 23:59:30', 'SPRING'),
    (105, 5,    'dev',   1, '2024-05-03 11:05:00', NULL),
    (106, NULL, 'erin',  1, '2024-05-04 10:00:00', NULL);
```

Notice the deliberate awkward cases: one product with a `NULL` category, one name in lower case, a name containing `%`, an order placed at exactly midnight, and an order with no product. Each one exists to expose a trap.

## The intuition

Picture the database answering a query as a small assembly line. Rows come off the table at one end. A **filter** station (`WHERE`) throws away rows that fail a test. A **shaping** station (the `SELECT` list) computes the columns each surviving row will show. A **sorting** station (`ORDER BY`) lines them up. A **cutting** station (`LIMIT`/`FETCH`) keeps the first few and discards the rest.

Two consequences of this picture explain most of the rules below. First, the filter runs **before** the shaping station, so a name you invent in the `SELECT` list (an alias) does not exist yet when `WHERE` runs. Second, cutting only makes sense **after** sorting: "the first ten rows" is meaningless until the rows are in a defined order. The picture is the *logical* order — the meaning of the query. The planner is free to execute it differently (using an index to read rows already sorted, for instance) as long as the result is the same; the "How it works internally" section returns to this.

## WHERE {#c7-where}

`WHERE` is the clause that **filters rows**. It holds a boolean condition, and the query keeps exactly those rows for which the condition evaluates to `true`. Rows where it evaluates to `false` **or to `NULL` (unknown)** are discarded. That second half is the rule beginners miss, and it is the root of every NULL trap in this lesson.

```sql
SELECT id, name, stock
FROM products
WHERE category = 'lighting' AND stock > 0;
```

```output
 id |   name    | stock
----+-----------+-------
  1 | Desk Lamp |    40
(1 row)
```

The database evaluates the condition once per row. For Desk Lamp, `'lighting' = 'lighting'` is true and `40 > 0` is true, so the row is kept. Floor Lamp fails `stock > 0`. The furniture rows fail the first test. Cable Tray is the interesting one: `NULL = 'lighting'` is not false but **unknown**, and `unknown AND true` is unknown, so the row is dropped. Here that is what you wanted, but the same mechanism will surprise you with `<>` in a moment.

### What can go in WHERE

The condition is any expression of type `boolean`. That includes comparisons (`=`, `<>`, `<`, `>=`), the predicates taught in the rest of this lesson (`LIKE`, `IN`, `BETWEEN`, `IS NULL`, `EXISTS`, `ANY`), boolean columns on their own (`WHERE is_active`), function calls that return boolean, and any combination with `AND`, `OR` and `NOT`. It cannot contain aggregate functions such as `count(*)`, because aggregates are computed after filtering, from groups of rows; filtering on an aggregate is the job of `HAVING`, taught in [[c7-aggregations]].

### The `<>` trap

Suppose you want every product that is not lighting:

```sql
SELECT id, name FROM products WHERE category <> 'lighting';
```

```output
 id |      name
----+-----------------
  3 | Oak Desk
  4 | desk mat
  5 | Office Chair
  7 | 50% Off Sticker
(4 rows)
```

Cable Tray is missing. Its category is `NULL`, `NULL <> 'lighting'` is unknown, and unknown rows are dropped. Whether that is a bug depends on the question. "Products we know are not lighting" — correct. "Everything except lighting" — wrong. When you mean the second, say so: `WHERE category <> 'lighting' OR category IS NULL`, or more compactly `WHERE category IS DISTINCT FROM 'lighting'` (see [[c7-is-null|IS NULL, IS DISTINCT FROM]]).

### Combining conditions safely

`AND` binds tighter than `OR`, so `WHERE category = 'lighting' OR category = 'furniture' AND stock > 0` means `lighting OR (furniture AND in stock)` — it returns the out-of-stock Floor Lamp. When a condition mixes `AND` and `OR`, add parentheses even when you believe the default is right; the next reader will not have to check.

```sql
-- in-stock products in either category
WHERE (category = 'lighting' OR category = 'furniture') AND stock > 0
```

### WHERE and indexes

A condition of the form `column operator constant` — `price < 50`, `id = 7` — can be answered by an index on that column instead of reading every row. Wrapping the column in a function or arithmetic, as in `WHERE price * 1.2 < 60` or `WHERE lower(name) = 'desk mat'`, generally prevents an ordinary index on that column from being used, because the index stores `price`, not `price * 1.2`. Rewriting as `price < 50` (or creating an index on the expression) restores it. Conditions that can use an index this way are called **sargable**; [[c7-sargability]] covers the rules in depth.

## LIKE, ILIKE & Wildcards {#c7-like-ilike}

`=` compares whole values exactly. Search boxes need something looser: names that *start with* "Desk", emails that *end with* "@example.com". `LIKE` is SQL's **pattern-matching** operator. `string LIKE pattern` is true when the whole string matches the pattern, where two characters in the pattern have special meaning: `%` matches any sequence of zero or more characters, and `_` matches exactly one character. Every other character matches only itself.

```sql
SELECT id, name FROM products WHERE name LIKE 'Desk%';
```

```output
 id |   name
----+-----------
  1 | Desk Lamp
(1 row)
```

`'Desk%'` means "the characters `D`, `e`, `s`, `k`, then anything". Desk Lamp matches. `desk mat` does not, because **`LIKE` is case-sensitive** in PostgreSQL: lower-case `d` is a different character from `D`. Oak Desk does not match either: the pattern is anchored at the start, and Oak Desk starts with `O`.

That anchoring is the second thing to internalise. `LIKE` always matches the **entire** string. `name LIKE 'Desk'` is true only for a name that is exactly `Desk`; it behaves like `=`. To find "contains", put `%` on both sides:

```sql
SELECT id, name FROM products WHERE name LIKE '%desk%';
```

```output
 id |   name
----+----------
  4 | desk mat
(1 row)
```

Only the lower-case match is found. For a case-insensitive search PostgreSQL offers **`ILIKE`**, a PostgreSQL extension that is not in the SQL standard:

```sql
SELECT id, name FROM products WHERE name ILIKE '%desk%';
```

```output
 id |   name
----+-----------
  1 | Desk Lamp
  3 | Oak Desk
  4 | desk mat
(3 rows)
```

`ILIKE` compares according to the case rules of the database's locale. The portable alternative, which works in every database, is to lower-case both sides: `WHERE lower(name) LIKE '%desk%'`. Other databases differ here: MySQL's default collations make plain `LIKE` case-insensitive already, and SQL Server's case behaviour depends on the column's collation. Code moved between databases often changes behaviour at exactly this point.

PostgreSQL also spells these operators as symbols, which you will meet in query plans and older code: `~~` is `LIKE`, `~~*` is `ILIKE`, and `!~~` / `!~~*` are their negations. `NOT LIKE` and `NOT ILIKE` are the readable forms.

### Escaping a literal % or _

What if the text you are searching for contains `%`? The product `50% Off Sticker` is a good test. The pattern `'%50%%'` does *not* mean "contains 50%". It means "anything, `5`, `0`, anything, anything" — it matches every string containing `50`, so it would also match `Model 500 Lamp`. To match a literal `%`, put an **escape character** before it. In PostgreSQL the default escape character is the backslash:

```sql
SELECT id, name FROM products WHERE name LIKE '%50\%%';
```

```output
 id |      name
----+-----------------
  7 | 50% Off Sticker
(1 row)
```

Read the pattern left to right: `%` (anything), `5`, `0`, `\%` (a literal percent sign), `%` (anything). You can choose a different escape character with the `ESCAPE` clause, which is clearer and portable: `name LIKE '%50!%%' ESCAPE '!'`. `ESCAPE ''` turns escaping off entirely.

This matters for security as well as correctness. If a search box passes the user's text into a `LIKE` pattern, a user who types `%` or `_` changes the meaning of the search. Bind the text as a parameter ([[c7-bind-parameters]]) to prevent SQL injection, *and* escape `\`, `%` and `_` in it before adding your own wildcards, so the user's characters are matched literally.

### NULL and LIKE

`NULL LIKE 'a%'` is `NULL`, and so is `'abc' LIKE NULL`. As with every comparison, a NULL on either side makes the result unknown and the row is filtered out. `NOT LIKE` does not rescue it: `NULL NOT LIKE 'a%'` is also unknown.

### Performance of LIKE

Whether `LIKE` can use an index depends on the pattern's shape. A pattern with a fixed prefix (`'Desk%'`) is really a range: every string from `Desk` up to just before `Desl`. A B-tree index can serve that range, but in PostgreSQL only if the index's ordering matches plain byte order — that is, the column uses the `C` collation, or the index is built with the `text_pattern_ops` operator class (`CREATE INDEX ON products (name text_pattern_ops)`). With a typical locale such as `en_US.UTF-8`, an ordinary index does not support `LIKE` prefixes.

A pattern that starts with a wildcard (`'%desk%'`) has no prefix, so no B-tree can help; the database reads every row. For "contains" searches on large tables, the `pg_trgm` extension provides trigram indexes (GIN or GiST) that do support `LIKE` and `ILIKE` with leading wildcards, and full-text search ([[c7-full-text-search]]) is the right tool for searching words in prose. Both are beyond this lesson; the takeaway is that `'%term%'` on a big table is a full scan unless you plan for it.

### Beyond LIKE

When `%` and `_` are not expressive enough, PostgreSQL has two more matchers. `SIMILAR TO` is the SQL standard's hybrid of `LIKE` and regular expressions; it is rarely used. POSIX regular expressions, with the operators `~` (case-sensitive) and `~*` (case-insensitive), are the practical choice: `name ~ '^(Desk|Floor) '` matches names starting with `Desk ` or `Floor `. Unlike `LIKE`, a regular expression is *not* anchored unless you write `^` and `$`. [[c7-regex-functions]] covers them.

## SQL Wildcards {#c7-wildcards}

A **wildcard** is a character in a `LIKE` pattern that stands for other characters instead of matching itself. Standard SQL defines exactly two:

| Wildcard | Matches | Example pattern | Matches | Does not match |
|---|---|---|---|---|
| `%` | any sequence of zero or more characters | `'Lamp%'` | `Lamp`, `Lamps`, `Lamp shade` | `Desk Lamp` |
| `_` | exactly one character | `'_ak Desk'` | `Oak Desk` | `Oak  Desk`, `ak Desk` |

The difference between "zero or more" and "exactly one" is where mistakes happen. `'%'` matches every non-NULL string, including the empty string `''`. `'_'` matches only strings of length one, and `'___'` only strings of length three. Combine them to express lengths: `'___%'` means "at least three characters".

```sql
SELECT id, name FROM products WHERE name LIKE '___ Desk';
```

```output
 id |   name
----+----------
  3 | Oak Desk
(1 row)
```

Three underscores match `O`, `a`, `k`; then a literal space and `Desk`. The underscore counts **characters**, not bytes, so in a UTF-8 database `_` matches `é` as one character.

Because wildcards are just characters with a special meaning, the literal characters `%` and `_` need escaping when you want to match them, as shown in [[c7-like-ilike|LIKE, ILIKE & Wildcards]]. The underscore case is easy to forget: `WHERE email LIKE 'first_last%'` also matches `firstXlast@...`, because `_` is a wildcard. Write `'first\_last%'`.

### Wildcards in other databases

Many tutorials online show wildcards PostgreSQL does not understand, which is why the curriculum lists this as its own concept. SQL Server's `LIKE` adds **character classes**: `[abc]` matches one of `a`, `b`, `c`; `[a-f]` matches a range; `[^abc]` matches anything else. In PostgreSQL, `[` and `]` in a `LIKE` pattern are ordinary characters, so `LIKE '[DF]%'` looks for names beginning with a literal `[`. Microsoft Access uses `*` and `?` in place of `%` and `_`. If you need character classes in PostgreSQL, use a regular expression: `name ~ '^[DF]'`.

| Feature | PostgreSQL `LIKE` | SQL Server `LIKE` | PostgreSQL regex `~` |
|---|---|---|---|
| Any sequence | `%` | `%` | `.*` |
| One character | `_` | `_` | `.` |
| Character class | not supported | `[a-f]`, `[^a-f]` | `[a-f]`, `[^a-f]` |
| Anchored to whole string | always | always | only with `^` and `$` |

## IN, NOT IN & NULL Trap {#c7-in-not-in}

`IN` tests whether a value equals **any member of a list**. `category IN ('lighting', 'furniture')` is shorthand for `category = 'lighting' OR category = 'furniture'`, and that expansion is the best way to predict its behaviour — including with NULLs.

```sql
SELECT id, name, category
FROM products
WHERE category IN ('lighting', 'furniture');
```

```output
 id |     name     | category
----+--------------+-----------
  1 | Desk Lamp    | lighting
  2 | Floor Lamp   | lighting
  3 | Oak Desk     | furniture
  5 | Office Chair | furniture
(4 rows)
```

The list can also come from a subquery, which is where `IN` becomes useful: "products that have been ordered" is `WHERE id IN (SELECT product_id FROM orders)`. The subquery must return exactly one column. Subqueries in general are taught in [[c7-subqueries]]; here we only need the idea that they produce a list of values.

### How IN treats NULL

Expand `x IN (a, b, c)` to `x = a OR x = b OR x = c` and apply three-valued logic:

- If any comparison is true, the `OR` is true. A match wins regardless of NULLs elsewhere.
- If none is true but at least one is unknown (because `x` or a list member is NULL), the result is **unknown**.
- Only if every comparison is false is the result false.

So `NULL IN ('lighting', 'furniture')` is unknown, and Cable Tray is excluded above. That is usually what you want for `IN`. The trouble begins with its negation.

### The NOT IN trap

`x NOT IN (a, b, c)` is `NOT (x = a OR x = b OR x = c)`, which by De Morgan's law is `x <> a AND x <> b AND x <> c`. For this to be true, **every** comparison must be true. If any list member is NULL, `x <> NULL` is unknown, and `true AND unknown` is unknown. The result can never be true, so **`NOT IN` with a NULL in its list returns no rows at all**.

```sql
SELECT id, name FROM products WHERE id NOT IN (1, 3, NULL);
```

```output
 id | name
----+------
(0 rows)
```

Nobody writes a literal NULL into a list. They write a subquery over a nullable column, which is the same thing in disguise. "Products that have never been ordered":

```sql
SELECT id, name
FROM products
WHERE id NOT IN (SELECT product_id FROM orders);
```

```output
 id | name
----+------
(0 rows)
```

Products 2, 6 and 7 have no orders, yet the query returns nothing. Order 106 has `product_id = NULL`, so the subquery's list contains a NULL, and every row's `NOT IN` evaluates to false or unknown. The query worked in testing, when no custom orders existed, and broke the day the first one was created. No error, just an empty result.

Two fixes, in order of preference:

```sql
-- 1. NOT EXISTS: never affected by NULLs (see the EXISTS section)
SELECT p.id, p.name
FROM products AS p
WHERE NOT EXISTS (SELECT 1 FROM orders AS o WHERE o.product_id = p.id);

-- 2. Keep NOT IN but remove NULLs from the subquery
SELECT id, name
FROM products
WHERE id NOT IN (SELECT product_id FROM orders WHERE product_id IS NOT NULL);
```

```output
 id |      name
----+-----------------
  2 | Floor Lamp
  6 | Cable Tray
  7 | 50% Off Sticker
(3 rows)
```

Both return the same three rows. `NOT EXISTS` is the better habit: it states the question directly ("there is no order for this product"), it cannot be broken by a NULL added later, and PostgreSQL plans it as an **anti-join**, which is usually at least as fast. PostgreSQL cannot turn `NOT IN (subquery)` into an anti-join precisely because of the NULL semantics, so for large subqueries `NOT IN` can be much slower as well as fragile.

Note one more NULL case: if the value on the *left* is NULL, `NULL NOT IN (1, 2)` is unknown too, so a row whose own column is NULL is never returned by `NOT IN`. That is how Cable Tray disappears from `WHERE category NOT IN ('lighting', 'furniture')`.

> [!WARNING] NOT IN and nullable columns
> Treat `NOT IN (SELECT col …)` as a bug unless `col` is declared `NOT NULL`. Even then, prefer `NOT EXISTS`: a later migration may make the column nullable without anyone revisiting this query.

### Lists from application code

PostgreSQL rejects an empty list: `WHERE id IN ()` is a syntax error. That matters when the list comes from user input, such as "show these selected ids". Rather than building `IN (…)` text with a variable number of placeholders, pass a single array parameter and use `= ANY`: `WHERE id = ANY($1)` with `$1` bound to an `integer[]`. An empty array then simply matches nothing, and the statement text stays the same for every list size, which helps prepared statements ([[c7-prepared-statements]]). The [[c7-any|ANY]] section explains the operator.

## BETWEEN & Range Boundaries {#c7-between}

`BETWEEN` tests whether a value lies **inside a range, including both ends**. `x BETWEEN low AND high` means exactly `x >= low AND x <= high`.

```sql
SELECT id, name, price
FROM products
WHERE price BETWEEN 19.50 AND 89.00;
```

```output
 id |    name    | price
----+------------+-------
  1 | Desk Lamp  | 24.99
  2 | Floor Lamp | 89.00
  4 | desk mat   | 19.50
(3 rows)
```

Both boundary rows — `19.50` and `89.00` — are included. Three details follow from the expansion:

- **Order matters.** `price BETWEEN 89.00 AND 19.50` expands to `price >= 89 AND price <= 19.50`, which no value satisfies, so it returns zero rows without complaint. PostgreSQL offers `BETWEEN SYMMETRIC`, which swaps the bounds if needed; it is rarely used.
- **NOT BETWEEN** is `x < low OR x > high`, so it excludes both boundaries.
- **NULLs**: if `x` or either bound is NULL, the result is usually unknown and the row is dropped.

### The timestamp trap

`BETWEEN` is natural for numbers with a fixed precision. It is a trap for **continuous** values such as timestamps. Suppose you want all orders placed on 1 and 2 May:

```sql
SELECT id, ordered_at
FROM orders
WHERE ordered_at BETWEEN '2024-05-01' AND '2024-05-02';
```

```output
 id  |     ordered_at
-----+---------------------
 101 | 2024-05-01 09:15:00
 102 | 2024-05-01 18:40:00
 103 | 2024-05-02 00:00:00
(3 rows)
```

The literal `'2024-05-02'` is converted to the timestamp `2024-05-02 00:00:00` — the very first instant of 2 May. So the range ends at midnight, includes order 103 (placed at exactly midnight) and excludes order 104 and everything else on 2 May. The query looks right and loses almost a day of data.

Patching the end to `'2024-05-02 23:59:59'` is a common but wrong fix: it misses order times like `23:59:59.5`, because PostgreSQL timestamps have microsecond precision. The robust pattern is a **half-open range**: inclusive start, exclusive end.

```sql
SELECT id, ordered_at
FROM orders
WHERE ordered_at >= '2024-05-01'
  AND ordered_at <  '2024-05-03';
```

```output
 id  |     ordered_at
-----+---------------------
 101 | 2024-05-01 09:15:00
 102 | 2024-05-01 18:40:00
 103 | 2024-05-02 00:00:00
 104 | 2024-05-02 23:59:30
(4 rows)
```

Half-open ranges have a second advantage: consecutive ranges tile without overlap or gaps. Day N is `[N, N+1)`, day N+1 is `[N+1, N+2)`, and every instant belongs to exactly one day. With inclusive `BETWEEN`, an order at exactly midnight belongs to two days and gets counted twice in a daily report. Use `BETWEEN` for integers and dates (where `date BETWEEN '2024-05-01' AND '2024-05-02'` correctly covers two whole days); use `>=` and `<` for timestamps and decimals.

Both forms are sargable: an index on `ordered_at` serves either. What is *not* sargable is the tempting alternative `WHERE ordered_at::date = '2024-05-01'`, which casts every row's column; see [[c7-casts-conversion]].

## IS NULL, IS DISTINCT FROM {#c7-is-null}

Because `NULL` means "unknown", comparing it with `=` never produces true: `category = NULL` is unknown for every row, including rows whose category *is* NULL. SQL therefore has dedicated predicates for asking about NULL. **`x IS NULL`** is true when `x` is NULL and false otherwise; **`x IS NOT NULL`** is the opposite. They never return unknown, which is exactly what makes them useful.

```sql
SELECT id, name FROM products WHERE category = NULL;   -- always empty
SELECT id, name FROM products WHERE category IS NULL;
```

```output
 id | name
----+------
(0 rows)

 id |    name
----+------------
  6 | Cable Tray
(1 row)
```

The first query is a classic bug: it is valid SQL, runs without error and returns nothing. (PostgreSQL has a setting, `transform_null_equals`, that rewrites `= NULL` to `IS NULL` for compatibility with old Microsoft Access clients. It is off by default and should stay off.)

The same applies on the write side. `UPDATE products SET category = NULL` is correct — that is an assignment, not a comparison — but `DELETE FROM products WHERE discontinued_on = NULL` deletes nothing.

### IS DISTINCT FROM

Often you want an equality test that treats NULL as an ordinary value: two NULLs are "the same", and NULL differs from every non-NULL value. That is **`IS NOT DISTINCT FROM`**, and its negation **`IS DISTINCT FROM`**. Both are in the SQL standard; PostgreSQL has supported them for a long time, while MySQL offers the equivalent `<=>` operator instead.

| `a` | `b` | `a = b` | `a <> b` | `a IS NOT DISTINCT FROM b` | `a IS DISTINCT FROM b` |
|---|---|---|---|---|---|
| 1 | 1 | true | false | true | false |
| 1 | 2 | false | true | false | true |
| 1 | NULL | NULL | NULL | false | true |
| NULL | NULL | NULL | NULL | true | false |

Returning to the `<>` trap from the WHERE section, "everything that is not lighting, including uncategorised" is:

```sql
SELECT id, name FROM products WHERE category IS DISTINCT FROM 'lighting';
```

```output
 id |      name
----+-----------------
  3 | Oak Desk
  4 | desk mat
  5 | Office Chair
  6 | Cable Tray
  7 | 50% Off Sticker
(5 rows)
```

Cable Tray is now included. `IS DISTINCT FROM` shines in change detection — "update only rows whose value actually changed" is `WHERE old.email IS DISTINCT FROM new.email`, which correctly handles a change from NULL to a value — and in joins on nullable columns.

The cost is performance: in PostgreSQL 16 `IS DISTINCT FROM` is not an operator a B-tree index can search on, so `WHERE category IS NOT DISTINCT FROM $1` cannot use an index on `category` the way `category = $1` can. On a large table, the explicit form `category = $1 OR (category IS NULL AND $1 IS NULL)` is sometimes used instead.

### Other IS predicates

For boolean values, `IS TRUE`, `IS FALSE` and `IS UNKNOWN` (plus their `NOT` forms) also never return NULL. `WHERE flag IS NOT TRUE` keeps rows where `flag` is false *or* NULL, whereas `WHERE NOT flag` keeps only false rows.

One subtlety applies to **row values**. `ROW(a, b) IS NULL` is true only when *all* fields are NULL, and `ROW(a, b) IS NOT NULL` only when *all* fields are non-NULL. So for `ROW(1, NULL)` both are false — `IS NOT NULL` is not the negation of `IS NULL` for rows. This rarely matters for single columns, but it surprises people who test a whole composite value.

## EXISTS & NOT EXISTS {#c7-exists}

`EXISTS (subquery)` is true when the subquery returns **at least one row**, and false when it returns none. It does not look at the values in those rows at all — only at whether there are any. That is why it is conventionally written with `SELECT 1`: the select list is irrelevant.

```sql
SELECT p.id, p.name
FROM products AS p
WHERE EXISTS (
    SELECT 1 FROM orders AS o WHERE o.product_id = p.id
);
```

```output
 id |     name
----+--------------
  1 | Desk Lamp
  3 | Oak Desk
  4 | desk mat
  5 | Office Chair
(4 rows)
```

The subquery mentions `p.id`, a column of the **outer** query. Such a subquery is **correlated**: conceptually it is re-evaluated for each product row, with `p.id` replaced by that row's id. For product 1 it asks "is there an order with `product_id = 1`?" — yes, two of them — so product 1 is kept, **once**. That last point is the main difference from joining the tables: a join from products to orders would produce Desk Lamp twice, once per matching order, while `EXISTS` only asks a yes/no question per product. This pattern — keep rows of A that have a match in B, without duplicating them — is called a **semi-join**; its negation is an **anti-join**. [[c7-semi-anti-join]] and [[c7-correlated-subquery]] go deeper.

### Why NOT EXISTS is NULL-safe

`EXISTS` returns only true or false, never unknown. The subquery's `WHERE o.product_id = p.id` may evaluate to unknown for order 106 (whose `product_id` is NULL), but that only means order 106 is not counted as a match. It cannot poison the whole answer the way a NULL poisons `NOT IN`. That is why the "never ordered" query is correct with `NOT EXISTS`:

```sql
SELECT p.id, p.name
FROM products AS p
WHERE NOT EXISTS (
    SELECT 1 FROM orders AS o WHERE o.product_id = p.id
);
```

```output
 id |      name
----+-----------------
  2 | Floor Lamp
  6 | Cable Tray
  7 | 50% Off Sticker
(3 rows)
```

### EXISTS vs IN vs JOIN

For a positive test, `WHERE id IN (SELECT product_id FROM orders)` and the `EXISTS` form return the same rows, and PostgreSQL usually turns both into the same semi-join plan. Choose by readability: `IN` reads well when the subquery is an independent list; `EXISTS` reads well when the condition involves several columns (`WHERE o.product_id = p.id AND o.quantity > 1`), which `IN` can express only with row comparisons. For the negative test, use `NOT EXISTS`. Use a join only when you need columns *from* the other table in the output, and remember it multiplies rows.

A common inefficiency is counting when you only need to know whether something exists: `WHERE (SELECT count(*) FROM orders o WHERE o.product_id = p.id) > 0` must count every matching order, while `EXISTS` can stop at the first one.

## ANY, ALL & Array Comparisons {#c7-any-all}

`IN` only tests equality. Sometimes you need another comparison against a set of values: "more expensive than *some* lamp", "cheaper than *every* piece of furniture". SQL generalises `IN` with two **quantified comparisons**: `x op ANY (set)` is true if the comparison holds for at least one member, and `x op ALL (set)` is true if it holds for every member. `op` is any comparison operator: `=`, `<>`, `<`, `<=`, `>`, `>=`.

The set can come from two places:

- A **subquery** returning one column: `price > ANY (SELECT price FROM products WHERE category = 'lighting')`. This form is standard SQL.
- An **array**: `id = ANY (ARRAY[1, 3, 9])` or `id = ANY ($1)` with an array parameter. This form is a PostgreSQL feature built on its array type ([[c7-arrays]]).

The two relationships to remember:

| Quantified form | Equivalent to |
|---|---|
| `x = ANY (set)` | `x IN (set)` |
| `x <> ALL (set)` | `x NOT IN (set)` — including the NULL trap |

The sections below take each quantifier in turn. Both inherit three-valued logic in the same way `IN` does, and both have a behaviour on an **empty set** that you should know by heart: `ANY` over nothing is false, `ALL` over nothing is true.

### ANY / SOME {#c7-any}

`x op ANY (set)` is true when `x op member` is true for **at least one** member of the set. `SOME` is a synonym from the SQL standard; `ANY` is far more common. Think of it as an `OR` across the members: `x > ANY (a, b, c)` means `x > a OR x > b OR x > c`.

```sql
SELECT id, name, price
FROM products
WHERE price > ANY (SELECT price FROM products WHERE category = 'lighting');
```

```output
 id |     name     | price
----+--------------+--------
  2 | Floor Lamp   |  89.00
  3 | Oak Desk     | 349.00
  5 | Office Chair | 199.00
(3 rows)
```

The lamps cost 24.99 and 89.00. "More than any lamp" in SQL means "more than at least one lamp", which is "more than the cheapest lamp": anything above 24.99. Floor Lamp itself qualifies, since 89.00 is more than 24.99. In English "more than any" often means "more than all", so read `ANY` as "at least one" to avoid that confusion.

**`= ANY` is the array form of `IN`**, and this is its most common use in application code:

```sql
SELECT id, name FROM products WHERE id = ANY (ARRAY[1, 3, 9]);
```

```output
 id |   name
----+-----------
  1 | Desk Lamp
  3 | Oak Desk
(2 rows)
```

Id 9 does not exist and is simply not matched. From Java or Node you bind one array parameter (`WHERE id = ANY (?)` with JDBC's `createArrayOf("integer", ids)`), and the same statement works for one id or a thousand, including zero.

The NULL rules follow from the `OR` picture. If some member compares true, the result is true. If none is true and some comparison is unknown — a NULL member or a NULL `x` — the result is NULL. If the set is **empty**, there is no member to make it true, so the result is **false**.

One trap deserves its own paragraph: **`<> ANY` almost never means what people intend**. `x <> ANY (set)` is true if `x` differs from *at least one* member. For any set with two different values, every `x` differs from at least one of them, so `status <> ANY (ARRAY['done', 'cancelled'])` is true for `'done'` itself. What the writer wanted — "not one of these" — is `<> ALL`, or `NOT (status = ANY (...))`.

### ALL {#c7-all}

`x op ALL (set)` is true when `x op member` is true for **every** member of the set. Think of it as an `AND` across the members: `x > ALL (a, b, c)` means `x > a AND x > b AND x > c`.

```sql
SELECT id, name, price
FROM products
WHERE price > ALL (SELECT price FROM products WHERE category = 'lighting');
```

```output
 id |     name     | price
----+--------------+--------
  3 | Oak Desk     | 349.00
  5 | Office Chair | 199.00
(2 rows)
```

To beat every lamp, a price must exceed the most expensive lamp, 89.00. Floor Lamp drops out because 89.00 is not greater than itself. For `>` and `<`, `ALL` is equivalent to comparing with the `max` or `min` of the set — with two differences that matter: NULLs and the empty set.

**The empty set makes ALL true.** "Every member satisfies the comparison" is vacuously true when there are no members. This surprises people:

```sql
SELECT count(*)
FROM products
WHERE price > ALL (SELECT price FROM products WHERE category = 'garden');
```

```output
 count
-------
     7
(1 row)
```

There are no garden products, so every product is "more expensive than all garden products". The `max` version, `price > (SELECT max(price) FROM products WHERE category = 'garden')`, behaves differently: `max` over no rows is NULL, the comparison is unknown, and the query returns zero rows. Neither is wrong; they answer different questions, and you should pick the one whose empty case matches your intent.

**NULL members block a true result.** From the `AND` picture: if any comparison is false, `ALL` is false; otherwise, if any is unknown, the result is NULL; only if all are true is it true. Since `x <> ALL (set)` is exactly `NOT IN`, this is the NOT IN trap again in another form: `id <> ALL (SELECT product_id FROM orders)` returns no rows while order 106 exists.

`= ALL` is occasionally useful with arrays — `5 = ALL (ARRAY[5, 5, 5])` asks whether every element equals 5 — and `<> ALL` with an array is the NULL-aware way to write "not in this list" when the array is known to contain no NULLs.

## CASE Expressions {#c7-case}

So far every tool decided which rows to keep. `CASE` decides **what value an expression produces**, row by row, based on conditions. It is SQL's if/else, and because it is an expression rather than a statement, it can appear anywhere a value can: in the `SELECT` list, in `WHERE`, in `ORDER BY`, inside function calls and aggregates.

There are two forms. The **searched** form tests a sequence of independent boolean conditions:

```sql
SELECT id, name, stock,
       CASE
           WHEN stock = 0  THEN 'out of stock'
           WHEN stock < 20 THEN 'low'
           ELSE 'ok'
       END AS stock_status
FROM products
ORDER BY id;
```

```output
 id |      name       | stock | stock_status
----+-----------------+-------+--------------
  1 | Desk Lamp       |    40 | ok
  2 | Floor Lamp      |     0 | out of stock
  3 | Oak Desk        |     5 | low
  4 | desk mat        |   120 | ok
  5 | Office Chair    |    12 | low
  6 | Cable Tray      |    60 | ok
  7 | 50% Off Sticker |   500 | ok
(7 rows)
```

The `WHEN` branches are tested **top to bottom, and the first true one wins**. Floor Lamp has stock 0, which also satisfies `stock < 20`, but the first branch already matched, so it is labelled `out of stock`. Order your branches from most specific to most general, exactly as you would an `if / else if` chain in Java. If no branch is true and there is no `ELSE`, the result is **NULL** — a silent gap that is easy to miss, so include an `ELSE` unless NULL is genuinely the right answer.

The **simple** form compares one expression against a list of values:

```sql
SELECT name,
       CASE category
           WHEN 'lighting'  THEN 'Lamps & lights'
           WHEN 'furniture' THEN 'Furniture'
           ELSE 'Other'
       END AS section
FROM products
WHERE id IN (1, 3, 6);
```

```output
    name    |    section
------------+----------------
 Desk Lamp  | Lamps & lights
 Oak Desk   | Furniture
 Cable Tray | Other
(3 rows)
```

The simple form compares with `=`, so `CASE category WHEN NULL THEN …` never matches: `NULL = NULL` is unknown. Cable Tray falls to `ELSE`. To branch on NULL, use the searched form: `CASE WHEN category IS NULL THEN 'Uncategorised' … END`.

### Result types

All branches of a `CASE` must produce values of one common type, because a column has one type. `CASE WHEN stock = 0 THEN 'none' ELSE stock END` fails: PostgreSQL resolves the result type to `integer` (the type of the `ELSE` branch), then tries to read `'none'` as an integer and reports `invalid input syntax for type integer: "none"`. Cast explicitly: `ELSE stock::text`.

### CASE in other clauses

Because `CASE` is just an expression, it solves problems outside the `SELECT` list. In `ORDER BY` it imposes a custom sort order — out-of-stock items last, for example: `ORDER BY CASE WHEN stock = 0 THEN 1 ELSE 0 END, name`. Inside an aggregate it computes conditional counts in one pass: `count(CASE WHEN stock < 20 THEN 1 END)` counts low-stock rows, because `count` ignores the NULLs produced when no branch matches. PostgreSQL also offers the clearer `count(*) FILTER (WHERE stock < 20)`, taught in [[c7-filter-aggregate]].

### Evaluation order

PostgreSQL evaluates `CASE` branches lazily: a `THEN` expression is computed only if its `WHEN` was chosen, which makes `CASE WHEN qty = 0 THEN 0 ELSE total / qty END` a safe way to avoid division by zero for column values. The documentation adds one caveat: **constant** subexpressions can be simplified when the query is planned, before any row is seen, so something like `CASE WHEN x > 0 THEN 1 ELSE 1/0 END` may raise "division by zero" at planning time even if no row would reach that branch. This only affects expressions made entirely of constants.

## COALESCE & NULLIF {#c7-coalesce-nullif}

Two small functions handle the most common NULL chores. They are really shorthands for particular `CASE` expressions, and knowing the expansions makes their behaviour obvious.

### COALESCE

`COALESCE(a, b, c, …)` returns the **first argument that is not NULL**, or NULL if all of them are. It is how you supply a default for a missing value.

```sql
SELECT id, name, COALESCE(category, 'uncategorised') AS category
FROM products
WHERE id IN (5, 6);
```

```output
 id |     name     |   category
----+--------------+---------------
  5 | Office Chair | furniture
  6 | Cable Tray   | uncategorised
(2 rows)
```

`COALESCE(a, b)` is equivalent to `CASE WHEN a IS NOT NULL THEN a ELSE b END`. With more arguments it tries each in turn, which expresses fallbacks naturally: `COALESCE(nickname, first_name, email)` shows the best available name. Arguments after the first non-NULL one are not evaluated.

Like `CASE`, all arguments must share a type. `COALESCE(discontinued_on, 'still sold')` fails because `'still sold'` cannot be read as a `date`; write `COALESCE(discontinued_on::text, 'still sold')`.

A common use is arithmetic with optional values. Since any arithmetic with NULL yields NULL, `price - discount` is NULL for a product with no discount; `price - COALESCE(discount, 0)` treats a missing discount as zero. Use this deliberately: replacing NULL with 0 is right when "missing" truly means "none", and wrong when it means "unknown" — an unknown temperature is not zero degrees.

> [!NOTE] COALESCE is standard
> `COALESCE` works in every major database. You may also meet vendor-specific two-argument versions: `IFNULL` (MySQL, SQLite), `ISNULL` (SQL Server) and `NVL` (Oracle). PostgreSQL has none of them; use `COALESCE`.

### NULLIF

`NULLIF(a, b)` does the opposite job: it returns **NULL if `a` equals `b`**, and `a` otherwise. It is equivalent to `CASE WHEN a = b THEN NULL ELSE a END`.

Its best-known use is guarding against division by zero. Dividing by zero raises an error that aborts the whole query; dividing by NULL quietly yields NULL.

```sql
SELECT 10 / NULLIF(0, 0)      AS guarded,
       10 / NULLIF(4, 0)      AS normal;
```

```output
 guarded | normal
---------+--------
         |      2
(1 row)
```

`NULLIF(0, 0)` is NULL, so `10 / NULL` is NULL (psql shows NULL as an empty cell). `NULLIF(4, 0)` is 4, and `10 / 4` is 2 because both operands are integers ([[c7-arithmetic-comparison]] explains integer division). In a real report: `revenue / NULLIF(order_count, 0)` gives NULL average order value for a customer with no orders, instead of crashing the report.

The second common use is normalising sentinel values. Forms often send an empty string where nothing was entered. `NULLIF(coupon, '')` turns `''` into NULL so it behaves like the other missing values, and the two functions combine naturally: `COALESCE(NULLIF(coupon, ''), 'none')` maps both NULL and empty string to `'none'`.

## ORDER BY & NULLS FIRST/LAST {#c7-order-by}

A table is a set of rows, and sets have no order. **Without `ORDER BY`, the order of a query's result is not defined.** It often *looks* stable — rows come back in insertion order on a small, freshly loaded table — but that is an accident of the current physical layout and plan. After updates, a `VACUUM`, a different plan or a parallel scan, the order changes. If your code or your user depends on an order, write `ORDER BY`.

`ORDER BY` lists one or more **sort keys**. Each is sorted ascending (`ASC`, the default) or descending (`DESC`). Later keys break ties in earlier ones.

```sql
SELECT id, name, category, price
FROM products
ORDER BY category, price DESC;
```

```output
 id |      name       |  category   | price
----+-----------------+-------------+--------
  4 | desk mat        | accessories |  19.50
  7 | 50% Off Sticker | accessories |   0.00
  3 | Oak Desk        | furniture   | 349.00
  5 | Office Chair    | furniture   | 199.00
  2 | Floor Lamp      | lighting    |  89.00
  1 | Desk Lamp       | lighting    |  24.99
  6 | Cable Tray      |             |  15.00
(7 rows)
```

Rows are grouped by category alphabetically; within each category, the most expensive comes first. `DESC` applies only to the key it follows — `category` is still ascending. And Cable Tray, with a NULL category, comes last.

### Where NULLs go

PostgreSQL sorts NULL as if it were **larger than every non-NULL value**. So by default NULLs come **last in ascending** order and **first in descending** order. You can override either with `NULLS FIRST` or `NULLS LAST` after the direction:

```sql
SELECT id, name, category
FROM products
ORDER BY category DESC NULLS LAST, id;
```

```output
 id |      name       |  category
----+-----------------+-------------
  1 | Desk Lamp       | lighting
  2 | Floor Lamp      | lighting
  3 | Oak Desk        | furniture
  5 | Office Chair    | furniture
  4 | desk mat        | accessories
  7 | 50% Off Sticker | accessories
  6 | Cable Tray      |
(7 rows)
```

Without `NULLS LAST`, `DESC` would have put Cable Tray at the top. This is a frequent bug in "newest first" lists: `ORDER BY published_at DESC` puts unpublished drafts (NULL `published_at`) above everything. Databases disagree here: MySQL and SQL Server treat NULL as *smaller* than everything, the opposite default, and SQL Server does not support `NULLS FIRST/LAST` syntax at all. Write `NULLS FIRST/LAST` explicitly whenever NULLs are possible and their position matters.

### What you can sort by

A sort key can be a column, an output column's **alias**, the **position** of an output column (`ORDER BY 2` means the second column in the `SELECT` list), or any expression (`ORDER BY price * stock DESC`, `ORDER BY lower(name)`). You may sort by columns you do not select. Positions are convenient at the `psql` prompt and fragile in code — adding a column to the `SELECT` list silently changes the sort — so prefer names.

One restriction: an alias can be used **alone** as a sort key, but not inside an expression. `ORDER BY stock_value` works if `stock_value` is an output alias; `ORDER BY stock_value * 2` fails, because inside an expression PostgreSQL looks the name up among the input columns, not the output aliases. Repeat the expression instead.

Text is sorted according to the column's **collation**, so the position of `desk mat` relative to `Desk Lamp` depends on the locale (most locales sort case-insensitively at first level, while the `C` collation puts all upper-case letters before lower-case ones). For a predictable order across environments, sort by `lower(name)` or specify a collation: `ORDER BY name COLLATE "C"`.

### Deterministic order: always add a tie-breaker

If two rows have equal sort keys, their relative order is undefined and can differ between runs. That is harmless for a report read by a human, and a real bug for pagination: with `ORDER BY category LIMIT 2 OFFSET 2`, the two accessories rows can swap between requests, so one appears on two pages and the other on none. The cure is to end every `ORDER BY` used for paging with a **unique** key, usually the primary key: `ORDER BY category, id`.

### Cost of sorting

Sorting is not free. PostgreSQL sorts in memory up to the `work_mem` limit and spills to temporary files beyond it ([[c7-work-mem-spill]]). An index whose order matches the `ORDER BY` lets the database read rows already sorted and skip the sort entirely — which is what makes "top 20 newest" fast on a large table with an index on `created_at`. Query plans show which happened ([[c7-explain]]).

## SELECT TOP vs LIMIT & FETCH {#c7-select-top}

Every database lets you ask for "only the first N rows", but they spell it differently, and tutorials written for one product often show syntax another rejects. `SELECT TOP` is **Microsoft SQL Server's** syntax (also used by MS Access and Sybase). **PostgreSQL does not support `TOP`**; `SELECT TOP 3 * FROM products` is a syntax error there.

```sql
-- SQL Server
SELECT TOP 3 name, price FROM products ORDER BY price DESC;

-- PostgreSQL, MySQL, SQLite
SELECT name, price FROM products ORDER BY price DESC LIMIT 3;

-- SQL standard (PostgreSQL, Oracle 12c+, SQL Server 2012+ after OFFSET, DB2)
SELECT name, price FROM products ORDER BY price DESC
FETCH FIRST 3 ROWS ONLY;
```

In PostgreSQL, the last two return the same rows:

```output
     name     | price
--------------+--------
 Oak Desk     | 349.00
 Office Chair | 199.00
 Floor Lamp   |  89.00
(3 rows)
```

| Database | Native "first N rows" syntax |
|---|---|
| SQL Server | `SELECT TOP (n) …`; also `OFFSET 0 ROWS FETCH NEXT n ROWS ONLY` after `ORDER BY` |
| PostgreSQL | `LIMIT n`, or standard `FETCH FIRST n ROWS ONLY` |
| MySQL, SQLite | `LIMIT n` |
| Oracle | `FETCH FIRST n ROWS ONLY` (12c and later); `WHERE ROWNUM <= n` in older code |

The standard `FETCH FIRST` is the most portable choice. `LIMIT` is the most common in PostgreSQL code and is what ORMs and query builders usually emit for PostgreSQL. Both are covered in detail in the next section.

`TOP` has some features worth translating. SQL Server's `TOP (n) WITH TIES` also returns rows that tie with the last one; PostgreSQL 13 and later support the standard equivalent `FETCH FIRST n ROWS WITH TIES`. `TOP (10) PERCENT` has no direct PostgreSQL equivalent; compute the count first or use a window function such as `ntile` or `percent_rank` ([[c7-window-functions]]).

Whatever the syntax, the rule from the previous section applies: **a row limit without `ORDER BY` returns an arbitrary set of rows**, not "the first rows" in any meaningful sense. All of these syntaxes accept a missing `ORDER BY` without complaint (except `WITH TIES`, which PostgreSQL rejects without one), so this is a bug you must catch by reading.

## LIMIT, OFFSET & FETCH {#c7-limit-offset-fetch}

`LIMIT n` keeps at most `n` rows of the result; `OFFSET m` skips the first `m` rows before counting. Together they are the simplest way to **paginate**: page `p` (counting from 1) of size `s` is `LIMIT s OFFSET (p - 1) * s`. Both are applied **after** `ORDER BY`, at the very end of the query.

```sql
-- page 2, three products per page
SELECT id, name FROM products ORDER BY id LIMIT 3 OFFSET 3;
```

```output
 id |     name
----+--------------
  4 | desk mat
  5 | Office Chair
  6 | Cable Tray
(3 rows)
```

Small details: `LIMIT` larger than the number of rows just returns all of them; `LIMIT ALL` or `LIMIT NULL` means no limit; `OFFSET 0` is the same as no offset. PostgreSQL accepts the clauses in either order (`OFFSET 3 LIMIT 3`), and both can be bind parameters.

### FETCH: the standard spelling

The SQL standard expresses the same thing as `OFFSET m ROWS FETCH NEXT n ROWS ONLY`. `FIRST` and `NEXT` are interchangeable, as are `ROW` and `ROWS`, so the clause can read naturally: `FETCH FIRST 1 ROW ONLY`. PostgreSQL treats `FETCH` and `LIMIT` identically, with one extra feature that only `FETCH` has: **`WITH TIES`** (PostgreSQL 13+), which also returns any rows that tie with the last row on the `ORDER BY` keys.

```sql
SELECT id, name, category
FROM products
ORDER BY category
FETCH FIRST 1 ROW WITH TIES;
```

```output
 id |      name       |  category
----+-----------------+-------------
  4 | desk mat        | accessories
  7 | 50% Off Sticker | accessories
(2 rows)
```

One row was asked for, but the second accessories row ties with it on `category`, so both are returned. This is the natural answer to "the cheapest product(s)" when several could share the lowest price. `WITH TIES` requires an `ORDER BY`. (The row order *within* the tie is again undefined, so 4 and 7 could come back in either order.)

### Why large OFFSETs are slow

`OFFSET` does not jump to a row; the database must produce and **discard** every skipped row. Page 1 of a listing reads 20 rows; page 5,000 reads 100,020 rows and throws away 100,000. The deeper the page, the slower the query, and real systems feel this when a crawler walks every page of a catalogue.

Offsets also drift when data changes between requests. If a new product is inserted at the front while a user is on page 1, every row shifts by one, and the last row of page 1 appears again at the top of page 2.

### Keyset pagination

The fix for both problems is **keyset pagination** (also called seek or cursor pagination): instead of "skip N rows", say "continue after the last row I saw". The client remembers the sort key of the last row on the current page and asks for rows beyond it.

```sql
-- first page
SELECT id, name FROM products ORDER BY id LIMIT 3;          -- returns ids 1, 2, 3

-- next page: the client sends back the last id it saw (3)
SELECT id, name FROM products WHERE id > 3 ORDER BY id LIMIT 3;
```

```output
 id |     name
----+--------------
  4 | desk mat
  5 | Office Chair
  6 | Cable Tray
(3 rows)
```

With an index on `id`, the database seeks directly to `id > 3` and reads three rows, however deep the page. Inserts elsewhere do not shift what "after id 3" means. For a multi-column order, compare **row values**, which PostgreSQL supports and an index on `(price, id)` can serve: `WHERE (price, id) > (24.99, 1) ORDER BY price, id LIMIT 20`. Including the unique `id` is what makes the order total, so no row is skipped or repeated.

The trade-off: keyset pagination cannot jump to "page 37" directly — it only moves to the next (or, with the comparison reversed, previous) page. That fits infinite scroll and API cursors well, which is why most public APIs use cursor tokens rather than page numbers. Offset pagination remains fine for small tables and admin screens where page numbers matter.

| | `LIMIT … OFFSET` | Keyset (`WHERE key > last`) |
|---|---|---|
| Jump to page N | Yes | No, next/previous only |
| Cost of deep pages | Grows with offset | Constant with a suitable index |
| Stable under inserts | No, rows shift | Yes |
| Needs a unique, indexed sort key | Recommended | Required |

## Column & Table Aliases {#c7-aliases}

An **alias** is a temporary name given to an output column or to a table within one query. Aliases change nothing in the database; they only rename things for the duration of the statement.

A **column alias** names an output column. It is written after the expression, with `AS`:

```sql
SELECT name,
       price * stock AS stock_value
FROM products
WHERE id IN (1, 3);
```

```output
   name    | stock_value
-----------+-------------
 Desk Lamp |      999.60
 Oak Desk  |     1745.00
(2 rows)
```

Without the alias, PostgreSQL would name the computed column `?column?`, which is unreadable for people and awkward for code that reads columns by name (JDBC's `rs.getBigDecimal("stock_value")`, an ORM mapping to a field). Aliases follow identifier rules from [[c7-identifiers-keywords]]: unquoted they fold to lower case, so `AS StockValue` produces `stockvalue`; to keep capitals or spaces, quote it: `AS "Stock Value"`. `AS` is optional for column aliases (`price * stock stock_value` works), but leaving it out is error-prone: forgetting a comma between two columns, `SELECT name price FROM products`, silently renames `name` to `price` instead of failing. Always write `AS`. It is also required when the alias is a keyword such as `AS "order"`.

A **table alias** gives a table a short name inside the query, which you then use to qualify columns:

```sql
SELECT o.id, p.name, o.quantity * p.price AS line_total
FROM orders AS o
JOIN products AS p ON p.id = o.product_id
ORDER BY o.id;
```

```output
 id  |     name     | line_total
-----+--------------+------------
 101 | Desk Lamp    |      49.98
 102 | Oak Desk     |     349.00
 103 | Desk Lamp    |      24.99
 104 | desk mat     |      58.50
 105 | Office Chair |     199.00
(5 rows)
```

Both tables have an `id` column, so a bare `id` would be ambiguous and rejected; `o.id` and `p.id` say which is meant. (Order 106 has no product and is dropped by the inner join, which [[c7-inner-join]] explains.) Table aliases become **necessary** when the same table appears twice — a self-join ([[c7-self-join]]) such as `employees AS e JOIN employees AS m ON e.manager_id = m.id` — and are good practice for subqueries in `FROM` (before PostgreSQL 16 such a subquery *had* to have an alias; version 16 made it optional, but you still need one to refer to its columns by a qualified name).

Once a table has an alias, the alias **replaces** the table name for that query. Writing `products.name` after `FROM products AS p` fails in PostgreSQL with an error saying the query has an invalid reference to the `FROM`-clause entry for table `products`. Choose short but meaningful aliases (`o` for orders, `p` for products); single letters that bear no relation to the table (`a`, `b`, `c`) make long queries hard to follow.

### Where a column alias is visible

This is where the logical processing order from the intuition section becomes concrete. A `SELECT` is evaluated logically in this order:

```mermaid title="Logical processing order of a SELECT"
flowchart LR
    F["FROM / JOIN"] --> W["WHERE"] --> G["GROUP BY"] --> H["HAVING"] --> S["SELECT list (aliases defined)"] --> D["DISTINCT"] --> O["ORDER BY"] --> L["LIMIT / OFFSET / FETCH"]
```

Column aliases are created at the `SELECT` step. Clauses before it cannot see them; clauses after it can. So `WHERE` cannot use an output alias:

```sql
SELECT name, price * stock AS stock_value
FROM products
WHERE stock_value > 1000;
```

```output
ERROR:  column "stock_value" does not exist
```

When `WHERE` runs, `stock_value` has not been computed yet. Repeat the expression (`WHERE price * stock > 1000`) or compute it in a subquery or CTE ([[c7-ctes]]) and filter outside. `ORDER BY stock_value`, on the other hand, works, because sorting comes after the `SELECT` list. PostgreSQL also allows an output alias in `GROUP BY` as an extension to the standard, though not in `HAVING`.

Table aliases, by contrast, are defined in `FROM`, the very first step, so they are visible everywhere in the query, including subqueries nested inside it — which is exactly what makes a correlated `EXISTS (… WHERE o.product_id = p.id)` possible.

## How it works internally

When PostgreSQL receives a query, the **parser** checks the syntax and resolves names; this is where `column "stock_value" does not exist` comes from. The **planner** then chooses how to execute it, and the clauses in this lesson are among its most important inputs.

`WHERE` conditions become **filters** or **index conditions**. For each condition the planner estimates its **selectivity** — the fraction of rows it keeps — from statistics gathered by `ANALYZE` ([[c7-statistics-analyze]]). A selective, sargable condition on an indexed column (`id = 7`, `ordered_at >= …`) becomes an index scan that reads only matching rows. A condition the index cannot serve (`name ILIKE '%desk%'` without a trigram index) becomes a filter applied to every row of a sequential scan. Conditions combined with `AND` can be checked in any order; the planner may even reorder them, so never rely on `WHERE x <> 0 AND 10 / x > 1` short-circuiting — use `CASE` if evaluation order matters.

`IN (subquery)` and `EXISTS` usually become a **semi-join**, and `NOT EXISTS` an **anti-join**, executed as a hash join, merge join or nested loop ([[c7-nested-loop-hash-merge]]). `NOT IN (subquery)` cannot be turned into an anti-join because of its NULL semantics; PostgreSQL executes it as a filter, typically by hashing the subquery result, or re-running it per row when it is too large to hash. That is the performance half of the advice to prefer `NOT EXISTS`. `IN (list)` with constants becomes `= ANY('{…}'::integer[])` internally, which you can see in `EXPLAIN` output.

`ORDER BY` becomes a **Sort** node unless an index already delivers rows in the needed order. Combined with `LIMIT`, the planner can do better than a full sort: with a small limit it uses a **top-N heapsort** that keeps only the best N rows in memory, and with a matching index it reads the first N index entries and stops. This is why `ORDER BY created_at DESC LIMIT 20` on a well-indexed table is fast even with millions of rows, and why `OFFSET 100000` is not — the executor still has to produce the skipped rows. Running `EXPLAIN ANALYZE` ([[c7-explain]]) on the queries in this lesson against a large table makes each of these choices visible.

## Worked example: a product listing API

A backend endpoint serves a product listing: optional search text, optional category, in-stock-first, cheapest first, with a stock label, 20 per page with a cursor. Every tool in the lesson appears.

```sql title="product_listing.sql"
-- $1 search text (already escaped for LIKE), or NULL for no search
-- $2 category, or NULL for all categories
-- $3, $4, $5: cursor = (in_stock_rank, price, id) of the last row seen, or NULL for page 1
SELECT p.id,
       p.name,
       COALESCE(p.category, 'uncategorised')       AS category,
       p.price,
       CASE
           WHEN p.stock = 0  THEN 'out of stock'
           WHEN p.stock < 20 THEN 'low'
           ELSE 'ok'
       END                                          AS stock_status,
       CASE WHEN p.stock = 0 THEN 1 ELSE 0 END      AS in_stock_rank
FROM products AS p
WHERE p.discontinued_on IS NULL
  AND ($1::text IS NULL OR p.name ILIKE '%' || $1 || '%')
  AND ($2::text IS NULL OR p.category = $2)
  AND ($3::int IS NULL
       OR (CASE WHEN p.stock = 0 THEN 1 ELSE 0 END, p.price, p.id) > ($3, $4, $5))
ORDER BY in_stock_rank, p.price, p.id
LIMIT 20;
```

Walk through it clause by clause. `discontinued_on IS NULL` removes the Office Chair — `= NULL` would have removed everything. The search uses `ILIKE` with wildcards concatenated around the parameter; the application must escape `%`, `_` and `\` in the user's text first, or a search for `50%` would match `500`. Each optional filter is written as `param IS NULL OR condition`, so a NULL parameter switches the filter off; the casts `$1::text` tell PostgreSQL the parameter's type, which it cannot infer from `IS NULL` alone. `COALESCE` gives Cable Tray a readable category in the output, while the filter compares the raw column, so filtering on `'uncategorised'` would not match it — a deliberate choice worth documenting.

The `ORDER BY` uses the alias `in_stock_rank` (allowed: sorting happens after the `SELECT` list), then price, then `id` as the unique tie-breaker. The keyset condition cannot use the alias — `WHERE` runs before the `SELECT` list — so it repeats the `CASE` expression. It compares row values so that the three keys are treated as one sort position, matching `ORDER BY` exactly.

For page 1 with no search and no category, the result is:

```output
 id |      name       |   category    | price  | stock_status | in_stock_rank
----+-----------------+---------------+--------+--------------+---------------
  7 | 50% Off Sticker | accessories   |   0.00 | ok           |             0
  6 | Cable Tray      | uncategorised |  15.00 | ok           |             0
  4 | desk mat        | accessories   |  19.50 | ok           |             0
  1 | Desk Lamp       | lighting      |  24.99 | ok           |             0
  3 | Oak Desk        | furniture     | 349.00 | low          |             0
  2 | Floor Lamp      | lighting      |  89.00 | out of stock |             1
(6 rows)
```

Floor Lamp is cheaper than Oak Desk but comes last, because the first sort key puts out-of-stock items at the end. The client would send `(1, 89.00, 2)` as the cursor for the next page, which here would be empty.

The generic `param IS NULL OR …` style keeps one statement for all combinations, at the cost that the planner cannot always pick the best index for each combination. When one filter combination dominates traffic, a dedicated query or dynamically built SQL (still with bound parameters) performs better.

## In real systems

**Search and listing endpoints** are almost entirely built from this lesson: a `WHERE` assembled from optional filters, `ILIKE` or full-text search for a search box, `ORDER BY` with a tie-breaker, and a row limit. ORMs and query builders such as JPA's Criteria API, Spring Data's derived queries (`findByCategoryAndPriceBetween`) and jOOQ generate exactly these clauses; knowing the SQL lets you check what they produce. Spring Data's `Pageable` emits `LIMIT … OFFSET …`, which is why deep pages in a Spring app slow down and why high-traffic APIs switch to keyset cursors.

**Soft deletes** put an `IS NULL` condition into nearly every query: `WHERE deleted_at IS NULL`. Teams often add a **partial index** (`CREATE INDEX … WHERE deleted_at IS NULL`, see [[c7-partial-indexes]]) so these queries stay fast.

**Batch jobs** use `IN` / `= ANY` to process lists of ids, `NOT EXISTS` to find work not yet done ("orders with no invoice"), and keyset loops (`WHERE id > $last ORDER BY id LIMIT 1000`) to walk a large table in chunks without long-running offsets.

**Reports** lean on `CASE` to bucket values (age bands, stock levels), `COALESCE` to label missing data, `NULLIF` to make ratios safe, and half-open timestamp ranges to make daily totals add up. Daily totals that double-count midnight are a classic symptom of `BETWEEN` on timestamps.

**Data-quality fixes** use `IS DISTINCT FROM` to update only rows that really changed, which avoids writing new row versions — and firing triggers — for no-op updates.

## Trade-offs and alternatives

| Need | Prefer | Avoid | Why |
|---|---|---|---|
| Rows with no match in another table | `NOT EXISTS` | `NOT IN (subquery)` | NULL-safe and plans as an anti-join |
| Rows with a match, no duplicates | `EXISTS` or `IN` | `JOIN` + `DISTINCT` | Semi-join asks yes/no instead of multiplying then de-duplicating |
| Variable list from the application | `= ANY($1)` | Building `IN (…)` text | One statement shape, empty list works |
| Timestamp range | `>= start AND < end` | `BETWEEN` | No lost or double-counted boundary instants |
| Case-insensitive match | `ILIKE` or `lower(x) = lower(y)` with an expression index | `lower(col)` without an index on large tables | Function on the column defeats a plain index |
| "Contains" search on large tables | `pg_trgm` index or full-text search | `LIKE '%x%'` on an unindexed column | Leading wildcard forces a full scan |
| Deep pagination | Keyset | Large `OFFSET` | Offset cost grows linearly and drifts under inserts |
| Default for a NULL | `COALESCE` | Vendor functions (`IFNULL`, `NVL`) | Portable, and accepts many arguments |

The NULL-aware predicates (`IS DISTINCT FROM`, `COALESCE` in a comparison) are safer but often cannot use an index; plain comparisons are faster but drop NULL rows. The right choice depends on whether NULLs can occur and whether the table is large. A `NOT NULL` constraint ([[c7-not-null]]) removes the dilemma entirely, which is one more reason to declare columns `NOT NULL` whenever a value is always required.

## Common mistakes

**Comparing with `= NULL`.** `WHERE discontinued_on = NULL` returns no rows, ever. Use `IS NULL`. The reason is three-valued logic: the comparison is unknown, and `WHERE` keeps only true.

**Expecting `<>` to include NULLs.** `WHERE category <> 'lighting'` silently drops uncategorised rows. Add `OR category IS NULL`, or use `IS DISTINCT FROM`, when they should count.

**`NOT IN` over a nullable subquery.** Returns nothing as soon as one NULL appears. Use `NOT EXISTS`.

**`BETWEEN` on timestamps.** `BETWEEN '2024-05-01' AND '2024-05-02'` ends at midnight on the 2nd. Use a half-open range.

**Forgetting that `LIKE` is anchored and case-sensitive.** `name LIKE 'desk'` finds only the exact string `desk`. Use `%` for prefixes or containment, and `ILIKE` for case-insensitivity.

**Not escaping user input in `LIKE` patterns.** A search for `100%` or `first_last` matches far more than intended. Escape `\`, `%` and `_` before adding wildcards.

**`CASE` without `ELSE`.** Unmatched rows get NULL, which then disappears from comparisons or shows as blank in a report. Write `ELSE` explicitly.

**Relying on implicit order.** A query without `ORDER BY` happens to return rows in insertion order until one day it does not. Any order you depend on must be written.

**`ORDER BY` without a unique tie-breaker when paginating.** Rows with equal keys can swap between pages, producing duplicates and gaps. End the sort with the primary key.

**Forgetting where NULLs sort.** `ORDER BY published_at DESC` puts NULLs first in PostgreSQL. Add `NULLS LAST`.

**Using a `SELECT` alias in `WHERE`.** The alias does not exist yet. Repeat the expression or wrap the query in a CTE.

**Copying `SELECT TOP` from SQL Server examples.** PostgreSQL rejects it. Use `LIMIT` or `FETCH FIRST`.

## Interview perspective

**"Why does `NOT IN` sometimes return no rows?"** A strong answer expands `x NOT IN (a, b, NULL)` into `x <> a AND x <> b AND x <> NULL`, notes the last term is unknown so the whole conjunction can never be true, and connects it to `WHERE` keeping only true rows. Then give the fix — `NOT EXISTS`, or filtering NULLs out of the subquery — and mention that `NOT EXISTS` also enables an anti-join plan. Interviewers like to follow up with "what about `IN`?": positive `IN` is fine, because one true comparison makes the `OR` true.

**"What is the difference between `EXISTS` and `IN`?"** Semantically, for a positive test they return the same rows; `EXISTS` checks for any row and ignores the select list, while `IN` compares values. They differ in the negative form because of NULLs, in readability for multi-column conditions, and historically in performance in some databases; modern PostgreSQL plans `IN` and `EXISTS` as the same semi-join.

**"How would you paginate a table with 50 million rows?"** Explain why `OFFSET` degrades (it scans and discards skipped rows) and drifts under inserts, then describe keyset pagination with a unique, indexed sort key and row-value comparison. Acknowledge its limitation — no direct page jumps — and when offset is acceptable.

**"Write a query: the most expensive product per category."** This tests whether the candidate reaches for `ORDER BY … LIMIT 1` (which gives one row overall, not one per category). Correct approaches use `DISTINCT ON`, a window function or a correlated subquery; see [[c7-top-n-per-group]]. Recognising that `LIMIT` applies to the whole result is the point.

**"In what order are the clauses of a SELECT evaluated?"** FROM, WHERE, GROUP BY, HAVING, SELECT, DISTINCT, ORDER BY, LIMIT — and the consequence that `WHERE` cannot see output aliases while `ORDER BY` can. Add that this is the logical order, and the planner may physically execute in a different order with the same result.

**"`price > ALL (subquery)` vs `price > (SELECT max(price) …)`?"** Same rows when the subquery has rows and no NULLs; different when it is empty (`ALL` is true for every row, the `max` comparison is unknown) or contains NULL.

## Practice

Use the example tables from the start of the lesson.

1. List the products whose name contains "lamp" in any letter case, with a price under 50, ordered by price.
2. List every product that is *not* in the accessories category, including uncategorised ones. Write it two ways.
3. Find customers who have placed an order without a coupon. Each customer should appear once, without using `DISTINCT`. (Hint: select from a list of customers, or think about which table's rows you are filtering.)
4. Count the orders placed on 2 May 2024 using a half-open range. Explain what `BETWEEN '2024-05-02' AND '2024-05-03'` would count instead.
5. Show each product's name and a `price_band` column: `free` for 0, `budget` under 25, `standard` under 100, `premium` otherwise. Make sure the free sticker is not labelled `budget`.
6. Show the two most expensive in-stock products, but include any further product that ties with the second on price.
7. Write the query for page 3 (page size 2, ordered by price then id) with `OFFSET`, then rewrite it as a keyset query given that the last row of page 2 had `price = 24.99, id = 1`.
8. Predict, then explain, the result of `SELECT 5 <> ALL (ARRAY[1, NULL])`, `SELECT 5 = ANY (ARRAY[5, NULL])` and `SELECT 5 > ALL ('{}'::int[])`.

```quiz
Q: The orders table has 6 rows, one of which has `product_id = NULL`. How many products does `SELECT * FROM products WHERE id NOT IN (SELECT product_id FROM orders)` return?
- [ ] The number of products that have never been ordered
- [ ] All products, because NULL never equals any id
- [x] None, because the NULL in the subquery makes every `NOT IN` test false or unknown
- [ ] It raises an error because the subquery contains NULL
> `id NOT IN (…, NULL)` expands to `id <> … AND id <> NULL`. The last comparison is unknown, so the conjunction is at best unknown and never true, and `WHERE` keeps only true rows. No error is raised, which is what makes the bug dangerous. `NOT EXISTS` returns the never-ordered products correctly.
```

```quiz
Q: Which condition correctly selects every order placed during 1 May 2024 from a `timestamp` column?
- [ ] `ordered_at BETWEEN '2024-05-01' AND '2024-05-01'`
- [ ] `ordered_at BETWEEN '2024-05-01 00:00:00' AND '2024-05-01 23:59:59'`
- [x] `ordered_at >= '2024-05-01' AND ordered_at < '2024-05-02'`
- [ ] `ordered_at = '2024-05-01'`
> The half-open range includes every instant from midnight on the 1st up to, but not including, midnight on the 2nd. The first and last options match only the single instant `00:00:00`. The `23:59:59` version misses fractional seconds such as `23:59:59.5`, because PostgreSQL timestamps store microseconds.
```

```quiz
Q: In PostgreSQL, where do NULLs appear with `ORDER BY category DESC`?
- [x] First, because PostgreSQL treats NULL as larger than any value
- [ ] Last, because NULLs always sort last
- [ ] In an undefined position
- [ ] The query fails unless `NULLS FIRST` or `NULLS LAST` is given
> PostgreSQL sorts NULL as the largest value, so it comes last ascending and first descending. "Always last" is the default only for ascending order, and other databases such as MySQL use the opposite convention. Add `NULLS LAST` when drafts or unknown values should not lead the list.
```

```quiz
Q: What does `SELECT count(*) FROM products WHERE price > ALL (SELECT price FROM products WHERE category = 'garden')` return when no garden products exist?
- [ ] 0, because there is nothing to compare with
- [x] The total number of products, because `ALL` over an empty set is true
- [ ] NULL
- [ ] An error, because the subquery returned no rows
> `ALL` requires the comparison to hold for every member; with no members it holds vacuously, so every row passes. The tempting answer 0 is what `price > (SELECT max(price) …)` gives: `max` over no rows is NULL, so that comparison is unknown for every row.
```

```quiz
Q: Why does `SELECT name, price * stock AS stock_value FROM products WHERE stock_value > 1000` fail?
- [ ] Aliases must be quoted
- [ ] `AS` is not allowed with expressions
- [x] `WHERE` is evaluated before the `SELECT` list, so the alias does not exist yet
- [ ] Aliases can only be used in `GROUP BY`
> Logically, `FROM` and `WHERE` run before the `SELECT` list computes output columns and their aliases. `ORDER BY` runs afterwards and can use the alias. Repeat the expression in `WHERE`, or compute it in a subquery or CTE and filter in the outer query.
```

## Quick revision {#quick-revision}

- `WHERE` keeps rows whose condition is **true**; false and unknown (NULL) are both dropped.
- `col <> 'x'` excludes NULL rows; use `col IS DISTINCT FROM 'x'` or add `OR col IS NULL` to include them.
- `AND` binds tighter than `OR`: parenthesise mixed conditions.
- `LIKE`: `%` = zero or more characters, `_` = exactly one; anchored to the whole string; case-sensitive in PostgreSQL. `ILIKE` is PostgreSQL's case-insensitive version.
- Escape literal `%` / `_` with `\` (PostgreSQL default) or `ESCAPE '!'`. PostgreSQL `LIKE` has no `[a-z]` classes (that is SQL Server); use regex `~`.
- Prefix `LIKE 'abc%'` can use a B-tree index only with `C` collation or `text_pattern_ops`; `'%abc%'` needs `pg_trgm` or full-text search.
- `x IN (a, b)` = `x = a OR x = b`. `x NOT IN (a, NULL)` is never true: **prefer `NOT EXISTS`**.
- `IN ()` is a syntax error; pass arrays with `= ANY($1)` instead.
- `BETWEEN a AND b` = `>= a AND <= b`, inclusive both ends, order matters. For timestamps use `>= start AND < end`.
- `= NULL` is always unknown; use `IS NULL` / `IS NOT NULL`. `IS [NOT] DISTINCT FROM` treats NULLs as comparable values but cannot use a B-tree index.
- `EXISTS` is true if the subquery returns any row; never NULL; semi-join (no duplicates). `NOT EXISTS` = NULL-safe anti-join.
- `= ANY` ≡ `IN`; `<> ALL` ≡ `NOT IN`. `ANY` over empty set = false, `ALL` over empty set = true. `<> ANY` is almost always a bug.
- `CASE`: first true `WHEN` wins; no `ELSE` → NULL; simple form uses `=` so cannot match NULL; all branches need one type.
- `COALESCE(a, b, …)` = first non-NULL. `NULLIF(a, b)` = NULL if equal, else `a`; `x / NULLIF(y, 0)` avoids division by zero.
- No `ORDER BY` → undefined order. PostgreSQL: NULLs last in `ASC`, first in `DESC`; override with `NULLS FIRST/LAST`. Add a unique tie-breaker.
- `SELECT TOP` is SQL Server; PostgreSQL uses `LIMIT n` or `FETCH FIRST n ROWS ONLY`; `WITH TIES` (PG 13+) needs `ORDER BY`.
- `OFFSET n` reads and discards n rows; keyset pagination (`WHERE (k, id) > (…) ORDER BY k, id LIMIT n`) stays fast and stable.
- Logical order: FROM → WHERE → GROUP BY → HAVING → SELECT → DISTINCT → ORDER BY → LIMIT. Output aliases are visible in `ORDER BY` (alone, not inside expressions), not in `WHERE`. Table aliases replace the table name everywhere.

## Key takeaways {#key-takeaways}

- Every NULL trap in filtering comes from one rule: `WHERE` keeps only rows where the condition is true, and any comparison with NULL is unknown.
- Use `IS NULL`, `IS DISTINCT FROM`, `NOT EXISTS` and `COALESCE` when NULLs are possible; better still, declare columns `NOT NULL` when a value is always required.
- `NOT IN` with a subquery is a latent bug; `NOT EXISTS` is correct, clearer and plans as an anti-join.
- Express ranges over continuous values as half-open intervals, `>= start AND < end`, so boundaries are neither lost nor counted twice.
- `CASE`, `COALESCE` and `NULLIF` are expressions: they shape values anywhere a value is allowed, including `ORDER BY` and aggregates.
- Result order exists only where `ORDER BY` says so, and it is deterministic only when the last sort key is unique.
- Paginate with keyset conditions on large tables; `OFFSET` is simple but its cost grows with every page.
- The logical processing order of a `SELECT` explains alias visibility and why `LIMIT` must come with `ORDER BY`.
