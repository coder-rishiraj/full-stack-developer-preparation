---
summary: The persistence context is the set of entity instances an EntityManager is currently tracking. You will learn how it guarantees one object per database row, how it decides when SQL runs, how the persist/merge/remove/clear/detach/refresh operations change what it tracks, and why Open Session in View stretches it across a whole web request.
difficulty: intermediate
minutes: 70
objectives:
  - Explain what the persistence context stores and why two find() calls for the same id return the same object
  - Classify an entity instance as transient, managed, detached or removed and predict what happens to its changes
  - Choose correctly between persist(), merge() and remove(), and use the instance merge() returns
  - Predict when Hibernate flushes under AUTO and COMMIT flush modes, and why a query can trigger a flush
  - Use clear(), detach() and refresh() deliberately, including the flush-then-clear batch pattern
  - Explain how Open Session in View works in Spring Boot and what it costs
---

## Introduction

When you write a service method with Spring Data JPA, you load an entity, change a field, and return. No `UPDATE` statement appears in your code, yet the row in the database changes. Call `findById(42)` twice and the second call often sends no SQL at all. Load an entity in one method, change it in a controller, and the change silently disappears. All three behaviours have the same cause: the **persistence context**.

The persistence context is the set of entity instances that one `EntityManager` (Hibernate calls it a `Session`) is currently tracking. For every entity it tracks, it remembers which database row the object represents, what the row looked like when it was loaded, and which inserts, updates and deletes are still waiting to be sent. It is a **unit of work**: you change objects in memory, and at the right moment the persistence context turns those changes into SQL.

This matters because nearly every surprising JPA behaviour — missing updates, unexpected `SELECT`s, `LazyInitializationException`, a query that "cannot see" a row you just saved, memory blow-ups in batch jobs — is explained by what the persistence context is tracking at that moment and when it flushes. Once you can picture it, Hibernate stops being magic.

This lesson builds the picture in order: the identity map that guarantees one object per row, the four states an entity can be in, the operations that move entities between states, when changes are flushed to the database, how to remove things from the context, and how Spring's Open Session in View stretches the context across a web request. The state machine itself is covered in more depth in [[c8-entity-lifecycle]], and the change-detection mechanism in [[c8-dirty-checking]].

## Before you start

- **Entities and mapping** — what an `@Entity` with an `@Id` is. See [[c8-entities]].
- **EntityManager and Session** — the API you call; Hibernate's `Session` is its implementation. See [[c8-entitymanager-vs-session]].
- **Database transactions** — begin, commit, rollback, and why a commit is all-or-nothing. See [[c7-transactions]].
- **Spring's `@Transactional`** — that a proxy opens a transaction around a method call. See [[c8-transactions]] and [[c5-transactional-as-aop]].

The examples use Spring Boot 3, Jakarta Persistence 3.1 and Hibernate 6. Java snippets that need a database are shown with the SQL Hibernate logs for them (as you would see with `spring.jpa.show-sql=true`); those were not run for this page. The plain-Java models are complete programs whose output is real.

## The intuition

Think of a persistence context as a workbench. When you ask for an entity, the ORM fetches the row from the warehouse (the database), builds an object, puts it on the bench, and also photocopies it. You work on the object directly — change the email, add an order line. Nothing is sent back to the warehouse while you work. When the shift ends (the transaction commits), or when someone needs the warehouse to be up to date (a query is about to run), the ORM compares each object on the bench with its photocopy and sends the warehouse a note for every difference. That is a **flush**.

Three rules follow from the picture. If you ask for the same row twice, you get the object that is already on the bench — there is never a second copy of the same row on one bench. If an object is not on the bench, nobody compares it with anything, so changing it does nothing to the database. And the bench is not shared: each transaction normally gets its own, and it is cleared away when the transaction ends.

The analogy stops working in one place: a flush does not end the work. After flushing, the objects stay on the bench and remain tracked; only the commit makes the written changes permanent.

```mermaid title="What a persistence context holds"
flowchart TB
  EM["EntityManager / Session"] --> PC["Persistence context"]
  PC --> IM["Identity map: (User, 1) -> instance"]
  PC --> SN["Loaded-state snapshots"]
  PC --> AQ["Action queue: pending INSERT / UPDATE / DELETE"]
  TX["@Transactional method"] --> EM
  AQ --> FL["flush: SQL sent"] --> DB[("Database")]
```

## First-level cache and identity map {#c8-first-level-cache}

