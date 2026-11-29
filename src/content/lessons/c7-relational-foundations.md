---
summary: Almost every backend stores its important data in a relational database and talks to it in SQL. You will learn what the relational model is and why it beats files and spreadsheets for shared data, how SQL is organised, how PostgreSQL differs from the SQL standard, how a PostgreSQL server is structured and installed, and how to find your way around with psql, pgAdmin, databases, schemas and the search_path.
difficulty: beginner
minutes: 70
objectives:
  - Explain the relational model (relations, tuples, attributes, domains) and how SQL tables differ from it
  - Compare a relational database management system with files and spreadsheets for concurrent, long-lived data
  - Classify SQL statements into DDL, DML, DQL, DCL and TCL and predict which can be rolled back in PostgreSQL
  - Describe PostgreSQL's client/server architecture, from cluster to backend process
  - Use psql meta-commands to connect, inspect objects and run scripts, and resolve table names through the search_path
---

## Introduction

An online shop has customers, products and orders. On day one you could keep them in a few CSV files. By day thirty, two web servers are writing orders at the same moment, a report needs "total spent per customer last month", a product was deleted while an order still referred to it, and the server crashed halfway through writing a file. Every one of those situations is a bug waiting to happen, and every one of them is a problem that **relational databases** were designed to solve decades ago.

A relational database stores data as tables with declared structure and rules, lets many clients read and change it at once without corrupting it, survives crashes without losing committed changes, and answers questions you did not anticipate when you designed it — all through one language, **SQL**. **PostgreSQL** (often "Postgres") is an open-source relational database that has been developed since 1986 and is one of the most widely used databases for new backend systems. This track uses PostgreSQL 16; where behaviour changed in a recent version, the lesson says so.

This first lesson is the map. It explains the ideas behind relational databases, how SQL is organised, how PostgreSQL is built and installed, and the tools you will use every day. The SQL statements themselves are taught properly in the lessons that follow, starting with [[c7-sql-syntax-types]].

## Before you start

You do not need prior database experience. It helps to be comfortable with:

- **A terminal** — running commands, changing directory and setting environment variables.
- **Basic programming ideas** — values, types and the idea that two programs can run at the same time. If you have done the Java track, [[c6-http-clients]] shows the kind of backend service that sits in front of a database.

## The intuition

Picture a well-run library. Every book has a catalogue card with the same fields: title, author, year, shelf. The catalogue does not care in which order the cards are stored; you find books by asking for properties ("all books by this author after 1990"). There are rules: a card cannot list a shelf that does not exist. Many librarians can update the catalogue at once, and if one of them is interrupted halfway through re-shelving a section, the catalogue is never left half-changed.

A relational database is that catalogue. The **tables** are drawers of cards with a fixed set of fields. **SQL** is the way you ask for cards by their properties instead of by position. **Constraints** are the rules. **Transactions** are the guarantee that a change either happens completely or not at all. The analogy stops working at scale: a database answers questions over millions of rows in milliseconds by using indexes and a query planner, which no human librarian could do.

## What SQL Is {#c7-sql-intro}

**SQL** (Structured Query Language, pronounced "ess-cue-ell" or "sequel") is the standard language for defining, querying and changing data in relational databases. It grew out of IBM research in the 1970s, became an ANSI standard in 1986 and an ISO standard in 1987, and has been revised many times since; the current edition is SQL:2023 (ISO/IEC 9075).

The defining feature of SQL is that it is **declarative**: you describe *what* result you want, not *how* to compute it. Compare a loop in a general-purpose language with the equivalent SQL:

```python title="orders.py"
orders = [
    {"customer": "ana", "total": 40},
    {"customer": "ben", "total": 15},
    {"customer": "ana", "total": 25},
]
totals = {}
for order in orders:
    if order["total"] >= 20:
        totals[order["customer"]] = totals.get(order["customer"], 0) + order["total"]
print(totals)
```

```output
{'ana': 65}
```

```sql title="Equivalent SQL"
SELECT customer, sum(total) AS spent
FROM orders
WHERE total >= 20
GROUP BY customer;
```

```output
 customer | spent
----------+-------
 ana      |    65
(1 row)
```

The Python version decides the order of the loop, the data structure for grouping and how each record is visited. The SQL version only states the filter, the grouping and the result columns. The database's **query planner** decides how to run it: scan the whole table or use an index, group with a hash table or by sorting. That is why the same query can stay fast as the table grows from three rows to three hundred million — the planner chooses a different strategy, and your code does not change. You will see how the planner thinks in [[c7-explain]].

Three more properties shape how you write SQL:

- **It works on sets of rows.** A `WHERE` clause filters every row of a table at once; an `UPDATE` changes every matching row in one statement. Thinking row by row, as you would in a loop, leads to slow code that issues one query per row.
- **Results have no order unless you ask for one.** Without `ORDER BY`, the database may return rows in any order, and the order can change between runs.
- **Keywords are case-insensitive.** `SELECT`, `select` and `Select` are the same. Writing keywords in capitals is a convention that makes queries easier to scan.

SQL is not one exact language. Every database implements the standard partly and adds its own features, called a **dialect**. The section on [[c7-sql-vs-postgresql|Standard SQL vs PostgreSQL]] covers what that means in practice.

## RDBMS vs Files & Spreadsheets {#c7-rdbms}

