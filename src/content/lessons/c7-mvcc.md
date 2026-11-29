---
summary: Understand how PostgreSQL's multi-version concurrency control lets readers and writers work at the same time by keeping several versions of each row, how snapshots decide which version you see, and why dead versions, VACUUM and long transactions are the price you pay.
difficulty: advanced
minutes: 70
objectives:
  - Explain how INSERT, UPDATE and DELETE create and retire row versions using xmin and xmax
  - Trace which row version a given snapshot sees, using the snapshot's xmin, xmax and in-progress list
  - Predict when readers and writers block each other in PostgreSQL, and when they do not
  - Diagnose table bloat from dead tuples and choose between VACUUM, autovacuum tuning and a table rewrite
  - Explain how a long-running or idle transaction holds back cleanup, and how to find and prevent it
---

## Introduction

Imagine a reporting query that scans a million-row `orders` table for thirty seconds while the checkout service keeps updating those same rows. Two things must be true at once. The report must see a **consistent** picture — it should not count an order twice because it moved while the scan was running. And checkout must not stall for thirty seconds waiting for the report to finish.

The classic way to get consistency is locking: the reader locks rows so no one can change them under it. That makes readers and writers queue behind each other, and on a busy system the queue becomes the bottleneck.

PostgreSQL takes a different route called **multi-version concurrency control (MVCC)**. Instead of overwriting a row, every change writes a *new version* of it and leaves the old one in place. Each transaction reads using a **snapshot** — a record of which transactions had committed at a certain moment — and picks, for every row, the version that was current at that moment. The report keeps seeing the old versions; checkout keeps writing new ones; neither waits for the other.

That one design decision explains a surprising amount of PostgreSQL behaviour: why a plain `SELECT` never waits for an `UPDATE`, why isolation levels behave the way they do, why tables grow after heavy updates, why `VACUUM` exists, and why a single forgotten open transaction can slowly degrade a whole database. This lesson builds the model from the bottom up.

## Before you start

- [[c7-transactions]] — you need to know what `BEGIN`, `COMMIT` and `ROLLBACK` do and that a transaction is all-or-nothing.
- [[c7-isolation-levels]] — helpful but not required; this lesson explains the mechanism that Read Committed and Repeatable Read are built on.
- Basic SQL `UPDATE`/`DELETE` (see [[c7-crud]]).

All behaviour described is for PostgreSQL 13 and later unless a version is named. The SQL sessions in this lesson are illustrative transcripts; transaction ids and `ctid` values on your machine will differ.

## The intuition

Think of a shared document with full version history, where nobody ever erases a page. When you edit, you add a new page and stamp the old page "superseded by edit #105". Each reader is handed a slip of paper saying "you may see edits up to the moment you started reading". When they open the document, they skip any page created by an edit that is not on their slip and ignore any "superseded" stamp from an edit that is not on their slip. Two readers holding different slips see different pages of the same document — each perfectly consistent.

Where the analogy stops working: PostgreSQL does not keep history forever. Once no transaction's slip could possibly need an old page, that page is garbage, and a background cleaner (`VACUUM`) reclaims the space. Also, two *writers* editing the same page still have to take turns — versions solve reader/writer conflicts, not writer/writer conflicts.

## Tuple Versions: xmin, xmax & Snapshots {#c7-tuple-versions}

A **tuple** is PostgreSQL's word for one physical version of a row stored in a table's heap file. A logical row — "order 42" — may have several tuples on disk at once: the current one plus older ones that some transaction might still need. MVCC works by stamping every tuple with the ids of the transactions that created and retired it, then letting each reader decide which tuples are visible to it.

### Transaction ids

Every transaction that writes gets a **transaction id (xid)**, a 32-bit counter that increases as transactions start writing. Read-only transactions do not consume one. You can see yours with `pg_current_xact_id()` (PostgreSQL 13+; older versions use `txid_current()`).

### The tuple header

Each tuple carries a small header. The fields that matter here are:

| Field | Meaning |
|---|---|
| `xmin` | The xid of the transaction that **inserted** this version |
| `xmax` | The xid of the transaction that **deleted or replaced** this version, or that locked it; `0` if none |
| `ctid` | The tuple's physical location `(page, item)`; an old version's `ctid` points at its replacement |

`xmin`, `xmax` and `ctid` are hidden **system columns** — you can select them by name even though `SELECT *` does not show them.

### What each statement does to tuples