The **first-level cache** is the map inside every persistence context from an entity's identity — its class and primary key — to the single Java object that represents that row. Because the map guarantees that one key maps to one object, the pattern is also called an **identity map**. It is not optional and cannot be switched off; it is part of what a persistence context is.

When you call `em.find(User.class, 1L)`, Hibernate first looks up `(User, 1)` in the map. If the entity is there, it returns that same object and sends no SQL. If not, it runs a `SELECT`, builds the object, stores it in the map and returns it.

```java title="IdentityMapDemo.java (inside a @Transactional method)"
User u1 = em.find(User.class, 1L);   // SELECT ... FROM users WHERE id = 1
User u2 = em.find(User.class, 1L);   // no SQL: served from the persistence context

System.out.println(u1 == u2);        // true: the same object, not two equal copies
u1.setEmail("ada@new.io");
System.out.println(u2.getEmail());   // ada@new.io, because u2 IS u1
```

The guarantee is **reference equality**, not merely equal field values. That matters for correctness more than for speed. If one part of a request changes the user and another part reads it, they see the same object, so the request never holds two conflicting versions of the same row in memory. Without the identity map, two copies could each be changed and flushed, and one change would overwrite the other.

### Queries also go through the identity map

A JPQL query such as `select u from User u where u.active = true` always goes to the database — the persistence context cannot answer an arbitrary `where` clause from memory. But when the result rows come back, Hibernate checks each row's id against the identity map. For rows whose entity is already managed, it returns the existing object and **ignores the freshly read column values**. Your in-memory changes win over the database state, which keeps the "one object per row" rule intact. The consequence surprises people: if another transaction changed that row after you loaded it, re-querying in the same persistence context does not show you the new values. Use `refresh()` (covered below) when you really need the current database state.

### A model you can run

The program below models the identity map and the snapshot in plain Java. It is not Hibernate, but the behaviour it prints is the behaviour Hibernate has.

```java title="MiniPersistenceContext.java"
import java.util.*;

public class MiniPersistenceContext {
    static class User {
        final long id;
        String email;
        User(long id, String email) { this.id = id; this.email = email; }
    }

    // Pretend database table: id -> email
    static final Map<Long, String> table = new HashMap<>(Map.of(1L, "ada@old.io"));

    // The persistence context: identity map plus a snapshot per managed entity
    static final Map<Long, User> identityMap = new LinkedHashMap<>();
    static final Map<Long, String> snapshots = new HashMap<>();

    static User find(long id) {
        User cached = identityMap.get(id);
        if (cached != null) {
            System.out.println("find(" + id + "): cache hit, no SQL");
            return cached;
        }
        System.out.println("SQL: select id, email from users where id=" + id);
        User u = new User(id, table.get(id));
        identityMap.put(id, u);
        snapshots.put(id, u.email);   // loaded state, kept for dirty checking
        return u;
    }

    static void flush() {
        for (User u : identityMap.values()) {
            if (!Objects.equals(u.email, snapshots.get(u.id))) {
                System.out.println("SQL: update users set email='" + u.email
                        + "' where id=" + u.id);
                table.put(u.id, u.email);
                snapshots.put(u.id, u.email);   // the new state is now "clean"
            }
        }
    }

    static void clear() {
        identityMap.clear();
        snapshots.clear();
    }

    public static void main(String[] args) {
        User a = find(1);
        User b = find(1);
        System.out.println("same instance? " + (a == b));

        a.email = "ada@new.io";
        System.out.println("b sees: " + b.email);

        flush();
        flush();   // nothing changed since the last flush, so no SQL

        clear();
        User c = find(1);
        System.out.println("after clear, same instance? " + (a == c));
    }
}
```

```output
SQL: select id, email from users where id=1
find(1): cache hit, no SQL
same instance? true
b sees: ada@new.io
SQL: update users set email='ada@new.io' where id=1
SQL: select id, email from users where id=1
after clear, same instance? false
```

Walk through it. The first `find` misses and runs the `SELECT`; the second hits. Changing `a.email` is visible through `b` because they are one object. The first `flush` finds a difference from the snapshot and writes it, then updates the snapshot, so the second `flush` writes nothing. After `clear()` the map is empty, so the next `find` loads a *new* object; the old `a` still exists in memory but nothing tracks it any more.

### Scope: one context, not one application

The first-level cache lives exactly as long as its persistence context. In Spring, a container-managed `EntityManager` is **transaction-scoped**: the `EntityManager` you inject with `@PersistenceContext` (or that a Spring Data repository uses) is a proxy that routes to the real `EntityManager` bound to the current transaction. Every repository called inside one `@Transactional` method therefore shares one persistence context, and it is discarded at commit or rollback. Two concurrent requests have two separate contexts and two separate objects for the same row.

