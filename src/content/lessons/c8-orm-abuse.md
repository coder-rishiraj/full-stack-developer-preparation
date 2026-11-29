---
summary: JPA and Hibernate are excellent at loading an aggregate, changing it and writing it back, and poor at almost everything people force them to do beyond that. You will learn the boundaries that keep ORM use healthy — DTOs at the API, small aggregates, a deliberate domain style, no entity serialization, OSIV turned off — and when to drop to native SQL or JDBC instead.
difficulty: advanced
minutes: 75
objectives:
  - Explain why returning entities from an API couples clients to the schema and triggers lazy loading, and design DTO boundaries instead
  - Draw aggregate boundaries that decide which associations to map, cascade and load together
  - Compare transaction script and rich domain model styles and choose one for a given use case
  - Diagnose Jackson serialization failures on entities and fix them at the boundary rather than with annotations on entities
  - Justify disabling Open Session in View in production and describe what must change when you do
  - Choose between JPQL, native SQL and JDBC for reporting, bulk writes and database-specific features
---

## Introduction

An Object-Relational Mapper (ORM) such as Hibernate maps rows to Java objects and back. Used for what it is good at — load a small group of related objects, change them in memory, let Hibernate write the difference — it removes a large amount of repetitive code. Used as a universal database layer, it produces the systems that give ORMs their reputation: an endpoint that runs 400 queries, a JSON response that leaks password hashes, a nightly import that takes six hours, a "simple" delete that removes half a product catalogue through cascades.

None of those are bugs in Hibernate. They are **ORM abuse**: asking the ORM to do jobs it was not designed for, or letting its objects leak into places where its rules no longer hold. The common thread is missing boundaries — between the persistence model and the API, between one aggregate and another, between the transaction and the web request, and between the ORM and plain SQL.

This lesson goes through those boundaries one by one. Each section names the abuse, shows what actually happens at runtime, and gives the disciplined alternative.

## Before you start

- **Lazy loading and N+1** — why touching an association can run SQL. See [[c8-lazy-loading]] and [[c8-nplus1]].
- **Transactions and the persistence context** — what is managed, when it is flushed, when it closes. See [[c8-transactions]] and [[c8-persistence-context]].
- **Open Session in View** — the mechanism itself. See [[c8-open-session-in-view]].
- **Projections** — selecting DTOs instead of entities. See [[c8-projections]].
- **REST controllers and Jackson** — how Spring turns return values into JSON. See [[c6-rest-controllers]] and [[c6-jackson-binding]].

Examples target Spring Boot 3, Hibernate 6, Jackson 2.x and PostgreSQL 16. They need a database and were not run for this page; the SQL shown is what Hibernate 6 emits for these mappings.

## The intuition

Think of entities as the internal stock records of a warehouse. They are detailed, connected to each other, and kept accurate by staff who follow procedures (the persistence context, transactions, cascades). Customers never see those records. They receive a packing slip — a short document produced for them, listing exactly what they ordered. If you hand customers the stock records instead, they see things they should not, they come to depend on the record format, and every time they look at a reference to another shelf, a member of staff has to run and fetch it.

DTOs are the packing slips. Aggregates are the rules for which records are filed together. OSIV is leaving the warehouse door open after closing time. Native SQL is the forklift you use when you need to move ten thousand pallets rather than pick one parcel.

## DTO Boundaries and Entity Exposure {#c8-dto-boundaries}

A **DTO (Data Transfer Object)** is a plain object shaped for one consumer — an API response, a message, a report row — and carrying only the data that consumer needs. A **DTO boundary** is the rule that entities stay inside the service layer and only DTOs cross into controllers, message producers or other modules. **Entity exposure** is the opposite: returning `@Entity` objects from controllers or putting them in messages.

The tempting version is short:

```java title="Entity exposure"
@RestController
class OrderController {
    private final OrderRepository orders;
    OrderController(OrderRepository orders) { this.orders = orders; }

    @GetMapping("/orders/{id}")
    Order get(@PathVariable Long id) {
        return orders.findById(id).orElseThrow();
    }
}
```

Four separate problems hide in that method.

**The schema becomes the API.** Every field of `Order` is serialized, including ones added later for internal reasons. Rename a column-backed field and every client breaks. Add `internalNotes` and it is public. Sensitive fields such as a customer's `passwordHash` reachable through `order.customer` are one association away from a response.

