---
summary: Learn how PostgreSQL lets you store logic next to the data — views, updatable and materialized views, SQL and PL/pgSQL functions, procedures with transaction control, parameters, and triggers — and how to decide when that logic belongs in the database rather than the application.
difficulty: intermediate
minutes: 80
objectives:
  - Explain how a view is expanded into a query, and when a view is automatically updatable and what WITH CHECK OPTION enforces
  - Choose between a view and a materialized view, and refresh a materialized view without blocking readers
  - Write SQL and PL/pgSQL functions with the right volatility, parameters and error handling
  - Compare functions and procedures, and use CALL with transaction control and OUT parameters
  - Design row and statement triggers with the correct timing, and judge their hidden costs
---

## Introduction

Every backend has logic that is really about the data itself: "an active customer is one with a paid subscription", "every change to a price must be recorded", "a monthly revenue report should be quick to read", "moving stock between warehouses must decrement one and increment the other". You can write all of that in Java, and much of it belongs there. But some of it is better expressed once, inside the database, where every client — your Spring service, a nightly script, an analyst in `psql` — is forced through the same rule.

PostgreSQL gives you a toolbox for this. **Views** name a query so it can be reused like a table. **Materialized views** store a query's result for fast reads. **Functions** and **procedures** package logic written in SQL or the procedural language **PL/pgSQL**, and procedures can even commit transactions part-way through. **Triggers** run a function automatically whenever rows change.

These tools are powerful and easy to overuse. Logic in the database is invisible from the application code, harder to test and version, and can surprise the next developer. This lesson teaches each tool, how PostgreSQL executes it, and — just as important — when to leave the logic in the application.

## Before you start

- [[c7-crud]] and [[c7-joins]] — the SQL that views and functions wrap.
- [[c7-transactions]] — `BEGIN`/`COMMIT`, because functions, procedures and triggers all run inside transactions, and procedures can control them.
- [[c7-indexes]] — needed for materialized views, which can be indexed like tables.
- [[c7-postgresql-types]] — helpful context; generated columns there are a lighter alternative to some triggers.

Everything targets **PostgreSQL 16**. The SQL transcripts are written in `psql` style and were checked against the PostgreSQL documentation, but they were not executed while writing this lesson.

All examples share this small schema:

```sql
CREATE TABLE account (
    id      bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email   text    NOT NULL UNIQUE,
    active  boolean NOT NULL DEFAULT true,
    balance numeric(12,2) NOT NULL DEFAULT 0 CHECK (balance >= 0)
);

CREATE TABLE payment (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    account_id bigint NOT NULL REFERENCES account(id),
    amount     numeric(12,2) NOT NULL,
    paid_at    timestamptz NOT NULL DEFAULT now()
);

INSERT INTO account (email, active, balance) VALUES
  ('ana@example.com',  true,  100.00),
  ('ben@example.com',  false,  20.00),
  ('chen@example.com', true,    0.00);
```

## The intuition

Think of the database as a building with a front desk. Without programmability, every visitor walks straight into the storage rooms and is trusted to put things back correctly. A **view** is a window cut into a storage room: visitors see a curated slice and nothing else. A **materialized view** is a photograph of that window, printed every so often — quick to look at, possibly out of date. A **function** is a clerk who answers a question; a **procedure** is a clerk who carries out a multi-step job and can sign off (commit) part-way. A **trigger** is a sensor on a door that calls the clerk automatically whenever something goes in or out.

The analogy breaks in one useful place: clerks and sensors are not separate people. They run inside your own transaction, on your connection, with your locks. A slow trigger makes *your* `INSERT` slow; a failing trigger rolls back *your* statement.

## Views {#c7-views}

A **view** is a named, stored `SELECT` query that you can query as if it were a table. It stores no data of its own. Every time you select from it, PostgreSQL substitutes the view's definition into your query and runs the result.

```sql
CREATE VIEW active_account AS
SELECT id, email, balance
FROM account
WHERE active;

SELECT email, balance FROM active_account WHERE balance > 50;
```

```output
      email      | balance
-----------------+---------
 ana@example.com |  100.00
(1 row)
```

### What actually happens

PostgreSQL's **rewriter** replaces the reference to `active_account` with its query before planning. The query above effectively becomes:

```sql
SELECT email, balance
FROM (SELECT id, email, balance FROM account WHERE active) AS active_account
WHERE balance > 50;
```

