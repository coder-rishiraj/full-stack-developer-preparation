---
summary: An integration test checks that several real parts of a system work together — Spring wiring, SQL against a real database, HTTP serialization, security filters, message brokers. You will learn how to choose the scope of each test, which collaborators to keep real, and how to keep integration suites deterministic, isolated and fast enough to run on every merge.
difficulty: intermediate
minutes: 55
objectives:
  - Explain what an integration test proves that a unit test with mocks cannot
  - Choose between narrow and broad integration tests for a given risk
  - Decide which collaborators to keep real and which to replace with a double, and justify it
  - Design test data setup and cleanup so tests stay independent of order
  - Diagnose non-hermetic tests and shared-fixture pollution and apply the fix for each
---

## Introduction

Imagine a checkout service whose unit tests all pass. The pricing logic is right, the validation is right, the order state machine is right. Then you deploy it, and the first real request fails: the repository's custom query uses a column name that was renamed in last week's migration. No unit test could have caught that, because every unit test replaced the repository with a mock that returned whatever the test told it to.

An **integration test** exercises several real components together and checks that they cooperate. Instead of asking "is this method correct?", it asks "when these parts are connected the way production connects them, does the behaviour come out right?". In a Spring Boot service the parts are usually:

- the **Spring application context** — are the beans created, injected and configured as you expect?
- the **database** — does the SQL that Hibernate or your native query produces actually run on PostgreSQL 16, with its constraints, types and transactions?
- the **web layer** — does JSON deserialize into your DTOs, do validation errors become `400` responses, do security filters reject unauthenticated calls?
- **infrastructure clients** — does the Kafka producer serialize the event, does the Redis cache read back what it wrote?

Integration tests sit in the middle of the test pyramid from [[c13-testing-strategy]]: fewer than unit tests, more than end-to-end tests. They are slower — seconds rather than milliseconds — because they start real things. In exchange they catch a whole class of bugs that only appear at the seams: configuration mistakes, mapping errors, SQL dialect differences, transaction boundaries, serialization formats.

This lesson is about the *design* of integration tests: how wide to make each one, what to keep real, how to manage data, and how to stop them becoming flaky. The tools have their own lessons: [[c13-spring-boot-testing]] covers Spring's test annotations, [[c13-testcontainers]] runs real databases and brokers in Docker, [[c13-api-testing]] and [[c13-database-testing]] go deep on the two most common kinds.

## Before you start

- **Unit testing** — the Arrange–Act–Assert shape and what makes a test fast and isolated. See [[c13-unit-testing]].
- **Test doubles** — stubs, mocks and fakes, and how Mockito creates them. See [[c13-mockito]] and [[c13-stubs-mocks-fakes]].
- **The Spring application context** — beans, injection and profiles, because most Java integration tests start one. See [[c5-applicationcontext]] and [[c5-profiles]].
- **Database transactions** — commit, rollback and isolation, because test data cleanup depends on them. See [[c7-transactions]].

## The intuition

Think of a car factory. Each supplier tests its own part on a bench: the brake caliper squeezes with the right force, the pedal moves the right distance. Those are unit tests. But a car with a perfect caliper and a perfect pedal can still fail to stop if the hydraulic line between them is the wrong diameter. So the factory also runs **assembly tests**: bolt the pedal, line and caliper together and press the pedal.

An integration test is the assembly test. It deliberately includes the connections, because the connections are where the bug lives. The analogy also explains the cost: an assembly test needs a partly built car, takes longer, and when it fails you know *something* in the assembly is wrong, not which bolt. That is why you do not test every caliper tolerance on the assembled car — you test those on the bench and use the assembly test to check the joins.

## What an integration test proves

A unit test with mocks proves something conditional: *if* every collaborator behaves the way the mock says, *then* this class is correct. The weakness is the "if". Mocks are written by the same developer who wrote the code, from the same understanding, so a misunderstanding about a collaborator ends up in both places and the test passes.

The program below makes that concrete. `PriceService` asks a `TaxRates` collaborator for a country's tax rate. The real collaborator is keyed by ISO country codes (`GB`, `DE`). The calling code passes `"uk"`. A stub that answers every country hides the mistake.

