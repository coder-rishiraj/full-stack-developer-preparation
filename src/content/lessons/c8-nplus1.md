---
summary: The N+1 problem is what happens when code loads a list of N entities with one query and then triggers one more query per entity to load a lazy association. You will learn to recognise it in code and in logs, why it slips past tests, how to measure it, and which fix fits which situation.
difficulty: intermediate
minutes: 40
objectives:
  - Explain how lazy loading inside a loop turns one query into N+1 queries
  - Identify N+1 patterns in service code, serialization and eager mappings
  - Detect N+1 with SQL logs, Hibernate statistics and statement-count tests
  - Choose between fetch joins, entity graphs, batch fetching and DTO projections for a given use case
  - Estimate the latency cost of N+1 from round-trip time and row counts
---

## Introduction

A page shows 100 users and the number of orders each has placed. The code is short and reads well:

```java title="UserService.java"
@Transactional(readOnly = true)
public List<UserSummary> summaries() {
    return users.findAll().stream()
        .map(u -> new UserSummary(u.getEmail(), u.getOrders().size()))
        .toList();
}
```

The SQL log tells a different story. One statement loads the users, and then 100 more statements appear, each `select ... from orders where user_id = ?` with a different id. The page needed two kinds of data and ran 101 queries to get them.

That is the **N+1 problem**: **one** query loads N parent rows, and then **N** further queries load an association, one per parent. It is the most common performance bug in applications that use an Object-Relational Mapping (ORM) such as Hibernate, and it is a direct consequence of [[c8-lazy-loading|lazy loading]]: each `getOrders()` call is innocent on its own, and the cost only appears when it runs inside a loop.

N+1 matters because it scales with your data. With 10 users in a development database the page runs 11 fast queries and feels instant. In production, with 2,000 users on the page or 50 concurrent requests, the same code sends tens of thousands of statements to the database. Nothing in the Java code changed; the data grew.

## Before you start

- **Lazy loading and proxies** — when Hibernate runs a query for an association. See [[c8-lazy-loading]] and its section on [[c8-lazy-proxies]].
- **Relationships** — `@OneToMany` and `@ManyToOne` mappings. See [[c8-relationships]].
- **SQL joins and `IN`** — what a `LEFT JOIN` and `where id in (...)` return. See [[c7-joins]].
- **Transactions in Spring** — which code runs inside the persistence context. See [[c8-transactional-boundaries]].

## The intuition

Imagine buying groceries from a list of 30 items by driving to the shop, buying the first item, driving home, then driving back for the second. Each trip is short, and each purchase is correct. The problem is the 30 round trips. Anyone would instead take the whole list in one trip, or at least group items by aisle.

A database query works the same way. The work of finding a handful of rows by an indexed foreign key is tiny — often tens of microseconds inside PostgreSQL. The expensive part is the **round trip**: the application sends the statement over the network, the database parses and plans it, executes it, sends the result back, and the driver decodes it. On a typical cloud network that is 0.5–2 ms per statement before any real work. N+1 makes the number of round trips grow with the data instead of staying constant.

## How the problem arises

Three ingredients combine:

1. A query returns a **list of entities**: `findAll()`, `findByStatus(...)`, a JPQL query.
2. Each entity has a **lazy association** that the query did not fetch.
3. Code **touches that association for each entity**: a loop, a stream `map`, a template, or a JSON serializer.

Each touch initializes one proxy or one persistent collection, which costs one statement:

```mermaid title="One query for the list, one more per element"
sequenceDiagram
  participant S as Service
  participant H as Hibernate
  participant D as Database
  S->>H: findAll()
  H->>D: select * from users
  D-->>H: 100 rows
  loop for each of 100 users
    S->>H: user.getOrders().size()
    H->>D: select * from orders where user_id = ?
    D-->>H: rows for one user
  end
```

The statements are not wrong, and each is fast. The ORM has no way to know, when you call `getOrders()` on the first user, that you are about to call it on the other 99.

### A runnable model of the cost

You cannot run Hibernate on this page, so the program below models the database as a map that counts every "statement". The first loop behaves like lazy loading: one call for the parents, one per parent. The second groups ids into chunks of 25, which is what Hibernate's batch fetching does (covered below).

