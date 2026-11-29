---
summary: Persistence code fails in ways unit tests with mocks cannot see — wrong SQL, missing flushes, dialect differences and hidden N+1 queries. You will learn how to test JPA and Hibernate code against a real database with @DataJpaTest, TestEntityManager and PostgreSQL Testcontainers, what to assert in repository tests, and how to lock in query counts so performance regressions fail the build.
difficulty: intermediate
minutes: 70
objectives:
  - Explain what @DataJpaTest loads, how its per-test rollback works, and when that rollback hides bugs
  - Use TestEntityManager to arrange data and to clear the persistence context so assertions hit the database
  - Configure a PostgreSQL Testcontainers database for slice tests and justify it over an in-memory H2 database
  - Identify the H2 dialect traps that make tests pass while production fails
  - Decide which repository queries deserve tests and write tests that check SQL behaviour, not Spring Data itself
  - Write an N+1 regression test that asserts the number of SQL statements a use case runs
---

## Introduction

A repository method like `findActiveCustomersWithOrders()` has three ways to be wrong. Its query can return the wrong rows. It can return the right rows using fifty SQL statements instead of one. Or it can work perfectly on a developer laptop and fail in production because the production database speaks a different SQL dialect. A unit test that mocks the repository catches none of these, because the mock never runs SQL. The only honest test of persistence code is one that runs the real mapping against a real database.

Spring Boot gives you a focused tool for that: the **`@DataJpaTest` slice**, which starts only the JPA part of the application — entities, repositories, Hibernate, a `DataSource` — and wraps every test in a transaction that is rolled back afterwards. Combined with **Testcontainers**, which starts a disposable PostgreSQL in Docker, a test runs the exact SQL production will run, in a couple of seconds, without leaving data behind.

This lesson builds a persistence test suite step by step: what the slice loads, how to arrange data without fooling yourself with Hibernate's cache, why the database should be the real engine rather than H2, what queries are worth testing, and how to turn "this endpoint must not have N+1 queries" into an assertion that fails the build.

## Before you start

- **Spring Boot test slices** — what a slice is and how it differs from `@SpringBootTest`. See [[c6-test-slices]] and [[c6-springboottest]].
- **The persistence context and flushing** — Hibernate keeps loaded entities in memory and writes SQL at flush time. See [[c8-persistence-context]], [[c8-first-level-cache]] and [[c8-flush-modes]].
- **Transactions in Spring** — `@Transactional`, commit and rollback. See [[c8-transactions]].
- **The N+1 problem** — one query for parents, one more per parent for children. See [[c8-nplus1]].
- **Testcontainers in Spring Boot** — the `@ServiceConnection` mechanism. See [[c6-testcontainers-serviceconnection]].

Examples target Spring Boot 3.x (JUnit 5, AssertJ), Hibernate 6, Testcontainers 1.19+ and PostgreSQL 16. They need Docker and a Spring project, so they were not run for this page; the SQL and log lines shown are what Hibernate 6 produces for these mappings.

## The intuition

Think of a persistence test as checking a translation. Your Java code is the source text; the SQL Hibernate emits is the translation; the database is the reader. Mocking the repository is like checking that the translator was called, without reading the translation. Testing against H2 is like having the translation read by someone who speaks a related but different language: most sentences come through, idioms do not. Testing against PostgreSQL in a container is reading it to a native speaker.

Two further traps are specific to JPA. Hibernate remembers what it has already loaded, so a test that saves an entity and then reads it back may never touch the database at all — it reads its own memory. And Hibernate delays writes until flush, so a test that rolls back before flushing may never send the `INSERT` whose constraint violation you meant to test. Most of the technique in this lesson is about making sure the SQL really runs.

## The test model used in this lesson

All examples use this small model: a customer has many orders.

```java title="Customer.java"
@Entity
public class Customer {
    @Id @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    private boolean active = true;

    @OneToMany(mappedBy = "customer", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PurchaseOrder> orders = new ArrayList<>();

    protected Customer() {}                       // required by JPA
    public Customer(String email) { this.email = email; }

    public void addOrder(PurchaseOrder o) { orders.add(o); o.setCustomer(this); }
    public void deactivate() { active = false; }
    // getters (getId, getEmail, isActive, getOrders) omitted
}
```

```java title="PurchaseOrder.java"
@Entity
public class PurchaseOrder {
    @Id @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Customer customer;

    private BigDecimal total;

    protected PurchaseOrder() {}
    public PurchaseOrder(BigDecimal total) { this.total = total; }
    void setCustomer(Customer c) { this.customer = c; }
    // getters omitted
}
```