Outside a transaction (and without Open Session in View), each repository call gets its own short-lived context, so two `findById(1L)` calls run two `SELECT`s and return two different objects.

This is different from Hibernate's optional **second-level cache**, which is shared across sessions, stores dehydrated row data rather than your objects, and must be enabled per entity. See [[c8-second-level-cache]].

> [!WARNING] Not a performance cache
> The first-level cache only helps repeated lookups by id *within one transaction*. It has no size limit and no eviction: every entity you load stays in it until the context ends or you clear it. Loading 500,000 rows in one transaction keeps 500,000 objects (plus their snapshots) in memory.

## Transient, managed, detached and removed {#c8-managed-detached-removed}

Every entity object is in one of four states relative to a persistence context. The state decides one thing above all: **whether changes you make to the object will reach the database**.

| State | Tracked by a context? | Has a database row? | What happens to changes |
|---|---|---|---|
| **Transient** | No | No (not yet) | Nothing, until you persist it |
| **Managed** | Yes | Yes, or an INSERT is queued | Detected and flushed automatically |
| **Detached** | No (was once) | Yes, probably | Ignored, until you merge it |
| **Removed** | Yes, until flush | Yes, until the DELETE runs | A DELETE is queued at flush |

A **transient** object is one you created with `new` and never handed to JPA. It is an ordinary Java object; the database does not know it exists. `new User("ada@x.io")` is transient.

A **managed** object is in the identity map of an open persistence context. Objects become managed when you `persist()` them, when `find()` or a query loads them, or when `merge()` returns them. Managed is the only state where you can change a field and rely on the change being written — that is what [[c8-dirty-checking]] provides.

A **detached** object was managed once, but its persistence context has ended (transaction committed, `EntityManager` closed) or it was explicitly evicted with `detach()` or `clear()`. It still holds its id and field values, so it looks like a normal entity, which is exactly what makes it dangerous: setting a field on it changes only the Java object. Uninitialised lazy associations on a detached object can no longer be loaded and throw `LazyInitializationException` (see [[c8-lazy-initialization-exception]]).

A **removed** object is managed but scheduled for deletion by `remove()`. The `DELETE` runs at the next flush; until then the object stays in the context. After the transaction commits, a removed object is effectively transient: it is an ordinary Java object whose row is gone.

Here is the most common way the states bite, in a typical Spring application:

```java title="UserService.java"
@Service
public class UserService {
    private final UserRepository users;

    public UserService(UserRepository users) { this.users = users; }

    @Transactional(readOnly = true)
    public User load(long id) {
        return users.findById(id).orElseThrow();   // managed inside this method
    }                                              // commit: the context closes

    public void renameBroken(long id, String name) {
        User u = load(id);    // u is DETACHED as soon as load() returns
        u.setName(name);      // changes the Java object only; no SQL ever runs
    }

    @Transactional
    public void rename(long id, String name) {
        User u = users.findById(id).orElseThrow();  // MANAGED
        u.setName(name);      // UPDATE users SET ... at commit
    }
}
```

`renameBroken` compiles, runs without errors and does nothing to the database, because the object it modifies was detached before the change. `rename` works because the load and the change happen inside the same transaction, so the object is managed when it changes. No exception warns you about the first version; you find out from a bug report.

To decide an object's state, ask two questions: *is there an open persistence context that contains this exact instance?* (managed or removed), and *if not, did this instance ever come from the database?* (detached) or not (transient). Note that the question is about the instance: a detached object and the managed object a later `find()` returns for the same id are two different objects, and only the second one is tracked.

The transitions between states, lifecycle callbacks and the Spring Data mapping of them are covered fully in [[c8-entity-lifecycle]].

## persist(), merge() and remove() {#c8-persist-merge-remove}

These three `EntityManager` operations are how you tell the persistence context to insert, reattach or delete. They look similar, but their contracts are different, and confusing them causes duplicate rows, lost updates and exceptions.

### persist(): make a new object managed

`persist(entity)` takes a **transient** object and makes **that same instance** managed. It returns `void`, because there is nothing to return: the object you passed is now the tracked one. An `INSERT` is queued and normally sent at flush.

