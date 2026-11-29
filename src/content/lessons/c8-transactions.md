---
summary: In a Spring application a JPA transaction is opened and closed by @Transactional, and it decides when changes are flushed, when the database connection is held, and what is committed or rolled back. You will learn where to put transaction boundaries, how propagation and isolation behave with JPA, what readOnly really changes, and which exceptions roll back.
difficulty: intermediate
minutes: 75
objectives:
  - Explain how Spring's transaction proxy, the JpaTransactionManager and the persistence context work together during a @Transactional call
  - Place @Transactional at the right layer and debug boundaries that silently do nothing (self-invocation, private methods, wrong bean)
  - Choose a propagation setting and predict the outcome of REQUIRED, REQUIRES_NEW and NESTED, including UnexpectedRollbackException
  - Set an isolation level with JPA and explain what PostgreSQL does at each level
  - Explain what readOnly = true changes in Hibernate, the JDBC driver and the database
  - Predict whether a given exception commits or rolls back and configure rollbackFor and noRollbackFor
---

## Introduction

A checkout service reserves stock, creates an order, and records a payment. If the payment step fails, the stock reservation and the order must disappear too; a half-finished checkout is worse than none. The database already knows how to do this — a **transaction** groups statements so that they all commit or none do (see [[c7-transactions]]). The question for a Spring and JPA application is how the Java code tells the database where a transaction starts and ends, and how that interacts with Hibernate's habit of delaying SQL until it flushes.

The answer in nearly every Spring Boot codebase is one annotation:

```java title="CheckoutService.java"
@Service
public class CheckoutService {
    @Transactional
    public Order checkout(Long cartId) {
        // reserve stock, create order, record payment
    }
}
```

When another bean calls `checkout`, Spring begins a database transaction, binds a persistence context to it, runs the method, flushes Hibernate's pending changes, and commits — or, if the method throws a runtime exception, rolls everything back. Every entity you load inside the method is managed by that one persistence context, so changes to them are written automatically at commit.

That much is easy. The difficulty is in the details that make the annotation silently not apply, or apply differently from what the code suggests: calling the method from the same class, putting it on a `private` method, catching an exception that had already marked the transaction for rollback, throwing a checked exception that commits, or starting a "new" transaction that commits while its caller rolls back. This lesson explains the mechanism first, then each of those decisions: boundaries, propagation and isolation, read-only transactions, and rollback rules.

## Before you start

- **Database transactions and isolation** — commit, rollback, and what isolation levels prevent. See [[c7-transactions]] and [[c7-isolation-levels]].
- **The persistence context and flushing** — that Hibernate tracks loaded entities and sends SQL at flush time. See [[c8-persistence-context]] and [[c8-flush-modes]].
- **Spring AOP proxies** — that `@Transactional` works because Spring wraps your bean in a proxy. See [[c5-transactional-as-aop]] and [[c5-aop]].
- **Connection pooling** — that a transaction holds one pooled connection for its whole duration. See [[c7-connection-pooling]].

Examples target Spring Boot 3 (Spring Framework 6), Hibernate 6 and PostgreSQL 16. Code that needs a database is shown with the SQL and log lines it produces and was not run for this page. The proxy model is a complete Java program whose output is real.

## The intuition

Picture the transaction as a shopping basket at a till. `@Transactional` hands you a basket when you walk in (begin). Everything you pick up goes into the basket, not out of the door (changes are pending, not committed). At the till you either pay for everything (commit) or abandon the basket and every item goes back on the shelf (rollback). The persistence context is the list of what is in the basket and what state each item was in when you picked it up.

Spring's proxy is the shop assistant at the door. It only hands out baskets to people who come in through the door — a call that arrives through the proxy. Code that is already inside the shop and calls another of its own methods never passes the door again, so no new basket rules apply. That single picture explains self-invocation, the most common reason `@Transactional` "does nothing".

The analogy is imperfect in one way: a database transaction does more than hold changes. It also holds a connection and, depending on the statements and isolation level, row locks and a snapshot of the data. Those are why transactions should be short.

## How a @Transactional call runs

Three Spring components cooperate:

