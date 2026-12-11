---
summary: Testcontainers starts real, throwaway Docker containers — PostgreSQL, Kafka, Redis or any image — from inside your JUnit tests. You will learn how it manages container lifecycles, wires them into Spring Boot, keeps suites fast in CI, and which habits make container-based tests slow or flaky.
difficulty: intermediate
minutes: 55
objectives:
  - Explain why a real database or broker in a container catches bugs that H2 or mocks miss
  - Start and configure a GenericContainer with exposed ports and a wait strategy
  - Wire a PostgreSQL container into Spring Boot with @ServiceConnection or @DynamicPropertySource
  - Choose between per-class containers, singleton containers and reuse, and explain Ryuk's role
  - Test Kafka and Redis code against real containers and recognise common anti-patterns
---

## Introduction

An **integration test** checks that your code works with something outside it: a database, a message broker, a cache. The hard part is not the test code but the *something*. A shared staging database is slow to reset, gets polluted by other teams and breaks when two builds run at once. An in-memory substitute such as H2 is fast but is not PostgreSQL: it accepts some SQL that PostgreSQL rejects, rejects some that PostgreSQL accepts, and has no `jsonb`, no PostgreSQL-specific locking behaviour and no extensions. A mocked Kafka client never serialises a message or joins a consumer group. Each of these substitutes lets a class of bugs through to production.

**Testcontainers** is a Java library (with ports for Go, .NET, Node.js, Python and others) that solves this by starting **real services in Docker containers** while your tests run. Your test asks for "PostgreSQL 16"; Testcontainers pulls the `postgres:16-alpine` image if needed, starts a container, maps its port to a free random port on your machine, waits until the database accepts connections and hands you the JDBC URL. When the tests finish, the container is removed. Every developer and every CI build gets the same database version, freshly created, with nothing shared.

This lesson covers the core API (`GenericContainer` and the ready-made modules), PostgreSQL with Spring Boot, the resource and cleanup machinery (reuse and the Ryuk reaper), Kafka and Redis, and the anti-patterns that make container suites painful. The examples use Testcontainers 1.20/1.21 with JUnit 5 and Spring Boot 3; the section on versions notes what changed in Testcontainers 2.0.

## Before you start

- **Integration testing** — what an integration test is and how it differs from a unit test. See [[c13-integration-testing]].
- **Database testing** — test data, rollback and why H2 differs from PostgreSQL. See [[c13-database-testing]] and [[c13-h2-vs-postgres]].
- **Docker** — images, containers and port mapping. See [[c14-what-is-docker]] and [[c14-docker-images]].
- **JUnit 5 lifecycle** — `@BeforeAll`, static fields and extensions. See [[c13-junit5-lifecycle]].

## The intuition

Think of a hotel room booked for one night. You arrive, the room is clean and identical to every other room of that type, you use it however you like, and you leave without cleaning up because housekeeping will reset it. A Testcontainers container is that room: a known image (the room type), a fresh copy each time, and a cleaner (Ryuk, covered below) that tidies up even if you leave in a hurry.

The analogy stops at speed. Booking a room takes seconds, not microseconds. Starting PostgreSQL takes one to three seconds on a warm machine, Kafka several more, and the first run must download the image. Most of the techniques in this lesson exist to pay that cost as few times as possible.

## How Testcontainers works internally

When your test calls `start()` on a container object, the library:

1. **Finds a Docker environment.** It tries, in order, configuration in `~/.testcontainers.properties` and environment variables such as `DOCKER_HOST`, then the usual Unix socket `/var/run/docker.sock`, Docker Desktop's socket, and other known locations. Any Docker-API-compatible runtime works: Docker Engine, Docker Desktop, Podman with its Docker socket, Colima, Rancher Desktop, or Testcontainers Cloud.
2. **Starts Ryuk** once per JVM (unless disabled): a tiny sidecar container that removes everything this JVM creates when the JVM goes away.
3. **Pulls the image** if it is not already present locally.
4. **Creates and starts the container**, labelling it with a session id so Ryuk can find it, and asking Docker to map each **exposed port** inside the container to a random free port on the host.
5. **Waits** using a **wait strategy** until the service is really ready — not only "process started", but for example "port accepts connections" or "log line `ready to accept connections` appeared twice".
6. **Returns control** to your test, which asks the container for its host and mapped port.