**Serialization triggers lazy loading.** Jackson calls every getter. Each lazy association it touches either runs a query (if a session is still open, see [[c8-osiv-production-tradeoff]]) or throws `LazyInitializationException` (if not). A list endpoint of 50 orders, each with a lazy customer and lazy items, runs 1 + 50 + 50 queries during JSON writing, outside any code you can see.

**Bidirectional associations recurse.** `Order.items → OrderItem.order → Order.items → ...` makes Jackson loop until the stack overflows (see [[c8-entity-serialization]]).

**Input binding writes to managed state.** Accepting an entity as a `@RequestBody` lets a client set any field, including `id`, `status` or `version` — a **mass assignment** vulnerability.

The disciplined version reads exactly the data needed inside the transaction and returns an immutable DTO:

```java title="OrderResponse.java"
public record OrderResponse(Long id, String customerEmail, BigDecimal total,
                            List<Line> lines) {
    public record Line(String sku, int quantity) {}
}
```

```java title="OrderQueryService.java"
@Service
public class OrderQueryService {
    private final EntityManager em;
    public OrderQueryService(EntityManager em) { this.em = em; }

    @Transactional(readOnly = true)
    public OrderResponse get(Long id) {
        Order o = em.createQuery("""
                select o from Order o
                join fetch o.customer
                join fetch o.items
                where o.id = :id""", Order.class)
            .setParameter("id", id)
            .getSingleResult();

        return new OrderResponse(o.getId(), o.getCustomer().getEmail(), o.getTotal(),
            o.getItems().stream()
                .map(i -> new OrderResponse.Line(i.getSku(), i.getQuantity()))
                .toList());
    }
}
```

The fetch plan is visible in one place (one SQL statement with two joins), the mapping happens while the persistence context is open, and the controller receives a value that cannot lazy-load anything. For read-only lists, skip entities entirely with a **constructor projection** — `select new com.shop.OrderSummary(o.id, c.email, o.total) from Order o join o.customer c` — which selects only three columns and creates no managed entities to track.

Inputs get the same treatment: a `CreateOrderRequest` record with validation annotations, mapped explicitly onto a new or loaded entity by the service, so the client controls only the fields you chose.

### Cost and how to keep it low

DTOs add classes and mapping code. Records make them a few lines each; mapping libraries such as MapStruct generate the conversion code at compile time. The real cost is small compared with an API that cannot change without breaking clients. A practical rule many teams adopt as a written decision: *entities never leave the service layer*.

> [!INTERVIEW] "Why not just return the entity with @JsonIgnore on the bad fields?"
> Because it keeps the API coupled to the schema, leaves lazy loading happening during serialization, and spreads web concerns across the persistence model. Every new field is public by default. A DTO makes the response an explicit, versionable contract and moves the fetch plan into the service.

## Aggregate Boundaries {#c8-aggregate-boundaries}

An **aggregate** is a cluster of objects treated as one unit for changes, with one entry point called the **aggregate root**. The idea comes from Domain-Driven Design: an `Order` with its `OrderLine`s is an aggregate; code outside changes lines only through `Order`, and the order and its lines are loaded, validated and saved together. A `Customer` or a `Product` is a *different* aggregate that the order merely refers to.

For JPA this is not philosophy; it answers the most practical mapping questions. Which associations should be mapped as object references? Which should cascade? Which can safely be loaded together? Without aggregate boundaries, the default is to map every foreign key as an association, and the model becomes one connected graph in which loading anything can reach everything.

**Inside an aggregate**, map the association, cascade from root to children, and remove orphans: the children's lifecycle belongs to the root.

```java title="Order.java — aggregate root"
@Entity
@Table(name = "orders")
public class Order {
    @Id @GeneratedValue private Long id;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderLine> lines = new ArrayList<>();

    @Column(name = "customer_id", nullable = false)
    private Long customerId;          // reference another aggregate by id

    @Version private long version;    // concurrency control for the whole aggregate

    public void addLine(String sku, int qty, BigDecimal price) {
        if (qty <= 0) throw new IllegalArgumentException("quantity must be positive");
        lines.add(new OrderLine(this, sku, qty, price));
    }
}
```

**Between aggregates**, either map a plain id, as `customerId` above, or a `@ManyToOne(fetch = LAZY)` with *no* cascade. Never cascade `REMOVE` or `PERSIST` across an aggregate boundary: a cascade from `Product` to its `Category` that includes `REMOVE` is how deleting one product deletes the category and, by cascade, every product in it. When a write needs another aggregate only as a foreign key, use `em.getReference(Customer.class, id)` — it returns a proxy without a `SELECT`.

