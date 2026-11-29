---
summary: The four data-manipulation statements — SELECT, INSERT, UPDATE and DELETE — are how every application reads and changes relational data. You will learn each one in PostgreSQL, plus the features that make them safe and efficient in production code - RETURNING, UPSERT with ON CONFLICT, MERGE, data-modifying CTEs and disciplined UPDATE/DELETE habits.
difficulty: beginner
minutes: 75
objectives:
  - Write SELECT, INSERT, UPDATE and DELETE statements in PostgreSQL and predict which rows each one touches
  - Explain how NULL, DEFAULT and omitted columns differ when inserting and updating
  - Use RETURNING, UPDATE … FROM, DELETE … USING and INSERT … SELECT to avoid extra round trips
  - Choose between INSERT … ON CONFLICT and MERGE for "insert or update" logic, including under concurrency
  - Combine several changes in one statement with data-modifying CTEs and explain their snapshot rules
  - Apply a safe routine for UPDATE and DELETE so a missing WHERE clause never reaches production data
---

## Introduction

Almost every feature in a backend application ends in one of four requests to the database. Signing up creates a row. Opening a profile reads rows. Changing a password modifies a row. Closing an account removes rows. These four operations are known as **CRUD** — Create, Read, Update, Delete — and in SQL they are the statements `INSERT`, `SELECT`, `UPDATE` and `DELETE`. Together they form the **Data Manipulation Language (DML)** part of SQL, as opposed to the Data Definition Language (DDL) that creates tables ([[c7-ddl]]).

The basic syntax of each statement fits on one line, and you can learn it in an afternoon. What takes longer is learning to use them well, and that is most of this lesson. A real application needs to know the `id` the database generated for a new row without asking twice. It needs to "insert this user, or update them if they already exist" without a race condition between two requests. It needs to delete thousands of expired sessions without locking the table for a minute. And it must never run `UPDATE accounts SET balance = 0` without a `WHERE` clause. PostgreSQL has a precise tool for each of these problems: `RETURNING`, `ON CONFLICT`, `MERGE`, data-modifying `WITH` queries, and the `FROM`/`USING` join forms of `UPDATE` and `DELETE`.

The examples use PostgreSQL 16 syntax unless a section names another version. Most of the basic statements are standard SQL and work the same in other databases; the PostgreSQL-specific extensions are labelled as such.

## Before you start

- [[c7-relational-foundations]] — tables, rows, columns and why a table is a set of rows with no built-in order.
- [[c7-sql-syntax-types]] — how statements, literals, identifiers and comments are written.
- [[c7-constraints]] — primary keys, `UNIQUE`, `NOT NULL`, `DEFAULT` and identity columns, because INSERT and UPDATE are constrained by them.
- Filtering with `WHERE` is used throughout but taught fully in [[c7-filtering]]; you only need to know that `WHERE condition` keeps the rows for which the condition is true.

## The intuition

Think of a table as a spreadsheet tab where every row has a unique key in the first column. `SELECT` is looking at the sheet through a stencil: the stencil hides some columns (projection) and some rows (filtering), and nothing on the sheet changes. `INSERT` appends new rows at the bottom, and the sheet refuses rows that break its rules — a duplicate key, an empty cell in a required column. `UPDATE` finds every row that matches a condition and rewrites some cells in all of them at once. `DELETE` finds every matching row and removes it.

The phrase that matters is "every row that matches". SQL is **set-oriented**: you describe *which* rows, not *how to loop over them*. That is what makes SQL short and fast, and it is also what makes a forgotten `WHERE` dangerous. `UPDATE` with no condition does not update "the row you were looking at" — there is no such thing — it updates the entire set, which is the whole table.

The spreadsheet picture stops being accurate in one important way. PostgreSQL does not overwrite a row in place when you update it. Under its concurrency scheme, **Multi-Version Concurrency Control (MVCC)**, an UPDATE writes a new version of the row and marks the old one as expired, and a DELETE marks the row as expired without erasing it. Other transactions that started earlier can still see the old version. Space is reclaimed later by `VACUUM`. You will see why that matters for large updates and deletes near the end of the lesson; the mechanism is taught in [[c7-mvcc]].

## The example schema

Every example in this lesson uses the same two tables. Run this once in `psql` ([[c7-psql]]) to follow along.

```sql title="schema.sql"
CREATE TABLE customers (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email      text NOT NULL UNIQUE,
    name       text NOT NULL,
    country    text,                         -- nullable: we may not know it
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE orders (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id bigint NOT NULL REFERENCES customers (id),
    status      text NOT NULL DEFAULT 'pending',
    total       numeric(10, 2) NOT NULL CHECK (total >= 0)
);
```

`id` is an identity column, so PostgreSQL generates it; `created_at` and `status` have defaults; `country` is the only column allowed to be `NULL`. These choices drive the behaviour of the INSERT examples below.

## SELECT and projection {#c7-select-projection}

`SELECT` is the statement that reads data. It never changes anything stored in the database; it computes a **result set** — a temporary table of rows and columns — and sends it to the client. **Projection** is the relational name for choosing which columns appear in that result. If filtering with `WHERE` picks rows, projection picks columns.

The general shape, in the order you write it, is:

```sql
SELECT  <expressions>       -- projection: what columns the result has
FROM    <table or join>     -- where the rows come from
WHERE   <condition>         -- which rows survive
ORDER BY <expressions>      -- how the result is sorted
LIMIT   <n>;                -- how many rows to return
```

Only the `SELECT` list is mandatory in PostgreSQL: `SELECT 1 + 1;` is a valid query with no table. Everything else is optional, but when present the clauses must appear in this order.

The written order is not the order PostgreSQL logically evaluates them. Conceptually, `FROM` runs first (gather the rows), then `WHERE` (filter them), then the `SELECT` list (compute the output columns), then `ORDER BY`, then `LIMIT`. This explains a rule that surprises beginners: a column alias defined in the `SELECT` list can be used in `ORDER BY`, but not in `WHERE`, because `WHERE` has already run by the time the alias exists.

### Expressions, not only columns

Each item in the select list is an **expression**. A bare column name is the simplest one, but you can compute new values, call functions and rename the result with `AS`:

```sql
SELECT id,
       upper(name)            AS display_name,
       total * 1.2            AS total_with_tax,
       status = 'shipped'     AS is_shipped
FROM orders
WHERE customer_id = 1;
```

Nothing here modifies `orders`; `total_with_tax` exists only in this result. `AS` is optional (`total * 1.2 total_with_tax` also works), but writing it makes the intent obvious. Without an alias, PostgreSQL names a computed column after the function (`upper`) or uses `?column?`, which is awkward for application code that reads columns by name. Aliases are covered further in [[c7-aliases]].

### Why projection matters

Choosing columns is not only cosmetic. The fewer columns you ask for, the less data PostgreSQL has to read from disk, copy into network packets and the driver has to decode into objects. If an index contains every column the query needs, PostgreSQL can answer from the index alone with an **index-only scan** ([[c7-covering-indexes]]) — but only if you did not ask for columns outside the index. Projection is therefore one of the cheapest performance tools you have, and it leads directly to the next section.

## SELECT * vs explicit columns {#c7-select-star}

`SELECT *` means "every column of every table in the `FROM` clause, in their table-definition order". It is a shorthand, and like most shorthands it is excellent for one job and harmful in another.

The job it is good at is **exploration**. When you open `psql` to look at an unfamiliar table, `SELECT * FROM orders LIMIT 5;` shows you the columns and some sample data in one line. Nobody depends on the shape of that output, so convenience wins.

In application code, `SELECT *` causes four concrete problems.

**It transfers data you do not use.** If someone later adds a `notes text` column holding several kilobytes per row, every `SELECT *` starts shipping those kilobytes to the application, even in a query that only needed `id` and `status`. Large values in PostgreSQL are stored out of line (the TOAST mechanism) and must be fetched and decompressed when selected, so the cost is real.

