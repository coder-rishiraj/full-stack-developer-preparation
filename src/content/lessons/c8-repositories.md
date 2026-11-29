---
summary: A Spring Data JPA repository is an interface you declare and Spring implements for you. You will learn what the built-in repository interfaces give you, the three ways to write a query (method names, @Query, Specifications), how parameters are bound, how Query by Example and projections work, and how Page, Slice and Sort turn a query into a paged API.
difficulty: intermediate
minutes: 85
objectives:
  - Choose between CrudRepository, ListCrudRepository and JpaRepository and explain what each adds
  - Write derived query methods and predict the JPQL Spring Data generates from a method name
  - Write @Query methods in JPQL and native SQL, including @Modifying updates, and bind named and positional parameters safely
  - Build dynamic filters with Specifications and Query by Example and explain when each fits
  - Return interface, DTO and record projections instead of full entities for read endpoints
  - Design paged endpoints with Pageable, Page, Slice and Sort and explain the count query they cost
---

## Introduction

Almost every service in a Spring Boot application needs the same handful of database operations: save this order, load that customer by id, list the open orders for a user, delete a draft. Written by hand with an `EntityManager`, each of those is several lines of near-identical code — create a query string, bind parameters, call `getResultList()`, handle the empty case. Multiply by every entity and every lookup and the persistence layer becomes a large pile of boilerplate that is easy to get subtly wrong.

**Spring Data JPA** removes that pile. You declare an interface, say what entity and id type it manages, and add method signatures. At startup Spring creates an object that implements the interface — a **repository** — and your service injects it like any other bean:

```java title="OrderRepository.java"
public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByCustomerIdAndStatus(Long customerId, OrderStatus status);
}
```

There is no implementation class. `save`, `findById`, `findAll`, `deleteById` and friends come from `JpaRepository`; `findByCustomerIdAndStatus` is implemented by *parsing its name*. When a method name is not enough, you attach a query with `@Query`; when the filter is built at run time from optional inputs, you use Specifications or Query by Example; when you do not need the whole entity, you return a projection; and when the result is large, you ask for one page at a time.

This lesson covers each of those tools in that order. It is the everyday surface of JPA in Spring: most of the SQL a typical Spring Boot service sends to its database is generated from a repository method.

## Before you start

- **Entities and the persistence context** — what an `@Entity` is and that loaded entities are tracked by an `EntityManager`. See [[c8-entities]] and [[c8-persistence-context]].
- **JPQL basics** — that JPQL queries name entities and fields (`SELECT o FROM Order o WHERE o.status = ...`), not tables and columns. See [[c8-jpql-vs-hql]].
- **Relationships and lazy loading** — `@ManyToOne`, `@OneToMany`, and why a lazy association can trigger extra queries. See [[c8-relationships]] and [[c8-lazy-loading]].
- **Spring beans and proxies** — that Spring can hand you an object that implements an interface at run time. See [[c5-aop]].

The examples use Spring Boot 3.x, which brings Spring Data JPA 3.x, Jakarta Persistence 3.1 and Hibernate 6. The repository code needs a database to run, so it is shown with the SQL Hibernate logs for it; that SQL is representative of Hibernate 6 on PostgreSQL 16 and was not run for this page. The plain-Java model of paging near the end is a complete program whose output is real.

All examples share this small model:

```java title="Order.java and Customer.java"
@Entity
@Table(name = "orders")
public class Order {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    private Customer customer;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    private BigDecimal total;
    private Instant createdAt;

    @OneToMany(mappedBy = "order")
    private List<OrderLine> lines = new ArrayList<>();
    // getters and setters omitted
}

@Entity
public class Customer {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private String email;
    private String city;
    // getters and setters omitted
}
```

## The intuition

Think of a repository as a librarian who understands a fixed request language. You hand over a slip: "find by customer id and status". The librarian knows that language well enough to turn the slip into a precise catalogue search without you writing the search yourself. For requests the language cannot express, you write the search out in full and hand that over instead (`@Query`). For requests whose shape changes from visitor to visitor — "any of these filters, whichever were filled in" — you bring a form (a Specification or an example object) and the librarian builds the search from what is on it.

The librarian also decides how much to bring back. You can ask for the full books (entities), a photocopy of just the title page (a projection), or the first twenty results plus a note saying how many there are in total (a page).

The analogy stops in one place: the librarian checks every slip *when the library opens*, not when you hand it over. A misspelt property in a method name fails application startup, not the first request.

```mermaid title="Where repository queries come from"
flowchart TB
  S["Service calls repository method"] --> P["Spring Data proxy"]
  P --> C{"How was the method defined?"}
  C -->|"inherited CRUD"| SJ["SimpleJpaRepository code"]
  C -->|"method name"| D["Derived JPQL from name"]
  C -->|"@Query"| Q["Your JPQL or SQL"]
  C -->|"Specification / Example"| CR["Criteria query built at run time"]
  SJ --> EM["EntityManager"]
  D --> EM
  Q --> EM
  CR --> EM
  EM --> DB[("Database")]
```

## CrudRepository vs JpaRepository {#c8-jparepository-crudrepository}

Spring Data defines a small hierarchy of interfaces. Your repository extends one of them, and that choice decides which ready-made methods you get. The methods are implemented once, generically, in a class called `SimpleJpaRepository`; Spring creates a proxy that forwards each inherited call to an instance of it, configured for your entity.

At the top is the marker interface `Repository<T, ID>`, which has no methods at all. Extending it only tells Spring "build me a repository for entity `T` with id type `ID`"; you then declare exactly the methods you want. This is the right choice when you want a deliberately narrow API — for example a repository for an append-only audit table that should have no `delete`.

`CrudRepository<T, ID>` adds the basic create-read-update-delete operations: `save`, `saveAll`, `findById`, `existsById`, `findAll`, `findAllById`, `count`, `deleteById`, `delete`, `deleteAll`. Its collection methods return `Iterable<T>`, which is awkward in practice because you usually want a `List`. Spring Data 3.0 therefore added `ListCrudRepository<T, ID>`, the same operations returning `List<T>`.

