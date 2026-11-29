---
summary: Most Hibernate performance problems come from how many statements run, how many rows travel over the network and how much state the persistence context keeps. You will learn to measure those with statistics and SQL logging, then reduce them with batching, fetch size, streaming, read-only hints and, carefully, the second-level and query caches.
difficulty: advanced
minutes: 55
objectives:
  - Measure statement counts and timings with Hibernate statistics, SQL logging, p6spy or datasource-proxy
  - Configure JDBC batching for inserts and updates and explain why IDENTITY ids disable insert batching
  - Stream large result sets with a fetch size without loading everything into memory
  - Apply read-only transactions and query hints to cut dirty-checking and snapshot cost
  - Decide when the second-level and query caches help and explain how they are invalidated
---

## Introduction

A Spring service backed by Hibernate is slow. The Java code looks reasonable, the database has indexes, and yet an endpoint takes two seconds. When engineers dig into such cases, the cause is almost never that Hibernate's Java code is slow. It is one of a handful of patterns: too many statements (each costing a network round trip), too many rows transferred or held in memory, too much work in the persistence context (snapshots and dirty checking for thousands of entities), or reading the same unchanging data from the database again and again.

**Hibernate performance** work is therefore mostly about two skills. The first is **observability**: seeing what SQL actually runs, how often and how long it takes, instead of guessing. The second is knowing the **levers** that change that SQL: batching writes, controlling how rows are fetched, telling Hibernate when data is read-only, and caching data that rarely changes.

This lesson follows that order. Measure first (statistics and SQL logging), then fix (fetch size, batching, read-only), and only then consider caching, the lever with the most hidden costs. The N+1 problem, the most common cause of excess statements, has its own lesson: [[c8-nplus1]].

## Before you start

- **The persistence context and dirty checking** — why Hibernate keeps snapshots of loaded entities. See [[c8-persistence-context]] and [[c8-dirty-checking]].
- **The first-level cache** — the per-session identity map the second-level cache extends. See [[c8-first-level-cache]].
- **Flush and transactions** — when SQL is sent. See [[c8-flush-modes]] and [[c8-transactions]].
- **Identifier generation** — `IDENTITY` versus `SEQUENCE`. See [[c8-identity-vs-sequence]].
- **N+1 and lazy loading** — see [[c8-nplus1]] and [[c8-lazy-loading]].

## The intuition: where time goes

Picture fetching groceries. Driving to the shop costs ten minutes regardless of what you buy; the shopping itself takes seconds per item. Making one trip per item is absurd, yet that is what an application does when it sends 10,000 single-row `INSERT` statements. Each **round trip** to the database (send statement, wait, receive result) costs network latency, often 0.2 to 1 millisecond inside a data centre and more across zones, before the database does any work.

The second cost is the size of the load. Carrying a whole warehouse home at once (loading a million rows into a `List`) can exhaust your car's capacity, the JVM heap. The third cost is bookkeeping: for every entity it loads, Hibernate keeps a copy of its original state so it can detect changes at flush. Ten thousand entities means ten thousand snapshots and ten thousand comparisons.

Every technique in this lesson attacks one of these three costs: round trips, rows in memory, or per-entity bookkeeping. Caching attacks a fourth: avoiding the trip entirely.

## Hibernate Statistics {#c8-hibernate-statistics}

**Hibernate statistics** are counters Hibernate keeps about its own work: statements prepared, entities loaded and updated, queries executed, cache hits and misses, flushes and transactions. They answer "how much database work did this request do?" with numbers instead of guesses, and they are the basis of automated performance tests.

Statistics are off by default because collecting them adds a little overhead. Enable them with one property:

```properties title="application.properties"
spring.jpa.properties.hibernate.generate_statistics=true
# Logs a per-session summary at the end of each session
logging.level.org.hibernate.stat=DEBUG
```

With the `org.hibernate.stat` logger at `DEBUG`, every session ends with a summary like this (abridged; the exact format varies by version):

```text
Session Metrics {
    412200 nanoseconds spent acquiring 1 JDBC connections;
    1838100 nanoseconds spent preparing 101 JDBC statements;
    40211300 nanoseconds spent executing 101 JDBC statements;
    0 nanoseconds spent executing 0 JDBC batches;
    ...
}
```

"101 JDBC statements" for one page load is an N+1 signature visible without reading any SQL.

### Reading statistics in code