```java title="NPlusOneDemo.java"
import java.util.*;
import java.util.stream.*;

public class NPlusOneDemo {
    // A fake database that counts every statement it runs
    static int statements = 0;
    static final Map<Long, List<Integer>> ORDERS = new HashMap<>();

    static List<Long> selectUserIds() {
        statements++;
        return new ArrayList<>(ORDERS.keySet());
    }

    static List<Integer> selectOrdersFor(long userId) {
        statements++;
        return ORDERS.get(userId);
    }

    static Map<Long, List<Integer>> selectOrdersForAll(List<Long> ids) {
        statements++;
        return ids.stream().collect(Collectors.toMap(id -> id, ORDERS::get));
    }

    public static void main(String[] args) {
        for (long id = 1; id <= 100; id++) {
            ORDERS.put(id, List.of(10, 20, 30));
        }

        // Lazy loading in a loop: 1 + N statements
        statements = 0;
        int total = 0;
        for (long id : selectUserIds()) {
            total += selectOrdersFor(id).size();
        }
        System.out.println("lazy loop: " + total + " orders, " + statements + " statements");

        // Batch loading with IN lists of 25: 1 + ceil(N / 25)
        statements = 0;
        total = 0;
        List<Long> ids = selectUserIds();
        for (int i = 0; i < ids.size(); i += 25) {
            List<Long> chunk = ids.subList(i, Math.min(i + 25, ids.size()));
            for (List<Integer> orders : selectOrdersForAll(chunk).values()) {
                total += orders.size();
            }
        }
        System.out.println("batch 25:  " + total + " orders, " + statements + " statements");
    }
}
```

```output
lazy loop: 300 orders, 101 statements
batch 25:  300 orders, 5 statements
```

Both loops compute the same answer. The first runs 1 + 100 statements; the second runs 1 + ⌈100 / 25⌉ = 5. If each statement costs 1 ms of round-trip time, that is roughly 101 ms against 5 ms for identical data, and the gap grows linearly with the number of users. A real fetch join would do it in 1.

## Where N+1 hides

The service loop above is the obvious form. These are the forms that survive code review.

**Serialization.** A controller returns `List<User>` and Jackson calls every getter, including lazy collections, for every element. With [[c8-open-session-in-view|Open Session in View]] enabled (the Spring Boot default), every one of those lazy loads succeeds, silently, as a separate query. Disable OSIV and the same code throws a `LazyInitializationException` instead, which is easier to find.

**Nested N+1.** Orders have items, items have products. A loop over orders that loops over items and reads `item.getProduct().getName()` runs 1 query for orders, N for item collections, and up to M for products, where M is the number of distinct products. One endpoint can send thousands of statements.

**Eager to-one associations.** A `@ManyToOne` left at its JPA default (`EAGER`) is not joined by a JPQL or derived query. Hibernate loads it with secondary selects after the query, one per distinct foreign key. You get N+1 without any loop in your code. This is described under [[c8-eager-loading]].

**Mapping helpers and DTO constructors.** `OrderDto.from(order)` that reads `order.getCustomer().getName()` hides a lazy load inside a method that looks pure.

**`toString`, `equals` and `hashCode`** that read lazy fields, called while logging a list or adding entities to a `HashSet`.

**`Hibernate.initialize` in a loop.** It forces exactly the N extra statements the fix was meant to avoid.

## Detecting it

N+1 rarely shows up as an error. You find it by counting statements.

**SQL logging in development.** Set `logging.level.org.hibernate.SQL=debug` (and `org.hibernate.orm.jdbc.bind=trace` in Hibernate 6 for parameter values), or use a proxy such as p6spy that prints each executed statement. A block of near-identical selects that differ only in the bound id is the signature. See [[c8-debug-generated-sql]] and [[c8-sql-logging-p6spy]].

**Hibernate statistics.** With `spring.jpa.properties.hibernate.generate_statistics=true`, Hibernate logs per-session metrics including the number of JDBC statements prepared and executed, and exposes counters through `Statistics` (see [[c8-hibernate-statistics]]). A request that executes 200 statements is suspicious whatever the page does.

