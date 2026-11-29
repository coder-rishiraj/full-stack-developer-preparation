---
summary: A Spring Data JPA repository is an interface you never implement, yet it works. This lesson opens the box — how the runtime proxy is built, how method names become queries, how custom code and domain events plug in, which transactions repository methods run in, and how entity lifecycle callbacks fit around them.
difficulty: advanced
minutes: 60
objectives:
  - Explain how Spring Data builds a repository proxy and routes each method call to a base implementation, a custom fragment or a query
  - Choose a query lookup strategy and predict which query a method will run
  - Implement a custom repository fragment and a custom base repository class
  - Publish domain events from an aggregate and explain exactly when they fire
  - Predict the transaction a repository method runs in, and debug a missing-transaction error on a modifying query
  - Use JPA lifecycle callbacks and entity listeners without breaking the persistence context
---

## Introduction

In [[c8-repositories]] you declared an interface like this and injected it:

```java title="OrderRepository.java"
public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByCustomerIdAndStatus(Long customerId, OrderStatus status);
}
```

Nobody wrote a class that implements `OrderRepository`, yet `orderRepository.save(order)` inserts a row and `findByCustomerIdAndStatus(7L, PAID)` runs a correct `SELECT`. That works because Spring Data generates the implementation at startup: it builds a **proxy** object that implements your interface and decides, method by method, what each call should do.

Treating that machinery as magic is fine until something surprises you: a `@Modifying` query fails with "no transaction is in progress", a method name that compiled fine stops the application at startup, a domain event never fires, or a custom method you added is silently shadowed. Every one of those has a simple explanation once you know the parts. This lesson covers them in the order a call travels: the proxy, the query lookup, custom implementations, domain events, transaction defaults, and finally the JPA entity callbacks that run when the persistence provider flushes.

All behaviour described is for Spring Data JPA 3.x (Spring Boot 3) with Hibernate 6 as the provider.

## Before you start

- **Repositories** — `CrudRepository`, `JpaRepository` and derived query methods. See [[c8-repositories]], [[c8-jparepository-crudrepository]] and [[c8-derived-query-methods]].
- **`@Query`** — declared JPQL and native queries. See [[c8-query-annotation]].
- **Spring AOP proxies** — how Spring wraps a bean in a proxy that intercepts calls. See [[c5-aop]] and [[c5-transactional-as-aop]].
- **Transactions** — what `@Transactional` starts and when it commits. See [[c8-transactional-boundaries]] and [[c8-readonly-transactions]].
- **Entity lifecycle** — transient, managed, detached and removed states, and flushing. See [[c8-entity-lifecycle]] and [[c8-persistence-context]].
- **Spring application events** — `ApplicationEventPublisher` and listeners. See [[c5-application-events]].

## The intuition

Think of the repository proxy as a receptionist at a company switchboard. Every call (method invocation) arrives at the same desk. The receptionist has a directory: calls for "save" or "findById" go to the general office (the shared base implementation), calls for a department you staffed yourself go to that department (your custom fragment), and calls whose name describes a request — "find by customer id and status" — are turned into a written order and sent to the database. Around every call, a supervisor (the transaction interceptor) may open and close a transaction.

The analogy stops working in one place: the directory is not consulted afresh on each call. Spring Data works out where every method goes **once, at startup**, which is why a bad method name fails when the application starts rather than when the method is first called.

## Repository Proxies {#c8-repository-proxies}

A **repository proxy** is the object Spring Data creates at runtime to implement your repository interface. When you inject `OrderRepository`, you receive this proxy; there is no class you wrote behind it.

### How the proxy is built

Spring Boot's auto-configuration (or an explicit `@EnableJpaRepositories`) scans for interfaces that extend `Repository`. For each one it registers a bean definition whose factory is a `JpaRepositoryFactoryBean`. When the bean is created, the factory bean asks a `JpaRepositoryFactory` to produce the repository, and the factory does roughly this:

1. Reads the interface's metadata: the domain type (`Order`), the id type (`Long`), and the declared methods.
2. Creates the **target** — an instance of the base implementation, `SimpleJpaRepository<Order, Long>`, given the `EntityManager` and entity information. This class contains real code for `save`, `findById`, `findAll`, `delete` and the rest.
3. Detects **fragments** — custom implementations you supplied (covered below).
4. Builds a Spring AOP `ProxyFactory` that implements your interface, with the target behind it and a chain of interceptors in front: exception translation, transaction handling, the query executor, and the dispatcher to fragments.
5. For every query method, resolves a `RepositoryQuery` object up front using the query lookup strategy.

The result is a JDK dynamic proxy (your repository is an interface, so no class-based proxy is needed). Logging `orderRepository.getClass()` prints something like `jdk.proxy2.$Proxy123`, not a class name you recognise.