```java title="Collab.java"
import java.math.BigDecimal;
import java.util.Map;

public class Collab {
    interface TaxRates { BigDecimal rateFor(String country); }

    // The real collaborator: keys are ISO 3166 codes, unknown countries are rejected.
    static class TableTaxRates implements TaxRates {
        private final Map<String, BigDecimal> rates =
            Map.of("GB", new BigDecimal("0.20"), "DE", new BigDecimal("0.19"));

        public BigDecimal rateFor(String country) {
            BigDecimal r = rates.get(country);
            if (r == null) throw new IllegalArgumentException("unknown country " + country);
            return r;
        }
    }

    static class PriceService {
        private final TaxRates taxes;
        PriceService(TaxRates taxes) { this.taxes = taxes; }

        BigDecimal gross(BigDecimal net, String country) {
            // Bug: callers pass "uk", but the real table expects "GB".
            return net.add(net.multiply(taxes.rateFor(country)));
        }
    }

    public static void main(String[] args) {
        TaxRates stub = country -> new BigDecimal("0.20"); // answers anything
        System.out.println("with stub: " + new PriceService(stub).gross(new BigDecimal("100"), "uk"));
        try {
            new PriceService(new TableTaxRates()).gross(new BigDecimal("100"), "uk");
        } catch (IllegalArgumentException e) {
            System.out.println("with real: " + e.getMessage());
        }
    }
}
```

```output
with stub: 120.00
with real: unknown country uk
```

The stubbed test is green and wrong. The moment the real collaborator is plugged in, the disagreement about country codes surfaces. Real systems have the same shape with bigger collaborators: a mocked repository cannot tell you the query has a typo, a mocked `ObjectMapper` cannot tell you a field is serialized as `createdAt` when the client expects `created_at`, and a test that disables security cannot tell you the endpoint is accidentally public.

So an integration test proves **that the contract between components is the one each side assumes**. Typical failures it catches:

| Seam | Bug only an integration test sees |
|---|---|
| Spring wiring | Two beans of the same type and no `@Primary`; a `@ConfigurationProperties` prefix typo; a missing `@EnableScheduling` |
| Persistence | Native query uses PostgreSQL-only syntax that the in-memory database accepted differently; a `NOT NULL` column the entity never sets |
| Transactions | `@Transactional` on a private method (ignored by the proxy); lazy loading outside a transaction |
| Web | Wrong `Content-Type`; date format mismatch; validation annotations missing `@Valid` so they never run |
| Messaging | Producer and consumer configured with different serializers |

## The anatomy of a Spring integration test

Most Java backend integration tests follow the same skeleton: start some or all of the Spring context, point it at real infrastructure, drive it through a public entry point, then assert on the observable result. The example below is a broad one: it starts the whole application on a random port, connects it to a PostgreSQL container, sends a real HTTP request and checks both the response and the database.

```java title="CheckoutFlowIT.java"
// Spring Boot 3.x, JUnit 5, Testcontainers 1.x, AssertJ.
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(webEnvironment = RANDOM_PORT)
@Testcontainers
class CheckoutFlowIT {

    @Container
    static PostgreSQLContainer<?> pg = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", pg::getJdbcUrl);
        r.add("spring.datasource.username", pg::getUsername);
        r.add("spring.datasource.password", pg::getPassword);
    }

    @Autowired TestRestTemplate rest;
    @Autowired JdbcTemplate jdbc;

    @Test
    void placingAnOrderStoresItAndReturns201() {
        var body = Map.of("productId", 1, "quantity", 2);

        var response = rest.postForEntity("/api/v1/orders", body, OrderResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Long id = response.getBody().id();
        Integer qty = jdbc.queryForObject(
            "select quantity from orders where id = ?", Integer.class, id);
        assertThat(qty).isEqualTo(2);
    }
}
```

This is a fragment of a project, not a standalone program: it needs the application's own classes (`OrderResponse`, the controller and the `orders` table from its migrations) and the `spring-boot-starter-test` and Testcontainers dependencies. Walk through what each part is for:

- `@SpringBootTest(webEnvironment = RANDOM_PORT)` builds the full application context and starts the embedded server on a free port. A random port matters on CI machines that run several builds at once: a fixed `8080` would collide.
- `@Testcontainers` and `@Container` start a PostgreSQL Docker container before the tests in this class and stop it afterwards. Because the field is `static`, one container serves every test in the class.
- `@DynamicPropertySource` runs before the context starts and injects the container's JDBC URL and credentials. Without the username and password lines, Spring would try its defaults and fail to connect. (Spring Boot 3.1+ also offers `@ServiceConnection`, which does this wiring for you — see [[c6-testcontainers-serviceconnection]].)
- `TestRestTemplate` is an HTTP client pre-configured with the random port, so `"/api/v1/orders"` goes over a real socket into the real servlet stack: filters, Jackson, validation, controller, service, repository, PostgreSQL.
- The final assertion reads the table directly. Checking the response alone would not prove the row was committed; checking the database proves the whole path persisted it.

### How it runs internally