```java title="persist (inside a @Transactional method)"
User ada = new User("ada@x.io");   // transient
em.persist(ada);                   // ada is now managed; INSERT queued
ada.setName("Ada");                // tracked: written by an UPDATE after the INSERT
// at commit: insert into users (email, name, id) values (?, ?, ?)
//            update users set email=?, name=? where id=?
```

When the `INSERT` actually runs depends on the id generator. With a sequence (`GenerationType.SEQUENCE`), Hibernate fetches the next id (or uses one from its preallocated block) and can delay the `INSERT` until flush. With `GenerationType.IDENTITY`, the database assigns the id during the `INSERT`, so Hibernate must execute the `INSERT` **immediately inside `persist()`** to learn the id. This is why IDENTITY prevents JDBC insert batching; see [[c8-identity-vs-sequence]].

Other cases: `persist()` on an already managed object is ignored (cascades still run); on a removed object it cancels the deletion and makes it managed again; on a **detached** object it fails with the "detached entity passed to persist" error, because the object looks like an existing row and inserting it would duplicate it. That error often appears when code sets an id by hand on an entity whose id is `@GeneratedValue`; see [[c8-detached-entity-passed-to-persist]].

### merge(): copy state onto a managed object

`merge(entity)` exists for detached objects — typically an entity that came back from a web form, a cache or another transaction. It does **not** attach the object you pass. Instead it:

1. Finds the managed instance with the same id in the current context, or loads it with a `SELECT` if it is not there.
2. Copies the state of the object you passed onto that managed instance.
3. Returns the managed instance.

If the object has no id, or no row exists for its id, `merge()` creates a new managed instance and queues an `INSERT`. Either way, **the argument stays detached** (or transient) and only the return value is tracked.

```java title="merge (inside a @Transactional method)"
User detached = userFromRequest;           // id = 7, name = "Grace"
User managed = em.merge(detached);         // select ... from users where id = 7
System.out.println(managed == detached);   // false

detached.setName("lost");                  // ignored: detached is not tracked
managed.setName("Grace Hopper");           // tracked
// at commit: update users set email=?, name=? where id=7  (name = 'Grace Hopper')
```

> [!MISTAKE] Ignoring merge()'s return value
> `em.merge(user); user.setStatus(ACTIVE);` loses the status change, because `user` is still detached after the call. Always continue with the returned object: `user = em.merge(user);`. Spring Data's `save()` has the same rule, because for an entity with an id it calls `merge()`.

`merge()` copies **every** mapped field from the argument, including nulls. If a request DTO was mapped onto a fresh entity with only some fields set, merging it overwrites the other columns with `null`. For partial updates, load the managed entity and set only the fields that changed instead. Merging a detached entity that is out of date can also overwrite someone else's newer change; an `@Version` column turns that into an `OptimisticLockException` instead (see [[c8-optimistic-locking]]). `merge()` on a removed entity throws `IllegalArgumentException`.

### remove(): schedule a delete

`remove(entity)` moves a **managed** object to the removed state. The `DELETE` is queued and runs at flush, not at the call. `remove()` on a detached object throws `IllegalArgumentException`; you must first obtain the managed instance, for example `em.remove(em.find(User.class, id))` or, to skip the `SELECT`, `em.remove(em.getReference(User.class, id))`. On a transient object, `remove()` is ignored.

Deleting a parent can also delete children, through `CascadeType.REMOVE` or `orphanRemoval = true`; see [[c8-cascade-types]] and [[c8-orphan-removal]].

### How Spring Data maps onto them

`JpaRepository.save(entity)` in Spring Data JPA 3 checks whether the entity is new: by default, an entity is new when its `@Version` property (if it has a wrapper-type one) is `null`, otherwise when its id is `null` (or `0` for a primitive id). New entities go to `persist()` and the same instance is returned; everything else goes to `merge()` and the merged managed copy is returned. `delete(entity)` merges a detached entity if needed and then calls `remove()`. That is why you should always use the object `save()` returns. The trade-offs of calling `save()` at all are in [[c8-save-vs-managed-change]].

| Operation | Input state | Result | SQL (eventually) |
|---|---|---|---|
| `persist(x)` | transient | `x` becomes managed | INSERT |
| `merge(x)` | detached | returns managed copy; `x` unchanged | SELECT if needed, then UPDATE if different |
| `merge(x)` | transient | returns new managed copy | INSERT |
| `remove(x)` | managed | `x` becomes removed | DELETE |

## Flush modes and query-time flush {#c8-flush-modes}