- The **transaction proxy** wraps your bean. On each call to a `@Transactional` method it reads the annotation's attributes and asks a transaction manager to begin, commit or roll back.
- The **`JpaTransactionManager`** (auto-configured by Spring Boot when JPA is on the classpath) creates an `EntityManager`, starts a transaction on it (which takes a JDBC connection from the pool and turns off auto-commit), and binds both to the current thread.
- The **shared `EntityManager`** that repositories and services inject is a proxy too. On every call it looks up the `EntityManager` bound to the current thread's transaction, so every repository in the method uses the same persistence context.

```mermaid title="A @Transactional call through the proxy"
sequenceDiagram
  participant C as Controller
  participant P as Transaction proxy
  participant TM as JpaTransactionManager
  participant S as CheckoutService
  participant DB as Database
  C->>P: checkout(7)
  P->>TM: getTransaction(REQUIRED)
  TM->>DB: take connection, BEGIN
  P->>S: checkout(7)
  S->>DB: SELECTs (entities now managed)
  S-->>P: return normally
  P->>TM: commit()
  TM->>DB: flush INSERT/UPDATE, COMMIT
  TM->>TM: close EntityManager, return connection
  P-->>C: Order
```

Notice where the writes happen: changes made to managed entities inside the method are not sent when you make them, but at flush, which the commit triggers (or earlier, before a query that needs them). That is why a constraint violation often surfaces as an exception *from the proxy* after your method's last line, not from the line that set the bad value. If you need the error inside the method — to translate it into a domain exception, say — call `flush()` explicitly.

### A model of the proxy you can run

Spring's real interceptor is more elaborate, but its core is this: begin, invoke the target, commit on normal return, decide on exception. The model below uses a JDK dynamic proxy to show two behaviours from this lesson: the default rollback rule, and the fact that an internal call (`audit()` called from `placeOrder()`) never passes through the proxy.

```java title="TxProxyDemo.java"
import java.lang.reflect.*;

public class TxProxyDemo {
    interface OrderService {
        void placeOrder(boolean failChecked) throws Exception;
        void audit();
    }

    static class OrderServiceImpl implements OrderService {
        public void placeOrder(boolean failChecked) throws Exception {
            System.out.println("  placeOrder body runs");
            audit(); // self-invocation: 'this' is the real object, not the proxy
            if (failChecked) throw new Exception("payment declined");
            throw new IllegalStateException("out of stock");
        }
        public void audit() { System.out.println("  audit body runs"); }
    }

    // A tiny stand-in for Spring's TransactionInterceptor
    static OrderService transactional(OrderService target) {
        return (OrderService) Proxy.newProxyInstance(
            OrderService.class.getClassLoader(), new Class<?>[] {OrderService.class},
            (proxy, method, args) -> {
                System.out.println("BEGIN (" + method.getName() + ")");
                try {
                    Object result = method.invoke(target, args);
                    System.out.println("COMMIT");
                    return result;
                } catch (InvocationTargetException e) {
                    Throwable ex = e.getCause();
                    boolean rollback = ex instanceof RuntimeException || ex instanceof Error;
                    System.out.println((rollback ? "ROLLBACK" : "COMMIT")
                        + " after " + ex.getClass().getSimpleName());
                    throw ex;
                }
            });
    }

    public static void main(String[] args) {
        OrderService service = transactional(new OrderServiceImpl());
        for (boolean checked : new boolean[] {false, true}) {
            try {
                service.placeOrder(checked);
            } catch (Exception e) {
                System.out.println("caller sees: " + e.getMessage());
            }
        }
    }
}
```

```output
BEGIN (placeOrder)
  placeOrder body runs
  audit body runs
ROLLBACK after IllegalStateException
caller sees: out of stock
BEGIN (placeOrder)
  placeOrder body runs
  audit body runs
COMMIT after Exception
caller sees: payment declined
```

`BEGIN` appears once per external call: `audit()` ran, but no `BEGIN (audit)` was printed, because inside `placeOrder` the call goes to `this`, the plain object. And the second run commits even though the method failed, because `Exception` is checked. Both behaviours are exactly Spring's defaults; the sections below explain them.

## @Transactional Boundaries {#c8-transactional-boundaries}

