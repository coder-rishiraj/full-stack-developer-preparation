---
summary: Every piece of data in Redis lives under a key, so how you name keys and how you find, inspect and delete them shapes both your code and your production safety. You will learn naming conventions that scale, the core key commands (EXISTS, DEL, UNLINK, TYPE, RENAME), why KEYS is dangerous and how SCAN iterates safely, and how to inspect a live server with INFO, MONITOR and related commands.
difficulty: beginner
minutes: 40
objectives:
  - Design key names with consistent prefixes and separators, and explain how hash tags affect Redis Cluster
  - Use EXISTS, DEL, UNLINK, TYPE, RENAME and related commands and predict their return values
  - Explain why KEYS blocks the server and write a correct SCAN loop, including its MATCH, COUNT and TYPE options and its guarantees
  - Inspect a running server with INFO, DBSIZE, MONITOR, CLIENT LIST and MEMORY USAGE, and know which are unsafe in production
---

## Introduction

In Redis there are no tables or schemas: the **key** is the only way to find data. That makes two skills essential from day one. The first is **naming** keys so that a keyspace holding millions of entries from several features stays understandable, debuggable and easy to clean up. The second is **operating on keys** — checking whether one exists, deleting it, discovering its type, and finding all keys that match a pattern — without harming a server that every request depends on.

The second skill has a trap that catches almost every newcomer. The obvious command for "show me the keys" is `KEYS *`, and on a laptop it works instantly. On a production server with tens of millions of keys it freezes every client until it finishes, because Redis runs commands on one thread ([[c10-single-threaded-event-loop]]). This lesson explains the safe alternative, `SCAN`, in enough detail to use it correctly, and closes with the commands engineers use to see what a live server is doing.

## Before you start

- [[c10-redis-foundations]] — keys, values and data types, and why one slow command blocks all clients.
- [[c10-environment]] — running `redis-cli` against a local server; logical databases (`SELECT`).
- Familiarity with glob patterns such as `*.txt` from a shell helps for `MATCH` patterns.

The `redis-cli` sessions in this lesson show what Redis 7 returns; they were not run as part of writing the lesson, and server details such as memory figures will differ on your machine. The Java programs are simulations that run without a server.

## The intuition

Think of a warehouse where every box is identified only by the label written on it. If labels are random — `box1`, `ada`, `x-temp` — nobody can tell what a box contains or which team owns it, and clearing out one team's boxes means opening every box. If labels follow a pattern — `orders:2026:981`, `users:42:avatar` — anyone can read them, and "everything starting with `orders:`" is a meaningful group. That is key naming.

Now imagine the warehouse has a single worker serving everyone. Asking that worker "read me every label in the building" (`KEYS *`) stops all other service until they have walked every aisle. Asking "read me the labels on the next aisle, and tell me where you stopped" (`SCAN`) lets other customers be served between aisles. You come back with the bookmark, and eventually you have seen the whole warehouse.

## Key naming conventions {#c10-key-naming}

A **key naming convention** is an agreed structure for key names so that the type of object, its identity and its owner can be read from the key itself. Redis does not enforce any structure — a key is any binary-safe string up to 512 MB — so the convention lives in your code and team agreements.

### The colon convention

The widely used convention is **segments separated by colons**, from general to specific:

```text
<namespace>:<object-type>:<id>[:<sub-part>]

user:42                    hash with the user's fields
user:42:sessions           set of the user's session ids
order:981:items            list of items in order 981
shop:product:981           cached product JSON, prefixed by the owning service
rate:api-key-7f3:2026113014   rate-limit counter for one minute
```

Colons have no special meaning to Redis; the keyspace is flat. They matter to humans and tools: GUI clients such as RedisInsight display colon-separated keys as a tree, and patterns like `user:42:*` or `shop:*` group related keys for `SCAN`. Pick one separator and use it everywhere; mixing `user:42`, `user_42` and `User/42` defeats every pattern.

### Guidelines that pay off

**Prefix by owner when several services share a server.** `checkout:cart:42` and `search:cache:q:shoes` cannot collide, and you can find or delete one service's keys with one pattern. Logical databases are a weaker substitute ([[c10-logical-databases]]).

**Put the stable identifier in the key, not the volatile data.** `user:42` is right; `user:ada@example.com` breaks when the email changes, and it puts personal data into key names that appear in logs and monitoring.