```mermaid title="What happens when a @SpringBootTest integration test runs"
sequenceDiagram
    participant J as JUnit
    participant TC as Testcontainers
    participant S as Spring TestContext
    participant App as App (random port)
    participant DB as PostgreSQL container
    J->>TC: start static @Container
    TC->>DB: docker run postgres:16-alpine
    J->>S: build or reuse cached context
    S->>App: create beans, run migrations, start server
    App->>DB: Flyway migrate
    J->>App: HTTP POST /api/v1/orders
    App->>DB: INSERT ... COMMIT
    App-->>J: 201 Created
    J->>DB: SELECT quantity
```

The expensive step is building the context. Spring's TestContext framework **caches contexts** keyed by their configuration (annotations, active profiles, properties, mocked beans). A second test class with exactly the same configuration reuses the started application; one that adds a different `@MockitoBean` or property gets a brand-new context. This is why suites that sprinkle slightly different configurations across classes become slow, and why `@DirtiesContext`, which throws a context away, should be rare. [[c13-context-caching]] covers the rules in detail.

## Narrow vs broad integration tests {#c13-narrow-vs-broad}

"Integration test" covers a wide range. At one end, a test checks one class against one real external thing — a repository against a real PostgreSQL, a Kafka producer against a real broker. At the other, a test starts the entire service and pushes a request through every layer. Martin Fowler's terms for these are **narrow integration tests** and **broad integration tests**, and choosing between them is the main design decision for each test you write.

A **narrow integration test** exercises the code that talks to one external system, with everything else left out or replaced. The point is to check *that one seam*. In Spring the narrow tests are usually **test slices**: `@DataJpaTest` starts only the persistence beans, `@WebMvcTest` only the web layer, `@JsonTest` only Jackson. A slice starts in a second or two, fails for one reason, and points straight at the broken seam.

A **broad integration test** starts many components — typically the whole application with `@SpringBootTest` — and drives a user-level operation through them. It checks that the seams *together* produce the right outcome: the request is authenticated, validated, priced, stored, and an event is published. It catches problems no slice can, such as a bean that works alone but is wired to the wrong implementation in the full context, or a security rule that only applies when the real filter chain is present.

| | Narrow | Broad |
|---|---|---|
| Starts | One slice of the context plus one real dependency | Full context, server, all real infrastructure |
| Typical Spring tool | `@DataJpaTest`, `@WebMvcTest`, `@JsonTest`, `@RestClientTest` | `@SpringBootTest(webEnvironment = RANDOM_PORT)` |
| Time per class | About 1–3 s plus container start | Several seconds, more for a large app |
| A failure tells you | Which seam is broken | That *something* on the path is broken |
| Number in a healthy suite | Many — one or more per adapter | Few — one per critical journey |

The usual guidance is: **test each seam narrowly, then cover each critical journey once broadly**. For an order service that might mean a `@DataJpaTest` for every custom repository query, a `@WebMvcTest` for every controller's error mapping, a narrow test of the payment client against a stubbed HTTP server, and then two or three `@SpringBootTest` tests: place an order, cancel an order, reject an unauthenticated request.

Why not make everything broad? Three reasons. First, **speed**: broad tests are slow, and a slow suite is run less often, which delays feedback. Second, **diagnosis**: when a broad checkout test fails, the cause could be in any of a dozen classes, and someone has to dig. Third, **combinatorics**: a journey through five components, each with four interesting cases, has 4⁵ = 1,024 combinations. You cannot test them broadly; you test each component's four cases narrowly and trust a few broad tests to prove the wiring.

Why not make everything narrow? Because the seams between slices are themselves seams. A `@WebMvcTest` replaces the service with a mock, and a `@DataJpaTest` has no controller. Nothing in the narrow tests checks that the controller calls the service the repository-backed bean actually provides, under the real transaction configuration. A small number of broad tests closes that gap.

> [!TIP] Name the risk first
> Before writing an integration test, write one sentence: "this test would fail if ___". If the blank names one seam (the query, the JSON shape), make it narrow. If it names the interaction of several ("the order is saved and the event is published in the same transaction"), make it broad.

## Real collaborators vs doubles {#c13-real-collaborators}

Every integration test has to decide, for each collaborator, whether to use the **real** one or a **test double** — a stand-in such as a stub, mock or fake (see [[c13-stubs-mocks-fakes]]). The decision is what gives an integration test its meaning: the components you keep real are the ones whose integration you are actually testing. Replace too much and the "integration" test is an expensive unit test; replace too little and it depends on systems you do not control.

A useful rule is to sort collaborators by **who owns them** and **whether they are deterministic**:

| Collaborator | Typical choice in integration tests | Why |
|---|---|---|
| Your own classes (services, mappers, validators) | Real | They are what you are testing; mocking them hides wiring bugs |
| Your database, cache, broker | Real, in a container | Their behaviour (SQL dialect, constraints, serialization) is the main source of integration bugs |
| A third-party HTTP API you call (payments, email, maps) | Stubbed HTTP server such as WireMock | You do not control its availability, rate limits or test data; calling it makes tests flaky and may cost money |
| Another team's service | Stub plus a contract test | A stub keeps your test hermetic; the contract test ([[c13-contract-testing]]) checks the stub matches reality |
| Clock, random numbers, UUIDs | Controlled (fixed `Clock`, seeded `Random`, injected id generator) | Real values make results change between runs |

The principle behind the table: **keep it real when you own it or can run it locally; double it when it is remote, costly or non-deterministic**. Your PostgreSQL is not something to mock: it is exactly where integration bugs live, and Testcontainers makes running the real version cheap. A payment provider is different. You cannot run it locally, its sandbox may be down, and you cannot make it return "card declined" on demand. There a double is not a compromise, it is the only way to test the declined path at all.

Notice the double for an external HTTP API is a *stub server*, not a Mockito mock of your client class. The difference matters. If you mock `PaymentClient`, your own HTTP code — URL building, headers, JSON mapping, timeout configuration, error handling for a `503` — never runs. With a stub server, the real `PaymentClient` sends a real HTTP request to `localhost`, and only the far side is fake:

```java title="PaymentClientIT.java"
// WireMock 3.x JUnit 5 extension; Spring Boot 3.x.
@SpringBootTest
class PaymentClientIT {

    @RegisterExtension
    static WireMockExtension payments = WireMockExtension.newInstance()
        .options(wireMockConfig().dynamicPort())
        .build();

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("payments.base-url", payments::baseUrl);
    }

    @Autowired PaymentClient client;

    @Test
    void declinedCardBecomesPaymentDeclinedException() {
        payments.stubFor(post("/v1/charges").willReturn(
            aResponse().withStatus(402)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"error\":\"card_declined\"}")));

        assertThatThrownBy(() -> client.charge("order-1", 4999))
            .isInstanceOf(PaymentDeclinedException.class);
    }
}
```

The fragment assumes the project's own `PaymentClient` reads its base URL from a `payments.base-url` property. The test proves things a Mockito mock could not: that the client posts to `/v1/charges`, that it treats `402` as a decline rather than a generic failure, and that it parses the error body.

### Where the line gets blurry

Spring tests offer `@MockitoBean` (Spring Framework 6.2 / Boot 3.4+; it replaces the older `@MockBean`, deprecated in Boot 3.4) to swap a bean for a mock inside an otherwise real context. It is useful, but each use has two costs. It removes that bean from the integration — so a test that mocks the service in an "integration" test of the controller is really a slice test. And each distinct set of mocked beans creates a separate cached context, slowing the suite. Use it for genuinely external things (an email sender, a third-party client) rather than for your own services. [[c13-mockbean-spybean]] covers the mechanics and [[c13-when-not-to-mock]] the judgement.

A **fake** — a working, simplified implementation such as an in-memory repository — is the other option. Fakes are fast and deterministic, but they are code that can drift from the real thing. An in-memory `OrderRepository` that does not enforce the unique constraint on order numbers will let a test pass that fails in production. Fakes are good for unit tests of services; integration tests are the place to use the real thing precisely so that drift is impossible.

> [!MISTAKE] Mocking the thing under test
> A `@SpringBootTest` with `@MockitoBean` on the repository, the service and the event publisher starts a slow Spring context to test almost nothing. If most of the collaborators need to be mocked, write a unit test instead; if they should be real, remove the mocks.

## Test data setup and cleanup {#c13-test-data-management}

An integration test against a real database needs data: a product to order, a customer to own the order, perhaps a discount code. **Test data management** is the practice of creating exactly the data each test needs, in a way that is readable, and removing or isolating it so it cannot affect another test. Most flaky integration suites have a data problem at their root, so this deserves deliberate design.

### Setting data up

There are three common ways to arrange data, and they suit different situations.

**Through the application's own API or repositories.** The test calls `productRepository.save(...)` or posts to `/api/v1/products` in its arrange step. The data is created the way production creates it, so it is always valid against the current schema and business rules. The cost is speed and coupling: if creating a product requires a category and a supplier, every test has to build those too. **Test data builders** solve the verbosity:

```java title="TestData.java"
// A builder with sensible defaults: tests state only what matters to them.
final class ProductBuilder {
    private String sku = "SKU-" + java.util.UUID.randomUUID();
    private String name = "Test product";
    private long priceCents = 1_000;
    private int stock = 10;

    static ProductBuilder aProduct() { return new ProductBuilder(); }
    ProductBuilder outOfStock() { this.stock = 0; return this; }
    ProductBuilder pricedAt(long cents) { this.priceCents = cents; return this; }
    Product build() { return new Product(sku, name, priceCents, stock); }
}
```