Paging and sorting come from a separate pair: `PagingAndSortingRepository<T, ID>` (with `findAll(Sort)` and `findAll(Pageable)`) and its `List` variant `ListPagingAndSortingRepository`. A change worth knowing if you read older code: before Spring Data 3.0, `PagingAndSortingRepository` extended `CrudRepository`; since 3.0 it does not, so a repository that extends only it has no `save`.

`JpaRepository<T, ID>` is the JPA-specific interface most applications use. It extends `ListCrudRepository`, `ListPagingAndSortingRepository` and `QueryByExampleExecutor`, and adds operations that only make sense with JPA:

| Method | What it does |
|---|---|
| `flush()` | Sends pending changes in the persistence context to the database now |
| `saveAndFlush(entity)`, `saveAllAndFlush(...)` | `save` followed by an immediate flush |
| `deleteAllInBatch(...)`, `deleteAllByIdInBatch(...)` | One bulk `DELETE` statement instead of loading and removing each entity |
| `getReferenceById(id)` | Returns a lazy proxy without querying; the row is loaded on first field access |
| `findAll(Example)`, `findAll(Sort)` | Query by Example and sorted reads, returning `List` |

`getReferenceById` replaced the older `getOne` and `getById`, both deprecated. It is useful when you only need an entity to set a foreign key — `order.setCustomer(customers.getReferenceById(7L))` produces no `SELECT` for the customer. If the row does not exist you find out only when the proxy is first used, with an `EntityNotFoundException`.

```mermaid title="Repository interfaces in Spring Data 3.x"
classDiagram
  Repository <|-- CrudRepository
  CrudRepository <|-- ListCrudRepository
  Repository <|-- PagingAndSortingRepository
  PagingAndSortingRepository <|-- ListPagingAndSortingRepository
  ListCrudRepository <|-- JpaRepository
  ListPagingAndSortingRepository <|-- JpaRepository
  QueryByExampleExecutor <|-- JpaRepository
```

### What save() actually does

`save` is the most misunderstood inherited method. `SimpleJpaRepository.save` asks whether the entity is **new**. By default an entity is new if its id is `null` (for primitive ids, `0`), or — if it has a `@Version` attribute of a wrapper type — if the version is `null`. New entities are passed to `em.persist()`; anything else goes to `em.merge()`, which loads the row and copies your object's state onto the managed instance (see [[c8-persist-merge-remove]]). So `save` is not always an `INSERT`, and with an assigned id (a UUID you set yourself) every `save` of a fresh object runs a `SELECT` first, because merge must check whether the row exists. Implementing `Persistable<ID>` lets you supply your own `isNew()` to avoid that.

`save` also returns an object, and the rule is to use it. After a merge, the returned instance is the managed one; the argument you passed stays detached. And inside a transaction you do not need `save` at all for an entity you loaded — dirty checking writes the change at flush (see [[c8-save-vs-managed-change]]).

### Transactions are built in, but at the wrong level for business logic

`SimpleJpaRepository` is annotated `@Transactional(readOnly = true)` at class level, and its writing methods (`save`, `delete...`, `flush`) override that with plain `@Transactional`. So calling `repository.save(x)` from code with no transaction still works: the repository opens a transaction just for that call. That is convenient for a demo and dangerous for a business operation, because two repository calls in a row then run in two separate transactions — the first can commit while the second fails. Put `@Transactional` on the service method so the whole operation is one unit; the repository's own annotation then joins it. [[c8-transactions]] covers this in depth, and [[c8-repository-transactions]] covers the repository defaults.

## Derived Query Methods {#c8-derived-query-methods}

A **derived query method** is a repository method whose query Spring Data writes for you by parsing the method's name. You write `List<Order> findByStatus(OrderStatus status)`; at startup Spring splits the name into a *subject* (`find...By`) and a *predicate* (`Status`), checks that `status` is a real property of `Order`, and creates the JPQL `select o from Order o where o.status = ?1`.

The name has a fixed grammar. It starts with a **subject keyword** that says what kind of query this is, optionally followed by modifiers, then `By`, then one or more property conditions joined by `And` or `Or`, optionally followed by `OrderBy...`:

| Part | Examples | Meaning |
|---|---|---|
| Subject | `find`, `read`, `get`, `query`, `stream`, `search` | Select entities (all synonyms) |
| | `count`, `exists`, `delete`, `remove` | Count, existence check, delete |
| Modifiers | `Distinct`, `First`, `Top10`, `First3` | `select distinct`, limit the result |
| Condition | `Status`, `CustomerCity`, `CreatedAtAfter` | Property path plus optional operator |
| Joiner | `And`, `Or` | Combine conditions |
| Ordering | `OrderByCreatedAtDesc` | Static sort |

Each condition is a property path followed by an optional operator keyword. With no keyword the operator is equality. The common keywords are `IsNull`, `IsNotNull`, `LessThan`, `LessThanEqual`, `GreaterThan`, `Between`, `Before`, `After`, `Like`, `NotLike`, `StartingWith`, `EndingWith`, `Containing`, `In`, `NotIn`, `True`, `False`, `Not` and `IgnoreCase`. Parameters are consumed left to right, one per condition (two for `Between`, none for `IsNull` or `True`).

```java title="OrderRepository.java — derived queries"
public interface OrderRepository extends JpaRepository<Order, Long> {

    List<Order> findByStatusAndCreatedAtAfter(OrderStatus status, Instant since);

    // Property path through a relationship: customer.city
    List<Order> findByCustomerCityIgnoreCase(String city);

    Optional<Order> findFirstByCustomerIdOrderByCreatedAtDesc(Long customerId);

    long countByStatus(OrderStatus status);

    boolean existsByCustomerIdAndStatus(Long customerId, OrderStatus status);

    List<Order> findByStatusIn(Collection<OrderStatus> statuses);
}
```

For `findByCustomerCityIgnoreCase("Leeds")`, Spring resolves `CustomerCity` as the path `customer.city` and Hibernate joins the customer table:

