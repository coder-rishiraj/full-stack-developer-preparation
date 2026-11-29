---
summary: An index is a separate data structure that lets PostgreSQL find rows without reading the whole table, at the cost of extra work on every write. You will learn when the planner uses an index, every major index option and type in PostgreSQL 16 (unique, covering, partial, expression, GIN, GiST, SP-GiST, BRIN, hash), what indexes cost, and how to build one on a live table safely.
difficulty: intermediate
minutes: 95
objectives:
  - Explain how selectivity and statistics decide whether PostgreSQL uses an index, a bitmap scan or a sequential scan
  - Choose between B-tree, GIN, GiST, SP-GiST, BRIN and hash indexes for a given data type and query
  - Use unique, covering (INCLUDE), partial and expression indexes to fit an index to a real query
  - Estimate the write, storage and vacuum cost an index adds and decide when an index is not worth it
  - Build or rebuild an index on a production table with CREATE INDEX CONCURRENTLY and recover from a failed build
---

## Introduction

Without an index, PostgreSQL answers `SELECT * FROM orders WHERE customer_id = 42` by reading every page of the `orders` table and testing every row: a **sequential scan**. That is fine for a thousand rows and painful for a hundred million. An **index** is an extra structure, stored separately from the table, that maps column values to the physical locations of the rows that hold them, so the database can go straight to the few rows it needs.

That one sentence hides most of what makes indexing a skill. An index only helps if the planner believes it will read less data than a sequential scan. It helps only queries written in a form it can match. Different kinds of question — "equal to", "between", "contains this word", "overlaps this rectangle" — need different structures. And every index is paid for on every `INSERT`, on many `UPDATE`s, in disk space, in memory, and in vacuum work.

This lesson is the map of PostgreSQL indexing. It starts with what an index is and how the planner decides to use one, then gives each index option and type its own section, and ends with the costs of indexes and how to build them on a live system. The default index structure, the B-tree, has its own lesson ([[c7-btrees]]), as do indexes on several columns ([[c7-composite-indexes]]). Versions: PostgreSQL 16 unless a section says otherwise.

## Before you start

- **Filtering and sorting in SQL** — `WHERE`, comparison operators, `LIKE`, `ORDER BY`. See [[c7-filtering]].
- **Constraints** — primary keys and unique constraints, which create indexes for you. See [[c7-constraints]].
- **MVCC** — the idea that an update writes a new row version and old versions are cleaned up by VACUUM. See [[c7-mvcc]] and [[c7-vacuum]].
- **Plans** — enough of `EXPLAIN` to recognise Seq Scan, Index Scan and Bitmap Heap Scan. See [[c7-explain]].

## The intuition

A textbook has a back-of-book index: an alphabetical list of terms with page numbers. To find "deadlock", you look it up in the index (fast, because it is sorted and small) and turn to pages 212 and 340. That is an **index scan**: consult the index, then fetch the pages it names.

Now suppose you want every page that mentions "the". The index would list nearly every page, and flipping back and forth between index and book would be slower than reading the book cover to cover. That is why the planner sometimes ignores an index that exists: when a condition matches a large fraction of rows, reading the whole table in order is cheaper.

The analogy also explains the cost side. Every time the author adds a paragraph, someone must update the index. A book with ten different indexes (by term, by person, by place, by date…) is slow to revise.

## What an index is in PostgreSQL

PostgreSQL stores a table as a **heap**: unordered 8 kB pages of rows. An index is a separate file whose entries each hold a key (the indexed column value or values) and a **TID**, the row's physical address `(block, item)`. The index never contains the whole row (except columns you add explicitly) and never contains visibility information, so after finding a TID PostgreSQL usually visits the heap to read the row and check that your transaction can see it.

```sql
CREATE INDEX orders_customer_id_idx ON orders (customer_id);
```

This creates a B-tree, the default. The general syntax, including `USING` to pick another type, is:

```sql
CREATE [UNIQUE] INDEX [CONCURRENTLY] [name] ON table [USING method]
    (column_or_expression [opclass] [ASC|DESC] [NULLS FIRST|LAST], ...)
    [INCLUDE (column, ...)]
    [WITH (storage_parameter = value, ...)]
    [WHERE predicate];
```

Every clause in that statement has a section below. The full syntax reference is in [[c7-create-index-syntax]].

### Three ways to use an index

`EXPLAIN` shows which access path the planner picked. There are three index-based ones besides the sequential scan:

| Plan node | What it does | When it wins |
|---|---|---|
| **Index Scan** | Walk the index; for each matching entry, fetch that heap row immediately | Few matching rows, or rows needed in index order |
| **Index Only Scan** | Walk the index; skip the heap for pages the visibility map marks all-visible | All needed columns are in the index and the table is mostly vacuumed |
| **Bitmap Index Scan + Bitmap Heap Scan** | Collect all matching TIDs into a bitmap, sort them by heap page, then read each heap page once | A moderate number of rows; also combining several indexes with AND/OR |
| **Seq Scan** (no index) | Read every heap page in order | Large fraction of rows, small tables |

A plain index scan visits heap pages in index order, which is random order in the heap; if 10,000 matching rows are spread over 8,000 pages, it may read the same page several times. The bitmap scan fixes that by sorting first, at the cost of losing index order (it cannot feed an `ORDER BY` or stop early for `LIMIT`).

## Selectivity & Cardinality {#c7-index-selectivity}

**Selectivity** is the fraction of a table's rows that satisfy a condition. `WHERE id = 42` on a primary key matches one row in ten million: selectivity 0.0000001, described as "highly selective". `WHERE is_active = true` might match 95% of rows: selectivity 0.95, "not selective". **Cardinality** has two meanings you will hear: the number of distinct values in a column (a `country` column has a cardinality of about 200, an `email` column as many as there are rows), and, in plans, the number of rows the planner expects a step to produce. Both feed the same decision: will using an index read less than scanning the table?

### Why selectivity decides index use

Reading a table sequentially is efficient: pages are read in order, and the operating system and storage read ahead. Following TIDs from an index means **random reads**, each to whatever heap page that row is on. PostgreSQL's cost model expresses this with two settings: `seq_page_cost` (default 1.0) and `random_page_cost` (default 4.0), so a random page fetch is assumed four times as expensive as a sequential one. On SSDs many teams lower `random_page_cost` to around 1.1–2, which makes index scans look cheaper to the planner.

