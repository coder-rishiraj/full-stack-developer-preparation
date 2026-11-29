---
summary: When two transactions read the same row and both write it back, one update can silently erase the other. You will learn how JPA prevents these lost updates optimistically with a @Version column, how to design retries and user-facing conflict handling around OptimisticLockException, and when to lock rows pessimistically with SELECT ... FOR UPDATE instead.
difficulty: intermediate
minutes: 70
objectives:
  - Explain the lost update problem and why READ COMMITTED does not prevent it
  - Add a @Version attribute and predict the SQL and exceptions Hibernate produces on a conflict
  - Design a retry that reloads state in a new transaction, and an HTTP conflict flow using the version
  - Use LockModeType.PESSIMISTIC_WRITE, @Lock and lock timeouts, and explain what PostgreSQL locks
  - Choose between optimistic locking, pessimistic locking and a single atomic UPDATE for a given workload
---

## Introduction

A shop has 5 units of a product. Two customers buy at the same moment. Each request loads the product, sees `stock = 5`, subtracts its quantity, and saves. Customer A buys 2 and writes `stock = 3`; customer B buys 1 and writes `stock = 4`. Both requests succeed. The database now says 4 units remain, but 3 were sold: A's update was overwritten. This is a **lost update**, and nothing failed — no exception, no log line, just wrong data.

It happens because both transactions follow the **read-modify-write** pattern: read a value into application memory, compute a new value there, and write it back. Between the read and the write, the database row may change, and the write overwrites whatever is there. JPA makes this pattern the default: you load an entity, change a field, and dirty checking issues `UPDATE product SET stock = ? WHERE id = ?` with the value computed in Java.

PostgreSQL's default isolation level, `READ COMMITTED`, does not prevent it. B's `UPDATE` waits for A's to commit and then simply overwrites the row, because B's statement says "set stock to 4", not "subtract 1".

There are two families of solution. **Optimistic locking** assumes conflicts are rare: it takes no locks, but makes every update check that the row has not changed since it was read, and fails the update if it has. **Pessimistic locking** assumes conflicts are likely: it locks the row when reading it, so the second transaction waits until the first finishes. This lesson teaches both as JPA provides them, plus the third option that often beats both — doing the arithmetic in the database.

## Before you start

- **JPA transactions** — where a transaction begins and ends in Spring, and that a rollback discards the persistence context. See [[c8-transactions]].
- **Dirty checking and flushing** — that Hibernate writes changed fields at flush. See [[c8-dirty-checking]] and [[c8-flush-modes]].
- **Isolation levels and row locks in PostgreSQL** — what `READ COMMITTED` guarantees, and what `FOR UPDATE` does. See [[c7-isolation-levels]] and [[c7-row-locks]].
- **Deadlocks** — two transactions each waiting for a lock the other holds. See [[c7-deadlocks]].

Examples use Spring Boot 3, Hibernate 6 and PostgreSQL 16. Code that needs a database is shown with the SQL Hibernate generates and was not run for this page; the plain-Java simulation of a version check is a complete program whose output is real.

## The intuition

Optimistic locking works like editing a shared document that has a revision number. You open revision 3, make your edits, and click save. The server accepts your save only if the document is still at revision 3, and then stamps it revision 4. If a colleague saved first, the document is at revision 4 and your save is rejected with "this document was changed since you opened it". Nobody was blocked while editing; the conflict is detected at the end.

Pessimistic locking works like checking a book out of a library. While you have it, nobody else can take it; they wait at the desk until you return it. There is never a conflict to detect, but other people wait, and if you take the book home for a week, they wait for a week.

```mermaid title="The lost update, and the version check that stops it"
sequenceDiagram
  participant A as Transaction A
  participant DB as products row
  participant B as Transaction B
  A->>DB: SELECT: stock 5, version 3
  B->>DB: SELECT: stock 5, version 3
  A->>DB: UPDATE stock=3, version=4 WHERE version=3
  DB-->>A: 1 row updated
  B->>DB: UPDATE stock=4, version=4 WHERE version=3
  DB-->>B: 0 rows updated
  Note over B: Hibernate throws OptimisticLockException, B rolls back
```