```sql
select o1_0.id, o1_0.created_at, o1_0.customer_id, o1_0.status, o1_0.total
from orders o1_0
join customer c1_0 on c1_0.id = o1_0.customer_id
where upper(c1_0.city) = upper(?)
```

Property paths are resolved greedily: Spring first looks for a property called `customerCity` on `Order`, and only when that fails does it split into `customer` + `city`. If an entity really had both a `customerCity` field and a `customer` relationship, you can force the split with an underscore: `findByCustomer_City`.

### Return types

The return type is part of the contract. A method returning `Optional<Order>` or `Order` expects at most one row; if the query finds two, Spring throws `IncorrectResultSizeDataAccessException` — that is a bug signal, not something to catch. `Order` returns `null` for no row; prefer `Optional`. `List<Order>` returns an empty list for no rows. `Stream<Order>` streams results from an open cursor, which must be consumed inside a transaction and closed (use try-with-resources). `count...` returns `long`, `exists...` returns `boolean` and is implemented with a limit of one row, so it is cheaper than `count... > 0`.

### Derived deletes

`deleteByStatus(OrderStatus.CANCELLED)` looks like a bulk delete, but it is not: Spring loads every matching entity and calls `em.remove()` on each one, so lifecycle callbacks and cascades run, at the cost of one `SELECT` plus one `DELETE` per row. It needs a transaction. For large deletes use an explicit `@Modifying @Query("delete from Order o where ...")` instead, accepting that it skips callbacks and cascades.

### When to stop

Derived queries are excellent for one to three conditions. Past that the name becomes the query, unreadably: `findByCustomerCityAndStatusInAndCreatedAtBetweenOrderByTotalDesc` is correct but nobody wants to review it. They also cannot express joins with conditions on the join, `group by`, subqueries or fetch joins. When a name grows past what you would say aloud, write a `@Query`.

> [!TIP] Startup validation is a feature
> Because derived queries are built at startup, a typo such as `findByStauts` fails the application context with `No property 'stauts' found for type 'Order'`. A `@DataJpaTest` slice ([[c8-datajpatest]]) catches these in seconds.

## @Query with JPQL and Native SQL {#c8-query-annotation}

`@Query` attaches a query you write yourself to a repository method. Spring Data still handles parameter binding, result conversion, paging and projections; you supply the query text. It is the tool for anything a method name cannot express cleanly.

By default the string is **JPQL** — the query language of Jakarta Persistence, written against entity names and field names, and translated by Hibernate into SQL for whichever database you use:

```java title="OrderRepository.java — JPQL"
@Query("""
    select o from Order o
    join fetch o.customer
    where o.status = :status and o.total >= :minTotal
    order by o.createdAt desc
    """)
List<Order> findLargeOrders(@Param("status") OrderStatus status,
                            @Param("minTotal") BigDecimal minTotal);
```

Because JPQL names `Order` and `o.customer`, Hibernate can check it against the mapping, and Spring Data JPA does so when the repository is created: a misspelt field fails startup, as with derived queries. The `join fetch` loads each order's customer in the same `SELECT` — this is the usual way to give one use case a specific fetch plan without making the association eager (see [[c8-fetch-joins]]).

With `nativeQuery = true` the string is sent to the database as SQL, written against tables and columns:

```java title="OrderRepository.java — native SQL"
@Query(value = """
    select * from orders
    where status = :status
      and created_at > now() - make_interval(days => :days)
    """, nativeQuery = true)
List<Order> findRecentNative(@Param("status") String status, @Param("days") int days);
```

Native queries are how you reach database features JPQL does not have: PostgreSQL's `jsonb` operators, window functions in older Hibernate versions, `DISTINCT ON`, recursive CTEs, full-text search. The cost is that Hibernate no longer understands the query: it is not validated at startup, it ties you to one database, and the result is only mapped to an entity if the selected columns match the entity's columns. Hibernate also cannot tell which tables a native query reads, so before running it in `AUTO` flush mode it flushes all pending changes. [[c8-when-to-use-native-sql]] discusses the trade-off.

### @Modifying: updates and deletes

A `@Query` that changes data must also carry `@Modifying`, otherwise Spring treats it as a select and fails:

```java title="OrderRepository.java — bulk update"
@Modifying(clearAutomatically = true, flushAutomatically = true)
@Query("update Order o set o.status = :to where o.status = :from and o.createdAt < :before")
int bulkUpdateStatus(@Param("from") OrderStatus from, @Param("to") OrderStatus to,
                     @Param("before") Instant before);
```

The method returns the number of rows changed. Three properties of bulk statements catch people out, and each follows from the fact that the statement runs in the database *without going through the persistence context*:

- **It needs a transaction.** Unlike `save`, a custom `@Modifying` method gets no write transaction from `SimpleJpaRepository`; without one you get `TransactionRequiredException`. Call it from a `@Transactional` service method.
- **Managed entities go stale.** If the persistence context already holds an order that the update changed, that Java object still shows the old status. `clearAutomatically = true` clears the context after the update so later reads reload. Both flags default to `false`.
- **Unflushed changes can be lost or overwritten.** `flushAutomatically = true` flushes pending entity changes before the update, so the bulk statement sees them.

Bulk updates also skip `@Version` increments, entity callbacks and cascades. [[c8-bulk-update-bypass]] goes through those consequences.

### Named queries and query lookup

A query can also live on the entity as `@NamedQuery(name = "Order.findLargeOrders", query = "...")`; a repository method called `findLargeOrders` picks it up by naming convention. Spring decides between a declared query and a derived one using a lookup strategy whose default is "use a declared query if there is one, otherwise derive from the name" ([[c8-query-lookup-strategy]]). In modern code, `@Query` on the repository method is clearer because the query sits next to its signature.

## Named and Positional Query Parameters {#c8-query-parameters}

