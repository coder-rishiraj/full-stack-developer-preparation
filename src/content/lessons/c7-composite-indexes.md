---
summary: A composite index is one B-tree on several columns, sorted by the first column, then the second within ties, and so on. You will learn which queries such an index can serve, why column order decides that, and how to design one index that handles a query's filter and its sort together.
difficulty: intermediate
minutes: 45
objectives:
  - Explain how a multicolumn B-tree orders its entries and why that makes column order matter
  - Predict which WHERE and ORDER BY clauses can use an index on (a, b, c) using the leftmost-prefix rule
  - Design a composite index for a query with equality filters, a range filter and an ORDER BY
  - Choose between one composite index and several single-column indexes
  - Spot redundant indexes and explain the effect of PostgreSQL 18's skip scan
---

## Introduction

Most real queries filter on more than one column. A feed page asks for one user's posts, newest first. An admin screen asks for open tickets created this week. A billing job asks for one tenant's invoices in a date range. Each of these combines an **equality** test on one column with a **range** or a **sort** on another.

An index on one column can help with one of those conditions. A **composite index** (also called a multicolumn index) is a single B-tree whose key is several columns, and it can serve the whole query at once: jump straight to one user's entries, already ordered by time, and read the first twenty. Done well, it turns a query that reads and sorts thousands of rows into one that reads twenty index entries.

Done badly, the same columns in the wrong order give an index the planner cannot use for the query you wrote. The ordering rules are short, but they follow directly from how the B-tree sorts its entries, so this lesson starts there.

## Before you start

- **B-tree structure** — sorted leaves, one descent per lookup, sideways range scans. See [[c7-btrees]].
- **Index basics in PostgreSQL** — what `CREATE INDEX` does and how selectivity affects the planner. See [[c7-indexes]] and [[c7-index-selectivity]].
- **Reading a plan** — recognising Index Scan, Seq Scan and Sort nodes. See [[c7-explain]].

## The intuition

A paper phone book is a composite index on `(last_name, first_name)`. It is sorted by last name, and within each last name by first name.

That ordering makes some questions easy and one question hopeless. Finding "Garcia, Maria" is easy: go to the Garcias, then to Maria among them. Finding every Garcia is easy: they are all together. Listing the Garcias in first-name order is free: they are already printed that way. But finding everyone named Maria, whatever their surname, means reading the whole book, because the Marias are scattered across every surname.

Every rule in this lesson is a restatement of the phone book.

## How a composite index orders entries

`CREATE INDEX ON orders (user_id, created_at)` builds a B-tree whose keys are pairs. Pairs are compared **lexicographically**: compare `user_id` first; only if those are equal, compare `created_at`. The following program sorts some keys the same way an index would and then answers two questions about them.

```java title="CompositeOrder.java"
import java.util.*;

public class CompositeOrder {
    record Key(int userId, String createdAt) {}

    public static void main(String[] args) {
        List<Key> index = new ArrayList<>(List.of(
                new Key(7, "2026-03-02"), new Key(3, "2026-03-05"),
                new Key(7, "2026-01-15"), new Key(3, "2026-01-01"),
                new Key(5, "2026-03-02"), new Key(7, "2026-02-20")));
        // A (user_id, created_at) B-tree keeps entries in this order.
        Comparator<Key> order = Comparator.comparingInt(Key::userId)
                .thenComparing(Key::createdAt);
        index.sort(order);
        for (int i = 0; i < index.size(); i++) {
            System.out.println(i + ": " + index.get(i));
        }
        // WHERE user_id = 7: one contiguous run, found by binary search
        int lo = lowerBound(index, new Key(7, ""), order);
        int hi = lowerBound(index, new Key(8, ""), order);
        System.out.println("user_id = 7 -> positions " + lo + ".." + (hi - 1));
        // WHERE created_at = '2026-03-02': scattered, needs every entry
        List<Integer> hits = new ArrayList<>();
        for (int i = 0; i < index.size(); i++) {
            if (index.get(i).createdAt().equals("2026-03-02")) hits.add(i);
        }
        System.out.println("created_at = 2026-03-02 -> positions " + hits);
    }

    static int lowerBound(List<Key> a, Key target, Comparator<Key> c) {
        int lo = 0, hi = a.size();
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (c.compare(a.get(mid), target) < 0) lo = mid + 1; else hi = mid;
        }
        return lo;
    }
}
```