## @Version Column {#c8-version-column}

A **version attribute** is a field on an entity, annotated `@Version`, that Hibernate uses to detect concurrent modification. Hibernate sets it on insert, includes its current value in the `WHERE` clause of every `UPDATE` and `DELETE` of that entity, and increments it in the same `UPDATE`. If the statement changes zero rows, the row was modified (or deleted) by someone else since this entity was loaded, and Hibernate raises an exception instead of silently overwriting.

```java title="Product.java"
@Entity
public class Product {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private int stock;

    @Version
    private long version;     // managed by Hibernate: never set it yourself

    public void removeStock(int qty) {
        if (qty > stock) throw new InsufficientStockException(id, qty, stock);
        stock -= qty;
    }
    // getters omitted
}
```

The table needs a matching column, `version bigint not null default 0`. With that in place, loading product 1 and calling `removeStock(2)` in a transaction produces:

```sql
select p1_0.id, p1_0.name, p1_0.stock, p1_0.version from product p1_0 where p1_0.id = ?
-- at flush:
update product set name = ?, stock = ?, version = ? where id = ? and version = ?
--                                      binds: 'Lamp', 3, 4, 1, 3
```

The `where ... and version = ?` is the whole mechanism. The database checks and writes in one atomic statement, so no gap remains between "check the version" and "write". Under `READ COMMITTED`, if B's `UPDATE` waits on A's row lock, PostgreSQL re-evaluates B's `WHERE` clause against A's committed row once A commits; the version no longer matches, so B updates zero rows.

### What happens on zero rows

Hibernate compares the row count with the expected 1. On a mismatch it throws `org.hibernate.StaleObjectStateException` (a subclass of `StaleStateException`). Through the JPA API this surfaces as `jakarta.persistence.OptimisticLockException`, and in Spring as `ObjectOptimisticLockingFailureException`, a subclass of `OptimisticLockingFailureException` — all unchecked, so the transaction rolls back by default. [[c8-stale-object-state-exception]] covers the exception family in detail.

The check happens at **flush**, not when you change the field. In a Spring service the flush usually happens at commit, so the exception comes out of the `@Transactional` proxy after your method returns — something to remember when deciding where to catch it.

### Choosing the type

JPA allows `int`, `Integer`, `short`, `Short`, `long`, `Long` and `java.sql.Timestamp`; Hibernate 6 also accepts `java.time.Instant`, `LocalDateTime` and other temporal types. Use a number. A timestamp version depends on clock resolution and on the clocks of every application node agreeing: two updates in the same millisecond (or microsecond on PostgreSQL) get the same value, and a node with a slow clock can produce a "new" version that is earlier than the old one. A counter has none of these problems. If you want a last-modified time, store it in a separate auditing column ([[c8-auditing]]).

`long` (primitive) starts at 0. With a wrapper `Long`, a `null` version also tells Spring Data that the entity is new, which makes `save()` call `persist` instead of `merge` — handy with assigned ids ([[c8-repositories]] explains the rule).

### What increments the version

Any change Hibernate flushes for the entity's own row increments it: a changed basic field, a changed `@ManyToOne` foreign key, and by default also changes to the entity's owned collections (adding an element to a `@OneToMany` or `@ElementCollection` increments the owner's version, even though the collection's rows live in another table). `@OptimisticLock(excluded = true)` on a field opts it out — useful for a view counter that should not cause conflicts.

Some writes **do not** touch the version:

- **Bulk JPQL or native updates** (`@Modifying @Query("update Product p set p.stock = ...")`) bypass the entity entirely. Include `p.version = p.version + 1` yourself if other code relies on versions; HQL also offers `update versioned Product ...` for this. See [[c8-bulk-update-bypass]].
- **Changes to *other* entities** do not version this one. If the business rule is "an order and its lines change together", changing an `OrderLine` entity does not increment the `Order`'s version unless you force it (`LockModeType.OPTIMISTIC_FORCE_INCREMENT` on the order, below), which is how aggregate-level versioning is done ([[c8-aggregate-boundaries]]).