- **INSERT** writes a new tuple with `xmin` = your xid and `xmax` = 0.
- **DELETE** does not remove anything. It sets `xmax` on the current tuple to your xid. The tuple stays on disk.
- **UPDATE** is a delete plus an insert: it sets `xmax` on the old tuple and writes a brand-new tuple with `xmin` = your xid. The old tuple's `ctid` is updated to point at the new one, forming a version chain.

Here is a session showing it (values illustrative):

```sql title="Watching versions appear"
CREATE TABLE products (id int PRIMARY KEY, price int);
INSERT INTO products VALUES (1, 15);

SELECT ctid, xmin, xmax, * FROM products;
--  ctid  | xmin | xmax | id | price
-- -------+------+------+----+-------
--  (0,1) |  100 |    0 |  1 |    15

BEGIN;
SELECT pg_current_xact_id();   -- 105
UPDATE products SET price = 20 WHERE id = 1;
SELECT ctid, xmin, xmax, * FROM products;
--  (0,2) |  105 |    0 |  1 |    20     <- the new version, visible to us
COMMIT;
```

Inside transaction 105 you see only the new tuple at `(0,2)`. The old tuple at `(0,1)` still physically exists with `xmin = 100, xmax = 105`; your snapshot simply says it is no longer current. A concurrent session that started earlier would still see `(0,1)`.

> [!NOTE] xmax is not only "deleted by"
> `SELECT ... FOR UPDATE` also writes the locker's xid into `xmax`, with flag bits marking it as a lock rather than a delete. So a non-zero `xmax` on a live row is normal. Likewise, if the deleting transaction aborts, its xid stays in `xmax` and readers ignore it because that transaction never committed.

### Commit status lives elsewhere

A tuple header records *which* transaction made it, not *whether that transaction committed*. Commit status is kept in a separate structure, the commit log (`pg_xact`, called `pg_clog` before PostgreSQL 10), with two bits per xid: in progress, committed, aborted, or sub-committed. Looking that up for every tuple would be slow, so the first reader that learns a tuple's creator committed (or aborted) sets **hint bits** in the tuple header to cache the answer. This is why a plain `SELECT` can sometimes cause disk writes: it is setting hint bits on freshly written tuples.

Because commit is just flipping status bits in `pg_xact`, `COMMIT` is cheap regardless of how many rows you changed, and `ROLLBACK` is cheap too: nothing has to be undone, the aborted transaction's tuples simply become invisible to everyone.

### Snapshots

A **snapshot** answers one question for a transaction: "which other transactions' work am I allowed to see?" It has three parts, printed by `pg_current_snapshot()` as `xmin:xmax:xip_list`:

- **xmin** — the oldest xid that was still running when the snapshot was taken. Every xid below it has finished (committed or aborted).
- **xmax** — the first xid that had not yet been assigned. Every xid at or above it started after the snapshot and is invisible.
- **xip_list** — the xids between `xmin` and `xmax` that were still in progress. They are invisible too, even if they commit a moment later.

```sql
SELECT pg_current_snapshot();
--  pg_current_snapshot
-- ---------------------
--  105:108:105,107
```

Read that as: xids below 105 are all finished; 108 and above have not started from my point of view; 105 and 107 were running, so their work is hidden from me; 106 finished, so I see it if it committed.

### The visibility rule

Combining the two, a tuple is visible to a snapshot when:

1. its **creator** (`xmin`) is visible — committed, and not hidden by the snapshot; and
2. it has no **deleter** (`xmax` = 0), or the deleter is *not* visible — still running, aborted, or started after the snapshot.

There are extra rules for your own transaction (you see your own uncommitted changes, ordered by a per-statement command id) and for subtransactions, but this is the core. The simulation below encodes exactly these two rules so you can check your understanding:

```javascript title="visibility.mjs"
// Simplified PostgreSQL visibility check (ignores sub-transactions and own-transaction command ids)
const committed = new Set([100, 105]);   // transaction status as recorded in pg_xact
const aborted = new Set([107]);

function seesXid(snap, xid) {
  // A transaction's effects are visible to a snapshot only if it committed
  // before the snapshot was taken.
  if (xid >= snap.xmax) return false;          // started after the snapshot
  if (snap.xip.includes(xid)) return false;     // was still running at snapshot time
  return committed.has(xid);                    // finished: visible only if committed
}

function visible(tuple, snap) {
  if (!seesXid(snap, tuple.xmin)) return false;          // creator not visible
  if (tuple.xmax === 0) return true;                     // never deleted
  return !seesXid(snap, tuple.xmax);                     // deleter not visible -> still live for us
}

const versions = [
  { ctid: '(0,1)', price: 15, xmin: 100, xmax: 105 },
  { ctid: '(0,2)', price: 20, xmin: 105, xmax: 107 },  // 107 tried to delete, then aborted
];

const snapshots = {
  'snapshot 105:105:[] (taken before 105 started)': { xmin: 105, xmax: 105, xip: [] },
  'snapshot 105:106:[105] (105 still running)':        { xmin: 105, xmax: 106, xip: [105] },
  'snapshot 108:108:[] (after 105 committed, 107 aborted)': { xmin: 108, xmax: 108, xip: [] },
};

for (const [name, snap] of Object.entries(snapshots)) {
  const seen = versions.filter(v => visible(v, snap)).map(v => `${v.ctid} price=${v.price}`);
  console.log(`${name} -> ${seen.join(', ') || 'nothing'}`);
}
```

```output
snapshot 105:105:[] (taken before 105 started) -> (0,1) price=15
snapshot 105:106:[105] (105 still running) -> (0,1) price=15
snapshot 108:108:[] (after 105 committed, 107 aborted) -> (0,2) price=20
```

Notice that exactly one version is visible to each snapshot — never zero, never two. That property is what makes MVCC reads consistent. Also notice the third case: transaction 107 stamped `xmax` on version `(0,2)` and then aborted, so the stamp is ignored and the row is still live.

### When is the snapshot taken?

This is where isolation levels come from:

- Under **Read Committed** (the default), each *statement* takes a fresh snapshot. Two `SELECT`s in one transaction can see different data if someone commits in between.
- Under **Repeatable Read** and **Serializable**, the snapshot is taken at the *first statement* of the transaction (not at `BEGIN`) and reused until the end, so every read sees the same frozen state.

[[c7-read-committed]] and [[c7-repeatable-read]] explore the consequences; the mechanism is just "how often do we take a snapshot".

## Readers, Writers & Visibility {#c7-readers-writers}

Because readers choose among existing versions instead of locking, MVCC gives PostgreSQL its best-known guarantee: **readers never block writers and writers never block readers**. A plain `SELECT` takes no row locks at all. But "MVCC means no blocking" is wrong as a general statement — two writers touching the same row still have to take turns. This section separates the cases.

### Reader and writer: no waiting

```sql title="Session timeline (Read Committed)"
-- Session A                                  -- Session B
BEGIN;
UPDATE products SET price = 20 WHERE id = 1;
                                              SELECT price FROM products WHERE id = 1;
                                              -- returns 15 immediately: A has not committed
COMMIT;
                                              SELECT price FROM products WHERE id = 1;
                                              -- returns 20: new statement, new snapshot
```

Session B's first `SELECT` does not wait for A. A's new tuple has an `xmin` that is in progress, so it is invisible; the old tuple's `xmax` is in progress, so the old tuple is still visible. The reverse is also true: A's `UPDATE` did not wait for any reader. In a lock-based database, B would either block or (with dirty reads) see 20 before A committed. PostgreSQL never does dirty reads at any isolation level — even if you ask for `READ UNCOMMITTED`, you get Read Committed.

Under Repeatable Read, B's second `SELECT` would still return 15, because it reuses the snapshot from its first statement.

### Writer and writer: the second one waits

When two transactions try to modify the same row, MVCC alone cannot help: someone has to decide which change wins. PostgreSQL makes the second writer **wait** for the first to finish.

```sql title="Two writers, same row (Read Committed)"
-- Session A                                     -- Session B
BEGIN;
UPDATE products SET price = price + 5
 WHERE id = 1;          -- 15 -> 20
                                                 BEGIN;
                                                 UPDATE products SET price = price + 1
                                                  WHERE id = 1;
                                                 -- blocks: row has an uncommitted xmax from A
COMMIT;
                                                 -- unblocks, re-reads the NEW version (20),
                                                 -- re-checks WHERE, applies +1 -> 21
                                                 COMMIT;
```

When B finds that the tuple it wants to update has an `xmax` from a running transaction, it waits on that transaction's lock. What happens when A finishes depends on the outcome and B's isolation level:

| A's outcome | B in Read Committed | B in Repeatable Read / Serializable |
|---|---|---|
| A rolled back | B updates the original version | B updates the original version |
| A committed | B follows the `ctid` chain to A's new version, **re-evaluates its `WHERE` clause** on it, and updates it if it still matches | B fails: `ERROR: could not serialize access due to concurrent update` (SQLSTATE `40001`) |

The Read Committed re-check is why `SET price = price + 1` is safe from lost updates: the expression is recomputed on the latest committed version. Repeatable Read refuses instead, because updating a version newer than its snapshot would break the promise that the transaction sees one frozen state; the application must retry (see [[c7-retry-serialization]]).

### Where MVCC does not protect you: read-then-write

The re-check only covers what is inside the `UPDATE` statement. If the application reads a value in one statement and writes a computed value in another, Read Committed loses updates:

```sql title="Lost update in Read Committed"
-- Session A                        -- Session B
BEGIN;                              BEGIN;
SELECT stock FROM items WHERE id=7; -- 10
                                    SELECT stock FROM items WHERE id=7; -- 10
UPDATE items SET stock = 9
 WHERE id = 7;
COMMIT;
                                    UPDATE items SET stock = 9 WHERE id = 7;
                                    COMMIT;   -- two sales, stock only dropped by 1
```

Both readers saw 10 because neither read locked anything. The fixes are to make the write relative (`SET stock = stock - 1`), to lock the row while reading (`SELECT ... FOR UPDATE`, covered in [[c7-row-locks]]), to use optimistic version checks ([[c8-optimistic-locking]]), or to run at Repeatable Read and retry. Cross-row invariants ("at least one doctor on call") can still break at Repeatable Read through *write skew*; only Serializable ([[c7-serializable-ssi]]) or explicit locking prevents that.

### What does still block a reader?

A plain `SELECT` takes an `ACCESS SHARE` lock on the *table*, which conflicts only with `ACCESS EXCLUSIVE` — the lock taken by `DROP TABLE`, `TRUNCATE`, `VACUUM FULL` and most `ALTER TABLE` forms. So a reader can wait behind a schema migration, and a migration can wait behind a long reader. That interaction is covered in [[c7-table-lock-modes]].

## How it works internally

A few more mechanisms complete the picture.

**Version chains and indexes.** An index entry points at a specific tuple's `ctid`, not at a logical row. When an `UPDATE` writes a new tuple, every index on the table normally needs a new entry pointing at it — even indexes on columns that did not change. That is the hidden cost of "UPDATE is delete plus insert".

**HOT updates.** A **heap-only tuple (HOT)** update avoids that cost when two conditions hold: no indexed column changed, and the new tuple fits on the *same page* as the old one. The new version is then reachable through the old one's chain and no index entries are added. HOT updates also let dead versions be pruned during normal page access, without waiting for `VACUUM`. You encourage them by not indexing frequently updated columns and by leaving free space in pages with a lower `fillfactor` (for example `ALTER TABLE counters SET (fillfactor = 80)`). Since PostgreSQL 16, changes to columns covered only by BRIN indexes no longer prevent HOT. `pg_stat_user_tables.n_tup_hot_upd` versus `n_tup_upd` tells you how often it works.

**The visibility map.** Each table has a bitmap with one bit per page meaning "every tuple on this page is visible to all transactions". `VACUUM` sets it. Index-only scans rely on it: if the bit is set, the executor can trust the index without visiting the heap to check visibility.

**Transaction id wraparound.** Xids are 32-bit, so after about four billion transactions the counter wraps. PostgreSQL compares xids modulo 2³², which means any xid more than about two billion transactions in the past would suddenly look like it was in the future — and its rows would vanish. To prevent that, `VACUUM` **freezes** old tuples: it marks them as committed-for-everyone so their `xmin` is never compared again. Autovacuum forces an anti-wraparound vacuum on any table whose oldest unfrozen xid is older than `autovacuum_freeze_max_age` (200 million by default). If freezing cannot keep up — usually because autovacuum was disabled or something holds back the horizon — PostgreSQL eventually refuses to assign new xids until you vacuum. Monitor `age(datfrozenxid)` in `pg_database`.

```mermaid title="An UPDATE creates a version chain; VACUUM later reclaims the dead tuple"
flowchart LR
  V1["(0,1) price=15 xmin=100 xmax=105"] -->|ctid| V2["(0,2) price=20 xmin=105 xmax=0"]
  R1["Old snapshot"] -->|sees| V1
  R2["New snapshot"] -->|sees| V2
  VAC["VACUUM, once no snapshot needs it"] -.->|reclaims| V1
```