**It defeats index-only scans.** A query `SELECT id, status FROM orders WHERE status = 'pending'` can be answered from an index on `(status, id)` without touching the table. `SELECT *` always needs the table row, because the index cannot hold every column.

**It couples code to column order and count.** Code that reads results by position (`rs.getLong(1)`), or an `INSERT INTO archive SELECT * FROM orders`, silently breaks or misbehaves when a column is added, dropped or reordered by a migration. Explicit columns fail loudly — "column does not exist" — at the moment something incompatible changes.

**It hides ambiguity in joins.** `SELECT * FROM orders JOIN customers ON …` returns two columns called `id`. Many drivers and mappers keep only one of them when mapping by name, so you can end up reading the customer's id where you expected the order's.

The rule most teams adopt is short: **use `SELECT *` interactively, and list columns explicitly in code**, views and anything another system depends on. One reasonable exception is `SELECT t.*` in a query whose result is mapped to an entity that by definition has every column, and even then many teams prefer explicit lists so code review shows what is read.

`*` also appears in `count(*)`, where it means something different: "count rows", with no columns read at all. `count(*)` is not slower than `count(id)`; it is the idiomatic form ([[c7-count]]).

## Fetching rows {#c7-fetch-data}

Writing a SELECT is half of reading data; the other half is getting the rows into your program sensibly. **Fetching** is the process of moving a result set from the server to the client, and three questions decide how it should be done: which rows, in what order, and how many at a time.

### Order is not guaranteed without ORDER BY

A table is a set, and sets have no order. Without `ORDER BY`, PostgreSQL returns rows in whatever order is cheapest for the plan it picked — often insertion order on a freshly loaded table, which is why beginners assume it is guaranteed. It is not. After updates (which write new row versions elsewhere in the table), after `VACUUM`, or when the planner switches from a sequential scan to an index scan, the order changes. PostgreSQL can even start a sequential scan in the middle of the table to share disk reads with another query already scanning it (the `synchronize_seqscans` setting, on by default). **If order matters, say `ORDER BY`**, and include a unique column as the last tie-breaker so the order is fully determined:

```sql
SELECT id, total
FROM orders
WHERE customer_id = 1
ORDER BY total DESC, id;   -- id breaks ties between equal totals
```

### Limiting how many rows come back

`LIMIT n` returns at most `n` rows. The SQL-standard spelling, also supported by PostgreSQL, is `FETCH FIRST n ROWS ONLY`. `OFFSET k` skips the first `k` rows. Combined with `ORDER BY`, they give you "the 20 newest orders" or "page 3 of the results":

```sql
SELECT id, total FROM orders ORDER BY id DESC LIMIT 20 OFFSET 40;
-- standard SQL equivalent:
SELECT id, total FROM orders ORDER BY id DESC
OFFSET 40 ROWS FETCH FIRST 20 ROWS ONLY;
```

`LIMIT` without `ORDER BY` returns *some* 20 rows, not a particular 20 — fine for "show me a sample", wrong for anything a user pages through. Large offsets are also slow, because PostgreSQL must produce and discard all the skipped rows; keyset pagination (`WHERE id < last_seen_id ORDER BY id DESC LIMIT 20`) avoids that. Both are covered in [[c7-limit-offset-fetch]].

### Fetching large results without exhausting memory

By default most drivers read the **entire** result set into client memory before your code sees the first row. For a query returning ten rows, that is ideal: one round trip. For a reporting query returning ten million rows, the application can run out of memory. There are two remedies.

The first is to not ask for ten million rows: filter, aggregate in SQL ([[c7-aggregations]]) or page. The second, when you really must stream, is a **cursor**: the server keeps the query open and the client fetches it in chunks. In plain SQL that looks like `DECLARE c CURSOR FOR SELECT …; FETCH 1000 FROM c;` inside a transaction. In Java with the PostgreSQL JDBC driver, you get the same effect by calling `setFetchSize(1000)` on the statement — but only when auto-commit is off, because the driver implements it with a server-side portal that lives inside a transaction. With auto-commit on, the driver silently ignores the fetch size and loads everything.

```java title="StreamOrders.java"
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class StreamOrders {
    // Streams a large result in chunks instead of loading it all into memory.
    static long sumTotals(Connection conn) throws SQLException {
        conn.setAutoCommit(false);          // required for fetch size to take effect
        String sql = "SELECT total FROM orders WHERE status = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, "shipped");
            ps.setFetchSize(1000);          // rows per round trip
            long cents = 0;
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    cents += rs.getBigDecimal(1).movePointRight(2).longValueExact();
                }
            }
            conn.commit();
            return cents;
        }
    }
}
```

This class has no `main`; it needs a live connection from a driver and a database, so it compiles but is not runnable on this page. Note the `?` placeholder: values always go in as **bind parameters**, never glued into the SQL string ([[c7-bind-parameters]]). In this particular case summing in SQL (`SELECT sum(total) …`) would be far better; the loop is there to show the streaming pattern.

## DISTINCT and DISTINCT ON {#c7-distinct}

`DISTINCT` removes duplicate rows from a result. It applies to the **whole output row**, not to the first column: two rows are duplicates only if every selected column is equal. For this purpose `NULL` values are treated as equal to each other, so two rows that are both `(NULL)` collapse into one, even though `NULL = NULL` is not true in a `WHERE` clause ([[c7-null-three-valued-logic]]).

Suppose `customers` contains four rows with countries `'IN'`, `'US'`, `'IN'` and `NULL`:

```sql
SELECT DISTINCT country FROM customers ORDER BY country;
```

```output
 country
---------
 IN
 US

(3 rows)
```

The blank third row is the `NULL` country (psql prints `NULL` as empty by default; ascending order puts `NULL` last). `SELECT DISTINCT country, name` would return all four rows, because adding `name` makes every row unique.

### What DISTINCT costs

To remove duplicates, PostgreSQL must either sort the rows and drop adjacent equals, or build a hash table of rows seen so far. Both cost time and memory proportional to the number of rows, which is why a reflexive `DISTINCT` is a smell. It is most often added to hide duplicates created by a join, as in "orders joined to customers returned some customers twice, so I added DISTINCT". The duplicates are telling you the join multiplies rows ([[c7-join-cardinality]]); the correct fix is usually `EXISTS` ([[c7-exists]]) or an aggregate, not paying to create duplicates and then paying again to remove them.

### DISTINCT ON: one row per group

PostgreSQL adds a non-standard but very useful variant: `DISTINCT ON (expressions)`. It keeps **the first row of each group** of rows that share the same values for the expressions, where "first" is decided by `ORDER BY`. This answers a common question in one statement: "the latest order for each customer".

```sql
SELECT DISTINCT ON (customer_id)
       customer_id, id AS order_id, total
FROM orders
ORDER BY customer_id, id DESC;   -- within each customer, the highest id comes first
```

Read it as: sort by customer, and within each customer put the newest order first; then keep only the first row of each customer. The rule to remember is that **the `DISTINCT ON` expressions must match the leftmost `ORDER BY` expressions**. If you write `DISTINCT ON (customer_id) … ORDER BY id DESC`, PostgreSQL rejects it with `SELECT DISTINCT ON expressions must match initial ORDER BY expressions`. If you leave out the extra ordering after `customer_id`, the query runs but which row is "first" in each group is unpredictable — a silent bug.

`DISTINCT ON` is a PostgreSQL extension. The portable way to write the same query is with `row_number()` over a window ([[c7-row-number-rank]]); the general "top N per group" problem is covered in [[c7-top-n-per-group]].

## INSERT and multi-row VALUES {#c7-insert-values}

`INSERT` adds new rows to a table. Its most common form lists the target columns and then supplies one tuple of values per row:

```sql
INSERT INTO customers (email, name, country)
VALUES ('asha@example.com', 'Asha', 'IN');
```

```output
INSERT 0 1
```