A **flush** is the moment the persistence context synchronises the database with the objects it manages: it runs dirty checking, and sends the queued `INSERT`, `UPDATE` and `DELETE` statements over the open JDBC connection. A flush is **not** a commit. The statements run inside the current transaction; other transactions cannot see them (under the usual isolation levels), and a rollback still undoes them. A commit, in contrast, ends the transaction and makes the changes durable — and before committing, the persistence context flushes so that nothing pending is lost.

Why not send each change immediately? Delaying writes lets Hibernate skip work (a field changed twice produces one update), order statements to respect foreign keys, and group them into JDBC batches. This **write-behind** design is covered in [[c8-write-behind]].

### When a flush happens

A flush happens at three points: when you call `em.flush()` explicitly; before the transaction commits; and, depending on the flush mode, **before a query runs**. The last one is the important one. Consider:

```java title="Query-time flush (inside a @Transactional method)"
em.persist(new User("new@x.io"));                     // INSERT queued, not sent
long count = em.createQuery("select count(u) from User u", Long.class)
               .getSingleResult();
```

If Hibernate ran the `count` without flushing, the database would not yet contain the new user, and the query would return a number that contradicts what your own transaction has done. To prevent that, the default flush mode flushes the pending `INSERT` first:

```sql title="Hibernate log"
insert into users (email, id) values (?, ?)
select count(u1_0.id) from users u1_0
```

### The modes

JPA defines two modes in `FlushModeType`; Hibernate's own `FlushMode` adds two more.

| Mode | Flushes before queries? | Flushes at commit? | Defined by |
|---|---|---|---|
| `AUTO` (default) | When needed for the query to see pending changes | Yes | JPA and Hibernate |
| `COMMIT` | Not required to | Yes | JPA and Hibernate |
| `ALWAYS` | Before every query | Yes | Hibernate only |
| `MANUAL` | No | **No** — only explicit `flush()` | Hibernate only |

Under **`AUTO`**, Hibernate is selective for JPQL/HQL queries: it flushes only if pending changes touch the tables the query reads (its *query spaces*). A pending `UPDATE` to `orders` does not force a flush before a query on `users`. For a **native SQL** query Hibernate cannot reliably tell which tables are involved; when used through JPA it flushes conservatively, but this behaviour has changed across Hibernate versions, so if a native query must see pending changes, call `em.flush()` before it.

Under **`COMMIT`**, queries may read the database without the pending changes, so a query can return stale results within your own transaction. In exchange, it avoids the cost of flushing (and dirty-checking every managed entity) before each query, which can matter in long read-heavy units of work.

Under **`MANUAL`**, nothing is written unless you call `flush()`. Spring uses this for `@Transactional(readOnly = true)` with Hibernate: it sets the session to `MANUAL` and marks it read-only, so no accidental change in a read-only method is ever written and Hibernate can skip keeping snapshots. See [[c8-readonly-transactions]].

You can set the mode per `EntityManager` (`em.setFlushMode(FlushModeType.COMMIT)`) or per query (`query.setFlushMode(...)`).

> [!TIP] Explicit flush has two good uses
> Call `em.flush()` when you need a database error *now* (a unique-constraint violation that you want to catch inside the method rather than at commit, after the method returned), or when the next step reads the database through a channel Hibernate cannot see, such as `JdbcTemplate` on the same transaction. Spring Data offers `saveAndFlush()` for the first case.

## clear(), detach() and refresh() {#c8-clear-detach-refresh}

These three operations remove entities from the persistence context or reset them. They are how you control memory and staleness explicitly instead of waiting for the transaction to end.

### clear(): empty the whole context

`em.clear()` detaches **every** managed entity. The identity map and snapshots are emptied, so memory can be reclaimed, and later lookups load fresh objects. Crucially, **pending changes that have not been flushed are discarded**: a changed entity that is detached by `clear()` before a flush will never be written. That is why `clear()` is almost always preceded by `flush()`.

The classic use is a batch job that processes many rows in one transaction:

```java title="Batch processing with flush and clear"
@Transactional
public void markProcessed(List<Long> ids) {
    int count = 0;
    for (Long id : ids) {
        Order o = em.find(Order.class, id);
        o.setStatus(Status.PROCESSED);
        if (++count % 50 == 0) {
            em.flush();   // write the 50 pending updates first...
            em.clear();   // ...then drop the 50 objects and their snapshots
        }
    }
}   // commit flushes the final partial chunk
```

