---
summary: Understand how two or more PostgreSQL transactions can end up waiting on each other forever, how the server detects the cycle and aborts one of them, and how consistent lock ordering and correct retries keep deadlocks rare and harmless.
difficulty: advanced
minutes: 55
objectives:
  - Explain what a database deadlock is and draw the waits-for cycle behind one
  - Read a PostgreSQL "deadlock detected" error and identify the conflicting statements
  - Explain how deadlock_timeout and the detector choose and abort a victim, and what the application must do next
  - Prevent deadlocks by acquiring row and table locks in a consistent order
  - Implement a correct retry for SQLSTATE 40P01 in application code
---

## Introduction

Two customers transfer money at the same moment: Alice sends £10 to Bob, and Bob sends £5 to Alice. Each transfer is a transaction that updates two account rows. Alice's transaction locks her row and then asks for Bob's; Bob's transaction has already locked his row and now asks for Alice's. Each waits for a lock the other holds, and neither will ever release it, because releasing only happens at commit. That is a **deadlock**.

Deadlocks are not bugs in PostgreSQL; they are a natural result of transactions taking locks one at a time in different orders. PostgreSQL cannot prevent them, but it does detect them: after a short wait it searches for a cycle of waiting transactions and, if it finds one, aborts one transaction so the others can continue. The aborted transaction receives an error with SQLSTATE `40P01`.

So two skills matter. Operationally, an application must treat `40P01` as a normal, retryable outcome. Design-wise, you can make deadlocks rare by always acquiring locks in the same order. This lesson teaches both, building on the row and table locks from [[c7-locks]].

## Before you start

- [[c7-locks]] — you need to know that `UPDATE`, `DELETE` and `SELECT ... FOR UPDATE` lock rows until commit, and how table lock modes conflict.
- [[c7-transactions]] — what happens to a transaction after an error, and what `ROLLBACK` does.
- [[c3-deadlocks]] — optional: the same idea in Java threads, including the four Coffman conditions. This lesson focuses on what is specific to databases.

Behaviour described is PostgreSQL 13+ unless a version is named. SQL transcripts are illustrative; process and transaction ids will differ.

## The intuition

Two cars meet on a single-lane bridge from opposite ends, each already halfway on. Neither can go forward until the other backs up, and neither will back up on its own. Someone has to notice and order one car to reverse. That is exactly PostgreSQL's approach: it lets the jam form, notices it after a moment, and makes one transaction "reverse" — roll back — so the other can cross. The reversed car then drives onto the bridge again and usually gets across, because the other car has gone.

The analogy holds in one more way: if everyone agreed to cross in a fixed order (say, northbound first), the jam could never form. That is lock ordering.

## What a deadlock is

A deadlock needs a **cycle of waits**: transaction T1 waits for a lock held by T2, T2 waits for a lock held by T3, ..., and the last waits for a lock held by T1. Most real database deadlocks have two participants, but three or more are possible.

Picture it as a **waits-for graph**: one node per transaction, an arrow from T1 to T2 when T1 is waiting for something T2 holds. Lock waits that form a chain (T3 → T2 → T1) are ordinary blocking — they resolve when T1 commits. Only a *cycle* is a deadlock, because no transaction in it can ever finish.

```mermaid title="Blocking chain versus deadlock cycle"
flowchart LR
  subgraph chain ["Blocking chain: resolves when T1 commits"]
    C3["T3"] --> C2["T2"] --> C1["T1 (running)"]
  end
  subgraph cycle ["Deadlock: nobody can finish"]
    D1["T1 holds row 1"] -->|"waits for row 2"| D2["T2 holds row 2"]
    D2 -->|"waits for row 1"| D1
  end
```

### The classic two-row deadlock

```sql title="Two transfers in opposite directions"
-- Session 1 (Alice -> Bob)                      -- Session 2 (Bob -> Alice)
BEGIN;                                           BEGIN;
UPDATE accounts SET balance = balance - 10
 WHERE id = 1;          -- locks row 1
                                                 UPDATE accounts SET balance = balance - 5
                                                  WHERE id = 2;     -- locks row 2
UPDATE accounts SET balance = balance + 10
 WHERE id = 2;          -- waits for Session 2
                                                 UPDATE accounts SET balance = balance + 5
                                                  WHERE id = 1;     -- waits for Session 1: cycle
-- about 1 second later, one session receives:
-- ERROR:  deadlock detected
```

