---
summary: Lazy loading lets JPA load an entity without loading everything it points to, fetching associations only when your code touches them. You will learn how Hibernate makes that work with proxies and persistent collections, why eager loading is usually the wrong default, and why a LazyInitializationException appears when you touch a lazy association too late.
difficulty: intermediate
minutes: 50
objectives:
  - Explain what FetchType.LAZY and FetchType.EAGER change about the SQL Hibernate runs
  - Choose fetch types for each association kind and justify overriding the JPA defaults
  - Describe how Hibernate proxies and persistent collections defer loading, and what initializes them
  - Debug a LazyInitializationException and pick a fix that keeps transaction boundaries honest
  - Recognise how Open Session in View hides lazy-loading problems instead of solving them
---

## Introduction

An entity rarely stands alone. A `User` has many `Order`s, each `Order` belongs to a `User` and has many `OrderItem`s, each `OrderItem` points at a `Product`, and the `Product` belongs to a `Category`. If loading one `User` meant loading every object reachable from it, a single `findById` could pull thousands of rows into memory to answer a question that only needed the user's email address.

**Lazy loading** is the Object-Relational Mapping (ORM) technique that prevents this. When an association is lazy, Hibernate loads the entity's own row and leaves the association unloaded. The association is fetched the first time your code actually uses it — for example when you call `user.getOrders().size()`. The opposite strategy, **eager loading**, fetches the association at the same time as the entity, whether or not the code will use it.

The choice is made per association with the `fetch` attribute of the mapping annotations:

```java title="User.java"
@Entity
public class User {
    @Id @GeneratedValue
    private Long id;

    private String email;

    // Not loaded until the collection is used
    @OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
    private List<Order> orders = new ArrayList<>();
}
```

This looks like a small configuration detail, but it decides how many SQL statements your application runs, how much memory each request uses, and which exceptions you see in production. Lazy loading is the root cause of the most famous ORM performance bug, the [[c8-nplus1|N+1 problem]], and of the most famous ORM exception, `LazyInitializationException`. Understanding it is the foundation for everything else in this module: [[c8-fetch-joins|fetch joins]], entity graphs and batch fetching are all ways of controlling *when* lazy data gets loaded.

## Before you start

- **Entities and mapping** — what an `@Entity` is and how fields map to columns. See [[c8-entities]].
- **Relationships** — `@ManyToOne`, `@OneToMany` and the owning side. See [[c8-relationships]], [[c8-many-to-one]] and [[c8-one-to-many]].
- **The persistence context** — the per-transaction map of managed entities that Hibernate keeps. See [[c8-persistence-context]]. Lazy loading only works while it is open.
- **Transactions in Spring** — what `@Transactional` starts and ends. See [[c8-transactional-boundaries]].
- **SQL joins** — what a `LEFT JOIN` returns. See [[c7-joins]].

## The intuition

Think of a library catalogue. When you look up a book, the card tells you the title and author and says "see shelf 4B for the full text". The full text is not on the card; you go and get it only if you want to read it. That is lazy loading: the card (the entity) holds a *pointer* that knows how to fetch the content, and the trip to the shelf (the SQL query) happens on demand.

The analogy also explains the exception. The pointer only works while the library is open. If you take the card home and then try to follow "see shelf 4B", nobody is there to fetch the book. In Hibernate terms, the library is the open persistence context (the `Session`). Once the transaction ends and the session closes, a lazy association that was never loaded cannot be loaded any more, and touching it throws `LazyInitializationException`.

Where the analogy stops working: a library card is obviously a different object from the book. A Hibernate lazy association is designed to *look like* the real object — `user.getOrders()` returns something that is a `List<Order>`, and `order.getUser()` returns something that is a `User`. That disguise is what makes lazy loading convenient, and also what makes its failures surprising.

## What the fetch type changes

Take two entities, `Order` and `User`, where an order belongs to one user:

```java title="Order.java"
@Entity
@Table(name = "orders")
public class Order {
    @Id @GeneratedValue
    private Long id;

    private BigDecimal total;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    public User getUser() { return user; }
    public BigDecimal getTotal() { return total; }
}
```

