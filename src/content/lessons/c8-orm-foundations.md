---
summary: Understand the three layers behind "JPA" in a Spring Boot application — the Jakarta Persistence specification, Hibernate as the provider that implements it, and Spring Data JPA as the repository layer on top — and when an ORM is the wrong tool compared with JDBC, jOOQ or MyBatis.
difficulty: intermediate
minutes: 70
objectives:
  - Explain the difference between the Jakarta Persistence specification, Hibernate and Spring Data JPA, and which one owns a given class or behaviour
  - Trace what happens from a Spring Data repository call down to the SQL Hibernate sends through JDBC
  - Compare an ORM with plain JDBC, jOOQ and MyBatis and choose one for a given workload
  - Decide when to use the standard EntityManager and JPQL and when to unwrap a Hibernate Session or use HQL-only features
  - Diagnose and fix javax.persistence versus jakarta.persistence mismatches when upgrading to Spring Boot 3
---

## Introduction

A relational database stores data as rows in tables. A Java program works with objects that point at other objects. Every backend that uses both has to translate between the two: turn a `ResultSet` row into an `Order` object, turn a changed `Order` back into an `UPDATE` statement, and keep track of which object corresponds to which row. Writing that translation by hand for every table is repetitive, and the repetition is where bugs live — a forgotten column in an `UPDATE`, a mis-ordered parameter, a connection that is never closed.

An **Object-Relational Mapper (ORM)** automates the translation. You describe once how a class maps to a table, and the ORM generates the SQL, maps results back to objects, and notices which loaded objects you changed so it can write them back. In the Java world, "using JPA" in a Spring Boot application almost always means three different pieces of software stacked on top of each other:

- **Jakarta Persistence (JPA)** — a *specification*: a set of interfaces, annotations and a written document saying how they must behave.
- **Hibernate** — a *provider*: the library that actually implements the specification and talks to the database.
- **Spring Data JPA** — a *repository abstraction* on top of JPA that writes the routine data-access code for you from interface declarations.

Beginners often treat these as one thing, and that confusion causes real problems: searching the Spring documentation for a Hibernate setting, expecting a JPA guarantee that only Hibernate provides, or upgrading Spring Boot and finding that every `import javax.persistence` no longer compiles. This lesson separates the layers, shows how a single call travels through all of them, and places the ORM approach next to its alternatives so you can tell when it is the wrong tool.

## Before you start

- [[c7-transactions]] — what a transaction is and why changes become visible only at commit; the ORM writes changes inside transactions.
- [[c7-connection-pooling]] — Hibernate never opens connections itself in a Spring Boot app; it borrows them from a pool such as HikariCP.
- [[c5-beans]] — Spring beans and dependency injection, because repositories and the `EntityManager` are injected as beans.
- [[c5-proxies]] — Spring Data repositories are runtime proxies; knowing what a proxy is makes the "where is the implementation?" question easy.
- [[c1-annotations]] — mapping is declared with annotations that the provider reads by reflection at startup.

## The intuition

Think of the Java Database Connectivity (JDBC) API — `Connection`, `PreparedStatement`, `ResultSet` — as the plumbing that carries SQL strings to the database and rows back. Everything in this lesson sits on top of JDBC; none of it replaces it. Even the most abstract Spring Data call ends as a `PreparedStatement` executed on a pooled connection.

A useful analogy for the three layers is a power socket standard. The standard (JPA) defines the shape of the plug and what voltage you can expect. A manufacturer (Hibernate) builds the actual wiring behind the wall. An appliance maker (Spring Data) builds devices that assume the standard socket and save you from wiring anything yourself. The analogy stops working in one important way: real providers add many features beyond the standard, and real applications use them. Hibernate is not a neutral implementation you can swap out without noticing; most production Spring Boot code depends on it, knowingly or not.

```mermaid title="One repository call, four layers"
flowchart TB
  S["OrderService calls orderRepository.findByStatus(PAID)"] --> SD["Spring Data JPA: repository proxy builds a JPQL query"]
  SD --> JPA["Jakarta Persistence API: EntityManager.createQuery(...)"]
  JPA --> H["Hibernate: parses JPQL, generates SQL, maps rows to Order objects"]
  H --> J["JDBC: PreparedStatement on a HikariCP connection"]
  J --> DB[("PostgreSQL")]
```

## JPA as a Specification {#c8-jpa-specification}

**Jakarta Persistence**, still universally called **JPA** (originally the *Java Persistence API*), is a specification for mapping Java objects to relational tables and managing their lifecycle. A specification is a document plus a set of interfaces and annotations — it contains almost no working code. The `jakarta.persistence-api` JAR you see on your classpath holds types such as `@Entity`, `@Id`, `EntityManager` and `TypedQuery`, but if you put only that JAR on the classpath and try to save an object, nothing happens, because no class in it knows how to talk to a database. That job belongs to a **provider**.

### Why a specification exists

Before JPA, Java had several incompatible persistence approaches: Enterprise JavaBeans (EJB) 2 entity beans (heavyweight and widely disliked), Java Data Objects (JDO), and proprietary libraries such as Hibernate and TopLink. Code written against one could not move to another. JPA 1.0 arrived in 2006 as part of EJB 3.0 (JSR 220) and was heavily influenced by Hibernate and TopLink. Its promise was the usual promise of a standard: write your mapping and queries against standard interfaces, and any compliant provider will run them, inside a full Java EE application server or in a plain Java SE program.

