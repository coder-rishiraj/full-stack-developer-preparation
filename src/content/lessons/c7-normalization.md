---
summary: Learn how normalization uses functional dependencies to split tables so each fact is stored exactly once — 1NF, 2NF, 3NF and BCNF, the anomalies they prevent — and when to deliberately denormalize for reads without losing correctness.
difficulty: intermediate
minutes: 65
objectives:
  - Identify insert, update and delete anomalies in a table and trace each to a redundant fact
  - Test a table against 1NF, 2NF, 3NF and BCNF using its candidate keys and functional dependencies
  - Decompose a table losslessly into a higher normal form and explain what dependency preservation means
  - Compare 3NF and BCNF and choose between them for a given schema
  - Design a denormalization with a clear source of truth and a mechanism that keeps the copy correct
---

## Introduction

A table that stores the same fact in many rows will, sooner or later, store it in two different
ways. Copy a customer's email onto each of their orders, and one support agent updating "the
email" on one order leaves the others stale. Every report that reads the email now depends on
which row it happens to pick. Nothing crashed; the data simply stopped telling the truth.

**Normalization** is the discipline of arranging columns into tables so that every fact is
recorded in exactly one place. It is not a matter of taste: it is driven by the
**functional dependencies** of the data — the rules of the form "knowing X tells you Y" from
[[c7-functional-dependencies]]. A series of **normal forms** (1NF, 2NF, 3NF, BCNF, and the rarer
4NF and 5NF) each forbid one kind of redundancy, and each is reached by splitting a table into
smaller ones that can be joined back together without losing or inventing rows.

Normalization is the default for transactional (OLTP) schemas — the tables behind orders,
accounts, bookings and inventory. Its deliberate reversal, **denormalization**, is a tool for
read-heavy paths and analytics, and the last section of this lesson is about using it without
reintroducing the bugs normalization removed.

The SQL examples target PostgreSQL 16. The anomaly demonstration was run in SQLite 3 (it uses
only standard SQL that behaves the same in PostgreSQL); the Python checker was run with Python
3; trigger and materialized-view examples follow the PostgreSQL 16 documentation and were not run.

## Before you start

- [[c7-schema-design]] — entities, relationships and how tables are derived from them.
- [[c7-superkey-candidate]] — candidate keys and **prime attributes** (columns that belong to some
  candidate key). The normal forms are defined in these terms.
- [[c7-functional-dependencies]] — `X → Y`, partial and transitive dependencies, and attribute
  closure. This lesson uses them on every page.
- [[c7-joins]] — normalized data is reassembled with joins.

## The intuition

Think of a well-run office with one filing cabinet per kind of thing: customers, products,
orders. A customer's address lives on the customer's card. An order card says "customer 7" rather
than copying the address. When the customer moves, one card changes and every order instantly
"knows" the new address, because they all point to the same card.

Now picture the alternative: every order card carries a photocopy of the customer's details. To
change an address you must find every photocopy. You cannot record a new customer until they
order something, because customer details exist only on order cards. And shredding a customer's
only order shreds the only record that the customer existed.

Those three failures are the **anomalies**, and each normal form is a rule for spotting one kind
of photocopy. The test is always the same question from schema design: *does every non-key column
describe the key, the whole key, and nothing but the key?* — a well-known summary attributed to
William Kent (1983). "The key" is first normal form's demand for a key at all; "the whole key"
is second normal form; "nothing but the key" is third normal form.

## Insert, Update & Delete Anomalies {#c7-update-anomalies}

An **anomaly** is an operation that the business considers simple but that a badly structured
table makes either impossible or dangerous. They are the *symptoms*; redundancy — the same fact
stored in several rows — is the *cause*. Every anomaly traces back to a column that depends on
something other than the whole key.

Use this table, which stores one row per product on an order:

| order_id | product_id | customer_id | customer_email | product_name | qty |
|---|---|---|---|---|---|
| 100 | 1 | 7 | asha@example.com | Keyboard | 1 |
| 100 | 2 | 7 | asha@example.com | Mouse | 2 |
| 101 | 1 | 7 | asha@example.com | Keyboard | 1 |

Its primary key is `(order_id, product_id)`. Its dependencies are `order_id → customer_id`,
`customer_id → customer_email`, `product_id → product_name` and
`{order_id, product_id} → qty`. Only `qty` depends on the whole key. The email is stored three
times, the product name twice.

### Update anomaly

An **update anomaly** happens when one real-world change requires updating several rows, and
updating only some of them leaves the table contradicting itself. Here is the photocopy problem
in SQL:

```sql title="update_anomaly.sql"
CREATE TABLE order_lines (
  order_id       INT,
  product_id     INT,
  customer_id    INT,
  customer_email TEXT,
  product_name   TEXT,
  qty            INT,
  PRIMARY KEY (order_id, product_id)
);
INSERT INTO order_lines VALUES
  (100, 1, 7, 'asha@example.com', 'Keyboard', 1),
  (100, 2, 7, 'asha@example.com', 'Mouse',    2),
  (101, 1, 7, 'asha@example.com', 'Keyboard', 1);

-- A support tool edits "the customer's email" from the screen showing order 101.
UPDATE order_lines SET customer_email = 'asha@new.example' WHERE order_id = 101;

SELECT DISTINCT customer_id, customer_email FROM order_lines ORDER BY customer_email;
```

```output
 customer_id |  customer_email
-------------+------------------
           7 | asha@example.com
           7 | asha@new.example
(2 rows)
```

Customer 7 now has two emails. The `UPDATE` did exactly what it said; the table's structure
allowed a state the business considers impossible. Code could try to always update every row
(`WHERE customer_id = 7`), but every code path, script and future developer must remember to,
and two concurrent edits can still interleave. A schema where the email is stored once makes the
contradiction unrepresentable.

### Insert anomaly

An **insert anomaly** happens when you cannot record one fact without also inventing another.
To add a new product to this table you need an `order_id`, because it is part of the primary key
and cannot be `NULL`. A product nobody has ordered cannot exist. The same goes for a customer who
has registered but not yet bought anything. The workaround — dummy orders — pollutes every report
that counts orders.

### Delete anomaly

A **delete anomaly** is the mirror image: deleting one fact destroys another. If order 100 is
cancelled and its rows deleted, the only record that product 2 is called "Mouse" disappears
with it. Delete the last order of a customer and the customer's email is gone.

### The common cause

All three anomalies come from the same place: a column (`customer_email`, `product_name`) that
describes something other than the whole key of the table it sits in. The cure is to give each of
those things its own table, keyed by what it depends on:

```sql title="Each fact in one place"
CREATE TABLE customers (id INT PRIMARY KEY, email TEXT NOT NULL UNIQUE);
CREATE TABLE products  (id INT PRIMARY KEY, name  TEXT NOT NULL);
CREATE TABLE orders    (id INT PRIMARY KEY,
                        customer_id INT NOT NULL REFERENCES customers (id));
CREATE TABLE order_items (
  order_id   INT REFERENCES orders (id),
  product_id INT REFERENCES products (id),
  qty        INT NOT NULL CHECK (qty > 0),
  PRIMARY KEY (order_id, product_id)
);
```

Now changing an email is one row; a product exists before anyone orders it; deleting an order
deletes only the order. The rest of the lesson makes this cure systematic.

> [!NOTE] Not every repeated value is redundancy
> The value `1` appears in the `qty` column twice above; that is not redundancy, because each
> `1` is a separate fact about a separate order line. Redundancy means the *same fact* is
> stored more than once — a value that is forced by a dependency to equal another row's value.

## Decomposition: the tool behind every normal form

Every normal form is reached the same way: **decompose** a table into two or more tables, each
holding a subset of the columns. A decomposition is only acceptable if it has two properties.

A decomposition is **lossless** (a *lossless join*) if joining the pieces back together gives
exactly the original rows — no more, no fewer. Splitting a table carelessly can produce
*spurious rows* on rejoin. The guarantee is simple: a split of `R` into `R1` and `R2` is
lossless when the columns they share form a superkey of at least one of them. Splitting
`order_lines` into `orders(order_id, customer_id)` and `order_items(order_id, product_id, qty)`
is lossless because the shared column `order_id` is the key of `orders`: each item row joins to
exactly one order row. Splitting it on `qty` instead would be nonsense, because rows with the
same quantity have nothing to do with each other.

A decomposition is **dependency preserving** if every functional dependency can still be checked
inside a single table — and therefore enforced with a key or constraint — without joining.
Losslessness is mandatory; dependency preservation is desirable, and it is exactly where 3NF
and BCNF differ (see [[c7-bcnf]]).

## First Normal Form {#c7-first-normal-form}

**First normal form (1NF)** requires that a table is a proper relation: every row is
identifiable by a key, every column holds a single value of its type in each row (an **atomic**
value), and there are no **repeating groups** — no set of columns like `phone1`, `phone2`,
`phone3` that are really one multi-valued attribute.

The violations are easy to recognise:

| student_id | name | courses |
|---|---|---|
| 1 | Asha | `SQL, Java` |
| 2 | Ben | `Java` |