With `FetchType.LAZY`, loading an order runs one statement that reads only the `orders` row:

```sql
select o.id, o.total, o.user_id from orders o where o.id = ?
```

The `user_id` column *is* read — Hibernate needs it to know which user the order belongs to — but the `users` table is not touched. When the code later calls `order.getUser().getEmail()`, Hibernate runs a second statement:

```sql
select u.id, u.email from users u where u.id = ?
```

With `FetchType.EAGER` on the same field, `entityManager.find(Order.class, 1L)` instead runs one statement with a join, because Hibernate must hand back an order whose user is already loaded:

```sql
select o.id, o.total, u.id, u.email
from orders o left join users u on u.id = o.user_id
where o.id = ?
```

The exact SQL differs between Hibernate versions and dialects (aliases, column lists, `left join` versus inner join for non-optional associations), but the shape is what matters: **lazy means "load later, only if used"; eager means "load now, always".**

### The JPA defaults, and why you override them

The Jakarta Persistence specification sets these defaults:

| Annotation | Default fetch type |
|---|---|
| `@ManyToOne` | `EAGER` |
| `@OneToOne` | `EAGER` |
| `@OneToMany` | `LAZY` |
| `@ManyToMany` | `LAZY` |
| `@ElementCollection` | `LAZY` |
| `@Basic` (plain columns) | `EAGER` |

The rule behind them is "single references are cheap, collections are expensive". That rule is only half true. A single reference is cheap *once*, but every query that returns orders now also needs every order's user, and the user may have its own eager references, and so on. The defaults quietly turn small queries into large ones.

The widely used practice, recommended by the Hibernate team, is to **mark every association `LAZY` and decide per query what to fetch**. Collections are already lazy; you add `fetch = FetchType.LAZY` to every `@ManyToOne` and `@OneToOne`. Then each use case says what it needs, using the tools in [[c8-fetch-joins]].

> [!IMPORTANT] Lazy is a hint, eager is a promise
> The specification says `LAZY` is a *hint* the provider may ignore, while `EAGER` is a *requirement*. Hibernate honours `LAZY` for associations in nearly every case (the main exception is described under proxies below). The asymmetry matters for tuning: you can always turn a lazy association into an eager fetch for one query, but you cannot turn a mapped `EAGER` association lazy with a JPQL query.

## Eager Loading {#c8-eager-loading}

**Eager loading** (`FetchType.EAGER`) tells the ORM that whenever it loads an entity, it must also load the marked association before handing the entity to your code. After an eager load, calling the getter never triggers SQL, and it works even after the transaction has ended, because the data is already in memory.

That guarantee sounds attractive, so it is worth seeing exactly what it costs.

### How Hibernate satisfies an eager association

Hibernate has two ways to make an eager association available, and which one it uses depends on *how* you loaded the entity.

When you load by id — `entityManager.find(Order.class, id)` or Spring Data's `findById` — Hibernate builds the SQL itself and can add a join for each eager to-one association, as shown above. One statement, one round trip.

When you load with a query — JPQL, Criteria, or a Spring Data derived method like `findByStatus` or `findAll` — the query you wrote decides the SQL. Hibernate executes it as written and *then* notices that the eager association is not loaded. Because it promised to load it, it issues additional `select`s to fill the gaps. For to-one associations it groups them by the distinct foreign keys, but each still costs a statement unless batching is configured. This is the trap most people meet first:

```java title="OrderRepository.java"
public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByStatus(OrderStatus status);
}
```

With `Order.user` mapped `EAGER`, calling `findByStatus(PAID)` for 100 orders placed by 80 different users runs one query for the orders and then up to 80 queries for the users. The association is eager, and you still get the [[c8-nplus1|N+1 problem]]. **Eager does not mean "joined"**; it only means "loaded before you get the entity back".

### Eager collections

Marking a collection eager is far worse:

```java title="User.java (anti-pattern)"
@Entity
public class User {
    @OneToMany(mappedBy = "user", fetch = FetchType.EAGER)
    private List<Order> orders = new ArrayList<>();
}
```

