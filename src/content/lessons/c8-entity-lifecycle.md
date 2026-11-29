---
summary: Every JPA entity moves through four states — transient, managed, detached and removed — and the state decides which operations are legal, when SQL runs and whether your changes are saved. You will learn every transition, what triggers it in a Spring application, and the lifecycle callbacks that fire along the way.
difficulty: intermediate
minutes: 45
objectives:
  - Draw the entity state machine and name the operation or event behind each transition
  - Predict the result of persist(), merge(), remove(), detach() and refresh() for an entity in each state
  - Explain when INSERT, UPDATE and DELETE statements are actually executed relative to the call that caused them
  - Trace how Spring transaction boundaries and Spring Data save() move entities between states
  - Choose the right lifecycle callback (@PrePersist, @PreUpdate, @PostLoad and others) and know when it fires
---

## Introduction

An entity object in JPA is an ordinary Java object, but its relationship to the database changes over time. Right after `new Order()`, the database has never heard of it. Inside a transaction, after you persist it, Hibernate watches every field and will write changes automatically. After the transaction ends, the same object still has its id and data, but Hibernate has stopped watching, and changes to it are ignored. The **entity lifecycle** is the name for these states and the rules for moving between them.

The lifecycle matters because the same line of code means different things in different states. `em.persist(order)` inserts a new row for a transient object but throws for a detached one. `order.setStatus(SHIPPED)` produces an `UPDATE` for a managed object and nothing at all for a detached one. `em.remove(order)` queues a `DELETE` for a managed object and throws for a detached one. Bugs like lost updates, duplicate inserts, "detached entity passed to persist" and `LazyInitializationException` are all lifecycle bugs: code that assumed one state while the object was in another.

This lesson treats the lifecycle as a state machine: the states, every transition and what triggers it, the timing of the SQL each transition causes, how Spring's transactions and Spring Data repositories drive the transitions for you, and the callbacks you can hook into. The container that does the tracking — the persistence context — is explained in [[c8-persistence-context]]; this lesson focuses on the object's journey through it.

## Before you start

- **The persistence context** — the per-transaction set of tracked entities, with its identity map. See [[c8-persistence-context]] and its section [[c8-first-level-cache]].
- **Entities and ids** — `@Entity`, `@Id` and `@GeneratedValue`. See [[c8-entities]] and [[c8-id-generatedvalue]].
- **Transactions in Spring** — `@Transactional` opens a transaction around a method call. See [[c8-transactions]].

Examples use Jakarta Persistence 3.1, Hibernate 6 and Spring Boot 3. Code that needs a database is shown with the SQL Hibernate would log; it was not run for this page.

## The four states

| State | In a persistence context? | Database row? | Changes saved? | How you get one |
|---|---|---|---|---|
| **Transient** (new) | No | No | No | `new Order()` |
| **Managed** | Yes | Yes, or INSERT pending | Yes, at flush | `persist`, `find`, a query, `merge`'s return value |
| **Detached** | No | Yes (as of when it was loaded) | No | Context closed, `detach`, `clear` |
| **Removed** | Yes, until flush | Until the DELETE runs | — | `remove` on a managed entity |

The short definitions are in [[c8-managed-detached-removed]]. The key idea to carry into the rest of this lesson: **state belongs to an instance, relative to a particular persistence context**. A detached `Order` with id 5 and the managed `Order` a later `find(Order.class, 5L)` returns are two different objects in two different states, even though they represent the same row.

## The state machine

```mermaid title="Entity lifecycle in JPA"
stateDiagram-v2
  [*] --> Transient: new Entity()
  Transient --> Managed: persist()
  [*] --> Managed: find() / query / getReference()
  Managed --> Removed: remove()
  Removed --> Managed: persist()
  Removed --> [*]: flush and commit (DELETE)
  Managed --> Detached: commit or rollback / close / detach() / clear()
  Detached --> Managed: merge() returns a managed copy
  Detached --> [*]: garbage collected
```

Read each arrow as "this call or event moves this instance". The one arrow that is not quite that is `merge()`: the detached object never becomes managed itself; a *different* object, the managed copy, carries its state. The diagram draws it that way because, from the row's point of view, the data has re-entered the persistence context.

## Every transition, and when its SQL runs

### Transient to managed: persist()

`persist()` makes the instance managed and queues an `INSERT`. The `INSERT` is normally sent at **flush** — before commit, before a query that reads the table, or on an explicit `flush()`. The exception is `GenerationType.IDENTITY`: the database generates the id during the insert, so Hibernate executes the `INSERT` immediately inside `persist()` to find out the id.