A **transaction boundary** is the point in the code where a transaction begins and the point where it ends. With declarative transactions, the boundary is the entry and exit of the outermost `@Transactional` method in a call chain. Choosing where that is — and making sure it actually takes effect — is the most consequential transaction decision in a Spring application.

### Put it on the service method that owns the use case

The boundary should wrap exactly one business operation: everything that must succeed or fail together, and nothing more. In a layered application that is a **service method** — `checkout`, `transferFunds`, `approveInvoice`.

Putting it lower, on repositories only, is too narrow. Each repository call then commits independently (Spring Data repositories carry their own `@Transactional`, as [[c8-repository-transactions]] explains), so if `orders.save()` commits and `payments.save()` then fails, you have an order with no payment. It also ends the persistence context after each call, so lazy associations of the returned entities can no longer load: [[c8-lazy-initialization-exception]].

Putting it higher, on a controller or around the whole web request, is too wide. The transaction — and its pooled connection, and any row locks — is then held while the request parses JSON, calls other services and renders the response. A pool of 10 connections then supports far fewer concurrent requests than it should, and lock waits grow. Keep remote HTTP calls, message publishing and slow computation *outside* the transaction: do them before it starts, or after it commits (for example with `@TransactionalEventListener(phase = AFTER_COMMIT)`, which runs only once the commit has succeeded).

```java title="Good boundary: one use case, no remote calls inside"
@Service
public class TransferService {
    private final AccountRepository accounts;
    private final FraudClient fraud;
    TransferService(AccountRepository accounts, FraudClient fraud) {
        this.accounts = accounts; this.fraud = fraud;
    }

    public void transfer(long from, long to, BigDecimal amount) {
        fraud.check(from, to, amount);        // remote call: no transaction held
        doTransfer(from, to, amount);         // WRONG: self-invocation, see below
    }

    @Transactional
    public void doTransfer(long from, long to, BigDecimal amount) {
        Account a = accounts.findById(from).orElseThrow();
        Account b = accounts.findById(to).orElseThrow();
        a.withdraw(amount);
        b.deposit(amount);
        // no save() needed: both accounts are managed; dirty checking writes them
    }
}
```

The intent is right — fraud check outside, money movement inside — but the code has the classic bug the next subsection explains.

### When @Transactional silently does nothing

Because the annotation is applied by a proxy, it only works when a call passes through the proxy. Four situations bypass it, and none of them produces an error:

1. **Self-invocation.** `transfer` calls `doTransfer` on `this`, the target object, so no transaction starts. The fix is to move `doTransfer` to another bean (often the cleanest design), inject the bean into itself lazily, or use `TransactionTemplate` programmatically:

   ```java
   private final TransactionTemplate tx;   // injected, built from the transaction manager

   public void transfer(long from, long to, BigDecimal amount) {
       fraud.check(from, to, amount);
       tx.executeWithoutResult(status -> doTransfer(from, to, amount));
   }
   ```

2. **Private methods.** A proxy cannot intercept a `private` method. Since Spring Framework 6.0, protected and package-private methods *are* intercepted with class-based (CGLIB) proxies, which Spring Boot uses by default; earlier versions required `public`.
3. **Objects Spring did not create.** `new CheckoutService()` produces a plain object with no proxy.
4. **`final` methods or classes** with class-based proxies, since CGLIB works by subclassing ([[c5-final-methods-aop]]).

Annotating the class applies the default to all its methods; a method annotation overrides the class one. Prefer annotating the class `org.springframework.transaction.annotation.Transactional` rather than `jakarta.transaction.Transactional`: Spring honours both, but only Spring's has `readOnly`, `propagation`, `isolation` and `timeout`.

> [!TIP] Check that a transaction is active
> When a boundary looks suspicious, log `TransactionSynchronizationManager.isActualTransactionActive()` inside the method, or set `logging.level.org.springframework.orm.jpa.JpaTransactionManager=DEBUG` and look for `Creating new transaction with name [...]`. No log line means no transaction.

### Lazy loading and the end of the boundary

When the outermost transactional method returns, the persistence context closes. Entities returned from it are detached, and touching an uninitialized lazy association throws `LazyInitializationException`. Spring Boot enables Open Session in View by default, which keeps the persistence context open for the whole web request and hides this ([[c8-open-session-in-view]]); many teams disable it (`spring.jpa.open-in-view=false`) and instead fetch what the response needs inside the transaction, with a fetch join or by mapping to a DTO before returning.

