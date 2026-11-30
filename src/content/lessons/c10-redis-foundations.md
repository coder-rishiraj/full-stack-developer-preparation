---
summary: Redis is an in-memory data structure server that answers most requests in well under a millisecond. You will learn what it is, why keeping data in RAM and running commands on a single thread makes it fast and predictable, how clients talk to it over the RESP protocol, and which production problems it is (and is not) the right tool for.
difficulty: beginner
minutes: 50
objectives:
  - Explain what Redis is and how it differs from a relational database and from an in-process cache
  - Explain why in-memory storage and a single-threaded event loop make Redis fast, and what each choice costs
  - Predict which operations are atomic in Redis and why one slow command delays every client
  - Encode and decode a command and its reply in the RESP protocol
  - Choose Redis for caching, sessions, rate limiting, queues and leaderboards, and recognise when it is the wrong store
---

## Introduction

Picture a typical web application. Every page view reads the logged-in user's profile, their permissions, a few product rows and perhaps a counter or two. Each of those reads goes to a relational database such as PostgreSQL, which keeps its data on disk, parses SQL, plans a query, takes locks and returns rows. A single query often takes one to several milliseconds. That is fine for one request, but at ten thousand requests per second the database spends most of its time answering the same handful of questions again and again, and every extra millisecond shows up in the user's wait.

What the application wants for those hot reads is something much simpler: "give me the value stored under this name", answered in microseconds, shared by every server in the fleet. That is the gap **Redis** fills. Redis (short for *REmote DIctionary Server*) is a server that keeps data **in memory**, organised as named **keys** that each hold a **data structure** — a string, a list, a hash, a set, a sorted set, a stream and a few others. Clients connect over the network, send short commands such as `GET user:42` or `INCR page:views`, and usually get an answer in well under a millisecond.

Redis shows up in almost every backend you will work on: as a cache in front of a database, as the shared store for HTTP sessions, as the counter behind a rate limiter, as a lightweight job queue, as a real-time leaderboard, and as a message bus between services. Spring Boot ships a Redis integration, every cloud provider sells a managed version, and system-design interviews assume you know when to reach for it.

This lesson builds the foundation for the rest of the Redis module. It explains what Redis is, why it is fast (memory plus a single-threaded event loop), how bytes travel between your application and the server (the RESP protocol), and what the common use cases look like in real systems. Installing and configuring it comes next in [[c10-environment]], and the individual commands in [[c10-keys-commands]] and [[c10-data-structures]].

## Before you start

- **HashMap** — Redis behaves like a giant hash map shared over the network; knowing that a hash map gives O(1) average lookup by key is enough. See [[a1-hashmap]].
- **TCP basics** — a client opens a TCP connection to a host and port and exchanges bytes over it. See [[c4-tcp]].
- **Threads and race conditions** — what it means for two threads to interleave and lose an update. See [[c3-thread-pools]] for thread pools; the race itself is explained again below.
- **HTTP sessions** (helpful, not required) — what a session ID is and why servers store session data. See [[c9-sessions]].

## The intuition

Think of a busy restaurant kitchen with one very fast chef at the pass. Orders (commands) arrive from many waiters (clients) and go onto a rail. The chef takes one ticket, finishes it completely, then takes the next. Because every ingredient is already on the counter in front of the chef (data in RAM) rather than in a storeroom down the corridor (data on disk), each ticket takes seconds, not minutes. And because only one person ever touches the plates, two waiters can never both grab the last portion of soup — there is no need for the cooks to negotiate with each other.

That picture explains the three facts that matter most about Redis:

1. It is fast because the data is in memory and each command is small.
2. Each command runs **to completion** before the next one starts, so every single command is **atomic** without locks.
3. One slow ticket holds up everyone behind it. A command that has to scan millions of items blocks all other clients until it finishes.

The analogy stops working in one place: real Redis does use a few helper threads for background work and, optionally, for network I/O. The *commands themselves*, however, are executed one at a time by a single main thread, and that is the property you design around.

## What Redis is {#c10-what-is-redis}

**Redis is an in-memory, networked key–value store whose values are data structures.** Each part of that sentence matters, so take them one at a time.

*Key–value* means every piece of data is stored under a name, the **key**, and you read or write it by naming the key. There are no tables, no schemas, no joins and no SQL. A key is a binary-safe string (any bytes, up to 512 MB, though in practice keys are short text such as `user:42:profile`). The keyspace is flat: `user:42:profile` and `user:42:cart` are two unrelated keys that happen to share a prefix. Naming conventions are covered in [[c10-key-naming]].

*Values are data structures* is what separates Redis from a plain key–value cache such as Memcached. A value is not just an opaque blob; it has a type, and Redis provides commands that operate *inside* that type on the server:

| Type | What it holds | Example commands |
|---|---|---|
| String | Bytes: text, a number, serialised JSON, an image | `SET`, `GET`, `INCR`, `APPEND` |
| List | Ordered sequence, fast at both ends | `LPUSH`, `RPOP`, `LRANGE`, `BLPOP` |
| Hash | Field → value map inside one key | `HSET`, `HGET`, `HINCRBY` |
| Set | Unordered unique members | `SADD`, `SISMEMBER`, `SINTER` |
| Sorted set | Unique members ordered by a numeric score | `ZADD`, `ZRANGE`, `ZINCRBY` |
| Stream | Append-only log with consumer groups | `XADD`, `XREADGROUP` |

