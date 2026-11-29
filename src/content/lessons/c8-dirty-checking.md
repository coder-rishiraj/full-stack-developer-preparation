---
summary: Dirty checking is how Hibernate notices that a managed entity changed and writes an UPDATE for you at flush time. You will learn the snapshot comparison behind it, why writes are delayed until flush, when save() is redundant, what @DynamicUpdate changes, why bulk updates bypass all of it, and how JDBC batching groups the resulting statements.
difficulty: intermediate
minutes: 65
objectives:
  - Explain how Hibernate detects changes by comparing managed entities with their loaded-state snapshots at flush
  - Trace transactional write-behind, including the order in which Hibernate executes queued statements
  - Decide when calling save() on an entity is redundant, required or harmful
  - Compare default full-row UPDATEs with @DynamicUpdate and choose between them
  - Predict the stale-data effects of bulk JPQL updates and fix them with flush and clear
  - Configure Hibernate JDBC batching and explain what prevents it from working
---

## Introduction

In plain JDBC, changing a user's email means writing `UPDATE users SET email = ? WHERE id = ?` and executing it. With JPA you write this instead:

```java title="UserService.java"
@Transactional
public void changeEmail(long id, String email) {
    User user = users.findById(id).orElseThrow();
    user.setEmail(email);
}   // at commit: update users set email=?, name=?, ... where id=?
```

There is no `save()` and no SQL, yet the row changes. The mechanism is **dirty checking**: when an entity is loaded, Hibernate keeps a copy of its state; at flush time it compares each managed entity with that copy, and generates an `UPDATE` for every entity that differs. An entity whose current state differs from its copy is called **dirty**.

Dirty checking is what makes the "load an object, change it, let the transaction finish" style of service code work. It is also behind several production surprises: updates that happen when nobody meant to change anything, flushes that slow down as transactions load more entities, updates that silently do not happen because the entity was not managed, and stale data after bulk updates. This lesson explains the mechanism and the tools around it: the snapshots, the delayed writes, the role of `save()`, `@DynamicUpdate`, bulk updates that bypass it, and the JDBC batching that makes the generated statements cheap.

## Before you start

- **The persistence context** — the identity map and the managed/detached distinction. See [[c8-persistence-context]] and [[c8-managed-detached-removed]].
- **Flushing** — what a flush is and when it happens. See [[c8-flush-modes]].
- **Entity lifecycle** — which operations make an entity managed. See [[c8-entity-lifecycle]].

Examples use Spring Boot 3, Jakarta Persistence 3.1 and Hibernate 6. SQL shown after JPA code is what Hibernate logs for it; those snippets were not run for this page. The plain-Java models are complete programs with real output.

## The intuition

Imagine editing a shared document in a tool that saves on close. When you open the document, the tool keeps the original. You edit freely. When you close, the tool compares your version with the original and saves only if something differs. You never press save; and if you type a letter and delete it again, nothing is saved, because the final version equals the original.

Dirty checking is that, for every managed entity in a persistence context, at every flush. Where the analogy stops: Hibernate compares *state*, not *activity*. It does not watch your keystrokes (setter calls) at all in its default mode; it only compares values when the flush happens.

## Loaded-state snapshots {#c8-snapshots}

A **loaded-state snapshot** is the copy of an entity's property values that Hibernate stores when the entity becomes managed. Every dirty check compares the entity's current values against it. When a flush writes an update, the snapshot is replaced with the written values, so the next flush only sees changes made after that.

### What is stored and when

When Hibernate loads a row, it hydrates the property values into an `Object[]` — one slot per mapped property, in a fixed order — and uses that array both to fill the entity's fields and as the snapshot, stored in the entity's `EntityEntry` inside the persistence context. Entities that become managed through `persist()` get their snapshot from the state captured at the `persist()` call, which is also what the queued `INSERT` writes — so a change made after `persist()` but before flush shows up as dirty and is written by an extra `UPDATE`; entities returned by `merge()` have the snapshot from the `SELECT` that loaded them, which is how a merged change is detected.

At flush, for each managed entity, Hibernate extracts the current property values and compares them slot by slot with the snapshot using each property's Hibernate type. The comparison is by value (`equals`-like), not by reference: a `String` replaced with an equal string, or an `int` set to the value it already had, is not dirty. That has a useful consequence: setting a field and then setting it back produces no update.