## Propagation and Isolation with JPA {#c8-propagation-isolation}

Two `@Transactional` attributes control how a transaction relates to others. **Propagation** decides what happens when a transactional method is called while a transaction may already be active: join it, start a separate one, or refuse. **Isolation** decides how much of other concurrent transactions' work this one can see.

### Propagation

| Setting | Existing transaction | No transaction |
|---|---|---|
| `REQUIRED` (default) | Join it | Start one |
| `REQUIRES_NEW` | Suspend it, start an independent one | Start one |
| `NESTED` | Run inside it with a savepoint | Start one |
| `SUPPORTS` | Join it | Run without |
| `MANDATORY` | Join it | Throw `IllegalTransactionStateException` |
| `NOT_SUPPORTED` | Suspend it, run without | Run without |
| `NEVER` | Throw | Run without |

**`REQUIRED`** means all participating methods share one physical transaction and one persistence context. That has a consequence people trip over. If an inner `REQUIRED` method throws a runtime exception, the interceptor marks the *shared* transaction **rollback-only** as the exception passes through. If the outer method catches the exception and returns normally, Spring tries to commit, finds the rollback-only flag, rolls back anyway, and throws `UnexpectedRollbackException` to the outer caller:

```java title="Catching an inner failure does not save the transaction"
@Transactional
public void importAll(List<Row> rows) {
    for (Row r : rows) {
        try {
            rowImporter.importRow(r);   // @Transactional (REQUIRED), throws for bad rows
        } catch (InvalidRowException e) {
            log.warn("skipped {}", r);  // looks handled...
        }
    }
}   // ...but commit fails: UnexpectedRollbackException, nothing imported
```

The inner and outer methods are one transaction; one part failed, so the whole is doomed. If skipping bad rows is the intent, the inner call must have its own transaction (`REQUIRES_NEW`), or the validation must happen without throwing through a transactional proxy.

**`REQUIRES_NEW`** suspends the caller's transaction and starts a completely separate one, with its own connection and its own persistence context. It commits or rolls back independently. The classic use is an audit or failure log that must survive the business transaction's rollback. Three costs follow. While the inner transaction runs, the thread holds *two* connections, so under load a pool can deadlock with every thread waiting for a second connection that no other thread will release. Entities from the outer persistence context are not managed in the inner one, so passing an entity in and modifying it does nothing; pass ids. And if the inner transaction updates a row the suspended outer one has locked, the inner one waits for a lock that its own thread holds — a self-deadlock until a lock timeout.

**`NESTED`** uses a JDBC savepoint: rolling back the inner part returns to the savepoint while the outer transaction continues. With JPA this is unreliable, because rolling back a savepoint undoes the SQL but not the persistence context — the Java objects still contain the rolled-back changes, and Hibernate may write them again at the next flush. `JpaTransactionManager` supports savepoints only for plain JDBC access in the same transaction. Avoid `NESTED` with JPA entities.

`SUPPORTS`, `MANDATORY`, `NOT_SUPPORTED` and `NEVER` are less common. `MANDATORY` is a useful assertion on a method that must only ever be called as part of a larger transaction, such as a domain operation that would be unsafe on its own.

### Isolation

The isolation level is the database's guarantee about which concurrent changes a transaction can observe ([[c7-isolation-levels]]). `@Transactional(isolation = Isolation.REPEATABLE_READ)` asks for one. `Isolation.DEFAULT`, the default, means "use the database's default", which for PostgreSQL is `READ COMMITTED`.

With `JpaTransactionManager`, a non-default isolation needs a JPA dialect that can set it on the connection; Spring Boot uses `HibernateJpaDialect`, which can. It sets the level on the JDBC connection when the transaction starts and resets it when the connection is returned to the pool. Isolation only applies when a transaction *starts*: a method with `REPEATABLE_READ` that joins an existing `REQUIRED` transaction runs at the outer transaction's level (Spring can reject this mismatch if `validateExistingTransaction` is enabled on the transaction manager).

What the levels mean on PostgreSQL 16, briefly:

| Level | Each statement sees | Concurrent update of a row you also update |
|---|---|---|
| `READ COMMITTED` | Data committed before that statement began | Waits, then proceeds against the new version |
| `REPEATABLE_READ` | One snapshot taken at the first statement | Fails with a serialization error (SQLSTATE 40001) |
| `SERIALIZABLE` | One snapshot, plus conflict detection | Fails with 40001 if the result could not occur serially |

At `REPEATABLE_READ` and `SERIALIZABLE`, PostgreSQL may abort a transaction, and the correct response is to retry the whole transaction from the start ([[c7-retry-serialization]]). With JPA, retry means a new transaction with a fresh persistence context — never retry inside the failed one.

JPA adds its own layer on top. The persistence context's identity map means that re-reading an entity you already loaded returns the cached object, not the new database state, so within one context you get something like repeatable reads for entities regardless of isolation level. That is not the same as database isolation: a JPQL aggregate query still sees whatever the isolation level allows. For lost updates, the usual JPA tool is not a higher isolation level but optimistic locking with `@Version` ([[c8-optimistic-locking]]).

## readOnly Transactions {#c8-readonly-transactions}

`@Transactional(readOnly = true)` declares that a transaction will not modify data. It is a hint passed to every layer below Spring, and each layer may use it to do less work. It is not, by itself, a security guarantee that no write can happen.

Here is what it changes in a Spring Boot 3 / Hibernate 6 / PostgreSQL stack:

- **Hibernate session.** Spring's `HibernateJpaDialect` sets the session's flush mode to `MANUAL`, so Hibernate never flushes automatically, and (since Spring 5.1) sets the session to default read-only. Read-only entities are loaded without a **snapshot** — the copy of loaded state Hibernate keeps for dirty checking ([[c8-snapshots]]) — which roughly halves the memory per loaded entity and removes the dirty-checking pass at the end. Changes you make to entities are simply not written.
- **JDBC connection.** Spring calls `Connection.setReadOnly(true)` on the connection for the transaction's duration. What happens next is up to the driver. The PostgreSQL JDBC driver by default turns this into a read-only database transaction, in which PostgreSQL rejects writes with `ERROR: cannot execute UPDATE in a read-only transaction`.
- **Routing.** Applications that use a routing `DataSource` can send read-only transactions to a read replica by checking `TransactionSynchronizationManager.isCurrentTransactionReadOnly()`. That is application code, not something Spring does automatically.

So the benefits are lower memory and CPU for large reads, an early error if code writes where it should not, and a hook for replica routing. Spring Data's `SimpleJpaRepository` already marks its read methods `readOnly = true` for this reason.

```java title="ReportService.java"
@Service
@Transactional(readOnly = true)          // default for all methods in this class
public class ReportService {
    private final OrderRepository orders;
    ReportService(OrderRepository orders) { this.orders = orders; }

    public List<OrderRow> recentOrders(Long customerId) {
        return orders.findByCustomerId(customerId);
    }

    @Transactional                          // overrides: this one writes
    public void markExported(List<Long> ids) {
        orders.markExported(ids);
    }
}
```

Two points need care. First, `readOnly` is decided when the transaction starts. A `readOnly = true` method that joins an existing read-write transaction runs read-write; a read-write `REQUIRED` method called from inside a read-only transaction joins the read-only one, and its entity changes are silently not flushed (or fail at the database). Second, the read-only flag does not stop explicit write statements Hibernate executes immediately — a `@Modifying` query is sent regardless of flush mode, and only the database's read-only transaction stops it.

> [!NOTE] Read-only versus no transaction
> A query can also run with no transaction at all. Then each statement auto-commits separately, lazy loading fails after the repository call returns (unless Open Session in View is on), and consecutive queries may see different committed states. A read-only transaction gives one persistence context and one connection across the method, which is what most read use cases want.

## Rollback Rules and Checked Exceptions {#c8-rollback-rules}

A **rollback rule** decides, when an exception leaves a `@Transactional` method, whether the transaction is rolled back or committed. Spring's default rule is: **roll back on unchecked exceptions (`RuntimeException` and its subclasses) and on `Error`; commit on checked exceptions.** The model program earlier shows both paths.

