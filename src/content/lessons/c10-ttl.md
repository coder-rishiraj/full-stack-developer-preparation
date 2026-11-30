---
summary: A TTL (time to live) makes Redis delete a key automatically after a set time. You will learn the commands that set, read and remove expiry, which operations keep or silently clear a TTL, how Redis actually removes expired keys (lazily on access and in a background cycle), and why spreading expiry times with jitter prevents load spikes.
difficulty: intermediate
minutes: 50
objectives:
  - Set, read, change and remove expiry with SET EX, EXPIRE, PEXPIRE, EXPIREAT, TTL, PTTL and PERSIST
  - Predict which commands preserve a key's TTL and which clear it
  - Explain the difference between volatile and persistent keys and how it interacts with eviction policies
  - Describe passive and active expiration and their consequences for memory, replicas and notifications
  - Apply TTL jitter to avoid synchronised expiry and the load spikes it causes
---

## Introduction

Some data is only meant to live for a while. A one-time login code is valid for five minutes. A session should end after thirty minutes of inactivity. A cached product page is acceptable if it is up to ten minutes old. A rate-limit counter matters only for the current minute. If your application had to remember to delete every such key at the right time, it would need timers, background jobs and crash recovery for all of them — and any key it forgot would stay in memory forever.

Redis solves this with a **TTL** (time to live): a lifetime you attach to a key. When the lifetime runs out, Redis treats the key as gone and frees its memory, with no application code involved. A key with a TTL is called **volatile**; a key without one is **persistent**.

TTLs do three jobs in a backend system. They **bound staleness** in caches: even if an invalidation is missed, a cached value cannot be wrong for longer than its TTL ([[c10-cache-aside]]). They **model time-limited facts** directly: codes, tokens, locks, rate-limit windows. And they **reclaim memory** from data nobody needs any more. This lesson covers the commands, the rules for when a TTL survives a write, how Redis really deletes expired keys, and the jitter technique that keeps mass expiry from hurting the database.

## Before you start

- **Redis keys and strings** — `SET`, `GET`, `DEL`, `EXISTS`. See [[c10-keys-commands]] and [[c10-strings]].
- **Cache-aside** — why caches tolerate some staleness, and what a miss costs. See [[c10-cache-aside]].
- **Memory limits and eviction** helps for one section; it is summarised where needed. See [[c10-memory-eviction]].

## The intuition

Think of a carton of milk with a best-before date printed on it. The date is fixed when the milk is packed, not counted down by a timer inside the carton. Nobody in the shop checks every carton every second. Instead, two things happen. When a customer picks up a carton and sees the date has passed, it goes in the bin on the spot. And a member of staff walks the aisle every so often, checks a handful of cartons, and bins the expired ones; if many of those were expired, they keep checking.

Redis works the same way. An expiry is stored as an **absolute timestamp** ("this key dies at 14:05:00.000"), not as a countdown. An expired key is removed either when someone touches it (**passive** expiration) or when a periodic background sweep samples it (**active** expiration). The analogy is faithful in one important detail: a carton past its date can sit on the shelf for a while, but no customer will ever be sold it. In Redis, an expired key may still occupy memory briefly, but no command will ever return it.

## How expiry is stored

Every Redis database keeps two tables: the main dictionary mapping keys to values, and an **expires** dictionary mapping each volatile key to its expiry time as a Unix timestamp in milliseconds. A persistent key simply has no entry in the expires table. Setting a TTL adds an entry; `PERSIST` removes it; deleting the key removes both.

Because the expiry is an absolute time, two consequences follow. A TTL keeps counting while Redis is shut down: if a key with ten minutes left is saved to disk and Redis restarts an hour later, the key is already expired when it is loaded. And the server's clock matters: if the system clock jumps forward by an hour, every key with less than an hour left expires at once. Keep server clocks synchronised with NTP and avoid manual clock changes on Redis hosts.

## EXPIRE, PEXPIRE & TTL Commands {#c10-expire-commands}

