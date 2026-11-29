---
summary: Fetch joins let one query load an entity together with the lazy associations a use case needs, which is the main tool for preventing N+1 queries. You will learn how JOIN FETCH and entity graphs work, where they break down (pagination, multiple collections), and when batch or subselect fetching is the better tool.
difficulty: intermediate
minutes: 55
objectives:
  - Write JPQL fetch joins and explain the SQL and the deduplication Hibernate performs
  - Use @EntityGraph and named entity graphs to declare fetch plans on repository methods
  - Explain why collection fetch joins break pagination and apply the two-query fix
  - Configure batch fetching and subselect fetching and predict how many statements they run
  - Diagnose a MultipleBagFetchException and choose between splitting queries, sets and batching
---

## Introduction

The previous lessons left us with a tension. [[c8-lazy-loading|Lazy loading]] is the right default, because most use cases need only part of the object graph. But a use case that *does* need an association, and touches it for every element of a list, falls into the [[c8-nplus1|N+1 problem]]. Mapping the association `EAGER` would fix that one use case and slow down every other.

A **fetch join** resolves the tension. It keeps the association lazy in the mapping, and tells Hibernate, for one query only, "load this association in the same SQL statement as its owner". The query returns entities whose associations are already initialized, so touching them runs no further SQL and works even after the transaction ends.

```java title="UserRepository.java"
@Query("select u from User u left join fetch u.orders where u.id = :id")
Optional<User> findWithOrders(@Param("id") Long id);
```

This lesson covers fetch joins in JPQL and the Criteria API, then the related tools that solve the same problem in different ways: **entity graphs** (a declarative fetch plan), **batch fetching** (grouping lazy loads into `IN` queries), and **subselect fetching** (loading all collections from a query in one extra statement). It ends with the error you will hit when you fetch-join too much at once, `MultipleBagFetchException`.

## Before you start

- **Lazy loading and proxies** — what an uninitialized association is. See [[c8-lazy-loading]].
- **The N+1 problem** — the cost fetch joins remove. See [[c8-nplus1]].
- **SQL joins** — inner versus left joins and how a one-to-many join repeats parent rows. See [[c7-joins]], [[c7-left-join]] and [[c7-join-cardinality]].
- **JPQL and `@Query`** — writing queries against entities. See [[c8-jpql-vs-hql]] and [[c8-query-annotation]].
- **Pagination in SQL** — `LIMIT` and `OFFSET`. See [[c7-limit-offset-fetch]] and [[c8-pagination-sorting]].

## The intuition

A normal join in JPQL is a *filter and navigation* tool: `select u from User u join u.orders o where o.total > 100` finds users who have a large order, and returns users. Hibernate does not use the joined order rows for anything except the filter; `u.getOrders()` is still lazy afterwards.

A fetch join is a *loading* tool. `join fetch u.orders` says "while you are reading users, also read their orders from the joined rows and put them in each user's collection". The SQL is almost the same join. What changes is what Hibernate does with the result: it builds the `Order` entities and marks each user's collection as initialized.

## Fetch joins in JPQL

### Syntax and the SQL it produces

```java title="Fetch join forms"
// to-one: each order comes back with its customer loaded
select o from Order o join fetch o.customer

// optional to-one or collection: keep owners that have no match
select u from User u left join fetch u.orders

// several levels: orders, their items, and each item's product
select o from Order o
left join fetch o.items i
left join fetch i.product
where o.id = :id
```

`join fetch` is an inner join, so owners without a match disappear from the result. That is fine for a non-optional `@ManyToOne` but wrong for a collection that may be empty: a user with no orders would not be returned. Use **`left join fetch`** for collections and optional references unless dropping those owners is what you want.

For `select u from User u left join fetch u.orders where u.status = 'ACTIVE'`, Hibernate 6 generates SQL of this shape:

```sql
select u.id, u.email, u.status, o.user_id, o.id, o.total
from users u
left join orders o on o.user_id = u.id
where u.status = 'ACTIVE'
```

### Duplicate owners and DISTINCT

A one-to-many join returns one row per child. A user with three orders appears in three rows:

| u.id | u.email | o.id | o.total |
|---|---|---|---|
| 1 | ana@example.com | 10 | 25.00 |
| 1 | ana@example.com | 11 | 40.00 |
| 1 | ana@example.com | 12 | 15.00 |
| 2 | ben@example.com | null | null |

