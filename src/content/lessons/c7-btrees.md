---
summary: PostgreSQL's default index is a B+ tree, a short, wide, sorted tree whose nodes are 8 kB disk pages. You will learn why this shape beats a binary tree on disk, how a lookup, a range scan, an insert and a page split actually work, and what that means for key choice, bloat and index-only scans.
difficulty: intermediate
minutes: 50
objectives:
  - Explain why databases use high-fanout B+ trees instead of binary search trees
  - Trace a point lookup and a range scan through the root, internal and leaf pages
  - Describe what happens on insert when a leaf page is full, and why random keys cause more splits
  - Explain what an index entry contains (key plus heap TID) and why most index scans still visit the table
  - Compare a classic B-tree with a B+ tree and with PostgreSQL's Lehman–Yao variant
---

## Introduction

A table in PostgreSQL is stored as a **heap**: a file of 8 kB pages in which rows sit in roughly the order they were inserted. Nothing about the heap is sorted. If you ask for `WHERE id = 42`, the only way to answer from the heap alone is to read every page and test every row. For a table with fifty million rows, that is gigabytes of reading to return one row.

An **index** is a second, separate structure that stores the values of some column in sorted order, each next to a pointer back to the row in the heap. Because it is sorted, the database can find a value the way you find a word in a dictionary: without reading everything. The question this lesson answers is *what shape* that sorted structure should have, given that it lives on disk and is read one page at a time.

PostgreSQL's answer, and the answer of almost every relational database, is the **B-tree** — more precisely a **B+ tree**. It is what you get from a plain `CREATE INDEX`, from every `PRIMARY KEY`, and from every `UNIQUE` constraint. Understanding its shape explains a lot of everyday behaviour: why an index lookup on a billion rows touches only four or five pages, why `ORDER BY created_at` can be served without sorting, why random UUID keys make inserts slower than sequential ids, and why an "index scan" usually still reads the table.

This lesson covers the structure itself. The wider catalogue of PostgreSQL index types and options is in [[c7-indexes]], and indexes on several columns are in [[c7-composite-indexes]].

## Before you start

- **Binary search** — the idea of halving a sorted range with each comparison. See [[a3-binary-search]].
- **Binary search trees** — nodes with a key, a left child and a right child. See [[a6-bst]].
- **Basic SQL filtering** — `WHERE`, comparison operators and `ORDER BY`. See [[c7-filtering]] and [[c7-order-by]].
- **Primary keys** — you will see that a primary key is backed by a B-tree. See [[c7-primary-key]].

## The intuition

Picture a printed phone book with two million names. You do not binary-search it name by name. The thumb tabs on the edge send you to the right letter; the header at the top of each page ("Garcia – Gibbs") tells you whether the name is on that page; you then scan one page. Three steps, each of which looks at one "page" of information and narrows the search by a factor of hundreds, not two.

A B+ tree is that phone book. The **root page** is the thumb tabs. **Internal pages** are like the page headers: they hold separator keys that only say "values between here and there are further down this way". **Leaf pages** are the actual listings: the sorted keys, each with the address of its row. Because every step narrows by a factor of a few hundred, the tree stays very short.

The analogy holds in one more way that matters: in a phone book, the pages are in order, so once you find "Garcia" you can keep reading forward to list every Garcia. The leaf pages of a B+ tree are chained to their neighbours for the same reason.

## Why not a binary search tree?

A balanced binary search tree already gives O(log n) lookups, so why invent anything else? Because the cost that dominates a database is not comparisons, it is **page reads**. Comparing two integers takes nanoseconds. Fetching a page that is not already in memory takes microseconds from an SSD and milliseconds from a spinning disk — thousands to millions of times longer.

In a binary tree, every node holds one key and visiting a node is a separate memory access. If each node were its own page, finding one key among a million would need about 20 page reads, one for each level. That is the right *complexity class* but a terrible constant.

