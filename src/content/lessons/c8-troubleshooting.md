---
summary: Most JPA and Hibernate incidents come down to a handful of exceptions and symptoms whose messages are cryptic until you know the entity lifecycle behind them. You will learn to see the SQL Hibernate really runs, decode detached, transient and stale-state exceptions, recognise connection leaks and pool exhaustion, and investigate a production query spike methodically.
difficulty: advanced
minutes: 70
objectives:
  - Configure logging, statistics and database-side tools to see the exact SQL, bind values and timings Hibernate produces
  - Explain the entity state behind "detached entity passed to persist" and TransientObjectException, and fix each at its cause
  - Explain when StaleObjectStateException is thrown and design a correct response to optimistic-lock conflicts
  - Recognise connection-leak and pool-exhaustion symptoms in HikariCP and trace them to long transactions, OSIV or unclosed resources
  - Investigate a production query spike from metrics to a specific query, plan and code change
---

## Introduction

JPA errors are famous for messages that describe the symptom in Hibernate's vocabulary rather than the bug in yours. "detached entity passed to persist". "object references an unsaved transient instance". "Row was updated or deleted by another transaction (or unsaved-value mapping was incorrect)". "Connection is not available, request timed out after 30000ms". Each points at a specific mismatch between what your code assumed and what Hibernate's entity lifecycle, transaction or connection pool actually did.

Troubleshooting JPA is therefore a skill with two halves. The first is **visibility**: seeing the SQL, the parameter values, the number of statements and how long they take, both in development and in production. The second is a **mental model of entity states** — transient, managed, detached, removed — sharp enough that each exception message translates into "this object was in that state when this operation needed another".

This lesson starts with visibility, then decodes the three classic lifecycle exceptions, then moves to the production-scale symptoms: leaking connections and sudden query spikes.

## Before you start

- **Entity lifecycle** — transient, managed, detached and removed, and which operations move between them. See [[c8-entity-lifecycle]] and [[c8-managed-detached-removed]].
- **persist, merge and save** — what each does and how Spring Data's `save` chooses. See [[c8-persist-merge-remove]] and [[c8-save-vs-managed-change]].
- **Cascades** — which operations propagate along associations. See [[c8-cascade-types]].
- **Optimistic locking** — `@Version` and how conflicts are detected. See [[c8-optimistic-locking]].
- **Connection pooling** — what HikariCP does and how a pool is sized. See [[c7-connection-pooling]].
- **EXPLAIN** — reading PostgreSQL query plans. See [[c7-explain]].

Examples target Spring Boot 3, Hibernate 6, HikariCP 5 and PostgreSQL 16. They need a database and were not run for this page; log lines and messages are quoted from those versions and may differ slightly in wording between minor releases.

## The intuition

Hibernate is a clerk who keeps a ledger: every object it has been introduced to in this session is written down with its id and its state at load time. Most errors are the clerk refusing an instruction that contradicts the ledger. "Persist this" — but it already has an id, so it must be a record from somewhere else (detached). "Save this order" — but it points at a customer the clerk has never heard of and was not told to save (transient). "Update row 42, version 7" — but the database says row 42 is at version 8 now (stale). And when the clerk keeps a phone line to the database open while waiting for something slow, every other clerk eventually waits for a line (pool exhaustion).

Reading the error correctly means asking: what state was this object in, according to the ledger, at the moment of the failing operation?

## Debugging Generated SQL {#c8-debug-generated-sql}

**Debugging generated SQL** means making Hibernate's SQL visible — the statement text, the values bound to its parameters, how many statements ran and how long each took — so that you reason about what the database actually did, not what the Java code suggests. Hibernate decides when to flush, how to join, how many queries to run for a lazy association and which columns to update; none of that is visible in the repository call.

### Statement text and bind values

The quick setting `spring.jpa.show-sql=true` prints statements to standard output, bypassing the logging framework, without parameter values. Use the logger categories instead:

```properties title="application-dev.properties"
logging.level.org.hibernate.SQL=DEBUG
logging.level.org.hibernate.orm.jdbc.bind=TRACE
spring.jpa.properties.hibernate.format_sql=true
spring.jpa.properties.hibernate.highlight_sql=true
```

