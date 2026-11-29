---
summary: A Java service talks to PostgreSQL over a small number of expensive, stateful connections. This lesson explains what a connection costs, how pools such as HikariCP and PgBouncer share connections safely, and how to keep the data behind them safe from injection, eavesdropping, over-privileged users, data loss and risky schema changes.
difficulty: intermediate
minutes: 110
objectives:
  - Explain what happens on the wire and on the server when a client connects to PostgreSQL, and why each connection is expensive
  - Size an application pool against max_connections and choose between HikariCP, PgBouncer, session and transaction pooling
  - Write injection-proof queries with bind parameters and prepared statements, and handle identifiers that cannot be parameters
  - Design least-privilege roles, row-level security policies and verified TLS connections for an application database
  - Compare logical and physical backups, and describe how WAL archiving enables point-in-time recovery
  - Plan versioned schema migrations that are safe to run against a live database
---

## Introduction

Every query your Spring Boot service sends to PostgreSQL travels over a **connection**: a long-lived TCP (or Unix-socket) session on which the client has proved who it is and the server has set aside a whole operating-system process to serve it. Opening one takes several network round trips, an authentication exchange and a process fork. Keeping one open costs server memory. And the number the server will accept at once is small — the default limit is 100.

Meanwhile a web service may have hundreds of request threads, and a deployment may run ten copies of that service. If every request opened its own connection, the database would spend its time forking and authenticating instead of answering queries, and under load it would refuse new clients outright. **Connection pooling** solves this: a pool opens a bounded set of connections once, lends one to a piece of code for the duration of its work, and takes it back afterwards so the next request can reuse it.

The connection is also where most database *safety* questions meet. The bytes on it can be read by anyone on the network unless they are encrypted with TLS. The SQL sent over it can be hijacked if user input is pasted into it. The role it logs in as decides what data it can touch. And the data it reaches must survive mistakes, which is what backups, point-in-time recovery and disciplined schema migrations are for. This lesson walks that whole path, from the first byte of the handshake to restoring the database to the second before someone ran a bad `DELETE`.

## Before you start

- **Transactions** — what `BEGIN`, `COMMIT` and `ROLLBACK` do; pooling decisions depend on transaction boundaries. See [[c7-transactions]] and [[c7-transaction-boundaries]].
- **MVCC and locks** — why long transactions hurt, used when we discuss holding connections. See [[c7-mvcc]] and [[c7-locks]].
- **TCP and TLS basics** — a handshake costs round trips, and TLS certificates prove a server's identity. See [[c4-tcp-handshake]] and [[c4-tls]].
- **Thread pools in Java** — a connection pool is the same "bounded shared resource" idea. See [[c3-thread-pools]].
- **The write-ahead log** — helpful for the recovery sections; the essentials are recapped here. See [[c7-wal]].

## The intuition

Think of a busy restaurant kitchen with eight cooking stations. Customers (HTTP requests) arrive by the hundred, but no customer needs a station for the whole meal — only while their dish is actually being cooked. A good kitchen does not build a new station for every customer and tear it down afterwards; it keeps eight stations hot and hands each order to whichever station is free. If all eight are busy, the next order waits a moment. Building a ninth station would not help much if the kitchen's single oven is already saturated.

That is a connection pool. The stations are connections, the oven is the database server's CPU and disks, and the waiting line is the pool's queue of threads. The analogy also shows the main sizing lesson: **more connections than the server can work on in parallel only add contention**. Where the analogy stops working is state. A kitchen station holds nothing from the previous customer, but a database connection can carry session state — settings, temporary tables, prepared statements — from one borrower to the next. Much of this lesson is about handling that state correctly.

## PostgreSQL Wire Protocol Overview {#c7-postgresql-protocol}

The **PostgreSQL wire protocol** (frontend/backend protocol version 3.0, in use since PostgreSQL 7.4) is the binary message format that clients such as the JDBC driver, `psql` and PgBouncer use to talk to the server. Knowing its outline explains why connections are expensive, what a prepared statement really is, and what a pooler can and cannot do.

### Connection startup

A connection's life begins before any SQL is sent.

1. The client opens a TCP connection to the server, normally on port 5432. That is one network round trip.
2. If encryption is wanted, the client sends an `SSLRequest` message; the server answers with a single byte, `S` (yes) or `N` (no), and on `S` the two sides perform a TLS handshake — at least one more round trip.
3. The client sends a `StartupMessage` containing the protocol version, the user name, the database name and optional settings such as `application_name`.
4. The server's main process (the **postmaster**) checks `pg_hba.conf` to decide which authentication method applies, and **forks a new backend process** dedicated to this client.
5. Authentication runs. With the default `scram-sha-256` method (the default password encryption since PostgreSQL 14), the client and server exchange several messages proving the client knows the password without sending it.
6. The server sends `ParameterStatus` messages (server version, encoding, time zone), a `BackendKeyData` message (a process id and secret key used to cancel queries later) and finally `ReadyForQuery`.

On a local network this whole sequence typically takes a few milliseconds; across regions or with TLS it can take tens. For a query that itself runs in half a millisecond, connecting first would dominate the request time.

### Simple and extended query

Once ready, a client can send SQL in two ways. The **simple query** protocol sends one `Query` message containing SQL text; the server parses, plans and executes it and streams back `RowDescription`, `DataRow` messages and `CommandComplete`. Values are embedded in the SQL text.

The **extended query** protocol splits the work into separate messages:

| Message | What it does |
|---|---|
| `Parse` | Sends SQL text with placeholders `$1`, `$2`, … and optionally gives the parsed statement a name |
| `Bind` | Supplies parameter values for a parsed statement, producing a **portal** (a ready-to-run instance) |
| `Describe` | Asks for the parameter or result column types |
| `Execute` | Runs a portal, optionally fetching only some rows |
| `Sync` | Ends the batch; the server commits an implicit transaction if needed and replies `ReadyForQuery` |

Two consequences matter for the rest of this lesson. First, parameter values travel in `Bind`, **separately from the SQL text**, so they can never change the statement's structure; that is the foundation of injection defence ([[c7-bind-parameters|SQL parameters]]). Second, a *named* parsed statement lives inside one backend process, so it only exists on the connection that created it — a fact that collides with some pooling modes ([[c7-session-transaction-pooling|session vs transaction pooling]]).

### ReadyForQuery tells the client the transaction state

Every `ReadyForQuery` message carries a status byte: `I` (idle, not in a transaction), `T` (inside a transaction block) or `E` (inside a failed transaction that must be rolled back). Poolers rely on this byte: PgBouncer in transaction mode knows it may hand the server connection to another client exactly when it sees `I`.

```mermaid title="Startup and one extended-query round trip"
sequenceDiagram
    participant C as Client (JDBC driver)
    participant P as postmaster
    participant B as Backend process
    C->>P: TCP connect, SSLRequest
    P-->>C: S, then TLS handshake
    C->>P: StartupMessage (user, database)
    P->>B: fork backend
    B-->>C: SCRAM authentication exchange
    B-->>C: ParameterStatus, BackendKeyData, ReadyForQuery(I)
    C->>B: Parse, Bind($1 value), Execute, Sync
    B-->>C: DataRow..., CommandComplete, ReadyForQuery(I)
```

Cancelling a running query does not use the busy connection at all: the client opens a *new* connection and sends a `CancelRequest` with the process id and secret key from `BackendKeyData`. That is why a JDBC `Statement.cancel()` works even while the original connection is blocked reading results.

## Why connections are expensive {#c7-max-connections}

PostgreSQL uses a **process-per-connection** model: every client connection is served by its own backend operating-system process. The setting **`max_connections`** (default 100) caps how many such backends can exist at once; it can only be changed with a server restart. Of those slots, `superuser_reserved_connections` (default 3) are kept back for superusers, and PostgreSQL 16 added `reserved_connections` for roles granted `pg_use_reserved_connections`, so an administrator can still log in when the application has used everything else.

### What a backend costs

Each backend is a real process. Its fixed cost is modest — a few megabytes of private memory once it has loaded catalog caches — but it is not the whole story:

- **Query memory.** Each sort or hash operation in a query may use up to `work_mem` (default 4 MB), and a complex query can run several such operations at once. With 500 connections all running reports, memory use can explode.
- **CPU contention.** A server with 16 cores can only execute about 16 backends at a time. Two hundred active queries do not run faster than sixteen; they take turns, adding context switches and cache misses.
- **Shared-structure overhead.** Taking an MVCC snapshot involves scanning the list of active backends. PostgreSQL 14 made snapshots much cheaper with many idle connections, but lock tables, the process array and per-backend bookkeeping still grow with the connection count.
- **Startup cost.** Forking, authenticating and warming a fresh backend's caches cost milliseconds each time.

Idle connections are therefore cheap-ish but not free, and *active* connections beyond the core count are actively harmful. The practical conclusion is to keep the number of server connections small and make them busy, which is exactly what a pool does.

### Doing the arithmetic

Every pool in every service instance draws from the same `max_connections` budget:

```text
total = sum over services (instances × maximumPoolSize)
total + admin and tooling headroom  <  max_connections
```

Suppose an `orders` service runs 6 instances with a pool of 20, and a `billing` service runs 4 instances with a pool of 10. That is 6 × 20 + 4 × 10 = 160 connections, which already exceeds the default 100. When autoscaling adds instances during a traffic spike, the new instances fail at start-up with `FATAL: sorry, too many clients already` — at the worst possible moment. The fixes are smaller pools per instance, a central pooler such as PgBouncer, or a deliberate increase of `max_connections` with enough RAM to back it.