```mermaid title="Where a repository call goes"
flowchart LR
    C["Service calls repo.method(...)"] --> P["JDK proxy"]
    P --> T["Transaction interceptor"]
    T --> Q{"Query method?"}
    Q -- yes --> R["Prepared RepositoryQuery runs JPQL/SQL"]
    Q -- no --> F{"Custom fragment has it?"}
    F -- yes --> CF["Your Impl class"]
    F -- no --> S["SimpleJpaRepository"]
```

### A miniature version you can run

The real proxy uses Spring AOP, but the core trick is the JDK's `java.lang.reflect.Proxy`: one `InvocationHandler` receives every call and decides what to do. This standalone program mimics the routing — methods that the base class has go there, and a `findBy...` name is interpreted as a query:

```java title="ProxyDemo.java"
import java.lang.reflect.*;
import java.util.*;

public class ProxyDemo {
    record User(long id, String email, boolean active) {}

    interface UserRepository {
        Optional<User> findById(long id);              // "base" CRUD method
        List<User> findByActive(boolean active);       // derived query method
        long count();
    }

    // Plays the role of SimpleJpaRepository: implements the generic CRUD methods.
    static class SimpleRepository {
        final List<User> table;
        SimpleRepository(List<User> table) { this.table = table; }
        public Optional<User> findById(long id) {
            return table.stream().filter(u -> u.id() == id).findFirst();
        }
        public long count() { return table.size(); }
    }

    public static void main(String[] args) {
        var target = new SimpleRepository(List.of(
            new User(1, "ana@example.com", true),
            new User(2, "bo@example.com", false),
            new User(3, "cy@example.com", true)));

        InvocationHandler handler = (proxy, method, a) -> {
            String name = method.getName();
            try {   // 1. does the base implementation have this method?
                Method m = SimpleRepository.class.getMethod(name, method.getParameterTypes());
                System.out.println("[route] " + name + " -> base implementation");
                return m.invoke(target, a);
            } catch (NoSuchMethodException e) {
                // 2. otherwise treat the name as a query: findBy<Property>
                String prop = name.substring("findBy".length());
                System.out.println("[route] " + name + " -> derived query on '"
                    + Character.toLowerCase(prop.charAt(0)) + prop.substring(1) + "'");
                return target.table.stream().filter(u -> u.active() == (boolean) a[0]).toList();
            }
        };

        UserRepository repo = (UserRepository) Proxy.newProxyInstance(
            UserRepository.class.getClassLoader(),
            new Class<?>[] { UserRepository.class }, handler);

        System.out.println(repo.getClass().getSimpleName().startsWith("$Proxy"));
        System.out.println(repo.findById(2).map(User::email).orElse("none"));
        System.out.println(repo.findByActive(true).size());
        System.out.println(repo.count());
    }
}
```

```output
true
[route] findById -> base implementation
bo@example.com
[route] findByActive -> derived query on 'active'
2
[route] count -> base implementation
3
```

`Proxy.newProxyInstance` creates a class at runtime that implements `UserRepository`; every method on it forwards to `handler`. The handler first looks for a matching method on the base implementation and invokes it reflectively. When there is none, it parses the method name. Spring Data does the same two things, with two important differences: it parses names into a query **once at startup** rather than on each call, and it caches the routing decision per method so no reflection lookup happens on the hot path.

### Consequences of being a proxy

Because the repository is a proxy around `SimpleJpaRepository`, a few things follow. Calls go through interceptors only when they come *through the proxy*; that matters if you write a custom base class whose methods call each other (internal calls skip the interceptors, the same self-invocation rule as any Spring proxy, see [[c5-expose-proxy]]). Exceptions from JPA are translated into Spring's `DataAccessException` hierarchy by the `PersistenceExceptionTranslationInterceptor`, so you catch `DataIntegrityViolationException` rather than a Hibernate `ConstraintViolationException`. And startup cost scales with the number of repositories and query methods, since each query is parsed and (for JPQL) validated against the `EntityManagerFactory` when the proxy is built.

> [!NOTE] `save` is persist-or-merge
> `SimpleJpaRepository.save` asks whether the entity is new. With a generated `@Id`, "new" means the id is `null` (or a `@Version` field is `null`); a new entity is passed to `persist`, anything else to `merge`, which returns a *different* managed instance. Use the returned value. Details are in [[c8-save-vs-managed-change]].

## Query Lookup Strategy {#c8-query-lookup-strategy}

A **query lookup strategy** is the rule Spring Data uses to decide, for each query method on a repository, where its query comes from: a query you declared, or one derived from the method name. It is resolved when the proxy is created.

### The two sources of a query