The fix is to make each node as big as a page and fill it with as many keys as fit. A node with hundreds of keys has hundreds of children. This number of children per node is called the **fanout**, and with a fanout of `B` the height of the tree is about log base B of n instead of log base 2 of n. The following program compares the two for a fanout of 300, a realistic order of magnitude for an index on a `bigint` column, where each leaf entry takes around 20 bytes including overhead.

```java title="TreeHeight.java"
public class TreeHeight {
    public static void main(String[] args) {
        int fanout = 300; // keys per 8 kB page, roughly, for small keys
        long[] rows = {1_000, 1_000_000, 100_000_000, 10_000_000_000L};
        for (long n : rows) {
            int levels = 1;
            long reach = fanout;          // entries one leaf level can address
            while (reach < n) {
                reach *= fanout;
                levels++;
            }
            int binary = 64 - Long.numberOfLeadingZeros(n); // ceil-ish log2
            System.out.printf("%,15d rows: B+ tree %d levels, binary tree ~%d levels%n",
                    n, levels, binary);
        }
    }
}
```

```output
          1,000 rows: B+ tree 2 levels, binary tree ~10 levels
      1,000,000 rows: B+ tree 3 levels, binary tree ~20 levels
    100,000,000 rows: B+ tree 4 levels, binary tree ~27 levels
 10,000,000,000 rows: B+ tree 5 levels, binary tree ~34 levels
```

The loop multiplies the reach by the fanout until one more level would cover all `n` rows. Ten billion rows fit in a tree five levels deep. Better still, the top one or two levels of a busy index are tiny (the root is one page) and are almost always cached in PostgreSQL's **shared buffers**, so a lookup typically costs one or two actual reads. The exact fanout depends on key width, which is why wide keys (long `text` values, many columns) make a taller tree.

## The shape of a B+ tree

A B+ tree has three kinds of pages:

| Page kind | What it stores | Purpose |
|---|---|---|
| Root | Separator keys and child pointers | Starting point of every search |
| Internal | Separator keys and child pointers | Route the search downward |
| Leaf | Every indexed key, each with a pointer to its heap row | The actual answers; chained to neighbours |

PostgreSQL additionally keeps a **metapage** (page 0 of the index file) that records where the root currently is, because the root moves when the tree grows taller.

```mermaid title="A three-level B+ tree on an integer column"
flowchart TB
  R["Root: 40 | 80"]
  R --> I1["Internal: 10 | 25"]
  R --> I2["Internal: 55 | 70"]
  R --> I3["Internal: 90"]
  I1 --> L1["Leaf: 3 7 9"]
  I1 --> L2["Leaf: 10 14 22"]
  I2 --> L4["Leaf: 40 48 52"]
  I2 --> L5["Leaf: 55 61 66"]
  L1 --- L2
  L2 -.- L4
  L4 --- L5
```

The separator `40` in the root does not mean "row 40 lives here". It means "keys below 40 are in the left subtree; keys from 40 up to 80 are in the middle one". Separators exist only to steer. The real entries, including 40 itself, are in the leaves. The horizontal links between leaves (the dotted one skips pages left out of the picture) are what make range scans cheap.

### What an index entry contains

Each leaf entry is an **index tuple**: the key value plus a **TID** (tuple identifier), the physical address of the row in the heap written as `(block number, item number)`. You can see TIDs with the hidden `ctid` column:

```sql
SELECT ctid, id, email FROM users WHERE id IN (1, 2, 3);
```

```text
 ctid  | id |       email
-------+----+-------------------
 (0,1) |  1 | asha@example.com
 (0,2) |  2 | ben@example.com
 (0,3) |  3 | chen@example.com
```

(Your `ctid` values will differ; they depend on where rows were physically placed.)

Two consequences follow, and both surprise people coming from MySQL's InnoDB:

1. **The index does not contain the row.** To return `email` for `WHERE id = 2`, PostgreSQL walks the index to the leaf, reads the TID `(0,2)`, then reads heap page 0 to get the row. That second step is the "heap fetch".
2. **The index does not contain visibility information.** Under [[c7-mvcc]], several versions of a row may exist, and whether a version is visible to your transaction is recorded in the heap tuple, not the index. So even if the index has every column you need, PostgreSQL normally must check the heap — unless the **visibility map** says the whole heap page is visible to everyone, which enables an **index-only scan**. That is covered in [[c7-covering-indexes]].