## Dead Tuples & Table Bloat {#c7-bloat}

Every `UPDATE` and `DELETE` in PostgreSQL leaves an old tuple behind. Once no running or future transaction could ever see it, that tuple is **dead**: it still occupies space in the table and its indexes, but it is useless. **Table bloat** is the state where a large fraction of a table's (or index's) pages are occupied by dead tuples or empty space, so the table is much bigger on disk than its live data requires.

### Why bloat hurts

A sequential scan reads every page, dead tuples included. If a table holds 1 GB of live rows and 4 GB of dead ones, a full scan does five times the I/O it should. Index scans suffer too: index entries pointing at dead tuples must be followed and then discarded, and bloated indexes have more levels and fewer entries per cached page. Memory is wasted as well, because shared buffers cache pages full of garbage.

### How dead tuples are reclaimed: VACUUM

**`VACUUM`** scans a table, finds tuples that are dead to everyone, removes their index entries, and marks their space as free in the table's **free space map** so future inserts and updates can reuse it. It also updates the visibility map and freezes old tuples. Plain `VACUUM` takes a `SHARE UPDATE EXCLUSIVE` lock, so normal reads and writes continue while it runs.

The key detail people miss: plain `VACUUM` generally does **not shrink the file**. It makes space reusable *inside* the table. It can only return space to the operating system when whole pages at the very end of the table become empty. That is usually fine — a table that churns reaches a steady size where new versions fill the holes left by old ones.

**Autovacuum** runs `VACUUM` (and `ANALYZE`) automatically. By default a table is vacuumed once its dead tuples exceed `autovacuum_vacuum_threshold + autovacuum_vacuum_scale_factor × live rows`, which is 50 + 20% of the table. For a 100-million-row table that means 20 million dead tuples before autovacuum starts — often too late. Large, hot tables are usually given per-table settings:

```sql title="Tighter autovacuum for one busy table"
ALTER TABLE orders SET (
  autovacuum_vacuum_scale_factor = 0.01,  -- start at ~1% dead instead of 20%
  autovacuum_vacuum_cost_limit   = 2000   -- let it work faster before throttling
);
```

[[c7-vacuum]] and [[c7-autovacuum]] cover the tuning knobs in detail.

### Measuring bloat

The cheapest signal is the statistics view:

```sql title="Tables with the most dead tuples"
SELECT relname,
       n_live_tup,
       n_dead_tup,
       round(100.0 * n_dead_tup / greatest(n_live_tup + n_dead_tup, 1), 1) AS dead_pct,
       last_autovacuum
FROM pg_stat_user_tables
ORDER BY n_dead_tup DESC
LIMIT 10;
```

These counts are estimates. A high `dead_pct` with an old `last_autovacuum` means autovacuum is not keeping up; a high `dead_pct` with a *recent* `last_autovacuum` usually means vacuum ran but could not remove the tuples — the long-transaction problem in the next section. For an exact measurement of free and dead space, the `pgstattuple` extension scans the table and reports it (it reads the whole table, so be careful on large production tables). Comparing `pg_relation_size` with an estimate from row width and count is a rougher alternative.

### Fixing bloat that already exists

If a table has grown to many times its needed size, plain `VACUUM` will make the space reusable but will not give it back. Options, from least to most disruptive:

| Approach | Effect | Locking |
|---|---|---|
| Let it be, fix autovacuum | New rows fill the holes; size stops growing | None extra |
| `REINDEX INDEX CONCURRENTLY` (PG 12+) | Rebuilds a bloated index compactly | Writes continue |
| `pg_repack` extension | Rewrites table online, swaps it in | Brief `ACCESS EXCLUSIVE` at the end |
| `VACUUM FULL` or `CLUSTER` | Rewrites the table into a new compact file | `ACCESS EXCLUSIVE` for the whole run — blocks all reads and writes |

`VACUUM FULL` also needs free disk space for the full new copy. Treat it as a maintenance-window operation, not a routine one.

### Preventing bloat

Bloat comes from the rate of dead-tuple creation outpacing reclamation. Reduce creation by avoiding needless updates (for example `UPDATE ... SET status = 'done' WHERE id = 1 AND status <> 'done'`, so no-op updates write nothing), batching counters, and keeping updates HOT-eligible. Speed up reclamation by tuning autovacuum for hot tables. And above all, do not let anything hold back the cleanup horizon.