```java title="CustomerRepository.java"
public interface CustomerRepository extends JpaRepository<Customer, Long> {
    Optional<Customer> findByEmail(String email);

    @Query("select distinct c from Customer c join fetch c.orders where c.active = true")
    List<Customer> findActiveWithOrders();
}
```

## @DataJpaTest {#c8-datajpatest}

**`@DataJpaTest`** is a Spring Boot test annotation that starts a cut-down application context containing only what persistence needs: your `@Entity` classes, Spring Data repositories, the `EntityManagerFactory`, a `DataSource`, a transaction manager, Flyway or Liquibase if they are on the classpath, and a `TestEntityManager`. It does not create your `@Service`, `@Controller` or `@Component` beans, web configuration, security, or messaging. That makes it a **slice test**: faster than `@SpringBootTest` because it builds less, and focused because a failure can only come from the persistence layer.

```java title="CustomerRepositoryTest.java"
@DataJpaTest
class CustomerRepositoryTest {

    @Autowired CustomerRepository customers;

    @Test
    void findsCustomerByEmail() {
        customers.save(new Customer("ana@example.com"));

        Optional<Customer> found = customers.findByEmail("ana@example.com");

        assertThat(found).isPresent();
    }
}
```

Three behaviours of the annotation shape every test you write with it.

**Every test runs in a transaction that is rolled back.** `@DataJpaTest` is meta-annotated with `@Transactional`, so Spring's test framework begins a transaction before each test method and rolls it back afterwards. Tests do not need cleanup code, and they cannot see each other's data. The cost is that the transaction never commits — which matters, as you will see below.

**The `DataSource` may be replaced.** By default `@DataJpaTest` carries `@AutoConfigureTestDatabase(replace = Replace.ANY)`: if an embedded database such as H2, HSQLDB or Derby is on the test classpath, Spring replaces whatever `DataSource` you configured with an in-memory one. That is convenient and, for a PostgreSQL application, usually wrong (see [[c8-h2-dialect-traps]]). When you supply a container through `@ServiceConnection`, Spring Boot 3.1+ uses that connection; adding `@AutoConfigureTestDatabase(replace = Replace.NONE)` states the intent explicitly and also covers a `DataSource` configured through properties.

**SQL logging is on.** The annotation's `showSql` attribute defaults to `true`, so the test log contains every statement Hibernate sends. Reading that log while writing a test is the fastest way to learn what your mapping really does.

### What the rollback hides

Because the test transaction never commits, anything that happens *only at commit* does not happen in the test. Hibernate flushes before running a query whose results could be affected by pending changes (in the default `AUTO` flush mode), and before commit. If a test saves an entity and then asserts nothing that triggers a query, the `INSERT` may never be sent, and a unique-constraint or not-null violation the database would have raised never appears.

```java title="Misleading test"
@Test
void rejectsDuplicateEmail() {
    customers.save(new Customer("ana@example.com"));
    customers.save(new Customer("ana@example.com"));
    // No flush: with a SEQUENCE id, save() only fetched ids. No INSERT ran,
    // so the unique constraint was never checked. The test "passes".
}
```

The fix is to force the write while the transaction is still open: `customers.saveAndFlush(...)`, `entityManager.flush()`, or `TestEntityManager.persistAndFlush(...)`.

```java title="Honest test"
@Test
void rejectsDuplicateEmail() {
    customers.saveAndFlush(new Customer("ana@example.com"));

    assertThatThrownBy(() -> customers.saveAndFlush(new Customer("ana@example.com")))
        .isInstanceOf(DataIntegrityViolationException.class);
}
```

Spring translates the database's unique-violation error into `DataIntegrityViolationException`, so the assertion checks the behaviour callers will see. Other commit-time behaviour — `@TransactionalEventListener(phase = AFTER_COMMIT)` handlers, deferred constraints, anything in a `REQUIRES_NEW` transaction — needs a test that actually commits: annotate the test with `@Transactional(propagation = Propagation.NOT_SUPPORTED)` or `@Commit`, and clean up the data yourself.

> [!WARNING] Rollback also hides lazy-loading bugs
> Inside the test transaction the persistence context stays open for the whole test method, so lazy associations load happily. In production the same code may run after the service's transaction has closed and throw `LazyInitializationException` (see [[c8-lazy-initialization-exception]]). Test the service layer's transaction boundary separately, or assert on DTOs built inside the transaction.

### Adding your own beans

Because the slice excludes ordinary components, a custom repository fragment's dependencies or a query helper class will be missing. Bring them in deliberately with `@Import(MyQueryHelper.class)` rather than reaching for `@SpringBootTest`. JPA auditing (`@EnableJpaAuditing`) placed on the main application class is picked up; placed on a separate `@Configuration` class it must be imported.