That output line is the **command tag** psql prints. For INSERT it is `INSERT oid count`: the first number is a historical field that is always `0` in modern PostgreSQL, and the second is the number of rows inserted. Drivers expose the count as the update count — `executeUpdate()` returns `1` in JDBC.

Why name the columns? Because PostgreSQL then matches values to columns **by position within your list**, independent of the table's column order. Without the list, `INSERT INTO customers VALUES (…)` must supply values in table order for every column, and it breaks as soon as a migration adds or reorders a column. Here `id` was generated by the identity column and `created_at` by its `DEFAULT now()`, precisely because we did not mention them. With `GENERATED ALWAYS`, supplying an `id` yourself is an error unless you write `OVERRIDING SYSTEM VALUE`; a `GENERATED BY DEFAULT` column would accept it ([[c7-identity-columns]]).

### Several rows in one statement

The `VALUES` clause accepts any number of row tuples, separated by commas:

```sql
INSERT INTO customers (email, name, country) VALUES
    ('ben@example.com',   'Ben',   'US'),
    ('chen@example.com',  'Chen',  'IN'),
    ('dara@example.com',  'Dara',  NULL);
```

```output
INSERT 0 3
```

A multi-row INSERT is one statement, so it is **atomic**: if the third row violates a constraint, none of the three rows are inserted. It is also much faster than three separate INSERTs, because it costs one network round trip, one parse and plan, and one commit instead of three. Inserting 10,000 rows one statement at a time in auto-commit mode means 10,000 round trips and 10,000 commits, each of which waits for the Write-Ahead Log (WAL) to be flushed to disk ([[c7-wal]]); batching them into a few statements commonly makes the job tens of times faster.

There are two practical limits. A single statement in the PostgreSQL wire protocol can carry at most 65,535 bind parameters (the count is a 16-bit field), so a parameterised INSERT of 5 columns can carry at most 13,107 rows. And a huge statement holds memory on both sides. Batches of a few hundred to a few thousand rows are the usual sweet spot. For bulk loading — millions of rows from a file — `COPY` is faster still ([[c7-copy]]). In Java, `PreparedStatement.addBatch()` with the PostgreSQL driver option `reWriteBatchedInserts=true` makes the driver rewrite a batch of single-row INSERTs into multi-row ones for you.

### VALUES is a table on its own

`VALUES` is not special syntax belonging to INSERT; it is a general way to write a constant table, and it can be used anywhere a query can:

```sql
SELECT * FROM (VALUES (1, 'one'), (2, 'two')) AS t(n, word);
```

That is useful for joining against a small list of literals, and it is also why the next sections can replace `VALUES` with a full `SELECT`.

## NULL values in INSERT and UPDATE {#c7-null-insert}

`NULL` is SQL's marker for "no value" — unknown or not applicable. It is not zero, not an empty string and not the word "null". When you write data, there are three different ways a column can end up with a value, and confusing them is a common source of bugs:

| What you write | What the column gets |
|---|---|
| Column omitted from the INSERT list | Its `DEFAULT`, or `NULL` if it has no default |
| `DEFAULT` keyword in VALUES or SET | Its `DEFAULT`, or `NULL` if it has no default |
| Explicit `NULL` | `NULL` — the default is **not** used |

The third row is the trap. A default is applied only when you do not supply a value; an explicit `NULL` *is* a value as far as the INSERT is concerned. With our schema:

```sql
INSERT INTO orders (customer_id, total)               VALUES (1, 10.00); -- status = 'pending'
INSERT INTO orders (customer_id, status, total)       VALUES (1, DEFAULT, 10.00); -- 'pending'
INSERT INTO orders (customer_id, status, total)       VALUES (1, NULL, 10.00);
```

```output
INSERT 0 1
INSERT 0 1
ERROR:  null value in column "status" of relation "orders" violates not-null constraint
DETAIL:  Failing row contains (3, 1, null, 10.00).
```

The third INSERT fails because `status` is `NOT NULL` and the explicit `NULL` bypassed the default. If `status` had no `NOT NULL` constraint, the INSERT would have succeeded and stored `NULL`, which is worse: a silent bad row. This bites applications whose data-access layer always sends every column — an ORM, or a generic `INSERT` builder — because a field the code left unset arrives as an explicit `NULL`. Hibernate's `@DynamicInsert`, or simply setting the default in the application too, are the usual fixes.

`INSERT INTO t DEFAULT VALUES;` inserts a single row in which every column takes its default — handy for tables whose columns are all generated.

### NULL in UPDATE

In `UPDATE`, setting a column to `NULL` uses ordinary assignment, and resetting to the default uses the `DEFAULT` keyword:

```sql
UPDATE customers SET country = NULL    WHERE id = 4;   -- "we no longer know"
UPDATE orders    SET status  = DEFAULT WHERE id = 1;   -- back to 'pending'
```

The asymmetry to watch is between the `SET` clause and the `WHERE` clause. `SET country = NULL` is an assignment and works. `WHERE country = NULL` is a comparison, and any comparison with `NULL` yields `NULL` (unknown), which `WHERE` treats as false. So `UPDATE customers SET country = 'IN' WHERE country = NULL` updates **zero rows**, without any error. The correct test is `WHERE country IS NULL` ([[c7-is-null]]).

Inside expressions, `NULL` propagates: `UPDATE orders SET total = total + NULL` sets every matched total to `NULL` (and here fails the `NOT NULL` constraint). When a value might be missing, wrap it with `COALESCE(value, fallback)` ([[c7-coalesce-nullif]]).

## INSERT INTO … SELECT {#c7-insert-select}

`INSERT INTO … SELECT` inserts the rows produced by a query instead of a literal `VALUES` list. Any SELECT can feed it — with joins, filters, aggregates or computed columns — and the whole operation runs inside the database, so no rows travel to the application and back.

```sql
CREATE TABLE orders_archive (
    id          bigint PRIMARY KEY,
    customer_id bigint NOT NULL,
    total       numeric(10, 2) NOT NULL,
    archived_at timestamptz NOT NULL DEFAULT now()
);

INSERT INTO orders_archive (id, customer_id, total)
SELECT id, customer_id, total
FROM orders
WHERE status = 'cancelled';
```

```output
INSERT 0 2
```

The count tells you how many rows the SELECT produced (two, in our sample data). If the SELECT returns no rows, the INSERT succeeds and inserts nothing: `INSERT 0 0`.

The pairing between the SELECT's output and the target columns is **purely by position**, never by name. The first SELECT column goes into `id`, the second into `customer_id`, and so on. Aliases in the SELECT are ignored for this purpose. That is why it is risky to write `INSERT INTO orders_archive SELECT * FROM orders`: it works only while the two tables happen to line up, and if a column of compatible type moves, values land in the wrong column without any error. Always list the columns on both sides.

Typical uses are archiving rows before deleting them (combined safely in one statement with a data-modifying CTE, below), populating a summary table (`INSERT INTO daily_totals SELECT date_trunc('day', …), sum(total) … GROUP BY 1`), copying test fixtures and backfilling a new table during a migration. Two related tools: `CREATE TABLE … AS SELECT` creates and fills a new table in one step ([[c7-create-table-as]]), and `INSERT … SELECT … ON CONFLICT DO NOTHING` copies rows while skipping ones that already exist.

## UPDATE and UPDATE … FROM {#c7-update-from}

`UPDATE` changes column values in existing rows. It has three parts: the table, a `SET` list of assignments, and a `WHERE` condition choosing the rows.

```sql
UPDATE orders
SET status = 'shipped'
WHERE id = 1;
```

```output
UPDATE 1
```

The command tag reports how many rows were updated. Zero is not an error: `UPDATE 0` means nothing matched, and the application must decide whether that is fine (an idempotent retry) or a problem (the record does not exist).

Several columns can change in one statement, and assignments can use the row's current values:

```sql
UPDATE orders
SET total  = total * 0.9,          -- 10% discount computed from the old total
    status = 'discounted'
WHERE customer_id = 2 AND status = 'pending';
```

