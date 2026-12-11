---
summary: Database tests check the persistence layer against a real database — queries, constraints, mappings, transactions and migrations. You will learn how `@DataJpaTest` works, what test-managed rollback hides, how to verify Flyway migrations and SQL side effects, and why an in-memory H2 database is not a stand-in for PostgreSQL.
difficulty: intermediate
minutes: 55
objectives:
  - Explain what a database test catches that a mocked repository cannot
  - Write `@DataJpaTest` tests against PostgreSQL in Testcontainers, flushing and clearing where needed
  - Explain what automatic test rollback hides and when to commit instead
  - Design migration tests that prove a schema change applies and stays compatible with running code
  - Compare H2 and PostgreSQL and justify which to use for a given test
---

## Introduction

The persistence layer is where Java objects become rows, and where your assumptions meet a system with its own rules. PostgreSQL enforces `NOT NULL`, unique and foreign-key constraints; it has its own types (`jsonb`, `timestamptz`, arrays), its own SQL extensions, its own locking and isolation behaviour; Hibernate translates your entities and JPQL into SQL that may or may not be what you imagined. None of that runs when a unit test replaces `OrderRepository` with a mock that returns a list you built by hand.

A **database test** checks the persistence code against a real database engine: that queries return the right rows, that constraints reject bad data, that entity mappings round-trip, that transactions and locks behave as designed, and that schema migrations apply. It is a narrow integration test (see [[c13-narrow-vs-broad]]) focused on one seam: your code and the database.

The bugs it catches are common and expensive. A derived query method name that Spring Data parses differently from what you meant. A native query using a column that a migration renamed. An entity missing a `@Column(nullable = false)` that the table requires, discovered only when a real user leaves the field blank. A unique constraint that exists in the database but not in the test fixtures, so the duplicate-email path was never exercised. A migration that works on an empty database but fails on production data.

This lesson covers the Spring Boot 3 toolkit: the `@DataJpaTest` slice, the rollback semantics that make it convenient and occasionally misleading, migration tests, assertions on SQL side effects, and the gaps between H2 and PostgreSQL that explain why most teams now test against the real engine. Running PostgreSQL in Docker is covered in depth in [[c13-testcontainers]] and [[c13-postgres-container]].

## Before you start

- **JPA and Spring Data repositories** — entities, `JpaRepository`, derived and `@Query` methods. See [[c8-jparepository-crudrepository]].
- **The persistence context** — Hibernate's first-level cache and when it flushes SQL. See [[c8-persistence-context]].
- **Transactions and isolation** — commit, rollback, what other transactions can see. See [[c7-transactions]] and [[c7-isolation-levels]].
- **Schema migrations** — versioned scripts applied by Flyway or Liquibase. See [[c8-flyway-liquibase]].
- **Integration testing** — test data management and hermetic tests. See [[c13-integration-testing]].

## The intuition

A mocked repository is like rehearsing a conversation with a friend pretending to be your bank. The friend answers what you expect them to answer. A database test is ringing the actual bank: it may tell you the account number format is wrong, that you are not allowed to do that, or that the form you were given was updated last week.

The analogy has a limit worth stating: a database test rings a *copy* of the bank — a fresh database in a container, created by your migrations, with test data. That is what keeps it repeatable. What must match production is the engine, its version and the schema, not the data.

## @DataJpaTest {#c13-datajpatest}

**`@DataJpaTest`** is a Spring Boot test slice that starts only the persistence part of the application: the `DataSource`, JPA and Hibernate, Spring Data repositories, Flyway or Liquibase if present, and a `TestEntityManager` helper. Controllers, services and other `@Component` beans are not created. Each test method runs in a transaction that is **rolled back** at the end, and Hibernate's SQL is logged by default (`showSql = true`), so you can see what your repository methods actually execute. See also [[c8-datajpatest]] for the JPA-side view.

One default needs attention. Out of the box, `@DataJpaTest` replaces the application's `DataSource` with an **embedded in-memory database** (H2, HSQLDB or Derby, whichever is on the classpath). That made sense when real databases were hard to start in tests; today it means your tests run against a different engine from production. The fix is to point the slice at PostgreSQL in a container and tell it not to replace the data source:

```java title="OrderRepositoryTest.java"
// Spring Boot 3.x, Testcontainers 1.x, JUnit 5, AssertJ.
import static org.assertj.core.api.Assertions.*;

import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = Replace.NONE)
@Testcontainers
class OrderRepositoryTest {

    @Container
    static PostgreSQLContainer<?> pg = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", pg::getJdbcUrl);
        r.add("spring.datasource.username", pg::getUsername);
        r.add("spring.datasource.password", pg::getPassword);
    }

    @Autowired OrderRepository orders;
    @Autowired TestEntityManager em;

    @Test
    void findsOpenOrdersForCustomerNewestFirst() {
        em.persist(new Order("ORD-1", "cust-7", Status.OPEN, at("2026-03-01T09:00:00Z")));
        em.persist(new Order("ORD-2", "cust-7", Status.SHIPPED, at("2026-03-02T09:00:00Z")));
        em.persist(new Order("ORD-3", "cust-7", Status.OPEN, at("2026-03-03T09:00:00Z")));
        em.persist(new Order("ORD-4", "cust-9", Status.OPEN, at("2026-03-04T09:00:00Z")));
        em.flush();
        em.clear();

        var result = orders.findByCustomerIdAndStatusOrderByCreatedAtDesc("cust-7", Status.OPEN);

        assertThat(result).extracting(Order::getNumber).containsExactly("ORD-3", "ORD-1");
    }

    @Test
    void duplicateOrderNumberIsRejected() {
        orders.saveAndFlush(new Order("ORD-1", "cust-7", Status.OPEN, at("2026-03-01T09:00:00Z")));

        assertThatThrownBy(() -> orders.saveAndFlush(
                new Order("ORD-1", "cust-8", Status.OPEN, at("2026-03-01T10:00:00Z"))))
            .isInstanceOf(DataIntegrityViolationException.class);
    }
}
```

The fragment assumes the project's `Order` entity, `Status` enum, an `at(String)` helper returning `Instant.parse(...)`, and a Flyway migration that creates the `orders` table with a unique constraint on `number`. Walk through the important lines:

- `@AutoConfigureTestDatabase(replace = Replace.NONE)` stops the slice swapping in an embedded database, so the container's URL is used. Recent Boot 3 versions also leave a `@ServiceConnection` container's data source alone without this annotation, but stating it explicitly works in every Boot 3 version and documents the intent.
- `ddl-auto=validate` makes Hibernate compare entities with the schema that Flyway created, and fail at startup on a mismatch — a missing column or a wrong type. That one property turns every `@DataJpaTest` into a check that entities and migrations agree. Letting Hibernate *create* the schema instead (`create-drop`) would test against a schema production never has.
- `em.persist(...)` stages entities in the persistence context; **`em.flush()`** sends the `INSERT`s to PostgreSQL now; **`em.clear()`** empties the first-level cache. Without `clear()`, the query's results might be served partly from objects already in memory, hiding mapping bugs. Without `flush()`, a constraint violation might not happen until after your assertion — or never, because the test rolls back.
- `saveAndFlush` in the constraint test matters for the same reason. With `save` alone and a sequence-based id, Hibernate may delay the `INSERT` to flush time, and the duplicate would not hit the database inside the lambda. Going through the repository also matters: Spring's repository proxy translates the Hibernate exception into `DataIntegrityViolationException`. A raw `em.flush()` would throw an untranslated `jakarta.persistence.PersistenceException` instead.
- The query test persists rows that *should not* match (another status, another customer) and asserts the exact order. A test that inserts only matching rows cannot catch a filter that does nothing.

What deserves a `@DataJpaTest`? Not every inherited `save` and `findById` — Spring Data already tests those. Focus on **custom queries** (derived names with several conditions, `@Query` JPQL, native SQL), **constraints and their exceptions**, **mapping details** (enums, embedded types, `jsonb` columns, converters), **optimistic locking** (`@Version` increments, `ObjectOptimisticLockingFailureException` on a stale update), and **query count** for fetch plans (see [[c8-nplus1-tests]]). [[c8-repository-query-tests]] has more examples.