A test then reads `repo.save(aProduct().outOfStock().build())`, which says exactly what the test cares about (the product is out of stock) and nothing it does not. The random SKU also matters: it means two tests, or two runs of the same test, never collide on a unique column.

**With SQL scripts.** Spring's `@Sql("/orders/seed.sql")` runs a script before a test method. Scripts are explicit and fast for large data sets, but they are not checked by the compiler, they break silently when a column is renamed, and the data they create is invisible from the test body — a reader has to open another file to learn why the expected total is `4999`.

**With a shared baseline.** Some teams load a fixed reference data set once (countries, currencies, tax rates) through migrations. That is fine for data that is genuinely constant and read-only. It is harmful for anything tests modify, which leads to the next problem.

### Cleaning up

Each test must start from a state it can predict. There are four standard strategies:

| Strategy | How | Strengths | Weaknesses |
|---|---|---|---|
| Transaction rollback | `@Transactional` on the test class; Spring rolls back after each method | Automatic, fast | Nothing is ever committed, so commit-time behaviour (deferred constraints, `@TransactionalEventListener(AFTER_COMMIT)`) never runs; does not work when the code runs on another thread or the request goes over a real HTTP socket |
| Truncate between tests | `@BeforeEach` runs `TRUNCATE orders, order_lines RESTART IDENTITY CASCADE` | Real commits, simple | Must list tables; slower with many tables |
| Unique data per test | Each test creates its own rows with unique keys and asserts only on those | Allows parallel tests, no cleanup step | Queries like "count all orders" become meaningless; tables grow during a run |
| Fresh database | New container or schema per class | Strongest isolation | Slowest |

The transaction-rollback caveat is the one that surprises people most. In the `CheckoutFlowIT` example earlier, the HTTP request is handled on a server thread, in its own transaction, which commits. Putting `@Transactional` on the test class does nothing for that data: the test's transaction and the server's transaction are unrelated, so the order row stays in the table after the test. For tests with `RANDOM_PORT`, clean up explicitly. [[c13-transactional-rollback]] explains the mechanism.

> [!IMPORTANT] Clean up before, not only after
> Cleaning in `@BeforeEach` is more robust than in `@AfterEach`. If a test crashes or the JVM is killed mid-run, an after-hook may never execute, and the next test inherits the mess. A before-hook guarantees every test starts clean, whatever happened previously.

## Hermetic and deterministic integration tests {#c13-hermetic-tests}

A **hermetic test** is sealed off from everything outside it: it brings or controls every dependency it needs and is not affected by anything else on the machine, the network or the calendar. A **deterministic** test gives the same result every time it runs with the same code. Hermeticity is the main way to achieve determinism: if nothing outside the test can influence it, only the code can change its result.

Unit tests are usually hermetic by construction. Integration tests are not, because they reach real infrastructure, and every reach is a chance to pick up something unpredictable. The common sources and their fixes:

| Source of non-determinism | Symptom | Hermetic fix |
|---|---|---|
| Shared dev or staging database | Passes on one machine, fails on another; fails when a colleague runs at the same time | A per-run database in a container |
| Remote third-party API | Fails when the sandbox is down or rate-limits | A local stub server (WireMock) |
| System clock | Fails around midnight, month-end, daylight-saving changes, or on CI in a different time zone | Inject a `java.time.Clock` and fix it in tests |
| Random values and UUIDs | Assertions on generated ids fail | Inject the generator, or assert on shape rather than value |
| Asynchronous processing | Assertion runs before the consumer finishes; fails under CI load | Poll with a timeout (Awaitility) instead of `Thread.sleep` |
| Fixed ports and files | "Address already in use" when builds run in parallel | Random ports, temporary directories |
| Image tags like `latest` | A new upstream release changes behaviour overnight | Pin versions: `postgres:16-alpine`, not `postgres:latest` |
| Test order | Passes alone, fails in the suite | Independent data per test (see the next section) |

The clock is the clearest example of a hidden input. Code that calls `Instant.now()` reads a value the test cannot control. Injecting a `Clock` turns time into an ordinary parameter:

```java title="Hermetic.java"
import java.time.*;
import java.util.*;
import java.util.function.Supplier;

public class Hermetic {
    record Coupon(String code, Instant expiresAt) {}

    static class CouponService {
        private final Clock clock;
        private final Supplier<String> ids;

        CouponService(Clock clock, Supplier<String> ids) {
            this.clock = clock;
            this.ids = ids;
        }

        Coupon issue(Duration validFor) {
            return new Coupon(ids.get(), clock.instant().plus(validFor));
        }

        boolean isValid(Coupon c) {
            return clock.instant().isBefore(c.expiresAt());
        }
    }

    public static void main(String[] args) {
        Clock fixed = Clock.fixed(Instant.parse("2026-03-01T10:00:00Z"), ZoneOffset.UTC);
        Iterator<Integer> seq = List.of(1, 2, 3).iterator();
        var service = new CouponService(fixed, () -> "C-" + seq.next());

        Coupon c = service.issue(Duration.ofHours(2));
        System.out.println(c);
        System.out.println("valid now: " + service.isValid(c));

        // Move time forward without sleeping: build a new service on a later clock.
        Clock later = Clock.offset(fixed, Duration.ofHours(3));
        var afterExpiry = new CouponService(later, () -> "unused");
        System.out.println("valid 3h later: " + afterExpiry.isValid(c));
    }
}
```

```output
Coupon[code=C-1, expiresAt=2026-03-01T12:00:00Z]
valid now: true
valid 3h later: false
```

Every line of that output is the same on every machine, in every time zone, on every day. The expiry test takes microseconds instead of three hours, because time is moved, not waited for. In a Spring integration test you get the same effect by declaring a `Clock` bean in the application and overriding it with a fixed one in a test configuration. [[c13-clock-time]] covers the patterns.

Asynchronous code needs the opposite treatment: you cannot fix when a Kafka consumer finishes, so you wait for the *outcome* with a deadline. `Thread.sleep(2000)` is both too long (wasted time on a fast machine) and too short (fails on a loaded CI agent). A polling assertion such as `await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(repo.findById(id)).isPresent())` returns as soon as the condition holds and fails only if it never does. See [[c13-awaitility]].

Containers make the database hermetic but introduce one subtle dependency: Docker itself. A CI agent without Docker cannot run the suite. That is a deliberate, visible requirement — the test fails loudly at startup — rather than hidden non-determinism, which is why it is acceptable.

> [!NOTE] Hermetic is not the same as isolated from reality
> A hermetic test can and should use a real PostgreSQL. What makes it hermetic is that the database is *owned by the test run* — created for it, at a pinned version, with known contents — not that it is fake.

## Shared fixtures and pollution {#c13-shared-fixtures}

A **fixture** is the state a test needs before it runs: objects, rows in a table, a running container, a started Spring context. A **shared fixture** is one that several tests use rather than each building its own. Sharing is often necessary in integration tests — starting PostgreSQL or a Spring context for every test method would make suites unbearably slow — but shared *mutable* state causes **test pollution**: one test leaves behind changes that alter another test's result.

The symptom is distinctive: a test passes when run alone, fails when run with the suite, or fails only in a particular order. The program below simulates two tests sharing an in-memory "table".

```java title="Main.java"
import java.util.*;

public class Main {
    // Shared, mutable state that both "tests" touch: the source of pollution.
    static final List<String> SHARED_USERS = new ArrayList<>();

    static void testRegistersUser() {
        SHARED_USERS.add("ana@example.com");
        check("registers user", SHARED_USERS.size() == 1);
    }

    static void testStartsEmpty() {
        check("starts empty", SHARED_USERS.isEmpty());
    }

    static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS " : "FAIL ") + name);
    }

    public static void main(String[] args) {
        System.out.println("-- order A");
        testStartsEmpty();
        testRegistersUser();

        SHARED_USERS.clear();
        System.out.println("-- order B");
        testRegistersUser();
        testStartsEmpty();
    }
}
```

```output
-- order A
PASS starts empty
PASS registers user
-- order B
PASS registers user
FAIL starts empty
```

Both tests are individually correct. The failure appears only in order B, because `testRegistersUser` leaves a row behind. JUnit 5 runs methods in a deterministic but intentionally unspecified order by default, so a suite like this can pass for months and then fail after someone adds an unrelated test that shifts the order. Real integration suites have the same problem with database rows, cache entries, Kafka topics that still hold old messages, static fields, singleton beans that keep state, and WireMock stubs left registered.

The fix is to separate what is shared from what is mutable:

- **Share expensive, immutable infrastructure.** One PostgreSQL container per test class (a `static @Container`) or per JVM (a singleton container started once in a base class), one cached Spring context. Starting them is the slow part, and they hold no test-specific state by themselves.
- **Never share mutable data.** Each test creates the rows it needs and either cleans the tables in `@BeforeEach` or uses unique keys so it cannot see other tests' rows. Reset stubs (`payments.resetAll()`) and caches between tests.
- **Make assertions local.** "There is exactly one order for customer `c-7f3a`" survives other tests' data; "there is exactly one order" does not.

