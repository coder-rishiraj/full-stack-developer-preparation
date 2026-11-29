---
summary: Learn how PostgreSQL's table locks, row locks and advisory locks coordinate the conflicts MVCC cannot resolve, how to use SELECT FOR UPDATE, NOWAIT and SKIP LOCKED correctly, and how to find the query that is blocking everyone else.
difficulty: advanced
minutes: 75
objectives:
  - Explain which conflicts MVCC handles and which ones need locks
  - Predict whether two statements block each other using the table and row lock conflict tables
  - Use SELECT FOR UPDATE, NOWAIT and SKIP LOCKED to implement safe read-modify-write and job-queue patterns
  - Choose between session-level and transaction-level advisory locks and avoid their pitfalls
  - Diagnose a blocking chain with pg_locks, pg_stat_activity and pg_blocking_pids
---

## Introduction

[[c7-mvcc]] showed that PostgreSQL readers and writers do not block each other: a `SELECT` reads an older row version while an `UPDATE` writes a newer one. That solves the most common conflict, but not all of them. Two transactions withdrawing from the same bank account cannot both work from the old balance. A migration that drops a column cannot run while a query is halfway through reading that column. A nightly job must not run on two servers at once.

These are the jobs of **locks**. A lock is a claim a transaction places on something — a table, a row, or an application-chosen number — that makes conflicting claims wait (or fail). PostgreSQL has several kinds, and knowing which statement takes which lock is what lets you predict the most painful production incidents: a deploy that froze the whole API for two minutes, a queue of workers processing the same job twice, a connection pool exhausted by sessions stuck waiting.

This lesson covers the four layers you meet in practice: table-level lock modes, row-level locks and `SELECT ... FOR UPDATE`, the `NOWAIT` and `SKIP LOCKED` options, and advisory locks — then how to see all of them live in `pg_locks`. Deadlocks, the failure mode that appears when lock waits form a cycle, have their own lesson: [[c7-deadlocks]].

## Before you start

- [[c7-mvcc]] — you should know that readers use snapshots and that an `UPDATE` writes a new row version.
- [[c7-isolation-levels]] — the behaviour of a blocked writer depends on whether it runs under Read Committed or Repeatable Read.
- [[c7-transactions]] — almost every lock in this lesson is held until the transaction ends.

Behaviour described is PostgreSQL 13+ unless a version is named. The SQL transcripts are illustrative; process ids and transaction ids will differ on your system.

## The intuition

Picture a library. Anyone can read a book on the shelf without asking (MVCC reads). To write in a book you check it out at the desk — only one writer at a time per book (row locks). Rearranging an entire shelf requires closing that aisle, and readers are asked to wait outside (a strong table lock). And the staff keep a whiteboard where anyone can write "I'm doing inventory on floor 3" so no one else starts the same task — the whiteboard means nothing to the books themselves, only to the people who agree to check it (advisory locks).

The analogy stops at one point that matters a lot: in PostgreSQL, a person queueing for the closed aisle also blocks everyone who arrives *after* them, even readers who would otherwise have walked straight in. That queueing rule causes many outages, and it is covered below.

## Two rules that apply to every lock

**Locks are held until the transaction ends.** PostgreSQL does not release a table or row lock when the statement that took it finishes; it releases them all at `COMMIT` or `ROLLBACK`. (Session-level advisory locks are the one exception.) So the duration of a lock is the duration of the transaction — a fast `UPDATE` inside a transaction that then waits ten seconds for an HTTP call holds its row lock for ten seconds.

**Waiters queue in order.** When a lock request conflicts with a lock already held *or already being waited for*, it joins the queue. Requests are generally granted in arrival order, so a weak lock that would be compatible with the current holder can still wait behind a strong lock that is queued ahead of it.

## Table Lock Modes {#c7-table-lock-modes}

Every statement that touches a table first takes a **table-level lock** on it, in one of eight **lock modes**. You never ask for most of them explicitly — `SELECT` takes one mode, `UPDATE` another, `ALTER TABLE` another — but they decide whether a statement runs immediately or waits. The names are historical and confusing (`ROW EXCLUSIVE` is a *table* lock), so learn them by the statements that take them.

### The eight modes

| Mode | Taken by (examples) |
|---|---|
| `ACCESS SHARE` | `SELECT` |
| `ROW SHARE` | `SELECT ... FOR UPDATE / FOR NO KEY UPDATE / FOR SHARE / FOR KEY SHARE` |
| `ROW EXCLUSIVE` | `INSERT`, `UPDATE`, `DELETE`, `MERGE` |
| `SHARE UPDATE EXCLUSIVE` | `VACUUM` (not `FULL`), `ANALYZE`, `CREATE INDEX CONCURRENTLY`, `ALTER TABLE ... VALIDATE CONSTRAINT` |
| `SHARE` | `CREATE INDEX` (without `CONCURRENTLY`) |
| `SHARE ROW EXCLUSIVE` | `CREATE TRIGGER`, `ALTER TABLE ... ADD FOREIGN KEY` (on both tables) |
| `EXCLUSIVE` | `REFRESH MATERIALIZED VIEW CONCURRENTLY` |
| `ACCESS EXCLUSIVE` | `DROP TABLE`, `TRUNCATE`, `VACUUM FULL`, `CLUSTER`, most `ALTER TABLE` forms, `LOCK TABLE` with no mode |

