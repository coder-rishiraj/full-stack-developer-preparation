---
summary: Learn to turn a description of a business into a relational schema — entities, relationships, cardinality, keys and functional dependencies — and to encode its rules in PostgreSQL so the database, not hope, keeps the data correct.
difficulty: intermediate
minutes: 70
objectives:
  - Model a domain as entities, attributes and relationships and draw it as a crow's-foot ER diagram
  - Translate one-to-one, one-to-many and many-to-many relationships into PostgreSQL tables and constraints
  - Distinguish superkeys, candidate keys, primary keys and alternate keys, and find the candidate keys of a table
  - Choose between natural and surrogate keys and justify the choice
  - Read and compute functional dependencies, including the closure of an attribute set
---

## Introduction

Every backend eventually stores its data in tables, and the shape of those tables decides a
great deal: which bugs are impossible, which queries are fast, and how painful next year's
feature will be. A schema where an order can point at a customer that does not exist, or where
a customer's email is copied onto every order, will produce wrong reports no matter how careful
the application code is. A schema that matches the business — with the rules written down as
constraints — turns whole classes of bugs into errors that PostgreSQL rejects at the boundary.

**Relational schema design** is the work of deciding which tables exist, which columns they have
and with which types, which column combinations identify a row, and how tables refer to each
other. It happens in three passes that this lesson follows in order:

1. **Conceptual** — what *things* the business talks about and how they relate, drawn as an
   entity-relationship (ER) diagram. No SQL yet.
2. **Logical** — tables, columns, keys and foreign keys derived from the diagram, checked with
   functional dependencies (and then with [[c7-normalization]]).
3. **Physical** — PostgreSQL types, `NOT NULL`, `CHECK`, indexes and other choices that make the
   logical design correct and fast.

All SQL here targets PostgreSQL 16 unless a different version is named. The small Python program
and the duplicate-detection query were run (the query in SQLite 3, which gives the same result
for it); the DDL statements follow the PostgreSQL 16 documentation and were not run against a
PostgreSQL server.

## Before you start

- [[c7-relational-model]] — tables as relations: rows (tuples), columns (attributes), no
  duplicate rows in theory.
- [[c7-create-table]] — the `CREATE TABLE` syntax used throughout.
- [[c7-primary-key]], [[c7-foreign-key]] and [[c7-unique-constraint]] — what each constraint
  enforces. This lesson is about *choosing* them.
- [[c7-joins]] — a design is only useful if you can join it back together.

## The intuition

Imagine describing a small online course platform to a colleague: "Students enrol in courses.
Each course is taught by one instructor. A student can have one billing profile. Courses
contain lessons." Every noun that you would want to keep a list of — student, course,
instructor, lesson — becomes a candidate **entity** (a table). Every verb that connects two
nouns — enrols in, teaches, contains — is a **relationship**, and the questions "how many?" and
"must there be one?" decide how that verb becomes columns.

The rest of design is asking, for every fact you plan to store, *what single thing does this
fact describe?* A course title describes a course, so it lives in the course row, once. The date
a student enrolled describes neither the student nor the course alone — it describes the pair —
so it needs a home of its own. Getting that question right is what keys and functional
dependencies make precise.

## Entities, Relationships & ER Diagrams {#c7-er-modeling}

**Entity-relationship (ER) modeling** is a way to describe the data a system needs before
deciding on tables. It was introduced by Peter Chen in 1976 and is still the common language
between engineers, analysts and product people because it can be drawn on a whiteboard and read
without knowing SQL.

The model has three building blocks.

An **entity** is a kind of thing the business needs to remember facts about, each instance of
which can be told apart from the others: a `Student`, a `Course`, an `Invoice`. One concrete
student, "Asha, student 17", is an **entity instance** and will become one row. A useful test:
if you would never need to look the thing up on its own, update it, or count it, it is probably
an attribute rather than an entity.

An **attribute** is a fact about an entity: a student's `email`, a course's `title`. Attributes
come in a few flavours that affect the schema:

- *Simple* (`email`) versus *composite* (`address`, made of street, city and postcode). In the
  tables, a composite attribute usually becomes several columns.