```mermaid title="What happens when a test starts a container"
sequenceDiagram
  participant T as Test JVM
  participant D as Docker daemon
  participant R as Ryuk
  participant C as postgres container
  T->>D: start Ryuk (first container only)
  D->>R: run, keep socket open to JVM
  T->>D: pull image, create and start container
  D->>C: start, map 5432 to random host port
  T->>C: wait strategy polls until ready
  T->>C: tests connect via host:mappedPort
  Note over T,R: JVM exits, connection to Ryuk drops
  R->>D: remove labelled containers, networks, volumes
```

Random host ports are what make parallel builds safe: two CI jobs on the same machine each get their own PostgreSQL on different ports, so nothing collides.

## GenericContainer and modules {#c13-generic-container}

`GenericContainer` is the general-purpose class in Testcontainers: it runs **any Docker image** and lets you configure what a test needs from it — which ports to expose, environment variables, files to copy in, the command to run, and how to tell that the container is ready. Every specialised container in the library is a subclass of it.

### Starting an arbitrary image

Here is a test that runs a real Redis server using only `GenericContainer`:

```java title="RedisPingTest.java"
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import redis.clients.jedis.Jedis;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
class RedisPingTest {

    @Container
    static GenericContainer<?> redis =
        new GenericContainer<>(DockerImageName.parse("redis:7.4-alpine"))
            .withExposedPorts(6379)
            .waitingFor(Wait.forLogMessage(".*Ready to accept connections.*\\n", 1));

    @Test
    void pingReturnsPong() {
        try (Jedis jedis = new Jedis(redis.getHost(), redis.getMappedPort(6379))) {
            assertThat(jedis.ping()).isEqualTo("PONG");
        }
    }
}
```

Walk through it piece by piece:

- `@Testcontainers` registers a JUnit 5 extension that looks for fields annotated `@Container`.
- A **static** `@Container` field is started once before the first test in the class and stopped after the last. An **instance** field would be started and stopped around *every* test method — usually far too slow.
- `withExposedPorts(6379)` tells Testcontainers which container port you care about. It does **not** bind host port 6379; Docker picks a random host port, and `getMappedPort(6379)` returns it. Always connect through `getHost()` and `getMappedPort(...)`, never `localhost:6379`. `getHost()` is usually `localhost`, but not when Docker runs on a remote host or inside some CI setups.
- `waitingFor(...)` sets the **wait strategy**. Without one, `GenericContainer` waits for the first exposed port to be listening, which for some services happens before they can serve requests.

### Wait strategies

| Strategy | Ready when | Typical use |
|---|---|---|
| `Wait.forListeningPort()` | Exposed port accepts TCP connections | Default; fine for simple servers |
| `Wait.forLogMessage(regex, times)` | A log line matching `regex` appeared `times` times | Databases that open the port before they finish initialising |
| `Wait.forHttp("/health").forStatusCode(200)` | An HTTP request succeeds | Web services, WireMock, LocalStack |
| `Wait.forHealthcheck()` | The image's Docker `HEALTHCHECK` reports healthy | Images that define one |

The log-message strategy exists because "port is open" and "ready" are different things. The official PostgreSQL image starts a temporary server to run initialisation scripts, shuts it down and starts the real one, so it prints `database system is ready to accept connections` twice; the PostgreSQL module waits for the second occurrence. Each strategy has a startup timeout (60 seconds by default, changed with `withStartupTimeout`) after which `start()` throws `ContainerLaunchException`.

### Other configuration you will use

```java title="Configuring a GenericContainer (fragment)"
GenericContainer<?> mock = new GenericContainer<>("wiremock/wiremock:3.9.1")
    .withExposedPorts(8080)
    .withEnv("TZ", "UTC")
    .withCommand("--verbose")
    .withCopyFileToContainer(
        MountableFile.forClasspathResource("wiremock/mappings"),
        "/home/wiremock/mappings")
    .withLogConsumer(new Slf4jLogConsumer(LoggerFactory.getLogger("wiremock")))
    .waitingFor(Wait.forHttp("/__admin/health").forStatusCode(200));
```