`org.hibernate.SQL` logs each statement; `org.hibernate.orm.jdbc.bind` (the Hibernate 6 category; Hibernate 5 used `org.hibernate.type.descriptor.sql`) logs each bound value:

```output
DEBUG org.hibernate.SQL : select c1_0.id,c1_0.email from customer c1_0 where c1_0.email=?
TRACE org.hibernate.orm.jdbc.bind : binding parameter (1:VARCHAR) <- [ana@example.com]
```

Bind logging prints real data, including personal data, so keep it to development.

### Counts and timings

`spring.jpa.properties.hibernate.generate_statistics=true` makes Hibernate log a session summary — statements prepared, entities loaded, flushes, time spent — and exposes counters through `SessionFactory.getStatistics()` (see [[c8-hibernate-statistics]]). The summary at the end of a request is the quickest N+1 detector: "112 JDBC statements" for one page view is the answer before you read a single query. Hibernate can also log slow queries directly with `hibernate.log_slow_query=<milliseconds>` (Hibernate 6.2+), which writes statements above the threshold under the `org.hibernate.SQL_SLOW` category.

### Seeing what reaches the driver

Hibernate's logs show only Hibernate's statements. A JDBC proxy such as **p6spy** or **datasource-proxy** wraps the `DataSource` and logs every statement from every source — Hibernate, `JdbcTemplate`, Flyway — with values inlined and execution time (see [[c8-sql-logging-p6spy]]). It also shows JDBC batching as it really happens: if you configured `hibernate.jdbc.batch_size` but see one `INSERT` per round trip, an `IDENTITY` id generator is the usual reason (see [[c8-jdbc-batching]]).

### The database's view

In production, the database is the most reliable witness:

- **`log_min_duration_statement`** logs every statement slower than a threshold, with its duration.
- **`pg_stat_statements`** (an extension shipped with PostgreSQL) aggregates normalised statements: calls, total and mean time, rows. It answers "which queries cost the most overall?"
- **`auto_explain`** logs the plan of slow statements automatically.
- **`EXPLAIN (ANALYZE, BUFFERS)`** on a captured statement shows the plan and where time went (see [[c7-explain]]).

### Reading a log

When reading SQL logs, check four things: **how many** statements one operation produced (N+1 shows up as the same `select ... where x_id=?` repeated), **when** they appear (an `UPDATE` you did not write means dirty checking found a change — see [[c8-dirty-checking]]), **which columns** are selected (a 40-column entity load where three were needed suggests a projection), and **what values** are bound (a `null` where you expected an id often explains a missing row).

> [!TIP] Make Hibernate's queries traceable
> `spring.jpa.properties.hibernate.use_sql_comments=true` adds a comment with the originating HQL to each statement, and many teams add a request id to comments so a slow statement in `pg_stat_activity` can be tied back to an endpoint.

## detached entity passed to persist {#c8-detached-entity-passed-to-persist}

`org.hibernate.PersistentObjectException: detached entity passed to persist: com.shop.Customer` (wrapped by Spring as `InvalidDataAccessApiUsageException`) means `persist()` was called on an object that Hibernate considers **detached** — it represents a row that already exists, but the current persistence context is not managing it. `persist()` is defined only for **transient** objects: new instances with no database row. Persisting a detached object would mean inserting a row that already exists, so Hibernate refuses.

How does Hibernate decide an object is detached and not transient? Mostly by its **identifier**. For an entity with a generated id, a non-null id means "this came from the database". So the error usually appears in one of three situations.

**A new object with an id set by hand.** The client sent JSON with `"id": 42`, the code built a new entity from it, and called `persist`:

```java title="Cause 1"
Customer c = new Customer("ana@example.com");
c.setId(42L);          // id is @GeneratedValue
em.persist(c);         // PersistentObjectException: detached entity passed to persist
```

Fix: never copy client ids into new entities. For "create", ignore the id; for "update", load the entity by id and change it.

**A cascade reaching a detached child.** `Order` has `@ManyToOne(cascade = CascadeType.PERSIST) Customer customer`. A customer loaded in an earlier transaction (now detached) is attached to a new order, and the order is persisted. The cascade calls `persist` on the customer, which is detached:

```java title="Cause 2"
Customer customer = customerService.find(7L);   // loaded in another transaction
Order order = new Order(customer);
em.persist(order);  // cascade PERSIST to customer -> detached entity passed to persist
```