```java title="OrderService.java"
@Transactional
public Long place(long customerId) {
    Order order = new Order();                                   // transient
    order.setCustomer(customers.getReferenceById(customerId));   // proxy, no SELECT
    em.persist(order);                                           // managed
    order.setStatus(Status.NEW);                                 // tracked
    return order.getId();
}
```

```sql title="Hibernate log (SEQUENCE ids)"
select nextval('orders_seq')
insert into orders (customer_id, status, id) values (?, ?, ?)
update orders set customer_id=?, status=? where id=?
```

With a sequence, `getId()` already works after `persist()` because the id came from the sequence, while the `INSERT` waits until flush. Hibernate captures the entity's state for the insert when `persist()` is called, so a field changed afterwards (the status here) is typically written by a separate `UPDATE` right after the `INSERT` — set fields before persisting to avoid the extra statement. Because the insert is delayed, a constraint violation surfaces at commit, after the method body finished — call `flush()` if you need the error inside the method.

`persist()` cascades to associations mapped with `CascadeType.PERSIST` (or `ALL`). If a managed entity references a transient one through an association that does *not* cascade, the flush fails with a `TransientObjectException` / "object references an unsaved transient instance" error; see [[c8-transient-object-exception]].

### Database to managed: find(), queries and getReference()

Loading creates managed instances directly; there is no transient phase. `find()` returns the instance from the identity map if present, otherwise it runs a `SELECT`. Queries always run SQL but reuse managed instances for rows already in the context. `getReference()` (Spring Data: `getReferenceById()`) returns a managed **proxy** without any SQL; the `SELECT` runs the first time you read a non-id field. If the row does not exist, that first access throws `EntityNotFoundException`. Proxies are covered in [[c8-lazy-proxies]].

### Managed to managed: changes and flush

While managed, every change is recorded by comparison with the loaded snapshot at flush and turned into an `UPDATE`. Flushing does not change the state: after a flush the entity is still managed, and further changes produce further updates. See [[c8-dirty-checking]].

### Managed to removed: remove()

`remove()` marks the entity removed and queues a `DELETE` for the next flush. The object remains in the persistence context until then, and `em.contains(entity)` returns `false` once it is removed. Calling `persist()` on it before the flush puts it back to managed and cancels the delete. Removal cascades through `CascadeType.REMOVE`; removing a child from a collection with `orphanRemoval = true` also makes the child removed. See [[c8-cascade-types]] and [[c8-orphan-removal]].

### Managed to detached: the context ends