`withCopyFileToContainer` puts files into the container before it starts, which is how you supply configuration or stub definitions. A log consumer forwards the container's stdout and stderr into your test logs, which is invaluable when a container fails to start in CI and you cannot log into the machine. `withCreateContainerCmdModifier` exposes the raw Docker create command for anything the fluent API lacks, such as memory limits.

### Networks

When containers must talk to *each other* — an application container calling a database container — put them on a shared `Network` and give each an alias:

```java title="Two containers on one network (fragment)"
Network net = Network.newNetwork();
PostgreSQLContainer<?> db = new PostgreSQLContainer<>("postgres:16-alpine")
    .withNetwork(net).withNetworkAliases("db");
GenericContainer<?> app = new GenericContainer<>("example/orders:1.4.0")
    .withNetwork(net)
    .withEnv("DB_URL", "jdbc:postgresql://db:5432/test")
    .withExposedPorts(8080)
    .dependsOn(db);
```

Inside the network, `app` reaches the database as `db:5432` — the *container* port, not the mapped one. Your test, which runs on the host, still uses `db.getMappedPort(5432)`. Mixing up these two addresses is a common first bug.

### Modules

A **module** is a ready-made subclass for a specific technology, published as its own artifact: `postgresql`, `mysql`, `kafka`, `mongodb`, `elasticsearch`, `localstack`, `rabbitmq` and dozens more. A module knows the image's default port, its correct wait strategy and the environment variables it needs, and adds typed accessors. Compare:

| With `GenericContainer` you write | `PostgreSQLContainer` gives you |
|---|---|
| `withExposedPorts(5432)` | Done for you |
| `withEnv("POSTGRES_PASSWORD", ...)` | `withUsername`, `withPassword`, `withDatabaseName` |
| A log wait for the second "ready" line | Correct wait strategy built in |
| Build the JDBC URL from host and port | `getJdbcUrl()` |

Use a module when one exists; drop to `GenericContainer` for images without one (your own service, WireMock, Mailpit, a legacy system). **LocalStack**, an emulator of AWS services such as S3, SQS and DynamoDB, has its own module and is how most teams integration-test AWS code without an AWS account.

> [!NOTE] Testcontainers 2.0
> Testcontainers 2.0 (2025) renamed the module artifacts with a `testcontainers-` prefix (for example `org.testcontainers:testcontainers-postgresql`), moved module classes into per-module packages, and removed the JUnit 4 dependency from the core. The concepts in this lesson are unchanged; check the migration notes when upgrading, because imports and Maven coordinates differ.

## PostgreSQL container {#c13-postgres-container}

The **PostgreSQL container** is the `PostgreSQLContainer` module: a real PostgreSQL server of the exact version you choose, started for your tests, with a database, user and password already created. It is the most common use of Testcontainers, because the database is where in-memory substitutes diverge most from production.

### What a real PostgreSQL catches

These all pass against H2 (or a mock) and fail, or behave differently, on PostgreSQL:

- **Dialect features** your queries really use: `jsonb` operators (`->>`, `@>`), `ON CONFLICT DO UPDATE`, `RETURNING`, arrays, `ILIKE`, window functions with PostgreSQL syntax, `gen_random_uuid()`.
- **Migrations.** A Flyway or Liquibase script with PostgreSQL-only DDL (partial indexes, `CREATE INDEX CONCURRENTLY`, enum types) cannot run on H2 at all, so H2 tests never test your real schema.
- **Constraints and types.** Precision of `numeric`, `timestamptz` handling, case-sensitive collation, deferred foreign keys.
- **Concurrency.** `SELECT ... FOR UPDATE SKIP LOCKED`, serialisation failures under `SERIALIZABLE`, and unique-index races only show up on the real engine.

### Wiring it into Spring Boot

Since **Spring Boot 3.1**, the shortest way is `@ServiceConnection`. Spring Boot sees the annotated container, recognises it as PostgreSQL, and creates the `DataSource` connection details (URL, username, password) from the running container, overriding `spring.datasource.*`:

```java title="OrderRepositoryIT.java"
@SpringBootTest
@Testcontainers
class OrderRepositoryIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired OrderRepository orders;

    @Test
    void findsOpenOrdersUsingJsonbFilter() {
        orders.save(new Order("o-1", "{\"priority\": \"high\"}", Status.OPEN));
        orders.save(new Order("o-2", "{\"priority\": \"low\"}", Status.OPEN));

        // Native query uses the jsonb ->> operator, which H2 does not support
        assertThat(orders.findOpenByPriority("high"))
            .extracting(Order::id)
            .containsExactly("o-1");
    }
}
```

The order of events matters. JUnit's Testcontainers extension starts the static container in its `beforeAll` callback; Spring's test extension then builds the application context, and by that time the container's port is known. Flyway or Liquibase run their migrations against the container on startup, so the test also proves your migrations apply cleanly to PostgreSQL 16.

Before Boot 3.1, or for properties `@ServiceConnection` does not cover, use **`@DynamicPropertySource`**, which registers properties lazily from suppliers:

```java title="The pre-3.1 equivalent (fragment)"
@DynamicPropertySource
static void datasource(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", postgres::getJdbcUrl);
    registry.add("spring.datasource.username", postgres::getUsername);
    registry.add("spring.datasource.password", postgres::getPassword);
}
```

The method references are evaluated when Spring reads the property, after the container has started. Writing `postgres.getJdbcUrl()` in a static initializer instead would fail, because the port is not mapped until `start()`.

### The JDBC URL shortcut

Without Spring and without any Java code, you can let the JDBC driver start a container: `jdbc:tc:postgresql:16-alpine:///testdb` in a test `application.properties` (with the `org.testcontainers.jdbc.ContainerDatabaseDriver`) starts PostgreSQL 16 when the first connection opens. It is convenient for quick tests, but it gives you less control over lifecycle and configuration, so most Spring projects use `@ServiceConnection`.

### Initial data and isolation

`withInitScript("schema.sql")` runs a classpath SQL file once after startup — useful without a migration tool. Isolation *between tests* is still your job: a container shared by a class holds every row every test inserts. The usual options are:

| Approach | How | Cost |
|---|---|---|
| Transactional rollback | `@Transactional` on the test (Spring rolls back) | Cheap; but code that runs in other transactions or threads is not rolled back — see [[c13-transactional-rollback]] |
| Truncate before each test | `TRUNCATE orders, order_lines RESTART IDENTITY CASCADE` in `@BeforeEach` | A few milliseconds; reliable |
| Unique data per test | Random ids, assertions filter by them | No cleanup; works with parallel tests |

### Faster PostgreSQL for tests

PostgreSQL's durability is wasted on throwaway data. Starting it with `withCommand("postgres", "-c", "fsync=off", "-c", "synchronous_commit=off")` or mounting the data directory on tmpfs with `withTmpFs(Map.of("/var/lib/postgresql/data", "rw"))` speeds up write-heavy suites noticeably. Never copy these settings to production.

> [!TIP] Pin the version you run in production
> `postgres:16-alpine` in tests and PostgreSQL 16 in production means a passing test says something. `postgres:latest` means your suite silently starts testing a different major version the day a new one is released.

## Reuse, Ryuk and CI resource cost {#c13-reuse-ryuk}

Every container costs startup time, memory and CPU, and every container left running after a build costs them indefinitely. This section is about the three mechanisms that control that cost: how long a container lives (per class, singleton or reused), who cleans it up (**Ryuk**), and what it takes to run the suite in CI.

### Lifecycles: per class, singleton, reused

With a static `@Container` field the container lives for **one test class**. A suite with 40 integration test classes that each declare PostgreSQL starts PostgreSQL 40 times. At two seconds each that is 80 seconds of pure waiting.

The **singleton container pattern** starts each container once per JVM and shares it across classes:

```java title="AbstractIntegrationTest.java"
public abstract class AbstractIntegrationTest {

    // Started once when the class is first loaded; never stopped explicitly.
    // Ryuk removes it when the test JVM exits.
    static final PostgreSQLContainer<?> POSTGRES =
        new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }
}
```