### Which modes conflict

Two transactions can hold locks on the same table at the same time only if their modes do not conflict. An ✗ means "conflicts" (the requester waits):

| Requested ↓ / Held → | AS | RS | RE | SUE | S | SRE | E | AE |
|---|---|---|---|---|---|---|---|---|
| ACCESS SHARE (AS) | | | | | | | | ✗ |
| ROW SHARE (RS) | | | | | | | ✗ | ✗ |
| ROW EXCLUSIVE (RE) | | | | | ✗ | ✗ | ✗ | ✗ |
| SHARE UPDATE EXCL. (SUE) | | | | ✗ | ✗ | ✗ | ✗ | ✗ |
| SHARE (S) | | | ✗ | ✗ | | ✗ | ✗ | ✗ |
| SHARE ROW EXCL. (SRE) | | | ✗ | ✗ | ✗ | ✗ | ✗ | ✗ |
| EXCLUSIVE (E) | | ✗ | ✗ | ✗ | ✗ | ✗ | ✗ | ✗ |
| ACCESS EXCLUSIVE (AE) | ✗ | ✗ | ✗ | ✗ | ✗ | ✗ | ✗ | ✗ |

You do not need to memorise the whole grid. Read the useful facts off it:

- `ACCESS SHARE` (every `SELECT`) conflicts only with `ACCESS EXCLUSIVE`. Ordinary reads are blocked by almost nothing — but they *are* blocked by DDL that needs `ACCESS EXCLUSIVE`.
- `ROW EXCLUSIVE` (every write) does not conflict with itself. Many transactions can insert and update one table concurrently; conflicts between them are sorted out at the *row* level.
- `SHARE` (plain `CREATE INDEX`) conflicts with `ROW EXCLUSIVE`, so building an index the normal way blocks all writes to the table for the whole build. Reads continue. `CREATE INDEX CONCURRENTLY` takes `SHARE UPDATE EXCLUSIVE` instead, which lets writes continue at the cost of a slower, multi-phase build ([[c7-concurrent-index-build]]).
- `SHARE UPDATE EXCLUSIVE` conflicts with itself, which is why two `VACUUM`s cannot run on one table at once and why a manual `ANALYZE` waits for autovacuum.

### The lock queue: how a fast migration causes an outage

Here is the most important practical consequence of table locks. Suppose a migration runs `ALTER TABLE orders ADD COLUMN note text;`. Adding a nullable column without a volatile default is a metadata-only change that takes milliseconds — but it needs `ACCESS EXCLUSIVE`.

| Time | Session | Statement | Result |
|---|---|---|---|
| 10:00:00 | Report | `SELECT ... FROM orders` (runs 90 s) | holds `ACCESS SHARE` |
| 10:00:05 | Migration | `ALTER TABLE orders ADD COLUMN note text` | wants `ACCESS EXCLUSIVE`, **waits** for Report |
| 10:00:06 | API | `SELECT * FROM orders WHERE id = 1` | wants `ACCESS SHARE`, **waits** behind Migration |
| 10:00:06+ | API ×500 | more reads and writes | all queue; connection pool fills up |
| 10:01:30 | Report | finishes | Migration runs (ms), then the queue drains |

The API reads are compatible with the report, yet they wait, because they queued behind the migration's conflicting request. For 85 seconds the table is effectively offline. The fix is to make the migration give up quickly instead of waiting in front of everyone:

```sql title="Safe DDL: fail fast and retry"
SET lock_timeout = '2s';
ALTER TABLE orders ADD COLUMN note text;
-- If it fails with "canceling statement due to lock timeout",
-- wait a moment and retry; the API was blocked for at most 2 seconds.
```

Migration tools commonly wrap DDL this way. The same reasoning applies to anything needing `ACCESS EXCLUSIVE` on a busy table.

### Explicit table locks

`LOCK TABLE name IN <mode> MODE` takes a table lock explicitly, inside a transaction. It is rarely needed in application code. One legitimate use is a batch job that must see a table unchanged while it works and can afford to block writers: `LOCK TABLE inventory IN SHARE MODE` blocks writes but allows reads. Without a mode, `LOCK TABLE` takes `ACCESS EXCLUSIVE`, which blocks even `SELECT` — a common surprise.

### Other lock types you will see

Besides relations, the heavyweight lock manager also locks transaction ids (how row-lock waits are implemented, below), "tuples" (briefly, to order waiters on a row), "virtual transaction ids", objects like sequences, and advisory keys. All of them appear in `pg_locks` with a `locktype` column. Internally, PostgreSQL also uses lightweight locks (LWLocks) and spinlocks to protect shared-memory structures such as buffers; they are held for microseconds and are not visible in `pg_locks`, though waits on them show in `pg_stat_activity.wait_event_type` as `LWLock`.