## TestEntityManager {#c8-testentitymanager}

**`TestEntityManager`** is a small wrapper around the JPA `EntityManager` that `@DataJpaTest` puts in the context. It exists for one job: arranging and inspecting test data without going through the repository you are testing. If a test uses `customers.save()` to set up data and `customers.findByEmail()` to check it, a bug shared by both — say, a wrong column mapping — can cancel itself out. Writing the data through the entity manager keeps setup independent of the code under test.

Its main methods:

| Method | What it does |
|---|---|
| `persist(entity)` | `EntityManager.persist`; the entity becomes managed, the `INSERT` waits for flush |
| `persistAndFlush(entity)` | persist, then flush — the `INSERT` runs now |
| `persistAndGetId(entity)` | persist and return the generated id |
| `persistFlushFind(entity)` | persist, flush, clear the persistence context, then load the entity again from the database |
| `find(Class, id)` | `EntityManager.find` |
| `flush()`, `clear()`, `detach(entity)` | the same as on `EntityManager` |
| `getId(entity)` | read the identifier without knowing the getter |
| `getEntityManager()` | the underlying `EntityManager` for anything else |

### The first-level cache trap

The most important method is the least glamorous: `clear()`. The persistence context is also a **first-level cache** — an identity map from id to entity instance. When you load an entity whose id is already in that map, Hibernate returns the instance it already holds without running SQL. Look at this test:

```java title="A test that never reads the database"
@Test
void storesEmailLowerCase() {
    Customer c = em.persist(new Customer("Ana@Example.com"));
    em.flush();

    Customer loaded = em.find(Customer.class, c.getId());

    assertThat(loaded).isSameAs(c);   // true: the same Java object
}
```

`find` returns the object you just created — the identity map guarantees it. Any assertion on `loaded` is an assertion on your own Java object, not on what the database stored. If an `@PrePersist` hook or an `AttributeConverter` was supposed to lowercase the email on the way to the column, this test cannot tell whether it did.

The fix is to flush (so the SQL runs) and then clear (so the next read must come from the database):

```java title="CustomerMappingTest.java"
@DataJpaTest
class CustomerMappingTest {

    @Autowired TestEntityManager em;

    @Test
    void roundTripsThroughTheDatabase() {
        Customer saved = em.persistFlushFind(new Customer("ana@example.com"));

        assertThat(saved.getEmail()).isEqualTo("ana@example.com");
        assertThat(saved.isActive()).isTrue();
    }

    @Test
    void cascadesOrdersOnPersist() {
        Customer c = new Customer("bo@example.com");
        c.addOrder(new PurchaseOrder(new BigDecimal("19.90")));
        Long id = em.persistAndGetId(c, Long.class);
        em.flush();
        em.clear();

        Customer loaded = em.find(Customer.class, id);

        assertThat(loaded.getOrders()).hasSize(1);
    }
}
```

The second test's log shows the real round trip: two `INSERT`s at flush, then a `SELECT` from `customer` on `find`, then a `SELECT` from `purchase_order` when `getOrders()` is first used. If the cascade were missing, the order would never be inserted and the assertion would fail — exactly what the test is for.

```output
Hibernate: insert into customer (active,email,id) values (?,?,?)
Hibernate: insert into purchase_order (customer_id,total,id) values (?,?,?)
Hibernate: select c1_0.id,c1_0.active,c1_0.email from customer c1_0 where c1_0.id=?
Hibernate: select o1_0.customer_id,o1_0.id,o1_0.total from purchase_order o1_0 where o1_0.customer_id=?
```

The same discipline applies when you test through repositories: arrange, `flush()`, `clear()`, act, assert. A good habit is a helper `flushAndClear()` called at the boundary between arranging data and exercising the code under test.

> [!NOTE] TestEntityManager needs a transaction
> Its methods delegate to the transactional shared `EntityManager`, so they work inside `@DataJpaTest`'s test transaction. In a test that has turned the transaction off, wrap setup in a `TransactionTemplate` instead.

## PostgreSQL Testcontainers {#c8-testcontainers-postgres}

**Testcontainers** is a Java library that starts throwaway Docker containers from tests and stops them afterwards. For persistence tests it means: every test run gets a real PostgreSQL server of the version production uses, created from an image in a few seconds, and destroyed at the end. Nothing is installed on the developer machine except Docker, and nothing is shared between runs.

