---
summary: Learn how PostgreSQL keys, constraints, defaults, identity columns and sequences let the database itself reject bad data and hand out ids safely, so correctness does not depend on every piece of application code getting it right.
difficulty: intermediate
minutes: 70
objectives:
  - Explain what PRIMARY KEY, FOREIGN KEY, UNIQUE, NOT NULL, CHECK and EXCLUDE constraints guarantee, and what each one does not
  - Choose referential actions (CASCADE, RESTRICT, SET NULL) for a foreign key and justify the choice
  - Compare identity columns, serial and sequences, and explain why generated ids have gaps
  - Name, add, validate and drop constraints on an existing table without surprises
  - Use deferrable and exclusion constraints to solve problems ordinary constraints cannot
---

## Introduction

Imagine an `orders` table in which one row has no customer, another points at customer `9142`
who was deleted last year, two orders share the same id, and one has a quantity of `-3`. Every
one of those rows was written by code that "always validates input". The trouble is that a
database is written to by many programs over many years: the main API, a batch job, an admin
script someone ran at 2 a.m., a migration. Validation that lives only in application code is
only as good as the least careful writer.

A **constraint** is a rule declared in the schema that the database enforces on every write,
whoever makes it. If an `INSERT` or `UPDATE` would break the rule, the statement fails and
nothing changes. This lesson covers the full family in PostgreSQL:

- **keys** — `PRIMARY KEY`, `UNIQUE`, composite and candidate keys — which say what identifies a row;
- **referential integrity** — `FOREIGN KEY` and what happens when a referenced row goes away;
- **value rules** — `NOT NULL`, `CHECK`, `DEFAULT`;
- **generated values** — identity columns, sequences and the legacy `serial` types;
- **advanced rules** — deferrable constraints and exclusion constraints;
- **maintenance** — naming constraints and dropping them.

Behaviour described is PostgreSQL 16 unless a version is named; a few features (`NULLS NOT
DISTINCT`, column lists on `SET NULL`) need 15 or later, and NOT NULL catalog changes arrived in 18.
The SQL in this lesson was written against the PostgreSQL documentation; error texts are the
ones PostgreSQL prints, but no server was run while writing it.

## Before you start

- [[c7-ddl]] — you should be able to read a `CREATE TABLE` statement and know what `ALTER TABLE` does.
- [[c7-crud]] — basic `INSERT`, `UPDATE` and `DELETE`, because constraints are checked when those run.
- [[c7-null-three-valued-logic]] — how `NULL` makes comparisons return "unknown"; several
  constraints behave surprisingly unless you know this.
- [[c7-indexes]] is helpful but not required: some constraints quietly create indexes.

## The intuition

Think of a table as a ledger kept by a strict clerk. Constraints are the clerk's standing
orders: "never record an order without a customer", "never use the same invoice number twice",
"quantities must be positive". The clerk checks each new line against every standing order
before writing it. If any order is broken, the clerk refuses the whole statement — not just the
bad line — and the ledger looks as if you never asked.

