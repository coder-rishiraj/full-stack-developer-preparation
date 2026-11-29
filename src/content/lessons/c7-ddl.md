---
summary: Learn the PostgreSQL statements that create and change the containers your data lives in — databases, schemas, tables, columns and indexes — and what each one really does to locks, disk and running transactions. This is the knowledge that separates a migration that runs in milliseconds from one that takes production down.
difficulty: intermediate
minutes: 70
objectives:
  - Explain how a PostgreSQL cluster, database, schema and table nest inside each other and create each with the right options
  - Write CREATE TABLE and ALTER TABLE statements, and predict which changes rewrite the table and which are metadata-only
  - Compare DROP, TRUNCATE and DELETE by locking, triggers, MVCC visibility and speed, and choose the right one
  - Use temporary, unlogged and CREATE TABLE AS tables, and bulk-load data with COPY
  - Design migrations that use PostgreSQL's transactional DDL safely, including lock timeouts and the statements that cannot run in a transaction
---

## Introduction

Every SQL statement you write to read or change rows assumes that somewhere there is a table with the right columns, inside a schema, inside a database. Something has to create those containers, and something has to change them when the application changes: a new `phone` column, a wider `status` type, an index for a slow query, a table that is no longer needed. The statements that do this are called **DDL**, the **Data Definition Language** part of SQL. (Statements that work on rows — `SELECT`, `INSERT`, `UPDATE`, `DELETE` — are DML; the split is introduced in [[c7-sql-sub-languages]].)

DDL looks simple. `ALTER TABLE users ADD COLUMN phone text;` is one line. But a DDL statement changes something every running query depends on, so the database has to protect it with strong locks, and some changes force PostgreSQL to rewrite every row of the table. On a ten-row development table nobody notices. On a 200-million-row production table the same line can block all traffic for minutes. Knowing *what each statement does underneath* — whether it is a quick catalog update or a full rewrite, what it locks, whether it can be rolled back — is what lets you change a live schema with confidence.

This lesson teaches PostgreSQL 16's DDL from the outside in: databases, then schemas, then tables and their columns, then indexes, renames, special table kinds, bulk loading with `COPY`, and finally the feature that makes PostgreSQL unusually pleasant for schema changes — **transactional DDL**. Constraints (primary keys, foreign keys, `CHECK`) get their own lesson, [[c7-constraints]]; here they appear only where a table needs them.

## Before you start

- **SQL syntax and data types** — what `text`, `integer`, `numeric` and `timestamptz` are, and how statements are written. See [[c7-sql-syntax-types]].
- **psql** — how to connect to a database and run statements. See [[c7-psql]].
- **Transactions** — what `BEGIN`, `COMMIT` and `ROLLBACK` do. See [[c7-transactions]]. The last section of this lesson builds directly on it.
- **A rough idea of MVCC** helps for the `TRUNCATE` discussion: PostgreSQL keeps old row versions so that readers see a consistent snapshot. See [[c7-mvcc]].

> [!NOTE] Outputs in this lesson
> The output blocks show the **command tag** psql prints after each statement (`CREATE TABLE`, `ALTER TABLE`, `COPY 3`, …), as documented for PostgreSQL 16. The statements were not run against a live server while writing this lesson, so try them in your own database.

## The intuition

Picture a filing system. A **cluster** is the building: one running PostgreSQL server process with its data directory. Inside it are several **databases**, which are like separate locked offices — someone working in one office cannot pull a folder from another. Inside each office are **schemas**, which are filing cabinets with labels such as `public`, `billing` or `audit`. Inside each cabinet are **tables**, the folders that actually hold rows, and next to them **indexes**, which are the tabbed dividers that let you find a page quickly.

DDL is the set of instructions for building offices, buying cabinets, creating folders and re-labelling them. The analogy also shows the cost structure: putting a new label on a folder is instant, but changing the *format* of every page in a folder means rewriting every page. Most of this lesson is about telling those two kinds of change apart.

The analogy breaks in one place: PostgreSQL lets many people read and write the same folder at once, so even relabelling must briefly stop everyone else from touching it. That is why locks appear in nearly every section.

```mermaid title="How PostgreSQL objects nest"
flowchart TD
  C["Cluster (one server, one data directory)"] --> D1["Database: shop"]
  C --> D2["Database: analytics"]
  D1 --> S1["Schema: public"]
  D1 --> S2["Schema: billing"]
  S2 --> T1["Table: billing.invoices"]
  S2 --> I1["Index: invoices_customer_idx"]
  S1 --> T2["Table: public.users"]
```

## CREATE & DROP DATABASE {#c7-create-drop-database}

A **database** in PostgreSQL is the outermost container you normally create yourself. A single server (a cluster, see [[c7-installation-cluster]]) can hold many databases, and they are strongly isolated: a connection is made *to one database*, and an ordinary query cannot join a table in `shop` with a table in `analytics`. Roles (users) and tablespaces, by contrast, are shared across the whole cluster.

That isolation decides when you want a separate database. Separate applications, or separate environments on one development server (`shop_dev`, `shop_test`), usually get separate databases, because nothing should ever query across them and dropping one cannot hurt the others. Parts of *one* application that need to reference each other — orders and invoices, say — belong in one database, separated by schemas if you want namespaces, because foreign keys and joins work only inside a database.

Creating and dropping databases are both operations on the cluster rather than on data inside a database, and they share two rules that surprise people:

1. **They cannot run inside a transaction block.** `BEGIN; CREATE DATABASE x; COMMIT;` fails with `CREATE DATABASE cannot run inside a transaction block`. The work involves copying or deleting whole directories on disk, which PostgreSQL cannot undo. This matters for migration tools that wrap every script in a transaction — see [[c7-transactional-ddl]].
2. **You need privileges beyond owning a table.** Creating a database needs superuser or the `CREATEDB` role attribute; dropping one needs ownership (or superuser).

The two subsections below cover each statement.

### CREATE DATABASE {#c7-create-database}

`CREATE DATABASE` makes a new, empty database by **copying a template database**. By default the template is `template1`, which every cluster has. Anything you install in `template1` — an extension, a table, a function — appears in every database created afterwards, which is occasionally useful and frequently surprising. A second template, `template0`, is kept pristine and is the one to use when you need a different encoding or locale than `template1` has, because a copy of `template1` must keep its encoding settings.

```sql title="create-database.sql"
-- The simplest form: copy template1, owned by the current role
CREATE DATABASE shop;

-- Explicit options, typical for a new application database
CREATE DATABASE shop_test
  OWNER      shop_app
  TEMPLATE   template0
  ENCODING   'UTF8'
  LOCALE     'en_US.UTF-8';
```

```output
CREATE DATABASE
CREATE DATABASE
```

The options deserve a sentence each. `OWNER` sets which role owns the database; making the application's own role the owner (instead of a superuser) means the application can manage its schemas without superuser rights. `ENCODING 'UTF8'` is what you almost always want, because it can store any Unicode text. `LOCALE` sets collation and character classification, which controls how `ORDER BY name` sorts text. Locale names are operating-system specific, so `en_US.UTF-8` exists on most Linux systems but may be spelled differently elsewhere.

Collation is the setting most worth getting right at creation time, because it is hard to change later: indexes on text columns are sorted by it, so changing it means rebuilding them. It also has an operational trap. When PostgreSQL uses the operating system's C library for collation, an OS upgrade can change sort rules and silently make text indexes inconsistent; PostgreSQL 15+ warns about a collation version mismatch for this reason.