The **expire commands** are the Redis commands that attach a lifetime to a key, read how much of it is left, change it and remove it. There are two families, one in seconds and one in milliseconds, plus options on `SET` that set the value and the TTL in a single atomic step.

### Setting expiry together with the value

The safest way to create an expiring key is to give the TTL in the same command that writes the value:

```text title="redis-cli (Redis 7.x)"
127.0.0.1:6379> SET otp:42 731904 EX 300
OK
127.0.0.1:6379> TTL otp:42
(integer) 300
127.0.0.1:6379> SET session:abc "{...}" PX 1800000
OK
127.0.0.1:6379> PTTL session:abc
(integer) 1799996
127.0.0.1:6379> SET promo:blackfriday on EXAT 1764547200
OK
```

`EX` takes seconds and `PX` milliseconds, counted from now. `EXAT` and `PXAT` (Redis 6.2+) take an absolute Unix time in seconds or milliseconds, useful when something must end at a known moment such as midnight UTC. `PTTL` shows that time has passed between the two commands (here 4 ms; the exact number depends on timing). The older `SETEX key seconds value` and `PSETEX` commands do the same as `SET ... EX` and still work.

Why not `SET` followed by `EXPIRE`? Because they are two commands. If the client crashes, times out or loses its connection between them, the key exists **without** a TTL and lives forever. For locks this is a classic bug: a lock without expiry is never released if its owner dies ([[c10-setnx-lock]]). One command is atomic; two are not.

### Adding or changing expiry on an existing key

```text title="redis-cli (Redis 7.x)"
127.0.0.1:6379> SET counter 10
OK
127.0.0.1:6379> TTL counter
(integer) -1
127.0.0.1:6379> EXPIRE counter 60
(integer) 1
127.0.0.1:6379> TTL counter
(integer) 60
127.0.0.1:6379> EXPIRE nosuchkey 60
(integer) 0
127.0.0.1:6379> PEXPIRE counter 1500
(integer) 1
127.0.0.1:6379> EXPIREAT counter 1764547200
(integer) 1
127.0.0.1:6379> EXPIRETIME counter
(integer) 1764547200
```

`EXPIRE` returns `1` if it set a TTL and `0` if the key does not exist; it does not create keys. Calling it again replaces the previous TTL — the newest call wins, whether it lengthens or shortens the lifetime. `PEXPIRE` is the millisecond version, `EXPIREAT` / `PEXPIREAT` take absolute times, and `EXPIRETIME` / `PEXPIRETIME` (Redis 7.0+) return the absolute expiry time rather than the remaining seconds.

A TTL of zero or a negative number, or an absolute time in the past, does not leave a key with a "negative" TTL: Redis deletes the key immediately, and the command returns `1`.

### Conditional expiry options (Redis 7.0+)

`EXPIRE` and its relatives accept one option that makes the change conditional:

| Option | Sets the TTL only if… | Typical use |
|---|---|---|
| `NX` | the key has no TTL yet | Start a rate-limit window on the first request only |
| `XX` | the key already has a TTL | Refresh existing sessions without making persistent keys volatile |
| `GT` | the new expiry is later than the current one | Extend, never shorten, a lease |
| `LT` | the new expiry is earlier than the current one | Cap a lifetime, never extend it |

For `GT` and `LT`, a persistent key counts as having an infinite TTL, so `GT` never applies to it and `LT` always does. The `NX` option is the clean fix for a common counter bug: with `INCR key` then `EXPIRE key 60` on every request, the window keeps sliding forward and never resets, whereas `EXPIRE key 60 NX` sets the window only once.

### Reading the remaining time

`TTL` returns seconds left and `PTTL` milliseconds. Both use two special values, and code that reads them must handle both:

| Reply | Meaning |
|---|---|
| positive number | Remaining time |
| `-1` | The key exists but has no expiry (persistent) |
| `-2` | The key does not exist (never existed, deleted, or expired) |

`TTL` rounds to whole seconds, so a key with 400 ms left can show `0` while it still exists; use `PTTL` when precision matters.