## Long Transactions & Snapshot Retention {#c7-long-transactions}

`VACUUM` can only remove a dead tuple when *no* snapshot could still see it. A single old snapshot anywhere in the database therefore pins every tuple that died after that snapshot was taken — in every table, not just the ones that transaction touched. **Snapshot retention** is this effect: a long-running transaction keeps old row versions alive for as long as it runs, and bloat accumulates across the whole database meanwhile.

### The xmin horizon

PostgreSQL tracks, for each backend, the oldest xid its snapshots might need (`backend_xmin` in `pg_stat_activity`). The minimum over all backends — plus a few other holders listed below — is the **xmin horizon**. A dead tuple whose `xmax` is newer than the horizon is "dead but not yet removable". `VACUUM VERBOSE` reports this directly, with a line such as `tuples: 0 removed, 500000 remain, 480000 are dead but not yet removable`.

Concretely: a reporting transaction opens at 09:00 under Repeatable Read. The checkout service then updates a `sessions` table 2,000 times a second. At 11:00, 14 million dead versions of `sessions` rows exist, none removable, and autovacuum keeps running uselessly against them. The moment the report ends, the next vacuum can clear them all — but the table's file stays large.

### What holds back the horizon

| Holder | How to see it |
|---|---|
| Long-running query or transaction | `pg_stat_activity.xact_start`, `backend_xmin` |
| Session **idle in transaction** (ran `BEGIN`, then the app went away) | `state = 'idle in transaction'` |
| Repeatable Read / Serializable transaction, even if each statement is quick | same as above — the snapshot lives for the whole transaction |
| Unused or lagging replication slot | `pg_replication_slots.xmin`, `catalog_xmin` |
| Standby with `hot_standby_feedback = on` running long queries | the standby's query reports its xmin to the primary |
| Forgotten prepared transaction (`PREPARE TRANSACTION`) | `pg_prepared_xacts` |

The idle-in-transaction case is the most common in application code. A framework opens a transaction, the code then makes a slow HTTP call or waits for user input, and the transaction sits open holding its snapshot and any locks it took.

```sql title="Find the oldest transactions holding back cleanup"
SELECT pid,
       state,
       now() - xact_start AS xact_age,
       age(backend_xmin)  AS xmin_age,
       left(query, 60)    AS last_query
FROM pg_stat_activity
WHERE backend_xmin IS NOT NULL
ORDER BY age(backend_xmin) DESC
LIMIT 5;
```

`age(xid)` returns how many transactions ago that xid was assigned, which is the useful unit here: a session whose `xmin_age` is in the millions is pinning millions of transactions' worth of dead tuples.

### Other costs of long transactions

Long transactions do more than cause bloat. They hold any locks they took until they end ([[c7-locks]]). They delay freezing, moving the database toward wraparound. Under Repeatable Read, the longer a transaction runs the more likely its updates hit "could not serialize access" errors. And a session stuck idle in transaction also occupies a connection from the pool.

### Prevention

```sql title="Guard rails (set per role or per database)"
ALTER ROLE app_user SET idle_in_transaction_session_timeout = '30s';
ALTER ROLE app_user SET statement_timeout = '15s';
-- PostgreSQL 17+: cap the whole transaction, not just one statement
ALTER ROLE app_user SET transaction_timeout = '60s';
```

`idle_in_transaction_session_timeout` (PostgreSQL 9.6+) terminates a session that sits inside an open transaction doing nothing for too long. `statement_timeout` cancels a single slow statement. `transaction_timeout` (PostgreSQL 17+) bounds the whole transaction. Set them for application roles; give reporting or migration roles their own, looser values.

Beyond settings, the design rules are simple: never hold a transaction open across network calls or user think-time, run long analytics on a replica (accepting the trade-offs of `hot_standby_feedback`), drop replication slots you no longer use, and alert on the oldest `xact_start` and on `age(datfrozenxid)`.

## In real systems

- **Job and event tables** that insert, update status a few times, then delete are bloat factories. Teams partition them by time and drop old partitions instead of deleting rows, which removes data with no dead tuples at all.
- **Counters and "last seen" timestamps** updated on every request create a new tuple per update. Batching them in memory and flushing periodically, or keeping them in a narrow side table with a low `fillfactor`, keeps them HOT and cheap.
- **ORM sessions** in Spring or Hibernate often open a transaction per request. With `@Transactional` methods that call external services, the transaction stays open during the call — an idle-in-transaction source that shows up in `pg_stat_activity` as the app's role.
- **Dashboards** on production databases typically chart `n_dead_tup`, `last_autovacuum`, the oldest transaction age and `age(datfrozenxid)`. An upward-sloping dead-tuple line with frequent autovacuum runs almost always points to a held horizon.