You can see the current state from the server's side with the `pg_stat_activity` view:

```sql
SELECT application_name, state, count(*) AS backends
FROM pg_stat_activity
WHERE datname = 'orders'
GROUP BY application_name, state
ORDER BY backends DESC;
```

The `state` column distinguishes `active` (running a query), `idle` (connected, waiting) and `idle in transaction` (inside an open transaction, doing nothing). Many `idle in transaction` rows are a red flag: those connections hold snapshots and possibly locks while the application does something else. The setting `idle_in_transaction_session_timeout` lets the server terminate such sessions automatically.

> [!WARNING] Raising max_connections is not a scaling strategy
> A larger `max_connections` lets more clients in, but it does not add CPU. Past roughly a few times the core count of active queries, throughput flattens and latency rises. Reach for pooling first and raise the limit only with memory measurements.

## How a pool works

A **connection pool** is an object that owns a set of open physical connections. Application code asks it for a connection, uses it, and calls `close()`. On a pooled connection, `close()` does not close the socket; it returns the connection to the pool. The `DataSource` interface in JDBC is what hides this: `dataSource.getConnection()` might open a fresh connection or hand out a pooled one, and the calling code does not change.

The program below is a deliberately tiny pool, not production code, that shows the three behaviours every real pool has: reuse a warm connection if one is idle, create a new one if under the limit, otherwise wait up to a timeout and then fail.

```java title="TinyPool.java"
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

public class TinyPool {
    // Stands in for a physical connection: expensive to create, cheap to reuse.
    record Conn(int id) {}

    private final BlockingQueue<Conn> idle;
    private int created = 0;
    private final int max;

    TinyPool(int max) {
        this.max = max;
        this.idle = new ArrayBlockingQueue<>(max);
    }

    synchronized Conn tryCreate() {
        if (created == max) return null;
        created++;
        System.out.println("  opened physical connection " + created);
        return new Conn(created);
    }

    Conn borrow(long timeoutMs) throws InterruptedException {
        Conn c = idle.poll();              // reuse a warm connection first
        if (c == null) c = tryCreate();    // grow up to the maximum
        if (c == null) c = idle.poll(timeoutMs, TimeUnit.MILLISECONDS); // then wait
        if (c == null) throw new IllegalStateException(
                "pool exhausted: no connection within " + timeoutMs + " ms");
        return c;
    }

    void giveBack(Conn c) { idle.offer(c); }  // what close() does on a pooled connection

    public static void main(String[] args) throws InterruptedException {
        TinyPool pool = new TinyPool(2);
        Conn a = pool.borrow(100);
        Conn b = pool.borrow(100);
        System.out.println("borrowed " + a + " and " + b);
        try {
            pool.borrow(100);
        } catch (IllegalStateException e) {
            System.out.println("third borrow failed: " + e.getMessage());
        }
        pool.giveBack(a);
        Conn c = pool.borrow(100);
        System.out.println("after return, borrowed " + c + " (no new connection opened)");
    }
}
```

```output
  opened physical connection 1
  opened physical connection 2
borrowed Conn[id=1] and Conn[id=2]
third borrow failed: pool exhausted: no connection within 100 ms
after return, borrowed Conn[id=1] (no new connection opened)
```

The first two borrows pay the creation cost. The third finds the pool at its maximum with nothing idle, waits 100 ms, and fails — this is exactly the shape of HikariCP's `SQLTransientConnectionException: Connection is not available, request timed out after 30000ms`. After connection 1 is returned, the next borrow reuses it without opening anything. Real pools add what this toy lacks: validating that a connection is still alive, retiring old connections, resetting session state on return, metrics, and leak detection.

## HikariCP vs PgBouncer {#c7-hikari-pgbouncer}

There are two places a pool can live. An **application-side pool** such as **HikariCP** runs inside each JVM and pools that process's connections. A **proxy pooler** such as **PgBouncer** is a separate lightweight server that sits between many clients and PostgreSQL, accepting thousands of cheap client connections and multiplexing them over a small number of real server connections. They solve different problems and are often used together.

### HikariCP

HikariCP is the default connection pool in Spring Boot: if it is on the classpath (it comes with `spring-boot-starter-jdbc` and `spring-boot-starter-data-jpa`), Boot builds a `HikariDataSource` from the `spring.datasource.*` properties. Its important settings, with their HikariCP defaults:

| Setting | Default | Meaning |
|---|---|---|
| `maximumPoolSize` | 10 | Upper bound on connections, idle plus in use |
| `minimumIdle` | same as `maximumPoolSize` | Idle connections to keep warm; the default makes a fixed-size pool, which HikariCP recommends |
| `connectionTimeout` | 30000 ms | How long `getConnection()` waits before throwing |
| `idleTimeout` | 600000 ms | When idle connections above `minimumIdle` are retired |
| `maxLifetime` | 1800000 ms | Retire every connection after this age, before a firewall or the server drops it |
| `leakDetectionThreshold` | 0 (off) | Log a stack trace if a connection is held longer than this |

```yaml title="application.yml"
spring:
  datasource:
    url: jdbc:postgresql://db.internal:5432/orders?sslmode=verify-full
    username: orders_app
    password: ${DB_PASSWORD}
    hikari:
      pool-name: orders-pool
      maximum-pool-size: 20
      connection-timeout: 5000      # fail fast rather than queue requests for 30 s
      max-lifetime: 1500000         # a little under any network idle cut-off
      leak-detection-threshold: 60000
```

In Spring, a connection is borrowed when a `@Transactional` method starts (or when `JdbcTemplate` runs a statement outside a transaction) and returned when the transaction commits or rolls back. That makes **transaction length the main driver of pool demand**. A method that calls a slow payment API inside `@Transactional` holds a connection for the whole call; with 20 such calls in flight, a pool of 20 is exhausted and every other request waits.

```java title="Holding a connection too long"
@Transactional
public Order placeOrder(CreateOrderRequest req) {
    Order order = orders.save(Order.from(req));       // connection borrowed here
    paymentClient.charge(req.card(), order.total());  // 2 s HTTP call, still holding it
    return order;                                     // returned only after commit
}
```

Moving the HTTP call outside the transaction (or using an outbox, see [[c11-transactional-outbox]]) releases the connection in milliseconds instead of seconds.

**How big should the pool be?** HikariCP's own guidance starts from `connections = (core_count × 2) + effective_spindle_count`, where core count is the *database server's* cores. For an 8-core database with SSDs that suggests roughly 16–20 connections in total — across all instances, not per instance. It is a starting point to tune with metrics (`hikaricp.connections.active`, `.idle`, `.pending` via Micrometer), not a law. The key insight is counter-intuitive: a pool much smaller than the number of request threads usually gives *better* throughput, because the database does its work with less contention while the extra threads queue cheaply in the JVM.

### PgBouncer

PgBouncer speaks the PostgreSQL protocol on both sides. Applications connect to it as if it were PostgreSQL; it authenticates them, then forwards their traffic over a connection taken from its own server-side pool. Because a PgBouncer client connection costs a few kilobytes rather than a process, it can accept thousands of them (`max_client_conn`) while keeping, say, 20 real connections per database and user (`default_pool_size`).

| Question | HikariCP | PgBouncer |
|---|---|---|
| Where it runs | Inside each JVM | Separate process near the database |
| What it bounds | Connections from one application instance | Real connections to the server from all clients |
| Cost of a client connection | A real PostgreSQL backend | A few KB inside PgBouncer |
| Survives autoscaling | Total grows with instance count | Server connections stay fixed |
| Extra hop and component to run | No | Yes |
| Hides session state problems | Session state stays on one connection | Depends on pool mode |

Use HikariCP alone when you have a handful of long-running instances whose combined pools fit comfortably under `max_connections`. Add PgBouncer when there are many clients — dozens of microservice instances, autoscaling, serverless functions that each open their own connection — so that the server sees a stable, small number of backends. When both are used, keep a small Hikari pool in each instance (it avoids even the PgBouncer handshake per request) and let PgBouncer bound the total.

## Session vs Transaction Pooling {#c7-session-transaction-pooling}

A proxy pooler must decide **when a server connection may be given to another client**. PgBouncer's `pool_mode` setting offers three answers, and the choice determines which PostgreSQL features still work.

- **Session pooling**: a client gets a server connection when it connects and keeps it until it disconnects. Everything works exactly as with a direct connection, but there is little multiplexing — 1,000 connected clients still need 1,000 server connections. It mainly saves the cost of repeated connects.
- **Transaction pooling**: a client holds a server connection only for the duration of a transaction. Between transactions (when the server reports `ReadyForQuery(I)`), the connection goes back to the pool. Thousands of mostly idle clients can share a few dozen server connections. This is the mode that delivers PgBouncer's real benefit.
- **Statement pooling**: the connection is released after every statement, and multi-statement transactions are rejected. It is rarely used.

### What breaks in transaction mode

In transaction mode, two consecutive transactions from the same client may run on *different* backends. Anything that lives in the session rather than the transaction can therefore leak to another client or vanish:

| Session feature | Problem in transaction mode | Safe alternative |
|---|---|---|
| `SET search_path` / `SET timezone` | The setting stays on a backend other clients will use | `SET LOCAL` inside the transaction, or set it per role/database |
| `LISTEN` / `NOTIFY` listeners | The listening session is not yours after the transaction | A dedicated session-mode or direct connection |
| Session advisory locks `pg_advisory_lock` | The lock stays on a backend after you "leave" | `pg_advisory_xact_lock`, released at commit |
| Temporary tables | Visible to later borrowers, missing for you | `ON COMMIT DROP` within a transaction |
| `WITH HOLD` cursors | Survive the transaction on someone else's backend | Fetch within the transaction |
| SQL-level `PREPARE` | Prepared on one backend, executed on another | Protocol-level prepared statements with PgBouncer 1.21+ |

The last row needs care for Java. The PostgreSQL JDBC driver (pgjdbc) turns a `PreparedStatement` into a *named server-side statement* after it has been executed `prepareThreshold` times (default 5). Through PgBouncer in transaction mode before version 1.21, the sixth execution could land on a backend that never saw the `Parse`, producing errors such as `prepared statement "S_1" does not exist`. The traditional fix was `prepareThreshold=0` in the JDBC URL, which keeps the driver on unnamed statements. PgBouncer 1.21 added tracking of protocol-level named prepared statements in transaction mode, enabled by setting `max_prepared_statements` to a non-zero value; it re-prepares statements on whichever backend serves the client. SQL `PREPARE`/`EXECUTE` commands are still not supported in that mode.

```ini title="pgbouncer.ini (excerpt)"
[databases]
orders = host=10.0.1.5 port=5432 dbname=orders

[pgbouncer]
listen_port = 6432
pool_mode = transaction
default_pool_size = 20
max_client_conn = 2000
max_prepared_statements = 200
auth_type = scram-sha-256
```

> [!TIP] Rule of thumb
> If your code only ever uses the database through transactions and never relies on per-session settings, transaction pooling is safe and gives the biggest win. If you need `LISTEN`, session locks or session settings, give that code path its own session-mode pool or a direct connection.

## SQL Injection Defense {#c7-sql-injection-defense}

**SQL injection** is an attack in which input supplied by a user changes the *structure* of a SQL statement, not just the values in it. It happens whenever code builds SQL by concatenating strings that include untrusted data. It remains one of the most damaging web vulnerabilities (OWASP groups it under Injection; see [[c9-sql-injection]] and [[c9-owasp]]) because a single vulnerable query can expose or destroy an entire database.

The program below builds a login lookup by concatenation and prints the SQL it would send.

```java title="Injection.java"
import java.util.List;

public class Injection {
    static String concatenated(String email) {
        return "SELECT id, role FROM users WHERE email = '" + email + "'";
    }

    public static void main(String[] args) {
        String normal = "ana@example.com";
        String attack = "x' OR '1'='1";
        System.out.println(concatenated(normal));
        System.out.println(concatenated(attack));

        // With a parameter, the SQL text never changes; the value travels separately.
        String sql = "SELECT id, role FROM users WHERE email = $1";
        System.out.println(sql + "   params=" + List.of(attack));
    }
}
```

```output
SELECT id, role FROM users WHERE email = 'ana@example.com'
SELECT id, role FROM users WHERE email = 'x' OR '1'='1'
SELECT id, role FROM users WHERE email = $1   params=[x' OR '1'='1]
```

With the attacker's input, the quote inside the value closes the string literal early and `OR '1'='1'` becomes part of the `WHERE` clause, which is now true for every row. The query returns every user. Other payloads can end the statement with `;` and append another (when the driver allows multiple statements in one call), use `UNION SELECT` to read other tables, or use timing functions such as `pg_sleep` to extract data one bit at a time even when no result is shown — so "we never display the result" is no protection.

The third line shows the fix. With a parameter, the SQL text is fixed and the hostile string is only ever a *value*: the database looks for a user whose email is literally `x' OR '1'='1` and finds none.

### Defence in layers