PostgreSQL tables are not stored in index order. InnoDB stores the table *inside* its primary-key B+ tree (a "clustered index"); PostgreSQL does not. The `CLUSTER` command rewrites a table once in index order, but the order is not maintained afterwards (see [[c7-reindex-cluster]]).

## Searching: point lookups

To find `WHERE id = 61` in the diagram above:

1. Read the metapage (cached) to find the root.
2. Read the root. Binary-search its separators: 61 is between 40 and 80, so follow the middle pointer.
3. Read that internal page. 61 is between 55 and 70, so follow the pointer for that range.
4. Read the leaf. Binary-search it and find 61 with its TID.
5. Read the heap page named by the TID and check the row is visible.

Within each page, the search is an ordinary binary search over the page's sorted keys, so the CPU work is O(log n) overall, and the page reads equal the tree height plus one heap read. This is what `EXPLAIN` calls an **Index Scan**:

```sql
EXPLAIN SELECT * FROM users WHERE id = 61;
```

```text
 Index Scan using users_pkey on users  (cost=0.43..8.45 rows=1 width=72)
   Index Cond: (id = 61)
```

(Costs are illustrative; they depend on table size and settings. Reading plans is taught in [[c7-explain]].)

## Searching: range scans and ORDER BY

For `WHERE id BETWEEN 50 AND 65`, the tree descends exactly as for a point lookup, but looking for the first key `>= 50`. That lands on the leaf `40 48 52`, at entry 52. From there PostgreSQL reads entries in order — 52, then follows the right-link to the next leaf: 55, 61 — and stops at the first key greater than 65 (66). It never goes back up the tree.

This is the B+ tree's main advantage over a classic B-tree. The cost of a range scan is one descent plus the number of leaf pages that hold matching keys, which is proportional to the size of the answer, not the table.

The same walk gives rows **already sorted**, so a query such as

```sql
SELECT * FROM orders ORDER BY created_at LIMIT 20;
```

can read the first 20 entries of an index on `created_at` and stop, with no sort step at all. PostgreSQL's leaf pages are linked in both directions, so `ORDER BY created_at DESC` works by walking the same leaves backwards ("Index Scan Backward" in a plan).

B-tree indexes support the operators `<`, `<=`, `=`, `>=`, `>`, plus things the planner can rewrite into ranges: `BETWEEN`, `IN`, `IS NULL`, and `LIKE 'abc%'` (prefix only, and only when the column uses the `C` collation or the index was built with the `text_pattern_ops` operator class). They cannot help `LIKE '%abc'`, because a value's suffix tells you nothing about its position in sorted order. Other index types for that case are in [[c7-gin-indexes]].

## Inserting and page splits

Insertion begins with the same descent, to the leaf where the new key belongs. If that leaf has room, the entry is placed in sorted position within the page and the work is done. The interesting case is a **full leaf**.

When a leaf overflows, PostgreSQL performs a **page split**:

1. Allocate a new page.
2. Move roughly the upper half of the entries to it (the split point is chosen to balance free space, with a special case described below).
3. Link the new page into the leaf chain, between the old page and its right neighbour.
4. Insert a new separator key into the parent, pointing at the new page.

Step 4 can overflow the parent, which then splits too, and so on upward. If the root itself splits, a new root is created above it and the tree becomes one level taller. That is the only way a B-tree grows in height, and it is why the tree is always **balanced**: every leaf is at the same depth, because the tree grows at the top, not the bottom.

```mermaid title="A full leaf splits and pushes a separator into its parent"
flowchart LR
  subgraph Before
    P1["Parent: 40"] --> A1["Leaf: 40 48 52 54 (full)"]
  end
  subgraph After
    P2["Parent: 40 | 52"] --> A2["Leaf: 40 48"]
    P2 --> B2["Leaf: 52 53 54"]
    A2 --- B2
  end
  Before -->|"insert 53"| After
```