```output
0: Key[userId=3, createdAt=2026-01-01]
1: Key[userId=3, createdAt=2026-03-05]
2: Key[userId=5, createdAt=2026-03-02]
3: Key[userId=7, createdAt=2026-01-15]
4: Key[userId=7, createdAt=2026-02-20]
5: Key[userId=7, createdAt=2026-03-02]
user_id = 7 -> positions 3..5
created_at = 2026-03-02 -> positions [2, 5]
```

`Comparator.comparingInt(...).thenComparing(...)` is exactly the index's comparison rule. After sorting, user 7's entries form one **contiguous run** (positions 3 to 5), and inside that run they are in date order. The two `lowerBound` calls are binary searches — the same thing the B-tree descent does — and find the run's edges without looking at anything else. The date `2026-03-02`, by contrast, appears at positions 2 and 5 with other entries in between: there is no run to jump to, so the only way to find all of them is to examine every entry.

A real B-tree applies this to pages instead of a list, but the logic is identical. A condition can be answered by "descend, then scan a contiguous stretch of leaves" only if the matching entries are contiguous in this order.

## Column Order & Leftmost Prefix {#c7-leftmost-prefix}

The **leftmost-prefix rule** says that a B-tree index on columns `(a, b, c)` can efficiently find rows when the query constrains a **leading prefix** of those columns: `a` alone, `a` and `b`, or all three. It cannot efficiently find rows when the query skips the first column, such as a condition on `b` alone or on `c` alone. The reason is the sort order shown above: entries are grouped by `a` first, so only conditions that pin down `a` select a contiguous stretch of the index.

Take an index `CREATE INDEX ON t (a, b, c)` and these queries:

| Query condition | Can the index narrow the scan? | Why |
|---|---|---|
| `a = 1` | Yes | All `a = 1` entries are contiguous |
| `a = 1 AND b = 2` | Yes | Within `a = 1`, the `b = 2` entries are contiguous |
| `a = 1 AND b = 2 AND c = 3` | Yes | Fully pinned |
| `a = 1 AND c = 3` | Partly | Narrowed to `a = 1`; `c` is checked on each entry in that run, without visiting the heap |
| `b = 2` | Not by descent | `b = 2` entries are scattered across every `a` |
| `c = 3` | Not by descent | Same |
| `a > 5 AND b = 2` | Partly | Narrowed to `a > 5`; within that range `b` is not contiguous |

The order of conditions in your SQL does not matter: `WHERE b = 2 AND a = 1` is the same as `WHERE a = 1 AND b = 2`. What matters is the order of columns in the **index definition**.

### Equality first, range last

The last row of the table shows the second rule. Once a column is constrained by a **range** (`>`, `<`, `BETWEEN`, a prefix `LIKE`), the columns after it no longer narrow the scan. Within `a > 5`, the entries run `(6, 1, …), (6, 2, …), (6, 9, …), (7, 1, …), (7, 2, …)`: the `b = 2` entries reappear inside every value of `a`. PostgreSQL still uses `b` as a filter on each index entry it reads, which is better than visiting the heap, but it must read the whole `a > 5` range.

So the design rule is: **put columns tested with equality first, then at most one range or sort column**. For the query

```sql
SELECT * FROM tickets
WHERE status = 'open' AND created_at >= now() - interval '7 days';
```

the right index is `(status, created_at)`. With it, the descent finds the first `('open', <seven days ago>)` entry and scans forward until `status` changes: every entry read is a match. With `(created_at, status)`, the descent finds the start of the last seven days and must read every ticket created in that week, open or closed, discarding the closed ones.