**Keep keys reasonably short, but readable.** Every key is stored in memory, once per key. `user:42:profile` is fine; a 300-character key repeated across 50 million entries wastes gigabytes. Abbreviating to `u:42:p` saves little and makes debugging miserable — prefer clarity unless measurement says otherwise.

**Encode versions when the value format changes.** `product:v2:981` lets a deployment read a new format while old entries expire naturally, avoiding errors from parsing old payloads. See [[c10-versioned-keys]].

**Group related fields into one hash rather than many keys** when they are read together. `HSET user:42 name Ada plan pro` is one key with two fields instead of `user:42:name` and `user:42:plan`, which saves per-key overhead and lets one `HGETALL` fetch everything.

**Avoid unbounded keys.** A key such as `events:all` that grows forever becomes a "big key" that is slow to read, delete and replicate. Partition by time or id: `events:2026-11-30`.

### Hash tags and Redis Cluster

In **Redis Cluster** ([[c10-cluster]]), the keyspace is split into 16,384 hash slots, and each key is assigned to a slot by hashing its name. Commands that touch several keys (`MGET`, `SUNION`, transactions, Lua scripts) only work if all the keys are in the same slot. A **hash tag** controls this: if a key contains `{...}`, only the part inside the first pair of braces is hashed.

```text
user:{42}:profile    -> slot computed from "42"
user:{42}:sessions   -> same slot, so they can be used together in MULTI or a script
user:{43}:profile    -> probably a different slot
```

Design key names with hash tags from the start if a cluster is likely, because renaming keys later means migrating data. Do not put the same tag on everything, though: all keys with tag `{app}` land on one slot, on one node, defeating the purpose of the cluster.

> [!TIP] Write keys in one place
> Build keys through small helper methods (`Keys.userProfile(42)`) rather than string concatenation scattered through the codebase. A typo in one place (`usr:42`) otherwise creates a silent cache miss that never shows up as an error.

## EXISTS, DEL, TYPE, SCAN {#c10-key-commands}

These are the **generic key commands**: they work on a key regardless of the data type it holds, as opposed to type-specific commands such as `HSET` or `LPUSH` taught in [[c10-data-structures]]. The session below creates a few keys of different types, then inspects and removes them.

```text
127.0.0.1:6379> SET page:home "<html>..."
OK
127.0.0.1:6379> HSET user:42 name Ada plan pro
(integer) 2
127.0.0.1:6379> LPUSH queue:emails msg1 msg2
(integer) 2
127.0.0.1:6379> EXISTS user:42
(integer) 1
127.0.0.1:6379> EXISTS user:42 user:99 page:home
(integer) 2
127.0.0.1:6379> TYPE user:42
hash
127.0.0.1:6379> TYPE queue:emails
list
127.0.0.1:6379> TYPE nothing:here
none
127.0.0.1:6379> DEL page:home user:99
(integer) 1
127.0.0.1:6379> GET page:home
(nil)
```

### EXISTS

`EXISTS key [key ...]` returns the **number** of the given keys that exist, as an integer. With one key that reads as 1 or 0; with several it is a count, so `EXISTS user:42 user:99 page:home` returned 2. A key named twice is counted twice (`EXISTS k k` returns 2 if `k` exists).

Be careful about using `EXISTS` before acting. "Check, then set" is two commands, and another client can act between them — the same read-modify-write race shown in [[c10-single-threaded-event-loop]]. To create a key only if it is absent, use one atomic command: `SET key value NX`. Use `EXISTS` for genuine questions ("is this user's session present?"), not as a guard for a following write.

### DEL and UNLINK

`DEL key [key ...]` removes the keys and returns how many were actually removed; missing keys are ignored, which is why `DEL page:home user:99` returned 1. Deleting a missing key is not an error, so `DEL` is safe to call unconditionally when invalidating a cache.

`DEL` frees memory on the main thread. For a string that is instant; for a hash with ten million fields, freeing every field can take a noticeable time, during which no other client is served. `UNLINK key [key ...]` (Redis 4+) removes the key from the keyspace immediately — so it is gone for every client the moment the command returns — and frees the memory in a background thread. It returns the same count as `DEL`. For keys that might be large, prefer `UNLINK`. The setting `lazyfree-lazy-user-del yes` makes `DEL` behave like `UNLINK`.

### TYPE