Now every place that loads a user loads all of that user's orders: the login check, the profile page, the admin list of 500 users. A user with 20,000 orders costs 20,000 rows just to read their email. If the orders have eager collections of their own, the cost compounds.

If two collections on the same entity are eager and Hibernate decides to join both, the SQL result is a **Cartesian product**: a user with 50 orders and 30 addresses produces 50 × 30 = 1,500 rows to describe 81 objects. Hibernate refuses to do this at all when both collections are bags (unordered `List`s) and throws a [[c8-multiple-bag-fetch|MultipleBagFetchException]].

Hibernate-specific annotations change how an eager collection is fetched, not whether: `@Fetch(FetchMode.JOIN)` forces a join, `@Fetch(FetchMode.SELECT)` uses a secondary select per owner, and `@Fetch(FetchMode.SUBSELECT)` loads the collections for all owners in one extra query (see [[c8-subselect-fetch]]).

### You cannot switch eager off per query

The deepest problem with `EAGER` is that it is part of the mapping, so it applies to every query forever. A JPQL query can add fetching (`join fetch`) but it cannot remove a mapped eager fetch. JPA fetch graphs in "fetch" mode are the closest thing, and their effect on mapped-eager attributes is provider-dependent. In practice, if you need the association to be absent for even one use case, it must be mapped lazy.

### When eager is acceptable

Eager loading is defensible for a small, always-needed, to-one reference to a tiny table — say an `Order` pointing at a `Currency` row that every screen displays — and even then many teams keep it lazy and enable the [[c8-second-level-cache|second-level cache]] for the reference table instead. For collections, there is almost never a good case. Eager loading also does not fix serialization problems properly: it hides a `LazyInitializationException` by loading more data than needed.

| | `LAZY` + explicit fetch per query | `EAGER` in the mapping |
|---|---|---|
| Who decides what is loaded | Each query | The mapping, for all queries |
| Unused data loaded | No | Yes, every time |
| Risk of N+1 | If you forget to fetch | Yes, with queries that do not join |
| Works after the transaction | Only for what was fetched | Yes |
| Can be changed per use case | Yes | Can only add, not remove |

> [!MISTAKE] Fixing a LazyInitializationException by switching to EAGER
> Changing `LAZY` to `EAGER` makes the exception go away because the data is now always loaded. It also makes every other query that touches the entity slower and may introduce N+1 queries elsewhere. Fetch the association in the one query that needs it instead.

## How lazy loading works

For lazy loading to work, the object you hold must be able to run SQL later, on its own, the first time you touch it. Hibernate achieves this with two kinds of stand-in objects, one for single references and one for collections, and both need access to an open `Session`.

```mermaid title="What happens when code touches a lazy association"
flowchart TB
  A["order.getUser().getEmail()"] --> B{"Proxy initialized?"}
  B -->|yes| C["Return field value"]
  B -->|no| D{"Session open?"}
  D -->|yes| E["SELECT ... FROM users WHERE id = ?"]
  E --> F["Fill proxy target, mark initialized"]
  F --> C
  D -->|no| G["LazyInitializationException"]
```

## Hibernate Proxies and Persistent Collections {#c8-lazy-proxies}

A **Hibernate proxy** is a placeholder object that Hibernate puts in a lazy to-one field (`@ManyToOne(fetch = LAZY)`, or the owning side of a lazy `@OneToOne`). A **persistent collection** is Hibernate's own implementation of `List`, `Set` or `Map` that it puts in a collection field. Both look like the real thing to your code, both know the identifier of what they stand for, and both load their data from the database the first time you use them.

### Proxies for single references

When Hibernate loads an `Order` whose `user` association is lazy, it reads `user_id = 42` from the row. It does not query `users`. Instead it creates an instance of a **runtime-generated subclass of `User`** — generated with ByteBuddy in Hibernate 5.3 and later — and stores it in `order.user`. That proxy holds three things: the entity name, the identifier `42`, and a reference to the session that created it. Every overridden method checks "am I initialized?" and, if not, asks the session to load row 42 and then delegates to the loaded target.

You can create a proxy yourself, without any query, with `getReference`:

```java title="Proxy behaviour (inside a transaction)"
User ref = entityManager.getReference(User.class, 42L); // no SQL yet

ref.getId();            // no SQL: the proxy already knows its id
ref.getEmail();         // SQL: select ... from users where id = 42

Hibernate.isInitialized(ref);  // true after the getEmail() call
ref.getClass();         // User$HibernateProxy$... not User
```

Several facts follow from this mechanism, and each one causes real bugs:

- **The entity class cannot be `final`, and its methods should not be `final`.** A subclass cannot override final methods, so a final getter would read the proxy's own empty field and return `null`. Hibernate cannot create proxies for a final class and falls back to loading the entity eagerly.
- **Calling the identifier getter does not initialize the proxy.** The id is already known. That makes `order.getUser().getId()` free, which is a useful trick when you only need the foreign key.
- **`getClass()` returns the proxy class.** An `equals` method that compares `getClass() != o.getClass()` will say a proxy is not equal to the real entity with the same id. Use `Hibernate.getClass(o)` or `instanceof`, as covered in [[c8-equals-hashcode]].
- **Reading fields directly bypasses the proxy.** The proxy's own fields are never populated; only its target's are. Code inside the entity that does `other.email` on another instance (for example in `equals`) reads `null` from a proxy. Access other instances through getters.
- **Inheritance confuses `instanceof`.** If `Payment` has subclasses `CardPayment` and `BankPayment`, a lazy `@ManyToOne Payment` is proxied as a subclass of `Payment`, because Hibernate does not know the concrete type without a query. `payment instanceof CardPayment` is `false` even when the row is a card payment. `Hibernate.unproxy(payment)` returns the real, initialized object.

> [!WARNING] The inverse side of a one-to-one is not lazy by default
> For `@OneToOne(mappedBy = "user")` on `User`, the `users` table has no foreign key column pointing at the other side. Without a query, Hibernate cannot know whether the related row exists, so it cannot choose between `null` and a proxy. It therefore loads that side eagerly even when it is marked `LAZY`. The usual fixes are mapping the relationship with `@MapsId` (shared primary key) so only the owning side is navigated, or Hibernate bytecode enhancement. See [[c8-one-to-one]].

### Persistent collections

Collections do not need a proxy subclass, because Hibernate controls which `List` implementation it places in the field. When it loads a `User`, it replaces your `new ArrayList<>()` with a wrapper:

| Field type and mapping | Hibernate wrapper |
|---|---|
| `List` without `@OrderColumn` (a "bag") | `PersistentBag` |
| `List` with `@OrderColumn` | `PersistentList` |
| `Set` | `PersistentSet` |
| `SortedSet` with `@SortNatural` / `@SortComparator` | `PersistentSortedSet` |
| `Map` | `PersistentMap` |

The wrapper knows its **role** (`com.example.User.orders`), the owner's key, and the session. Until it is initialized it holds no elements. Any operation that needs the elements — `size()`, `isEmpty()`, `iterator()`, `get(i)`, `contains()`, a `for` loop, `stream()` — triggers one statement that loads the whole collection:

```sql
select o.user_id, o.id, o.total from orders o where o.user_id = ?
```

Calling `user.getOrders()` alone does *not* trigger SQL; it returns the uninitialized wrapper. That is why the query appears in the logs at the line that iterates, not the line that calls the getter.

Some operations avoid initialization. With Hibernate's `@LazyCollection(LazyCollectionOption.EXTRA)` (deprecated in Hibernate 6), `size()` runs a `count(*)` instead of loading. Adding an element to a bag with `add()` can be queued without loading the bag, which is one reason bags are cheaper for writes than sets: a `Set` must load its contents to check for duplicates.

Two practical consequences follow. First, **do not replace the collection instance** on a managed entity (`user.setOrders(new ArrayList<>())`); Hibernate tracks changes through its wrapper, and replacing it breaks orphan removal and dirty checking. Mutate the existing collection with `clear()` and `add()` instead. Second, the wrapper's `toString()` initializes it, so logging an entity whose `toString()` includes a collection loads it — or throws if the session is closed. See [[c8-to-string-lazy-trap]].

### Utility methods