Because the operation runs on the server, you do not have to read a value, change it in your application and write it back. `INCR page:views` adds one in a single step; `ZINCRBY leaderboard 10 alice` updates a ranking without fetching the whole board. This saves round trips and, more importantly, avoids race conditions, as the event-loop section shows. Each type is taught in [[c10-data-structures]].

*Networked* means Redis is a separate server process — by default listening on TCP port 6379 — that many application instances share. That is the key difference from an in-process cache such as a Java `ConcurrentHashMap` or Caffeine: an in-process cache is faster still (no network hop), but each JVM has its own copy, so ten application servers have ten caches that can disagree, and the data disappears when the process restarts. Redis gives all instances one shared view. The trade-off is examined in [[c10-local-vs-remote-cache]].

*In-memory* means the working dataset lives in RAM. Redis can also save it to disk (snapshots and an append-only log, see [[c10-persistence]]), but disk is for recovery, not for serving reads. The next section explains why that matters.

A few facts help place Redis in context. It was created by Salvatore Sanfilippo in 2009 and is written in C. For most of its life it was BSD-licensed open source. In 2024, with version 7.4, Redis Ltd. moved it to source-available licences (RSALv2 and SSPLv1), and the Linux Foundation started **Valkey**, a fork of Redis 7.2 that remains BSD-licensed; several cloud providers now offer Valkey. Redis 8 (2025) added AGPLv3 as a further licensing option. For everything in this module the command set and behaviour of Redis 7.x and Valkey are the same, so "Redis" here means either.

What Redis is *not* is just as useful to know. It is not a replacement for your system of record: it has no relational queries, its durability is configurable but weaker than a database that fsyncs every commit by default, and its capacity is bounded by RAM. The usual architecture is **database as the source of truth, Redis as the fast layer in front of it or beside it**.

> [!NOTE] Redis as a database
> Redis can be configured to be durable (append-only file with `appendfsync always`) and some teams do use it as a primary store for data that fits in memory. That is a deliberate choice with costs in throughput and operational care, not the default. When in doubt, keep the authoritative copy elsewhere.

## In-memory storage {#c10-in-memory-storage}

**In-memory storage** means Redis keeps every key and value in the server's main memory (RAM) and serves all reads and writes from there. Disk is touched only in the background, to make a copy for recovery.

The reason this makes Redis fast is the enormous gap between memory and storage access times. The figures below are rough orders of magnitude for modern server hardware, not exact numbers, but the ratios are what matter:

| Operation | Rough latency |
|---|---|
| Read from main memory | ~100 nanoseconds |
| Random read from an NVMe SSD | ~10–100 microseconds |
| Random read from a spinning disk | ~5–10 milliseconds |
| Round trip within one data centre | ~0.1–0.5 milliseconds |