Note there is no `@Testcontainers` or `@Container` here. Those annotations would stop the container at the end of each class, which is exactly what you are avoiding. Subclasses inherit the dynamic properties, so they all get the same container — and, as long as their Spring configuration is the same, the same cached application context too (see [[c13-context-caching]]). The price is shared state: tests must clean up or use unique data.

**Reuse** goes one step further and keeps the container alive *between JVM runs*, so the second time you run tests in your IDE PostgreSQL is already up:

```java title="Opting in to reuse (fragment)"
static final PostgreSQLContainer<?> POSTGRES =
    new PostgreSQLContainer<>("postgres:16-alpine").withReuse(true);
```

Reuse is deliberately hard to switch on by accident. It works only if *both* the code calls `withReuse(true)` *and* the machine's `~/.testcontainers.properties` contains `testcontainers.reuse.enable=true`. Testcontainers hashes the container's configuration; on `start()` it looks for a running container with the same hash and connects to it instead of creating one. Reused containers are not registered with Ryuk, so they keep running until you remove them yourself. Reuse is an experimental feature intended for **local development**; on CI, where each build runs on a fresh agent, there is nothing to reuse, and leaving containers behind on a shared agent is harmful.

| Lifecycle | Starts | Isolation | Best for |
|---|---|---|---|
| Instance `@Container` | Per test method | Strongest | Almost never worth it |
| Static `@Container` | Per test class | Per class | Small suites, classes needing special setup |
| Singleton | Once per JVM | Shared; tests must clean up | Most Spring Boot suites |
| Reuse | Once per machine until removed | Shared across runs | Fast local iteration |

### Ryuk, the resource reaper

**Ryuk** (image `testcontainers/ryuk`) is a small container Testcontainers starts first. The JVM keeps a TCP connection open to it and tells it which labels to watch. When the connection closes — normal exit, a crash, `kill -9` of the JVM, or an IDE stopping a debug session — Ryuk waits briefly and then removes every container, network, volume and image carrying the session's labels. That is why a singleton container needs no explicit `stop()`.

Ryuk needs to mount the Docker socket and, on some runtimes, privileged mode. A few locked-down CI environments forbid that, and teams then set `TESTCONTAINERS_RYUK_DISABLED=true`. Do this only when the environment itself destroys everything after the build (an ephemeral CI runner or Kubernetes pod); on a long-lived agent, disabling Ryuk means leaked containers accumulate after every crashed build until the machine runs out of memory or disk.

### What CI needs

- **A Docker API.** GitHub Actions' Ubuntu runners have Docker installed. On GitLab CI, a Docker-in-Docker service or a mounted host socket; on Kubernetes-based runners, a Docker-in-Docker sidecar or a remote option such as Testcontainers Cloud. If no Docker is found, tests fail with `Could not find a valid Docker environment`. Adding `@Testcontainers(disabledWithoutDocker = true)` skips such classes instead, which is useful on laptops but dangerous in CI, where it can turn your integration suite into silent skips.
- **Image pulls.** The first pull of Kafka can be hundreds of megabytes. Cache images on persistent agents, use a registry mirror (configurable with `hub.image.name.prefix` in `testcontainers.properties`) to avoid Docker Hub rate limits, and pin tags — or digests, for full reproducibility — so the cache stays valid.
- **Memory.** PostgreSQL needs roughly 50–100 MB idle; a Kafka broker runs a JVM and wants several hundred MB. Multiply by the number of parallel forks (Gradle `maxParallelForks`, Surefire `forkCount`), because each fork is its own JVM with its own singletons. A runner that swaps produces timeouts that look like flaky tests.
- **Separation.** Many teams run fast unit tests on every push and the container suite in a separate job, by tag (`@Tag("integration")`) or by naming (`*IT` run by Maven Failsafe). See [[c13-ci-testing-strategy]].

## Kafka and Redis containers {#c13-kafka-redis-containers}

Kafka and Redis are the two other services most backend tests need. Running real ones in containers lets you test what mocks cannot: that messages are serialised and deserialised correctly, that consumers in a group actually receive them, that keys expire, and that your Redis commands do what you think.