> [!WARNING] After a failed statement, PostgreSQL refuses the rest of the transaction
> When a constraint violation happens inside the test's transaction, PostgreSQL marks the whole transaction as aborted; any further SQL fails with "current transaction is aborted, commands ignored until end of transaction block". Put the violating statement last, or split the scenario into separate tests.

## @Transactional rollback semantics {#c13-transactional-rollback}

Spring's TestContext framework treats a test method annotated with `@Transactional` — directly or through its class, as `@DataJpaTest` does — specially: it starts a transaction before the method, runs the method and its `@BeforeEach` setup inside it, and **rolls it back** afterwards, unless the test is annotated `@Commit` (or `@Rollback(false)`). That is a convenient cleanup mechanism: nothing the test wrote survives, so the next test starts clean, and there is no deletion code to write.

The convenience comes from the transaction never committing, and that is also its weakness. Several behaviours happen *only* at commit, and several bugs appear *only* when work is split across transactions. The program below models the most common one: an `AFTER_COMMIT` event listener — such as sending a confirmation email via `@TransactionalEventListener` — that a rolled-back test never triggers.

```java title="RollbackDemo.java"
import java.util.*;

public class RollbackDemo {
    // A toy transaction: writes are buffered, after-commit hooks run only on commit.
    static class Tx {
        final Map<String, String> pending = new LinkedHashMap<>();
        final List<Runnable> afterCommit = new ArrayList<>();
    }

    static final Map<String, String> table = new LinkedHashMap<>();
    static final List<String> emailsSent = new ArrayList<>();

    static void placeOrder(Tx tx, String id) {
        tx.pending.put(id, "PLACED");
        // Like @TransactionalEventListener(phase = AFTER_COMMIT)
        tx.afterCommit.add(() -> emailsSent.add("confirmation for " + id));
    }

    static void commit(Tx tx) {
        table.putAll(tx.pending);
        tx.afterCommit.forEach(Runnable::run);
    }

    static void rollback(Tx tx) {
        tx.pending.clear(); // hooks are discarded, never run
    }

    public static void main(String[] args) {
        Tx test = new Tx();
        placeOrder(test, "o-1");
        System.out.println("inside tx, pending: " + test.pending);
        rollback(test); // what a @Transactional test does at the end
        System.out.println("after rollback: table=" + table + " emails=" + emailsSent);

        Tx real = new Tx();
        placeOrder(real, "o-2");
        commit(real); // what production does
        System.out.println("after commit:   table=" + table + " emails=" + emailsSent);
    }
}
```

```output
inside tx, pending: {o-1=PLACED}
after rollback: table={} emails=[]
after commit:   table={o-2=PLACED} emails=[confirmation for o-2]
```

This is a model, not Spring: the real mechanism is `TransactionSynchronization` callbacks registered with the transaction manager, which Spring discards on rollback. The consequence is the same. A `@Transactional` test of "placing an order sends a confirmation" can never pass, and worse, a test that does not check the email will pass while the listener is broken.

The full list of things rollback-based tests hide:

| Hidden behaviour | Why | How to test it |
|---|---|---|
| `@TransactionalEventListener(AFTER_COMMIT)` and other after-commit callbacks | They run only on commit | Commit (`@Commit`, or no test transaction) and clean up explicitly |
| Deferred constraints (`DEFERRABLE INITIALLY DEFERRED`) | PostgreSQL checks them at commit | Commit, expect the exception from the commit |
| Missing flush | Pending changes were never sent, so their errors never happen | `saveAndFlush` / `em.flush()` before asserting |
| Reads served from the persistence context | The same `EntityManager` returns cached objects | `em.clear()` before reading, or read with `JdbcTemplate` |
| `LazyInitializationException` | The test transaction keeps the session open, so lazy loading works in the test but fails in production after the service's transaction ends | Test the service boundary without an enclosing test transaction |
| `REQUIRES_NEW` and other transactions | They run in a separate connection that cannot see the test's uncommitted rows, and may block on its locks | Commit setup data first |
| Work on other threads | `@Async` methods, HTTP requests to a `RANDOM_PORT` server and message consumers use their own transactions, untouched by the rollback | Explicit cleanup (truncate) |