**Statement-count assertions in tests.** The most reliable protection is a test that fails when the count grows. With Hibernate statistics:

```java title="UserServiceTest.java (fragment)"
@Autowired EntityManagerFactory emf;

@Test
void summariesUseConstantNumberOfQueries() {
    Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
    stats.setStatisticsEnabled(true);
    stats.clear();

    userService.summaries();

    // fails if someone reintroduces per-user lazy loading
    assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(2);
}
```

Seed the test with more than a couple of parents, otherwise 1 + N and 2 look alike. Libraries built on datasource-proxy offer similar assertions at the JDBC level. See [[c8-nplus1-tests]].

**Application Performance Monitoring (APM) in production.** Tracing tools (OpenTelemetry-based agents and commercial APMs) record each SQL statement as a span under the HTTP request. A request with hundreds of short identical spans is N+1. Database-side views such as PostgreSQL's `pg_stat_statements` show one query shape with a very high call count and a tiny mean time.

> [!WARNING] Small test data hides N+1
> With three seeded users, an N+1 endpoint runs four queries and passes every functional test. Seed enough parents that a per-row query pattern is visible, and assert the statement count, not only the response.

## Fixing it

All fixes share one idea: **tell the data-access layer up front what the use case needs, so it can load it in a constant number of statements.** They differ in where that decision lives and what they cost.

### Fetch join

Add `join fetch` to the query so the association is loaded in the same statement:

```java title="UserRepository.java"
@Query("select u from User u left join fetch u.orders where u.status = :status")
List<User> findWithOrders(@Param("status") UserStatus status);
```

One statement, one round trip. Since Hibernate 6, duplicate parent entities caused by the join are removed automatically, so `distinct` is no longer needed for that purpose. The limits are pagination (Hibernate cannot apply `LIMIT` to rows that a collection join multiplied, so it paginates in memory and warns) and fetching several collections at once. Both are covered in [[c8-fetch-joins]].

### Entity graph

The declarative form of the same idea on a Spring Data method:

```java title="UserRepository.java"
@EntityGraph(attributePaths = "orders")
List<User> findByStatus(UserStatus status);
```

Spring Data turns the graph into a fetch plan for the derived query; it usually produces the same join. See [[c8-entity-graph]].

### Batch fetching

Keep the association lazy but load uninitialized associations in groups. With `@BatchSize(size = 25)` on the collection, or the global `hibernate.default_batch_fetch_size`, the first `getOrders()` call loads the orders of up to 25 users that are in the persistence context and still uninitialized, using one `where user_id in (...)` (or, in recent Hibernate 6 versions on PostgreSQL, a single array parameter). 100 users cost 1 + 4 statements, exactly as in the demo above. It needs no change to queries and works with pagination, which makes it a good global safety net. See [[c8-batch-fetch-size]].

### Subselect fetching

Hibernate's `@Fetch(FetchMode.SUBSELECT)` on a collection loads the collections of *all* parents from the original query in one extra statement, by repeating that query as a subquery. Always 1 + 1. See [[c8-subselect-fetch]].

### DTO projection

For read-only views, skip entities and ask the database for exactly the shape you need:

```java title="UserRepository.java"
@Query("""
    select new com.example.UserSummary(u.email, count(o))
    from User u left join u.orders o
    where u.status = :status
    group by u.id, u.email
    """)
List<UserSummary> summaries(@Param("status") UserStatus status);
```

One statement, and the database counts the orders instead of sending every order row to Java to be counted. There is no persistence context overhead and no lazy association to trip over. The cost is a query per view shape and no dirty checking, which a read view does not need. See [[c8-projections]].

### Choosing

| Fix | Statements for N parents | Pagination of parents | Where the decision lives | Best for |
|---|---|---|---|---|
| Fetch join | 1 | In-memory for collections | Query | Loading an aggregate for update or detail view |
| Entity graph | 1 | Same as fetch join | Repository method | The same, on derived queries |
| Batch fetching | 1 + ⌈N / size⌉ | Works | Mapping or global setting | Safety net, paged lists, deep graphs |
| Subselect | 1 + 1 per collection | Works, re-runs the query | Mapping | Many parents, all collections needed |
| DTO projection | 1 | Works | Query | Read-only lists and APIs |