The model below shows the comparison for a three-column entity. It also previews the difference between a full-row update and a `@DynamicUpdate` one, covered later.

```java title="SnapshotDemo.java"
import java.util.*;

public class SnapshotDemo {
    static final String[] COLUMNS = {"name", "price", "stock"};

    // Like Hibernate's EntityEntry: the loaded state is an Object[] copy of the properties
    static Object[] snapshot(Object[] state) { return state.clone(); }

    static List<Integer> dirtyProperties(Object[] loaded, Object[] current) {
        List<Integer> dirty = new ArrayList<>();
        for (int i = 0; i < loaded.length; i++) {
            if (!Objects.equals(loaded[i], current[i])) dirty.add(i);
        }
        return dirty;
    }

    static void flush(String label, Object[] loaded, Object[] current) {
        List<Integer> dirty = dirtyProperties(loaded, current);
        System.out.println(label + " dirty=" + dirty.stream().map(i -> COLUMNS[i]).toList());
        if (dirty.isEmpty()) {
            System.out.println("  no UPDATE");
            return;
        }
        // Default mapping: one pre-built statement that sets every updatable column
        System.out.println("  static : update product set name=?, price=?, stock=? where id=?");
        // @DynamicUpdate: statement built at flush time from the dirty columns only
        StringJoiner sets = new StringJoiner(", ");
        for (int i : dirty) sets.add(COLUMNS[i] + "=?");
        System.out.println("  dynamic: update product set " + sets + " where id=?");
    }

    public static void main(String[] args) {
        Object[] current = {"Kettle", 2999, 10};
        Object[] loaded = snapshot(current);

        current[1] = 2499;                       // price changed
        flush("price change:", loaded, current);

        current = loaded.clone();
        current[2] = 11;
        current[2] = 10;                         // changed and changed back
        flush("set and reset:", loaded, current);

        current = loaded.clone();
        current[0] = "Kettle";                   // same value assigned again
        flush("same value:", loaded, current);
    }
}
```

```output
price change: dirty=[price]
  static : update product set name=?, price=?, stock=? where id=?
  dynamic: update product set price=? where id=?
set and reset: dirty=[]
  no UPDATE
same value: dirty=[]
  no UPDATE
```

### Mutable values need care

Value comparison only works if the snapshot is a real copy. For immutable types (`String`, `Integer`, `LocalDate`, `Instant`, `BigDecimal`) sharing a reference is safe. For mutable types, Hibernate's type for the property must deep-copy the value into the snapshot. Its built-in types do this — for example, a `byte[]` or a `java.util.Date` is copied. A custom `AttributeConverter` or user type that maps to a mutable object (a JSON `Map`, say) must handle this correctly, or in-place changes to the object go undetected because the snapshot and the field point to the same mutated object. When you write such converters, either treat the value as immutable (replace the whole object to change it) or make sure the type reports itself as mutable and copies deeply. See [[c8-converters]].

Collections are handled differently: Hibernate wraps mapped collections in its own `PersistentCollection` implementations (`PersistentBag`, `PersistentSet` and so on), which record a dirty flag when you add or remove elements. That is why you should mutate a mapped collection in place rather than replacing it with a new `ArrayList`.

### What it costs

Snapshots roughly double the memory per managed entity, and each flush compares *every* managed entity, dirty or not — the cost grows with how many entities the context holds, not how many you changed. Two ways reduce it. Read-only entities keep no snapshot: Spring's `@Transactional(readOnly = true)` marks the Hibernate session read-only, and a query hint (`org.hibernate.readOnly`) or `@Immutable` does the same for specific queries or entities (see [[c8-readonly-transactions]]). And Hibernate's **bytecode enhancement** with dirty tracking enabled instruments the entity class at build time so that setters record which properties changed; the flush then reads that list instead of comparing every property. Enhancement is opt-in through the Hibernate Gradle or Maven plugin.

## Transactional write-behind {#c8-write-behind}

**Transactional write-behind** means that Hibernate does not send SQL when you change, persist or remove an entity; it queues the work and sends it at flush, still inside the transaction. The opposite would be *write-through*: every change executed immediately.

