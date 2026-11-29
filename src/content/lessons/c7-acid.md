---
summary: ACID names the four guarantees a database transaction gives you — atomicity, consistency, isolation and durability. You will learn what each one promises and does not promise, the PostgreSQL machinery behind it (WAL, constraints, MVCC, fsync), and how to reason about failures with that vocabulary.
difficulty: intermediate
minutes: 55
objectives:
  - Define atomicity, consistency, isolation and durability, each with a concrete failure it prevents
  - Explain how PostgreSQL implements atomicity and durability with the write-ahead log and crash recovery
  - Distinguish what the database enforces for consistency from what application code must enforce
  - Explain why isolation is a spectrum and connect it to PostgreSQL's isolation levels
  - Evaluate durability settings and replication choices by the data-loss window they create
---

## Introduction

When an application tells PostgreSQL `COMMIT` and gets a success back, it starts to rely on a lot of things at once: that all of the transaction's changes are there, not some of them; that no row breaks a declared rule; that a concurrent request did not see or trample the work halfway through; and that a power cut a second later will not erase it. Those four expectations have names, and together they are **ACID**: **Atomicity**, **Consistency**, **Isolation** and **Durability**.

The acronym was coined in 1983 (Härder and Reuter) to describe what transaction-processing systems guarantee. It matters to an engineer for two practical reasons. It is a checklist for failure: when you design a money transfer or a booking, you can ask "what if it crashes halfway?" (atomicity), "what if the input breaks a rule?" (consistency), "what if two people do this at once?" (isolation) and "what if the server loses power right after?" (durability). And it is a vocabulary for comparing systems: a database, a cache or a message broker that claims "transactions" may provide only some of the four, or provide them only within one node.

This lesson takes each letter in turn, says precisely what it promises, and shows the PostgreSQL 16 mechanism behind it. It assumes you know how to write a transaction ([[c7-transactions]]).

## Before you start

- [[c7-transactions]] — `BEGIN`, `COMMIT`, `ROLLBACK` and what happens when a statement fails.
- [[c7-constraints]] — `CHECK`, `UNIQUE`, `NOT NULL` and foreign keys, which carry most of the "C".
- A rough idea that a database stores data in files on disk and caches pages in memory.

## The intuition

Picture a bank clerk processing a transfer slip. **Atomicity**: the clerk either completes both the debit and the credit, or tears up the slip — never leaves it half done. **Consistency**: the bank's rules (no negative balances, every account belongs to a customer) hold before and after. **Isolation**: while the clerk works, other clerks see the accounts as they were before the slip or after, not in between. **Durability**: once the clerk stamps the slip "done", it is recorded in a ledger that survives a fire in the office.

The analogy is good for the promises and weak for the mechanisms. A real database does not process transactions one at a time like a single clerk; it runs many concurrently and uses clever bookkeeping to make each one *appear* alone. That gap between "appears" and "is" is exactly what isolation levels are about.

| Property | Promise | Failure it prevents | PostgreSQL mechanism |
|---|---|---|---|
| Atomicity | All of a transaction's changes happen, or none | Half-finished transfer after a crash or error | Transaction status in the commit log, MVCC visibility, WAL replay |
| Consistency | Every committed state satisfies declared rules | Negative balance, orphaned order line | Constraints, triggers, plus application logic |
| Isolation | Concurrent transactions do not see each other's partial work, to a chosen degree | Reading uncommitted data, lost updates, write skew | MVCC snapshots, row locks, SSI |
| Durability | Committed changes survive crashes | Losing an order after "success" was returned | WAL flushed to disk before COMMIT returns |

## Atomicity {#c7-atomicity}

**Atomicity** means a transaction is indivisible: either every change it made becomes part of the database, or none of them does. "Atomic" here is the old sense of the word — cannot be split. There is no outcome where the debit from account 1 is kept and the credit to account 2 is lost.