The `courses` column holds a comma-separated list. To find who takes Java you must search inside
strings (`LIKE '%Java%'` also matches `JavaScript`); you cannot attach a foreign key to each
course; removing one course means editing text; and nothing stops `'Jvaa'`. The repeating-group
version — columns `course1`, `course2`, `course3` — has a hard upper limit, mostly empty
columns, and queries that must check every column.

The fix is to move the multi-valued attribute to its own table, one row per value:

```sql title="1NF: one row per student-course pair"
CREATE TABLE students (id BIGINT PRIMARY KEY, name TEXT NOT NULL);
CREATE TABLE courses  (id BIGINT PRIMARY KEY, code TEXT NOT NULL UNIQUE);
CREATE TABLE enrolments (
  student_id BIGINT REFERENCES students (id),
  course_id  BIGINT REFERENCES courses (id),
  PRIMARY KEY (student_id, course_id)
);

-- "Who takes Java?" is now an exact, indexable join.
SELECT s.name
FROM students s
JOIN enrolments e ON e.student_id = s.id
JOIN courses c    ON c.id = e.course_id
WHERE c.code = 'JAVA';
```

This is the junction table from [[c7-one-many-many-many]]: a list column is almost always a
many-to-many relationship in disguise.

### What "atomic" really means

Atomicity is relative to how the data is *used*, not to whether a value could be split. A date
can be split into year, month and day, and a name into characters, yet both are atomic because
the database treats them as one value with operations of their own. A full name stored in one
column is fine if the system never needs the family name separately; if it sorts by family name,
storing `'Rao, Asha'` and parsing it is a 1NF smell.

PostgreSQL complicates the textbook picture by offering array and `jsonb` types
([[c7-arrays]], [[c7-json-jsonb]]). A `tags text[]` column is not automatically wrong: if tags
are free-form labels that are always read and written with their row, never referenced by
anything, and searched with a GIN index, an array is a reasonable physical choice. It becomes a
1NF problem the moment the elements are entities with facts of their own (a tag with a colour
and owner), need a foreign key, or are updated individually by concurrent users. The rule of
thumb: **if you would want a foreign key or a `WHERE` on the elements, they need their own
rows.**

Finally, 1NF requires a key. A table without one can hold duplicate rows, which cannot be told
apart, updated or deleted individually. Every table gets a primary key.

## Second Normal Form {#c7-second-normal-form}

**Second normal form (2NF)** requires 1NF and that every non-prime column depends on the *whole*
of every candidate key, not on just part of one. A dependency of a non-key column on a part of a
composite key is a **partial dependency**, and 2NF forbids it.

Back to `order_lines(order_id, product_id, customer_id, customer_email, product_name, qty)` with
key `(order_id, product_id)`:

- `qty` depends on both columns — how many of *this product* on *this order*. Full dependency,
  fine.
- `product_name` depends on `product_id` alone. Partial dependency: it is repeated on every line
  that sells the product.