All expressions on the right-hand side see the row **as it was before the UPDATE**. So `SET a = b, b = a` swaps two columns in PostgreSQL; it does not copy one into both. That is different from a sequence of assignments in Java.

### Updating relative to the current value is concurrency-safe

`SET total = total * 0.9` is much safer than reading the total into the application, computing the new value and writing it back. Between your read and your write, another transaction could change the row, and your write would erase its change — the **lost update** problem. When the computation happens inside the UPDATE, PostgreSQL locks the row while modifying it; a concurrent UPDATE of the same row waits, and in the default Read Committed isolation level it then re-checks its `WHERE` against the newly committed version before applying its own change ([[c7-read-committed]]). The same idea gives a race-free conditional change:

```sql
UPDATE accounts SET balance = balance - 100
WHERE id = 1 AND balance >= 100;
```

If the command tag says `UPDATE 0`, the account had insufficient funds (or does not exist), and no separate read was needed. This "check in the WHERE, then look at the row count" pattern is the database-level form of optimistic locking ([[c8-optimistic-locking]]).

### What happens inside PostgreSQL

Because of MVCC, an UPDATE does not overwrite the row. For each matching row it writes a complete new row version and marks the old one as dead to future transactions. Two consequences follow. An `UPDATE` of a million rows writes a million new row versions plus WAL for each, and leaves a million dead versions for `VACUUM` to clean up ([[c7-tuple-versions]], [[c7-vacuum]]). And every index on the table may need a new entry pointing to the new version, unless PostgreSQL can perform a **Heap-Only Tuple (HOT) update** — possible when no indexed column changed and the page has free space. This is why bulk updates are done in batches, as shown in the safe-practices section.

### UPDATE … FROM: updating with values from another table

Often the new value lives in a different table: "apply the prices in the staging table", "mark orders of customers who closed their accounts". PostgreSQL's `UPDATE … FROM` joins the target table with other tables, and the `WHERE` clause holds the join condition:

```sql
CREATE TABLE status_updates (order_id bigint PRIMARY KEY, new_status text NOT NULL);
INSERT INTO status_updates VALUES (1, 'delivered'), (2, 'shipped');

UPDATE orders AS o
SET status = s.new_status
FROM status_updates AS s
WHERE o.id = s.order_id;
```

```output
UPDATE 2
```

Each `orders` row that joins to a `status_updates` row is updated using that row's values; orders with no match are untouched. Notice that the target table is **not** repeated in the `FROM` list. Writing `UPDATE orders … FROM orders, status_updates` creates a second, independent copy of `orders` joined to nothing, a self-join that usually updates far more rows than intended.

The rule to remember: **each target row should join to at most one source row**. If the join produces several matches for one target row, PostgreSQL uses only one of them, and the documentation states that which one is not predictable. There is no error. Guarantee uniqueness with a primary key or unique constraint on the join column in the source (as `order_id` is above), or aggregate the source first in a subquery.

`UPDATE … FROM` is a PostgreSQL extension. The portable alternative is a correlated subquery, `SET status = (SELECT new_status FROM status_updates s WHERE s.order_id = orders.id) WHERE EXISTS (…)`, which is longer and must repeat the condition; the standard `MERGE` statement, covered below, also handles this case.

## DELETE and DELETE … USING {#c7-delete-using}

`DELETE` removes the rows that match its `WHERE` clause:

```sql
DELETE FROM orders WHERE status = 'cancelled';
```

```output
DELETE 2
```

As with UPDATE, the command tag gives the number of rows removed, and zero is not an error — which makes DELETE naturally **idempotent**: running the same delete twice leaves the same final state, and the second run reports `DELETE 0`. This is why `DELETE /orders/42` is idempotent in HTTP terms.

A DELETE can fail on a **foreign key**. If you delete a customer who still has orders, `orders.customer_id REFERENCES customers (id)` forbids leaving orphans:

```output
ERROR:  update or delete on table "customers" violates foreign key constraint "orders_customer_id_fkey" on table "orders"
DETAIL:  Key (id)=(1) is still referenced from table "orders".
```

Whether this is an error, a cascade that also deletes the orders, or a `SET NULL` on them depends on the `ON DELETE` action of the foreign key ([[c7-foreign-key]]). A cascade is convenient but makes a one-row delete potentially delete thousands of rows across several tables, so it should be a deliberate design choice.

Internally, DELETE does not erase anything immediately. It marks each row version as deleted by the current transaction; other transactions with older snapshots still see it; once no transaction can see it, `VACUUM` makes the space reusable. A table you delete half of does not shrink on disk by itself.

### DELETE … USING: deleting based on another table

To delete rows based on a condition in another table, PostgreSQL offers `DELETE … USING`, the counterpart of `UPDATE … FROM`:

```sql
DELETE FROM orders AS o
USING customers AS c
WHERE o.customer_id = c.id
  AND c.email LIKE '%@test.invalid';
```

Every order whose customer has a test email is deleted. `USING` lists extra tables to join, and the `WHERE` contains both the join condition and the filter. Unlike `UPDATE … FROM`, multiple matches are harmless here: a row is deleted once however many source rows it matches. The portable equivalent is a subquery, and it is equally good in PostgreSQL:

```sql
DELETE FROM orders
WHERE customer_id IN (SELECT id FROM customers WHERE email LIKE '%@test.invalid');
```

Be careful with `NOT IN` in this position. If the subquery can return a `NULL`, `x NOT IN (…)` is never true and the DELETE removes nothing; `NOT EXISTS` behaves as people expect ([[c7-in-not-in]]).

### DELETE vs TRUNCATE

To empty a whole table, `TRUNCATE orders` is much faster than `DELETE FROM orders`: instead of marking every row it swaps in a fresh empty file. The trade-offs are that it takes an `ACCESS EXCLUSIVE` lock blocking even readers, it does not fire row-level `ON DELETE` triggers, it cannot have a `WHERE`, and it refuses to run on a table referenced by foreign keys unless you add `CASCADE`. In PostgreSQL TRUNCATE *is* transactional and can be rolled back. It is covered with `DROP TABLE` in [[c7-drop-truncate-table]].

## RETURNING {#c7-returning}

`RETURNING` is a PostgreSQL clause that makes `INSERT`, `UPDATE`, `DELETE` (and, since PostgreSQL 17, `MERGE`) return the rows they affected, like a SELECT would. It turns "change something, then ask what happened" into a single statement.

The classic use is getting generated values back from an INSERT:

```sql
INSERT INTO customers (email, name, country)
VALUES ('eve@example.com', 'Eve', 'GB')
RETURNING id, created_at;
```

```output
 id |          created_at
----+-------------------------------
  5 | 2026-11-29 10:15:42.318274+00
(1 row)

INSERT 0 1
```

The exact `created_at` depends on when you run it, and the id depends on how many rows were inserted before. Without RETURNING, the application would need a second query to learn the new id, and the obvious second query — `SELECT max(id) FROM customers` — is wrong under concurrency, because another session may have inserted in between. `currval()` on the sequence is session-safe but costs a round trip. RETURNING is both correct and free.

The list after `RETURNING` is a select list: `*`, specific columns or expressions such as `RETURNING id, upper(email) AS email_upper`. For UPDATE it returns the **new** values of each updated row; for DELETE it returns the deleted rows as they were.

```sql
-- Claim the oldest pending order and get its details in one step.
UPDATE orders SET status = 'processing'
WHERE id = (SELECT id FROM orders WHERE status = 'pending'
            ORDER BY id LIMIT 1 FOR UPDATE SKIP LOCKED)
RETURNING id, customer_id, total;

-- Delete expired rows and report which ones went.
DELETE FROM orders WHERE status = 'cancelled' RETURNING id;
```

The first statement is the standard pattern for a job queue in PostgreSQL: `FOR UPDATE SKIP LOCKED` lets several workers each claim a different row without blocking each other ([[c7-nowait-skip-locked]]), and RETURNING hands the claimed row to the worker.