A **query parameter** is a placeholder in the query text whose value is supplied separately when the query runs. Spring Data binds your method arguments to these placeholders, and Hibernate sends them to the database as JDBC bind values. This is not string concatenation: the value never becomes part of the SQL text, which is why parameters are the defence against SQL injection, and why the database can reuse one prepared statement plan for many values.

JPQL and native queries support two placeholder styles.

**Positional parameters** are written `?1`, `?2`, … and bound by argument position, starting at 1:

```java
@Query("select o from Order o where o.status = ?1 and o.total > ?2")
List<Order> findByStatusAbove(OrderStatus status, BigDecimal min);
```

**Named parameters** are written `:name` and bound by name:

```java
@Query("select o from Order o where o.status = :status and o.total > :min")
List<Order> findByStatusAbove(@Param("status") OrderStatus status,
                              @Param("min") BigDecimal min);
```

Named parameters are the better default. Reordering method arguments cannot silently swap two values of the same type, and a parameter used twice in the query is written twice with the same name instead of repeated positions. Do not mix the two styles in one query.

`@Param` tells Spring the name. It can be omitted only if the class was compiled with the `-parameters` flag, which keeps parameter names in the bytecode. The Spring Boot Maven and Gradle plugins set that flag, so omitting `@Param` usually works in a Boot project; since Spring Framework 6.1 there is no fallback that reads debug information, so outside such a build the names are simply unavailable and startup fails. Writing `@Param` costs little and removes the dependency on build settings.

### Collections, LIKE and SpEL

A collection argument binds to `in`:

```java
@Query("select o from Order o where o.status in :statuses")
List<Order> findByStatuses(@Param("statuses") Collection<OrderStatus> statuses);
```

Hibernate expands this into one placeholder per element. Passing an empty collection is database-dependent and best avoided by checking first.

Spring Data also accepts `like` with wildcards around a parameter, which plain JPA does not:

```java
@Query("select c from Customer c where lower(c.name) like lower(concat('%', :q, '%'))")
List<Customer> search(@Param("q") String q);
```

The `concat` form above is portable JPQL. Spring Data additionally understands the shorthand `like %:q%` in `@Query` and rewrites it, adding the wildcards to the bound value. Either way the user's text is still a bind value; but `%` and `_` typed by the user act as wildcards unless you escape them.

Finally, Spring Data supports **SpEL expressions** in `@Query`: `:#{#filter.status}` binds a property of an argument, and `#{#entityName}` inserts the entity name, which is useful in generic base repositories. Use SpEL only for binding values, never to build query text from user input.

> [!WARNING] Concatenation is the one way to get this wrong
> Building a query string with `"... where name = '" + name + "'"` and passing it to `em.createQuery` re-introduces SQL (or JPQL) injection. Every way this lesson shows to supply a value — derived methods, `@Param`, Specifications, examples — uses bind parameters.

## JpaSpecificationExecutor / Criteria API {#c8-specifications}

Search screens are the classic problem that neither derived methods nor `@Query` solve well. A user may filter orders by status, by customer city, by a minimum total, by a date range — any combination, each optional. With fixed queries you need one method per combination, or one query full of `(:status is null or o.status = :status)` clauses that the database plans poorly.

The JPA **Criteria API** builds a query as Java objects instead of a string, so you can add only the conditions that apply. It is verbose on its own; Spring Data wraps it in **Specifications**. A `Specification<T>` is a functional interface with one method that returns a single condition:

```java
Predicate toPredicate(Root<T> root, CriteriaQuery<?> query, CriteriaBuilder cb);
```

`root` is the entity being queried (like the alias `o` in JPQL), `cb` creates conditions, and the returned `Predicate` is one `where` clause fragment. You write small, named specifications and combine them with `and`, `or` and `not`:

```java title="OrderSpecs.java"
public final class OrderSpecs {
    private OrderSpecs() {}

    public static Specification<Order> hasStatus(OrderStatus status) {
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<Order> totalAtLeast(BigDecimal min) {
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("total"), min);
    }

    public static Specification<Order> customerCity(String city) {
        return (root, query, cb) -> {
            Join<Order, Customer> customer = root.join("customer");
            return cb.equal(cb.lower(customer.get("city")), city.toLowerCase());
        };
    }
}
```

The repository opts in by extending `JpaSpecificationExecutor<T>`, which adds `findAll(Specification)`, `findAll(Specification, Pageable)`, `findOne`, `count` and `exists` taking a specification:

```java title="OrderRepository.java and OrderSearchService.java"
public interface OrderRepository
        extends JpaRepository<Order, Long>, JpaSpecificationExecutor<Order> {}

@Service
public class OrderSearchService {
    private final OrderRepository orders;
    public OrderSearchService(OrderRepository orders) { this.orders = orders; }

    @Transactional(readOnly = true)
    public Page<Order> search(OrderFilter f, Pageable pageable) {
        List<Specification<Order>> parts = new ArrayList<>();
        if (f.status() != null) parts.add(OrderSpecs.hasStatus(f.status()));
        if (f.minTotal() != null) parts.add(OrderSpecs.totalAtLeast(f.minTotal()));
        if (f.city() != null) parts.add(OrderSpecs.customerCity(f.city()));
        return orders.findAll(Specification.allOf(parts), pageable);
    }
}
```

`Specification.allOf` combines the list with `and`; an empty list means "no restriction". For a filter with only `status = PAID` and `city = "leeds"` the generated SQL contains exactly those two conditions — no `is null or` clauses — and with a `Pageable` Spring also builds the matching count query.

`root.get("status")` uses strings, so a renamed field breaks at run time rather than compile time. The JPA **static metamodel** fixes that: an annotation processor (`hibernate-jpamodelgen`) generates a class `Order_` with typed attributes, and you write `root.get(Order_.status)` instead. Use it once a project has more than a handful of specifications. Querydsl is a popular third-party alternative with a fluent, type-safe API; it plugs into Spring Data through `QuerydslPredicateExecutor`.

