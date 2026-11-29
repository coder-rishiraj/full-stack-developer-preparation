---
summary: A transaction groups several SQL statements into one unit of work that either takes effect completely or not at all. You will learn how PostgreSQL starts, commits and rolls back transactions, what autocommit really does, how savepoints undo part of a transaction, and how to choose transaction boundaries in a real backend.
difficulty: intermediate
minutes: 60
objectives:
  - Explain what BEGIN, COMMIT and ROLLBACK do and predict the state of the data after each
  - Explain autocommit in PostgreSQL, psql and JDBC, and identify code that silently runs one transaction per statement
  - Use SAVEPOINT and ROLLBACK TO SAVEPOINT to recover from an error without losing the whole transaction
  - Debug the "current transaction is aborted" error and the idle-in-transaction problem
  - Design transaction boundaries that are short, contain the whole invariant and exclude external calls
---

## Introduction

Moving 100 from account 1 to account 2 is two writes: subtract 100 from one row and add 100 to another. If the server crashes, the network drops or the second statement fails after the first has run, the money has left account 1 and arrived nowhere. Placing an order is the same shape: insert the order, insert its lines, decrement stock. A half-finished version of any of these is worse than none at all, because it leaves the data in a state no business rule allows.

A **transaction** is the database's answer. It is a group of statements that the database treats as one unit: either every change in the group becomes permanent and visible together (**commit**), or none of them does (**rollback**). In between, other sessions do not see your half-finished work.