### Detached entities and the version

The version is stored in the row, so it works across transactions and even across HTTP requests. If a client loads product 1 at version 3, keeps it for a minute, and sends it back, `merge()` copies the state onto a freshly loaded managed instance — and Hibernate checks the detached object's version against the database. If the database is at version 4, `merge` throws `OptimisticLockException` immediately; it does not overwrite and does not "repair" the version. This is what makes the version useful for web forms, as the next section shows.

JPA also has two explicit optimistic lock modes. `LockModeType.OPTIMISTIC` (alias `READ`) re-checks the version of an entity you only *read*, at commit, to make sure it did not change while you based a decision on it. `OPTIMISTIC_FORCE_INCREMENT` (alias `WRITE`) increments the version at commit even if the entity itself was not modified.

### A simulation you can run

The program below models the `products` row as an in-memory map and the versioned `UPDATE` as a method that returns the row count. It shows A winning, B's stale update affecting zero rows, and B's retry after reloading.

```java title="VersionDemo.java"
import java.util.*;

public class VersionDemo {
    // One "row" in the table: id -> {stock, version}
    static final Map<Long, long[]> table = new HashMap<>(Map.of(1L, new long[] {5, 3}));

    record Product(long id, long stock, long version) {}

    static Product load(long id) {
        long[] row = table.get(id);
        return new Product(id, row[0], row[1]);
    }

    // UPDATE product SET stock=?, version=version+1 WHERE id=? AND version=?
    static int update(Product p, long newStock) {
        long[] row = table.get(p.id());
        if (row[1] != p.version()) return 0;
        row[0] = newStock;
        row[1] = row[1] + 1;
        return 1;
    }

    static void buy(String who, Product seen, int qty) {
        int rows = update(seen, seen.stock() - qty);
        System.out.printf("%s: UPDATE ... WHERE version=%d -> %d row(s)%n",
            who, seen.version(), rows);
        if (rows == 0) System.out.println(who + ": stale -> OptimisticLockException");
    }

    public static void main(String[] args) {
        Product a = load(1);
        Product b = load(1);
        System.out.println("A and B both read stock=5 version=3");
        buy("A", a, 2);
        buy("B", b, 1);

        // Retry: reload, re-check the business rule, try again
        for (int attempt = 2; attempt <= 3; attempt++) {
            Product fresh = load(1);
            System.out.printf("B retry %d: reloaded stock=%d version=%d%n",
                attempt, fresh.stock(), fresh.version());
            if (update(fresh, fresh.stock() - 1) == 1) break;
        }
        long[] row = table.get(1L);
        System.out.println("final stock=" + row[0] + " version=" + row[1]);
    }
}
```

```output
A and B both read stock=5 version=3
A: UPDATE ... WHERE version=3 -> 1 row(s)
B: UPDATE ... WHERE version=3 -> 0 row(s)
B: stale -> OptimisticLockException
B retry 2: reloaded stock=3 version=4
final stock=2 version=5
```

The final stock is 2: both sales counted. The retry worked because it **reloaded** the row and recomputed from the fresh stock of 3. Retrying with the stale object would fail forever, because its version 3 will never match again.

## OptimisticLockException and Retry Design {#c8-optimistic-retry}

Optimistic locking only *detects* a conflict; it does not decide what to do about it. **Retry design** is that decision: whether the application repeats the operation automatically, reports the conflict to the user, or both. The right choice depends on whether the operation can be safely recomputed from fresh data.

### When an automatic retry is correct

An automatic retry is correct when the operation's *intent* still makes sense against the new state, and re-running it recomputes everything from that state. "Remove 1 unit of stock if available" is like that: if someone else bought 2 units first, removing 1 from the new value is exactly what the customer wanted, and the business rule (`qty <= stock`) is checked again against fresh data. A retry must:

1. **Run in a new transaction.** After the exception, the transaction is rollback-only and the persistence context holds stale entities. Retrying inside the same `@Transactional` method cannot work.
2. **Reload the entity.** The new transaction's persistence context loads the current row and version.
3. **Re-run the business logic,** including validation, since the rule may now fail (stock may have run out).
4. **Be bounded,** with a small number of attempts and a short, jittered backoff, so a hot row does not produce a retry storm.

The retry loop must therefore sit *outside* the transactional method:

```java title="StockService.java and PurchaseFacade.java"
@Service
public class StockService {
    private final ProductRepository products;
    StockService(ProductRepository products) { this.products = products; }

    @Transactional
    public void removeStock(long productId, int qty) {
        Product p = products.findById(productId).orElseThrow();
        p.removeStock(qty);          // validates against current stock
    }                                // flush + version check at commit
}

@Service
public class PurchaseFacade {
    private final StockService stock;
    PurchaseFacade(StockService stock) { this.stock = stock; }

    public void buy(long productId, int qty) {
        for (int attempt = 1; ; attempt++) {
            try {
                stock.removeStock(productId, qty);   // a fresh transaction each time
                return;
            } catch (OptimisticLockingFailureException e) {
                if (attempt == 3) throw e;
                sleepQuietly(ThreadLocalRandom.current().nextLong(10, 50L * attempt));
            }
        }
    }
}
```

Because `buy` calls `removeStock` on another bean, each attempt passes through the proxy and gets its own transaction ([[c8-transactional-boundaries]] explains why self-invocation would break this). Spring Retry's `@Retryable(retryFor = OptimisticLockingFailureException.class, maxAttempts = 3)` expresses the same loop declaratively, provided the retry advice wraps *outside* the transaction advice — the simplest way to guarantee that is the same two-bean split.

Anything with side effects outside the database, such as sending an email or charging a card, must not happen inside the retried unit, or it will happen once per attempt. Do it after the successful commit.

### When to ask the user instead

An automatic retry is wrong when the user's change was based on what they saw, and what they saw is no longer true. An administrator edits a product description; meanwhile a colleague changes the price. Silently reapplying the administrator's form would overwrite the colleague's price with the stale value from the form. Here the conflict is real information, and the correct response is to show it: "this product was changed by someone else; review the latest version".

Over HTTP this is done by sending the version to the client and back:

1. `GET /products/1` returns the product with `"version": 3` (or an `ETag: "3"` header).
2. The client sends `PUT /products/1` with the edited fields and the version it saw (in the body, or `If-Match: "3"`).
3. The server loads the product, compares the client's version with the entity's, and rejects a mismatch with `409 Conflict` (or `412 Precondition Failed` when using `If-Match`).
4. A concurrent update between the server's load and its flush is still caught by the `@Version` check at commit, mapped to the same response.

Step 3 is needed because loading the entity fresh in the `PUT` request gives it the *current* version; without the explicit comparison, the request would overwrite a change the user never saw. Alternatively, map the request onto a detached entity carrying the client's version and `merge` it, which performs the check for you.

```java title="ProductController.java (excerpt)"
@ExceptionHandler(OptimisticLockingFailureException.class)
ResponseEntity<ProblemDetail> conflict(OptimisticLockingFailureException e) {
    ProblemDetail pd = ProblemDetail.forStatus(HttpStatus.CONFLICT);
    pd.setDetail("The resource was modified by another request. Reload and try again.");
    return ResponseEntity.status(HttpStatus.CONFLICT).body(pd);
}
```

### When optimistic locking is the wrong tool

Under heavy contention on one row — a flash sale on a single product, a global counter — most attempts conflict, retries multiply the load, and throughput collapses. That workload wants pessimistic locking or, better, a single atomic `UPDATE` (both below). Optimistic locking is for data that is read often and occasionally updated concurrently.