## Row Locks & SELECT FOR UPDATE {#c7-row-locks}

A **row lock** is a claim on one specific row that stops other transactions from changing or locking that row incompatibly until your transaction ends. PostgreSQL takes row locks automatically on every row an `UPDATE` or `DELETE` modifies, and you can take them explicitly with `SELECT ... FOR UPDATE` and its relatives. Row locks never block plain `SELECT` — readers still see their snapshot version.

### The problem FOR UPDATE solves

The [[c7-mvcc]] lesson showed a lost update: two sessions read `stock = 10`, each writes `stock = 9`, and one sale disappears. The cause is that the read takes no lock, so both transactions read before either writes. `FOR UPDATE` makes the read itself take the row lock:

```sql title="Read-modify-write without lost updates"
BEGIN;
SELECT stock FROM items WHERE id = 7 FOR UPDATE;   -- 10, and row 7 is now locked
-- application checks stock > 0, computes the new value...
UPDATE items SET stock = 9 WHERE id = 7;
COMMIT;                                            -- lock released
```

A second session running the same `SELECT ... FOR UPDATE` on row 7 now **waits** at the `SELECT` until the first commits. Under Read Committed it then receives the *new* row (`stock = 9`) — PostgreSQL re-reads the latest committed version and re-checks the `WHERE` clause, just as it does for a blocked `UPDATE`. Under Repeatable Read it gets `ERROR: could not serialize access due to concurrent update` and must retry. Either way, the second session can no longer act on a stale value.

This is called **pessimistic locking**: assume conflict, lock first. The alternative, **optimistic locking**, reads without locks and checks a version column at write time ([[c8-optimistic-locking]]); [[c8-pessimistic-locking]] shows how JPA maps both onto these SQL features.

### The four row lock strengths

| Clause | Purpose | Also taken implicitly by |
|---|---|---|
| `FOR UPDATE` | Exclusive: you may delete the row or change its key | `DELETE`; `UPDATE` that changes a key column |
| `FOR NO KEY UPDATE` | Exclusive, but promises not to change key columns | Any other `UPDATE` |
| `FOR SHARE` | Shared: no one may change the row while you hold it | — |
| `FOR KEY SHARE` | Shared: no one may delete the row or change its key | Foreign-key checks on the referenced row |

"Key columns" here means columns with a unique index that a foreign key could reference — typically the primary key. Conflicts between them:

| Requested ↓ / Held → | KEY SHARE | SHARE | NO KEY UPDATE | UPDATE |
|---|---|---|---|---|
| FOR KEY SHARE | | | | ✗ |
| FOR SHARE | | | ✗ | ✗ |
| FOR NO KEY UPDATE | | ✗ | ✗ | ✗ |
| FOR UPDATE | ✗ | ✗ | ✗ | ✗ |

Why the weaker modes exist: inserting an `order_items` row checks that the referenced `orders` row exists and takes `FOR KEY SHARE` on it so the order cannot be deleted mid-insert. If that check took `FOR SHARE`, every insert of an order item would block any concurrent `UPDATE orders SET status = ...`. Because a normal `UPDATE` only takes `FOR NO KEY UPDATE`, which does not conflict with `FOR KEY SHARE`, both proceed. (Before PostgreSQL 9.3 there were only `FOR UPDATE` and `FOR SHARE`, and foreign keys caused far more blocking.)

In application code, `FOR UPDATE` is the usual choice. Use `FOR NO KEY UPDATE` when you lock rows you will update but not delete and want to stay compatible with concurrent child inserts.

### What exactly gets locked

- **Only rows the query returns.** `SELECT * FROM accounts WHERE id = 42 FOR UPDATE` locks one row, not the table. The table itself gets a `ROW SHARE` lock, which conflicts only with `EXCLUSIVE` and `ACCESS EXCLUSIVE`.
- **Rows from every table in a join**, unless you restrict it: `SELECT ... FROM orders o JOIN customers c ON ... FOR UPDATE OF o` locks only the `orders` rows.
- **Rows are locked as they are returned.** With `LIMIT 1`, only one row is locked. With `ORDER BY`, rows are locked in sorted order — the basis of the deadlock-avoidance technique in [[c7-lock-ordering]].
- `FOR UPDATE` cannot be used with aggregates, `GROUP BY`, `DISTINCT`, `HAVING` or window functions, because the result rows do not correspond to single table rows.
- **Not rows that do not exist yet.** `SELECT ... WHERE email = 'a@x.com' FOR UPDATE` that finds nothing locks nothing, so two sessions can both conclude "no such user" and both insert. Prevent that with a unique constraint (and `INSERT ... ON CONFLICT`), or with Serializable isolation.

### How row locks are stored