A sensible default for a Spring Boot service is: enable `default_batch_fetch_size` globally, disable OSIV, use projections for list endpoints, and use fetch joins or entity graphs for detail views and for loading aggregates you will modify.

## Worked example: a nested N+1

An order history endpoint returns, for each order of a user, the order total and the product names of its items:

```java title="OrderHistoryService.java"
@Transactional(readOnly = true)
public List<OrderView> history(Long userId) {
    return orders.findByUserId(userId).stream()                 // 1 query
        .map(o -> new OrderView(
            o.getTotal(),
            o.getItems().stream()                               // 1 per order
                .map(i -> i.getProduct().getName())             // 1 per new product
                .toList()))
        .toList();
}
```

For a user with 40 orders, 3 items each, drawn from 60 distinct products, the statement count is 1 + 40 + up to 60 = 101. The persistence context helps a little — a product loaded once is not loaded again — but the shape is still linear in the data.

Fix one: fetch the graph in the query.

```java title="OrderRepository.java"
@Query("""
    select o from Order o
    left join fetch o.items i
    left join fetch i.product
    where o.user.id = :userId
    """)
List<Order> findHistory(@Param("userId") Long userId);
```

One statement returning 120 rows (one per item). Fix two: keep `findByUserId` and set `hibernate.default_batch_fetch_size=50`. Then the item collections load in one batch of 40, and the products in two batches (50 + 10): 1 + 1 + 2 = 4 statements, with no change to the service. Fix three, for a pure read endpoint: a projection query that selects `o.id, o.total, p.name` with joins and groups rows into `OrderView` objects in Java.

All three return the same data. The choice depends on whether the endpoint also needs entities (to modify them), whether the list is paginated, and how much the team wants fetching visible in each query.

## In real systems

N+1 is the most frequent cause of "the database is slow" reports in ORM-backed services, and usually the database is not slow at all: it is answering thousands of small queries per second, each in microseconds, while the application waits on round trips. Typical symptoms are endpoint latency growing with the size of a customer's data, connection pool exhaustion under load (each request holds a connection for longer), and a single query shape dominating `pg_stat_statements` call counts. See [[c8-production-query-spike]].

Teams that keep it under control treat statement count as a tested property: every non-trivial read endpoint has a test asserting its count, OSIV is disabled, list endpoints use projections, and `default_batch_fetch_size` is set so that anything that slips through degrades to a few statements instead of hundreds.

## Trade-offs and alternatives

Each fix moves cost somewhere. Fetch joins move it into wider result sets: one row per child, with the parent's columns repeated, and Cartesian products if you join several collections. Batch fetching keeps result sets narrow but still costs a few round trips and depends on what happens to be in the persistence context. Projections are the most efficient but give up the entity model. Over-fetching is the opposite failure: loading a full graph "just in case" spends memory and bandwidth on data the use case never reads. The goal is a constant, small number of statements that each return only what is needed.

## Common mistakes

- **Testing with tiny data.** 1 + 3 queries look harmless. Seed realistic counts and assert the statement count.
- **Fixing N+1 with `EAGER`.** It loads the association everywhere and, for JPQL queries, still uses secondary selects.
- **Calling `Hibernate.initialize` per element.** Still N queries.
- **Returning entities from controllers with OSIV on.** Serialization performs the N loads after your service code, where nobody looks.
- **Fetch-joining a collection and paginating.** Hibernate loads all matching rows and pages in memory. Page parent ids first, or use batch fetching.
- **Fetch-joining everything.** One huge join can be slower than a few batched queries and may hit `MultipleBagFetchException`.

## Interview perspective

**"What is the N+1 problem?"** Define it with numbers: one query for N parents, N more for a lazy association accessed per parent. Explain that the cost is round trips, not the queries' individual work, and that it grows with data.

**"How do you find it?"** SQL logging, Hibernate statistics, statement-count tests, APM traces and `pg_stat_statements`. Mention that small test data hides it.