Every relational database you will use in backend work — PostgreSQL, MySQL, SQL Server, Oracle — has transactions, and every framework you will use on top of them (JDBC, Spring's `@Transactional`, Hibernate) is built around them. Knowing exactly where a transaction starts and ends is the difference between code that is correct under failure and code that corrupts data once a month. This lesson teaches the mechanics; [[c7-acid]] names the guarantees precisely, and [[c7-isolation-levels]] covers what concurrent transactions can see of each other.

All examples use PostgreSQL 16 and the `psql` client unless stated otherwise. The SQL in this lesson was not executed against a live server while writing; the outputs shown are what PostgreSQL documents and prints for these commands.

## Before you start

- [[c7-crud]] — `INSERT`, `UPDATE`, `DELETE` and `SELECT`. Every transaction is made of these.
- [[c7-constraints]] — `CHECK`, `UNIQUE` and foreign keys. Constraint violations are the most common reason a transaction fails.
- Basic Java and exceptions, for the JDBC and Spring examples.

## The intuition

Think of a transaction as drafting changes on a private copy and then publishing them in one step. While you draft, you can see your own edits; nobody else can. When you publish (`COMMIT`), all your edits appear for everyone at the same instant. If you throw the draft away (`ROLLBACK`), it is as if you never started.

The analogy stops working in one important place: PostgreSQL does not copy the database for you. It writes new row versions directly into the table and marks them as belonging to your unfinished transaction, and other sessions skip versions whose transaction has not committed. That mechanism is [[c7-mvcc]]. The effect for you is the same as a private draft, but it also means an open transaction holds real resources — locks on the rows it changed, and old row versions that cannot be cleaned up — until it ends.

## BEGIN, COMMIT & ROLLBACK {#c7-begin-commit-rollback}

`BEGIN`, `COMMIT` and `ROLLBACK` are the three commands that mark the boundaries of an explicit transaction. `BEGIN` starts one, `COMMIT` makes everything since `BEGIN` permanent and visible, and `ROLLBACK` discards everything since `BEGIN`. (`START TRANSACTION` is the SQL-standard spelling of `BEGIN`; `END` is a PostgreSQL synonym for `COMMIT`.)

Here is the transfer, done correctly:

```sql title="transfer.sql"
CREATE TABLE accounts (
  id      bigint PRIMARY KEY,
  owner   text NOT NULL,
  balance numeric(12,2) NOT NULL CHECK (balance >= 0)
);
INSERT INTO accounts VALUES (1, 'alice', 500), (2, 'bob', 50);

BEGIN;
UPDATE accounts SET balance = balance - 100 WHERE id = 1;
UPDATE accounts SET balance = balance + 100 WHERE id = 2;
COMMIT;

SELECT id, balance FROM accounts ORDER BY id;
```

```output
BEGIN
UPDATE 1
UPDATE 1
COMMIT
 id | balance
----+---------
  1 |  400.00
  2 |  150.00
(2 rows)
```

Each line of output is PostgreSQL's **command tag**: `UPDATE 1` means one row was updated. Between the two `UPDATE`s, a second session running `SELECT` on `accounts` would still see `500.00` and `50.00`, because neither change is committed. After `COMMIT` returns, it sees `400.00` and `150.00` — both at once, never one without the other.

### What ROLLBACK undoes

Now run the same statements and change your mind:

```sql
BEGIN;
UPDATE accounts SET balance = balance - 100 WHERE id = 1;
SELECT balance FROM accounts WHERE id = 1;   -- your own change is visible to you
ROLLBACK;
SELECT balance FROM accounts WHERE id = 1;
```

```output
BEGIN
UPDATE 1
 balance
---------
  300.00
(1 row)

ROLLBACK
 balance
---------
  400.00
(1 row)
```

Inside the transaction you see your own uncommitted write (`300.00`). After `ROLLBACK` it is gone. Rollback undoes **database changes only**: rows inserted, updated and deleted, and in PostgreSQL also most DDL such as `CREATE TABLE` and `ALTER TABLE` ([[c7-transactional-ddl]]). It cannot recall an email you sent, an HTTP call you made or a file you wrote while the transaction was open. Sequence values are another exception: `nextval()` is never rolled back, so a rolled-back `INSERT` leaves a gap in a `serial` or identity column. That is by design — sequences must not block concurrent inserts — and is why IDs should never be assumed to be gap-free.

### When a statement fails inside a transaction

In PostgreSQL, if any statement inside an explicit transaction raises an error, the **whole transaction is marked as failed**. Every later statement is rejected until you end the block, and ending it with `COMMIT` actually performs a rollback:

```sql
BEGIN;
UPDATE accounts SET balance = balance + 100 WHERE id = 2;
UPDATE accounts SET balance = balance - 1000 WHERE id = 1;  -- violates CHECK
SELECT * FROM accounts;
COMMIT;
```

```output
BEGIN
UPDATE 1
ERROR:  new row for relation "accounts" violates check constraint "accounts_balance_check"
DETAIL:  Failing row contains (1, alice, -600.00).
ERROR:  current transaction is aborted, commands ignored until end of transaction block
ROLLBACK
```

Notice the last line: you typed `COMMIT` and the server answered `ROLLBACK`. The credit to account 2, which succeeded, is discarded along with the failed debit. This is atomicity working as intended — a transaction with an error in the middle cannot be committed — but it surprises people coming from MySQL, where a failed statement inside a transaction does not, by default, abort the other statements. The way to keep going after an expected error is a savepoint, covered below.

### Checking that a write did what you expected

A statement that matches zero rows is not an error. `UPDATE accounts SET balance = balance - 100 WHERE id = 99` succeeds with `UPDATE 0`, and a transaction that ignores that tag will happily credit the other account. Correct transfer code checks the row count of each write, and puts the business rule into the `WHERE` clause so the check and the write are one atomic step:

```sql
BEGIN;
UPDATE accounts SET balance = balance - 100
WHERE id = 1 AND balance >= 100;      -- 0 rows means: unknown account or not enough money
-- application: if the row count is not 1, ROLLBACK and report the reason
UPDATE accounts SET balance = balance + 100 WHERE id = 2;
COMMIT;
```

The same rule could be enforced by the `CHECK` constraint alone, but then "insufficient funds" arrives as an exception, which aborts the transaction. A guarded `WHERE` lets the application decide.

### What happens at COMMIT

When you issue `COMMIT`, PostgreSQL writes a commit record to the **write-ahead log (WAL)** and, with the default `synchronous_commit = on`, waits until that record is flushed to durable storage. Only then does `COMMIT` return. The transaction is then marked committed in the commit log, so its row versions become visible to snapshots taken afterwards, and its row locks are released, letting any session waiting on those rows proceed. The table pages themselves are written later by the background writer and checkpointer; the WAL is what makes the commit survive a crash. [[c7-acid]] covers this in its durability section, and [[c7-wal]] in depth.

`ROLLBACK` is cheap in PostgreSQL. Nothing is copied back: the transaction is marked aborted, and its row versions simply become invisible to everyone. [[c7-mvcc|VACUUM]] reclaims the space later.

```mermaid title="Lifecycle of an explicit transaction"
stateDiagram-v2
    [*] --> Idle
    Idle --> InTransaction: BEGIN
    InTransaction --> InTransaction: statement succeeds
    InTransaction --> Failed: statement raises error
    InTransaction --> Idle: COMMIT (changes kept)
    InTransaction --> Idle: ROLLBACK (changes discarded)
    Failed --> Idle: ROLLBACK or COMMIT (both discard)
    Failed --> InTransaction: ROLLBACK TO SAVEPOINT
```

### Small surprises worth knowing

- `COMMIT` with no transaction open prints `WARNING:  there is no transaction in progress` and does nothing. `BEGIN` inside an open transaction prints `WARNING:  there is already a transaction in progress` — PostgreSQL has no nested `BEGIN`; use savepoints instead.
- A transaction can be declared `READ ONLY` (`BEGIN READ ONLY;`). `INSERT`, `UPDATE`, `DELETE` and DDL on ordinary tables are then rejected. It is a safety net against accidental writes, and for `SERIALIZABLE` transactions it lets PostgreSQL reduce conflict tracking. Read-only does not mean lock-free: even a plain `SELECT` takes a lightweight lock on each table it reads, which is enough to block a concurrent `ALTER TABLE`.
- `BEGIN` accepts an isolation level: `BEGIN ISOLATION LEVEL REPEATABLE READ;`. See [[c7-isolation-levels]].

## Autocommit {#c7-autocommit}

**Autocommit** is the mode in which every statement you send, outside an explicit `BEGIN ... COMMIT` block, runs as its own transaction and commits as soon as it finishes. PostgreSQL works this way on the server side: there is no way to execute a statement outside a transaction, so if you have not opened one, the server opens one for that single statement and commits it (or rolls it back on error) immediately.

That is why a single `UPDATE accounts SET balance = balance * 1.01;` is atomic even without `BEGIN`: it is one statement, so it is one transaction. If it fails on the ten-thousandth row, none of the earlier rows change. What autocommit cannot do is tie *two* statements together. Run the two transfer updates without `BEGIN` and there are two transactions, with a moment between them when the money has left one account and not reached the other — and if the application crashes in that moment, it stays that way.

### Who controls autocommit

The server always behaves as described. Clients add their own layer on top, and this is where confusion comes from.

| Client | Default | How to group statements |
|---|---|---|
| PostgreSQL server | Each statement outside `BEGIN` is its own transaction | Send `BEGIN` |
| `psql` | `AUTOCOMMIT` on | `BEGIN`, or `\set AUTOCOMMIT off` so psql sends `BEGIN` for you before the first statement |
| JDBC (`java.sql.Connection`) | `getAutoCommit()` is `true` for a new connection | `conn.setAutoCommit(false)`, then `commit()` / `rollback()` |
| Spring `@Transactional` | Off inside the annotated method | The transaction manager calls `setAutoCommit(false)` and commits or rolls back for you |
| Python psycopg 3 | Autocommit off: the first statement opens a transaction | `conn.commit()`, or `with conn.transaction():` |

The last row shows that "autocommit off" is a client feature, not a server one: with psycopg's default, the driver sends `BEGIN` before your first statement, and if you forget `commit()` your changes are discarded when the connection closes. With `psql`'s `AUTOCOMMIT off`, forgetting `COMMIT` leaves the session holding a transaction open indefinitely.

### Autocommit in JDBC

Plain JDBC starts in autocommit mode, so this code, which looks like one operation, is two transactions:

```java title="TransferDao.java (fragment — needs a PostgreSQL JDBC driver and DataSource)"
try (Connection conn = dataSource.getConnection();
     PreparedStatement debit = conn.prepareStatement(
         "UPDATE accounts SET balance = balance - ? WHERE id = ? AND balance >= ?");
     PreparedStatement credit = conn.prepareStatement(
         "UPDATE accounts SET balance = balance + ? WHERE id = ?")) {

    conn.setAutoCommit(false);          // without this line, each executeUpdate commits
    try {
        debit.setBigDecimal(1, amount); debit.setLong(2, from); debit.setBigDecimal(3, amount);
        if (debit.executeUpdate() != 1) throw new InsufficientFundsException(from);

        credit.setBigDecimal(1, amount); credit.setLong(2, to);
        if (credit.executeUpdate() != 1) throw new UnknownAccountException(to);

        conn.commit();
    } catch (Exception e) {
        conn.rollback();                // undo the debit if anything after it failed
        throw e;
    }
}
```

The `rollback()` in the `catch` matters more than it looks. If you omit it and the connection goes back to a pool, the next borrower may receive a connection with an open, half-done transaction. Well-behaved pools (HikariCP, for example) roll back on return when autocommit is off, but code should not rely on it.

### Autocommit and frameworks

Spring's `@Transactional` turns autocommit off for the duration of the method and restores it afterwards. Outside such a method, a Spring Data repository call such as `repository.save(entity)` runs in its own short transaction (repository methods are transactional by default). So a service method without `@Transactional` that calls `save` twice performs two commits — the JDBC problem again, one level up. [[c8-transactions]] covers Spring's transaction management in detail.

> [!MISTAKE] "I did not write BEGIN, so there is no transaction"
> There is always a transaction. Without `BEGIN`, each statement gets its own. The question is never "is this in a transaction?" but "which statements share one?"

## SAVEPOINT & Partial Rollback {#c7-savepoints}

A **savepoint** is a named marker inside a transaction that you can roll back to without abandoning the whole transaction. `SAVEPOINT name` sets the marker; `ROLLBACK TO SAVEPOINT name` undoes every change made after it, while keeping everything before it; `RELEASE SAVEPOINT name` forgets the marker (keeping the changes). The outer transaction still commits or rolls back as a whole.

Savepoints exist because of the rule from the previous section: in PostgreSQL, one error aborts the entire transaction. Sometimes an error is expected and recoverable. An import job might want to insert 1,000 rows and skip the few that violate a constraint, without losing the rest:

```sql title="Import with per-row recovery"
CREATE TABLE products (sku text PRIMARY KEY, name text NOT NULL);

BEGIN;
INSERT INTO products VALUES ('A-1', 'Kettle');

SAVEPOINT before_row;
INSERT INTO products VALUES ('A-1', 'Duplicate kettle');   -- fails: duplicate key
ROLLBACK TO SAVEPOINT before_row;                          -- transaction usable again

SAVEPOINT before_row;
INSERT INTO products VALUES ('B-2', 'Toaster');
RELEASE SAVEPOINT before_row;

COMMIT;
SELECT * FROM products ORDER BY sku;
```

```output
BEGIN
INSERT 0 1
SAVEPOINT
ERROR:  duplicate key value violates unique constraint "products_pkey"
DETAIL:  Key (sku)=(A-1) already exists.
ROLLBACK
SAVEPOINT
INSERT 0 1
RELEASE
COMMIT
 sku |  name
-----+---------
 A-1 | Kettle
 B-2 | Toaster
(2 rows)
```

After the error, the transaction was in the failed state. `ROLLBACK TO SAVEPOINT before_row` returned it to the state at the marker — `A-1` still inserted — and made it usable again. Reusing the name `before_row` is allowed; a new savepoint with the same name hides the old one until it is released.

### How savepoints work inside PostgreSQL

PostgreSQL implements each savepoint as a **subtransaction** with its own transaction ID, assigned when it first writes. Rows written after the savepoint are tagged with the subtransaction's ID. Rolling back to the savepoint marks that subtransaction aborted, so its rows become invisible, exactly like a full rollback but scoped. Locks taken inside the rolled-back part are released too.

Subtransactions are not free. Each backend caches up to 64 subtransaction IDs in shared memory; a transaction that has more than 64 active subtransactions **overflows** that cache, and from then on other sessions checking row visibility must consult the slower `pg_subtrans` structure. On busy systems this has caused severe, hard-to-diagnose slowdowns. A savepoint per row in a 100,000-row import is therefore a bad idea. Prefer `INSERT ... ON CONFLICT DO NOTHING` to skip duplicates without any error, validate rows before inserting, or process in batches with one savepoint per batch.

### Savepoints in drivers and frameworks

You often use savepoints without writing the word:

- `psql` with `\set ON_ERROR_ROLLBACK interactive` sets an implicit savepoint before each statement you type, so a typo does not abort your transaction.
- JDBC exposes `Connection.setSavepoint()` and `rollback(Savepoint)`. The PostgreSQL JDBC driver also has an `autosave` connection setting that wraps statements in savepoints automatically, at the subtransaction cost above.
- Spring's `Propagation.NESTED` uses a JDBC savepoint: the inner method can roll back without the outer one. This is different from `Propagation.REQUIRES_NEW`, which suspends the outer transaction and runs the inner method in a **separate** transaction on a **separate connection** — its commit survives even if the outer transaction later rolls back. Confusing the two is a common source of bugs; see [[c8-propagation-isolation]].

> [!NOTE] Savepoints are not nested transactions
> A released savepoint's changes are not committed; they become part of the outer transaction and are lost if it rolls back. Only the outermost `COMMIT` makes anything permanent.

## Transaction Boundary Design {#c7-transaction-boundaries}

**Transaction boundary design** is deciding where each transaction starts and ends in your application: which statements belong together, and what must stay outside. The mechanics above are simple; choosing boundaries is where real systems go wrong. Two forces pull in opposite directions. The transaction must be **wide enough** to contain every write that an invariant depends on, or the invariant can be broken by a crash or a concurrent request. It must be **as short as possible**, because an open transaction holds locks and old row versions that hurt everyone else.

### Rule 1: one business operation, one transaction

Group exactly the writes that must succeed or fail together. "Place order" — insert the order, insert its lines, decrement stock — is one transaction. "Place order, then send confirmation email" is not: the email cannot be rolled back, so it does not belong inside.

In a layered Spring application the natural boundary is the **service method** that implements one use case. Controllers should not hold transactions (they do HTTP work), and repositories are too fine-grained (one call each).

```java title="OrderService.java (fragment — Spring Boot 3)"
@Service
public class OrderService {
    private final OrderRepository orders;
    private final StockRepository stock;
    private final OutboxRepository outbox;
    // constructor omitted

    @Transactional
    public long placeOrder(PlaceOrderCommand cmd) {
        for (var line : cmd.lines()) {
            int updated = stock.decrementIfAvailable(line.sku(), line.quantity());
            if (updated != 1) throw new OutOfStockException(line.sku());  // unchecked
        }
        long orderId = orders.insert(cmd);
        // Record the intent to email in the same transaction; a separate worker sends it.
        outbox.insert(new OrderPlacedEvent(orderId));
        return orderId;
    }
}
```

`OutOfStockException` extends `RuntimeException`, and that is deliberate: by default Spring rolls back on unchecked exceptions (`RuntimeException` and `Error`) but **commits** when a checked exception escapes, unless you add `rollbackFor`. The outbox row replaces a direct email call; it commits atomically with the order, and a background process sends the email afterwards. That is the transactional outbox pattern ([[c11-outbox]]).

### Rule 2: no slow or external work inside

Every millisecond a transaction stays open, it holds row locks (other writers to those rows wait), it holds a pooled database connection (other requests wait for one), and it pins its snapshot, so [[c7-mvcc|VACUUM]] cannot remove row versions newer than it. A transaction that calls a payment API taking three seconds holds all of that for three seconds. At 50 requests per second with a pool of 20 connections, the pool is exhausted almost immediately and the whole service stalls.

So keep out of the transaction: HTTP and gRPC calls, message publishing, file and object-storage I/O, waiting for user input, and heavy computation that does not need the database. Do them before the transaction (gather inputs), or after it commits (side effects, ideally through an outbox).

The worst version of this is a session that opened a transaction and then stopped sending anything — a bug, a crashed worker, a developer's `psql` window left open after `BEGIN`. PostgreSQL shows it as `idle in transaction` in `pg_stat_activity`. Set `idle_in_transaction_session_timeout` (for example `'60s'`) so the server terminates such sessions; see [[c7-long-transactions]].

### Rule 3: put the check and the write together

A transaction does not by itself stop two concurrent requests from both reading "1 seat left" and both booking it. Reading in one statement, deciding in Java and writing in another is a race under PostgreSQL's default isolation. Either make the check part of the write (`UPDATE ... WHERE seats_left > 0`), lock the row while deciding (`SELECT ... FOR UPDATE`, [[c7-row-locks]]), or use a stricter isolation level with retries. This is the subject of [[c7-isolation-levels]].

### Rule 4: do not stretch a transaction across services

A database transaction lives inside one database connection. If placing an order must also charge a card in a payment service and reserve a courier in a delivery service, there is no `BEGIN` that spans all three. Two-phase commit exists ([[d4-2pc]]) but is slow and fragile and rarely used between microservices. The usual design is a **saga** ([[d4-saga]]): each service commits its own local transaction, and failures are handled by compensating steps such as refunding the card.

### A boundary checklist

| Question | Good answer |
|---|---|
| If the process dies between any two statements, is the data still valid? | Yes — everything that must be atomic is in one transaction |
| Does anything inside wait on a network call other than this database? | No |
| How long does it run at p99? | Milliseconds to low seconds |
| Do concurrent requests read-then-write the same rows? | Guarded `WHERE`, row lock, or stricter isolation plus retry |
| Does it span more than one service's database? | No — use a saga or outbox instead |

## In real systems

- **Web backends** usually run one transaction per use case, opened by `@Transactional` on a service method, at PostgreSQL's default Read Committed level. Read-only endpoints often use `@Transactional(readOnly = true)` ([[c8-readonly-transactions]]).
- **Batch jobs** commit in chunks (for example every 1,000 rows) rather than in one giant transaction, trading all-or-nothing for bounded lock time and restartability, and track progress so a restart resumes where it left off.
- **Connection poolers** such as PgBouncer in transaction-pooling mode give a server connection to a client only for the duration of a transaction ([[c7-session-transaction-pooling]]); session state like `SET` outside a transaction does not carry over, which makes clear boundaries even more important.
- **Operations teams** alert on long transactions and `idle in transaction` sessions because they cause lock pile-ups and table bloat.

## Trade-offs and alternatives

Transactions give you all-or-nothing behaviour and isolation from concurrent work at the cost of holding resources while open. Alternatives exist for cases where a transaction is the wrong tool:

- **A single atomic statement** — `UPDATE ... WHERE ... RETURNING`, `INSERT ... ON CONFLICT` — is a transaction of one, the shortest possible, and often enough.
- **Chunked commits** for bulk work, accepting that a failure leaves part of the job done.
- **Sagas and outboxes** across services, accepting temporary inconsistency in exchange for independence ([[d4-saga]], [[d4-outbox-cdc]]).

Wrapping a plain single `SELECT` in an explicit transaction adds round trips and buys nothing; autocommit already gives it one. Explicit transactions earn their place when several statements must agree.

## Common mistakes

- **Forgetting `setAutoCommit(false)` in JDBC.** Each statement commits on its own, so the "transaction" is not atomic. Fix: turn autocommit off, or let a framework manage boundaries.
- **Catching an exception and continuing inside a PostgreSQL transaction.** The transaction is already aborted; every later statement fails with "current transaction is aborted". Fix: roll back and retry the whole unit, or use a savepoint around the statement that may fail.
- **Calling external services inside `@Transactional`.** Connection pool exhaustion and long lock holds. Fix: move the call before or after, and use an outbox for post-commit side effects.
- **Checked exceptions that commit.** A method throwing `IOException` from inside `@Transactional` commits by default. Fix: use unchecked exceptions for business failures, or `@Transactional(rollbackFor = Exception.class)`.
- **Self-invocation in Spring.** Calling a `@Transactional` method from another method of the same bean bypasses the proxy, so no transaction is started ([[c5-transactional-as-aop]]).
- **Assuming rollback undoes side effects.** Emails, API calls and sequence values are not undone.
- **Savepoint per row in large imports.** Subtransaction overflow slows the whole server. Use `ON CONFLICT` or batch-level savepoints.

## Interview perspective

**"What happens on COMMIT versus ROLLBACK?"** A strong answer: `COMMIT` writes and flushes a commit record to the WAL, marks the transaction committed so its changes become visible atomically, and releases its locks; `ROLLBACK` marks it aborted so its row versions are never visible, and releases locks. Mention that in PostgreSQL rollback is cheap because nothing is copied back.

**"Can you call an external HTTP API inside a transaction?"** You can, but you should not: it holds a connection and locks for the duration of the call, and the call cannot be rolled back. Describe the outbox pattern as the alternative.

**"How does `@Transactional` decide to roll back?"** Unchecked exceptions and errors roll back; checked exceptions commit unless configured. It works through a proxy, so self-invocation is not intercepted.

**Follow-up: "Savepoints versus nested transactions?"** PostgreSQL has no true nested transactions; savepoints give partial rollback inside one transaction. Spring's `NESTED` uses a savepoint, `REQUIRES_NEW` uses a second, independent transaction. Strong candidates also mention keeping transactions short and the `idle in transaction` hazard.

## Practice

1. In `psql`, open two terminals. In the first, `BEGIN` and update a row without committing. In the second, `SELECT` that row, then try to `UPDATE` it. Describe what each terminal sees and why the second update waits.
2. Write a transaction that inserts an order and three order lines, where the third line violates a foreign key. Predict the output of `COMMIT` and the final contents of both tables. Then add a savepoint so the order and the first two lines survive.
3. Given a Spring service method annotated `@Transactional` that saves a user, calls an email API, then saves an audit row, list every problem and redesign it.
4. Explain why `psql` with `\set AUTOCOMMIT off` can leave locks held for hours, and which server setting protects against it.

```quiz
Q: In PostgreSQL, a transaction runs two successful UPDATEs, then an INSERT that violates a unique constraint, then the client sends COMMIT. What happens?
- [ ] The two UPDATEs are committed and the INSERT is skipped
- [x] Nothing is committed; the server answers COMMIT with ROLLBACK
- [ ] The COMMIT fails and the transaction stays open waiting for ROLLBACK
- [ ] The INSERT is retried automatically
> After any error, PostgreSQL marks the whole transaction failed. A later COMMIT cannot commit a failed transaction, so it performs a rollback and reports `ROLLBACK`. Keeping the successful statements would require a savepoint set before the INSERT. Some other databases do keep the earlier statements, which is why the first option is tempting.
```

```quiz
Q: A JDBC method calls executeUpdate twice on a fresh connection without calling setAutoCommit(false). The process crashes between the two calls. What is the state of the database?
- [ ] Neither update is applied, because both were in one transaction
- [x] The first update is committed and the second never ran
- [ ] Both updates are applied, because JDBC buffers them
- [ ] The first update is rolled back when the connection drops
> JDBC connections start in autocommit mode, so the first executeUpdate was its own transaction and committed when it finished. A dropped connection only rolls back an open transaction, and there was none. Turning autocommit off would have made both updates one atomic unit.
```

```quiz
Q: What does ROLLBACK TO SAVEPOINT sp do?
- [ ] Ends the transaction and discards all changes
- [ ] Commits the changes made before sp and starts a new transaction
- [x] Discards changes made after sp, keeps earlier ones, and leaves the transaction open
- [ ] Discards changes made before sp and keeps later ones
> A savepoint marks a point inside the transaction. Rolling back to it undoes only later work and clears an error state, while the transaction continues. Nothing is committed until the outer COMMIT, so the second option is wrong: earlier changes are kept but still uncommitted.
```

```quiz
Q: Which change best fixes a @Transactional method that charges a card through an HTTP API between two database writes?
- [ ] Increase the connection pool size
- [ ] Mark the method readOnly = true
- [x] Move the HTTP call outside the transaction and record follow-up work in an outbox row committed with the writes
- [ ] Use Propagation.NESTED so the HTTP call gets a savepoint
> The problem is holding a connection and locks while waiting on the network, plus the fact that the charge cannot be rolled back. A bigger pool only delays exhaustion, and savepoints cannot undo an HTTP call. Moving the call out, with an outbox for reliable follow-up, removes both problems.
```

## Quick revision {#quick-revision}

- Transaction = group of statements that commit together or not at all.
- `BEGIN` / `START TRANSACTION` opens; `COMMIT` (or `END`) makes changes durable and visible atomically; `ROLLBACK` discards.
- COMMIT flushes a WAL commit record (with `synchronous_commit = on`), then releases locks. ROLLBACK is cheap: versions just become invisible.
- Rollback does not undo emails, HTTP calls or sequence values.
- In PostgreSQL any error aborts the whole transaction: later statements fail with "current transaction is aborted"; `COMMIT` then reports `ROLLBACK`.
- Check row counts: `UPDATE 0` is success, not an error. Put the rule in the `WHERE`.
- Autocommit: every statement outside `BEGIN` is its own transaction. JDBC starts with autocommit on; `@Transactional` turns it off for the method.
- Savepoint = subtransaction; `ROLLBACK TO SAVEPOINT` undoes later work and clears the error. More than 64 active subtransactions overflows a per-backend cache and slows visibility checks.
- Spring: `NESTED` = savepoint; `REQUIRES_NEW` = separate transaction and connection.
- Boundaries: one use case per transaction, at the service layer; short; no external I/O; check and write together; sagas across services.
- Spring rolls back on unchecked exceptions only by default.
- Watch `idle in transaction`; set `idle_in_transaction_session_timeout`.

## Key takeaways {#key-takeaways}

- A transaction makes several statements one unit: all of them take effect, or none does.
- There is always a transaction in PostgreSQL; without `BEGIN`, each statement is its own, so multi-step operations need an explicit boundary.
- One error aborts the whole PostgreSQL transaction; savepoints are the tool for recovering from expected errors, used sparingly.
- Rollback only undoes database changes, so side effects belong after commit, ideally via an outbox.
- Good boundaries contain every write an invariant depends on and nothing slow, and they are as short as the invariant allows.
- A transaction alone does not prevent concurrent read-then-write races; that is the job of isolation levels and locks.