Timing matters: if Session 1 had run both updates before Session 2 started, Session 2 would simply have waited and then proceeded. Deadlocks appear only under a particular interleaving, which is why they show up under load and are hard to reproduce in tests.

### Deadlocks without explicit row locking

Opposite-order updates are the textbook case, but production deadlocks often come from less obvious sources:

- **Multi-row statements.** `UPDATE accounts SET ... WHERE id IN (1, 2)` locks rows in whatever order the plan visits them. Two such statements with overlapping sets can deadlock with each other, even though each is a single statement.
- **Foreign keys.** Inserting a child row takes `FOR KEY SHARE` on the parent row. A transaction that inserts an `order_items` row (share lock on order 5) and then updates order 5 needs to upgrade to an exclusive lock; two transactions doing that concurrently on the same order deadlock, because each holds a share lock the other's upgrade conflicts with.
- **Lock upgrades on tables.** Two transactions each `SELECT` from a table (holding `ACCESS SHARE`), then both try `ALTER TABLE` or `LOCK TABLE ... IN ACCESS EXCLUSIVE MODE` on it. Each waits for the other's `ACCESS SHARE`.
- **Advisory locks** taken in different orders by different code paths deadlock exactly like rows.
- **Triggers** that update other tables add hidden lock acquisitions in an order the caller may not expect.

## Deadlock Detection & Victim Abort {#c7-deadlock-detection}

**Deadlock detection** is PostgreSQL's mechanism for breaking a cycle of waiting transactions: when a transaction has waited for a lock longer than `deadlock_timeout`, it checks whether its wait is part of a cycle, and if so one transaction — the **victim** — is aborted with SQLSTATE `40P01` so the rest can proceed. Detection rather than prevention means PostgreSQL lets transactions lock freely and pays the cost only when a wait is suspiciously long.

### When the check runs

Checking for cycles means walking the whole waits-for graph while holding locks on the lock manager, which is too expensive to do on every wait. Most lock waits are short and end normally. So a backend that starts waiting first sleeps for **`deadlock_timeout`** (default `1s`). If the lock is granted within that time, no check ever happens. If not, the waiting backend runs the detector once. If no cycle is found, it goes back to waiting — possibly forever, unless `lock_timeout` or `statement_timeout` is set.

That gives the setting its trade-off. A lower `deadlock_timeout` reports deadlocks sooner but runs the (wasted) check on more ordinary waits; a higher one makes each real deadlock hold its locks longer. The default of one second suits most systems. The docs suggest it should be at least your typical transaction time, so ordinary waits finish before the check. It also controls when `log_lock_waits` logs a long wait.

### Who becomes the victim

The detector runs in the backend whose timer fired, and if that backend finds its own wait closes a cycle, it is normally that backend's transaction that is aborted. Usually that is the transaction that started waiting first, since its timer expires first. There is no cost-based choice — PostgreSQL does not pick the "cheapest" transaction to roll back — and the documentation says explicitly that which transaction is aborted is difficult to predict and should not be relied on. The detector can also sometimes break a cycle by reordering a wait queue (for "soft" edges where a waiter is only blocked because it queued behind another waiter) without aborting anyone.

For application design the rule is: **any participant may be the victim**, so every transaction that can deadlock needs retry handling.

### Reading the error

```text title="Server message received by the victim"
ERROR:  deadlock detected
DETAIL:  Process 41877 waits for ShareLock on transaction 9123; blocked by process 41902.
Process 41902 waits for ShareLock on transaction 9122; blocked by process 41877.
HINT:  See server log for query details.
CONTEXT:  while updating tuple (0,7) in relation "accounts"
```

Decode it with what you know from [[c7-row-locks]]: "waits for ShareLock on transaction 9123" means "waits for a row lock held by transaction 9123" — row-lock waits are implemented as waits on the holder's transaction id. The `DETAIL` lists the cycle: 41877 waits for 41902 and 41902 waits for 41877. `CONTEXT` shows the row the victim was trying to update. The server log has the same message plus the full query text of every process in the cycle (the client only sees its own); that log entry is what you need to find the two code paths involved. Table-level deadlocks show modes such as `AccessExclusiveLock on relation 16384 of database 5`.