> [!MISTAKE] Retrying with the same object
> Catching `OptimisticLockException` and calling `save(product)` again with the object you already had resends the stale version and fails again — or, if the persistence context was cleared and `merge` runs, fails with the same exception. A retry must reload the entity in a new transaction.

## Pessimistic Locking {#c8-pessimistic-locking}

**Pessimistic locking** prevents conflicts instead of detecting them: when a transaction reads a row it intends to change, it takes a database lock on that row, and any other transaction that tries to lock or update the same row waits until the first one commits or rolls back. In PostgreSQL that is `SELECT ... FOR UPDATE`. Nothing is retried, because the second transaction only reads the row after the first has finished with it.

In JPA you request it with a **lock mode** when loading:

```java title="Locking with the EntityManager"
Product p = em.find(Product.class, 1L, LockModeType.PESSIMISTIC_WRITE);
```

```sql
select p1_0.id, p1_0.name, p1_0.stock, p1_0.version
from product p1_0 where p1_0.id = ? for update
```

The exact clause depends on the Hibernate version and dialect: some Hibernate 6 releases emit PostgreSQL's slightly weaker `for no key update` instead, an exclusive row lock that does not block other transactions inserting rows that reference this one by foreign key. Check your SQL log; for this lesson both behave the same. With Spring Data, put `@Lock` on a repository method:

```java title="ProductRepository.java"
public interface ProductRepository extends JpaRepository<Product, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);
}
```

### The lock lasts until the transaction ends

A row lock is held until commit or rollback — there is no way to release it earlier. This has two consequences. The locking read must run **inside a transaction**: without one, the statement auto-commits and the lock is released the moment the `SELECT` finishes (and Hibernate refuses with `TransactionRequiredException` for `find` with a lock mode). And the transaction must be **short**, because every other request for that row queues behind it. A pessimistic lock held across a call to a payment provider makes every buyer of that product wait for that provider.

Here is the stock example done pessimistically, as a timeline:

| Time | Transaction A | Transaction B |
|---|---|---|
| t1 | `select ... for update` → stock 5, row locked | |
| t2 | | `select ... for update` → **waits** |
| t3 | `update ... stock = 3`; commit; lock released | |
| t4 | | lock acquired, reads stock **3** |
| t5 | | `update ... stock = 2`; commit |

B waited about as long as A's transaction lasted, and then saw A's committed value. Final stock 2, no retry.

### Lock modes

| `LockModeType` | PostgreSQL SQL (Hibernate 6) | Meaning |
|---|---|---|
| `PESSIMISTIC_WRITE` | `for update` (or `for no key update`) | Exclusive: blocks other write locks and updates |
| `PESSIMISTIC_READ` | `for share` | Shared: others may also share-lock, but not update |
| `PESSIMISTIC_FORCE_INCREMENT` | write lock + version increment | Exclusive lock and bump `@Version` |

`PESSIMISTIC_READ` is for "nobody may change this row while I base a decision on it", where several readers may hold it at once. If two transactions both share-lock a row and then both try to update it, each waits for the other: a deadlock. When you intend to write, take the write lock from the start. `PESSIMISTIC_FORCE_INCREMENT` combines both mechanisms so that optimistic readers elsewhere also notice the change.

### Timeouts and not waiting