Two refinements matter later. Normally the clerk checks each line as soon as it is written
(**immediate** checking). For some orders you can say "check this when I close the
transaction" (**deferred** checking), which lets you pass through a temporarily inconsistent
state. And a few orders compare a new line with *other* lines ("no two bookings for the same
room may overlap"), which needs an index for the clerk to search quickly.

The analogy stops working in one place: the clerk only checks rules that can be decided from
the row itself or from an index. A `CHECK` constraint cannot look at other rows or other tables.

## Column constraints and table constraints

Every constraint can be written in one of two places. A **column constraint** is attached to a
single column definition. A **table constraint** is written as its own item in the column list
and can mention several columns.

```sql title="Two ways to write the same constraints"
-- column constraints
CREATE TABLE product (
    id    bigint PRIMARY KEY,
    sku   text   NOT NULL UNIQUE,
    price numeric(10,2) CHECK (price >= 0)
);

-- table constraints (NOT NULL can only be a column constraint in standard syntax)
CREATE TABLE product2 (
    id    bigint,
    sku   text NOT NULL,
    price numeric(10,2),
    PRIMARY KEY (id),
    UNIQUE (sku),
    CHECK (price >= 0)
);
```

The two tables enforce the same rules. Use column constraints for single-column rules because
they read naturally; use table constraints when a rule spans columns (a composite key, a check
comparing two columns).

## PRIMARY KEY {#c7-primary-key}

A **primary key** is the column, or set of columns, chosen as the official identifier of each
row. Declaring it tells the database two things at once: the value must be present
(`NOT NULL`) and it must be unique across the table. A table can have at most one primary key.

```sql title="A primary key in action"
CREATE TABLE customer (
    id    bigint PRIMARY KEY,
    email text NOT NULL
);

INSERT INTO customer VALUES (1, 'ana@example.com');
INSERT INTO customer VALUES (1, 'ben@example.com');
INSERT INTO customer VALUES (NULL, 'cy@example.com');
```

```output
INSERT 0 1
ERROR:  duplicate key value violates unique constraint "customer_pkey"
DETAIL:  Key (id)=(1) already exists.
ERROR:  null value in column "id" of relation "customer" violates not-null constraint
DETAIL:  Failing row contains (null, cy@example.com).
```

Notice the name `customer_pkey`. PostgreSQL enforces uniqueness by creating a **unique B-tree
index** with that name. That has two consequences. First, looking up a row by its primary key
is fast without you creating an index. Second, the check is not a full table scan on every
insert: the database probes the index for the key, which is a logarithmic-time lookup.

Why have a primary key at all, when `UNIQUE` plus `NOT NULL` gives the same guarantee? Because
"primary" carries meaning that tools rely on. A foreign key that names only a table
(`REFERENCES customer`) points at its primary key. ORMs such as Hibernate need one to map an
entity. Logical replication needs a replica identity, which defaults to the primary key, to
replicate `UPDATE` and `DELETE`. A table without a primary key is legal SQL, but almost always a
mistake.

**Choosing the key.** You can use a **natural key** — a value with meaning outside the database,
such as an ISBN — or a **surrogate key**, a meaningless generated number or UUID. Most
production schemas use surrogate keys (see [[c7-natural-surrogate-keys]]) because natural values
change: people change email addresses, countries rename themselves, and a primary key that
changes must be updated in every referencing table. When you use a surrogate key, keep the
natural value honest with a `UNIQUE` constraint, as `sku` above.

Primary key values should also be stable and small. Every foreign key that references the table
stores a copy, and every secondary index in many engines (not PostgreSQL, but MySQL's InnoDB)
stores the primary key in each entry. A `bigint` is 8 bytes; a UUID is 16; a long text key can
be far larger.

> [!TIP] Prefer bigint over integer for generated ids
> `integer` tops out at 2,147,483,647. Busy tables do reach that, and changing the type of a
> primary key referenced by other tables means rewriting all of them. `bigint` costs 4 more bytes
> per row and removes the problem.

## NOT NULL {#c7-not-null}

**`NOT NULL`** says a column must always have a value. Without it, every column accepts `NULL`,
SQL's marker for "unknown or absent".

That default is more dangerous than it looks, because `NULL` does not behave like a value.
`NULL = NULL` is not true, `price > 10` is unknown when `price` is null, and aggregates such as
`SUM` silently skip nulls. A column that "should never be empty" but is nullable will
eventually contain a null from some code path, and every query touching it then needs extra
care. Declare `NOT NULL` on every column that has no legitimate "absent" state; it is the
cheapest constraint to check and the one that prevents the most bugs.

```sql title="NOT NULL with an UPDATE"
CREATE TABLE account (
    id      bigint PRIMARY KEY,
    owner   text NOT NULL,
    note    text            -- genuinely optional
);
INSERT INTO account VALUES (1, 'ana', NULL);   -- fine: note is nullable
UPDATE account SET owner = NULL WHERE id = 1;
```

```output
INSERT 0 1
ERROR:  null value in column "owner" of relation "account" violates not-null constraint
DETAIL:  Failing row contains (1, null, null).
```

An empty string `''` is not `NULL` in PostgreSQL, so `NOT NULL` does not stop it. If blank text
is also invalid, add `CHECK (owner <> '')` or a trimmed variant.

**Changing it later.** `ALTER TABLE account ALTER COLUMN note SET NOT NULL` must read the whole
table to prove there are no nulls, holding an `ACCESS EXCLUSIVE` lock meanwhile. On a large
table that blocks reads and writes for the duration. A common workaround: add
`CHECK (note IS NOT NULL) NOT VALID`, validate it separately (which takes a weaker lock), then run
`SET NOT NULL` — since PostgreSQL 12 it uses the validated check to skip the scan — and drop the
check. `ALTER COLUMN note DROP NOT NULL` is instant.

Through PostgreSQL 17, NOT NULL is stored as a flag on the column (`pg_attribute.attnotnull`)
rather than as a named row in `pg_constraint`. PostgreSQL 18 also records it in `pg_constraint`
with a name like `account_owner_not_null`, which lets you name it and add it `NOT VALID`.

## UNIQUE & NULL Semantics {#c7-unique-constraint}

A **`UNIQUE` constraint** says no two rows may have equal values in the given column or column
combination. Like the primary key, it is enforced by a unique B-tree index, named
`<table>_<columns>_key` by default.

```sql title="UNIQUE on one column and on a pair"
CREATE TABLE app_user (
    id       bigint PRIMARY KEY,
    email    text NOT NULL UNIQUE,
    tenant   int  NOT NULL,
    username text NOT NULL,
    UNIQUE (tenant, username)       -- same username allowed in different tenants
);
```

A multi-column `UNIQUE (tenant, username)` constrains the *combination*: `(1,'ana')` and
`(2,'ana')` can coexist, but a second `(1,'ana')` cannot.

**The NULL rule.** Uniqueness compares values with equality, and `NULL = NULL` is unknown, not
true. So by default two nulls are *not* considered duplicates, and a nullable unique column can
hold any number of nulls.

```sql title="Multiple NULLs pass a plain UNIQUE"
CREATE TABLE device (serial text UNIQUE);
INSERT INTO device VALUES (NULL), (NULL), ('A1');
INSERT INTO device VALUES ('A1');
```

```output
INSERT 0 3
ERROR:  duplicate key value violates unique constraint "device_serial_key"
DETAIL:  Key (serial)=(A1) already exists.
```

That is often what you want ("each user may have at most one phone number, and many users have
none"). The same rule applies per row in a multi-column constraint: `UNIQUE (tenant, username)`
does not stop two rows `(1, NULL)` if `username` were nullable, because one null in the tuple
makes the comparison unknown. This is a classic source of duplicates.

When you want null to count as a value, PostgreSQL 15 added **`NULLS NOT DISTINCT`**:

```sql title="PostgreSQL 15+: at most one NULL"
CREATE TABLE device2 (serial text UNIQUE NULLS NOT DISTINCT);
INSERT INTO device2 VALUES (NULL);
INSERT INTO device2 VALUES (NULL);
```

```output
INSERT 0 1
ERROR:  duplicate key value violates unique constraint "device2_serial_key"
DETAIL:  Key (serial)=(null) already exists.
```

On older versions, the usual tool is a **partial unique index**, which applies uniqueness only
to rows matching a condition — for example "one active subscription per user":

```sql title="Uniqueness for a subset of rows"
CREATE UNIQUE INDEX one_active_sub
    ON subscription (user_id)
    WHERE cancelled_at IS NULL;
```

A partial or expression index enforces uniqueness just like a constraint, but it is not a
constraint: it cannot be the target of a foreign key, and it is not listed in
`pg_constraint`. Case-insensitive email uniqueness is another case for an index:
`CREATE UNIQUE INDEX ON app_user (lower(email))`.

`UNIQUE` also powers `INSERT ... ON CONFLICT (email) DO UPDATE` — the "upsert". The conflict
target must match a unique constraint or unique index.

## CHECK Constraints {#c7-check-constraint}

A **`CHECK` constraint** holds a boolean expression that every row must satisfy. It is how you
express domain rules that types alone cannot: a price is not negative, a status is one of a few
words, an end date is not before a start date.

```sql title="Column and table CHECK constraints"
CREATE TABLE booking (
    id        bigint PRIMARY KEY,
    guests    int  NOT NULL CHECK (guests BETWEEN 1 AND 12),
    status    text NOT NULL CHECK (status IN ('pending', 'confirmed', 'cancelled')),
    check_in  date NOT NULL,
    check_out date NOT NULL,
    CONSTRAINT stay_order CHECK (check_out > check_in)
);

INSERT INTO booking VALUES (1, 2, 'pending', '2026-05-01', '2026-04-28');
```

```output
ERROR:  new row for relation "booking" violates check constraint "stay_order"
DETAIL:  Failing row contains (1, 2, pending, 2026-05-01, 2026-04-28).
```

**A check passes when the expression is true *or null*.** PostgreSQL rejects a row only when the
expression is false. So `CHECK (discount <= price)` lets through a row with a null `discount`,
because `NULL <= 50` is unknown. This is deliberate — it lets optional columns carry checks —
but it means `CHECK` is not a substitute for `NOT NULL`. If both are needed, declare both.

**What a check cannot do.** The expression may use only the current row's columns and
immutable functions. Subqueries are not allowed, so a check cannot say "the customer must have
fewer than 5 open orders" or reference another table. PostgreSQL will even accept a check that
calls a user function which secretly queries another table, but it only re-checks the row when
*that* row changes, so the rule silently decays. Use a foreign key, an exclusion constraint, a
trigger, or application logic for cross-row rules.

**Checks versus enums.** `CHECK (status IN (...))` and a PostgreSQL `ENUM` type or a lookup table
all restrict values. A check is easy to change (drop and re-add); a lookup table with a foreign
key lets you store extra data per status and add values without DDL. See [[c7-enum-domain]] for
`CREATE DOMAIN`, which packages a type and its checks for reuse.

**Adding a check to a big table.** `ADD CONSTRAINT ... CHECK (...)` scans every row under a
strong lock. Instead add it `NOT VALID` — it is enforced on new writes immediately — then run
`ALTER TABLE booking VALIDATE CONSTRAINT stay_order`, which scans existing rows under a lock that
still allows reads and writes.

## DEFAULT Values {#c7-default-values}

A **default** is the value a column takes when an `INSERT` does not supply one. Without an
explicit default, the default is `NULL`.

```sql title="Defaults fill omitted columns"
CREATE TABLE post (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    title      text        NOT NULL,
    status     text        NOT NULL DEFAULT 'draft',
    views      int         NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL DEFAULT now()
);

INSERT INTO post (title) VALUES ('Hello') RETURNING id, status, views;
INSERT INTO post (title, status) VALUES ('Second', DEFAULT) RETURNING id, status;
```

```output
 id | status | views
----+--------+-------
  1 | draft  |     0

 id | status
----+--------
  2 | draft
```

Three details trip people up.

First, a default applies only when the column is *omitted* or written as the keyword
`DEFAULT`. Explicitly inserting `NULL` stores null (or fails `NOT NULL`); it does not trigger the
default. ORMs that always send every column therefore bypass database defaults unless
configured otherwise.

Second, a default is an expression evaluated at insert time, per row. `now()` returns the
start time of the current *transaction*, so every row inserted in one transaction gets the same
timestamp; use `clock_timestamp()` if you need the actual time of each row. Defaults may not
reference other columns — for a value computed from other columns use a generated column
([[c7-generated-columns]]).

Third, a default is not a constraint. `DEFAULT 'draft'` does not stop someone setting
`status = 'banana'`; pair it with a `CHECK`. And `UPDATE` never applies defaults unless you write
`SET status = DEFAULT`.

Changing a default (`ALTER COLUMN status SET DEFAULT 'new'`) affects only future inserts. Adding
a new column with a constant default has been instant since PostgreSQL 11: the value is stored
once in the catalog instead of rewriting every row. A volatile default such as `clock_timestamp()`
or `gen_random_uuid()` still forces a full table rewrite, because each existing row needs its
own value.

## FOREIGN KEY & Referential Actions {#c7-foreign-key}

A **foreign key** says that values in one table's column must exist in another table's key
column. It is how the database enforces that relationships point at real rows — **referential
integrity**. The table holding the foreign key is the **referencing** (child) table; the table it
points at is the **referenced** (parent) table.

```sql title="An order must belong to an existing customer"
CREATE TABLE customer (
    id   bigint PRIMARY KEY,
    name text NOT NULL
);

CREATE TABLE orders (
    id          bigint PRIMARY KEY,
    customer_id bigint NOT NULL REFERENCES customer (id),
    total       numeric(10,2) NOT NULL
);

INSERT INTO customer VALUES (1, 'Ana');
INSERT INTO orders VALUES (100, 1, 25.00);
INSERT INTO orders VALUES (101, 7, 10.00);
DELETE FROM customer WHERE id = 1;
```

```output
INSERT 0 1
INSERT 0 1
ERROR:  insert or update on table "orders" violates foreign key constraint "orders_customer_id_fkey"
DETAIL:  Key (customer_id)=(7) is not present in table "customer".
ERROR:  update or delete on table "customer" violates foreign key constraint "orders_customer_id_fkey" on table "orders"
DETAIL:  Key (id)=(1) is still referenced from table "orders".
```

The foreign key is checked from both sides. Writing a child row checks the parent exists.
Deleting a parent row, or changing its key, checks whether children still reference it — and
what happens then is the **referential action**.

### Referential actions

You choose the action separately for `ON DELETE` and `ON UPDATE`:

| Action | When the parent row is deleted (or its key changed) |
|---|---|
| `NO ACTION` (default) | Fail if children still reference it. The check runs at the end of the statement, and can be deferred. |
| `RESTRICT` | Fail if children reference it, checked immediately and never deferrable. |
| `CASCADE` | Delete the children too (or, for `ON UPDATE`, change their foreign key to the new value). |
| `SET NULL` | Set the child's foreign key column(s) to null. |
| `SET DEFAULT` | Set the child's foreign key column(s) to their default, which must itself reference an existing parent. |

`NO ACTION` and `RESTRICT` usually look identical. The difference shows only when something
else in the same statement or transaction fixes the problem before the check runs: `NO ACTION`
can be deferred to commit, `RESTRICT` cannot.

Pick the action from what the relationship *means*:

```sql title="Choosing actions by meaning"
CREATE TABLE order_line (
    order_id   bigint NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    product_id bigint NOT NULL REFERENCES product (id) ON DELETE RESTRICT,
    qty        int    NOT NULL CHECK (qty > 0),
    PRIMARY KEY (order_id, product_id)
);

CREATE TABLE ticket (
    id          bigint PRIMARY KEY,
    assignee_id bigint REFERENCES app_user (id) ON DELETE SET NULL
);
```

Order lines are part of their order, so deleting an order deletes its lines (`CASCADE`). A
product that appears in past orders must not vanish, so deleting it fails (`RESTRICT`) — you
would mark it discontinued instead. A ticket outlives the person it is assigned to, so deleting
the user leaves it unassigned (`SET NULL`, which requires the column to be nullable).

Cascades chain: deleting a customer with `ON DELETE CASCADE` to orders, which cascade to order
lines, can remove thousands of rows from one innocent `DELETE`. That is powerful and dangerous;
use `CASCADE` for true ownership, not for convenience. `ON UPDATE CASCADE` is rarely needed when
primary keys are surrogate ids that never change.

PostgreSQL 15 added column lists for `SET NULL` / `SET DEFAULT` on composite foreign keys, e.g.
`ON DELETE SET NULL (assignee_id)`, so a tenant-id column shared with the key is left alone.

### Rules and performance

The referenced columns must be covered by a primary key or a non-deferrable `UNIQUE`
constraint — otherwise "the parent row" would be ambiguous. Types must be compatible; reference a
`bigint` with a `bigint`.

PostgreSQL does **not** create an index on the referencing column. The parent side already has
one (its key), but deleting a parent must find its children, and without an index on
`orders.customer_id` that is a sequential scan of `orders` for every deleted customer. Joins from
parent to children suffer the same way. Index foreign key columns unless the table is tiny or
the parent is never deleted or joined from.

By default composite foreign keys use `MATCH SIMPLE`: if any referencing column is null, the
row is not checked at all. `MATCH FULL` requires all-null or all-present. Single-column foreign
keys are simply unchecked when null, which is why `customer_id` above is also `NOT NULL`.

The checks run as internal triggers and take a `FOR KEY SHARE` lock on the parent row while a
child is inserted, which stops a concurrent transaction from deleting that parent before you
commit. See [[c7-row-locks]] for the lock modes.

## Composite & Candidate Keys {#c7-composite-keys}

A **composite key** is a key made of two or more columns, where only the combination must be
unique. A **candidate key** is any minimal set of columns that could serve as the primary key:
unique, never null, and with no column you could remove while keeping it unique. A table can
have several candidate keys; you promote one to `PRIMARY KEY` and enforce the rest with
`UNIQUE` (plus `NOT NULL`). Those others are sometimes called **alternate keys**.

Consider a junction table recording which students are enrolled in which courses:

```sql title="A composite primary key on a junction table"
CREATE TABLE enrollment (
    student_id bigint NOT NULL REFERENCES student (id),
    course_id  bigint NOT NULL REFERENCES course (id),
    enrolled_on date NOT NULL DEFAULT current_date,
    PRIMARY KEY (student_id, course_id)
);
```

`student_id` alone is not unique (a student takes many courses), nor is `course_id`. The pair
is, and it is minimal: drop either column and uniqueness is lost. So `(student_id, course_id)`
is a candidate key, and here it is the primary key. Adding `enrolled_on` would give a
*superkey* — still unique, but not minimal, so it is not a candidate key.

Column order in a composite key matters for performance, not for correctness. The backing index
is ordered by `student_id` first, so it serves `WHERE student_id = 5` and
`WHERE student_id = 5 AND course_id = 9`, but not efficiently `WHERE course_id = 9`. If you
often query by course, add an index on `course_id` (it is also the foreign key column). The
rule is explained in [[c7-leftmost-prefix]].

Candidate keys appear in ordinary entity tables too. In a `country` table, `id`, `iso2_code`
and `iso3_code` are all candidate keys:

```sql title="One primary key, two alternate keys"
CREATE TABLE country (
    id        int  PRIMARY KEY,
    iso2_code char(2) NOT NULL UNIQUE,
    iso3_code char(3) NOT NULL UNIQUE,
    name      text NOT NULL
);
```

**Composite primary key or surrogate?** Junction tables often keep the composite key: it
stops duplicate enrollments for free and nothing references the row. When other tables *do*
reference the row, a composite key forces them to carry both columns in their own foreign key,
which grows wide quickly. Then a surrogate `id` plus `UNIQUE (student_id, course_id)` is
easier. Either way, the uniqueness of the natural pair must be enforced somewhere — dropping the
`UNIQUE` when you add a surrogate is how duplicate enrollments appear. The theory behind keys is
in [[c7-relational-keys]].

## Named Table & Column Constraints {#c7-named-constraints}

Every constraint has a name. You can choose it with the `CONSTRAINT name` prefix, or let
PostgreSQL generate one. The generated names follow a pattern:

| Constraint | Generated name |
|---|---|
| primary key | `orders_pkey` |
| unique on `email` | `app_user_email_key` |
| foreign key on `customer_id` | `orders_customer_id_fkey` |
| check on column `qty` | `order_line_qty_check` |
| exclusion | `reservation_room_id_during_excl` |
| not null (PostgreSQL 18+) | `orders_customer_id_not_null` |

A table check that mentions several columns gets a name built from the table and the first
column, and clashes are resolved by appending a number (`..._check1`), so generated names are
predictable only for simple cases.

```sql title="Naming constraints explicitly"
CREATE TABLE payment (
    id        bigint GENERATED ALWAYS AS IDENTITY,
    order_id  bigint NOT NULL,
    amount    numeric(10,2) NOT NULL CONSTRAINT payment_amount_positive CHECK (amount > 0),
    refunded  numeric(10,2) NOT NULL DEFAULT 0,
    CONSTRAINT payment_pk PRIMARY KEY (id),
    CONSTRAINT payment_order_fk FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT payment_refund_le_amount CHECK (refunded <= amount)
);
```

Why bother naming them? Three practical reasons:

1. **Readable errors.** The constraint name appears in the error message and in the exception
   your driver raises. `violates check constraint "payment_refund_le_amount"` tells an on-call
   engineer exactly which business rule failed; `payment_check1` does not. Applications can also
   map known names to friendly messages (in JDBC, the name is available from the server error
   details).
2. **Reliable migrations.** To drop or replace a constraint you need its name. If it was
   generated, the name may differ between environments created at different times, and a
   migration written against one fails on another.
3. **Documentation.** A good name states the rule.

Constraint names must be unique per table for most types, but unique and primary-key names
also become index names, which must be unique within the schema. Pick a consistent convention
(`<table>_<cols>_<suffix>` like PostgreSQL's own is common) and stick to it.

You can list a table's constraints with `\d payment` in [[c7-psql]], or query the catalog:

```sql title="List constraints from the catalog"
SELECT conname, contype, pg_get_constraintdef(oid)
FROM pg_constraint
WHERE conrelid = 'payment'::regclass;
```

`contype` is `p` (primary), `u` (unique), `f` (foreign), `c` (check), `x` (exclusion), and in
PostgreSQL 18 also `n` (not null). `ALTER TABLE ... RENAME CONSTRAINT old TO new` renames one.

## DROP CONSTRAINT {#c7-drop-constraint}

**`ALTER TABLE ... DROP CONSTRAINT`** removes a constraint by name. Dropping a constraint never
changes data; it only stops the rule being enforced from then on.

```sql title="Dropping and replacing constraints"
-- remove a rule
ALTER TABLE payment DROP CONSTRAINT payment_refund_le_amount;

-- don't fail if it is already gone (useful in re-runnable scripts)
ALTER TABLE payment DROP CONSTRAINT IF EXISTS payment_refund_le_amount;

-- change a rule: drop and re-add in one statement, so there is no unprotected gap
ALTER TABLE booking
    DROP CONSTRAINT booking_guests_check,
    ADD  CONSTRAINT booking_guests_check CHECK (guests BETWEEN 1 AND 20);
```

There is no "alter check expression" command; changing a rule means drop and add. Putting both
actions in one `ALTER TABLE` makes them a single atomic step, and since DDL is transactional in
PostgreSQL you can also wrap several statements in `BEGIN ... COMMIT`.

**Side effects to know.**

- Dropping a `PRIMARY KEY` or `UNIQUE` constraint drops its backing index too.
- If a foreign key depends on that unique constraint, the drop fails:

  ```output
  ERROR:  cannot drop constraint customer_pkey on table customer because other objects depend on it
  DETAIL:  constraint orders_customer_id_fkey on table orders depends on index customer_pkey
  HINT:  Use DROP ... CASCADE to drop the dependent objects too.
  ```

  `DROP CONSTRAINT customer_pkey CASCADE` drops those foreign keys as well — almost never what
  you want in production, so read the DETAIL first.
- Through PostgreSQL 17, `NOT NULL` is not a named constraint; remove it with
  `ALTER COLUMN col DROP NOT NULL`. (PostgreSQL 18 accepts either form.)
- `DROP CONSTRAINT` takes an `ACCESS EXCLUSIVE` lock on the table, briefly blocking all access.
  It is fast, but it waits behind any long-running query on the table, and everything queues
  behind it. Set `lock_timeout` in migrations so a blocked drop fails rather than freezing
  traffic (see [[c7-schema-migrations]]).

Dropping a constraint to make a bulk load faster and re-adding it afterwards is a legitimate
technique, but the re-add will fail if bad rows slipped in. Plan to find and fix them, or re-add
with `NOT VALID` and clean up before `VALIDATE CONSTRAINT`.

## IDENTITY Columns {#c7-identity-columns}

Surrogate keys need someone to hand out unique numbers. An **identity column** is a column whose
value the database generates automatically from an attached sequence. It is the SQL-standard
syntax, available since PostgreSQL 10, and it is the recommended way to create auto-numbered
ids today.

```sql title="Two flavours of identity"
CREATE TABLE invoice (
    id     bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    amount numeric(10,2) NOT NULL
);

CREATE TABLE legacy_import (
    id     bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    label  text
);

INSERT INTO invoice (amount) VALUES (10), (20) RETURNING id;
INSERT INTO invoice (id, amount) VALUES (99, 30);
```

```output
 id
----
  1
  2

ERROR:  cannot insert a non-DEFAULT value into column "id"
DETAIL:  Column "id" is an identity column defined as GENERATED ALWAYS.
HINT:  Use OVERRIDING SYSTEM VALUE to override.
```

- **`GENERATED ALWAYS`** — the database always supplies the value; an explicit value in
  `INSERT` is an error, and `UPDATE ... SET id = ...` is rejected too. Use this by default: it
  stops application code from inventing ids that later collide with generated ones.
- **`GENERATED BY DEFAULT`** — the value is generated only when you do not supply one. Useful when
  importing rows that already have ids.

When you really must insert explicit ids into an `ALWAYS` column (restoring data, say), write
`INSERT INTO invoice OVERRIDING SYSTEM VALUE VALUES (99, 30)`.

**Getting the generated id back.** Use `RETURNING id`, shown above. It returns the value from
the same statement, so it is correct under concurrency, unlike "insert, then `SELECT max(id)`",
which can return another session's row. JDBC exposes the same thing through
`getGeneratedKeys()`, and JPA's `GenerationType.IDENTITY` relies on it.

**Options and maintenance.** Sequence options can be given in parentheses:
`GENERATED ALWAYS AS IDENTITY (START WITH 1000 INCREMENT BY 1)`. Change them later with
`ALTER TABLE invoice ALTER COLUMN id RESTART WITH 5000` or `SET INCREMENT BY ...`. After a bulk
load with explicit ids into a `BY DEFAULT` column, the sequence does not know about them, so
the next generated id collides:

```sql title="Re-syncing after loading explicit ids"
SELECT setval(pg_get_serial_sequence('legacy_import', 'id'),
              (SELECT coalesce(max(id), 0) + 1 FROM legacy_import), false);
```

(`pg_get_serial_sequence` works for identity columns despite its name; `false` means "the next
`nextval` returns exactly this value".)

The identity is part of the column, so `DROP TABLE` removes its sequence, permissions on the
table cover it, and `CREATE TABLE ... (LIKE invoice INCLUDING IDENTITY)` copies it. You can
remove the behaviour with `ALTER COLUMN id DROP IDENTITY`. Identity columns are implicitly
`NOT NULL` but not automatically unique — add `PRIMARY KEY` or `UNIQUE`, because
`OVERRIDING SYSTEM VALUE`, `BY DEFAULT` inserts or a `RESTART` can produce duplicates otherwise.

## Sequences & nextval() {#c7-sequences}

A **sequence** is a small database object that produces a series of integers. Identity columns
and `serial` are both built on one; you can also create and use sequences directly, for example
to number invoices independently of any table or to share one counter across tables.

```sql title="Working with a sequence directly"
CREATE SEQUENCE invoice_no START 1000 INCREMENT 10;

SELECT nextval('invoice_no');   -- 1000
SELECT nextval('invoice_no');   -- 1010
SELECT currval('invoice_no');   -- 1010: last value nextval returned in THIS session
SELECT setval('invoice_no', 5000);
SELECT nextval('invoice_no');   -- 5010
```

The functions:

- **`nextval(seq)`** advances the sequence and returns the new value. It is atomic: concurrent
  sessions never receive the same value.
- **`currval(seq)`** returns the value most recently obtained by `nextval` *in the current
  session*; it errors if this session has not called `nextval` on it yet. Other sessions'
  calls do not affect it, so it is safe under concurrency. `lastval()` is the same for whichever
  sequence was used last.
- **`setval(seq, n [, is_called])`** sets the current position, mainly for repairs after loads.

A sequence is a single-row relation with options: `START`, `INCREMENT` (can be negative),
`MINVALUE`/`MAXVALUE`, `CYCLE` (wrap around instead of erroring when exhausted), `CACHE`, and a
data type (`AS integer`, default `bigint`). `ALTER SEQUENCE` changes them, and `OWNED BY
table.column` ties a sequence's life to a column so dropping the column drops the sequence.

### Why there are gaps

Sequences are **not transactional**. Once `nextval` returns a value, that value is consumed
even if the transaction rolls back:

| Time | Session A | Session B |
|---|---|---|
| 1 | `BEGIN; INSERT ...` gets id 7 | |
| 2 | | `INSERT ...` gets id 8, commits |
| 3 | `ROLLBACK` — 7 is never stored | |
| 4 | | next insert gets id 9 |

The table now has ids 8 and 9 but no 7. This is by design: if `nextval` waited for other
transactions to commit or roll back before handing out the next number, every inserter would
serialise behind every other one. Gaps also appear when a failed insert (say a constraint
violation) has already called `nextval`, when `CACHE n` is greater than 1 and a session
disconnects with unused cached values, and after a crash, since PostgreSQL logs sequences ahead
in batches of 32 values.

Values are also not guaranteed to be committed in order: B's 8 can become visible before A's 7
in a slightly different timeline. So never infer insertion order or count from ids, and never
use a sequence where the law requires gap-free numbering (some invoice regimes do). Gap-free
numbers need a counter row updated inside the transaction (`UPDATE counter SET n = n + 1
RETURNING n`), which serialises writers by design.

`CACHE` trades gaps for speed: each session pre-allocates `n` values in memory, avoiding
contention on the sequence for very high insert rates. The default is 1.

## AUTO INCREMENT vs IDENTITY {#c7-auto-increment}

"Auto increment" is the general idea of a column that numbers itself, and each database spells
it differently. If you come from MySQL you will look for `AUTO_INCREMENT` in PostgreSQL and not
find it.

| Database | Syntax | Notes |
|---|---|---|
| PostgreSQL 10+ | `GENERATED { ALWAYS \| BY DEFAULT } AS IDENTITY` | SQL standard; backed by a sequence. |
| PostgreSQL (legacy) | `serial`, `bigserial` | Shorthand for a sequence + default. |
| MySQL / MariaDB | `id BIGINT AUTO_INCREMENT PRIMARY KEY` | Counter stored per table; must be part of a key. |
| SQL Server | `id BIGINT IDENTITY(1,1)` | Seed and increment in parentheses. |
| Oracle 12c+ | `GENERATED ... AS IDENTITY` | Same standard syntax as PostgreSQL. |
| SQLite | `INTEGER PRIMARY KEY` (optionally `AUTOINCREMENT`) | The rowid; `AUTOINCREMENT` only forbids reuse of old ids. |

The differences that bite when porting code:

- **Explicit values.** MySQL silently accepts an explicit id and, if it is larger than the
  counter, moves the counter past it. PostgreSQL `BY DEFAULT` identity accepts it but does *not*
  move the sequence, so a later generated id can collide (fix with `setval`). `ALWAYS` refuses it.
- **Getting the id.** MySQL uses `LAST_INSERT_ID()`; PostgreSQL uses `RETURNING` (or `currval`).
- **Gaps** exist in all of them, for the same rollback reason.
- **ORMs.** Hibernate's `GenerationType.IDENTITY` maps to these columns but prevents JDBC batch
  inserts, because Hibernate must execute each insert to learn its id. `GenerationType.SEQUENCE`
  can call `nextval` ahead of time (with an allocation size, like a client-side cache) and batch
  the inserts — a reason many Spring/PostgreSQL apps use a sequence-based generator.

In PostgreSQL, write identity columns. Choose `serial` only when matching an existing schema.

## serial / bigserial (Legacy Convenience) {#c7-serial-legacy}

Before identity columns existed, PostgreSQL offered `smallserial`, `serial` and `bigserial`.
They look like types but are not: they are **shorthand** that the parser expands. This:

```sql title="What you write"
CREATE TABLE note (id bigserial PRIMARY KEY, body text);
```

is turned into roughly this:

```sql title="What PostgreSQL actually creates"
CREATE SEQUENCE note_id_seq AS bigint;
CREATE TABLE note (
    id   bigint NOT NULL DEFAULT nextval('note_id_seq'),
    body text,
    PRIMARY KEY (id)
);
ALTER SEQUENCE note_id_seq OWNED BY note.id;
```

Seeing the expansion explains all of `serial`'s quirks, and why identity columns replaced it:

- **Explicit values are allowed silently.** `id` is just a column with a default, so
  `INSERT INTO note VALUES (5, 'x')` succeeds and the sequence is not advanced; later inserts
  collide when the sequence reaches 5. There is no `ALWAYS` equivalent.
- **The sequence is a separate object.** Granting `INSERT` on the table is not enough; a role
  also needs `USAGE` on `note_id_seq`, a frequent "permission denied for sequence" error.
  Identity sequences are covered by table privileges.
- **Copying tables is awkward.** `CREATE TABLE copy (LIKE note INCLUDING DEFAULTS)` makes the
  copy share the *original's* sequence.
- **It is not standard SQL**, while identity syntax is shared with Oracle, DB2 and others.
- **`serial` is `integer`**, so the convenient default name invites the 2.1-billion limit.
  Prefer `bigserial` if you must use the shorthand at all.

`serial` still works and is common in older schemas, tutorials and dumps. You can convert a
column in place: drop its default, drop the sequence (or keep it), and
`ALTER TABLE note ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY`, followed by `setval` (or
`ALTER COLUMN id RESTART WITH`) to continue after the current maximum.

## Deferrable Constraints {#c7-deferrable-constraints}

By default PostgreSQL checks `UNIQUE`, `PRIMARY KEY` and `EXCLUDE` constraints **immediately**,
row by row as a statement modifies them, and foreign keys at the end of each statement.
Sometimes a correct transaction has to pass through a state that breaks a rule for a moment. A
**deferrable constraint** can postpone its check until `COMMIT`.

The classic example is a circular reference. Each department has a manager who must be an
employee, and each employee must belong to a department. Neither row can be inserted first:

```sql title="Circular foreign keys, checked at commit"
CREATE TABLE department (
    id         bigint PRIMARY KEY,
    manager_id bigint NOT NULL
);
CREATE TABLE employee (
    id      bigint PRIMARY KEY,
    dept_id bigint NOT NULL REFERENCES department (id)
            DEFERRABLE INITIALLY DEFERRED
);
ALTER TABLE department ADD CONSTRAINT department_manager_fk
    FOREIGN KEY (manager_id) REFERENCES employee (id)
    DEFERRABLE INITIALLY DEFERRED;

BEGIN;
INSERT INTO department VALUES (10, 1);   -- employee 1 does not exist yet: allowed for now
INSERT INTO employee   VALUES (1, 10);
COMMIT;                                  -- both checks run here and pass
```

If the transaction committed without inserting employee 1, `COMMIT` would fail with the
foreign key error and the whole transaction would roll back.

**The three modes.**

- `NOT DEFERRABLE` (default) — always checked immediately.
- `DEFERRABLE INITIALLY IMMEDIATE` — checked immediately unless a transaction runs
  `SET CONSTRAINTS name DEFERRED` (or `SET CONSTRAINTS ALL DEFERRED`).
- `DEFERRABLE INITIALLY DEFERRED` — checked at commit unless a transaction says
  `SET CONSTRAINTS name IMMEDIATE`, which also checks any pending rows straight away.

`INITIALLY IMMEDIATE` is usually the better choice: normal code gets early errors, and only the
transaction that needs the flexibility opts in.

**Reordering unique values.** A non-deferrable unique constraint is checked row by row, so an
update that shifts a whole column can fail midway even though the final state is valid:

```sql title="Shifting positions"
CREATE TABLE playlist_item (
    playlist_id bigint,
    position    int,
    UNIQUE (playlist_id, position) DEFERRABLE INITIALLY IMMEDIATE
);
INSERT INTO playlist_item VALUES (1, 1), (1, 2), (1, 3);

BEGIN;
SET CONSTRAINTS ALL DEFERRED;
UPDATE playlist_item SET position = position + 1 WHERE playlist_id = 1;
COMMIT;
```

Without the deferral, whether the `UPDATE` fails depends on the physical order rows are visited:
if the row at position 1 is updated first, it becomes 2 while the original 2 still exists, and
the statement errors with a duplicate key. With deferral the check waits until the final values
are in place.

**What can be deferred, and the costs.** Only `UNIQUE`, `PRIMARY KEY`, `REFERENCES` and `EXCLUDE`
constraints accept `DEFERRABLE`. `NOT NULL` and `CHECK` are always immediate in PostgreSQL.
Deferrable unique constraints cannot be the referenced key of a foreign key and cannot be used
as the arbiter of `INSERT ... ON CONFLICT`. Deferred checks also queue work until commit, and
errors arrive at `COMMIT`, far from the statement that caused them, which makes them harder for
application code to attribute. Use deferral where a real need exists, not as a default.

## Exclusion Constraints {#c7-exclusion-constraints}

`UNIQUE` says "no two rows are *equal*". Some rules are about other relationships: no two
bookings of the same room may *overlap* in time, no two delivery zones may *intersect*. An
**exclusion constraint** generalises uniqueness: for a list of `column WITH operator` pairs, no
two rows may make *all* the comparisons true at once. `UNIQUE (a)` is the special case
`EXCLUDE (a WITH =)`.

```sql title="No double-booking a meeting room"
CREATE EXTENSION IF NOT EXISTS btree_gist;   -- lets GiST index plain = on bigint

CREATE TABLE reservation (
    id      bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    room_id bigint    NOT NULL,
    during  tstzrange NOT NULL,
    EXCLUDE USING gist (room_id WITH =, during WITH &&)
);

INSERT INTO reservation (room_id, during) VALUES
    (1, '[2026-03-02 09:00+00, 2026-03-02 10:00+00)'),
    (1, '[2026-03-02 10:00+00, 2026-03-02 11:00+00)'),   -- touches but does not overlap
    (2, '[2026-03-02 09:30+00, 2026-03-02 10:30+00)');   -- other room
INSERT INTO reservation (room_id, during) VALUES
    (1, '[2026-03-02 09:30+00, 2026-03-02 10:30+00)');
```

```output
INSERT 0 3
ERROR:  conflicting key value violates exclusion constraint "reservation_room_id_during_excl"
DETAIL:  Key (room_id, during)=(1, ["2026-03-02 09:30:00+00","2026-03-02 10:30:00+00")) conflicts with existing key (room_id, during)=(1, ["2026-03-02 09:00:00+00","2026-03-02 10:00:00+00")).
```

Read the constraint as: reject a new row if some existing row has the same `room_id` **and** an
overlapping `during`. `tstzrange` is a range of timestamps (see [[c7-range-multirange]]); the
`[` `)` bounds mean "includes the start, excludes the end", so the 10:00–11:00 booking does not
overlap the 9:00–10:00 one. `&&` is the overlap operator.

**Why an index is required.** To check a new row the database must find any existing row that
conflicts, and that search must be fast and free of races. So every exclusion constraint is
backed by an index whose access method supports all the operators: usually GiST
([[c7-gist-spgist-indexes]]). GiST natively understands range overlap but not `=` on a
`bigint`; the `btree_gist` extension, which ships with PostgreSQL's contrib modules, adds that.
Like unique indexes, the index check handles concurrency: two transactions inserting
overlapping bookings at once cannot both succeed.

**Why not a check or application code?** A `CHECK` cannot see other rows. Application code that
runs "SELECT for overlaps, then INSERT" has a race: two requests both see no overlap and both
insert. Closing that race in the application needs locking or serializable isolation; the
exclusion constraint closes it in the schema.

Exclusion constraints can have a `WHERE` clause (`EXCLUDE ... WHERE (status <> 'cancelled')`) so
cancelled bookings do not block, and they can be `DEFERRABLE`. They cannot be the target of a
foreign key or of `ON CONFLICT DO UPDATE` (only `DO NOTHING`).

## How it works internally

When a row is inserted or updated, PostgreSQL applies constraints in a fixed shape:

```mermaid title="Constraint checks for one INSERT"
flowchart TD
    A["INSERT row"] --> B["Fill omitted columns: DEFAULT, identity nextval()"]
    B --> C{"NOT NULL and CHECK pass?"}
    C -- no --> X["ERROR, statement rolled back"]
    C -- yes --> D["Write heap tuple"]
    D --> E{"Unique / exclusion index probe finds conflict?"}
    E -- yes --> X
    E -- no --> F["Queue FK check trigger"]
    F --> G{"End of statement, or COMMIT if deferred: parent row exists?"}
    G -- no --> X
    G -- yes --> H["Statement succeeds"]
```

- **NOT NULL and CHECK** are evaluated in memory on the new row before it is stored. They are
  cheap and need no other data.
- **UNIQUE, PRIMARY KEY and EXCLUDE** are enforced while inserting into the backing index. Under
  [[c7-mvcc]], several versions of a key can exist; if another *uncommitted* transaction holds a
  conflicting key, the inserter waits to see whether it commits (then raises the error) or rolls
  back (then proceeds). This is why concurrent duplicate inserts can never both succeed.
- **FOREIGN KEY** checks are system triggers. The child-side trigger looks up the parent with a
  `SELECT ... FOR KEY SHARE`; the parent-side trigger on delete or key update finds children and
  applies the referential action. Because they are triggers, they can be queued to the end of the
  statement or to commit.
- A failure anywhere aborts the statement; inside an explicit transaction, the transaction is
  left in an aborted state until `ROLLBACK` (or a savepoint rollback).

## In real systems

- **Defence in depth.** Applications validate input to give friendly messages; the database
  constraint is the backstop that keeps data correct when a new code path, script or race skips
  validation. Spring apps commonly catch `DataIntegrityViolationException` and inspect the
  constraint name to return a 409 Conflict for duplicate emails.
- **Upserts and idempotency.** Unique constraints on idempotency keys or natural keys make
  `INSERT ... ON CONFLICT DO NOTHING` the standard way to make retried requests safe.
- **Migrations on live tables** use the `NOT VALID` + `VALIDATE CONSTRAINT` pattern, build unique
  indexes `CONCURRENTLY` and then attach them with `ADD CONSTRAINT ... UNIQUE USING INDEX`, and set
  `lock_timeout`.
- **Soft deletes** (`deleted_at` columns) interact with uniqueness: a deleted user's email should
  usually be reusable, which needs a partial unique index `WHERE deleted_at IS NULL`.
- **Booking, scheduling and pricing systems** use exclusion constraints on ranges to make
  overlaps impossible rather than merely unlikely.
- **Distributed ids.** Sequences are per-database. Systems that generate ids in many services or
  shards use UUIDs (preferably time-ordered UUIDv7 for index locality; PostgreSQL 18 adds
  `uuidv7()`) instead of identity columns.

## Trade-offs and alternatives

Constraints cost a little on every write: an index probe for each unique key, a parent lookup
for each foreign key, and lock acquisition. For nearly all OLTP workloads that cost is tiny
compared with the cost of corrupt data. The cases where teams skip them are worth knowing:
very high-volume append-only event tables sometimes omit foreign keys; sharded systems cannot
enforce foreign keys across shards; and bulk loads may drop and re-add constraints.

| Need | Best tool | Why not the others |
|---|---|---|
| Value must exist | `NOT NULL` | `CHECK (x IS NOT NULL)` works but is slower to reason about |
| Single-row rule | `CHECK` | Triggers are heavier and easier to bypass |
| No duplicates | `UNIQUE` / primary key | Application checks race |
| No duplicates in a subset or on an expression | Partial / expression unique index | A constraint cannot have `WHERE` |
| Relationship exists | `FOREIGN KEY` | Triggers re-implement it with more bugs |
| No overlaps | `EXCLUDE` | `CHECK` cannot see other rows |
| Cross-table aggregate rule | Trigger, or serializable transaction logic | No declarative constraint exists |
| Generated ids | Identity column | `serial` has the quirks above; UUIDs for distributed generation |

## Common mistakes

> [!MISTAKE] Assuming UNIQUE blocks duplicate NULLs
> A nullable `UNIQUE (tenant_id, external_ref)` happily stores many `(5, NULL)` rows. Make the
> columns `NOT NULL`, use `NULLS NOT DISTINCT` (PostgreSQL 15+), or a partial unique index.

> [!MISTAKE] Forgetting to index foreign key columns
> Deleting one parent row takes seconds because every delete scans the child table. PostgreSQL
> indexes the referenced key, not the referencing column; add the index yourself.

> [!MISTAKE] Reading CHECK as "must be true"
> `CHECK (end_date > start_date)` accepts a row whose `end_date` is null. A check fails only on
> false. Add `NOT NULL` where the value is required.

> [!MISTAKE] Using ids as counts or order
> "We have 1,000,000 users because the max id is 1,000,000" is wrong: rollbacks, failed inserts
> and caching leave gaps, and ids can commit out of order. Count rows; order by a timestamp.

> [!MISTAKE] Inserting explicit ids into a serial or BY DEFAULT column
> The sequence does not move, so a later generated id collides with a duplicate-key error weeks
> later. Use `GENERATED ALWAYS`, or run `setval` after imports.

> [!MISTAKE] Relying on generated constraint names in migrations
> `DROP CONSTRAINT orders_check1` works on your laptop and fails in production where the name is
> `orders_check`. Name constraints explicitly.

> [!MISTAKE] Reaching for ON DELETE CASCADE everywhere
> One mistaken `DELETE FROM customer` then deletes years of orders and payments. Cascade only into
> rows that are truly owned by the parent; prefer `RESTRICT` or soft deletes for business records.

## Interview perspective

> [!INTERVIEW] What is the difference between a primary key and a unique constraint?
> Both enforce uniqueness via a unique index. A primary key also implies `NOT NULL`, there can be
> only one per table, and it is the default target of foreign keys and the identifier ORMs and
> replication use. A table can have many unique constraints, and by default they allow multiple
> nulls. Strong answers mention the null semantics and `NULLS NOT DISTINCT`.

> [!INTERVIEW] Why do auto-generated ids have gaps, and could the database avoid them?
> `nextval` is non-transactional: a value handed to a transaction that rolls back is never
> reused. Making it transactional would force every inserter to wait for earlier inserters to
> finish, serialising all inserts. Gap-free numbering is possible with a locked counter row, at
> the cost of that serialisation.

> [!INTERVIEW] How would you prevent double-booking a room?
> An exclusion constraint on `(room_id WITH =, during WITH &&)` with a GiST index and
> `btree_gist`. Explain why "select then insert" races, and that the alternatives are explicit
> locking or serializable isolation with retries. Follow-up: half-open ranges `[start, end)` so
> back-to-back bookings do not conflict.

> [!INTERVIEW] Follow-up: how do you add a NOT NULL or CHECK to a 500-million-row table without downtime?
> Add a `CHECK ... NOT VALID` (enforced for new writes, no scan), then `VALIDATE CONSTRAINT`,
> which scans without blocking writes. For NOT NULL, PostgreSQL 12+ can then `SET NOT NULL`
> without rescanning, using the validated check. Set `lock_timeout` so the brief exclusive locks
> do not queue traffic.

## Practice

1. Design tables for a library: `book` (with ISBN), `member`, and `loan`. A book copy can be on
   loan to at most one member at a time; deleting a member with active loans must fail; deleting
   a book's catalogue entry deletes its copies. Write the DDL with named constraints and justify
   each referential action.
2. You inherit `CREATE TABLE tag (id serial PRIMARY KEY, name text UNIQUE)`. List three problems
   and write the migration that turns `id` into a `bigint` identity column without colliding ids.
3. A `coupon` table has `percent_off` and `amount_off`; exactly one of them must be set. Write a
   single `CHECK` constraint for this. (Hint: think about what `num_nonnulls()` returns.)
4. Write an exclusion constraint for a `price_rule` table so that, for a given `product_id`, no
   two *active* rules have overlapping `valid` date ranges.
5. Explain, with a timeline table, why two sessions can never both insert the email
   `x@example.com` into a table with a unique constraint, even if neither has committed when the
   other starts.

```quiz
Q: A table has `email text UNIQUE` (nullable). What happens when you insert three rows with `email` NULL?
- [ ] The second insert fails with a duplicate key error
- [x] All three succeed
- [ ] Only the first succeeds; the others are silently skipped
> Uniqueness uses equality, and `NULL = NULL` is unknown, not true, so nulls are never
> duplicates of each other by default. Only `NULLS NOT DISTINCT` (PostgreSQL 15+) or a `NOT NULL`
> constraint would stop the second insert.
```

```quiz
Q: Which statement about `CHECK (qty > 0)` is correct?
- [ ] It rejects rows where `qty` is NULL
- [x] It accepts rows where `qty` is NULL
- [ ] It can be deferred until commit
> A check rejects a row only when its expression is false. `NULL > 0` is unknown, so the row is
> accepted. Checks are never deferrable in PostgreSQL; use `NOT NULL` to forbid nulls.
```

```quiz
Q: You delete a customer whose orders reference it through a foreign key declared with no ON DELETE clause. What happens?
- [ ] The orders are deleted too
- [ ] The orders' customer_id becomes NULL
- [x] The delete fails because the default action is NO ACTION
> The default is `NO ACTION`: the delete is rejected if references remain when the check runs.
> Deleting children requires `ON DELETE CASCADE`, and nulling them requires `ON DELETE SET NULL`.
```

```quiz
Q: A transaction inserts a row into a table with an identity column, receives id 41, then rolls back. The next successful insert in another session receives:
- [ ] 41, because the rollback returned the value
- [x] 42 (or higher), leaving a gap at 41
- [ ] An error until the sequence is reset
> `nextval` is not transactional, so consumed values are never reused. This keeps concurrent
> inserts from waiting on each other; the price is gaps.
```

```quiz
Q: Why does an exclusion constraint for non-overlapping room bookings usually need the `btree_gist` extension?
- [ ] GiST cannot index range types without it
- [x] GiST needs it to support the plain `=` operator on scalar columns like `room_id`
- [ ] Exclusion constraints only work on B-tree indexes
> GiST supports range overlap (`&&`) natively, but equality on ordinary scalar types is a B-tree
> operator. `btree_gist` adds GiST operator classes for those types so both operators fit in
> one GiST index.
```

## Quick revision {#quick-revision}

- Constraints are enforced by the database on every write; a violation fails the whole statement.
- `PRIMARY KEY` = `UNIQUE` + `NOT NULL`, one per table, backed by `<table>_pkey` unique index; default FK target.
- `NOT NULL`: declare on every required column; `''` is not null; `SET NOT NULL` scans the table (PG12+ can reuse a validated check).
- `UNIQUE`: unique B-tree index; nulls are distinct by default; `NULLS NOT DISTINCT` in PG15+; partial/expression unique indexes for subsets and `lower(email)`.
- `CHECK`: row-local boolean; passes on true **or null**; no subqueries; add `NOT VALID` then `VALIDATE CONSTRAINT` on big tables.
- `DEFAULT`: used when column omitted or `DEFAULT` keyword; explicit NULL bypasses it; `now()` = transaction start; not a constraint.
- `FOREIGN KEY`: referenced columns need PK/non-deferrable UNIQUE; actions `NO ACTION` (default, deferrable), `RESTRICT`, `CASCADE`, `SET NULL`, `SET DEFAULT`; index the referencing column yourself; NULL FKs are not checked (`MATCH SIMPLE`).
- Candidate key = minimal unique, non-null column set; one becomes PK, others `UNIQUE`; composite key order affects index use.
- Name constraints (`CONSTRAINT name`) for readable errors and stable migrations; defaults: `_pkey`, `_key`, `_fkey`, `_check`, `_excl`, `_not_null` (PG18).
- `DROP CONSTRAINT [IF EXISTS] name`; drops backing index; `CASCADE` also drops dependent FKs; NOT NULL via `DROP NOT NULL` (pre-18).
- Identity (PG10+): `GENERATED ALWAYS` (rejects explicit values unless `OVERRIDING SYSTEM VALUE`) or `BY DEFAULT`; get ids with `RETURNING`.
- Sequences: `nextval` atomic, `currval` per session, `setval` repairs; non-transactional ⇒ gaps and no ordering guarantee.
- `serial`/`bigserial` = sequence + `DEFAULT nextval` + `OWNED BY`; allows explicit ids silently, separate sequence privileges; prefer identity.
- Deferrable: only UNIQUE/PK/FK/EXCLUDE; `INITIALLY IMMEDIATE` + `SET CONSTRAINTS ... DEFERRED` when needed; solves circular FKs and position swaps.
- `EXCLUDE USING gist (room_id WITH =, during WITH &&)` + `btree_gist` prevents overlapping ranges race-free.

## Key takeaways {#key-takeaways}

- Put rules that must always hold into the schema; application validation is for messages, constraints are for correctness.
- Know the NULL behaviour of each constraint: `UNIQUE` allows many nulls, `CHECK` passes on null, foreign keys skip nulls — `NOT NULL` is what forbids them.
- Choose referential actions from ownership: `CASCADE` for owned children, `RESTRICT`/`NO ACTION` for records that must survive, `SET NULL` for optional links — and index foreign key columns.
- Use `bigint GENERATED ALWAYS AS IDENTITY` for surrogate keys; treat generated ids as opaque, gappy identifiers, never as counts or timestamps.
- Name your constraints, and change them on large tables with `NOT VALID` + `VALIDATE CONSTRAINT` and a `lock_timeout`.
- Deferrable constraints handle transient inconsistency within a transaction; exclusion constraints handle "no overlap" rules that `UNIQUE` cannot express.