Two caveats. A specification that joins a to-many association can return the same root more than once; call `query.distinct(true)` inside it if that matters. And because the `query` argument is also used for the count query, avoid adding fetch joins inside a specification you will page; the count query cannot contain a fetch. [[c8-jpa-specification]] goes deeper into the Criteria API itself.

The `Specification` API has evolved across Spring Data JPA 3.x releases (some static helpers were added or deprecated), so check the reference documentation for your exact version; the `toPredicate` contract and `and`/`or`/`not` combinators are stable.

## Query by Example {#c8-query-by-example}

**Query by Example (QBE)** builds a query from a sample object: you create an entity instance, fill in the fields you want to match, and ask the repository for everything that looks like it. Fields left `null` are ignored. It is the simplest way to implement a basic search form whose inputs map directly to entity fields.

`JpaRepository` already extends `QueryByExampleExecutor<T>`, so there is nothing to add to the repository:

```java title="CustomerSearch.java"
Customer probe = new Customer();
probe.setCity("Leeds");
probe.setName("ann");

ExampleMatcher matcher = ExampleMatcher.matching()
    .withIgnoreCase()
    .withMatcher("name", ExampleMatcher.GenericPropertyMatchers.startsWith())
    .withIgnorePaths("id");

List<Customer> result = customers.findAll(Example.of(probe, matcher));
```

```sql
select c1_0.id, c1_0.city, c1_0.email, c1_0.name
from customer c1_0
where lower(c1_0.city) = lower(?) and lower(c1_0.name) like lower(?) escape '\'
```

The **probe** is the sample entity. The **`ExampleMatcher`** says how to compare: exact or ignoring case, and for strings whether to match exactly, by prefix, suffix, substring or regex (regex is not supported by the JPA module). `withIgnorePaths` excludes fields; it matters for primitive fields, which can never be `null` and would otherwise always be matched (an `int quantity` of `0` would add `quantity = 0`). `matchingAny()` combines the conditions with `or` instead of `and`.

QBE is deliberately limited. It supports equality and string matching on simple properties and on single-valued associations, combined all with `and` or all with `or`. It cannot express ranges (`total > 100`), `in` lists, nested `or` groups or conditions on collections. When a search needs any of those, use Specifications. QBE's strengths are that the probe has the entity's own types, so it refactors with the code, and that it needs no query code at all.

| | Query by Example | Specifications |
|---|---|---|
| Input | A partly filled entity | Composable predicate objects |
| Operators | Equality, string matching | Anything the Criteria API supports |
| Ranges, `in`, nested `or` | No | Yes |
| Code needed | Almost none | A specification per condition |
| Best for | Simple forms over one entity | Real search screens |

## Interface, DTO and Record Projections {#c8-projections}

A **projection** is a repository result that contains only some of an entity's data, in a shape you choose, instead of the full managed entity. List pages and API responses rarely need every column of every row, and loading entities you will never change has three costs: the columns themselves, the persistence context tracking a snapshot of each entity for dirty checking, and the risk of lazy associations firing more queries while the result is serialized. Projections avoid all three.

Spring Data supports three kinds.

### Interface projections

You declare an interface with getters named after entity properties and use it as the return type:

```java title="OrderSummary.java and repository method"
public interface OrderSummary {
    Long getId();
    OrderStatus getStatus();
    BigDecimal getTotal();
    CustomerName getCustomer();   // nested projection

    interface CustomerName { String getName(); }
}

List<OrderSummary> findByStatus(OrderStatus status);
```

Spring creates a proxy implementing the interface for each row. An interface whose getters all map directly to properties is a **closed projection**, and for a derived query Spring Data selects only those columns rather than whole entities. A getter annotated with `@Value("#{target.customer.name + ' (' + target.status + ')'}")` makes it an **open projection**: the SpEL expression may use anything on the entity, so Spring must load the full entity and the optimisation is lost. Prefer closed projections, and compute derived values in Java with a `default` method on the interface, which keeps the projection closed.

Interface projections also work with `@Query`, including native queries, as long as each selected column has an alias matching a getter: `select o.id as id, o.total as total from orders o ...`.

### Class and record projections (DTOs)

A **DTO projection** uses a plain class or a Java `record` whose constructor parameters match the selected values:

```java title="OrderRow.java"
public record OrderRow(Long id, OrderStatus status, BigDecimal total) {}

List<OrderRow> findByCustomerId(Long customerId);  // derived: constructor parameter names used
```

For derived queries Spring Data matches record components (or the constructor parameters of a class) to entity properties by name. With `@Query` JPQL you state the constructor explicitly using the fully qualified class name:

```java
@Query("""
    select new com.shop.orders.OrderRow(o.id, o.status, o.total)
    from Order o where o.customer.id = :customerId
    """)
List<OrderRow> findRows(@Param("customerId") Long customerId);
```

Records are the natural choice in Java 21: they are immutable, have value-based `equals`, and serialize directly to JSON. A DTO is not an entity: it is not tracked, cannot lazily load anything, and changing it changes nothing in the database. That is exactly the point for read paths.

### Dynamic projections

A method can take the projection type as a parameter, so one query serves several shapes:

```java
<T> List<T> findByStatus(OrderStatus status, Class<T> type);

orders.findByStatus(OrderStatus.PAID, OrderSummary.class);
orders.findByStatus(OrderStatus.PAID, OrderRow.class);
```

| Kind | Columns selected | Nested data | Notes |
|---|---|---|---|
| Closed interface | Only the getters | Nested interfaces | Proxy per row; works with native queries via aliases |
| Open interface (`@Value`) | Whole entity | Anything | Convenient, loses the optimisation |
| Class / record DTO | Constructor arguments | Flat only | Immutable; needs `select new` in JPQL `@Query` |

> [!NOTE] Projections are read-only by design
> If the use case modifies data, load the entity. If it only displays data, a projection is almost always the better return type. [[c8-dto-boundaries]] discusses where DTOs belong in a layered application.

## Page, Slice, Pageable and Sort {#c8-pagination-sorting}

**Pagination** means returning a large result one fixed-size chunk at a time: the first 20 orders, then the next 20. Without it, an endpoint that lists orders gets slower and uses more memory as the table grows, until one request loads a million rows. Spring Data models a page request with four types.