A **declared query** is one you wrote. It can come from a `@Query` annotation on the method, or from a **named query** — a JPA `@NamedQuery` on the entity, or an entry in `META-INF/orm.xml` — whose name follows the convention `<EntityName>.<methodName>`. For a method `findRecent` on a repository of `Order`, Spring Data looks for a named query called `Order.findRecent`.

A **derived query** is built by parsing the method name with `PartTree`: the subject (`find`, `count`, `exists`, `delete`), an optional `Distinct`/`Top3`/`First`, then `By` followed by property expressions joined with `And`/`Or`, with keywords such as `GreaterThan`, `Containing`, `IsNull` and a trailing `OrderBy...`. See [[c8-derived-query-methods]] for the grammar.

### The three strategies

| Strategy | Behaviour |
|---|---|
| `CREATE_IF_NOT_FOUND` (default) | Use a declared query if one exists (`@Query`, then a named query); otherwise derive from the name |
| `CREATE` | Always derive from the method name; declared named queries are ignored |
| `USE_DECLARED_QUERY` | Only use declared queries; a method with none fails at startup |

You change it on the enabling annotation: `@EnableJpaRepositories(queryLookupStrategy = QueryLookupStrategy.Key.USE_DECLARED_QUERY)`. Spring Boot has no property for it, so an application that wants a non-default strategy declares `@EnableJpaRepositories` itself. Almost every application keeps the default.

With the default, precedence goes `@Query` first, then a named query, then derivation. Here is how three methods resolve:

```java title="OrderRepository.java"
public interface OrderRepository extends JpaRepository<Order, Long> {

    // 1. @Query wins over everything
    @Query("select o from Order o where o.total > :min")
    List<Order> findBig(@Param("min") BigDecimal min);

    // 2. No @Query; an @NamedQuery named "Order.findRecent" exists on the entity
    List<Order> findRecent();

    // 3. Neither; derived: select o from Order o where o.status = ?1
    List<Order> findByStatus(OrderStatus status);
}
```

If `Order.findRecent` did not exist, `findRecent` would be parsed as a derived query, `PartTree` would find no `By` clause it understands for a property called `recent`… and the application would fail to start with a `QueryCreationException` saying it could not create a query for the method. That startup failure is a feature: the error appears in the first second of a deployment, not on the first customer request.

### Startup validation

Each declared JPQL query is passed to the `EntityManager` when the proxy is built, so Hibernate parses it and reports syntax errors or unknown attributes at startup. Native queries (`nativeQuery = true`) are not validated against the database — the SQL is only checked when it first runs. Derived queries are validated by property resolution: `findByStatsu` fails because `Order` has no `statsu` property.

Spring Boot also offers `spring.data.jpa.repositories.bootstrap-mode=deferred` or `lazy`, which postpones repository initialisation to speed up startup. In `lazy` mode, a broken method can go unnoticed until the repository is first used, which is why `default` is the safe choice in production and `deferred` is a compromise (initialised in the background, before the application reports it has started).

> [!TIP] Prefer `@Query` over long names
> `findByCustomerIdAndStatusAndCreatedAtAfterOrderByCreatedAtDesc` is legal but unreadable. Once a derived name passes two or three conditions, a declared `@Query` with a short, intention-revealing method name is easier to review.

## Custom Repository Implementations {#c8-custom-repository-impl}

A **custom repository implementation** is code you write that becomes part of a Spring Data repository. You use it when a method cannot be expressed as a derived or declared query: a dynamic Criteria query, a JDBC batch, a call to a stored procedure, or logic that needs several statements.

### Fragments

Spring Data composes a repository from **fragments**. Each fragment is an interface plus an implementation class. You define a fragment interface, implement it in a class whose name is the interface name plus the postfix `Impl`, and extend the fragment interface from your repository:

```java title="OrderSearch.java"
public interface OrderSearch {
    List<Order> search(OrderFilter filter);
}
```

```java title="OrderSearchImpl.java"
// The name must be OrderSearchImpl for Spring Data to find it.
class OrderSearchImpl implements OrderSearch {

    @PersistenceContext
    private EntityManager em;

    @Override
    public List<Order> search(OrderFilter filter) {
        var cb = em.getCriteriaBuilder();
        var q = cb.createQuery(Order.class);
        var o = q.from(Order.class);
        var predicates = new ArrayList<Predicate>();
        if (filter.status() != null) predicates.add(cb.equal(o.get("status"), filter.status()));
        if (filter.minTotal() != null) predicates.add(cb.ge(o.get("total"), filter.minTotal()));
        q.where(predicates.toArray(Predicate[]::new));
        return em.createQuery(q).getResultList();
    }
}
```

```java title="OrderRepository.java"
public interface OrderRepository extends JpaRepository<Order, Long>, OrderSearch {
    List<Order> findByStatus(OrderStatus status);
}
```