Without the `clear()`, the context grows by one entity and one snapshot per row, and every flush dirty-checks all of them, so the job gets slower as it runs and can end in an `OutOfMemoryError`. With it, memory stays bounded by the chunk size. Choose the chunk size to match `hibernate.jdbc.batch_size` (see [[c8-jdbc-batching]]). After a `clear()`, any entity reference you kept from before is detached: touching one of its lazy associations throws `LazyInitializationException`, and changing it does nothing.

### detach(): evict one entity

`em.detach(entity)` removes a single entity from the context. Its unflushed changes are discarded, and the detach cascades to associations mapped with `CascadeType.DETACH` (included in `CascadeType.ALL`). Use it when you want to keep an entity as a plain value — for example, to modify a copy for a preview without the change being saved — or to evict one large object from a long unit of work. Hibernate's native equivalent is `Session.evict()`.

### refresh(): reload from the database

`em.refresh(entity)` re-reads a **managed** entity's row and overwrites its fields, **throwing away in-memory changes** to it. It is the answer to the stale-read problem from the identity-map section: re-querying returns the cached object with old values, but `refresh()` runs a `SELECT` and updates the object. Typical uses are reading columns the database itself computed — defaults, trigger-maintained timestamps, generated columns — after a flush, and reloading after a bulk update (see [[c8-bulk-update-bypass]]). `refresh()` on a detached or transient object throws `IllegalArgumentException`. It cascades through `CascadeType.REFRESH`.

| Call | Scope | Unflushed changes | Use for |
|---|---|---|---|
| `clear()` | All entities | Discarded | Bounding memory in batches; forcing fresh reads |
| `detach(e)` | One entity (plus `DETACH` cascades) | Discarded for that entity | Evicting one object, working on a throwaway copy |
| `refresh(e)` | One managed entity | Overwritten from the database | Reading database-computed values; undoing stale state |

## Open Session in View {#c8-open-session-in-view}

**Open Session in View** (OSIV; in JPA terms, *Open EntityManager in View*) is a pattern that keeps one persistence context open for the **entire web request**, from the moment the request enters the application until the response has been rendered, rather than only for the duration of the service transaction.

The problem it solves is lazy loading in the web layer. A service method loads an `Order` inside a transaction and returns it. The controller (or a JSON serialiser) then reads `order.getItems()`. If the persistence context closed at the end of the service transaction, the `Order` is detached, its `items` collection was never initialised, and reading it throws `LazyInitializationException`. With OSIV, the same persistence context is still open, so the lazy load simply runs.

### How Spring Boot does it

In Spring Boot, `spring.jpa.open-in-view` is **`true` by default** for web applications. Boot registers an `OpenEntityManagerInViewInterceptor`, which creates an `EntityManager` when the request starts and binds it to the thread. When a `@Transactional` service method runs, `JpaTransactionManager` finds that `EntityManager` and uses it for the transaction instead of creating a new one. When the transaction commits, the persistence context is **not** closed: its entities stay managed. The interceptor closes it only after the view has rendered. Because the default is considered risky, Boot logs a warning at startup when you have not set the property explicitly, telling you that database queries may be performed during view rendering.

```mermaid title="One request with OSIV enabled"
sequenceDiagram
  participant I as OSIV interceptor
  participant S as OrderService
  participant C as Controller / JSON
  participant DB as Database
  I->>I: open EntityManager, bind to thread
  S->>DB: begin; select order; commit
  Note over S: context stays open, order still managed
  C->>DB: select items (lazy load, no service transaction)
  C->>I: response written
  I->>I: close EntityManager
```

### What it costs

The lazy loads that happen in the controller or serialiser run **outside the service transaction**, in auto-commit mode, each needing a database connection. Three problems follow.

First, it hides **N+1 queries** in the web layer: serialising a list of 50 orders with lazy `items` silently runs 51 queries, and nothing in the service code shows it (see [[c8-nplus1]]). Second, it ties database work to response rendering: a slow client or template keeps the persistence context open, and if lazy loads keep fetching connections, the pool can be exhausted under load. Third, it blurs the transactional boundary: reads in the view are not part of the service's consistent snapshot, and any accidental change made in the view to a still-managed entity is not flushed (no transaction commits after it), which is confusing in a different way.

The alternative is to set `spring.jpa.open-in-view=false` and make each service method return exactly the data the response needs: use a fetch join or an entity graph to load the associations inside the transaction (see [[c8-fetch-joins]] and [[c8-entity-graph]]), or return DTOs and projections instead of entities (see [[c8-dto-boundaries]]). Then a missing association fails loudly in development with `LazyInitializationException`, instead of slowly in production. The production arguments on both sides are in [[c8-osiv-production-tradeoff]].