**`Sort`** describes ordering: `Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id"))`. Properties are entity property names, validated against the entity, so a client cannot inject arbitrary SQL through a sort parameter. (If you really need an expression, `JpaSort.unsafe("length(name)")` exists and the name tells you the risk.)

**`Pageable`** describes which page you want: a zero-based page number, a page size and an optional `Sort`. `PageRequest.of(2, 20, Sort.by("createdAt").descending())` asks for rows 41–60. In a Spring MVC controller, a `Pageable` parameter is filled from the request parameters `?page=2&size=20&sort=createdAt,desc`.

**`Page<T>`** is a result that knows the total: its content, plus `getTotalElements()`, `getTotalPages()`, `hasNext()` and `getNumber()`. Knowing the total requires a second query, a `select count(*)` with the same conditions.

**`Slice<T>`** is a result that only knows whether there is a next page. Spring asks the database for one row more than the page size; if that extra row comes back, `hasNext()` is true, and the row is dropped. One query, no count.

```java title="OrderRepository.java — paging"
Page<Order> findByStatus(OrderStatus status, Pageable pageable);

Slice<Order> findByCustomerId(Long customerId, Pageable pageable);

@Query(value = "select o from Order o join o.customer c where c.city = :city",
       countQuery = "select count(o) from Order o join o.customer c where c.city = :city")
Page<Order> findByCity(@Param("city") String city, Pageable pageable);
```

For `findByStatus(PAID, PageRequest.of(0, 20, Sort.by("createdAt").descending()))` Hibernate sends two statements:

```sql
select o1_0.id, ... from orders o1_0
where o1_0.status = ? order by o1_0.created_at desc offset ? rows fetch first ? rows only

select count(o1_0.id) from orders o1_0 where o1_0.status = ?
```

Spring Data derives the count query for derived methods and simple `@Query` strings. For a complex `@Query`, supply `countQuery` yourself — a derived count of a query with fetch joins or `group by` can be wrong or invalid. Spring also skips the count when it can deduce the total: on the first page, if fewer rows than the page size came back, the total is just that number; on a later page, if a partial non-empty page came back, the total is the offset plus its size.

### A runnable model of the two strategies

This plain-Java program reproduces the bookkeeping for 23 rows with a page size of 10, counting the queries each strategy would send. The `skip`/`limit` calls stand in for `OFFSET`/`LIMIT`.

```java title="PageMath.java"
import java.util.*;
import java.util.stream.*;

public class PageMath {
    record Page<T>(List<T> content, int number, int size, long totalElements) {
        int totalPages() { return (int) Math.ceil((double) totalElements / size); }
        boolean hasNext() { return number + 1 < totalPages(); }
    }
    record Slice<T>(List<T> content, int number, boolean hasNext) {}

    static final List<Integer> ROWS = IntStream.rangeClosed(1, 23).boxed().toList();
    static int queries = 0;

    static Page<Integer> page(int number, int size) {
        queries++; // SELECT ... LIMIT size OFFSET number*size
        List<Integer> content = ROWS.stream().skip((long) number * size).limit(size).toList();
        // Like Spring Data's PageableExecutionUtils: skip count(*) when the total
        // can be worked out from a partial page
        if (content.size() < size && (number == 0 || !content.isEmpty())) {
            return new Page<>(content, number, size, (long) number * size + content.size());
        }
        queries++; // SELECT count(*)
        return new Page<>(content, number, size, ROWS.size());
    }

    static Slice<Integer> slice(int number, int size) {
        queries++; // SELECT ... LIMIT size+1 OFFSET number*size
        List<Integer> fetched = ROWS.stream().skip((long) number * size).limit(size + 1).toList();
        boolean hasNext = fetched.size() > size;
        return new Slice<>(hasNext ? fetched.subList(0, size) : fetched, number, hasNext);
    }

    public static void main(String[] args) {
        for (int n : new int[] {0, 2}) {
            queries = 0;
            Page<Integer> p = page(n, 10);
            System.out.println("page " + n + ": " + p.content() + " total=" + p.totalElements()
                + " totalPages=" + p.totalPages() + " hasNext=" + p.hasNext()
                + " queries=" + queries);
        }
        queries = 0;
        Slice<Integer> s = slice(1, 10);
        System.out.println("slice 1: " + s.content() + " hasNext=" + s.hasNext()
            + " queries=" + queries);
    }
}
```

```output
page 0: [1, 2, 3, 4, 5, 6, 7, 8, 9, 10] total=23 totalPages=3 hasNext=true queries=2
page 2: [21, 22, 23] total=23 totalPages=3 hasNext=false queries=1
slice 1: [11, 12, 13, 14, 15, 16, 17, 18, 19, 20] hasNext=true queries=1
```

Reading the output: the full first page cannot tell how many rows exist, so it needs the count query. The last page is partial, so the total (20 + 3 = 23) is known without counting. The slice fetches 11 rows, sees the eleventh, reports `hasNext=true` and returns only 10 — always one query.

### Choosing between Page and Slice

Use `Page` when the user interface really shows "page 3 of 47" or a total count. Use `Slice` for "load more" buttons and infinite scroll, where the total is never shown. On a large table with a selective filter, the count can cost as much as the page query itself, so dropping it halves the database work.

### Deep pages and keyset pagination

Both use `OFFSET`, and the database must still read and discard every skipped row: page 5,000 of 20 rows reads 100,000 rows to return 20. Rows inserted between requests also shift offsets, so a user can see a row twice or miss one. **Keyset pagination** ("seek" pagination) avoids both by remembering the last row's sort key and asking for rows after it: `where (created_at, id) < (:lastCreatedAt, :lastId) order by created_at desc, id desc limit 20`. This uses an index on `(created_at, id)` and costs the same on every page. Spring Data 3.1 added `ScrollPosition` and `Window<T>` (for example `Window<Order> findFirst20ByStatusOrderByCreatedAtDescIdDesc(OrderStatus s, ScrollPosition pos)`) to support keyset scrolling directly; with any version you can write the keyset `@Query` yourself. Always include a unique column (the id) as the last sort key, or rows with equal timestamps can be skipped or repeated.