At startup Spring Data notices that `OrderRepository` extends `OrderSearch`, looks for a bean or class named `OrderSearchImpl` in the scanned packages, and adds it as a fragment. A call to `orderRepository.search(filter)` is dispatched to your class; `findByStatus` still becomes a derived query and `save` still goes to `SimpleJpaRepository`. The `Impl` class is an ordinary Spring bean, so it can inject `EntityManager`, `JdbcTemplate` or other beans.

The postfix is configurable (`@EnableJpaRepositories(repositoryImplementationPostfix = "Custom")`). The older convention — a single `OrderRepositoryImpl` class for the whole repository — still works, but per-fragment classes are preferred because fragments can be reused across repositories.

### Precedence

When two parts provide the same method signature, **custom fragments win over the base implementation**, and fragments declared earlier in the `extends` list win over later ones. So you can override `save` by declaring it in a fragment and implementing it — useful for, say, `saveAll` that uses JDBC batching. The order rule also means that reordering `extends` clauses can change behaviour, so keep overriding fragments rare and obvious.

### A custom base class

A fragment adds methods to one repository. To change behaviour for *every* repository — for example, adding a `refresh(entity)` method or a `findByIdOrThrow` everywhere — you replace the base class:

```java title="BaseRepository.java"
@NoRepositoryBean
public interface BaseRepository<T, ID> extends JpaRepository<T, ID> {
    T findByIdOrThrow(ID id);
}
```

```java title="BaseRepositoryImpl.java"
public class BaseRepositoryImpl<T, ID> extends SimpleJpaRepository<T, ID>
        implements BaseRepository<T, ID> {

    private final JpaEntityInformation<T, ?> info;

    public BaseRepositoryImpl(JpaEntityInformation<T, ?> info, EntityManager em) {
        super(info, em);
        this.info = info;
    }

    @Override
    public T findByIdOrThrow(ID id) {
        return findById(id).orElseThrow(() -> new EntityNotFoundException(
            info.getEntityName() + " " + id + " not found"));
    }
}
```

```java title="JpaConfig.java"
@Configuration
@EnableJpaRepositories(repositoryBaseClass = BaseRepositoryImpl.class)
class JpaConfig {}
```

`@NoRepositoryBean` stops Spring Data from trying to create a proxy for `BaseRepository` itself (it has no domain type). The constructor signature `(JpaEntityInformation, EntityManager)` is the one `JpaRepositoryFactory` calls. Repositories then extend `BaseRepository<Order, Long>` instead of `JpaRepository`.

> [!MISTAKE] Custom code that skips the transaction
> A fragment method is not covered by `SimpleJpaRepository`'s `@Transactional` annotations, because it is not a method of that class. If your `Impl` method writes, annotate it (or its class) with `@Transactional`, or make sure the caller's service method already runs in one.

## Domain Events from Aggregates {#c8-domain-events}

A **domain event** is an object that records that something meaningful happened in the domain — `OrderPaid`, `CustomerRegistered`. Spring Data lets an aggregate root (see [[c8-aggregate-boundaries]]) collect such events while its methods run, and publishes them automatically when the aggregate is saved through its repository. This keeps the decision "an order was paid, so tell the rest of the system" inside the entity, rather than scattered across service code that must remember to publish.

### Two annotations, or one base class

Spring Data looks for a method annotated `@DomainEvents` that returns the pending events, and a method annotated `@AfterDomainEventPublication` that clears them. `AbstractAggregateRoot` implements both for you:

```java title="Order.java"
@Entity
@Table(name = "orders")
public class Order extends AbstractAggregateRoot<Order> {

    @Id @GeneratedValue
    private Long id;

    @Enumerated(EnumType.STRING)
    private OrderStatus status = OrderStatus.NEW;

    public void markPaid(String paymentRef) {
        if (status != OrderStatus.NEW) throw new IllegalStateException("already " + status);
        status = OrderStatus.PAID;
        registerEvent(new OrderPaid(id, paymentRef));   // queued, not published yet
    }
}

public record OrderPaid(Long orderId, String paymentRef) {}
```

```java title="PaymentService.java"
@Service
class PaymentService {
    private final OrderRepository orders;
    PaymentService(OrderRepository orders) { this.orders = orders; }

    @Transactional
    public void confirm(Long orderId, String ref) {
        Order order = orders.findById(orderId).orElseThrow();
        order.markPaid(ref);
        orders.save(order);   // publishes OrderPaid, then clears the list
    }
}
```

```java title="ShippingListener.java"
@Component
class ShippingListener {
    @TransactionalEventListener   // default phase: AFTER_COMMIT
    void on(OrderPaid event) {
        System.out.println("schedule shipment for order " + event.orderId());
    }
}
```