The planner multiplies its estimate of matching rows by these costs. With very few matches, the index scan wins by a huge margin. As the match count grows, there is a crossover where a bitmap scan becomes cheaper, and another where a sequential scan does. **There is no fixed percentage** at which this happens: it depends on row width, how many rows fit on a page, whether the table is already in memory, and **correlation** — how closely the physical order of rows in the heap follows the index order. If rows were inserted in `created_at` order, a range on `created_at` touches a small, contiguous set of heap pages, and an index scan stays cheap for much larger ranges.

### Where the estimates come from

The planner does not run your query to count matches. It uses statistics gathered by `ANALYZE` (run automatically by autovacuum) and stored in `pg_statistic`, readable through the `pg_stats` view:

```sql
SELECT attname, n_distinct, most_common_vals, most_common_freqs, correlation
FROM pg_stats
WHERE tablename = 'orders' AND attname IN ('status', 'customer_id');
```

- `n_distinct` — estimated distinct values. Positive numbers are counts; negative numbers are a fraction of the row count (`-1` means "every row is distinct").
- `most_common_vals` / `most_common_freqs` — the most frequent values and their frequencies. For `WHERE status = 'shipped'`, the planner reads the frequency directly.
- `histogram_bounds` — for values not in the common list, buckets with equal numbers of rows, used to estimate ranges.
- `correlation` — from -1 to 1, the alignment between physical order and sorted order.

Skewed data shows why this matters. Suppose `status` is `'delivered'` for 97% of orders and `'pending'` for 0.5%. The same index on `status` is excellent for `WHERE status = 'pending'` and useless for `WHERE status = 'delivered'`, and the planner, reading `most_common_freqs`, picks differently for each. (This particular case is also a good fit for a partial index; see [[c7-partial-indexes]].)

When estimates are wrong, plans are wrong. Common causes are stale statistics after a bulk load (run `ANALYZE`), correlated columns whose selectivities the planner multiplies as if independent (fix with [[c7-extended-statistics]]), and conditions the planner cannot estimate, such as expressions on columns. The details of statistics are in [[c7-statistics-analyze]] and cost arithmetic in [[c7-cost-estimates]].

### Seeing it

An illustrative plan for a selective and a non-selective condition on the same index (your numbers will differ):

```text
EXPLAIN SELECT * FROM orders WHERE status = 'pending';
 Bitmap Heap Scan on orders  (cost=... rows=4900 ...)
   Recheck Cond: (status = 'pending'::text)
   ->  Bitmap Index Scan on orders_status_idx  (cost=... rows=4900 ...)
         Index Cond: (status = 'pending'::text)

EXPLAIN SELECT * FROM orders WHERE status = 'delivered';
 Seq Scan on orders  (cost=... rows=970000 ...)
   Filter: (status = 'delivered'::text)
```

The index was not "broken" in the second query; it was correctly judged not worth using. The practical rule: index columns that queries use to pick out a *small* part of the table, and check `EXPLAIN (ANALYZE, BUFFERS)` rather than guessing.

## Unique Indexes {#c7-unique-indexes}

A **unique index** is an index that also refuses duplicate keys: an `INSERT` or `UPDATE` that would create a second entry with the same value fails with a unique-violation error. It is how PostgreSQL enforces `PRIMARY KEY` and `UNIQUE` constraints, and you can also create one directly.

```sql
CREATE TABLE users (
    id    bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY, -- creates users_pkey
    email text NOT NULL UNIQUE                          -- creates users_email_key
);

INSERT INTO users (email) VALUES ('asha@example.com');
INSERT INTO users (email) VALUES ('asha@example.com');
```

```text
ERROR:  duplicate key value violates unique constraint "users_email_key"
DETAIL:  Key (email)=(asha@example.com) already exists.
```

The check happens in the index itself: while inserting the new entry, PostgreSQL looks at existing entries with the same key in the B-tree, and if one points to a row version that is live (or belongs to a transaction still in progress, in which case it waits to see whether that transaction commits), it raises the error. That is why uniqueness is enforced correctly even under concurrent inserts, which an application-level "SELECT, then INSERT if absent" check is not.

### Constraint or index?

`ALTER TABLE users ADD CONSTRAINT users_email_key UNIQUE (email)` and `CREATE UNIQUE INDEX users_email_key ON users (email)` both result in a unique B-tree index. The differences:

- A **constraint** is part of the table's logical definition: it appears in `information_schema`, can be the target of a foreign key, and can be `DEFERRABLE` (checked at commit rather than per row, see [[c7-deferrable-constraints]]).
- A **unique index** can do things a constraint cannot: be partial (`WHERE deleted_at IS NULL`) or on an expression (`lower(email)`).