- `customer_id` depends on `order_id` alone. Partial dependency: it is repeated on every line of
  the order. (`customer_email` reaches the key through `customer_id`, which is the next normal
  form's problem.)

The fix is to move each partially dependent column into a table keyed by the part it depends on:

| Table | Key | Columns |
|---|---|---|
| `order_items` | `(order_id, product_id)` | `qty` |
| `products` | `product_id` | `product_name` |
| `orders` | `order_id` | `customer_id`, `customer_email` |

Each split is lossless, because the shared column (`product_id`, `order_id`) is the key of the new
table. The product name now lives once per product, which removes the product-related insert,
update and delete anomalies at a stroke.

An important consequence: **a table whose candidate keys are all single columns is automatically
in 2NF**, because a single column has no proper part to depend on. That is one reason partial
dependencies are rare in schemas that give every table a surrogate `id`. Rare, but not absent:
if a table has `id` as its primary key *and* a composite natural candidate key such as
`UNIQUE (order_id, product_id)`, 2NF is judged against every candidate key, so `product_name`
in that table is still a partial dependency on `(order_id, product_id)`. Adding a surrogate
column changes the primary key, not the dependencies.

> [!MISTAKE] "We use surrogate keys, so we don't need to think about 2NF"
> Replacing `(order_id, product_id)` with an `id` column hides the composite key but keeps every
> dependency. `product_name` is still determined by `product_id`, so it is still repeated on
> every line, and the update anomaly is still there. Normal forms are about dependencies, not
> about which key you declared.

## Third Normal Form {#c7-third-normal-form}

**Third normal form (3NF)** requires 2NF and that no non-prime column depends on another
non-prime column — no **transitive dependency** from the key through a non-key column. In the
summary: every non-key column depends on "nothing but the key".

After the 2NF split, `orders(order_id, customer_id, customer_email)` still has a problem:

- `order_id → customer_id` (each order has one customer)
- `customer_id → customer_email` (each customer has one email)

So `customer_email` depends on the key only *via* `customer_id`, a non-key column. Every order of
the same customer repeats the email: the update anomaly from the start of the lesson. The fix is
the same move as before: give the determinant `customer_id` its own table.

```sql title="3NF: the email moves to customers"
CREATE TABLE customers (
  id    BIGINT PRIMARY KEY,
  email TEXT NOT NULL UNIQUE
);
CREATE TABLE orders (
  id          BIGINT PRIMARY KEY,
  customer_id BIGINT NOT NULL REFERENCES customers (id)
);
```

Other everyday transitive dependencies look the same: `employee → department → department_name`,
`address → postcode → city` (where postcodes really determine cities), `order → currency_code →
currency_symbol`. Each "lookup" value copied into a row instead of referenced is one.

### The precise definition

The informal version above is enough most of the time, but the exact definition, due to Carlo
Zaniolo (1982), is worth knowing because it shows how 3NF relates to BCNF. A table is in 3NF if,
for every non-trivial functional dependency `X → A`, at least one of these holds:

1. `X` is a superkey, or
2. `A` is a prime attribute (part of some candidate key).

Partial dependencies fail both conditions (a part of a key is not a superkey; the dependent
column is non-prime), so this definition includes 2NF. Transitive dependencies fail both as well.
The second condition is a deliberate loophole: a dependency whose right side is part of a key is
tolerated. BCNF removes that loophole.

### Checking normal forms mechanically

Given the columns and FDs, the checks are mechanical, so they can be written as a short program.
This one finds the candidate keys by brute force (fine for textbook-sized tables) and classifies
each stated dependency:

```python title="normal_forms.py"
from itertools import combinations

def closure(attrs, fds):
    result = set(attrs)
    changed = True
    while changed:
        changed = False
        for lhs, rhs in fds:
            if lhs <= result and not rhs <= result:
                result |= rhs
                changed = True
    return result

def candidate_keys(cols, fds):
    keys = []
    for size in range(1, len(cols) + 1):
        for combo in combinations(sorted(cols), size):
            s = set(combo)
            # Skip supersets of a key already found: they are not minimal.
            if any(k <= s for k in keys):
                continue
            if closure(s, fds) == cols:
                keys.append(s)
    return keys

def check(name, cols, fds):
    cols = set(cols.split())
    fds = [(set(l.split()), set(r.split())) for l, r in fds]
    keys = candidate_keys(cols, fds)
    prime = set().union(*keys)
    print(name, "keys:", [sorted(k) for k in keys])
    for lhs, rhs in fds:
        extra = rhs - lhs
        if not extra or closure(lhs, fds) == cols:
            continue  # trivial, or the left side is a superkey: fine for BCNF
        if extra <= prime:
            form = "BCNF (3NF holds: right side is prime)"
        elif any(lhs < k for k in keys):
            form = "2NF (partial dependency)"
        else:
            form = "3NF (transitive dependency)"
        print(f"  {sorted(lhs)} -> {sorted(extra)} violates {form}")

check("order_lines",
      "order_id product_id customer_id customer_email product_name qty",
      [("order_id", "customer_id"), ("customer_id", "customer_email"),
       ("product_id", "product_name"), ("order_id product_id", "qty")])
check("orders",
      "order_id customer_id customer_email",
      [("order_id", "customer_id"), ("customer_id", "customer_email")])
check("teaching",
      "student course instructor",
      [("student course", "instructor"), ("instructor", "course")])
```

```output
order_lines keys: [['order_id', 'product_id']]
  ['order_id'] -> ['customer_id'] violates 2NF (partial dependency)
  ['customer_id'] -> ['customer_email'] violates 3NF (transitive dependency)
  ['product_id'] -> ['product_name'] violates 2NF (partial dependency)
orders keys: [['order_id']]
  ['customer_id'] -> ['customer_email'] violates 3NF (transitive dependency)
teaching keys: [['course', 'student'], ['instructor', 'student']]
  ['instructor'] -> ['course'] violates BCNF (3NF holds: right side is prime)
```

The first table reproduces the analysis of the last two sections: two partial dependencies and
one transitive one. After the 2NF split, `orders` still has the transitive dependency. The third
table, `teaching`, is the interesting one — it is in 3NF and still has a problem, which is the
subject of the next section. (Checking only the dependencies you stated is enough to decide
whether *this* table is in BCNF or 3NF; deciding it for the tables produced by a split requires
the dependencies implied on them, which a fuller tool would compute.)

## Boyce–Codd Normal Form {#c7-bcnf}

**Boyce–Codd normal form (BCNF)** is a stricter version of 3NF, defined by Raymond Boyce and
Edgar Codd in 1974. A table is in BCNF if, for every non-trivial functional dependency `X → Y`,
`X` is a superkey. Put plainly: **the only things allowed to determine anything are keys.** It
drops 3NF's exception for prime attributes.

For most tables 3NF and BCNF coincide. They differ only when a table has several candidate keys
that overlap — share a column — and some non-key determinant points into one of them. The classic
example is a university rule set:

- Each student takes a course with exactly one instructor: `{student, course} → instructor`.
- Each instructor teaches exactly one course: `instructor → course`.
- A course can have several instructors (different sections).

| student | course | instructor |
|---|---|---|
| Asha | Databases | Prof. Ng |
| Ben | Databases | Prof. Ng |
| Chen | Databases | Prof. Ortiz |
| Asha | Networks | Prof. Diaz |

The candidate keys are `{student, course}` and `{student, instructor}` (knowing the instructor
gives the course). Every column is prime, so 3NF's second condition excuses
`instructor → course`, and the table is in 3NF. But `instructor` is not a superkey, so it is not
in BCNF — and the anomalies are real: the fact "Prof. Ng teaches Databases" is stored once per
student; a new instructor cannot be recorded until a student enrols; and if Chen drops the
course, the fact that Prof. Ortiz teaches Databases is lost.

### Decomposing to BCNF, and what it costs

The standard algorithm: take a violating dependency `X → Y`, split the table into `(X ∪ Y)` and
`(X ∪ the remaining columns)`, and repeat on each piece. Here:

```sql title="BCNF decomposition"
CREATE TABLE instructor_courses (
  instructor TEXT PRIMARY KEY,             -- instructor -> course, now a key
  course     TEXT NOT NULL
);
CREATE TABLE student_instructors (
  student    TEXT,
  instructor TEXT REFERENCES instructor_courses (instructor),
  PRIMARY KEY (student, instructor)
);
```

The split is lossless — the shared column `instructor` is the key of `instructor_courses`. Every
fact is now stored once. But the dependency `{student, course} → instructor` ("a student has one
instructor per course") spans both tables; no key or `UNIQUE` constraint on either table can
enforce it. Nothing in this schema stops Asha from being linked to both Prof. Ng and Prof. Ortiz,
who both teach Databases. The decomposition is **not dependency preserving**, and this is a known
result: some tables have no BCNF decomposition that preserves all dependencies, whereas a lossless,
dependency-preserving 3NF decomposition always exists.

So you choose:

| Option | Redundancy | Enforcing `{student, course} → instructor` |
|---|---|---|
| Stay in 3NF (one table) | "Instructor teaches course" repeated per student | Free: `PRIMARY KEY (student, course)` |
| Go to BCNF (two tables) | None | Needs a trigger or application check across tables |

PostgreSQL offers a middle path that often works well: keep the BCNF tables and carry the course
into the link table, enforced by a composite foreign key:

```sql title="BCNF plus a composite foreign key"
CREATE TABLE instructor_courses (
  instructor TEXT PRIMARY KEY,
  course     TEXT NOT NULL,
  UNIQUE (instructor, course)              -- target for the composite FK
);
CREATE TABLE student_instructors (
  student    TEXT,
  instructor TEXT,
  course     TEXT NOT NULL,
  PRIMARY KEY (student, course),           -- one instructor per student per course
  FOREIGN KEY (instructor, course) REFERENCES instructor_courses (instructor, course)
);
```

The `course` column in the link table is redundant in theory, but the composite foreign key
forces it to agree with `instructor_courses`, so it can never drift — controlled redundancy that
buys back an enforceable key. Recognising this trade-off is the practical value of BCNF: in
everyday OLTP design most 3NF tables are already in BCNF, and when one is not, you decide
consciously.

### Beyond BCNF

**Fourth normal form (4NF)** deals with *multi-valued dependencies*: two independent lists about
the same entity in one table, such as `(employee, skill, language)` where skills and languages
are unrelated, forcing every skill to be paired with every language. The fix is two tables,
`(employee, skill)` and `(employee, language)`. **Fifth normal form (5NF)** deals with *join
dependencies*, where a table can be rebuilt only from three or more projections. Both are rare in
application schemas designed from an ER model, because the model already puts independent
relationships in separate junction tables. It is enough to recognise the 4NF smell: a table
whose rows are a cross product of independent lists.

## Denormalization & Trade-offs {#c7-denormalization}

**Denormalization** is deliberately storing data redundantly — copying a value into another table,
or storing a value that could be computed — so that important reads need fewer joins or less
computation. It accepts some of the anomaly risk that normalization removes in exchange for
speed or simplicity on a measured hot path.

The key word is *deliberately*. A denormalized schema starts from a normalized one, keeps a single
**source of truth** for every fact, and treats every copy as **derived data** with a named
mechanism that keeps it correct. A schema that was never normalized is not denormalized; it is
just redundant.

### Normalize first, measure, then denormalize

Joins on indexed keys are fast; a join of an order to its customer by primary key costs a few
index page reads. Before denormalizing, make sure the slow query is slow *because of* the join:
read the plan ([[c7-explain]]), check that foreign keys are indexed, and consider a covering
index ([[c7-covering-indexes]]). Many "we need to denormalize" problems are missing indexes.
Denormalization earns its place when, after that, a high-traffic read still assembles the same
data from many tables, or computes the same aggregate over many rows, on every request.

### Not everything that looks redundant is denormalization

Copying the product price into `order_items.unit_price` at purchase time looks like
denormalization but is not: the price *paid* is a different fact from the product's *current*
price. It must not change when the catalogue changes. The same goes for a shipping address
snapshot on an order, or a tax rate in effect on an invoice date. These columns are correct in a
normalized schema; giving them names like `unit_price_at_purchase` makes that clear.

### Common forms

| Technique | Example | Kept correct by |
|---|---|---|
| Copied column | `orders.customer_name` for list screens | Trigger or same-transaction update on the source |
| Stored aggregate | `orders.total_cents`, `posts.comment_count` | Trigger or same-transaction update on child changes |
| Summary table | `daily_sales(day, product_id, revenue)` | Scheduled batch job, recomputed from source |
| Materialized view | Pre-joined report query | `REFRESH MATERIALIZED VIEW` on a schedule |
| Read model / document | Search index or cache entry per product | Events from the source (outbox pattern) |
| Generated column | `full_name` from first and last name | PostgreSQL itself (`GENERATED ALWAYS AS ... STORED`) |

The last row is the safest possible denormalization: a stored generated column
([[c7-generated-columns]]) is computed by PostgreSQL from columns of the *same row*, so it can
never drift. Anything that copies across rows or tables needs one of the other mechanisms.

### Keeping a copy correct: the options

**Same transaction, same code path.** The application updates the source and the copy in one
transaction ([[c7-transactions]]). Simple, but every write path must remember, including admin
scripts and future features — the classic failure is a second code path that updates the source
only.

**Triggers.** The database maintains the copy whenever the source changes, regardless of which
code path wrote it ([[c7-triggers]]):

```sql title="Maintaining orders.total_cents with a trigger"
CREATE FUNCTION refresh_order_total() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
  target BIGINT := COALESCE(NEW.order_id, OLD.order_id);
BEGIN
  UPDATE orders o
  SET total_cents = (SELECT COALESCE(SUM(qty * unit_price_cents), 0)
                     FROM order_items WHERE order_id = target)
  WHERE o.id = target;
  RETURN NULL;   -- AFTER trigger: return value is ignored
END $$;

CREATE TRIGGER order_items_total
AFTER INSERT OR UPDATE OR DELETE ON order_items
FOR EACH ROW EXECUTE FUNCTION refresh_order_total();
```

Because the trigger runs inside the writing transaction, the total is always consistent with the
items at commit. The costs are hidden write work (every item change also updates the order row)
and contention: concurrent inserts of items for the same order serialise on the order row's lock,
and a single hot counter row (`comment_count` on a viral post) becomes a bottleneck. (If an
update moved an item to a different order, this simple version would refresh only the new order;
a production version would refresh both `OLD.order_id` and `NEW.order_id`.)

**Recompute periodically.** Summary tables and materialized views ([[c7-materialized-views]]) are
rebuilt from the source on a schedule. They are stale between refreshes by design, which is
acceptable for dashboards and unacceptable for balances. `REFRESH MATERIALIZED VIEW CONCURRENTLY`
avoids blocking readers during the rebuild but requires a unique index on the view.

**Asynchronous events.** For copies in other systems (a search index, a cache, another service's
database), the writer records an event in the same transaction as the change (an *outbox* table),
and a consumer applies it. The copy is **eventually consistent**: readers may see the old value
for a short time, and the design must say whether that is acceptable.

Whatever the mechanism, add a **reconciliation** check — a periodic query that recomputes the
derived value from the source and reports differences. It is the only way to discover that a
trigger was disabled during a bulk load or that a new code path forgot the copy.

### Where denormalization is the norm

Analytics warehouses are denormalized on purpose. A **star schema** has a central fact table
(one row per sale) surrounded by wide dimension tables (product, store, date) whose attributes are
flattened — the product's category and brand names stored in the product dimension rather than
in separate normalized tables. The data is loaded in batches from normalized OLTP sources and is
read-only for users, so update anomalies barely apply, and fewer joins make large scans faster.
The common architecture is therefore: normalize the system of record, denormalize the read
models derived from it.

> [!WARNING] A copy without an owner will drift
> If you cannot name the mechanism that updates a denormalized column — the trigger, the
> transaction, the refresh job — and the check that would detect drift, do not add the column.

## How it works internally

Normalization is a logical-design discipline; PostgreSQL does not know or check normal forms. Its
effects show up physically. A normalized schema has narrower rows, so more rows fit in each 8 KB
page and an update rewrites a smaller row version (PostgreSQL's MVCC writes a new tuple version
for every update, see [[c7-tuple-versions]]); changing an email updates one small `customers`
row instead of every order row. The price is joins at read time: the planner turns each join on
an indexed key into a nested loop with index lookups for small result sets, or a hash join for
large ones ([[c7-nested-loop-hash-merge]]), and keeping foreign keys indexed is what keeps those
joins cheap. Denormalization moves that work from reads to writes: a copied column or trigger
means more row versions written per business change, more WAL, and potentially fewer of the
cheap "HOT" updates when the copied column is indexed.

## In real systems

Production OLTP schemas typically aim for 3NF (which, for them, is usually BCNF too) in the
system of record, and the ORM mirrors the result: each normalized table is an entity, and
foreign keys become `@ManyToOne` associations. Normalization pairs naturally with lookup tables:
instead of repeating `'United Kingdom'` in every address, store a `country_code` referencing a
`countries` table, which also stops typos.

Teams then denormalize selectively, and usually outside the core tables: materialized views or
summary tables for dashboards, a search engine document per product, cached response objects,
and counters maintained by triggers or batch jobs. Ordinary views ([[c7-views]]) are a useful
first step — they present the joined, "flat" shape to report writers without storing anything,
so there is nothing to keep in sync. Historical snapshots (price paid, address shipped to) are
stored on the transaction rows because they are facts of their own.

## Trade-offs and alternatives

| | Normalized | Denormalized |
|---|---|---|
| Each fact stored | Once | Several times |
| Writes | Small, local, no anomalies | More work per change; copies can drift |
| Reads | Need joins | Fewer joins, precomputed values |
| Integrity | Enforced by keys and foreign keys | Needs triggers, jobs or discipline |
| Schema changes | More tables, clearer meaning | Fewer tables, more places to change |
| Typical home | OLTP system of record | Dashboards, warehouses, caches, search |

Alternatives to denormalizing the core tables: indexes (including covering indexes), ordinary
views, materialized views, read replicas for reporting load, application-level caching, and
CQRS-style separate read models fed from the normalized source.

## Common mistakes

- **Comma-separated lists in a column.** Breaks 1NF, defeats indexes and foreign keys. Fix: a
  child or junction table.
- **Copying parent attributes into child rows "for convenience".** Customer name on orders,
  category name on products. Fix: reference by key and join; if a copy is truly needed, give it a
  maintenance mechanism.
- **Believing surrogate keys remove the need for 2NF and 3NF.** Dependencies remain. Fix: analyse
  dependencies on every candidate key, not just the declared primary key.
- **Treating snapshot columns as redundancy.** Removing `unit_price` from order items and joining
  to the current price rewrites history. Fix: recognise point-in-time facts.
- **Storing derived totals without a mechanism.** `orders.total` updated by one code path only.
  Fix: trigger, same-transaction update, or compute on read.
- **Normalizing past usefulness.** Splitting `first_name` into its own table "because names
  repeat" is not normalization — repeated values are not repeated facts. Fix: follow the
  dependencies, not the repetition.
- **Denormalizing before measuring.** Fix: check plans and indexes first.

## Interview perspective

**"Explain 1NF, 2NF and 3NF with an example."** Use one table and normalize it step by step: a list
column fixed by a child table (1NF); `product_name` depending only on `product_id` in an order
line keyed by `(order_id, product_id)` (2NF, partial dependency); `customer_email` depending on
`customer_id` in orders (3NF, transitive dependency). End with the summary "the key, the whole
key, and nothing but the key".

**"What is the difference between 3NF and BCNF?"** BCNF requires every determinant to be a
superkey; 3NF also allows dependencies whose right side is prime. They differ only with
overlapping candidate keys. Give the student–course–instructor example and mention that BCNF can
lose dependency preservation while 3NF never needs to.

**"What are update anomalies?"** Insert, update and delete, each with a one-line example, then the
cause: a fact stored in many rows because it depends on something other than the whole key.

**"When would you denormalize?"** After measuring a hot read path that indexes cannot fix, or for
analytics. Then name the source of truth, the synchronisation mechanism, the acceptable staleness
and the reconciliation check — interviewers are listening for those four.

**"Is storing the price on an order line denormalization?"** No — it is a different fact, the
price at the time of sale.

## Practice

1. `enrolments(student_id, course_id, student_name, course_title, instructor_id,
   instructor_email, grade)` with key `(student_id, course_id)`; each course has one instructor.
   List every partial and transitive dependency, then decompose to 3NF. Check your answer with
   `normal_forms.py`.
2. For your decomposition, show that each split is lossless by naming the shared column and the
   table it is a key of.
3. `bookings(room, start_time, guest, rate_plan)`: each rate plan applies to exactly one room; a
   room can be booked once per start time and a guest can stay in one room at a time. Find the
   candidate keys and decide whether the table is in 3NF and BCNF.
4. A `posts` table needs `comment_count` on a feed showing 50 posts per page. Design two ways to
   provide it (one exact, one eventually consistent), and state the write cost and failure mode
   of each.
5. Write a reconciliation query that finds orders whose `total_cents` differs from the sum of
   their items.

```quiz
Q: A table has primary key `(order_id, product_id)` and a column `product_name`. Which normal form does it violate?
- [ ] 1NF, because `product_name` is text
- [x] 2NF, because `product_name` depends on only part of the key
- [ ] 3NF, because `product_name` depends on a non-key column
- [ ] None, because every column is atomic
> `product_id → product_name` is a dependency on a proper part of the composite key — a partial
> dependency, which 2NF forbids. It is not a transitive dependency through a non-key column,
> since `product_id` is part of the key.
```

```quiz
Q: A table is in 3NF but not BCNF. What must be true?
- [ ] It has a partial dependency
- [ ] It has no candidate keys
- [x] Some non-superkey determines a prime attribute
- [ ] It contains a multi-valued column
> 3NF allows `X → A` when `A` is prime even if `X` is not a superkey; BCNF does not. Partial
> dependencies of non-prime columns would already break 3NF, and multi-valued columns break 1NF.
```

```quiz
Q: Splitting a table into two is lossless when...
- [ ] both tables have surrogate primary keys
- [ ] the two tables share no columns
- [x] the shared columns form a superkey of at least one of the tables
- [ ] every functional dependency is preserved
> If the shared columns are a key of one side, each row on the other side joins to exactly one
> row, so no spurious rows appear. With no shared columns the rejoin is a cross product.
> Dependency preservation is a separate property — BCNF splits can be lossless without it.
```

```quiz
Q: Which is the safest denormalization in PostgreSQL?
- [ ] Copying `customers.email` into `orders` and updating it in the API
- [x] A stored generated column computed from other columns of the same row
- [ ] A summary table refreshed nightly
- [ ] A counter updated by a background job
> A generated column is computed by PostgreSQL whenever the row is written, from the same row's
> values, so it cannot drift. The others depend on code paths, schedules or jobs that can be
> missed or lag behind.
```

## Quick revision {#quick-revision}

- Redundancy = same fact stored more than once; anomalies (insert, update, delete) are its symptoms.
- Insert: can't add a fact without another. Update: one change, many rows, partial update
  contradicts. Delete: removing one fact removes another.
- Normal forms ask: depends on the key (1NF), the whole key (2NF), nothing but the key (3NF).
- 1NF: atomic values, no repeating groups or list columns, a key exists. Arrays/`jsonb` fine only
  when elements never need FKs or individual facts.
- 2NF: no non-prime column depends on part of a candidate key. Single-column keys → 2NF automatic.
- 3NF: for every non-trivial `X → A`, `X` is a superkey or `A` is prime. Removes transitive
  dependencies.
- BCNF: every non-trivial determinant is a superkey. Differs from 3NF only with overlapping
  candidate keys. May lose dependency preservation; 3NF never has to.
- Decompositions must be lossless: shared columns are a key of one side.
- Surrogate keys don't remove dependencies.
- 4NF: independent multi-valued facts in separate tables; 5NF: join dependencies. Rare in practice.
- Denormalize after measuring; keep one source of truth; name the sync mechanism (transaction,
  trigger, refresh, events) and a reconciliation check.
- Price-at-purchase snapshots are separate facts, not denormalization.

## Key takeaways {#key-takeaways}

- Normalization is driven by functional dependencies: every fact belongs in the table keyed by
  what determines it.
- Each anomaly points to a column that depends on something other than the whole key.
- 2NF removes partial dependencies, 3NF transitive ones, and BCNF every non-key determinant.
- Aim for 3NF in transactional schemas; check for BCNF and decide consciously when it would cost
  an enforceable constraint.
- Every decomposition must be lossless; joins put the data back together.
- Denormalization is a deliberate, measured copy of derived data with an owner and a check —
  never a substitute for designing the normalized source.