### Removing expiry and reading with expiry changes

`PERSIST key` removes the TTL, turning a volatile key into a persistent one; it returns `1` if a TTL was removed. `GETEX` (Redis 6.2+) reads a value and changes its expiry in one atomic step: `GETEX session:abc EX 1800` implements a **sliding expiration**, where every access pushes the end of the session forward, and `GETEX key PERSIST` reads and removes the TTL.

### Field-level expiry for hashes

Expiry normally applies to a whole key. Redis 7.4 added `HEXPIRE`, `HPEXPIRE`, `HTTL`, `HPERSIST` and related commands, which give individual fields of a hash their own TTL. On earlier versions, data that needs its own lifetime must live in its own key ([[c10-hashes]]).

### From Java

With Spring Data Redis, `opsForValue().set(key, value, Duration.ofMinutes(5))` sends `SET key value PX 300000`-style commands atomically (the exact form depends on the driver), `redis.expire(key, Duration)` sends `PEXPIRE`, and `redis.getExpire(key)` returns the remaining seconds with the same `-1` / `-2` conventions. Spring's Redis cache manager applies one TTL per cache name through `RedisCacheConfiguration.entryTtl(...)`.

## Volatile vs Persistent Keys {#c10-volatile-vs-persistent-keys}

A **volatile key** is a key with an expiry set; a **persistent key** is one without. ("Persistent" here means only "does not expire"; it has nothing to do with whether Redis saves data to disk, which is a separate topic, [[c10-persistence]].) The distinction matters for three reasons: some write commands silently turn volatile keys into persistent ones, eviction policies treat the two groups differently, and keys that should be volatile but are not are the most common source of Redis memory leaks.

### Which commands keep a TTL and which clear it

The rule is: **commands that replace the value clear the TTL; commands that modify the value in place keep it.**

```text title="redis-cli (Redis 7.x)"
127.0.0.1:6379> SET views 1 EX 100
OK
127.0.0.1:6379> INCR views
(integer) 2
127.0.0.1:6379> TTL views
(integer) 100
127.0.0.1:6379> SET views 5
OK
127.0.0.1:6379> TTL views
(integer) -1
127.0.0.1:6379> SET views 6 EX 100
OK
127.0.0.1:6379> SET views 7 KEEPTTL
OK
127.0.0.1:6379> TTL views
(integer) 100
```

`INCR` changed the value but kept the TTL. A plain `SET` replaced the value and **discarded** the TTL, so `views` became persistent. `KEEPTTL` (Redis 6.0+) tells `SET` to keep the existing TTL. (The `TTL` replies above assume the commands run within the same second.)

| Keeps the TTL | Clears the TTL |
|---|---|
| `INCR`, `DECR`, `INCRBY`, `APPEND`, `SETRANGE` | `SET` (without `KEEPTTL`), `GETSET` |
| `HSET`, `HDEL`, `LPUSH`, `RPOP`, `SADD`, `ZADD` and other in-place collection changes | Commands that overwrite a destination key, such as `SUNIONSTORE`, `ZUNIONSTORE`, `BITOP` |
| `RENAME` moves the key *with* its TTL to the new name | `PERSIST` (explicitly) |
| | `DEL`, then re-creating the key |

Two details are worth knowing. `RENAME src dst` gives `dst` the TTL of `src`, and drops whatever TTL `dst` had. And a collection whose last element is removed (for example `LPOP` on a one-element list) is deleted together with its TTL; the next `LPUSH` creates a new persistent key.

The practical consequence is a bug pattern you will see in real code: a cache key is written with `SET key value EX 300`, and a later code path refreshes it with plain `SET key newValue`. From then on the key never expires. If you use [[c10-cache-aside]], every write to a cache key should state its TTL.

### Eviction policies and volatility

When Redis reaches its `maxmemory` limit, it applies the configured `maxmemory-policy` ([[c10-memory-eviction]]). Several policies only consider **volatile** keys:

| Policy | Candidates for eviction |
|---|---|
| `noeviction` (default) | None: writes that need memory fail with an `OOM` error |
| `allkeys-lru`, `allkeys-lfu`, `allkeys-random` | Every key |
| `volatile-lru`, `volatile-lfu`, `volatile-random` | Only keys with a TTL |
| `volatile-ttl` | Only keys with a TTL, shortest remaining time first |

The `volatile-*` policies let one Redis instance hold both a cache (volatile keys, safe to evict) and data that must not be evicted (persistent keys, such as a job queue). The catch: if there are no volatile keys left to evict, these policies behave like `noeviction`, and writes start failing. A pure cache usually runs `allkeys-lru` or `allkeys-lfu`; mixing caches and important data in one instance is fragile, and separate instances are often simpler.

### Finding keys that should expire but do not

Unbounded growth is usually persistent keys that were meant to be volatile. `INFO keyspace` shows, per database, the total keys and how many have an expiry:

```text title="redis-cli (Redis 7.x)"
127.0.0.1:6379> INFO keyspace
# Keyspace
db0:keys=1840213,expires=1611002,avg_ttl=287345
```

If `keys` grows while `expires` stays flat, something is writing persistent keys. To find them, iterate with `SCAN` (never `KEYS` in production, since it blocks the server while it walks every key) and check `TTL` per key, sampling a key pattern at a time ([[c10-keyspace-scan]]). Make "every key has an owner and a lifetime, or a documented reason not to" a review rule.

## Passive vs Active Expiration {#c10-expiration-strategies}

**Expiration strategies** are the two mechanisms Redis uses to remove keys whose TTL has passed. **Passive (lazy) expiration** checks a key's expiry when a command accesses it and deletes it on the spot if it is expired. **Active expiration** is a periodic background sweep that samples keys with a TTL and deletes the expired ones it finds. Redis uses both, because neither is enough alone.

### Passive expiration

Every command that looks up a key first checks the expires table. If the expiry is in the past, Redis deletes the key and then proceeds as if it never existed: `GET` returns `nil`, `EXISTS` returns `0`, `TTL` returns `-2`. This is why an expired key is **never visible** to clients, even if its memory has not been reclaimed yet.

The following Java program models this behaviour with a fake clock, so the output is deterministic. It keeps values and expiry times in separate maps, as Redis does, and checks expiry on access:

```java title="TtlStore.java"
import java.util.HashMap;
import java.util.Map;

public class TtlStore {
    private final Map<String, String> data = new HashMap<>();
    private final Map<String, Long> expiresAt = new HashMap<>(); // only volatile keys
    private long now = 0; // fake clock in seconds, so the demo is deterministic

    void set(String k, String v) { data.put(k, v); expiresAt.remove(k); } // SET clears TTL
    void expire(String k, long seconds) { if (data.containsKey(k)) expiresAt.put(k, now + seconds); }

    String get(String k) {
        Long at = expiresAt.get(k);
        if (at != null && at <= now) { // passive expiry: checked on access
            data.remove(k);
            expiresAt.remove(k);
            System.out.println("  (lazily deleted " + k + ")");
        }
        return data.get(k);
    }

    long ttl(String k) {
        get(k); // an expired key must not be reported as existing
        if (!data.containsKey(k)) return -2;
        Long at = expiresAt.get(k);
        return at == null ? -1 : at - now;
    }

    public static void main(String[] args) {
        TtlStore r = new TtlStore();
        r.set("otp:42", "731904");
        r.expire("otp:42", 60);
        r.set("config", "v1");
        System.out.println("t=0   ttl(otp:42)=" + r.ttl("otp:42") + " ttl(config)=" + r.ttl("config"));
        r.now = 59;
        System.out.println("t=59  get(otp:42)=" + r.get("otp:42"));
        r.now = 60;
        System.out.println("t=60  get(otp:42)=" + r.get("otp:42"));
        System.out.println("t=60  ttl(otp:42)=" + r.ttl("otp:42") + " entries=" + r.data.size());
    }
}
```