The events are held in a `@Transient` list inside the aggregate (`AbstractAggregateRoot` marks it so it is never mapped to a column).

### When exactly they fire

Publication is done by an interceptor on the repository proxy, so events are published **only when you call one of the repository methods that receive the aggregate**: `save`, `saveAll`, `saveAndFlush`, `saveAllAndFlush`, `delete`, `deleteAll(Iterable)`, `deleteInBatch` and `deleteAllInBatch(Iterable)`. Methods that receive only an id, such as `deleteById`, cannot publish because they never see the aggregate's event list.

Two consequences surprise people. First, **dirty checking alone publishes nothing**. In `confirm` above, the `save` call is technically unnecessary for persistence — the order is managed and would be updated at commit anyway — but without it, `OrderPaid` would never be published. Second, events are published **synchronously** through Spring's `ApplicationEventPublisher`, inside the `save` call. A plain `@EventListener` therefore runs immediately, inside the open transaction, before the database row is updated. If that listener sends an email and the transaction later rolls back, the email has gone out for an order that is not paid.

`@TransactionalEventListener` fixes the second problem: it holds the event until the surrounding transaction reaches the chosen phase (`AFTER_COMMIT` by default) and drops it on rollback. After commit, the listener's own database work needs a new transaction (`@Transactional(propagation = REQUIRES_NEW)`) because the original one is finished.

| Listener | Runs | Sees rollback? |
|---|---|---|
| `@EventListener` | Immediately, inside `save` | No — runs even if the transaction later rolls back |
| `@TransactionalEventListener` (`AFTER_COMMIT`) | After the transaction commits | Yes — not called on rollback |

> [!WARNING] Events are not durable
> If the process crashes between commit and the after-commit listener, the event is lost. When another service must reliably learn about the change, write the event to an outbox table in the same transaction and publish it from there.

## Repository Transaction Defaults {#c8-repository-transactions}

**Repository transaction defaults** are the `@Transactional` settings that Spring Data applies to repository methods when you have not configured any. They explain why `orderRepository.save(o)` works with no `@Transactional` anywhere, and why a `@Modifying` query does not.

### What `SimpleJpaRepository` declares

`SimpleJpaRepository` is annotated at class level with `@Transactional(readOnly = true)`. Its methods that change data — `save`, `saveAll`, `delete`, `deleteById`, `deleteAll`, `flush`, `saveAndFlush` and the batch deletes — are each annotated with a plain `@Transactional`, which overrides the class default with a read-write transaction. The transaction interceptor on the proxy reads these annotations from the target class.

So, called from code that has no transaction:

- `findById`, `findAll`, `count`, `existsById` each run in their own short **read-only** transaction. Spring sets the JDBC connection read-only and Hibernate sets the session's flush mode to manual and skips dirty-checking snapshots for loaded entities (see [[c8-readonly-transactions]]).
- `save` runs in its own read-write transaction, which commits when `save` returns.

Called from a service method that already has a `@Transactional` transaction, the default propagation `REQUIRED` means the repository method simply **joins** the outer transaction. A read-only flag on the inner method does not make the outer read-write transaction read-only.

### Declared query methods get nothing

The class-level default applies to methods of `SimpleJpaRepository`. **Query methods you declare on your interface** — derived methods and `@Query` methods — are not methods of that class, and Spring Data documents that they get no transaction configuration by default. A derived read still works outside a transaction because the `EntityManager` can run a query without one. A modifying query cannot:

```java title="OrderRepository.java"
public interface OrderRepository extends JpaRepository<Order, Long> {

    @Modifying
    @Query("update Order o set o.status = 'EXPIRED' where o.createdAt < :cutoff")
    int expireOlderThan(@Param("cutoff") Instant cutoff);
}
```

Called from a non-transactional method, `expireOlderThan` fails with an `InvalidDataAccessApiUsageException` wrapping JPA's `TransactionRequiredException` ("Executing an update/delete query"). Fix it either by calling it from a `@Transactional` service method, which is usually right because the service defines the unit of work, or by annotating the repository method with `@Transactional`.

You can also put `@Transactional(readOnly = true)` on the repository interface itself and annotate modifying methods individually; Spring Data's own documentation recommends this pattern so declared query methods get the read-only optimisation too. You can redeclare a CRUD method to change its settings, for example `@Transactional(timeout = 10) List<Order> findAll();`.

### The real boundary is the service

Relying on repository defaults means each repository call is its own transaction. Two saves in a row from a non-transactional method are two transactions: if the second fails, the first is already committed. Entities loaded by `findById` in such code are detached the moment the call returns, so touching a lazy association throws `LazyInitializationException` (see [[c8-lazy-initialization-exception]]) — unless Open Session in View is masking it. The repository defaults are a safety net; transactional boundaries belong on service methods, as [[c8-transactional-boundaries]] explains.