Hibernate uses the persistence context to map every row with `u.id = 1` to the same `User` instance, and adds orders 10, 11 and 12 to its collection. In **Hibernate 5**, the returned list still contained that instance three times, so you wrote `select distinct u` to deduplicate it (and `distinct` was also sent to SQL unless you set the `hibernate.query.passDistinctThrough` hint to `false`). **Since Hibernate 6**, duplicate root entities from a fetch join are removed automatically, and `distinct` is no longer needed for this. You will still see `distinct` in older code and articles; it is harmless but in Hibernate 6 it is passed to SQL, where it makes the database compare whole rows.

### Do not filter the fetched collection

The JPA specification does not allow an alias on a fetch-joined association to be used in conditions; Hibernate allows the alias but filtering on it is a trap:

```java title="Partial collection (wrong)"
select u from User u join fetch u.orders o where o.total > 100
```

This returns users whose collections contain *only* the orders over 100. Hibernate marks those collections as initialized, so `user.getOrders()` now lies about the user's data for the rest of the persistence context, and a cascade or orphan removal on that collection can act on the partial view. If you need to filter, filter with a separate non-fetch join or a subquery and fetch the full collection:

```java title="Filter separately, fetch in full"
select u from User u left join fetch u.orders
where exists (select 1 from Order o where o.user = u and o.total > 100)
```

Or query the orders themselves, or a DTO, rather than an entity with a doctored collection.

### Criteria API

The type-safe Criteria API expresses the same thing with `fetch`:

```java title="Criteria fetch join (fragment)"
CriteriaBuilder cb = em.getCriteriaBuilder();
CriteriaQuery<Order> cq = cb.createQuery(Order.class);
Root<Order> order = cq.from(Order.class);
Fetch<Order, OrderItem> items = order.fetch("items", JoinType.LEFT);
items.fetch("product", JoinType.LEFT);
cq.select(order).where(cb.equal(order.get("id"), orderId));

Order result = em.createQuery(cq).getSingleResult();
```

Spring Data [[c8-specifications]] can add fetches the same way inside `toPredicate`, but Spring also runs the specification for the count query of a `Page`, where a fetch is invalid; check `query.getResultType()` and only fetch when it is not `Long`.

### Fetch joins and pagination

This is the most important limitation. With a collection fetch join, a page of "10 users" is not 10 SQL rows: it is however many rows those 10 users' orders produce. A SQL `LIMIT 10` would cut a user's collection in half. Hibernate therefore refuses to apply the limit in SQL. It runs the query **without** a limit, loads every matching row, and pages in memory, logging a warning:

```output
HHH90003004: firstResult/maxResults specified with collection fetch; applying in memory
```

(The Hibernate 5 code was `HHH000104`.) On a table of a million users, a "page of 10" now loads a million users and all their orders. Setting `hibernate.query.fail_on_pagination_over_collection_fetch=true` turns the warning into an exception, which is a good default.

To-one fetch joins do not multiply rows, so pagination with `join fetch o.customer` is fine.

The standard fix is **two queries**: page the ids, then fetch the graph for those ids.

```java title="OrderRepository.java"
@Query(value = "select o.id from Order o where o.status = :status",
       countQuery = "select count(o) from Order o where o.status = :status")
Page<Long> findIdsByStatus(@Param("status") OrderStatus status, Pageable page);

@Query("select o from Order o left join fetch o.items where o.id in :ids")
List<Order> findWithItemsByIdIn(@Param("ids") List<Long> ids);
```

The first query uses a real SQL `LIMIT`. The second loads at most one page of orders with their items. Re-sort the second result by the first result's id order (the `in` list does not preserve it), or add the same `order by` to both. The alternative is to drop the fetch join and use [[c8-batch-fetch-size|batch fetching]], which leaves the paged query untouched.

When you use a fetch join with Spring Data `Page`, also give `@Query` an explicit `countQuery`. Spring derives the count query by rewriting yours, and `count` over a fetch join is invalid JPQL in many cases.

## @EntityGraph {#c8-entity-graph}