The global counters live on the `SessionFactory`, reachable from JPA by unwrapping the `EntityManagerFactory`:

```java title="QueryCountTest.java"
@Autowired EntityManagerFactory emf;

@Test
void summaryPageUsesTwoStatements() {
    Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
    stats.clear();

    service.summaries();

    assertThat(stats.getPrepareStatementCount()).isEqualTo(2);
}
```

Useful counters include `getPrepareStatementCount()` (statements sent), `getEntityLoadCount()`, `getEntityFetchCount()` (entities loaded lazily, one by one, a classic N+1 hint), `getCollectionFetchCount()`, `getQueryExecutionCount()` and `getQueryExecutionMaxTime()` with `getQueryExecutionMaxTimeQueryString()`, `getFlushCount()`, and the cache counters `getSecondLevelCacheHitCount()`/`MissCount()`/`PutCount()` and `getQueryCacheHitCount()`. Per-entity and per-query breakdowns are available through `getEntityStatistics(name)` and `getQueryStatistics(hql)`.

These counters are global to the `SessionFactory`, so a test that clears and reads them must not run in parallel with other database tests in the same context. [[c8-nplus1-tests]] covers this style of test in depth.

### Slow-query logging and metrics

Hibernate 6.2 and later can log any query slower than a threshold, with its SQL and duration, under the `org.hibernate.SQL_SLOW` logger:

```properties title="application.properties"
spring.jpa.properties.hibernate.log_slow_query=200
```

For dashboards, the `hibernate-micrometer` module (`org.hibernate.orm:hibernate-micrometer`) publishes the statistics as Micrometer metrics. Spring Boot 3 no longer registers it automatically, so you bind `HibernateMetrics` to the `MeterRegistry` yourself. Keep statistics on in production only if you use them; the overhead is small but not zero, and the per-query map can grow with many distinct query strings.

## SQL Logging, p6spy and datasource-proxy {#c8-sql-logging-p6spy}

**SQL logging** means recording the statements your application sends to the database. Hibernate can log what it generates; tools such as p6spy and datasource-proxy sit lower, at the JDBC layer, and log every statement from any source with real parameter values and timings. Choosing the right level of logging is the fastest way to understand what an ORM is really doing.

### Hibernate's own logging

There are three common switches, and the differences matter:

```properties title="application.properties"
# 1. Prints SQL to stdout, bypassing the logging framework. Avoid outside quick demos.
spring.jpa.show-sql=true

# 2. Logs SQL through SLF4J, so it can be filtered, formatted and shipped
logging.level.org.hibernate.SQL=DEBUG
spring.jpa.properties.hibernate.format_sql=true

# 3. Logs bound parameter values (Hibernate 6 logger name)
logging.level.org.hibernate.orm.jdbc.bind=TRACE
```

With 2 and 3 together you see:

```text
DEBUG org.hibernate.SQL : select u1_0.id,u1_0.email from users u1_0 where u1_0.email=?
TRACE org.hibernate.orm.jdbc.bind : binding parameter (1:VARCHAR) <- [alice@example.com]
```

Two limitations follow from where this logging lives. It shows only statements *Hibernate* generated, not those from `JdbcTemplate` or a migration tool. And it logs when Hibernate *prepares* a statement, without execution time and without showing batching: a batch of 50 inserts appears as 50 log lines even though it went over the wire as one round trip. The bind logger in Hibernate 5 was `org.hibernate.type.descriptor.sql`; old blog posts still cite it.

### p6spy: a logging JDBC driver

**p6spy** wraps your real JDBC driver. Your application talks to p6spy's driver, which forwards every call to the real one and logs the statement with parameters substituted inline and the time it took.

```properties title="application.properties"
spring.datasource.url=jdbc:p6spy:postgresql://localhost:5432/app
spring.datasource.driver-class-name=com.p6spy.engine.spy.P6SpyDriver
```

```text
1732950000123|3|statement|connection 7|url jdbc:p6spy:postgresql://...|
select u1_0.id,u1_0.email from users u1_0 where u1_0.email='alice@example.com'
```

The fields are timestamp, elapsed milliseconds, category and connection, followed by the SQL. Because values are inlined, you can paste the statement into `psql` and run `EXPLAIN ANALYZE` on it (see [[c7-explain]]). Configuration lives in `spy.properties`, for example to change the format or exclude categories.

### datasource-proxy: programmable interception