### Kafka

Testcontainers 1.20 introduced `org.testcontainers.kafka.KafkaContainer`, which runs the official `apache/kafka` image in **KRaft mode** (no ZooKeeper), and `ConfluentKafkaContainer` for Confluent Platform images (`confluentinc/cp-kafka` 7.4 and later). The older `org.testcontainers.containers.KafkaContainer` is deprecated. All give you `getBootstrapServers()`. Spring Boot's `@ServiceConnection` sets `spring.kafka.bootstrap-servers` from them; support for the two newer classes arrived in Spring Boot 3.4, so on 3.1–3.3 use the deprecated class or `@DynamicPropertySource`.

```java title="OrderEventsIT.java"
@SpringBootTest
@Testcontainers
class OrderEventsIT {

    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:3.8.0");

    @Autowired OrderService orderService;           // publishes OrderPlaced
    @Autowired OrderPlacedListener listener;        // records what it consumed

    @Test
    void placedOrderIsConsumed() {
        orderService.place(new PlaceOrder("o-42", 3));

        // Consumption is asynchronous: poll until it happens or time runs out
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
            assertThat(listener.received())
                .extracting(OrderPlaced::orderId)
                .contains("o-42"));
    }
}
```

The test sends through the real producer, into a real broker, out through a real consumer — so it proves the topic name, the serialiser and deserialiser, the JSON shape and the listener's group configuration line up. Two details trip people up:

- **Asynchrony.** The listener runs on another thread after a consumer-group rebalance, which can take a few seconds the first time. Never `Thread.sleep(2000)` and hope; poll with Awaitility up to a generous limit. See [[c13-awaitility]].
- **Offsets.** A new consumer group starts from `auto.offset.reset`, which defaults to `latest`. If the listener's group joins *after* your message is published, it never sees it. Tests usually set `spring.kafka.consumer.auto-offset-reset=earliest`. With a shared broker, use a unique topic or group per test so messages from earlier tests do not satisfy later assertions.

Spring Kafka also offers an **embedded Kafka** (`@EmbeddedKafka`) that runs a broker inside the test JVM. It starts faster and needs no Docker, but it is not the broker version and configuration you run in production. See [[c13-kafka-test]] for the testing techniques themselves.

### Redis

Testcontainers 1.x has no official Redis module in the core project; the usual choice is `GenericContainer` with the `redis` image, as in the `RedisPingTest` earlier, or the community module `com.redis:testcontainers-redis`. Spring Boot's `@ServiceConnection` supports a `GenericContainer` for Redis when the image name is `redis` (or when you say so with `@ServiceConnection(name = "redis")`), setting the Redis host and port for Spring Data Redis:

```java title="RateLimiterIT.java (fragment)"
@Container
@ServiceConnection
static GenericContainer<?> redis =
    new GenericContainer<>("redis:7.4-alpine").withExposedPorts(6379);

@Test
void blocksAfterLimit() {
    for (int i = 0; i < 5; i++) {
        assertThat(limiter.tryAcquire("user-1")).isTrue();
    }
    assertThat(limiter.tryAcquire("user-1")).isFalse();
}
```

A real Redis is worth it because rate limiters, distributed locks and caches depend on exact command semantics: `INCR` and `EXPIRE` atomicity, Lua scripts, `SET key value NX PX 30000`. A hand-written fake map would agree with whatever your code assumes. For time-based behaviour (keys expiring), prefer short TTLs plus Awaitility over long sleeps, and clean the keyspace with `FLUSHDB` before each test when the container is shared. See [[c10-what-is-redis]] for the commands themselves.

## Testcontainers anti-patterns {#c13-testcontainers-anti-patterns}

**Testcontainers anti-patterns** are habits that make container-based suites slow, flaky or misleading. The library makes real infrastructure easy to start; these are the ways teams overuse or misuse that ease.

**A container per test method.** An instance `@Container` field restarts PostgreSQL before every test. A class with 30 tests pays 30 startups. Use static fields or singletons and clean data instead.