`TYPE key` returns the data type stored at the key as a simple string: `string`, `list`, `set`, `zset` (sorted set), `hash` or `stream`, or `none` if the key does not exist. It is useful when debugging a `WRONGTYPE` error, which Redis returns when you run a command meant for one type against a key of another:

```text
127.0.0.1:6379> GET user:42
(error) WRONGTYPE Operation against a key holding the wrong kind of value
```

`TYPE` tells you the logical type; `OBJECT ENCODING key` tells you the internal representation (`listpack`, `hashtable`, `embstr` and so on, see [[c10-in-memory-storage]]).

### Other everyday key commands

| Command | What it does | Returns |
|---|---|---|
| `RENAME src dst` | Renames; **overwrites** `dst` if it exists | `OK`, or an error if `src` is missing |
| `RENAMENX src dst` | Renames only if `dst` does not exist | 1 if renamed, 0 if not |
| `COPY src dst` (6.2+) | Copies the value; `REPLACE` to overwrite | 1 or 0 |
| `EXPIRE key seconds` | Sets a time-to-live | 1 if set, 0 if key missing |
| `TTL key` | Seconds remaining | -1 no expiry, -2 key missing |
| `PERSIST key` | Removes the TTL | 1 or 0 |
| `TOUCH key [key ...]` | Updates last-access time | Count of existing keys |
| `RANDOMKEY` | A random key from the current database | Key or nil |

`RENAME` is atomic, which enables a useful pattern: build a new version of a large structure under a temporary key (`leaderboard:tmp`), then `RENAME leaderboard:tmp leaderboard` so readers switch from the complete old version to the complete new one with no half-built state visible. Note that if `dst` held a large value, `RENAME` deletes it as part of the command. Expiry commands are covered in [[c10-ttl]] and [[c10-expire-commands]].

### SCAN in brief

The last command in this group, `SCAN`, is how you iterate over keys safely. It needs a full explanation, which follows in the next section; the short version is `SCAN cursor [MATCH pattern] [COUNT n] [TYPE type]`, called repeatedly with the cursor from the previous reply until the cursor returned is `0`.

## KEYS vs SCAN {#c10-keyspace-scan}

Both commands answer "which keys exist that match this pattern?". **`KEYS pattern` returns every matching key in one reply; `SCAN` returns them a page at a time using a cursor.** The difference decides whether your server stays responsive.

### Why KEYS is dangerous

`KEYS user:*` must examine **every key in the database** to test it against the pattern, even if only three keys match. That is O(N) in the total number of keys, and it runs on the main thread from start to finish. With 50 million keys it can take seconds, and for those seconds every other client — every web request reading a session or a cached page — waits. The reply itself can also be enormous, filling the client's output buffer.

That is why the Redis documentation warns against `KEYS` in production, why many teams deny it via ACLs (`-keys` or `-@dangerous`), and why managed services sometimes disable it. It is acceptable on a development machine or a tiny dataset; anywhere else, use `SCAN`.

### How SCAN works

`SCAN` walks the database's internal hash table a small piece at a time. Each call takes a **cursor**, does a bounded amount of work starting there, and returns two things: the cursor to use next, and the keys found in this step. You start with cursor `0` and stop when the server returns cursor `0` again.

```text
127.0.0.1:6379> SCAN 0 MATCH user:* COUNT 100
1) "1792"
2) 1) "user:17"
   2) "user:42"
127.0.0.1:6379> SCAN 1792 MATCH user:* COUNT 100
1) "0"
2) 1) "user:3"
```

The cursor is opaque — it is not a key count or an offset, and it does not increase steadily (Redis uses a reverse-binary order of bucket indexes so that iteration survives table resizing). Treat it only as a bookmark to hand back.

The program below simulates the mechanism on a tiny hash table with six buckets. `COUNT` controls how many buckets one call visits, and `MATCH` filters what was found.

