---
summary: Isolation levels decide how much concurrent transactions can see of each other's work. You will learn the four anomalies, exactly how PostgreSQL implements Read Committed, Repeatable Read and Serializable with snapshots and conflict detection, and how to write code that retries serialization failures safely.
difficulty: advanced
minutes: 75
objectives:
  - Define dirty reads, nonrepeatable reads, phantoms, lost updates and write skew, and reproduce each with a two-transaction timeline
  - Explain how Read Committed, Repeatable Read and Serializable behave in PostgreSQL 16, including when a snapshot is taken and what happens on a concurrent update
  - Choose an isolation level, a lock or an atomic statement for a given read-then-write problem
  - Implement a retry loop for SQLSTATE 40001 that retries the whole transaction safely
  - Compare PostgreSQL's isolation levels with the SQL standard's definitions
---

## Introduction

Two customers try to buy the last concert ticket at the same moment. Each request opens a transaction, reads `seats_left = 1`, decides the purchase is fine, and writes `seats_left = 0`. Both commit. Two tickets are sold for one seat. Every statement was correct and both transactions were atomic; the bug lives entirely in how the two transactions *overlapped*.

**Isolation** is the ACID property that controls overlap ([[c7-acid]]). Perfect isolation — every transaction behaves as if it ran alone — is possible but costs throughput, so databases offer **isolation levels**: settings that trade some protection for concurrency. Each level is defined by which **anomalies**, or visible effects of concurrency, it rules out.

PostgreSQL 16 offers three distinct levels: **Read Committed** (the default), **Repeatable Read** and **Serializable**. They are implemented quite differently from the textbook lock-based descriptions, and the differences have practical consequences: whether the ticket bug above can happen, whether your transaction might be aborted and need to be retried, and what error code you must handle. This lesson teaches the anomalies first, then each level, then how to retry.

The SQL in this lesson was not executed against a live server while writing; the behaviour and error messages are those documented for PostgreSQL 16. The Java retry program was compiled and run with JDK 21.

## Before you start

- [[c7-transactions]] — `BEGIN`, `COMMIT`, `ROLLBACK`, and how errors abort a transaction.
- [[c7-acid]] — especially the isolation section, which introduces snapshots and locks.
- [[c7-mvcc]] is helpful but not required: this lesson explains the parts of multi-version concurrency control it relies on.

## The intuition

Think of each transaction as reading from a photograph of the database. The question an isolation level answers is: **when is the photograph taken, and what happens if you try to change something that has changed since?**

- **Read Committed** takes a new photograph at the start of every statement. Each statement sees everything committed up to that moment.
- **Repeatable Read** takes one photograph at the first statement and uses it for the whole transaction. If you try to modify a row that someone else changed after your photograph, PostgreSQL refuses and aborts your transaction.
- **Serializable** uses the same single photograph, and additionally watches what every transaction *read*, aborting one of them if the combination could not have happened in any one-at-a-time order.

The "photograph" is a **snapshot**: a record of which transactions had committed at a moment. PostgreSQL keeps multiple versions of each row, stamped with the transaction that created them, and a snapshot decides which version each reader sees. Readers never block writers and writers never block readers. Two writers to the same row still conflict: the second waits for the first's row lock ([[c7-row-locks]]).

## Dirty, Nonrepeatable, Phantom & Serialization Anomalies {#c7-isolation-anomalies}

An **isolation anomaly** is a result that could not have happened if the transactions had run one after another, caused by their overlapping. The SQL standard defines its isolation levels by three of them; experience added more. Each is easiest to understand as a timeline of two transactions, T1 and T2, with time running downwards.

### Dirty read

A **dirty read** is reading data another transaction has written but not yet committed.

| Step | T1 | T2 |
|---|---|---|
| 1 | `BEGIN;` | |
| 2 | `UPDATE accounts SET balance = 0 WHERE id = 1;` | |
| 3 | | `SELECT balance FROM accounts WHERE id = 1;` — dirty read would return `0` |
| 4 | `ROLLBACK;` | |