### What the specification defines

The specification covers the core of object-relational mapping:

| Area | What JPA standardises | Examples |
|---|---|---|
| Mapping metadata | How a class, its fields and its relationships map to tables and columns | `@Entity`, `@Table`, `@Column`, `@OneToMany`, `@Embeddable` |
| Entity lifecycle | The states an object can be in and the operations that move it between them | `persist`, `merge`, `remove`, `find`, `detach` |
| Persistence context | The per-unit-of-work set of managed objects, with change tracking | automatic `UPDATE` of a changed managed entity at flush |
| Querying | A portable object query language and a programmatic query builder | JPQL, Criteria API, named queries, native SQL queries |
| Locking | Optimistic and pessimistic concurrency control | `@Version`, `LockModeType.PESSIMISTIC_WRITE` |
| Bootstrapping | How a persistence unit is configured and an `EntityManagerFactory` created | `persistence.xml`, `Persistence.createEntityManagerFactory` |
| Callbacks and caching hooks | Lifecycle events and a basic second-level cache contract | `@PrePersist`, `@Cacheable` |

It also leaves a great deal *unspecified*: how SQL is generated, how batching works, which dialect features are used, how IDs are pre-allocated in detail, how statistics are gathered, and most performance tuning. Those are provider territory.

### Versions you will meet

| Version | Year | Platform | Notable for |
|---|---|---|---|
| JPA 1.0 | 2006 | Java EE 5 | The original standard |
| JPA 2.0 | 2009 | Java EE 6 | Criteria API, `@ElementCollection`, orphan removal |
| JPA 2.1 | 2013 | Java EE 7 | Entity graphs, attribute converters, stored procedures, bulk Criteria updates |
| JPA 2.2 | 2017 | Java EE 8 / Jakarta EE 8 | `java.time` support, `Stream` results, repeatable annotations — last version in `javax.persistence` |
| Jakarta Persistence 3.0 | 2020 | Jakarta EE 9 | Package renamed to `jakarta.persistence`, no new features |
| Jakarta Persistence 3.1 | 2022 | Jakarta EE 10 | `UUID` as a basic type, extra JPQL functions such as `EXTRACT` and `CEILING` |
| Jakarta Persistence 3.2 | 2024 | Jakarta EE 11 | Java records as embeddables, set operations (`UNION`, `INTERSECT`, `EXCEPT`) in JPQL, programmatic configuration |