### What happens to the victim

The victim's current statement fails, and its transaction enters the **aborted** state: every later statement fails with `current transaction is aborted, commands ignored until end of transaction block` until the client sends `ROLLBACK`. All its locks are released at that point (in fact as soon as the error is raised the transaction is effectively dead). The survivor's waiting statement is granted its lock and continues normally; it never learns there was a deadlock.

The victim must **retry the entire transaction from the start**, not just the failed statement. Everything it did before the error was rolled back, and any values it read may now be stale.

### A correct retry in Java

JDBC drivers expose the SQLSTATE through `SQLException.getSQLState()`. Check the code, not the message text, which can be localised. Retry only a bounded number of times, with backoff and jitter so the two transactions do not collide again in lockstep. The same handler typically covers `40001` (serialization failure, [[c7-retry-serialization]]):

```java title="RetryDemo.java"
import java.sql.SQLException;
import java.util.concurrent.ThreadLocalRandom;

public class RetryDemo {
    @FunctionalInterface
    interface TxWork<T> { T run() throws SQLException; }

    static boolean isRetryable(SQLException e) {
        String state = e.getSQLState();
        // 40P01 = deadlock_detected, 40001 = serialization_failure
        return "40P01".equals(state) || "40001".equals(state);
    }

    static <T> T withRetry(int maxAttempts, TxWork<T> work) throws SQLException, InterruptedException {
        for (int attempt = 1; ; attempt++) {
            try {
                return work.run();
            } catch (SQLException e) {
                if (!isRetryable(e) || attempt == maxAttempts) throw e;
                long backoffMs = (long) (10 * Math.pow(2, attempt - 1));
                long jitter = ThreadLocalRandom.current().nextLong(backoffMs + 1);
                System.out.println("attempt " + attempt + " failed with " + e.getSQLState() + ", retrying");
                Thread.sleep(backoffMs + jitter);
            }
        }
    }

    static int calls = 0;

    public static void main(String[] args) throws Exception {
        String result = withRetry(5, () -> {
            calls++;
            if (calls <= 2) throw new SQLException("deadlock detected", "40P01");
            return "transfer committed on call " + calls;
        });
        System.out.println(result);
    }
}
```

```output
attempt 1 failed with 40P01, retrying
attempt 2 failed with 40P01, retrying
transfer committed on call 3
```

Here the lambda fakes two deadlocks so the program runs without a database. In real code `work` would open a transaction, run every statement, and commit — the whole unit is retried. Two details are easy to get wrong:

- **Retry outside the transaction boundary.** In Spring, a retry around a method that is itself `@Transactional` works only if the retry interceptor wraps the transaction interceptor (retry calls a fresh transaction each time). Retrying *inside* a transaction is useless because the transaction is already aborted. Spring translates `40P01` into a subclass of `PessimisticLockingFailureException` (the exact subclass varies by Spring version), so match on that type or on the SQLSTATE of the root cause rather than on message text.
- **Side effects must be safe to repeat.** If the transaction sends an email or calls a payment API before failing, the retry repeats it. Do external effects after commit, or make them idempotent ([[c11-transactional-outbox]] is one pattern).

### Monitoring

`pg_stat_database.deadlocks` counts deadlocks per database since the statistics were last reset. A steady trickle under heavy load with working retries is often acceptable; a rising rate means a code path is acquiring locks in conflicting orders, and the server log entries name the queries.

## Consistent Lock Ordering {#c7-lock-ordering}

**Consistent lock ordering** is the rule that every transaction acquires the locks it needs in the same global order — for example, account rows in ascending `id`, or `orders` before `order_items`. If everyone climbs the same ladder in the same direction, no transaction can hold a "later" lock while waiting for an "earlier" one held by someone else, so a cycle cannot form. It is the main way to prevent deadlocks rather than just recover from them.

### Why ordering removes cycles

Number every lockable thing. If each transaction only ever requests a lock with a higher number than every lock it already holds, then along any chain of waits the numbers strictly increase: T1 holds lock 3 and waits for 7, held by T2, who can only be waiting for something above 7, and so on. A cycle would have to return to a number lower than where it started, which is impossible. Of the four Coffman conditions for deadlock (see [[c3-coffman-conditions]]), ordering breaks *circular wait*.