RETURNING sees rows **after** `BEFORE` triggers and defaults have been applied, so it shows what was really stored. Rows that were not affected — for example, rows skipped by `ON CONFLICT DO NOTHING` — are not returned.

**PostgreSQL 18** extends RETURNING with `OLD` and `NEW` qualifiers, so an UPDATE can return both the value before and after: `UPDATE orders SET total = total * 0.9 WHERE id = 1 RETURNING old.total, new.total;`. On PostgreSQL 17 and earlier, only the new values are available from UPDATE.

From application code, a statement with RETURNING is executed like a query: in JDBC call `executeQuery()` and read the `ResultSet`. The JDBC-standard `prepareStatement(sql, new String[] {"id"})` followed by `getGeneratedKeys()` works with the PostgreSQL driver by appending a `RETURNING` clause behind the scenes. Spring Data JPA's `save()` gets identity values the same way.

## INSERT … ON CONFLICT (UPSERT) {#c7-upsert}

An **upsert** means "insert this row, or if it already exists, update it instead". Applications need it constantly: recording the latest login time per user, syncing records from an external system, counting page views per day, making an API call safe to retry. PostgreSQL implements it with the `ON CONFLICT` clause of INSERT, available since version 9.5.

### Why the naive version is broken

The obvious application-level approach is to check first:

```text
row = SELECT … WHERE email = ?
if row is absent: INSERT …
else:             UPDATE …
```

Two concurrent requests for the same email can both run the SELECT, both see nothing, and both try to INSERT. With a unique constraint, one of them fails with a duplicate-key error; without one, you get duplicate rows. Wrapping the steps in a transaction at the default isolation level does not help, because neither SELECT can see the other transaction's uncommitted INSERT. `ON CONFLICT` solves this inside the database: it relies on a unique index to detect the conflict atomically, and it guarantees that the statement ends with either an inserted row or an updated (or skipped) one, even under concurrency.

### DO NOTHING and DO UPDATE

```sql
-- Insert unless a customer with this email exists; then do nothing.
INSERT INTO customers (email, name, country)
VALUES ('asha@example.com', 'Asha R', 'IN')
ON CONFLICT (email) DO NOTHING;
```

```output
INSERT 0 0
```

`INSERT 0 0` tells you the row was skipped. To update instead:

```sql
INSERT INTO customers (email, name, country)
VALUES ('asha@example.com', 'Asha R', 'IN')
ON CONFLICT (email) DO UPDATE
SET name    = EXCLUDED.name,
    country = EXCLUDED.country
RETURNING id, name, (xmax = 0) AS inserted;
```

```output
 id |  name  | inserted
----+--------+----------
  1 | Asha R | f
(1 row)

INSERT 0 1
```

Three pieces of syntax carry the meaning:

- **The conflict target** `(email)` names the column(s) whose uniqueness defines "already exists". It must match a unique index or constraint exactly (you can also write `ON CONFLICT ON CONSTRAINT customers_email_key`). If no such index exists, PostgreSQL rejects the statement with `there is no unique or exclusion constraint matching the ON CONFLICT specification`. For `DO NOTHING` the target may be omitted, meaning "any unique violation"; for `DO UPDATE` it is required.
- **`EXCLUDED`** is a pseudo-table holding the row you tried to insert. `EXCLUDED.name` is the proposed value; plain `name` (or `customers.name`) is the value already in the table. That lets you merge: `SET login_count = customers.login_count + 1`, or `SET last_seen = greatest(customers.last_seen, EXCLUDED.last_seen)`.
- **The command tag** counts the row as affected whether it was inserted or updated. The `(xmax = 0) AS inserted` trick in the example reads a system column that is `0` for a freshly inserted row version; it is widely used but relies on an implementation detail, so treat it as a convenience rather than a guarantee. On PostgreSQL 18, `RETURNING old.id IS NULL AS inserted` is the clean way to tell.

`DO UPDATE` may have its own `WHERE`, which turns the update into a conditional one — rows that fail the condition are left alone and not returned:

```sql
INSERT INTO customers (email, name) VALUES ('ben@example.com', 'Benjamin')
ON CONFLICT (email) DO UPDATE SET name = EXCLUDED.name
WHERE customers.name IS DISTINCT FROM EXCLUDED.name;  -- skip no-op writes
```

Skipping no-op updates matters more than it looks: under MVCC even an update that writes identical values creates a new row version, fires triggers and generates WAL.

### Rules and surprises

**One row cannot be affected twice in one statement.** A multi-row upsert that contains the same key twice fails with `ON CONFLICT DO UPDATE command cannot affect row a second time`. De-duplicate the input first, for example with `SELECT DISTINCT ON (email) … ORDER BY email, updated_at DESC`.

**Sequence values are consumed even when the row is not inserted.** PostgreSQL evaluates the defaults, including `nextval()` for the identity column, before it discovers the conflict. An upsert-heavy table therefore shows large gaps in its ids. Gaps are harmless unless someone mistakenly expects ids to be consecutive ([[c7-sequences]]).

**DO NOTHING with RETURNING returns nothing for skipped rows.** If you need the existing row's id when the insert is skipped, either use `DO UPDATE SET email = EXCLUDED.email` (a no-op update that does return the row, at the cost of a new row version) or follow up with a SELECT.

**Partial unique indexes need the predicate.** If uniqueness is enforced by `CREATE UNIQUE INDEX … ON customers (email) WHERE deleted_at IS NULL`, the conflict target must repeat it: `ON CONFLICT (email) WHERE deleted_at IS NULL`.

## MERGE {#c7-merge}

`MERGE` is the SQL-standard statement for synchronising a target table with a source: for each source row, decide whether it **matches** a target row and then insert, update, delete or do nothing accordingly. PostgreSQL added it in version 15. It covers cases ON CONFLICT cannot, such as deleting target rows as part of the same operation, or matching on a condition that is not a unique key.

```sql
CREATE TABLE customer_feed (email text PRIMARY KEY, name text NOT NULL,
                            country text, closed boolean NOT NULL);

MERGE INTO customers AS t
USING customer_feed AS s
   ON t.email = s.email
WHEN MATCHED AND s.closed THEN
    DELETE
WHEN MATCHED THEN
    UPDATE SET name = s.name, country = s.country
WHEN NOT MATCHED AND NOT s.closed THEN
    INSERT (email, name, country) VALUES (s.email, s.name, s.country);
```

```output
MERGE 3
```

(The count is the total of rows inserted, updated and deleted, and depends on what the feed contains.)

PostgreSQL joins the source to the target using the `ON` condition. For each source row it evaluates the `WHEN` clauses **in order** and runs the first one whose condition holds; later clauses are not considered for that row. That is why `WHEN MATCHED AND s.closed THEN DELETE` must come before the unconditional `WHEN MATCHED`. A source row that matches no `WHEN` clause is simply ignored. `DO NOTHING` can be used as an explicit action. The `USING` side can be any table, view or subquery.

Two rules mirror ones you have already seen. Each target row may be modified by **at most one** source row; unlike `UPDATE … FROM`, MERGE does not silently pick one — it raises `MERGE command cannot affect row a second time`. And the `INSERT` action has no table name, because it can only insert into the target.

### Version differences

PostgreSQL 17 added `RETURNING` to MERGE, along with the function `merge_action()` that reports `'INSERT'`, `'UPDATE'` or `'DELETE'` for each returned row. It also added `WHEN NOT MATCHED BY SOURCE`, which handles target rows that have **no** matching source row — the clause that makes a full synchronisation possible (`WHEN NOT MATCHED BY SOURCE THEN DELETE` removes customers missing from the feed). On PostgreSQL 15 and 16, neither exists.

### MERGE or ON CONFLICT?