The boundaries also give natural rules for the rest of the system:

- **One aggregate per transaction** is the default for writes. Changing several aggregates in one transaction widens lock scope and couples modules; if you need it, it is a sign the boundary or the process should be reconsidered (domain events, see [[c8-domain-events]], are a common alternative).
- **The root holds the `@Version`.** Optimistic locking on the root means any change to the aggregate conflicts with any concurrent change to the same aggregate (see [[c8-optimistic-locking]]). Hibernate increments the root's version when owned collections change; changes made directly on child entities may need `LockModeType.OPTIMISTIC_FORCE_INCREMENT` on the root.
- **Keep aggregates small.** A `Customer` aggregate that includes every order the customer ever placed must load, lock and version thousands of rows to change an email address.

The classic abuse is the **god entity**: twenty associations, `cascade = ALL` on most, `EAGER` on several. Loading it pulls large parts of the database; saving it walks a graph nobody fully understands. The fix is to split it along aggregate lines and replace cross-aggregate object references with ids or uncascaded lazy references.

> [!MISTAKE] Mapping every foreign key as a bidirectional association
> A `@OneToMany List<Order> orders` on `Customer` looks convenient. It makes `Customer` a gateway to all orders, invites `customer.getOrders().size()` (loading every order to count them), and must be kept in sync on both sides. Map the side you need, usually `Order → Customer`, and query orders by customer when required.

## Transaction Script vs Rich Domain {#c8-transaction-script-vs-rich-domain}

There are two common ways to organise business logic around JPA entities. In a **transaction script**, each use case is a service method that loads data, makes decisions, and sets fields; entities are mostly data holders with getters and setters. In a **rich domain model**, entities carry behaviour: they expose intention-revealing methods that enforce their own rules, and services orchestrate — load the aggregate, call a method, return.

The same use case, cancelling an order, in both styles:

```java title="Transaction script"
@Transactional
public void cancel(Long orderId) {
    Order o = orders.findById(orderId).orElseThrow();
    if (o.getStatus() == Status.SHIPPED) {
        throw new IllegalStateException("already shipped");
    }
    o.setStatus(Status.CANCELLED);
    o.setCancelledAt(Instant.now());
}
```

```java title="Rich domain model"
// in Order
public void cancel(Clock clock) {
    if (status == Status.SHIPPED) throw new IllegalStateException("already shipped");
    status = Status.CANCELLED;
    cancelledAt = clock.instant();
}

// in the service
@Transactional
public void cancel(Long orderId) {
    orders.findById(orderId).orElseThrow().cancel(clock);
}
```

Both rely on dirty checking (see [[c8-dirty-checking]]): no `save` call is needed because the entity is managed, and Hibernate writes the `UPDATE` at commit.

The difference shows up as the codebase grows. In the transaction-script version, nothing stops another service from calling `setStatus(CANCELLED)` on a shipped order; the rule lives in one method and must be repeated or remembered elsewhere. In the rich version, `Order` has no status setter, so the only way to cancel is through the method that checks the rule. Invariants are protected where the data lives, and they are unit-testable without Spring or a database — `new Order(...)`, `cancel(fixedClock)`, assert.

Neither style is an abuse in itself. The abuse is the mismatch:

- **Anaemic entities with complex rules.** When many services mutate the same entity through setters, rules drift apart and bugs appear as "impossible" states in the database.
- **Rich entities doing infrastructure work.** An entity method that calls a repository, sends an email or makes an HTTP request mixes persistence lifecycle with side effects, cannot be unit-tested, and may run during flush. Keep entity behaviour to state changes and invariants; let services do I/O.
- **Rich behaviour that walks lazy associations.** `customer.totalSpent()` that iterates `orders` loads every order. Behaviour should stay inside the aggregate it belongs to.

### Choosing

| Use case | Better fit |
|---|---|
| CRUD screens, simple admin tools | Transaction script — little logic to protect |
| Core domain with lifecycle rules (orders, payments, bookings) | Rich domain model on small aggregates |
| Reporting and reads | Neither — projections or SQL returning DTOs |
| Bulk operations | Neither — set-based SQL (see [[c8-when-to-use-native-sql]]) |