Delaying writes has three benefits. Repeated changes collapse: setting a field ten times produces at most one `UPDATE`, holding the final value. Statements can be ordered to respect foreign keys and grouped into JDBC batches. And locks are held for less time: an `UPDATE` takes a row lock until commit, and sending it at the end of the transaction shortens the window in which other transactions wait for it.

### What triggers a flush

Recall from [[c8-flush-modes]]: an explicit `flush()`, the commit, and — under the default `AUTO` mode — a query whose tables have pending changes. Write-behind is "behind" only until one of those points. In particular, a JPQL query in the middle of a service method may cause the queued updates to run there.

### The execution order

At flush, Hibernate first runs dirty checking to turn changes into update actions, then executes the action queue in a **fixed order by type**, regardless of the order of your calls:

1. orphan removals,
2. entity inserts,
3. entity updates,
4. collection element changes (removals, then updates, then insertions),
5. entity deletes.

```java title="ReplaceSku.java (inside a @Transactional method; sku has a unique constraint)"
Product old = em.find(Product.class, 1L);   // sku = 'KTL-01'
em.remove(old);
em.persist(new Product("KTL-01"));          // same sku as the row being deleted
```

```sql title="Hibernate log at commit"
insert into product (sku, id) values (?, ?)   -- runs first: unique violation
```

Your code removed first, but inserts run before deletes, so the database sees two rows with `KTL-01` and rejects the insert. The fix is an explicit `em.flush()` after `remove()`, which sends the `DELETE` before the insert is queued — or, often better, updating the existing row instead of replacing it.

### Visibility and errors

Because flushed statements run inside the transaction, other transactions do not see them until commit (at `READ COMMITTED` or stricter). But because they are delayed, errors are delayed too. A unique-constraint violation in a queued `INSERT` appears at commit — after your service method has returned, as an exception from the transactional proxy, wrapped by Spring as a `DataIntegrityViolationException`. If you need to handle it inside the method, flush explicitly (or use `saveAndFlush()`).

## save() vs managed entity changes {#c8-save-vs-managed-change}

A recurring question in Spring Data code reviews: after changing an entity, do you need to call `repository.save(entity)`? The answer depends entirely on whether the entity is **managed** at that moment.

### Managed entity: save() is redundant

```java title="Two versions of the same method"
@Transactional
public void activate(long id) {
    User user = users.findById(id).orElseThrow();
    user.setActive(true);
    users.save(user);        // redundant: user is managed
}

@Transactional
public void activateWithoutSave(long id) {
    User user = users.findById(id).orElseThrow();
    user.setActive(true);    // dirty checking writes it at commit
}
```

Both produce the same single `UPDATE` at commit. In the first, `save()` sees an entity with an id and calls `merge()`; merging an entity that is already managed in the current context does nothing to it except cascade the merge to associations marked `CascadeType.MERGE`, and returns the same instance. The `save()` call does **not** cause the update and does not make it happen sooner. It costs a little work (the merge cascade traversal, which can be noticeable on large aggregates) and adds a line that misleads readers into thinking it is what writes the row.

### Detached entity: save() is required, and it is a merge

```java title="Detached entity"
User user = loadInSeparateTransaction(id);   // detached when it returns
user.setActive(true);                        // ignored by Hibernate
user = users.save(user);                     // merge: SELECT, copy state, UPDATE at commit
```

Here `save()` is the only reason anything is written. It merges: loads the managed instance (a `SELECT` if not already in the context), copies all of `user`'s fields onto it — including any stale or `null` values — and returns the managed copy. Without `@Version`, that copy can overwrite a change another transaction committed in between (a **lost update**). See [[c8-optimistic-locking]].

### New entity: save() persists

For a transient entity with a `null` id, `save()` calls `persist()` and returns the same instance. That is the case where `save()` is necessary inside a transaction.

| Entity state when you call `save()` | What `save()` does | Needed? |
|---|---|---|
| Transient (id `null`) | `persist()`; same instance returned | Yes |
| Managed in this transaction | `merge()` is a no-op on it; same instance returned | No |
| Detached | `merge()`; managed copy returned | Yes, and use the return value |
| Transient with an assigned id | `merge()`: SELECT, then INSERT | Yes, but implement `Persistable` to avoid the SELECT |