The default comes from the EJB tradition, where a checked exception was considered an expected business outcome ("insufficient funds") that the caller would handle, and so the work done so far was kept. In practice it surprises people more than any other transaction rule, because a method that fails with a checked exception commits whatever it wrote before failing:

```java title="A checked exception that commits"
@Transactional
public void placeOrder(OrderRequest req) throws PaymentDeclinedException {
    Order order = orders.save(Order.from(req));   // INSERT pending until flush
    payments.charge(order);                        // throws checked PaymentDeclinedException
}
// The proxy commits: the order row is written although payment failed.
```

There are three ways to fix this, in order of preference.

**Use unchecked exceptions for failures that should undo the work.** Modern Spring code mostly does: `PaymentDeclinedException extends RuntimeException`. The default rule then does the right thing.

**Declare the rule on the method or class.** `rollbackFor` adds exception types that roll back; `noRollbackFor` adds types that commit despite being unchecked:

```java
@Transactional(rollbackFor = PaymentDeclinedException.class)
public void placeOrder(OrderRequest req) throws PaymentDeclinedException { ... }

@Transactional(noRollbackFor = DuplicateNotificationException.class)
public void notifyCustomer(Long orderId) { ... }
```

Rules match the thrown type and its subclasses; when several rules match, the one whose type is closest in the hierarchy wins. `rollbackFor = Exception.class` makes every exception roll back for that method.

**Change the default globally.** Spring Framework 6.2 added `@EnableTransactionManagement(rollbackOn = RollbackOn.ALL_EXCEPTIONS)`, which makes checked exceptions roll back everywhere unless a rule says otherwise. On earlier versions the option does not exist.

### Exceptions that never reach the proxy

The rules only see exceptions that propagate out of the method through the proxy. Catching and logging an exception inside the method hides it: the method returns normally and the transaction commits whatever was flushed or pending. If you catch, either rethrow, or mark the transaction explicitly:

```java
try {
    payments.charge(order);
} catch (PaymentDeclinedException e) {
    TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
    return OrderResult.declined();
}
```

The opposite case is the `UnexpectedRollbackException` described under propagation: an inner `REQUIRED` method already marked the shared transaction rollback-only, so the outer method's normal return still rolls back.

### Rollback and the persistence context

A rollback undoes the database changes, but not the Java objects. After a rollback, entities you held still contain the values you set, their generated ids may be filled in for rows that no longer exist, and `@Version` fields may have been incremented in memory. Do not reuse entities across a rolled-back transaction; reload them in a new one. Spring closes the `EntityManager` on rollback, so the next transaction starts clean.

Finally, Spring wraps database errors in its `DataAccessException` hierarchy, which is unchecked. So a constraint violation at flush — `DataIntegrityViolationException` — rolls back by default, as you would want.

## How it works internally

`@EnableTransactionManagement` (auto-applied by Spring Boot) registers a `BeanFactoryTransactionAttributeSourceAdvisor`. For each bean with `@Transactional` methods it creates a proxy whose advice is the `TransactionInterceptor`. On each call, the interceptor:

1. Resolves the `TransactionAttribute` for the method (propagation, isolation, timeout, readOnly, rollback rules).
2. Calls `PlatformTransactionManager.getTransaction(attribute)`. `JpaTransactionManager` checks the thread-bound `EntityManagerHolder`: if a transaction exists, it applies the propagation rule; if not, it creates an `EntityManager`, begins its transaction (through `HibernateJpaDialect`, which applies isolation, readOnly and timeout to the session and JDBC connection) and binds the holder to the thread via `TransactionSynchronizationManager`.
3. Invokes the target method.
4. On return, calls `commit`, which flushes the persistence context, commits the JDBC transaction, runs `afterCommit` synchronizations (where `@TransactionalEventListener(AFTER_COMMIT)` listeners fire), closes the `EntityManager` and returns the connection to the pool.
5. On exception, evaluates the rollback rules and calls `rollback` or `commit`, then rethrows.

Transaction state lives in `ThreadLocal`s, which is why a transaction does not follow work onto another thread: code inside `CompletableFuture.supplyAsync` or an `@Async` method runs outside the caller's transaction.

## In real systems