Spring's context cache is itself a shared fixture, and it can be polluted. A test that changes a singleton bean's state — toggling a feature flag in an in-memory config bean, say — changes it for every later test that reuses the cached context. The heavy-handed fix is `@DirtiesContext`, which forces a rebuild; the better one is to keep beans stateless or reset them in `@BeforeEach`.

Parallel execution raises the stakes. With JUnit's parallel mode on, two tests touch the shared fixture *at the same time*, so order-based reasoning no longer works; only unique-data-per-test or a separate database per worker keeps them apart.

> [!TIP] Find order dependence on purpose
> Configure JUnit to shuffle method order (`junit.jupiter.testmethod.order.default=org.junit.jupiter.api.MethodOrderer$Random` in `junit-platform.properties`). A polluted suite starts failing intermittently in CI, and the logged seed lets you reproduce the failing order. It is better to find pollution this way than after a refactor.

## In real systems

A typical Spring Boot service with a healthy suite looks like this: a few hundred unit tests that run in seconds; a few dozen narrow integration tests — `@DataJpaTest` per repository with custom queries, `@WebMvcTest` per controller, client tests against WireMock — that run in under a minute once containers are up; and a handful of broad `@SpringBootTest` journeys. All tests that need Docker share a single container per JVM through a base class, and every broad test uses the same configuration so the Spring context is built once.

Teams commonly split the build so fast feedback stays fast. Maven's Surefire plugin runs `*Test` classes in the `test` phase; Failsafe runs `*IT` classes in `integration-test` and `verify`. Gradle projects often use a separate `integrationTest` source set or a JUnit `@Tag("integration")` filter. Pull requests run everything that is under roughly ten minutes; anything slower moves to a post-merge or nightly job ([[c13-pr-vs-nightly]]).

Asynchronous flows get special care. A test of "placing an order publishes `OrderPlaced` to Kafka and the inventory consumer reserves stock" starts a Kafka container, sends the HTTP request, and uses Awaitility to wait until the reservation row appears. [[c13-async-messaging-testing]] goes through that pattern.

## Trade-offs and alternatives

Integration tests buy confidence in the seams at the price of speed, debugging effort and infrastructure. Their advantages: they catch configuration, mapping, SQL and serialization bugs that unit tests structurally cannot; they test the code the way it runs; and they make refactors across layers safer. Their costs: each takes seconds instead of milliseconds; they need Docker on every developer machine and CI agent; and when they fail, the failure is further from the cause.

The alternatives each cover part of the same ground. **More test slices** give most of the seam coverage at a fraction of the cost and should carry most of the load. **Contract tests** ([[c13-contract-testing]]) check that two services agree on an API without running both together. **Staging smoke tests** check the real deployment but are too late and too shared to be the main safety net. **End-to-end UI tests** cover a user journey across the whole product but are slower and flakier still.

Integration tests are the right tool for custom SQL, transaction behaviour, security configuration, serialization formats, external clients and a few critical journeys. They are the wrong tool for exhaustive business-rule edge cases (use unit tests) and for performance (use a load-testing tool such as k6 or Gatling, see [[c13-load-testing]]).

## Common mistakes

- **Calling it an integration test but mocking everything.** If the repository, the client and the publisher are all mocked, nothing is integrated. Keep owned infrastructure real and mock only what is external.
- **Using `Thread.sleep` for async results.** It makes tests slow and still flaky. Poll for the outcome with a timeout.
- **Relying on `@Transactional` rollback in `RANDOM_PORT` tests.** The server commits in its own transaction; the rollback does not touch it. Clean tables explicitly.
- **Hard-coded ids and counts.** `findById(1L)` and "expect 3 rows" depend on what other tests and sequences did. Use ids returned by the setup and scope assertions to the test's own data.
- **A different context configuration in every class.** Each unique combination of mocks, profiles and properties starts another Spring context. Standardise on a few base configurations.
- **Testing against a shared staging database.** Results depend on whoever touched it last. Give each run its own database.
- **Unpinned image versions.** `postgres:latest` silently upgrades. Pin the major version you run in production.

## Interview perspective

**"What is the difference between a unit test and an integration test?"** A strong answer is about what is real, not about speed alone: a unit test checks one unit's logic with collaborators controlled or replaced; an integration test runs several real components together to check their contracts — wiring, SQL, serialization, transactions. Mention that each catches bugs the other cannot, and that the pyramid keeps many unit tests and fewer integration tests because of cost.

**"How would you test the checkout flow?"** Interviewers want layering. Unit-test the pricing and validation rules. Narrow-test the repository queries with `@DataJpaTest` against PostgreSQL in Testcontainers, and the controller error mapping with `@WebMvcTest`. Test the payment client against WireMock, including declines and timeouts. Then write one or two `@SpringBootTest` journeys for the happy path and a key failure.