Prefer the constraint when either works, because it documents intent. Use a unique index for the partial and expression cases. Only B-tree indexes can be unique in PostgreSQL. (A foreign key can reference a unique index's columns only if the index is not partial and not on an expression.)

### NULLs are distinct by default

SQL treats `NULL` as "unknown", and two unknowns are not considered equal, so a unique index allows **any number of rows with NULL** in the column. That is usually what you want for an optional column like `phone`, and surprising when it is not. PostgreSQL 15 added `NULLS NOT DISTINCT`, which treats NULLs as equal so only one is allowed:

```sql
CREATE UNIQUE INDEX one_default_address
    ON addresses (user_id, is_default) NULLS NOT DISTINCT;
```

In a multicolumn unique index, a row is only checked against others if all key columns are non-null (under the default). `(user_id, sku)` with `sku` NULL lets the same user have many NULL-sku rows.

### Useful patterns

**Case-insensitive uniqueness** — an expression index (see [[c7-expression-indexes]]):

```sql
CREATE UNIQUE INDEX users_email_lower_key ON users (lower(email));
```

**Uniqueness among live rows only** — with soft deletes, a partial unique index lets a deleted account's email be reused:

```sql
CREATE UNIQUE INDEX users_email_live_key ON users (email) WHERE deleted_at IS NULL;
```

**"At most one per group"** — at most one default address per user:

```sql
CREATE UNIQUE INDEX one_default_per_user ON addresses (user_id) WHERE is_default;
```

**Upserts** — `INSERT ... ON CONFLICT (email) DO UPDATE` needs a unique index or constraint on exactly the conflict target, because that is what detects the conflict. See [[c7-upsert]].

A unique index also gives the planner certainty that an equality lookup returns at most one row, which improves join estimates and allows some optimisations (for example, removing unnecessary joins). Note that deduplication of B-tree entries (PostgreSQL 13+) is rarely needed in unique indexes, since equal keys can only come from multiple versions of the same row.

## Covering Indexes & INCLUDE {#c7-covering-indexes}

A **covering index** is an index that contains every column a query needs, so PostgreSQL can answer the query from the index alone with an **index-only scan**, skipping the heap. The `INCLUDE` clause (PostgreSQL 11+) adds extra columns to the index's leaf entries as payload: they are stored and returned, but they are not part of the search key.

```sql
CREATE INDEX orders_customer_idx ON orders (customer_id) INCLUDE (status, total);

SELECT status, total FROM orders WHERE customer_id = 42;
```

The query needs `customer_id` (to filter), `status` and `total` (to return). All three are in the index, so the planner can choose an Index Only Scan.

### Why skipping the heap matters

An ordinary index scan finds 200 matching TIDs and then reads up to 200 heap pages, likely scattered. If the index already holds the answers, those 200 random reads disappear. For hot queries — a dashboard's main query, an API endpoint called thousands of times a second — this is often the single biggest win after adding the right index.

### The visibility map caveat

Because index entries carry no visibility information, PostgreSQL cannot know from the index alone whether a row version is visible to your transaction. It consults the **visibility map**, a small per-table bitmap with one bit per heap page meaning "every tuple on this page is visible to all transactions". For entries on all-visible pages, the heap visit is skipped; for others, PostgreSQL still visits the heap to check.

VACUUM sets these bits; any modification to a page clears its bit. So an index-only scan on a heavily updated table may still do many heap fetches. `EXPLAIN ANALYZE` shows this directly:

```text
 Index Only Scan using orders_customer_idx on orders (actual rows=200 loops=1)
   Index Cond: (customer_id = 42)
   Heap Fetches: 3
```

`Heap Fetches: 3` means only three of the 200 rows needed a heap check. If that number is close to the row count, the table needs more frequent vacuuming (tune autovacuum, see [[c7-autovacuum]]) before an index-only scan will pay off.

### INCLUDE versus adding key columns

You could instead write `CREATE INDEX ON orders (customer_id, status, total)`. That also covers the query. The differences:

| | Key columns `(a, b, c)` | `(a) INCLUDE (b, c)` |
|---|---|---|
| Searchable / sortable by `b`, `c` | Yes | No |
| Stored in internal pages | Yes (subject to suffix truncation) | No, leaf pages only |
| Allowed in a `UNIQUE` index without changing uniqueness | No — uniqueness would apply to `(a, b, c)` | Yes — uniqueness stays on `a` |
| Types without a B-tree operator class | Not allowed | Allowed |

The uniqueness row is the most common reason to use `INCLUDE`: `CREATE UNIQUE INDEX ON users (email) INCLUDE (id, display_name)` keeps email unique while letting login lookups be index-only. If you might filter or sort on the extra column, make it a key column instead.

`INCLUDE` is supported by B-tree, GiST (PostgreSQL 12+) and SP-GiST (14+), not GIN, BRIN or hash.

### Costs

Every included column makes each entry larger, so the index takes more disk and memory, and any update to an included column must write a new index entry (and so cannot be a HOT update). Covering indexes are a targeted tool for frequent, important queries, not a default. `SELECT *` queries can never be covered, which is one more reason to select only the columns you need.

## Partial Indexes {#c7-partial-indexes}

A **partial index** is an index built over only the rows that satisfy a `WHERE` predicate. Rows outside the predicate have no entry at all. It suits tables where queries care about a small, well-defined subset — unprocessed jobs, active users, failed payments — while most rows are never looked up that way.

```sql
CREATE INDEX jobs_pending_idx ON jobs (created_at) WHERE status = 'pending';

-- Uses the index:
SELECT * FROM jobs WHERE status = 'pending' ORDER BY created_at LIMIT 100;
```

Suppose `jobs` has 50 million rows, of which a few thousand are pending at any moment. A full index on `(status, created_at)` holds 50 million entries; the partial one holds a few thousand. It is far smaller, fits in memory, is cheaper to scan, and — an often overlooked benefit — inserts and updates of rows that do not match the predicate do not touch it.

### How the planner decides it can use one

The planner may use a partial index only if it can **prove** that the query's `WHERE` clause implies the index predicate. The prover handles simple logic: identical conditions, conditions combined with `AND`, and some range implications (`x > 10` implies `x > 5` for B-tree-comparable types). It does not do general algebra.

```sql
CREATE INDEX orders_big_idx ON orders (customer_id) WHERE total > 1000;

SELECT * FROM orders WHERE customer_id = 7 AND total > 5000; -- can use it: 5000 > 1000
SELECT * FROM orders WHERE customer_id = 7 AND total > 500;  -- cannot: rows 500..1000 missing
SELECT * FROM orders WHERE customer_id = 7;                  -- cannot
```

The proof happens at **planning time**, using constants in the query. That creates a trap with prepared statements and ORMs: `WHERE status = $1` cannot be proven to imply `status = 'pending'`, because `$1` is unknown when a **generic plan** is made. PostgreSQL initially builds custom plans with the actual parameter values (so the index works for the first executions) and may later switch to a generic plan that cannot use it. If a query must use a partial index, write the predicate's constant literally in the SQL (`WHERE status = 'pending'`), not as a parameter. See [[c7-prepared-statements]].

### Common uses

- **Skipping the majority value**: index `WHERE status <> 'delivered'` or `WHERE processed_at IS NULL` when queries look for the rare cases.
- **Soft deletes**: `WHERE deleted_at IS NULL` on most indexes of a soft-deleting table, so deleted rows cost nothing.
- **Partial uniqueness**: unique among live rows, or at most one row per group with a flag (see [[c7-unique-indexes]]).
- **Queue tables**: a partial index on pending rows, combined with `FOR UPDATE SKIP LOCKED`, is the classic PostgreSQL job-queue pattern (see [[c7-nowait-skip-locked]]).

The predicate may reference columns that are not in the index key, as above. It must use only immutable functions (so `WHERE created_at > now() - interval '30 days'` is rejected: `now()` changes, and the index's contents would silently become wrong). For "recent rows", use a fixed date and recreate the index periodically, or rely on a B-tree or BRIN index on the timestamp.

Do not use many partial indexes as a substitute for partitioning (for example one partial index per customer): the planner must test each predicate when planning, and the result is harder to maintain. See [[c7-partitioning]].

## Expression Indexes {#c7-expression-indexes}

An **expression index** (also called a functional index) indexes the result of an expression computed from each row, rather than a column's stored value. It lets queries that filter on `lower(email)`, `date(created_at AT TIME ZONE 'UTC')` or `(data->>'sku')` use an index.

The problem it solves: an index on `email` stores the email strings as written. A query `WHERE lower(email) = 'asha@example.com'` asks about a different value — the lowercase version — and the index on `email` cannot answer it, because lowercasing changes sort order. PostgreSQL would have to compute `lower(email)` for every row.

```sql
CREATE INDEX users_email_lower_idx ON users (lower(email));

SELECT * FROM users WHERE lower(email) = lower('Asha@Example.com'); -- uses it
SELECT * FROM users WHERE email = 'asha@example.com';               -- does not
```

The value of `lower(email)` is computed at insert/update time and stored in the index, so the lookup is as fast as on a plain column.

### The query must match the expression

The planner matches expressions structurally: the query must contain the same expression as the index definition, on the same columns, with the same functions and casts. `lower(email)` does not match `upper(email)`, and `created_at::date` does not match `date_trunc('day', created_at)`, even if you know they are related. A common way to keep these in sync is to put the expression in one place, such as a view or a repository method.

Note that the parentheses are required around anything other than a plain function call: `CREATE INDEX ON t ((a + b))`, `CREATE INDEX ON events ((payload->>'type'))`.

### Expressions must be IMMUTABLE

An index stores computed values and relies on them never changing for the same input. PostgreSQL therefore only accepts functions marked `IMMUTABLE`. That excludes some surprising ones:

- `now()`, `random()` — obviously not.
- Casting `timestamptz` to `date`, `to_char(...)` on timestamps — they depend on the `TimeZone` setting, so they are only `STABLE`. Use an explicit zone: `((created_at AT TIME ZONE 'UTC')::date)` is immutable.
- Your own functions — you can mark them `IMMUTABLE`, but if they are not really (for example they read a table), the index will silently return wrong results.

### Statistics and costs

`ANALYZE` collects statistics on indexed expressions too, so the planner can estimate how many rows match `lower(email) = ...` — something it otherwise guesses. The cost: the expression is evaluated on every insert and on every update that changes its input columns, and a heavy expression slows writes.

An alternative since PostgreSQL 12 is a **stored generated column** (`email_lower text GENERATED ALWAYS AS (lower(email)) STORED`) with an ordinary index on it. It costs table space but makes the value visible and queryable by name, which avoids the expression-matching trap. See [[c7-generated-columns]]. For case-insensitive text, the `citext` extension or a nondeterministic collation are other options.

The underlying principle — keep the indexed column bare on one side of the comparison — is called sargability and is covered in [[c7-sargability]].

## GIN Indexes {#c7-gin-indexes}

A **GIN** (Generalized Inverted Index) indexes values that contain many elements — arrays, `jsonb` documents, full-text `tsvector`s — and answers "which rows contain this element?". Where a B-tree has one entry per row, GIN has one entry per **element**, each with a list of the rows that contain it, exactly like the index at the back of a book maps each word to the pages it appears on.

Consider tags stored as an array:

```sql
CREATE TABLE articles (id bigint PRIMARY KEY, title text, tags text[]);
INSERT INTO articles VALUES
  (1, 'Intro to SQL',     '{sql,beginner}'),
  (2, 'B-tree internals', '{sql,postgres,internals}'),
  (3, 'Java streams',     '{java,beginner}');

CREATE INDEX articles_tags_gin ON articles USING gin (tags);

SELECT id, title FROM articles WHERE tags @> '{sql,beginner}';
```

```text
 id |    title
----+--------------
  1 | Intro to SQL
```

Conceptually the GIN index holds:

| Key | Rows (posting list) |
|---|---|
| beginner | 1, 3 |
| internals | 2 |
| java | 3 |
| postgres | 2 |
| sql | 1, 2 |

To answer `@> '{sql,beginner}'` ("contains both"), PostgreSQL looks up `sql` → {1, 2} and `beginner` → {1, 3} and intersects them: {1}. A B-tree on `tags` cannot do this, because it sorts whole arrays and `{sql,beginner}` being a subset of a row's array says nothing about where that array sorts.

Internally, GIN keeps a B-tree over the keys; each key points to a sorted list of TIDs, or, for very common keys, to a separate B-tree of TIDs (a "posting tree"). GIN scans always produce a bitmap, so you will see them under a Bitmap Heap Scan in plans.

### Operator classes

What GIN can answer depends on the **operator class**:

| Data | Operator class | Supports |
|---|---|---|
| Arrays | `array_ops` (default) | `@>` contains, `<@` contained by, `&&` overlaps, `=` |
| `jsonb` | `jsonb_ops` (default) | `@>`, key existence `?`, `?|`, `?&`, and jsonpath `@?`, `@@` |
| `jsonb` | `jsonb_path_ops` | `@>`, `@?`, `@@` only; smaller and usually faster for containment |
| `tsvector` | `tsvector_ops` (default) | Full-text match `@@` |
| `text` | `gin_trgm_ops` (`pg_trgm` extension) | `LIKE`/`ILIKE` with leading wildcards, regex, similarity |

For JSON, an index on the whole document serves containment queries:

```sql
CREATE INDEX events_payload_gin ON events USING gin (payload jsonb_path_ops);
SELECT * FROM events WHERE payload @> '{"type": "signup", "plan": "pro"}';
```

It does not serve `payload->>'plan' = 'pro'`; that is a scalar expression and needs an expression B-tree index on `(payload->>'plan')`. Choosing between them is covered in [[c7-jsonb-indexing]].

The trigram case solves the substring problem B-trees cannot: `pg_trgm` breaks text into three-character pieces, so `WHERE name ILIKE '%garc%'` can be answered by intersecting the rows containing the trigrams of "garc". Full-text search with `tsvector` and GIN is covered in [[c7-full-text-search]].

### The write cost and fastupdate

Inserting one row with 20 tags means updating 20 posting lists, so GIN indexes are expensive to maintain. To soften this, GIN uses **fastupdate** (on by default): new entries go to an unsorted **pending list** and are merged into the main structure in bulk later — by VACUUM/autovacuum, by `gin_clean_pending_list()`, or when the list exceeds `gin_pending_list_limit` (4 MB by default). The trade-offs: searches must also scan the pending list, and the occasional insert that triggers the merge is slow. Workloads that need predictable insert latency sometimes turn `fastupdate` off for an index.

GIN indexes are often large and slow to build; raising `maintenance_work_mem` speeds up creation considerably. They are excellent for read-heavy containment and search, and a poor choice for frequently updated, many-element columns that are rarely queried.

## GiST & SP-GiST Indexes {#c7-gist-spgist-indexes}

**GiST** (Generalized Search Tree) and **SP-GiST** (Space-Partitioned GiST) are frameworks for building index types for data that has no single natural sort order but can be grouped by "nearness" or "overlap": geometric shapes, geographic points, ranges of time or numbers, IP networks, text for similarity. They answer questions like "which rectangles overlap this one?", "which bookings overlap this time range?" and "which ten shops are nearest to this point?".

### GiST: a balanced tree of bounding regions

A B-tree internal page says "everything below here is between 40 and 80". A GiST internal entry says something more general: "everything below here lies **within this region**" — a bounding box for shapes, a covering range for ranges. A search descends into every child whose region could contain matches. Unlike a B-tree, children's regions may **overlap**, so a search may follow several paths, and the index is **lossy** at the inner levels: being inside a bounding box does not mean a match, so the final rows are rechecked against the real condition.

The most important everyday use of GiST in application schemas is **range types** with **exclusion constraints**: "no two bookings for the same room may overlap".

```sql
CREATE EXTENSION IF NOT EXISTS btree_gist;  -- lets GiST index plain = on room_id

CREATE TABLE bookings (
    room_id int       NOT NULL,
    during  tstzrange NOT NULL,
    EXCLUDE USING gist (room_id WITH =, during WITH &&)
);

INSERT INTO bookings VALUES (101, '[2026-12-01 10:00, 2026-12-01 11:00)');
INSERT INTO bookings VALUES (101, '[2026-12-01 10:30, 2026-12-01 12:00)');
```

```text
ERROR:  conflicting key value violates exclusion constraint "bookings_room_id_during_excl"
```

The constraint is enforced by a GiST index that can find existing rows with the same `room_id` and an overlapping (`&&`) range. A unique B-tree index cannot express "overlaps". Exclusion constraints are covered in [[c7-exclusion-constraints]] and range types in [[c7-range-multirange]].

Other GiST uses:

- **Nearest-neighbour search**: `ORDER BY location <-> point '(10,20)' LIMIT 10`. GiST can return rows in distance order directly, without computing the distance for every row. PostGIS geography and geometry columns are almost always GiST-indexed.
- **Geometric types**, `inet`/`cidr` (with `inet_ops`), and `pg_trgm` similarity (`gist_trgm_ops`, an alternative to GIN that is smaller and faster to update but slower to search).
- **Full-text search** on `tsvector` (GIN is usually preferred for read-heavy search).

### SP-GiST: non-balanced space partitioning

SP-GiST supports structures that divide the space into **non-overlapping** parts, which may be unbalanced: quadtrees (split a 2-D plane into four quadrants recursively), k-d trees (split alternately on x and y), and radix trees (tries, which split strings by successive characters). Because partitions do not overlap, a search follows a single path for point lookups.

SP-GiST shines when the data clusters naturally into such partitions: points (default `quad_point_ops` or `kd_point_ops`), `inet` addresses, text with common prefixes (`text_ops`, a radix tree that also supports prefix search with `^@`), and ranges. The tree can be deep in places where data is dense, but each node is small.

### Choosing

| Need | Index |
|---|---|
| Overlap or containment of ranges, exclusion constraints | GiST |
| Nearest-neighbour `ORDER BY ... <-> ... LIMIT` | GiST (SP-GiST also supports it for points) |
| PostGIS spatial queries | GiST (SP-GiST and BRIN are alternatives for specific cases) |
| Points or IPs with natural clustering, text prefixes | SP-GiST is worth benchmarking |
| Element containment, full-text search on read-heavy data | GIN |

Neither GiST nor SP-GiST supports unique indexes (uniqueness-like rules use exclusion constraints). GiST supports multicolumn indexes and `INCLUDE`; SP-GiST supports `INCLUDE` from PostgreSQL 14 but only a single key column.

## BRIN Indexes {#c7-brin-indexes}

A **BRIN** (Block Range INdex) does not index rows at all. It divides the table into ranges of consecutive heap pages — 128 pages (1 MB) per range by default — and stores a tiny summary for each range, by default the minimum and maximum value of the column in that range. A query can then skip every range whose min–max cannot contain matches. The result is an index that is often thousands of times smaller than a B-tree, and only useful when the column's values are **correlated with physical position**.

The classic fit is an append-only events or log table with a `created_at` column. Rows are inserted in time order, so each block range holds a narrow, non-overlapping slice of time:

| Block range | min(created_at) | max(created_at) |
|---|---|---|
| pages 0–127 | 2026-11-01 00:00 | 2026-11-01 06:10 |
| pages 128–255 | 2026-11-01 06:10 | 2026-11-01 12:25 |
| pages 256–383 | 2026-11-01 12:25 | 2026-11-01 18:40 |
| … | … | … |

For `WHERE created_at BETWEEN '2026-11-01 13:00' AND '2026-11-01 14:00'`, only the third range overlaps, so PostgreSQL reads 128 pages instead of the whole table.

```sql
CREATE INDEX events_created_brin ON events USING brin (created_at);
-- optionally smaller ranges for finer skipping, at the cost of a larger index:
CREATE INDEX events_created_brin64 ON events USING brin (created_at)
    WITH (pages_per_range = 64);
```

### Why correlation is everything

If rows are not in order — say, `customer_id` on an orders table, where every range contains customers from 1 to 1,000,000 — every range's min–max covers almost everything, no range can be skipped, and the BRIN index is useless. Check `correlation` in `pg_stats`: values close to 1 or -1 mean BRIN can work. Updates and deletes followed by reuse of free space scatter old values into new pages and erode correlation over time.

### How a BRIN scan works

BRIN scans are always bitmap scans and always **lossy**: the index returns "these block ranges might match", PostgreSQL reads every page in those ranges and rechecks each row. So BRIN is good at range queries that match many rows (a day of events among years) and poor at finding single rows, where a B-tree reads a handful of pages and BRIN reads at least a whole range.

### Summarisation

New pages added at the end of the table belong to a range that has not been summarised yet; such ranges are always scanned. They are summarised by VACUUM/autovacuum, by calling `brin_summarize_new_values('events_created_brin')`, or automatically if the index is created `WITH (autosummarize = on)` (off by default), which queues summarisation when a range fills.

### Other operator classes

PostgreSQL 14 added `minmax_multi` operator classes, which store several min–max intervals per range and tolerate some out-of-order values or outliers, and `bloom` operator classes, which support equality on columns that are not well ordered. Both remain much smaller than a B-tree but are lossier than a perfect min–max.

BRIN fits very large, append-mostly tables — logs, metrics, IoT readings, audit trails — where a B-tree on the timestamp would be gigabytes. A BRIN index on the same column might be a few hundred kilobytes, costs almost nothing on insert, and since PostgreSQL 16 does not prevent HOT updates. It is often combined with time-based partitioning (see [[c7-partitioning]]).

## Hash Indexes {#c7-hash-indexes}

A **hash index** stores a 32-bit hash code of each value, organised into buckets, and supports exactly one operation: equality (`=`). A lookup hashes the search value, goes to that bucket, and checks the entries there.

```sql
CREATE INDEX sessions_token_hash ON sessions USING hash (token);
SELECT * FROM sessions WHERE token = 'f3a9...';
```

### What it cannot do

Because hashing scrambles order, a hash index cannot serve ranges (`<`, `BETWEEN`), sorting (`ORDER BY`), prefix `LIKE`, or `IS NULL`. It also cannot be unique, cannot have multiple columns, and cannot use `INCLUDE`. All of those are things a B-tree does.

### History

Before PostgreSQL 10, hash indexes were not written to the Write-Ahead Log, which meant they were not crash-safe (they could need a rebuild after a crash) and were not replicated to standbys. The documentation warned against them, and a lot of advice still repeats that warning. Since PostgreSQL 10 they are WAL-logged, crash-safe and replicated, and their performance was improved at the same time. The old warning no longer applies.

### When it can win

Since a hash index stores only a 4-byte hash code rather than the value, it can be much smaller than a B-tree when the indexed values are long — URLs, long tokens, content hashes stored as text — and a lookup touches about one bucket page rather than descending a tree. For an equality-only lookup on long values, a hash index can be somewhat smaller and faster. For short keys such as integers, B-trees are about as fast and do much more.

The practical default remains a B-tree. Reach for hash only for equality lookups on long values, and measure first. Its index-maintenance cost is similar to a B-tree's, and bucket splits as the table grows can cause occasional slow inserts.

## Index Write, Storage & Vacuum Cost {#c7-index-write-cost}

Every index speeds up some reads and slows down every write that touches it. An index is extra data that must be kept consistent with the table, in the same transaction, on every `INSERT`, on most `UPDATE`s, and during VACUUM. This section explains each cost, because "add an index" is only a good answer when you know what you are paying.

### Inserts

Inserting a row into a table with five indexes means one heap write plus five index insertions, each a descent and possibly a page split, and each logged to the Write-Ahead Log (WAL). Bulk loads are dominated by index maintenance, which is why large loads are often done by dropping non-essential indexes, loading with `COPY`, and recreating the indexes afterwards (a single sorted build is far cheaper than millions of individual insertions).

### Updates and HOT

Under MVCC, an `UPDATE` writes a new version of the row (see [[c7-tuple-versions]]). Normally the new version gets a new TID, so **every index on the table** needs a new entry pointing to it — even indexes on columns that did not change.

PostgreSQL avoids this with **heap-only tuple (HOT) updates**. If no indexed column changed and the new version fits on the same heap page as the old one, the new version is chained from the old one within the page, and no index entries are added at all. HOT updates are dramatically cheaper. Two practical consequences:

- **Each extra index makes HOT less likely.** Indexing `last_seen_at` on a `users` table whose `last_seen_at` changes on every request turns every one of those updates into a non-HOT update that writes to every index on the table.
- **Free space on the page helps.** Setting a lower table `fillfactor` (for example `ALTER TABLE users SET (fillfactor = 90)`) leaves room on each heap page for new versions.

Since PostgreSQL 16, changes to columns covered only by BRIN indexes ("summarising" indexes) no longer prevent HOT. You can watch the ratio with `n_tup_upd` and `n_tup_hot_upd` in `pg_stat_user_tables`.

### Storage and memory

Indexes take disk space, often adding up to as much as the table itself on heavily indexed OLTP tables. More importantly they compete for **shared buffers** and the operating system cache: a working set that would fit in memory without an unused index may not fit with it. Backups, replicas and WAL volume all grow with index count.

### Bloat and vacuum

Dead index entries — pointing to deleted or updated-away row versions — remain until VACUUM removes them. VACUUM scans **every index** on a table during its index-cleanup phase, so more indexes mean longer vacuums. Page splits followed by deletions leave half-empty pages, and B-tree pages are only reclaimed when completely empty, so busy indexes grow beyond their ideal size: **bloat**. PostgreSQL 13's deduplication and 14's bottom-up deletion reduce this significantly, but heavily updated indexes still benefit from an occasional `REINDEX INDEX CONCURRENTLY` (see [[c7-bloat]] and [[c7-reindex-cluster]]).

### Finding indexes that are not worth it

```sql
SELECT s.relname AS table, s.indexrelname AS index, s.idx_scan,
       pg_size_pretty(pg_relation_size(s.indexrelid)) AS size
FROM pg_stat_user_indexes s
JOIN pg_index i ON i.indexrelid = s.indexrelid
WHERE s.idx_scan = 0 AND NOT i.indisunique
ORDER BY pg_relation_size(s.indexrelid) DESC;
```

This lists non-unique indexes that have not been scanned since statistics were last reset. Before dropping one, check the statistics have been accumulating for a representative period (including month-end jobs), check replicas (these counters are per server, and a read replica may use an index the primary never does), and remember that unique indexes enforce rules even if never scanned. Also look for **duplicate** and **prefix-redundant** indexes: an index on `(a)` is usually redundant if `(a, b)` exists (see [[c7-composite-indexes]]).

The rule of thumb: index for the queries you actually run, keep write-heavy tables lean, and remove what is unused.

## CREATE INDEX CONCURRENTLY {#c7-concurrent-index-build}

`CREATE INDEX CONCURRENTLY` builds an index without blocking writes to the table. A plain `CREATE INDEX` takes a `SHARE` lock on the table for the whole build: reads continue, but every `INSERT`, `UPDATE` and `DELETE` waits until the build finishes. On a large table that can be many minutes of a production table refusing writes — an outage. The concurrent form takes a weaker `SHARE UPDATE EXCLUSIVE` lock, which allows normal reads and writes throughout.

```sql
CREATE INDEX CONCURRENTLY orders_customer_id_idx ON orders (customer_id);
```

### What it does differently

A normal build scans the table once and sorts. A concurrent build cannot do that, because rows change while it runs. In outline:

1. Add the new index to the catalog, marked **invalid** (not usable by queries) and not yet receiving inserts; then wait for every transaction that might modify the table without knowing about the index to finish.
2. Scan the table and build the index from a snapshot. From this point, new writes also maintain the index.
3. Wait again, then do a **second scan** to add entries for rows inserted or updated during the first scan.
4. Wait for transactions whose snapshots predate the build to finish, then mark the index **valid**.

So it costs more total work (two table scans) and takes longer, and its waiting steps mean it can be held up indefinitely by a long-running transaction anywhere on the database — even an idle-in-transaction session on another table. (See [[c7-long-transactions]].) Progress is visible in `pg_stat_progress_create_index`.

### Restrictions

- It **cannot run inside a transaction block** (`BEGIN ... COMMIT`). Many migration tools wrap each migration in a transaction by default; for these statements you must disable that (Flyway, Liquibase and Rails all have a per-migration setting). See [[c7-schema-migrations]].
- Only one concurrent index build per table at a time.
- It cannot be used directly on a **partitioned table**. The usual workaround: `CREATE INDEX ... ON ONLY parent` (creates an invalid parent index), then `CREATE INDEX CONCURRENTLY` on each partition, then `ALTER INDEX parent_idx ATTACH PARTITION partition_idx` for each; the parent index becomes valid when all are attached.

### When it fails

If a concurrent build fails — a deadlock, a cancelled statement, or a unique-violation in a `CREATE UNIQUE INDEX CONCURRENTLY` because duplicate data exists — the index is **left behind, marked invalid**. It is not used by queries, but it *is* still updated on every write (it costs you, and for a unique index it may still enforce uniqueness on new rows). Find and fix such leftovers:

```sql
SELECT indexrelid::regclass AS index, indrelid::regclass AS table
FROM pg_index WHERE NOT indisvalid;
```

Then either `DROP INDEX CONCURRENTLY <name>` and try again (after fixing duplicates for a unique index), or `REINDEX INDEX CONCURRENTLY <name>` (PostgreSQL 12+), which rebuilds it.

`REINDEX ... CONCURRENTLY` (PostgreSQL 12+) and `DROP INDEX CONCURRENTLY` follow the same idea for rebuilding and removing indexes without blocking writes. In production, the rule is simple: on any table that receives live traffic, use the concurrent forms, run them outside a transaction, set a `lock_timeout` so a waiting step does not queue other sessions behind it, and verify `indisvalid` afterwards. See [[c7-table-lock-modes]] for the lock levels involved.

## Choosing an index type

| Question the query asks | Typical data | Index |
|---|---|---|
| Equal, less, greater, between, sorted, prefix | Numbers, text, timestamps, UUIDs | B-tree (default) |
| Contains element / key / word | Arrays, `jsonb`, `tsvector`, text with `pg_trgm` | GIN |
| Overlaps, nearest, within region | Ranges, geometry, PostGIS, `inet` | GiST |
| Partitioned-space lookups | Points, IPs, text prefixes | SP-GiST |
| Range over huge, naturally ordered table | Append-only timestamps, ids | BRIN |
| Equality only on long values | Long tokens, URLs | Hash (B-tree usually fine) |

Then shape the index to the query: several columns ([[c7-composite-indexes]]), only some rows (partial), a computed value (expression), extra payload (covering), or a rule (unique).

## How it works internally

When a query arrives, the planner enumerates access paths for each table: a sequential scan, and for every index whose columns and operator class match a condition (or the `ORDER BY`), an index scan, an index-only scan and a bitmap scan. Matching is precise: the condition must have the form `indexed_column operator constant` (or the indexed expression, for expression indexes), where the operator belongs to the index's operator class. `WHERE customer_id + 0 = 42` does not match an index on `customer_id`.

For each candidate, the planner estimates rows from statistics, converts pages and rows into a cost using `seq_page_cost`, `random_page_cost`, `cpu_tuple_cost` and friends, factors in `effective_cache_size` (how much data it assumes is cached), and chooses the cheapest path overall, including joins. At execution, an index access method — B-tree, GIN, GiST and so on, each a pluggable implementation registered in `pg_am` — returns TIDs or bitmaps, and the executor fetches and visibility-checks heap tuples. Plan reading is taught in [[c7-query-plans]].

## In real systems

- **Foreign keys** are not indexed automatically. Index the referencing column (`order_items.order_id`) so joins and `ON DELETE` checks do not scan the child table.
- **A slow endpoint** is usually diagnosed with `pg_stat_statements` to find the expensive query, then `EXPLAIN (ANALYZE, BUFFERS)` to see whether it scans far more rows than it returns. See [[c7-pg-stat-statements]].
- **Search features** use GIN on `tsvector` or `pg_trgm`; tag filters use GIN on arrays; feature flags in JSON use expression B-trees or GIN.
- **Large time-series tables** combine partitioning with B-tree indexes on recent partitions and BRIN on older ones.
- **Migrations** that add indexes are written with `CONCURRENTLY` and run outside transactions.

## Trade-offs and alternatives

Indexes trade write throughput, storage and maintenance for read speed. On read-heavy tables, several well-chosen indexes are clearly worth it; on write-heavy tables (event ingestion, counters, queues), every index must justify itself. Alternatives to "another index" include rewriting the query to be sargable, adding a covering column to an existing index instead of a new one, materialised views for expensive aggregates ([[c7-materialized-views]]), partitioning to prune whole chunks, and caching outside the database.

## Common mistakes

**Indexing every column individually.** Many single-column indexes slow writes and are usually inferior to one composite index designed for the real query.

**Expecting an index to be used for a non-selective condition.** If a value matches a large share of rows, a sequential scan is correct.

**Wrapping the column in a function or cast.** `WHERE date(created_at) = '2026-11-30'` cannot use an index on `created_at`. Write a range (`created_at >= '2026-11-30' AND created_at < '2026-12-01'`) or create an expression index.

**Leading-wildcard `LIKE` on a B-tree.** `LIKE '%son'` needs a trigram GIN or GiST index.

**Plain `CREATE INDEX` on a busy production table.** It blocks writes for the whole build. Use `CONCURRENTLY`.

**Leaving invalid indexes behind** after a failed concurrent build. They cost writes and do nothing for reads.

**Forgetting to `ANALYZE` after a bulk load.** The planner estimates from stale statistics and may ignore your new index.

## Interview perspective

**"Why isn't my index being used?"** Walk through: the condition matches too many rows (selectivity); the query is not sargable (function, cast, leading wildcard, type mismatch); statistics are stale; for composite indexes, the leading column is not constrained; for partial indexes, the predicate is not provably implied (often because of a parameter); and the planner's cost settings (`random_page_cost`) may not reflect SSD storage. Strong candidates also say "I'd check `EXPLAIN ANALYZE`".

**"What does an index cost?"** Writes to every index on insert, non-HOT updates, storage and cache, vacuum time, bloat. Mention HOT updates by name.

**"Which index type for X?"** Map query shape to type, as in the table above. For JSON, distinguish containment (GIN) from extracting one field (expression B-tree).

**"How do you add an index to a 500 GB production table?"** `CREATE INDEX CONCURRENTLY` outside a transaction, with `lock_timeout`, monitor `pg_stat_progress_create_index`, check `indisvalid`, be aware long transactions will stall it.

```quiz
Q: An index on `orders(status)` exists. `WHERE status = 'delivered'` (97% of rows) uses a Seq Scan, but `WHERE status = 'pending'` (0.5%) uses the index. Why?
- [ ] The index is corrupt for the value 'delivered'
- [x] Fetching 97% of rows through random index lookups costs more than reading the table sequentially, and statistics tell the planner how common each value is
- [ ] PostgreSQL never uses indexes on text columns for equality
- [ ] The planner always alternates between plans to gather timing data
> The planner estimates matches from `most_common_vals` and `most_common_freqs` and costs random page reads higher than sequential ones. For a rare value the index is much cheaper; for a value in nearly every row, reading the whole table in order is cheaper. Nothing is broken — the choice is cost-based, which is why "the index exists" does not mean "the index will be used".
```

```quiz
Q: A `jobs` table has a partial index `ON jobs (created_at) WHERE status = 'pending'`. An ORM issues `WHERE status = $1 ORDER BY created_at LIMIT 10` with `$1 = 'pending'`. Why might the index stop being used after a few executions?
- [ ] Partial indexes expire after a fixed number of uses
- [ ] The ORM's query is not valid SQL
- [x] Once PostgreSQL switches to a generic plan, it cannot prove at plan time that the unknown `$1` equals `'pending'`
- [ ] `ORDER BY` can never use a partial index
> Partial-index use is proven at planning time from constants in the query. Custom plans see the real value; a generic plan sees only `$1` and cannot prove the predicate holds. Write the constant literally (`status = 'pending'`) when the query must use the partial index.
```

```quiz
Q: Which index type fits an append-only 2 TB `events` table queried by day ranges on `created_at`, where storage for a B-tree is a concern?
- [ ] Hash, because it is the smallest
- [ ] GIN, because it handles many values
- [x] BRIN, because time-ordered inserts give each block range a narrow min–max
- [ ] SP-GiST, because timestamps form a quadtree
> BRIN stores one small summary per range of pages, so it is tiny, and it works when values are correlated with physical order, as time-ordered inserts are. Hash cannot do ranges at all, and GIN is for multi-element values.
```

## Practice

1. For each query, name the index you would create and explain why: `WHERE email = ?` on `users`; `WHERE lower(email) = ?`; `WHERE tags && '{urgent}'`; `WHERE processed_at IS NULL ORDER BY created_at` on a table where 99.9% of rows are processed; `WHERE payload @> '{"type":"refund"}'`.
2. A `users` table has eight indexes, and the application updates `last_login_at` on every login. Explain which statistic in `pg_stat_user_tables` you would check, and what you expect it to show.
3. Write the SQL to add a unique, case-insensitive email rule that ignores soft-deleted rows, without blocking writes.
4. A `CREATE UNIQUE INDEX CONCURRENTLY` failed with a duplicate-key error. List the steps to clean up and succeed.
5. Explain to a teammate why `INCLUDE (total)` might not produce an index-only scan on a table that is updated constantly, and what you would change.

## Quick revision {#quick-revision}

- Index = separate structure of (key, heap TID); no visibility info; B-tree by default.
- Access paths: Index Scan (few rows, ordered), Index Only Scan (all columns in index + visibility map), Bitmap scan (moderate rows, combine indexes; unordered), Seq Scan (many rows).
- Selectivity = fraction matching; planner estimates from `pg_stats` (`n_distinct`, MCVs, histograms, correlation); `random_page_cost` 4 vs `seq_page_cost` 1; no fixed threshold.
- Unique: enforced in the B-tree, concurrency-safe; NULLs distinct unless `NULLS NOT DISTINCT` (PG15+); partial/expression unique indexes for soft deletes and case-insensitivity; needed by `ON CONFLICT`.
- Covering: `INCLUDE` (PG11+) payload columns in leaves; index-only scans need all-visible pages (VACUUM); watch `Heap Fetches`.
- Partial: `WHERE` predicate; smaller, cheaper writes; must be provably implied at plan time — parameters can defeat it; immutable predicates only.
- Expression: index `lower(email)` etc.; query must use the same expression; functions must be `IMMUTABLE`; stored generated column is an alternative.
- GIN: inverted index of elements → posting lists; arrays, `jsonb` (`jsonb_ops` vs `jsonb_path_ops`), `tsvector`, `pg_trgm`; costly writes; fastupdate pending list (4 MB default).
- GiST: balanced tree of overlapping bounding regions; ranges, exclusion constraints, geometry, KNN `<->`. SP-GiST: non-overlapping partitions (quadtree, k-d, radix).
- BRIN: min/max per 128-page range; tiny; needs physical correlation; lossy bitmap scans; summarise via vacuum or `autosummarize`.
- Hash: equality only; crash-safe since PG10; no unique/multicolumn/ordering; helps long values.
- Costs: every insert hits every index; non-HOT updates hit every index; HOT needs unchanged indexed columns + page space; vacuum scans every index; bloat; unused indexes via `pg_stat_user_indexes.idx_scan`.
- `CONCURRENTLY`: no write blocking, two scans, waits for old transactions, not in a transaction block, failures leave invalid indexes (`pg_index.indisvalid`) — drop or `REINDEX CONCURRENTLY`.

## Key takeaways {#key-takeaways}

- An index helps only when the planner estimates it will read less than a sequential scan, which depends on selectivity and statistics.
- B-tree is the default and handles most needs; GIN, GiST, SP-GiST, BRIN and hash exist for questions a sorted tree cannot answer.
- Unique, covering, partial and expression options let one index fit a specific query or rule precisely.
- Every index is paid for on writes, in storage and in vacuum work; HOT updates disappear when you index frequently changed columns.
- On live tables, build and rebuild indexes with the `CONCURRENTLY` forms, and check for invalid leftovers.
