---
summary: Before you can use Redis from Java you need a running server, a sensible configuration and a client that manages connections well. You will install Redis locally, learn the redis.conf settings that matter in production, understand logical databases and how Redis handles client connections, and connect from Java with Lettuce or Jedis, including when and how to pool connections.
difficulty: beginner
minutes: 45
objectives:
  - Install and run Redis locally with Docker or a package manager and verify it with redis-cli
  - Explain the redis.conf settings for networking, security, memory and persistence and choose values for a cache versus a durable store
  - Explain what logical databases are, why Redis Cluster does not support them, and what to use instead
  - Describe how Redis handles client connections, buffers and timeouts, and inspect them with CLIENT LIST
  - Connect from Java with Lettuce and Jedis and decide when a connection pool is needed and how to size it
---

## Introduction

[[c10-redis-foundations]] explained what Redis is and why it is fast. This lesson is about the practical layer between that idea and your application: getting a server running, configuring it so that it is safe and behaves the way your use case needs, and connecting to it from Java efficiently.

These details cause a surprising share of real incidents. A Redis left listening on a public interface without a password gets taken over by bots within hours. A cache without `maxmemory` grows until the host kills it. An application that opens a new connection per request, or that shares a non-thread-safe client between threads, produces timeouts and corrupted replies under load. A pool sized too small makes requests queue for a connection; one sized too large exhausts the server's connection limit when the fleet scales out. None of this is hard once you know what each setting does, which is the point of this lesson.

## Before you start

- [[c10-redis-foundations]] — in-memory storage, the single-threaded event loop and RESP. Connection behaviour builds directly on the event loop.
- [[c4-tcp]] — a connection is a TCP socket; opening one costs a handshake.
- [[c4-connection-pooling]] or [[c7-connection-pooling]] — the general idea of reusing connections. This lesson explains how it differs for Redis.
- Basic Docker usage helps for the install step, but a package-manager install works too.

## The intuition

Think of Redis as a shop with one very fast cashier. Installing it is building the shop; `redis.conf` is the rule book on the door (who may enter, how big the storeroom is, what to do when it is full, whether receipts are kept). **Logical databases** are numbered shelves inside the same shop, sharing the same cashier and storeroom. **Connections** are customers standing at the counter: each one takes some space in the shop even when not buying anything. A Java **client library** is the person you send to the shop on your behalf, and a **connection pool** is a small team of those people that you reuse rather than hiring a new one for every errand.

Where the analogy is misleading: one Redis connection can carry many requests back to back without waiting (pipelining), so with a non-blocking client a single "customer" can serve a whole application. That is why Redis pooling advice differs from database pooling advice.

## Install & local setup {#c10-install-setup}

Installing Redis means getting a `redis-server` process running and a `redis-cli` client to talk to it. For development you want something quick to start and easy to throw away; for production you almost always use a managed service or a hardened deployment, covered in [[c10-operations]].

### Option 1: Docker (recommended for development)

Docker gives you a specific version with one command and leaves nothing behind on your machine:

```bash
# Run Redis 7.4 in the background, reachable only from this machine
docker run --name redis-dev -d -p 127.0.0.1:6379:6379 redis:7.4

# Open redis-cli inside the container
docker exec -it redis-dev redis-cli
```

The `-p 127.0.0.1:6379:6379` mapping publishes the port on the loopback interface only. Writing `-p 6379:6379` instead publishes it on every network interface of your machine, which on a laptop at a café or a cloud VM can expose an unauthenticated Redis to the network. Pin a version tag (`redis:7.4`, or `valkey/valkey:8` for Valkey) rather than `latest`, so the server does not change under you.

To use your own configuration file, mount it and pass its path:

```bash
docker run --name redis-dev -d -p 127.0.0.1:6379:6379 \
  -v "$PWD/redis.conf:/usr/local/etc/redis/redis.conf" \
  redis:7.4 redis-server /usr/local/etc/redis/redis.conf
```

### Option 2: package manager