**"How do you fix it?"** Name several fixes and when each fits: fetch join or entity graph for a detail view, batch fetching as a global safety net and for pagination, DTO projections for read-only lists, subselect fetching as a Hibernate-specific option. A strong answer points out the pagination limitation of collection fetch joins.

**Follow-ups:** "Can eager loading cause N+1?" (yes, JPQL queries load eager to-one associations with secondary selects). "What does `@BatchSize(size = 10)` do to 95 lazy collections?" (1 + 10 statements).

## Practice

1. A blog's home page lists 20 posts with author name and comment count. `Post.author` is `@ManyToOne` with no `fetch` attribute and `Post.comments` is a lazy list. Count the statements for `postRepository.findTop20ByOrderByCreatedAtDesc()` followed by rendering, then write the single projection query that replaces it.
2. Write a statement-count test for the order history endpoint above that fails before the fix and passes after it.
3. With `hibernate.default_batch_fetch_size=16`, how many statements does loading 100 users and touching every user's orders take? What about 16 users? 17?

```quiz
Q: A service loads 200 orders with a JPQL query, then reads `order.getCustomer().getName()` for each. The 200 orders belong to 50 customers and `customer` is lazy. Roughly how many statements run, without batch fetching?
- [ ] 2
- [ ] 201
- [x] 51
- [ ] 200
> One query loads the orders. Each distinct customer proxy initializes once; the persistence context returns the same instance for later orders of that customer, so there are 50 more statements, not 200. It is still N+1 in shape: the count grows with the number of distinct customers.
```

```quiz
Q: Which fix keeps database-level pagination of the parent list working while avoiding one query per parent?
- [ ] `left join fetch` on the collection with a `Pageable` parameter
- [x] Batch fetching with `@BatchSize` or `hibernate.default_batch_fetch_size`
- [ ] Changing the collection to `FetchType.EAGER`
- [ ] Calling `Hibernate.initialize` on each collection
> A collection fetch join multiplies rows, so Hibernate cannot apply `LIMIT` in SQL and pages in memory. Batch fetching leaves the paged query alone and loads the collections of the page's parents in a few `IN` queries. Eager loading and `initialize` still issue per-parent statements.
```

```quiz
Q: Why does an N+1 endpoint often look fine in development and fail in production?
- [ ] Production databases disable indexes
- [ ] Hibernate turns lazy loading off in development
- [x] The number of statements grows with data size, and development databases have little data and near-zero network latency
- [ ] Production uses a different SQL dialect
> Each extra query is cheap in isolation. With ten rows and a database on localhost, eleven queries take a few milliseconds. Thousands of rows over a real network multiply the round-trip cost, and concurrent requests multiply it again.
```

## Quick revision {#quick-revision}

- **N+1**: 1 query for N parents + N queries for a lazy association touched per parent.
- Caused by lazy loading inside loops, streams, mappers, templates and JSON serialization.
- Cost is round trips (~0.5–2 ms each on a network), so it grows linearly with data.
- Hidden forms: OSIV plus entity serialization, nested graphs, eager `@ManyToOne` with JPQL, `toString`, `Hibernate.initialize` in loops.
- Detect: SQL logging, Hibernate statistics, statement-count tests with realistic data, APM traces, `pg_stat_statements` call counts.
- Fixes: fetch join (1 statement), entity graph (1), batch fetching (1 + ⌈N/size⌉), subselect (1 + 1), DTO projection (1).
- Collection fetch join + pagination pages in memory; use batch fetching or page ids first.
- Default stance: OSIV off, global `default_batch_fetch_size`, projections for lists, fetch joins for detail views.

## Key takeaways {#key-takeaways}

- The N+1 problem is a loop of lazy loads: each access is correct, but the number of statements grows with the data.
- The expense is round trips, which is why it is invisible with small local data and severe in production.
- Count statements: in logs while developing and in tests that assert a fixed number.
- Fix it by declaring what the use case needs up front: fetch joins or entity graphs for full graphs, batch fetching as a safety net, projections for read-only views.
- Eager mappings and Open Session in View do not fix N+1; they hide where it happens.