A **Relational Database Management System (RDBMS)** is the software that stores relational data and enforces its rules: it accepts SQL from clients, manages the files on disk, controls concurrent access, and recovers after crashes. PostgreSQL, MySQL, Oracle Database, Microsoft SQL Server and SQLite are all RDBMSs. The question beginners reasonably ask is why you need one at all, when a CSV file or a spreadsheet can hold a table.

The answer is not storage; it is the guarantees around storage. Consider what happens with a plain file when two web servers append orders at the same time, or when one of them crashes mid-write:

| Concern | Files (CSV, JSON) | Spreadsheet | RDBMS |
|---|---|---|---|
| Structure | Whatever the writer produced | Loose; any cell can hold anything | Declared column types; wrong types rejected |
| Rules between data | Enforced by every program, or not at all | Formulas, easily overwritten | Constraints (keys, foreign keys, checks) enforced on every write |
| Concurrent writers | Interleaved or lost writes unless you build locking | Usually one editor, or simple cell-level merging | Transactions isolate concurrent clients |
| Crash halfway through | Partially written file | Depends on autosave | Committed changes survive; uncommitted ones vanish |
| Ad-hoc questions | Write a program per question | Good for small manual analysis | Any question in one SQL query |
| Size | Must read the whole file to search | Practical limits around a million rows | Indexes find rows among billions |
| Access control | File permissions only | Share or don't share | Per-table and per-column privileges, roles |