This is not about which column is "more selective". A common piece of folklore says "put the most selective column first". Equality columns before range columns is the rule that changes how much of the index is read; among several equality columns, order matters mainly for *other* queries that use only a prefix.

### What PostgreSQL does with a non-leading column

"Cannot use the index" is slightly too strong, and the exact behaviour depends on the version.

- **All versions**: the planner may still choose a **full index scan** for `WHERE b = 2`, reading every leaf entry and testing `b`. That is occasionally cheaper than a sequential scan of the table (the index is smaller than the heap, or an index-only scan is possible), but it reads the whole index; it is not a lookup.
- **PostgreSQL 18 and later**: B-tree indexes support **skip scan**. If the leading column has few distinct values, the executor can treat `WHERE b = 2` as `a = <each distinct a> AND b = 2`, performing one small descent per distinct value of `a`. With an index on `(region, customer_id)` and five regions, a lookup by `customer_id` becomes five cheap descents. When the leading column has thousands or millions of distinct values, skip scan does not help and the planner will not choose it.

Skip scan rescues some queries; it does not change the design rule. Lead with the columns your queries always constrain with equality.

### Matching ORDER BY

An index provides its rows in index order, so it can replace a `Sort` step when the `ORDER BY` follows the index's column order after any equality-pinned columns. With an index on `(user_id, created_at)`:

```sql
-- Served directly: user_id is pinned, rows come out ordered by created_at
SELECT * FROM orders WHERE user_id = 7 ORDER BY created_at DESC LIMIT 20;
```

PostgreSQL descends to the end of user 7's run and walks it backwards, returning 20 entries and stopping. A plan for it has this shape (costs omitted; they vary):

```text
 Limit
   ->  Index Scan Backward using orders_user_id_created_at_idx on orders
         Index Cond: (user_id = 7)
```

Direction matters only between columns. An index on `(a ASC, b ASC)` can be read forwards for `ORDER BY a, b` and backwards for `ORDER BY a DESC, b DESC`, but it cannot produce `ORDER BY a ASC, b DESC`, because no single walk gives that order. If you need mixed directions, declare them: `CREATE INDEX ON t (a ASC, b DESC)`. The same reasoning applies to `NULLS FIRST` / `NULLS LAST`, which can also be declared per column.

When the index matches only a prefix of the sort — index on `(a)`, query `ORDER BY a, b` — PostgreSQL 13 and later can use an **incremental sort**: it reads rows in `a` order and sorts each group of equal `a` values by `b`, which is much cheaper than sorting everything.

### Worked design: a feed query

Requirement: show a user's 20 most recent posts that are not deleted.

```sql
SELECT id, title, created_at
FROM posts
WHERE author_id = $1 AND deleted_at IS NULL
ORDER BY created_at DESC
LIMIT 20;
```

Reasoning step by step:

1. `author_id = $1` is the equality condition, so `author_id` goes first.
2. `ORDER BY created_at DESC` with `LIMIT` is what we want the index to deliver in order, so `created_at` goes second. Declaring it `DESC` is optional here (a backward scan works), but it documents intent.
3. `deleted_at IS NULL` holds for nearly all rows. Rather than adding it as a column, make the index **partial** so deleted posts are not in it at all (see [[c7-partial-indexes]]).
4. The query also returns `id` and `title`. Adding them with `INCLUDE` can make the scan index-only (see [[c7-covering-indexes]]); whether that is worth the larger index depends on how hot the query is.

```sql
CREATE INDEX posts_feed_idx
    ON posts (author_id, created_at DESC)
    INCLUDE (title)
    WHERE deleted_at IS NULL;
```

`id` is not in `INCLUDE` here on the assumption that it is the primary key; that does not make it part of this index, so if you want an index-only scan, include it too. Each extra column is a trade-off between read speed and index size.

## How it works internally