```output
t=0   ttl(otp:42)=60 ttl(config)=-1
t=59  get(otp:42)=731904
  (lazily deleted otp:42)
t=60  get(otp:42)=null
t=60  ttl(otp:42)=-2 entries=1
```

The code returns the replies Redis gives: `-1` for the persistent `config` key, the value one second before expiry, and at expiry a deletion triggered by the read itself. Note also `set`, which removes any expiry, mirroring how `SET` clears a TTL.

Passive expiration alone has an obvious hole: a key that is **never accessed again** is never checked, so it would stay in memory forever. Millions of expired session keys from users who never came back would fill the server. That is why active expiration exists.

### Active expiration

Redis runs a background task `hz` times per second (default `hz 10`, so every 100 ms). Its expire cycle takes keys from the expires table of each database, deletes those already expired, and decides whether to continue. The classic description, which explains the design well, is: test 20 keys with a TTL, delete the expired ones, and if more than 25% were expired, repeat immediately, because the table probably holds many more. Since Redis 6.0 the cycle walks the expires table incrementally instead of choosing purely random keys, keeps going until the estimated share of expired keys falls to roughly 10%, and its effort can be raised with `active-expire-effort` (1 to 10, default 1). In every version, the cycle has a CPU time budget so that cleaning up never stalls normal command processing for long; a short "fast" cycle also runs between event-loop iterations.

The result is a statistical guarantee: at any moment, the fraction of memory held by expired-but-not-yet-deleted keys stays small, without Redis keeping a sorted timer for every key. Exact timers would cost memory and CPU for each of possibly millions of keys; sampling costs a bounded amount of work per cycle.

```mermaid title="Two ways an expired key is removed"
flowchart TD
  A["Key's expiry time passes"] --> B{"Is the key accessed?"}
  B -->|"yes"| C["Command checks expires table"]
  C --> D["Delete key, reply as if missing"]
  B -->|"no"| E["Background cycle (hz times a second)"]
  E --> F{"Sampled and expired?"}
  F -->|"yes"| D
  F -->|"not yet sampled"| E
```

### Consequences you can observe

**Memory is freed a little after expiry, not exactly at it.** `INFO stats` shows `expired_keys` (keys removed by either mechanism) and, in recent versions, `expired_stale_perc`, an estimate of the share of keys that are expired but not yet deleted. If many keys expire at once, memory falls over several cycles rather than instantly.

**Expired-key events can be late.** If you enable keyspace notifications for expiry (`notify-keyspace-events Ex`), the `expired` event is published when Redis *deletes* the key, which happens on access or when the sweep finds it, not at the exact expiry time. Do not build precise timers on these events; use a sorted set of due times instead ([[c10-sorted-sets]]).

**Replicas do not expire keys on their own.** To keep replicas consistent, the primary deletes the expired key and sends a `DEL` to its replicas and its append-only file. Until that `DEL` arrives, a replica still stores the key, but since Redis 3.2 it answers reads as if the key were gone, by checking the expiry time itself. A replica's clock, lag and the primary's sweep therefore all influence when memory is freed on replicas ([[c10-replication]]).

**Persistence files skip expired keys.** When a primary loads an RDB snapshot, keys already expired are not loaded. In the append-only file (AOF), an expiry becomes an explicit `DEL` record, and relative TTLs are written as absolute times (`PEXPIREAT`), so replaying the file later does not extend lifetimes.

**Deleting large expired keys costs time.** Freeing a collection with millions of elements is O(n). Setting `lazyfree-lazy-expire yes` makes Redis free the memory of expired keys in a background thread, as `UNLINK` does for explicit deletes. Its default has differed between versions, so check your `redis.conf` rather than assuming.

> [!NOTE] Expired is invisible, not instantly gone
> Correctness never depends on when the memory is reclaimed: no command returns an expired key. What the timing affects is memory use, notification timing and replica memory.

## TTL Jitter to Avoid Synchronized Expiry {#c10-ttl-jitter}