Two practical notes. First, the copy is a file-level copy of the template, so `CREATE DATABASE` fails if another session is connected to the template database — you will see "source database is being accessed by other users". Second, there is no `CREATE DATABASE IF NOT EXISTS` in PostgreSQL. Scripts that need idempotence check `pg_database` first, or simply treat the "already exists" error as success.

```sql title="check-before-create.sql"
-- Run in psql: \gexec executes the generated statement only if a row comes back
SELECT 'CREATE DATABASE shop'
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'shop')\gexec
```

`\gexec` is a psql meta-command, not SQL: it runs each value the query returns as a statement. Because the `WHERE NOT EXISTS` filters out the row when the database is present, nothing is executed in that case.

### DROP DATABASE {#c7-drop-database}

`DROP DATABASE` permanently deletes a database: its catalog entry and every file belonging to it. There is no recycle bin and, because it cannot run inside a transaction, no `ROLLBACK`. The only way back is a backup ([[c7-backup-restore]]).

```sql title="drop-database.sql"
DROP DATABASE shop_test;

-- Do not error if it is already gone
DROP DATABASE IF EXISTS shop_test;

-- PostgreSQL 13+: terminate other sessions connected to it first
DROP DATABASE IF EXISTS shop_test WITH (FORCE);
```

The rule that trips people up is that **a database cannot be dropped while anyone is connected to it — including you**. You must connect to a different database (usually `postgres`) to drop `shop_test`. Without `FORCE`, any other open connection, such as an idle IDE tab or a connection pool, makes the drop fail with "database is being accessed by other users". `WITH (FORCE)`, added in PostgreSQL 13, terminates those sessions first. It is convenient for resetting a test database in CI and dangerous anywhere else, because it kills connections that may be in the middle of work.

The command-line wrappers `createdb` and `dropdb` run exactly these statements; `dropdb --force` corresponds to `WITH (FORCE)`.

> [!WARNING] Point at the right server
> `DROP DATABASE` against the wrong host is one of the classic production incidents. Teams guard against it with different credentials per environment, shell prompts that show the host, and application roles that do not own the database and therefore cannot drop it.

## CREATE & DROP SCHEMA {#c7-create-drop-schema}

A **schema** is a namespace inside a database. Two tables may both be called `events` as long as they live in different schemas — `audit.events` and `analytics.events` — and the fully qualified name `schema.table` says which one you mean. Unlike databases, schemas are not isolated from each other: one query can join `public.users` with `billing.invoices`, and a foreign key can cross schemas. That makes schemas the right tool for organising one application's objects, separating a module's tables, or giving each tenant or extension its own namespace.

Every new database contains a schema called `public`. If you never create schemas, all your tables go there.

```sql title="schemas.sql"
CREATE SCHEMA billing;

-- Idempotent form, owned by the application role
CREATE SCHEMA IF NOT EXISTS audit AUTHORIZATION shop_app;

CREATE TABLE billing.invoices (
  id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  total_cents bigint NOT NULL
);
```

```output
CREATE SCHEMA
CREATE SCHEMA
CREATE TABLE
```

**How unqualified names are resolved.** When you write `SELECT * FROM invoices` without a schema, PostgreSQL searches the schemas listed in the **`search_path`** setting, in order, and uses the first match. The default is `"$user", public`: first a schema with the same name as your role, if it exists, then `public`. New objects created without a schema go into the first schema in the path that exists. So after the statements above, `SELECT * FROM invoices` fails with "relation does not exist", because `billing` is not on the path, while `SELECT * FROM billing.invoices` works. You can change the path per session or per role:

```sql title="search-path.sql"
SET search_path = billing, public;          -- this session only
ALTER ROLE shop_app SET search_path = billing, public;   -- future sessions of this role
```

[[c7-database-schema-search-path]] goes deeper into resolution rules and the security reason to keep `search_path` tight: a schema that untrusted users can create objects in, placed early in the path, lets them shadow functions you call. That is also why **PostgreSQL 15 changed the default privileges on `public`**: ordinary roles can no longer create objects in `public` of a new database unless granted `CREATE` on it. Tutorials written for older versions that "just work" in `public` may fail with "permission denied for schema public" on 15+.

**Dropping a schema.** `DROP SCHEMA` removes the namespace. By default it behaves as `RESTRICT`: it refuses if the schema still contains anything. `CASCADE` drops the schema *and every object in it*, plus objects elsewhere that depend on them, such as a view in `public` that selects from `billing.invoices`.

```sql title="drop-schema.sql"
DROP SCHEMA IF EXISTS audit;            -- fails if audit contains objects
DROP SCHEMA IF EXISTS billing CASCADE;  -- drops invoices too, and dependent views
```

PostgreSQL prints a `NOTICE` listing what `CASCADE` dropped. Read it: that list is the only record of collateral damage, and unlike `DROP DATABASE`, a `DROP SCHEMA` inside a transaction can still be rolled back if the list surprises you.

## CREATE TABLE {#c7-create-table}

A **table** is where rows live. `CREATE TABLE` gives it a name, an ordered list of columns — each with a name and a data type — and optionally defaults and constraints. The statement only writes to PostgreSQL's system catalogs (the internal tables that describe the database, see [[c7-system-catalogs-stats]]) and creates an empty data file, so it is instant.

```sql title="create-table.sql"
CREATE TABLE IF NOT EXISTS customers (
  id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  email       text        NOT NULL UNIQUE,
  full_name   text        NOT NULL,
  status      text        NOT NULL DEFAULT 'active'
                          CHECK (status IN ('active', 'suspended')),
  created_at  timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE orders (
  id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  customer_id  bigint  NOT NULL REFERENCES customers (id),
  total_cents  integer NOT NULL CHECK (total_cents >= 0),
  placed_at    timestamptz NOT NULL DEFAULT now()
);
```

```output
CREATE TABLE
CREATE TABLE
```

Read the first table column by column. `id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY` makes PostgreSQL generate a unique number for each new row (an identity column, the modern replacement for `serial`, covered in [[c7-identity-columns]]) and declares it the primary key, which also creates a unique index. `email text NOT NULL UNIQUE` forbids missing emails and duplicates; the `UNIQUE` constraint is enforced by another automatically created index. `status ... DEFAULT 'active'` means an `INSERT` that does not mention `status` gets `'active'`, and the `CHECK` rejects any other value. `created_at ... DEFAULT now()` records the transaction's start time.

Some design choices here are deliberate. `bigint` rather than `integer` for ids avoids running out at about 2.1 billion. `text` rather than `varchar(255)`: in PostgreSQL they are stored identically, and the arbitrary 255 limit only produces errors later; if you need a real length rule, a `CHECK (length(email) <= 320)` states it explicitly. `timestamptz` rather than `timestamp` stores an absolute instant, which is what "created at" means (see [[c7-timestamp-time-zone]]). Money is stored as integer cents to avoid floating-point rounding.

`IF NOT EXISTS` makes the statement succeed with a `NOTICE` when a table of that name already exists. Note what it does *not* do: it does not compare definitions. If an old `customers` table without the `status` column exists, `CREATE TABLE IF NOT EXISTS` silently keeps the old one. This is why real projects manage schema with versioned migration files ([[c7-schema-migrations]], [[c8-flyway-liquibase]]) instead of relying on `IF NOT EXISTS`.