Fix: remove the cascade — `Customer` is another aggregate and an order must not create customers (see [[c8-aggregate-boundaries]]) — and reference the customer with `em.getReference(Customer.class, 7L)` or a customer loaded in the *same* transaction.

**A detached entity reused across transactions.** Objects held in a session, a cache or a static field between requests are detached in the next request. Passing them back into `persist` or into a cascading association fails.

Spring Data's `save()` avoids the first cause most of the time: it calls `persist` when `isNew()` is true — by default when the id is `null` (or a primitive id is 0) or, if the entity has a non-primitive `@Version`, when the version is `null` — and `merge` otherwise. Cascades, however, still call `persist` on associated objects.

> [!WARNING] merge() is not a universal fix
> Replacing `persist` with `merge` makes the error go away by copying the detached state onto a managed instance, which overwrites the row with whatever the detached copy held, including stale values. Since Hibernate 6.6, merging a detached entity with a generated id whose row does not exist throws an optimistic-lock exception instead of silently inserting it. Fix the state problem rather than switching operations blindly.

The diagnostic question is: *where did this object come from, and which transaction loaded it?* If the answer is "a previous request", "JSON" or "a cache", it is detached in this one.

## TransientObjectException {#c8-transient-object-exception}

`TransientObjectException` means that at flush time a **managed** entity refers to an entity that is still **transient** — new, never persisted — and Hibernate was not told to save it. In Hibernate 6 the usual concrete class is `TransientPropertyValueException`, with a message like:

```output
org.hibernate.TransientPropertyValueException: object references an unsaved transient instance
- save the transient instance before flushing : com.shop.Order.customer -> com.shop.Customer
```

Spring wraps it in `InvalidDataAccessApiUsageException`; when it occurs during commit you may see it inside an `IllegalStateException` too. The property path in the message (`Order.customer -> Customer`) tells you exactly which association holds the unsaved object.

Why does Hibernate refuse? To write the `orders` row, it needs a value for the `customer_id` foreign key. A transient `Customer` has no id and no row, so there is nothing to put there. Hibernate could insert the customer itself, but only if a cascade tells it that is intended; otherwise it treats the dangling reference as a bug, which it usually is.

```java title="Reproducing it"
@Transactional
public void placeOrder() {
    Customer customer = new Customer("new@example.com");  // transient, never persisted
    Order order = new Order(customer);                    // no cascade on Order.customer
    em.persist(order);
}   // flush at commit -> TransientPropertyValueException
```

There are three legitimate fixes, and choosing between them is a design decision:

1. **Persist the referenced entity first** when it is genuinely new and has an independent lifecycle: `em.persist(customer); em.persist(order);`. This is the right fix across aggregate boundaries.
2. **Add a cascade** when the referenced entity is owned by the referencing one — for example `Order.lines` with `cascade = CascadeType.ALL`. Adding `CascadeType.PERSIST` to `Order.customer` merely to silence the error is wrong: orders would then create customers.
3. **Reference an existing row** when you meant an existing entity but built a new object with only an id set: `em.getReference(Customer.class, id)` returns a managed proxy instead.