```mermaid title="Joining versus separate transactions"
sequenceDiagram
    participant S as Service (no @Transactional)
    participant R as Repository proxy
    participant DB as Database
    S->>R: save(a)
    R->>DB: BEGIN, INSERT a, COMMIT
    S->>R: save(b)
    R->>DB: BEGIN, INSERT b fails, ROLLBACK
    Note over DB: a stays committed
```

> [!INTERVIEW] "Do repositories need `@Transactional`?"
> CRUD methods inherited from `SimpleJpaRepository` already have it — read-only for reads, read-write for writes. Declared query methods have none, so a `@Modifying` query needs a surrounding transaction. In practice the service method should own the transaction so several repository calls commit or roll back together.

## Entity Callbacks and Listeners {#c8-entity-callbacks}

**Entity callbacks** are methods the persistence provider calls at fixed points in an entity's lifecycle — before it is inserted, after it is loaded, before it is updated, and so on. They let you attach small, entity-local logic (filling a timestamp, normalising a field, computing a derived value) to persistence events without calling it from every service.

### The seven JPA callbacks

JPA defines seven annotations. Hibernate calls the annotated method at the moment the corresponding operation happens:

| Annotation | Called |
|---|---|
| `@PrePersist` | When `persist` is called, before the insert is scheduled |
| `@PostPersist` | After the `INSERT` has executed (at flush; for `IDENTITY` ids, during `persist`) |
| `@PreUpdate` | At flush, before the `UPDATE`, only if dirty checking found changes |
| `@PostUpdate` | After the `UPDATE` has executed |
| `@PreRemove` | When `remove` is called |
| `@PostRemove` | After the `DELETE` has executed |
| `@PostLoad` | After the entity is loaded from the database or refreshed |

A callback method can be declared on the entity itself (no parameters) or in a separate **entity listener** class attached with `@EntityListeners` (one parameter: the entity, typed as `Object` or a supertype):

```java title="Product.java"
@Entity
@EntityListeners(AuditTrailListener.class)
public class Product {
    @Id @GeneratedValue
    private Long id;

    private String sku;
    private Instant createdAt;
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        sku = sku.trim().toUpperCase();
        createdAt = updatedAt = Instant.now();
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
```

```java title="AuditTrailListener.java"
public class AuditTrailListener {
    @PostPersist @PostUpdate @PostRemove
    void log(Object entity) {
        System.out.println("changed: " + entity.getClass().getSimpleName());
    }
}
```

The order matters when both exist: listeners from `@EntityListeners` run before the entity's own callback methods, and superclass listeners and callbacks run before subclass ones. A listener can be shared across many entities, which is why Spring Data JPA's auditing is a listener: `AuditingEntityListener` fills `@CreatedDate`, `@LastModifiedDate`, `@CreatedBy` and `@LastModifiedBy` (see [[c8-auditing]]). Since Hibernate 5.3, listener classes in a Spring Boot application can have Spring beans injected, because Spring Boot registers a bean container with Hibernate.

### Rules that keep callbacks safe

The JPA specification says portable callbacks should not call `EntityManager` operations, run queries, or change relationships of other entities. The reason is timing: `@PreUpdate` runs in the middle of a flush, while Hibernate is walking its list of dirty entities. Starting a query there can trigger another flush or modify the collection being iterated. Keep callbacks to modifying the entity's own basic fields.

Two behaviours catch people. `@PreUpdate` changes are only seen if something else already made the entity dirty — setting `updatedAt` in `@PreUpdate` works because the callback only runs when there is already an update, and Hibernate includes the new value in that same `UPDATE`. And **bulk JPQL updates and deletes do not fire callbacks at all**, because they go straight to the database without loading entities (see [[c8-bulk-update-bypass]]); an `@Modifying` query will not touch `updatedAt`.

### Spring Data's `EntityCallback` is a different thing

Spring Data also has an `EntityCallback` API (`BeforeConvertCallback`, `BeforeSaveCallback` and so on). It is used by modules that do their own mapping — Spring Data JDBC, MongoDB, R2DBC — and is **not** used by Spring Data JPA, where the JPA provider owns the lifecycle. In a JPA application, use JPA callbacks and listeners, or Hibernate's own event listeners for lower-level needs.

## Worked example: one request through the layers

Put the pieces together for `paymentService.confirm(42L, "ch_1")` from the domain-events section, with SQL logging on:

1. The call enters `PaymentService`'s transactional proxy; a read-write transaction begins and an `EntityManager` is bound to the thread.
2. `orders.findById(42L)` reaches the repository proxy. The transaction interceptor sees `readOnly = true` on `SimpleJpaRepository.findById`, finds the existing transaction and joins it. Hibernate runs `select ... from orders where id=?`. `@PostLoad` callbacks, if any, run.
3. `order.markPaid("ch_1")` changes `status` and queues `OrderPaid`. No SQL yet.
4. `orders.save(order)` reaches the proxy. The event-publishing interceptor notes the aggregate; `SimpleJpaRepository.save` sees a non-null id and calls `merge`, which returns the same managed instance. The interceptor then publishes `OrderPaid` and calls the clearing method. The `@TransactionalEventListener` registers itself to run after commit.
5. The service method returns. Spring commits: Hibernate flushes, dirty checking finds `status` changed, `@PreUpdate` runs, `update orders set status=? where id=?` executes, `@PostUpdate` runs, the database commits.
6. After commit, `ShippingListener.on` prints `schedule shipment for order 42`.

Swap step 4's `save` out and the update still happens at step 5, but step 6 never does. Swap the listener to `@EventListener` and it prints during step 4, before the update exists.

## In real systems

Most teams use repositories as thin persistence ports: derived queries for simple lookups, `@Query` for anything with a join or projection, and one custom fragment per repository for dynamic search built with Criteria or [[c8-specifications]]. A custom base class is less common and usually adds one or two cross-cutting helpers.

Domain events are popular in codebases following domain-driven design, often combined with a transactional outbox so that `@TransactionalEventListener` writes to a table and a separate process publishes to Kafka. Entity callbacks are mostly used through `AuditingEntityListener`; hand-written callbacks tend to be limited to normalisation and timestamps.

When something misbehaves, the first diagnostic step is to log `org.springframework.orm.jpa.JpaTransactionManager` at `DEBUG`, which shows each transaction being created, joined and committed, alongside Hibernate's SQL log (see [[c8-debug-generated-sql]]).

## Trade-offs and alternatives

Generated repositories remove a lot of boilerplate and catch query mistakes at startup. The cost is indirection: behaviour depends on naming conventions (`Impl` postfix, `Entity.method` named queries), on annotations on a class you did not write, and on proxy rules. Developers new to a codebase often cannot tell where a method's implementation lives.

Domain events through `save` are elegant but implicit: a reader cannot see from `PaymentService` that `save` publishes. Some teams prefer publishing explicitly with `ApplicationEventPublisher` from the service, trading a little repetition for visibility.

For heavy reporting or complex SQL, a plain `JdbcTemplate`/`JdbcClient` or jOOQ class next to the repository is often clearer than forcing it through a fragment. JPA callbacks suit entity-local rules; anything that needs other beans, other entities or external calls belongs in a service or an event listener.

## Common mistakes

- **Calling a `@Modifying` query outside a transaction.** It throws `TransactionRequiredException`. Declared query methods inherit no transaction; call them from a `@Transactional` service method.
- **Expecting events without `save`.** Changing a managed aggregate and letting dirty checking update it publishes no domain events. Call `save` (or publish explicitly).
- **Using `@EventListener` for side effects that must follow a commit.** It runs inside `save`, before the commit. Use `@TransactionalEventListener`.
- **Misnaming the fragment class.** `OrderSearchImplementation` or a class outside the scanned packages is not found, and startup fails because Spring Data tries to derive a query from `search` and cannot. Use the exact `Impl` postfix.
- **Querying inside `@PreUpdate`.** It can recurse into flushing or throw `ConcurrentModificationException`. Keep callbacks to the entity's own fields.
- **Expecting callbacks on bulk updates.** JPQL `update`/`delete` bypasses the persistence context; set timestamps in the query itself.
- **Ignoring `save`'s return value for detached entities.** `merge` returns a different instance; later changes to the old one are lost.

## Interview perspective

**"How does Spring Data implement an interface you never implemented?"** At startup a `JpaRepositoryFactory` builds a JDK dynamic proxy for the interface. Behind it sits `SimpleJpaRepository` for CRUD methods, any custom fragments, and a prepared `RepositoryQuery` per query method. Interceptors around it handle transactions, exception translation and event publication. A strong answer mentions that queries are resolved and validated at startup.

**"What is the query lookup strategy?"** The rule for where a query comes from: default `CREATE_IF_NOT_FOUND` uses `@Query`, then a named query `Entity.method`, then derives from the method name. Follow-up: native queries are not validated at startup.

**"When are domain events published, and how would you make them reliable?"** On `save`/`delete`-style repository calls that receive the aggregate, synchronously. Use `@TransactionalEventListener` to act after commit, and an outbox table if delivery must survive crashes.

**"Why did my update query throw `TransactionRequiredException` when `save` works?"** `save` is annotated `@Transactional` on `SimpleJpaRepository`; declared methods are not.