PostgreSQL does not keep row locks in memory. Locking a row writes the locker's transaction id into the tuple's `xmax` with flag bits marking it as a lock. That is why you can lock millions of rows without exhausting shared memory — and why `SELECT ... FOR UPDATE` on many rows causes disk writes. When several transactions hold shared locks on one row, the `xmax` holds a **MultiXact** id that refers to a list of lockers.

How does a second transaction *wait* for a row lock if the lock is not in the lock manager? It reads the `xmax`, sees transaction 812 holds it, and waits for **transaction 812's own lock** — every transaction holds an exclusive lock on its own xid until it ends. So in `pg_locks`, a session blocked on a row appears as waiting for `ShareLock` on a `transactionid`, not on a row. This detail matters when you read deadlock messages.

### Keep row locks short

A row lock blocks every other writer to that row until commit. Holding one across a slow call multiplies latency for everyone else:

```java title="Anti-pattern: lock held across a network call"
@Transactional
public void ship(long orderId) {
    Order o = repo.findByIdForUpdate(orderId);   // SELECT ... FOR UPDATE
    carrierClient.createLabel(o);                // 3-second HTTP call, row still locked
    o.markShipped();
}
```

Do the slow work outside the transaction, then lock, re-check state and write in a short transaction.

## NOWAIT & SKIP LOCKED {#c7-nowait-skip-locked}

By default, a statement that wants a row lock someone else holds waits as long as it takes. `NOWAIT` and `SKIP LOCKED` are two options on `SELECT ... FOR UPDATE` (and the other row-lock clauses) that change what happens instead: **`NOWAIT` fails immediately with an error**, and **`SKIP LOCKED` silently leaves locked rows out of the result**. They turn "wait" into "do something else", which is what interactive requests and worker queues usually want.

### NOWAIT: fail fast

```sql title="Session B tries to lock a row that Session A holds"
-- Session A
BEGIN;
SELECT * FROM seats WHERE id = 14 FOR UPDATE;

-- Session B
BEGIN;
SELECT * FROM seats WHERE id = 14 FOR UPDATE NOWAIT;
-- ERROR:  could not obtain lock on row in relation "seats"
-- SQLSTATE 55P03 (lock_not_available)
```

Use `NOWAIT` when waiting is worse than failing — for example a seat-booking page that should immediately say "someone else is booking this seat" rather than hang. After the error the transaction is aborted, so the application rolls back and reports or retries.

`NOWAIT` applies only to the **row** locks. The `ROW SHARE` table lock is still requested normally, so if a migration holds `ACCESS EXCLUSIVE` on the table, `NOWAIT` still waits for it. To bound *every* wait, use `SET lock_timeout = '500ms'` (error `55P03` as well, with the message "canceling statement due to lock timeout"). `lock_timeout` is also gentler when you would accept a short wait.

### SKIP LOCKED: the work-queue pattern

`SKIP LOCKED` (PostgreSQL 9.5+) returns only rows it can lock right now, skipping the rest. Its main use is a **job queue** in a table, where several workers each need a different job:

```sql title="Claim one job per worker"
CREATE TABLE jobs (
  id         bigserial PRIMARY KEY,
  status     text NOT NULL DEFAULT 'pending',
  payload    jsonb NOT NULL,
  created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX jobs_pending_idx ON jobs (created_at) WHERE status = 'pending';

-- Each worker runs:
BEGIN;
SELECT id, payload
FROM jobs
WHERE status = 'pending'
ORDER BY created_at
FOR UPDATE SKIP LOCKED
LIMIT 1;
-- ...process the job...
UPDATE jobs SET status = 'done' WHERE id = $1;
COMMIT;
```

Walk through three workers starting together. Worker 1 locks the oldest pending job. Worker 2 runs the same query; without `SKIP LOCKED` it would wait for worker 1's row and then, under Read Committed, find it no longer pending. With `SKIP LOCKED`, it skips that row and locks the second-oldest. Worker 3 gets the third. No worker waits, and no job is processed twice. If a worker crashes, its transaction rolls back, the lock disappears, and the job becomes claimable again — crash recovery for free.

The trade-off is that the transaction (and row lock) stays open for the whole processing time. For long jobs, a common variant claims the job in one short transaction and processes it outside:

```sql title="Claim-and-mark in one statement"
UPDATE jobs
SET status = 'running', started_at = now()
WHERE id = (
  SELECT id FROM jobs
  WHERE status = 'pending'
  ORDER BY created_at
  FOR UPDATE SKIP LOCKED
  LIMIT 1
)
RETURNING id, payload;
```

This commits immediately, so a crashed worker leaves a `running` job behind; you then need a sweeper that resets jobs whose `started_at` is too old. That is the usual exchange: shorter locks in return for explicit recovery logic. [[c10-job-queues]] compares table queues with dedicated brokers.

### When not to use SKIP LOCKED

`SKIP LOCKED` deliberately gives an inconsistent view of the data: rows exist but are hidden from you because someone else is busy with them. That is exactly right for "give me any available job" and exactly wrong for anything that needs the true answer — counting pending jobs, checking whether a username is taken, or computing a balance. Use it only when any unlocked row is as good as any other.