The third case is the most common in web applications. A request DTO carries `customerId: 7`; the code does `new Customer()` and `setId(7)`, attaches it, and persists the order. Depending on the mapping, Hibernate sees that hand-built object as transient or detached. Using `getReference` (or Spring Data's `getReferenceById`) avoids both errors without a `SELECT`.

A related symptom appears with a **bidirectional** association where only the inverse side was updated: `customer.getOrders().add(order)` without `order.setCustomer(customer)`. No exception, but `customer_id` is written as `null` because the owning side is `Order.customer` (see [[c8-owning-side-mappedby]] and [[c8-bidirectional-sync]]). Helper methods that set both sides prevent it.

> [!NOTE] Flush makes it appear far from the cause
> The exception is raised during flush, which may happen at commit or before an unrelated query, so the stack trace often points at a repository call or the end of a `@Transactional` method rather than the line that attached the transient object. Use the property path in the message to find the association, then search for where it is set.

## StaleObjectStateException {#c8-stale-object-state-exception}

`org.hibernate.StaleObjectStateException` is Hibernate's **optimistic-lock failure**: an `UPDATE` or `DELETE` that included a version check affected zero rows, so Hibernate concludes another transaction changed or deleted the row since this one read it. Its message is:

```output
org.hibernate.StaleObjectStateException: Row was updated or deleted by another transaction
(or unsaved-value mapping was incorrect) : [com.shop.Product#42]
```

Through JPA it surfaces as `jakarta.persistence.OptimisticLockException`; through Spring as `ObjectOptimisticLockingFailureException`, a subclass of `OptimisticLockingFailureException`.

The mechanism is simple. An entity with a `@Version` column is read with its version, say 7. On flush, Hibernate writes:

```sql
update product set price=?, stock=?, version=8 where id=42 and version=7
```

and checks the update count. If another transaction committed version 8 in between, the `WHERE` matches nothing, the count is 0, and Hibernate throws (see [[c8-version-column]]).

| Time | Transaction A | Transaction B |
|---|---|---|
| t1 | reads product 42, version 7 | |
| t2 | | reads product 42, version 7 |
| t3 | | updates, `where version=7`, commits: version 8 |
| t4 | updates, `where version=7`: 0 rows | |
| t5 | `StaleObjectStateException`, rollback | |

This is the system **working correctly**: without the version check, A would silently overwrite B's change — a lost update. The question is what to do next, and it depends on the use case:

- **User edits** (a form submitted with the version it was loaded with): return HTTP 409 Conflict and let the user reload and reapply. Silently retrying would discard their decision or the other user's.
- **Automated, idempotent operations** (decrementing stock, incrementing a counter): retry the whole transaction — reload, reapply, save — a bounded number of times (see [[c8-optimistic-retry]]). Retrying inside the same transaction does not work: the persistence context still holds the stale entity, and the transaction is already marked for rollback.
- **Hot rows with constant conflicts**: consider a pessimistic lock (`SELECT ... FOR UPDATE`, see [[c8-pessimistic-locking]]) or an atomic SQL update (`update product set stock = stock - 1 where id = ? and stock > 0`).

The **"(or unsaved-value mapping was incorrect)"** part of the message covers the other cause: Hibernate believed an entity existed and tried to update or delete it, but no row matched for reasons other than concurrency. Typical examples are an entity whose id was set by hand so Hibernate treated it as existing, a row deleted by a bulk statement or another process, or a `merge` of a detached copy whose row is gone. If no concurrent writer is plausible, look for these.

> [!MISTAKE] Catching the exception inside the transaction and continuing
> After the failed flush, the transaction is marked rollback-only and the persistence context is inconsistent. Catch `OptimisticLockingFailureException` *outside* the `@Transactional` method — in the caller or a retry wrapper — and start a fresh transaction.

## Connection Leak Symptoms {#c8-connection-leak-symptoms}

A **connection leak** is a database connection borrowed from the pool and not returned — or returned only after much longer than intended. Because pools are small (HikariCP's default `maximumPoolSize` is 10), a few leaked or long-held connections are enough to starve the application. The classic symptom is not a database error at all but a timeout waiting for the pool:

```output
java.sql.SQLTransientConnectionException: HikariPool-1 - Connection is not available,
request timed out after 30000ms (total=10, active=10, idle=0, waiting=24)
```

`connectionTimeout` (default 30 seconds) is how long a thread waits to borrow a connection. The figures in parentheses, printed by recent HikariCP versions, read: all 10 connections are in use, none idle, 24 threads queued. Spring usually wraps this as `CannotCreateTransactionException`.

Other signs that point the same way:

- Request latency rises in steps of roughly the connection timeout, and throughput collapses, while the database itself shows low CPU.
- HikariCP metrics (exported via Micrometer as `hikaricp_connections_active`, `hikaricp_connections_pending`, `hikaricp_connections_acquire` and `hikaricp_connections_usage`) show active pinned at the maximum and pending growing.
- PostgreSQL's `pg_stat_activity` shows connections in state `idle in transaction` — the application opened a transaction and is doing something else.

Not every exhaustion is a true leak. The causes, from most to least common in Spring/JPA applications:

1. **Long transactions doing non-database work.** A `@Transactional` method that calls a slow HTTP API, sends email or waits on a queue holds its connection for the whole call. Ten such requests in parallel take the whole pool. Move remote calls outside the transaction (see [[c8-transactional-boundaries]]).
2. **OSIV.** With Open Session in View the connection can stay with the request until the response is written, including slow serialization and slow clients (see [[c8-osiv-production-tradeoff]]).
3. **Unclosed resources.** A `Stream<Entity>` returned by a repository must be consumed inside a transaction and closed (`try (Stream<Order> s = repo.streamAll()) { ... }`). Hand-obtained `Connection`s or `ResultSet`s outside try-with-resources leak for real.
4. **Pool too small for the concurrency**, or several pools competing for PostgreSQL's `max_connections`.

HikariCP has a built-in detector. Setting `spring.datasource.hikari.leak-detection-threshold=20000` (milliseconds) makes it log a warning with the stack trace of the code that borrowed a connection held longer than the threshold:

```output
WARN  com.zaxxer.hikari.pool.ProxyLeakTask : Connection leak detection triggered for
org.postgresql.jdbc.PgConnection@1a2b3c on thread http-nio-8080-exec-7, stack trace follows
java.lang.Exception: Apparent connection leak detected
    at com.shop.OrderService.checkout(OrderService.java:48)
```

The stack trace points at where the connection was taken — often the start of a `@Transactional` method — which, combined with what the method does, usually identifies the slow step. It reports long holds, not only genuine leaks; if the connection is later returned, HikariCP logs that too.

```mermaid title="How a slow call inside a transaction exhausts the pool"
flowchart LR
  R["Request enters @Transactional"] --> B["Borrow connection"]
  B --> Q["SQL work, milliseconds"]
  Q --> H["Remote HTTP call, seconds"]
  H --> C["Commit, return connection"]
  P["Pool of 10"] --> B
  W["Other requests wait up to connectionTimeout"] --> P
```

Fixes follow the cause: shorten transactions, turn off OSIV, close streams, set a database-side `idle_in_transaction_session_timeout` as a safety net, and size the pool deliberately rather than raising it until the symptom moves to the database.

## Production Query Spike Investigation {#c8-production-query-spike}

A **production query spike** is a sudden rise in database load — queries per second, CPU, latency or I/O — that the team must explain and fix while the system is live. With JPA, spikes have a small set of usual causes: an N+1 introduced by a deployment, a plan change after statistics or data distribution shifted, a missing index exposed by data growth, a cache that stopped hitting, or a traffic pattern change. The skill is moving from "the database is slow" to a specific statement and a specific code path, quickly and without guessing.

A methodical investigation:

1. **Establish when and what changed.** Line the spike up against deploys, configuration changes, batch jobs and traffic. A spike starting at a deploy time points at code; a gradual climb points at data growth; a step change without a deploy points at plans, statistics or an external client.
2. **Find the expensive statements.** Query `pg_stat_statements` ordered two ways: by `total_exec_time` (what consumes the most overall) and by `calls` (what runs most often).

   ```sql
   select calls, round(total_exec_time) as total_ms, round(mean_exec_time, 2) as mean_ms,
          rows, left(query, 80) as query
   from pg_stat_statements
   order by total_exec_time desc
   limit 10;
   ```

   **High calls with low mean time** is the N+1 signature: a cheap `select ... where order_id = $1` executed millions of times. **Low calls with high mean time** is a slow query: a bad plan, a missing index, a scan over a grown table.
3. **Tie the statement to code.** Hibernate's generated aliases (`o1_0`, `c1_0`) and column lists identify the entity; SQL comments, a request id, or Application Performance Monitoring (APM) traces that show spans per SQL statement identify the endpoint. Hibernate statistics per request (statement counts) confirm an N+1.
4. **Look at the plan.** For slow statements, run `EXPLAIN (ANALYZE, BUFFERS)` with representative parameter values — on a replica if the query is expensive. Look for sequential scans on large tables, row estimates far from actual counts (stale statistics: run `ANALYZE`), and sorts or hashes spilling to disk (see [[c7-explain-buffers]]).
5. **Mitigate, then fix.** Mitigation buys time: roll back the deploy, disable the feature, add the missing index `CONCURRENTLY`, run `ANALYZE`. The fix addresses the cause: a fetch join, `@BatchSize` or projection for N+1 (see [[c8-fetch-joins]] and [[c8-batch-fetch-size]]); a pagination fix for unbounded reads; an index or rewritten query for a slow plan.
6. **Guard against recurrence.** Add a query-count test for the endpoint (see [[c8-nplus1-tests]]), alert on statements per request or on `pg_stat_statements` deltas, and record what happened.

A short worked case shows how the steps fit. After a deploy, database CPU doubles. `pg_stat_statements` shows `select ... from order_line ol1_0 where ol1_0.order_id=$1` with 40 times more calls than yesterday and a 0.05 ms mean. The deploy added `lineCount` to the order list DTO, computed as `order.getLines().size()` in the mapping code — one lazy collection load per order on a page of 50. The fix is a projection query that selects `count(ol)` grouped by order; the test asserts two statements for the page instead of 51.

> [!INTERVIEW] "Production database CPU just spiked. What do you do?"
> Correlate with deploys and traffic; use `pg_stat_statements` to find the top statements by total time and by calls; distinguish N+1 (many cheap calls) from slow queries (few expensive ones); map the statement to code via traces or SQL comments; check plans with `EXPLAIN (ANALYZE, BUFFERS)`; mitigate first (rollback, index, `ANALYZE`), then fix and add a regression test. Interviewers reward a calm, ordered process over a list of guesses.

## In real systems

Teams that handle JPA incidents well set up visibility before they need it: `pg_stat_statements` enabled on every database, slow-query logging with a sensible threshold, HikariCP metrics on dashboards with alerts on pending connections, APM tracing that shows SQL spans per request, and leak detection enabled in staging. Development profiles log SQL with bind values; production profiles never do. Lifecycle exceptions are mostly prevented by conventions — no client-supplied ids on create, no cascades across aggregates, `getReferenceById` for foreign keys, DTOs at the boundary — and optimistic-lock conflicts are handled explicitly as 409 responses or bounded retries.

## Trade-offs and alternatives

Logging every statement in production is too expensive and leaks data; sampling via APM traces and aggregated statistics in `pg_stat_statements` give most of the insight at a fraction of the cost. Leak detection costs little but logs long-but-legitimate holds too; set the threshold above your longest expected transaction. For conflicts, optimistic locking is cheap when conflicts are rare and expensive when they are constant; pessimistic locks or atomic SQL updates suit hot rows.

## Common mistakes

- **Using `show-sql` and concluding there are no parameters.** Enable the bind logger instead.
- **Switching `persist` to `merge` to make "detached entity" go away.** It can overwrite fresh data with stale state. Fix where the object came from.
- **Adding `CascadeType.PERSIST` to silence `TransientObjectException` across aggregates.** Persist the other entity explicitly or use `getReferenceById`.
- **Retrying an optimistic-lock failure inside the same transaction.** Retry in a new transaction from outside.
- **Raising the pool size to fix timeouts.** If transactions hold connections during remote calls, a bigger pool only moves the bottleneck to the database.
- **Adding an index first in a spike.** Many spikes are N+1 call-count problems that no index fixes; check calls versus mean time first.

## Interview perspective

**"What does 'detached entity passed to persist' mean?"** `persist` received an object Hibernate considers already persistent but unmanaged — usually because it has a generated id set, or a cascade reached an entity loaded in another transaction. Fix by loading or referencing the entity in the current transaction and removing cross-aggregate cascades.

**"Explain TransientObjectException."** A managed entity references a new, unsaved entity at flush; Hibernate cannot write the foreign key. Persist it first, cascade only if owned, or use a reference to an existing row.

**"What do you do on an OptimisticLockException?"** For user edits, 409 and reload; for idempotent automated work, bounded retry in a new transaction; for hot rows, pessimistic locking or atomic updates.

**"The app logs 'Connection is not available'. Where do you look?"** Pool metrics, `pg_stat_activity` for `idle in transaction`, leak detection stack traces, long transactions with remote calls, OSIV, unclosed streams.

## Practice

1. Enable SQL and bind logging in a sample app, then trigger an N+1 and identify it from the log alone. Repeat using only Hibernate statistics.
2. Reproduce "detached entity passed to persist" with a cascade from `Order` to `Customer`, then fix it without using `merge`.
3. Build a request DTO with `customerId`, write the order-creation code that throws `TransientPropertyValueException`, and fix it with `getReferenceById`. Check the SQL to confirm no `SELECT` on `customer` was run.
4. Write two concurrent transactions updating the same `@Version` entity and handle the conflict with a bounded retry outside the transaction.
5. Add a `Thread.sleep(5000)` inside a `@Transactional` method, set the pool size to 2 and a leak threshold of 2 seconds, fire five parallel requests, and describe every log line you see.

```quiz
Q: Code builds `new Customer()`, sets its generated-id field to 7, and passes it to em.persist(). What happens?
- [ ] Hibernate inserts a row with id 7
- [ ] Hibernate updates customer 7
- [x] PersistentObjectException: detached entity passed to persist, because a non-null generated id makes Hibernate treat the object as existing but unmanaged
- [ ] TransientObjectException, because the object is new
> persist is defined for transient objects. With a generated id, a non-null id signals an existing row, so the object is treated as detached and persist refuses. TransientObjectException is about a managed entity referencing an unsaved one at flush, which is a different situation.
```

```quiz
Q: In pg_stat_statements, which pattern most strongly suggests a newly introduced N+1 problem?
- [ ] One statement with a mean time of 4 seconds and 20 calls
- [x] A simple select by foreign key with a 0.05 ms mean and calls up 40x since the deploy
- [ ] A rise in rows returned by a reporting query
- [ ] An INSERT with a higher mean time than usual
> N+1 multiplies cheap statements: each lazy load is fast, but it runs once per parent, so call counts explode while mean time stays tiny. A few slow calls point at a plan or index problem instead, which no fetch-join fix would address.
```

```quiz
Q: A @Transactional method catches ObjectOptimisticLockingFailureException after save and retries the update in the same method. Why does this fail?
- [ ] Spring does not throw that exception inside transactions
- [x] The transaction is already marked rollback-only and the persistence context still holds stale state, so the retry must run in a new transaction from outside
- [ ] Optimistic locking only allows one attempt per entity
- [ ] The version column is reset to zero after a conflict
> After the failed flush, Spring marks the transaction rollback-only and the managed entity still carries the old version. The retry must reload the entity in a fresh transaction, so the retry loop belongs in the caller or a retry wrapper around the transactional method.
```

## Quick revision {#quick-revision}

- Visibility: `org.hibernate.SQL=DEBUG`, `org.hibernate.orm.jdbc.bind=TRACE` (Hibernate 6), `format_sql`; `generate_statistics` for counts; `log_slow_query` (6.2+); p6spy/datasource-proxy for all JDBC; PostgreSQL `log_min_duration_statement`, `pg_stat_statements`, `auto_explain`, `EXPLAIN (ANALYZE, BUFFERS)`. Never log bind values in production.
- Detached entity passed to persist: `persist` on an object with an id / loaded elsewhere; causes: client id on create, cascade PERSIST to detached entity, reuse across transactions. Fix the source; don't blindly `merge`.
- Spring Data `save`: `persist` if `isNew()` (null id, or null wrapper `@Version`), otherwise `merge`.
- TransientObjectException / TransientPropertyValueException: managed entity references unsaved entity at flush; message names the property. Persist first, cascade only if owned, or `getReferenceById`.
- StaleObjectStateException = optimistic-lock failure (0 rows on versioned update/delete); JPA `OptimisticLockException`, Spring `ObjectOptimisticLockingFailureException`. User edits: 409; automated: bounded retry in new transaction; hot rows: pessimistic lock or atomic SQL.
- Connection leaks: "Connection is not available, request timed out after 30000ms"; active = max, pending rising, `idle in transaction`. Causes: remote calls in transactions, OSIV, unclosed streams, small pool. `leak-detection-threshold` logs the borrowing stack trace.
- Query spike: correlate with change → `pg_stat_statements` by total time and calls → many cheap calls = N+1, few slow = plan/index → map to code → EXPLAIN → mitigate → fix → regression test and alert.

## Key takeaways {#key-takeaways}

- Make the SQL visible first; most JPA mysteries end once you can see the statements, values and counts.
- Lifecycle exceptions translate directly into entity states: persist needs transient, flush needs every reference saved, versioned updates need the version you read.
- Fix lifecycle errors where the object's state was decided — ids, cascades, references — not by swapping operations.
- Optimistic-lock failures are correct behaviour; decide per use case between a conflict response and a retry in a fresh transaction.
- Pool timeouts usually mean connections are held too long, not that the pool is too small.
- Investigate spikes in order: what changed, which statements, which code, which plan, then mitigate, fix and guard.