1. **Parameterise every value** — the primary defence, described in the next section. It is the only one that eliminates the bug class rather than making it harder.
2. **Allow-list anything that cannot be a parameter** — table names, column names, sort direction. Map user choices to known-good SQL fragments in code.
3. **Least privilege** — the application role should not own tables or be able to drop them, read other schemas or run `COPY ... TO PROGRAM`. Then even a successful injection is contained. See [[c7-roles-privileges|roles and privileges]].
4. **Validation** — checking that an id is numeric or an email looks like an email improves data quality, but it is not an injection defence on its own: plenty of valid inputs (names like O'Brien) contain quotes.

Hand-written escaping (replacing `'` with `''`) is the defence to avoid. It is easy to forget once, depends on server settings and encodings, and does nothing for numeric contexts where no quotes are involved, such as `WHERE id = ` + `1 OR 1=1`.

## SQL Parameters {#c7-bind-parameters}

A **bind parameter** (or query parameter) is a placeholder in SQL text — `?` in JDBC, `$1` in the PostgreSQL protocol, `:name` in JPA and Spring's named templates — whose value is supplied separately when the statement runs. Because the server parses the SQL *before* it sees any values, a value can never become SQL syntax. That is why parameters stop injection completely for the parts of a query they cover.

### Using parameters from Java

In plain JDBC, a `PreparedStatement` takes `?` placeholders numbered from 1:

```java title="Plain JDBC (fragment inside a DAO method)"
String sql = "SELECT id, role FROM users WHERE email = ? AND active = ?";
try (Connection con = dataSource.getConnection();
     PreparedStatement ps = con.prepareStatement(sql)) {
    ps.setString(1, email);
    ps.setBoolean(2, true);
    try (ResultSet rs = ps.executeQuery()) {
        while (rs.next()) {
            System.out.println(rs.getLong("id") + " " + rs.getString("role"));
        }
    }
}
```

The `try`-with-resources block matters twice here: it closes the `ResultSet` and statement, and it returns the connection to the pool even if an exception is thrown. Forgetting it is the classic **connection leak** that `leakDetectionThreshold` exists to catch.

Higher-level APIs use the same mechanism. Spring's `JdbcTemplate.query(sql, mapper, email, true)` binds the trailing arguments. `NamedParameterJdbcTemplate` and JPA use named placeholders:

```java title="JPA and Spring Data (fragments)"
// JPQL with a named parameter
em.createQuery("select u from User u where u.email = :email", User.class)
  .setParameter("email", email)
  .getResultList();

// Spring Data derives a parameterised query from the method name
Optional<User> findByEmail(String email);

// @Query also binds; never build the string yourself
@Query(value = "select * from users where email = :email", nativeQuery = true)
Optional<User> findNative(@Param("email") String email);
```

Native queries are as safe as JPQL *when they bind*; they are vulnerable only if the string is concatenated. See [[c9-jpa-native-query-binding]].

### What cannot be a parameter

Parameters stand for **values**, never for identifiers or keywords. You cannot write `ORDER BY ?` to choose a column or `SELECT * FROM ?` to choose a table — the server must know which table and column exist when it parses, before values arrive. (`ORDER BY ?` parses, but it sorts by a constant value, which does nothing useful.) When those parts must vary, choose from a fixed list in code:

```java title="Allow-listing a sort column (fragment)"
private static final Map<String, String> SORTS = Map.of(
        "newest", "created_at DESC",
        "oldest", "created_at ASC",
        "total",  "total_cents DESC");

String orderBy = SORTS.getOrDefault(userChoice, "created_at DESC");
String sql = "SELECT id, total_cents FROM orders WHERE customer_id = ? ORDER BY " + orderBy;
```

The user's input selects a key; only strings written by the developer reach the SQL. Inside PostgreSQL functions that build dynamic SQL, the equivalent tools are `format('%I', name)` for identifiers (quoted safely) and `EXECUTE ... USING` for values.

Lists of values need care too. `WHERE id IN (?)` binds a single value; for a variable-length list either generate the right number of placeholders, or in PostgreSQL bind one array: `WHERE id = ANY(?)` with `con.createArrayOf("bigint", ids)`.

## Prepared Statements & Parameters {#c7-prepared-statements}

A **prepared statement** is a SQL statement that the server parses (and can plan) once and then executes many times with different parameter values. In the wire protocol it is a statement created by a `Parse` message, executed by `Bind` + `Execute`. In SQL it is the `PREPARE` / `EXECUTE` commands. In JDBC it is `java.sql.PreparedStatement` — which, despite the name, does not always create a server-side prepared statement.

```sql
PREPARE find_orders(bigint) AS
  SELECT id, total_cents FROM orders WHERE customer_id = $1;

EXECUTE find_orders(42);
EXECUTE find_orders(97);
DEALLOCATE find_orders;
```

The prepared statement belongs to the current session and disappears when the session ends.

### What preparation saves, and what it risks

Executing a statement involves parsing, analysis and rewriting, planning, and execution. A prepared statement skips parsing and analysis on later runs. Planning is subtler. For the first five executions, PostgreSQL makes a **custom plan** using the actual parameter values. After that it compares those costs with a **generic plan** built without knowing the values, and switches to the generic plan if it is not estimated to be more expensive. Generic plans save planning time but can be poor when data is skewed: a plan good for a customer with 3 orders may be terrible for one with 3 million. The `plan_cache_mode` setting (PostgreSQL 12+) can force `force_custom_plan` or `force_generic_plan` when the automatic choice misbehaves. Seeing which plan was used is covered in [[c7-query-plans]].

### How pgjdbc uses server-side preparation

pgjdbc sends every `PreparedStatement` through the extended protocol, so parameters are always bound separately — the injection protection does not depend on server-side preparation. For the first `prepareThreshold − 1` executions (default threshold 5) it uses *unnamed* statements that the server discards after use. From the fifth execution of the same `PreparedStatement` object, it switches to a *named* server-side statement and reuses it. The driver also keeps a per-connection cache of prepared statements (`preparedStatementCacheQueries`, default 256), so a new `PreparedStatement` with the same SQL on the same pooled connection can reuse the server-side statement.

This is why connection pools and prepared statements interact. A named statement lives on one backend; pools that keep a client on one backend (HikariCP, PgBouncer session mode) work naturally, while transaction-mode pooling needs PgBouncer 1.21+ with `max_prepared_statements` or `prepareThreshold=0`. Another trap: after a schema change such as altering a column's type, a cached plan can fail with `cached plan must not change result type`; the driver typically recovers on retry, but migrations that change result types are a moment to expect it.

> [!MISTAKE] "PreparedStatement is only about performance"
> Its most important property is security: values never become SQL text. Use it (or a framework that uses it) for every query with input, even ones that run once.

## Data Encryption {#c7-data-encryption}

**Encryption** makes data unreadable without a key. For a database there are three different places it can apply, and each defends against a different threat. Confusing them — thinking disk encryption protects against a stolen application password, say — is the most common mistake.

| Layer | Protects against | Does not protect against | PostgreSQL tools |
|---|---|---|---|
| **In transit** | Someone reading or altering traffic on the network | Anyone who can log in to the database | TLS (`ssl = on`, client `sslmode=verify-full`) |
| **At rest** | Stolen disks, snapshots or backup files | A logged-in user or a compromised app, which see plaintext | Filesystem or volume encryption; managed services encrypt storage; community PostgreSQL has no built-in transparent data encryption (TDE) |
| **Column / application level** | Database admins, backup readers, SQL injection that reads the table | A compromised application that holds the key | Encrypt in the application, or `pgcrypto` functions |

**In transit**, the risk is that credentials and query results cross networks you do not control — between availability zones, through a VPN, across the internet to a managed service. TLS covers it; the details, including why certificate verification matters, are in [[c7-ssl-connections|TLS connections]].

**At rest**, the risk is physical or storage-level access: a decommissioned disk, a copied snapshot, a backup in object storage. Volume encryption (LUKS on Linux, encrypted EBS volumes, the default storage encryption of managed services) handles it transparently. Backups need their own encryption too, because they leave the encrypted volume.

**Column-level encryption** protects specific sensitive fields — national ids, bank details, medical notes — so that even someone with full read access to the database sees ciphertext. The price is real: you cannot index or search encrypted values efficiently (equality search is possible only with a deterministic scheme or a separate keyed hash column), sorting and range queries stop working, and key management becomes your problem. Where to do the encryption matters: encrypting **in the application** with a key from a secrets manager (see [[c9-secrets]]) means the database never sees the key or plaintext. Encrypting in SQL with `pgcrypto` is simpler but sends the key to the server inside the query, where it can appear in logs or `pg_stat_activity`.

**Passwords are different**: they should be *hashed* with a slow, salted algorithm (bcrypt, scrypt, Argon2), not encrypted, because nobody — not even the application — should be able to recover them. Usually the application does this with a library such as Spring Security's `BCryptPasswordEncoder` ([[c9-owasp-crypto-failures]]).

## pgcrypto {#c7-pgcrypto}

**pgcrypto** is a PostgreSQL extension that ships with the server (in the contrib modules) and adds cryptographic functions to SQL: hashing, password hashing, symmetric and public-key encryption, and random bytes. You enable it once per database:

```sql
CREATE EXTENSION IF NOT EXISTS pgcrypto;
```

On managed services it is almost always on the allowed-extensions list. Note that `gen_random_uuid()`, which people once installed pgcrypto for, has been built into core PostgreSQL since version 13.

### Hashing and password hashing

`digest(data, 'sha256')` returns a plain cryptographic hash as `bytea`. It is suitable for fingerprints and integrity checks, **not** for passwords, because SHA-256 is fast and unsalted: attackers can try billions of guesses per second.

For passwords, pgcrypto provides `crypt()` with `gen_salt()`, which produce salted, deliberately slow hashes:

```sql
-- Store: bcrypt with cost factor 12
INSERT INTO accounts(email, password_hash)
VALUES ('ana@example.com', crypt('correct horse battery', gen_salt('bf', 12)));

-- Verify: crypt() re-reads the salt and cost from the stored hash
SELECT id FROM accounts
WHERE email = 'ana@example.com'
  AND password_hash = crypt('correct horse battery', password_hash);
```

The verification trick works because the stored hash string contains the algorithm, cost and salt; passing it as the second argument makes `crypt()` hash the candidate the same way. In practice most Java applications hash in the application instead, so the plaintext password never travels to the database or its logs — and in real code those literals would of course be bind parameters.

### Symmetric encryption

`pgp_sym_encrypt(text, key)` encrypts with OpenPGP-format symmetric encryption and returns `bytea`; `pgp_sym_decrypt(bytea, key)` reverses it. The random salt and initialisation vector mean encrypting the same value twice gives different ciphertexts, which is good for secrecy but means you cannot search with `WHERE ssn_enc = pgp_sym_encrypt(...)`.

```sql
CREATE TABLE patients (
  id        bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  name      text NOT NULL,
  ssn_enc   bytea NOT NULL,
  ssn_hmac  bytea NOT NULL   -- keyed hash, allows exact-match lookup
);

INSERT INTO patients(name, ssn_enc, ssn_hmac)
VALUES ('Ana', pgp_sym_encrypt('123-45-6789', $1), hmac('123-45-6789', $2, 'sha256'));

SELECT name, pgp_sym_decrypt(ssn_enc, $1) AS ssn
FROM patients
WHERE ssn_hmac = hmac('123-45-6789', $2, 'sha256');
```

Here `$1` and `$2` are two different keys bound by the application. The `hmac` column gives a deterministic, keyed fingerprint for exact lookups without exposing the value; a separate key keeps it independent from the encryption key. `pgp_pub_encrypt` / `pgp_pub_decrypt` work the same way with public/private key pairs, useful when many writers should encrypt but only one back-office service can decrypt.

> [!WARNING] The key travels with the query
> With pgcrypto, the key reaches the server as a parameter or literal. With `log_statement = 'all'` or an error that logs the statement, a literal key can be written to the server log. Always bind keys as parameters, never log parameter values in production, and prefer application-side encryption when the database operators themselves are outside the trust boundary.

## PostgreSQL Hosting & Managed Services {#c7-managed-postgres}

You can run PostgreSQL yourself — on a virtual machine, on bare metal, or in Kubernetes with an operator such as CloudNativePG — or use a **managed service**, where a provider runs the servers and exposes the database as a product. Common managed offerings include Amazon RDS for PostgreSQL and Aurora PostgreSQL, Google Cloud SQL and AlloyDB, Azure Database for PostgreSQL Flexible Server, and newer platforms such as Neon and Supabase.

### What the provider takes over

A managed service typically handles provisioning, operating-system and minor-version patching during a maintenance window, automated daily backups with point-in-time recovery inside a retention window, storage encryption, monitoring dashboards, and high availability through a standby in another availability zone with automatic failover (see [[c15-rds-multi-az-read-replicas]]). Read replicas can be added with a click (replication is covered in [[c7-replication]]).

### What changes for you

Managed PostgreSQL is still PostgreSQL, but with restrictions that surprise people moving from a self-hosted server:

- **No true superuser.** You get a privileged role (on RDS, membership in `rds_superuser`) that can create roles and extensions but cannot read server files, run untrusted languages, or use `COPY ... TO PROGRAM`.
- **Extensions from an allow-list only.** Common ones (`pgcrypto`, `pg_stat_statements`, `postgis`) are available; your own C extensions are not.
- **Configuration through the provider.** Settings go in a parameter group or flags; some are fixed. Changing `max_connections` usually means a restart, and default values often scale with instance memory.
- **Backups are the provider's format.** Automated snapshots restore only inside that provider; for portability or long-term archives you still take your own `pg_dump`s.
- **Failover changes the server behind the hostname.** Connections drop during failover and patching, so pools must validate and replace connections (HikariCP does), and application code must retry idempotent work.

Many providers also offer built-in pooling — RDS Proxy, Supabase's Supavisor, Neon's PgBouncer endpoint — which behaves like the transaction-mode pooling described earlier, with the same session-state caveats.

The decision usually comes down to team capacity. Self-hosting gives full control, superuser access and lower raw cost, but someone must own patching, backups, failover and restore drills. Managed services cost more per unit of compute and limit control, but make the boring, critical operations someone else's job. Either way, you still own schema design, query performance, roles and privileges, and *testing your restores*.

## Roles, GRANT, REVOKE & Least Privilege {#c7-roles-privileges}

PostgreSQL controls access with **roles**. A role is a named identity that can own objects, hold privileges, and be a member of other roles. A role with the `LOGIN` attribute can connect, so it acts as a user; a role without it acts as a group. **Privileges** are specific rights on specific objects — `SELECT` on a table, `USAGE` on a schema, `CONNECT` on a database — given with `GRANT` and taken away with `REVOKE`. **Least privilege** is the principle of giving each role exactly the rights its job requires and nothing more, so a bug, leaked password or injection does limited damage.

### Who can do what by default

The creator of an object is its **owner**, and owners can do anything to their objects, including `DROP` and `ALTER`. Superusers bypass all permission checks. Every role is implicitly a member of the pseudo-role `PUBLIC`, and a few defaults are granted to `PUBLIC`: `CONNECT` and `TEMPORARY` on new databases and `EXECUTE` on new functions. Before PostgreSQL 15, every user could also create objects in the `public` schema; PostgreSQL 15 removed that `CREATE` privilege from `PUBLIC`, a security improvement that breaks some old setup scripts.

### A least-privilege layout for one application

A common pattern separates three roles: an **owner** role that owns the schema and runs migrations, an **application** role used by the service at runtime, and a **read-only** role for analysts or reporting.

```sql
-- Group roles (NOLOGIN) hold privileges
CREATE ROLE orders_owner NOLOGIN;
CREATE ROLE orders_rw NOLOGIN;
CREATE ROLE orders_ro NOLOGIN;

-- Login roles inherit from groups
CREATE ROLE orders_migrator LOGIN PASSWORD 'from-secrets-manager' IN ROLE orders_owner;
CREATE ROLE orders_app      LOGIN PASSWORD 'from-secrets-manager' IN ROLE orders_rw;
CREATE ROLE report_reader   LOGIN PASSWORD 'from-secrets-manager' IN ROLE orders_ro;

CREATE SCHEMA orders AUTHORIZATION orders_owner;
REVOKE ALL ON DATABASE shop FROM PUBLIC;
GRANT CONNECT ON DATABASE shop TO orders_rw, orders_ro;

GRANT USAGE ON SCHEMA orders TO orders_rw, orders_ro;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA orders TO orders_rw;
GRANT USAGE ON ALL SEQUENCES IN SCHEMA orders TO orders_rw;
GRANT SELECT ON ALL TABLES IN SCHEMA orders TO orders_ro;

-- Future tables created by the owner get the same grants automatically
ALTER DEFAULT PRIVILEGES FOR ROLE orders_owner IN SCHEMA orders
  GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO orders_rw;
ALTER DEFAULT PRIVILEGES FOR ROLE orders_owner IN SCHEMA orders
  GRANT USAGE ON SEQUENCES TO orders_rw;
ALTER DEFAULT PRIVILEGES FOR ROLE orders_owner IN SCHEMA orders
  GRANT SELECT ON TABLES TO orders_ro;
```

The runtime role `orders_app` can read and modify rows but cannot `DROP`, `ALTER` or `TRUNCATE` tables, create new objects, or touch other schemas. `GRANT ... ON ALL TABLES` affects only tables that exist *now*, which is why `ALTER DEFAULT PRIVILEGES` is needed: without it, a table added by next week's migration would be invisible to the application. (The passwords shown are placeholders; real ones come from a secrets manager and are never committed.)

`REVOKE` removes privileges: `REVOKE DELETE ON orders.audit_log FROM orders_rw;` makes an audit table append-only for the application. Privileges can be narrowed further — `GRANT UPDATE (status) ON orders.orders TO support` allows updating one column. PostgreSQL 14 added predefined roles such as `pg_read_all_data` and `pg_write_all_data` for broad read or write access without superuser.

To inspect privileges, `\dp orders.*` in `psql` shows access lists, and `has_table_privilege('orders_app', 'orders.orders', 'DELETE')` answers a specific question.

> [!IMPORTANT] Never run the application as the owner or a superuser
> The owner can drop every table; a superuser can read server files and run shell commands with `COPY ... TO PROGRAM`. An injection bug in an app running as either is a full compromise. Running as a narrow `orders_app` role turns the same bug into a much smaller incident.

## Row-Level Security {#c7-row-level-security}

Privileges decide which *tables and columns* a role can use. **Row-level security (RLS)** decides which *rows* inside a table a role can see or change. Once enabled on a table, every query against it is automatically filtered by **policies** — boolean expressions the server adds to the query — so a forgotten `WHERE tenant_id = ?` in application code cannot leak another customer's data.

### Enabling RLS and writing policies

```sql
ALTER TABLE invoices ENABLE ROW LEVEL SECURITY;

CREATE POLICY tenant_isolation ON invoices
  USING (tenant_id = current_setting('app.tenant_id')::bigint)
  WITH CHECK (tenant_id = current_setting('app.tenant_id')::bigint);
```

The `USING` expression filters existing rows for `SELECT`, `UPDATE` and `DELETE`: rows for which it is not true are invisible, as if they did not exist. The `WITH CHECK` expression validates new or modified rows for `INSERT` and `UPDATE`: an attempt to write a row for another tenant fails with an error. A policy can be limited to one command (`FOR SELECT`, `FOR INSERT`, …) and to certain roles (`TO orders_rw`). Multiple permissive policies on a table are combined with `OR`; policies created `AS RESTRICTIVE` are combined with `AND`.

Two defaults are essential to understand. First, if RLS is enabled and **no policy applies**, the default is deny: the role sees no rows. Second, **table owners, superusers and roles with `BYPASSRLS` are exempt**. Because owners bypass RLS, testing policies while logged in as the owner shows every row and gives false confidence. `ALTER TABLE invoices FORCE ROW LEVEL SECURITY` applies policies to the owner too.

### Passing the tenant from the application

The policy above reads a custom setting, `app.tenant_id`, which the application sets per request. With connection pooling, the setting must not survive into the next borrower's work, so use `SET LOCAL` (or `set_config(..., true)`), which lasts only until the transaction ends:

```sql
BEGIN;
SELECT set_config('app.tenant_id', '42', true);   -- true = local to this transaction
SELECT id, amount FROM invoices;                   -- only tenant 42's rows
COMMIT;                                            -- setting is gone
```

`set_config` is usually preferred from Java because, unlike `SET LOCAL`, it accepts a bind parameter: `SELECT set_config('app.tenant_id', ?, true)`. A plain session-level `SET app.tenant_id = 42` on a pooled connection would leak tenant 42's identity to whichever request borrows the connection next — a serious bug that RLS was supposed to prevent. If the setting is missing, `current_setting('app.tenant_id')` raises an error, which fails safe; `current_setting('app.tenant_id', true)` returns `NULL` instead, which also matches no rows.

RLS has costs. The policy expression runs as part of every query, so it must be cheap and backed by an index (here, on `tenant_id`). Functions called inside policies should be simple and marked appropriately. And RLS protects only queries that go through PostgreSQL's executor as a non-exempt role; it is a strong second line of defence for multi-tenant systems, not a replacement for authorisation checks in the application ([[c9-owasp-broken-access-control]]).

## TLS Connections & Certificate Verification {#c7-ssl-connections}

**TLS** (Transport Layer Security, still called SSL in PostgreSQL's settings) encrypts the connection between client and server and lets the client verify it is talking to the real server. Without it, passwords during some authentication methods, query text and every result row cross the network in readable form. TLS itself is covered in [[c4-tls]]; this section covers how PostgreSQL uses it and the one setting that decides whether you are actually protected.

### Server side

The server needs `ssl = on` plus a certificate and private key (`ssl_cert_file`, `ssl_key_file`). The `pg_hba.conf` file decides which connections must use TLS: a `hostssl` line matches only encrypted connections, `hostnossl` only unencrypted ones, and `host` either. Requiring TLS for all remote clients looks like this:

```text title="pg_hba.conf (excerpt)"
# TYPE    DATABASE  USER        ADDRESS        METHOD
hostssl   shop      orders_app  10.0.0.0/16    scram-sha-256
host      all       all         0.0.0.0/0      reject
```

Lines are matched top to bottom; the first match wins.

### Client side: sslmode

The client's `sslmode` parameter (used by libpq and, with the same names, by pgjdbc) chooses how strict to be:

| `sslmode` | Encrypts? | Verifies the server's certificate chain? | Checks the host name? |
|---|---|---|---|
| `disable` | No | No | No |
| `allow` | Only if the server insists | No | No |
| `prefer` (default) | If the server supports it | No | No |
| `require` | Yes | No | No |
| `verify-ca` | Yes | Yes | No |
| `verify-full` | Yes | Yes | Yes |

The default, `prefer`, is the dangerous one: it silently falls back to plaintext if the server, or an attacker pretending to be the server, declines TLS. Even `require` only guarantees encryption to *whoever answered*. An attacker positioned on the network can present their own certificate, decrypt, and relay to the real server — a man-in-the-middle attack. Only **`verify-full`** checks that the certificate was issued by a trusted certificate authority *and* names the host you meant to reach. (One libpq nuance: with `require`, if a root certificate file is present, libpq behaves like `verify-ca`. pgjdbc does not share this quirk, so do not rely on it.)

```text
jdbc:postgresql://db.internal:5432/shop?sslmode=verify-full&sslrootcert=/etc/ssl/db-ca.pem
```

Managed services publish their CA bundle for exactly this purpose. In pgjdbc, `sslrootcert` points at the CA file; without it the driver looks for `~/.postgresql/root.crt`.

Certificates can also authenticate clients. With the `cert` method in `pg_hba.conf`, the client presents its own certificate (`sslcert`, `sslkey`) whose common name must match the database user — this is mutual TLS ([[c4-mtls]]), useful for service-to-service access without passwords. Finally, the `pg_stat_ssl` view shows, per backend, whether a connection is encrypted and with which protocol version and cipher, which is the quickest way to prove your settings work.

## Logical vs Physical Backup & Restore {#c7-backup-restore}

A **backup** is a copy of the database from which you can rebuild it after hardware failure, a bad deploy, accidental deletion, ransomware or a region outage. PostgreSQL offers two fundamentally different kinds. A **logical backup** captures the database as SQL-level content: `CREATE` statements for the schema and the rows of each table. A **physical backup** copies the server's actual data files — the bytes in the data directory — plus the write-ahead log needed to make them consistent.

| | Logical (`pg_dump`) | Physical (`pg_basebackup`, file-level) |
|---|---|---|
| Granularity | One database, or chosen schemas/tables | The whole cluster (all databases) |
| Portable across major versions? | Yes — the standard way to upgrade | No — same major version and platform only |
| Speed for large databases | Slow to restore: rows reinserted, indexes rebuilt | Fast: files copied back, no rebuilding |
| Point-in-time recovery | No — only the moment of the dump | Yes, combined with archived WAL |
| Size | Compact (indexes stored as definitions) | Full size including indexes and bloat |
| Typical use | Small/medium databases, migrations, copying a table, upgrades | Large production clusters, disaster recovery, building replicas |

The two answer different questions. "Give me last night's `customers` table so I can compare" is a logical-backup question. "Our 2 TB primary's disk failed; restore everything to 14:32 today" is a physical-backup question.

### RPO and RTO

Two numbers describe what a backup strategy must achieve. The **Recovery Point Objective (RPO)** is how much recent data you can afford to lose: nightly dumps alone mean up to 24 hours of lost writes. The **Recovery Time Objective (RTO)** is how long you can afford to be down while restoring: reloading a 2 TB logical dump and rebuilding its indexes can take many hours, while copying physical files back is far faster. Physical backups with continuous WAL archiving can achieve an RPO of seconds to minutes, which is why serious production systems use them; many teams add periodic logical dumps for portability and table-level restores.

Replication is not a backup. A replica ([[c7-streaming-replication]]) faithfully copies a `DROP TABLE` within milliseconds. Backups exist precisely to go *back* in time.

> [!IMPORTANT] A backup you have not restored is a hope, not a backup
> Schedule regular restore tests into a scratch environment, measure how long they take, and run a sanity query on the result. That is the only way to know both that the backup works and what your real RTO is.

## pg_dump, pg_restore & pg_basebackup {#c7-pg-dump-restore}

These three programs ship with PostgreSQL. `pg_dump` makes logical backups of one database, `pg_restore` loads the non-plain formats of those backups, and `pg_basebackup` makes physical backups of a whole running cluster.

### pg_dump

`pg_dump` connects as an ordinary client and reads everything inside a single repeatable-read transaction, so the dump is a consistent snapshot even while the application keeps writing ([[c7-isolation-levels]]). It does not block normal reads and writes, though it does block schema changes such as `ALTER TABLE` on the tables it is reading. It has four output formats:

| Flag | Format | Restore with | Notes |
|---|---|---|---|
| `-Fp` (default) | Plain SQL script | `psql` | Human-readable; no selective or parallel restore |
| `-Fc` | Custom archive | `pg_restore` | Compressed; pick objects at restore time; parallel restore |
| `-Fd` | Directory, one file per table | `pg_restore` | The only format that supports parallel *dumping* with `-j` |
| `-Ft` | Tar archive | `pg_restore` | Rarely the best choice |

```bash
# Compressed custom-format dump of one database
pg_dump -h db.internal -U backup_user -d shop -Fc -f shop_2026-11-30.dump

# Parallel directory-format dump using 4 workers
pg_dump -h db.internal -U backup_user -d shop -Fd -j 4 -f shop_dir

# Roles and tablespaces are cluster-wide, so pg_dump does not include them
pg_dumpall -h db.internal -U postgres --globals-only -f globals.sql
```

The last command is easy to forget. A dump of one database contains `GRANT` statements that refer to roles, but not the roles themselves; restoring onto a fresh server without `globals.sql` produces errors about missing roles. Other useful options are `-n`/`-t` to dump only certain schemas or tables, `--schema-only` and `--data-only`, and `--no-owner` when restoring into an environment with different role names.

### pg_restore

```bash
createdb -h staging.internal -U postgres shop_restore
pg_restore -h staging.internal -U postgres -d shop_restore -j 4 shop_2026-11-30.dump

# Restore a single table's data into an existing database
pg_restore -d shop_restore --data-only -t customers shop_2026-11-30.dump

# See what the archive contains
pg_restore -l shop_2026-11-30.dump
```

`pg_restore` loads data first and then builds indexes and constraints, which is much faster than maintaining indexes during each insert. The `-j` option runs that work in parallel. `--clean --if-exists` drops existing objects before recreating them; `-l` lists the archive's table of contents, and editing that list and passing it back with `-L` restores a hand-picked subset. Because a logical dump is plain SQL underneath, restoring into a *newer* major version works — dump with the newer version's `pg_dump` for best results — which makes it the simplest upgrade path for small databases.

### pg_basebackup

`pg_basebackup` connects using the replication protocol (the role needs the `REPLICATION` attribute and a matching `replication` entry in `pg_hba.conf`) and copies the entire data directory of a running server.

```bash
pg_basebackup -h db.internal -U replicator -D /backups/base_2026-11-30 \
  -Ft -z -X stream -P
```

Here `-Ft -z` writes compressed tar files, `-P` shows progress, and `-X stream` also streams the WAL generated *during* the copy. That matters because the files are copied while the database changes, so the copy is internally inconsistent; replaying the WAL from the backup period makes it consistent. Without that WAL (either streamed or archived), the base backup cannot be started. PostgreSQL 17 added incremental backups (`--incremental`, combined later with `pg_combinebackup`), which copy only blocks changed since a previous backup.

Many teams use a dedicated tool such as pgBackRest or Barman on top of these mechanisms: they handle scheduling, parallel compression, retention, encryption, verification and upload to object storage.

## WAL Archiving & Point-in-Time Recovery {#c7-pitr}

**Point-in-time recovery (PITR)** restores a database cluster to its exact state at any chosen moment — for example, one second before a mistaken `DELETE FROM orders` with no `WHERE` clause. It combines a physical base backup with a continuous archive of the **write-ahead log (WAL)**.

### Why WAL makes this possible

PostgreSQL writes every change to the WAL before changing data files ([[c7-wal]]). The WAL is a sequential record of every modification, divided into segment files, 16 MB each by default. Normally old segments are recycled once a checkpoint makes them unnecessary for crash recovery. **WAL archiving** instead copies each completed segment to safe storage. With a base backup taken at 02:00 and every WAL segment since, you can rebuild any moment after 02:00: restore the base backup, then replay WAL up to the moment you want and stop.

```mermaid title="PITR: base backup plus replayed WAL"
flowchart LR
    B["Base backup, Sunday 02:00"] --> R["Restore files to new data directory"]
    W["Archived WAL segments 02:00 onward"] --> P["Replay WAL"]
    R --> P
    P --> S{"Reached recovery_target_time?"}
    S -- "no" --> P
    S -- "yes, 14:31:59" --> O["Stop, promote, open for writes"]
```

### Turning on archiving

```text title="postgresql.conf (excerpt)"
wal_level = replica          # default since PostgreSQL 10; needed for archiving
archive_mode = on            # requires a restart
archive_command = 'test ! -f /archive/%f && cp %p /archive/%f'
```

PostgreSQL runs `archive_command` for every completed segment, substituting `%p` (path of the file) and `%f` (its file name). The command must return success only once the file is durably stored; on failure PostgreSQL keeps the segment and retries, so a broken archive destination makes WAL pile up in `pg_wal` until the disk fills. The `test ! -f` guard refuses to overwrite an existing file, which protects the archive if two servers are misconfigured to share it. Production setups use pgBackRest, WAL-G or Barman instead of `cp`, because they compress, encrypt, upload to object storage and verify. A segment is archived only when it is full, so on a quiet database `archive_timeout` forces a switch at a maximum interval, bounding how much recent data could be lost.

### Recovering to a point in time

Since PostgreSQL 12, recovery is configured with ordinary settings plus a signal file:

1. Stop the damaged server (or use a new machine) and restore the base backup into an empty data directory.
2. Set `restore_command`, the reverse of `archive_command`, for example `restore_command = 'cp /archive/%f %p'`.
3. Set the target: `recovery_target_time = '2026-11-30 14:31:59+00'`. Alternatives are `recovery_target_xid`, `recovery_target_lsn` or a named `recovery_target_name` created earlier with `pg_create_restore_point()`.
4. Create an empty file named `recovery.signal` in the data directory and start the server.
5. PostgreSQL replays WAL until the target. What happens then is controlled by `recovery_target_action`: the default `pause` lets you inspect the data in read-only mode before running `pg_wal_replay_resume()`; `promote` opens the database for writes immediately.

After promotion the server starts a new **timeline**, a new branch of WAL history, so that the new writes never get confused with the abandoned WAL from after the target. Finding the right target time usually means checking application logs or `pg_stat_statements` for when the bad statement ran; pausing at the target and verifying before promoting is cheaper than replaying everything again.

Managed services expose the same capability as "restore to point in time" with a timestamp picker, normally creating a *new* instance — and then the application must be pointed at it.

## Versioned Schema Migrations {#c7-schema-migrations}

A **schema migration** is a scripted, repeatable change to the database's structure — create a table, add a column, add an index — or to reference data. **Versioned migrations** number those scripts and keep a record in the database of which have run, so every environment (each developer's laptop, CI, staging, production) can be brought to exactly the same schema by applying the missing scripts in order. Without them, schema changes are applied by hand, environments drift, and "it works on staging" stops meaning anything.

### How Flyway and Liquibase work

The two common Java tools are **Flyway** and **Liquibase** (see [[c8-flyway-liquibase]]); Spring Boot runs either automatically at start-up if it is on the classpath. With Flyway, migrations are SQL files whose names encode their version:

```text
src/main/resources/db/migration/
  V1__create_orders.sql
  V2__add_orders_status.sql
  V3__index_orders_customer.sql
```

On start-up Flyway takes a lock, reads its history table (`flyway_schema_history`), applies every pending version in ascending order, and records each one with a checksum of its contents. If someone edits an already-applied file, the checksum no longer matches and validation fails — an intentional guard, because changing history means environments that ran the old version now differ silently. **The rule is that applied migrations are immutable; fixes go in a new version.** Liquibase does the same with a changelog of change sets tracked in `DATABASECHANGELOG`, and can express changes in XML/YAML as well as SQL.

PostgreSQL helps here because most DDL is **transactional** ([[c7-transactional-ddl]]): Flyway runs each migration in a transaction, so a failure halfway through rolls back cleanly instead of leaving a half-changed schema. Exceptions exist — `CREATE INDEX CONCURRENTLY` cannot run inside a transaction block, so such a migration must be marked to run outside one.

### Safe changes on a live database

Migrations run against a database that is serving traffic, often while old and new application versions are both running during a rolling deploy. Two things make a change unsafe: locks held too long and incompatibility with the running code.

Most `ALTER TABLE` forms take an `ACCESS EXCLUSIVE` lock, blocking all reads and writes on the table ([[c7-locks]]). If they must rewrite the table, they hold it for the whole rewrite. Worse, even a quick `ALTER` must *wait* for that lock behind any long-running query, and every query that arrives meanwhile queues behind the `ALTER` — a short change can freeze a hot table. Practical rules for PostgreSQL 16:

| Change | Safe pattern |
|---|---|
| Add a column | Fine, including with a constant default — metadata-only since PostgreSQL 11 |
| Add an index | `CREATE INDEX CONCURRENTLY` (outside a transaction) |
| Add a `NOT NULL` or foreign-key constraint | Add as `NOT VALID`, then `VALIDATE CONSTRAINT` separately (a lighter lock) |
| Change a column type | Usually a full rewrite: add a new column, backfill in batches, switch, drop the old one |
| Any DDL on a busy table | `SET lock_timeout = '5s'` first, and retry instead of queueing everyone |

```sql title="V3__index_orders_customer.sql"
-- Flyway: mark this script to run outside a transaction, because
-- CREATE INDEX CONCURRENTLY cannot run inside one.
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_orders_customer
  ON orders (customer_id);
```

For incompatibility, use **expand and contract**. To rename `orders.state` to `orders.status`: first *expand* by adding `status` and writing both columns; backfill old rows in batches; deploy code that reads `status`; and only when no running version uses `state`, *contract* by dropping it in a later migration. At every step both the current and the previous application version work, so rolling deploys and rollbacks are safe. Destructive changes (`DROP COLUMN`, `DROP TABLE`) are released last and only after a backup.

Two more operational points. Migrations should run as the schema owner role (`orders_migrator` above), not as the runtime application role, so the application cannot alter its own schema. And many teams run migrations as a separate deployment step rather than at application start-up, so that ten instances starting at once do not race (Flyway's lock prevents corruption, but a slow migration still blocks every instance's start-up). Testing migrations against a realistic database copy is covered in [[c13-schema-migration-tests]].

## In real systems

A typical production Spring Boot service on PostgreSQL ties all of these together. Each instance has a fixed-size HikariCP pool of 10–20, sized from load tests rather than thread counts, with `connection-timeout` of a few seconds so overload fails fast and visibly. Dashboards track active, idle and pending pool connections, and an alert fires when pending stays above zero. Where the fleet is large or autoscaled — or functions run serverless — PgBouncer or a managed proxy runs in transaction mode, and the team has audited code for session state.

The service connects as a narrow runtime role over `verify-full` TLS, with credentials injected from a secrets manager and rotated ([[c9-secret-rotation]]). Every query is parameterised through Spring Data or `JdbcTemplate`, and code review rejects string-built SQL. Multi-tenant SaaS products add RLS policies keyed by a transaction-local tenant setting. Highly sensitive columns are encrypted in the application, with keys in a key-management service. Migrations live in the repository as Flyway scripts, run by the owner role in a deployment step, and follow expand-and-contract.

On the data-safety side, a managed service or pgBackRest takes nightly base backups and archives WAL continuously, giving an RPO of minutes, with backups copied to another region. A scheduled job restores the latest backup into a scratch instance weekly and runs checks. Before risky migrations, someone takes an extra `pg_dump` of the affected tables.

## Trade-offs and alternatives

**Pool size.** Too small, and threads wait even though the database is idle; too large, and the database thrashes with contention while memory use climbs. Fixed-size pools behave predictably; dynamic pools save connections at quiet times but pay connect costs during spikes, exactly when you can least afford them.

**App pool vs proxy pooler.** HikariCP alone is simplest and keeps full session semantics. PgBouncer bounds server connections independent of the client count but adds a hop, a component to run and monitor, and (in transaction mode) restrictions on session features. Reactive applications use R2DBC with its own pool (`r2dbc-pool`); Java 21 virtual threads make it cheap to have thousands of waiting request threads, which makes the connection pool *more* important as the real limit on concurrency ([[c6-virtual-threads-boot]]).

**Security controls.** Parameters cost nothing and should be universal. RLS gives strong tenant isolation but adds per-query cost, complicates debugging, and requires discipline about which role connects. Column encryption protects against database-level readers at the price of search, sort and key management.

**Backups.** Logical dumps are simple and portable but slow to restore and only as fresh as the last run. Physical backups with WAL archiving give fine-grained recovery and fast restores at the cost of more storage, tooling and expertise. Managed services make PITR a checkbox, but tie restores to the provider.

**Migrations.** Running migrations at application start-up is convenient for small systems; a separate step is safer at scale. Expand-and-contract takes several deploys for one logical change, which is the price of zero downtime.

## Common mistakes

- **Sizing the pool to the HTTP thread count.** 200 Tomcat threads do not need 200 connections; the database cannot run 200 queries in parallel. Start near the HikariCP formula and measure.
- **Slow work inside `@Transactional`.** Remote calls, file uploads or user think-time while holding a connection exhaust the pool. Keep transactions to database work only.
- **Forgetting to close connections in manual JDBC.** Always use `try`-with-resources; turn on `leak-detection-threshold` in non-production environments to find leaks.
- **Ignoring the total across instances.** Each service's pool looks reasonable alone; together with autoscaling they exceed `max_connections`. Do the multiplication.
- **Session `SET` on pooled connections.** A setting such as a tenant id or `search_path` leaks to the next borrower. Use `SET LOCAL` or `set_config(..., true)` inside a transaction.
- **Switching PgBouncer to transaction mode without an audit.** `LISTEN`, session advisory locks, temp tables and old-style prepared statements break, often only under load.
- **Concatenating "trusted" values into SQL.** Values from a database row, a header or an admin form are still input. Parameterise everything; allow-list identifiers.
- **Using `sslmode=require` and believing the connection is verified.** It encrypts but does not authenticate the server. Use `verify-full` with the CA certificate.
- **Running the app as the table owner or superuser.** A single injection becomes total compromise. Use a separate runtime role and default privileges.
- **Testing RLS as the owner.** Owners bypass policies unless `FORCE ROW LEVEL SECURITY` is set; test as the real application role.
- **Treating replicas as backups, or never testing restores.** Replicas copy mistakes instantly; untested backups fail when needed.
- **Dumping a database without its roles.** Add `pg_dumpall --globals-only` so a restore onto a new server works.
- **Editing an applied migration, or running a blocking `ALTER` on a hot table.** Add a new version instead, and use `CONCURRENTLY`, `NOT VALID` and `lock_timeout`.

## Interview perspective

**"Why do we need connection pooling?"** A strong answer covers cost and limits: a PostgreSQL connection means a TCP and often TLS handshake, authentication and a forked backend process, so per-request connections add milliseconds and load; and `max_connections` is a hard global limit. A pool reuses warm connections and caps concurrency at a level the database handles well. Mention that `close()` returns the connection to the pool.

**"The pool is exhausted in production — what do you check?"** Look at pool metrics (active vs pending), find long transactions in `pg_stat_activity` (especially `idle in transaction`), look for remote calls inside `@Transactional`, check leak-detection logs for unclosed connections, and check for slow queries holding connections. Increasing the pool is the last resort and must respect the total budget.

**"HikariCP or PgBouncer?"** They are complementary: HikariCP bounds one instance's connections; PgBouncer bounds the server's total and lets thousands of clients share a few backends. Follow-up: "What breaks in transaction pooling?" — session settings, `LISTEN`, session advisory locks, temp tables, and named prepared statements unless PgBouncer is 1.21+ with `max_prepared_statements` set.

**"How do you prevent SQL injection? What about a user-chosen sort column?"** Parameters for every value, because the server parses the SQL before it sees them; allow-lists for identifiers; least-privilege roles as containment. Interviewers listen for the distinction between parameterisation and escaping.

**"How would you isolate tenants in one database?"** A `tenant_id` column on every table, application-level filtering, and RLS as a backstop, with the tenant passed via a transaction-local setting so pooling cannot leak it. Strong candidates mention the owner/BYPASSRLS exemption.

**"Someone dropped a table at 14:32. How do you recover?"** PITR: restore the latest base backup, replay archived WAL to just before 14:32 with `recovery_target_time`, pause and verify, then either promote or copy the table back with `pg_dump` into production. Explain RPO and RTO, and why replicas did not help.

## Practice

1. Three services connect to one PostgreSQL server with `max_connections = 200`: `api` (8 instances, pool 15), `worker` (4 instances, pool 10) and `reports` (2 instances, pool 5). Compute the total. What happens if `api` autoscales to 12 instances? Propose two fixes.
2. Rewrite this method so it holds a connection for as little time as possible, and explain what could go wrong if the payment succeeds but the second transaction fails: a `@Transactional` method that saves an order, calls a payment API, then marks the order paid.
3. A search endpoint accepts `sort=price|name|newest` and `dir=asc|desc`. Write the Java that builds a safe query using bind parameters for the search term and an allow-list for the sort.
4. Write the SQL to create roles for a `blog` schema: an owner, a runtime role that can read and write posts but only insert into `audit_log`, and a read-only role — including default privileges for future tables.
5. Write an RLS policy so that users of a `notes` table see and modify only their own notes, using a transaction-local `app.user_id` setting. How would you verify it as the application role?
6. Plan the migrations, as a sequence of Flyway versions and deploys, to change `orders.amount` from `integer` (dollars) to `bigint` cents without downtime.

```quiz
Q: Why can a pool much smaller than the number of request threads give better throughput?
- [ ] Smaller pools use faster network sockets
- [x] The database can only execute about as many queries in parallel as it has cores, so extra connections add contention while queued threads wait cheaply in the JVM
- [ ] HikariCP disables its validation checks when the pool is small
- [ ] PostgreSQL caches query results per connection, and fewer connections share the cache better
> Beyond roughly the server's parallel capacity, more active connections make queries take turns on CPUs and disks, adding context switches and lock contention. Socket speed and per-connection result caching are not how PostgreSQL works; it has no per-connection result cache.
```

```quiz
Q: A service uses PgBouncer in transaction mode and runs `SET search_path = tenant_7` once after connecting. What is the risk?
- [ ] PgBouncer rejects the SET command entirely
- [ ] The setting applies only to the next statement
- [x] The setting stays on a server backend that later serves other clients, while this client's later transactions may run on backends without it
- [ ] Nothing, because PgBouncer replays session settings on every backend
> In transaction mode a server connection is handed to another client after each transaction, so session state leaks to whoever gets that backend next. PgBouncer does not replay arbitrary SET commands. Use SET LOCAL inside each transaction or configure the setting per role.
```

```quiz
Q: Why does a bind parameter prevent SQL injection while escaping quotes is considered fragile?
- [ ] Parameters are encrypted before being sent
- [ ] The driver removes dangerous characters from parameters
- [x] The server parses the SQL text before receiving values, so a value can never change the statement's structure
- [ ] Parameters are limited to 255 characters
> In the extended protocol, Parse carries the SQL and Bind carries values separately, so the input `x' OR '1'='1` is compared literally. Escaping tries to make data safe inside SQL text and fails when forgotten, in numeric contexts or with encoding edge cases. Parameters are not encrypted or filtered, and have no such length limit.
```

```quiz
Q: A client connects with `sslmode=require`. Which attack does this still allow?
- [ ] A passive eavesdropper reading query results
- [x] A man-in-the-middle presenting its own certificate and relaying traffic
- [ ] The server silently downgrading to plaintext
- [ ] Nothing; require is equivalent to verify-full
> `require` insists on encryption, which stops passive eavesdropping and downgrades, but does not check that the certificate belongs to the intended server. `verify-full` checks the CA chain and the host name, which defeats impersonation.
```

```quiz
Q: Your nightly `pg_dump` ran at 01:00. At 15:00 someone deletes most of the orders table. What does PITR give you that the dump does not?
- [ ] A smaller backup file
- [ ] The ability to restore into a newer major version
- [x] Recovery to a moment just before 15:00, keeping the 14 hours of writes since the dump
- [ ] Recovery without needing any base backup
> PITR replays archived WAL on top of a physical base backup up to a chosen target, so data written after the last backup survives. It still needs a base backup, and portability to newer major versions is a strength of logical dumps, not physical ones.
```

## Quick revision {#quick-revision}

- **Wire protocol v3**: TCP → optional `SSLRequest`/TLS → `StartupMessage` → postmaster forks a backend → SCRAM auth → `ReadyForQuery`. Extended query: `Parse` (SQL with `$n`) / `Bind` (values) / `Execute` / `Sync`. `ReadyForQuery` status `I`/`T`/`E`. Cancel uses a new connection with `BackendKeyData`.
- **max_connections** default 100, restart to change; one process per connection; active connections beyond cores add contention; `work_mem` per sort/hash. Budget: Σ(instances × pool size) + headroom < `max_connections`.
- **HikariCP** (Boot default): `maximumPoolSize` 10, `minimumIdle` = max, `connectionTimeout` 30 s, `idleTimeout` 10 min, `maxLifetime` 30 min, leak detection off by default. Size ≈ (DB cores × 2) + spindles, total. `@Transactional` holds the connection until commit.
- **PgBouncer**: proxy multiplexing many clients onto few backends. Session mode = full semantics, little sharing. Transaction mode = big sharing; breaks session `SET`, `LISTEN`, session advisory locks, temp tables, `WITH HOLD` cursors, SQL `PREPARE`. Protocol prepared statements need 1.21+ with `max_prepared_statements`, else pgjdbc `prepareThreshold=0`.
- **Injection**: never concatenate input; bind every value; allow-list identifiers; least privilege to contain damage; escaping and validation are not enough.
- **Prepared statements**: parse once, execute many; custom plans for first 5 runs, then generic if not costlier; `plan_cache_mode`. pgjdbc goes server-prepared at `prepareThreshold` (5).
- **Encryption**: in transit = TLS; at rest = volume/managed storage encryption (no community TDE); column-level = app-side or pgcrypto. Passwords are hashed (bcrypt/Argon2), not encrypted.
- **pgcrypto**: `crypt` + `gen_salt('bf')`, `digest`, `hmac`, `pgp_sym_encrypt/decrypt`; keys pass through SQL, so bind them and avoid logging. `gen_random_uuid()` is core since 13.
- **Managed Postgres**: provider handles patching, backups, PITR, HA; no superuser, extension allow-list, parameter groups, failover drops connections.
- **Roles**: `LOGIN` roles = users, `NOLOGIN` = groups; owner role, runtime role, read-only role; `ALTER DEFAULT PRIVILEGES` for future tables; PG15 removed `CREATE` on `public` from `PUBLIC`.
- **RLS**: `ENABLE ROW LEVEL SECURITY` + `CREATE POLICY ... USING / WITH CHECK`; no policy = deny; owner/superuser/`BYPASSRLS` exempt unless `FORCE`; tenant via `set_config(..., true)`.
- **TLS**: `hostssl` in `pg_hba.conf`; `sslmode` default `prefer` (can fall back to plaintext); only `verify-full` checks CA and host name; `pg_stat_ssl` to confirm.
- **Backups**: logical (`pg_dump`, portable, slow restore, no PITR) vs physical (`pg_basebackup`, whole cluster, same major version, PITR with WAL). RPO = data loss tolerated; RTO = downtime tolerated. Replicas are not backups. `pg_dumpall --globals-only` for roles.
- **PITR**: `archive_mode = on` + `archive_command`; restore base backup, `restore_command`, `recovery_target_time`, `recovery.signal` (PG12+); `recovery_target_action` default `pause`; new timeline after promotion.
- **Migrations**: versioned, immutable, checksummed (Flyway `flyway_schema_history`); transactional DDL; `CREATE INDEX CONCURRENTLY` outside a transaction; `NOT VALID` + `VALIDATE`; `lock_timeout`; expand and contract; run as owner role.

## Key takeaways {#key-takeaways}

- A PostgreSQL connection is a forked, authenticated server process, so connections are scarce; pools exist to reuse a small number of them and cap concurrency at what the database can actually execute.
- Pool demand is driven by transaction duration. Keep transactions short, never do remote I/O inside them, and size pools by database capacity and the total across all instances, not by thread count.
- HikariCP bounds each application instance; PgBouncer bounds the server. Transaction pooling multiplies capacity but forbids relying on session state.
- Bind parameters, which travel separately from SQL text in the wire protocol, eliminate SQL injection for values; identifiers need allow-lists, and least-privilege roles contain whatever slips through.
- Defend data in layers: verified TLS (`verify-full`) in transit, encryption at rest, column encryption where needed, narrow roles, and row-level security for tenant isolation with transaction-local settings.
- Backups are only real when restores are tested; physical backups plus WAL archiving give point-in-time recovery, logical dumps give portability.
- Schema changes are versioned, immutable scripts applied in order, written to avoid long locks and to stay compatible with the application version still running.