The lazy-loading row is the most frequent production surprise. In the test, the whole method is one transaction, so `order.getLines().size()` loads the collection happily. In production, the service method's transaction ends, the controller touches `getLines()`, and Hibernate throws `LazyInitializationException`. The test was not wrong about the data, it was wrong about the transaction boundary. See [[c8-lazy-initialization-exception]].

So when should you use rollback? It is the right default for **repository-level tests** in `@DataJpaTest`, where the code under test does not manage its own transactions and you care about queries and constraints. For **service-level tests** whose behaviour depends on transaction boundaries, events or other threads, remove the test transaction (`@Transactional(propagation = Propagation.NOT_SUPPORTED)` on a `@DataJpaTest` class, or simply no `@Transactional` in a `@SpringBootTest`), let the code commit as it would in production, and clean tables in `@BeforeEach`. Spring's `TestTransaction` utility also lets a test commit part-way (`TestTransaction.flagForCommit(); TestTransaction.end();`) when only one step needs a real commit.

> [!IMPORTANT] Rollback is a cleanup strategy, not a feature under test
> Use rollback to keep repository tests independent. Do not let it decide your transaction boundaries: anything that depends on commit, on another transaction or on another thread must be tested with real commits.

## Migration and Flyway compatibility checks {#c13-schema-migration-tests}

A **schema migration** is a versioned script — `V12__add_order_number_unique.sql` for Flyway — that changes the database structure. Migration tests check that those scripts apply cleanly and that the resulting schema works with the code. They matter because a migration is the one piece of code that runs against production data exactly once, at deploy time, often while the old version of the application is still serving traffic. A failed migration can block a deploy; a careless one can lock a large table or break running instances.

There are four levels of migration testing, each catching a different class of failure.

**1. Migrations apply to an empty database.** If Flyway is on the classpath, Spring Boot runs it when the context starts — including in `@DataJpaTest` and `@SpringBootTest`. So every database test with a real PostgreSQL already proves that all migrations apply in order from scratch, on the production engine. This catches syntax errors, PostgreSQL-specific SQL that is wrong, and ordering mistakes. It only works if tests use PostgreSQL; against H2, a PostgreSQL migration may fail to parse or, worse, a test-only H2 migration set may drift from the real one.

**2. Entities match the schema.** With `spring.jpa.hibernate.ddl-auto=validate`, Hibernate checks every mapped table and column against what Flyway produced. A migration that renames `customer_id` without updating the entity fails at test startup, not in production.

**3. Migrations apply to realistic existing data.** A migration that adds `NOT NULL` to a column passes on an empty database and fails on production rows that hold `NULL`. A data migration that splits `full_name` into two columns needs to be checked against names with no space, multiple spaces or Unicode. Test this by migrating to the version *before* the change, inserting representative rows, then migrating to the latest and asserting on the transformed data:

```java title="SplitNameMigrationTest.java"
// Flyway 10.x API, Testcontainers PostgreSQL, plain JDBC.
@Testcontainers
class SplitNameMigrationTest {

    @Container
    static PostgreSQLContainer<?> pg = new PostgreSQLContainer<>("postgres:16-alpine");

    @Test
    void v13SplitsFullNameIntoFirstAndLast() throws Exception {
        Flyway v12 = Flyway.configure()
            .dataSource(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword())
            .target("12")
            .load();
        v12.migrate();

        try (var c = DriverManager.getConnection(
                pg.getJdbcUrl(), pg.getUsername(), pg.getPassword())) {
            c.createStatement().execute("""
                insert into customers(id, full_name) values
                  (1, 'Ada Lovelace'), (2, 'Plato'), (3, 'José  María Pérez')
                """);
        }

        Flyway.configure()
            .dataSource(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword())
            .load()
            .migrate();

        try (var c = DriverManager.getConnection(
                pg.getJdbcUrl(), pg.getUsername(), pg.getPassword());
             var rs = c.createStatement().executeQuery(
                "select first_name, last_name from customers order by id")) {
            rs.next(); assertThat(rs.getString(1)).isEqualTo("Ada");
                       assertThat(rs.getString(2)).isEqualTo("Lovelace");
            rs.next(); assertThat(rs.getString(1)).isEqualTo("Plato");
                       assertThat(rs.getString(2)).isNull();
            rs.next(); assertThat(rs.getString(1)).isEqualTo("José");
                       assertThat(rs.getString(2)).isEqualTo("María Pérez");
        }
    }
}
```