JPA puts a few constraints on rich entities: a no-argument constructor (it may be `protected`), non-final classes and methods if lazy proxies are needed, and fields Hibernate can set. None prevents encapsulation: field access with no public setters works fine (see [[c8-entity-requirements]]).

## Jackson Serialization of Entities {#c8-entity-serialization}

**Jackson** is the JSON library Spring MVC uses to turn controller return values into response bodies. It serializes an object by discovering its properties — normally its getters — and writing each one, recursively. Pointing it at a JPA entity breaks in several predictable ways, because an entity is not a plain object: it may be a Hibernate proxy, its collections are Hibernate's persistent collections, and its associations point back at each other.

**Infinite recursion.** With a bidirectional association, serializing an `Order` writes its `items`, each item writes its `order`, which writes its `items` again. Jackson eventually fails with a `JsonMappingException` reporting infinite recursion, wrapping a `StackOverflowError`.

**Lazy loading during serialization.** Calling `getCustomer().getEmail()` on an uninitialised proxy runs a query if a session is open, or throws `LazyInitializationException` if it is not. Which one you get depends on whether OSIV is enabled — so the same code behaves differently with one property changed.

**Proxy internals.** A lazy `@ManyToOne` that has not been loaded is a Hibernate-generated subclass. Jackson sees extra properties such as `hibernateLazyInitializer` and fails with "No serializer found for class ... ByteBuddyInterceptor" unless configured otherwise.

**Exposure and drift.** Everything with a getter goes out, as discussed in [[c8-dto-boundaries]].

The internet's usual fixes are annotations on the entity:

| Annotation fix | What it does | Why it is a patch |
|---|---|---|
| `@JsonManagedReference` / `@JsonBackReference` | Writes one side of a bidirectional link, skips the other | Response shape now depends on mapping direction |
| `@JsonIgnore` | Drops a property | Must be remembered for every new sensitive field |
| `@JsonIgnoreProperties({"hibernateLazyInitializer"})` | Hides proxy internals | Lazy loading still happens or fails underneath |
| `jackson-datatype-hibernate` module | Writes uninitialised lazy associations as `null` (or ids) | Clients cannot tell "absent" from "not loaded" |

Each one fixes a symptom while keeping the web layer coupled to the persistence model, and they conflict: the annotations that suit one endpoint's response are wrong for another endpoint that needs the other side of the relation.

The fix that removes the whole category of problems is not serializing entities: map to a DTO inside the transaction, as in [[c8-dto-boundaries]]. A DTO is a plain record, so there are no proxies, no persistent collections and no back-references, and its shape is exactly the response you designed.

Two related traps belong here. **`toString()`** generated by Lombok's `@Data` or `@ToString` on entities walks associations the same way Jackson does — it can trigger lazy loads in a log line or recurse forever (see [[c8-to-string-lazy-trap]]). And **Lombok `@Data`** also generates `equals`/`hashCode` over all fields, including mutable collections and the generated id, which breaks `HashSet` membership after persist (see [[c8-equals-hashcode]]). Keep entities free of generated `toString`, `equals` and `hashCode` that touch associations.

> [!WARNING] Messages and caches too
> The same rules apply when an entity is written to Kafka, Redis or an HTTP client call: the serializer walks the graph, triggers lazy loading and freezes the schema into a contract. Send DTOs or events designed for the consumer.

## OSIV Production Trade-off {#c8-osiv-production-tradeoff}

**Open Session in View (OSIV)** keeps the JPA `EntityManager` open for the whole HTTP request, including view rendering and JSON serialization, rather than only for the duration of the service's transaction. Spring Boot enables it by default for web applications through `OpenEntityManagerInViewInterceptor` and logs a warning at startup that says so and points to `spring.jpa.open-in-view`. The mechanism is explained in [[c8-open-session-in-view]]; this section is about the production decision.

OSIV exists to make one thing work: lazy associations touched after the service has returned, typically by a template engine or by Jackson. Without it, those touches throw `LazyInitializationException`. With it, they quietly run queries.

That "quietly" is the problem. Consider a list endpoint returning 50 orders as entities:

```mermaid title="One request with OSIV enabled"
sequenceDiagram
  participant C as Client
  participant I as OSIV interceptor
  participant S as Service @Transactional
  participant J as Jackson
  participant DB as PostgreSQL
  C->>I: GET /orders
  I->>I: open EntityManager
  S->>DB: select orders (1 query, transaction)
  S-->>I: List of Order, transaction committed
  J->>DB: select customer (x50, auto-commit)
  J->>DB: select items (x50, auto-commit)
  I->>I: close EntityManager
  I-->>C: JSON
```

The costs in production:

- **Hidden N+1.** The extra 100 queries run in serialization, outside the service code and its tests. Nobody chose them; profiling shows them as unattributed SQL.
- **Connections held longer.** With Spring's `JpaTransactionManager`, the `EntityManager` opened by the interceptor obtains a connection when first needed and typically keeps it until the request ends, including time spent writing the response to a slow client. Under load, the pool (often 10 connections by default in HikariCP) runs out sooner and requests start timing out (see [[c8-connection-leak-symptoms]]).
- **Queries outside transactions.** Lazy loads after the transaction committed run in auto-commit mode, each its own transaction, so they can observe data from a different moment than the main query.
- **Blurred layering.** The service no longer defines what data a request needs; the view does, implicitly.

What OSIV buys is convenience during early development. That is why the common production recommendation is `spring.jpa.open-in-view=false`, set at the start of a project.

### Turning it off in an existing system

Turning it off in a mature codebase converts hidden queries into `LazyInitializationException`s — which is useful, because each exception marks an unplanned query. The migration path:

1. Set `spring.jpa.open-in-view=false` in a test or staging environment and run the integration tests and key user journeys.
2. For each failure, move the data access into the service: a fetch join, an entity graph or a DTO projection that loads what the endpoint needs (see [[c8-fetch-joins]] and [[c8-entity-graph]]).
3. Return DTOs from services so controllers and serializers cannot reach lazy state.
4. Add query-count tests on the fixed endpoints so the plan stays explicit (see [[c8-nplus1-tests]]).

Do not "fix" the exceptions by switching associations to `EAGER` or by enabling `hibernate.enable_lazy_load_no_trans`. Eager fetching loads the association on every query of that entity, and the no-trans setting opens a temporary session and connection for every lazy touch — the N+1 is still there, only now with more connections.

> [!IMPORTANT] Server-side rendering is not an exception
> Templates that need related data should receive a view model prepared by the service, exactly as JSON endpoints receive DTOs. OSIV makes templates feel simpler while moving query decisions into markup.

## When to Use Native SQL or JDBC {#c8-when-to-use-native-sql}

JPA is a tool for working with aggregates: load a few objects, change them, write the changes. Many database jobs are not like that. **Native SQL** (via `@Query(nativeQuery = true)` or `em.createNativeQuery`) and **plain JDBC** (via `JdbcTemplate`, `JdbcClient` or a SQL-first library such as jOOQ) are the right tools for set-based work, reporting, bulk loading and database-specific features. Using entities for these jobs is the last major ORM abuse.

**Reporting and analytics.** "Revenue per region per month for the last year" is an aggregation over many rows. Loading entities and summing in Java moves every row across the network, materialises objects, and tracks them in the persistence context. The database does it in one pass:

```java title="Report with JdbcClient (Spring Framework 6.1+)"
public record RegionRevenue(String region, LocalDate month, BigDecimal revenue) {}

public List<RegionRevenue> revenueByRegion(LocalDate from) {
    return jdbc.sql("""
            select c.region, date_trunc('month', o.created_at)::date as month,
                   sum(o.total) as revenue
            from orders o join customer c on c.id = o.customer_id
            where o.created_at >= :from
            group by c.region, month
            order by month, c.region""")
        .param("from", from)
        .query(RegionRevenue.class)
        .list();
}
```

`JdbcClient` maps columns to the record's components by name. Window functions, common table expressions, `GROUPING SETS` and similar SQL are expressed directly instead of being approximated in Java.

**Bulk writes.** Saving 100,000 rows with `repository.save()` in a loop makes 100,000 managed entities, and with an `IDENTITY` id one round trip each, because Hibernate needs each generated id immediately. Better options, in rising order of speed: Hibernate JDBC batching with a `SEQUENCE` id and periodic `flush()`/`clear()` (see [[c8-batch-inserts-updates]]); `JdbcTemplate.batchUpdate` with a batch size; PostgreSQL `COPY` through the driver's `CopyManager` for imports of millions of rows.