### Paging with fetch joins

Paging a query that fetch-joins a *collection* (`join fetch o.lines`) cannot be done in SQL, because a limit of 20 would cut through the joined rows of one order. Hibernate 6 then logs warning `HHH90003004` and applies the limit in memory after loading every matching row — correct results, terrible performance. The fix is to page the ids (or the roots without the collection) first and then fetch the collections for those ids in a second query, or to use batch fetching ([[c8-batch-fetch-size]]). Setting `hibernate.query.fail_on_pagination_over_collection_fetch=true` turns the warning into an exception so it cannot slip into production. Fetch-joining a `@ManyToOne` is fine, since it adds no rows.

## How it works internally

At startup, `@EnableJpaRepositories` (applied automatically by Spring Boot) scans for interfaces that extend `Repository`. For each one, a `JpaRepositoryFactory` creates a JDK dynamic proxy implementing the interface. The proxy's target is a `SimpleJpaRepository` configured with the entity's metadata (`JpaEntityInformation`: id type, how to read the id, how to decide `isNew`). [[c8-repository-proxies]] and [[c8-spring-data-internals]] go into detail.

For each declared method that `SimpleJpaRepository` does not implement, the factory creates a `RepositoryQuery` once, at startup:

1. If the method has `@Query`, it becomes a string-based query (JPQL or native), parsed and validated now.
2. Otherwise, if a named query called `Entity.methodName` exists, that is used.
3. Otherwise the name is parsed into a `PartTree` — subject, predicate parts, sort — and a `PartTreeJpaQuery` turns it into a Criteria query.

On each call, the proxy looks up the prepared query for that method, binds the arguments as parameters, applies any `Pageable` or `Sort`, picks a result conversion (entity, projection proxy, DTO constructor, `Optional`, `Page`), and executes it through the shared `EntityManager`. The shared `EntityManager` is itself a proxy that routes to the persistence context bound to the current transaction — so the entities a repository returns are managed by the same context your service method is using.

Custom methods that need hand-written code — a query built with `EntityManager` directly, a JDBC batch — go in a fragment interface with an `Impl` class that Spring mixes into the proxy ([[c8-custom-repository-impl]]).

## In real systems

A typical production service settles into a pattern. CRUD and simple lookups use inherited methods and short derived queries. Each screen or API endpoint that needs related data has a dedicated `@Query` with a `join fetch` or an `@EntityGraph` ([[c8-entity-graph]]), named after the use case (`findWithLinesById`), so fetch plans are explicit and the N+1 problem ([[c8-nplus1]]) stays out. List endpoints return record projections and `Slice` or keyset windows; admin screens that need totals use `Page` with a hand-written `countQuery`. Search screens use Specifications with the static metamodel. Reporting queries that need window functions or `jsonb` are native queries returning interface projections.

Teams also watch the SQL. Turning on SQL logging in development ([[c8-debug-generated-sql]]) and asserting query counts in tests catches a derived query that joins more than expected, a missing count query, or an in-memory pagination warning before it reaches production. Repository methods are tested with `@DataJpaTest`, ideally against real PostgreSQL in Testcontainers ([[c8-testcontainers-postgres]]), because native queries and some JPQL functions behave differently on H2.

## Trade-offs and alternatives

Repositories remove nearly all boilerplate for routine access and make queries declarative and validated at startup. The costs are indirection — the SQL is generated, so you must look at logs to know what runs — and a temptation to push complex logic into ever-longer method names or to return entities straight to the web layer.

| Need | Good fit |
|---|---|
| CRUD and 1–3 condition lookups | Inherited methods, derived queries |
| A fixed query with joins, fetches, aggregates | `@Query` JPQL |
| Database-specific SQL | `@Query(nativeQuery = true)`, or `JdbcClient` |
| Optional filters chosen at run time | Specifications (or Querydsl) |
| Simple equality-only search form | Query by Example |
| Read-only list views | Projections plus `Slice` or keyset |
| Heavy reporting, SQL-first teams | jOOQ or `JdbcClient` alongside JPA |
| Large batch writes | JDBC batching ([[c8-jdbc-batching]]) |

Spring Data JDBC is a lighter sibling with the same repository model but no persistence context, lazy loading or dirty checking; it suits teams who want explicit aggregate saves and predictable SQL.

## Common mistakes

- **Treating `save` as "insert".** It merges anything not new, which can cost an extra `SELECT` and returns a different instance than you passed. Use the return value, and inside a transaction rely on dirty checking for loaded entities.
- **Calling several repository methods without a service transaction.** Each call commits on its own, so a failure halfway leaves partial data. Put `@Transactional` on the service method.
- **`@Modifying` without a transaction, or without clearing.** The first fails with `TransactionRequiredException`; the second leaves stale entities in the persistence context. Call from a transactional service and set `clearAutomatically = true` when the context may hold affected rows.
- **Expecting `deleteBy...` to be one statement.** It loads and removes each entity. Use a `@Modifying` delete query for bulk deletes.
- **Returning `Optional` for a query that can match several rows.** You get `IncorrectResultSizeDataAccessException` the first time two rows match. Make the query unique or return a `List`.
- **`Page` with a fetch-joined collection.** Paging happens in memory. Page ids first, then fetch.
- **Open projections by accident.** One `@Value` getter makes Spring load the full entity. Use a `default` method instead.
- **Sorting by a non-unique column only.** Offset and keyset pages repeat or skip rows with equal values. Add the id as a tiebreaker.

## Interview perspective

**"What does Spring Data JPA give you over the EntityManager?"** A strong answer: an interface-only repository whose CRUD comes from `SimpleJpaRepository`, queries derived from method names or declared with `@Query`, parameter binding, projections and paging — all generated by a proxy at startup, with queries validated then. It still uses the `EntityManager` underneath, so persistence-context rules apply.