The test does not start Spring at all; Flyway and JDBC are enough. `target("12")` stops at the version before the change, the insert creates the awkward rows, and the second `migrate()` applies `V13`. The expected values encode the business decision about single names and extra spaces, so this test is also the specification of the migration. The assertions assume `V13` splits on the first run of whitespace; adjust them to whatever rule the migration implements.

**4. Old code works with the new schema.** In a rolling deploy, the migration runs and then instances are replaced one at a time, so for some minutes the *previous* application version runs against the *new* schema. A migration that drops or renames a column the old code still reads breaks those instances. The **expand–contract** pattern avoids it: add the new column (expand), deploy code that writes both and reads the new one, backfill, and only in a later release drop the old column (contract). A CI check can enforce it by running the previous release's repository tests against the new migrations, or more cheaply by a review rule or a linter that flags `DROP COLUMN` and `RENAME` in the same release as the code change. See [[c7-schema-migrations]].

Two Flyway safeguards are worth enabling: `validateOnMigrate` (the default) fails if an already-applied script's checksum changed, which catches someone editing an old migration; and `cleanDisabled=true` (the default since Flyway 9) prevents `flyway clean` from wiping a real database if a test configuration is accidentally pointed at it.

> [!TIP] Also test the slow path
> PostgreSQL rewrites or locks some tables during certain `ALTER TABLE` operations, and `CREATE INDEX` without `CONCURRENTLY` blocks writes for its duration. These do not fail in tests on small tables. Review migrations for lock behaviour separately; [[c7-transactional-ddl]] explains which DDL runs inside a transaction.

## Asserting SQL side effects {#c13-sql-assertion}

A **SQL side effect** is any change your code makes in the database beyond what the method returns: rows inserted into an audit table, a status flag updated, a `version` column incremented, child rows deleted by a cascade, a timestamp set by a trigger. Asserting them means checking the database's actual state after the action — ideally independently of the code that wrote it — and sometimes checking *what SQL ran*, such as how many queries a method issued.

The first rule is to **read through a different path than the one that wrote**. If the service saved an entity through JPA and the test reads it back through the same `EntityManager`, the test may get the cached Java object without any SQL, proving only that Java can hold a reference. Reading with `JdbcTemplate` (or after `em.flush(); em.clear();`) proves the row is in the table with the right column values:

```java title="CancelOrderTest.java"
// @DataJpaTest slice with the service imported; PostgreSQL via Testcontainers as above.
@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
@Import(OrderService.class)
class CancelOrderTest extends PostgresTestBase {

    @Autowired OrderService service;
    @Autowired TestEntityManager em;
    @Autowired JdbcTemplate jdbc;

    @Test
    void cancellingSoftDeletesAndWritesAudit() {
        Long id = em.persistAndFlush(new Order("ORD-9", "cust-1", Status.OPEN, NOW)).getId();
        em.clear();

        service.cancel(id, "customer request");
        em.flush();

        Map<String, Object> row = jdbc.queryForMap(
            "select status, cancelled_at, version from orders where id = ?", id);
        assertThat(row.get("status")).isEqualTo("CANCELLED");
        assertThat(row.get("cancelled_at")).isNotNull();
        assertThat(row.get("version")).isEqualTo(1L);

        Integer audits = jdbc.queryForObject(
            "select count(*) from order_audit where order_id = ? and action = 'CANCEL'",
            Integer.class, id);
        assertThat(audits).isEqualTo(1);
    }
}
```

`PostgresTestBase` stands for a shared base class that declares the container and `@DynamicPropertySource` once, so every database test reuses the same configuration and Spring context. The `JdbcTemplate` reads share the test's transaction and connection, so after `em.flush()` they see the uncommitted changes. Each assertion encodes a requirement: the order is soft-deleted (row still present, status changed), the timestamp is set, optimistic locking advanced the version from `0` to `1`, and exactly one audit row exists — "exactly", because a bug that writes two audit rows is still a bug. The assertion that the `version` column is a `Long` depends on the column type (`bigint`); for an `integer` column JDBC returns an `Integer`.