**Copying a structure.** `CREATE TABLE customers_archive (LIKE customers INCLUDING ALL);` creates a new empty table with the same columns. `INCLUDING ALL` also copies defaults, constraints, indexes, identity settings, comments and storage options; without it, only column names, types and `NOT NULL` are copied. Foreign keys are never copied by `LIKE`.

**Naming.** Unquoted identifiers are folded to lower case, so `CREATE TABLE Customers` creates `customers`. If you write `CREATE TABLE "Customers"`, the name keeps its capital letter and every later query must quote it exactly. The usual convention is lower-case `snake_case` with no quotes ([[c7-identifiers-keywords]]).

## ALTER TABLE {#c7-alter-table}

`ALTER TABLE` changes an existing table: add, change or remove columns, add or drop constraints, rename things, change storage settings. One statement can contain several actions separated by commas, and they are applied together:

```sql title="alter-table.sql"
ALTER TABLE customers
  ADD COLUMN phone text,
  ADD COLUMN marketing_opt_in boolean NOT NULL DEFAULT false,
  ALTER COLUMN full_name SET DEFAULT '';
```

```output
ALTER TABLE
```

What makes `ALTER TABLE` worth a careful study is **what happens underneath**. Each action falls into one of three cost classes:

| Cost class | What PostgreSQL does | Examples |
|---|---|---|
| Catalog-only | Updates system catalogs; touches no rows | add nullable column; add column with a constant default (PG 11+); drop column; rename; set/drop default |
| Full scan | Reads every row to check a rule, but does not rewrite | `SET NOT NULL`; adding a `CHECK` or foreign key without `NOT VALID` |
| Full rewrite | Writes a new copy of the whole table and rebuilds its indexes | most `ALTER COLUMN ... TYPE` changes; add column with a volatile default; `SET LOGGED`/`SET UNLOGGED` |

On top of the cost, most `ALTER TABLE` forms take an **`ACCESS EXCLUSIVE` lock**, the strongest table lock: while it is held, nobody else can even `SELECT` from the table ([[c7-table-lock-modes]]). For a catalog-only change that lock is held for milliseconds. For a rewrite, it is held for the entire rewrite.

There is a second, nastier effect. A lock request waits in a queue behind locks already held. If a long-running report holds a weak lock on `customers` and your `ALTER TABLE` asks for `ACCESS EXCLUSIVE`, the `ALTER` waits — and every new query on `customers` queues *behind the ALTER*. A catalog-only change that should take a millisecond ends up freezing the table for as long as the report runs. The standard defence is to cap how long DDL may wait for its lock, then retry:

```sql title="safe-alter.sql"
SET lock_timeout = '3s';   -- give up instead of blocking everyone behind us
ALTER TABLE customers ADD COLUMN phone text;
```

If the lock is not granted within three seconds, the statement fails with "canceling statement due to lock timeout", traffic resumes, and a migration tool or a person can try again. The three subsections below look at the column actions in detail.

### ADD COLUMN {#c7-add-column}

`ADD COLUMN` appends a new column to the end of a table's column list. PostgreSQL has no syntax to insert a column in the middle; column order is fixed by creation order, and you should not rely on it anyway — name columns in `SELECT` and `INSERT`.

```sql title="add-column.sql"
ALTER TABLE customers ADD COLUMN phone text;                         -- NULL for existing rows
ALTER TABLE customers ADD COLUMN IF NOT EXISTS phone text;           -- no error if present
ALTER TABLE customers ADD COLUMN tier text NOT NULL DEFAULT 'basic'; -- existing rows get 'basic'
```

The interesting question is what happens to the rows that already exist. A new nullable column without a default is easy: PostgreSQL records the column in the catalog, and old rows, which physically have fewer columns, are read as having `NULL` there. No row is touched.

A column with a default used to be expensive: before PostgreSQL 11, `ADD COLUMN ... DEFAULT 'basic'` rewrote the entire table to store `'basic'` in every row. **Since PostgreSQL 11, a non-volatile default is stored once in the catalog** and returned for every old row that lacks a physical value, so adding `tier text NOT NULL DEFAULT 'basic'` is instant even on a huge table. The `NOT NULL` check is free too, because every existing row is known to have the non-null default.

The exception is a **volatile** default — an expression that can return a different value each time it is evaluated, such as `random()`, `gen_random_uuid()` or `clock_timestamp()`. Each existing row needs its *own* value, so PostgreSQL must rewrite the table. `now()` is not volatile in this sense (it is `STABLE`: it returns the same value for the whole transaction), so `ADD COLUMN added_at timestamptz DEFAULT now()` is still fast — and every existing row gets the same timestamp, the time of the migration.

When you need a per-row computed value on a big table, avoid the rewrite with a three-step pattern: add the column nullable without a default (instant), fill it in batches of a few thousand rows with `UPDATE ... WHERE id BETWEEN ...` so no single transaction locks too much ([[c7-safe-updates-deletes]]), then add the `NOT NULL` rule once every row has a value.

### ALTER COLUMN {#c7-alter-column}

`ALTER COLUMN` changes one property of an existing column. It has several forms with very different costs:

```sql title="alter-column.sql"
ALTER TABLE customers ALTER COLUMN status SET DEFAULT 'active';   -- catalog only
ALTER TABLE customers ALTER COLUMN status DROP DEFAULT;           -- catalog only
ALTER TABLE customers ALTER COLUMN phone  DROP NOT NULL;          -- catalog only
ALTER TABLE customers ALTER COLUMN phone  SET NOT NULL;           -- scans every row

ALTER TABLE orders ALTER COLUMN total_cents TYPE bigint;          -- rewrites table
ALTER TABLE orders ALTER COLUMN placed_at TYPE date
  USING placed_at::date;                                          -- rewrites, with conversion
```

**Defaults.** `SET DEFAULT` and `DROP DEFAULT` affect only future `INSERT`s; existing rows keep whatever they have. This is a common misunderstanding: setting a default does not fill in old `NULL`s.

**NOT NULL.** `DROP NOT NULL` is a catalog change. `SET NOT NULL` must prove that no existing row is `NULL`, so it scans the whole table while holding `ACCESS EXCLUSIVE`. On a large table, the safer sequence is to first add `CHECK (phone IS NOT NULL) NOT VALID` (instant, applies to new rows), then `VALIDATE CONSTRAINT` (scans with a weaker lock that allows reads and writes), and only then `SET NOT NULL` — since PostgreSQL 12, it sees the validated check constraint and skips its own scan. Afterwards the redundant check can be dropped. [[c7-not-null]] and [[c7-check-constraint]] cover these constraints themselves.

**TYPE.** Changing a column's type usually rewrites the whole table and rebuilds every index that includes the column, all under `ACCESS EXCLUSIVE`. PostgreSQL skips the rewrite only when the old and new types are **binary coercible** — the stored bytes are already valid in the new type. Increasing a `varchar(n)` limit, or changing `varchar(n)` to `text`, is binary coercible and fast; `integer` to `bigint` is not (the values have different sizes on disk) and rewrites.

When there is no automatic conversion from the old type to the new one, PostgreSQL refuses and asks for a `USING` clause, which is an expression computing the new value from the old row. For example, converting a `text` column of `'yes'`/`'no'` strings to `boolean` needs `USING (flag = 'yes')`. If the expression fails for any row — a value like `'maybe'` that cannot be converted — the whole statement fails and nothing changes.