Two practical notes: the partial index on pending jobs keeps the claim query fast as the done-jobs history grows, and a queue table churns rows heavily, so it needs aggressive autovacuum settings to avoid bloat ([[c7-bloat]]).

## Advisory Locks {#c7-advisory-locks}

An **advisory lock** is a lock on an arbitrary number that *you* choose, with a meaning that only your application knows. PostgreSQL enforces that two sessions cannot hold conflicting locks on the same number, but it never takes advisory locks by itself and they protect no table or row. They are "advisory" because they work only if every piece of code that should coordinate agrees to take them.

They solve coordination problems that do not map onto a row: "only one instance may run the nightly billing job", "only one process may rebuild the search index for tenant 42", "serialise all operations for account 9 across three tables".

### The functions

Keys are either one `bigint` or two `int`s (the two forms are separate key spaces).

| Function | Behaviour |
|---|---|
| `pg_advisory_lock(key)` | Session-level exclusive lock; waits until available |
| `pg_try_advisory_lock(key)` | Session-level; returns `true` if acquired, `false` immediately if not |
| `pg_advisory_unlock(key)` | Releases one session-level hold; returns `false` (with a warning) if you did not hold it |
| `pg_advisory_unlock_all()` | Releases all session-level advisory locks of this session |
| `pg_advisory_xact_lock(key)` | Transaction-level exclusive lock; waits; released automatically at commit/rollback |
| `pg_try_advisory_xact_lock(key)` | Transaction-level; returns `true`/`false` immediately |
| `..._shared` variants | Shared mode: compatible with other shared holders, conflicts with exclusive |

### Session-level versus transaction-level

This is the choice that matters.

A **transaction-level** lock behaves like every other lock: it is released when the transaction ends, cannot be released early, and needs no cleanup code. Prefer it whenever the protected work fits inside one transaction:

```sql title="Serialise work for one tenant"
BEGIN;
SELECT pg_advisory_xact_lock(42);   -- tenant id 42; waits if another session holds it
-- rebuild tenant 42's derived tables...
COMMIT;                             -- lock released automatically
```

A **session-level** lock is held until you explicitly unlock it or the connection closes — across many transactions, and *even if the transaction that took it rolls back*. It is useful for long-running work that spans transactions, like a scheduler leader:

```sql title="Run a job on at most one instance"
SELECT pg_try_advisory_lock(7001) AS got_it;
--  got_it
-- --------
--  t          <- this instance runs the job; others get f and skip it
-- ... job runs, perhaps in several transactions ...
SELECT pg_advisory_unlock(7001);
```

Session locks are **re-entrant**: taking the same lock twice in one session succeeds immediately and requires two unlocks to release it. Forgetting an unlock on an error path leaves the lock held until the connection closes.

### Pitfalls

- **Connection pools.** A session-level lock belongs to the *database connection*, not to your application thread. If the pool hands that connection to another request, that request now silently "owns" the lock; if your code unlocks on a different connection, the unlock does nothing. With PgBouncer in transaction-pooling mode, session-level locks are effectively unusable ([[c7-session-transaction-pooling]]). Transaction-level locks avoid all of this.
- **Choosing keys.** Keys share one namespace per database, so two features that both use `1` collide. Use the two-`int` form (feature id, entity id) or derive a `bigint` deterministically in your application.
- **Locking in a query with `LIMIT`.** In `SELECT pg_advisory_lock(id) FROM jobs WHERE ... LIMIT 10`, the function may run on more rows than are returned, because the `LIMIT` is not guaranteed to apply before the function is evaluated. Locks taken that way can be held with no record in your application. Select the ids first, then lock them.
- **Capacity.** Advisory locks live in the shared lock table, sized by `max_locks_per_transaction` × connections. Taking one per row of a large table can exhaust it (`ERROR: out of shared memory`).
- **Not a distributed lock across databases.** An advisory lock only coordinates clients of one PostgreSQL server; for other designs see [[c10-distributed-locks]].

## pg_locks & Blocking Queries {#c7-lock-monitoring}

When an API slows down because requests are waiting on locks, you need to answer two questions quickly: *who is waiting*, and *who are they waiting for*. PostgreSQL exposes every heavyweight lock — held or requested — in the system view **`pg_locks`**, and every session's current activity in **`pg_stat_activity`**. Joining them, or using the helper `pg_blocking_pids()`, finds the blocking query.

### What pg_locks contains

Each row is one lock held or awaited by one process:

| Column | Meaning |
|---|---|
| `locktype` | `relation`, `tuple`, `transactionid`, `virtualxid`, `advisory`, `object`, ... |
| `relation` | Table/index OID for relation locks (cast with `relation::regclass` to see its name) |
| `transactionid` | The xid being locked (row-lock waits appear here) |
| `mode` | e.g. `AccessShareLock`, `RowExclusiveLock`, `ShareLock`, `ExclusiveLock` |
| `granted` | `true` if held, `false` if waiting |
| `pid` | The backend process |
| `waitstart` | When the wait began (PostgreSQL 14+) |