**datasource-proxy** wraps the `DataSource` instead of the driver and lets you attach listeners in Java. Besides logging, it offers query counting, which is ideal for tests:

```java title="ProxyConfig.java"
@Bean
DataSource dataSource(DataSourceProperties props) {
    DataSource real = props.initializeDataSourceBuilder().build();
    return ProxyDataSourceBuilder.create(real)
        .name("app")
        .logQueryBySlf4j(SLF4JLogLevel.DEBUG)
        .countQuery()                      // feeds QueryCountHolder
        .logSlowQueryBySlf4j(300, TimeUnit.MILLISECONDS)
        .build();
}
```

After a test runs, `QueryCountHolder.getGrandTotal().getSelect()` returns the number of `SELECT` statements. It also logs batches as batches, with the batch size, which makes it the right tool to confirm that the batching from [[c8-batch-inserts-updates]] really happened. A community starter (`com.github.gavlyukovskiy:datasource-proxy-spring-boot-starter`) configures either p6spy or datasource-proxy in Spring Boot without code.

| Tool | Layer | Parameters | Timing | Sees non-Hibernate SQL | Shows batches |
|---|---|---|---|---|---|
| `show-sql` | Hibernate, stdout | No | No | No | No |
| `org.hibernate.SQL` + bind | Hibernate, SLF4J | Separate lines | No | No | No |
| p6spy | JDBC driver | Inline | Yes | Yes | Per statement |
| datasource-proxy | `DataSource` | Yes | Yes | Yes | Yes |

> [!WARNING] Parameters are data
> Parameter logging writes emails, tokens and other personal data into logs. Enable it locally or temporarily, never as a production default.

## Batch Inserts and Updates {#c8-batch-inserts-updates}

**JDBC batching** sends many similar statements to the database in one round trip instead of one trip per statement. Hibernate can batch the `INSERT`, `UPDATE` and `DELETE` statements it issues at flush, but only when you enable it and only when nothing forces it to execute statements one at a time. For bulk imports this is often a ten- to fifty-fold speed-up.

### Why it matters: the arithmetic

The program below computes only the network cost of inserting 10,000 rows, assuming a 0.5 ms round trip, for several batch sizes. Database work per row is the same in every case and is ignored.

```java title="BatchMath.java"
public class BatchMath {
    public static void main(String[] args) {
        int rows = 10_000;
        double rttMs = 0.5; // one network round trip to the database
        for (int batch : new int[] {1, 20, 50, 500}) {
            int trips = (rows + batch - 1) / batch;
            System.out.printf("batch_size=%-4d round trips=%-6d network time=%.1f ms%n",
                batch, trips, trips * rttMs);
        }
    }
}
```

```output
batch_size=1    round trips=10000  network time=5000.0 ms
batch_size=20   round trips=500    network time=250.0 ms
batch_size=50   round trips=200    network time=100.0 ms
batch_size=500  round trips=20     network time=10.0 ms
```

Going from 1 to 50 saves almost five seconds of pure waiting. Going from 50 to 500 saves 90 ms more but means larger statements and more memory per batch, which is why values between 20 and 100 are typical.

### Enabling it

```properties title="application.properties"
spring.jpa.properties.hibernate.jdbc.batch_size=50
# Group statements by table so consecutive ones can share a batch
spring.jpa.properties.hibernate.order_inserts=true
spring.jpa.properties.hibernate.order_updates=true
```

A JDBC batch can only contain repetitions of the *same* SQL string with different parameters. If a flush inserts a `Post`, then its `Comment`, then the next `Post`, the SQL alternates and each batch holds one statement. `order_inserts` makes Hibernate sort the pending actions by entity type (respecting foreign-key order) so all `Post` inserts come first. `order_updates` does the same for updates, ordered by entity and id, which also reduces deadlocks between concurrent flushes.

### The IDENTITY trap

With `@GeneratedValue(strategy = GenerationType.IDENTITY)`, the database assigns the id during the `INSERT`. Hibernate must know an entity's id as soon as it is persisted (the persistence context is keyed by id), so it executes each identity insert **immediately, one at a time**, and insert batching is silently disabled. Updates and deletes still batch.

The fix is a **sequence** with a pooled optimizer: `GenerationType.SEQUENCE` with `allocationSize = 50` lets Hibernate fetch one sequence value and assign the next 50 ids in memory, so inserts can be delayed until flush and batched (see [[c8-sequence-allocation-size]]).