Atomicity has to hold in two very different failure situations. The first is a **logical failure**: a statement violates a constraint, the application detects a business error and issues `ROLLBACK`, or a deadlock forces the database to abort the transaction. The second is a **crash**: the database process is killed, or the machine loses power, while the transaction is running or just after it committed. Atomicity promises the same thing in both: after the dust settles, the transaction is either fully there or fully absent.

### The idea behind it: undo information

Any system that offers atomicity must be able to put things back. The simplest design is an **undo log**: before changing a value, remember the old one; to roll back, restore the old values in reverse order. This runnable sketch shows the idea on an in-memory "table":

```java title="MiniTx.java"
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

public class MiniTx {
    static final Map<String, Integer> table = new HashMap<>();
    // Undo log: the old value of every key this transaction changed, newest first.
    static final Deque<Map.Entry<String, Integer>> undo = new ArrayDeque<>();

    static void write(String key, int value) {
        undo.push(Map.entry(key, table.get(key)));
        if (value < 0) throw new IllegalStateException("CHECK (balance >= 0) violated");
        table.put(key, value);
    }

    static void commit() { undo.clear(); }

    static void rollback() {
        while (!undo.isEmpty()) {
            var e = undo.pop();
            table.put(e.getKey(), e.getValue());
        }
    }

    static void transfer(String from, String to, int amount) {
        try {
            write(to, table.get(to) + amount);      // credit first, on purpose
            write(from, table.get(from) - amount);  // may violate the check
            commit();
            System.out.println("transfer " + amount + " committed: " + table);
        } catch (IllegalStateException ex) {
            rollback();
            System.out.println("transfer " + amount + " rolled back (" + ex.getMessage()
                    + "): " + table);
        }
    }

    public static void main(String[] args) {
        table.put("alice", 100);
        table.put("bob", 50);
        transfer("alice", "bob", 30);
        transfer("alice", "bob", 500);
    }
}
```

```output
transfer 30 committed: {bob=80, alice=70}
transfer 500 rolled back (CHECK (balance >= 0) violated): {bob=80, alice=70}
```

The second transfer credits Bob by 500 *before* discovering that Alice cannot afford it. Without the undo log, Bob would keep the 500. The rollback walks the log backwards and restores Bob's old value, so the table ends exactly as it was. This sketch handles logical failures only; if the JVM crashed mid-transfer, the in-memory undo log would vanish with it. Real databases also need to survive crashes, which is where the log on disk comes in.

### How PostgreSQL does it: versions, not undo

PostgreSQL takes a different route that makes rollback almost free. It never overwrites a row in place. An `UPDATE` writes a **new row version** stamped with the writing transaction's ID (`xmin`) and marks the old version as superseded by that ID (`xmax`). Whether each version is visible depends on whether the transaction that wrote it **committed**, which PostgreSQL records in a small status structure, the commit log (`pg_xact`).

So committing and aborting are both a matter of flipping one transaction's status. When a transaction aborts, its new versions are never visible to anyone, and the old versions remain current — no data needs to be copied back. That is atomicity: all of the transaction's versions become visible at the moment its status becomes "committed", and none ever do if it aborts. [[c7-mvcc]] covers the visibility rules in detail.

### Atomicity across a crash

If the server crashes while a transaction is in progress, its status never became "committed". On restart, crash recovery replays the WAL (next section on durability) and the unfinished transaction is treated as aborted; its versions stay invisible and are later removed by `VACUUM`. If the crash happens just *after* `COMMIT` returned, the commit record is already in the durable WAL, so recovery restores the transaction in full. There is no third case.

> [!NOTE] Atomic is not the same as isolated
> Atomicity is about failure: all or nothing. It says nothing about what *concurrent* transactions see while yours runs. That is isolation. A system could be atomic and still let others read your uncommitted changes.

## Consistency {#c7-consistency}

**Consistency** in ACID means a transaction takes the database from one valid state to another valid state, where "valid" means every rule the database knows about holds. If a transaction would leave any rule broken, it is not allowed to commit.