`pg_stat_activity` supplies the human context: `query`, `state` (`active`, `idle in transaction`, ...), `xact_start`, `application_name`, and `wait_event_type` / `wait_event`. A session waiting on a heavyweight lock shows `wait_event_type = 'Lock'` and a `wait_event` such as `relation`, `transactionid`, `tuple` or `advisory`.

### Find blockers with pg_blocking_pids

`pg_blocking_pids(pid)` (PostgreSQL 9.6+) returns the array of process ids blocking a given process — including those ahead of it in the queue, which a naive `pg_locks` self-join misses. It is the simplest correct tool:

```sql title="Who is blocking whom"
SELECT a.pid                       AS waiting_pid,
       now() - a.query_start       AS waiting_for,
       left(a.query, 50)           AS waiting_query,
       b.pid                       AS blocking_pid,
       b.state                     AS blocking_state,
       now() - b.xact_start        AS blocking_xact_age,
       left(b.query, 50)           AS blocking_query
FROM pg_stat_activity a
JOIN LATERAL unnest(pg_blocking_pids(a.pid)) AS bp(pid) ON true
JOIN pg_stat_activity b ON b.pid = bp.pid
WHERE a.wait_event_type = 'Lock'
ORDER BY waiting_for DESC;
```

A typical result during an incident:

```text
 waiting_pid | waiting_for | waiting_query                 | blocking_pid | blocking_state      | blocking_xact_age | blocking_query
-------------+-------------+-------------------------------+--------------+---------------------+-------------------+------------------------------
       41877 | 00:00:41    | UPDATE items SET stock = stoc | 41702        | idle in transaction | 00:03:12          | SELECT stock FROM items WHERE
       41902 | 00:00:39    | UPDATE items SET stock = stoc | 41877        | active              | 00:00:41          | UPDATE items SET stock = stoc
```

Read it as a chain: 41902 waits for 41877, which waits for 41702. The root is 41702, **idle in transaction** for three minutes — the `query` column shows its *last* statement, which took a `FOR UPDATE` lock, and then the application stopped sending anything. The root blocker is always the session that appears as a blocker but is not itself waiting. Note that `blocking_query` shows what the blocker last ran, not necessarily the statement that took the lock.

`pg_blocking_pids` takes a snapshot of the lock manager, so call it in diagnostic queries, not in a tight loop on a busy server.

### Seeing which locks a session holds

```sql title="Locks held or awaited on one table"
SELECT l.pid, l.mode, l.granted, a.state, left(a.query, 40) AS query
FROM pg_locks l
JOIN pg_stat_activity a USING (pid)
WHERE l.relation = 'orders'::regclass
ORDER BY l.granted DESC, l.pid;
```

This is how you confirm, during a migration, that the `ALTER TABLE` is the ungranted `AccessExclusiveLock` and dozens of `AccessShareLock` requests are queued behind it.

### Ending a blocker

- `SELECT pg_cancel_backend(pid);` cancels the session's *current statement*. It does nothing useful against an idle-in-transaction session, because nothing is running.
- `SELECT pg_terminate_backend(pid);` closes the connection; its transaction rolls back and all its locks are released.

Terminating is safe for data (rollback is atomic) but the application on the other end sees a broken connection, so confirm what the session is first.

### Logging and prevention

Turn on `log_lock_waits` so PostgreSQL logs any lock wait longer than `deadlock_timeout` (1 second by default), including which processes held the lock — invaluable after the fact. Set `lock_timeout` for migrations and batch jobs, `idle_in_transaction_session_timeout` for application roles, and alert when any session's `wait_event_type = 'Lock'` persists for more than a few seconds.

## How it works internally

The **lock manager** is a hash table in shared memory holding heavyweight locks: relations, transaction ids, advisory keys and other objects. Each lock records which modes are granted and a queue of waiters. A request that conflicts with granted modes or with earlier waiters sleeps; when locks are released, waiters are woken and granted in order where compatible. To keep the common case fast, weak table locks (`ACCESS SHARE`, `ROW SHARE`, `ROW EXCLUSIVE`) on uncontended tables are first recorded in a per-backend "fast-path" area and only moved to the shared table when a conflicting strong lock appears — `pg_locks` shows these with `fastpath = true`.

Row locks bypass the lock manager by living in tuple headers, as described above, with the transaction-id lock used for waiting. A short-lived `tuple` lock is taken while waiting so that multiple waiters for one row queue fairly. Predicate locks used by Serializable isolation are a separate mechanism (`SIReadLock` in `pg_locks`); they never block anyone and exist only to detect dangerous patterns ([[c7-serializable-ssi]]).

When any wait exceeds `deadlock_timeout`, the waiting process runs the deadlock detector over the waits-for graph — the subject of [[c7-deadlock-detection]].

## In real systems