A composite B-tree is not a special structure: it is the ordinary B+ tree from [[c7-btrees]] whose keys happen to be tuples, compared column by column using each column's B-tree operator class. A few practical consequences:

- **Width.** Every column makes each entry wider, so fewer entries fit on a page and the tree may need an extra level. Internal pages are helped by **suffix truncation** (PostgreSQL 12+), which keeps only the leading columns needed to separate two subtrees.
- **Limit.** An index can have at most 32 key columns by default (a compile-time constant). Real indexes rarely need more than three or four.
- **Statistics.** The planner estimates selectivity of `a = 1 AND b = 2` by multiplying per-column selectivities, assuming the columns are independent. When they are correlated (city and postcode), estimates can be badly wrong; `CREATE STATISTICS` builds extended statistics on column combinations to fix this (see [[c7-extended-statistics]]).
- **Writes.** Changing any column in the index — key or `INCLUDE` — means a new index entry and rules out a HOT update for that row. See [[c7-index-write-cost]].

## Composite versus several single-column indexes

PostgreSQL can combine single-column indexes: for `WHERE a = 1 AND b = 2` with separate indexes on `a` and `b`, it can build a bitmap of matching TIDs from each and AND them together (a **BitmapAnd**). That is flexible — the same two indexes also serve `a` alone and `b` alone — but it is slower than one composite descent, cannot deliver rows in order (bitmap scans return rows in heap order), and cannot stop early for a `LIMIT`.

| Situation | Better choice |
|---|---|
| Hot query always filters `a` and `b`, often sorts by `b` | Composite `(a, b)` |
| Ad-hoc queries filter arbitrary combinations of many columns | Single-column indexes, combined by bitmap scans |
| Queries filter `a`, or `a` and `b` | Composite `(a, b)` only; it covers `a` alone |
| Queries filter `a`, or `b`, independently | Two single-column indexes (or `(a, b)` plus `(b)`) |

## In real systems

- **Multi-tenant applications** lead almost every index with `tenant_id`, because every query includes it. `(tenant_id, created_at)` and `(tenant_id, email)` are typical.
- **Foreign key plus sort** — `(user_id, created_at)`, `(order_id, line_no)` — is the most common composite index shape in OLTP schemas.
- **Redundant index cleanup**: if `(a, b)` exists, a separate index on `(a)` serves no query the composite cannot (apart from being smaller), yet costs writes. Teams find such pairs by inspecting `pg_indexes` and confirm low use with `idx_scan` in `pg_stat_user_indexes` before dropping.
- **Keyset pagination** uses row comparison on a composite index: `WHERE (created_at, id) < ($1, $2) ORDER BY created_at DESC, id DESC LIMIT 50` with an index on `(created_at, id)`; PostgreSQL treats the row comparison as a single index range.

## Trade-offs and alternatives

One composite index can replace a filter, a sort and sometimes a heap visit, and it is usually smaller than two indexes that do the same job less well. The costs: wider entries, write overhead on every change to any of its columns, and rigidity — it is excellent for the queries it was designed for and of little use for others. Design from the actual query patterns (`pg_stat_statements` shows them), not from the schema.

## Common mistakes

**Creating `(created_at, user_id)` for `WHERE user_id = ? ORDER BY created_at`.** The leading column is not constrained, so the index cannot jump to the user. Swap the order.

**Putting the range column first.** `(created_at, status)` for `status = 'open' AND created_at > …` reads every row in the date range. Equality columns first.

**Adding every filtered column "just in case".** Columns after a range condition, or columns no query constrains, only widen the index.

**Keeping both `(a)` and `(a, b)`.** The single-column one is usually redundant. Check that no query depends on its smaller size before removing it.

**Wrapping the leading column in a function or cast.** `WHERE lower(email) = …` or a comparison that forces a cast on the column cannot use an index on the plain column; see [[c7-expression-indexes]] and [[c7-sargability]].

## Interview perspective