The second kind of assertion is about **the SQL itself**. The classic case is the N+1 problem: a method that loads 50 orders and then lazily loads each order's lines issues 51 queries, fine in a test with three rows, painful in production. Hibernate's statistics (`spring.jpa.properties.hibernate.generate_statistics=true`) expose a counter of prepared statements that a test can reset and read, or a library such as `datasource-proxy` can count queries per type. Asserting "loading the order list with lines executes at most 2 statements" turns a performance property into a regression test. See [[c8-nplus1-tests]].

Keep these assertions targeted. Counting queries is valuable for known hot paths; asserting the exact SQL text Hibernate generates is brittle and breaks on harmless upgrades. Assert **observable state** and **query counts**, not query strings.

> [!MISTAKE] Asserting on the object you just saved
> `repo.save(order); assertThat(repo.findById(id).get().getStatus())...` inside one transaction usually returns the same in-memory instance, with no `SELECT` at all. Flush and clear first, or read with `JdbcTemplate`, so the database is what answers.

## H2 vs real PostgreSQL gaps {#c13-h2-vs-postgres}

**H2** is a small database written in Java that can run in memory inside the test's JVM. For years it was the default for Spring tests: no installation, starts in milliseconds, wiped when the JVM exits. It even offers a **compatibility mode** (`jdbc:h2:mem:test;MODE=PostgreSQL`) that accepts some PostgreSQL syntax. The trouble is that compatibility mode imitates parts of PostgreSQL's SQL dialect; it is not PostgreSQL. Tests that pass on H2 tell you how your code behaves on H2.

The gaps fall into a few groups:

| Area | PostgreSQL 16 | H2 (2.x, even in PostgreSQL mode) | Effect on tests |
|---|---|---|---|
| Types | `jsonb` with operators (`->>`, `@>`), arrays, `inet`, ranges, enums created with `CREATE TYPE` | No `jsonb` operators; partial or missing support for the others | Queries on these fail on H2 or must be rewritten for tests |
| Schema features | Partial indexes (`CREATE INDEX … WHERE`), GIN/GiST indexes, extensions such as `pg_trgm` | Not supported | Migrations need an H2-only variant, which then drifts |
| Procedural code | Triggers and functions in PL/pgSQL | Triggers are Java classes; no PL/pgSQL | Trigger-based behaviour is untestable |
| Security | Row-level security policies | None | Authorization in the database is untested |
| Concurrency | MVCC with PostgreSQL's isolation semantics, row locks, `SELECT … FOR UPDATE` behaviour | Its own MVCC and locking implementation | Locking and isolation tests prove nothing about production |
| Text and time | Collation-dependent ordering, `timestamptz` semantics | Different defaults | `ORDER BY name` and time-zone handling can differ |
| Errors | Specific SQLSTATE codes and messages | Different codes | Exception translation and retry logic on error codes differ |

Two consequences are worse than the obvious "some queries fail". First, the **schema diverges**: a team that cannot run its PostgreSQL migrations on H2 lets Hibernate generate the schema for tests (`create-drop`), so tests run against a schema production never has — no partial indexes, maybe different column types, no triggers. Second, **false confidence**: a native query can parse on both and return different results, for example ordering text differently, and the test happily passes.

H2 still has a place. For a library or a tutorial that must run with zero infrastructure, or for simple CRUD where every query is portable JPQL, it is fast and convenient. But since Testcontainers made a real PostgreSQL a dependency like any other — a few seconds to start once per test run, reused across classes — the default for application tests has shifted to the real engine, at the version production runs. The cost is Docker on every developer machine and CI agent, and a few seconds of startup; the benefit is that a passing database test means something about production.

| Question | H2 in memory | PostgreSQL in Testcontainers |
|---|---|---|
| Startup | Milliseconds | A few seconds (once per JVM with a shared container) |
| Needs Docker | No | Yes |
| Runs real migrations | Often not | Yes |
| PostgreSQL-specific types, indexes, triggers | No | Yes |
| Isolation and locking match production | No | Yes, if versions match |