**"Is `save()` an insert?"** No — it calls `persist` for new entities (id null, or version null) and `merge` otherwise. Mention the assigned-id `SELECT`, `Persistable`, and that managed entities do not need `save` at all.

**"What do you need for an `@Modifying` query?"** A transaction; awareness that it bypasses the persistence context, `@Version`, callbacks and cascades; `clearAutomatically`/`flushAutomatically` for stale state. A trap follow-up: an update with no `where` clause updates every row.

**"Page or Slice?"** Page costs a count query and gives totals; Slice fetches size + 1 and gives only `hasNext`. Follow-up: deep offsets are slow and unstable, so keyset pagination for large or live data.

**"How do you implement a search with optional filters?"** Specifications combined at run time (or Querydsl); QBE for simple equality forms; not a `(:p is null or ...)` mega-query.

## Practice

1. Write derived methods on `OrderRepository` for: orders of a customer created in a date range, newest first; whether a customer has any `PENDING` order; the three largest orders by total. Then write the JPQL each one generates.
2. Replace `findByCustomerCityAndStatusInAndCreatedAtBetweenOrderByTotalDesc` with a `@Query` using named parameters. Which version would you rather review?
3. Write a `@Modifying` query that cancels all `PENDING` orders older than 30 days. Write the service method that calls it, and explain what happens to an order already loaded in the same transaction with and without `clearAutomatically`.
4. Implement an order search with optional `status`, `minTotal` and `city` using Specifications, returning a `Slice<OrderRow>`. What changes if the UI later needs "page X of Y"?
5. An endpoint uses `Page<Order>` with `join fetch o.lines` and is slow on large customers. Explain why, then rewrite it as two queries.

```quiz
Q: A repository declares `Optional<Customer> findByCity(String city)`. Two customers live in Leeds. What happens on `findByCity("Leeds")`?
- [ ] It returns the first customer found
- [ ] It returns `Optional.empty()` because the result is ambiguous
- [x] It throws `IncorrectResultSizeDataAccessException`
- [ ] The application fails to start
> A single-valued return type tells Spring Data the query must match at most one row. Two rows is a contract violation and raises `IncorrectResultSizeDataAccessException` at run time. Startup cannot know how many rows will match, so it does not fail; and Spring never silently picks one, which would hide the bug. Use `findFirstByCity` or return a `List` if several rows are legitimate.
```

```quiz
Q: Why does a `Slice<Order>` result usually cost one query while a `Page<Order>` costs two?
- [ ] Slice caches the total count from the previous request
- [x] Slice fetches one extra row to learn whether a next page exists; Page needs a `count(*)` to know the total
- [ ] Page loads all rows and splits them in memory
- [ ] Slice disables sorting
> A `Page` reports total elements and total pages, which only a count query can provide (unless the page is partial and the total can be deduced). A `Slice` asks for `size + 1` rows; if the extra row arrives, `hasNext()` is true. Neither loads everything into memory, and both support `Sort`.
```

```quiz
Q: An interface projection has getters `getId()`, `getTotal()` and one getter annotated `@Value("#{target.customer.name}")`. What does this do to the query?
- [ ] Nothing; Spring still selects only the three values
- [x] It becomes an open projection, so Spring loads the full entity and evaluates the expression on it
- [ ] It fails at startup because projections cannot navigate associations
- [ ] It turns into a native query
> A `@Value` SpEL expression can reference any part of the entity, so Spring cannot know which columns to select and falls back to loading the entity. A closed projection could instead use a nested interface `getCustomer()` returning a projection with `getName()`, which keeps the query narrow.
```

## Quick revision {#quick-revision}

- `Repository` is a marker; `CrudRepository`/`ListCrudRepository` add CRUD; `JpaRepository` adds flush, batch deletes, `getReferenceById`, sorting, paging and QBE.
- Since Spring Data 3.0, `PagingAndSortingRepository` no longer extends `CrudRepository`.
- `save` = `persist` if new (id or wrapper version null), else `merge`; use the returned instance.
- `SimpleJpaRepository` is `@Transactional(readOnly = true)`, writes are `@Transactional`; put business transactions on the service.
- Derived queries: subject (`find`, `count`, `exists`, `delete`) + `By` + conditions with keywords + `OrderBy`; validated at startup.
- `deleteBy...` loads then removes each entity; bulk deletes need `@Modifying @Query`.
- `@Query` is JPQL by default; `nativeQuery = true` for SQL (not validated, database-specific).
- `@Modifying` needs a transaction, bypasses the persistence context, `@Version`, callbacks and cascades; `clearAutomatically`/`flushAutomatically` default to false.
- Parameters: `?1` positional, `:name` named with `@Param`; always bind, never concatenate.
- Specifications: composable `toPredicate` objects via `JpaSpecificationExecutor`; use the metamodel for type safety.
- QBE: probe + `ExampleMatcher`; equality and string matching only.
- Projections: closed interface (narrow select), open interface (full entity), class/record DTO (`select new` in JPQL).
- `Page` = content + count query; `Slice` = size + 1 rows; `Sort` validated against properties.
- Deep offsets are slow; use keyset (`Window`/`ScrollPosition` since 3.1, or a manual seek query) with a unique tiebreaker.
- Paging a collection fetch join happens in memory (`HHH90003004`).

## Key takeaways {#key-takeaways}

- A Spring Data repository is an interface; a proxy backed by `SimpleJpaRepository` implements it at startup, still using the `EntityManager` and its persistence context.
- Pick the simplest query tool that expresses the query: derived names for short lookups, `@Query` for fixed complex queries, Specifications for run-time filters, QBE for simple forms.
- Bulk `@Modifying` statements bypass the persistence context and its protections, so they need a transaction and care with stale state.
- Bind every value as a parameter; named parameters with `@Param` are the safest default.
- Return projections for reads and entities only when you intend to change them.
- `Page` costs a count query, `Slice` does not, and keyset pagination is the scalable option for deep or live lists.