If T2 saw `0`, it acted on a value that never officially existed. **PostgreSQL never allows dirty reads**, at any level. It accepts `READ UNCOMMITTED` as syntax but treats it as Read Committed, because MVCC makes uncommitted versions invisible at no extra cost.

### Nonrepeatable read

A **nonrepeatable read** happens when a transaction reads the same row twice and gets different values, because another transaction committed a change in between.

| Step | T1 | T2 |
|---|---|---|
| 1 | `BEGIN;` | |
| 2 | `SELECT balance FROM accounts WHERE id = 1;` → `500` | |
| 3 | | `UPDATE accounts SET balance = 300 WHERE id = 1; COMMIT;` |
| 4 | `SELECT balance FROM accounts WHERE id = 1;` → `300` | |

Within one transaction, T1 gets two answers to the same question. A report that totals balances in one query and lists them in a second can then disagree with itself.

### Phantom read

A **phantom read** is the same thing for a *set* of rows: re-running a query with a search condition returns rows that were not there before (or misses ones that were), because another transaction inserted or deleted matching rows and committed.

| Step | T1 | T2 |
|---|---|---|
| 1 | `SELECT count(*) FROM bookings WHERE room = 7 AND day = '2026-12-01';` → `0` | |
| 2 | | `INSERT INTO bookings (room, day) VALUES (7, '2026-12-01'); COMMIT;` |
| 3 | same query → `1` | |

The difference from a nonrepeatable read matters for locking databases: you can lock rows you read, but you cannot lock a row that does not exist yet. Snapshot-based databases avoid both in the same way, by keeping the old snapshot.

### Lost update

A **lost update** happens when two transactions read the same value, each computes a new value from it, and both write; the second write overwrites the first, and one change disappears.