- **Zero-downtime migrations** combine `lock_timeout` with retries, use `CREATE INDEX CONCURRENTLY`, add constraints as `NOT VALID` and then `VALIDATE CONSTRAINT` (which takes only `SHARE UPDATE EXCLUSIVE`), and avoid table rewrites during peak hours.
- **Inventory and balances** use `SELECT ... FOR UPDATE` or atomic relative updates (`UPDATE ... SET stock = stock - 1 WHERE id = 7 AND stock > 0`); the latter takes the row lock only for one statement and is often all you need.
- **Background workers** in Rails, Django, and Java stacks (for example libraries built on `SKIP LOCKED`) use a table as a queue to avoid running a separate broker.
- **Schedulers** running on several application instances elect a single runner with `pg_try_advisory_lock`.
- **Incident runbooks** start with the `pg_blocking_pids` query and a check for idle-in-transaction sessions.

## Trade-offs and alternatives

Pessimistic row locks guarantee that a read-modify-write sees current data, at the cost of making contenders wait and of risking deadlocks if rows are locked in different orders ([[c7-deadlocks]]). Optimistic locking with a version column never blocks, but every conflict costs a retry, which is wasteful when conflicts are frequent. Serializable isolation removes the need to think about which rows to lock, but turns conflicts into `40001` errors that every transaction must be prepared to retry. As a rule of thumb: low contention favours optimistic checks, high contention on a few hot rows favours `FOR UPDATE`, and complex invariants favour Serializable.

For queues, `SKIP LOCKED` is simple and transactional with your data, but heavy throughput produces churn and bloat; dedicated brokers scale further but lose transactional coupling. Advisory locks are cheap and need no schema, but are invisible to anyone who does not know the key convention, and session-level ones interact badly with pooling.

## Common mistakes

- **"MVCC means updates never block."** Two updates to the same row serialise. Readers are the ones that never block.
- **"FOR UPDATE locks the whole table."** It locks only the returned rows; the table gets a weak `ROW SHARE` lock.
- **Running DDL on a busy table without `lock_timeout`.** A queued `ACCESS EXCLUSIVE` request blocks every later query on the table.
- **`LOCK TABLE t;` without a mode,** which takes `ACCESS EXCLUSIVE` and blocks reads.
- **Assuming `FOR UPDATE` on a missing row prevents a concurrent insert.** It locks nothing; use a unique constraint.
- **Using `SKIP LOCKED` for reads that must be accurate,** such as counts or existence checks.
- **Session-level advisory locks through a transaction-mode pooler,** or without `unlock` in a `finally` path.
- **Cancelling an idle-in-transaction blocker with `pg_cancel_backend`.** There is no statement to cancel; terminate it, and fix the code that left it open.

## Interview perspective

**"If PostgreSQL has MVCC, why does it need locks?"** MVCC removes reader/writer blocking. Locks are still needed for writer/writer conflicts on the same row, for read-modify-write logic (`FOR UPDATE`), and to protect table structure from DDL.

**"Do SELECTs block UPDATEs?"** No; a plain `SELECT` takes `ACCESS SHARE`, which only conflicts with `ACCESS EXCLUSIVE`. Good candidates then mention the DDL lock-queue problem.

**"How would you build a job queue on PostgreSQL?"** `FOR UPDATE SKIP LOCKED LIMIT 1` with a partial index, then discuss holding the transaction open versus claim-and-mark with a sweeper, and the vacuum implications.

**"What lock does CREATE INDEX take?"** `SHARE`, blocking writes for the whole build; `CONCURRENTLY` takes `SHARE UPDATE EXCLUSIVE`, allows writes, takes longer, can leave an invalid index if it fails, and cannot run inside a transaction block.

**"Production is slow and many queries are waiting — what do you do?"** Query `pg_stat_activity` with `pg_blocking_pids`, follow the chain to the root blocker, check its state and age, decide whether to terminate it, and then fix the cause (timeouts, transaction scope).

## Practice

1. Using the conflict table, decide whether each pair blocks: (a) `SELECT` vs `VACUUM`; (b) `UPDATE` vs `CREATE INDEX`; (c) `UPDATE` vs `CREATE INDEX CONCURRENTLY`; (d) `SELECT` vs `TRUNCATE`; (e) two `ANALYZE` on the same table.
2. In two `psql` sessions, reproduce the lost update on a counter, then fix it three ways: a relative `UPDATE`, `SELECT ... FOR UPDATE`, and Repeatable Read with a retry.
3. Build the `jobs` table, insert 10 jobs, and run the claim query in three sessions without committing. Confirm each session gets a different job. Then remove `SKIP LOCKED` and observe what the second session does.
4. Write a query that lists every session that has been idle in transaction for more than 30 seconds and holds at least one granted lock.
5. Your scheduler uses `pg_try_advisory_lock(1)` through HikariCP and occasionally runs the job twice. Explain at least two ways that can happen and fix it.