A disk-based database hides much of this with its own memory cache (PostgreSQL's shared buffers, for example), but it still has to be ready for any page to be on disk, write a log before acknowledging a commit, parse and plan SQL, and coordinate concurrent transactions. Redis does none of that on the request path. A `GET` is a hash-table lookup in RAM and a write of the reply to a socket. The result is that, inside one data centre, **the network round trip usually dominates** a Redis request; the server-side work is often a few microseconds.

### How data is laid out in memory

At the top level, each logical database is a hash table mapping keys to value objects (see [[a1-hashmap]] for how hash tables give O(1) average lookup). When the table grows, Redis does not rehash everything at once — that would stall the server for a large table. Instead it keeps the old and new tables side by side and moves a few buckets on each operation (**incremental rehashing**), spreading the cost over many commands.

Each value also has an **encoding**, an internal representation that Redis picks to save memory. Small collections use compact, contiguous encodings; larger ones switch to general-purpose structures:

| Type | Compact encoding (small) | Full encoding (large) |
|---|---|---|
| String | `int` (fits in a 64-bit integer) or `embstr` (up to 44 bytes) | `raw` |
| Hash, small list, small sorted set | `listpack` (Redis 7+; `ziplist` before) | `hashtable`, `quicklist`, `skiplist` |
| Set of integers | `intset` | `hashtable` |

The thresholds are configurable (for example `hash-max-listpack-entries`, default 128). You can see the encoding of a key with `OBJECT ENCODING key`. The practical lesson is that **many small hashes are much more memory-efficient than many separate string keys**, a technique used heavily when storing millions of small objects.

### The cost of living in RAM

Keeping everything in memory has three consequences you have to plan for.

**Capacity is bounded by RAM, which is expensive.** A dataset that is 2 TB on disk will not fit on one Redis server. You either store only the hot subset (caching), shard across many servers ([[c10-cluster]]), or choose a different store. Redis also needs headroom beyond the raw data: per-key overhead (tens of bytes per key), fragmentation ([[c10-memory-fragmentation]]) and, during snapshotting, extra memory for pages copied by the forked child process.

**When memory runs out, something has to give.** The `maxmemory` setting caps Redis's memory; the `maxmemory-policy` decides what happens at the cap. The default policy, `noeviction`, rejects writes with an `OOM` error. A cache usually wants `allkeys-lru` or `allkeys-lfu`, which evicts the least-recently or least-frequently used keys. This is covered in [[c10-memory-eviction]].

**A restart loses data unless persistence is on.** RAM is volatile. Redis offers RDB snapshots (a point-in-time dump written by a forked child) and the AOF (an append-only log of write commands, fsynced every second by default when enabled). With `appendfsync everysec`, a crash can lose up to about one second of writes. Details are in [[c10-persistence]], [[c10-rdb]] and [[c10-aof]].

```mermaid title="Where a Redis write goes"
flowchart LR
  C["Client: SET k v"] --> M["Main thread updates hash table in RAM"]
  M --> R["Reply +OK"]
  M -. "if AOF on" .-> A["Append to AOF buffer"]
  A -. "fsync once per second by a background thread" .-> D[("Disk")]
  M -. "periodic BGSAVE" .-> F["Forked child writes RDB snapshot"]
  F -.-> D
```

The solid path is the request path: memory only. The dotted paths are background work that makes recovery possible without slowing each request down.

> [!WARNING] "In-memory" does not mean "temporary"
> Beginners sometimes treat everything in Redis as disposable. With persistence on, data survives restarts, and stale keys you forgot to give a time-to-live (TTL) will live forever and consume memory. Decide for every key whether it should expire ([[c10-ttl]]).

## Single-threaded event loop {#c10-single-threaded-event-loop}

Redis executes all commands on **one main thread** that runs an **event loop**: it waits for any client socket to become readable, reads the request, executes the command, queues the reply, and goes back to waiting. There is no thread per client and no lock around the data. This is the second reason Redis is fast, and it is the most important thing to understand about how Redis behaves under load.

### How the loop works

Redis serves thousands of connections from one thread by using **I/O multiplexing**: the operating system's `epoll` (Linux) or `kqueue` (macOS, BSD) system calls let one thread register interest in many sockets and be woken when any of them has data. The main loop, implemented in Redis's small `ae` library, looks roughly like this:

1. Ask the OS which sockets are ready (readable or writable), waiting until at least one is or a timer is due.
2. For each readable client socket, read bytes into that client's query buffer and parse as many complete commands as are available.
3. Execute each complete command against the in-memory data, from start to finish, and append the reply to that client's output buffer.
4. Write pending replies back to sockets that can accept data.
5. Run time-based housekeeping (expiring a sample of keys with TTLs, incremental rehashing, statistics), then go back to step 1.

```mermaid title="Commands from many clients are executed one at a time"
sequenceDiagram
  participant A as Client A
  participant B as Client B
  participant L as Main thread
  A->>L: INCR visits
  B->>L: INCR visits
  Note over L: epoll reports both sockets readable
  L->>L: execute A's INCR (0 to 1)
  L-->>A: :1
  L->>L: execute B's INCR (1 to 2)
  L-->>B: :2
```

If you have met the JavaScript event loop ([[b1-event-loop]]), this is the same idea on a server: one thread, non-blocking I/O, and work that must never block.

### Why one thread is fast, not slow

It sounds backwards that a single thread could beat a multi-threaded design. Three reasons make it work:

- **Commands are tiny.** Most commands are O(1) or O(log N) operations on RAM that take microseconds. The CPU is rarely the bottleneck; the network and memory bandwidth usually are.
- **No locking.** A multi-threaded store must lock or use atomic operations around shared structures, and threads contend for those locks. A single thread never waits for itself.
- **No context switches and good cache locality.** One thread stays hot on one core instead of being scheduled in and out.

A single Redis instance commonly handles on the order of 100,000 simple operations per second, and considerably more with pipelining ([[c10-pipelining]]); measure on your own hardware with `redis-benchmark` ([[c10-benchmarks]]) rather than trusting any quoted number.

### The consequence you design around: atomicity

Because commands never interleave, **every single Redis command is atomic**. No client can observe a half-finished `INCR`, `LPUSH` or `ZADD`, and two clients incrementing the same counter can never lose an update. That is not true of a sequence of commands sent separately. The program below simulates the main thread processing commands from two clients in the order they arrive. First both clients use the read-modify-write pattern (`GET`, add one in the application, `SET`); then they use `INCR`.

```java title="EventLoopDemo.java"
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;

public class EventLoopDemo {
    static final Map<String, Long> store = new HashMap<>();

    // One command, run to completion before the next one starts.
    static String execute(String client, String cmd) {
        String[] p = cmd.split(" ");
        String reply = switch (p[0]) {
            case "GET" -> String.valueOf(store.getOrDefault(p[1], 0L));
            case "SET" -> { store.put(p[1], Long.parseLong(p[2])); yield "OK"; }
            case "INCR" -> String.valueOf(store.merge(p[1], 1L, Long::sum));
            default -> "ERR unknown command";
        };
        return client + " " + cmd + " -> " + reply;
    }

    public static void main(String[] args) {
        // Two clients each try to add one visitor using GET then SET.
        // The order is what the event loop might see when both are active.
        Queue<String[]> arrivals = new ArrayDeque<>();
        arrivals.add(new String[]{"A", "GET visits"});
        arrivals.add(new String[]{"B", "GET visits"});
        arrivals.add(new String[]{"A", "SET visits 1"}); // A computed 0 + 1
        arrivals.add(new String[]{"B", "SET visits 1"}); // B also computed 0 + 1
        while (!arrivals.isEmpty()) {
            String[] next = arrivals.poll();
            System.out.println(execute(next[0], next[1]));
        }
        System.out.println("after GET+SET: " + store.get("visits"));

        store.clear();
        arrivals.add(new String[]{"A", "INCR visits"});
        arrivals.add(new String[]{"B", "INCR visits"});
        while (!arrivals.isEmpty()) {
            String[] next = arrivals.poll();
            System.out.println(execute(next[0], next[1]));
        }
        System.out.println("after INCR: " + store.get("visits"));
    }
}
```

```output
A GET visits -> 0
B GET visits -> 0
A SET visits 1 -> OK
B SET visits 1 -> OK
after GET+SET: 1
A INCR visits -> 1
B INCR visits -> 2
after INCR: 2
```

Each individual command ran atomically in both halves, yet the first half still lost a visit. The single thread guarantees that commands do not interleave *internally*; it does not stop other clients' commands from landing *between* your commands, because your application does work (adding one) between the `GET` and the `SET`. The fix is to push the whole operation into one server-side step: a single command like `INCR`, a `MULTI`/`EXEC` transaction, or a Lua script that runs atomically ([[c10-transactions-scripting]]). The interleaving shown is one possible order; in a real system it depends on network timing.

### The cost: one slow command blocks everyone

The same property that gives atomicity makes every slow command a server-wide stall. While the main thread is running `KEYS *` over ten million keys, `SMEMBERS` on a set with a million members, `DEL` on a huge hash, or a long Lua script, **no other client gets an answer**. Their latency jumps from microseconds to however long that command takes. This is why production guides say to avoid `KEYS` (use `SCAN`, see [[c10-keyspace-scan]]), to prefer `UNLINK` over `DEL` for big keys, to keep values and collections bounded, and to watch the slow log ([[c10-slowlog]]).

### Which threads Redis actually has

"Single-threaded" describes command execution, not the whole process. Modern Redis uses additional threads and processes for work that does not touch the dataset's consistency:

- **Background threads** (since Redis 4) free large values after `UNLINK` or `FLUSHALL ASYNC` (the "lazy free" feature), fsync the AOF file, and close files.
- **Forked child processes** write RDB snapshots (`BGSAVE`) and rewrite the AOF (`BGREWRITEAOF`), relying on the OS's copy-on-write so the parent keeps serving requests.
- **I/O threads** (since Redis 6, off by default, enabled with `io-threads`) can read from and write to sockets in parallel. Commands are still executed by the main thread, so atomicity is unchanged; the threads only parallelise the socket work, which helps on many-core machines with heavy network traffic.

To use more CPU cores for commands themselves, you run several Redis instances — typically as a cluster that splits keys across them ([[c10-cluster]]).

> [!INTERVIEW] "Redis is single-threaded, so how is it so fast?"
> A strong answer names the three reasons (RAM access, tiny O(1) commands, no lock contention or context switching), mentions I/O multiplexing with `epoll`, and then adds the precise caveat: command execution is single-threaded, but Redis 6+ can use I/O threads for sockets and always uses background threads and forked children for persistence and lazy freeing. Finish with the consequence: single commands are atomic, and one slow command blocks all clients.

## RESP protocol {#c10-resp-protocol}

**RESP (REdis Serialization Protocol)** is the simple text-based format clients and Redis use to exchange commands and replies over a TCP connection. Every Redis client library — Jedis, Lettuce, redis-py, ioredis — is, at its core, a RESP encoder and decoder plus connection management. Knowing RESP lets you read packet captures, understand why pipelining works, and debug client problems.

### Why a custom protocol

Redis needed a protocol that is fast for a computer to parse, easy for a human to read, and binary-safe (values may contain any bytes, including newlines). RESP achieves this with one idea: **every value begins with a one-byte type marker, and every variable-length value states its length in bytes up front**, so the parser never has to scan payload bytes looking for a delimiter.

### RESP2 types

RESP2 has been the default since Redis 2.0 and has five types. Every line ends with `\r\n` (CRLF).

| First byte | Type | Example on the wire | Meaning |
|---|---|---|---|
| `+` | Simple string | `+OK\r\n` | Short status text with no CR or LF inside |
| `-` | Error | `-ERR unknown command 'FOO'\r\n` | Error; first word is the error kind |
| `:` | Integer | `:1000\r\n` | Signed 64-bit integer |
| `$` | Bulk string | `$5\r\nhello\r\n` | Length in bytes, then exactly that many bytes |
| `*` | Array | `*2\r\n$1\r\na\r\n:7\r\n` | Count, then that many RESP values |

Two special cases represent "no value": the **null bulk string** `$-1\r\n`, which `GET` returns for a missing key, and the null array `*-1\r\n`, which a timed-out `BLPOP` returns.

### Sending a command

A client sends every command as **an array of bulk strings** — the command name followed by its arguments. The program below encodes three commands and prints them with the CR and LF characters made visible:

```java title="RespEncoder.java"
import java.nio.charset.StandardCharsets;
import java.util.List;

public class RespEncoder {
    // A command is always sent as an array of bulk strings.
    static String encode(List<String> args) {
        StringBuilder sb = new StringBuilder();
        sb.append('*').append(args.size()).append("\r\n");
        for (String arg : args) {
            int len = arg.getBytes(StandardCharsets.UTF_8).length; // bytes, not chars
            sb.append('$').append(len).append("\r\n").append(arg).append("\r\n");
        }
        return sb.toString();
    }

    static String visible(String s) {
        return s.replace("\r", "\\r").replace("\n", "\\n");
    }

    public static void main(String[] args) {
        System.out.println(visible(encode(List.of("PING"))));
        System.out.println(visible(encode(List.of("SET", "user:42:name", "Ada"))));
        System.out.println(visible(encode(List.of("SET", "city", "Zürich"))));
    }
}
```

```output
*1\r\n$4\r\nPING\r\n
*3\r\n$3\r\nSET\r\n$12\r\nuser:42:name\r\n$3\r\nAda\r\n
*3\r\n$3\r\nSET\r\n$4\r\ncity\r\n$7\r\nZürich\r\n
```

Look at the last line: `Zürich` has six characters but its bulk length is `7`, because `ü` takes two bytes in UTF-8. RESP lengths are **byte counts**. A hand-written client that used `String.length()` would send a corrupt request for any non-ASCII text. This is also why Redis is binary-safe: the server reads exactly seven bytes after the length line, whatever they contain.

### Reading replies

A reply is a single RESP value of any type. The parser reads the first byte, then knows exactly how to read the rest — a line for `+`, `-` and `:`, a length followed by that many bytes for `$`, and a count followed by that many nested values for `*`:

```java title="RespParser.java"
import java.util.ArrayList;
import java.util.List;

public class RespParser {
    private final String in;
    private int pos = 0;

    RespParser(String in) { this.in = in; }

    private String line() {
        int end = in.indexOf("\r\n", pos);
        String s = in.substring(pos, end);
        pos = end + 2;
        return s;
    }

    // Reads one complete RESP2 value; the first byte says which type follows.
    Object read() {
        char type = in.charAt(pos++);
        String head = line();
        switch (type) {
            case '+': return head;
            case '-': return "ERROR(" + head + ")";
            case ':': return Long.parseLong(head);
            case '$': {
                int len = Integer.parseInt(head);
                if (len == -1) return null;          // RESP2 null bulk string
                String body = in.substring(pos, pos + len); // ASCII-only demo
                pos += len + 2;                      // skip payload and its CRLF
                return body;
            }
            case '*': {
                int n = Integer.parseInt(head);
                if (n == -1) return null;
                List<Object> items = new ArrayList<>();
                for (int i = 0; i < n; i++) items.add(read());
                return items;
            }
            default: throw new IllegalStateException("unknown type " + type);
        }
    }

    public static void main(String[] args) {
        String replies = "+OK\r\n"
                + ":3\r\n"
                + "$3\r\nAda\r\n"
                + "$-1\r\n"
                + "-WRONGTYPE Operation against a key holding the wrong kind of value\r\n"
                + "*3\r\n$1\r\na\r\n:7\r\n$-1\r\n";
        RespParser p = new RespParser(replies);
        for (int i = 0; i < 6; i++) System.out.println(p.read());
    }
}
```

```output
OK
3
Ada
null
ERROR(WRONGTYPE Operation against a key holding the wrong kind of value)
[a, 7, null]
```

The six replies are what `SET`, `DEL` of three keys, `GET` of an existing key, `GET` of a missing key, `LPUSH` against a string key, and a mixed array would return. The parser works on a `String` for readability; a real client reads bytes from the socket, handles replies that arrive split across several reads, and slices bulk strings by byte length (this demo's `substring` is correct only for ASCII payloads).

### Why RESP makes pipelining natural

Because each reply is self-delimiting and replies come back **in the same order as the commands**, a client can write a hundred commands to the socket without waiting, then read a hundred replies. That is **pipelining**, and it turns a hundred network round trips into roughly one ([[c10-pipelining]]). It requires no special server support; it falls straight out of the protocol.

### RESP3

Redis 6 introduced **RESP3**, which a client opts into by sending `HELLO 3` on a new connection (connections start in RESP2 for backward compatibility). RESP3 adds richer types so that replies carry their meaning: a real null (`_\r\n`), booleans (`#t\r\n`), doubles (`,3.14\r\n`), big numbers, maps (`%`), sets (`~`), and **push** messages (`>`), which let the server send out-of-band data such as pub/sub messages or client-side-caching invalidations on a normal connection. For example, `HGETALL` returns a flat array of alternating fields and values in RESP2 but a map in RESP3. Lettuce 6 and newer negotiate RESP3 automatically when the server supports it.

### Inline commands

Redis also accepts **inline commands**: a plain line of space-separated words ending in a newline, such as `PING\r\n`. This exists so you can talk to Redis by hand with a raw TCP tool like `telnet` or `nc`. Client libraries always use the array form because inline commands cannot safely carry arguments containing spaces or binary data.

## Caching, sessions and real-time use cases {#c10-use-cases}

Redis's combination of speed, shared access, rich data types and per-key expiry makes it a good fit for a recognisable set of problems. Each one below is a short introduction; later lessons in the module go deep.

### Caching

**Caching** means keeping a copy of data that is expensive to compute or fetch (a database query, a call to another service, a rendered fragment) somewhere faster, so that repeated requests skip the expensive step. Redis is the most common shared cache. The usual pattern is **cache-aside**: the application first tries Redis; on a miss it loads from the database, writes the result to Redis with a TTL, and returns it.

```text
GET product:981            -> (nil)          cache miss
  ... load row from PostgreSQL ...
SET product:981 "{...json...}" EX 300        cache for 5 minutes
GET product:981            -> "{...json...}" later requests hit
```

The TTL (`EX 300`) bounds how stale the cached copy can be and lets unused entries disappear. The hard parts — keeping the cache consistent when the database changes, and avoiding a stampede of misses when a hot key expires — are covered in [[c10-cache-aside]], [[c10-invalidation]] and [[c10-stampede]].

### Sessions

Web applications keep per-user state between requests — who is logged in, a CSRF token, a cart — in a **session** identified by a cookie. If that state lives in one server's memory, the next request must reach the same server (sticky sessions), and a restart logs everyone out. Storing sessions in Redis lets *any* application instance serve *any* request, and a key's TTL implements session timeout for free. Spring Session supports Redis directly. See [[c10-session-store]] and [[c9-sessions]].

### Counters and rate limiting

`INCR` is atomic and O(1), so Redis is the natural place for shared counters: page views, likes, API calls per user. A **rate limiter** combines a counter with expiry — for example, `INCR rate:user42:202611301405` and `EXPIRE` it after 60 seconds, rejecting the request once the count exceeds the limit. Every application instance sees the same count. Correctness details (making the increment and the expiry atomic, sliding windows, token buckets) are in [[c10-rate-limiting]].

### Real-time features

Several Redis types map directly onto real-time features:

- **Leaderboards**: a sorted set keeps members ordered by score; `ZINCRBY` updates a score and `ZREVRANGE ... WITHSCORES` returns the top N in O(log N + N). See [[c10-leaderboards]].
- **Queues**: `LPUSH` plus a blocking `BRPOP` gives a simple work queue; streams with consumer groups give acknowledgements and replay. See [[c10-job-queues]] and [[c10-streams]].
- **Pub/sub**: `PUBLISH` and `SUBSCRIBE` broadcast messages to currently connected subscribers, useful for chat or notifying servers to drop a local cache. Messages are not stored — a subscriber that is offline misses them. See [[c10-pubsub]].
- **Presence and unique counts**: sets track who is online; HyperLogLog estimates unique visitors in 12 KB per counter. See [[c10-hyperloglog]].

### Coordination

Because single commands are atomic, `SET key value NX PX 30000` ("set only if not exists, expire in 30 seconds") can act as a simple lock or deduplication guard across servers. Distributed locks have subtle failure modes (a paused process can outlive its lock), so read [[c10-distributed-locks]] before relying on one.

## Real-world application patterns {#c10-real-world-apps}

The use cases above are building blocks. In a production system they are combined, and the questions become architectural: where does Redis sit, what happens when it is slow or down, and what data is allowed to live only there. This section walks through a realistic example and the patterns it uses.

### An e-commerce backend

Consider a Spring Boot shop running ten application instances behind a load balancer, with PostgreSQL as the system of record and one Redis deployment (a primary with a replica, managed by the cloud provider).

```mermaid title="Redis in a typical web backend"
flowchart LR
  U["Browser"] --> LB["Load balancer"]
  LB --> A1["App instance 1"]
  LB --> A2["App instance 2..10"]
  A1 --> R[("Redis")]
  A2 --> R
  A1 --> P[("PostgreSQL")]
  A2 --> P
  W["Worker service"] --> R
  W --> P
```

Redis carries several unrelated jobs, each under its own key prefix:

| Key pattern | Type | Job | Expiry | Loss acceptable? |
|---|---|---|---|---|
| `product:{id}` | String (JSON) | Cache of product rows | 5–10 min, with jitter | Yes — reload from DB |
| `spring:session:...` | Hash | HTTP sessions | 30 min idle | Users log in again |
| `rate:{apiKey}:{minute}` | String (counter) | API rate limit | 60 s | Briefly allows extra calls |
| `cart:{userId}` | Hash | Shopping cart | 7 days | Annoying; maybe persist |
| `leaderboard:weekly` | Sorted set | Top sellers widget | Rebuilt weekly | Yes — recompute |
| `queue:emails` | List or stream | Order-confirmation emails | None | No — use a stream or DB |

The right-hand column is the question every Redis design must answer. Most Redis data in a healthy architecture is **derived or reconstructable**: if Redis were wiped, the system would be slower for a while but correct. Where the answer is "no" — the email queue above — you either enable stronger persistence, use a stream with acknowledgements, or keep the authoritative record in the database and use Redis only to signal work.

### Patterns that recur

**Cache in front of the database.** The read path checks Redis first and the write path updates the database, then deletes or updates the cache entry. This cuts database load dramatically for read-heavy data such as catalogues and profiles. The danger is serving stale data after a write; the usual remedy is short TTLs plus deleting the key on every write ([[c10-invalidate-on-write]]).

**Shared state for stateless services.** Moving sessions, rate-limit counters and idempotency keys into Redis makes application instances interchangeable, so they can be scaled up, down and restarted freely. The cost is that Redis becomes a dependency of every request.

**Precomputed views.** Expensive aggregates (trending items, dashboards, feeds) are computed by a background job and written to Redis, so requests only read them. Sorted sets and hashes are common shapes for these.

**Lightweight messaging.** Pub/sub to tell every instance to drop a local cache entry; lists or streams for small background job queues. When requirements grow (strong delivery guarantees, long retention, high fan-out), teams move to a dedicated broker such as Kafka.

### Designing for Redis failure

Because Redis sits on the hot path, its failure modes become yours:

- **Redis slow or unreachable.** Set short client timeouts (tens to hundreds of milliseconds, not the default seconds) and decide per feature whether to fail open (skip the cache, read the database) or fail closed (reject the request, as a rate limiter or lock usually should). Make sure a cache outage cannot send the full traffic load to a database sized for the cache-hit rate.
- **Failover.** With replication and Sentinel or a managed service, a replica is promoted when the primary dies. Writes acknowledged by the old primary but not yet replicated can be lost, because replication is asynchronous ([[c10-replication]], [[c10-sentinel]]).
- **Memory full.** Without `maxmemory` and a suitable eviction policy, a cache that grows without bound will eventually be killed by the OS or start rejecting writes.
- **Hot keys.** One extremely popular key is served by one thread on one server; see [[c10-hot-keys]].

> [!TIP] Separate concerns by instance when stakes differ
> Running a disposable cache and a must-not-lose queue in the same Redis means they share one eviction policy and one persistence setting. Larger systems often run a cache instance with `allkeys-lru` and no persistence, and a separate instance with `noeviction` and AOF for durable data.

## Trade-offs and alternatives

Redis's strengths follow directly from its design: sub-millisecond latency, atomic single commands, rich server-side data structures, built-in expiry, and simple operations for a single instance. Its limits follow from the same design: dataset bounded by RAM, durability weaker than a disk-first database unless you pay for it, no ad-hoc querying or joins, one CPU core for command execution per instance, and asynchronous replication that can lose recent writes on failover.

| Option | Choose it when | Instead of Redis because |
|---|---|---|
| In-process cache (Caffeine, `ConcurrentHashMap`) | Data is small, read-mostly, and can differ briefly between instances | No network hop; nothing to operate |
| Memcached | You need only a simple string cache, multi-threaded per node | Simpler; but no data types or persistence |
| PostgreSQL | Data must be durable, relational or queried flexibly | It is the source of truth |
| Kafka | You need a durable, replayable, high-throughput event log | Redis pub/sub does not store messages; streams are bounded by RAM |
| Valkey / managed Redis | You want Redis semantics with BSD licensing or less operational work | Same protocol and commands |

Use Redis when data is hot, small enough for memory, and either reconstructable or protected by appropriate persistence. Avoid it as the only home of data you cannot afford to lose, for large datasets accessed rarely, or when you need complex queries.

## Common mistakes

- **Read-modify-write from the application.** `GET`, change, `SET` loses updates under concurrency, exactly as the demo showed. Use an atomic command, a transaction or a Lua script.
- **Running O(N) commands on big keys in production.** `KEYS *`, `HGETALL` on a hash with millions of fields, or `DEL` on a huge set block the single thread. Use `SCAN`/`HSCAN`, bounded ranges and `UNLINK`.
- **Treating Redis as durable by default.** Out of the box, many installations snapshot only periodically. Check `appendonly` and `save` before storing anything important.
- **No `maxmemory` on a cache.** The instance grows until the host runs out of memory. Set a limit and an eviction policy appropriate to the data.
- **Keys with no TTL.** Cache entries without expiry accumulate forever and go stale. Give every cache key a TTL.
- **Assuming "single-threaded" means "never uses more than one thread".** Background threads and I/O threads exist; only command execution is single-threaded.
- **Counting characters instead of bytes** when writing a RESP encoder, which corrupts any non-ASCII value.

## Interview perspective

**"Why is Redis fast?"** Data in RAM (nanosecond access versus microseconds or milliseconds for storage), small O(1)/O(log N) commands, a single-threaded event loop with `epoll` that avoids locks and context switches, a lean protocol that is cheap to parse, and pipelining. Mention that the network round trip usually dominates.

**"Is `INCR` safe if two servers call it at the same time?"** Yes: every command executes atomically on the main thread. Follow-up: "What about `GET` then `SET`?" Not safe, because other commands can run between them; use `INCR`, `MULTI`/`EXEC` with `WATCH`, or a Lua script.

**"What happens if someone runs `KEYS *` on a production instance with 50 million keys?"** It walks every key on the main thread, so every other client waits — possibly for seconds. Use `SCAN`, and consider disabling or renaming dangerous commands via ACLs.

**"When would you not use Redis?"** When the data is the system of record and must not be lost, when it does not fit in memory affordably, or when you need relational queries. Also when an in-process cache would do and you do not need sharing across instances.

**"How does a client talk to Redis?"** Over TCP using RESP: commands are arrays of length-prefixed bulk strings; replies start with a type byte. Replies arrive in order, which is what makes pipelining possible.

```quiz
Q: Two application servers each run `GET stock`, subtract one in Java, and `SET stock` the result. Stock starts at 10. Why can it end at 9 instead of 8, even though Redis is single-threaded?
- [ ] Redis executes the two `SET` commands in parallel on different threads
- [x] Both `GET`s can run before either `SET`, because each command is atomic but the sequence is not
- [ ] `SET` is not atomic, so the two writes merge
- [ ] The single thread skips the second `SET` when values are equal
> Each command runs to completion alone, but the subtraction happens in the application between two separate commands, so another client's commands can run in the gap. Both read 10 and both write 9. Redis never runs commands in parallel, so the first option is wrong; the fix is `DECR` or a script.
```

```quiz
Q: What does the RESP bulk string for the value `héllo` look like?
- [ ] `$5\r\nhéllo\r\n`
- [x] `$6\r\nhéllo\r\n`
- [ ] `+héllo\r\n`
- [ ] `*1\r\nhéllo\r\n`
> Bulk string lengths are byte counts, and `é` takes two bytes in UTF-8, so the length is 6. Using the character count (5) would make the server read the wrong number of bytes. A simple string (`+`) is for short status replies, and a client never sends values that way.
```

```quiz
Q: Which statement about threads in Redis 7 is accurate?
- [ ] Every client connection gets its own thread
- [ ] Redis uses exactly one thread for everything, including persistence
- [x] Commands execute on one main thread, while background threads, forked children and optional I/O threads handle other work
- [ ] Enabling `io-threads` makes command execution parallel, so `INCR` is no longer atomic
> Command execution is single-threaded, which is what makes each command atomic. Lazy freeing and AOF fsync use background threads, snapshots use a forked child, and Redis 6+ can parallelise socket reads and writes with I/O threads — but those threads never execute commands, so atomicity is unchanged.
```

## Practice

1. Write down, for a social app you know, three pieces of data you would put in Redis and three you would not. For each, give the Redis type and whether losing it is acceptable.
2. Extend `RespParser` to work on a `byte[]` so that bulk strings containing UTF-8 characters such as `Zürich` are sliced by byte length correctly.
3. Modify `EventLoopDemo` to add a `DECRBY key n` command and show that two clients reserving stock with it cannot oversell, while `GET` plus `SET` can.
4. Explain to a colleague, in three sentences, why `UNLINK` exists when `DEL` already deletes keys.
5. Sketch the failure behaviour of a cache, a rate limiter and a session store when Redis is unreachable for 30 seconds. Which should fail open and which closed?

## Quick revision {#quick-revision}

- Redis = in-memory, networked key–value server; values are typed data structures (string, list, hash, set, sorted set, stream, and more); default port 6379.
- Server-side operations (`INCR`, `ZINCRBY`, `HSET`) avoid round trips and read-modify-write races.
- Shared by all app instances, unlike an in-process cache; usually *not* the system of record.
- Fast because: RAM access, tiny commands, single-threaded event loop with `epoll`/`kqueue`, no locks, lean protocol, pipelining. Network RTT usually dominates.
- Memory is bounded: set `maxmemory` and a `maxmemory-policy` (default `noeviction` rejects writes). Persistence via RDB snapshots and AOF; `everysec` can lose about 1 s.
- Compact encodings (`listpack`, `intset`, `embstr`) save memory for small values; check with `OBJECT ENCODING`.
- Every single command is atomic; sequences are not — use `MULTI`/`EXEC`, Lua or a single command.
- One slow command (`KEYS *`, huge `DEL`, long script) blocks all clients. Use `SCAN`, `UNLINK`, bounded collections.
- Extra threads: lazy free and AOF fsync (background), RDB/AOF rewrite (forked child), optional I/O threads (Redis 6+) — never command execution.
- RESP2 types: `+` simple, `-` error, `:` integer, `$` bulk (byte length), `*` array; null = `$-1`. Commands are arrays of bulk strings. RESP3 via `HELLO 3` adds maps, sets, booleans, doubles, nulls, push.
- Use cases: cache-aside caching, sessions, counters/rate limits, leaderboards, queues, pub/sub, locks. Design for Redis being slow, down, failing over or full.
- 2024: Redis 7.4 moved to RSAL/SSPL; Valkey is the BSD fork of 7.2; Redis 8 added AGPLv3.

## Key takeaways {#key-takeaways}

- Redis trades capacity and some durability for speed by serving everything from RAM, so it belongs in front of or beside a database, not usually instead of it.
- A single thread executes commands one at a time; that makes each command atomic and lock-free, and makes any slow command a stall for every client.
- Atomicity covers one command, not a sequence your application performs; move multi-step logic to the server.
- RESP is a length-prefixed, type-tagged protocol; its in-order, self-delimiting replies are what make pipelining cheap.
- Most data in Redis should be reconstructable; for the rest, choose persistence and eviction deliberately, and plan for Redis being unavailable.