The planner then flattens the subquery, merging both `WHERE` clauses into `active AND balance > 50` against `account`. So a simple view costs nothing at runtime: it uses the same indexes and gets the same plan as if you had written the full query. (A view containing aggregates, `DISTINCT` or `LIMIT` cannot always be flattened, so outer conditions may be applied after the view's work rather than pushed into it — check with [[c7-explain]].)

### Why use views

- **Reuse and naming.** A complex join that defines "monthly revenue per customer" is written once, reviewed once, and referred to by name.
- **A stable interface.** Applications query the view; you can restructure the underlying tables and update the view definition without changing every client.
- **Security.** You can grant `SELECT` on a view without granting it on the base table, exposing only some columns or rows. Since PostgreSQL 15, `WITH (security_invoker = true)` makes the view check the *caller's* permissions on the base tables instead of the view owner's, which matters when row-level security is in use. `WITH (security_barrier)` stops the planner from evaluating a caller's cheap, possibly leaky function before the view's own filter.

### Changing a view

`CREATE OR REPLACE VIEW` may only add new columns at the end; it cannot rename, reorder, remove or change the type of existing columns. For those changes you `DROP VIEW` and `CREATE VIEW` again — which fails if other views depend on it, unless you drop those too (`DROP ... CASCADE`). Because views are stored as parsed query trees referencing columns by internal identity, PostgreSQL also refuses to drop or retype a table column that a view uses. That dependency tracking protects you, but makes migrations of heavily viewed tables more laborious.

> [!NOTE] SELECT * in a view is frozen
> `CREATE VIEW v AS SELECT * FROM account` expands `*` into the column list at creation time. Columns added to `account` later do **not** appear in `v` until you recreate it.

## Updatable Views & CHECK OPTION {#c7-updatable-views}

An **updatable view** is one you can `INSERT`, `UPDATE` or `DELETE` through, with PostgreSQL translating the change into a change on the underlying table. Since PostgreSQL 9.3, simple views are **automatically updatable**: no extra code is needed.

```sql
UPDATE active_account SET balance = balance + 10 WHERE email = 'ana@example.com';
SELECT email, balance FROM account WHERE email = 'ana@example.com';
```

```output
UPDATE 1
      email      | balance
-----------------+---------
 ana@example.com |  110.00
(1 row)
```

PostgreSQL rewrote the update to `UPDATE account SET balance = balance + 10 WHERE active AND email = 'ana@example.com'` — notice that the view's own condition is added, so you can only change rows the view can see.

### When a view is automatically updatable

The rewrite only works when each view row corresponds to exactly one base-table row. A view is automatically updatable when:

- its `FROM` has exactly one table or one updatable view (no joins);
- it has no `WITH`, `DISTINCT`, `GROUP BY`, `HAVING`, `LIMIT`, `OFFSET`, `UNION`/`INTERSECT`/`EXCEPT` at the top level;
- its select list has no aggregates, window functions or set-returning functions.

Columns that are plain references to base columns can be updated; computed columns (`balance * 2 AS doubled`) are read-only, and an insert or update that targets them fails. Try to update a view that breaks the rules and PostgreSQL explains why:

```sql
CREATE VIEW account_totals AS
SELECT account_id, sum(amount) AS total FROM payment GROUP BY account_id;

UPDATE account_totals SET total = 0;
```

```output
ERROR:  cannot update view "account_totals"
DETAIL:  Views containing GROUP BY are not automatically updatable.
HINT:  To enable updating the view, provide an INSTEAD OF UPDATE trigger or an unconditional ON UPDATE DO INSTEAD rule.
```

For complex views you write the translation yourself with an `INSTEAD OF` trigger, covered under [[#c7-trigger-timing|trigger timing]].

### The disappearing-row problem and WITH CHECK OPTION

By default, an updatable view lets you insert or update rows into a state the view cannot see:

```sql
INSERT INTO active_account (email) VALUES ('dan@example.com');      -- active defaults true: visible
CREATE VIEW rich_account AS SELECT * FROM account WHERE balance >= 100;
UPDATE rich_account SET balance = 5 WHERE email = 'ana@example.com';
SELECT count(*) FROM rich_account WHERE email = 'ana@example.com';
```

```output
INSERT 0 1
CREATE VIEW
UPDATE 1
 count
-------
     0
(1 row)
```

The update succeeded but the row "fell out" of the view. If the view exists to restrict what a role may touch, that is a hole. **`WITH CHECK OPTION`** closes it: every row inserted or updated through the view must satisfy the view's condition afterwards.

```sql
CREATE OR REPLACE VIEW rich_account AS
SELECT * FROM account WHERE balance >= 100
WITH CHECK OPTION;

UPDATE account SET balance = 110 WHERE email = 'ana@example.com';
UPDATE rich_account SET balance = 5 WHERE email = 'ana@example.com';
```

```output
UPDATE 1
ERROR:  new row violates check option for view "rich_account"
DETAIL:  Failing row contains (1, ana@example.com, t, 5.00).
```

When views are stacked (a view on a view), the option has two forms. **`CASCADED`** (the default when you write just `WITH CHECK OPTION`) checks this view's condition *and* the conditions of every view underneath it. **`LOCAL`** checks only this view's own condition, plus any underlying view that has its own check option. Use `CASCADED` unless you have a specific reason not to; it matches the intuitive meaning "the row must remain visible through this view".

## Materialized Views & REFRESH {#c7-materialized-views}

A **materialized view** runs its query once and stores the result as a real table on disk. Reading it is as fast as reading a table — and you can index it — but the data is a snapshot from the last refresh, not live.

This suits expensive queries whose results can be slightly stale: dashboards, leaderboards, reporting rollups, search facets.

```sql
CREATE MATERIALIZED VIEW daily_revenue AS
SELECT date_trunc('day', paid_at) AS day,
       count(*)                   AS payments,
       sum(amount)                AS revenue
FROM payment
GROUP BY 1
WITH DATA;

CREATE UNIQUE INDEX daily_revenue_day ON daily_revenue (day);
```

`WITH DATA` (the default) fills it immediately. `WITH NO DATA` creates it empty and unreadable — selecting from it errors with "materialized view ... has not been populated" — until the first refresh, which is useful when you create it during a migration and fill it later.

### Refreshing

Nothing updates a materialized view automatically. You run:

```sql
REFRESH MATERIALIZED VIEW daily_revenue;
```

This re-runs the query and swaps in the new contents. It takes an `ACCESS EXCLUSIVE` lock on the materialized view for the whole refresh, so **every reader blocks** until it finishes. For a view that takes a minute to compute, that is a minute of stalled dashboard requests.

```sql
REFRESH MATERIALIZED VIEW CONCURRENTLY daily_revenue;
```

`CONCURRENTLY` computes the new result into a temporary table, compares it with the current contents, and applies only the differences with ordinary inserts, updates and deletes. Readers keep seeing the old data and are not blocked (it takes a weaker `EXCLUSIVE` lock that still prevents two refreshes running at once). It has requirements and costs:

- The materialized view must have at least one **`UNIQUE` index** that uses only plain column names (no expressions) and has no `WHERE` clause, so rows can be matched between old and new results.
- It cannot be used for the very first population (the view must already contain data).
- It is usually slower than a plain refresh and creates dead rows that [[c7-mvcc|VACUUM]] must clean up, so it is the right choice when readers must not wait, not by default.

### Scheduling and freshness

Refreshes are triggered externally: a cron job, the `pg_cron` extension, or the application after a batch import. There is no built-in incremental maintenance — every refresh recomputes the whole query. If you need results that are always current, the alternatives are a regular view (live but recomputed per query), a summary table maintained by triggers or application code (current but more complex), or an external analytics store.

| | View | Materialized view | Trigger-maintained summary table |
|---|---|---|---|
| Stores data | No | Yes | Yes |
| Freshness | Always current | As of last refresh | Current |
| Read cost | Full query each time | Table read | Table read |
| Write cost | None | Refresh cost, periodically | Extra work on every write |
| Indexable | Uses base-table indexes | Yes, its own indexes | Yes |

## SQL Functions {#c7-sql-functions}

A **function** is a named, parameterised piece of logic stored in the database that returns a value (or a set of rows) and can be used anywhere an expression is allowed. The simplest kind is a **SQL function**, whose body is one or more SQL statements; its result is the result of the last statement.

```sql
CREATE FUNCTION account_balance(p_account_id bigint)
RETURNS numeric
LANGUAGE sql
STABLE
AS $$
    SELECT balance FROM account WHERE id = p_account_id;
$$;

SELECT account_balance(1);
```

```output
 account_balance
-----------------
          110.00
(1 row)
```

The `$$ ... $$` is **dollar quoting**: everything between the markers is a string, so you do not have to escape single quotes inside the body. Parameters are referred to by name (or as `$1`, `$2`).

### Returning rows

A function can return a set of rows with `RETURNS SETOF some_type` or `RETURNS TABLE (...)`, and then be used in `FROM` like a table:

```sql
CREATE FUNCTION payments_since(p_since timestamptz)
RETURNS TABLE (account_email text, total numeric)
LANGUAGE sql
STABLE
AS $$
    SELECT a.email, sum(p.amount)
    FROM payment p JOIN account a ON a.id = p.account_id
    WHERE p.paid_at >= p_since
    GROUP BY a.email;
$$;

SELECT * FROM payments_since(now() - interval '7 days');
```

A function like this is a **parameterised view** — something plain views cannot be.

### Volatility: IMMUTABLE, STABLE, VOLATILE

Every function has a **volatility category** that promises the planner how its result can change. Getting it right affects both correctness and performance.

| Category | Promise | Examples | Planner may |
|---|---|---|---|
| `IMMUTABLE` | Same arguments always give the same result, forever; no database reads | `lower(text)`, arithmetic | Pre-compute at plan time; use in indexes and generated columns |
| `STABLE` | Same result for the same arguments within one statement; may read tables | `now()`, lookups like `account_balance` | Evaluate once per index scan; use in index conditions |
| `VOLATILE` (default) | May change on every call or have side effects | `random()`, anything that writes | Must call it for every row, every time |

Marking a function that reads a table as `IMMUTABLE` is a lie the planner will believe: it may cache the result in a plan or an index, and then return stale values after the table changes. Leaving a pure function as the default `VOLATILE` is safe but slow, because it blocks optimisations. Also consider `STRICT` (alias `RETURNS NULL ON NULL INPUT`): the function is not called at all if any argument is `NULL`, and the result is `NULL`.

### Inlining and the standard body

A simple SQL function — a single `SELECT`, not `SECURITY DEFINER`, not `STRICT` in ways that change semantics — can be **inlined**: the planner substitutes its body into the calling query, just like a view, so it can use indexes and push down conditions. PL/pgSQL functions are never inlined; to the planner they are black boxes with a default cost and row estimate.

PostgreSQL 14 added **SQL-standard function bodies**, written with `BEGIN ATOMIC ... END` or a bare `RETURN` instead of a quoted string:

```sql
CREATE FUNCTION add_tax(amount numeric) RETURNS numeric
LANGUAGE sql IMMUTABLE
RETURN amount * 1.20;
```

The body is parsed when the function is created, so a typo in a table name fails immediately instead of at first call, and PostgreSQL records dependencies on the tables it uses, just as it does for views.

## PL/pgSQL {#c7-plpgsql}

**PL/pgSQL** is PostgreSQL's built-in procedural language. It adds what plain SQL lacks: variables, `IF`, loops, exception handling, and the ability to run several statements with logic between them. Use it when a function needs control flow; prefer a plain SQL function when a single query will do, because SQL functions can be inlined and PL/pgSQL functions cannot.

### Structure

```sql
CREATE FUNCTION transfer(p_from bigint, p_to bigint, p_amount numeric)
RETURNS numeric                       -- returns the sender's new balance
LANGUAGE plpgsql
AS $$
DECLARE
    v_balance numeric;
BEGIN
    IF p_amount <= 0 THEN
        RAISE EXCEPTION 'amount must be positive, got %', p_amount
            USING ERRCODE = 'check_violation';
    END IF;

    UPDATE account SET balance = balance - p_amount
    WHERE id = p_from
    RETURNING balance INTO v_balance;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'account % does not exist', p_from;
    END IF;

    UPDATE account SET balance = balance + p_amount WHERE id = p_to;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'account % does not exist', p_to;
    END IF;

    RAISE NOTICE 'moved % from % to %', p_amount, p_from, p_to;
    RETURN v_balance;
END;
$$;

SELECT transfer(1, 3, 25);
SELECT transfer(1, 3, 500);
```

```output
NOTICE:  moved 25 from 1 to 3
 transfer
----------
    85.00
(1 row)

ERROR:  new row for relation "account" violates check constraint "account_balance_check"
DETAIL:  Failing row contains (1, ana@example.com, t, -415.00).
CONTEXT:  SQL statement "UPDATE account SET balance = balance - p_amount
    WHERE id = p_from
    RETURNING balance INTO v_balance"
PL/pgSQL function transfer(bigint,bigint,numeric) line 10 at SQL statement
```

Walk through it. `DECLARE` introduces variables. `BEGIN ... END` is the body (this is a *block*, not a transaction — the function runs inside the caller's transaction). `RETURNING ... INTO` puts a value from the modified row into a variable. `FOUND` is a special variable set by the last SQL statement: true if it affected or returned at least one row. `RAISE NOTICE` sends a message to the client; `RAISE EXCEPTION` aborts with an error, and `%` placeholders are filled from the arguments. The second call failed on the table's `CHECK` constraint — and because the whole call is one statement inside one transaction, neither balance changed. That all-or-nothing behaviour is a large part of why such logic is written in the database.

### Loops and query results

```sql
CREATE FUNCTION deactivate_empty_accounts() RETURNS integer
LANGUAGE plpgsql AS $$
DECLARE
    r record;
    n integer := 0;
BEGIN
    FOR r IN SELECT id, email FROM account WHERE balance = 0 AND active LOOP
        UPDATE account SET active = false WHERE id = r.id;
        RAISE NOTICE 'deactivated %', r.email;
        n := n + 1;
    END LOOP;
    RETURN n;
END;
$$;
```

This works, but it is a row-by-row loop doing what one `UPDATE ... WHERE balance = 0 AND active` would do far faster. Reach for loops when each row needs genuinely different handling (calling an external function, branching), not as a substitute for set-based SQL. Functions returning sets use `RETURN NEXT` or `RETURN QUERY SELECT ...`.

### Exception handling

A block can catch errors:

```sql
BEGIN
    INSERT INTO account (email) VALUES (p_email);
EXCEPTION
    WHEN unique_violation THEN
        RAISE NOTICE 'email % already exists', p_email;
END;
```

When an exception is caught, every change made inside that block is rolled back, but the outer transaction continues. PostgreSQL implements this with a **subtransaction** (an internal savepoint) every time a block with an `EXCEPTION` clause is entered, whether or not an error occurs. That makes such blocks noticeably more expensive than plain blocks; inside a loop over many rows they can become a bottleneck. For the case above, `INSERT ... ON CONFLICT DO NOTHING` is cheaper and clearer.

### Dynamic SQL

When a table or column name is only known at runtime, use `EXECUTE` with `format()`:

```sql
EXECUTE format('SELECT count(*) FROM %I WHERE created_at > $1', p_table)
INTO v_count
USING p_since;
```

`%I` quotes an identifier safely and `USING` passes values as parameters. Building SQL by concatenating raw strings invites SQL injection, exactly as in application code (see [[c7-sql-injection-defense]]).

> [!TIP] Errors at call time, not create time
> PL/pgSQL checks only syntax when you create the function; a misspelled table name in the body is reported the first time that line runs. Test every branch, or use the `plpgsql_check` extension, which performs deeper static checks.

## Functions vs Procedures {#c7-functions-vs-procedures}

PostgreSQL 11 introduced **procedures** alongside functions. They look similar — both are created with a body in SQL or PL/pgSQL and both take parameters — but they answer different needs. A **function** computes and returns a value and can be used inside a query. A **procedure** performs an action, is invoked on its own with `CALL`, and — the key difference — can **commit or roll back transactions** within its body.

| | Function | Procedure |
|---|---|---|
| Created with | `CREATE FUNCTION` | `CREATE PROCEDURE` |
| Invoked with | Inside any expression: `SELECT f(x)`, `WHERE`, `DEFAULT`, index | `CALL p(x)` only |
| Return value | Required (`RETURNS ...`, possibly `void`, a set, or a table) | None; results through `INOUT`/`OUT` parameters |
| Transaction control | Never; runs entirely inside the caller's transaction | `COMMIT` / `ROLLBACK` allowed (with conditions) |
| Volatility, `STRICT`, inlining | Yes | Not applicable |
| Use in triggers | Trigger functions are functions | No |

Why can't functions commit? A function is called *from within* a statement. If `SELECT f(id) FROM big_table` could commit after the hundredth row, the statement itself would be half-committed, which breaks the meaning of a statement as an atomic unit. A procedure is invoked by `CALL`, which is a statement on its own, so the procedure can safely end one transaction and start the next.

Before PostgreSQL 11, people wrote "stored procedures" as functions returning `void`, and much older code and many tutorials still do. That is fine when you do not need transaction control. The rule of thumb today:

- Need a value, or want to use it in a query? **Function.**
- A batch job or maintenance task that should commit in chunks? **Procedure.**
- A multi-step change that must be all-or-nothing? Either works — a function call is atomic as part of its statement, and a procedure that never commits is atomic as part of its transaction.

Other databases differ: in SQL Server and MySQL, "stored procedure" is the main routine type and they can return result sets directly. In PostgreSQL, if you want to return rows, use a set-returning function.

## Stored Procedures & CALL {#c7-stored-procedures}

A **stored procedure** in PostgreSQL is a routine created with `CREATE PROCEDURE` and run with `CALL`. Its distinctive power is transaction control, which makes it the natural home for long-running batch work.

### A batch job that commits in chunks

Suppose you must archive millions of old payments. Doing it in one `DELETE` produces one enormous transaction: it holds locks for a long time, keeps every deleted row version alive until commit, and if it fails at 99% everything rolls back. Processing in chunks and committing after each one avoids all three.

```sql
CREATE TABLE payment_archive (LIKE payment INCLUDING ALL);

CREATE PROCEDURE archive_payments(p_before timestamptz, p_batch int DEFAULT 10000)
LANGUAGE plpgsql
AS $$
DECLARE
    v_moved int;
BEGIN
    LOOP
        WITH moved AS (
            DELETE FROM payment
            WHERE id IN (SELECT id FROM payment
                         WHERE paid_at < p_before
                         ORDER BY id
                         LIMIT p_batch)
            RETURNING *
        )
        INSERT INTO payment_archive SELECT * FROM moved;

        GET DIAGNOSTICS v_moved = ROW_COUNT;
        EXIT WHEN v_moved = 0;

        COMMIT;   -- each chunk is durable; locks and snapshot are released
        RAISE NOTICE 'archived % rows', v_moved;
    END LOOP;
END;
$$;

CALL archive_payments(now() - interval '2 years');
```

`GET DIAGNOSTICS ... ROW_COUNT` reads how many rows the last statement processed. Each `COMMIT` ends the current transaction and PL/pgSQL automatically starts a new one, so if the job is interrupted, the chunks already committed stay archived and re-running the procedure continues where it left off. That restartability is the design goal.

### Rules for transaction control

Transaction control inside a procedure only works when the procedure is called in a context that lets it own the transaction:

- `CALL` must be executed at the top level, **not inside an explicit `BEGIN ... COMMIT` block** started by the client. Inside one, a `COMMIT` in the procedure fails with `invalid transaction termination`. This trips up applications whose framework wraps every call in a transaction — in Spring, a `CALL` made from a `@Transactional` method will fail if the procedure commits.
- A procedure called from another procedure via `CALL` can commit only if the whole chain is `CALL`s; a procedure called from a function or a `SELECT` cannot.
- `COMMIT` cannot be used inside a block that has an `EXCEPTION` clause.
- A procedure declared `SECURITY DEFINER` or with `SET` clauses cannot commit.

### Calling from an application

From JDBC, `CALL archive_payments(?)` can be executed with a plain `Statement` or `PreparedStatement` while the connection is in auto-commit mode, so the procedure controls its own transactions. Procedures with `INOUT`/`OUT` parameters return a single row containing those values, which JDBC exposes either as a result set or through `CallableStatement` output parameters. Long-running procedures should not run on a pooled connection that a web request is waiting on; a scheduled job is the usual caller.

## Routine Parameters IN/OUT {#c7-routine-parameters}

Functions and procedures (together called **routines**) take parameters with a **mode** that says which way data flows:

| Mode | Direction | Notes |
|---|---|---|
| `IN` (default) | Caller → routine | The normal input parameter |
| `OUT` | Routine → caller | Not passed in by function callers; becomes part of the result |
| `INOUT` | Both | Passed in, may be modified, returned |
| `VARIADIC` | Caller → routine | Last parameter only; accepts any number of arguments as an array |

### OUT parameters in functions

`OUT` parameters are a concise way to return several values. The function's result type becomes a record with one field per `OUT` parameter, and you leave out the `RETURNS` clause (or write `RETURNS record`).

```sql
CREATE FUNCTION account_stats(p_account_id bigint,
                              OUT payments bigint,
                              OUT total numeric,
                              OUT last_paid timestamptz)
LANGUAGE sql STABLE
AS $$
    SELECT count(*), coalesce(sum(amount), 0), max(paid_at)
    FROM payment WHERE account_id = p_account_id;
$$;

SELECT * FROM account_stats(1);
```

```output
 payments | total | last_paid
----------+-------+-----------
        0 |     0 |
(1 row)
```

(The account has no payments yet, so the counts are zero and `max` is `NULL`.) Notice the call passes only the `IN` argument. In PL/pgSQL, `OUT` parameters are variables you assign; a bare `RETURN;` returns their current values.

### OUT and INOUT in procedures

Procedures supported `INOUT` from PostgreSQL 11 and `OUT` from PostgreSQL 14. Unlike functions, **a `CALL` must supply an argument for every `OUT` parameter**; you pass `NULL` as a placeholder:

```sql
CREATE PROCEDURE open_account(p_email text, OUT p_id bigint)
LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO account (email) VALUES (p_email) RETURNING id INTO p_id;
END;
$$;

CALL open_account('eve@example.com', NULL);
```

```output
 p_id
------
    5
(1 row)
```

The output values come back as a single result row. (The id is 5 because rows 1–4 were inserted earlier in this lesson's examples; identity values are never reused.)

### Defaults and named notation

Parameters may have defaults (`p_batch int DEFAULT 10000`); any parameter after one with a default must also have a default. Callers can use **named notation** to skip or reorder arguments, which makes calls self-documenting:

```sql
CALL archive_payments(p_before => now() - interval '2 years', p_batch => 500);
SELECT transfer(p_amount => 10, p_from => 3, p_to => 1);
```

`VARIADIC` lets a routine accept a variable number of arguments of one type:

```sql
CREATE FUNCTION max_of(VARIADIC nums numeric[]) RETURNS numeric
LANGUAGE sql IMMUTABLE RETURN (SELECT max(n) FROM unnest(nums) AS n);

SELECT max_of(3, 9, 4);
```

```output
 max_of
--------
      9
(1 row)
```

### Overloading

PostgreSQL identifies a routine by its name *and* its `IN` argument types, so `f(int)` and `f(text)` are different functions. This allows overloading but also causes surprises: `CREATE OR REPLACE FUNCTION f(bigint)` after `f(int)` creates a second function instead of replacing the first, and calls with an untyped literal may become ambiguous. When changing a signature, drop the old version explicitly in the same migration.

## Row & Statement Triggers {#c7-triggers}

A **trigger** tells PostgreSQL to run a function automatically when a specified event happens on a table: `INSERT`, `UPDATE`, `DELETE` or `TRUNCATE`. Triggers enforce rules and record history that must apply no matter which client changed the data.

Creating one takes two steps: a **trigger function**, which is a function with no arguments returning type `trigger`, and the **trigger** itself, which attaches that function to a table and event.

### A row-level audit trigger

```sql
CREATE TABLE account_audit (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    account_id  bigint NOT NULL,
    op          text   NOT NULL,
    old_balance numeric(12,2),
    new_balance numeric(12,2),
    changed_by  text   NOT NULL DEFAULT current_user,
    changed_at  timestamptz NOT NULL DEFAULT now()
);

CREATE FUNCTION audit_balance() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'UPDATE' AND NEW.balance IS NOT DISTINCT FROM OLD.balance THEN
        RETURN NULL;              -- AFTER trigger: return value is ignored anyway
    END IF;
    INSERT INTO account_audit (account_id, op, old_balance, new_balance)
    VALUES (coalesce(NEW.id, OLD.id), TG_OP, OLD.balance, NEW.balance);
    RETURN NULL;
END;
$$;

CREATE TRIGGER account_balance_audit
AFTER INSERT OR UPDATE OR DELETE ON account
FOR EACH ROW
EXECUTE FUNCTION audit_balance();

UPDATE account SET balance = balance + 5 WHERE active;
SELECT account_id, op, old_balance, new_balance FROM account_audit ORDER BY id;
```

```output
UPDATE 4
 account_id |   op   | old_balance | new_balance
------------+--------+-------------+-------------
          1 | UPDATE |       85.00 |       90.00
          3 | UPDATE |       25.00 |       30.00
          4 | UPDATE |        0.00 |        5.00
          5 | UPDATE |        0.00 |        5.00
(4 rows)
```

(The order of rows within one `UPDATE` follows the physical scan order and is not guaranteed.) Inside a trigger function, PL/pgSQL provides special variables: **`NEW`** (the new row, for `INSERT`/`UPDATE`), **`OLD`** (the old row, for `UPDATE`/`DELETE`), **`TG_OP`** (`'INSERT'`, `'UPDATE'`, `'DELETE'` or `'TRUNCATE'`), `TG_TABLE_NAME`, `TG_WHEN` and others. In PostgreSQL 11+, `NEW` is `NULL` in a `DELETE` trigger and `OLD` is `NULL` in an `INSERT` trigger. `EXECUTE FUNCTION` is the PostgreSQL 11+ spelling; older code writes `EXECUTE PROCEDURE`, which still works but calls a function either way.

### Row-level versus statement-level

`FOR EACH ROW` fires once per affected row. `FOR EACH STATEMENT` (the default if you write neither) fires once per statement, even if it affects zero rows — an `UPDATE ... WHERE false` still fires statement triggers.

| | Row-level | Statement-level |
|---|---|---|
| Fires | Once per affected row | Once per statement |
| Sees `NEW`/`OLD` | Yes | No (both `NULL`) |
| Cost for a 1M-row update | 1M function calls | 1 call |
| Typical use | Validation, defaults, per-row audit | Logging that a bulk operation ran, refreshing summaries |
| `TRUNCATE` | Not allowed | Allowed |

Statement-level `AFTER` triggers can still see the changed rows, efficiently, through **transition tables** (PostgreSQL 10+):

```sql
CREATE FUNCTION audit_balance_bulk() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO account_audit (account_id, op, old_balance, new_balance)
    SELECT n.id, 'UPDATE', o.balance, n.balance
    FROM new_rows n JOIN old_rows o ON o.id = n.id
    WHERE n.balance IS DISTINCT FROM o.balance;
    RETURN NULL;
END;
$$;

CREATE TRIGGER account_balance_audit_bulk
AFTER UPDATE ON account
REFERENCING OLD TABLE AS old_rows NEW TABLE AS new_rows
FOR EACH STATEMENT
EXECUTE FUNCTION audit_balance_bulk();
```

One set-based `INSERT` per statement replaces a million single-row inserts, which is far cheaper for bulk updates. (In a real schema you would keep only one of these two audit triggers.)

### Conditions and ordering

A `WHEN` clause makes PostgreSQL skip the function call entirely when the condition is false, which is cheaper than testing inside the function:

```sql
CREATE TRIGGER balance_changed
AFTER UPDATE OF balance ON account
FOR EACH ROW
WHEN (OLD.balance IS DISTINCT FROM NEW.balance)
EXECUTE FUNCTION audit_balance();
```

`UPDATE OF balance` fires only when `balance` appears in the `UPDATE`'s `SET` list. When several triggers exist for the same event and timing, they fire in **alphabetical order of trigger name** — a fact worth encoding in names (`10_validate`, `20_audit`) if order matters.

## BEFORE, AFTER & INSTEAD OF {#c7-trigger-timing}

A trigger's **timing** decides when its function runs relative to the actual change, and therefore what it is allowed to do.

```mermaid title="Order of work for one row of an INSERT or UPDATE"
flowchart TD
    S["Statement starts"] --> BS["BEFORE STATEMENT triggers"]
    BS --> BR["BEFORE ROW triggers (can modify or skip the row)"]
    BR --> C["Constraints checked, row written"]
    C --> AR["AFTER ROW triggers queued"]
    AR --> N{"More rows?"}
    N -- "Yes" --> BR
    N -- "No" --> AFR["Queued AFTER ROW triggers fire"]
    AFR --> AS["AFTER STATEMENT triggers"]
```

### BEFORE triggers: change or veto the row

A `BEFORE ROW` trigger runs before the row is written, so it can **modify** `NEW` or **cancel** the operation for that row. What it returns matters:

- Return `NEW` (possibly modified) to proceed with that row.
- Return `NULL` to silently skip this row; no error, and later triggers for it do not fire.
- Raise an exception to abort the whole statement.

```sql
CREATE FUNCTION normalise_email() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    NEW.email := lower(trim(NEW.email));
    IF NEW.email NOT LIKE '%@%' THEN
        RAISE EXCEPTION 'invalid email: %', NEW.email;
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER account_normalise_email
BEFORE INSERT OR UPDATE OF email ON account
FOR EACH ROW
EXECUTE FUNCTION normalise_email();

INSERT INTO account (email) VALUES ('  Fay@Example.COM ') RETURNING email;
```

```output
      email
-----------------
 fay@example.com
(1 row)
```

`BEFORE` triggers are the place for derived values and normalisation, because changing the row there costs nothing extra. Changing a row in an `AFTER` trigger would require another `UPDATE` — a second row version and possibly a recursive trigger call. Note that a `BEFORE` trigger runs before constraints are checked, so it sees data that may still fail a `CHECK` or `UNIQUE` later. For a pure same-row computation, a generated column (see [[c7-postgresql-types]]) is simpler than a trigger.

### AFTER triggers: react to the final row

An `AFTER ROW` trigger runs after the row has been written and constraints checked, so it sees the final values — including defaults, generated columns and changes made by `BEFORE` triggers. Its return value is ignored. Use it for side effects that should happen only for rows that really changed: audit records, maintaining summary tables, queueing notifications (for example with `pg_notify` or an outbox table). By default, after-row triggers fire at the end of the statement, not immediately after each row. **Constraint triggers** (`CREATE CONSTRAINT TRIGGER ... DEFERRABLE INITIALLY DEFERRED`) can be deferred further, to commit time, which is useful for checks that span several statements in a transaction.

Either way, an `AFTER` trigger still runs inside the same transaction. If the transaction later rolls back, the audit row it wrote rolls back too, and anything it did outside the database (an HTTP call from an untrusted language extension, say) cannot be undone. That is why notifications are best written to an outbox table in the same transaction and delivered by a separate worker.

### INSTEAD OF triggers: make complex views writable

`INSTEAD OF` triggers exist only on **views** and only `FOR EACH ROW`. They replace the attempted change with whatever the function does, which is how you make a non-updatable view (one with joins, say) accept writes.

```sql
CREATE VIEW account_with_last_payment AS
SELECT a.id, a.email, max(p.paid_at) AS last_paid
FROM account a LEFT JOIN payment p ON p.account_id = a.id
GROUP BY a.id, a.email;

CREATE FUNCTION account_view_update() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    UPDATE account SET email = NEW.email WHERE id = OLD.id;
    RETURN NEW;   -- non-NULL tells PostgreSQL the row was handled (counts in UPDATE n)
END;
$$;

CREATE TRIGGER account_view_update
INSTEAD OF UPDATE ON account_with_last_payment
FOR EACH ROW
EXECUTE FUNCTION account_view_update();

UPDATE account_with_last_payment SET email = 'ana@new.example' WHERE id = 1;
```

```output
UPDATE 1
```

The view itself is untouched, of course — it has no storage. The trigger decided that updating `email` through the view means updating `account`, and that `last_paid` cannot be changed (it ignores it).

| Timing | Allowed on | Levels | Can modify the row | Return value |
|---|---|---|---|---|
| `BEFORE` | Tables (and foreign tables) | Row, statement | Yes (row level) | Row: `NEW`, modified `NEW`, or `NULL` to skip |
| `AFTER` | Tables (and foreign tables) | Row, statement | No | Ignored |
| `INSTEAD OF` | Views | Row only | Performs the change itself | `NULL` means "nothing done" |

## Trigger Trade-offs & Hidden Side Effects {#c7-trigger-tradeoffs}

Triggers are the most powerful and the most dangerous tool in this lesson. Their defining property — they run automatically, without the caller asking — is both what makes them reliable and what makes them surprising.

### What triggers are good at

- **Guarantees that must hold for every client.** An audit trail that no script, migration or manual `psql` session can bypass by accident. Application-level auditing only sees changes that go through the application.
- **Keeping denormalised data consistent inside the transaction.** A `balance` column updated whenever a ledger entry is inserted stays correct even under concurrency, because the trigger runs in the same transaction as the insert.
- **Adapting legacy interfaces.** `INSTEAD OF` triggers let an old view keep working after the tables underneath are restructured.

### The hidden costs

**Invisibility.** A developer reading `paymentRepository.save(p)` sees one insert. They do not see that the insert also updates `account.balance`, writes an audit row and refreshes a summary table. When something behaves unexpectedly, triggers are often the last place people look. Mitigate this by keeping triggers few, naming them descriptively, and documenting them next to the schema (listing them is easy: `\d account` in `psql`, or querying `pg_trigger`).

**Performance.** A row-level trigger runs a function call per row. A bulk `UPDATE` of a million rows becomes a million PL/pgSQL calls and, for an audit trigger, a million extra inserts — often several times slower than the bare statement. Statement-level triggers with transition tables and `WHEN` clauses reduce the cost. `COPY` fires triggers too, which surprises people loading data.

**Locking and contention.** A trigger that updates a shared row — a global counter, a per-account summary — makes every insert take a row lock on that summary row. Concurrent transactions then queue behind each other, and a popular account becomes a hot spot. Under concurrency, two triggers updating rows in different orders can deadlock.

**Cascades and recursion.** A trigger's statement can fire other triggers, including itself: an `AFTER UPDATE` trigger that updates the same table recurses. PostgreSQL does not stop recursion for you (the depth is limited only by stack size); guard with `WHEN` conditions or `pg_trigger_depth()`. Chains of triggers across tables become hard to reason about quickly.

**Operational surprises.** Triggers do not fire on `TRUNCATE` unless you define a `TRUNCATE` trigger. Logical replication subscribers do not fire ordinary triggers by default (they run with `session_replication_role = replica`; you must mark a trigger `ENABLE ALWAYS` or `ENABLE REPLICA` for that). Tools that disable triggers for bulk loads (`ALTER TABLE ... DISABLE TRIGGER ALL`, or `pg_restore --disable-triggers`) also skip your invariants. Migrations become harder because changing a table may require changing its trigger functions in step.

**Testing and versioning.** Trigger functions live in the database. They need to be in your migration files (Flyway, Liquibase — see [[c7-schema-migrations]]), and tests must run against a real PostgreSQL (for example with Testcontainers) to exercise them; an in-memory database will not.

### Choosing where logic lives

| Logic | Good home | Why |
|---|---|---|
| Same-row derived value | Generated column | Declarative, no trigger needed |
| Simple validity rule | `CHECK`, `UNIQUE`, FK, exclusion constraint | Enforced by the engine, visible in the schema |
| Audit trail that must catch every change | Trigger | Cannot be bypassed by clients |
| Business workflow (send email, call payment API) | Application | Needs external systems, retries, observability |
| Expensive report | Materialized view or summary table | Read performance |
| Reusable query | View or SQL function | One definition, no hidden side effects |
| Chunked batch maintenance | Procedure | Transaction control |

A good rule of thumb: put **data integrity** in the database (constraints first, triggers when constraints cannot express the rule) and **business behaviour** in the application. If a trigger would need to know about anything outside the database, it does not belong in a trigger.

> [!WARNING] Prefer constraints over trigger-based checks
> A trigger that checks "no overlapping bookings" by running a `SELECT` has the same race as application code: two concurrent transactions each see no conflict. Declarative constraints (`UNIQUE`, exclusion constraints) are checked with proper locking inside the index. Use triggers for checks only when no constraint can express the rule, and then consider `SERIALIZABLE` isolation or explicit locks.

## How it works internally

**Views** are stored in the catalog as a parsed query tree, implemented through PostgreSQL's rule system as an `ON SELECT DO INSTEAD` rule. During query processing the **rewriter** stage — between parsing and planning — replaces each view reference with that tree. Auto-updatable views are handled in the same stage: an `UPDATE` on the view is rewritten into an `UPDATE` on the base table with the view's conditions added.

**Materialized views** are ordinary heap relations with a stored query. A plain refresh builds a new heap file and swaps it in (hence the exclusive lock); a concurrent refresh computes a diff and applies it with DML.

**Functions and procedures** live in `pg_proc` with their language, volatility and body. A SQL function may be inlined by the planner. PL/pgSQL is compiled on first call in each session into an internal tree that is cached; each SQL statement inside it is prepared and its plan cached, which is fast but means a function's plans may be generic rather than tuned to specific parameter values.

**Triggers** live in `pg_trigger`. During execution, the executor calls `BEFORE ROW` triggers just before writing each row, and records an event in the **after-trigger queue** for each row that needs an `AFTER ROW` trigger. The queue is processed at the end of the statement (or at commit for deferred constraint triggers). Transition tables are captured in a tuplestore while the statement runs. Everything happens in the caller's backend process and transaction, using the caller's snapshot rules from [[c7-mvcc]].

```mermaid title="Where each tool acts as a query runs"
sequenceDiagram
    participant C as Client
    participant R as Rewriter
    participant P as Planner
    participant E as Executor
    participant T as Trigger function
    C->>R: UPDATE view_or_table ...
    R->>P: View expanded into base-table query
    P->>E: Plan (SQL functions may be inlined)
    E->>T: BEFORE ROW (may change NEW)
    E->>E: Write row, check constraints
    E->>T: AFTER ROW / STATEMENT (end of statement)
    E-->>C: UPDATE n
```

## Worked example: a ledger with a maintained balance

A wallet service records every credit and debit in a ledger and must keep `account.balance` equal to the sum of the ledger, with no way for any client to let them drift.

```sql
CREATE TABLE ledger (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    account_id bigint NOT NULL REFERENCES account(id),
    delta      numeric(12,2) NOT NULL CHECK (delta <> 0),
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE FUNCTION apply_ledger() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    UPDATE account SET balance = balance + NEW.delta WHERE id = NEW.account_id;
    RETURN NULL;
END;
$$;

CREATE TRIGGER ledger_apply
AFTER INSERT ON ledger
FOR EACH ROW EXECUTE FUNCTION apply_ledger();

CREATE FUNCTION forbid_ledger_change() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'ledger is append-only';
END;
$$;

CREATE TRIGGER ledger_append_only
BEFORE UPDATE OR DELETE ON ledger
FOR EACH ROW EXECUTE FUNCTION forbid_ledger_change();

-- Starting balance of account 3 is 30.00 after the earlier examples.
INSERT INTO ledger (account_id, delta) VALUES (3, 50), (3, -20);
SELECT balance FROM account WHERE id = 3;

INSERT INTO ledger (account_id, delta) VALUES (3, -1000);
DELETE FROM ledger WHERE account_id = 3;
```

```output
INSERT 0 2
 balance
---------
   60.00
(1 row)

ERROR:  new row for relation "account" violates check constraint "account_balance_check"
DETAIL:  Failing row contains (3, chen@example.com, t, -940.00).
CONTEXT:  SQL statement "UPDATE account SET balance = balance + NEW.delta WHERE id = NEW.account_id"
PL/pgSQL function apply_ledger() line 3 at SQL statement
ERROR:  ledger is append-only
CONTEXT:  PL/pgSQL function forbid_ledger_change() line 3 at RAISE
```

Step by step: the two-row insert queued two `AFTER ROW` events; at the end of the statement each ran `apply_ledger`, moving the balance from 30.00 to 80.00 and then to 60.00. (The `account_balance_audit` trigger from earlier also fired for those updates and wrote audit rows — a small demonstration of how triggers cascade.) The overdraft insert wrote its ledger row, but the trigger's update violated the `CHECK` on `account.balance`, so the whole statement failed and the ledger row vanished with it: the ledger and balance can never disagree. The delete was vetoed by the `BEFORE` trigger.

Concurrency note: two transactions inserting ledger rows for the same account serialise on the account row lock taken by the trigger's `UPDATE`. That is correct — it is what prevents lost updates to the balance — but it also means one very busy account is a contention point. Systems with that problem shard the balance or compute it periodically instead.

## In real systems

- **Reporting.** Dashboards read from materialized views refreshed every few minutes by `pg_cron` or a scheduler, with `CONCURRENTLY` so readers never block.
- **API stability.** Teams expose views (or a dedicated schema of views) to analytics tools and other services, so internal tables can change without breaking consumers. Tools such as PostgREST build an HTTP API directly on views and functions.
- **Auditing and compliance.** Generic audit triggers write `to_jsonb(OLD)` and `to_jsonb(NEW)` into a history table for every change on sensitive tables.
- **Batch maintenance.** Archival and backfills run as procedures that commit in chunks, called from a scheduled job rather than a web request.
- **Spring applications.** Repositories can call functions with native queries (`SELECT * FROM payments_since(:since)`) and map results to DTOs; JPA's `@Procedure` and `StoredProcedureQuery` call routines, though with PostgreSQL many teams prefer functions in native queries. Any logic in triggers must be tested with a real PostgreSQL, and teams typically document it in the migration that creates it.

## Trade-offs and alternatives

Putting logic in the database **gains** consistency for every client, atomicity with the data change, fewer network round trips (one function call instead of many statements), and access control at the data layer. It **costs** visibility (logic hidden from application developers), portability (PL/pgSQL does not run on other databases), tooling (debuggers, profilers and test frameworks are weaker than in Java), and scaling (the database is the hardest tier to scale out, so CPU-heavy logic there competes with queries).

A useful division of labour: **constraints and views** almost always pay for themselves; **SQL functions** are good for reusable queries; **PL/pgSQL functions and procedures** are best for data-intensive, multi-statement operations and batch jobs; **triggers** are for invariants and audit trails that must hold no matter who writes.

## Common mistakes

- **Expecting a view to store data or to be faster.** A plain view re-runs its query each time. If it is slow, the underlying query is slow; consider indexes or a materialized view.
- **Forgetting `WITH CHECK OPTION` on views used for access control.** Without it, users can update rows out of their own view.
- **Plain `REFRESH` on a busy materialized view.** It blocks every reader for the duration. Use `CONCURRENTLY` with a unique index.
- **Wrong volatility.** Marking a table-reading function `IMMUTABLE` gives stale results from cached plans or indexes; leaving pure functions `VOLATILE` blocks optimisations.
- **Row-by-row loops in PL/pgSQL.** A `FOR ... LOOP` with an `UPDATE` per row is usually many times slower than one set-based statement.
- **`EXCEPTION` blocks in tight loops.** Each entry creates a subtransaction; prefer `ON CONFLICT` or checking first.
- **Calling a committing procedure inside a transaction.** Fails with `invalid transaction termination`; call it in auto-commit mode.
- **Modifying the row in an `AFTER` trigger.** Too late — the row is written. Modify `NEW` in a `BEFORE` trigger, or use a generated column.
- **Returning `NULL` from a `BEFORE ROW` trigger by accident.** The row is silently skipped and `INSERT 0 0` is reported; always `RETURN NEW` unless skipping is intended.
- **Triggers that call external services.** The call cannot be rolled back with the transaction and slows every write; use an outbox table instead.

## Interview perspective

**"What's the difference between a view and a materialized view?"** A view is a stored query expanded at query time — always current, no storage. A materialized view stores the result — fast, indexable, stale until refreshed. Follow-up: how to refresh without blocking reads (`CONCURRENTLY` plus a unique index, and its cost).

**"Function or procedure in PostgreSQL?"** Functions return values, are usable in queries and cannot control transactions; procedures are invoked with `CALL`, return through `OUT`/`INOUT` parameters, and can `COMMIT`/`ROLLBACK` — the reason to choose them for chunked batch jobs. Mention that procedures arrived in PostgreSQL 11.

**"Would you put business logic in triggers?"** A strong answer is balanced: triggers for invariants and audit that must hold for all writers, with constraints preferred where possible; application code for workflows, external calls and anything needing observability. Name the costs: hidden behaviour, per-row overhead, lock contention, recursion, replication and bulk-load bypasses.

**"BEFORE vs AFTER trigger?"** `BEFORE` can change or skip the row and runs before constraints; `AFTER` sees the final row and is for side effects; `INSTEAD OF` is for views.

## Practice

1. Create a view `overdue_invoice` over an `invoice` table that shows unpaid invoices past their due date. Make it updatable with `WITH CHECK OPTION` and explain what happens when a user tries to mark an invoice as paid through it — and how you would let them do so.
2. Build a materialized view of revenue per product per month with a unique index, and write the `REFRESH` command a scheduled job should run every ten minutes. What happens to readers during the refresh?
3. Write a PL/pgSQL function `reserve_stock(p_product bigint, p_qty int)` that decrements stock only if enough is available and raises a meaningful error otherwise. Then rewrite it as a single SQL statement and compare.
4. Write a procedure that backfills a new column on a large table in batches of 5,000 rows, committing after each batch. Explain why it must not be called from a `@Transactional` Spring method.
5. Design an audit mechanism for an `employee` table that records the old and new row as JSONB. Implement it once with a row-level trigger and once with a statement-level trigger using transition tables, and describe when each is faster.

```quiz
Q: When is the view `CREATE VIEW v AS SELECT id, email FROM account WHERE active` automatically updatable?
- [x] Always, because it selects plain columns from one table without grouping, DISTINCT or LIMIT
- [ ] Never; views are read-only unless you add an INSTEAD OF trigger
- [ ] Only if it is created WITH CHECK OPTION
- [ ] Only for DELETE, not for UPDATE or INSERT
> Since PostgreSQL 9.3, a view over a single table with no aggregation, DISTINCT, set operations, LIMIT/OFFSET or window functions is automatically updatable for INSERT, UPDATE and DELETE. CHECK OPTION does not make a view updatable; it restricts updates so rows stay visible. INSTEAD OF triggers are only needed for views that break those rules, such as joins with GROUP BY.
```

```quiz
Q: Why does `REFRESH MATERIALIZED VIEW CONCURRENTLY` require a unique index?
- [ ] To make the refresh faster than a normal refresh
- [x] To match rows between the old and new results so only the differences are applied
- [ ] Because materialized views cannot have duplicate rows
- [ ] So that the view can be refreshed for the first time
> A concurrent refresh computes the new result separately and then applies inserts, updates and deletes to the existing contents, which needs a reliable key to pair old and new rows. That diff is usually slower than a plain refresh, not faster; its benefit is that readers are not blocked. It also cannot be used for the first population.
```

```quiz
Q: A procedure that runs COMMIT inside a loop works from psql but fails from a Spring `@Transactional` service with "invalid transaction termination". Why?
- [ ] Procedures cannot contain loops
- [ ] JDBC does not support CALL
- [x] The CALL runs inside an explicit transaction opened by Spring, and a procedure can only commit when CALL is executed outside a transaction block
- [ ] COMMIT is only allowed in functions, not procedures
> Transaction control inside a procedure requires that the procedure own the transaction, which means CALL must be issued at the top level, as psql does in auto-commit mode. Spring's @Transactional wraps the call in BEGIN ... COMMIT, so the inner COMMIT is rejected. Functions can never commit; procedures can, with these conditions.
```

```quiz
Q: A BEFORE ROW trigger on INSERT accidentally ends with `RETURN NULL;`. What happens when a client inserts a row?
- [ ] The insert fails with an error
- [ ] The row is inserted with all columns set to NULL
- [x] The row is silently skipped and the client sees INSERT 0 0
- [ ] Nothing changes, because return values of triggers are ignored
> Returning NULL from a BEFORE ROW trigger tells PostgreSQL to skip the operation for that row, with no error. Return values are ignored only for AFTER triggers and statement-level triggers. To proceed with the row, a BEFORE ROW trigger must return NEW (possibly modified).
```

```quiz
Q: Which task is the best fit for a trigger rather than application code?
- [ ] Sending a welcome email when a user signs up
- [x] Writing an audit row for every change to a salaries table, whichever client made it
- [ ] Calling a payment provider when an order is inserted
- [ ] Computing a line total from quantity and unit price in the same row
> An audit trail must catch changes from every client, including scripts and manual sessions, and it should commit or roll back with the change, which is exactly what a trigger gives. External calls such as email or payments cannot be rolled back with the transaction and belong in the application (often through an outbox). A same-row computation is better as a generated column.
```

## Quick revision {#quick-revision}

- **View**: stored `SELECT`, no data; rewriter substitutes it, planner flattens simple views (no runtime cost). `CREATE OR REPLACE` may only append columns; `SELECT *` frozen at creation. `security_invoker` (PG 15), `security_barrier`.
- **Auto-updatable** (PG 9.3+): one base relation, no `DISTINCT`/`GROUP BY`/`HAVING`/`LIMIT`/`OFFSET`/set ops/aggregates/window functions; computed columns read-only. View's `WHERE` is added to updates.
- **`WITH CHECK OPTION`**: inserted/updated rows must stay visible; `CASCADED` (default) checks underlying views too, `LOCAL` only this one.
- **Materialized view**: stored result, indexable, stale until `REFRESH`. Plain refresh blocks readers (`ACCESS EXCLUSIVE`); `CONCURRENTLY` needs a plain-column unique index without `WHERE`, not for first population, slower, creates dead rows. No automatic or incremental refresh.
- **SQL function**: result of last statement; `RETURNS TABLE`/`SETOF` for rows; volatility `IMMUTABLE`/`STABLE`/`VOLATILE` (default); `STRICT`; simple ones inlined; `BEGIN ATOMIC`/`RETURN` bodies (PG 14) parsed at creation.
- **PL/pgSQL**: `DECLARE`, `BEGIN ... END` (block, not transaction), `IF`, `FOR ... LOOP`, `RETURNING INTO`, `FOUND`, `GET DIAGNOSTICS`, `RAISE NOTICE/EXCEPTION`, `RETURN QUERY`; `EXCEPTION` blocks = subtransaction; `EXECUTE format('%I', ...) USING`; errors in body found at run time; never inlined.
- **Function vs procedure**: function returns value, usable in queries, no transaction control; procedure (PG 11+) via `CALL`, no return value, `INOUT` (11) / `OUT` (14) params, can `COMMIT`/`ROLLBACK` only if `CALL` is outside an explicit transaction block, not in `EXCEPTION` blocks, not `SECURITY DEFINER`.
- **Parameters**: `IN` default, `OUT` (function callers omit; `CALL` passes `NULL`), `INOUT`, `VARIADIC`; `DEFAULT`; named notation `=>`; overloading by `IN` types.
- **Triggers**: function `RETURNS trigger` + `CREATE TRIGGER ... EXECUTE FUNCTION`; `NEW`, `OLD`, `TG_OP`; row vs statement (statement fires even for 0 rows); transition tables (PG 10) on `AFTER` statement triggers; `WHEN`; `UPDATE OF col`; same-event triggers fire alphabetically.
- **Timing**: `BEFORE` row can modify `NEW` or return `NULL` to skip, runs before constraints; `AFTER` sees final row, return ignored, queued to end of statement; `INSTEAD OF` only on views, row-level only.
- **Trade-offs**: triggers are invisible, per-row costly, can contend on locks, recurse, are skipped by replication defaults and disabled-trigger bulk loads; prefer constraints and generated columns; no external calls in triggers.

## Key takeaways {#key-takeaways}

- A view is a named query expanded at query time; a materialized view is a stored result that you must refresh, preferably `CONCURRENTLY` on busy systems.
- Simple views are automatically updatable, and `WITH CHECK OPTION` keeps writes inside what the view can see.
- Use SQL functions for reusable queries (they can be inlined), PL/pgSQL when you need control flow, and always declare honest volatility.
- Procedures exist for transaction control: use them for chunked batch jobs, and call them outside an explicit transaction.
- `BEFORE` triggers shape or veto rows, `AFTER` triggers react to final rows, `INSTEAD OF` triggers make complex views writable.
- Triggers guarantee invariants for every client but hide behaviour and add cost; prefer constraints and generated columns, and keep external side effects in the application.