## Practice

1. Add a fragment `OrderStats` with a method `Map<OrderStatus, Long> countByStatus()` implemented with a JPQL `group by`. Confirm that `OrderRepository` can still use derived queries alongside it.
2. In a test with SQL and transaction logging on, call `orders.findById` from a non-transactional test method and then from a `@Transactional` one. Compare the transaction log lines.
3. Write an aggregate that registers `CustomerRegistered` and a listener that prints it. Show that removing the `save` call stops the event, and that switching to `@TransactionalEventListener` stops the print when the test method throws.
4. Add `@PreUpdate` that sets `updatedAt`, then run an `@Modifying` bulk update and check whether `updatedAt` changed. Explain the result.

```quiz
Q: With the default lookup strategy, a repository method `findLatest()` has no `@Query`, but the entity `Order` has `@NamedQuery(name = "Order.findLatest", ...)`. What runs?
- [ ] Spring Data derives a query from the name `findLatest`
- [x] The named query `Order.findLatest`
- [ ] Startup fails because the method has no `By` clause
> `CREATE_IF_NOT_FOUND` checks declared queries first: `@Query`, then a named query called `<Entity>.<method>`. Derivation is only the fallback; it would fail here, but it is never tried because the named query exists.
```

```quiz
Q: A service method without `@Transactional` calls `orderRepository.expireOlderThan(cutoff)`, a `@Modifying @Query` update. What happens?
- [ ] It runs in a read-only transaction and silently updates nothing
- [ ] It runs in its own read-write transaction like `save`
- [x] It fails because no transaction is active
> Declared query methods get no transaction configuration from `SimpleJpaRepository`, and JPA refuses to execute an update/delete query without a transaction, throwing `TransactionRequiredException`. `save` works only because it is a `SimpleJpaRepository` method annotated `@Transactional`.
```

```quiz
Q: Inside a `@Transactional` method you call `order.markPaid()` (which calls `registerEvent`) but never call `save`. What happens at commit?
- [x] The order row is updated, but no domain event is published
- [ ] The row is updated and the event is published at flush time
- [ ] Neither happens, because unsaved changes are discarded
> Dirty checking updates the managed entity at flush, so the row changes. Domain events are published by an interceptor on repository methods such as `save`; flushing does not trigger it, so the event stays in the transient list and is lost.
```

## Quick revision {#quick-revision}

- Repositories are JDK dynamic proxies built at startup by `JpaRepositoryFactory`; target is `SimpleJpaRepository`.
- Routing: query methods → prepared `RepositoryQuery`; fragment methods → your `Impl`; the rest → `SimpleJpaRepository`. Fragments win over the base class.
- Lookup strategy default `CREATE_IF_NOT_FOUND`: `@Query` → named query `Entity.method` → derived. Others: `CREATE`, `USE_DECLARED_QUERY`.
- JPQL and derived queries validated at startup; native queries are not.
- Fragment = interface + class named `<Interface>Impl`; custom base class via `repositoryBaseClass` with a `(JpaEntityInformation, EntityManager)` constructor; mark base interface `@NoRepositoryBean`.
- Domain events: `@DomainEvents` / `@AfterDomainEventPublication` or `AbstractAggregateRoot.registerEvent`; published synchronously on `save*`/`delete*` methods that receive the aggregate; not on dirty checking or `deleteById`.
- `@TransactionalEventListener` runs after commit and not on rollback; events are not durable (use an outbox).
- `SimpleJpaRepository`: class-level `@Transactional(readOnly = true)`, writes `@Transactional`. Declared query methods: no transaction; `@Modifying` needs one.
- Repository methods join an existing transaction (`REQUIRED`); service methods should own boundaries.
- JPA callbacks: `@PrePersist`, `@PostPersist`, `@PreUpdate`, `@PostUpdate`, `@PreRemove`, `@PostRemove`, `@PostLoad`; listeners via `@EntityListeners` run before entity methods.
- Callbacks must not query or use the `EntityManager`; bulk JPQL skips them. Spring Data `EntityCallback` is for JDBC/Mongo/R2DBC, not JPA.

## Key takeaways {#key-takeaways}

- A Spring Data repository is a proxy whose routing for every method is decided once at startup, which is why naming mistakes fail fast.
- Where a query comes from follows a fixed precedence: `@Query`, then a named query, then the method name.
- Custom code joins a repository as a fragment named with the `Impl` postfix, and fragments override base methods.
- Domain events are published by repository `save`/`delete` calls, synchronously; pair them with `@TransactionalEventListener` and, for reliability, an outbox.
- CRUD methods carry their own transactions, declared query methods do not, and real transaction boundaries belong on services.
- JPA lifecycle callbacks are for small, entity-local changes and are skipped by bulk queries.