The jump from 2.2 to 3.0 is explained in [the javax-to-jakarta section](#c8-jakarta-persistence).

### What "portable" really buys you

The portability promise is real but narrower than it sounds. Your entity annotations and simple JPQL queries will run on Hibernate or EclipseLink (the other widely used provider, and the specification's reference implementation). In practice, though, almost no team switches providers, and behaviour that is *unspecified* differs: the SQL produced, when lazy loading triggers, what happens if you call a method the specification leaves undefined. The lasting value of the specification is less "swap providers tomorrow" and more a **shared vocabulary and a stable contract**: every Java persistence tutorial, book and framework speaks in terms of entities, persistence contexts and JPQL, and Spring Data can be written against the standard interfaces rather than against one library.

> [!NOTE] Spec versus implementation in your IDE
> When you Ctrl-click `EntityManager` you land in an interface from `jakarta.persistence-api`. When you debug into `em.persist(...)`, you land in a Hibernate class such as `SessionImpl`. That jump is the boundary between the specification and the provider.

## Hibernate as JPA Provider {#c8-hibernate-provider}

**Hibernate ORM** is an open-source ORM library created by Gavin King in 2001, now developed by the Red Hat-led Hibernate team (under the Commonhaus Foundation). It predates JPA, shaped it, and today implements it: Hibernate is a **JPA provider** — the concrete library that supplies classes implementing `EntityManagerFactory`, `EntityManager` and the rest. It is the default provider in Spring Boot: adding `spring-boot-starter-data-jpa` pulls in Hibernate, the HikariCP connection pool and Spring Data JPA.

### What the provider actually does

At startup, Hibernate scans your entity classes, reads their annotations, and builds an in-memory **metamodel**: for each entity, its table, its columns, their Java and SQL types, its identifier, and its relationships. It picks a **dialect** for your database (for example `PostgreSQLDialect`) so it knows how to write pagination, sequences, type names and functions for that engine. Hibernate 6 and later detect the dialect from the JDBC connection's metadata, so you usually do not configure it.

At runtime, for every unit of work, it:

1. Translates your JPQL, Criteria queries or `find` calls into SQL using the metamodel and dialect.
2. Executes that SQL through JDBC on a connection borrowed from the pool.
3. Turns rows into entity instances, registering each one in the current **persistence context** (a map from identifier to managed instance) and keeping a snapshot of its loaded state.
4. At **flush** time — typically just before commit, or before a query whose results might be affected — compares each managed entity with its snapshot (**dirty checking**) and issues `INSERT`, `UPDATE` and `DELETE` statements for the differences, in an order that respects foreign keys.

Steps 3 and 4 are why code like this issues an `UPDATE` without any explicit save:

```java title="OrderService.java"
@Service
public class OrderService {
    @PersistenceContext
    private EntityManager em;

    @Transactional
    public void markPaid(long orderId) {
        Order order = em.find(Order.class, orderId); // SELECT ... WHERE id = ?
        order.setStatus(OrderStatus.PAID);            // only changes a Java field
    }   // commit -> flush -> dirty check -> UPDATE orders SET status = ? WHERE id = ?
}
```

This fragment assumes an `Order` entity and a Spring Boot application with Spring Data JPA on the classpath. Nothing in `markPaid` mentions SQL for the update. Hibernate noticed, at flush, that the `status` field no longer matched the snapshot it took when it loaded the row. Lifecycle states and dirty checking get their own lessons in [[c8-persistence-context]] and [[c8-dirty-checking]].

### Beyond the specification

Hibernate implements everything JPA requires and then adds a large set of extensions that production code commonly relies on:

| Hibernate feature | What it gives you | Standard JPA equivalent |
|---|---|---|
| HQL extensions | Richer query language (see [JPQL vs HQL](#c8-jpql-vs-hql)) | JPQL subset |
| `@BatchSize`, `@Fetch(FetchMode.SUBSELECT)` | Load lazy collections for many parents in one query | None |
| `@DynamicUpdate` | `UPDATE` only the changed columns | None — all columns updated |
| `@Immutable`, `@NaturalId`, `@Filter`, `@SoftDelete` | Read-only entities, natural-key lookups, row filters, soft deletes | None |
| JDBC batching (`hibernate.jdbc.batch_size`) | Group many inserts into one round trip | None |
| `StatelessSession` | Bulk processing without a persistence context | None |
| Statistics, SQL comments, slow-query logging | Diagnostics | None |

Each extension trades a little portability for capability. That trade is usually worth making, but make it knowingly: an `org.hibernate.annotations` import is a sign you have left the standard.

### Versions and Spring Boot

Hibernate versions move with the specification and with Spring Boot:

| Hibernate | Implements | Used by |
|---|---|---|
| 5.x | JPA 2.2 (`javax.persistence`) | Spring Boot 2.x |
| 6.x | Jakarta Persistence 3.0/3.1 (`jakarta.persistence`) | Spring Boot 3.x (6.1 in Boot 3.0 up to 6.6 in Boot 3.4/3.5) |
| 7.x | Jakarta Persistence 3.2 | Spring Boot 4.x |

Hibernate 6 was a large internal rewrite: a new query parser and SQL generation engine (Semantic Query Model), a new type system, and better standards compliance. Some queries and custom types written for Hibernate 5 need changes when upgrading, independently of the package rename.

> [!TIP] Seeing what the provider does
> Set `spring.jpa.show-sql=true` during development, or better, log `org.hibernate.SQL` at `DEBUG` and `org.hibernate.orm.jdbc.bind` at `TRACE` (Hibernate 6+) to see each statement and its parameter values. Never judge an ORM-backed method by its Java code alone; judge it by the SQL it causes. [[c8-debug-generated-sql]] covers this properly.

## Spring Data JPA Module {#c8-spring-data-jpa-module}

**Spring Data JPA** is one module of the Spring Data project. It does not map objects or generate SQL itself — it sits *on top of* JPA and removes the boilerplate of writing data-access classes. You declare an interface; Spring creates an implementation at startup.

```java title="OrderRepository.java"
public interface OrderRepository extends JpaRepository<Order, Long> {

    // Derived query: Spring parses the method name into JPQL
    List<Order> findByStatusOrderByCreatedAtDesc(OrderStatus status);

    // Explicit JPQL when the name would get unreadable
    @Query("select o from Order o where o.customer.email = :email and o.total > :min")
    List<Order> findLargeOrders(String email, BigDecimal min);
}
```

With only this interface (plus an `Order` entity), a Spring Boot application gets `save`, `findById`, `findAll`, `deleteById`, `count`, paging and sorting, and the two custom queries — no implementation class. The second method relies on the `-parameters` compiler flag, which Spring Boot's Maven and Gradle plugins enable, to match `:email` to the parameter name.

### How the "magic" works

At startup, Spring Data finds every interface extending `Repository` (or one of its sub-interfaces) and, for each one, creates a **JDK dynamic proxy** that implements it. Calls on the proxy are routed as follows:

- **Built-in CRUD methods** (`save`, `findById`, `delete` ...) go to `SimpleJpaRepository`, an ordinary class in Spring Data JPA that uses an injected `EntityManager`. Its `save` method, for example, calls `em.persist(entity)` if the entity looks new (by default: its `@Id` is `null`, or its `@Version` is `null`) and `em.merge(entity)` otherwise.
- **Derived query methods** are parsed once at startup: `findByStatusOrderByCreatedAtDesc` becomes the equivalent of `select o from Order o where o.status = ?1 order by o.createdAt desc`. A misspelled property name fails the application at startup, not at call time.
- **`@Query` methods** have their JPQL (or native SQL with `nativeQuery = true`) validated at startup and executed through the `EntityManager`.

`SimpleJpaRepository` is annotated `@Transactional(readOnly = true)` at class level, with modifying methods such as `save` and `delete` overriding it with a read-write `@Transactional`. That is why a repository call outside any service transaction still runs in a transaction of its own.

```mermaid title="Spring Data JPA call path"
sequenceDiagram
  participant Svc as OrderService
  participant P as Repository proxy
  participant R as SimpleJpaRepository
  participant EM as EntityManager (Hibernate)
  participant DB as Database
  Svc->>P: save(order)
  P->>R: save(order)
  R->>EM: persist(order) or merge(order)
  EM-->>R: managed entity
  Note over EM,DB: INSERT/UPDATE sent at flush, usually at commit
  EM->>DB: INSERT INTO orders ...
```

### What Spring Data adds and what it does not

Spring Data JPA adds repositories, derived queries, `@Query`, pagination with `Pageable` and `Page`, projections into interfaces or records, `Specification`-based dynamic queries, query by example, and auditing (`@CreatedDate`, `@LastModifiedBy`). Spring Boot's auto-configuration adds the wiring: a `DataSource` from `spring.datasource.*`, an `EntityManagerFactory` from `spring.jpa.*`, and a `JpaTransactionManager` so `@Transactional` works.

It does **not** change how JPA behaves. Lazy loading, the persistence context, flush timing, the N+1 problem, and merge semantics are all JPA and Hibernate behaviour, and repositories inherit every one of them. A common misconception is that `repository.save()` is how changes reach the database. For an entity already managed in the current transaction, `save` is unnecessary — dirty checking will write the change anyway — and for a detached entity, `save` calls `merge`, which returns a *different* managed instance. [[c8-save-vs-managed-change]] works through this.

> [!WARNING] Spring Data JPA is not Spring Data JDBC
> Spring Data also has a JDBC module with similar-looking repositories but no JPA, no Hibernate, no lazy loading and no dirty checking: it loads whole aggregates and saves them explicitly. The two share interfaces such as `CrudRepository`, so check which starter (`spring-boot-starter-data-jpa` or `spring-boot-starter-data-jdbc`) a project uses before reasoning about its behaviour.

The full repository story continues in [[c8-repositories]] and [[c8-spring-data-internals]].

## Putting the layers together

The quickest way to keep the three layers straight is to ask, for any class or behaviour, "who owns this?"

| Thing you see | Owned by | Package |
|---|---|---|
| `@Entity`, `@Id`, `@OneToMany`, `EntityManager`, `TypedQuery`, `@Version` | JPA specification | `jakarta.persistence` |
| `Session`, `@BatchSize`, `@DynamicUpdate`, `@NaturalId`, HQL-only syntax, `hibernate.*` properties | Hibernate | `org.hibernate` |
| `JpaRepository`, `@Query`, `Pageable`, `Specification`, `@CreatedDate`, derived queries | Spring Data JPA | `org.springframework.data` |
| `@Transactional`, `JpaTransactionManager` | Spring Framework | `org.springframework.transaction` |
| `spring.jpa.*`, `spring.datasource.*`, auto-configured `EntityManagerFactory` | Spring Boot | `org.springframework.boot` |
| `Connection`, `PreparedStatement`, `ResultSet` | JDBC (Java SE) | `java.sql` |

When something misbehaves, this table tells you which documentation to read. A `LazyInitializationException` is a Hibernate exception about JPA lazy-loading behaviour, made more likely by where Spring puts transaction boundaries — three layers, one bug, which is exactly why the boundaries matter.

## ORM vs JDBC / jOOQ / MyBatis {#c8-orm-vs-jdbc}

An ORM is one of several ways for Java code to reach a relational database. They sit on a spectrum from "you write all the SQL" to "the library writes the SQL from your object model", and each point on the spectrum suits different work. All of them use JDBC underneath.

### Plain JDBC and Spring's JdbcClient

**JDBC** is the standard low-level API: you write SQL, bind parameters, iterate a `ResultSet` and map columns yourself. Spring removes most of the ceremony (connection handling, exception translation, `try`/`finally`) with `JdbcTemplate` and, since Spring Framework 6.1, the fluent `JdbcClient`:

```java title="OrderJdbcDao.java"
@Repository
public class OrderJdbcDao {
    private final JdbcClient jdbc;

    public OrderJdbcDao(JdbcClient jdbc) { this.jdbc = jdbc; }

    public List<OrderRow> findPaid() {
        return jdbc.sql("""
                select id, customer_id, total
                from orders
                where status = :status
                order by created_at desc
                """)
            .param("status", "PAID")
            .query(OrderRow.class)   // maps columns to the record's components
            .list();
    }

    public record OrderRow(long id, long customerId, BigDecimal total) {}
}
```

You see exactly the SQL that runs, there is no hidden state, and a changed `OrderRow` is just a changed Java object — nothing writes it back. The cost is that every insert, update and relationship is your code, and SQL lives in strings the compiler cannot check.

### jOOQ

**jOOQ** (Java Object Oriented Querying) generates Java classes from your database schema and lets you write SQL as type-safe Java:

```java title="jOOQ query (fragment)"
List<OrderRow> rows = dsl
    .select(ORDERS.ID, ORDERS.CUSTOMER_ID, ORDERS.TOTAL)
    .from(ORDERS)
    .where(ORDERS.STATUS.eq("PAID"))
    .orderBy(ORDERS.CREATED_AT.desc())
    .fetchInto(OrderRow.class);
```

`ORDERS` is a generated class; a renamed column breaks compilation rather than production. jOOQ is **SQL-first**: you still think in tables, joins, window functions and common table expressions, and it supports vendor-specific features well. It has no persistence context or dirty checking. jOOQ is free for open-source databases such as PostgreSQL and MySQL; commercial databases (Oracle, SQL Server and others) need a paid licence.

### MyBatis

**MyBatis** is a **SQL mapper**: you write SQL in XML files or annotations, and MyBatis maps parameters in and result rows out to objects, including nested results for joins. It sits between JDBC and an ORM — you own the SQL, MyBatis owns the mapping boilerplate. It is popular where a team wants hand-written, DBA-reviewed SQL with less mapping code than JDBC.

### The ORM approach

With JPA and Hibernate you primarily think in **entities and their relationships**, and the ORM produces SQL. You load an object graph, change it in Java, and the provider writes back what changed. This is the best fit for **domain-heavy write paths**: create an order, add lines, apply a discount, change state — many small, related changes to a few aggregates per request.

### Choosing

| Concern | JDBC / JdbcClient | jOOQ | MyBatis | JPA / Hibernate |
|---|---|---|---|---|
| Who writes the SQL | You | You, in type-safe Java | You, in XML/annotations | The ORM (you can override) |
| Compile-time checking of SQL | None | Strong (generated schema classes) | None | JPQL validated at startup; Criteria type-safe |
| Change tracking / automatic updates | No | No | No | Yes (dirty checking) |
| Object graph navigation, lazy loading | No | No | Limited (nested result maps) | Yes |
| Complex reporting SQL, window functions | Natural | Natural | Natural | Awkward; usually drop to native SQL |
| Bulk operations (millions of rows) | Natural | Natural | Natural | Poor fit unless you bypass the persistence context |
| Learning curve to use *well* | Low | Medium | Low–medium | High (fetching, flushing, proxies) |
| Typical hidden performance trap | Hand-written N+1 loops | Rare | Rare | N+1 queries, over-fetching, huge persistence contexts |

These are not exclusive. A common, healthy architecture uses **JPA for the transactional domain model** and **JdbcClient or jOOQ for reporting, search and bulk jobs** in the same application, sharing the same `DataSource` and transactions. [[c8-when-to-use-native-sql]] and [[c8-orm-abuse]] look at where the boundary should fall.

> [!MISTAKE] "An ORM means I don't need to know SQL"
> The ORM writes SQL for you; it does not decide whether that SQL is good. Teams that never look at the generated statements are the ones that ship a page making 401 queries. Use an ORM to save typing, not to avoid understanding the database — the SQL lessons in Track C ([[c7-query-plans]], [[c7-indexes]]) apply to every query Hibernate sends.

## EntityManager vs Hibernate Session {#c8-entitymanager-vs-session}

An **`EntityManager`** is the JPA interface you use to work with entities in one unit of work: `persist`, `find`, `merge`, `remove`, `createQuery`, `flush`, `detach`. Behind each `EntityManager` is a **persistence context** — the set of entity instances it currently manages. A **Hibernate `Session`** is Hibernate's own interface for the same thing. It existed years before JPA, and since Hibernate 5.2 `Session` **extends** `EntityManager` (and `SessionFactory` extends `EntityManagerFactory`). So when you use Hibernate, the object behind your `EntityManager` *is* a `Session`; the interface you choose only controls which methods you can see.

### Getting one in Spring

In Spring you never create either one yourself. You inject an `EntityManager`:

```java title="Injecting and unwrapping"
@Repository
public class ReportDao {
    @PersistenceContext          // or constructor injection of EntityManager
    private EntityManager em;    // a thread-safe Spring proxy, not the real EntityManager

    @Transactional(readOnly = true)
    public Book findByIsbn(String isbn) {
        Session session = em.unwrap(Session.class); // the real Hibernate Session
        return session.bySimpleNaturalId(Book.class).load(isbn);
    }
}
```

The injected `em` is a **shared proxy**. A real `EntityManager` is not thread-safe and must not be shared between requests, so Spring injects a proxy that, on each call, delegates to the `EntityManager` bound to the *current transaction* (and thread). This is why you can inject it into a singleton bean safely. `em.unwrap(Session.class)` returns the underlying Hibernate `Session` for the current transaction; use it inside the transaction, never store it in a field.

The `bySimpleNaturalId` call assumes `Book` has an `isbn` field annotated with Hibernate's `@NaturalId` — an example of a feature with no JPA equivalent.

### What the Session adds

| Need | `EntityManager` (JPA) | `Session` (Hibernate) |
|---|---|---|
| Load by id | `find`, `getReference` | `find`, `get`, `getReference`, `byId(...).with(lockOptions)` |
| Load by natural key | Query only | `byNaturalId`, `bySimpleNaturalId` (cached) |
| Read-only loading (no snapshot, no dirty check) | Query hint only | `setDefaultReadOnly(true)`, `setReadOnly(entity, true)` |
| Row filters | No | `enableFilter("tenant")` |
| Raw JDBC on the same connection | No | `doWork(connection -> ...)` |
| Batch-load several ids | No | `byMultipleIds(Book.class).multiLoad(ids)` |
| Bulk processing without a persistence context | No | `StatelessSession` (from `SessionFactory`) |
| Statistics, flush mode extensions, JDBC batch size per session | Limited | Yes |

### Legacy Session methods

Older Hibernate code uses `session.save()`, `update()`, `saveOrUpdate()` and `delete()`. They predate JPA and have subtly different semantics from `persist`, `merge` and `remove` (for example, `save` returns the generated id immediately and `update` reattaches the given instance rather than copying it). Hibernate 6 deprecated them in favour of the JPA methods, and Hibernate 7 removed them. In new code, use `persist`, `merge` and `remove` even when you hold a `Session`.

### Which one to use

Default to the `EntityManager`: it is what Spring Data, tutorials and the rest of your team expect, and it keeps code portable across Hibernate upgrades. Unwrap a `Session` deliberately, in a small number of repository classes, when you need a specific Hibernate capability such as natural-id lookup, filters, read-only sessions or `doWork`. A `Session` sprinkled across service code is a sign that Hibernate-specific behaviour has leaked into business logic.

## JPQL vs HQL {#c8-jpql-vs-hql}

The **Jakarta Persistence Query Language (JPQL)** is the specification's query language. It looks like SQL but queries **entities and their attributes**, not tables and columns:

```sql title="JPQL"
select o
from Order o
join o.customer c
where c.email = :email and o.status = :status
order by o.createdAt desc
```

`Order` is the entity name (normally the class's simple name), `o.customer` is a mapped relationship rather than a foreign-key column, and `o.createdAt` is a Java field name — the provider translates all of this into SQL against the real table and column names, such as `orders.created_at`. Because JPQL is expressed in terms of the mapping, it keeps working if a column is renamed in `@Column`, and it returns managed entities.

The **Hibernate Query Language (HQL)** is Hibernate's query language. It came first; JPQL was derived from it. Today **every valid JPQL query is valid HQL**, and HQL adds more. When you call `em.createQuery(...)` on Hibernate, the string goes through Hibernate's HQL parser either way. The difference is only in what you are *allowed* to write if you want to stay portable.

### What HQL adds

Hibernate 6 and 7 accept, among other things, syntax that standard JPQL (up to 3.2) does not:

| HQL feature | Example |
|---|---|
| Omitting `select` | `from Order where status = 'PAID'` |
| `limit` / `offset` / `fetch first` in the query | `select o from Order o order by o.id limit 10` |
| `insert` statements | `insert into ArchivedOrder (id, total) select o.id, o.total from Order o where ...` |
| Common table expressions | `with recent as (select ...) select ...` |
| Many more functions | `format(...)`, `truncate(...)`, window functions in recent versions |
| Filtered aggregates | `count(*) filter (where o.status = 'PAID')` |

JPQL itself has been catching up: 3.1 added functions such as `EXTRACT` and `CEILING`, and 3.2 added `UNION`/`INTERSECT`/`EXCEPT`, the `||` string concatenation operator and `CAST`. Standard JPQL supports bulk `update` and `delete` but not `insert`.

By default Hibernate is lenient and accepts HQL extensions in any `createQuery` call, so you can use them without noticing you have left the standard. If portability matters to you, `hibernate.jpa.compliance.query=true` makes Hibernate reject non-JPQL syntax.

### Where JPQL/HQL stop and SQL starts

Neither language is SQL. Both work on the entity model, so a table with no mapped entity cannot be queried, and many database-specific features — PostgreSQL `jsonb` operators, `LATERAL` joins, `DISTINCT ON`, recursive queries in older versions — are unavailable or awkward. For those, use a **native query** (`em.createNativeQuery(sql, Order.class)` or `@Query(nativeQuery = true)`), accepting that it is now tied to your database and that renaming a column no longer updates it.

> [!INTERVIEW] "Is HQL the same as JPQL?"
> A strong answer: JPQL is the standard query language defined by Jakarta Persistence; HQL is Hibernate's query language, a superset of JPQL. Any JPQL query runs on Hibernate, but HQL extensions (insert statements, `limit`, CTEs, extra functions) will not run on another provider. Both query entities, not tables; for database-specific SQL you use a native query.

## javax.persistence vs jakarta.persistence {#c8-jakarta-persistence}

If you have upgraded an older project to Spring Boot 3 you have met this compile error:

```output
error: package javax.persistence does not exist
import javax.persistence.Entity;
                        ^
```

The cause is a **package rename**, not a technical change. JPA was originally part of Java EE, owned by Oracle. In 2017 Oracle transferred Java EE to the Eclipse Foundation, where it became **Jakarta EE**. Oracle kept the "Java" trademark, so the Eclipse Foundation could not evolve APIs inside the `javax.*` namespace. The compromise: Jakarta EE 8 (2019) shipped the same APIs under `javax`, and **Jakarta EE 9 (2020) renamed every package from `javax.*` to `jakarta.*`** with no new features. Jakarta Persistence 3.0 is therefore JPA 2.2 with `javax.persistence` replaced by `jakarta.persistence` everywhere — in imports, and also in configuration property names such as `jakarta.persistence.jdbc.url`.

### Which stack uses which

| Stack | Persistence package |
|---|---|
| Spring Boot 2.x, Spring Framework 5, Hibernate 5.x | `javax.persistence` |
| Spring Boot 3.x / 4.x, Spring Framework 6 / 7, Hibernate 6.x / 7.x | `jakarta.persistence` |

The rename applies to the whole Jakarta EE family, so the same upgrade moves `javax.validation` to `jakarta.validation`, `javax.servlet` to `jakarta.servlet`, and `javax.transaction` to `jakarta.transaction`. It does **not** apply to packages that belong to Java SE itself: `javax.sql.DataSource`, `javax.crypto` and `java.sql` are unchanged.

### Failures you will see and why

The rename is not only a compile problem. Annotations are read by reflection at startup, and a class annotated with `@javax.persistence.Entity` is invisible to Hibernate 6, which looks only for `@jakarta.persistence.Entity`. If an old `javax.persistence-api` JAR is still on the classpath (pulled in transitively by an old library), the code *compiles*, but the application fails at runtime with errors such as "Not a managed type: class com.example.Order" because Hibernate never registered the class as an entity. Mixed imports inside one entity — `jakarta.persistence.Entity` with `javax.persistence.Column` — compile too, and the `javax` annotations are silently ignored.

### Migrating

1. Upgrade to the last Spring Boot 2.7.x first and fix deprecations, so the jump to 3.x only changes what it must.
2. Rewrite imports and property names. Tools do this mechanically: OpenRewrite's Spring Boot 3 migration recipes, IntelliJ IDEA's "Migrate Packages and Classes" refactoring, or a careful find-and-replace limited to the Jakarta EE packages listed above.
3. Check dependencies: every library that touches persistence, validation or servlets must have a Jakarta-compatible version. Run `./mvnw dependency:tree` or `./gradlew dependencies` and look for `javax.persistence` artifacts.
4. Expect separate Hibernate 5 → 6 changes (query parser, types, ID generator defaults) on top of the rename.

> [!MISTAKE] Replacing every `javax.` with `jakarta.`
> A global find-and-replace also rewrites `javax.sql.DataSource` and `javax.crypto.Cipher`, which still live in `javax` because they are part of the JDK. Limit the replacement to the Jakarta EE packages.

## In real systems

A typical Spring Boot 3 service uses all three layers without thinking about it: entities with `jakarta.persistence` annotations, repositories extending `JpaRepository`, and Hibernate configured through `spring.jpa.properties.hibernate.*`. Teams that run this well tend to share a few habits. They log generated SQL in development and count queries in tests ([[c8-nplus1-tests]]). They keep entities inside the service layer and return DTOs from controllers ([[c8-dto-boundaries]]). They disable Open Session in View (`spring.jpa.open-in-view=false`) so lazy loading cannot quietly run during view rendering ([[c8-open-session-in-view]]). They manage the schema with Flyway or Liquibase rather than letting Hibernate generate it ([[c8-schema-management]]). And they reach for `JdbcClient`, jOOQ or native queries for reports and bulk jobs instead of forcing them through entities.

## Trade-offs and alternatives

The ORM stack gives you a lot for free: no mapping code, automatic change tracking, relationships you navigate as fields, database portability for straightforward queries, optimistic locking with one annotation, and a huge ecosystem. Spring Data removes even the repository code.

The costs are real. The behaviour is **implicit**: a getter can trigger a query, a field assignment can trigger an `UPDATE`, and a call to `save` may or may not do anything. Performance problems (N+1 queries, loading far more than needed, huge persistence contexts in batch jobs) are easy to create and invisible in the Java code. The learning curve to use JPA *well* is steep, and the abstraction is leaky — you still need to understand the SQL. And three layers mean three sets of documentation and three places a behaviour might come from.

Choose JPA for transactional, domain-rich services with many related writes. Prefer `JdbcClient` or jOOQ for read-heavy reporting, analytics, complex SQL, and bulk data movement; prefer MyBatis when hand-written SQL is a team requirement. Mixing them in one service is normal.

## Common mistakes

**Confusing the layers when searching for answers.** A question about batching inserts belongs in Hibernate's documentation (`hibernate.jdbc.batch_size`), not Spring Data's. Use the ownership table above to choose.

**Calling `save()` on an entity that is already managed.** Inside a transaction, a loaded entity is written back automatically at flush. The extra `save` is harmless for a managed entity but signals a misunderstanding, and for a detached entity it calls `merge`, whose return value — not the argument — is the managed instance.

**Assuming portability that is not there.** Code using `org.hibernate.annotations`, HQL-only syntax or a `Session` is Hibernate code. That is fine; just do not claim provider independence.

**Storing an unwrapped `Session` in a field.** The `Session` belongs to one transaction. Unwrap it inside the method that needs it.

**Mixing `javax.persistence` and `jakarta.persistence`.** The code may compile while Hibernate ignores the `javax` annotations. Check imports and dependency trees after an upgrade.

**Using an ORM for bulk ETL.** Loading a million entities into one persistence context consumes memory for every instance and snapshot. Use JDBC batching, `StatelessSession`, `COPY`, or bulk `update` statements.

## Interview perspective

Interviewers use this topic to see whether you understand what your tools are doing. Expect questions like:

- *"What is the difference between JPA and Hibernate?"* JPA is a specification (interfaces, annotations, defined behaviour); Hibernate is an implementation of it with many extra features. Mention that Spring Data JPA is a third layer that generates repository implementations on top of JPA.
- *"How does a Spring Data repository work without an implementation?"* A JDK dynamic proxy created at startup routes CRUD methods to `SimpleJpaRepository`, parses derived method names into queries, and executes `@Query` strings through the `EntityManager`.
- *"Is the injected `EntityManager` thread-safe?"* The real one is not; Spring injects a shared proxy that delegates to the transaction-bound `EntityManager`.
- *"When would you not use JPA?"* Reporting with complex SQL, bulk processing, or when the team wants full control over SQL — then `JdbcClient`, jOOQ or MyBatis.
- Follow-ups: what changed between Hibernate 5 and 6 (jakarta namespace, new query engine), what HQL can do that JPQL cannot, and what happens if `javax.persistence.Entity` is used with Spring Boot 3.

## Practice

1. In a Spring Boot 3 project, enable SQL logging and call a derived query method. Write down the JPQL you think Spring Data built and compare it with the SQL Hibernate logged.
2. Take an entity annotated with `@org.hibernate.annotations.DynamicUpdate` and explain to a colleague which layer owns that annotation and what would happen on EclipseLink.
3. For each workload, pick JPA, `JdbcClient`, jOOQ or MyBatis and justify it: (a) a checkout flow that creates an order with lines and updates stock; (b) a monthly revenue report with window functions; (c) importing 5 million rows from a CSV file nightly.
4. Rewrite a JPQL query that uses HQL's `limit 10` so that it is portable JPQL, using `setMaxResults`.
5. Given a project that compiles on Spring Boot 3 but fails with "Not a managed type", list the three things you would check.

```quiz
Q: A project has `jakarta.persistence-api` on its classpath but no Hibernate or EclipseLink. What happens when it calls `em.persist(order)`?
- [ ] The order is saved using a default built-in implementation
- [x] Nothing can run — the specification JAR contains interfaces and annotations, not an implementation, so no EntityManager can be created
- [ ] Spring Data JPA saves it instead
- [ ] It is saved but without dirty checking
> JPA is a specification. Its API JAR defines `EntityManager` as an interface; a provider such as Hibernate supplies the class that implements it. Spring Data JPA builds on JPA and also needs a provider, so it cannot fill the gap.
```

```quiz
Q: Inside a `@Transactional` method you load an entity with `findById`, change a field, and do not call `save`. What happens at commit?
- [ ] Nothing, because `save` was not called
- [x] Hibernate dirty-checks the managed entity at flush and issues an `UPDATE`
- [ ] Spring Data throws an exception for an unsaved change
- [ ] The change is written only if the entity has a `@Version` field
> The loaded entity is managed by the persistence context, which keeps a snapshot of its state. At flush, Hibernate compares the entity with the snapshot and writes the difference. `save` is needed only for new entities, and for detached ones it performs a `merge`.
```

```quiz
Q: Which statement about JPQL and HQL is correct?
- [ ] HQL queries tables directly while JPQL queries entities
- [ ] JPQL is a superset of HQL
- [x] Every JPQL query is valid HQL, but HQL extensions such as `insert ... select` or `limit` are not portable to other providers
- [ ] Hibernate rejects HQL extensions unless a special property is set
> Both languages query the entity model. JPQL was derived from HQL, and HQL remains the larger language. Hibernate accepts HQL extensions by default; setting `hibernate.jpa.compliance.query=true` makes it reject them.
```

```quiz
Q: After upgrading to Spring Boot 3, an entity still imports `javax.persistence.Entity` and the old API JAR is on the classpath. What is the most likely result?
- [ ] It works, because Hibernate 6 supports both namespaces
- [x] It compiles, but Hibernate does not recognise the class as an entity and fails at runtime, for example with "Not a managed type"
- [ ] The build always fails to compile
- [ ] Hibernate converts the annotations automatically
> Hibernate 6 reads only `jakarta.persistence` annotations. A leftover `javax.persistence` JAR makes the import resolve, so compilation succeeds, but the annotation is invisible to the provider. Without that JAR the import itself would fail to compile.
```

## Quick revision {#quick-revision}

- **JPA / Jakarta Persistence**: specification — interfaces (`EntityManager`), annotations (`@Entity`), defined behaviour. No implementation.
- **Hibernate**: the default provider in Spring Boot; builds a metamodel, generates SQL via a dialect, manages persistence contexts, dirty-checks at flush. Adds batching, `@BatchSize`, `@DynamicUpdate`, natural ids, filters, `StatelessSession`, HQL.
- **Spring Data JPA**: repository interfaces turned into JDK proxies at startup; CRUD via `SimpleJpaRepository` (`save` = `persist` if new, else `merge`); derived queries parsed at startup; `@Query`; paging, specs, projections, auditing. Does not change JPA semantics.
- **Everything runs on JDBC** and borrows connections from a pool.
- **ORM vs others**: JPA for domain-rich transactional writes; `JdbcClient` for simple explicit SQL; jOOQ for type-safe, SQL-first queries; MyBatis for hand-written SQL with mapping. Mixing is normal.
- **EntityManager vs Session**: `Session` extends `EntityManager` (Hibernate 5.2+). Inject `EntityManager` (a thread-safe proxy); `em.unwrap(Session.class)` for Hibernate-only features. `save/update/saveOrUpdate` deprecated in 6, removed in 7.
- **JPQL vs HQL**: both query entities; HQL is a superset (`insert`, `limit`, CTEs, more functions). Native SQL for database-specific features.
- **javax → jakarta**: trademark-driven rename in Jakarta EE 9 / Persistence 3.0; Boot 3 and Hibernate 6 use `jakarta.*`. JDK packages like `javax.sql` unchanged. Leftover `javax` annotations compile but are ignored.

## Key takeaways {#key-takeaways}

- "JPA" in a Spring Boot app is three layers: the Jakarta Persistence specification, Hibernate implementing it, and Spring Data JPA generating repositories on top.
- Knowing which layer owns a class or behaviour tells you where to look when it misbehaves.
- Spring Data removes boilerplate but inherits every JPA behaviour — lazy loading, flushing, merge semantics.
- An ORM writes SQL for you but does not make it efficient; always look at the generated statements.
- Use the `EntityManager` and JPQL by default; unwrap a `Session` or use HQL extensions deliberately when you need Hibernate features.
- JPA is the right tool for domain-heavy writes, not for reporting or bulk jobs — combine it with `JdbcClient` or jOOQ where SQL is the better fit.
- The `javax` to `jakarta` change is a rename forced by trademark rules; it breaks compilation and, more dangerously, can leave annotations silently ignored.