## Trade-offs and alternatives

MVCC buys concurrency: readers and writers proceed independently, consistent snapshots come for free, and `ROLLBACK` costs nothing. The price is write amplification (every update writes a full new tuple and usually new index entries), storage overhead until cleanup, and the need for continuous background maintenance.

Other databases implement MVCC differently. MySQL's InnoDB and Oracle update rows in place and keep old versions in a separate **undo log**; readers reconstruct old versions from it. That keeps tables compact and avoids index churn on updates, but long transactions then grow the undo log instead, and rollback has to apply undo. Purely lock-based (two-phase locking) systems avoid version storage entirely but make readers and writers block each other. At the application level, **optimistic concurrency** with a version column ([[c8-optimistic-locking]]) solves lost updates without holding locks, and append-only/event-sourced designs sidestep updates altogether at the cost of compaction work.

## Common mistakes

- **Believing UPDATE changes the row in place.** It writes a new tuple. Updating every row of a 10 GB table roughly doubles its size until vacuum runs. Batch huge updates and let vacuum keep pace.
- **Believing MVCC means no locks.** Writers still lock rows and DDL locks tables. MVCC removes reader/writer blocking only.
- **Assuming MVCC prevents lost updates.** A read-then-write sequence in Read Committed loses updates. Use relative updates, `FOR UPDATE`, optimistic versioning or a stricter isolation level.
- **Running `VACUUM FULL` to "fix" slowness** on a live system. It locks the table completely. Check first whether ordinary vacuum is being blocked by an old transaction.
- **Disabling autovacuum** on a table because it "uses I/O". The table then bloats, and eventually an aggressive anti-wraparound vacuum runs anyway, at the worst time.
- **Watching only row counts.** `count(*)` shows live rows; disk usage is driven by dead ones. Monitor `n_dead_tup` and table size.

## Interview perspective

**"How does MVCC work in PostgreSQL?"** A strong answer: updates and deletes never overwrite; each tuple carries `xmin` and `xmax`; a snapshot records which transactions had committed; a tuple is visible if its creator is visible and its deleter is not. Then connect it: Read Committed takes a snapshot per statement, Repeatable Read per transaction.

**"Do readers block writers?"** No for plain `SELECT`; yes for writer/writer on the same row, and `SELECT ... FOR UPDATE` behaves like a writer. Mention the Read Committed re-check versus the Repeatable Read serialization error.

**"Why do we need VACUUM?"** To reclaim dead tuples, update the visibility map for index-only scans, and freeze tuples to prevent xid wraparound. A good follow-up point: plain `VACUUM` makes space reusable but rarely shrinks the file.

**"The table keeps growing even though autovacuum runs constantly — why?"** The expected answer is a held xmin horizon: a long or idle-in-transaction session, an abandoned replication slot, or a prepared transaction. Explain how you would find it in `pg_stat_activity` and `pg_replication_slots`.

**Follow-ups:** what a HOT update is and when it applies; how InnoDB's undo-log approach differs; why MVCC alone does not stop write skew.

## Practice

1. Table `t` has one row with `xmin = 200, xmax = 0`. Transaction 210 updates it and commits; transaction 215 deletes the new version but is still running. For snapshots `212:212:` (empty list), `215:216:215` and `220:220:` (empty list) (assume 215 eventually committed before the last one), which tuple does each see?
2. In a test database, create a table, insert a row, and run `SELECT ctid, xmin, xmax, * FROM t` before and after an `UPDATE`, inside and outside the transaction. Then run the same `UPDATE` twice in two sessions and observe which one waits.
3. Open a session, run `BEGIN ISOLATION LEVEL REPEATABLE READ; SELECT 1;` and leave it. In another session, update 100,000 rows of a table and run `VACUUM VERBOSE` on it. Read the "dead but not yet removable" count. Commit the first session and vacuum again.
4. A `sessions` table of 2 million rows is 18 GB. `n_dead_tup` is 40 million and `last_autovacuum` was five minutes ago. List the three most likely causes and the query you would run for each.