```java title="ScanDemo.java"
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class ScanDemo {
    // Simplified keyspace: buckets of a hash table, as SCAN walks them.
    static final List<List<String>> buckets = List.of(
            List.of("user:1:profile", "cart:9"),
            List.of("session:ab12"),
            List.of(),
            List.of("user:2:profile", "user:2:cart", "rate:7"),
            List.of("session:cd34"),
            List.of("user:3:profile"));

    // Converts the common Redis glob syntax (* ? [..]) to a Java regex.
    static Pattern glob(String g) {
        StringBuilder re = new StringBuilder();
        for (char ch : g.toCharArray()) {
            switch (ch) {
                case '*' -> re.append(".*");
                case '?' -> re.append('.');
                case '[', ']', '^', '-' -> re.append(ch);
                default -> re.append(Pattern.quote(String.valueOf(ch)));
            }
        }
        return Pattern.compile(re.toString());
    }

    record Page(int nextCursor, List<String> keys) {}

    // COUNT says how many buckets to visit; MATCH filters afterwards.
    static Page scan(int cursor, String match, int count) {
        Pattern p = glob(match);
        List<String> out = new ArrayList<>();
        int i = cursor;
        for (int visited = 0; visited < count && i < buckets.size(); visited++, i++) {
            for (String k : buckets.get(i)) if (p.matcher(k).matches()) out.add(k);
        }
        return new Page(i >= buckets.size() ? 0 : i, out);
    }

    public static void main(String[] args) {
        int cursor = 0;
        do {
            Page page = scan(cursor, "user:*:profile", 1);
            System.out.println("SCAN " + cursor + " -> next=" + page.nextCursor()
                    + " keys=" + page.keys());
            cursor = page.nextCursor();
        } while (cursor != 0);
        System.out.println(glob("session:??[0-9][0-9]").matcher("session:ab12").matches());
        System.out.println(glob("user:[^1]:*").matcher("user:1:cart").matches());
    }
}
```

```output
SCAN 0 -> next=1 keys=[user:1:profile]
SCAN 1 -> next=2 keys=[]
SCAN 2 -> next=3 keys=[]
SCAN 3 -> next=4 keys=[user:2:profile]
SCAN 4 -> next=5 keys=[]
SCAN 5 -> next=0 keys=[user:3:profile]
true
false
```