**Every class declaring its own containers.** Forty classes with forty static PostgreSQL fields is forty startups and, worse, often forty different Spring contexts because each class's dynamic properties differ. A shared base class (the singleton pattern) fixes both.

**Using containers for logic that needs none.** A price calculation does not need a database. Putting it behind `@SpringBootTest` with PostgreSQL turns a millisecond unit test into a seconds-long integration test. Keep the bulk of tests at the unit level and use containers for the boundaries: repositories, migrations, message wiring. See [[c13-test-pyramid]].

**Hard-coded ports and hosts.** `jdbc:postgresql://localhost:5432/test` works on your laptop and breaks in CI, or connects to a developer's real local database. Always use `getHost()`, `getMappedPort()` and `getJdbcUrl()`.

**`latest` tags.** Tests become non-reproducible: the same commit passes on Monday and fails on Tuesday because the image changed. Pin a version you run in production.

**Waiting with `sleep`.** Sleeping after start to "let it warm up" is both slow and unreliable. Configure the right wait strategy; for asynchronous effects inside tests, poll with Awaitility.

**Shared state with no cleanup.** A singleton container is only safe when each test either cleans the tables or keys it touches or uses unique data. Otherwise test order decides the outcome — the textbook flaky test (see [[c13-flaky-tests]]).

**Reuse or disabled Ryuk on CI.** Both leave containers running on agents. Use reuse locally only; disable Ryuk only on runners that are themselves destroyed.

**Silently skipping without Docker.** `disabledWithoutDocker = true` in CI means a misconfigured runner reports green while running no integration tests. Fail loudly in CI.

**Treating containers as the whole test strategy.** Testcontainers proves your service works with *its* infrastructure. It does not prove your service still matches what *other services* expect from its API; that is what [[c13-contract-testing]] is for.

## Trade-offs and alternatives

| Option | Fidelity | Speed | Needs |
|---|---|---|---|
| Mocks/fakes | Low: agrees with your assumptions | Microseconds | Nothing |
| H2 / embedded Kafka | Medium: different engine or setup | Milliseconds to start | Nothing |
| Testcontainers | High: same engine and version as production | Seconds to start | Docker |
| Shared staging environment | High, but shared and drifting | Fast to use, slow to reset | Network, coordination |

Testcontainers is the right default for repository tests, migration checks and messaging wiring. It is the wrong tool for pure business logic and for every controller test (use [[c13-webmvc-test]] slices with mocked services there).

## Common mistakes

> [!MISTAKE] Reading the mapped port too early
> Calling `postgres.getJdbcUrl()` in a static initializer or field declaration before the container starts throws `IllegalStateException`, because no port has been mapped yet. Pass method references (`postgres::getJdbcUrl`) to `@DynamicPropertySource`, or start the container first.

- **Combining the singleton pattern with `@Container`.** The extension then stops the "singleton" after the first class, and the next class fails to connect. Singletons are started manually and never annotated.
- **Expecting `@Transactional` rollback to clean data written by a Kafka listener.** The listener runs on another thread and commits its own transaction. Truncate instead.
- **Using container-internal ports from the host.** Inside a `Network`, containers use alias and container port; your test uses host and mapped port.
- **Forgetting image pulls in timeouts.** The first CI run may spend a minute pulling. Pre-pull or cache images rather than raising every timeout.

## Interview perspective

**"Why not H2 for repository tests?"** A strong answer names concrete divergences — `jsonb`, `ON CONFLICT`, PostgreSQL-only migrations, locking — and concludes that H2 tests a different database. Then acknowledge the cost (Docker, seconds of startup) and how you contain it (singletons, a separate integration job).

**"How would you speed up a slow Testcontainers suite?"** Singleton containers in a base class so containers and Spring contexts are shared; data cleanup instead of restarts; reuse locally; image caching and pinning in CI; tmpfs and `fsync=off` for PostgreSQL; moving logic tests down to unit level; sharding across CI workers.

**"What is Ryuk?"** The reaper sidecar that removes labelled containers when the test JVM's connection drops, including on crashes — and why disabling it is only safe on ephemeral runners.

**Follow-up: "How do you test AWS S3 code?"** LocalStack via its Testcontainers module, pointing the AWS SDK's endpoint override at the container.