A rewrite of a busy table is the main reason teams do type changes with the **expand-and-contract** pattern instead: add a new column of the new type, write to both columns from the application, backfill the new column in batches, switch reads to it, then drop the old column. It is more steps, but none of them holds a long exclusive lock.

### DROP COLUMN {#c7-drop-column}

`DROP COLUMN` removes a column from a table. Its data becomes inaccessible immediately, and any index or constraint that uses only that column goes with it.

```sql title="drop-column.sql"
ALTER TABLE customers DROP COLUMN marketing_opt_in;
ALTER TABLE customers DROP COLUMN IF EXISTS fax;
ALTER TABLE customers DROP COLUMN phone CASCADE;   -- also drops views that use phone
```

Underneath, `DROP COLUMN` is **catalog-only**: PostgreSQL marks the column as dropped in `pg_attribute` and hides it, but does not rewrite the rows, so the old values still occupy disk space. The space is reclaimed gradually as rows are updated (new row versions omit the value) or all at once by a later table rewrite, such as `VACUUM FULL`. Dropped columns also still count towards the hard limit of 1,600 columns per table, which matters only for tables whose columns are added and dropped dynamically.

Dependencies are the practical concern. If a view, a multi-column index, a foreign key or a generated column refers to the column, the default (`RESTRICT`) refuses with an error naming the dependent object. `CASCADE` drops those objects too, which is rarely what you want in production; it is better to drop or recreate the dependent view explicitly in the same migration so the change is visible in code review.

The bigger risk is in the application, not the database. If the currently deployed code still selects or inserts the column, it starts failing the moment the drop commits. The safe order is: deploy code that no longer uses the column, confirm nothing reads it, then drop it in a later migration. ORMs that map every column, such as JPA entities, make this especially important.

## DROP vs TRUNCATE vs DELETE {#c7-drop-truncate-table}

Three statements make data disappear, and they work at different levels. **`DROP TABLE`** removes the table itself — its definition, data, indexes and constraints. **`TRUNCATE`** keeps the table but removes all its rows at once. **`DELETE`** removes the rows that match a `WHERE` clause (all of them, if there is no `WHERE`), one row at a time.

```sql title="three-ways.sql"
DELETE FROM orders WHERE placed_at < '2020-01-01';   -- some rows, row by row
DELETE FROM orders;                                   -- all rows, row by row
TRUNCATE orders;                                      -- all rows, by replacing the files
DROP TABLE orders;                                    -- the table no longer exists
```

```output
DELETE 1240
DELETE 98760
TRUNCATE TABLE
DROP TABLE
```

(The `DELETE` counts are illustrative; psql reports how many rows each `DELETE` removed.)

**How DELETE works.** `DELETE` is ordinary DML under MVCC. It finds each matching row and marks that row version as deleted by the current transaction; the row stays on disk so that concurrent transactions with older snapshots can still see it. `ON DELETE` triggers fire for each row, and foreign keys referencing the table are checked (or cascaded) per row. Later, `VACUUM` reclaims the space of these dead rows ([[c7-vacuum]]). All of this is per-row work, so deleting 100 million rows is slow, produces a lot of WAL, and leaves bloat behind. In return, it takes only a `ROW EXCLUSIVE` lock, so other sessions keep reading and writing the table, and it can target a subset of rows.

**How TRUNCATE works.** `TRUNCATE` does not look at rows at all. It gives the table a new, empty data file and discards the old one when the transaction commits. That makes it nearly instant regardless of size and leaves no dead rows to vacuum. The price:

- It takes an **`ACCESS EXCLUSIVE`** lock, blocking all reads and writes of the table until the transaction ends.
- `ON DELETE` triggers do **not** fire (`ON TRUNCATE` statement triggers do).
- If another table has a foreign key referencing this one, `TRUNCATE` refuses unless that table is truncated in the same statement or you add `CASCADE`, which truncates every referencing table — possibly much more data than intended.
- It is **not MVCC-safe**: once it commits, a concurrent transaction using an older snapshot (for example at `REPEATABLE READ`) sees the table as empty, rather than seeing the rows its snapshot should contain.

Useful options are `RESTART IDENTITY`, which resets identity and owned sequences so new ids start again from 1, and listing several tables, `TRUNCATE orders, customers RESTART IDENTITY;`, which is the usual way to reset test data between integration tests.

In PostgreSQL, `TRUNCATE` **is transactional**: inside `BEGIN ... ROLLBACK` the rows come back, because the old file is only discarded at commit. Many people carry over the belief that truncate cannot be rolled back from other databases (in MySQL and Oracle it commits implicitly); that is not true in PostgreSQL.

**How DROP TABLE works.** `DROP TABLE` removes the catalog entries and, at commit, the files. Dependent views and foreign keys from other tables block it unless you add `CASCADE` (which drops the views and the *foreign key constraints*, not the referencing tables). `IF EXISTS` suppresses the error for a missing table. Like `TRUNCATE`, it takes `ACCESS EXCLUSIVE` and can be rolled back before commit.

| | `DELETE` | `TRUNCATE` | `DROP TABLE` |
|---|---|---|---|
| Removes | matching rows | all rows | the table |
| `WHERE` | yes | no | no |
| Speed on huge table | slow (per row) | near-instant | near-instant |
| Lock | `ROW EXCLUSIVE` | `ACCESS EXCLUSIVE` | `ACCESS EXCLUSIVE` |
| Row triggers | fire | do not fire | do not fire |
| Leaves dead rows for `VACUUM` | yes | no | no |
| Rollback in PostgreSQL | yes | yes | yes |
| MVCC-safe for concurrent snapshots | yes | no | — |

The choice usually follows from the question you are answering: "remove some rows while the app keeps running" is `DELETE` (in batches if large); "empty a staging or test table" is `TRUNCATE`; "this table should not exist" is `DROP`. For regularly discarding old data from a huge table, partitioning and dropping whole partitions ([[c7-partitioning]]) gives `DROP`'s speed with `DELETE`'s precision.

## CREATE INDEX Syntax {#c7-create-index-syntax}

An **index** is a separate data structure that lets PostgreSQL find rows without reading the whole table — the tabbed dividers in the filing-cabinet picture. How indexes work and when they help is the subject of [[c7-indexes]] and [[c7-btrees]]; this section is about the statement that creates them and what it does to a running system.

```sql title="create-index.sql"
-- Basic: a B-tree index on one column, name chosen by you
CREATE INDEX orders_customer_id_idx ON orders (customer_id);

-- Multi-column, with sort direction
CREATE INDEX orders_customer_placed_idx ON orders (customer_id, placed_at DESC);

-- Unique, partial (only some rows), and with extra payload columns
CREATE UNIQUE INDEX customers_email_lower_key ON customers (lower(email));
CREATE INDEX orders_unpaid_idx ON orders (placed_at) WHERE total_cents > 0;
CREATE INDEX orders_customer_cover_idx ON orders (customer_id) INCLUDE (total_cents);

-- Another index type
CREATE INDEX docs_body_gin_idx ON docs USING gin (to_tsvector('english', body));

-- Build without blocking writes; idempotent
CREATE INDEX CONCURRENTLY IF NOT EXISTS orders_placed_idx ON orders (placed_at);
```