An **entity graph** is a fetch plan defined separately from the query text: a list of attributes (and sub-attributes) that should be loaded. JPA 2.1 introduced it so that the same query can be run with different fetch plans, and Spring Data JPA exposes it through the `@EntityGraph` annotation on repository methods. In practice it is the declarative equivalent of a fetch join.

### On a Spring Data repository

```java title="OrderRepository.java"
public interface OrderRepository extends JpaRepository<Order, Long> {

    // derived query + fetch plan: no JPQL to write
    @EntityGraph(attributePaths = {"customer", "items", "items.product"})
    Optional<Order> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = "customer")
    List<Order> findByStatus(OrderStatus status);
}
```

`attributePaths` uses dot notation for nested attributes, so `"items.product"` loads each item's product. Spring builds an ad-hoc `EntityGraph` and passes it to Hibernate as a query hint; Hibernate usually turns it into the same left joins a `left join fetch` would generate. That makes entity graphs especially handy for derived queries and for overriding inherited methods like `findAll`, where you have no JPQL to edit:

```java title="Overriding an inherited method"
@Override
@EntityGraph(attributePaths = "customer")
List<Order> findAll();
```

### Named entity graphs

A graph can be declared once on the entity and referenced by name:

```java title="Order.java"
@Entity
@NamedEntityGraph(
    name = "Order.detail",
    attributeNodes = {
        @NamedAttributeNode("customer"),
        @NamedAttributeNode(value = "items", subgraph = "items")
    },
    subgraphs = @NamedSubgraph(name = "items",
                               attributeNodes = @NamedAttributeNode("product")))
public class Order { ... }
```

```java title="OrderRepository.java"
@EntityGraph("Order.detail")
Optional<Order> findDetailById(Long id);
```

Named graphs are verbose, so most Spring code uses `attributePaths`. Named graphs earn their place when several repositories or plain `EntityManager` code share a plan.

### Fetch graph versus load graph

JPA defines two ways to apply a graph, passed as query hints:

| Hint | Spring `type` | Attributes in the graph | Attributes not in the graph |
|---|---|---|---|
| `jakarta.persistence.fetchgraph` | `EntityGraphType.FETCH` (default) | Loaded eagerly | Treated as lazy |
| `jakarta.persistence.loadgraph` | `EntityGraphType.LOAD` | Loaded eagerly | Use their mapped fetch type |

The difference only matters for attributes mapped `EAGER`. With a load graph, a mapped-eager `@ManyToOne` you did not list is still loaded. With a fetch graph, the specification says it is treated as lazy, but how far a provider honours that for to-one associations varies by Hibernate version, so do not rely on a fetch graph to make a mapped-eager association lazy. Map it lazy instead.

Without Spring, pass the graph yourself:

```java title="EntityManager with a graph (fragment)"
EntityGraph<?> graph = em.getEntityGraph("Order.detail");
Order order = em.find(Order.class, id,
                      Map.of("jakarta.persistence.fetchgraph", graph));

List<Order> paid = em.createQuery(
        "select o from Order o where o.status = :s", Order.class)
    .setParameter("s", OrderStatus.PAID)
    .setHint("jakarta.persistence.loadgraph", graph)
    .getResultList();
```

### What graphs do not change

An entity graph is applied through the same join mechanism as a fetch join, so it inherits the same limits: a graph containing a collection, combined with `Pageable`, paginates in memory; a graph with two bag collections throws `MultipleBagFetchException`. Choosing a graph instead of JPQL is a matter of style and reuse, not of performance.

> [!TIP] Name methods for their fetch plan
> `findWithItemsById` tells the reader, and the next developer, that this method loads items. A plain `findById` with a graph attached hides an expensive query behind an innocent name.

## Batch Fetching and default_batch_fetch_size {#c8-batch-fetch-size}

**Batch fetching** is a Hibernate optimisation for lazy loading. It does not change the query you write. Instead, when one lazy association is initialized, Hibernate looks in the persistence context for *other* uninitialized associations of the same kind and loads them all in the same statement. N lazy loads become ⌈N / batch size⌉ statements.

### Enabling it

Per collection or per entity type, with Hibernate's `@BatchSize`:

```java title="User.java and Customer.java"
@Entity
public class User {
    @OneToMany(mappedBy = "user")
    @BatchSize(size = 25)   // batches loads of User.orders collections
    private List<Order> orders = new ArrayList<>();
}

@Entity
@BatchSize(size = 25)       // batches proxy initialization of Customer
public class Customer { ... }
```