| Step | T1 | T2 |
|---|---|---|
| 1 | `SELECT seats_left FROM events WHERE id = 9;` → `1` | |
| 2 | | `SELECT seats_left FROM events WHERE id = 9;` → `1` |
| 3 | app: 1 − 1 = 0; `UPDATE events SET seats_left = 0 WHERE id = 9;` | |
| 4 | | app: 1 − 1 = 0; `UPDATE ... SET seats_left = 0 ...` (waits for T1's row lock) |
| 5 | `COMMIT;` | |
| 6 | | update proceeds; `COMMIT;` — two tickets sold, `seats_left = 0` |

This is the ticket bug from the introduction. It requires the read and the write to be separate statements with application logic between them.

### Write skew and other serialization anomalies

**Write skew** is subtler: two transactions read an overlapping set of rows, then each updates a *different* row, and the combination breaks a rule that each transaction checked. The classic example: a hospital requires at least one doctor on call. Alice and Bob are both on call and both feel unwell.

| Step | T1 (Alice) | T2 (Bob) |
|---|---|---|
| 1 | `SELECT count(*) FROM doctors WHERE on_call;` → `2` | |
| 2 | | `SELECT count(*) FROM doctors WHERE on_call;` → `2` |
| 3 | `UPDATE doctors SET on_call = false WHERE name = 'alice';` | |
| 4 | | `UPDATE doctors SET on_call = false WHERE name = 'bob';` |
| 5 | `COMMIT;` | `COMMIT;` — nobody is on call |

No row was written by both, so row locks never conflict. In any serial order, the second transaction would have seen a count of `1` and refused. **Serialization anomaly** is the general term for any outcome of concurrent transactions that is inconsistent with every possible serial order; lost update and write skew are the two you will meet most.

### Which levels allow what

| Level in PostgreSQL 16 | Dirty read | Nonrepeatable read | Phantom | Lost update (read-then-write) | Write skew |
|---|---|---|---|---|---|
| Read Uncommitted (= Read Committed) | No | Possible | Possible | Possible | Possible |
| Read Committed (default) | No | Possible | Possible | Possible | Possible |
| Repeatable Read | No | No | No | No — aborted with 40001 | Possible |
| Serializable | No | No | No | No | No — aborted with 40001 |

> [!IMPORTANT] PostgreSQL is stricter than the standard
> The SQL standard says which anomalies each level must *prevent*, and allows implementations to prevent more. The standard permits phantoms at Repeatable Read; PostgreSQL's snapshot-based Repeatable Read does not show them. MySQL InnoDB's Repeatable Read behaves differently again, so never assume a level name means the same thing across databases.

## Read Committed {#c7-read-committed}

**Read Committed** is PostgreSQL's default isolation level: each statement sees only data committed before *that statement* began. It never sees uncommitted data, but two statements in the same transaction can see different committed data.

Mechanically, PostgreSQL takes a fresh snapshot at the start of every statement. A single statement therefore always sees a consistent picture — a `SELECT sum(balance)` is not confused by a transfer committing halfway through the scan — but nonrepeatable reads and phantoms between statements are allowed.

### What happens when two writers meet

The interesting behaviour is in `UPDATE`, `DELETE` and `SELECT ... FOR UPDATE`. Suppose T1 runs `UPDATE events SET seats_left = seats_left - 1 WHERE id = 9 AND seats_left > 0` while T2, which has already updated the same row, has not committed. T1 finds the row, sees it is locked by T2, and **waits**. When T2 finishes:

- If T2 rolled back, T1 proceeds with the original row version.
- If T2 committed, T1 does not use the version from its snapshot. It fetches the **newest committed version**, **re-evaluates the `WHERE` clause** on it, and if the row still matches, applies its update to that newest version. If it no longer matches (here, `seats_left` is now `0`), T1 skips the row and reports `UPDATE 0`.

This re-check is why a single atomic statement is safe under Read Committed:

```sql title="Oversell-proof at the default level"
UPDATE events
SET    seats_left = seats_left - 1
WHERE  id = 9 AND seats_left > 0
RETURNING seats_left;
-- One row returned: you got a seat. Zero rows: sold out.
```

Two concurrent buyers of the last seat: one gets a row back, the other waits, re-checks, finds `seats_left = 0`, and gets zero rows. No lost update, no extra error handling.

The lost-update timeline in the anomalies section is still possible at this level, because there the application computed `0` from an earlier `SELECT` and wrote a constant; the re-check finds the row still matching `WHERE id = 9` and overwrites it. The cure at Read Committed is either an atomic statement like the one above, or a row lock taken while reading:

```sql
BEGIN;
SELECT seats_left FROM events WHERE id = 9 FOR UPDATE;  -- second buyer waits here
-- application decides using a value no one else can change until COMMIT
UPDATE events SET seats_left = seats_left - 1 WHERE id = 9;
COMMIT;
```

The documentation notes that re-evaluating only the changed row can produce inconsistent results for complex statements whose `WHERE` depends on other rows; for those, use a higher level.

### When Read Committed is the right choice

Read Committed suits most web request handling: short transactions, writes expressed as atomic statements or protected by row locks, and constraints doing the heavy lifting. It never aborts a transaction for serialization reasons, so code needs no retry logic for that (deadlocks can still occur; see [[c7-deadlocks]]). Its weakness is multi-statement logic that reads, decides and writes without a lock.

## Repeatable Read / Snapshot Isolation {#c7-repeatable-read}

**Repeatable Read** in PostgreSQL gives the whole transaction a single snapshot: every statement sees the database as it was when the transaction's first statement started, plus the transaction's own changes. This model is called **snapshot isolation**. It rules out nonrepeatable reads and phantoms entirely, because nothing committed by others after the snapshot is ever visible.

The snapshot is taken at the **first query or data-modifying statement**, not at `BEGIN`. A transaction that runs `BEGIN ISOLATION LEVEL REPEATABLE READ;` and then waits a minute before its first `SELECT` sees data as of that `SELECT`.

### The first-updater-wins rule

A frozen snapshot raises a question: what if T1 wants to update a row that T2 changed and committed after T1's snapshot? Applying T1's update to a version it cannot see would be a lost update; ignoring T2's change would be worse. PostgreSQL refuses:

| Step | T1 (Repeatable Read) | T2 |
|---|---|---|
| 1 | `SELECT seats_left FROM events WHERE id = 9;` → `1` | |
| 2 | | `UPDATE events SET seats_left = 0 WHERE id = 9; COMMIT;` |
| 3 | `UPDATE events SET seats_left = seats_left - 1 WHERE id = 9;` | |

```output
ERROR:  could not serialize access due to concurrent update
```

The error has **SQLSTATE `40001`** (`serialization_failure`), and T1 is now aborted; the only useful next step is `ROLLBACK` and retrying the whole transaction from the start, which will take a new snapshot and see `seats_left = 0`. If T2 had still been running at step 3, T1 would wait for it; if T2 then rolled back, T1 would proceed normally. This is the **first-updater-wins** rule: of two transactions changing the same row, the one that commits first wins and the other gets `40001`. The same applies to `DELETE` and `SELECT ... FOR UPDATE / FOR SHARE`.

### What Repeatable Read does not prevent

Snapshot isolation only detects conflicts on the *same row*. The doctors example writes two different rows, so both transactions commit and write skew occurs. Another form is the read-only anomaly: a read-only transaction under Repeatable Read can, in rare interleavings, observe a state that no serial order would produce. Repeatable Read is therefore **not** serializable.

### When to use it

Repeatable Read is excellent for **consistent reads across several queries**: a report that runs ten queries and must add up, an export, `pg_dump` (which uses a snapshot for exactly this reason). For read-write transactions it prevents lost updates on the same row, at the price of `40001` errors that you must retry. Long Repeatable Read transactions hold their snapshot, which prevents `VACUUM` from removing dead row versions and bloats tables ([[c7-long-transactions]]).

## Serializable Snapshot Isolation {#c7-serializable-ssi}

**Serializable** is the strictest level: PostgreSQL guarantees that the result of concurrently running Serializable transactions equals the result of running them one at a time in some order. If it cannot guarantee that, it aborts one of them with `40001`. Since PostgreSQL 9.1 it is implemented with **Serializable Snapshot Isolation (SSI)**, which builds on snapshot isolation rather than on heavy locking.

### How SSI works

A Serializable transaction runs exactly like Repeatable Read — one snapshot, first-updater-wins — and in addition PostgreSQL records **what each transaction read**, using **predicate locks** (shown as `SIReadLock` in `pg_locks`). Despite the name, they never block anyone; they are bookkeeping. They are taken at tuple, page or whole-relation granularity, depending on how the data was read: an index scan can lock just the index range it examined, while a sequential scan has to record the entire table as read.

With that bookkeeping PostgreSQL detects **read-write dependencies** (also called rw-antidependencies): T1 read something that T2 later wrote, so in any serial order T1 must come before T2. Theory (Fekete et al., refined by Cahill) shows that every serialization anomaly under snapshot isolation contains a "dangerous structure": a transaction with an incoming and an outgoing rw-dependency among concurrent transactions. PostgreSQL watches for that pattern and aborts a transaction that is part of it.

Back to the doctors at Serializable:

| Step | T1 (Alice) | T2 (Bob) |
|---|---|---|
| 1 | `BEGIN ISOLATION LEVEL SERIALIZABLE;` | `BEGIN ISOLATION LEVEL SERIALIZABLE;` |
| 2 | count on-call → `2` (predicate lock on what it read) | count on-call → `2` |
| 3 | update alice's row (T2 read it: T2 → T1 dependency) | update bob's row (T1 read it: T1 → T2 dependency) |
| 4 | `COMMIT;` succeeds | `COMMIT;` fails |

```output
ERROR:  could not serialize access due to read/write dependencies among transactions
DETAIL:  Reason code: Canceled on identification as a pivot, during commit attempt.
HINT:  The transaction might succeed if retried.
```

The exact `DETAIL` reason varies with timing, and the failure can surface on an earlier statement rather than on `COMMIT`. When Bob's transaction is retried, it sees a count of `1` and the application refuses to take him off call. The invariant holds, with no explicit lock anywhere in the code.

### Costs and caveats

SSI's checking is conservative, so it produces **false positives**: transactions aborted even though their particular interleaving was harmless. Rates rise when queries scan whole tables (coarse predicate locks), when transactions are long, and when many transactions touch overlapping data. Practical guidance from the PostgreSQL documentation:

- Keep Serializable transactions short and declare read-only ones `READ ONLY`.
- Make sure queries can use indexes, so predicate locks stay fine-grained.
- Use `SERIALIZABLE READ ONLY DEFERRABLE` for long reports: the transaction may wait at the start until it can get a snapshot guaranteed free of anomalies, and then runs without any risk of serialization failure and without predicate-lock overhead.
- If `pg_locks` shows many relation-level `SIReadLock`s, raising `max_pred_locks_per_transaction` reduces lock promotion.

The guarantee covers only transactions that are all Serializable. A Read Committed transaction writing the same data is not tracked, and can still create anomalies that Serializable transactions observe. Set `default_transaction_isolation = 'serializable'` for the database if you rely on it. Serializable is also not available on hot-standby replicas, where the strongest level is Repeatable Read.

### Choosing between the levels and explicit locking

| Problem | Simplest correct tool |
|---|---|
| Decrement a counter or stock if available | Atomic `UPDATE ... WHERE ... RETURNING` at Read Committed |
| Read a row, decide in code, update that row | `SELECT ... FOR UPDATE` at Read Committed, or Repeatable Read + retry, or optimistic locking ([[c8-optimistic-locking]]) |
| Several queries must agree for a report | Repeatable Read, or `SERIALIZABLE READ ONLY DEFERRABLE` |
| Invariant across many rows (on-call count, no overlapping bookings) | Serializable + retry, or a constraint (exclusion constraint for overlaps), or locking a parent row |

Many teams run Read Committed by default and use Serializable for a handful of operations with complex invariants. Others run everything Serializable with a generic retry wrapper, which keeps correctness reasoning simple at the cost of handling more aborts.

Setting the level:

```sql
BEGIN ISOLATION LEVEL SERIALIZABLE;
-- or, as the first statement inside the transaction:
SET TRANSACTION ISOLATION LEVEL SERIALIZABLE;
-- or for every new transaction in the session:
SET default_transaction_isolation = 'serializable';
```

`SET TRANSACTION ISOLATION LEVEL` must come before the transaction's first query or data-modifying statement. In Spring it is `@Transactional(isolation = Isolation.SERIALIZABLE)`.

## Retrying Serialization Failures {#c7-retry-serialization}

A **serialization failure** is PostgreSQL aborting a Repeatable Read or Serializable transaction with SQLSTATE `40001` because letting it continue could break isolation. Retrying means rolling back and running the **entire transaction again from its first statement**, with a new snapshot. It is not an exceptional event to log and give up on; at these levels it is a normal part of the protocol, and the documentation is explicit that applications using them must be prepared to retry.

### What must be retried

The whole unit of work, including its reads. The transaction's decisions were based on data from a snapshot now known to be unsafe; re-sending only the failed `UPDATE` would reuse those stale decisions. In application terms, retry the *function* that opens the transaction, does the reads, makes decisions and writes.

Which errors to retry:

| SQLSTATE | Name | Retry? |
|---|---|---|
| `40001` | `serialization_failure` | Yes, whole transaction |
| `40P01` | `deadlock_detected` | Yes, whole transaction ([[c7-deadlocks]]) |
| `23505` | `unique_violation` | Usually no; it is a real conflict to report. Under Serializable, PostgreSQL reports `40001` instead when the duplicate arises from a concurrent transaction it can detect |
| `23514` | `check_violation` | No; the data is invalid |

### A retry loop in Java

This program shows the shape of a correct retry helper. The transactional work is simulated so the program runs without a database: it fails twice with `40001` and then succeeds; a second call fails with a non-retryable unique violation.

```java title="RetryDemo.java"
import java.sql.SQLException;
import java.util.concurrent.ThreadLocalRandom;

public class RetryDemo {
    @FunctionalInterface
    interface TxWork<T> { T run() throws SQLException; }

    static boolean isRetryable(SQLException e) {
        String state = e.getSQLState();
        // 40001 = serialization_failure, 40P01 = deadlock_detected
        return "40001".equals(state) || "40P01".equals(state);
    }

    static <T> T inTransactionWithRetry(TxWork<T> work, int maxAttempts)
            throws SQLException, InterruptedException {
        for (int attempt = 1; ; attempt++) {
            try {
                return work.run();
            } catch (SQLException e) {
                if (!isRetryable(e) || attempt == maxAttempts) throw e;
                long backoff = (long) (10 * Math.pow(2, attempt - 1));
                long jitter = ThreadLocalRandom.current().nextLong(backoff + 1);
                System.out.println("attempt " + attempt + " failed with " + e.getSQLState()
                        + ", retrying");
                Thread.sleep(backoff + jitter);
            }
        }
    }

    static int calls = 0;

    public static void main(String[] args) throws Exception {
        // Simulated transaction: fails twice with a serialization failure, then commits.
        String result = inTransactionWithRetry(() -> {
            calls++;
            if (calls <= 2) {
                throw new SQLException("could not serialize access", "40001");
            }
            return "committed on attempt " + calls;
        }, 5);
        System.out.println(result);

        try {
            inTransactionWithRetry(() -> {
                throw new SQLException("duplicate key value", "23505");
            }, 5);
        } catch (SQLException e) {
            System.out.println("not retried: " + e.getSQLState());
        }
    }
}
```

```output
attempt 1 failed with 40001, retrying
attempt 2 failed with 40001, retrying
committed on attempt 3
not retried: 23505
```

Walk through the design choices. `work` is a function, not a list of statements, so each attempt re-runs everything, reads included. In real code, `work.run()` would borrow a connection, call `setAutoCommit(false)`, set the isolation level, do its queries, `commit()`, and `rollback()` on failure. Retrying is decided by **SQLSTATE**, not by message text, which varies across versions and locales. Attempts are **capped**, so a pathological hot spot fails loudly instead of looping forever. The wait grows exponentially (10, 20, 40 ms...) with random **jitter**, so two transactions that collided do not retry in lockstep and collide again. The sleep happens *outside* any transaction; never wait while holding one open.

### Side effects and idempotency

A retried function runs more than once. Anything inside it that is not undone by rollback — sending an email, charging a card, publishing a message, incrementing an in-memory counter — happens again on every attempt. Keep such effects out of the retried function, perform them after the final commit, or make them idempotent with an idempotency key ([[c12-idempotency-keys]]). Note also that a failure *during* `COMMIT` leaves the client unsure only in one case: if the connection drops before the reply arrives, the transaction may or may not have committed; idempotent design covers that too.

### Retries with Spring

In Spring the retry must wrap the transaction, not run inside it: a `@Transactional` method that catches the exception internally is still in an aborted transaction. Put the retry on an outer bean (for example Spring Retry's `@Retryable` on a method that calls a `@Transactional` method on another bean, or a `TransactionTemplate` inside a loop). Spring translates `40001` into `CannotAcquireLockException` or a related `ConcurrencyFailureException` subclass, depending on version and configuration, so catching `ConcurrencyFailureException` or checking the root `SQLException`'s state is more robust than matching one class.

> [!TIP] Measure the retry rate
> Log every retry with its SQLSTATE and the operation name. A low steady rate is normal; a spike points at a hot row or a full-table scan producing coarse predicate locks.

## In real systems

- **Ticket and inventory systems** almost always use atomic conditional updates or `SELECT ... FOR UPDATE` at Read Committed for the hot path, because a popular event concentrates contention on one row and retries would multiply load ([[d10-ticket-booking]], [[c7-nowait-skip-locked]]).
- **Financial ledgers** often use Serializable for transfers and balance checks, with a generic retry wrapper, so multi-row invariants hold without hand-placed locks.
- **Reporting and exports** use Repeatable Read or `SERIALIZABLE READ ONLY DEFERRABLE` to get a self-consistent view; `pg_dump` takes a snapshot for the same reason.
- **ORMs** add optimistic locking with a version column, which detects lost updates at Read Committed by checking `WHERE version = ?` on update ([[c8-optimistic-locking]]).

## Trade-offs and alternatives

Higher isolation buys simpler correctness reasoning and costs aborted transactions, retry code and some bookkeeping overhead; lower isolation buys throughput and no serialization errors, and costs explicit locks, atomic statements and careful review of every read-then-write path. Explicit locks have their own costs: waiting, and deadlocks if rows are locked in different orders ([[c7-lock-ordering]]). Constraints — `UNIQUE`, exclusion constraints, foreign keys — are often the best tool of all, because they enforce the invariant regardless of isolation level. Long transactions hurt at every level by holding snapshots and locks.

## Common mistakes

- **Read-then-write at Read Committed with no lock.** The classic oversell. Fix with an atomic statement, `FOR UPDATE`, or a higher level plus retry.
- **Assuming Repeatable Read is serializable.** Write skew still happens. Use Serializable or a constraint for multi-row invariants.
- **Using Repeatable Read or Serializable without retry code.** Users see random errors under load. Every such transaction needs a retry wrapper.
- **Retrying only the failed statement.** The decisions were based on a stale snapshot. Retry the whole transaction.
- **Side effects inside the retried function.** Customers get two emails or two charges. Move effects after commit or make them idempotent.
- **Mixing levels and expecting Serializable guarantees.** Only all-Serializable workloads are protected.
- **Assuming level names mean the same thing in MySQL and PostgreSQL.** They do not; test or read the documentation for your database.

## Interview perspective

**"How do PostgreSQL's isolation levels differ?"** Read Committed: snapshot per statement, waits and re-checks the `WHERE` on concurrent updates. Repeatable Read: one snapshot per transaction, `40001` if you update a row changed after your snapshot. Serializable: Repeatable Read plus SSI, aborting dangerous read-write dependency patterns. No dirty reads anywhere.

**"How would you prevent double booking?"** Lead with the simplest correct option: an atomic `UPDATE ... WHERE seats_left > 0 RETURNING`, or a unique or exclusion constraint for seat-level booking. Then discuss `FOR UPDATE`, and Serializable with retries for complex invariants. Proposing "use Serializable" without a retry story is a known weak answer.

**"Explain write skew."** Use the on-call example, show why row locks do not catch it, and give fixes: Serializable, materialising the conflict (lock a parent row), or a constraint.

**Follow-up: "Is PostgreSQL's Repeatable Read the same as the standard's?"** It is stricter (no phantoms) but still not serializable. Strong candidates mention SQLSTATE `40001`, whole-transaction retries with backoff and jitter, and idempotent side effects.

## Practice

1. In two `psql` sessions, reproduce the nonrepeatable read at Read Committed, then repeat at Repeatable Read and note the difference.
2. Reproduce the doctors write skew at Repeatable Read (both commit), then at Serializable (one fails). Write down which statement failed and with what SQLSTATE.
3. Rewrite this Read Committed code so it cannot oversell, in two different ways: `SELECT stock FROM items WHERE id = 1;` then, in Java, `if (stock >= qty) UPDATE items SET stock = <stock - qty> WHERE id = 1;`.
4. Extend `RetryDemo` so the simulated work also "sends an email". Show the email being sent three times, then restructure the code so it is sent once, after success.
5. A nightly report runs 20 queries over an hour and occasionally shows totals that do not match. Choose an isolation mode and explain its effect on `VACUUM`.

```quiz
Q: Under Read Committed, two transactions run UPDATE events SET seats_left = seats_left - 1 WHERE id = 9 AND seats_left > 0 at the same time, with seats_left = 1. What happens?
- [ ] Both succeed and seats_left becomes -1
- [ ] Both succeed and seats_left becomes 0, a lost update
- [x] One updates the row; the other waits, re-checks the WHERE on the new version, and updates 0 rows
- [ ] The second fails with SQLSTATE 40001
> At Read Committed the second updater waits for the first's row lock, then re-evaluates the WHERE clause against the newly committed version. seats_left is 0, so the condition fails and nothing is updated. 40001 is raised for this situation only at Repeatable Read and Serializable.
```

```quiz
Q: Why does PostgreSQL's Repeatable Read allow write skew?
- [ ] Because it takes a new snapshot for every statement
- [ ] Because it allows dirty reads
- [x] Because it only detects conflicts when two transactions write the same row, and write skew writes different rows
- [ ] Because it does not take row locks on UPDATE
> Snapshot isolation stops a transaction from updating a row changed after its snapshot (first-updater-wins). In write skew each transaction updates a different row, so no such conflict exists. Serializable adds tracking of reads to catch it. Repeatable Read uses one snapshot per transaction, so the first option describes Read Committed.
```

```quiz
Q: A Serializable transaction fails with SQLSTATE 40001 on its final UPDATE. What should the application do?
- [ ] Re-send the failed UPDATE in the same transaction
- [ ] Re-send the UPDATE in a new transaction, reusing the values computed earlier
- [x] Roll back and re-run the entire transaction, including its reads, after a short randomised backoff
- [ ] Switch to Read Committed for this request and continue
> The transaction is aborted, and its earlier reads came from a snapshot PostgreSQL has judged unsafe, so values computed from them may be wrong. Only a full re-run with a new snapshot is correct. Falling back to a weaker level would reintroduce the anomaly Serializable was preventing.
```

```quiz
Q: Which anomaly can never occur in PostgreSQL, at any isolation level?
- [x] Dirty read
- [ ] Nonrepeatable read
- [ ] Phantom read
- [ ] Lost update
> MVCC makes versions written by uncommitted transactions invisible to everyone else, and READ UNCOMMITTED is treated as Read Committed. Nonrepeatable reads, phantoms and lost updates are all possible at the default Read Committed level.
```

## Quick revision {#quick-revision}

- Anomalies: dirty read (uncommitted data), nonrepeatable read (row changes between reads), phantom (row set changes), lost update (read-compute-write overwrites), write skew (each writes a different row, invariant broken). Serialization anomaly = no serial order explains the result.
- PostgreSQL 16 levels: Read Committed (default), Repeatable Read, Serializable. `READ UNCOMMITTED` = Read Committed. No dirty reads ever.
- Read Committed: new snapshot per statement. Concurrent `UPDATE`/`DELETE`/`FOR UPDATE` waits, then re-evaluates `WHERE` on newest version. Atomic `UPDATE ... WHERE stock > 0` is safe; read-then-write in app code is not without `FOR UPDATE`.
- Repeatable Read: one snapshot from the first statement (not `BEGIN`). Updating a row changed after the snapshot → `ERROR: could not serialize access due to concurrent update`, 40001. No phantoms in PostgreSQL. Write skew still possible.
- Serializable: SSI = snapshot isolation + predicate locks (`SIReadLock`, non-blocking) + detection of dangerous rw-dependency structures → 40001. False positives possible; use indexes, short transactions, `READ ONLY`, `READ ONLY DEFERRABLE` for reports. Only protects all-Serializable workloads; not on hot standbys.
- Set with `BEGIN ISOLATION LEVEL ...`, `SET TRANSACTION ...` (before first query), `default_transaction_isolation`, or `@Transactional(isolation = ...)`.
- Retry 40001 and 40P01: whole transaction, capped attempts, exponential backoff with jitter, sleep outside the transaction, side effects after commit or idempotent. Match on SQLSTATE, not message.
- Spring: retry outside `@Transactional`.

## Key takeaways {#key-takeaways}

- An isolation level is defined by which anomalies it rules out; PostgreSQL's default, Read Committed, rules out only dirty reads.
- Read Committed is safe for atomic single-statement updates and for read-then-write protected by `FOR UPDATE`, and unsafe for unprotected read-then-write.
- Repeatable Read gives one consistent snapshot and stops same-row lost updates by aborting, but still allows write skew.
- Serializable gives true serializability through SSI, at the price of occasional `40001` aborts, including false positives.
- Any code running at Repeatable Read or Serializable must retry the whole transaction on `40001`, with backoff and idempotent side effects.
- Often the best fix is not a level at all: an atomic statement or a constraint enforces the rule regardless of isolation.