**TTL jitter** means adding a small random amount to each key's TTL, so that keys written at the same moment do not all expire at the same moment. Without it, a batch of cache entries created together — by a deploy, a cache warm-up job, a nightly import, or a traffic spike — expires together, and every one of those keys misses at once. The database then receives a burst of rebuild queries, the multi-key form of a cache stampede ([[c10-stampede]]).

### Seeing the effect

The program below creates 10,000 keys at time 0, first with a fixed 300-second TTL, then with a TTL drawn uniformly from 270 to 330 seconds (300 ± 10%), and reports the largest number of keys that expire in any single second. The random generator uses a fixed seed so the output is repeatable.

```java title="JitterDemo.java"
import java.util.Random;

public class JitterDemo {
    public static void main(String[] args) {
        int keys = 10_000, baseTtl = 300;
        Random rnd = new Random(42); // fixed seed so the output is repeatable
        int[] fixed = new int[400], jittered = new int[400];
        for (int i = 0; i < keys; i++) {
            fixed[baseTtl]++; // every key written at t=0 expires at t=300
            // spread expiry over 270..330 seconds (base plus or minus 10%)
            int ttl = baseTtl - 30 + rnd.nextInt(61);
            jittered[ttl]++;
        }
        System.out.println("worst second, fixed TTL:    " + max(fixed) + " expiries");
        System.out.println("worst second, jittered TTL: " + max(jittered) + " expiries");
    }

    static int max(int[] a) {
        int m = 0;
        for (int v : a) m = Math.max(m, v);
        return m;
    }
}
```

```output
worst second, fixed TTL:    10000 expiries
worst second, jittered TTL: 182 expiries
```

With a fixed TTL, all 10,000 keys expire in the same second. With ±10% jitter they spread over 61 seconds, about 164 per second on average (182 in the busiest second for this seed). If each expiry causes one database query when the key is next requested, the database sees a gentle rise instead of a wall.

### Choosing the amount

Jitter is usually expressed as a percentage of the base TTL. Around 5–20% is common: enough to spread a batch over a meaningful window, small enough that staleness stays near the intended value. The arithmetic is simple: spreading N keys uniformly over a window of W seconds gives about N / W expiries per second, so pick W from the rebuild rate your database can absorb. Whether jitter is added only upward (`base + random(0, j)`) or both ways (`base ± j`) matters when the base TTL is a hard limit; if data must never be older than five minutes, jitter downward only.

```java title="Jittered TTL with Spring Data Redis (fragment)"
long base = 300;
long jitter = ThreadLocalRandom.current().nextLong(-30, 31); // 300 ± 30 seconds
redis.opsForValue().set(key, value, Duration.ofSeconds(base + jitter));
```

`ThreadLocalRandom` avoids contention on a shared `Random` in a multithreaded service. For Spring's cache abstraction, where `entryTtl` is one fixed value per cache, Spring Data Redis 3.2 added a `RedisCacheWriter.TtlFunction` that computes a TTL per entry, which is where jitter can be applied.

### What jitter does not solve

Jitter spreads expiry *across many keys*. It does nothing for a single hot key: when that one key expires, all its concurrent readers still miss together. That case needs request coalescing, a rebuild lock, stale-while-revalidate or early refresh ([[c10-stampede]]). Jitter also does not help when keys are written at random times already, such as cache entries created on demand by organic traffic; their expiries are naturally spread. It matters most for **bulk writes**: warm-ups, imports, cache rebuilds after an outage, and keys created in response to a single event.

## In real systems

TTL choices in production follow the data's meaning. One-time codes and password-reset tokens get short, fixed TTLs (minutes) set atomically with `SET ... EX`. Sessions use sliding expiration with `GETEX` or `EXPIRE` on access, often with an absolute maximum lifetime stored inside the session ([[c10-session-store]]). Cache entries get TTLs from the staleness the business accepts, with jitter, and invalidation on writes. Rate-limit counters use `INCR` plus `EXPIRE ... NX` so the window starts on the first request ([[c10-fixed-window]]). Locks always carry a TTL longer than the expected work but short enough that a crashed owner frees the lock quickly ([[c10-distributed-locks]]).