Those guarantees have a name: **ACID** — atomicity (all or nothing), consistency (rules always hold), isolation (concurrent transactions do not see each other's half-finished work) and durability (committed means saved). PostgreSQL provides durability with a **write-ahead log (WAL)**: every change is recorded in a sequential log and flushed to disk before the commit is acknowledged, so after a crash the server replays the log to reach a consistent state. ACID is taught in depth in [[c7-acid]].

None of this makes files or spreadsheets wrong. A spreadsheet is the right tool for a one-person budget; a CSV file is a good format for exporting data; log files are appended by one writer and read in order. Reach for an RDBMS when data is **shared** by several programs or users, **long-lived**, **related** (orders refer to customers), or **valuable enough** that a lost or half-written update is unacceptable — which describes the core data of almost every backend.

> [!NOTE] SQLite is an RDBMS too
> SQLite is a relational database stored in a single file and linked into your program as a library, with no separate server. It provides transactions and SQL, but it is designed for one application at a time on one machine (phones, desktop apps, tests). PostgreSQL is a server that many applications on many machines connect to.

## Relations, Tuples, Attributes & Domains {#c7-relational-model}

The **relational model** is the mathematical theory behind relational databases, published by Edgar F. Codd at IBM in 1970. It describes data as **relations** and defines operations on them. You do not need the mathematics to use SQL, but knowing the vocabulary explains why SQL behaves the way it does, and interviewers and documentation use these words.

The four core terms, and their everyday SQL names:

| Relational model | SQL name | Meaning | Example |
|---|---|---|---|
| **Relation** | Table | A named set of tuples sharing the same attributes | `customers` |
| **Tuple** | Row | One fact: a set of attribute values | `(1, 'Ana', 'ana@example.com')` |
| **Attribute** | Column | A named property each tuple has | `email` |
| **Domain** | Data type (plus constraints) | The set of values an attribute may take | `text` that contains `@` |

A small `customers` relation:

| id | name | email |
|---|---|---|
| 1 | Ana | ana@example.com |
| 2 | Ben | ben@example.com |

Its **heading** is the set of attributes `{id, name, email}`, each paired with a domain. Its **body** is the set of tuples. The number of attributes is the **degree** (3) and the number of tuples is the **cardinality** (2).

### Rules that follow from "a relation is a set"

Because a relation is a *set* of tuples, the model says three things that surprise people coming from spreadsheets:

1. **No duplicate tuples.** A set cannot contain the same element twice. Every relation therefore has at least one **key** — a set of attributes whose values identify a tuple uniquely. Here `id` is a key, and `email` might be another.
2. **No order of tuples.** "The first customer" has no meaning in the model. Order is something you request when presenting results.
3. **No order of attributes.** Attributes are identified by name, not position.

Each value must also be **atomic** with respect to its domain: one value per attribute per tuple, not a list of phone numbers crammed into a cell. This is the basis of first normal form ([[c7-first-normal-form]]).

### Where SQL departs from the model

SQL tables are close to relations but not identical, and the differences cause real bugs:

- **Duplicates are allowed.** A table without a primary key or unique constraint can hold two identical rows, and a query can return duplicates. Formally a SQL table is a **bag** (multiset), not a set. That is why `SELECT DISTINCT` exists, and why every table should have a primary key.
- **Columns have a position.** `SELECT *` and `INSERT INTO t VALUES (...)` without a column list rely on column order, which breaks when a column is added. Name columns explicitly.
- **`NULL` exists.** SQL uses `NULL` to mean "unknown or missing", which is not a value in any domain. Comparisons with `NULL` produce *unknown* rather than true or false, giving SQL three-valued logic; `NULL = NULL` is not true. This is covered in [[c7-is-null]].

Finally, the model defines operations that take relations and produce new relations — selection (filter rows), projection (choose columns), join (combine relations), union and difference. Because every result is itself a relation, operations compose: the output of one query can be the input of another. SQL's `WHERE`, column list, `JOIN`, `UNION` and `EXCEPT` are direct descendants of these operations ([[c7-joins]]).

## DDL, DML, DQL, DCL & TCL {#c7-sql-sub-languages}

SQL statements are traditionally grouped into **sub-languages** by what they act on. The grouping is a teaching and documentation convention, not something the database enforces, but it helps you reason about what a statement can affect and who should be allowed to run it.

| Group | Stands for | Acts on | Main statements |
|---|---|---|---|
| **DDL** | Data Definition Language | Structure: tables, schemas, indexes | `CREATE`, `ALTER`, `DROP`, `TRUNCATE`, `COMMENT` |
| **DML** | Data Manipulation Language | Rows | `INSERT`, `UPDATE`, `DELETE`, `MERGE` |
| **DQL** | Data Query Language | Reading rows | `SELECT` |
| **DCL** | Data Control Language | Permissions | `GRANT`, `REVOKE` |
| **TCL** | Transaction Control Language | Transactions | `BEGIN`, `COMMIT`, `ROLLBACK`, `SAVEPOINT` |

A short script uses all five:

```sql title="sublanguages.sql"
-- DDL: define structure
CREATE TABLE products (
    id    integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name  text    NOT NULL,
    price numeric(10, 2) NOT NULL CHECK (price >= 0)
);

-- TCL + DML: change rows as one unit
BEGIN;
INSERT INTO products (name, price) VALUES ('Keyboard', 49.00), ('Mouse', 19.50);
UPDATE products SET price = price * 0.9 WHERE name = 'Keyboard';
COMMIT;

-- DQL: read
SELECT name, price FROM products ORDER BY price;

-- DCL: allow a reporting role to read, but not change, products
GRANT SELECT ON products TO reporting;
```

```output
   name   | price
----------+-------
 Mouse    | 19.50
 Keyboard | 44.10
(2 rows)
```

(The `GRANT` assumes a role called `reporting` already exists; roles and privileges are covered later in this track.)

### Classification has grey areas

- **`SELECT` is often counted as DML.** The SQL standard groups data-reading and data-changing statements together; "DQL" is a common teaching label. Both conventions appear in books and interviews.
- **`TRUNCATE`** removes all rows, which sounds like DML, but it works by replacing the table's storage rather than deleting row by row, so it is usually listed as DDL.
- **`MERGE`** (insert, update or delete depending on whether a match exists) is standard SQL and arrived in PostgreSQL 15.

### Why the grouping matters in PostgreSQL

The groups map onto real decisions. **Privileges**: application accounts usually get DML and DQL on their tables, migration tooling gets DDL, and only administrators run DCL. **Review**: DDL in production changes the shape of data for every client and often takes strong locks, so it goes through migrations. **Transactions**: in many databases (Oracle, MySQL) DDL statements commit implicitly, so you cannot roll back a `CREATE TABLE`. PostgreSQL is different: almost all DDL is **transactional**, so this works:

```sql title="Transactional DDL in PostgreSQL"
BEGIN;
CREATE TABLE tmp_import (line text);
ALTER TABLE products ADD COLUMN sku text;
ROLLBACK;
-- Neither tmp_import nor the sku column exists now
```

That property makes schema migrations safer: a migration that fails halfway leaves no partial changes. The exceptions are a few statements that cannot run inside a transaction block, such as `CREATE DATABASE`, `DROP DATABASE` and `CREATE INDEX CONCURRENTLY`.

## Standard SQL vs PostgreSQL Dialect {#c7-sql-vs-postgresql}

The SQL standard defines a core language and many optional features. **PostgreSQL's dialect** is the version of SQL PostgreSQL actually accepts: it conforms to most of the core standard (the documentation lists the features it supports), implements many optional features, and adds extensions of its own. Knowing which is which helps when you read code written for another database, port queries, or decide whether to use a convenient PostgreSQL-only feature.

### Where PostgreSQL follows the standard closely

Joins, subqueries, common table expressions (`WITH`), window functions, `CASE`, `CAST(x AS type)`, `GENERATED ... AS IDENTITY` columns, `FETCH FIRST n ROWS ONLY`, `MERGE` (from version 15) and transactions behave as the standard describes. PostgreSQL also follows the standard where some other databases do not: strings use single quotes (`'text'`) and identifiers use double quotes (`"Order"`), and an empty string is not the same as `NULL` (Oracle treats them as equal).

### Common PostgreSQL extensions

| PostgreSQL feature | Standard (or portable) alternative |
|---|---|
| `value::integer` cast shorthand | `CAST(value AS integer)` |
| `LIMIT 10 OFFSET 20` | `OFFSET 20 ROWS FETCH FIRST 10 ROWS ONLY` |
| `ILIKE` (case-insensitive `LIKE`) | `lower(col) LIKE lower(pattern)` |
| `INSERT ... RETURNING id` | No direct standard equivalent |
| `INSERT ... ON CONFLICT DO UPDATE` (upsert) | `MERGE` |
| `SELECT DISTINCT ON (col)` | Window function with `row_number()` |
| `serial` / `bigserial` pseudo-types | `GENERATED ... AS IDENTITY` |
| `jsonb`, arrays, ranges, `text` without length | `varchar(n)`; JSON support varies |

`serial` is worth singling out: it is older PostgreSQL shorthand for an integer column with a sequence default. New schemas should use the standard identity columns ([[c7-identity-columns]]).

### Identifier case folding

One difference regularly confuses people. The standard says unquoted identifiers are folded to **upper case**; PostgreSQL folds them to **lower case**. So `CREATE TABLE Orders` creates a table named `orders`, and `SELECT * FROM ORDERS` finds it. But a quoted identifier keeps its exact case: a tool that created `"Orders"` forces you to write `"Orders"` with quotes forever. Use lower-case, unquoted, `snake_case` names to avoid the issue.

### Should you write portable SQL?

Rarely worth it for its own sake. Applications seldom switch databases, and PostgreSQL's extensions (`RETURNING`, `ON CONFLICT`, `jsonb`) remove real round trips and code. A reasonable rule: prefer the standard form when it is equally clear (`CAST`, identity columns, `FETCH FIRST`), and use PostgreSQL features where they make the code simpler or faster, knowingly.

## PostgreSQL Client/Server Architecture {#c7-postgresql-architecture}

PostgreSQL uses a **client/server architecture**: the database runs as a separate server program that owns the data files, and applications are **clients** that connect to it over a network protocol and send SQL. Your Spring Boot service, the `psql` terminal, pgAdmin and a reporting tool are all clients; none of them read the data files directly. This is the main structural difference from SQLite, where the database code runs inside your program.

### The pieces

```mermaid title="PostgreSQL processes and memory"
flowchart LR
    C1["Client: app (JDBC)"] --> PM["postmaster (listens on 5432)"]
    C2["Client: psql"] --> PM
    PM -->|forks| B1["backend process 1"]
    PM -->|forks| B2["backend process 2"]
    B1 --> SB["shared buffers (memory)"]
    B2 --> SB
    SB --> DF["data files"]
    B1 --> WAL["WAL buffers then WAL files"]
    BG["background processes: checkpointer, bgwriter, walwriter, autovacuum"] --> SB
```

- **The postmaster** is the first server process (the executable is called `postgres`). It listens for connections, by default on TCP port **5432** and on a Unix-domain socket, and supervises everything else.
- **One backend process per connection.** When a client connects and authenticates, the postmaster **forks** a new operating-system process dedicated to that client. That backend parses, plans and executes every query for that connection until it disconnects. This is why each PostgreSQL connection costs several megabytes of memory and why applications use connection pools ([[c7-connection-pooling]]) instead of opening hundreds of connections.
- **Shared memory.** All backends share a cache of table and index pages called **shared buffers**, plus WAL buffers and lock tables. A query first looks for a page in shared buffers and reads from disk only on a miss.
- **Background processes** do maintenance: the **checkpointer** periodically writes changed pages to the data files, the **background writer** trickles dirty pages out ahead of time, the **WAL writer** flushes the log, and the **autovacuum launcher** starts workers that clean up old row versions ([[c7-autovacuum]]).

### What happens when you run a query

Suppose your application sends `SELECT name FROM customers WHERE id = 7`:

1. The client library (for Java, the PostgreSQL JDBC driver) sends the text over the connection using PostgreSQL's wire protocol.
2. The client's backend **parses** the text into a tree, checking syntax.
3. It **analyses** the tree: resolves `customers` to a real table using the search_path, checks that `name` exists and that you have privileges.
4. The **planner** chooses an execution strategy — for example an index scan on the primary key — using table statistics.
5. The **executor** runs the plan, reading pages through shared buffers.
6. Result rows are sent back to the client, which converts them into Java values.

A change (`UPDATE`) adds steps: the backend writes a new row version, records the change in the WAL, and at `COMMIT` waits until the WAL record is flushed to disk before replying. The data file itself may be updated much later by the checkpointer; the WAL is what makes the commit durable.

## Installation, Cluster & Database Initialization {#c7-installation-cluster}

Installing PostgreSQL means getting the server programs onto a machine and then **initialising a database cluster** for them to manage. The word "cluster" here does not mean several machines. In PostgreSQL, a **database cluster** is one data directory, managed by one running server, containing a collection of databases. One machine can run several clusters (for example two major versions) on different ports.

### Ways to install

| Method | Typical command | Notes |
|---|---|---|
| Docker | `docker run --name pg -e POSTGRES_PASSWORD=secret -p 5432:5432 -d postgres:16` | Easiest for development; data lives in the container unless you mount a volume |
| macOS | `brew install postgresql@16` or Postgres.app | Homebrew prints how to start it as a service |
| Debian/Ubuntu | `sudo apt install postgresql` | Creates and starts a cluster automatically; managed with `pg_ctlcluster` |
| Windows | Installer from the PostgreSQL website (built by EDB) | Includes pgAdmin; asks for the `postgres` password |
| Managed cloud | Amazon RDS, Google Cloud SQL, Azure, Neon, and others | No installation; you get a host, port and credentials |

For learning, Docker is the least intrusive: one command, and `docker rm -f pg` removes everything. Add `-v pgdata:/var/lib/postgresql/data` to keep data across container recreation.

### Initialising a cluster by hand

Package installers usually run initialisation for you. Doing it once by hand shows what is happening:

```bash title="Terminal"
# Create a new, empty cluster in ./pgdata, owned by the current OS user
initdb -D ./pgdata --encoding=UTF8 --locale=en_US.UTF-8
# Start a server for that cluster, logging to a file
pg_ctl -D ./pgdata -l server.log start
# Create a database and connect to it
createdb shop
psql shop
```

`initdb` creates the data directory and inside it:

- the configuration files **`postgresql.conf`** (server settings such as `port`, `shared_buffers`, `listen_addresses`) and **`pg_hba.conf`** (host-based authentication: which users may connect from which addresses with which method);
- the system catalogs that describe every table, type and function;
- three databases: **`postgres`**, an empty default database to connect to; **`template1`**, which `CREATE DATABASE` copies by default (anything you add to it appears in every new database); and **`template0`**, a pristine template that should never be modified;
- a **superuser role** with the same name as the operating-system user who ran `initdb` (the Docker image and Linux packages name it `postgres`).

`pg_ctl` starts, stops and reloads the server; `pg_ctl -D ./pgdata stop` shuts down cleanly. After editing `postgresql.conf`, some settings need a reload (`pg_ctl reload` or `SELECT pg_reload_conf();`) and others, such as `shared_buffers`, need a restart.

> [!WARNING] Default network exposure
> By default the server listens only on `localhost` (`listen_addresses = 'localhost'`). The Docker image listens on all interfaces inside the container, and `-p 5432:5432` publishes it on every interface of your machine. Never run a database reachable from the internet with a weak password; bind to `127.0.0.1:5432:5432` on a laptop.

### Databases inside a cluster

A cluster holds many **databases**, and they are strongly separated: a connection is made to exactly one database, and a query cannot join tables from two databases. Roles (users) and some settings are shared across the cluster. In practice, each application typically gets its own database, often in its own cluster on a managed service. The next level down — schemas — is covered in [[c7-database-schema-search-path|Database, Schema & search_path]].

## Getting Started & Demo Database {#c7-get-started-demo-db}

Learning SQL needs data to query. A **demo database** is a small, realistic dataset you can load, explore and break freely. Several public ones exist — the "DVD rental" sample used by many tutorials, and the airline-bookings "demo" database published by Postgres Professional — but downloading isn't necessary. A short script gives you a database whose every row you understand, and it is the one the next lessons build on.

### Create the database

Connect as a superuser (with Docker: `docker exec -it pg psql -U postgres`) and run:

```sql title="psql"
CREATE DATABASE shop;
\c shop
```

`\c shop` is a psql command that reconnects to the new database; it is explained in the next section.

### Load the schema and data

Save this as `shop.sql`:

```sql title="shop.sql"
CREATE TABLE customers (
    id         integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name       text NOT NULL,
    email      text NOT NULL UNIQUE,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE products (
    id    integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name  text NOT NULL,
    price numeric(10, 2) NOT NULL CHECK (price >= 0)
);

CREATE TABLE orders (
    id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id integer NOT NULL REFERENCES customers (id),
    product_id  integer NOT NULL REFERENCES products (id),
    quantity    integer NOT NULL CHECK (quantity > 0)
);

INSERT INTO customers (name, email) VALUES
    ('Ana', 'ana@example.com'),
    ('Ben', 'ben@example.com'),
    ('Chloe', 'chloe@example.com');

INSERT INTO products (name, price) VALUES
    ('Keyboard', 49.00), ('Mouse', 19.50), ('Monitor', 189.99);

INSERT INTO orders (customer_id, product_id, quantity) VALUES
    (1, 1, 1), (1, 2, 2), (2, 3, 1);
```

Run it from psql with `\i shop.sql`, or from the shell with `psql -d shop -f shop.sql`.

### A first look

```sql title="psql"
SELECT c.name, p.name AS product, o.quantity, p.price * o.quantity AS line_total
FROM orders o
JOIN customers c ON c.id = o.customer_id
JOIN products p ON p.id = o.product_id
ORDER BY c.name, product;
```

```output
 name | product  | quantity | line_total
------+----------+----------+------------
 Ana  | Keyboard |        1 |      49.00
 Ana  | Mouse    |        2 |      39.00
 Ben  | Monitor  |        1 |     189.99
(3 rows)
```

Chloe has no orders, so an inner join leaves her out; [[c7-joins]] shows how an outer join keeps her. Now try to break a rule:

```sql title="psql"
INSERT INTO orders (customer_id, product_id, quantity) VALUES (99, 1, 1);
```

```output
ERROR:  insert or update on table "orders" violates foreign key constraint "orders_customer_id_fkey"
DETAIL:  Key (customer_id)=(99) is not present in table "customers".
```

This is the RDBMS advantage from earlier, made concrete: no program had to check that customer 99 exists; the database refused the row. (These outputs were written from PostgreSQL 16's documented behaviour and formats; the environment used to write this lesson had no server to run them.)

## psql Essentials {#c7-psql}

**psql** is PostgreSQL's official interactive terminal client. It sends SQL to the server and prints results, and it adds **meta-commands** — commands starting with a backslash that psql handles itself, mostly by running catalog queries for you. It is installed with every PostgreSQL server and client package, works over SSH on any server, and is scriptable, so it is worth learning even if you prefer a graphical tool.

### Connecting

```bash title="Terminal"
psql -h localhost -p 5432 -U app -d shop
# Or with a connection URI
psql "postgresql://app@localhost:5432/shop"
```

Each option has a default: host is the local Unix socket, port 5432, user is your operating-system user name, and database is the same as the user name. Environment variables `PGHOST`, `PGPORT`, `PGUSER` and `PGDATABASE` set those defaults. Avoid putting the password in the command; psql prompts for it, or reads it from a `~/.pgpass` file with permissions `0600`.

Once connected, the prompt shows the database name: `shop=>` for an ordinary user and `shop=#` for a superuser. A statement runs only when you end it with `;`. If you press Enter without one, the prompt changes to `shop->` to show it is waiting for more input — the most common "psql is stuck" confusion.

### Meta-commands you will use daily

| Command | What it does |
|---|---|
| `\?` / `\h SELECT` | Help for meta-commands / syntax help for a SQL statement |
| `\l` | List databases in the cluster |
| `\c dbname` | Connect to another database |
| `\conninfo` | Show which database, user, host and port you are connected to |
| `\dn` | List schemas |
| `\dt` / `\dt *.*` | List tables in the search_path / in all schemas |
| `\d orders` | Describe a table: columns, types, indexes, constraints |
| `\du` | List roles |
| `\df` | List functions |
| `\x` | Toggle expanded output (one column per line), useful for wide rows |
| `\timing` | Show how long each statement takes |
| `\i file.sql` | Run commands from a file |
| `\e` | Edit the last query in your `$EDITOR` |
| `\copy` | Copy between a table and a file on the *client* machine |
| `\q` | Quit |

Adding `+` gives more detail, for example `\dt+` shows table sizes. `\d orders` on the demo database prints something like:

```output
                         Table "public.orders"
   Column    |  Type   | Collation | Nullable |           Default
-------------+---------+-----------+----------+------------------------------
 id          | integer |           | not null | generated always as identity
 customer_id | integer |           | not null |
 product_id  | integer |           | not null |
 quantity    | integer |           | not null |
Indexes:
    "orders_pkey" PRIMARY KEY, btree (id)
Check constraints:
    "orders_quantity_check" CHECK (quantity > 0)
Foreign-key constraints:
    "orders_customer_id_fkey" FOREIGN KEY (customer_id) REFERENCES customers(id)
    "orders_product_id_fkey" FOREIGN KEY (product_id) REFERENCES products(id)
```

Notice that the primary key created an index automatically, but the foreign key columns have none — a fact that matters for join performance later ([[c7-indexes]]).

### Scripting

psql runs non-interactively too: `psql -d shop -c "SELECT count(*) FROM orders"` runs one command; `-f file.sql` runs a file; `-v ON_ERROR_STOP=1` makes a script stop at the first error instead of carrying on (always use it in deploy scripts); `-A -t` prints unaligned output without headers, convenient for shell scripts. `\copy orders TO 'orders.csv' CSV HEADER` exports data to a file on your machine, unlike SQL `COPY`, which reads and writes files on the *server*.

## pgAdmin 4 & Database GUI Tools {#c7-pgadmin}

**pgAdmin 4** is the most widely used open-source graphical administration tool for PostgreSQL, developed by the pgAdmin project. It runs either as a desktop application or as a web application in your browser, and is bundled with the Windows installer. A **GUI tool** like it shows the structure of your databases as a tree, lets you edit data in grids, and visualises query plans — things that are slower to read in a terminal.

### What pgAdmin offers

- **Object browser.** A tree of servers → databases → schemas → tables, columns, indexes, functions and roles. Right-clicking an object shows its `CREATE` statement, its properties or its data.
- **Query Tool.** An editor with autocomplete, multiple result tabs, query history and export to CSV.
- **Graphical EXPLAIN.** Shows a query plan as a diagram, highlighting expensive nodes — a friendly way to start reading plans.
- **Dashboards.** Live sessions, locks and transactions per second.
- **Admin tasks.** Backup and restore through dialogs (they call `pg_dump` and `pg_restore`), role management and maintenance commands.

To connect, you register a server with host, port, maintenance database (usually `postgres`), user and password. With the Docker setup above, the host is `localhost` from a desktop pgAdmin; from a pgAdmin container on the same Docker network it is the database container's name.

### Other tools

| Tool | Notes |
|---|---|
| **DBeaver** (Community edition free) | Works with many databases; popular in mixed environments |
| **DataGrip** (JetBrains, commercial) | Strong SQL editing and refactoring; also built into IntelliJ IDEA Ultimate |
| **VS Code extensions** | Lightweight querying inside the editor |
| **psql** | Always available, scriptable, works over SSH |

### When to use which

Use a GUI to explore an unfamiliar schema, edit a few rows during development, or read a complex plan. Use psql and SQL files for anything repeatable: schema changes belong in migration files under version control, not in clicks. A GUI also makes dangerous actions easy — an edited cell in a data grid against a production connection is an unreviewed `UPDATE`. Many teams give GUI tools read-only credentials for production and colour-code production connections.

## Database, Schema & search_path {#c7-database-schema-search-path}

PostgreSQL organises objects in a three-level hierarchy: a **cluster** contains **databases**, a database contains **schemas**, and a schema contains tables, views, functions, sequences and types. A **schema** is a namespace inside a database: two schemas can each have a table called `orders`, and their full names `sales.orders` and `archive.orders` differ. The **search_path** is the setting that decides which schemas PostgreSQL looks in when you write a name without a schema.

```mermaid title="Object hierarchy"
flowchart TD
    CL["Cluster (one server, one data directory)"] --> DB1["database: shop"]
    CL --> DB2["database: postgres"]
    DB1 --> S1["schema: public"]
    DB1 --> S2["schema: sales"]
    DB1 --> S3["pg_catalog (system)"]
    S1 --> T1["table: customers"]
    S2 --> T2["table: orders"]
```

### Database versus schema

The two levels differ in how separate they are. Databases are **isolated**: one connection works in one database, and a query cannot reference a table in another. Schemas are **namespaces**: one connection can use objects from any schema in its database, and a single query can join `sales.orders` with `public.customers`. So use separate databases for unrelated applications, and schemas to organise one application's objects, to separate tenants that need cross-tenant queries, or to keep extensions apart.

(MySQL uses "schema" and "database" as synonyms; in PostgreSQL they are different things, which surprises people who switch.)

Every new database has a schema called **`public`**, and system objects live in **`pg_catalog`** and `information_schema`.

```sql title="psql"
CREATE SCHEMA sales;
CREATE TABLE sales.orders (id integer PRIMARY KEY, total numeric(10, 2));
CREATE TABLE public.orders_note (txt text);
```

### How the search_path resolves names

When you write `SELECT * FROM orders`, PostgreSQL must decide which schema's `orders` you mean. It walks the search_path in order and uses the **first** schema containing an object with that name. The default is:

```sql title="psql"
SHOW search_path;
```

```output
   search_path
-----------------
 "$user", public
(1 row)
```

`"$user"` means "a schema with the same name as the current role, if it exists"; it is skipped otherwise. So for a user `app` with no `app` schema, unqualified names resolve in `public`. `pg_catalog` is always searched too — first, unless you list it explicitly — which is how `now()` and built-in types are found without qualification.

New objects created without a schema go into the **first existing schema** in the search_path. Changing the path changes resolution:

```sql title="psql"
SET search_path TO sales, public;
SELECT * FROM orders;        -- now means sales.orders
CREATE TABLE refunds (id integer);  -- created in sales
```

`SET` lasts for the session. To make it permanent for a role or database, use `ALTER ROLE app SET search_path = sales, public;` or `ALTER DATABASE shop SET search_path = ...;`, which apply to new connections.

### Security: the public schema

Before **PostgreSQL 15**, every role could create objects in `public`. That allowed a classic attack: a low-privilege user creates a function or table in `public` with the same name as one another user expects, and because of the search_path the victim's queries resolve to the attacker's object. From PostgreSQL 15, `CREATE` on `public` is no longer granted to everyone, and the schema is owned by the database owner. Databases upgraded from older versions keep the old permissions unless changed. Recommended practice: give each application its own schema owned by its role, set its search_path explicitly, and schema-qualify names in security-sensitive functions.

> [!TIP] When in doubt, qualify
> In migration scripts and functions, write `sales.orders` instead of relying on the search_path. The script then behaves the same whichever role or connection runs it.

## In real systems

A typical Spring Boot service on PostgreSQL connects with a JDBC URL such as `jdbc:postgresql://db.internal:5432/shop?currentSchema=orders`, through a connection pool, as a role that owns its schema and has no superuser rights. Schema changes are written as SQL migration files (Flyway or Liquibase) and applied as DDL inside transactions, which PostgreSQL's transactional DDL makes safe. Engineers use psql for quick checks on servers and for scripts in CI pipelines, and pgAdmin or DataGrip locally to explore schemas and plans. Production databases are usually managed services, so "installation" means choosing a version and size, while `postgresql.conf` settings are changed through the provider's parameter groups.

## Common mistakes

> [!MISTAKE] Forgetting the semicolon in psql
> The prompt changes from `shop=>` to `shop->` and nothing happens. psql is waiting for the end of the statement. Type `;` and press Enter, or `\r` to clear the buffer.

- **Expecting rows in insertion order.** Without `ORDER BY`, order is not guaranteed and can change after updates or as the table grows.
- **Creating `"CamelCase"` identifiers.** Quoted names keep their case and must be quoted forever. Use unquoted `snake_case`.
- **Confusing `COPY` and `\copy`.** `COPY ... TO 'file'` writes on the database server and needs special privileges; `\copy` writes on your machine.
- **Tables without primary keys.** SQL allows duplicate rows; a table without a key cannot reliably identify a row to update or delete.
- **Everything in `public` as a superuser.** Use an application role with only the privileges it needs and its own schema.
- **Treating MySQL "schema" as PostgreSQL "schema".** In PostgreSQL a schema is a namespace inside a database, and databases cannot be joined.

## Interview perspective

**"Why use a relational database instead of files?"** Talk about guarantees, not storage: declared structure, constraints enforced on every write, transactions that isolate concurrent writers, durability through the WAL, and ad-hoc queries over indexes.

**"What is the difference between a relation and a SQL table?"** A relation is a set: no duplicates, no row or column order, no `NULL`. SQL tables are bags with ordered columns and `NULL`, which is why primary keys, `DISTINCT` and explicit column lists matter.

**"Can you roll back a `CREATE TABLE`?"** In PostgreSQL, yes — DDL is transactional, except statements like `CREATE DATABASE` and `CREATE INDEX CONCURRENTLY`. In MySQL and Oracle, DDL commits implicitly.

**"Why does each PostgreSQL connection cost so much?"** Each connection is a separate backend process forked by the postmaster, with its own memory. That is why applications use a pool of a few dozen connections.

**"How does PostgreSQL find the table in `SELECT * FROM orders`?"** It walks the search_path (`"$user", public` by default, with `pg_catalog` implicitly first) and uses the first schema containing `orders`.

## Practice

1. Start PostgreSQL 16 with Docker, create the `shop` database and load `shop.sql`. Use `\dt`, `\d customers` and `\du` to inspect what you created.
2. Write a query listing each customer and the number of orders they placed. Which customer is missing, and why?
3. In a transaction, create a table and add a column to `products`, then `ROLLBACK`. Confirm with `\d` that nothing changed.
4. Create schemas `sales` and `archive`, each with a table `orders`. Change the search_path and predict which table `SELECT * FROM orders` reads before running it.
5. Classify each statement as DDL, DML, DQL, DCL or TCL: `TRUNCATE`, `GRANT`, `MERGE`, `SAVEPOINT`, `ALTER TABLE`.

```quiz
Q: Why can a SQL table contain two identical rows, even though a relation in the relational model cannot?
- [ ] PostgreSQL stores rows in insertion order, which makes them different
- [x] SQL tables are bags (multisets); only a primary key or unique constraint forbids duplicates
- [ ] The relational model allows duplicates as long as `NULL` is involved
- [ ] Duplicates are only possible in tables without a `CHECK` constraint
> The model defines a relation as a set, so duplicates are impossible by definition. SQL relaxed this: a table without a key or unique constraint can hold identical rows. Physical storage order is irrelevant to the model, and `CHECK` constraints validate single rows, not uniqueness.
```

```quiz
Q: In PostgreSQL 16, which of these statements cannot be undone by a later `ROLLBACK` in the same transaction block?
- [ ] `ALTER TABLE products ADD COLUMN sku text`
- [ ] `CREATE TABLE tmp (id integer)`
- [x] `CREATE DATABASE reports`
- [ ] `TRUNCATE orders`
> Most PostgreSQL DDL is transactional, including `CREATE TABLE`, `ALTER TABLE` and `TRUNCATE`. `CREATE DATABASE` cannot run inside a transaction block at all — PostgreSQL rejects it with an error — so it can never be part of a transaction that is rolled back.
```

```quiz
Q: The search_path is `"$user", public`, the current role is `app`, and both `app.orders` and `public.orders` exist. What does `SELECT * FROM orders` read?
- [x] `app.orders`, because `"$user"` resolves to the existing `app` schema, which comes first
- [ ] `public.orders`, because `public` is always searched first
- [ ] An error, because the name is ambiguous
- [ ] Both tables combined
> PostgreSQL uses the first schema in the path that contains a matching object. `"$user"` becomes `app`, which exists and contains `orders`, so the search stops there. There is no ambiguity error; that is exactly why unexpected objects earlier in the path are a security concern.
```

## Quick revision {#quick-revision}

- **SQL**: declarative, set-based language; standard since 1986/87, current edition SQL:2023. No row order without `ORDER BY`; keywords are case-insensitive.
- **RDBMS** over files: declared types, constraints, transactions (ACID), crash recovery via WAL, ad-hoc queries, indexes, privileges.
- **Relational model** (Codd, 1970): relation = table, tuple = row, attribute = column, domain = type. Relations are sets: no duplicates, no order, every relation has a key. SQL tables are bags, have column order and `NULL` (three-valued logic).
- **Sub-languages**: DDL (`CREATE`, `ALTER`, `DROP`, `TRUNCATE`), DML (`INSERT`, `UPDATE`, `DELETE`, `MERGE`), DQL (`SELECT`), DCL (`GRANT`, `REVOKE`), TCL (`BEGIN`, `COMMIT`, `ROLLBACK`, `SAVEPOINT`). PostgreSQL DDL is transactional except `CREATE/DROP DATABASE`, `CREATE INDEX CONCURRENTLY` and a few others.
- **Dialect**: PostgreSQL extensions include `::`, `LIMIT`, `ILIKE`, `RETURNING`, `ON CONFLICT`, `DISTINCT ON`, `serial`, `jsonb`, arrays. Unquoted identifiers fold to lower case (standard: upper).
- **Architecture**: postmaster listens on 5432 and forks one backend process per connection; shared buffers; background processes (checkpointer, bgwriter, walwriter, autovacuum). Query path: parse → analyse → plan → execute.
- **Cluster** = one data directory + one server + many databases. `initdb` creates `postgresql.conf`, `pg_hba.conf`, databases `postgres`, `template1`, `template0`, and a superuser. `pg_ctl` starts/stops.
- **psql**: `\l`, `\c`, `\conninfo`, `\dn`, `\dt`, `\d table`, `\du`, `\x`, `\timing`, `\i`, `\copy`, `\q`; `-v ON_ERROR_STOP=1` for scripts. Statements end with `;`.
- **pgAdmin 4**: desktop or web GUI with object tree, query tool, graphical EXPLAIN; alternatives DBeaver, DataGrip.
- **Hierarchy**: cluster → database (isolated) → schema (namespace) → objects. search_path default `"$user", public`; first match wins; `pg_catalog` implicit. From PostgreSQL 15, `public` no longer grants `CREATE` to everyone.

## Key takeaways {#key-takeaways}

- A relational database's value is its guarantees — structure, rules, transactions and durability — not the fact that it stores tables.
- SQL is declarative: you state the result and the planner chooses how to compute it, so think in sets of rows rather than loops.
- SQL tables are close to relations but allow duplicates, `NULL` and column order; primary keys and explicit column lists protect you from the gaps.
- PostgreSQL follows the standard closely, adds useful extensions, folds identifiers to lower case and makes most DDL transactional.
- Every connection is a dedicated server process, which is why connection pools exist.
- A cluster holds isolated databases; schemas are namespaces inside a database, and the search_path decides which one an unqualified name means.