### Ordering rows: lock up front, sorted

For the transfer example, lock both accounts in ascending id before changing either:

```sql title="Transfer that cannot deadlock with other transfers"
BEGIN;
SELECT id, balance
FROM accounts
WHERE id IN (2, 1)
ORDER BY id
FOR UPDATE;            -- locks row 1, then row 2, whichever direction the transfer goes
UPDATE accounts SET balance = balance - 5 WHERE id = 2;
UPDATE accounts SET balance = balance + 5 WHERE id = 1;
COMMIT;
```

The `ORDER BY` is what makes this work. In PostgreSQL, rows are locked as they are emitted, and the locking step sits on top of the sort in the plan, so they are locked in sorted order. Without the `ORDER BY`, `WHERE id IN (2, 1)` may visit the rows in any order the plan finds convenient. Two transfers in opposite directions now both try to lock row 1 first; one gets it, the other waits *before holding anything*, and there is no cycle — just a short wait.

The same idea in application code: sort the ids before issuing per-row updates.

```java title="Sort keys before locking"
long first  = Math.min(fromId, toId);
long second = Math.max(fromId, toId);
lockAccount(first);    // SELECT ... WHERE id = ? FOR UPDATE
lockAccount(second);
debit(fromId, amount);
credit(toId, amount);
```

### Ordering bulk updates

A single `UPDATE ... WHERE id IN (...)` or `UPDATE ... FROM` over many rows locks rows in plan order, which is not guaranteed to be consistent across statements. When batch jobs that touch overlapping rows deadlock, lock in a sorted CTE first:

```sql title="Batch update with deterministic lock order"
WITH locked AS (
  SELECT id
  FROM inventory
  WHERE sku = ANY($1)
  ORDER BY id
  FOR UPDATE
)
UPDATE inventory i
SET reserved = i.reserved + 1
FROM locked
WHERE i.id = locked.id;
```

Keeping batches smaller also helps: fewer rows locked per transaction means less overlap and shorter waits.

### Ordering across tables

Define an order between tables, too, usually following the domain's ownership: parent before child (`orders` then `order_items`), aggregate root before its parts. If one code path updates `orders` then `payments` and another updates `payments` then `orders`, they can deadlock even though no single row is locked in two orders.

For the foreign-key upgrade deadlock above, lock the parent explicitly and exclusively *first*: `SELECT ... FROM orders WHERE id = 5 FOR UPDATE` (or `FOR NO KEY UPDATE`) before inserting items, so the transaction never holds a share lock that it later needs to upgrade.

### Coarser locks as an ordering tool

When the set of rows is not known up front, or ordering is hard to enforce across many code paths, serialise at a coarser level: take one lock that represents the whole group before touching any of its rows. Locking the parent row works (lock the `orders` row before touching any of its items), as does a transaction-level advisory lock on a key such as the account or tenant id ([[c7-advisory-locks]]). This trades concurrency within the group for simplicity.

### Reducing the window

Ordering removes cycles between code paths that follow it; the remaining habits reduce how often any waits happen at all:

- Keep transactions short and do no network calls inside them.
- Prefer one atomic statement (`UPDATE ... SET x = x - 1 WHERE ... AND x > 0`) to read-then-write.
- Set `lock_timeout` on jobs and migrations so a stuck wait fails rather than piling up.

None of these replaces retry handling. Third-party code, triggers and future changes can always introduce a new order, so ordering makes deadlocks rare and retries make the remaining ones harmless.

## How it works internally

Each backend waiting on a heavyweight lock sets a timer for `deadlock_timeout`. When it fires, the backend acquires all partitions of the lock manager's shared hash table (briefly stalling other lock activity, which is why the check is not run eagerly) and does a depth-first search from its own wait through the waits-for graph. Edges come from both granted conflicting locks ("hard" edges) and conflicting requests queued ahead of it ("soft" edges). If a cycle includes only soft edges somewhere, the detector may resolve it by rearranging the wait queue. Otherwise it reports the deadlock and the checking backend's transaction errors out.