Three behaviours of the real command show up here. First, **pages can be empty even though iteration is not finished** — calls at cursors 1, 2 and 4 found nothing that matched, because `MATCH` filters *after* the step has collected keys. A loop that stops at the first empty page is a bug; only cursor `0` means "done". Second, the loop is a `do ... while`: it must run once with cursor 0 before testing the cursor. Third, the glob syntax: `*` matches any run of characters, `?` one character, `[0-9]` one character from a range, and `[^1]` any character except `1`; `\` escapes a special character. The real server uses reverse-binary cursors rather than this simulation's simple bucket index, but the loop you write is the same.

### SCAN's guarantees and options

`SCAN` gives you safety by giving up a frozen snapshot. Its documented guarantees are:

- **A full iteration returns every key that was present for the entire duration** of the iteration.
- A key that was added or removed during the iteration **may or may not** be returned.
- A key **may be returned more than once**, so deduplicate in the application if it matters (for example, collect into a `Set`, or make the per-key action idempotent).
- Each call does a bounded amount of work, so other clients are served between calls.

`COUNT n` (default 10) is a **hint** for how much work to do per call, not the number of keys returned. Larger values mean fewer round trips but longer individual calls; values in the hundreds or low thousands are common for maintenance scripts. For small collections stored in compact encodings, Redis may return everything in one call regardless of `COUNT`.

`TYPE type` (Redis 6+) returns only keys of that type, such as `SCAN 0 TYPE hash`. Like `MATCH`, it filters after the step, so it does not make the iteration cheaper.

The same cursor mechanism exists **inside** large collections: `HSCAN` for hash fields, `SSCAN` for set members and `ZSCAN` for sorted-set members. Use them instead of `HGETALL`, `SMEMBERS` or `ZRANGE 0 -1` on collections that may be large.

### A SCAN loop in Java

With Jedis, a scan loop that deletes stale keys in batches looks like this (fragment — it needs the Jedis library and a running server):

```java title="ScanCleanup.java"
// Fragment: 'jedis' is a JedisPooled instance created at startup.
String cursor = ScanParams.SCAN_POINTER_START;            // "0"
ScanParams params = new ScanParams().match("search:cache:*").count(500);
do {
    ScanResult<String> page = jedis.scan(cursor, params);
    List<String> keys = page.getResult();
    if (!keys.isEmpty()) {
        jedis.unlink(keys.toArray(String[]::new));       // free memory off-thread
    }
    cursor = page.getCursor();
} while (!cursor.equals(ScanParams.SCAN_POINTER_START));
```

Two production details: delete with `UNLINK` so big values are freed in the background, and in Redis Cluster each node has its own keyspace, so you must run the scan on every primary node (Lettuce and Jedis provide cluster-aware scan helpers).

| | `KEYS pattern` | `SCAN cursor MATCH pattern` |
|---|---|---|
| Work per call | Entire keyspace, O(N) | Bounded, roughly `COUNT` buckets |
| Blocks other clients | For the whole scan | Only briefly per call |
| Result | Exact snapshot, one reply | Pages; possible duplicates; changes during scan may or may not appear |
| Production use | No | Yes |

> [!WARNING] Patterns do not make KEYS cheap
> `KEYS user:42:*` looks targeted, but Redis still examines every key in the database to test the pattern. Only a key you already know by name is O(1). If you repeatedly need "all keys for user 42", store that relationship explicitly — for example a set `user:42:keys`, or a single hash `user:42` with fields.

## INFO, MONITOR & server introspection {#c10-server-commands}

**Server introspection commands** report on the Redis server itself — its memory, clients, persistence, replication, command statistics and the traffic it is handling — rather than on your data. They are the first tools you reach for when Redis is slow, full or misbehaving.

### INFO

`INFO [section]` returns a text report of `field:value` lines grouped into sections. Without an argument it returns the default sections; `INFO all` adds more; `INFO memory` returns one section. The most used sections are:

| Section | Useful fields |
|---|---|
| `server` | `redis_version`, `uptime_in_seconds`, `tcp_port` |
| `clients` | `connected_clients`, `blocked_clients`, `maxclients` |
| `memory` | `used_memory_human`, `used_memory_peak_human`, `maxmemory_human`, `mem_fragmentation_ratio` |
| `persistence` | `rdb_last_bgsave_status`, `aof_enabled`, `rdb_changes_since_last_save` |
| `stats` | `instantaneous_ops_per_sec`, `keyspace_hits`, `keyspace_misses`, `evicted_keys`, `expired_keys`, `rejected_connections` |
| `replication` | `role`, `connected_slaves`, replication offsets |
| `commandstats` | Calls, total and average time per command |
| `keyspace` | Per database: key count, keys with expiry, average TTL |

```text
127.0.0.1:6379> INFO keyspace
# Keyspace
db0:keys=3,expires=0,avg_ttl=0
127.0.0.1:6379> INFO stats
# Stats
...
keyspace_hits:1520
keyspace_misses:480
evicted_keys:0
...
```

These fields answer real operational questions. The **cache hit ratio** is `keyspace_hits / (keyspace_hits + keyspace_misses)` — here 1520 / 2000 = 76% — a falling ratio means the cache is not doing its job ([[c10-cache-hit-miss]]). Rising `evicted_keys` means `maxmemory` is too small for the working set. `rejected_connections` above zero means `maxclients` was hit. Monitoring systems such as Prometheus's Redis exporter scrape `INFO` periodically to graph exactly these fields. `INFO` is cheap and safe to run in production.

`DBSIZE` returns the number of keys in the current database in O(1); use it rather than counting with `KEYS` or `SCAN`.

### MONITOR

`MONITOR` turns the connection into a live stream of **every command the server processes**, from every client, with a timestamp, database and client address:

```text
127.0.0.1:6379> MONITOR
OK
1764511200.123456 [0 127.0.0.1:52144] "GET" "product:981"
1764511200.124001 [0 10.0.1.7:40122] "SET" "product:981" "{...}" "EX" "300"
1764511200.130554 [0 10.0.1.8:38211] "INCR" "rate:api-key-7f3:2026113014"
```

It is invaluable for answering "what is my application actually sending?" — discovering a loop that issues one `GET` per item instead of an `MGET`, or a key name typo. It is also **expensive**: the server must format and send every command to the monitoring connection, which on a busy server can cut throughput substantially, and the output can expose sensitive values. Use it on development servers freely, and in production only for seconds at a time, if at all. `MONITOR` does not show some administrative commands, and `AUTH` arguments are redacted.

### Other introspection commands

| Command | Use |
|---|---|
| `SLOWLOG GET 10` | The 10 most recent commands that exceeded `slowlog-log-slower-than` (default 10,000 µs). The first place to look for latency spikes; see [[c10-slowlog]]. |
| `CLIENT LIST` / `CLIENT INFO` | Every connection with its address, name, idle time, database and last command; see [[c10-client-connection]]. |
| `MEMORY USAGE key` | Approximate bytes used by one key and its value. |
| `MEMORY DOCTOR`, `LATENCY DOCTOR` | Human-readable diagnosis of memory and latency problems. |
| `OBJECT ENCODING key` / `OBJECT IDLETIME key` | Internal encoding; seconds since last access. |
| `CONFIG GET param` | Current value of a configuration parameter. |
| `COMMAND DOCS cmd` | Documentation for a command, from the server itself (7.0+). |
| `redis-cli --bigkeys` / `--memkeys` | Uses `SCAN` to find the largest keys per type, safely. |

```text
127.0.0.1:6379> MEMORY USAGE user:42
(integer) 72
127.0.0.1:6379> OBJECT ENCODING user:42
"listpack"
```

The exact byte count depends on the Redis version and allocator. The small number is the compact `listpack` encoding at work; the same fields stored as separate string keys would cost noticeably more.

### A short investigation

Suppose users report that pages occasionally take two seconds. A methodical check with these tools: `INFO stats` shows `instantaneous_ops_per_sec` normal and no evictions; `INFO clients` shows `blocked_clients:0`; `SLOWLOG GET 5` shows `HGETALL feed:global` taking 1.8 seconds at the times of the complaints; `MEMORY USAGE feed:global` reports hundreds of megabytes and `HLEN` reports millions of fields. The cause is a big key read with an O(N) command, blocking the event loop. The fix is to partition the hash and read only what a page needs (`HMGET`, or `HSCAN` for batch jobs).

## In real systems

Teams standardise key formats in a shared helper or library, document prefixes per service, and include the version in cached formats so deployments can change payloads safely. Production ACLs deny `KEYS`, `FLUSHALL`, `FLUSHDB`, `CONFIG` and often `MONITOR` to application users; operators use `SCAN`-based tools such as `redis-cli --scan --pattern 'search:cache:*'` for maintenance. Dashboards graph `INFO` fields — memory, hit ratio, evictions, connected clients, ops per second — and alert on the slow log. Bulk deletions run as rate-limited `SCAN` + `UNLINK` jobs rather than one large command.

## Common mistakes

- **`KEYS *` in application code or on production servers.** It blocks every client for the whole scan. Use `SCAN`, or store an explicit index of the keys you need.
- **Stopping a SCAN loop on an empty page.** Empty pages are normal with `MATCH`; only cursor `0` ends the iteration.
- **Assuming SCAN returns each key exactly once.** Duplicates are allowed; deduplicate or make the action idempotent.
- **`EXISTS` then `SET`.** Two commands are not atomic; use `SET ... NX`.
- **`DEL` on very large keys.** Freeing millions of elements blocks the main thread; use `UNLINK`.
- **Inconsistent key separators or casing**, so patterns and dashboards miss keys. Build keys in one helper.
- **Leaving `MONITOR` running** on a busy server, cutting throughput and leaking values into terminal history.
- **Ignoring hash tags until migrating to Cluster**, then discovering multi-key commands fail with `CROSSSLOT` errors.

## Interview perspective

**"How do you find all keys matching a pattern in production?"** Not `KEYS`, which is O(N) and blocks the single thread. Use `SCAN` with `MATCH` and a `COUNT` hint in a loop until the cursor returns to 0; handle empty pages and duplicates; in a cluster, scan every primary. Better still, design so you rarely need it — keep an explicit set or hash of related keys.

**"What is the difference between `DEL` and `UNLINK`?"** Both remove keys immediately from the client's point of view and return the count removed; `UNLINK` frees the memory in a background thread, so deleting a huge key does not block other clients.

**"How would you design key names for a multi-tenant cache that might move to Redis Cluster?"** `service:tenant:{entityId}:part`, with a hash tag around the identifier whose keys are used together, versions in the key for format changes, and TTLs on cache entries. Avoid a single shared hash tag that would put everything in one slot.

**"Redis latency spikes every few minutes. Where do you start?"** `SLOWLOG GET`, `INFO commandstats`, `LATENCY DOCTOR`, `--bigkeys`, and `INFO persistence` (snapshot forks can cause spikes on large instances). `MONITOR` only briefly, if needed.

```quiz
Q: A SCAN loop with `MATCH order:*` gets a reply with cursor `"4096"` and an empty list of keys. What should the code do?
- [ ] Stop, because no keys matched
- [x] Call SCAN again with cursor 4096, because only a returned cursor of 0 ends the iteration
- [ ] Retry with cursor 0 and a larger COUNT
- [ ] Switch to KEYS, since SCAN missed the keys
> `MATCH` filters after each step collects keys, so a step can find none that match while plenty remain elsewhere. The cursor is the bookmark; iteration is complete only when the server returns cursor 0. Restarting at 0 would loop over the same part again.
```

```quiz
Q: What does `EXISTS a b c` return if only `a` and `c` exist?
- [ ] `1`, because at least one key exists
- [ ] `0`, because not all keys exist
- [x] `2`, the number of the given keys that exist
- [ ] An array `[1, 0, 1]`
> With several arguments, `EXISTS` returns a count of how many of them exist (and counts a repeated key each time). It is a single integer, not a per-key array.
```

```quiz
Q: Why is `KEYS user:42:*` still dangerous on a server with 30 million keys, even if only 5 keys match?
- [ ] The pattern is invalid because it contains colons
- [x] Redis must test every key in the database against the pattern, on the single main thread
- [ ] It returns all 30 million keys and filters them on the client
- [ ] It deletes non-matching keys
> `KEYS` is O(N) in the size of the database regardless of how specific the pattern looks; there is no index on key prefixes. The filtering happens on the server, so the reply is small, but the scan still blocks every other client while it runs.
```

## Practice

1. Design key names for a URL shortener: short code → long URL, per-code click counter, per-user list of codes, and a daily unique-visitor estimate. Include a version and a hash tag where useful.
2. In `redis-cli`, create 20 keys across three prefixes and three types. Use `SCAN` with `MATCH` and `TYPE` to list only the hashes under one prefix, with `COUNT 2` so you see several pages.
3. Extend `ScanDemo` so that a key is added to an already-visited bucket mid-iteration, and observe that it is not returned — consistent with SCAN's guarantee for keys not present throughout.
4. Compute the cache hit ratio from `keyspace_hits:91000` and `keyspace_misses:9000`, and explain what a rising `evicted_keys` would tell you.
5. Write the steps you would take, with commands, to find and remove all keys under `legacy:` on a busy production server without affecting latency.

## Quick revision {#quick-revision}

- Keys are binary-safe strings (max 512 MB) in a flat keyspace; convention is `namespace:type:id[:part]` with colons.
- Prefix by owning service, use stable ids (not emails), keep keys readable and reasonably short, version formats (`v2`), group fields in hashes, avoid unbounded keys.
- Cluster: 16,384 slots; `{tag}` hashes only the braced part so related keys share a slot; multi-key ops across slots give `CROSSSLOT`.
- `EXISTS k...` → count of existing keys (duplicates counted). Do not use it as a guard before a write; use `SET NX`.
- `DEL k...` → count removed, frees on main thread; `UNLINK` (4.0+) same reply, frees in background.
- `TYPE` → `string`/`list`/`set`/`zset`/`hash`/`stream`/`none`; `WRONGTYPE` error on type mismatch; `OBJECT ENCODING` for internal encoding.
- `RENAME` atomic and overwrites; `RENAMENX`, `COPY` (6.2+), `TTL` (-1 none, -2 missing).
- `KEYS` is O(N) on the main thread — never in production. `SCAN cursor [MATCH] [COUNT, default 10, a hint] [TYPE]`; loop until cursor `0`; empty pages and duplicates are normal; keys present throughout are guaranteed. `HSCAN`/`SSCAN`/`ZSCAN` for big collections. Scan every node in Cluster.
- `INFO [section]`: memory, clients, stats (hits, misses, evictions), persistence, replication, keyspace, commandstats. Hit ratio = hits / (hits + misses). `DBSIZE` is O(1).
- `MONITOR` streams all commands — great for debugging, costly and sensitive in production.
- `SLOWLOG GET`, `CLIENT LIST`, `MEMORY USAGE`, `LATENCY DOCTOR`, `redis-cli --bigkeys` for diagnosis.

## Key takeaways {#key-takeaways}

- The key name is your only index, so a consistent, documented naming scheme is part of your data model, not cosmetics.
- Generic key commands are simple but return counts and sentinel values you must handle; check-then-act across commands is a race.
- `KEYS` blocks the single thread for the whole keyspace; `SCAN` does the same job in small steps with weaker but well-defined guarantees.
- Design so that you look keys up by name, and reach for `SCAN` only for maintenance and debugging.
- `INFO` and the slow log are safe, cheap and the first stop in any investigation; `MONITOR` is a sharp tool for short, deliberate use.