Production services usually settle on these conventions: `@Transactional(readOnly = true)` at class level on query services and `@Transactional` on each writing method; transaction boundaries on application-service methods that correspond to one use case; no remote calls or message sends inside transactions, with side effects published after commit or through a transactional outbox table written in the same transaction; Open Session in View disabled; and a `spring.transaction.default-timeout` or per-method `timeout` so a stuck transaction cannot hold a connection forever.

When something goes wrong, the symptoms are recognisable. Connection-pool exhaustion (`Connection is not available, request timed out`) usually means long transactions or `REQUIRES_NEW` holding two connections per thread ([[c8-connection-leak-symptoms]]). `UnexpectedRollbackException` means a caught inner failure. Data that "did not save" usually means self-invocation or a read-only transaction. PostgreSQL's `pg_stat_activity` showing sessions `idle in transaction` points at code holding a transaction open while doing something else ([[c7-long-transactions]]).

## Trade-offs and alternatives

Declarative transactions keep business code free of begin/commit plumbing and make the boundary visible in the signature. Their cost is that they are invisible in the call: whether a transaction applies depends on proxying, which is why the silent failures above exist.

`TransactionTemplate` is the programmatic alternative: explicit, immune to self-invocation, and useful for a short transaction inside a longer method or for retry loops that need a fresh transaction per attempt. For work spanning services or message brokers, a database transaction cannot help; the outbox pattern and idempotent consumers are the usual answer, not distributed (XA) transactions.

## Common mistakes

- **Self-invocation.** Calling a `@Transactional` method from the same class bypasses the proxy. Move it to another bean or use `TransactionTemplate`.
- **Assuming checked exceptions roll back.** They commit by default. Use unchecked exceptions or `rollbackFor`.
- **Catching an exception from an inner transactional call and continuing.** The shared transaction is already rollback-only; you get `UnexpectedRollbackException`.
- **Remote calls inside a transaction.** The connection and locks are held for the network round trip. Call before or after.
- **`REQUIRES_NEW` everywhere.** Two connections per thread can exhaust the pool, and entities do not cross the boundary.
- **Expecting `readOnly` on an inner method to protect it.** Read-only only applies when the transaction starts.
- **Reusing entities after a rollback.** Their in-memory state no longer matches the database; reload.

## Interview perspective

**"Where do you put `@Transactional`?"** On the service method that represents one business operation; not on controllers (too wide, holds connections) and not only on repositories (each call commits separately). Mention proxy limitations.

**"Why might `@Transactional` not work?"** Self-invocation, private methods, `final` methods with CGLIB, objects not managed by Spring, or the wrong annotation package. A strong candidate also mentions the Spring 6 change for protected and package-private methods.

**"What is the default rollback behaviour?"** Runtime exceptions and errors roll back; checked exceptions commit; customise with `rollbackFor`/`noRollbackFor`. Follow-up: what if you catch the exception? Then no rollback, unless you call `setRollbackOnly()`.

**"REQUIRED vs REQUIRES_NEW?"** Shared transaction and persistence context versus a suspended outer transaction and a separate one with its own connection. Follow-ups: `UnexpectedRollbackException`, pool deadlock, audit logging.

**"What does `readOnly = true` do?"** Hibernate flush mode `MANUAL` and no snapshots, `Connection.setReadOnly(true)` so PostgreSQL can reject writes, and an optional routing hook. It is a hint, not a guarantee at every layer.

## Practice

1. A colleague's `OrderService.create()` calls `this.reserveStock()`, annotated `@Transactional(propagation = REQUIRES_NEW)`, expecting stock to be reserved in its own transaction. Explain what actually happens and give two fixes.
2. Write a service method that saves an order, calls a checked-exception payment client, and must roll back on payment failure. Give two different correct versions.
3. An import job uses a `REQUIRED` outer method calling a `REQUIRED` row importer in a loop and catches invalid-row exceptions. Predict the result for 100 rows of which one is invalid, then redesign it so valid rows are kept.
4. Explain why a `@Transactional(readOnly = true)` method that modifies a loaded entity does not write the change, and what would happen if it ran a `@Modifying` update query.
5. Two requests transfer money between the same two accounts at `READ COMMITTED`. Describe what can go wrong without locking, and which lesson's tools fix it.