```quiz
Q: A long report is reading `orders`. A migration runs `ALTER TABLE orders ADD COLUMN note text` without lock_timeout. What happens to new API `SELECT`s on `orders`?
- [ ] They run normally, because SELECT only conflicts with ACCESS EXCLUSIVE and nobody holds it yet
- [x] They wait, because they queue behind the migration's pending ACCESS EXCLUSIVE request
- [ ] They fail immediately with a lock error
- [ ] The migration cancels the report so the API is unaffected
> Lock requests queue in order. The new ACCESS SHARE requests are compatible with the report's lock but conflict with the migration's waiting ACCESS EXCLUSIVE request ahead of them, so they wait behind it. Nobody holding the lock yet does not matter. PostgreSQL never cancels other sessions to grant DDL; setting lock_timeout on the migration bounds the damage.
```

```quiz
Q: Two workers run `SELECT id FROM jobs WHERE status = 'pending' ORDER BY created_at FOR UPDATE SKIP LOCKED LIMIT 1` at the same moment. What happens?
- [ ] Both receive the same oldest job, and one fails when it updates it
- [ ] The second worker waits until the first commits
- [x] Each receives a different job and neither waits
- [ ] The second worker gets an error because the row is locked
> SKIP LOCKED passes over rows another transaction has locked, so the second worker skips the oldest job and locks the next one. Waiting is the default behaviour without SKIP LOCKED, and an immediate error is what NOWAIT does.
```

```quiz
Q: Why does a session blocked by another transaction's row lock appear in pg_locks as waiting for a ShareLock on a transactionid?
- [ ] Because row locks are converted to transaction locks once more than one row is locked
- [x] Because row locks are stored in the tuple's xmax, and the waiter waits on the lock every transaction holds on its own xid
- [ ] Because ShareLock is the lock mode taken by UPDATE
- [ ] Because pg_locks does not show row-level information at all
> PostgreSQL does not put row locks in the shared lock manager; it records the locker in the row's xmax. A waiter learns the locker's xid from there and requests a ShareLock on that xid, which is granted only when the locker's transaction ends. UPDATE takes ROW EXCLUSIVE on the table, not ShareLock. pg_locks may briefly show a tuple lock too, used to order waiters.
```

## Quick revision {#quick-revision}

- MVCC handles reader/writer; locks handle writer/writer, read-modify-write and DDL.
- All table and row locks are held until `COMMIT`/`ROLLBACK`; waiters queue in arrival order.
- Table modes: `ACCESS SHARE` (SELECT), `ROW SHARE` (FOR UPDATE), `ROW EXCLUSIVE` (DML), `SHARE UPDATE EXCLUSIVE` (VACUUM, CIC), `SHARE` (CREATE INDEX), `SHARE ROW EXCLUSIVE`, `EXCLUSIVE`, `ACCESS EXCLUSIVE` (DROP, TRUNCATE, most ALTER, VACUUM FULL).
- SELECT conflicts only with ACCESS EXCLUSIVE; DML modes do not conflict with each other; CREATE INDEX blocks writes; CONCURRENTLY does not.
- Queued ACCESS EXCLUSIVE blocks every later query → always `SET lock_timeout` for DDL.
- Row locks: `FOR UPDATE` > `FOR NO KEY UPDATE` (plain UPDATE) > `FOR SHARE` > `FOR KEY SHARE` (FK checks).
- Row locks live in tuple `xmax`; waiters wait on the holder's transactionid lock.
- `FOR UPDATE` locks only returned rows, in return order; use `OF table` in joins; it cannot lock rows that don't exist.
- RC: blocked locker re-reads latest version; RR: `40001` on concurrent update.
- `NOWAIT` → error `55P03` immediately (row locks only); `lock_timeout` bounds all waits.
- `SKIP LOCKED` → skip locked rows; job queues; never for accurate reads.
- Advisory locks: app-chosen keys; prefer `pg_advisory_xact_lock`; session locks survive rollback, are re-entrant, break with transaction pooling.
- Monitor: `pg_locks` (`granted = false`), `pg_stat_activity.wait_event_type = 'Lock'`, `pg_blocking_pids(pid)`; root blocker is often idle in transaction.
- `pg_cancel_backend` cancels a statement; `pg_terminate_backend` ends the session and releases locks.

## Key takeaways {#key-takeaways}

- Locks complement MVCC: they serialise conflicting writes and protect table structure, while ordinary reads stay lock-free at the row level.
- Every statement takes a table lock mode; most coexist, but `ACCESS EXCLUSIVE` DDL blocks everything, and a queued one blocks all later queries — use `lock_timeout`.
- `SELECT ... FOR UPDATE` makes a read-modify-write safe by locking the rows you read; keep the transaction short.
- `NOWAIT` turns waiting into an error and `SKIP LOCKED` turns it into skipping, the basis of reliable table-backed job queues.
- Advisory locks coordinate application-level work; transaction-level ones are the safe default.
- When things hang, `pg_blocking_pids` and `pg_stat_activity` lead you to the root blocker in one query.