Taking the pieces in order: the name is optional, but naming indexes explicitly (a common convention is `table_columns_idx`) makes migrations and error messages readable. `ON table (columns)` lists the key columns; order matters for multi-column indexes ([[c7-composite-indexes]]). `UNIQUE` makes the index reject duplicate keys. Keys may be expressions such as `lower(email)` ([[c7-expression-indexes]]), which here enforces case-insensitive uniqueness. `WHERE` builds a **partial index** over only the matching rows ([[c7-partial-indexes]]). `INCLUDE` stores extra non-key columns in the index so some queries can be answered from the index alone ([[c7-covering-indexes]]). `USING` picks the index type; B-tree is the default, and GIN, GiST, BRIN and hash are the alternatives.

**Locking is the operational part.** A plain `CREATE INDEX` takes a `SHARE` lock on the table: reads continue, but `INSERT`, `UPDATE` and `DELETE` block until the index is built, which on a large table can be many minutes. `CREATE INDEX CONCURRENTLY` takes a weaker lock that allows writes, at the cost of scanning the table twice and waiting for existing transactions to finish, so it is slower overall. It has three rules you must know ([[c7-concurrent-index-build]]):

1. It **cannot run inside a transaction block**, so migration tools must run it outside their usual transaction.
2. If it fails — a deadlock, or a duplicate key for a unique index — it leaves behind an **`INVALID` index** that is not used for queries but still slows writes. Drop it (`DROP INDEX CONCURRENTLY name`) and retry.
3. Only one concurrent build per table runs at a time; others wait.

Indexes are not free: every `INSERT` and most `UPDATE`s must maintain every index on the table ([[c7-index-write-cost]]). Create the ones your queries need, verified with `EXPLAIN` ([[c7-explain]]), rather than one per column.

## Renaming Tables & Columns {#c7-rename-table-column}

Renaming changes an object's name and nothing else. The statements are short:

```sql title="rename.sql"
ALTER TABLE customers RENAME TO clients;
ALTER TABLE clients RENAME COLUMN full_name TO display_name;
ALTER TABLE clients RENAME CONSTRAINT customers_email_key TO clients_email_key;
ALTER INDEX orders_customer_id_idx RENAME TO orders_client_id_idx;
ALTER TABLE IF EXISTS clients SET SCHEMA billing;   -- move to another schema
```

```output
ALTER TABLE
ALTER TABLE
ALTER TABLE
ALTER INDEX
ALTER TABLE
```

Inside the database, a rename is **catalog-only and very fast**. PostgreSQL refers to objects internally by a numeric identifier (an OID), not by name, so views, foreign keys, indexes and triggers that depended on `customers` keep working after it becomes `clients`. A view defined as `SELECT full_name FROM customers` is stored in parsed form and is shown afterwards as selecting `display_name` from `clients`. Renaming a table does *not* rename its indexes, constraints or identity sequences, which keep names like `customers_pkey`; rename them explicitly if consistent naming matters to you.

Renames still take an `ACCESS EXCLUSIVE` lock, briefly, so the lock-queue advice from [[c7-alter-table]] applies.

The real danger is outside the database: **every query in application code, reports, ETL jobs and dashboards that uses the old name breaks the instant the rename commits.** Unlike the database's own objects, those refer to objects by name. On a system that deploys application servers gradually, old and new code run side by side for a while, so neither name works for everyone. Safe renames therefore go through steps: for a table, rename it and create a view with the old name (`CREATE VIEW customers AS SELECT * FROM clients;` — simple views like this are automatically updatable, see [[c7-updatable-views]]), migrate the code, then drop the view; for a column, follow expand-and-contract — add the new column, write both, backfill, switch reads, drop the old one.

## Temporary & Unlogged Tables {#c7-temporary-unlogged-tables}

Ordinary tables are durable, visible to every session and replicated to standby servers. Two variants give up some of that in exchange for speed.

**Temporary tables** exist only for the session that created them. They are created in a special per-session schema (`pg_temp_N`), are invisible to every other connection, and are dropped automatically when the session ends.

```sql title="temp-table.sql"
CREATE TEMPORARY TABLE import_rows (
  email text,
  name  text
) ON COMMIT DELETE ROWS;
```

```output
CREATE TABLE
```

`TEMP` is an accepted short form of `TEMPORARY`. The `ON COMMIT` clause controls what happens at the end of each transaction: `PRESERVE ROWS` (the default) keeps the rows until the session ends, `DELETE ROWS` empties the table at every commit, and `DROP` drops it at commit, which suits a table used inside one transaction. Because `pg_temp` is searched first for tables, a temporary table *hides* a permanent table of the same name for that session, which can be very confusing; give temporary tables distinctive names.

Temporary tables are useful for staging data during a multi-step operation in one session — load raw rows, clean them, then merge into the real table. Two things to know. First, they skip WAL and are not seen by autovacuum, which cannot access other sessions' temporary tables; if you load many rows and then query them, run `ANALYZE import_rows;` yourself so the planner knows how big it is. Second, they interact badly with **connection pooling** in transaction mode ([[c7-session-transaction-pooling]]): consecutive transactions from your application may run on different server sessions, so a temporary table created in one may not exist in the next. Within one transaction, `ON COMMIT DROP` is safe.

**Unlogged tables** are ordinary shared tables — every session can see them, they persist across sessions — whose changes are **not written to the write-ahead log** ([[c7-wal]]). Since WAL writes are a large part of write cost, unlogged tables are considerably faster to write. The consequences follow directly from skipping the log:

- After a crash or unclean shutdown, PostgreSQL cannot know whether the table's files are consistent, so it **truncates unlogged tables to empty** during recovery. A clean shutdown and restart keeps the data.
- Their contents are **not replicated** to streaming-replication standbys ([[c7-streaming-replication]]); on a standby they cannot be queried.

```sql title="unlogged.sql"
CREATE UNLOGGED TABLE page_view_buffer (
  url       text,
  viewed_at timestamptz
);

ALTER TABLE page_view_buffer SET LOGGED;    -- make it durable (rewrites, writes WAL)
```

Use unlogged tables for data you can regenerate: caches, scratch tables in an ETL job, a bulk load you will copy into a real table. Never for data whose loss after a crash would matter. `SET LOGGED` and `SET UNLOGGED` (PostgreSQL 9.5+) convert between the two, but each rewrites the table under `ACCESS EXCLUSIVE`.

## CREATE TABLE AS & SELECT INTO {#c7-create-table-as}

Sometimes you want a new table filled with the result of a query: a snapshot before a risky update, a summary for a report, a cleaned copy of imported data. **`CREATE TABLE AS`** (often abbreviated CTAS) does that in one statement — it runs the query, creates a table whose columns match the query's output columns, and inserts the result.

```sql title="ctas.sql"
CREATE TABLE customer_totals AS
SELECT c.id AS customer_id,
       c.email,
       sum(o.total_cents) AS lifetime_cents
FROM customers c
JOIN orders o ON o.customer_id = c.id
GROUP BY c.id, c.email;
```

```output
SELECT 3
```

The command tag is `SELECT n`, where `n` is the number of rows inserted — here, three customers with orders in a small example database.

Column names come from the select list (use aliases to control them, as `AS lifetime_cents` does) and types come from the expressions: `sum` of an `integer` column produces `bigint`. What the new table does **not** get is equally important: **no primary key, no constraints (not even `NOT NULL`), no defaults, no indexes and no identity columns.** It is a plain table of values. If you need those, add them afterwards with `ALTER TABLE` and `CREATE INDEX`, or create the table with `LIKE ... INCLUDING ALL` and then `INSERT INTO ... SELECT` ([[c7-insert-select]]).