```quiz
Q: A class has `@Container PostgreSQLContainer<?> db = ...` as a non-static field and 20 test methods. What happens?
- [ ] One container is shared by all 20 tests
- [x] A new container is started and stopped for each of the 20 tests
- [ ] The extension rejects non-static fields
- [ ] One container per JVM, because Testcontainers caches by image
> Instance fields follow JUnit's per-method instance lifecycle, so the extension starts and stops the container around each test. Static fields are started once per class; per-JVM sharing needs the manual singleton pattern.
```

```quiz
Q: Why does `withExposedPorts(5432)` not make PostgreSQL available on host port 5432?
- [ ] Docker forbids binding well-known ports
- [ ] Testcontainers proxies traffic through Ryuk
- [x] Testcontainers asks Docker to map the container port to a random free host port, returned by `getMappedPort(5432)`
- [ ] The port is only reachable from other containers
> Random host ports let several builds and test JVMs run containers side by side without collisions. The container still listens on 5432 internally; the host-side port is random.
```

```quiz
Q: A team enables `withReuse(true)` and `testcontainers.reuse.enable=true` on shared, long-lived CI agents. What is the main risk?
- [ ] Tests run against a different PostgreSQL version
- [x] Reused containers are not reaped by Ryuk, so containers and state persist across builds on the agent
- [ ] Reuse makes ports fixed, so parallel builds collide
- [ ] Reuse disables wait strategies
> Reuse keeps containers alive deliberately, outside Ryuk's cleanup. On a shared agent they accumulate and carry data from one build into the next. Reuse is meant for local development.
```

## Practice

1. Write a `GenericContainer` test for `nginx:1.27-alpine` that waits with `Wait.forHttp("/")` and asserts the response code is 200 using `java.net.http.HttpClient` and the mapped port.
2. Convert three test classes that each declare a static PostgreSQL container into a singleton base class. Measure total suite time before and after.
3. Write a repository test that uses `INSERT ... ON CONFLICT DO UPDATE`. Run it against H2 and against a PostgreSQL container and note what each does.
4. Write a Kafka integration test that fails when the consumer's `auto-offset-reset` is `latest` and the listener starts late, then fix it.

## Quick revision {#quick-revision}

- Testcontainers starts real services in Docker from tests; containers are removed afterwards.
- `GenericContainer` runs any image: `withExposedPorts`, `withEnv`, `withCopyFileToContainer`, `waitingFor`, `withNetwork`.
- Exposed ports map to random host ports: use `getHost()` + `getMappedPort()`.
- Wait strategies: listening port (default), log message, HTTP, Docker healthcheck; 60 s default timeout.
- Modules (`PostgreSQLContainer`, `KafkaContainer`, LocalStack) bundle ports, waits and accessors.
- Static `@Container` = per class; instance = per method; singleton = manual `start()` in a base class.
- Spring Boot 3.1+: `@ServiceConnection`; earlier or custom: `@DynamicPropertySource` with suppliers.
- Reuse needs `withReuse(true)` and `testcontainers.reuse.enable=true`; local use only; not reaped by Ryuk.
- Ryuk removes labelled resources when the JVM disconnects; disable only on ephemeral runners.
- Kafka: `apache/kafka` KRaft container, Awaitility for async, `earliest` offsets, unique topics.
- Redis: `GenericContainer("redis:...")`, `@ServiceConnection` by image name, `FLUSHDB` between tests.
- Testcontainers 2.0 renamed artifacts (`testcontainers-` prefix) and packages.

## Key takeaways {#key-takeaways}

- A real database or broker in a container catches dialect, migration, serialisation and concurrency bugs that H2, embedded brokers and mocks let through.
- Always reach containers through the mapped host and port, and let a proper wait strategy decide readiness.
- Startup is the cost; share containers with singletons, clean data between tests, and keep logic tests at the unit level.
- Ryuk is what makes forgetting `stop()` safe; reuse and disabled Ryuk trade that safety for speed and belong only where the environment allows.
- Testcontainers proves your service works with its own infrastructure; contract tests prove it still fits its neighbours.