**Set-based updates.** "Mark every order older than 90 days as archived" is one `UPDATE ... WHERE`. JPQL bulk updates (`@Modifying @Query`) or native SQL do it in one statement; loading each entity to change a field does it in N+1. Remember that bulk statements bypass the persistence context, so clear it afterwards (see [[c8-bulk-update-bypass]]).

**Database-specific features.** `INSERT ... ON CONFLICT DO UPDATE` (upsert), `FOR UPDATE SKIP LOCKED` job queues (see [[c7-nowait-skip-locked]]), `jsonb` operators, full-text search and recursive CTEs are native SQL features. Hibernate supports some through dialect extensions; native SQL is often clearer.

### Keeping mixed access safe

Mixing JPA and JDBC in one transaction works — Spring's `JpaTransactionManager` exposes the same connection to `JdbcTemplate` — but the persistence context does not know what JDBC changed. Flush pending JPA changes before running JDBC that reads them (`em.flush()`), and clear or refresh entities that JDBC modified. Native query results mapped to DTOs fail silently when a column alias does not match a property name, so test them (see [[c8-repository-query-tests]]).

| Job | Tool |
|---|---|
| Load, change and save an aggregate | JPA entities |
| Read model for an API | JPQL constructor projection or native SQL to DTO |
| Reports, analytics | Native SQL / `JdbcClient` / jOOQ, or a database view |
| Bulk insert | JDBC batch or `COPY` |
| Set-based update/delete | JPQL `@Modifying` or native SQL |
| Vendor features | Native SQL |

## In real systems

Mature Spring codebases that use JPA well tend to look alike. Write paths load one aggregate by id, call a domain method, and let dirty checking produce a small `UPDATE`. Read paths return DTOs from projection queries or SQL, never entities. `spring.jpa.open-in-view=false` is set from day one, and a written rule says entities do not leave the service layer. Schema changes go through Flyway rather than `ddl-auto=update`. Reporting runs on SQL, sometimes against a read replica or a materialised view. Endpoints have query-count budgets in tests, and production alerts fire when a request executes more statements than expected.

The failure stories are equally consistent: an OSIV-enabled app whose connection pool collapses under a traffic spike because serialization holds connections; a `findAll()` on a table that grew to millions of rows and caused an `OutOfMemoryError`; a cascade `REMOVE` across aggregates that deleted shared reference data; a lost update on a shared editable record that had no `@Version`.

## Trade-offs and alternatives

The disciplined approach costs code: DTO classes, mapping, explicit queries per use case. It pays back in predictable SQL, stable APIs and fewer production incidents. Teams that find even that too much ORM sometimes choose a simpler tool: **Spring Data JDBC** maps aggregates without a persistence context, lazy loading or dirty checking; **jOOQ** generates type-safe SQL from the schema; **MyBatis** maps hand-written SQL. Each removes some of JPA's magic and some of its convenience. A hybrid — JPA for aggregate writes, SQL for reads and bulk — is the most common and usually the best fit.

## Common mistakes

- **Returning entities from controllers.** Return DTOs mapped inside the transaction.
- **Fixing `LazyInitializationException` with `EAGER` or OSIV.** Fetch what the use case needs explicitly.
- **Cascading across aggregates.** Cascade only from a root to the children it owns.
- **`findAll()` on unbounded tables.** Paginate or query a projection with a limit.
- **Saving in a loop for imports.** Batch or use `COPY`.
- **Lombok `@Data` on entities.** It generates association-walking `toString` and unstable `equals`/`hashCode`.
- **No `@Version` on records that several users edit.** Concurrent edits silently overwrite each other.

## Interview perspective

**"What are the most common ORM anti-patterns you have seen, and how do you fix them?"** Entity exposure (DTOs), OSIV hiding N+1 (disable it, fetch explicitly), `EAGER` everywhere (lazy by default, fetch per use case), god entities with broad cascades (aggregate boundaries), bulk work through entities (SQL/JDBC), and missing optimistic locking (`@Version`). Interviewers look for the runtime consequence of each, not just the name.

**"Should OSIV be on or off?"** Off for production services. Explain the connection-holding and hidden-query costs, and the migration path when turning it off.

**"When would you not use JPA?"** Reports, analytics, bulk import/update, and vendor-specific SQL. Mention keeping the persistence context consistent when mixing JPA and JDBC in one transaction.

**Follow-up: "Rich domain or transaction script?"** It depends on how much invariant logic the entity has; small aggregates with behaviour for core domains, scripts for CRUD, SQL for reads.