Two useful variants: `CREATE TABLE t AS ... WITH NO DATA` creates the table structure from the query without running it to fill rows, and `CREATE TEMP TABLE` or `CREATE UNLOGGED TABLE ... AS` combine CTAS with the previous section. The result is a snapshot — it does not change when `orders` changes. A stored query result that you refresh on demand is a materialized view ([[c7-materialized-views]]); a query that is always current is a plain view ([[c7-views]]).

**`SELECT INTO`** is an older spelling of the same thing:

```sql title="select-into.sql"
SELECT id, email
INTO customers_backup
FROM customers;
```

In plain SQL this creates `customers_backup` exactly like CTAS. The PostgreSQL documentation recommends `CREATE TABLE AS` instead, for a concrete reason: inside PL/pgSQL functions and in ECPG, `SELECT ... INTO variable` means "store the result in a variable", not "create a table" ([[c7-plpgsql]]). Code that uses CTAS means one thing everywhere. CTAS also supports options `SELECT INTO` does not, such as `IF NOT EXISTS` and `WITH NO DATA`.

## COPY for Bulk Import/Export {#c7-copy}

Inserting a million rows with a million separate `INSERT` statements is slow: each statement pays a network round trip, parsing and, unless batched in one transaction, a commit. **`COPY`** is PostgreSQL's bulk path. It streams rows between a table and a file or the client connection in a simple text, CSV or binary format, with far less per-row overhead. It is the standard way to load large files, seed databases, and export data.

```sql title="copy.sql"
-- Export a table to CSV with a header row
COPY customers (id, email, full_name) TO '/var/lib/postgresql/customers.csv'
  WITH (FORMAT csv, HEADER);

-- Import a CSV file into a table
COPY import_rows (email, name) FROM '/var/lib/postgresql/new_customers.csv'
  WITH (FORMAT csv, HEADER);

-- Export the result of a query
COPY (SELECT id, email FROM customers WHERE status = 'active')
  TO '/var/lib/postgresql/active.csv' WITH (FORMAT csv, HEADER);
```

```output
COPY 3
COPY 2
COPY 3
```

The tag `COPY n` reports rows copied. The most important detail is **whose filesystem** the path refers to. `COPY ... TO 'file'` and `COPY ... FROM 'file'` are executed by the *database server process*, so the path is on the database server's machine and the server's operating-system user must be able to read or write it. For that reason server-side file `COPY` requires superuser or membership in the `pg_read_server_files` / `pg_write_server_files` roles. With a managed database ([[c7-managed-postgres]]) you have no access to the server's disk at all.

The usual solution is to stream through the client connection instead. `COPY ... FROM STDIN` and `COPY ... TO STDOUT` send the data over the normal database connection, and psql wraps this in the **`\copy`** meta-command, which reads or writes a file on *your* machine:

```text title="psql session"
\copy import_rows (email, name) FROM 'new_customers.csv' WITH (FORMAT csv, HEADER)
```

Application code can use the same protocol: the PostgreSQL JDBC driver exposes it through `org.postgresql.copy.CopyManager`, which accepts a `Reader` or `InputStream`, and most other drivers have an equivalent.

Behaviour worth knowing:

- **All or nothing.** In PostgreSQL 16, one bad row — a value that does not parse, a violated constraint — aborts the whole `COPY` and no rows are kept. (PostgreSQL 17 added an `ON_ERROR ignore` option for type-conversion errors.) A common pattern is to `COPY` into a permissive staging table with all `text` columns, then validate and convert with `INSERT ... SELECT`.
- Options include `DELIMITER`, `NULL` (the string that means NULL), `QUOTE`, `ESCAPE`, `ENCODING` and `FORCE_NOT_NULL`. In CSV format an unquoted empty field is read as NULL and a quoted empty string `""` as an empty string.
- `COPY FROM` fires triggers and checks constraints like `INSERT` does. Loading is fastest into a table without indexes, with indexes created afterwards, and into a table created or truncated in the same transaction (with `wal_level = minimal` PostgreSQL can then skip WAL; the `FREEZE` option can also write rows pre-frozen).

## Transactional DDL in PostgreSQL {#c7-transactional-ddl}

In PostgreSQL, **almost all DDL is transactional**: `CREATE TABLE`, `ALTER TABLE`, `DROP TABLE`, `CREATE INDEX`, `TRUNCATE`, renames and schema changes take part in the surrounding transaction like any `INSERT`. They become visible to other sessions only at `COMMIT`, and a `ROLLBACK` undoes them completely.

This works because PostgreSQL stores its schema in ordinary tables — the system catalogs — which are themselves protected by MVCC. Creating a table inserts rows into `pg_class` and `pg_attribute`; rolling back makes those catalog rows invisible, exactly as it does for your own data. New files created for the table are removed, and files of a dropped table are deleted only after commit.

```sql title="transactional-ddl.sql"
BEGIN;
ALTER TABLE customers ADD COLUMN loyalty_points integer NOT NULL DEFAULT 0;
CREATE INDEX customers_loyalty_idx ON customers (loyalty_points);
UPDATE customers SET loyalty_points = 100 WHERE status = 'active';
-- Something looks wrong: undo all three, schema and data together
ROLLBACK;
```

```output
BEGIN
ALTER TABLE
CREATE INDEX
UPDATE 2
ROLLBACK
```

After the `ROLLBACK`, `customers` has no `loyalty_points` column and no new index, as though nothing happened.

**Why this matters for migrations.** A migration is often several statements: create a table, add a foreign key, backfill data. If statement three fails in a database without transactional DDL, you are left with a half-applied schema that has to be repaired by hand. In PostgreSQL, a migration tool such as Flyway or Liquibase ([[c8-flyway-liquibase]]) runs each migration in a transaction, so a failure leaves the schema exactly as it was. Compare MySQL, where most DDL statements cause an implicit commit, so a multi-statement migration that fails halfway cannot be rolled back.

**The exceptions** are operations that cannot be undone or that need to run outside a single transaction. In PostgreSQL 16 these refuse to run inside a transaction block:

- `CREATE DATABASE`, `DROP DATABASE`, and `CREATE TABLESPACE` / `DROP TABLESPACE`
- `CREATE INDEX CONCURRENTLY`, `DROP INDEX CONCURRENTLY`, `REINDEX ... CONCURRENTLY`
- `VACUUM`, and `ALTER SYSTEM`

`ALTER TYPE ... ADD VALUE` for enums could not run in a transaction block before PostgreSQL 12; since 12 it can, but the new value cannot be used until the transaction commits. Sequence changes from `nextval()` are never rolled back, which is why identity values can have gaps ([[c7-sequences]]). Migration tools let you mark a script as non-transactional for these cases; put each such statement in its own migration so nothing else depends on a transaction that is not there.

**The cost: locks are held until commit.** A transaction that runs `ALTER TABLE customers ...` holds its `ACCESS EXCLUSIVE` lock on `customers` until `COMMIT` or `ROLLBACK`, not until the statement ends. A migration that alters a table and then spends a minute backfilling another table keeps the first table blocked for that whole minute. Several migrations in one transaction accumulate locks in the order they run, which can also deadlock with application transactions that lock the same tables in a different order ([[c7-deadlocks]]). The practical rules:

1. Keep DDL transactions short; separate long data backfills from schema changes.
2. Set `lock_timeout` (a few seconds) and, for safety, `statement_timeout` at the start of migrations, and retry on timeout.
3. Lock tables in a consistent order.

```mermaid title="A blocked ALTER blocks everyone behind it"
sequenceDiagram
  participant R as Report (long SELECT)
  participant M as Migration (ALTER TABLE)
  participant A as App query (SELECT)
  R->>R: holds ACCESS SHARE on customers
  M->>M: requests ACCESS EXCLUSIVE, waits
  A->>A: requests ACCESS SHARE, queues behind M
  Note over M: with lock_timeout = 3s, M gives up
  A->>A: granted, traffic resumes
```

## Worked example: an evolving schema

The following script takes a small database from nothing to a second schema version the way a real project would, using each idea from the lesson. Run it in psql connected to the `postgres` database.

```sql title="worked-example.sql"
-- 1. Database (outside any transaction)
DROP DATABASE IF EXISTS demo_shop;
CREATE DATABASE demo_shop TEMPLATE template0 ENCODING 'UTF8';
\c demo_shop

-- 2. Version 1: schema and tables, atomically
BEGIN;
CREATE SCHEMA shop;
SET LOCAL search_path = shop;
CREATE TABLE customers (
  id        bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  email     text NOT NULL UNIQUE,
  full_name text NOT NULL
);
CREATE TABLE orders (
  id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  customer_id bigint  NOT NULL REFERENCES customers (id),
  total_cents integer NOT NULL
);
COMMIT;

-- 3. Seed data through a staging table that disappears at commit
BEGIN;
CREATE TEMP TABLE staging (email text, full_name text) ON COMMIT DROP;
INSERT INTO staging VALUES ('ada@example.com', 'Ada'), ('lin@example.com', 'Lin');
INSERT INTO shop.customers (email, full_name)
SELECT lower(email), full_name FROM staging;
COMMIT;

-- 4. Version 2: safe, short changes with a lock timeout
BEGIN;
SET LOCAL lock_timeout = '3s';
ALTER TABLE shop.customers ADD COLUMN tier text NOT NULL DEFAULT 'basic';  -- instant (PG 11+)
ALTER TABLE shop.customers RENAME COLUMN full_name TO display_name;        -- catalog only
COMMIT;

-- 5. Index without blocking writes (must be outside a transaction)
CREATE INDEX CONCURRENTLY orders_customer_id_idx ON shop.orders (customer_id);
```

Walk through it. Step 1 runs the database statements on their own, because neither may be inside a transaction, and connects to the new database with psql's `\c`. Step 2 wraps the whole first version in one transaction: if the `orders` definition had a typo, the schema and `customers` would be rolled back too, leaving nothing half-created. `SET LOCAL` changes `search_path` only until the end of this transaction. Step 3 stages rows in a temporary table and cleans them on the way into the real table; with a real file, a `\copy staging FROM 'file.csv' WITH (FORMAT csv)` would replace the first `INSERT`. The explicit `BEGIN` matters: under psql's autocommit, an `ON COMMIT DROP` table would vanish as soon as the `CREATE` statement finished. Step 4 groups two catalog-only changes, each instant, guarded by a lock timeout so they cannot freeze traffic. Step 5 builds the index concurrently, outside any transaction, so inserts into `orders` continue during the build.

## In real systems

In production applications, DDL is almost never typed by hand. It lives in **versioned migration files** (`V3__add_tier.sql`) applied in order by Flyway or Liquibase at deploy time, and the tool records which versions have run in a table of its own ([[c7-schema-migrations]]). Spring Boot runs Flyway automatically on startup when it is on the classpath. Hibernate's `ddl-auto=update` can generate DDL from entities, but teams turn it off outside prototypes because it cannot express renames, backfills or concurrent index builds, and never drops anything.

Migration review in mature teams focuses on exactly the cost classes in this lesson: does this statement rewrite a large table, does it take `ACCESS EXCLUSIVE` on a hot table, is there a `lock_timeout`, does any statement need to run outside a transaction, and is the application deployed in an order that tolerates both old and new schemas (expand-and-contract)? Linters such as `squawk` automate some of these checks for PostgreSQL migrations. Tests usually start a disposable PostgreSQL (for example with Testcontainers), run all migrations, and use `TRUNCATE ... RESTART IDENTITY CASCADE` between tests to reset data quickly.

## Trade-offs and alternatives

Transactional DDL makes migrations atomic, but holds locks for the whole transaction; long transactions that mix DDL and big data changes trade safety for availability. Splitting a change into several small migrations is safer for traffic but leaves intermediate states that application code must tolerate.

Expand-and-contract avoids long locks and rewrites, but turns one `ALTER` into several deploys and temporary double writes. On small tables, or during a maintenance window, a direct `ALTER COLUMN TYPE` is simpler and perfectly fine. The deciding numbers are table size and how long a table may be blocked.

`TRUNCATE` and `DROP` are fast but coarse and exclusive; `DELETE` is precise and concurrent but slow and leaves bloat. Partitioning offers both at the cost of a more complex schema. Unlogged and temporary tables trade durability and visibility for write speed; `COPY` trades per-row error handling (in 16) for throughput.

## Common mistakes

> [!MISTAKE] Expecting `SET DEFAULT` to fill existing rows
> `ALTER COLUMN status SET DEFAULT 'active'` affects only future inserts. Existing `NULL`s stay `NULL`. Fill them with an `UPDATE`, or use `ADD COLUMN ... DEFAULT`, which does apply to existing rows.

> [!MISTAKE] Running a "quick" ALTER without a lock timeout
> The statement is instant, but waiting for its lock queues all other queries behind it. Always `SET lock_timeout` in migrations against busy tables.

> [!MISTAKE] `CREATE INDEX CONCURRENTLY` inside a migration transaction
> It fails with "cannot run inside a transaction block". Mark that migration non-transactional, and check for an `INVALID` index if a concurrent build failed.

> [!MISTAKE] Assuming CREATE TABLE AS copies keys and indexes
> CTAS copies only column names, types and data. The new table has no primary key, so duplicates can creep in until you add one.

> [!MISTAKE] Server-side COPY with a laptop path
> `COPY t FROM '/Users/me/data.csv'` looks for the file on the database server. Use psql's `\copy` or `COPY FROM STDIN` from a driver.

> [!MISTAKE] Treating `TRUNCATE ... CASCADE` like a scoped delete
> `CASCADE` truncates every table with a foreign key to this one, recursively. Name the tables explicitly instead.

## Interview perspective

**"What is the difference between DELETE, TRUNCATE and DROP?"** A good answer goes beyond "TRUNCATE is faster": DELETE is row-by-row DML with row triggers, a `WHERE` clause, a `ROW EXCLUSIVE` lock and dead tuples for vacuum; TRUNCATE replaces the table's storage under `ACCESS EXCLUSIVE`, skips row triggers, is not MVCC-safe, and *in PostgreSQL* is transactional; DROP removes the table's definition. Mentioning that rollback behaviour differs between databases shows real experience.

**"How would you add a NOT NULL column with a default to a 500-million-row table?"** On PostgreSQL 11+ with a constant default, simply `ADD COLUMN ... NOT NULL DEFAULT ...` — it is catalog-only — with a `lock_timeout`. If the value must be computed per row, add it nullable, backfill in batches, add a `NOT VALID` check, validate it, then `SET NOT NULL`.