Operationally, teams watch `INFO keyspace` (keys versus keys with expiry), `expired_keys` and `evicted_keys` in `INFO stats`, and memory against `maxmemory`. A rising `evicted_keys` count on a cache means TTLs are longer than memory allows, or that keys without TTLs are crowding out the cache.

## Trade-offs and alternatives

TTLs give automatic cleanup, a hard bound on staleness, and memory reclamation without application timers. Their limits are worth stating plainly. A TTL is not an invalidation mechanism: data that changes must still be invalidated on write, or readers see old data until expiry ([[c10-invalidation]]). A short TTL means fresher data but more misses and more database load; a long TTL means fewer misses but longer staleness after a missed invalidation. Expiry timing is approximate for memory reclamation and notifications. And when memory runs out before TTLs do, eviction policies, not TTLs, decide what goes.

## Common mistakes

**`SET` then `EXPIRE` as two commands.** A crash between them leaves a key that never expires. Use `SET key value EX seconds`.

**Overwriting a key with plain `SET` and losing its TTL.** The key silently becomes persistent. Pass the TTL on every write, or use `KEEPTTL`.

**Calling `EXPIRE` on every increment of a window counter.** The window keeps moving and never resets. Use `EXPIRE key seconds NX` (Redis 7.0+) or set the TTL only when `INCR` returns `1`.

**Treating `-1` and `-2` the same.** `-1` means the key exists forever, often a bug worth alerting on; `-2` means it does not exist.

**Expecting exact expiry callbacks.** Expired-key notifications fire when the key is deleted, which may be later than its expiry time.

**Using `volatile-lru` with no volatile keys.** The policy finds nothing to evict and writes fail with `OOM`. Use an `allkeys-*` policy for pure caches.

**Writing a whole batch with one TTL.** Thousands of keys expire in the same second. Add jitter.

## Interview perspective

**"How does Redis expire keys?"** Expiry is stored as an absolute timestamp in a separate expires table. Keys are removed lazily when accessed and by a periodic sampling cycle that keeps working while it finds many expired keys. Expired keys are never returned; memory is reclaimed shortly afterwards.

**"What does `TTL` return?"** Seconds left, `-1` for a key without expiry, `-2` for a missing key.

**"Why might a key that should expire live forever?"** It was overwritten with a plain `SET`, or created by `SET` followed by a failed `EXPIRE`, or re-created after being emptied. Strong answers name `KEEPTTL` and `SET ... EX`.

**"How do replicas handle expiry?"** The primary deletes and propagates `DEL`; replicas report logically expired keys as missing but do not delete them themselves.

**"Why add jitter to TTLs?"** To spread the expiry of keys written together so their misses do not hit the database at once; it does not fix a single hot key, which needs coalescing or early refresh.

## Practice

1. Write the commands for a fixed-window limiter allowing 100 requests per user per minute, so the window starts on the first request and is never extended by later ones.
2. A session must expire after 30 minutes of inactivity but never last more than 12 hours in total. Design the keys and commands.
3. Given `SET a 1 EX 100`, then `RENAME a b`, then `SET b 2`, what does `TTL b` return and why?
4. Change `JitterDemo` to jitter only upward (300 to 330 seconds) and predict the worst-second count before running it.

```quiz
Q: A key was created with SET k v EX 600. Later, code runs SET k v2. What does TTL k return?
- [ ] The remaining time from the original 600 seconds
- [x] -1, because a plain SET replaces the value and clears the TTL
- [ ] -2, because the key was deleted
- [ ] 600, because SET restarts the TTL
> Commands that replace a value discard its expiry, so the key becomes persistent and `TTL` returns -1. To keep the old TTL, use `SET k v2 KEEPTTL`; to give it a new one, pass `EX` again. In-place commands such as `INCR` would have kept the TTL.
```