### Memory: flush and clear

Batching reduces round trips but not persistence-context growth. Persisting a million entities in one transaction keeps a million managed objects, with snapshots, until commit. For large jobs, flush and clear every batch:

```java title="ImportService.java"
@Transactional
public void importProducts(List<ProductRow> rows) {
    for (int i = 0; i < rows.size(); i++) {
        em.persist(Product.from(rows.get(i)));
        if ((i + 1) % 50 == 0) {   // match hibernate.jdbc.batch_size
            em.flush();            // send the batch
            em.clear();            // detach, so memory stays flat
        }
    }
}
```

After `clear()`, previously persisted entities are detached; do not keep using them as managed objects. Spring Data's `saveAll` calls `save` per element and does not clear, so for very large imports the explicit loop is better.

### Driver-level rewriting and versioned data

Even a batched statement may be executed row by row on the server. The PostgreSQL driver option `reWriteBatchedInserts=true` (in the JDBC URL) rewrites a batch of inserts into multi-row `INSERT ... VALUES (...), (...)` statements, which is often noticeably faster; MySQL Connector/J has `rewriteBatchedStatements=true`. Updates of `@Version` entities batch too: Hibernate's `hibernate.jdbc.batch_versioned_data` defaults to `true`, relying on the driver to report per-row update counts so optimistic-lock failures are still detected.

For changes that do not need entity logic at all, a single bulk statement (`update product set price = price * 1.1 where category = ?`) beats any batch, with the caveat that it bypasses the persistence context and callbacks (see [[c8-bulk-update-bypass]]).

## Fetch Size and Streaming Results {#c8-fetch-size}

The **fetch size** is a hint to the JDBC driver about how many rows to pull from the database per network round trip while you iterate a result set. Together with **streaming** (processing rows one at a time instead of building a full `List`), it lets an application read millions of rows with flat memory use, for exports, reports and batch jobs.

### What drivers do by default

The behaviour differs sharply by driver, which is the main thing to remember:

| Driver | Default behaviour | How to stream |
|---|---|---|
| PostgreSQL (pgJDBC) | Loads the **entire** result into memory | Fetch size > 0, autocommit off (inside a transaction), forward-only result set |
| Oracle | Fetches 10 rows per round trip | Raise fetch size (for example 500) to cut round trips |
| MySQL Connector/J | Loads the entire result | `useCursorFetch=true` plus a fetch size, or fetch size `Integer.MIN_VALUE` for row streaming |

So with PostgreSQL, `getResultList()` on a 5-million-row query loads all 5 million rows into the driver before your code sees the first one, and Hibernate then builds 5 million entities. That is a classic `OutOfMemoryError` in a nightly export.

### Setting it in Hibernate

A global default can be set with `hibernate.jdbc.fetch_size`, but a per-query hint is more precise:

```java title="ExportService.java"
@Transactional(readOnly = true)  // pgJDBC streams only with autocommit off
public void exportOrders(Writer out) {
    try (Stream<Order> orders = em.createQuery(
                "select o from Order o order by o.id", Order.class)
            .setHint(HibernateHints.HINT_FETCH_SIZE, 500)
            .setHint(HibernateHints.HINT_READ_ONLY, true)
            .getResultStream()) {
        orders.forEach(o -> {
            writeCsvLine(out, o);
            em.detach(o);   // the persistence context would otherwise keep every row
        });
    }
}
```

Three details make this work. `getResultStream()` (JPA 2.2+) is backed by a scrollable cursor in Hibernate, so rows become entities as you consume them. The `try`-with-resources closes the stream, and with it the JDBC `ResultSet`; forgetting this leaks a cursor and connection resources. And `detach` (or a periodic `clear()`) stops the persistence context from accumulating every entity, which would defeat the point.

Spring Data supports the same pattern: a repository method returning `Stream<Order>`, with `@QueryHints(@QueryHint(name = HibernateHints.HINT_FETCH_SIZE, value = "500"))`. It must be called inside a transaction and the stream must be closed. Hibernate's native `ScrollableResults` offers the same with more control (scrolling backwards where the driver supports it).

### Choosing a value