**"Can you roll back a schema change?"** In PostgreSQL, yes for almost all DDL, because the catalogs are MVCC tables; name the exceptions (`CREATE/DROP DATABASE`, concurrent index operations, `VACUUM`). Follow-up: the cost is that locks are held until commit.

**"Why is renaming a column dangerous if it is instant?"** Because application code refers to it by name; with rolling deploys old and new code coexist, so use expand-and-contract or a compatibility view.

```quiz
Q: On PostgreSQL 16, which statement rewrites the entire `customers` table?
- [ ] `ALTER TABLE customers ADD COLUMN tier text NOT NULL DEFAULT 'basic'`
- [ ] `ALTER TABLE customers DROP COLUMN phone`
- [x] `ALTER TABLE customers ADD COLUMN token uuid DEFAULT gen_random_uuid()`
- [ ] `ALTER TABLE customers RENAME COLUMN full_name TO display_name`
> `gen_random_uuid()` is volatile, so each existing row needs its own value and the table is rewritten. A constant default has been stored in the catalog since PostgreSQL 11, so the first option is instant; dropping and renaming columns are catalog-only too.
```

```quiz
Q: Inside `BEGIN; TRUNCATE orders; ROLLBACK;` on PostgreSQL, what happens to the rows?
- [ ] They are gone; TRUNCATE commits implicitly
- [x] They are back; TRUNCATE is transactional in PostgreSQL
- [ ] The ROLLBACK fails with an error
- [ ] Only rows inserted in the last transaction are restored
> PostgreSQL keeps the old data file until commit, so rollback restores everything. The implicit-commit behaviour belongs to other databases such as MySQL and Oracle, which is why the first option is a tempting carry-over.
```

```quiz
Q: Which statement fails if placed inside a migration's `BEGIN ... COMMIT`?
- [ ] `CREATE INDEX orders_idx ON orders (placed_at)`
- [ ] `DROP SCHEMA billing CASCADE`
- [x] `CREATE INDEX CONCURRENTLY orders_idx ON orders (placed_at)`
- [ ] `ALTER TABLE orders RENAME TO purchases`
> Concurrent index builds span several transactions internally, so they refuse to run in a transaction block. A plain CREATE INDEX is transactional (but blocks writes while it builds); dropping a schema and renaming are transactional too.
```

```quiz
Q: You run `CREATE TABLE snapshot AS SELECT * FROM customers;`. What does `snapshot` have?
- [ ] The same primary key, indexes and defaults as `customers`
- [x] The same column names, types and current data, but no constraints, defaults or indexes
- [ ] A live view of `customers` that updates automatically
- [ ] Only the structure, with no rows
> CTAS materialises the query result into a plain table. For constraints and indexes use `LIKE ... INCLUDING ALL`; for a live result use a view; for structure only add `WITH NO DATA`.
```

## Practice

1. Create a database `practice` from `template0`, a schema `inv`, and a table `inv.items` with an identity primary key, a unique `sku`, and a `price_cents` column that must be non-negative. Do the schema and table in one transaction, then repeat it with a deliberate typo in the table and confirm the schema was rolled back too.
2. Classify each change as catalog-only, scan, or rewrite, then check by timing it on a table with a million rows (`INSERT INTO ... SELECT g FROM generate_series(1, 1000000) g`): add a nullable column; add `DEFAULT 0 NOT NULL`; add `DEFAULT random()`; change `integer` to `bigint`; `SET NOT NULL`.
3. In two psql windows, start a transaction in window A that runs `SELECT count(*) FROM inv.items;` and stays open. In window B run `ALTER TABLE inv.items ADD COLUMN note text;`, then in a third window try a `SELECT`. Explain what you see, then repeat with `SET lock_timeout = '2s'` in window B.
4. Export `inv.items` to CSV with `\copy`, truncate the table with `RESTART IDENTITY`, and import it back. Then add a row with a negative price to the CSV and observe that the whole import fails.

## Quick revision {#quick-revision}

- Nesting: cluster → databases (isolated; no cross-database joins) → schemas (namespaces; joins and FKs across them work) → tables and indexes.
- `CREATE DATABASE` copies `template1` (use `template0` for a different encoding/locale); no `IF NOT EXISTS`. `DROP DATABASE` cannot target the database you are connected to; `WITH (FORCE)` (PG 13+) kills other sessions. Neither runs in a transaction block.
- `search_path` (default `"$user", public`) resolves unqualified names. PG 15+: ordinary roles cannot create in `public` by default. `DROP SCHEMA` is `RESTRICT` unless `CASCADE`.
- `CREATE TABLE IF NOT EXISTS` never compares definitions. `LIKE ... INCLUDING ALL` copies structure (not FKs). Unquoted names fold to lower case.
- `ALTER TABLE` usually takes `ACCESS EXCLUSIVE`; use `lock_timeout` because a waiting ALTER blocks all later queries.
- Catalog-only: add nullable column, add constant default (PG 11+), drop column, rename, set/drop default, drop not null. Scan: `SET NOT NULL` (skipped with a validated `IS NOT NULL` check, PG 12+). Rewrite: most `TYPE` changes (not binary-coercible ones like widening `varchar`), volatile defaults, `SET LOGGED/UNLOGGED`.
- `SET DEFAULT` does not touch existing rows. `ALTER ... TYPE ... USING expr` converts values.
- `DROP COLUMN` only hides the column; space is reclaimed later; still counts towards 1,600 columns.
- `DELETE`: per row, triggers, `ROW EXCLUSIVE`, dead tuples. `TRUNCATE`: new file, `ACCESS EXCLUSIVE`, no row triggers, not MVCC-safe, `RESTART IDENTITY`, transactional in PG. `DROP TABLE`: removes the table.
- `CREATE INDEX` blocks writes (`SHARE` lock); `CONCURRENTLY` allows writes, cannot run in a transaction, may leave an `INVALID` index.
- Renames are instant and DB-internal references follow (OIDs), but application SQL breaks; indexes/constraints keep old names.
- Temp tables: per session, `ON COMMIT PRESERVE ROWS | DELETE ROWS | DROP`, not autovacuumed, trouble with transaction pooling. Unlogged: no WAL, emptied after crash, not on standbys.
- CTAS copies names, types and rows only; `WITH NO DATA` for structure; prefer it to `SELECT INTO`.
- `COPY` file paths are on the server (needs `pg_read/write_server_files`); `\copy` / `FROM STDIN` are client-side. All-or-nothing in PG 16.
- Almost all DDL is transactional (catalogs use MVCC); exceptions: create/drop database and tablespace, concurrent index operations, `VACUUM`, `ALTER SYSTEM`. Locks are held until commit.

## Key takeaways {#key-takeaways}

- DDL defines the containers — databases, schemas, tables, columns, indexes — and in PostgreSQL almost all of it can run inside a transaction and be rolled back.
- For every schema change, ask three questions: does it only touch the catalog, scan the table, or rewrite it; what lock does it take; and can it run inside a transaction?
- A fast statement can still cause an outage by waiting for its lock; `lock_timeout` and short DDL transactions prevent that.
- `DELETE`, `TRUNCATE` and `DROP` differ in scope, locking, triggers and MVCC visibility, not just speed.
- Changes that the database handles instantly, such as renames and drops, can still break application code, so deploy schema and code in a compatible order.
- Bulk work has dedicated tools: `COPY` for loading and exporting, CTAS for snapshots, and temporary or unlogged tables for data you can afford to lose.