```quiz
Q: Why does Redis need active expiration in addition to passive expiration?
- [ ] Passive expiration can return expired values to clients
- [x] Keys that are never accessed again would otherwise stay in memory indefinitely
- [ ] Passive expiration does not work on replicas
- [ ] Active expiration makes keys expire at exactly the right millisecond
> Passive expiration only runs when a command touches a key, so abandoned keys would never be removed. The active cycle samples volatile keys in the background to reclaim that memory. Neither mechanism ever exposes an expired value, and active expiration is approximate, not exact.
```

```quiz
Q: A rate limiter runs INCR key then EXPIRE key 60 on every request. Users complain the limit never resets during steady traffic. What is the fix?
- [ ] Use PEXPIRE instead of EXPIRE
- [ ] Call PERSIST after each request
- [x] Use EXPIRE key 60 NX so the TTL is set only when the key has none
- [ ] Use SET key 0 before every INCR
> Each `EXPIRE` replaces the previous TTL, pushing the window's end forward on every request, so under steady traffic the key never expires. The `NX` option (Redis 7.0+) sets the TTL only once, at the start of the window. Resetting with `SET` would discard the count.
```

```quiz
Q: 50,000 cache keys are written by a warm-up job at 09:00 with a TTL of exactly one hour. What happens at 10:00, and what helps?
- [ ] Nothing, because Redis expires keys lazily
- [x] All keys expire together and their next reads hit the database at once; adding random jitter to each TTL spreads the misses
- [ ] Redis rejects the expirations because too many keys share a timestamp
- [ ] The keys become persistent
> Synchronised expiry turns into synchronised misses, a stampede across many keys. Giving each key a TTL of, say, 60 minutes plus or minus 6 spreads the expiries over twelve minutes. Lazy expiration does not prevent the misses, because a read of an expired key still finds nothing.
```

## Quick revision {#quick-revision}

- A **TTL** is stored as an absolute expiry time (Unix ms) in a per-database expires table; keys with one are **volatile**, keys without are **persistent**.
- Set with the value atomically: `SET k v EX s | PX ms | EXAT t | PXAT t`. Avoid `SET` + `EXPIRE` (crash leaves a forever key).
- `EXPIRE` / `PEXPIRE` / `EXPIREAT` / `PEXPIREAT`; returns 1 if set, 0 if key missing; latest call wins; non-positive TTL deletes the key.
- Redis 7.0: `NX`, `XX`, `GT`, `LT` options; `EXPIRETIME`. `TTL` / `PTTL`: positive = remaining, `-1` = no expiry, `-2` = missing. `PERSIST` removes; `GETEX` reads and changes expiry (sliding sessions). Redis 7.4: `HEXPIRE` per hash field.
- Replacing commands (`SET`, `GETSET`, `*STORE` destinations) clear TTL; in-place changes (`INCR`, `HSET`, `LPUSH`) keep it; `KEEPTTL` preserves on `SET`; `RENAME` carries the TTL.
- Eviction: `volatile-*` policies only evict keys with TTL and behave like `noeviction` when none exist; pure caches use `allkeys-lru`/`lfu`.
- **Passive** expiry deletes on access; **active** expiry runs `hz` times a second, sampling volatile keys and repeating while many are expired, within a CPU budget.
- Expired keys are never returned; memory, `expired` notifications and replica cleanup lag slightly. Replicas wait for the primary's `DEL`; AOF records absolute expiry and `DEL`s.
- **Jitter**: add random 5–20% to TTLs of keys written together so expiries (and misses) spread over a window; does not fix a single hot key.

## Key takeaways {#key-takeaways}

- A TTL bounds how long a key lives and is the safety net for every cache entry, lock and time-limited token.
- Always set the TTL in the same command as the value, and remember that a plain `SET` silently removes it.
- `TTL` replies of `-1` and `-2` mean different things: no expiry versus no key.
- Redis removes expired keys lazily on access and statistically in the background; clients never see them, but memory is reclaimed slightly later.
- Keys written together should not expire together; jitter spreads the misses that follow.