On a collection field, `@BatchSize` batches the loading of that collection role across owners. On the entity *class*, it batches the initialization of proxies of that entity, which is what you want for `@ManyToOne` targets.

Globally, for every lazy association and proxy:

```properties title="application.properties"
spring.jpa.properties.hibernate.default_batch_fetch_size=25
```

### What it does

With batch size 25, loading 100 users and touching each user's orders goes like this. The first `user1.getOrders().size()` call makes Hibernate collect up to 25 keys of `User.orders` collections that are in the persistence context and still uninitialized — user 1 plus the next 24 — and run:

```sql
select o.user_id, o.id, o.total from orders o
where o.user_id in (?, ?, ?, ... 25 parameters)
```

It distributes the rows into the 25 collections and marks them initialized. Touching user 2's orders runs nothing. Touching user 26's triggers the next batch. Total: 1 + 4 statements instead of 1 + 100.

The SQL form depends on version and dialect. Older Hibernate versions padded the `IN` list to a few fixed sizes so that statements could be cached; recent Hibernate 6 versions on databases with array support, such as PostgreSQL, bind the keys as one array parameter (`where o.user_id = any (?)`). The statement count is the same.

### Why it is a good default

Batch fetching has properties the other tools lack:

- **It works with pagination.** The paged query is untouched; the batch loads only the collections of the parents on that page.
- **It needs no query changes**, so it also protects code you did not write carefully: templates, mappers, serialization.
- **It handles deep and wide graphs** without a Cartesian product, because each association is loaded by its own narrow query.
- **It never loads more than the code touches.** A collection nobody touches is never loaded.

The costs are that it is never a single statement, and that what gets batched depends on what is in the persistence context, which makes the count less predictable than a fetch join. A batch size between roughly 10 and 100 is common; very large values produce long `IN` lists and may exceed database parameter limits on some systems.

> [!NOTE] A safety net, not a design
> Setting `default_batch_fetch_size` turns forgotten N+1 bugs into "N/25+1" bugs. Detail views and aggregates you load for modification still deserve an explicit fetch join or entity graph.

## SUBSELECT Fetching {#c8-subselect-fetch}

**Subselect fetching** is a Hibernate-specific fetch mode for collections. When the first collection of a given role is initialized, Hibernate loads that collection for *every* owner returned by the query that loaded the owners, in one extra statement, by re-running the original query as a subquery.

```java title="User.java"
@OneToMany(mappedBy = "user")
@Fetch(FetchMode.SUBSELECT)
private List<Order> orders = new ArrayList<>();
```

Suppose `select u from User u where u.status = 'ACTIVE'` returns 300 users. Touching the first user's orders runs:

```sql
select o.user_id, o.id, o.total from orders o
where o.user_id in (select u.id from users u where u.status = 'ACTIVE')
```

All 300 collections are initialized at once. Whatever N is, the cost is 1 + 1 statements per collection role.

Compared with the alternatives:

- Against **batch fetching**, it always uses one extra statement instead of ⌈N / size⌉, and it avoids long parameter lists. But it loads collections for *all* owners from the query, even ones the code never touches, and it re-executes the original query's conditions inside the subquery, which can be expensive if that query was complex.
- Against a **fetch join**, it avoids row multiplication and works when the owner query is paginated — though with pagination, check the generated subquery in your Hibernate version, because the subquery must respect the same page to avoid loading collections for owners outside it.
- It is configured in the mapping, so it applies to every query that loads those owners, and it is specific to Hibernate.

Subselect fetching is a niche tool. It fits screens that load a moderate number of parents and always need one collection for all of them. For most applications, a global batch size plus explicit fetch joins covers the same ground.

## MultipleBagFetchException {#c8-multiple-bag-fetch}

**`MultipleBagFetchException`** is the exception Hibernate throws when one query tries to fetch, by join, two or more collections that are **bags**. A bag is an unordered collection that allows duplicates; in Hibernate, a `List` (or `Collection`) mapped without `@OrderColumn` is a bag.

```java title="Post.java"
@Entity
public class Post {
    @OneToMany(mappedBy = "post")
    private List<Comment> comments = new ArrayList<>();

    @ManyToMany
    private List<Tag> tags = new ArrayList<>();
}
```