Hibernate ships static helpers for working with stand-ins:

- `Hibernate.isInitialized(obj)` — `true` if a proxy or collection has loaded its data. It never triggers SQL.
- `Hibernate.initialize(obj)` — forces loading while the session is open. Useful, but it costs one query per call, so calling it in a loop recreates N+1.
- `Hibernate.unproxy(obj)` — returns the real entity behind a proxy, initializing it if needed.
- `Hibernate.getClass(obj)` — the real entity class, initializing if needed.

JPA offers the portable `PersistenceUnitUtil.isLoaded(entity, "attribute")`, obtained from `entityManagerFactory.getPersistenceUnitUtil()`.

### Lazy basic attributes

Plain columns can also be lazy, `@Basic(fetch = FetchType.LAZY)` on a large `byte[]` or text column. Hibernate honours this only when **bytecode enhancement** is enabled at build time (the Hibernate Gradle or Maven plugin rewrites your entity classes so field reads can be intercepted). Without enhancement, the hint is ignored and the column loads with the row. Most applications move large columns into a separate entity mapped with a lazy `@OneToOne` or `@ManyToOne` instead.

## LazyInitializationException {#c8-lazy-initialization-exception}

**`LazyInitializationException`** is the exception Hibernate throws when code touches an uninitialized proxy or persistent collection after the session that created it has closed. The stand-in knows *what* to load but has no open connection to load it with, so it fails instead of returning wrong data.

The messages look like this (Hibernate 6):

```output
org.hibernate.LazyInitializationException: failed to lazily initialize a collection
of role: com.example.User.orders: could not initialize proxy - no Session
```

```output
org.hibernate.LazyInitializationException: could not initialize proxy
[com.example.User#42] - no Session
```

The first is a collection; the role names the entity and field. The second is a proxy; it names the entity and id.

### How it happens

The classic shape is a service that returns an entity and a caller that navigates it:

```java title="UserService.java"
@Service
public class UserService {
    private final UserRepository users;

    public UserService(UserRepository users) { this.users = users; }

    @Transactional(readOnly = true)
    public User loadUser(Long id) {
        return users.findById(id).orElseThrow();
    }   // transaction commits, session closes, user becomes detached
}
```

```java title="UserController.java"
@GetMapping("/users/{id}/order-count")
int orderCount(@PathVariable Long id) {
    User user = userService.loadUser(id);
    return user.getOrders().size();   // LazyInitializationException
}
```

Step by step: `loadUser` starts a transaction and a persistence context. `findById` runs `select ... from users where id = ?` and returns a `User` whose `orders` field is an uninitialized `PersistentBag`. The method returns, Spring commits the transaction, and the persistence context closes. The `User` is now **detached** (see [[c8-managed-detached-removed]]). In the controller, `size()` asks the bag to load itself, the bag finds its session closed, and it throws.

The same thing happens in other places that are easy to miss:

- **JSON serialization.** Jackson calls every getter on an entity returned from a controller, including lazy ones, after the service transaction has ended. See [[c8-entity-serialization]].
- **`toString()`, `equals()` and `hashCode()`** that read lazy fields, called from logging or from putting a detached entity in a `HashSet`.
- **Asynchronous code.** An entity passed to `@Async` methods, `CompletableFuture` tasks or message listeners runs on a thread with no session.
- **Caches.** An entity stored in a Spring cache or HTTP session and read in a later request.
- **Tests.** A test method without `@Transactional` that loads through a repository and then navigates.

### Fixes, from best to worst

The real question an exception like this asks is: *which part of the code is responsible for deciding what data this use case needs?* The good fixes all answer "the service, inside its transaction".

**1. Fetch what the use case needs in the query.** Use a fetch join or an entity graph so the association is loaded before the transaction ends:

```java title="UserRepository.java"
@Query("select u from User u left join fetch u.orders where u.id = :id")
Optional<User> findWithOrders(@Param("id") Long id);

@EntityGraph(attributePaths = "orders")
Optional<User> findWithOrdersById(Long id);
```

Both are covered in [[c8-fetch-joins]].