```quiz
Q: In PostgreSQL, what does an UPDATE do to the existing tuple?
- [ ] Overwrites the column values in place and logs the old values to an undo log
- [x] Sets the old tuple's xmax to the updating transaction and writes a new tuple with a new xmin
- [ ] Deletes the old tuple immediately and inserts a new one
- [ ] Locks the table so readers wait until the update commits
> UPDATE is a delete plus an insert at the tuple level: the old version is kept with its xmax set so that older snapshots can still read it, and the new version carries the updater's xid in xmin. Overwrite-plus-undo is how InnoDB and Oracle work, not PostgreSQL. Nothing is removed immediately — removal is VACUUM's job once no snapshot needs the old tuple.
```

```quiz
Q: A snapshot reads `101:104:101`. Transaction 101 has since committed. Which tuples are visible?
- [ ] A tuple with xmin = 101, because 101 has committed
- [x] A tuple with xmin = 102 if 102 committed, but not one with xmin = 101
- [ ] Only tuples with xmin below 101
- [ ] A tuple with xmin = 104, because 104 is the snapshot's xmax
> 101 is in the snapshot's in-progress list, so its work stays invisible to this snapshot even after it commits — that is what makes the snapshot stable. 102 and 103 lie between xmin and xmax and are not listed, so they had finished; their tuples are visible if they committed. xmax (104) is the first unassigned xid, so 104 and later are always invisible.
```

```quiz
Q: Autovacuum runs every few minutes on a busy table, yet n_dead_tup keeps rising. What is the most likely cause?
- [ ] autovacuum_vacuum_scale_factor is too low
- [ ] The table has too many indexes
- [x] An old transaction or replication slot is holding back the xmin horizon, so the dead tuples are not yet removable
- [ ] VACUUM can only remove dead tuples while the table is locked
> If vacuum were simply not running often enough, last_autovacuum would be old. Frequent runs with no progress means vacuum finds the tuples but may not remove them because some snapshot could still see them. A low scale factor makes vacuum run more often, which would help, not hurt. Plain VACUUM works without blocking reads or writes.
```

## Quick revision {#quick-revision}

- MVCC: changes write new tuple versions; readers pick the version their snapshot allows.
- Tuple header: `xmin` = inserting xid, `xmax` = deleting/updating/locking xid (0 = none), `ctid` = location and link to newer version.
- INSERT sets `xmin`; DELETE sets `xmax`; UPDATE = set old `xmax` + insert new tuple.
- Commit status is in `pg_xact`; hint bits cache it in tuple headers. Commit and rollback are cheap.
- Snapshot `xmin:xmax:xip`: below xmin finished, at/above xmax invisible, xip in progress (invisible).
- Visible = creator committed and visible to snapshot, and deleter absent or not visible.
- Read Committed: snapshot per statement. Repeatable Read/Serializable: snapshot at first statement, kept.
- Readers never block writers or vice versa; writers on the same row wait. RC re-evaluates `WHERE` on the new version; RR raises `40001`.
- Read-then-write loses updates under RC; use relative updates, `FOR UPDATE`, optimistic versions or retries.
- HOT update: no indexed column changed + room on same page → no new index entries.
- Dead tuples cause bloat; `VACUUM` makes space reusable (rarely shrinks file); `VACUUM FULL` rewrites under `ACCESS EXCLUSIVE`.
- Autovacuum default trigger: 50 + 20% of rows dead; tune per table.
- Xmin horizon held by long/idle transactions, replication slots, standby feedback, prepared transactions → "dead but not yet removable".
- Guard rails: `idle_in_transaction_session_timeout`, `statement_timeout`, `transaction_timeout` (PG 17+).
- Freezing prevents xid wraparound; watch `age(datfrozenxid)`.

## Key takeaways {#key-takeaways}

- PostgreSQL never updates a row in place; it keeps versions stamped with `xmin` and `xmax`, and each transaction's snapshot selects exactly one visible version per row.
- That design lets plain reads and writes run without blocking each other, and it is the mechanism behind Read Committed and Repeatable Read.
- MVCC does not remove writer/writer conflicts or all anomalies: same-row updates wait, read-then-write logic can lose updates, and write skew needs Serializable or locks.
- Every update and delete leaves a dead tuple; VACUUM and autovacuum must keep up or tables and indexes bloat.
- One long or idle-in-transaction session can stop cleanup across the whole database — keep transactions short and enforce timeouts.