Larger fetch sizes mean fewer round trips but more memory per chunk. Hundreds to a few thousand rows is typical; measure with your row width. Streaming keeps a transaction and connection open for the duration of the export, which holds back PostgreSQL's cleanup of old row versions (see [[c7-mvcc]]) and occupies a pool connection. For very long jobs, **keyset pagination** in separate short transactions (`where id > :last order by id limit 1000`) is often the more operationally friendly choice (see [[c6-keyset-pagination]]). For read-only exports, a DTO projection avoids entity overhead entirely ([[c8-projections]]).

## Read-only Queries and Hints {#c8-read-only-queries}

A **read-only** query or transaction tells Hibernate, and sometimes the database, that loaded data will not be modified. Hibernate can then skip keeping snapshots for dirty checking and skip flushing, which saves memory and CPU when reading many entities. Read-only can be declared at the transaction level, per query with a hint, or per session.

### What dirty checking costs

When Hibernate loads an entity normally, it stores a copy of every property value (the **loaded state**, or snapshot). At flush it compares each managed entity with its snapshot to find changes (see [[c8-dirty-checking]] and [[c8-snapshots]]). For a request that loads 20,000 entities to render a report, that is 20,000 snapshot arrays kept alive and 20,000 comparisons at flush, all for nothing, because the report changes nothing.

### `@Transactional(readOnly = true)`

In Spring with Hibernate as the JPA provider (Spring Framework 5.1 and later), a read-only transaction does three things: it sets the Hibernate session's flush mode to `MANUAL`, so no automatic flush or dirty check runs; it sets the session's **default read-only** flag, so entities are loaded without snapshots; and it calls `Connection.setReadOnly(true)` on the JDBC connection, a hint the driver and database may use (PostgreSQL starts a read-only transaction, which rejects writes). Routing data sources can also use the flag to send reads to a replica.

```java title="ReportService.java"
@Transactional(readOnly = true)
public Report monthly(YearMonth month) {
    List<Order> orders = orderRepo.findByMonth(month);  // loaded without snapshots
    return Report.of(orders);
}
```

A change made to an entity inside such a transaction is not written back: there is no flush and no snapshot to compare against. That is usually what you want, but it can hide a bug where a service believed it was saving. See [[c8-readonly-transactions]] for the transaction-level details.

### Per-query hints

When only one query in a read-write transaction is read-only, use the hint:

```java title="OrderRepository.java"
@QueryHints(@QueryHint(name = HibernateHints.HINT_READ_ONLY, value = "true"))
List<Order> findByCustomerId(long customerId);
```

`HibernateHints.HINT_READ_ONLY` is the string `org.hibernate.readOnly`. The JPA equivalent is `query.setHint(...)`, and with the native API, `session.setDefaultReadOnly(true)` or `session.setReadOnly(entity, true)` affects one session or one entity. Entities loaded read-only are still managed (identity is preserved, lazy loading works) but changes to them are ignored at flush.

A related hint, `HINT_FLUSH_MODE` or `query.setFlushMode(...)`, can stop a query from triggering an auto-flush before it runs; other useful hints are `HINT_FETCH_SIZE` (above), `HINT_CACHEABLE` (below) and `jakarta.persistence.query.timeout` to bound a slow query's run time.

### Even cheaper: do not load entities

Read-only entities are still entities: full objects, proxies, a persistence context entry. If the code only needs a few columns, a DTO or interface projection selects just those columns and creates no managed objects at all (see [[c8-projections]]). Read-only is the right tool when you genuinely need the entity graph, for example to reuse domain methods, but do not want the write machinery.

## Second-level Cache {#c8-second-level-cache}

The **second-level cache** (L2 cache) is an optional cache of entity data shared by all sessions of a `SessionFactory`. The first-level cache (the persistence context) lives for one session and one transaction; the second-level cache lives for the whole application, so a second request loading `Country#44` can be served from memory without SQL.

### How a lookup works

```mermaid title="Loading an entity by id with the L2 cache"
flowchart LR
    A["em.find(Country, 44)"] --> B{"In persistence context?"}
    B -- yes --> R["Return same instance"]
    B -- no --> C{"In L2 cache?"}
    C -- yes --> D["Rebuild entity from cached state"]
    C -- no --> E["SELECT from database"]
    E --> F["Put state into L2 cache"]
    D --> R
    F --> R
```

The L2 cache does not store entity objects. It stores each entity's **disassembled state** (an array of property values, with associations as ids) keyed by entity name and id. Each session builds its own instance from that state, so sessions never share mutable objects. Collections can be cached separately (as lists of ids), and the entities they point to must be cacheable too, or each cached collection hit triggers one query per element.