**"Your integration suite takes 30 minutes. What do you do?"** Look for context-cache misses (many distinct configurations, `@DirtiesContext`), containers started per class instead of per JVM, broad tests that should be slices, and `sleep` calls. Then split slow suites into a separate CI stage and consider sharding.

**Follow-ups** often probe flakiness: "This test fails one run in twenty — how do you investigate?" Good answers check for order dependence (run it alone and shuffled), time and time-zone dependence, async races, and shared data, and fix the cause rather than adding retries.

## Practice

1. Take a service you know and list every seam: database, each outbound HTTP client, broker, cache, the web layer. For each, decide whether it deserves a narrow test and write the one-sentence "this test would fail if ___".
2. Find a test in an existing codebase that uses `Instant.now()` or `LocalDate.now()` indirectly. Refactor the code to take a `Clock` and make the test deterministic.
3. Modify the `Main.java` pollution example so that both orders pass, without removing either test's assertion. Then explain which of the four cleanup strategies you used.
4. Write a WireMock-based test for an HTTP client that covers `200`, `404`, `503` and a response slower than the client's read timeout.
5. Explain why adding `@Transactional` to `CheckoutFlowIT` does not remove the order row the test creates.

```quiz
Q: A team's `@SpringBootTest` tests replace the repository, the service and the event publisher with `@MockitoBean`. What is the main problem?
- [ ] Mocked beans are not allowed in `@SpringBootTest`
- [x] Almost nothing real is integrated, yet the test pays the cost of starting a Spring context
- [ ] The mocks make the test non-deterministic
- [ ] It will always fail because the database is missing
> Mocks are allowed and deterministic; the problem is value for cost. With the collaborators mocked, wiring, SQL and serialization never run, so the test proves what a unit test would prove while being far slower and adding another cached context.
```

```quiz
Q: A test passes when run alone and fails when the whole suite runs. What is the most likely cause?
- [ ] The JVM is running out of memory
- [ ] The test uses a fixed clock
- [x] Another test left shared mutable state, such as rows or a modified bean, that this test sees
- [ ] JUnit runs tests in random order by default
> Passing alone and failing in company is the signature of test pollution. A fixed clock removes non-determinism rather than adding it, and JUnit 5's default method order is deterministic but unspecified, not random; pollution shows up whenever the order puts the polluter first.
```

```quiz
Q: Which collaborator is usually best replaced with a stub server in an integration test?
- [ ] The application's PostgreSQL database
- [ ] The application's own pricing service
- [x] A third-party payment provider's HTTP API
- [ ] The Jackson `ObjectMapper`
> You own and can run the database, service and mapper, and they are exactly the seams the test should exercise. A third-party API is remote, may be unavailable or rate-limited, and cannot be made to return failure cases on demand, so a local stub keeps the test hermetic while still running your real HTTP client code.
```

## Quick revision {#quick-revision}

- Integration test = several real components together; proves contracts between them (wiring, SQL, JSON, transactions, security).
- Mocks prove "correct *if* collaborators behave as assumed"; integration tests check the assumption.
- Narrow = one seam (`@DataJpaTest`, `@WebMvcTest`, client vs WireMock); broad = full app (`@SpringBootTest(RANDOM_PORT)`). Many narrow, few broad.
- Keep real: own code, own DB/broker/cache (Testcontainers). Double: third-party APIs (stub server), clock, randomness.
- `@MockitoBean` (Boot 3.4+, replaces `@MockBean`) removes a bean from the integration and creates a new cached context.
- Data setup: builders with defaults and unique keys; `@Sql` for bulk; avoid mutable shared baselines.
- Cleanup: rollback (fast, but no commits, useless across HTTP threads), truncate, unique data, fresh DB. Prefer cleaning in `@BeforeEach`.
- Hermetic: per-run DB, stubbed externals, injected `Clock`, pinned image tags, random ports, Awaitility instead of `sleep`.
- Pollution: passes alone, fails in suite. Share immutable infrastructure, never mutable data; scope assertions to the test's own rows.
- Speed: reuse contexts (identical configuration), one container per JVM, split `*IT` into a separate stage.

## Key takeaways {#key-takeaways}

- Integration tests exist because the bugs at the seams — configuration, SQL dialect, serialization, transactions — are invisible to tests that mock those seams.
- Test each seam narrowly and each critical journey broadly; narrow tests diagnose, broad tests prove the wiring.
- Keep what you own and can run real, in containers; replace only remote, costly or non-deterministic dependencies.
- Every test must create its own data and start from a known state; `@Transactional` rollback does not help when the code under test commits on another thread.
- Hermetic tests control every input, including time, ids, ports and image versions, so a failure always means the code changed.
- Share expensive infrastructure, never mutable state, and shuffle test order to expose pollution early.