Because row locks are waits on transaction ids, a row deadlock appears in the graph as transactions waiting on each other's xid locks — the "ShareLock on transaction" wording in the error. Waits outside the lock manager are invisible to the detector: if your application holds a database lock in connection A while a thread waits for connection B, and B is waiting for A's lock, PostgreSQL sees only an ordinary wait. Those cross-connection application deadlocks need `lock_timeout` or application-side timeouts. Likewise, deadlocks involving LWLocks are bugs, not something the detector handles.

## In real systems

- **Payment and ledger services** lock accounts in sorted id order and retry `40P01`/`40001` transparently in a transaction wrapper.
- **Batch importers** that upsert overlapping keys in parallel are a frequent deadlock source; sorting each batch by key before `INSERT ... ON CONFLICT` fixes most of them, because conflicting inserts on a unique index wait on each other just like row updates.
- **Teams alert** on `pg_stat_database.deadlocks` growth and grep server logs for `deadlock detected` to find the two queries, then add ordering to whichever path is out of line.
- **ORMs** can hide ordering: Hibernate flushes updates in an order it chooses (it can be configured to order updates by entity and id, `hibernate.order_updates=true`), so two transactions modifying the same entities in different program orders may or may not deadlock depending on flush behaviour.

## Trade-offs and alternatives

Detection-and-retry costs nothing until a deadlock happens, then costs the victim's work plus the retry; it is the only option that handles every case. Lock ordering prevents the common cases at no runtime cost but needs discipline across every code path and is hard to enforce when rows are discovered during the transaction. Coarse locks (parent row, advisory key) are simple and robust but reduce concurrency. Optimistic concurrency avoids holding locks across reads, so read-modify-write logic cannot deadlock at all — though the final `UPDATE`s still take row locks — and turns conflicts into version-check retries instead. Lowering `deadlock_timeout` does not prevent deadlocks; it only detects them sooner.

## Common mistakes

- **No retry for `40P01`.** The victim's error reaches the user as a 500. Any transaction that takes more than one lock needs a bounded retry.
- **Retrying only the failed statement.** The whole transaction was rolled back; rerun all of it from `BEGIN`.
- **Continuing after the error without `ROLLBACK`.** Every statement fails with "current transaction is aborted" until the client rolls back.
- **Matching on the message text** ("deadlock detected") instead of SQLSTATE `40P01`; messages can be translated.
- **Assuming PostgreSQL aborts the cheapest or newest transaction.** Which one is aborted is not specified; plan for either.
- **Bulk `UPDATE ... WHERE id IN (...)` from concurrent jobs** without a sorted `FOR UPDATE` step.
- **Thinking deadlocks only come from DDL or explicit locks.** Plain `UPDATE`s, foreign-key checks and unique-index inserts are the usual culprits.
- **Raising `deadlock_timeout` to "make deadlocks go away".** It only makes each one last longer before being broken.

## Interview perspective

**"What is a deadlock and how does PostgreSQL handle it?"** A cycle in the waits-for graph. A waiter that has waited `deadlock_timeout` (1 s) runs the detector; if it finds a cycle, a transaction is aborted with `40P01`, its locks are released, and the others continue. Strong answers add that the victim choice is not cost-based or predictable.

**"How do you prevent them?"** Acquire locks in a consistent global order — sort ids, `ORDER BY ... FOR UPDATE` before modifying, parent before child — keep transactions short, and still retry.

**"How would you investigate a deadlock in production?"** Read the server log entry, which shows both processes' queries and the rows or relations; map them to code paths; find where the order differs. Check `pg_stat_database.deadlocks` for frequency.

**Follow-ups:** why the detector does not run immediately (cost of scanning the graph); how a foreign-key insert followed by a parent update can deadlock; how a database deadlock differs from a Java thread deadlock (the JVM does not break thread deadlocks; PostgreSQL does — [[c3-deadlocks]]).

## Practice

1. In two `psql` sessions, reproduce the two-row transfer deadlock. Note which session is aborted and how long it took. Repeat with `SET deadlock_timeout = '200ms'` in both sessions.
2. Rewrite the transfer so that it cannot deadlock with another transfer, and verify it by repeating exercise 1.
3. Explain, with a waits-for diagram, how two transactions that each insert an `order_items` row for order 5 and then `UPDATE orders SET total = ... WHERE id = 5` can deadlock. Fix it.
4. Wrap a transfer in the `withRetry` helper using real JDBC: open a connection, set auto-commit off, run the statements, commit, and roll back on any exception before retrying.
5. A nightly job running 8 parallel workers produces 30 deadlocks per run on `UPDATE products SET ... FROM staging WHERE products.id = staging.id`. Propose two independent fixes.