> [!INTERVIEW] "Why not just use H2 for repository tests?"
> A good answer names concrete gaps (`jsonb`, partial indexes, PL/pgSQL triggers, locking semantics), explains schema divergence (migrations that cannot run on H2), and gives the trade-off: Testcontainers costs Docker and a few seconds but tests the engine production uses.

## In real systems

A typical Spring Boot service keeps one PostgreSQL container per test JVM, declared in a base class or a `@TestConfiguration` with `@ServiceConnection` ([[c6-testcontainers-serviceconnection]]), so all database tests share one container and, ideally, one Spring context per slice type. Repository tests use `@DataJpaTest` with rollback; service tests that depend on commits use `@SpringBootTest` without a test transaction and truncate tables before each test. Every CI run applies all migrations from scratch on the production PostgreSQL major version, with `ddl-auto=validate`, and migration-specific tests exist for data-transforming changes.

Some teams add a step that restores an anonymised production snapshot and runs pending migrations against it before release, to catch data-dependent failures and measure how long each migration takes. Others run the previous release's test suite against the new schema to enforce expand–contract compatibility.

## Trade-offs and alternatives

Real-database tests are slower than unit tests and need Docker, and they can become flaky if tests share mutable data (see [[c13-shared-fixtures]]). In return they are the only tests that verify SQL, constraints, migrations and transaction behaviour on the engine that matters.

Alternatives cover parts of the ground. A **fake in-memory repository** is ideal for unit-testing service logic, but it is a second implementation that can disagree with the real one. **H2** is acceptable for portable JPQL-only persistence and zero-infrastructure projects. **DBUnit**-style dataset comparisons suit reporting-heavy systems but are verbose to maintain. Testing against a **shared development database** is the option to avoid: it is not hermetic, and tests interfere with each other and with people.

## Common mistakes

- **Leaving `@DataJpaTest` on its embedded default.** The tests run on H2 while production runs PostgreSQL. Use `Replace.NONE` with a container.
- **Letting Hibernate create the test schema.** Run the real migrations and set `ddl-auto=validate`.
- **No flush, no clear.** Constraint errors never fire and reads come from memory. Use `saveAndFlush`, `em.flush()`, `em.clear()`.
- **Testing commit-dependent behaviour inside a rolled-back test.** After-commit listeners, deferred constraints and lazy-loading boundaries need real commits.
- **Inserting only matching rows.** A query filter that does nothing still passes. Insert rows that must be excluded.
- **Mocking the repository and calling it a database test.** The mock returns what you told it; the query never runs.
- **Testing migrations only on an empty database.** Data-transforming and constraint-adding migrations need representative existing rows.

## Interview perspective

**"How do you test a JPA repository?"** `@DataJpaTest` against PostgreSQL in Testcontainers with `Replace.NONE`, real Flyway migrations, `ddl-auto=validate`; focus on custom queries, constraints and mappings; flush and clear so the database answers.

**"What is the risk of `@Transactional` test rollback?"** Nothing commits, so after-commit listeners, deferred constraints and other transactions or threads behave differently; lazy loading works in the test but not in production. Use rollback for repository tests and real commits plus explicit cleanup for service tests.

**"How do you test a migration?"** Every test run migrates from empty on the real engine; `validate` checks entities; data-transforming migrations get a test that migrates to the previous version, inserts awkward data, migrates forward and asserts; schema changes follow expand–contract so old code keeps working during rolling deploys.

**Follow-up**: "How would you catch an N+1 regression?" — count statements with Hibernate statistics or `datasource-proxy` around the call and assert an upper bound.

## Practice

1. Take a repository with a custom query and write a `@DataJpaTest` that inserts at least one row excluded by each condition in the query.
2. Write a test showing that a duplicate value violates a unique constraint, first with `save` and then with `saveAndFlush`, and explain the difference you observe.
3. Write a service test that proves an `@TransactionalEventListener(phase = AFTER_COMMIT)` fires, without using a test-managed transaction.
4. Design a migration that adds `NOT NULL` to an existing nullable column, and the test that proves it works on a database that already contains `NULL` values.
5. List three features of your production schema that H2 could not run, and say how each would affect a test suite on H2.