```quiz
Q: An outer `@Transactional` method calls an inner `@Transactional` (REQUIRED) method on another bean, catches the `IllegalStateException` it throws, and returns normally. What happens?
- [ ] The outer transaction commits, because the exception was handled
- [ ] Only the inner method's changes are rolled back
- [x] The transaction rolls back and the caller receives `UnexpectedRollbackException`
- [ ] The inner method's changes commit and the outer ones roll back
> With REQUIRED both methods share one physical transaction. The exception passing through the inner proxy marked it rollback-only; catching it later cannot clear the flag, so the commit attempt rolls back and Spring reports `UnexpectedRollbackException`. Partial rollback of only the inner work would need a separate transaction (REQUIRES_NEW) or a savepoint.
```

```quiz
Q: A `@Transactional` method saves an entity and then throws `java.io.IOException`. No rollback rules are configured. What is the outcome?
- [x] The transaction commits, including the saved entity
- [ ] The transaction rolls back because an exception left the method
- [ ] Spring wraps the exception in a runtime exception and rolls back
- [ ] The behaviour depends on the isolation level
> By default Spring rolls back only for `RuntimeException` and `Error`. `IOException` is checked, so the proxy commits and then rethrows it. Use `rollbackFor = IOException.class`, an unchecked exception, or (from Spring Framework 6.2) the global `rollbackOn` setting.
```

```quiz
Q: Which statement about `@Transactional(readOnly = true)` with Hibernate 6 and PostgreSQL is accurate?
- [ ] It makes Spring reject any repository method whose name starts with `save`
- [x] It sets Hibernate's flush mode to MANUAL and marks the JDBC connection read-only, so changes are not flushed and PostgreSQL can reject writes
- [ ] It raises the isolation level to REPEATABLE READ
- [ ] It still applies if the method joins an existing read-write transaction
> Read-only is a hint applied when the transaction begins: Hibernate skips flushing and snapshots, and the driver can start a read-only database transaction. It does not inspect method names or change isolation, and a method that joins an existing transaction inherits that transaction's settings.
```

## Quick revision {#quick-revision}

- `@Transactional` works through a proxy; `JpaTransactionManager` binds one `EntityManager` and connection to the thread for the transaction.
- Writes to managed entities are flushed at commit (or before queries); call `flush()` to see constraint errors inside the method.
- Boundary = outermost `@Transactional` method; put it on the service method for one use case.
- Silent no-ops: self-invocation, private methods, `final` with CGLIB, `new`-created objects. Spring 6 intercepts protected and package-private methods with CGLIB.
- Keep remote calls and slow work outside transactions; use `AFTER_COMMIT` listeners or an outbox.
- REQUIRED shares the transaction; an inner runtime exception marks it rollback-only, causing `UnexpectedRollbackException` if caught.
- REQUIRES_NEW: separate transaction, connection and persistence context; pool and self-deadlock risks; pass ids.
- NESTED uses savepoints but does not roll back the persistence context; avoid with JPA.
- Isolation applies only when a transaction starts; PostgreSQL default is READ COMMITTED; REPEATABLE READ/SERIALIZABLE need retries on 40001.
- `readOnly`: flush mode MANUAL, no snapshots, `setReadOnly(true)` on the connection; decided at transaction start.
- Default rollback: unchecked and `Error` roll back, checked commit; `rollbackFor`, `noRollbackFor`, Spring 6.2 `rollbackOn`.
- Caught exceptions do not roll back unless you call `setRollbackOnly()`.
- After rollback, entities in memory are stale; reload.

## Key takeaways {#key-takeaways}

- A JPA transaction in Spring is a proxy-managed unit of work that owns one persistence context and one database connection from begin to commit.
- The boundary belongs on the service method that represents one business operation, and it must be reached through the proxy to take effect.
- REQUIRED joins and shares fate; REQUIRES_NEW isolates at the cost of a second connection and a separate persistence context; NESTED does not fit JPA.
- Isolation is the database's job; JPA adds identity-map caching, and lost updates are usually handled with `@Version`.
- `readOnly = true` is a performance and safety hint that every layer may use, applied when the transaction starts.
- Checked exceptions commit by default; make the rollback rule explicit whenever a failure must undo work.