## Practice

1. Take a controller that returns `List<Order>`. Rewrite it to return `List<OrderSummary>` from a constructor projection, and compare the SQL in the logs before and after.
2. A `Product` entity maps `@ManyToOne(cascade = CascadeType.ALL) Category category`. Describe exactly what `productRepository.delete(p)` does, and fix the mapping.
3. Refactor a transaction-script `approveLoan` method that sets five fields into a rich `Loan.approve(...)` method, and write a plain unit test for it.
4. Turn off OSIV in a sample app, list every `LazyInitializationException`, and fix each with a fetch plan or DTO.
5. Write a nightly job that archives orders older than 90 days with one SQL statement, and explain why it must clear the persistence context if run inside a JPA transaction.

```quiz
Q: A controller returns a List<Order> entity list, and OSIV is enabled. What happens when Jackson serializes 50 orders that each have a lazy customer?
- [ ] Jackson throws LazyInitializationException for each customer
- [x] Each customer is loaded by its own query during serialization, holding a connection until the response is written
- [ ] Hibernate batches all customers into one query automatically
- [ ] The customers are written as null
> With OSIV the EntityManager is still open, so each lazy proxy initialises on access — up to 50 extra SELECTs, outside the service and its transaction, while the request keeps its connection. Without OSIV you would get LazyInitializationException; nulls come only from the jackson-datatype-hibernate module, and batching happens only if @BatchSize or a default batch fetch size is configured.
```

```quiz
Q: Which association should normally have cascade = REMOVE?
- [x] Order to its OrderLines, which the order owns
- [ ] Product to its Category
- [ ] OrderLine to its Product
- [ ] Order to its Customer
> Cascades belong inside an aggregate, from the root to children whose lifecycle it owns. Category, Product and Customer are separate aggregates shared by many rows; cascading REMOVE to them deletes shared data along with one referencing row.
```

```quiz
Q: A job must set status = 'ARCHIVED' on 2 million orders older than 90 days. What is the best approach?
- [ ] Load all orders with findAll() and call setStatus on each
- [ ] Load orders in pages of 1,000 and call saveAll on each page
- [x] Run one set-based UPDATE (JPQL @Modifying or native SQL), then clear the persistence context
- [ ] Mark the status field EAGER so Hibernate updates it in bulk
> The change is a single set operation the database performs in one statement. Loading entities moves millions of rows into memory and issues an UPDATE each; paging reduces memory but not the statement count. Bulk statements bypass the persistence context, so clear it afterwards. Fetch type has nothing to do with updates.
```

## Quick revision {#quick-revision}

- ORM abuse = using JPA beyond aggregate load-change-save, or letting entities leak past their transaction.
- DTO boundary: entities stay in the service layer; return records built inside the transaction or from constructor projections; accept request DTOs to avoid mass assignment.
- Aggregates: root + owned children; cascade and `orphanRemoval` only inside; reference other aggregates by id or uncascaded lazy reference; `@Version` on the root; keep small; one aggregate per transaction by default.
- Transaction script for simple CRUD; rich domain (behaviour + invariants, no setters) for core lifecycles; entities never do I/O.
- Jackson on entities: recursion, lazy loads or `LazyInitializationException`, proxy internals, exposure. Annotations are patches; DTOs are the fix. Avoid Lombok `@Data`/`@ToString` on entities.
- OSIV (Spring Boot default on, with a warning): hides N+1 in serialization, holds connections for the whole request, runs queries outside transactions. Set `spring.jpa.open-in-view=false`; fetch explicitly; don't use `EAGER` or `enable_lazy_load_no_trans`.
- Native SQL / JDBC for reports, bulk insert (`batchUpdate`, `COPY`), set-based updates, vendor features (upsert, `SKIP LOCKED`, `jsonb`). Flush before JDBC reads; clear after bulk writes.

## Key takeaways {#key-takeaways}

- Hibernate is a tool for aggregates; most ORM pain comes from using it outside that job.
- Entities belong inside the transaction and the service layer; APIs, messages and views get DTOs.
- Aggregate boundaries decide what to map, cascade, lock and load together — and stop accidental mass deletes.
- Put invariants in rich entities where rules matter, but keep I/O in services.
- Turn OSIV off in production and make every fetch plan explicit.
- Reach for SQL and JDBC without guilt for reporting, bulk and database-specific work.