They overlap for "insert or update", and the choice is mostly about concurrency. `INSERT … ON CONFLICT` is designed for concurrent upserts: it uses the unique index to resolve races and guarantees an insert-or-update outcome. MERGE does not use a unique index to arbitrate. If two sessions MERGE the same new key at the same time, both may decide "not matched" and try to insert, and one fails with a unique violation that the application must retry. The PostgreSQL documentation recommends ON CONFLICT when that matters.

| Need | Prefer |
|---|---|
| Insert or update one key from application traffic | `INSERT … ON CONFLICT` |
| Batch sync from a staging table, including deletes | `MERGE` |
| Match on a condition that is not a unique key | `MERGE` |
| Portable SQL across databases | `MERGE` (SQL:2003 standard) |
| Remove target rows absent from the source | `MERGE … WHEN NOT MATCHED BY SOURCE` (PostgreSQL 17+) |

## Data-modifying CTEs {#c7-data-modifying-cte}

A **Common Table Expression (CTE)** is a named subquery written in a `WITH` clause before the main statement ([[c7-ctes]]). PostgreSQL allows the subqueries inside `WITH` to be not only SELECTs but also `INSERT`, `UPDATE`, and `DELETE`, typically with RETURNING so that later parts can use the affected rows. These are **data-modifying CTEs**, and they let several dependent changes happen in one statement — one round trip, one snapshot, one atomic unit.

The standard example moves rows from one table to another. Two separate statements — INSERT into the archive, then DELETE from the source — leave a gap in which a new row could match the DELETE without having been archived. One statement removes that gap:

```sql
WITH moved AS (
    DELETE FROM orders
    WHERE status = 'cancelled'
    RETURNING id, customer_id, total
)
INSERT INTO orders_archive (id, customer_id, total)
SELECT id, customer_id, total FROM moved;
```

The DELETE's RETURNING output becomes the table `moved`, and the INSERT reads from it. Exactly the rows deleted are the rows archived. If the INSERT fails — say, an id is already in the archive — the whole statement fails and the DELETE is undone with it.

Another common use is inserting a parent and its children together, passing the generated key forward:

```sql
WITH new_customer AS (
    INSERT INTO customers (email, name) VALUES ('fay@example.com', 'Fay')
    RETURNING id
)
INSERT INTO orders (customer_id, total)
SELECT id, 49.99 FROM new_customer;
```

### The snapshot rule

The part that surprises people is how the sub-statements see each other. **All sub-statements and the main query run against the same snapshot**, taken when the statement starts. They run concurrently in effect, and none of them can see the others' changes to the tables. The *only* way to pass information between them is through RETURNING.

```sql
WITH upd AS (
    UPDATE orders SET status = 'shipped' WHERE id = 1 RETURNING id
)
SELECT status FROM orders WHERE id = 1;   -- still shows the OLD status
```

The outer SELECT reads `orders` from the snapshot, so it sees the status before the UPDATE. To see the new status, select from `upd` instead.

Three further rules follow from this design. A data-modifying sub-statement is executed **exactly once and to completion**, whether or not the main query reads its output — unlike a SELECT CTE, which may be skipped or partially evaluated if not needed. Trying to modify **the same row twice** in one statement (two CTEs updating the same order) is not supported: only one of the changes takes effect and which one is unpredictable, so design statements to touch each row once. And the order in which the sub-statements execute is unspecified, so do not rely on one finishing before another except through RETURNING data dependencies.

Data-modifying CTEs are powerful, and long chains of them become hard to read and debug. When the logic has more than two or three steps, an explicit transaction with separate statements ([[c7-transactions]]) is often clearer, and still atomic.

## Safe UPDATE/DELETE practices {#c7-safe-updates-deletes}

UPDATE and DELETE act on every row their `WHERE` matches, and the database cannot tell an intended full-table change from a forgotten condition. Most serious data-loss incidents involving SQL are some version of a statement that matched more rows than its author believed. **Safe UPDATE/DELETE practices** are the habits that make that kind of mistake hard to make and easy to undo.

### 1. Preview with a SELECT using the same WHERE

Before running a change by hand, run the same condition as a SELECT and look at the count and a sample:

```sql
SELECT count(*) FROM orders WHERE status = 'pending' AND total = 0;
SELECT id, customer_id, total FROM orders
WHERE status = 'pending' AND total = 0 LIMIT 20;
```

Then turn the SELECT into the DELETE by editing only the first line, so the condition cannot drift between the check and the change. If you expected 12 rows and the count says 120,000, you have just avoided an incident.

### 2. Wrap manual changes in a transaction and check the count

In `psql`, each statement commits immediately by default (auto-commit, [[c7-autocommit]]). Start a transaction first, and you get a chance to look before the change becomes permanent:

```sql
BEGIN;
UPDATE orders SET status = 'cancelled'
WHERE status = 'pending' AND total = 0
RETURNING id;
-- psql shows the affected ids and "UPDATE 12".
-- Expected 12? COMMIT;   Anything else? ROLLBACK;
```

Do not leave the transaction open while you go and investigate. The rows stay locked against other writers until you commit or roll back, and a long-open transaction also stops `VACUUM` from cleaning up dead rows anywhere in the database ([[c7-long-transactions]]). psql can also make this the default: `\set AUTOCOMMIT off` makes every statement start a transaction you must end explicitly.

### 3. Make the code check the row count

In application code the same check is automatic. `executeUpdate()` returns the number of affected rows; if an update by primary key returns anything other than `1`, something is wrong — the row did not exist, a concurrent change won, or the `WHERE` was not what you thought.

```java title="OrderDao.java"
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class OrderDao {
    static void markShipped(Connection conn, long orderId) throws SQLException {
        String sql = "UPDATE orders SET status = 'shipped' "
                   + "WHERE id = ? AND status = 'processing'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, orderId);
            int rows = ps.executeUpdate();
            if (rows != 1) {
                // 0: not found or not in 'processing'; >1 would mean id is not unique.
                throw new IllegalStateException(
                        "expected 1 row for order " + orderId + ", updated " + rows);
            }
        }
    }
}
```

Like the earlier JDBC class, this needs a database connection, so it compiles but is not runnable here. Inside a Spring `@Transactional` method, throwing the exception also rolls the transaction back ([[c8-transactional-boundaries]]).

### 4. Change large sets in batches

A single `DELETE FROM events WHERE created_at < now() - interval '90 days'` that matches 50 million rows holds row locks on all of them until it finishes, generates a huge burst of WAL that replicas must replay ([[c7-read-replicas-lag]]), and leaves 50 million dead rows for VACUUM in one go. If it fails at minute 40, everything is rolled back. Batching keeps each transaction short:

```sql
-- Run repeatedly (from a script or job) until it reports DELETE 0.
DELETE FROM events
WHERE id IN (
    SELECT id FROM events
    WHERE created_at < now() - interval '90 days'
    ORDER BY id
    LIMIT 5000
);
```

PostgreSQL's DELETE and UPDATE have no `LIMIT` clause (MySQL's do), so the subquery picks the batch. Each run commits on its own, locks only 5,000 rows, and lets autovacuum keep up. An index on `created_at` keeps finding each batch cheap. For data that is routinely deleted by age, partitioning by time and dropping old partitions avoids row-by-row deletes entirely ([[c7-partition-maintenance]]).

### 5. Guard rails in the session and the schema

A few settings and design choices act as safety nets:

- `SET lock_timeout = '5s'` makes a manual statement give up instead of queuing behind a long lock and, in turn, blocking everyone behind it. `statement_timeout` caps total run time.
- Foreign keys with `ON DELETE RESTRICT` (the default `NO ACTION` behaves similarly) refuse to delete rows that others still reference; reserve `CASCADE` for genuine ownership.
- **Soft delete** — `UPDATE … SET deleted_at = now()` instead of DELETE — keeps rows recoverable and auditable, at the cost of every query needing `WHERE deleted_at IS NULL` and the table growing forever. Many teams soft-delete user-facing records and hard-delete them later in a scheduled purge.
- Grant the application role only the privileges it needs ([[c7-roles-privileges]]); a reporting user with no DELETE privilege cannot delete anything by mistake.
- Backups and point-in-time recovery ([[c7-pitr]]) are the last line of defence; they let you recover, but restoring is slow and loses everything written since, so they are not a substitute for the habits above.