Some teams still call `save()` everywhere as a convention, arguing that it documents intent and keeps code working if a method is later called without a transaction. That is a legitimate team choice, but it should be made knowing that the call is not what writes managed changes. The opposite risk is real too: because dirty checking writes *any* change to a managed entity, a mapper or setter that touches a field you did not mean to change will be written even though you never called `save()`. Map request data onto entities deliberately, field by field (see [[c8-dto-boundaries]]).

## @DynamicUpdate trade-offs {#c8-dynamic-update}

`@DynamicUpdate` is a Hibernate annotation (`org.hibernate.annotations.DynamicUpdate`) placed on an entity class. It changes which columns appear in the `UPDATE` statements Hibernate generates for that entity.

### Default: every column

By default, Hibernate generates one `UPDATE` statement per entity at startup, setting **all** updatable columns, and reuses it for every update of that entity type. If you change only the price of a product, the statement still sets `name`, `price` and `stock`, binding the unchanged values from the entity.

```sql title="Default UPDATE after changing only price"
update product set name=?, price=?, stock=? where id=?
```

Using one fixed statement has real advantages: it is built once, the JDBC driver and the database can cache its prepared plan, and consecutive updates of the same entity type use identical SQL, so they can be grouped into one JDBC batch.

### @DynamicUpdate: only changed columns

```java title="Product.java"
@Entity
@DynamicUpdate
public class Product {
    @Id @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;
    private String name;
    private BigDecimal price;
    private int stock;
    @Lob private String description;   // large column
}
```

```sql title="UPDATE after changing only price, with @DynamicUpdate"
update product set price=? where id=?
```

Hibernate now builds the statement at flush time from the dirty properties. If the entity has a `@Version` column, the version is still included and checked in the `WHERE` clause.

### When it helps and when it hurts

| | Default (all columns) | `@DynamicUpdate` |
|---|---|---|
| SQL generation | Once at startup | At each flush, per change pattern |
| Statement caching | One statement per entity | One per distinct set of dirty columns |
| JDBC batching | All updates of the type batch together | Only updates with the same dirty set batch together |
| Data sent | Every column, including large ones | Changed columns only |
| Concurrent changes to different columns, no `@Version` | Last writer overwrites all columns | Each writer's columns survive |

`@DynamicUpdate` is worth it for **wide tables** (dozens of columns) where updates usually touch one or two, for entities with **large columns** (text, binary) that should not be rewritten every time, and where triggers, auditing or column-level privileges care which columns an `UPDATE` names. It also narrows the lost-update problem for entities without `@Version`: two transactions that change different columns no longer overwrite each other. It does not replace optimistic locking; two transactions changing the *same* column still lose one change.

It costs more SQL generation, more distinct statements for the database to prepare, and less effective batching. For the typical narrow entity, the default is the better choice. Note one PostgreSQL detail: an `UPDATE` always writes a whole new row version under MVCC (see [[c7-tuple-versions]]), so naming fewer columns does not make the row write itself smaller; the savings are in what is sent, parsed and logged by triggers and auditing.

## Bulk updates bypass the persistence context {#c8-bulk-update-bypass}

A **bulk update** is a JPQL or SQL `UPDATE` or `DELETE` that changes many rows in one statement, executed with `executeUpdate()` or, in Spring Data, a `@Modifying @Query` method. It is the right tool for set-based changes: marking 100,000 orders as archived with one statement is far faster than loading 100,000 entities and letting dirty checking produce 100,000 updates.

```java title="OrderRepository.java"
public interface OrderRepository extends JpaRepository<Order, Long> {
    @Modifying
    @Query("update Order o set o.status = 'ARCHIVED' where o.createdAt < :cutoff")
    int archiveOlderThan(@Param("cutoff") Instant cutoff);
}
```

The statement goes straight to the database. It does **not** go through the persistence context, and that has five consequences:

1. **Managed entities become stale.** An `Order` already loaded in this persistence context keeps its old `status` in memory, and the identity map keeps returning that object, even from new queries.
2. **No dirty checking, no lifecycle callbacks.** `@PreUpdate` does not run, so audit fields set there are not updated.
3. **No cascades** and no orphan removal.
4. **No optimistic-lock version increment.** JPQL bulk updates do not touch `@Version` unless you set it in the statement yourself (Hibernate's HQL also supports `update versioned`).
5. **The second-level cache** region for the entity is invalidated by Hibernate, so other sessions reload — but your own first-level cache is not.

The stale-data trap looks like this:

```java title="Stale read after a bulk update (inside a @Transactional method)"
Order o = orders.findById(5L).orElseThrow();    // status = NEW, now managed
orders.archiveOlderThan(Instant.now());         // row 5 is ARCHIVED in the database
Order again = orders.findById(5L).orElseThrow();
System.out.println(again.getStatus());          // NEW: the identity map's stale object
```

There is a second, symmetric hazard: a managed entity changed *before* the bulk statement may be flushed *after* it, overwriting the bulk change. Under the default `AUTO` flush mode Hibernate flushes pending changes to the affected table before a bulk JPQL statement, but you should not rely on the mode being `AUTO`.

Spring Data provides both fixes as attributes:

```java title="Safer bulk update"
@Modifying(flushAutomatically = true, clearAutomatically = true)
@Query("update Order o set o.status = 'ARCHIVED' where o.createdAt < :cutoff")
int archiveOlderThan(@Param("cutoff") Instant cutoff);
```

`flushAutomatically` flushes pending changes before the statement, so they are written first and are not lost. `clearAutomatically` clears the persistence context after it, so later reads load fresh state. The cost of clearing is that **every** managed entity becomes detached, including ones unrelated to the bulk update — any unflushed change on them is lost (which is why the two attributes go together), and later lazy loads on them fail. If only a few entities matter, `em.refresh(entity)` on those is the narrower fix. Run bulk updates at the start of a unit of work, or in their own transaction, to avoid the problem entirely. See [[c8-query-annotation]].

## JDBC batching with Hibernate {#c8-jdbc-batching}

Write-behind gives Hibernate a list of statements at flush. **JDBC batching** sends many executions of the same prepared statement to the database in one round trip (`addBatch()` then `executeBatch()`), instead of one round trip per row. For a flush that inserts 1,000 rows over a network with a 1 ms round trip, that is the difference between about a second of waiting and a few milliseconds.

Hibernate does **not** batch unless you configure it (some dialects set a default; do not rely on it). In Spring Boot:

```properties title="application.properties"
spring.jpa.properties.hibernate.jdbc.batch_size=50
spring.jpa.properties.hibernate.order_inserts=true
spring.jpa.properties.hibernate.order_updates=true
```

`hibernate.jdbc.batch_size` is the maximum number of statements per batch. A batch can only contain executions of **one identical SQL string**, so as soon as the next statement differs, Hibernate executes the current batch and starts a new one. That is what the ordering settings are for. Persisting orders and their items alternately produces `insert order`, `insert item`, `insert order`, `insert item` — four batches of one. With `order_inserts=true`, Hibernate sorts the insert actions by entity type (respecting foreign-key dependencies), so all order inserts form one batch and all item inserts another. `order_updates=true` does the same for updates, sorted by entity type and id, which also makes lock acquisition order deterministic and reduces deadlocks.

```sql title="Hibernate log with batch_size=50 and order_inserts=true (2 orders, 4 items)"
insert into orders (customer_id, id) values (?, ?)          -- batch of 2
insert into order_item (order_id, sku, id) values (?, ?, ?) -- batch of 4
```

Note that SQL logging shows each statement once per batch at most and does not prove that batching happened; `hibernate.generate_statistics=true` or a JDBC proxy such as datasource-proxy shows the real batch counts (see [[c8-sql-logging-p6spy]] and [[c8-hibernate-statistics]]).

### What prevents batching

- **IDENTITY ids.** With `GenerationType.IDENTITY`, Hibernate must execute each `INSERT` immediately in `persist()` to read the generated id, so inserts for that entity are never batched. Use `SEQUENCE` with an allocation size larger than 1 (pooled optimiser), which lets Hibernate assign ids in memory; see [[c8-identity-vs-sequence]] and [[c8-sequence-allocation-size]].
- **`@DynamicUpdate`**, as above: updates batch only when their dirty column sets match.
- **Mixing statement types or entity types** without the ordering settings.
- **A flush before the batch is full**, caused for example by a query under `AUTO` flush mode in the middle of a loop.

On PostgreSQL, the pgJDBC driver also has `reWriteBatchedInserts=true` (a connection URL parameter) which rewrites a batch of single-row inserts into multi-row `INSERT ... VALUES (...), (...)` statements, often a further large speed-up. Versioned entities batch fine in Hibernate 6: `hibernate.jdbc.batch_versioned_data` defaults to `true`, and the driver's per-statement update counts are used to detect optimistic-lock failures.

Batching reduces round trips but does not reduce memory: the entities still live in the persistence context. For large jobs combine it with the flush-and-clear pattern, using a chunk size equal to the batch size (see [[c8-clear-detach-refresh]]). End-to-end batch insert and update recipes are in [[c8-batch-inserts-updates]].

## How it works internally

The pieces fit together at flush. Hibernate 6's `DefaultFlushEventListener` first cascades persist-on-flush operations, then visits each `EntityEntry` in the persistence context. For each managed, non-read-only entity, the flush-entity listener extracts the current property values and asks the entity's persister to find dirty properties — either from the bytecode-enhanced change tracker, or by comparing with the loaded state through each property's type. A custom `Interceptor.findDirty()` can override the result. If any property is dirty, `@PreUpdate` callbacks run and an `EntityUpdateAction` is added to the `ActionQueue`, holding the new state and the dirty property indexes (used by `@DynamicUpdate`). Collections are checked through their own dirty flags.

The `ActionQueue` is then sorted (if ordering is enabled) and executed in type order: inserts, updates, collection actions, deletes. Each action binds parameters to a prepared statement; consecutive actions with the same SQL go into the current JDBC batch, up to `batch_size`. After each update executes, the entity's loaded state is replaced with the new state, so the entity is clean again.

## In real systems

In a typical Spring service, dirty checking handles almost all single-entity updates: load the aggregate, call domain methods, return. Teams that adopt this style keep transactions short and use DTOs at the boundary so that only intended fields change.

Performance work on JPA-heavy services usually lands on the topics in this lesson. Slow flushes in long transactions are fixed by loading less, using read-only transactions for reads, or flush-and-clear. Slow imports are fixed by switching IDENTITY to pooled sequences and enabling batching with ordering. Large set-based changes move to bulk JPQL or SQL, run in their own transaction. `@DynamicUpdate` is applied selectively to the few wide entities where it pays off.

## Trade-offs and alternatives

Dirty checking makes in-place domain mutation natural and removes a whole class of hand-written `UPDATE` statements. Its costs are a flush time proportional to the number of managed entities, snapshot memory, and implicitness: changes are saved without anything in the code saying "save", and changes to detached objects are lost without any error.

Alternatives exist for each cost: read-only transactions and `@Immutable` remove snapshots for reads; bytecode enhancement removes the comparison cost; bulk `@Modifying` queries handle set-based updates; `StatelessSession` or `JdbcTemplate` handle large ETL jobs with no persistence context; Spring Data JDBC trades dirty checking for explicit `save()` of whole aggregates. See [[c8-orm-vs-jdbc]].

## Common mistakes

- **Calling `save()` and thinking it caused the update** — for a managed entity, dirty checking does the work; `save()` is a no-op merge.
- **Changing a detached entity and expecting an update** — nothing tracks it; merge it or load it in the transaction.
- **Accidental writes** — a mapper sets every field from a request, including ones the user did not send; dirty checking writes the nulls.
- **Mutating a custom mutable type in place** behind a converter that does not deep-copy, so the change is never detected.
- **Bulk update, then reading managed entities** — they are stale; use `clearAutomatically`/`flushAutomatically` or `refresh()`.
- **Expecting batching with IDENTITY ids** or without `order_inserts` for interleaved parents and children.
- **Delete-then-insert with the same unique key in one flush** — inserts run before deletes; flush in between.

## Interview perspective

*"How does Hibernate know an entity changed?"* It stores a loaded-state snapshot when the entity becomes managed and compares current values with it at flush, property by property; bytecode enhancement can track changes in setters instead. A strong answer adds that the cost scales with the number of managed entities.

*"Do you need `save()` after changing a managed entity?"* No; explain what `save()` does instead (merge, a no-op here) and when it is needed (new or detached entities).

*"What is `@DynamicUpdate` and why is it not the default?"* Only dirty columns in the `UPDATE`; costs SQL caching and batching.

*"Why does my code see old data after a `@Modifying` query?"* Bulk statements bypass the persistence context; clear or refresh.

*"How do you make Hibernate inserts fast?"* Sequences with pooled allocation, `batch_size`, `order_inserts`, flush-and-clear, and `reWriteBatchedInserts` on PostgreSQL.

## Practice

1. Load an entity, change a field, change it back, and commit with SQL logging on. Confirm that no `UPDATE` appears, and explain why.
2. Add `@DynamicUpdate` to an entity with five columns. Update one column on three entities and different columns on three others; count the JDBC batches using Hibernate statistics.
3. Reproduce the stale read after a `@Modifying` query, then fix it with `clearAutomatically` and again with `refresh()`. What does each fix cost?
4. Insert 10,000 orders with two items each using IDENTITY ids, then using a pooled sequence with batching and ordering. Compare the number of statements executed and the elapsed time.
5. Write the delete-then-insert unique-key bug and fix it two ways.

```quiz
Q: Inside a transaction you load a managed `Product`, set its price from 10 to 12, then back to 10. What happens at commit?
- [ ] One UPDATE with price 10, because a setter was called
- [ ] Two UPDATEs, one per change
- [x] No UPDATE, because the current state equals the snapshot
> Default dirty checking compares values at flush time with the loaded snapshot. It does not count setter calls, so a value restored to its original is not dirty.
```

```quiz
Q: Why does a `@DynamicUpdate` entity batch less effectively than a default one?
- [ ] Hibernate disables batching for any entity with `@DynamicUpdate`
- [x] A JDBC batch needs identical SQL, and updates with different dirty columns produce different statements
- [ ] Dynamic statements cannot use bind parameters
> Batching groups executions of one prepared statement. With the default mapping every update of the entity uses the same full-column statement; with `@DynamicUpdate` the statement text depends on which columns changed.
```

```quiz
Q: After `@Modifying @Query("update Order o set o.status = 'ARCHIVED' ...")` runs, an `Order` loaded earlier in the same transaction still shows `NEW`. Why?
- [ ] The bulk update has not been committed yet
- [x] Bulk statements go straight to the database and do not update managed entities, which the identity map keeps returning
- [ ] `@Modifying` queries only run at commit
> The row is updated in the database within the transaction, but the persistence context still holds the old object. `clearAutomatically = true` or `refresh()` makes later reads see the new state.
```

## Quick revision {#quick-revision}

- Dirty checking: at flush, compare each managed entity with its loaded-state snapshot; dirty means an UPDATE.
- Snapshot = `Object[]` per entity in its `EntityEntry`; value comparison; set-and-reset is not dirty.
- Mutable custom types must deep-copy; collections are tracked by `PersistentCollection` dirty flags.
- Cost grows with managed entity count; read-only transactions skip snapshots; bytecode enhancement tracks changes in setters.
- Write-behind: SQL queued and sent at flush; order inserts, updates, collections, deletes; delete-then-insert of a unique key needs a flush between.
- Errors from queued SQL appear at flush/commit; use `flush()`/`saveAndFlush()` to surface them early.
- `save()` on managed = redundant no-op merge; on detached = merge, use return value; on new = persist.
- Default UPDATE sets all columns (cached, batchable); `@DynamicUpdate` sets dirty columns only (wide tables, large columns; worse caching and batching).
- Bulk JPQL/`@Modifying`: no dirty checking, callbacks, cascades or version bump; managed entities stale; use `flushAutomatically` + `clearAutomatically` or `refresh()`.
- Batching: `hibernate.jdbc.batch_size`, `order_inserts`, `order_updates`; IDENTITY disables insert batching; PostgreSQL `reWriteBatchedInserts=true`.

## Key takeaways {#key-takeaways}

- Hibernate writes managed changes by comparing state with snapshots at flush, not by watching method calls.
- Writes are delayed and reordered until flush, which enables batching but also delays errors.
- `save()` matters for new and detached entities; for managed entities it is not what writes the change.
- `@DynamicUpdate` trades statement reuse and batching for narrower updates; use it on wide entities.
- Bulk updates are fast because they skip the persistence context, so clear or refresh what you hold afterwards.
- JDBC batching needs configuration, ordering and non-IDENTITY ids to work.