The important word is *knows*. PostgreSQL enforces the rules you have declared to it: data types, `NOT NULL`, `CHECK`, `UNIQUE`, primary keys, foreign keys, exclusion constraints, and anything you write as a trigger. It cannot enforce a rule that exists only in your head or your Java code. Consistency is therefore a **shared responsibility**: the database guarantees that declared constraints hold at every commit, and the application must ensure that its transactions implement the business rules correctly.

```sql title="Rules the database can enforce"
CREATE TABLE accounts (
  id      bigint PRIMARY KEY,
  balance numeric(12,2) NOT NULL CHECK (balance >= 0)
);
CREATE TABLE transfers (
  id        bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  from_id   bigint NOT NULL REFERENCES accounts(id),
  to_id     bigint NOT NULL REFERENCES accounts(id),
  amount    numeric(12,2) NOT NULL CHECK (amount > 0),
  CHECK (from_id <> to_id)
);
```

With these declarations, no committed state can contain a negative balance, a transfer to a non-existent account, a zero-amount transfer or a transfer to oneself, regardless of which application, script or developer issues the SQL. A rule like "the sum of all balances equals the sum of all deposits minus withdrawals" is not declared anywhere, so the database cannot check it; the application has to write transfers that preserve it (debit and credit the same amount, in one transaction).

### When constraints are checked