Entities become detached in four ways: the transaction commits or rolls back (for Spring's transaction-scoped persistence context, the context closes with it), the `EntityManager` is closed, `detach(entity)` evicts one entity, or `clear()` evicts all. Detaching never writes anything; unflushed changes made to the entity are lost. See [[c8-clear-detach-refresh]].

A rollback deserves a special note. After a rollback, the database is back where it was, but the Java objects are not: a managed entity you changed still holds the changed values when it becomes detached, and an entity you persisted may still hold the id it was assigned. Do not reuse entity objects after a rollback; reload them.

### Detached to managed: merge()

`merge(detached)` loads the managed instance with the same id (from the context, or with a `SELECT`), copies the detached object's state onto it, and returns it. At flush, if any copied value differs from the loaded snapshot, an `UPDATE` runs. If no row exists for the id, `merge()` treats the object as new and inserts it. The argument stays detached. See [[c8-persist-merge-remove]].

### Operation-by-state summary

| Operation | Transient | Managed | Detached | Removed |
|---|---|---|---|---|
| `persist(x)` | becomes managed, INSERT | ignored (cascades run) | exception | managed again |
| `merge(x)` | returns new managed copy, INSERT | returns `x` itself | returns managed copy | `IllegalArgumentException` |
| `remove(x)` | ignored | removed, DELETE | `IllegalArgumentException` | ignored |
| `refresh(x)` | `IllegalArgumentException` | reloaded from DB | `IllegalArgumentException` | `IllegalArgumentException` |
| `detach(x)` | ignored | detached | ignored | detached (DELETE cancelled) |

These are the Jakarta Persistence 3.1 rules as Hibernate 6 implements them through the `EntityManager` API; Hibernate's older native `Session` methods such as `saveOrUpdate()` and `update()` had different rules and were deprecated in Hibernate 6.

## A worked trace through one request

Here is a typical update flow in a REST service, traced state by state.

```java title="ProfileController and ProfileService"
@RestController
class ProfileController {
    private final ProfileService service;
    ProfileController(ProfileService service) { this.service = service; }

    @PutMapping("/users/{id}/email")
    UserDto changeEmail(@PathVariable long id, @RequestBody EmailRequest req) {
        return service.changeEmail(id, req.email());
    }
}

@Service
class ProfileService {
    private final UserRepository users;
    ProfileService(UserRepository users) { this.users = users; }

    @Transactional
    public UserDto changeEmail(long id, String email) {
        User user = users.findById(id).orElseThrow();   // (1) managed
        user.setEmail(email);                           // (2) still managed, now dirty
        return UserDto.from(user);                      // (3) copy what the client needs
    }                                                   // (4) flush + commit, then detached
}
```

| Step | `user` state | SQL |
|---|---|---|
| 1. `findById` | managed (snapshot taken) | `select ... from users where id=?` |
| 2. `setEmail` | managed, differs from snapshot | none yet |
| 3. build DTO | managed | none (or lazy loads if the DTO reads associations) |
| 4. method returns | flush, commit, then detached | `update users set email=?, ... where id=?` |

The service never calls `save()`, yet the update happens, because the entity was managed when it changed. The controller receives a DTO rather than the entity, so nothing outside the transaction touches a detached entity's lazy associations. Compare the version that maps the request body straight onto a `User` and calls `save()`: that object is detached (it has an id but was never loaded in this context), so `save()` goes to `merge()`, which issues a `SELECT`, copies *every* field including the ones the client did not send, and may overwrite columns with `null`. Loading and changing the managed entity avoids both problems.

## Spring's view of the lifecycle

Spring Data repositories call the same `EntityManager` operations, so they follow the same state machine:

- `save(entity)` calls `persist()` if the entity is **new** and `merge()` otherwise, and returns the managed instance. "New" means the wrapper-type `@Version` field is `null` if there is one, otherwise the id is `null` (or `0` for primitive ids). An entity can override the check by implementing `Persistable.isNew()`, which matters for assigned ids such as client-generated UUIDs: without it, `save()` sees a non-null id, calls `merge()`, and runs a pointless `SELECT` before the `INSERT`. See [[c8-uuid-identifiers]].
- `findById`, derived queries and `@Query` methods return managed entities when called inside a transaction.
- `delete(entity)` calls `remove()`, merging the entity first if it is detached. `deleteById(id)` loads the entity and removes it, so callbacks and cascades run.
- `saveAndFlush()` is `save()` followed by `flush()`.

Where a transaction begins and ends decides when entities detach. A repository call outside any `@Transactional` method runs in its own short transaction, so its results are detached the moment it returns (unless Open Session in View keeps a request-wide context open; see [[c8-open-session-in-view]]). See [[c8-transactional-boundaries]].

## Lifecycle callbacks

JPA lets an entity, or a separate listener class registered with `@EntityListeners`, run code at points in the lifecycle. These **callbacks** are methods annotated with one of seven annotations:

| Callback | Fires |
|---|---|
| `@PrePersist` | When `persist()` is called (or `merge()` creates a new instance), before the INSERT |
| `@PostPersist` | After the INSERT has executed (at flush, or immediately with IDENTITY) |
| `@PreUpdate` | At flush, when dirty checking found the entity changed, before the UPDATE |
| `@PostUpdate` | After the UPDATE has executed |
| `@PreRemove` | When `remove()` is called |
| `@PostRemove` | After the DELETE has executed |
| `@PostLoad` | After the entity is loaded from the database, or after `refresh()` |

```java title="Order.java"
@Entity
public class Order {
    @Id @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;
    private Instant createdAt;
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        createdAt = updatedAt = Instant.now();
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();   // runs only if some other field was dirty
    }
}
```

Two timing details catch people out. `@PreUpdate` runs at flush, not at the setter call, and only when the entity is actually dirty, so `updatedAt` reflects flush time. `@PostPersist` may run long after `persist()` returned, because the `INSERT` is delayed. Callbacks should not call the `EntityManager` or touch other entities' relationships — the specification says portable applications must not — and they do not run for bulk JPQL `UPDATE`/`DELETE` statements, which bypass the lifecycle entirely (see [[c8-bulk-update-bypass]]). For audit fields, Spring Data's `@CreatedDate` and `@LastModifiedDate` are implemented with exactly these callbacks; see [[c8-auditing]] and [[c8-entity-callbacks]].

## Common mistakes

- **Assuming `save()` always inserts.** For an entity with an id it merges, which may `SELECT` first and then update.
- **Changing an entity after its transaction ended.** It is detached; the change is ignored. Load and change inside one transaction.
- **Passing a detached entity to `persist()`.** It fails; use `merge()` or load the entity. Setting an id manually on a generated-id entity causes the same error.
- **Expecting `remove()` to delete immediately.** The `DELETE` runs at flush; a unique-key insert later in the same flush can run before it.
- **Reusing entities after a rollback.** Their in-memory state no longer matches the database.
- **Returning entities from services to controllers and serialisers.** Lazy associations on detached entities throw; map to DTOs inside the transaction.

## Interview perspective

*"Name the entity states and how an entity moves between them."* Draw the state machine: transient to managed by `persist`; loaded straight into managed; managed to removed by `remove`; managed to detached when the context ends or by `detach`/`clear`; back by `merge`, which returns a different instance.

*"When does the INSERT happen after `persist()`?"* At flush, unless the id uses IDENTITY, which forces an immediate insert. A strong answer connects this to batching and to when constraint errors appear.

*"What does Spring Data `save()` do with an entity that has an id?"* It calls `merge()` and returns the managed copy; follow-ups are `Persistable` for assigned ids and why you must use the return value.

*"When does `@PreUpdate` run?"* At flush, only if the entity is dirty — not when the setter runs, and never for bulk updates.

## Practice

1. For each of the five operations in the summary table, write a small test with `@DataJpaTest` and `TestEntityManager` that puts an entity in each state and checks the result. See [[c8-testentitymanager]].
2. Trace the states and SQL for: load an entity, change it, `detach()` it, change it again, `merge()` it, commit. Which changes reach the database?
3. Give an entity a client-generated UUID id. Log the SQL of `save()` with and without implementing `Persistable`.
4. Add `@PrePersist` and `@PreUpdate` logging to an entity, then persist it, change it twice and commit. How many times does each callback fire?

```quiz
Q: A `User` was loaded in a transaction that has committed. You call `user.setName("Ada")` and then, in a new transaction, `em.persist(user)`. What happens?
- [ ] The name change is written with an UPDATE
- [ ] A second row is inserted for the user
- [x] Persist fails because the entity is detached
> After commit the instance is detached: it has an id and a row. `persist()` only accepts new (transient) objects, so Hibernate rejects it with the "detached entity passed to persist" error. To save the change, use `user = em.merge(user)`.
```

```quiz
Q: When does a method annotated `@PreUpdate` run?
- [ ] Every time a setter on the entity is called
- [x] At flush, when dirty checking finds the entity changed, before its UPDATE
- [ ] When the transaction begins
> Hibernate does not intercept setters for this purpose; it compares with the snapshot at flush. If nothing differs, no UPDATE is issued and `@PreUpdate` does not run.
```

## Quick revision {#quick-revision}

- States: transient (new), managed (tracked), detached (was tracked), removed (DELETE pending).
- Transient to managed: `persist`; INSERT at flush, immediately for IDENTITY.
- Loading (`find`, queries, `getReference`) creates managed instances directly; `getReference` is a proxy with no SQL until used.
- Managed changes become UPDATEs at flush; flushing keeps the entity managed.
- `remove` (managed only) queues a DELETE; `persist` before flush cancels it.
- Detach happens at commit/rollback/close or via `detach`/`clear`; unflushed changes are lost.
- `merge` returns a managed copy; argument stays detached; no row means INSERT.
- Spring Data `save`: new (null version or id) means `persist`, else `merge`; use the return value; `Persistable` for assigned ids.
- Callbacks: `@PrePersist` at persist, `@PreUpdate` at flush if dirty, `@PostLoad` after load/refresh; none for bulk JPQL.

## Key takeaways {#key-takeaways}

- An entity's state, not the line of code, decides whether a change is saved and whether an operation is legal.
- SQL usually runs at flush, not at the call that caused it, so errors and callbacks can appear later than you expect.
- Transaction boundaries are lifecycle boundaries: entities detach when the transaction-scoped context closes.
- `merge()` and Spring Data's `save()` return a different, managed object; always continue with it.
- Lifecycle callbacks run at state transitions inside the persistence context and are skipped by bulk updates.