### Enabling it

Hibernate needs a cache provider through a `RegionFactory`. The standard choice is JCache (JSR-107) via `hibernate-jcache`, backed by Ehcache 3, Caffeine's JCache adapter, Infinispan or Hazelcast.

```properties title="application.properties"
spring.jpa.properties.hibernate.cache.use_second_level_cache=true
spring.jpa.properties.hibernate.cache.region.factory_class=jcache
spring.jpa.properties.jakarta.persistence.sharedCache.mode=ENABLE_SELECTIVE
```

```java title="Country.java"
@Entity
@Cacheable                                           // jakarta.persistence
@Cache(usage = CacheConcurrencyStrategy.READ_WRITE)  // org.hibernate.annotations
public class Country {
    @Id private Long id;
    private String isoCode;
    private String name;

    @OneToMany(mappedBy = "country")
    @Cache(usage = CacheConcurrencyStrategy.READ_WRITE)  // caches the id list
    private Set<Region> regions;
}
```

`ENABLE_SELECTIVE` (the usual setting) caches only entities marked `@Cacheable`. The cache region for each entity should be configured in the provider with a size limit and expiry, or it grows without bound.

### Concurrency strategies

| Strategy | Use for | Behaviour |
|---|---|---|
| `READ_ONLY` | Data never updated (countries, currencies) | Fastest; updating such an entity throws |
| `NONSTRICT_READ_WRITE` | Rarely updated, brief staleness acceptable | Invalidates after commit; a concurrent reader can briefly re-cache old data |
| `READ_WRITE` | Updated data that must not be served stale | Soft locks the entry during the update, so readers go to the database until commit |
| `TRANSACTIONAL` | JTA-capable providers (Infinispan) | Cache updates take part in the transaction |

### When it helps and when it hurts

The L2 cache helps for **read-mostly, frequently loaded-by-id data** that is small enough to fit: reference data, configuration, product catalogues. It is consulted for `find`, `getReference` resolution and association loading by id; ordinary JPQL queries still go to the database (unless the query cache is used) though their results then populate the cache.