PostgreSQL has no equivalent of MySQL's `--safe-updates` mode, which rejects UPDATE/DELETE statements without a key-based `WHERE`. In PostgreSQL the protection is procedural: preview, transaction, count check, batches.

## Worked example: an order-processing flow

The statements above combine into a realistic sequence. A customer places an order; a worker processes it; old cancelled orders are archived. Starting from the schema at the top of this lesson with empty tables:

```sql
-- 1. Sign-up is safe to retry: inserting the same email twice keeps one row.
INSERT INTO customers (email, name, country)
VALUES ('gita@example.com', 'Gita', 'IN')
ON CONFLICT (email) DO UPDATE SET name = EXCLUDED.name
RETURNING id;
```

```output
 id
----
  1
(1 row)

INSERT 0 1
```

```sql
-- 2. Place two orders for that customer, getting their ids back.
INSERT INTO orders (customer_id, total) VALUES (1, 25.00), (1, 0.00)
RETURNING id, status;
```

```output
 id | status
----+---------
  1 | pending
  2 | pending
(2 rows)

INSERT 0 2
```

```sql
-- 3. A worker claims the oldest pending order.
UPDATE orders SET status = 'processing'
WHERE id = (SELECT id FROM orders WHERE status = 'pending'
            ORDER BY id LIMIT 1 FOR UPDATE SKIP LOCKED)
RETURNING id;
```

```output
 id
----
  1
(1 row)

UPDATE 1
```

```sql
-- 4. Zero-total orders are cancelled, then moved to the archive in one statement.
UPDATE orders SET status = 'cancelled' WHERE status = 'pending' AND total = 0;

WITH moved AS (
    DELETE FROM orders WHERE status = 'cancelled'
    RETURNING id, customer_id, total
)
INSERT INTO orders_archive (id, customer_id, total)
SELECT id, customer_id, total FROM moved;
```

```output
UPDATE 1
INSERT 0 1
```

Walk through what each step relied on. Step 1 used the unique constraint on `email` so a retried sign-up cannot create a duplicate customer, and RETURNING gave the id whether the row was new or existing. Step 2 used a multi-row INSERT and let the identity column and the `status` default fill in the rest. Step 3 is the job-queue pattern: the subquery locks one row and skips rows other workers have locked, and RETURNING tells this worker which order it owns. In step 4, note that the CTE statement's command tag describes the outer INSERT (`INSERT 0 1`), not the DELETE inside it; the DELETE ran, as the archive count shows. Afterwards `orders` holds only order 1 (`processing`) and `orders_archive` holds order 2.

```mermaid title="Which statement for which job"
flowchart TD
    A{"What do you need?"} --> R["Read rows: SELECT"]
    A --> C{"Create rows"}
    A --> U["Change rows: UPDATE ... WHERE"]
    A --> D["Remove rows: DELETE ... WHERE"]
    C --> C1["Literal rows: INSERT ... VALUES"]
    C --> C2["From a query: INSERT ... SELECT"]
    C --> C3{"May already exist?"}
    C3 --> C4["One key, concurrent: ON CONFLICT"]
    C3 --> C5["Batch sync with deletes: MERGE"]
    U --> U1["Values from another table: UPDATE ... FROM"]
    D --> D1["Condition on another table: DELETE ... USING"]
```

## In real systems

Most application code does not write these statements by hand; an ORM or query builder generates them. Spring Data JPA's `findById` issues a SELECT by primary key, `save()` issues an INSERT for a new entity and an UPDATE for a detached one (after a SELECT to load it), and `deleteById` typically loads the entity and then deletes it ([[c8-jparepository-crudrepository]], [[c8-save-vs-managed-change]]). Knowing the SQL underneath is how you spot when generated code is wasteful — a SELECT per row in a loop (the N+1 problem), an `UPDATE` that writes every column although one changed, or a bulk delete performed one entity at a time. For bulk work, teams drop to native SQL or JPQL bulk statements.

The PostgreSQL-specific features show up in specific places. RETURNING is used on virtually every INSERT that needs a generated key. ON CONFLICT backs idempotent APIs — a client retrying a payment request with the same idempotency key hits the unique constraint and gets the original result rather than a second charge. MERGE and INSERT … SELECT appear in data pipelines that load a staging table with `COPY` and then reconcile it into the live table. Data-modifying CTEs implement "move" operations such as archiving and outbox processing ([[c11-transactional-outbox]]). Batched deletes run as scheduled jobs pruning sessions, logs and soft-deleted rows.

## Trade-offs and alternatives

| Choice | Benefit | Cost |
|---|---|---|
| Explicit column lists | Stable under schema changes, less I/O, index-only scans | More typing |
| Multi-row INSERT / batching | Far fewer round trips and commits | One bad row fails the batch |
| `COPY` for bulk load | Fastest way to load many rows | Not per-row logic; separate API |
| `ON CONFLICT` | Race-free upsert backed by a unique index | Needs a unique index; burns sequence values |
| `MERGE` | Standard, handles delete and complex matching | Not race-safe for concurrent inserts of the same key |
| `UPDATE … FROM` / `DELETE … USING` | Join-based changes in one statement | PostgreSQL-specific; duplicate matches silently pick one row in UPDATE |
| Data-modifying CTE | Atomic multi-step change, one round trip | Same-snapshot rules surprise readers; hard to debug when long |
| Soft delete | Recoverable, auditable | Every query must filter; table and indexes keep growing |
| Hard delete in batches | Keeps tables small; short transactions | Data is gone; needs a job and an index |

## Common mistakes

> [!MISTAKE] Running UPDATE or DELETE without a WHERE clause
> `UPDATE users SET password_hash = '…'` changes every user. The statement is valid, so nothing warns you. Preview with a SELECT using the same condition, wrap manual changes in `BEGIN … COMMIT`, and check the row count before committing.

**Comparing with `= NULL`.** `WHERE country = NULL` matches nothing, so the UPDATE or DELETE silently does nothing. Use `IS NULL` / `IS NOT NULL`.

**Expecting an explicit NULL to trigger the default.** `INSERT … VALUES (NULL)` stores `NULL` (or fails `NOT NULL`); only an omitted column or the `DEFAULT` keyword uses the default.

**Relying on row order without ORDER BY.** Results "always" come out in insertion order until the day they do not. Any order the user sees, and any `LIMIT` that should pick particular rows, needs `ORDER BY` with a unique tie-breaker.

**`SELECT max(id)` to find the row just inserted.** It returns another session's row under concurrency. Use `RETURNING id`.

**Check-then-insert in application code.** SELECT followed by INSERT races with concurrent requests. Use `INSERT … ON CONFLICT` with a unique constraint.

**Duplicate matches in `UPDATE … FROM`.** If the source has two rows for one target, one is used unpredictably. Make the join key unique in the source or aggregate first.

**Expecting a data-modifying CTE's outer query to see the change.** All parts share one snapshot; read the effects from RETURNING output, not from the table.

**`INSERT INTO t SELECT * FROM s`.** Columns pair by position; a schema change silently shifts values. List columns on both sides.

## Interview perspective

**"How do you get the id of a row you just inserted?"** In PostgreSQL, `INSERT … RETURNING id`, executed as a query; in JDBC, `getGeneratedKeys()`, which the PostgreSQL driver implements with RETURNING. A strong answer explains why `SELECT max(id)` is wrong under concurrency.

**"How would you implement insert-or-update?"** `INSERT … ON CONFLICT (key) DO UPDATE SET col = EXCLUDED.col`, relying on a unique index. Follow-ups: why check-then-insert races; what `EXCLUDED` is; that the same key twice in one statement errors; when you would choose MERGE instead (batch sync, deletes) and why it is not race-safe for concurrent inserts.