Splits are cheap individually but have lasting effects. Two half-empty pages now hold what one full page held, so the index grows. Over time this is part of **index bloat**.

### Sequential versus random keys

The pattern of keys you insert decides how often splits happen and how full the pages end up.

With a **sequential key** — an identity column, a `bigserial`, a timestamp of "now" — every insert goes to the rightmost leaf. PostgreSQL recognises this: when the rightmost leaf splits, it puts almost everything in the left page and starts the new right page nearly empty, so the left pages stay densely packed (up to the index's **fillfactor**, 90% by default for B-tree leaves). It also caches the location of the rightmost leaf so that repeated appends can skip the descent from the root.

With a **random key** such as a version 4 UUID, every insert lands on an arbitrary leaf. Each leaf fills and splits at random times, pages settle around 70% full on average, and every insert touches a different page, so far more distinct pages must be in memory and written to the Write-Ahead Log (WAL). On large tables this is measurable as slower inserts, a bigger index and worse cache hit rates. Time-ordered identifiers such as UUID version 7 avoid most of the problem while staying globally unique; PostgreSQL 18 added a built-in `uuidv7()` function, and earlier versions can generate them in the application. See [[c7-uuid]].

## Deleting and updating

A `DELETE` in PostgreSQL does not remove anything from the index immediately. It marks the heap tuple as deleted by your transaction; the index entry still points to it, because other transactions may still be allowed to see the old row. An `UPDATE` writes a new row version and, unless it qualifies as a heap-only tuple (HOT) update, inserts new entries into every index.

Dead index entries are removed later by **VACUUM** (and opportunistically by index scans that notice an entry points to a dead row, which then mark it "killed" so later scans skip it). Since PostgreSQL 14, B-tree indexes also do **bottom-up deletion**: when a page is about to split because many versions of the same logical rows accumulated, PostgreSQL first checks whether some of those versions are dead and removes them, often avoiding the split.

PostgreSQL's B-tree does **not** merge half-empty neighbouring pages the way textbook B-trees do. A page is only removed from the tree when VACUUM finds it completely empty. A table that had most of its rows deleted can therefore keep a large, sparse index until it is rebuilt with `REINDEX` (which has a `CONCURRENTLY` form since PostgreSQL 12). The costs of all this are covered in [[c7-index-write-cost]].

## How it works internally

Three PostgreSQL-specific details make the textbook structure practical.

**Lehman–Yao concurrency.** A naive B-tree must lock pages from the root down so that a split does not move a key out from under a concurrent reader. PostgreSQL implements the Lehman–Yao variant: every page carries a **high key** (an upper bound for keys on that page) and a **right-link** to its right sibling. If a reader arrives at a page just after a split moved its target key to the new right sibling, it sees that the key is above the page's high key and follows the right-link. Readers therefore hold a lock on one page at a time, which lets thousands of sessions search and insert concurrently.

**Unique heap TIDs as tiebreakers.** Since PostgreSQL 12, the heap TID is treated as the last part of the key, so even duplicate values have a defined order. That makes deleting a specific duplicate entry efficient and makes splits predictable. PostgreSQL 12 also added **suffix truncation**: separator keys in internal pages keep only as many leading columns as needed to separate the two sides, which raises fanout for multicolumn indexes.

**Deduplication.** Since PostgreSQL 13, when a leaf would otherwise split, entries with an identical key are merged into a single "posting list" tuple: one copy of the key followed by a sorted list of TIDs. An index on a low-cardinality column such as `status` can shrink several-fold. Deduplication is on by default (`deduplicate_items = on`) but is not used for unique indexes in the normal case, or for some types such as `numeric` where equal values can have different representations.

You can see the structure of a real index with the `pageinspect` extension, which is read-only and safe on a development database:

```sql
CREATE EXTENSION IF NOT EXISTS pageinspect;
SELECT * FROM bt_metap('users_pkey');      -- root block and tree level
SELECT * FROM bt_page_stats('users_pkey', 1); -- one page: type, live items, free space
```

The `level` column of `bt_metap` is the height above the leaves: `0` means the root is a leaf (a tiny index), `2` means a three-level tree.

## B-tree versus B+ tree

The terms are often used interchangeably, including in PostgreSQL's documentation, where the access method is called `btree`. The structures differ in one way:

| | Classic B-tree | B+ tree (what PostgreSQL implements) |
|---|---|---|
| Where entries live | In any node; a key appears once, internal or leaf | All entries in leaves; internal nodes hold only separators |
| Range scans | In-order traversal must go up and down the tree | Walk the leaf chain sideways |
| Internal node size | Carries row pointers, so fewer keys fit | Only keys and child pointers, so higher fanout |
| Point lookup | Can stop early at an internal node | Always reaches a leaf |

The B+ tree gives up the occasional early exit in exchange for higher fanout and cheap sequential scans, which suits databases where range queries and `ORDER BY` are common.

## In real systems

- **Every primary key and unique constraint** in PostgreSQL is a B-tree index created automatically. Foreign key columns are *not* indexed automatically; adding a B-tree on them is one of the most common performance fixes, because deleting a parent row otherwise scans the child table.
- **Pagination by key** ("give me the next 50 orders after id 9123") is efficient because it is a range scan that starts mid-index; `OFFSET 100000` is not, because the scan still walks past 100,000 entries.
- **Time-series tables** use a B-tree on the timestamp for recent-data queries; for very large append-only tables, a BRIN index can be a smaller alternative (see [[c7-brin-indexes]]).
- **Index size and bloat monitoring** — production teams track `pg_relation_size` of indexes over time and rebuild bloated ones with `REINDEX INDEX CONCURRENTLY`.

## Trade-offs and alternatives

A B-tree is the right default because it handles equality, ranges, sorting, prefix matching, uniqueness and `NULL` tests with logarithmic cost. Its costs are paid on writes and storage: every insert of a row adds an entry to every B-tree on the table, and splits and dead entries make indexes grow.

It is the wrong tool when the question is not "where does this value sit in sorted order?": containment in arrays or JSON documents and full-text search (GIN), geometric overlap and nearest-neighbour (GiST, SP-GiST), and very large naturally-ordered tables where a tiny summary suffices (BRIN). Hash indexes answer equality only and are rarely better than a B-tree. All of these are compared in [[c7-indexes]].

## Common mistakes

**Thinking "B-tree" means "binary tree".** The B does not stand for binary, and the whole point is high fanout. Saying a lookup is "about 20 levels for a million rows" in an interview signals the confusion; three levels is the realistic answer.

**Assuming the table is stored in index order.** In PostgreSQL the heap is unordered. A range scan over many rows can therefore hit many different heap pages, which is why the planner sometimes prefers a bitmap scan or a sequential scan for large ranges (see [[c7-index-selectivity]]).

**Assuming an index scan never touches the table.** It does, for every matching entry, unless an index-only scan is possible.

**Using random UUIDv4 primary keys on a huge, write-heavy table without measuring.** It works, but costs more I/O than a sequential or time-ordered key. Choose deliberately.

**Expecting deletes to shrink the index.** Space is reused for new entries in the same key range, but the file does not shrink without `REINDEX`.

## Interview perspective

**"How does a database index work?"** A strong answer: it is a separate B+ tree whose leaves hold the indexed values in sorted order with pointers (TIDs) to heap rows; internal pages hold separator keys; nodes are pages, fanout is hundreds, so the height is three or four for millions to billions of rows; point lookups descend once; range scans descend once and then walk linked leaves.

**"Why not a hash table or binary tree?"** Hash tables answer only equality and cannot return sorted ranges. Binary trees have fanout two, so they need many more page reads. The B+ tree trades a little CPU for far fewer I/Os.

**"What happens when a page is full?"** It splits; half the entries move to a new page, a separator goes to the parent; splits can propagate up to the root, which is the only way the tree gets taller.

**Follow-up: "Serial id or UUID as primary key?"** Explain right-edge appends versus random leaf inserts, page fill, cache and WAL effects, and mention time-ordered UUIDs as a compromise.

```quiz
Q: An index on a `bigint` column of a 100-million-row table has a fanout of about 300. Roughly how many index pages does a point lookup read, and why is the real I/O usually lower still?
- [ ] About 27, one per level of a balanced binary tree
- [x] About 4, and the root and upper internal pages are usually already cached in shared buffers
- [ ] Exactly 1, because the index stores the full row
- [ ] About 100, because each leaf must be scanned
> With fanout 300, four levels reach 300^4 = 8.1 billion entries, so four pages cover 100 million keys. The upper levels are few pages and are hot, so they are almost always in memory. 27 is the height of a binary tree, which is the misconception the B+ tree exists to avoid; and the index stores a TID, not the row, so a heap read follows.
```

```quiz
Q: Why does a B+ tree make `WHERE created_at BETWEEN x AND y ORDER BY created_at` cheap?
- [ ] Every internal node contains every row, so the scan stops early
- [ ] The heap is physically sorted by the indexed column
- [x] One descent finds the first key, then linked leaf pages are read in order until a key exceeds y
- [ ] The index stores a precomputed answer for every range
> All entries live in leaves, which are linked to their neighbours, so after one root-to-leaf descent the scan moves sideways and returns entries already in sorted order. The heap is not sorted in PostgreSQL, and internal nodes hold only separators, not rows.
```

## Practice

1. Using the diagram in this lesson, list every page a lookup for key `14` reads, and every page a scan for `BETWEEN 9 AND 52` reads.
2. Modify `TreeHeight.java` to use a fanout of 60 (a wide `text` key). How many levels do 100 million rows need now? What does that tell you about indexing long strings?
3. On a development database, create a table with a million rows and a `bigint` primary key, then run `SELECT level FROM bt_metap('<index name>')` and `SELECT pg_size_pretty(pg_relation_size('<index name>'))`. Repeat with a `uuid` key filled by `gen_random_uuid()` and compare sizes. (Results depend on version and settings; this lesson's author did not run them.)
4. Explain in two sentences why PostgreSQL's B-tree pages need a high key and a right-link.

## Quick revision {#quick-revision}

- PostgreSQL's `btree` access method is a B+ tree: separators in root/internal pages, all entries in leaves, leaves doubly linked.
- Node = 8 kB page; fanout in the hundreds; height about log base fanout of n: 3 levels for ~millions, 4–5 for billions.
- Leaf entry = key + heap TID `(block, item)`; the index has no row data beyond the key and no visibility info.
- Point lookup: descend root to leaf (binary search in each page), then fetch the heap page.
- Range scan / `ORDER BY`: one descent, then walk leaves sideways (forward or backward).
- Supports `< <= = >= >`, `BETWEEN`, `IN`, `IS NULL`, prefix `LIKE` with `C` collation or `text_pattern_ops`; not `LIKE '%x'`.
- Full leaf splits into two; separator pushed up; root split adds a level; tree stays balanced.
- Sequential keys append at the right edge (dense pages); random UUIDv4 keys split everywhere (~70% full, more I/O).
- Deletes leave dead entries until VACUUM; no page merging; empty pages reclaimed; `REINDEX` shrinks.
- PG12: TID tiebreaker, suffix truncation. PG13: deduplication. PG14: bottom-up deletion. Lehman–Yao high keys and right-links for concurrency.

## Key takeaways {#key-takeaways}

- Databases optimise for page reads, not comparisons; high fanout makes a B+ tree only a few levels deep.
- All real entries are in linked leaves, which is why one structure serves equality, ranges and sorting.
- A PostgreSQL index entry points to a heap row; reading the row, and checking its visibility, is a separate step.
- Page splits keep the tree balanced but grow the index; key order (sequential versus random) decides how often they happen.
- Dead entries and half-empty pages accumulate until VACUUM and `REINDEX`, so index size needs watching on busy tables.