```java title="Fails when the query is created"
select p from Post p left join fetch p.comments left join fetch p.tags
```

```output
org.hibernate.loader.MultipleBagFetchException: cannot simultaneously fetch
multiple bags: [com.example.Post.comments, com.example.Post.tags]
```

(In Hibernate 6 it arrives wrapped in an `IllegalArgumentException` from `createQuery`, or as Spring's `InvalidDataAccessApiUsageException`. The same happens with an entity graph listing both collections, or with two `EAGER` bags.)

### Why Hibernate refuses

Joining two collections from the same parent produces their **Cartesian product**. A post with 3 comments and 2 tags yields 3 × 2 = 6 rows:

| p.id | comment | tag |
|---|---|---|
| 1 | c1 | java |
| 1 | c1 | sql |
| 1 | c2 | java |
| 1 | c2 | sql |
| 1 | c3 | java |
| 1 | c3 | sql |

Every comment appears twice and every tag three times. A `Set` could discard the repeats, because its elements are unique. A `List` with `@OrderColumn` could use the index column to put each element in its slot. A bag has neither: duplicates are legal in a bag, so Hibernate cannot tell a genuine duplicate from a join artefact, and it would build `comments` with six entries. Rather than return wrong data, it refuses.

### Fixes

**Split into one query per collection.** This is usually the best fix. Fetch the first collection in one query, then fetch the second for the same posts in a second query, inside the same transaction. Both queries return the same `Post` instances from the persistence context, so the second one fills in the other collection:

```java title="PostRepository.java"
@Query("select p from Post p left join fetch p.comments where p.id in :ids")
List<Post> findWithComments(@Param("ids") List<Long> ids);

@Query("select p from Post p left join fetch p.tags where p in :posts")
List<Post> findWithTags(@Param("posts") List<Post> posts);
```

```java title="PostService.java"
@Transactional(readOnly = true)
public List<Post> postsWithCommentsAndTags(List<Long> ids) {
    List<Post> posts = postRepository.findWithComments(ids);
    postRepository.findWithTags(posts); // same instances, tags now initialized
    return posts;
}
```

Two statements, each returning rows proportional to one collection — 3 + 2 rows for the post above instead of 6. The gap grows fast: 50 comments and 20 tags is 70 rows versus 1,000.

**Change one collection to a `Set`.** Hibernate allows fetching a bag and sets together, or several sets. The exception goes away, but the Cartesian product does not: the SQL still returns 3 × 2 rows, and Hibernate deduplicates in memory. For small collections that is acceptable; for large ones it is the performance problem the exception was protecting you from. Sets of entities also require correct [[c8-equals-hashcode|equals and hashCode]].

**Add `@OrderColumn`.** That turns the `List` into an indexed list, which Hibernate can fetch alongside others. It requires an extra column in the table and still produces the Cartesian product.

**Use batch fetching for the second collection.** Fetch-join one collection and let `@BatchSize` or `default_batch_fetch_size` load the other lazily in a few statements.

> [!MISTAKE] Switching every List to Set to silence the exception
> It compiles and the error disappears, but a query that fetches three collections of 100 elements each now returns a million rows per parent. Split the queries instead.

## Worked example: an order detail page

An order detail page shows the order, its customer, each item with its product name, and the order's payment attempts. The entities: `Order` has `@ManyToOne(fetch = LAZY) Customer customer`, `List<OrderItem> items`, and `List<Payment> payments`; `OrderItem` has `@ManyToOne(fetch = LAZY) Product product`.

A first attempt fetches everything:

```java title="Attempt 1"
@EntityGraph(attributePaths = {"customer", "items", "items.product", "payments"})
Optional<Order> findDetailById(Long id);
```

It throws `MultipleBagFetchException`: `items` and `payments` are both bags. Splitting by collection:

```java title="OrderRepository.java"
@Query("""
    select o from Order o
    join fetch o.customer
    left join fetch o.items i
    left join fetch i.product
    where o.id = :id
    """)
Optional<Order> findWithItems(@Param("id") Long id);

@Query("select o from Order o left join fetch o.payments where o.id = :id")
Optional<Order> findWithPayments(@Param("id") Long id);
```

```java title="OrderService.java"
@Transactional(readOnly = true)
public OrderDetail detail(Long id) {
    Order order = orders.findWithItems(id).orElseThrow();
    orders.findWithPayments(id);   // fills order.payments on the same instance
    return OrderDetail.from(order); // no lazy loads left to trigger
}
```

For an order with 5 items and 2 payments, the first statement returns 5 rows (customer and product are to-one, so they do not multiply), and the second returns 2 rows. Two statements, 7 rows. The single combined join, had Hibernate allowed it, would have returned 5 × 2 = 10 rows; with 50 items and 10 payment attempts, 500 rows against 60. With `spring.jpa.open-in-view=false`, any lazy association `OrderDetail.from` touches that is not fetched will throw during tests, which keeps the fetch plan honest.

## In real systems

Teams typically combine the tools rather than picking one. A common setup for a Spring Boot 3 service:

- All associations mapped lazy; OSIV disabled.
- `hibernate.default_batch_fetch_size` set globally (often 16–100) as a safety net.
- Detail views and aggregates loaded for modification use fetch joins or `@EntityGraph`, with method names that say what they fetch.
- Paged list endpoints never fetch-join collections; they rely on batch fetching or on DTO [[c8-projections]].
- `hibernate.query.fail_on_pagination_over_collection_fetch=true`, so in-memory pagination fails in tests rather than in production.
- Statement-count tests on important endpoints ([[c8-nplus1-tests]]).

## Trade-offs and alternatives

| Tool | Statements | Rows returned | Pagination | Configured in |
|---|---|---|---|---|
| Fetch join / entity graph | 1 | Parent × children (× more for several collections) | Collections page in memory | Query or repository method |
| Split fetch joins | 1 per collection | Sum of the collections | Use with an id page | Query |
| Batch fetching | 1 + ⌈N / size⌉ per association | Only what is touched | Works | Mapping or global setting |
| Subselect fetching | 1 + 1 per collection | All children of all owners | Check generated SQL | Mapping (Hibernate only) |
| DTO projection | 1 | Exactly the selected columns | Works | Query |

Fetch joins give the fewest round trips and the most predictable behaviour for one entity or a small set. They become expensive when the joined collections are large or numerous, because rows multiply. Batch fetching trades a few extra round trips for narrow result sets and compatibility with everything. Projections avoid the question altogether for read-only data.

## Common mistakes

- **Inner `join fetch` on an optional collection** drops parents with no children. Use `left join fetch`.
- **Filtering on a fetched collection's alias** gives partial collections that Hibernate treats as complete.
- **Collection fetch join with `Pageable`** loads everything and pages in memory. Page ids first, or use batch fetching.
- **No `countQuery` for a paged `@Query` with fetch joins.** The derived count query can be invalid.
- **Making every collection a `Set`** to avoid `MultipleBagFetchException`, which keeps the Cartesian product.
- **Assuming an entity graph is cheaper than JPQL.** It produces the same joins.
- **Writing `distinct` everywhere in Hibernate 6.** It is no longer needed for deduplication, and it is sent to SQL.

## Interview perspective

**"How do you fix N+1 in JPA?"** Start with fetch joins and `@EntityGraph`, explain the SQL and deduplication, then show depth by naming the limits: pagination with collection fetches, Cartesian products and `MultipleBagFetchException`. Offer batch fetching and projections as the answers to those limits.

**"Why does Hibernate throw `MultipleBagFetchException`?"** Joining two collections gives a Cartesian product; bags allow duplicates and have no index, so Hibernate cannot reconstruct them correctly. The best fix is one query per collection in the same persistence context.

**"Fetch join versus entity graph?"** Same mechanism and limits; graphs are declarative, reusable and work on derived queries; JPQL is explicit and can express conditions.

**Follow-ups:** "What changed about `distinct` in Hibernate 6?" "What does `@BatchSize` on the entity class do, versus on a collection?" "How would you page orders with their items?"

## Practice

1. Write the two-query version of "page 3 of active users, 20 per page, each with their orders", including the count query, and explain how you keep the second result in the first result's order.
2. A `Course` has `List<Lesson> lessons` and `List<Student> students`. Write the queries and service method to load one course with both collections without `MultipleBagFetchException` or a Cartesian product. How many rows does each statement return for 12 lessons and 300 students?
3. With `default_batch_fetch_size=20`, a page of 50 orders is loaded and the template reads each order's customer (35 distinct customers) and each order's items. How many statements run in total?

```quiz
Q: In Hibernate 6, `select u from User u left join fetch u.orders` runs against 2 users with 3 and 0 orders. How many `User` objects does the result list contain?
- [ ] 4, one per SQL row
- [ ] 3, because the user with no orders is dropped
- [x] 2, because Hibernate 6 removes duplicate root entities from fetch joins
- [ ] 1, because left joins return only matched rows
> The SQL returns 4 rows: three for the first user and one with null order columns for the second. Hibernate maps repeated rows to the same instance, and since Hibernate 6 it also deduplicates the returned list, so `distinct` is not needed. An inner `join fetch` would have dropped the second user.
```

```quiz
Q: Why does a fetch join on a collection combined with `setMaxResults(10)` load far more than 10 owners from the database?
- [ ] Hibernate ignores `setMaxResults` for all JPQL queries
- [x] A SQL limit counts joined rows, which would cut collections short, so Hibernate drops the limit and pages in memory
- [ ] The database cannot combine `LIMIT` with `LEFT JOIN`
- [ ] Fetch joins always load the whole table
> Each owner appears in as many rows as it has children, so `LIMIT 10` would return a partial collection for the last owner. Hibernate runs the query without the limit, logs HHH90003004, and applies the page in memory. Paging ids first or batch fetching avoids it.
```

```quiz
Q: A query fetch-joins `Post.comments` and `Post.tags`, both `List` without `@OrderColumn`. What is the best fix?
- [ ] Change both to `Set` so the exception goes away
- [ ] Mark both collections `EAGER`
- [x] Fetch each collection in its own query within the same transaction
- [ ] Add `distinct` to the query
> Hibernate refuses because joining two bags produces a Cartesian product it cannot untangle. Sets avoid the exception but keep the multiplied rows. Two queries against the same persistence context initialize both collections on the same instances with rows proportional to each collection.
```

```quiz
Q: With `@BatchSize(size = 10)` on `User.orders`, a query loads 35 users and the code reads every user's orders. How many statements run?
- [ ] 2
- [x] 5
- [ ] 36
- [ ] 4
> One statement loads the users. The orders load in batches of up to 10 collections each: ⌈35 / 10⌉ = 4 more statements, for 5 in total.
```

## Quick revision {#quick-revision}

- `join fetch` loads an association in the same statement for one query; mapping stays lazy. Use `left join fetch` for collections and optional references.
- Hibernate 6 deduplicates root entities from fetch joins; `distinct` is not needed (it was in Hibernate 5).
- Never filter on a fetched collection's alias: partial collections are treated as complete.
- Collection fetch join + pagination: no SQL limit, in-memory paging, warning HHH90003004. Page ids, then fetch by id; set `fail_on_pagination_over_collection_fetch=true`. Give paged `@Query` a `countQuery`.
- `@EntityGraph(attributePaths = {...})` is the declarative fetch join; named graphs via `@NamedEntityGraph`. Fetch graph: unlisted attributes lazy; load graph: unlisted use mapping. Same limits as fetch joins.
- Batch fetching (`@BatchSize`, `hibernate.default_batch_fetch_size`): 1 + ⌈N/size⌉, works with pagination, good global safety net. On a class it batches proxies; on a collection, that collection role.
- `@Fetch(FetchMode.SUBSELECT)`: 1 + 1 per collection role via the original query as a subquery; loads for all owners.
- `MultipleBagFetchException`: two bags (`List` without `@OrderColumn`) fetched by join. Cartesian product. Best fix: one query per collection; `Set`/`@OrderColumn` remove the error but keep the product.

## Key takeaways {#key-takeaways}

- Fetch joins and entity graphs are how a use case declares the slice of the object graph it needs, while the mapping stays lazy.
- They give one round trip, but rows multiply with collections, which breaks SQL pagination and makes multiple collections expensive or impossible.
- Fetch one collection per query, page ids before fetching graphs, and never filter a fetched collection.
- Batch fetching is the general-purpose safety net: a few statements, narrow results, compatible with pagination.
- Subselect fetching is a Hibernate-specific option that loads one collection for all owners in a single extra statement.
- `MultipleBagFetchException` is protecting you from a Cartesian product; split the query rather than silencing it with sets.