**2. Map to a DTO inside the transaction.** If the caller only needs a few values, build a Data Transfer Object (DTO) in the service while the session is open, or query the DTO directly with a projection (see [[c8-projections]] and [[c8-dto-boundaries]]):

```java title="UserService.java"
@Transactional(readOnly = true)
public UserSummary summary(Long id) {
    User user = users.findById(id).orElseThrow();
    // the session is still open here, so this lazy load works
    return new UserSummary(user.getEmail(), user.getOrders().size());
}
```

This works, but it still loads the whole collection to count it. A query that returns `count(o)` is cheaper. The point is that the entity never leaves the transaction.

**3. Initialize explicitly.** `Hibernate.initialize(user.getOrders())` inside the transaction works, but scatters fetching decisions through service code and costs a query per call.

**Not fixes:**

- **Switching to `EAGER`.** Loads the association everywhere, forever (see [[c8-eager-loading]]).
- **`hibernate.enable_lazy_load_no_trans=true`.** This Hibernate setting opens a temporary session and connection for *each* lazy load outside a transaction. The exception disappears and is replaced by hidden N+1 queries, each in its own short transaction with no consistent view of the data. Treat it as an anti-pattern.
- **Relying on Open Session in View**, described next.

### Open Session in View hides the exception

Spring Boot sets `spring.jpa.open-in-view=true` by default. **Open Session in View (OSIV)** registers an interceptor that opens an `EntityManager` at the start of each web request and closes it only after the response is rendered. The transaction still ends when the service method returns, but the persistence context stays open, so lazy loads in the controller or during JSON serialization succeed, each running in auto-commit mode.

Spring Boot logs a warning at startup when you have not set the property explicitly, because the trade-off is real: the exception disappears, but database connections are held for the whole request, and lazy loads during rendering turn into N+1 queries that nobody sees in the service code. Many teams set `spring.jpa.open-in-view=false` so these problems surface as exceptions during development rather than as slow pages in production. The full trade-off is in [[c8-open-session-in-view]] and [[c8-osiv-production-tradeoff]].

> [!TIP] Make the exception your friend
> With OSIV disabled, a `LazyInitializationException` in a test is a precise report: "this use case needs association X and its query does not fetch it". Fix the query, and you have also prevented an N+1 problem.

## Worked example: following the SQL

Here is one request traced through the logs, with `spring.jpa.show-sql=true` (or the logging described in [[c8-debug-generated-sql]]) and OSIV disabled. The entities are the `User` and `Order` above, with `Order.user` lazy and `User.orders` lazy.

```java title="OrderService.java"
@Transactional(readOnly = true)
public String describe(Long orderId) {
    Order order = orders.findById(orderId).orElseThrow();   // (1)
    BigDecimal total = order.getTotal();                    // (2)
    Long userId = order.getUser().getId();                  // (3)
    String email = order.getUser().getEmail();              // (4)
    int count = order.getUser().getOrders().size();         // (5)
    return email + " #" + userId + " " + total + " of " + count;
}
```

| Step | Code | SQL run | Why |
|---|---|---|---|
| 1 | `findById` | `select ... from orders where id=?` | Loads the order row; `user` becomes a proxy for id from `user_id` |
| 2 | `getTotal()` | none | A basic column, already loaded |
| 3 | `getUser().getId()` | none | The proxy knows its id |
| 4 | `getUser().getEmail()` | `select ... from users where id=?` | First real use of the proxy initializes it |
| 5 | `getOrders().size()` | `select ... from orders where user_id=?` | First use of the persistent collection |

Three statements, each run only when needed. Notice that step 5 loads *every* order of the user just to count them, and that if this method were called in a loop over 100 orders, steps 4 and 5 would each run up to 100 times. That second observation is the [[c8-nplus1|N+1 problem]], the subject of the next lesson.

Now remove `@Transactional` from the method. Spring Data's `findById` runs in its own short transaction, which ends before step 2. Steps 2 and 3 still work, because neither needs SQL. Step 4 throws `LazyInitializationException: could not initialize proxy [com.example.User#7] - no Session`.

## In real systems

Production Spring applications typically follow a few conventions that grow directly from this lesson:

- **Every association is mapped `LAZY`.** Code review flags any `EAGER`, and some teams enforce it with an ArchUnit rule or a test that scans entity metadata.
- **Each read use case owns a fetch plan.** Repository methods are named for what they fetch (`findWithItemsById`) and use [[c8-fetch-joins|fetch joins or entity graphs]]. List screens and APIs often skip entities altogether and query [[c8-projections|DTO projections]].
- **OSIV is disabled**, so lazy-loading mistakes fail loudly in tests.
- **Entities do not cross the web boundary.** Controllers return DTOs built inside the transaction, which keeps Jackson away from proxies.
- **Statement counts are measured.** [[c8-hibernate-statistics]] or a datasource proxy counts queries per request, and tests assert the count (see [[c8-nplus1-tests]]).
- **`hibernate.default_batch_fetch_size`** is set (often 16–100) as a safety net, so any lazy load that slips through is batched. See [[c8-batch-fetch-size]].

## Trade-offs and alternatives

Lazy loading's benefit is that the initial query loads only the root entity, so memory use and SQL cost match what the code actually touches. Its cost is that loading becomes implicit: a getter call can run SQL, the number of statements depends on the shape of the code, and data must be used inside the session.

The alternatives are not really replacements but complements:

- **Fetch joins and entity graphs** keep associations lazy in the mapping and load them eagerly for one query. This is the standard way to get the benefits of both.
- **Batch and subselect fetching** keep loading lazy but group many lazy loads into a few statements.
- **DTO projections** avoid entities, and therefore lazy loading, entirely for read-only views.
- **Plain SQL with JDBC or jOOQ** makes every query explicit at the cost of writing mapping code (see [[c8-orm-vs-jdbc]]).

## Common mistakes

- **Leaving `@ManyToOne` at its default.** It is eager, so every query that returns the entity pays for it, often with extra statements. Add `fetch = FetchType.LAZY` explicitly.
- **Expecting `getOrders()` to run the query.** The query runs at the first operation on the collection. When reading logs, look for iteration, `size()` or serialization.
- **Returning entities from controllers.** Serialization touches every lazy field after the transaction. Return DTOs.
- **`getClass()` in `equals`.** A proxy has a different class from the entity. Compare with `instanceof` or `Hibernate.getClass`.
- **Final entity classes or methods**, for example Kotlin classes without the `all-open` plugin. Proxies cannot override them, so laziness silently stops working or getters return `null`.
- **Calling `Hibernate.initialize` in a loop.** It is one query per call; use a fetch join or batch fetching.
- **Turning on `enable_lazy_load_no_trans`.** It hides the exception and the cost.

## Interview perspective

**"What is lazy loading in Hibernate?"** A strong answer names the mechanism, not only the definition: associations are replaced by proxies (to-one) or persistent collection wrappers (to-many) that hold the identifier and a session reference, and run a `select` on first access. Mention the JPA defaults and that you map everything lazy.

**"Why do you get `LazyInitializationException`, and how do you fix it?"** Explain that the persistence context closed when the transaction ended, so the proxy cannot load. Good fixes fetch in the query (fetch join, entity graph) or map to a DTO inside the transaction. Mention that `EAGER`, OSIV and `enable_lazy_load_no_trans` hide the problem and why.

**Follow-ups:** "Does `order.getUser().getId()` hit the database?" (no). "Why is `@OneToOne(mappedBy)` loaded even when lazy?" (Hibernate cannot tell null from a proxy without querying). "If `@ManyToOne` is eager, why do I still see one query per row with `findAll`?" (JPQL queries do not join eager associations; Hibernate loads them with secondary selects).

## Practice

1. An `Invoice` has `@ManyToOne Customer customer` with no `fetch` attribute and `@OneToMany List<InvoiceLine> lines`. List the SQL that `invoiceRepository.findAll()` runs for 50 invoices from 10 customers, then rewrite the mapping and add one repository method so an invoice list page with customer names needs one statement.
2. A colleague's `equals` is `if (getClass() != o.getClass()) return false; return id.equals(((Product) o).id);`. Describe two separate ways this fails when one side is a proxy, and write a correct version.
3. With OSIV disabled, a controller returns a `User` entity and the client sees HTTP 500. Write down the exception you expect, which code touched the lazy field, and two fixes.