**"DELETE vs TRUNCATE?"** DELETE removes matching rows one by one, fires row triggers, takes row locks and leaves dead rows for VACUUM; TRUNCATE empties the whole table instantly with an exclusive lock, fires no row triggers and needs `CASCADE` when referenced by foreign keys. Both are transactional in PostgreSQL.

**"How do you delete 100 million old rows safely?"** Batches by primary key in short transactions with an index on the filter column, monitoring replication lag, or — if it is routine — time partitioning and dropping partitions.

**"What does UPDATE physically do in PostgreSQL?"** Writes a new row version and marks the old one dead (MVCC); indexes may need new entries unless it is a HOT update; VACUUM later reclaims space. This explains why mass updates cause bloat.

## Practice

1. Using the schema above, write one statement that inserts three customers, one with an unknown country, and returns their ids and `created_at`.
2. Write a query returning each customer's largest order (customer id, order id, total) using `DISTINCT ON`. Then rewrite it with `row_number()`.
3. A table `price_changes(product_id, new_price)` may contain several rows per product. Write an `UPDATE … FROM` that applies the **latest** change per product correctly, assuming a `changed_at` column.
4. Write an upsert for a table `page_views(page text, day date, views int, PRIMARY KEY (page, day))` that increments `views` by one, inserting the row with `views = 1` if it does not exist.
5. Write a single statement that deletes all customers with no orders and returns how many were deleted, using `NOT EXISTS`.
6. Explain, in two sentences, what the outer SELECT returns in `WITH u AS (UPDATE orders SET total = 0 WHERE id = 1 RETURNING total) SELECT total FROM orders WHERE id = 1`, and how to change it to return the new value.

> [!HINT] Hints
> For 3, rank or `DISTINCT ON` the source in a subquery so each product has one row before joining. For 4, `ON CONFLICT (page, day) DO UPDATE SET views = page_views.views + 1`. For 6, think about snapshots.

```quiz
Q: A column `status text NOT NULL DEFAULT 'new'` exists. What does `INSERT INTO t (status) VALUES (NULL)` do?
- [ ] Inserts a row with status 'new', because the default replaces NULL
- [x] Fails with a not-null violation, because an explicit NULL bypasses the default
- [ ] Inserts a row with status NULL
- [ ] Inserts the empty string
> Defaults apply only when a column is omitted or the `DEFAULT` keyword is used. An explicit `NULL` is a supplied value, so the `NOT NULL` constraint rejects it. Without the constraint it would store NULL silently.
```

```quiz
Q: Two requests run "SELECT the user by email; if absent, INSERT it" at the same moment, with a unique constraint on email. What is the most likely outcome?
- [ ] Both succeed and create two rows
- [ ] PostgreSQL serialises them automatically, so exactly one inserts and the other sees the row
- [x] Both SELECTs see nothing; one INSERT succeeds and the other fails with a duplicate-key error
- [ ] Both block forever in a deadlock
> Neither SELECT can see the other's uncommitted INSERT, so both proceed. The unique constraint prevents a duplicate row, but as an error the application must handle. `INSERT … ON CONFLICT` resolves the race inside the database. Two rows would only appear without the constraint.
```

```quiz
Q: In `WITH d AS (DELETE FROM orders WHERE id = 7 RETURNING id) SELECT count(*) FROM orders WHERE id = 7;`, what does the SELECT return if order 7 existed?
- [ ] 0, because the DELETE ran first
- [x] 1, because every part of the statement sees the same snapshot taken before the DELETE
- [ ] An error, because a table cannot be read and modified in one statement
- [ ] It depends on the order PostgreSQL chooses to run the CTE
> Sub-statements and the main query share one snapshot, so the outer query cannot see the CTE's changes to `orders`. The DELETE does happen; its effect is only visible through `d`'s RETURNING output or to later statements.
```

```quiz
Q: Why is `UPDATE accounts SET balance = balance - 100 WHERE id = 1 AND balance >= 100` safer than reading the balance in Java, checking it, and writing the new value?
- [ ] It runs in less CPU time
- [ ] It avoids the need for a primary key
- [x] The check and the change happen atomically on the locked row, so a concurrent update cannot be lost or overdraw the account
- [ ] PostgreSQL caches the balance in memory
> In the read-modify-write version, another transaction can change the balance between the read and the write, and one change overwrites the other. The single UPDATE locks the row, re-evaluates the condition on the latest committed version, and reports through its row count whether it applied.
```

## Quick revision {#quick-revision}

- CRUD = `INSERT`, `SELECT`, `UPDATE`, `DELETE` (DML). SQL is set-oriented: every row matching `WHERE` is affected; no `WHERE` means the whole table.
- Logical order: `FROM` → `WHERE` → `SELECT` list → `ORDER BY` → `LIMIT`. Aliases work in ORDER BY, not WHERE.
- `SELECT *` for exploration only; explicit columns in code (less I/O, index-only scans, stable under migrations, no duplicate names in joins).
- No `ORDER BY` = no guaranteed order. Use a unique tie-breaker. `LIMIT n` = `FETCH FIRST n ROWS ONLY`. JDBC streaming needs `setFetchSize` with auto-commit off.
- `DISTINCT` compares whole rows, treats NULLs as equal, costs a sort or hash. `DISTINCT ON (x)` keeps the first row per `x`; its expressions must lead the `ORDER BY`.
- INSERT: list columns; multi-row `VALUES` is one atomic statement and far faster than many; 65,535 bind-parameter limit; `COPY` for bulk.
- Omitted column or `DEFAULT` → default; explicit `NULL` → NULL. `SET col = NULL` assigns; `WHERE col = NULL` matches nothing — use `IS NULL`.
- `INSERT … SELECT` pairs columns by position; list both sides.
- UPDATE RHS sees old values; relative updates (`x = x - 1`) avoid lost updates; check the row count. MVCC: new row version per update, dead tuples for VACUUM, HOT if no indexed column changes.
- `UPDATE … FROM` / `DELETE … USING` join to other tables; don't repeat the target; duplicate matches in UPDATE pick one row unpredictably.
- `RETURNING` returns affected rows (new values for UPDATE, old rows for DELETE); MERGE support from PG 17; `OLD`/`NEW` from PG 18.
- `ON CONFLICT (target) DO NOTHING | DO UPDATE SET … = EXCLUDED.…` needs a matching unique index; race-safe; same key twice errors; consumes sequence values; DO NOTHING returns no row for skips.
- `MERGE` (PG 15+): ordered `WHEN [NOT] MATCHED` clauses with INSERT/UPDATE/DELETE/DO NOTHING; PG 17 adds RETURNING, `merge_action()`, `NOT MATCHED BY SOURCE`; not race-safe for concurrent inserts.
- Data-modifying CTEs: one snapshot for all parts; pass data only via RETURNING; each runs exactly once; never modify the same row twice.
- Safe changes: preview with SELECT, `BEGIN` + check count + `COMMIT/ROLLBACK`, batch large changes (subquery with LIMIT), `lock_timeout`, restrictive FKs, soft delete, least privilege, backups.

## Key takeaways {#key-takeaways}

- The four DML statements act on sets of rows chosen by `WHERE`, so the condition is the most important part of every UPDATE and DELETE.
- Write production queries with explicit columns and an `ORDER BY` whenever order matters; neither is decoration.
- Defaults apply only to omitted columns or the `DEFAULT` keyword, and `NULL` is tested with `IS NULL`, never `= NULL`.
- `RETURNING`, `UPDATE … FROM`, `DELETE … USING`, `INSERT … SELECT` and data-modifying CTEs let one statement do what would otherwise take several round trips — and do it atomically.
- Use `INSERT … ON CONFLICT` for concurrent upserts and `MERGE` for batch synchronisation; know that MERGE does not resolve insert races.
- Under MVCC every update and delete leaves dead row versions, which is why large changes are batched and long transactions are avoided.
- Treat manual data changes as a procedure: preview, transaction, count check, then commit.