It hurts or misleads in several situations. Anything that changes the database without going through Hibernate (another service, a SQL script, a native query) leaves the cache stale until expiry. A bulk JPQL `UPDATE` or native statement makes Hibernate evict the whole affected region, because it cannot know which rows changed. With several application instances, each has its own local cache, so an update on instance A leaves instance B stale unless you use a distributed or invalidating provider. And frequently updated entities spend more time being invalidated than being hit. Measure with the hit and miss counters from [[c8-hibernate-statistics]]; a low hit ratio means the cache is pure overhead. For many applications, an application-level cache (Spring's `@Cacheable` over a service method, holding DTOs) is simpler to reason about.

## Query Cache {#c8-query-cache}

The **query cache** stores the results of specific queries, keyed by the query string and its parameter values, so the same query with the same parameters can skip the database. It is separate from the second-level cache, off by default, and must be enabled both globally and per query.

```properties title="application.properties"
spring.jpa.properties.hibernate.cache.use_query_cache=true
```

```java title="CountryRepository.java"
@QueryHints(@QueryHint(name = HibernateHints.HINT_CACHEABLE, value = "true"))
List<Country> findByContinent(String continent);
```

### What is stored, and how it is invalidated

For entity results, the query cache traditionally stores only the **ids** of the matching entities, and the entities themselves are then resolved through the second-level cache. If the entity is *not* in the L2 cache, a query-cache hit turns into one `SELECT` per id: a cached N+1 that is slower than running the query. Hibernate 6.5 added `hibernate.cache.query_cache_layout`, whose default stores just ids for entities that are themselves cacheable and full data otherwise, softening this trap; on older versions, only cache queries whose entities are in the L2 cache.

Invalidation is coarse. Hibernate keeps an **update-timestamps** region recording when each table was last modified through Hibernate. A cached result is used only if it is newer than the last change to *every* table the query touches. One insert into `country` invalidates every cached query that reads `country`, whatever its parameters. As with the L2 cache, changes made outside Hibernate are invisible to this mechanism.

The query cache therefore pays off only for queries that run very often with a small set of parameter values against tables that rarely change, such as "all active currencies". For a table written every second, it adds lookups, puts and invalidations while hitting almost never.

> [!MISTAKE] Caching volatile queries
> Marking every query cacheable "for speed" usually makes things slower. Check `getQueryCacheHitCount()` against `getQueryCachePutCount()`; if puts are close to hits, remove the hint.

## In real systems

A typical performance investigation in a Spring service starts with datasource-proxy or p6spy in a local or staging environment, or the per-session metrics, to count statements per request. N+1 fixes and DTO projections usually give the biggest wins. Bulk import jobs set `batch_size`, switch from `IDENTITY` to sequences, flush and clear in chunks and enable `reWriteBatchedInserts`. Nightly exports stream with a fetch size or page by keyset. Read endpoints default to `@Transactional(readOnly = true)`, sometimes routed to a replica. Second-level caching tends to be limited to genuine reference data, and many teams prefer Spring's cache abstraction or Redis at the service layer. Statement-count assertions in integration tests keep regressions from coming back.

## Trade-offs and alternatives

| Technique | Saves | Costs or limits |
|---|---|---|
| Statistics / SQL logging | Guesswork | Small overhead; parameter logs contain personal data |
| JDBC batching | Round trips on writes | Needs sequences, not `IDENTITY`; flush and clear for memory |
| Fetch size and streaming | Heap on large reads | Long open transaction and connection; driver-specific rules |
| Read-only | Snapshots, dirty checking, flushes | Changes silently ignored |
| DTO projections | All entity overhead | No managed entities or domain methods |
| Second-level cache | Repeated loads by id | Staleness, cluster consistency, memory, operational tuning |
| Query cache | Repeated identical queries | Coarse table-level invalidation; needs L2 cache for entities |

## Common mistakes

- **Tuning before measuring.** Turn on statistics or a datasource-proxy count first; the problem is usually statement count, not Java speed.
- **Setting `batch_size` with `IDENTITY` ids.** Inserts stay one at a time. Use `SEQUENCE` with a pooled allocation size.
- **Trusting `org.hibernate.SQL` to show batching.** It logs each statement; confirm batches with datasource-proxy or statistics.
- **Streaming on PostgreSQL outside a transaction.** With autocommit on, the driver ignores the fetch size and loads everything.
- **Forgetting to close a `Stream` or to detach streamed entities.** The cursor leaks, or the persistence context grows until the heap is exhausted.
- **Modifying an entity in a read-only transaction and expecting it to be saved.** No flush happens.
- **Caching frequently updated entities or queries.** Invalidation outweighs hits; external writes make data stale.

## Interview perspective

**"An import of 100,000 rows takes ten minutes. What do you check?"** Statement count and batching: is `hibernate.jdbc.batch_size` set, are ids `IDENTITY` (which disables insert batching), are inserts ordered, is the persistence context cleared periodically, is `reWriteBatchedInserts` on. Mention verifying with datasource-proxy rather than assuming.

**"How do you read 10 million rows without running out of memory?"** Stream with `getResultStream()` or `ScrollableResults`, a fetch size, a transaction (for PostgreSQL), read-only hints and periodic detach or clear; or keyset pagination in short transactions; or a DTO projection. A strong answer names the PostgreSQL driver's load-everything default.

**"What does `@Transactional(readOnly = true)` actually do with Hibernate?"** Manual flush mode, default read-only session (no snapshots), read-only JDBC connection hint. Follow-up: what happens to a modified entity (nothing is written).

**"When would you use the second-level cache?"** Read-mostly reference data loaded by id. Explain the stored format (disassembled state), concurrency strategies, invalidation on bulk updates, and the multi-instance staleness problem. For the query cache, describe table-level invalidation and the N+1 risk when entities are not cached.

## Practice

1. Write an integration test that asserts an endpoint runs exactly two `SELECT` statements, once with Hibernate `Statistics` and once with datasource-proxy's `QueryCountHolder`. Explain why the two counts could differ.
2. Convert an entity from `IDENTITY` to a pooled sequence, enable batching and ordering, and measure insert time for 50,000 rows before and after.
3. Implement a CSV export of all orders that keeps heap usage flat on PostgreSQL. Prove it by running with `-Xmx128m` against a large table.
4. Enable the second-level cache for a `Currency` entity with `READ_ONLY`. Using statistics, show the hit count rising across two separate transactions, then show what a bulk JPQL update does to the region.

```quiz
Q: An entity uses `@GeneratedValue(strategy = GenerationType.IDENTITY)` and `hibernate.jdbc.batch_size=50` is set. How are 1,000 new entities inserted?
- [ ] In 20 batches of 50
- [x] One `INSERT` per entity, executed immediately at persist
- [ ] In one multi-row `INSERT`
- [ ] Batched only if `order_inserts` is also true
> With IDENTITY, the database generates the id during the insert, and Hibernate needs the id at once to register the entity in the persistence context, so it executes each insert immediately and cannot batch them. Ordering inserts does not help. A pooled SEQUENCE generator lets Hibernate assign ids in memory and batch at flush.
```

```quiz
Q: On PostgreSQL, a query sets a fetch size of 500 but runs with autocommit enabled. What does the pgJDBC driver do?
- [ ] Fetches 500 rows per round trip
- [x] Ignores the fetch size and loads the whole result set into memory
- [ ] Throws an exception because streaming requires a transaction
- [ ] Fetches 10 rows per round trip
> pgJDBC uses a server-side cursor only when autocommit is off, the fetch size is positive and the result set is forward-only; otherwise it silently reads everything. Fetching 10 rows by default is Oracle's driver behaviour, not PostgreSQL's.
```

```quiz
Q: A query is marked cacheable and its result is in the query cache. Someone inserts a new row, through Hibernate, into one of the tables the query reads. What happens on the next execution?
- [ ] The cached result is updated to include the new row
- [ ] The cached result is returned until its expiry time
- [x] The cached result is ignored because the table's update timestamp is newer, so the query runs against the database
- [ ] Only results for the same parameter values are invalidated
> Hibernate records when each table was last modified and treats any cached result older than that as stale, regardless of parameters. It never patches cached results. Expiry-only behaviour is what you would get for changes made outside Hibernate, which the timestamp mechanism cannot see.
```

## Quick revision {#quick-revision}

- Costs to attack: round trips, rows in memory, per-entity bookkeeping (snapshots, dirty checks), repeated identical reads.
- Statistics: `hibernate.generate_statistics=true`; `org.hibernate.stat=DEBUG` for per-session metrics; `SessionFactory.getStatistics()` gives `getPrepareStatementCount()`, entity/collection fetch counts, cache hits; `hibernate.log_slow_query` (6.2+).
- Logging: avoid `show-sql`; use `org.hibernate.SQL=DEBUG`, `org.hibernate.orm.jdbc.bind=TRACE` (Hibernate 6). p6spy wraps the driver (inline params, timing); datasource-proxy wraps the `DataSource` (listeners, query counts, real batches).
- Batching: `hibernate.jdbc.batch_size`, `order_inserts`, `order_updates`; IDENTITY disables insert batching, use pooled SEQUENCE; flush and clear every batch; `reWriteBatchedInserts=true` on pgJDBC.
- Fetch size: pgJDBC and MySQL load everything by default, Oracle fetches 10; pgJDBC streams only with autocommit off, positive fetch size, forward-only. Use `getResultStream()`/`Stream<T>` with try-with-resources and detach or clear.
- Read-only: `@Transactional(readOnly = true)` sets flush mode MANUAL, default read-only session (no snapshots), read-only connection; `HINT_READ_ONLY` per query; changes are not saved. Projections are cheaper still.
- L2 cache: shared across sessions, stores disassembled state by id; JCache provider, `@Cacheable` + `@Cache`, `ENABLE_SELECTIVE`; strategies READ_ONLY, NONSTRICT_READ_WRITE, READ_WRITE, TRANSACTIONAL; stale on external writes, bulk updates evict regions, multi-instance consistency.
- Query cache: `use_query_cache` + `HINT_CACHEABLE`; keyed by query and parameters; invalidated whenever any queried table changes; entity results need the L2 cache (6.5 `query_cache_layout`).

## Key takeaways {#key-takeaways}

- Measure statement counts and timings before changing anything; most Hibernate slowness is too many statements, not slow Java.
- Batching needs both configuration and an id strategy that lets Hibernate delay inserts, plus flush-and-clear to keep memory flat.
- Large reads need a fetch size, a cursor the driver will honour, and a persistence context that does not keep every row.
- Read-only transactions and hints remove snapshot and flush cost, and projections remove entity cost altogether.
- Caches trade freshness and operational complexity for fewer reads; use them for read-mostly data and verify the hit ratio.