By default, a blocked transaction waits indefinitely (or until PostgreSQL's `lock_timeout`, which is off by default). Set a timeout so that a stuck holder produces an error instead of a pile-up:

```java
@Lock(LockModeType.PESSIMISTIC_WRITE)
@QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "2000"))
@Query("select p from Product p where p.id = :id")
Optional<Product> findByIdForUpdate(@Param("id") Long id);
```

On PostgreSQL, Hibernate applies a positive timeout by setting `lock_timeout` for the statement. A value of `0` means "do not wait", rendered with `nowait`, which fails immediately if the row is locked. A timeout surfaces as `jakarta.persistence.LockTimeoutException` or `PessimisticLockException` (in Spring, `PessimisticLockingFailureException` or `CannotAcquireLockException`).

Hibernate 6 also supports `skip locked` — the special timeout value `-2` (`LockOptions.SKIP_LOCKED`) — which returns only rows nobody has locked. That is the standard way to build a job queue on a table: several workers each run `select ... where status = 'READY' order by id limit 10 for update skip locked` and get disjoint batches without blocking each other ([[c7-nowait-skip-locked]]).

### Deadlocks and lock ordering

A transfer between two accounts locks two rows. If one transaction transfers A→B and locks A then B, while another transfers B→A and locks B then A, each can hold one lock and wait for the other. PostgreSQL detects the cycle after `deadlock_timeout` (1 second by default) and aborts one transaction with SQLSTATE 40P01. Prevent it with a **lock ordering** rule — always lock rows in a fixed order, such as ascending id — and still be prepared to retry the aborted transaction ([[c7-lock-ordering]], [[c7-deadlock-detection]]):

```java title="TransferService.java"
@Transactional
public void transfer(long fromId, long toId, BigDecimal amount) {
    long first = Math.min(fromId, toId), second = Math.max(fromId, toId);
    Account a = accounts.findByIdForUpdate(first).orElseThrow();
    Account b = accounts.findByIdForUpdate(second).orElseThrow();
    Account from = a.getId() == fromId ? a : b;
    Account to = from == a ? b : a;
    from.withdraw(amount);
    to.deposit(amount);
}
```

Lock only the root entity by id. A locking query with joins makes the database lock rows in every joined table (PostgreSQL also refuses `for update` on the nullable side of an outer join), and Hibernate may not apply the lock to rows loaded later by lazy loading or secondary queries.

### The third option: let the database do the arithmetic

Often neither lock is needed. If the update can be expressed as one statement whose `WHERE` clause contains the business rule, the database does the read, check and write atomically:

```java
@Modifying
@Query("update Product p set p.stock = p.stock - :qty where p.id = :id and p.stock >= :qty")
int removeStockAtomically(@Param("id") Long id, @Param("qty") int qty);
```

A return value of 1 means success, 0 means "insufficient stock or no such product". Concurrent calls serialize briefly on the row lock that the `UPDATE` itself takes, and under `READ COMMITTED` the second call re-checks `stock >= :qty` against the committed value. This is the fastest and most contention-tolerant approach for counters and stock — at the cost of bypassing the entity (no callbacks, no automatic version increment, a stale entity if one is loaded in the same persistence context).

## Choosing a strategy

| | Optimistic (`@Version`) | Pessimistic (`FOR UPDATE`) | Atomic `UPDATE` |
|---|---|---|---|
| Locks while reading | None | Row lock until commit | Row lock for one statement |
| Conflict outcome | Exception, then retry or ask user | Second transaction waits | Second statement re-checks |
| Contention it suits | Low | High, short transactions | High, simple arithmetic |
| Works across HTTP requests | Yes, the version travels | No | Not applicable |
| Main risks | Retry storms, conflict UX | Waiting, deadlocks, pool exhaustion | Bypasses entity logic |

A good default is `@Version` on every entity that more than one user or process can update — it costs one integer column and turns silent lost updates into explicit errors. Add pessimistic locks for short critical sections with real contention, and atomic updates for counters. Raising the isolation level to `REPEATABLE_READ` or `SERIALIZABLE` is another way to stop lost updates on PostgreSQL (the second writer gets a serialization error), but it applies to the whole transaction and requires the same retry design as optimistic locking.

## How it works internally

For a versioned entity, Hibernate's entity persister builds its `UPDATE` and `DELETE` statements with an extra `and version = ?` predicate and binds the version from the loaded snapshot; the new version comes from the attribute's `VersionJavaType` (increment for numbers, current time for temporal types). After executing the statement inside the flush, Hibernate checks the JDBC row count; a mismatch raises `StaleObjectStateException`, which the JPA layer converts to `OptimisticLockException` and Spring's exception translation to `ObjectOptimisticLockingFailureException`. With JDBC batching enabled, row counts are checked per batch statement in the same way ([[c8-jdbc-batching]]).

For pessimistic modes, Hibernate passes `LockOptions` to the dialect, which appends the locking clause (`for update`, `for share`, `nowait`, `skip locked`, with `of <alias>` when joins are present) and, for timeouts on PostgreSQL, sets `lock_timeout` around the statement. If the entity is already in the persistence context unlocked, `em.lock(entity, mode)` issues a separate locking `select` by id to upgrade it.

## In real systems

Most teams put `@Version` on aggregate roots by default and expose the version in their API as an `ETag` or a `version` field, so concurrent edits from two browser tabs produce a 409 instead of data loss. Background jobs that update the same rows as user traffic catch `OptimisticLockingFailureException` and retry with backoff. Inventory, wallet balances and seat reservations use atomic conditional updates where possible and short pessimistic locks where the logic is too complex for one statement, always with a lock timeout. Work queues in PostgreSQL use `for update skip locked`. Monitoring watches for lock waits and deadlocks (`pg_locks`, `log_lock_waits`) because they show where contention is growing ([[c7-lock-monitoring]]).

## Common mistakes

- **No `@Version` on concurrently edited entities.** Lost updates are silent. Add the column.
- **Retrying inside the same transaction or with the stale object.** Retry from outside the transactional method and reload.
- **Assuming the version protects bulk updates.** `@Modifying` queries skip it unless you increment it yourself.
- **Loading fresh in a `PUT` and ignoring the client's version.** The check passes against the current version and the user overwrites changes they never saw.
- **Pessimistic lock outside a transaction, or across a remote call.** The first gives no protection; the second makes everyone wait for the remote service.
- **Locking rows in inconsistent order.** Deadlocks under load. Sort by id before locking.
- **No lock timeout.** One stuck transaction blocks every request for that row until connections run out.
- **Timestamp versions.** Equal values within clock resolution and skew between nodes. Use a number.

## Interview perspective

**"How does optimistic locking work in JPA?"** A `@Version` column; Hibernate adds `where version = ?` to updates and increments it; zero rows updated raises `OptimisticLockException`. No locks are held while the user thinks. Follow-up: where does the exception appear? At flush, usually at commit.

**"How do you handle `OptimisticLockException`?"** Distinguish retry-safe operations (reload in a new transaction, re-validate, bounded retries with jitter) from user edits (return 409 and let the user reconcile). Mention the self-invocation trap for retry loops.

**"Optimistic or pessimistic?"** Low contention and long think time favour optimistic; high contention with short critical sections favours pessimistic; simple arithmetic favours an atomic update. A strong answer names the costs: retry storms versus waiting and deadlocks.

**"What does `PESSIMISTIC_WRITE` do on PostgreSQL?"** A `select ... for update` (or `for no key update`, depending on version), held until the transaction ends; set a lock timeout; order locks to avoid deadlocks; `skip locked` for queues.

## Practice

1. Add `@Version` to an `Invoice` entity and write the SQL Hibernate sends when two transactions approve the same invoice concurrently. Which one fails, and where does the exception surface in a Spring service?
2. Implement `PUT /invoices/{id}` that uses `If-Match` and returns 412 on a version mismatch. Explain why the `@Version` check alone is not enough when the handler loads the invoice fresh.
3. A flash sale sells one product to thousands of buyers per second and uses optimistic locking with three retries. Predict what happens, then redesign it two ways.
4. Write a job-queue worker using `PESSIMISTIC_WRITE` with `skip locked`. Explain why two workers never receive the same job.
5. Two transfers between accounts 7 and 9 run in opposite directions. Show the deadlock timeline without lock ordering and explain how sorting ids removes it.

```quiz
Q: Two transactions load the same `Product` at version 3 and both modify it. Transaction A commits first. What happens when B flushes?
- [ ] B's UPDATE waits for A and then overwrites A's change
- [ ] B's UPDATE succeeds and sets the version to 5
- [x] B's UPDATE matches zero rows and Hibernate throws an optimistic locking exception, so B rolls back
- [ ] Hibernate merges both changes field by field
> B's statement is `update ... where id = ? and version = 3`. After A's commit the row is at version 4, so nothing matches; Hibernate sees a row count of 0 and raises `StaleObjectStateException`, exposed as `OptimisticLockException` (Spring: `ObjectOptimisticLockingFailureException`). Overwriting is exactly the lost update `@Version` prevents, and Hibernate never merges concurrent changes for you.
```

```quiz
Q: A service catches `OptimisticLockingFailureException` inside its own `@Transactional` method and calls the update logic again in a loop. Why does this not work?
- [ ] Optimistic locking exceptions cannot be caught
- [x] The transaction is already marked for rollback and the persistence context holds stale entities; each attempt needs a new transaction that reloads the row
- [ ] The loop needs a longer sleep between attempts
- [ ] Spring retries automatically, so the loop causes duplicate updates
> The failure happened at flush inside this transaction, which is now rollback-only, and the entities in its persistence context still carry the old version. Retrying inside it cannot commit. The retry belongs outside the transactional method, with each attempt calling another bean's `@Transactional` method that loads fresh data.
```

```quiz
Q: Which approach best handles thousands of concurrent "buy one unit" requests for the same product?
- [ ] Optimistic locking with unlimited retries
- [ ] `PESSIMISTIC_READ` on the product followed by an update
- [x] A single `update ... set stock = stock - 1 where id = ? and stock >= 1` and checking the row count
- [ ] Raising the isolation level to SERIALIZABLE without retries
> The atomic conditional update does the check and the write in one statement, holding the row lock only for that statement, with no retries. Unlimited optimistic retries create a retry storm; shared locks followed by updates deadlock when two readers both try to upgrade; SERIALIZABLE aborts conflicting transactions, which then need retries.
```

## Quick revision {#quick-revision}

- Lost update: two read-modify-write transactions, the second overwrites the first; READ COMMITTED does not stop it.
- `@Version`: Hibernate adds `and version = ?` to UPDATE/DELETE and increments it; 0 rows → `StaleObjectStateException` / `OptimisticLockException` / Spring `ObjectOptimisticLockingFailureException`.
- Check happens at flush (usually commit); unchecked, so the transaction rolls back.
- Use a numeric version; timestamps suffer from resolution and clock skew.
- Bulk `@Modifying` updates do not increment the version; changes to other entities do not version this one (use `OPTIMISTIC_FORCE_INCREMENT`).
- `merge` of a stale detached entity throws; the version travels over HTTP as a field or ETag.
- Retry: new transaction, reload, re-validate, bounded with jitter, loop outside the transactional bean, no external side effects inside.
- User edits: compare the client's version, return 409/412 instead of retrying.
- `PESSIMISTIC_WRITE` → PostgreSQL `for update` (some Hibernate 6 versions: `for no key update`); `PESSIMISTIC_READ` → `for share`; locks last until commit or rollback.
- Lock inside a short transaction, lock the root by id, set `jakarta.persistence.lock.timeout`; `0` = `nowait`, `skip locked` for queues.
- Prevent deadlocks with a fixed lock order; still retry 40P01.
- Atomic conditional UPDATE beats both locks for counters and stock.

## Key takeaways {#key-takeaways}

- Read-modify-write through JPA loses updates under concurrency unless something detects or prevents the conflict.
- A `@Version` column turns silent lost updates into explicit exceptions at almost no cost; add it to entities that can be edited concurrently.
- Optimistic locking detects conflicts; your design decides whether to retry automatically (reload in a new transaction) or ask the user.
- Pessimistic locks prevent conflicts by making others wait, so they need short transactions, timeouts and consistent lock ordering.
- When the change is simple arithmetic, a single conditional `UPDATE` is usually better than either kind of lock.