- *Single-valued* (`date_of_birth`) versus *multi-valued* (a student's several phone numbers).
  A multi-valued attribute does not fit in one column cleanly; it normally becomes its own table
  (see [[c7-first-normal-form]]).
- *Stored* versus *derived* (`age` can be computed from `date_of_birth`). Derived attributes are
  usually not stored, because a stored copy can disagree with its source.

A **relationship** is an association between entity instances: a student *enrols in* a course.
Relationships can carry attributes of their own. The enrolment date and the final grade belong
to neither the student nor the course; they belong to the *enrolment*. This is the first sign
that a relationship will become a table.

### Drawing the diagram

Several notations exist (Chen's original diamonds, UML class diagrams), but most engineering
teams use **crow's-foot notation**, which is what Mermaid's `erDiagram` draws. Each entity is a
box, each relationship a line, and the symbols at each end of the line say how many instances can
be on that side — the subject of [[c7-cardinality-optionality]].

```mermaid title="Course platform, conceptual model"
erDiagram
  INSTRUCTOR ||--o{ COURSE : teaches
  COURSE ||--o{ LESSON : contains
  STUDENT ||--o{ ENROLMENT : makes
  COURSE ||--o{ ENROLMENT : receives
  STUDENT ||--o| BILLING_PROFILE : has
  STUDENT {
    bigint id PK
    text email UK
    text full_name
  }
  ENROLMENT {
    bigint student_id FK
    bigint course_id FK
    date enrolled_on
    text grade
  }
```

Read each line as two sentences, one in each direction. `INSTRUCTOR ||--o{ COURSE` says "each
course is taught by exactly one instructor" and "each instructor teaches zero or more courses".
`ENROLMENT` appears as its own box because the many-to-many relationship between students and
courses carries attributes (`enrolled_on`, `grade`); such a box is called an **associative
entity**.

### A repeatable process

When you are handed a written requirement, these steps produce a first model reliably:

1. Underline the nouns. Keep those the business needs to look up or count; the rest are
   attributes or noise.
2. Circle the verbs that connect two kept nouns. Each is a candidate relationship.
3. For every relationship, ask the four cardinality questions (minimum and maximum, in both
   directions).
4. Give every entity an identifier — something that tells two instances apart (see
   [[c7-relational-keys]]).
5. Place each attribute on the one entity or relationship it describes. If an attribute seems to
   describe two things, it probably belongs to a relationship.

**Weak entities** deserve a mention. A `Lesson` might be identified only *within* its course —
"lesson 3 of course 42" — rather than globally. An entity whose identity depends on a parent is
weak; in the tables, its key includes the parent's key (`(course_id, lesson_no)`), or it gets a
surrogate key with a `UNIQUE (course_id, lesson_no)` constraint so the business identity is still
enforced.

### From diagram to tables

The mapping from ER model to relational schema is mechanical, which is why the diagram is worth
drawing first:

| ER element | Becomes |
|---|---|
| Entity | A table; its identifier becomes the primary key |
| Simple attribute | A column with a type and, usually, `NOT NULL` |
| Composite attribute | Several columns |
| Multi-valued attribute | A child table with a foreign key to the owner |
| One-to-many relationship | A foreign key column on the "many" side |
| Many-to-many relationship | A junction table with two foreign keys |
| One-to-one relationship | A foreign key with a `UNIQUE` constraint (or a shared primary key) |
| Relationship attribute | A column on whichever table holds the relationship |

The one thing the diagram cannot tell you is whether every column is in the right table. That
check uses functional dependencies, later in this lesson.

## Cardinality & Optionality {#c7-cardinality-optionality}

Every relationship end answers two questions. **Cardinality** (the maximum) asks: *at most how
many* instances on this side can be associated with one instance on the other side — one or
many? **Optionality** (the minimum, also called *participation* or *modality*) asks: *must* there
be at least one, or can there be none? Together they are written as a pair, minimum then
maximum: `0..1`, `1..1`, `0..*`, `1..*`.

In crow's-foot notation the symbol nearest the box is the maximum and the outer symbol is the
minimum:

| Symbol at the line end | Mermaid | Meaning |
|---|---|---|
| Bar, bar | `\|\|` | exactly one (1..1) |
| Ring, bar | `o\|` or `\|o` | zero or one (0..1) |
| Bar, crow's foot | `\|{` or `}\|` | one or more (1..*) |
| Ring, crow's foot | `o{` or `}o` | zero or more (0..*) |

Take "each course is taught by exactly one instructor; an instructor may teach no courses yet."
From the course's point of view, the instructor end is `1..1`. From the instructor's point of
view, the course end is `0..*`. Both directions matter: they become different constraints.

### How each answer becomes a constraint

The maximum decides **where the foreign key goes**. If a course has at most one instructor, the
course row can hold a single `instructor_id` column. If the maximum were "many" on both sides,
neither row could hold it, and you need a junction table
([[c7-one-many-many-many]]).

The minimum decides **whether that column may be `NULL`**:

```sql title="Optionality as NOT NULL"
CREATE TABLE instructors (
  id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  full_name TEXT NOT NULL
);

CREATE TABLE courses (
  id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  title         TEXT NOT NULL,
  -- 1..1: every course has exactly one instructor
  instructor_id BIGINT NOT NULL REFERENCES instructors (id),
  -- 0..1: a course may or may not have a co-instructor
  co_instructor_id BIGINT REFERENCES instructors (id)
);
```

`instructor_id BIGINT NOT NULL REFERENCES instructors (id)` encodes "exactly one": the foreign
key guarantees that any value points at a real instructor, and `NOT NULL` guarantees there is a
value. Drop the `NOT NULL` and the minimum becomes zero. Remember that a foreign key alone allows
`NULL`; PostgreSQL only checks the reference when the value is present.

The other direction — "an instructor teaches *zero or more* courses" — needs nothing, because
zero rows referencing an instructor is always allowed. The awkward case is a minimum of one on
the many side: "every order has **at least one** line item". A foreign key on `order_items`
cannot say that, because the rule is about the *absence* of child rows. Your options are, in
order of preference:

1. Enforce it in the code path that creates orders, inside one transaction that inserts the order
   and its items together (see [[c7-transactions]]).
2. Use a constraint trigger declared `DEFERRABLE INITIALLY DEFERRED`, which runs at commit and
   can count child rows (see [[c7-deferrable-constraints]] and [[c7-triggers]]).
3. Accept `0..*` in the database and treat an empty order as a valid draft state.

Many teams pick the third option deliberately: it matches how orders are often built (create
the header, then add items), and the rule moves to the "submit order" step.

> [!TIP] Ask about time
> Optionality often depends on lifecycle. A shipment has no tracking number until it is
> dispatched, so `tracking_number` is `0..1` even though "every shipped parcel has one". Ask
> "is this true for the whole life of the row, from the first insert?" before adding `NOT NULL`.

## One-to-One, One-to-Many & Many-to-Many {#c7-one-many-many-many}

Relationships are classified by their maximum cardinality on each side. Each kind has a standard
translation into tables, and knowing the three patterns covers almost every schema you will see.

### One-to-many

A **one-to-many** relationship (1:N) associates one instance on one side with any number on the
other: one instructor, many courses; one customer, many orders. It is by far the most common.

The rule: **put the foreign key on the "many" side.** Each course row stores the id of its one
instructor. Putting it the other way — an instructor row storing a list of course ids — would
need a multi-valued column, which breaks first normal form and cannot be protected by a foreign
key.

```sql title="One-to-many: lessons belong to a course"
CREATE TABLE lessons (
  id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  course_id BIGINT NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
  lesson_no INT    NOT NULL CHECK (lesson_no > 0),
  title     TEXT   NOT NULL,
  UNIQUE (course_id, lesson_no)
);
```

Three choices are packed in here. `ON DELETE CASCADE` says that lessons have no meaning without
their course, so deleting a course deletes its lessons; for a relationship like customer → orders
you would usually prefer the default (`NO ACTION`, which rejects the delete) because orders are
financial records. `UNIQUE (course_id, lesson_no)` encodes the weak-entity identity from the ER
section. And because that unique constraint creates an index whose first column is `course_id`,
lookups of "all lessons of course 42" are already indexed.

> [!IMPORTANT] PostgreSQL does not index foreign keys for you
> A `PRIMARY KEY` or `UNIQUE` constraint creates an index automatically. A `REFERENCES` clause
> does not. Without an index on the referencing column, joins from parent to children scan the
> child table, and every delete of a parent row must scan the child table to check or cascade.
> Index foreign key columns unless an existing index already starts with them.

### Many-to-many

A **many-to-many** relationship (M:N) allows many on both sides: a student enrols in many
courses, and a course has many students. Neither table can hold the foreign key, so you add a
third table — a **junction table** (also called a join, link, bridge or associative table) — with
one row per pair:

```sql title="Many-to-many: enrolments"
CREATE TABLE students (
  id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  email     TEXT NOT NULL UNIQUE,
  full_name TEXT NOT NULL
);

CREATE TABLE enrolments (
  student_id  BIGINT NOT NULL REFERENCES students (id),
  course_id   BIGINT NOT NULL REFERENCES courses (id),
  enrolled_on DATE   NOT NULL DEFAULT CURRENT_DATE,
  grade       TEXT   CHECK (grade IN ('A', 'B', 'C', 'D', 'F')),
  PRIMARY KEY (student_id, course_id)
);

-- The primary key index starts with student_id; this one serves course -> students.
CREATE INDEX enrolments_course_id_idx ON enrolments (course_id);
```

The composite primary key `(student_id, course_id)` is what makes this a *set* of pairs: the
same student cannot be enrolled twice in the same course. Its index answers "which courses is
student 17 in?"; the second index answers "who is in course 42?". A many-to-many relationship is
really two one-to-many relationships meeting in the junction table, which is exactly how ORMs
such as JPA model it (`@ManyToMany` with a `@JoinTable`, or two `@ManyToOne`s on an explicit
entity when the link has attributes like `grade`).

Should the pair be the primary key, or should the junction table get its own `id`? If the pair
can occur only once and nothing references enrolments, the composite key is simpler. If a
student may re-enrol in the same course later (so pairs repeat), or other tables need to point
at an enrolment, give it a surrogate `id` and keep whatever uniqueness the business requires as a
`UNIQUE` constraint — for example `UNIQUE (student_id, course_id, term)`.

### One-to-one

A **one-to-one** relationship (1:1) allows at most one on each side: a student has at most one
billing profile, and each billing profile belongs to one student. There are two standard
translations.

**Foreign key plus `UNIQUE`.** Put the foreign key on the optional side and make it unique, so
no two billing profiles can point at the same student:

```sql title="One-to-one with a unique foreign key"
CREATE TABLE billing_profiles (
  id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  student_id BIGINT NOT NULL UNIQUE REFERENCES students (id) ON DELETE CASCADE,
  vat_number TEXT,
  country    CHAR(2) NOT NULL
);
```

Without `UNIQUE` this is a one-to-many relationship — the difference between 1:1 and 1:N in the
tables is a single keyword.

**Shared primary key.** Make the child's primary key also the foreign key:
`student_id BIGINT PRIMARY KEY REFERENCES students (id)`. This guarantees 1:1 just as well, saves
a column and an index, and signals that the child is an extension of the parent. It is the usual
shape when a wide table is split vertically.

Why have a one-to-one at all, instead of more columns on `students`? Good reasons are: the
extra columns are optional as a group (most students have no billing profile, so the columns
would be mostly `NULL`); they have different access rules (sensitive data in a table with
tighter privileges or [[c7-row-level-security]]); they are large and rarely read; or they
belong to a different part of the system. Without such a reason, one table is simpler.

| Relationship | Foreign key goes | Extra constraint |
|---|---|---|
| One-to-many | On the "many" table | Index the foreign key column |
| Many-to-many | In a junction table, twice | Primary key or `UNIQUE` on the pair; index the second column |
| One-to-one | On the optional side | `UNIQUE` on the foreign key, or use it as the primary key |

### Self-referencing relationships

A relationship can connect an entity to itself: an employee has a manager who is also an
employee; a category has a parent category. The pattern is identical — a nullable foreign key on
the same table, `manager_id BIGINT REFERENCES employees (id)` — and the minimum must be zero,
because the top of the tree has no parent. Querying such hierarchies uses
[[c7-self-join]] for one level and [[c7-recursive-cte]] for any depth.

## Keys in the Relational Model {#c7-relational-keys}

A **key** is a set of columns whose values identify a row. Keys are the backbone of a relational
schema: they are how you say "this row", how other tables refer to it, and how the database
prevents the same thing from being recorded twice.

The relational model treats a table as a *set* of rows, and sets have no duplicates. In practice
SQL tables can hold identical rows unless a constraint stops them, which is one reason every
table should have a primary key. Identical rows cannot be updated or deleted individually
through standard SQL, because no `WHERE` clause can tell them apart.

The vocabulary, from broadest to narrowest:

| Term | Meaning |
|---|---|
| **Superkey** | Any set of columns whose values are unique across all rows that could ever exist |
| **Candidate key** | A superkey with no unnecessary columns — remove any one and it stops being unique |
| **Primary key** | The one candidate key chosen as the main identifier |
| **Alternate key** | Every other candidate key; enforce each with `UNIQUE` |
| **Composite key** | Any key made of more than one column |
| **Foreign key** | Columns in one table whose values must match a key in another (or the same) table |

The first two are defined in [[c7-superkey-candidate]]. This section is about what PostgreSQL
does with the declared ones.

A **primary key** constraint is `UNIQUE` plus `NOT NULL` on the column set, and PostgreSQL builds
a unique B-tree index to enforce it. A table can have at most one. Choose it as the identifier
that is stable, compact and never `NULL`, because it is copied into every foreign key that
references the table.

An **alternate key** is just as much a key; it is merely not the one you picked. If students
are identified by an `id` but emails must also be unique, then `email` is an alternate key and
must be declared `UNIQUE`. Forgetting this is the most common key bug: the surrogate `id` is
unique by construction, so nothing stops two rows for the same real person.

```sql title="Primary key, alternate keys, and a case-insensitive key"
CREATE TABLE accounts (
  id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  username TEXT NOT NULL UNIQUE,   -- alternate key
  email    TEXT NOT NULL
);

-- Emails should be unique ignoring case. A UNIQUE constraint takes only plain columns,
-- so an expression key is written as a unique index.
CREATE UNIQUE INDEX accounts_email_lower_key ON accounts (lower(email));
```

Two PostgreSQL details trip people up. First, a `UNIQUE` constraint lists columns only;
`UNIQUE (lower(email))` inside `CREATE TABLE` is a syntax error, so expression and partial keys
are written as unique indexes ([[c7-unique-indexes]]). Second, `UNIQUE` treats `NULL`s as
distinct by default, so any number of rows may have `NULL` in a unique column. PostgreSQL 15 added
`UNIQUE NULLS NOT DISTINCT` for the cases where at most one `NULL` should be allowed.

A **foreign key** must reference columns that are a primary key or have a `UNIQUE` constraint
(or a non-partial unique index) on the referenced table, because "the row it points at" must be
a single row. Its type should match the referenced key's type.

Keys also carry meaning for soft-deleted data. If rows are hidden with `deleted_at` rather than
deleted, "email is unique" usually means "unique among live rows", which is a partial unique
index: `CREATE UNIQUE INDEX ... ON accounts (lower(email)) WHERE deleted_at IS NULL`
(see [[c7-partial-indexes]]).

## Superkeys & Candidate Keys {#c7-superkey-candidate}

A **superkey** is any set of columns that is guaranteed to have different values in every row of
the table — not just the rows present today, but every row the business rules allow. A
**candidate key** is a superkey that is *minimal*: removing any column from it would allow
duplicates. Candidate keys are the real identifiers; superkeys are candidate keys with extra
columns along for the ride.

Take a table of students:

| id | email | national_id | full_name | city |
|---|---|---|---|---|
| 1 | asha@example.com | X123 | Asha Rao | Pune |
| 2 | ben@example.com | Y456 | Ben Ode | Lagos |
| 3 | chen@example.com | Z789 | Chen Li | Pune |

Suppose the rules are: `id` is unique, `email` is unique, `national_id` is unique, and names and
cities can repeat.

- `{id}` is a superkey and a candidate key — one column cannot be made smaller.
- `{id, full_name}` is a superkey (two rows can never share an `id`, so they can never share
  both) but not a candidate key: `full_name` is unnecessary.
- `{email}` and `{national_id}` are candidate keys too.
- `{full_name, city}` is not a superkey. In this sample it happens to be unique, but two Asha
  Raos can live in Pune. **Keys come from rules, not from the data you happen to have.** A query
  that finds no duplicates today proves nothing about tomorrow.
- The set of *all* columns is always a superkey (if duplicate rows are banned), and so is any
  superset of a superkey.

So this table has three candidate keys. The designer picks one as the primary key — here `id` —
and the other two become alternate keys with `UNIQUE` constraints. A column that belongs to *any*
candidate key is called a **prime attribute** (`id`, `email`, `national_id`); the rest
(`full_name`, `city`) are non-prime. That distinction is exactly what the definitions of second
and third normal form use, in [[c7-second-normal-form]] and [[c7-third-normal-form]].

### Composite candidate keys

Candidate keys can need several columns. In the `enrolments` junction table, neither
`student_id` nor `course_id` is unique alone, but the pair is — and removing either column breaks
uniqueness, so `{student_id, course_id}` is a candidate key. Minimality is about removing
columns, not about the number of columns: a three-column candidate key is fine if none of the
three can go.

A table may also have candidate keys of different sizes. A timetable with columns
`(room, slot, course)` where a room holds one course per slot and a course meets once per slot
has candidate keys `{room, slot}` and `{course, slot}`. Both are minimal; neither is "better".

### Finding candidate keys systematically

For small tables, reasoning as above is enough. For a precise method, write down the functional
dependencies (next section) and compute **closures**: a set of columns is a superkey exactly when
everything else can be derived from it. Two shortcuts make the search fast:

- A column that never appears on the right-hand side of any dependency must be in *every*
  candidate key, because nothing can derive it.
- Once a set is a superkey, none of its supersets need checking for minimality — they are all
  superkeys but not candidate keys.

## Natural vs Surrogate Keys {#c7-natural-surrogate-keys}

A **natural key** is a candidate key made of data that means something in the real world: an
ISBN for books, an ISO country code, an email address, a vehicle registration. A **surrogate
key** is a value with no business meaning, generated by the system purely to identify the row:
an auto-incrementing integer or a UUID. The question is which one becomes the *primary key*,
and therefore the value copied into every referencing table.

Natural keys look attractive: they already exist, users understand them, and you avoid an extra
column. Their problems show up later:

- **They change.** People change email addresses; companies rename product codes; countries split.
  When a primary key changes, every foreign key pointing at it must change too. PostgreSQL can
  do that with `ON UPDATE CASCADE`, but on large tables it is a heavy, locking operation, and
  copies of the key outside the database (logs, caches, URLs, other services) do not cascade.
- **They are not as unique as they look.** Two people can share a name; national ID formats
  differ between countries and some people have none; some ISBNs were reissued.
- **They can be missing at insert time.** If the natural value is not known yet, it cannot be a
  primary key, which must be `NOT NULL`.
- **They are often wide.** A composite natural key of three text columns makes every foreign key
  three text columns, and every index on those foreign keys larger.
- **They can leak.** An email or national ID in a URL or log line is personal data.

A surrogate key avoids all of those: it never changes because it means nothing, it is compact
(an 8-byte `bigint`), and it exists from the first insert.

```sql title="Surrogate primary key, natural key still enforced"
CREATE TABLE books (
  id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,  -- surrogate
  isbn13    CHAR(13) NOT NULL UNIQUE,                         -- natural, alternate key
  title     TEXT NOT NULL
);
```

The essential discipline is in the second line. **A surrogate key does not replace the natural
key; it sits beside it.** If `isbn13` loses its `UNIQUE` constraint, the table can hold the same
book twice under two ids, and nothing in the surrogate key will notice.

### Natural keys that work

Natural keys are a good primary key when the value is truly stable, standard and small. ISO 3166
country codes (`'IN'`, `'NG'`), ISO 4217 currency codes (`'EUR'`), and internal status codes in a
lookup table are typical. A table such as `currencies (code CHAR(3) PRIMARY KEY, name TEXT)` is
clearer with the natural key, and referencing rows read naturally (`currency = 'EUR'` instead of
`currency_id = 7`). Junction tables also commonly use the composite of their two foreign keys, as
in `enrolments` above.

### Choosing a surrogate type

| Option | Notes |
|---|---|
| `bigint GENERATED ALWAYS AS IDENTITY` | The default choice. SQL-standard identity column, PostgreSQL 10+. 8 bytes, ordered, fast. See [[c7-identity-columns]]. |
| `bigserial` / `serial` | Older PostgreSQL shorthand for an integer plus a sequence. Works, but identity columns are preferred in new schemas; see [[c7-serial-legacy]]. |
| `uuid` (random, version 4) | 16 bytes. Can be generated anywhere — by clients or several services — without coordination, and does not reveal row counts. `gen_random_uuid()` is built in from PostgreSQL 13. Random values scatter inserts across the B-tree index, which costs cache and write efficiency on large tables. |
| `uuid` (time-ordered, version 7) | Keeps the "generate anywhere" benefit while inserting near the end of the index like an integer. PostgreSQL 18 adds a built-in `uuidv7()`; on earlier versions, generate it in the application. See [[c7-uuid]]. |

Prefer `bigint` over `int`: a 4-byte `int` runs out at about 2.1 billion, and widening a primary
key that dozens of foreign keys copy is a painful migration. Identity values can have gaps (a
rolled-back insert still consumes its number), so never treat them as a gapless counter such as
an invoice number.

> [!MISTAKE] Exposing sequential ids
> A public URL like `/invoices/1042` lets anyone guess `/invoices/1043`. That is an authorisation
> bug, not a key-choice bug — the server must check ownership either way — but sequential ids
> also reveal how many invoices exist. Teams often keep a `bigint` primary key internally and
> expose a separate random public identifier (a UUID with a `UNIQUE` constraint).

## Functional Dependencies {#c7-functional-dependencies}

A **functional dependency** (FD) is a rule of the form `X → Y`, read "X determines Y": any two
rows that agree on the columns in `X` must also agree on the columns in `Y`. In a table of
orders, `customer_id → customer_email` means that whenever two rows have the same
`customer_id`, they must have the same `customer_email`. Functional dependencies are the
precise language behind "this fact describes that thing", and they are what keys and normal
forms are defined from.

Like keys, functional dependencies are **statements about the business rules**, not
observations about current data. `zip → city` holds if the rules say one postcode belongs to one
city. Data can only *disprove* an FD — finding two rows with the same `X` but different `Y` — and
that is useful for auditing an existing table:

```sql title="Looking for rows that break zip -> city"
SELECT zip, COUNT(DISTINCT city) AS cities
FROM addresses
GROUP BY zip
HAVING COUNT(DISTINCT city) > 1;
```

On a table where postcode `94105` appears once as `'San Francisco'` and once as `'SF'`:

```output
  zip  | cities
-------+--------
 94105 |      2
(1 row)
```

That one result row is a broken dependency — the same fact stored two ways — and exactly the
kind of drift that [[c7-normalization]] prevents by storing the city once per postcode. (Real
postcode systems do not always map one postcode to one city, which is a reminder that FDs must
come from the actual rules of the domain.)

### Keys are functional dependencies

A key and an FD are the same idea seen from two sides. A set of columns `K` is a **superkey**
exactly when `K → (all columns)`: once you know `K`, the whole row is determined. A candidate key
is a minimal such `K`. So listing the FDs of a table is enough to find its keys.

Some vocabulary:

- An FD is **trivial** if `Y` is part of `X`, such as `{order_id, product_id} → product_id`. It
  always holds and says nothing.
- An FD is **full** if no proper part of `X` also determines `Y`. `{order_id, product_id} → qty`
  is full if `qty` depends on both. `{order_id, product_id} → unit_price` is *not* full if
  `product_id → unit_price` already holds — that is a **partial dependency**, the defect second
  normal form removes.
- A chain `A → B` and `B → C` (where `B` does not determine `A`) gives `A → C`
  **transitively** — the defect third normal form removes.

### Deriving new dependencies

From a few stated FDs, others follow. **Armstrong's axioms** are three rules that derive every FD
implied by a given set, and nothing that is not implied:

1. **Reflexivity** — if `Y` is part of `X`, then `X → Y` (the trivial FDs).
2. **Augmentation** — if `X → Y`, then `XZ → YZ` for any columns `Z`.
3. **Transitivity** — if `X → Y` and `Y → Z`, then `X → Z`.

Useful consequences are *union* (`X → Y` and `X → Z` give `X → YZ`) and *decomposition*
(`X → YZ` gives `X → Y` and `X → Z`). Note what is **not** a rule: `XY → Z` does *not* give
`X → Z`. If you need both the order and the product to know the quantity, the order alone does
not determine it.

### Attribute closure

In practice you rarely apply the axioms by hand. Instead you compute the **closure** of a set of
columns, written `X+`: every column that `X` determines. The algorithm is a loop: start with `X`;
whenever some FD has its whole left side inside what you have, add its right side; stop when
nothing changes.

Consider a single wide table `order_lines(order_id, product_id, customer_id, customer_email,
qty, unit_price)` with these rules:

- `order_id → customer_id` (an order belongs to one customer)
- `customer_id → customer_email` and `customer_email → customer_id` (emails are unique)
- `product_id → unit_price` (one current price per product)
- `{order_id, product_id} → qty`

```python title="closure.py"
def closure(attrs, fds):
    """Return every attribute determined by attrs under the given FDs."""
    result = set(attrs)
    changed = True
    while changed:
        changed = False
        for lhs, rhs in fds:
            # If we already know every attribute on the left, we learn the right.
            if lhs <= result and not rhs <= result:
                result |= rhs
                changed = True
    return result

def fd(lhs, rhs):
    return (set(lhs.split()), set(rhs.split()))

ALL = set("order_id product_id customer_id customer_email qty unit_price".split())
FDS = [
    fd("order_id", "customer_id"),
    fd("customer_id", "customer_email"),
    fd("customer_email", "customer_id"),
    fd("product_id", "unit_price"),
    fd("order_id product_id", "qty"),
]

for start in ["order_id", "order_id product_id", "customer_email product_id"]:
    c = closure(start.split(), FDS)
    print(f"{{{start}}}+ = {sorted(c)}")
    print("  superkey:", c == ALL)
```

```output
{order_id}+ = ['customer_email', 'customer_id', 'order_id']
  superkey: False
{order_id product_id}+ = ['customer_email', 'customer_id', 'order_id', 'product_id', 'qty', 'unit_price']
  superkey: True
{customer_email product_id}+ = ['customer_email', 'customer_id', 'product_id', 'unit_price']
  superkey: False
```

Trace the second case. Start with `{order_id, product_id}`. `order_id → customer_id` adds
`customer_id`; `customer_id → customer_email` adds the email; `product_id → unit_price` adds the
price; the composite FD adds `qty`. Every column is now present, so `{order_id, product_id}` is a
superkey. Neither column alone reaches everything (`{order_id}+` lacks the product columns), so
it is minimal: a candidate key. The third case shows that the email cannot replace the order,
because nothing determines `order_id` except itself — and by the shortcut from the previous
section, `order_id` and `product_id` never appear on a right-hand side, so they must be in every
candidate key.

The closures also expose the design problem. `unit_price` is determined by `product_id`, which
is only *part* of the key, and `customer_email` reaches the key only through `customer_id`. Each
such dependency means a fact repeated on many rows — the product's price on every line that sells
it, the customer's email on every line of every order. [[c7-normalization]] uses exactly these
FDs to split the table so each fact is stored once.

## How it works internally

When PostgreSQL enforces the design, each constraint becomes concrete machinery. A primary key or
unique constraint is backed by a unique B-tree index; on every insert or key update, PostgreSQL
descends the index to check for an existing live entry with the same value, so uniqueness checks
cost about the same as an index lookup (see [[c7-btrees]]). A foreign key is implemented with
internal triggers: inserting or updating a child row looks up the parent through the parent's
unique index and takes a `FOR KEY SHARE` row lock on it, so the parent cannot be deleted before
the child's transaction commits; deleting or re-keying a parent row searches the child table for
references, which is why an unindexed foreign key column makes parent deletes slow
([[c7-row-locks]]). `NOT NULL` and `CHECK` are evaluated on the new row version itself and cost
almost nothing. Constraints are checked at the end of each statement by default; deferrable
constraints can postpone the check to commit, which is how the "at least one child" rule can be
made to work.

## Worked example: from requirement to schema

Requirement: "A library lends books to members. Each book title has an ISBN and may have several
physical copies. A member can borrow many copies over time; a copy is out with at most one member
at a time. We must keep loan history with borrow and return dates."

**Entities.** `Member`, `Title` (the ISBN-level book), `Copy` (one physical item), `Loan`
(borrow events). `Loan` is an entity because it has attributes and history.

**Relationships and cardinality.** A title has `1..*` copies over its life but may have `0`
when first catalogued, so `0..*`; each copy is of exactly one title (`1..1`). A member has
`0..*` loans; each loan is of exactly one member and exactly one copy. "At most one open loan
per copy" is a rule about a subset of loans.

**Keys and dependencies.** `isbn13 → title, author` (natural key of titles). Copies get a
barcode printed on the spine — a natural key — but barcodes are sometimes re-labelled, so the
copy gets a surrogate key with `barcode UNIQUE`. In loans, `loan id → everything`, and the
open-loan rule is a key on a subset.

```sql title="library.sql"
CREATE TABLE members (
  id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  email     TEXT NOT NULL,
  full_name TEXT NOT NULL
);
CREATE UNIQUE INDEX members_email_key ON members (lower(email));

CREATE TABLE titles (
  isbn13 CHAR(13) PRIMARY KEY,         -- stable, standard natural key
  title  TEXT NOT NULL,
  author TEXT NOT NULL
);

CREATE TABLE copies (
  id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  isbn13  CHAR(13) NOT NULL REFERENCES titles (isbn13),
  barcode TEXT NOT NULL UNIQUE
);
CREATE INDEX copies_isbn13_idx ON copies (isbn13);

CREATE TABLE loans (
  id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  copy_id     BIGINT NOT NULL REFERENCES copies (id),
  member_id   BIGINT NOT NULL REFERENCES members (id),
  borrowed_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  returned_at TIMESTAMPTZ,
  CHECK (returned_at IS NULL OR returned_at >= borrowed_at)
);
CREATE INDEX loans_member_id_idx ON loans (member_id);
-- At most one open loan per copy: a key over the rows where returned_at IS NULL.
CREATE UNIQUE INDEX loans_one_open_per_copy ON loans (copy_id) WHERE returned_at IS NULL;
```

Walk through the decisions. `titles` uses the ISBN as its primary key because it is standard and
does not change. `copies` gets a surrogate key because barcodes can be replaced, yet `barcode`
stays `UNIQUE` so a scanner lookup finds one copy. Loans are history, so the same copy appears in
many loans; the business rule "a copy is out with at most one member at a time" is not a key on
the whole table but on the open rows, and the partial unique index states that rule exactly —
a second open loan for the same copy fails with a unique violation instead of silently
double-lending. The `CHECK` keeps return dates sane. Each foreign key column has an index, either
explicitly or as the first column of an existing one (`loans_one_open_per_copy` only covers open
loans, so a full index on `copy_id` would be worth adding if you query loan history by copy).

## In real systems

Most production schemas are designed in this order: sketch the ER model in a design document,
agree the cardinalities with product owners (the "can a … ever have two …?" questions catch most
misunderstandings early), then write migrations with a tool such as Flyway or Liquibase so the
schema is versioned in the repository ([[c7-schema-migrations]]).

Conventions keep large schemas readable: `snake_case` names, plural or singular table names
chosen once and used everywhere, foreign key columns named `<referenced>_id`, and constraint names
that say what they protect ([[c7-named-constraints]]), because the constraint name is what appears
in the error your application logs. Types are chosen to make invalid states unrepresentable:
`timestamptz` for instants, `numeric` or integer minor units for money (never floating point),
`text` with `CHECK` for short codes ([[c7-postgresql-types]]).

When using an ORM such as Hibernate, design the schema first or together with the entities, and
let the ORM *validate* it rather than generate it: `@ManyToOne` maps to the foreign key column,
`@OneToMany(mappedBy = …)` is the inverse side of the same column, and `@ManyToMany` maps to a
junction table. Constraints still belong in the database — application validation is bypassed by
scripts, other services and race conditions between two concurrent requests, whereas a unique
index is not.

Flexible attributes are a frequent pressure point. A `jsonb` column suits sparse, varying
attributes that are read as a whole (product specifications that differ per category). It is a
poor substitute for a relationship: you cannot put a foreign key inside JSON, and constraints
on its contents need `CHECK` expressions ([[c7-json-jsonb]]).

## Trade-offs and alternatives

| Decision | Benefit | Cost |
|---|---|---|
| Many constraints (FK, `UNIQUE`, `CHECK`, `NOT NULL`) | Invalid data rejected at the boundary; schema documents the rules | Small write cost; changes need migrations; bulk loads must respect order |
| Surrogate primary keys | Stable, compact, uniform joins | Extra column; must still enforce natural keys separately |
| Natural primary keys | Meaningful, fewer joins for codes | Painful when the value changes or turns out non-unique |
| Composite keys on junction tables | Pair uniqueness for free; no extra column | Wider foreign keys if other tables reference the link |
| `jsonb` for attributes | No migration per new attribute | No foreign keys inside; weaker typing; harder constraints |

Event sourcing and document databases are genuine alternatives when the domain is mostly
append-only events or self-contained documents, but they move integrity rules into application
code. For transactional systems where money, stock or permissions are involved, a well-keyed
relational schema remains the default.

## Common mistakes

- **Surrogate key without the natural key's `UNIQUE`.** The table silently fills with duplicates of
  the same user or product. Fix: every real-world identifier gets a `UNIQUE` constraint or index.
- **No index on foreign key columns.** Joins and parent deletes scan the child table. Fix: index the
  referencing columns, or make sure an existing index starts with them.
- **Inferring keys or dependencies from sample data.** "No duplicates in the spreadsheet" is not a
  rule. Fix: ask what the business guarantees.
- **Lists in a column.** `course_ids TEXT` holding `'3,7,12'` cannot be joined efficiently, cannot
  have a foreign key and is updated by string surgery. Fix: a junction table.
- **Using `NOT NULL` for a value that arrives later.** Inserts fail or are filled with fake values
  such as `''`. Fix: model the lifecycle; allow `NULL` until the state where it is required, and
  use a `CHECK` such as `CHECK (status <> 'shipped' OR tracking_number IS NOT NULL)`.
- **Writing `UNIQUE (lower(email))` in `CREATE TABLE`.** It is a syntax error in PostgreSQL. Fix:
  `CREATE UNIQUE INDEX ... ON t (lower(email))`.
- **One-to-one by accident.** Making a foreign key `UNIQUE` when the business later needs several
  (two billing profiles for different countries). Fix: confirm the maximum with the business; it
  is easier to add `UNIQUE` later than to remove it from a populated table with application code
  that assumes one.

## Interview perspective

**"How do you model a many-to-many relationship?"** A junction table with two foreign keys,
uniqueness on the pair (composite primary key or `UNIQUE`), and an index on the second column so
both directions are fast. Strong answers mention that relationship attributes (role, grade,
quantity) live in the junction table and that it then often deserves a name of its own
(`enrolments`, not `student_course`).

**"Natural or surrogate key?"** A good answer is conditional: surrogate `bigint` identity by
default because real-world identifiers change and are wide; natural keys for stable standard
codes. Then add the follow-up interviewers are listening for — the natural key still needs a
`UNIQUE` constraint.

**"What is the difference between a superkey and a candidate key?"** Any unique column set versus
a minimal one. Show an example: `{id, name}` is a superkey, `{id}` the candidate key. Mention
that a table can have several candidate keys and the primary key is a choice among them.

**"What is a functional dependency, and why do you care?"** `X → Y` means equal `X` forces equal
`Y`. They define keys (a superkey determines every column) and expose redundancy: a dependency
on a non-key is a fact repeated on many rows. Follow-up: compute a closure on a small example to
find a key.

**"UUID or bigint primary key?"** Bigint is smaller and index-friendly; UUIDs are generated
without coordination and do not leak counts. Random v4 UUIDs fragment the index on large write
volumes; time-ordered v7 UUIDs largely remove that cost.

## Practice

1. Draw a crow's-foot diagram for: "A hospital has departments. Each doctor works in one
   department. Patients have appointments with doctors at a time; a patient can see many doctors
   and a doctor sees many patients. Each department has at most one head, who is one of its
   doctors." Mark minimum and maximum on every line.
2. Translate your diagram into PostgreSQL `CREATE TABLE` statements. Which relationship needs a
   junction table? How do you make sure a department head is a doctor *of that department*?
   (Hint: a composite foreign key `(head_id, id)` referencing a `UNIQUE (id, department_id)` on
   doctors.)
3. A table `flights(flight_no, date, gate, pilot_id, departure_time)` has the rules: a flight
   number flies once per day; a gate holds one flight at a given date and time; a pilot flies one
   flight at a given date and time. List its candidate keys.
4. Using the `closure` function above, find all candidate keys of `R(A, B, C, D)` with FDs
   `A → B`, `B → C`, `C → A`. (Answer: `{A, D}`, `{B, D}`, `{C, D}`.)
5. A colleague proposes `users.email` as the primary key "because it is unique anyway". Write the
   three-sentence reply.

```quiz
Q: Each order has exactly one customer; a customer can have zero or more orders. How is this encoded?
- [ ] A `customer_ids` column on `orders`
- [x] `orders.customer_id BIGINT NOT NULL REFERENCES customers (id)`
- [ ] `customers.order_id BIGINT REFERENCES orders (id)`
- [ ] A junction table `customer_orders` with a composite primary key
> The foreign key goes on the "many" side, and `NOT NULL` encodes the minimum of one. Putting
> `order_id` on customers would allow only one order per customer. A junction table would allow
> an order to have several customers, which the rule forbids.
```

```quiz
Q: A table has a surrogate `id` primary key and an `email` column that must be unique. Which statement is true?
- [ ] The primary key already prevents duplicate emails
- [ ] `email` is a superkey but not a candidate key
- [x] `email` is an alternate key and needs its own `UNIQUE` constraint
- [ ] `email` cannot be a key because `id` exists
> `id` is unique by construction, so it does nothing to stop two rows with the same email.
> `email` is a minimal unique column set — a candidate key — and since it was not chosen as the
> primary key it is an alternate key, enforced with `UNIQUE`.
```

```quiz
Q: Given `A → B` and `{A, C} → D`, which dependency follows?
- [ ] `C → D`
- [ ] `A → D`
- [x] `{A, C} → {B, D}`
- [ ] `B → A`
> Augmenting `A → B` with `C` gives `{A, C} → {B, C}`, so `{A, C} → B`; union with `{A, C} → D`
> gives `{A, C} → {B, D}`. `A → D` does not follow: `D` needs both `A` and `C`, and a
> left side cannot be shrunk.
```

```quiz
Q: Why must you usually create an index on a foreign key column in PostgreSQL yourself?
- [ ] Foreign keys cannot be enforced without one
- [x] PostgreSQL indexes primary and unique keys automatically, but not referencing columns
- [ ] Indexes make foreign keys deferrable
- [ ] PostgreSQL forbids joins on unindexed columns
> The referenced side must already be unique, so it has an index. The referencing side gets none
> automatically; without one, parent deletes and parent-to-child joins scan the child table. The
> constraint still works, just slowly.
```

## Quick revision {#quick-revision}

- Design in passes: conceptual (ER diagram) → logical (tables, keys, FDs) → physical (types,
  constraints, indexes).
- Entity = thing with identity you store facts about; attribute = fact; relationship = association,
  can carry attributes.
- Crow's foot: inner symbol = maximum (one/many), outer = minimum (zero/one).
- Maximum decides where the FK goes; minimum decides `NOT NULL`. "At least one child" needs
  application logic or a deferred constraint trigger.
- 1:N → FK on the many side. M:N → junction table, unique pair, index both directions.
  1:1 → FK + `UNIQUE`, or shared primary key.
- PostgreSQL indexes PK and `UNIQUE` automatically; never foreign key columns.
- Superkey = unique column set; candidate key = minimal superkey; primary key = chosen candidate;
  alternate keys = the rest, enforced with `UNIQUE`. Prime attribute = in some candidate key.
- Keys and FDs come from business rules, not current data.
- Surrogate `bigint` identity by default; natural keys for stable standard codes; always keep
  natural keys `UNIQUE`.
- `UNIQUE` allows many `NULL`s unless `NULLS NOT DISTINCT` (PG 15+); expression keys need a
  unique index.
- FD `X → Y`: equal `X` forces equal `Y`. Superkey ⇔ `X+` = all columns. Armstrong: reflexivity,
  augmentation, transitivity.

## Key takeaways {#key-takeaways}

- A schema is a set of business rules; the more of them are written as constraints, the fewer
  bugs can reach the data.
- Cardinality and optionality translate directly: the maximum places the foreign key, the minimum
  sets `NOT NULL`.
- Many-to-many always needs a junction table, and its attributes describe the pair.
- A table can have several candidate keys; choose one primary key and protect every other one
  with `UNIQUE`.
- Surrogate keys solve stability, not uniqueness — the natural key still needs its constraint.
- Functional dependencies define keys and reveal repeated facts, which is the starting point for
  [[c7-normalization]].