> [!INTERVIEW] "Should OSIV be on?"
> A strong answer says what it does (one persistence context per request, so lazy loading works in the view), what it costs (hidden queries outside transactions, connections and context held during rendering, N+1 hidden in serialisation), and what replaces it (fetch plans per use case and DTOs at the boundary). Many teams turn it off for APIs and accept it in simple server-rendered apps.

## How it works internally

In Hibernate 6, the persistence context is the `StatefulPersistenceContext` owned by each `Session`. For every managed entity it keeps an **`EntityEntry`** with the entity's status (`MANAGED`, `DELETED`, `READ_ONLY` and others), its id, its version and its **loaded state** — an `Object[]` with one slot per mapped property, which is the snapshot dirty checking compares against. A map keyed by `EntityKey` (entity type plus id) holds the instances: that is the identity map.

Pending writes live in the session's **`ActionQueue`**: insert, update, collection and delete actions. At flush, Hibernate first walks every managed entity, compares current property values with the loaded state, and adds an update action for each dirty one. Then it executes the queue in a fixed order — inserts, then updates, then collection changes, then deletes — over the transaction's JDBC connection. That order matters: because deletes run last, deleting a row and inserting a replacement with the same unique key in one flush violates the unique constraint unless you flush between the two.

In Spring, the injected `EntityManager` is a shared proxy. Each call looks up the `EntityManager` bound to the current transaction in `TransactionSynchronizationManager`; `JpaTransactionManager` binds one when a transaction starts and closes it at completion (unless OSIV opened it, in which case it stays until the request ends). The `EntityManager` itself is not thread-safe, and neither are managed entities; never share them between threads.

## In real systems

Most Spring services rely on the persistence context without naming it: a `@Transactional` method loads an aggregate, calls domain methods that change it, and returns; the commit flushes the changes. That style works well when transactions are short and load a modest number of entities.

Engineers deal with the persistence context explicitly in a handful of situations. Batch and import jobs use the flush-and-clear pattern, or bypass the context entirely with Hibernate's `StatelessSession` or plain JDBC. Read-heavy endpoints use `@Transactional(readOnly = true)` so no snapshots are kept and nothing is flushed. APIs disable OSIV and define fetch plans per use case. When debugging, the first questions are "is this instance managed right now?" and "has a flush happened yet?" — enabling SQL logging (see [[c8-debug-generated-sql]]) shows exactly when each statement runs.

## Trade-offs and alternatives

The persistence context gives you consistency (one object per row), automatic change detection and write-behind batching for free. Its costs are memory proportional to what you load, a dirty-check pass at every flush proportional to the number of managed entities, and behaviour that depends on invisible state: the same line `user.setName(x)` writes to the database or does nothing depending on where it runs.

When those costs dominate, the alternatives are `StatelessSession` (no first-level cache, no dirty checking, each operation runs SQL immediately), `JdbcTemplate` or jOOQ for set-based work, and bulk JPQL updates (see [[c8-bulk-update-bypass]]). Spring Data JDBC is an ORM without a persistence context at all: every `save()` writes immediately and there is no lazy loading. See [[c8-orm-vs-jdbc]].

## Common mistakes

- **Changing a detached entity and expecting it to be saved.** The change lives only in the Java object. Load the entity inside the transaction that changes it, or merge and use the returned instance.
- **Ignoring the return value of `merge()` or `save()`.** The argument stays detached; the returned object is the managed one.
- **Expecting a re-query to show another transaction's change.** The identity map returns your existing object. Use `refresh()` or a new transaction.
- **Calling `clear()` without `flush()`.** Unflushed changes are discarded silently.
- **Loading a huge result set in one transaction.** The context keeps every object and snapshot. Process in chunks with flush-and-clear, or stream with a stateless approach.
- **Assuming `persist()` sends the INSERT immediately.** Only IDENTITY ids force it; otherwise the `INSERT` runs at flush, and constraint errors surface at commit.
- **Relying on OSIV without realising it.** Code works in the web app but throws `LazyInitializationException` in a scheduled job or test, where no request-scoped context exists.

## Interview perspective

*"What is the persistence context?"* — The set of managed entities an `EntityManager` tracks: an identity map from (type, id) to instance, a snapshot per entity for dirty checking, and a queue of pending writes flushed before commit. In Spring it is transaction-scoped.

*"Why does `u1 == u2` after two `find()` calls?"* — The identity map returns the managed instance for that id; the second call sends no SQL. Follow-up: a JPQL query does hit the database but still returns the existing instance for rows already managed.