```quiz
Q: `Order.user` is `@ManyToOne(fetch = FetchType.LAZY)`. Inside a transaction you load an order and call `order.getUser().getId()`. What SQL runs for the user?
- [ ] `select ... from users where id = ?`, because any getter initializes a proxy
- [x] None, because the proxy already holds the identifier
- [ ] A join with `orders`, because the identifier lives in the orders table
- [ ] It throws, because proxies cannot be read inside a transaction
> Hibernate builds the proxy from the `user_id` column it already read, so the identifier getter is answered without SQL. Other getters, such as `getEmail()`, do initialize it.
```

```quiz
Q: Why does a `@ManyToOne` mapped `EAGER` still produce one extra query per distinct user when you call `orderRepository.findByStatus(PAID)`?
- [ ] Eager associations are always loaded with one select per row
- [ ] Spring Data disables joins for derived queries
- [x] The query's SQL comes from the JPQL, which has no join, so Hibernate loads the promised associations with secondary selects afterwards
- [ ] The second-level cache intercepts each load
> Eager is a promise that the data will be loaded, not an instruction to join. Loading by id lets Hibernate add a join, but a JPQL or derived query is executed as written and the eager associations are filled in afterwards. Batch fetching or a `join fetch` avoids the extra statements.
```

```quiz
Q: Which fix for a `LazyInitializationException` in a controller keeps both performance and transaction boundaries sound?
- [ ] Change the association to `FetchType.EAGER`
- [ ] Set `hibernate.enable_lazy_load_no_trans=true`
- [ ] Rely on `spring.jpa.open-in-view=true`
- [x] Fetch the association in the service query (fetch join or entity graph) or return a DTO built inside the transaction
> The others make the exception disappear by loading data everywhere, by opening a session per lazy load, or by keeping the session open for the whole request. All three hide extra queries. Fetching in the query states exactly what the use case needs.
```

## Quick revision {#quick-revision}

- **Lazy** loads an association on first use; **eager** loads it with the entity, always.
- JPA defaults: `@ManyToOne`/`@OneToOne` eager, collections lazy. Map everything `LAZY` and fetch per query.
- Eager does not mean joined: `find` can join, JPQL/derived queries load eager associations with secondary selects (N+1).
- Eager collections load everything every time; two joined eager bags cause `MultipleBagFetchException`; eager cannot be switched off per query.
- To-one lazy associations are **proxies**: ByteBuddy subclasses holding id and session. `getId()` does not initialize; `getClass()` is the proxy class; final classes/methods break proxies.
- Inverse `@OneToOne(mappedBy)` is effectively eager without bytecode enhancement.
- Collections are **persistent collections** (`PersistentBag`, `PersistentSet`, …); the getter does not load, `size()`/iteration does. Do not replace the instance.
- Helpers: `Hibernate.isInitialized`, `initialize`, `unproxy`, `getClass`.
- `LazyInitializationException` = touching an uninitialized stand-in after the session closed: controllers, Jackson, `toString`, async, caches.
- Fix by fetching in the query or mapping to DTOs inside the transaction; not by `EAGER`, `enable_lazy_load_no_trans` or OSIV.
- Spring Boot's `spring.jpa.open-in-view` defaults to `true`; disabling it surfaces lazy-loading mistakes early.

## Key takeaways {#key-takeaways}

- Lazy loading keeps queries small by loading associations only when code uses them; it is the right default for every association.
- Hibernate implements it with proxies for references and wrapper collections for to-many associations, and both need an open session to load.
- Eager loading is a mapping-wide promise that loads data for every query and still causes N+1 with JPQL; avoid it except for tiny reference data.
- A `LazyInitializationException` means a use case's query did not fetch what the use case needs; fix the query or return a DTO.
- Open Session in View and `enable_lazy_load_no_trans` hide that signal and move the cost into hidden queries.
- Lazy loading is what makes the N+1 problem possible, and fetch joins, entity graphs and batch fetching are how you control it.