The reason to bother is that JPA does not make databases interchangeable. Hibernate generates dialect-specific SQL, your Flyway migrations are written in PostgreSQL's SQL, native queries use PostgreSQL functions, and locking and constraint behaviour come from the engine. A test against PostgreSQL checks all of that; a test against anything else checks a different system.

With Spring Boot 3.1+ the setup is short, because **`@ServiceConnection`** reads the container's host, port, user and password and builds the `DataSource` from them — no `@DynamicPropertySource` needed:

```java title="CustomerRepositoryPostgresTest.java"
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class CustomerRepositoryPostgresTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired CustomerRepository customers;
    @Autowired TestEntityManager em;

    @Test
    void emailIsUnique() {
        em.persistAndFlush(new Customer("ana@example.com"));

        assertThatThrownBy(() -> em.persistAndFlush(new Customer("ana@example.com")))
            .isInstanceOf(ConstraintViolationException.class);  // Hibernate's
    }
}
```

The dependencies are `org.testcontainers:junit-jupiter`, `org.testcontainers:postgresql`, `org.springframework.boot:spring-boot-testcontainers` and the PostgreSQL JDBC driver, all in test scope. `@Testcontainers` is the JUnit 5 extension that starts and stops fields annotated with `@Container`; a `static` field means one container for the whole test class rather than one per test method. (Through `TestEntityManager`, the raw Hibernate `ConstraintViolationException` surfaces because no Spring repository proxy translates it; through a repository you would see Spring's `DataIntegrityViolationException`.)

> [!NOTE] Version note
> Testcontainers 2.0 moved the PostgreSQL class to `org.testcontainers.postgresql.PostgreSQLContainer` and made it non-generic, so the field becomes `static PostgreSQLContainer postgres = ...`. The code above uses the 1.x API that most Spring Boot 3 projects still use.

### Making it fast enough to use everywhere

Starting PostgreSQL takes a few seconds. Paying that per test class is acceptable for a handful of classes and painful for a hundred. Two standard techniques remove most of the cost:

- **One container for the whole run.** Declare the container in a shared place — a base class with a `static` container started in a static initializer, or a `@TestConfiguration` class exposing a `@Bean @ServiceConnection PostgreSQLContainer<?>` imported by every test. Spring's test context cache then reuses one application context, and with it one container, across all test classes that share the same configuration.
- **Keep contexts identical.** The context cache key includes every annotation and `@MockitoBean` on the test class. Ten slightly different setups mean ten contexts. Standardise a few base configurations.

Optional **container reuse** (`.withReuse(true)` plus `testcontainers.reuse.enable=true` in `~/.testcontainers.properties`) keeps the container alive between local runs; it is a developer convenience, not something to enable in CI, because data then survives between runs.

Run your real migrations against the container. Spring Boot runs Flyway or Liquibase automatically in `@DataJpaTest` when they are on the classpath, so the schema the tests see is the schema production gets, and a broken migration fails the build. Set `spring.jpa.hibernate.ddl-auto=validate` in tests so Hibernate also fails fast if the entities and the migrated schema disagree (see [[c8-ddl-auto]] and [[c8-flyway-liquibase]]).

### Trade-offs

Containers need Docker on every developer machine and CI runner, and the first image pull is slow. Some CI environments (restricted Kubernetes runners) do not allow Docker; Testcontainers Cloud or a sidecar PostgreSQL service are the usual workarounds. Against that, you test the real thing — which for persistence code is the only test that tells you something.

## H2 Dialect Traps {#c8-h2-dialect-traps}

**H2** is an in-memory Java database that starts in milliseconds, which is why it became the default for JPA tests and why `@DataJpaTest` swaps it in when it is on the classpath. The trap is that H2 is a different database engine. Its compatibility modes (`jdbc:h2:mem:test;MODE=PostgreSQL`) adjust some syntax, but they do not turn H2 into PostgreSQL. A test suite that passes on H2 tells you that your code works on H2.

The failures fall into four groups.

**SQL the other engine does not have.** Native queries and migrations written for production are where this bites first. H2 does not have PostgreSQL's `jsonb` type or its operators (`->>`, `@>`), partial indexes (`CREATE INDEX ... WHERE deleted_at IS NULL`), or PostgreSQL-specific functions and extensions such as `pg_trgm`. Teams then keep a second set of "H2-friendly" migrations, which means the schema under test is no longer the production schema — the tests are verifying a fiction.

**SQL both engines accept but run differently.** These are worse because nothing fails loudly:

| Behaviour | PostgreSQL 16 | H2 2.x (default settings) |
|---|---|---|
| Where `NULL`s sort in `ORDER BY x ASC` | last | first |
| Unquoted identifier case | folded to lower case | folded to upper case |
| `varchar` comparison | case-sensitive, collation-dependent | case-sensitive, but `IGNORECASE` settings exist |
| Locking and isolation | MVCC with PostgreSQL's row-lock semantics | its own MVStore implementation |
| Timestamp precision and time-zone handling | microseconds, `timestamptz` converts to UTC | differs in detail by type and mode |

A paginated query ordered by a nullable column returns pages in a different order on each engine. A test of `SELECT ... FOR UPDATE` or of an optimistic-locking race exercises H2's concurrency control, which tells you nothing about PostgreSQL's (see [[c7-row-locks]] and [[c7-mvcc]]).

**Different Hibernate dialect, different SQL.** Hibernate chooses SQL per dialect: sequence syntax, pagination clauses, how `ILIKE`-style comparisons or `UPSERT`s are emitted, which functions map to what. With H2 you are testing the H2 dialect's output.

**Different error codes.** Exception translation depends on vendor error codes. A test asserting that a lock timeout or serialization failure is mapped to a particular Spring exception checks H2's codes, not PostgreSQL's `40001` or `55P03`.

```mermaid title="Why a passing H2 test can mean nothing"
flowchart LR
  Code["Repository code"] --> HibH2["Hibernate H2Dialect SQL"]
  Code --> HibPg["Hibernate PostgreSQLDialect SQL"]
  HibH2 --> H2["H2 engine and H2-only migrations"]
  HibPg --> Pg["PostgreSQL engine and real migrations"]
  H2 --> Pass["Test passes"]
  Pg --> Prod["Production behaviour"]
```

### When H2 is still acceptable

H2 is fine for code that genuinely must run on several databases and is tested on each, for quick experiments with mapping annotations, and for libraries that ship portable JPQL only. For an application that runs on PostgreSQL, the default should be PostgreSQL in a container, and the H2 dependency should be removed from the test classpath so `@DataJpaTest` cannot silently substitute it.

> [!MISTAKE] "We use MODE=PostgreSQL, so it is the same"
> The compatibility mode changes a list of syntax details documented by H2. It does not add PostgreSQL types, functions, index kinds or concurrency semantics. Treat it as a convenience for portable SQL, not as an emulator.

## Repository Query Tests {#c8-repository-query-tests}

A **repository query test** checks that a query you wrote returns the right rows, in the right order, with the right shape, from a database holding realistic data. The key word is *you wrote*. Spring Data's `save`, `findById` and `deleteById` are tested by the Spring Data project; testing them again proves nothing about your application and slows the suite. Tests earn their place where your code decides what SQL runs.

Worth testing:

- **`@Query` methods**, JPQL or native — the query text is your code and can be wrong in ways only a database reveals.
- **Derived query methods with non-trivial names**, like `findByStatusAndCreatedAtBeforeOrderByPriorityDesc` — the name is parsed into a query and a misplaced keyword changes the meaning.
- **Specifications and Criteria code**, where conditions are combined at runtime (see [[c8-specifications]]).
- **Projections and DTO constructor queries**, where a mismatch between selected columns and the target type fails only at runtime (see [[c8-projections]]).
- **Pagination and sorting**, especially with joins, where duplicates and missing rows hide (see [[c8-pagination-sorting]]).
- **`@Modifying` bulk updates and deletes**, which bypass the persistence context (see [[c8-bulk-update-bypass]]).
- **Mappings with converters, embeddables, inheritance or soft-delete filters**, checked by a flush-clear-find round trip.

### Test the boundary rows

A query test with one matching row proves almost nothing: a query that ignores its `WHERE` clause also returns it. Arrange data that includes rows that *must not* match — the inactive customer, the order one second past the cutoff, the soft-deleted row — and assert the exact result.

```java title="FindActiveWithOrdersTest.java"
@Test
void returnsOnlyActiveCustomersEachOnce() {
    Customer ana = new Customer("ana@example.com");
    ana.addOrder(new PurchaseOrder(new BigDecimal("10")));
    ana.addOrder(new PurchaseOrder(new BigDecimal("20")));    // two orders: join duplicates?

    Customer bo = new Customer("bo@example.com");
    bo.addOrder(new PurchaseOrder(new BigDecimal("5")));
    bo.deactivate();                                          // must be excluded

    Customer cy = new Customer("cy@example.com");             // active, no orders: inner join drops

    em.persist(ana); em.persist(bo); em.persist(cy);
    em.flush(); em.clear();

    List<Customer> result = customers.findActiveWithOrders();

    assertThat(result).extracting(Customer::getEmail).containsExactly("ana@example.com");
    assertThat(result.get(0).getOrders()).hasSize(2);
}
```

Each arranged row tests one decision in the query. Ana with two orders checks that the fetch join does not return her twice — in Hibernate 6 duplicates of the root entity from a fetch join are removed automatically, and `distinct` documents the intent. Bo checks the `active` filter. Cy checks the inner-join semantics: if the requirement were "active customers, with orders if they have any", this test would fail and point at the missing `left join`.

### Testing bulk updates

`@Modifying` queries run straight against the database and leave already-loaded entities stale. A test that loads an entity, runs the bulk update, and reads the same entity again will see the old value — unless the query is declared with `clearAutomatically = true` or the test clears the context.

```java title="Bulk update test"
@Modifying(clearAutomatically = true, flushAutomatically = true)
@Query("update Customer c set c.active = false where c.email like :domain")
int deactivateDomain(@Param("domain") String domain);

@Test
void deactivatesOnlyMatchingDomain() {
    Long a = em.persistAndGetId(new Customer("a@old.com"), Long.class);
    Long b = em.persistAndGetId(new Customer("b@new.com"), Long.class);

    int changed = customers.deactivateDomain("%@old.com");

    assertThat(changed).isEqualTo(1);
    assertThat(em.find(Customer.class, a).isActive()).isFalse();
    assertThat(em.find(Customer.class, b).isActive()).isTrue();
}
```

`flushAutomatically` sends the pending `INSERT`s before the update so it can see the new rows; `clearAutomatically` empties the context afterwards so `find` reloads. Remove either and the test fails — which shows the attributes are doing real work.

> [!TIP] Name tests after the rule, not the method
> `returnsOnlyActiveCustomersEachOnce` survives a rename of the repository method and tells a reader which business rule broke.

## N+1 Regression Tests {#c8-nplus1-tests}

An **N+1 regression test** asserts how many SQL statements a use case runs, so that a change which reintroduces the N+1 pattern — one query for a list of parents, then one more query per parent for its children — fails the build instead of a production dashboard. N+1 is a regression magnet: a fetch join fixed it, then someone adds a new lazy association to the DTO mapping, every test still passes because the data is correct, and the endpoint now runs 201 queries per request (see [[c8-nplus1]] for the problem and its fixes).

Correctness assertions cannot catch it, because the result is identical. You need to count statements.

### Counting with Hibernate statistics

Hibernate keeps counters when `hibernate.generate_statistics=true`. In a test configuration:

```properties title="src/test/resources/application-test.properties"
spring.jpa.properties.hibernate.generate_statistics=true
```

The counter that matters is `getPrepareStatementCount()`: the number of JDBC statements Hibernate prepared. Reset it after arranging data, run the code under test, then assert.

```java title="CustomerQueryCountTest.java"
@DataJpaTest
@ActiveProfiles("test")
class CustomerQueryCountTest {

    @Autowired CustomerRepository customers;
    @Autowired TestEntityManager em;
    @Autowired EntityManagerFactory emf;

    Statistics stats;

    @BeforeEach
    void setUp() {
        stats = emf.unwrap(SessionFactory.class).getStatistics();
        for (int i = 0; i < 10; i++) {
            Customer c = new Customer("c" + i + "@example.com");
            c.addOrder(new PurchaseOrder(BigDecimal.TEN));
            c.addOrder(new PurchaseOrder(BigDecimal.ONE));
            em.persist(c);
        }
        em.flush();
        em.clear();          // otherwise orders come from memory and nothing is counted
        stats.clear();       // count only what the code under test does
    }

    @Test
    void loadsCustomersAndOrdersInOneQuery() {
        List<Customer> list = customers.findActiveWithOrders();
        int orderCount = list.stream().mapToInt(c -> c.getOrders().size()).sum();

        assertThat(orderCount).isEqualTo(20);
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    void findAllThenTouchingOrdersIsNPlusOne() {
        customers.findAll().forEach(c -> c.getOrders().size());

        assertThat(stats.getPrepareStatementCount()).isEqualTo(11);   // 1 + 10
    }
}
```

The second test documents the bad pattern on purpose: with ten customers, `findAll()` plus touching each lazy collection runs one query for customers and ten for their orders. Writing it once makes the cost visible to the team. The first test is the real guard: if someone changes `findActiveWithOrders` to drop the `join fetch`, the count jumps from 1 to 11 and the build fails with a precise message.

Three details make these tests reliable:

- **Clear the persistence context before measuring.** Entities already in the first-level cache are not reloaded, so a test without `em.clear()` can report a low count that production will not see.
- **Use more than one parent.** With a single parent, N+1 costs one extra query and is easy to miss or to explain away. Ten parents make the scaling obvious.
- **Assert exact counts for critical paths, upper bounds elsewhere.** An exact count catches both regressions and accidental improvements you should know about; `isLessThanOrEqualTo(3)` is more robust where batch fetching may legitimately vary.

### Counting at the JDBC layer

Hibernate statistics only see what Hibernate executes. To count everything — including `JdbcTemplate` calls — wrap the `DataSource` in a proxy such as the open-source **datasource-proxy** library, which records each statement; helper libraries built on it offer assertions like `assertSelectCount(1)`. The idea is the same: reset, act, assert the number.

Put query-count tests on the service methods behind your busiest endpoints, too, not only on repositories: the N+1 usually appears in the mapping code that walks the entity graph to build a response. A `@DataJpaTest` with `@Import(OrderQueryService.class)` keeps that test fast.

> [!INTERVIEW] "How would you stop N+1 queries from coming back?"
> Fix the query with a fetch join, entity graph or batch fetching, then add a test that clears the persistence context, resets a statement counter (Hibernate `Statistics` or a datasource proxy), runs the use case over several parents, and asserts the exact count. Mention that the test must run against realistic data volumes of at least a few parents, or the regression is invisible.

## In real systems

A typical Spring Boot service ends up with three layers of persistence tests. **Slice tests** with `@DataJpaTest` against one shared PostgreSQL container cover mappings, custom queries and query counts; they run in seconds and make up most of the suite. **A few `@SpringBootTest` integration tests** with the same container check that service-level transactions commit, events fire after commit, and lazy-loading does not escape the transaction boundary. **Migrations are validated** on every build because Flyway runs against the container and Hibernate's `ddl-auto=validate` compares the result with the entities.

Teams that move from H2 to containers commonly discover a backlog of hidden failures in the first week: native queries that never ran on H2, ordering that differed, constraint names that did not match. That discovery is the point.

## Trade-offs and alternatives

| Approach | Strength | Weakness |
|---|---|---|
| Mocked repositories | Instant, no infrastructure | Tests no SQL at all; use for service logic only |
| `@DataJpaTest` on H2 | Fast, no Docker | Tests a different engine and dialect |
| `@DataJpaTest` on PostgreSQL container | Real SQL, real migrations, still a narrow slice | Needs Docker; seconds of startup |
| `@SpringBootTest` on container | Tests commit-time behaviour and full wiring | Slower, broader failures, more setup |

The rollback-per-test model trades realism for isolation. It is right for most query tests. It is wrong for anything whose behaviour depends on commit, and those tests should opt out explicitly and clean up after themselves.

## Common mistakes

- **Asserting on cached entities.** Without `flush()` and `clear()`, the "loaded" entity is the one you created. Use `persistFlushFind` or clear before reading.
- **Expecting constraint violations without a flush.** The `INSERT` may never run inside a rolled-back test. Use `saveAndFlush` or `persistAndFlush`.
- **Letting `@DataJpaTest` swap in H2 silently.** An H2 dependency left on the test classpath replaces the configured database. Remove it, and set `replace = NONE`.
- **Testing Spring Data's built-in methods.** `save` and `findById` are not your code. Spend tests on queries you wrote.
- **Query tests with only matching data.** Without rows that should be excluded, a broken filter passes.
- **N+1 tests with one parent or a warm cache.** Both hide the extra queries the test exists to catch.
- **Concluding lazy loading works because the test passes.** The test transaction keeps the session open; production may not.

## Interview perspective

**"What does `@DataJpaTest` give you, and what does it not?"** A context with JPA, repositories, a `DataSource`, Flyway/Liquibase and `TestEntityManager`, each test in a rolled-back transaction, SQL logging on; no services, controllers or web layer. A strong answer adds the two caveats: it replaces the database with an embedded one by default, and rollback means commit-time behaviour is not tested.

**"Why not H2?"** Different engine, different dialect, missing types and functions, different `NULL` ordering, identifier case and concurrency semantics, and often a second set of migrations. You test something production never runs.

**"Your test saves an entity and reads it back, and passes. Why might it still be wrong?"** The read came from the first-level cache; no `SELECT` ran. Flush, clear, then read.

**Follow-up: "How do you keep Testcontainers fast?"** One shared container and one cached Spring context for the whole suite, identical test configurations, and reuse only for local runs.

## Practice

1. Write a `@DataJpaTest` for a `Product` entity with a unique `sku` that proves the constraint exists. First write it without a flush and observe it pass incorrectly; then fix it.
2. Add an `AttributeConverter` that stores an enum as a single character. Write a round-trip test that would fail if the converter were not applied, and explain why `persistFlushFind` is necessary.
3. Write a query test for "customers who placed an order in the last 30 days" with boundary rows exactly at 30 days, 30 days plus one second, and a customer with no orders.
4. Write an N+1 regression test for a service method that maps customers to `CustomerSummary(email, orderCount)`. Make it fail by removing the fetch join, then fix it with a projection query instead.
5. Move an H2-based test class to a PostgreSQL container. List every difference the switch revealed.

```quiz
Q: A @DataJpaTest calls `repo.save(a)` and `repo.save(b)` where both have the same unique email, with a SEQUENCE id strategy, and asserts nothing else. The test passes. Why?
- [ ] @DataJpaTest disables unique constraints
- [x] No flush happened, so no INSERT reached the database before the transaction rolled back
- [ ] save() merges the second entity into the first
- [ ] Unique constraints are only checked at commit, and the test commits
> With a sequence id, `save` only fetches ids; the INSERTs wait for flush. The test transaction rolls back without flushing, so the database never sees the duplicate. The test does not commit, which is exactly why the constraint never fires; `saveAndFlush` forces the INSERT while the test is running.
```

```quiz
Q: Why must an N+1 regression test call `entityManager.clear()` after arranging its data?
- [ ] clear() resets Hibernate's statistics counters
- [ ] Hibernate refuses to count statements while entities are managed
- [x] Entities and collections already in the persistence context are served from memory, so lazy loads that would run SQL in production are not counted
- [ ] clear() commits the arranged data so other queries can see it
> The persistence context is an identity map; the collections you built while arranging data are already initialised in memory. Without clearing, touching them runs no SQL and the test reports a falsely low count. clear() does not commit and does not reset statistics — that is what `stats.clear()` is for.
```

```quiz
Q: A team's tests pass on H2 with MODE=PostgreSQL, but a paginated endpoint returns rows in a different order in production. What is the most likely cause?
- [ ] H2 ignores ORDER BY in compatibility mode
- [x] The engines place NULLs differently by default when sorting on a nullable column
- [ ] Hibernate generates no ORDER BY for H2
- [ ] PostgreSQL does not support OFFSET pagination
> PostgreSQL sorts NULLs last in ascending order; H2 sorts them first by default. The query text is the same, so nothing fails — only the order differs. Compatibility mode adjusts syntax, not every semantic default.
```

## Quick revision {#quick-revision}

- `@DataJpaTest`: JPA slice — entities, repositories, `DataSource`, Flyway/Liquibase, `TestEntityManager`; no services or web. Each test is `@Transactional` and rolled back. `showSql` defaults to true.
- Default `@AutoConfigureTestDatabase(replace = ANY)` swaps in an embedded DB if one is on the classpath; use `replace = NONE` with a real database.
- Rollback hides commit-time behaviour: unflushed constraint violations, after-commit listeners, lazy-loading bugs outside the service transaction.
- Force SQL with `saveAndFlush`, `flush()`, `persistAndFlush`.
- `TestEntityManager`: arrange data independently of the repository under test; `persistFlushFind` = persist + flush + clear + find.
- First-level cache: `find` of a managed id returns the same object, no SQL. Flush, then clear, before asserting.
- Testcontainers + `@ServiceConnection` (Boot 3.1+): real PostgreSQL in Docker; share one container and one cached context; run real migrations; `ddl-auto=validate`.
- H2 traps: no `jsonb`/partial indexes/PG functions; NULL ordering, identifier case, locking, error codes and dialect SQL differ.
- Query tests: test your `@Query`, derived, Specification, projection, pagination and `@Modifying` queries — with rows that must be excluded.
- `@Modifying(flushAutomatically, clearAutomatically)` matters in tests and production.
- N+1 tests: `hibernate.generate_statistics=true`, clear context, `stats.clear()`, run use case on several parents, assert `getPrepareStatementCount()`.

## Key takeaways {#key-takeaways}

- Persistence code is only tested when real SQL runs against the real database engine; mocks and H2 test something else.
- `@DataJpaTest` gives a fast, isolated JPA slice, but its rollback means you must flush to make writes happen and test commit-time behaviour separately.
- Hibernate's first-level cache makes naive read-back tests meaningless; flush and clear between arranging and asserting.
- PostgreSQL in a shared Testcontainers container, with real migrations, is the default worth paying for.
- Spend tests on queries you wrote, and include the rows that must not match.
- Query counts are a testable property: assert them on critical paths so N+1 fails the build.