*"Flush versus commit?"* — Flush sends SQL within the transaction; commit ends it. Commit triggers a flush first. Rollback after a flush still undoes the flushed statements.

*"persist versus merge?"* — `persist` makes the passed transient instance managed and returns nothing; `merge` copies state onto a managed instance (loading it if needed) and returns that instance, leaving the argument detached.

*"What happens with Open Session in View?"* — Covered above; the strong signal is naming the hidden queries and connection cost and proposing fetch plans and DTOs.

## Practice

1. Inside one transaction, call `findById(1L)` twice and run a JPQL query that returns user 1. With SQL logging on, predict how many `SELECT`s you will see and whether the three objects are `==`.
2. Write a method that persists a `User` with a sequence-generated id and then runs `select count(u) from User u`. Predict the log order under `AUTO`, then repeat with `query.setFlushMode(FlushModeType.COMMIT)`.
3. Take a detached `User` with a changed name. Show one version that loses the change and one that saves it with `merge()`.
4. A job updates 200,000 rows and becomes slower over time. Explain why, and rewrite the loop with flush-and-clear.
5. In a Boot app with OSIV on, return an entity with a lazy collection from a controller. Turn OSIV off and fix the resulting exception without turning it back on.

```quiz
Q: In one transaction you call `em.find(User.class, 1L)`, change the email, then run `select u from User u where u.id = 1`. Meanwhile no other transaction touches the row. What does the query return?
- [ ] A new `User` object with the email still in the database, because queries bypass the cache
- [x] The same managed `User` object, with your changed email
- [ ] It throws, because the entity is dirty
> Under the default AUTO flush mode, Hibernate flushes the pending update before the query because it reads the `users` table, and when the row comes back the identity map returns the already-managed instance. Queries do go to the database, but they never create a second object for a managed row.
```

```quiz
Q: What happens to `user` after `User saved = em.merge(user);` where `user` is detached?
- [ ] `user` becomes managed and `saved == user`
- [x] `user` stays detached; `saved` is the managed instance
- [ ] `user` is removed from the database and re-inserted
> `merge()` copies state onto a managed instance and returns it. The argument is never attached, so later changes to `user` are ignored. The first option describes `persist()`, which only accepts transient objects.
```

```quiz
Q: Why is `em.flush()` called before `em.clear()` in a batch loop?
- [ ] `clear()` throws an exception if there are pending changes
- [ ] `flush()` commits the transaction so memory can be freed
- [x] `clear()` detaches everything and discards changes that were not yet flushed
> `clear()` does not write anything. Changes that were only in memory would be lost. `flush()` sends them as SQL inside the still-open transaction; it does not commit.
```

## Quick revision {#quick-revision}

- Persistence context = entities one `EntityManager`/`Session` tracks: identity map + snapshots + action queue.
- Spring: transaction-scoped; repositories in one `@Transactional` share it; discarded at commit/rollback.
- `find()` by id hits the identity map first; queries always hit the database but return existing managed instances.
- States: transient (new, untracked), managed (tracked, auto-flushed), detached (was tracked, changes ignored), removed (DELETE at flush).
- `persist(x)`: transient to managed, returns void; IDENTITY ids INSERT immediately; detached input fails.
- `merge(x)`: returns a managed copy, `x` stays detached; copies all fields including nulls.
- `remove(x)`: managed only; DELETE at flush; detached input throws.
- Flush = SQL sent in the transaction; commit = transaction ends (flush first, except `MANUAL`).
- `AUTO` flushes before queries whose tables have pending changes; `COMMIT` may read stale data; `MANUAL` only explicit; `readOnly=true` uses `MANUAL` in Spring + Hibernate.
- `clear()` detaches all and drops unflushed changes: flush first; `detach()` does one; `refresh()` reloads and overwrites.
- OSIV: Boot default `true`; context lives for the whole request; lazy loads in the view run outside the transaction; prefer `false` with fetch plans and DTOs.

## Key takeaways {#key-takeaways}

- Only managed entities have their changes written; always know whether the instance you hold is managed.
- The identity map guarantees one object per row per persistence context, and it makes repeated reads within a transaction consistent but possibly stale.
- `persist` attaches the object you pass; `merge` returns a different, managed object; use the return value.
- A flush writes SQL without committing, and the default AUTO mode flushes before queries so your own transaction sees its pending changes.
- The context grows with everything you load; bound it with short transactions or flush-and-clear.
- Open Session in View trades convenience in the web layer for hidden queries and longer-held resources.