```quiz
Q: A `@DataJpaTest` saves an entity that violates a unique constraint with `repo.save(...)` and expects `DataIntegrityViolationException`, but no exception is thrown. What is the most likely reason?
- [ ] `@DataJpaTest` disables database constraints
- [x] The `INSERT` was not flushed before the assertion, and the test transaction rolled back without ever sending it
- [ ] Unique constraints are only checked at commit in PostgreSQL
- [ ] Spring Data does not translate constraint exceptions
> With a sequence-generated id, Hibernate may delay the `INSERT` until flush. The test ends with a rollback, so the statement never reaches PostgreSQL. `saveAndFlush` forces it inside the lambda. Ordinary unique constraints are checked per statement; only those declared `DEFERRABLE INITIALLY DEFERRED` wait for commit.
```

```quiz
Q: Which behaviour can a test that relies on automatic `@Transactional` rollback NOT observe?
- [ ] A `NOT NULL` violation on flush
- [ ] The rows returned by a native query
- [x] A `@TransactionalEventListener` configured to run after commit
- [ ] An optimistic-locking version increment after flush
> After-commit callbacks are registered with the transaction and discarded on rollback, so they never run. Constraint checks, query results and version increments all happen when SQL is flushed inside the transaction, which a rolled-back test can observe as long as it flushes.
```

```quiz
Q: Why is running repository tests on H2 in PostgreSQL compatibility mode risky for a PostgreSQL application?
- [ ] H2 cannot run JPQL
- [ ] H2 is slower than PostgreSQL
- [x] It emulates only part of PostgreSQL's dialect; types, indexes, triggers, locking and ordering can differ, so tests may pass on H2 and fail in production
- [ ] Compatibility mode requires a PostgreSQL licence
> H2 runs portable JPQL and is fast, which is why it was popular. But it lacks `jsonb` operators, partial indexes and PL/pgSQL, and its locking and collation differ. Teams often end up with a test-only schema that production never has, so green tests say little about the real database.
```

## Quick revision {#quick-revision}

- Database test = persistence code against a real engine: queries, constraints, mappings, transactions, migrations.
- `@DataJpaTest`: JPA + repositories + Flyway + `TestEntityManager`; transactional with rollback; shows SQL; replaces `DataSource` with embedded DB by default → use `@AutoConfigureTestDatabase(replace = NONE)` with a container.
- Set `ddl-auto=validate` so entities are checked against the migrated schema.
- `flush()` sends SQL; `clear()` empties the first-level cache; `saveAndFlush` makes constraint errors happen now, translated to `DataIntegrityViolationException`.
- After an error, PostgreSQL aborts the transaction; put the failing statement last.
- Rollback hides: after-commit listeners, deferred constraints, lazy-loading boundaries, `REQUIRES_NEW`, other threads. Use `@Commit`, `NOT_SUPPORTED`, or `TestTransaction` plus explicit cleanup.
- Migration tests: apply from empty on real engine; `validate`; migrate to N-1, insert awkward data, migrate, assert; expand–contract for rolling deploys; keep `validateOnMigrate` and `cleanDisabled`.
- SQL side effects: read via `JdbcTemplate` or after flush+clear; assert exact counts; count statements for N+1; never assert SQL strings.
- H2 lacks `jsonb` ops, partial/GIN indexes, PL/pgSQL triggers, RLS; differs in locking, collation, error codes. Prefer PostgreSQL in Testcontainers at the production version.

## Key takeaways {#key-takeaways}

- Mocked repositories never run SQL; only a real database shows whether queries, constraints and mappings work.
- Run `@DataJpaTest` against PostgreSQL in a container, with real migrations and schema validation.
- Flush and clear so the database, not Hibernate's cache, answers your assertions.
- Test rollback is a cleanup tool; behaviour that depends on commits, other transactions or other threads needs real commits.
- Migrations need testing against existing data and against the previous code version, not just an empty database.
- H2 tests describe H2; use the production engine and version for tests you want to trust.