**"An index exists on (a, b). Which of these queries use it?"** Answer with the leftmost-prefix rule and the reason (entries sorted by `a` then `b`, so only conditions that fix `a` select a contiguous range). Mention that `b` alone may still get a full index scan, and skip scan in PostgreSQL 18 when `a` has few distinct values. That nuance signals real understanding.

**"Design an index for `WHERE user_id = ? AND status = ? AND created_at > ? ORDER BY created_at`."** `(user_id, status, created_at)`: two equality columns, then the range-and-sort column. Explain why `created_at` must be last.

**"Composite or separate indexes?"** Composite for known combined filters with ordering or `LIMIT`; separate for ad-hoc combinations, relying on bitmap AND/OR.

```quiz
Q: Which index best serves `SELECT * FROM tickets WHERE status = 'open' AND created_at >= '2026-11-01'`?
- [x] `(status, created_at)`
- [ ] `(created_at, status)`
- [ ] `(created_at)` alone
- [ ] It makes no difference which order the columns are in
> With `status` first, the descent lands on the first open ticket since November 1 and every entry it then reads matches. With `created_at` first, the scan reads every ticket since November 1 and discards the non-open ones, because within a date range `status` values are scattered. Column order matters because the index is sorted lexicographically.
```

```quiz
Q: An index exists on `(a ASC, b ASC)`. Which ORDER BY can it deliver without a Sort step?
- [ ] `ORDER BY a ASC, b DESC`
- [x] `ORDER BY a DESC, b DESC`
- [ ] `ORDER BY b, a`
- [ ] `ORDER BY a DESC, b ASC`
> Reading the index backwards reverses both columns at once, giving `a DESC, b DESC`. Mixed directions need an index declared with mixed directions, such as `(a ASC, b DESC)`, and `ORDER BY b, a` does not follow the index's column order at all.
```

## Practice

1. For an index on `(country, city, created_at)`, classify each condition as "narrows by descent", "narrows partly" or "no descent": `country = 'IN'`; `city = 'Pune'`; `country = 'IN' AND created_at > '2026-01-01'`; `country = 'IN' AND city = 'Pune' ORDER BY created_at DESC`.
2. Design one index for `WHERE tenant_id = $1 AND customer_id = $2 ORDER BY invoice_date DESC LIMIT 10`, and explain each column's position.
3. Extend `CompositeOrder.java` with a range query `user_id >= 5 AND createdAt = "2026-03-02"` and print which positions the scan must read versus which match.
4. A table has indexes `(a)`, `(a, b)` and `(b, a)`. Which could you drop, and what would you check first?

## Quick revision {#quick-revision}

- Composite index = one B-tree on several columns; keys compared lexicographically (first column, then second within ties…).
- Leftmost prefix: `(a, b, c)` narrows by descent for `a`, `a+b`, `a+b+c`; not `b` or `c` alone. Order of predicates in SQL is irrelevant; order in the index is everything.
- Equality columns first, then one range/sort column; columns after a range only filter entries.
- `b` alone: full index scan at best; PostgreSQL 18 skip scan helps when `a` has few distinct values.
- Index can satisfy `ORDER BY` after equality-pinned columns; backward scan reverses all columns; mixed directions need a mixed-direction index; incremental sort (PG13+) for prefix matches.
- Composite beats BitmapAnd of single indexes for combined filters with sort/`LIMIT`; singles are more flexible.
- `(a)` is usually redundant when `(a, b)` exists.
- Wider keys cost pages and writes; correlated columns may need extended statistics.

## Key takeaways {#key-takeaways}

- A composite index is sorted by its first column, then its second; every usage rule follows from that order.
- Only conditions that pin the leading columns select a contiguous range of the index.
- Put equality-tested columns first and the range or sort column last, so the scan reads only matching entries.
- One well-designed composite index can serve a query's filter, its sort and its `LIMIT` together.
- Design indexes from real query patterns and remove the redundant ones they make unnecessary.