Most constraints are checked **immediately**, at the end of each statement. A `UNIQUE`, primary key, foreign key or exclusion constraint can be declared `DEFERRABLE`, and then checked at `COMMIT` instead, which allows a transaction to pass through a temporarily invalid state (for example, swapping two rows' unique positions) as long as it ends valid ([[c7-deferrable-constraints]]). `CHECK` and `NOT NULL` constraints are always immediate in PostgreSQL. Either way, the guarantee is about committed states.

### Why application checks are not enough

A common design checks rules only in application code: "if the username is free, insert it". Two requests can run that check at the same moment, both see the name as free, and both insert it. The application's check was correct for each request alone and wrong for the pair. A `UNIQUE` constraint closes that window, because the database checks it with knowledge of all concurrent inserts. The rule of thumb: validate in the application for good error messages, and declare the same rule as a constraint for correctness ([[c7-unique-constraint]]).

> [!WARNING] Two different "consistency" words
> ACID consistency (valid states under declared rules) is unrelated to the "C" in the CAP theorem, which means every read sees the latest write across replicas. Mixing them up is a frequent interview slip.

Many authors point out that the "C" is the odd one out: atomicity, isolation and durability are things the database does, and consistency is what they *enable* when the application writes correct transactions. That is a fair reading and a useful one to give in an interview.

## Isolation {#c7-isolation}

**Isolation** means concurrent transactions do not interfere with each other in ways they could not have interfered if they had run one after another. The ideal, called **serializability**, is that the result of running transactions concurrently is the same as running them in *some* serial order, one at a time.

Why not simply run them one at a time? Because it would be extremely slow: a database serving thousands of requests per second would have to queue them all behind whichever one is waiting on disk. So databases run transactions concurrently and use two families of technique to control what they see of each other:

- **Locks**: a transaction that wants to change a row takes a lock on it, and a second writer must wait ([[c7-locks]]).
- **Multi-Version Concurrency Control (MVCC)**: each transaction reads from a **snapshot** — a consistent picture of which transactions had committed at a certain moment — so readers see a stable view without blocking writers ([[c7-mvcc]]).

Full serializability has a cost (more waiting or more aborted transactions), so the SQL standard defines **isolation levels**, each allowing certain **anomalies** — specific ways concurrency can show through. A short tour, using two concurrent transactions T1 and T2:

| Anomaly | What happens | Allowed in PostgreSQL at |
|---|---|---|
| Dirty read | T1 reads a change T2 has not committed | Never |
| Nonrepeatable read | T1 reads a row twice and gets different values because T2 committed in between | Read Committed |
| Phantom read | T1 runs the same query twice and gets a different set of rows | Read Committed |
| Lost update / write skew | T1 and T2 each read, decide, and write based on what they read; together they break a rule neither broke alone | Read Committed (lost update); Read Committed and Repeatable Read (write skew) |

PostgreSQL's default is **Read Committed**, where each statement sees data committed before that statement started. That is fast and adequate for many web requests, and it is why "the I in ACID" in PostgreSQL by default does *not* mean full serializability. Choosing the right level, and the patterns that avoid anomalies at the default level, is the subject of [[c7-isolation-levels]].

Isolation is the ACID property that most often surprises engineers, because the default is weaker than the name suggests. "My code runs in a transaction" does not mean "my code behaves as if it ran alone".

## Durability & WAL {#c7-durability}

**Durability** means that once a transaction's `COMMIT` has returned success, its changes will survive any subsequent crash of the database process or the operating system, or a power failure. The application may tell the user "your order is placed" the moment `COMMIT` returns.

The difficulty is that writing to disk is slow, and writing data in its final place is slower still. A transaction that updates ten rows may touch ten different 8 KB pages scattered across a table and its indexes. Writing all of those pages to disk, randomly, before every commit would limit a database to a few hundred commits per second.

### The write-ahead log

PostgreSQL, like nearly every serious database, solves this with a **write-ahead log (WAL)**. The rule is in the name: before a change to a data page may reach disk, a record describing that change must already be in the log on disk. The log is append-only, so writing it is sequential and fast.

At `COMMIT`, PostgreSQL appends a commit record to the WAL and calls `fsync` (or an equivalent) to force the WAL up to that record onto durable storage. Only after that returns does `COMMIT` report success. The modified data pages stay in memory (shared buffers) and are written to their real locations later, by the background writer and at **checkpoints**. If the server crashes before they are written, nothing is lost: on restart, PostgreSQL begins at the last checkpoint and **replays** the WAL forward, reapplying every logged change. Changes from transactions that committed are thereby restored; transactions with no commit record remain invisible, as described under atomicity.

```mermaid title="What happens between COMMIT and success"
sequenceDiagram
    participant App
    participant PG as PostgreSQL backend
    participant Buf as Shared buffers (memory)
    participant WAL as WAL on disk
    participant Data as Data files on disk
    App->>PG: UPDATE ...
    PG->>Buf: modify page, append WAL record to WAL buffer
    App->>PG: COMMIT
    PG->>WAL: write commit record and fsync
    WAL-->>PG: durable
    PG-->>App: COMMIT (success)
    Note over Buf,Data: later: checkpoint writes dirty pages
    Buf->>Data: write page
```

The WAL also does more than crash recovery. Streaming replicas receive and replay the primary's WAL ([[c7-replication]]), and point-in-time recovery restores a base backup and replays archived WAL up to a chosen moment. [[c7-wal]] covers WAL internals.

### Group commit

If every commit needs an `fsync`, throughput is bounded by how many flushes the disk can do. PostgreSQL softens this with **group commit**: when several transactions commit at nearly the same time, one flush of the WAL makes all of their commit records durable together. `commit_delay` and `commit_siblings` can make backends wait briefly to join a group; the defaults leave this off, and the natural grouping under concurrent load already helps.

### The durability knobs and their data-loss windows

Durability is configurable, and each setting changes what a crash can lose:

| Setting | Effect | Data-loss window on crash |
|---|---|---|
| `synchronous_commit = on` (default) | COMMIT waits for local WAL flush | None for committed transactions |
| `synchronous_commit = off` | COMMIT returns before the WAL flush; WAL writer flushes shortly after | The most recent transactions, up to roughly three times `wal_writer_delay` (200 ms by default). The database stays consistent; those commits are simply missing |
| `fsync = off` | PostgreSQL never forces data to disk | Unbounded; a crash can **corrupt** the database. For throwaway test databases only |
| Synchronous replication (`synchronous_standby_names` + `synchronous_commit = remote_apply` etc.) | COMMIT also waits for standby confirmation | Survives loss of the primary machine, at extra latency per commit |

`synchronous_commit = off` can be set per transaction (`SET LOCAL synchronous_commit = off;`), which makes it a reasonable trade for low-value writes such as analytics events or session touches, while payments keep the default. `fsync = off` is never acceptable for data you care about.

### Where durability stops

Durability on a single server means "survives a crash of this server", provided the storage honours flush requests. It does not protect against the disk itself dying, an operator dropping a table, or a whole data-centre loss. Those need replication and backups. And with the default **asynchronous** replication, a commit acknowledged by the primary may not yet be on any replica; if the primary is lost and a replica is promoted, the last few transactions can be gone ([[c7-synchronous-replication]], [[c7-read-replicas-lag]]). Some storage controllers and cloud disks also acknowledge writes from a volatile cache, which can silently break the guarantee; production databases run on storage with power-loss protection.

## In real systems

- **Ledgers and payments** lean on all four letters: one transaction per transfer (A), `CHECK` and foreign keys plus balanced-entry logic (C), row locks or Serializable for concurrent transfers (I), default `synchronous_commit` and often synchronous replication (D).
- **Inventory and booking** systems lean hardest on isolation, because the typical bug is two concurrent buyers, not a crash ([[d10-ticket-booking]]).
- **Microservices** each have ACID inside their own database but not across services. Cross-service operations use sagas and outboxes and accept temporary inconsistency ([[d4-saga]], [[c11-outbox]]).
- **NoSQL systems** vary widely. Some offer single-document atomicity only; many now offer multi-document transactions with configurable guarantees. "Has transactions" is not the same as "is ACID like PostgreSQL" — check which letters, at what scope.

## Trade-offs and alternatives

ACID on a single PostgreSQL primary gives strong, easy-to-reason-about guarantees. The costs are latency (each commit waits for a flush), throughput under contention (stricter isolation means more waiting or retries), and the difficulty of scaling writes across machines while keeping the same guarantees.

The contrasting design philosophy is often summarised as **BASE** — Basically Available, Soft state, Eventually consistent — used by systems that prioritise availability and horizontal scale, and reconcile conflicts later. It is a loose label rather than a precise contract. Engineers pick per data set: ACID for money, inventory and anything with hard invariants; eventual consistency for feeds, counters, caches and analytics where a slightly stale or temporarily divergent value is acceptable.

## Common mistakes

- **Treating consistency as automatic.** The database enforces only declared rules. Declare invariants as constraints wherever you can.
- **Checking rules only in application code.** Concurrent requests slip through the gap between check and write. Back the check with a constraint or a lock.
- **Assuming the default isolation means "as if alone".** PostgreSQL's default, Read Committed, allows lost updates and write skew in read-then-write code.
- **Turning off `fsync` or `synchronous_commit` globally for speed.** The first risks corruption; the second loses recent commits on crash. Use `synchronous_commit = off` only per transaction, for data you can lose.
- **Confusing replication with durability.** An asynchronous replica may not have the latest commits.
- **Expecting ACID across services.** Each database's guarantees end at its boundary.

## Interview perspective

**"Explain ACID."** Give each letter with a failure it prevents and the mechanism behind it: atomicity — transaction status plus WAL replay, no half transfers; consistency — constraints plus correct application transactions; isolation — MVCC and locks, configurable by level; durability — WAL flushed before COMMIT returns.

**"Who enforces consistency?"** Both. The database enforces declared constraints; the application must write transactions that maintain business rules. Strong candidates add that application-only checks race under concurrency.

**"Does COMMIT guarantee the data is on disk?"** The WAL record is, with default settings; the data pages are written later and recovered from the WAL if needed. Mention `synchronous_commit = off` and what it risks.

**Follow-up: "What if the primary dies right after a commit, with async replicas?"** The commit is durable on the primary's disk but may be missing on the promoted replica; synchronous replication closes the gap at a latency cost.

**"ACID versus BASE?"** Frame it as a per-data-set choice driven by invariants and scale, and avoid "NoSQL has no transactions" — many do, with different scopes.

## Practice

1. For a "place order" transaction (insert order, insert lines, decrement stock), write one concrete failure each ACID property prevents.
2. Write the `CREATE TABLE` statements for an `enrolments` table so that a student cannot enrol in the same course twice and cannot enrol in a non-existent course. Which business rules for enrolment could *not* be expressed as constraints?
3. A product manager wants to set `synchronous_commit = off` to make checkout faster. Write the argument for and against, and propose a narrower use.
4. Explain, step by step, what PostgreSQL does on restart after a crash that happened between one transaction's `COMMIT` returning and its data pages being written.

```quiz
Q: A transaction updates two rows and commits. The server loses power before the changed data pages are written to the table files. What happens on restart?
- [ ] The transaction is lost because its data pages never reached disk
- [ ] Only the first update survives
- [x] Crash recovery replays the WAL and restores both updates
- [ ] The database refuses to start until an administrator restores a backup
> COMMIT returned only after the WAL, including the commit record, was flushed. Recovery replays the WAL from the last checkpoint and reapplies the changes. Data pages being written later is the normal design, not a risk, which is why the first option is wrong.
```

```quiz
Q: Which statement about ACID consistency in PostgreSQL is correct?
- [ ] PostgreSQL guarantees every business rule holds after each transaction
- [x] PostgreSQL guarantees declared constraints hold in every committed state; other rules depend on the application's transactions
- [ ] Consistency means all replicas return the same value
- [ ] Consistency is only enforced at Serializable isolation
> The database can only check rules it has been told about. "Every business rule" is too strong, and "all replicas agree" is the CAP meaning of consistency, a different concept. Constraints are enforced at every isolation level.
```

```quiz
Q: With synchronous_commit = off, what can a crash cause?
- [ ] A corrupted database that needs restoring from backup
- [ ] Half-applied transactions
- [x] Loss of the most recently committed transactions, with the database still consistent
- [ ] Nothing; it only affects replicas
> COMMIT returns before the WAL flush, so the last few hundred milliseconds of commits may be missing after a crash. Each transaction is still all-or-nothing and the database is not corrupted; corruption is the risk of fsync = off, which is a different setting.
```

## Quick revision {#quick-revision}

- **A**tomicity: all or nothing. PostgreSQL: new row versions + transaction status in `pg_xact`; abort = versions never visible; crash = no commit record means aborted.
- **C**onsistency: committed states satisfy declared rules (types, `NOT NULL`, `CHECK`, `UNIQUE`, FK, exclusion, triggers). Business rules beyond that are the application's job. Back application checks with constraints.
- `DEFERRABLE` (UNIQUE, PK, FK, exclusion) moves the check to COMMIT; `CHECK` and `NOT NULL` are always immediate.
- ACID "C" is not CAP "C".
- **I**solation: concurrent transactions behave as if serial, to a chosen degree. MVCC snapshots + locks. PostgreSQL default Read Committed is not serializable; no dirty reads at any level.
- **D**urability: committed changes survive crashes. WAL record flushed before COMMIT returns; data pages written at checkpoints; recovery replays WAL.
- Group commit: one flush covers several commits.
- `synchronous_commit = off`: may lose last ~3 × `wal_writer_delay` of commits, no corruption. `fsync = off`: can corrupt.
- Async replicas can miss recent commits; sync replication closes that at a latency cost.
- ACID ends at each database's boundary; use sagas/outbox across services. BASE = availability-first, eventually consistent.

## Key takeaways {#key-takeaways}

- ACID is a checklist of four failures: partial work, invalid state, concurrent interference and lost commits.
- PostgreSQL gets atomicity cheaply from row versions and a commit status, and durability from flushing the WAL before COMMIT returns.
- Consistency is shared: declare every rule you can as a constraint, and write transactions that preserve the rest.
- Isolation is a spectrum, and PostgreSQL's default is weaker than "as if alone"; read [[c7-isolation-levels]] before writing read-then-write code.
- Durability has a scope and knobs; know the data-loss window of your settings and your replication.