```bash
# macOS (Homebrew)
brew install redis
brew services start redis      # or run: redis-server

# Debian / Ubuntu
sudo apt-get install redis-server
sudo systemctl status redis-server
```

Distribution packages may lag behind the latest release; check with `redis-server --version`. Packages also install a configuration file (on Debian-based systems `/etc/redis/redis.conf`, on Homebrew under the Homebrew prefix's `etc/redis.conf`).

### Verifying the server

Whichever way you install it, confirm the server answers. The session below shows what `redis-cli` prints against a fresh Redis 7 server (not run as part of this lesson; your version line will differ):

```text
$ redis-cli ping
PONG
$ redis-cli
127.0.0.1:6379> SET greeting "hello"
OK
127.0.0.1:6379> GET greeting
"hello"
127.0.0.1:6379> INFO server
# Server
redis_version:7.4.1
...
tcp_port:6379
```

`redis-cli` accepts `-h host`, `-p port`, `-a password` (avoid on shared machines, as it appears in the process list; `--askpass` prompts instead), `-n db` to select a logical database, and `--tls` for encrypted connections. Without arguments it connects to `127.0.0.1:6379`.

### A note on Windows

Redis does not officially support Windows natively. Use Docker Desktop or the Windows Subsystem for Linux (WSL) and install the Linux package there.

> [!TIP] Testing against real Redis
> For integration tests in Java, Testcontainers starts a throwaway Redis container per test run (`new GenericContainer<>("redis:7.4").withExposedPorts(6379)`), so tests run against the same server you deploy rather than a mock.

## redis.conf essentials {#c10-configuration}

**`redis.conf` is the configuration file Redis reads at startup**; each line is a directive name followed by its value. The default file shipped with Redis is long and heavily commented, but a handful of directives decide whether your instance is safe, how much memory it uses, what happens when that memory fills up and whether data survives a restart. The defaults below are those of Redis 7.x.

### Networking

```text
bind 127.0.0.1 -::1
protected-mode yes
port 6379
timeout 0
tcp-keepalive 300
maxclients 10000
```

`bind` lists the interfaces Redis listens on. The default accepts connections only from the same machine. To accept connections from application servers you bind to a private interface (for example `bind 10.0.1.5`), never to a public one. `protected-mode yes` is a safety net: if Redis is bound to all interfaces with no password configured, it refuses connections from anything but loopback.

`timeout` closes client connections that have been idle for that many seconds; `0` (the default) never closes them. `tcp-keepalive 300` sends TCP keepalive probes every 300 seconds so dead peers (a crashed application host, a dropped NAT entry) are detected and their connections freed. `maxclients` caps simultaneous connections; new ones beyond it get `ERR max number of clients reached`. The operating system's open-file limit must be higher than this for it to take effect.

### Security

```text
requirepass a-long-random-secret
# Redis 6+ ACLs: named users with limited commands and keys
# user app on >app-secret ~app:* +@read +@write -@dangerous
```

`requirepass` sets the password of the `default` user; clients must send `AUTH <password>` before other commands. Since Redis 6, **access control lists (ACLs)** let you create named users restricted to certain commands and key patterns, which is the better choice for production — for example, denying `FLUSHALL`, `KEYS` and `CONFIG` to the application user. Redis 6 also added native TLS (`tls-port`, `tls-cert-file`, `tls-key-file`). Security is covered fully in [[c10-redis-security]].

### Memory

```text
maxmemory 2gb
maxmemory-policy allkeys-lru
```

`maxmemory` caps the memory used for data. With the default `0`, there is no limit on 64-bit systems, so Redis grows until the OS runs out of memory. `maxmemory-policy` says what happens at the limit:

| Policy | Behaviour at the limit | Typical use |
|---|---|---|
| `noeviction` (default) | Reject writes with an `OOM` error; reads still work | Data you must not silently lose |
| `allkeys-lru` | Evict approximately least-recently-used keys | General cache |
| `allkeys-lfu` | Evict approximately least-frequently-used keys | Cache with stable hot set |
| `volatile-lru` / `volatile-lfu` / `volatile-ttl` | Evict only keys that have a TTL | Mixed cache and persistent data |
| `allkeys-random` / `volatile-random` | Evict random keys | Rarely the best choice |

Leave headroom: set `maxmemory` noticeably below the machine's RAM, because Redis also needs memory for client buffers, replication buffers, fragmentation and copy-on-write pages during snapshots. See [[c10-memory-eviction]].

### Persistence

```text
save 3600 1 300 100 60 10000
dbfilename dump.rdb
dir /var/lib/redis
appendonly no
appendfsync everysec
```

`save` controls **RDB snapshots**. The Redis 7 default shown means: snapshot if at least 1 key changed in 3600 seconds, or 100 in 300 seconds, or 10,000 in 60 seconds. `save ""` disables snapshots. `appendonly yes` turns on the **append-only file (AOF)**, which logs every write; `appendfsync everysec` (the default) fsyncs it once per second, so a crash loses at most about a second of writes, while `always` fsyncs every write at a large throughput cost. `dir` is where both files go. A pure cache often disables both; a store holding data you care about enables AOF. Details are in [[c10-persistence]].

### Changing configuration at runtime

Most directives can be read and changed on a running server without a restart:

```text
127.0.0.1:6379> CONFIG GET maxmemory-policy
1) "maxmemory-policy"
2) "noeviction"
127.0.0.1:6379> CONFIG SET maxmemory-policy allkeys-lru
OK
127.0.0.1:6379> CONFIG REWRITE
OK
```

`CONFIG SET` changes only the running process; after a restart the file's value returns. `CONFIG REWRITE` writes the current values back into the `redis.conf` the server was started with. Managed services usually disable `CONFIG` and expose settings through their own console, and in production you should restrict it with ACLs, since anyone who can run `CONFIG SET dir` can make Redis write files to arbitrary paths.

### A cache versus a durable store

| Directive | Cache instance | Durable instance |
|---|---|---|
| `maxmemory` | Set, with headroom | Set, with alerting before it is reached |
| `maxmemory-policy` | `allkeys-lru` or `allkeys-lfu` | `noeviction` |
| `save` | `""` (off) or infrequent | On, or rely on AOF |
| `appendonly` | `no` | `yes`, `appendfsync everysec` |

## Logical databases (db 0…N) {#c10-logical-databases}

A **logical database** is a separate, numbered keyspace inside one Redis server. By default there are 16 (`databases 16` in `redis.conf`), numbered 0 to 15, and every new connection starts in database 0. The same key name can exist independently in two databases:

```text
127.0.0.1:6379> SET color red
OK
127.0.0.1:6379> SELECT 1
OK
127.0.0.1:6379[1]> GET color
(nil)
127.0.0.1:6379[1]> SET color blue
OK
127.0.0.1:6379[1]> SELECT 0
OK
127.0.0.1:6379> GET color
"red"
```

The `[1]` in the prompt is `redis-cli` showing which database the connection has selected. `SELECT` is **per connection**: it changes the database for that connection only, which matters with pooled clients, because a connection returned to the pool still has whatever database it last selected. Client libraries let you set the database in the connection URL (`redis://localhost:6379/2`) so every connection selects it on connect.

Related commands work on one database at a time: `DBSIZE` counts its keys, `FLUSHDB` deletes all keys in it (while `FLUSHALL` deletes all keys in every database), `MOVE key db` moves a key to another database, and `SWAPDB a b` atomically swaps two databases, which can be used to load a fresh dataset into one database and switch to it in one step.

### Why logical databases are mostly a development convenience

Logical databases are *namespaces*, not isolation. All databases share the same process, the same single thread, the same memory limit and eviction policy, the same persistence files and the same password (ACLs can restrict which commands a user may run, but traditional `requirepass` cannot restrict a user to one database). A slow command in database 3 blocks clients of database 0. A `FLUSHALL` meant for one database wipes them all.

They also do not scale: **Redis Cluster supports only database 0**, so an application that relies on `SELECT` cannot move to a cluster without changes. Most managed offerings in cluster mode inherit that limit.

For these reasons the common recommendations are:

- In development and tests, separate databases are a cheap way to isolate test data from local data (for example, tests use database 15 and call `FLUSHDB` between runs).
- In production, separate applications or concerns with **key prefixes** (`orders:`, `sessions:`; see [[c10-key-naming]]) when they can share a server, and with **separate Redis instances** when they need different memory, eviction or persistence settings, or isolation from each other's load.

> [!MISTAKE] Running FLUSHALL to clear "my" database
> `FLUSHALL` deletes every key in every logical database on the server. Use `FLUSHDB` to clear only the selected database, and in production deny both to application users with ACLs.

## Client connection model {#c10-client-connection}

The **client connection model** is how Redis accepts, tracks and serves client connections. Every client talks to Redis over a long-lived TCP connection (or a Unix domain socket on the same host). Unlike HTTP, where each request is a self-contained exchange, a Redis connection carries **state**: the selected database, the authenticated user, the protocol version (RESP2 or RESP3), and modes such as an open `MULTI` transaction or pub/sub subscription.

### What the server keeps per connection

When a connection is accepted, the main thread registers its socket with the event loop and allocates a client structure containing:

- a **query buffer**, where incoming bytes wait until a complete command has arrived;
- an **output buffer**, where replies wait until the socket can accept them;
- the connection's state: database, user, name, flags, the time of the last command.

Each idle connection costs a little memory (on the order of tens of kilobytes including buffers, depending on version and usage) and one file descriptor. Ten thousand idle connections are workable; hundreds of thousands are not. Buffers grow when a client sends a huge request or reads a huge reply slowly. `client-output-buffer-limit` protects the server: a pub/sub subscriber or replica that cannot keep up is disconnected once its output buffer passes the limit, instead of letting the server run out of memory.

### Commands are processed in order per connection

On one connection, commands execute in the order they were sent and replies come back in the same order. That ordering is what lets a client pipeline: send many commands, then read many replies. It also means a connection can be **monopolised**:

- A **blocking command** such as `BLPOP queue 30` holds the connection until an element arrives or 30 seconds pass. Other commands sent on that connection wait behind it.
- A connection in **pub/sub mode** (after `SUBSCRIBE`) can only run subscription-related commands under RESP2; it is dedicated to receiving messages.
- A connection inside **`MULTI`** queues commands until `EXEC`; if other threads shared it, their commands would join someone else's transaction.

These three cases are exactly when a client library needs a dedicated connection rather than a shared one, which drives the pooling decision below.

### Inspecting connections

```text
127.0.0.1:6379> CLIENT SETNAME checkout-service
OK
127.0.0.1:6379> CLIENT LIST
id=7 addr=127.0.0.1:52144 laddr=127.0.0.1:6379 fd=8 name=checkout-service
age=12 idle=0 flags=N db=0 sub=0 psub=0 multi=-1 qbuf=26 ... cmd=client|list user=default ...
```

The output (abbreviated here; real lines contain more fields) shows each connection's address, name, age in seconds, idle time, selected database, subscription counts and the last command. Naming connections (`CLIENT SETNAME`, or the client name option in your library) makes this list far more useful during incidents. `CLIENT KILL ID 7` closes a specific connection; `INFO clients` gives totals such as `connected_clients` and `blocked_clients`.

### Timeouts on both sides

Server-side `timeout` closes idle connections; client-side timeouts decide how long your application waits. Two client timeouts matter: the **connect timeout** (how long to wait for the TCP handshake) and the **command timeout** (how long to wait for a reply). Defaults are generous — Lettuce's default command timeout is 60 seconds, Jedis's socket timeout 2 seconds — and for a cache on the request path you usually want something much shorter, so that a struggling Redis degrades your service rather than freezing it.

## Java / Lettuce / Jedis clients {#c10-java-client}

A **Redis client library** turns method calls into RESP commands, manages the TCP connection and converts replies back into Java types. The two main Java clients are **Lettuce** and **Jedis**; a third, **Redisson**, builds higher-level distributed objects (locks, maps, queues) on top. Spring Data Redis can use either Lettuce or Jedis underneath; **Spring Boot uses Lettuce by default** (since Spring Boot 2.0).

The snippets below need the library on the classpath and a Redis server running on `localhost:6379`, so they are shown with the output a fresh server would produce rather than run here.

### Lettuce

Lettuce is built on Netty and is **non-blocking**. A single `StatefulRedisConnection` is **thread-safe**: many threads can issue commands on it at once, and Lettuce pipelines them over the one socket, matching replies to callers in order. It offers three APIs on the same connection: synchronous, asynchronous (`CompletableFuture`-like `RedisFuture`) and reactive (Project Reactor).

```java title="LettuceExample.java"
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;

public class LettuceExample {
    public static void main(String[] args) {
        // One RedisClient per application: it owns Netty threads and is expensive.
        RedisClient client = RedisClient.create("redis://localhost:6379/0");
        try (StatefulRedisConnection<String, String> conn = client.connect()) {
            RedisCommands<String, String> redis = conn.sync();
            redis.set("user:42:name", "Ada");
            System.out.println(redis.get("user:42:name"));
            System.out.println(redis.incr("page:views"));
        } finally {
            client.shutdown();
        }
    }
}
```

```output
Ada
1
```

(On a fresh server; `page:views` increases on each run.) The important design points: create one `RedisClient` and one connection for the application's lifetime and share them; do not create a client per request. Lettuce reconnects automatically after a dropped connection. RESP3 is negotiated automatically with Redis 6+ in Lettuce 6.

### Jedis

Jedis is a smaller, **blocking** client: each call writes the command and waits for the reply on the calling thread. A single `Jedis` object wraps one socket and is **not thread-safe** — two threads using it at once interleave their bytes and read each other's replies. So with Jedis you always use a pool. Modern Jedis (4.x and 5.x) provides `JedisPooled`, which hides the pool behind a simple API:

```java title="JedisExample.java"
import redis.clients.jedis.JedisPooled;

public class JedisExample {
    public static void main(String[] args) {
        // JedisPooled borrows a connection per call and returns it automatically.
        try (JedisPooled jedis = new JedisPooled("localhost", 6379)) {
            jedis.set("user:42:name", "Ada");
            System.out.println(jedis.get("user:42:name"));
            System.out.println(jedis.incr("page:views"));
        }
    }
}
```

```output
Ada
1
```

The older explicit style borrows from a `JedisPool` and must return the connection, which `try`-with-resources does by calling `close()`:

```java title="JedisPoolFragment.java"
// Fragment: assumes 'pool' is a shared JedisPool created at startup.
try (Jedis jedis = pool.getResource()) {
    jedis.set("k", "v");   // close() returns the connection to the pool
}
```

### Which to choose

| | Lettuce | Jedis |
|---|---|---|
| I/O model | Non-blocking (Netty) | Blocking sockets |
| Thread-safe single connection | Yes | No — use a pool |
| APIs | Sync, async, reactive | Sync (plus pipelines and transactions) |
| Spring Boot default | Yes | Opt-in (exclude Lettuce, add Jedis) |
| Feel | More features, more moving parts | Small and direct |

Both support Cluster, Sentinel, TLS, pipelining and transactions. Choose Lettuce when you use Spring Boot defaults or reactive code; Jedis when you want a simple blocking client and are happy to manage a pool. With Spring, you usually work through `StringRedisTemplate`/`RedisTemplate` and configure the connection in `application.yml`:

```yaml title="application.yml"
spring:
  data:
    redis:
      host: localhost
      port: 6379
      database: 0
      timeout: 200ms        # command timeout
      connect-timeout: 1s
      client-name: checkout-service
```

(Spring Boot 3 uses the `spring.data.redis.*` prefix; Spring Boot 2 used `spring.redis.*`.)

## Connection pooling {#c10-connection-pooling-redis}

A **connection pool** keeps a set of open connections and lends them to callers, who return them when finished, instead of opening a new TCP connection for every operation. Opening a connection costs a TCP handshake, possibly a TLS handshake, an `AUTH` and a `SELECT` — milliseconds, compared with a `GET` that costs microseconds on the server. Opening per request would make connection setup the dominant cost and churn the server's file descriptors.

### What a pool does

The program below models the core behaviour of a pool with a fixed maximum: borrow, wait for a limited time when all connections are in use, fail when the wait expires, and give connections back.

```java title="PoolDemo.java"
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

public class PoolDemo {
    record Conn(int id) {}

    static class Pool {
        private final BlockingQueue<Conn> idle;

        Pool(int maxTotal) {
            idle = new ArrayBlockingQueue<>(maxTotal);
            for (int i = 1; i <= maxTotal; i++) idle.add(new Conn(i));
        }

        // Like JedisPool.getResource(): wait up to maxWait, then fail loudly.
        Conn borrow(long maxWaitMs) throws InterruptedException {
            Conn c = idle.poll(maxWaitMs, TimeUnit.MILLISECONDS);
            if (c == null) throw new IllegalStateException("pool exhausted");
            return c;
        }

        void giveBack(Conn c) { idle.add(c); }
    }

    public static void main(String[] args) throws InterruptedException {
        Pool pool = new Pool(2);
        Conn a = pool.borrow(100);
        Conn b = pool.borrow(100);
        System.out.println("borrowed " + a.id() + " and " + b.id());
        try {
            pool.borrow(100); // a third caller while both are in use
        } catch (IllegalStateException e) {
            System.out.println("third borrow: " + e.getMessage());
        }
        pool.giveBack(a);    // forgetting this line is a connection leak
        Conn c = pool.borrow(100);
        System.out.println("after return, borrowed " + c.id());
    }
}
```

```output
borrowed 1 and 2
third borrow: pool exhausted
after return, borrowed 1
```

Two production lessons are visible. A caller that never returns its connection (a **leak**) permanently shrinks the pool until every borrow fails, which is why Jedis code always uses `try`-with-resources. And a pool needs a **maximum wait**: the Apache Commons Pool default `maxWait` of `-1` blocks forever, turning a slow Redis or a leak into hung request threads. Real pools add more: creating connections lazily, validating them (`testOnBorrow`, `testWhileIdle`), evicting idle ones, and keeping a minimum of warm connections.

### Jedis: always pooled

Because a `Jedis` connection is single-threaded, the pool size bounds how many threads can talk to Redis at once. Jedis pools use Apache Commons Pool 2, whose defaults are `maxTotal = 8`, `maxIdle = 8` and `minIdle = 0`. Eight is too small for a web server with 200 request threads that each touch Redis; threads would queue for connections even though Redis itself is idle. A reasonable starting point is the number of threads that use Redis concurrently at peak, then adjusted by measuring pool wait time.

### Lettuce: usually not pooled

Lettuce's shared connection already serves many threads concurrently by pipelining their commands over one socket. Adding a pool for ordinary commands mostly adds overhead. You need a dedicated or pooled Lettuce connection only for the connection-monopolising cases from the previous section: **blocking commands** (`BLPOP`, `XREAD BLOCK`), **transactions** (`MULTI`/`EXEC` with `WATCH`), and very large replies that would delay everyone sharing the connection. Spring Data Redis handles transactions and blocking operations by using dedicated connections, and Spring Boot 3 turns on Lettuce pooling automatically when `commons-pool2` is on the classpath, configurable with:

```yaml title="application.yml"
spring:
  data:
    redis:
      lettuce:
        pool:
          enabled: true
          max-active: 16    # maximum connections
          max-idle: 16
          min-idle: 2
          max-wait: 100ms   # fail fast instead of blocking forever
```

### Sizing across the fleet

Pool size multiplies. Fifty application instances with `max-active: 200` could open 10,000 connections — exactly the default `maxclients`, before counting other services, replicas and monitoring. Size the pool per instance from measured concurrency, multiply by the maximum number of instances autoscaling can create, and check the total against the server's limit (managed services often have lower limits on small node types).

```mermaid title="Shared Lettuce connection versus a Jedis pool"
flowchart LR
  subgraph L["Lettuce"]
    T1["Thread 1"] --> C1["One shared connection"]
    T2["Thread 2"] --> C1
    T3["Thread 3"] --> C1
  end
  subgraph J["Jedis"]
    U1["Thread 1"] --> P["Pool: borrow / return"]
    U2["Thread 2"] --> P
    U3["Thread 3"] --> P
    P --> D1["Conn 1"]
    P --> D2["Conn 2"]
  end
  C1 --> R[("Redis")]
  D1 --> R
  D2 --> R
```

## In real systems

A typical production setup is a managed Redis or Valkey (Amazon ElastiCache, Azure Cache for Redis, Google Memorystore, Redis Cloud) inside a private network, with TLS and an ACL user per application, `maxmemory-policy` chosen per instance's role, and persistence enabled only where data matters. Spring Boot services connect through Lettuce with short command timeouts, a named client, and pooling only if they use blocking commands or transactions. Teams name connections per service so `CLIENT LIST` shows who is connected, alert on `connected_clients`, `rejected_connections` and `used_memory` from `INFO`, and use separate instances for caches and for durable data rather than separate logical databases.

## Common mistakes

- **Exposing Redis to the network without authentication.** Bind to private interfaces, set a password or ACL users, use TLS across networks, and publish Docker ports on `127.0.0.1` in development.
- **No `maxmemory` on a cache**, or `noeviction` on a cache, so writes start failing with `OOM` when memory fills.
- **Sharing one `Jedis` instance across threads.** It is not thread-safe; replies get mixed up. Use `JedisPooled` or a `JedisPool`.
- **Creating a new client or connection per request.** Handshakes dominate and connections churn. Create clients once and share them.
- **Pool `maxWait` of forever.** A leak or slow server hangs request threads. Set a finite wait.
- **Using `SELECT` on pooled connections**, then returning the connection with a different database selected. Set the database in the connection URL instead, or better, use one database per instance.
- **Relying on logical databases for isolation** between applications. They share memory, CPU and `FLUSHALL`; use separate instances.

## Interview perspective

**"How would you configure Redis used purely as a cache?"** Set `maxmemory` below physical RAM with headroom, choose `allkeys-lru` or `allkeys-lfu`, disable or relax persistence, give keys TTLs, and secure the network.

**"Lettuce or Jedis — and do you need a pool?"** Lettuce connections are thread-safe and multiplexed, so one shared connection usually suffices; pool only for blocking commands and transactions. Jedis connections are not thread-safe, so a pool is mandatory, sized to peak concurrent Redis users.

**"Why not use databases 0–15 to separate microservices?"** They share one thread, memory limit, eviction policy, persistence and `FLUSHALL`, and Redis Cluster supports only database 0. Use key prefixes or separate instances.

**"Your app sees Redis timeouts but Redis CPU is low. What might be wrong?"** Pool exhaustion (threads waiting for a connection), a leaked connection, a blocking command on a shared connection, a slow command on the server (check `SLOWLOG`), or network problems. Check pool metrics, `CLIENT LIST` and `INFO clients`.

```quiz
Q: A Spring Boot service with 200 request threads uses one shared Lettuce connection for `GET` and `SET`. What is true?
- [ ] It will fail, because Lettuce connections are not thread-safe
- [x] It works: Lettuce multiplexes commands from many threads over one connection, so a pool is optional for these commands
- [ ] It needs exactly 200 connections, one per thread
- [ ] Redis rejects commands from the same connection arriving out of order
> A Lettuce `StatefulRedisConnection` is thread-safe and pipelines commands from all callers over one socket, matching replies in order. Pooling is needed for blocking commands and transactions, not for ordinary reads and writes. The "not thread-safe" description belongs to a single `Jedis` object.
```

```quiz
Q: A cache instance has `maxmemory 4gb` and the default eviction policy. What happens when it reaches 4 GB?
- [ ] The least-recently-used keys are evicted
- [ ] Redis keeps accepting writes and swaps to disk
- [x] Writes that need more memory fail with an OOM error, while reads keep working
- [ ] Redis restarts and reloads from the last snapshot
> The default `maxmemory-policy` is `noeviction`, which rejects memory-growing writes instead of deleting data. A cache should set `allkeys-lru` or `allkeys-lfu` so old entries make room for new ones.
```

```quiz
Q: Why do many teams avoid logical databases in production?
- [ ] `SELECT` is slow because it copies the dataset
- [x] Databases share the same thread, memory and persistence, `FLUSHALL` clears all of them, and Redis Cluster supports only database 0
- [ ] Each database requires its own password
- [ ] Keys in database 1 are not persisted
> Logical databases are only separate keyspaces in the same server; they offer no resource isolation and cannot be used in cluster mode. `SELECT` itself is cheap, and all databases are persisted together in the same files.
```

## Practice

1. Start Redis 7.4 in Docker bound to `127.0.0.1`, then use `CONFIG GET` to confirm the values of `maxmemory`, `maxmemory-policy`, `appendonly` and `databases`.
2. Write a `redis.conf` for a session store that must survive restarts and must never evict sessions silently. Justify each line.
3. In `redis-cli`, run `CLIENT SETNAME`, open a second `redis-cli` session running `BLPOP jobs 0`, and inspect both with `CLIENT LIST`. Which fields show the blocked client?
4. Extend `PoolDemo` with a `try`/`finally` wrapper that guarantees the connection is returned, then show the leak by removing the `finally`.
5. Compute the maximum total connections for 30 instances (autoscaling to 80) each with a pool of 24, and compare with `maxclients`.

## Quick revision {#quick-revision}

- Dev install: `docker run -d -p 127.0.0.1:6379:6379 redis:7.4`, or `brew install redis` / `apt-get install redis-server`. Verify with `redis-cli ping` → `PONG`. Pin versions.
- Networking: `bind` private interfaces only, `protected-mode yes`, `port 6379`, `timeout 0` (never close idle), `tcp-keepalive 300`, `maxclients 10000`.
- Security: `requirepass` (default user), Redis 6+ ACL users and TLS; restrict `CONFIG`, `FLUSHALL`, `KEYS`.
- Memory: `maxmemory` (0 = unlimited) plus `maxmemory-policy` (default `noeviction`; caches use `allkeys-lru`/`allkeys-lfu`). Leave headroom.
- Persistence: `save 3600 1 300 100 60 10000` (Redis 7 default RDB), `appendonly no` by default, `appendfsync everysec`.
- `CONFIG GET/SET` at runtime; `CONFIG REWRITE` persists to the file.
- Logical DBs: 16 by default, `SELECT` per connection, `FLUSHDB` vs `FLUSHALL`, `SWAPDB`, `MOVE`. No isolation; Cluster supports only db 0. Prefer prefixes or separate instances.
- Connections are stateful (db, user, RESP version, MULTI, pub/sub); per-connection query/output buffers; `client-output-buffer-limit`; inspect with `CLIENT LIST`, `CLIENT SETNAME`, `INFO clients`.
- Lettuce: Netty, non-blocking, thread-safe shared connection, sync/async/reactive, Spring Boot default. Jedis: blocking, `Jedis` not thread-safe, use `JedisPooled`/`JedisPool`.
- Pool Lettuce only for blocking commands, transactions, huge replies. Jedis pool defaults `maxTotal=8`, size to peak concurrency; always set a finite `maxWait`.
- Total connections = pool size × max instances; keep under `maxclients`. Set short client timeouts.

## Key takeaways {#key-takeaways}

- A safe Redis listens only on private interfaces, requires authentication, and has an explicit memory limit with an eviction policy matched to its data.
- Persistence and eviction settings express what the instance is for: a cache evicts and may skip persistence; a durable store refuses to evict and logs writes.
- Logical databases are namespaces in one server, not isolation, and they disappear in cluster mode.
- Redis connections carry state and process commands in order, so blocking commands, transactions and pub/sub need dedicated connections.
- Lettuce shares one thread-safe connection; Jedis needs a pool. Either way, create clients once, set finite timeouts, and size pools across the whole fleet.