```quiz
Q: Two transactions are deadlocked. What does PostgreSQL do?
- [ ] Waits until one of them hits statement_timeout
- [ ] Rolls back both transactions to be safe
- [x] After deadlock_timeout, a waiting backend detects the cycle and one transaction is aborted with SQLSTATE 40P01
- [ ] Aborts the transaction that has done the least work
> PostgreSQL runs its deadlock detector once a wait exceeds deadlock_timeout (1 second by default) and aborts one transaction in the cycle, which releases its locks so the others proceed. It does not need a statement_timeout, it aborts only one transaction, and the choice is not cost-based — the docs say not to rely on which one is chosen.
```

```quiz
Q: After a transaction receives "deadlock detected", what should the application do?
- [ ] Re-run only the statement that failed, then commit
- [ ] Continue with the remaining statements; the failed one was skipped
- [x] Roll back and re-run the whole transaction, with a bounded number of attempts
- [ ] Increase deadlock_timeout and reconnect
> The whole transaction was aborted, so earlier statements' effects are gone and every further statement fails until ROLLBACK. Re-running only the failed statement would commit half a transfer. A bounded retry with backoff handles the deadlock; changing deadlock_timeout does not prevent the next one.
```

```quiz
Q: Why does `SELECT ... WHERE id IN (1, 2) ORDER BY id FOR UPDATE` prevent deadlocks between transfers in opposite directions?
- [ ] ORDER BY makes PostgreSQL lock the whole table, so transfers run one at a time
- [x] Every transfer locks the lower id first, so a transaction can never hold the higher row while waiting for the lower one
- [ ] FOR UPDATE with ORDER BY uses NOWAIT automatically
- [ ] It makes the deadlock detector run immediately instead of after deadlock_timeout
> Rows are locked in the order they are returned, which ORDER BY fixes. With a single global order, the second transfer waits for row 1 before it holds anything, so no cycle can form — only a short wait. It locks just the two rows, not the table, and it changes neither NOWAIT behaviour nor detector timing.
```

## Quick revision {#quick-revision}

- Deadlock = cycle in the waits-for graph; a chain without a cycle is just blocking.
- Classic cause: two transactions lock the same rows in opposite orders. Others: multi-row `UPDATE` in plan order, FK share lock then parent update, table lock upgrades, advisory locks, triggers.
- Detector runs only after a wait exceeds `deadlock_timeout` (default 1 s), in the waiting backend.
- Victim is usually the backend that ran the check; not cost-based, not predictable — any participant may be aborted.
- Error `40P01` "deadlock detected"; DETAIL "waits for ShareLock on transaction N" = waiting on a row lock held by xid N. Server log has all queries.
- Victim's transaction is aborted: `ROLLBACK`, then retry the whole transaction with bounded attempts, backoff and jitter. Match SQLSTATE, not message text.
- Retry outside `@Transactional`; keep side effects after commit or idempotent.
- Prevention: consistent global lock order — sort ids, `ORDER BY ... FOR UPDATE` before updates, sorted CTE for bulk updates, parent before child.
- Lock the parent exclusively first to avoid share-to-exclusive upgrade deadlocks.
- Coarse locks (parent row, advisory key) trade concurrency for simplicity.
- Short transactions and atomic statements reduce waits; `lock_timeout` covers waits the detector cannot see.
- Monitor `pg_stat_database.deadlocks` and log entries.

## Key takeaways {#key-takeaways}

- A deadlock is a cycle of transactions each waiting for a lock another holds; it cannot resolve by itself.
- PostgreSQL detects cycles after `deadlock_timeout` and aborts one participant with `40P01`; which one is not something to rely on.
- Applications must roll back and retry the whole transaction on `40P01`, with bounded attempts and repeat-safe side effects.
- Acquiring locks in one consistent order — sorted keys, parent before child — prevents cycles between code paths that follow it.
- Ordering makes deadlocks rare; retries make the rest harmless. Use both.
