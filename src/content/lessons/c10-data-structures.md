---
summary: Redis is not a plain key-value store of strings; each key holds a typed data structure with its own atomic commands. You will learn the core types (strings, hashes, lists, sets, sorted sets, HyperLogLog, bitmaps and bitfields), how Redis stores them in memory, and how to pick the one whose commands match your access pattern.
difficulty: intermediate
minutes: 70
objectives:
  - Explain what each core Redis type stores and which commands operate on it atomically
  - Predict the time complexity of common commands and spot the ones that are O(n) on large keys
  - Describe the compact (listpack, intset) and full encodings and when Redis converts between them
  - Choose a data structure for counters, objects, queues, uniqueness, rankings, cardinality and flags
  - Debug WRONGTYPE errors, unbounded collections and big keys in a running Redis
---

## Introduction

Imagine you store a user's shopping cart in Redis as a JSON string under the key `cart:42`. To add one item, your service must `GET` the whole JSON, parse it, add the item, serialise it and `SET` it back. If two requests do this at the same moment, one of them overwrites the other's change and an item silently disappears. The data store was fast; the *data model* was wrong.

Redis avoids this by making every value a **typed data structure** that the server itself understands. A cart can be a **hash** whose fields are product codes and whose values are quantities. Adding an item is then one command, `HINCRBY cart:42 sku-17 1`, which the server executes atomically: no read-modify-write round trip, no lost update.

That is the central idea of this lesson. Redis offers strings, hashes, lists, sets, sorted sets, HyperLogLog, bitmaps, bitfields, streams and geospatial indexes. Each comes with commands that run *inside* the server, in a single step, with known time complexity. Choosing a structure is really choosing which operations become cheap and atomic. Backend engineers use these types for caches, counters, rate limiters, sessions, leaderboards, job queues and analytics, and interviewers expect you to know why a sorted set beats a string for a leaderboard.

Streams and geospatial indexes are covered elsewhere ([[c10-streams]]); this lesson teaches the eight core structures listed in the module and closes with a guide to choosing between them.

## Before you start

- **What Redis is** — an in-memory server that clients talk to over the network. See [[c10-what-is-redis]].
- **Keys and basic commands** — `SET`, `GET`, `DEL`, `EXISTS`, `TYPE`, key naming. See [[c10-keys-commands]] and [[c10-key-naming]].
- **The single-threaded command loop** — Redis executes one command at a time, which is why every single command is atomic. See [[c10-single-threaded-event-loop]].
- **Big-O notation** — reading O(1), O(log n), O(n). See [[a1-big-o]].

## The intuition

Think of Redis as a warehouse where every shelf (key) has a label and holds one kind of container. One shelf has a single box (a string). Another has a filing cabinet with labelled drawers (a hash). Another has a conveyor belt you can load and unload at either end (a list), a bag where duplicates are thrown away (a set), or a ranked podium where each entry carries a score (a sorted set).

The warehouse staff only do one job at a time, but every job is something they know how to do *on that container*: "open drawer `sku-17` and add one", "take the item off the left end of the belt", "tell me who is in positions 1 to 10 on the podium". You never carry the cabinet home to edit it.

The analogy stops in one place: a shelf's container type is fixed by the first write. If you ask the staff to push onto a belt but the shelf holds a filing cabinet, they refuse with a `WRONGTYPE` error. They do not convert it for you.

```text title="redis-cli (Redis 7.x)"
127.0.0.1:6379> HSET cart:42 sku-17 1
(integer) 1
127.0.0.1:6379> TYPE cart:42
hash
127.0.0.1:6379> LPUSH cart:42 sku-99
(error) WRONGTYPE Operation against a key holding the wrong kind of value
```

Redis was not run while writing this lesson; the `redis-cli` transcripts show replies as documented for Redis 7.x.

## How Redis stores types internally

Every key points to a Redis object that records two things: the **type** (what `TYPE` reports: string, hash, list, set, zset, stream) and the **encoding** (how the bytes are actually laid out, reported by `OBJECT ENCODING`). One type can have several encodings, and Redis switches between them on its own.

The pattern is the same for every collection. While a collection is small, Redis stores it in a **listpack**: one contiguous block of memory holding the elements back to back. Searching a listpack is a linear scan, but for a few dozen short elements that scan is faster than following pointers and uses far less memory, because there are no per-element pointers or hash-table buckets. Once the collection crosses a size threshold (a number of entries or a maximum element length, both configurable), Redis converts it to a full structure — a hash table, a skip list, a quicklist — with the expected O(1) or O(log n) behaviour. Conversion is one-way: a collection that grew large stays in the full encoding even if you delete most of it.

| Type | Small encoding | Large encoding | Default threshold (Redis 7.x) |
|---|---|---|---|
| String | `int`, `embstr` | `raw` | `embstr` up to 44 bytes |
| Hash | `listpack` | `hashtable` | 128 fields, 64-byte values |
| List | `listpack` | `quicklist` (linked list of listpacks) | about 8 KB per node |
| Set | `intset` (all integers) or `listpack` | `hashtable` | 512 integers; 128 members, 64 bytes |
| Sorted set | `listpack` | `skiplist` + hash table | 128 members, 64 bytes |

Two version notes. Redis 7.0 replaced the older `ziplist` encoding with `listpack`, so older articles and config files say `hash-max-ziplist-entries`; the old names are still accepted as aliases. The `listpack` encoding for small non-integer *sets* arrived in Redis 7.2.

Why should an application developer care? Because memory is the main cost of Redis, and the difference between encodings is large: a million small hashes in listpack form can use several times less memory than the same data as hash tables. This is why people split one huge hash into many small ones, and why a field value longer than 64 bytes can suddenly increase memory use for that key.

## Strings {#c10-strings}

A Redis **string** is the simplest type: one key maps to one value, a sequence of bytes up to 512 MB long. "String" is a misleading name, because the bytes can be anything — UTF-8 text, a JSON document, a serialised Java object, a JPEG, or a number stored as text. Redis is **binary safe**: it never interprets the bytes unless you use a command that asks it to.

### The basic commands

```text title="redis-cli (Redis 7.x)"
127.0.0.1:6379> SET user:42:name "Asha"
OK
127.0.0.1:6379> GET user:42:name
"Asha"
127.0.0.1:6379> SET session:abc "{...}" EX 1800
OK
127.0.0.1:6379> SET lock:order:9 worker-1 NX EX 30
OK
127.0.0.1:6379> SET lock:order:9 worker-2 NX EX 30
(nil)
127.0.0.1:6379> GET missing
(nil)
```

`SET` takes options that make it far more than an assignment. `EX seconds` / `PX milliseconds` attach an expiry in the same atomic step (see [[c10-ttl]]). `NX` writes only if the key does not exist, and `XX` only if it does. The fourth line shows why that matters: two workers race to set the same lock key, and exactly one gets `OK` while the other gets `(nil)`. That one command is the basis of simple Redis locks ([[c10-setnx-lock]]). `SET ... GET` (Redis 6.2+) returns the old value while writing the new one, and `GETDEL` and `GETEX` read and delete, or read and change the expiry, atomically.

### Strings as numbers

If a string holds the text form of a 64-bit signed integer, the `INCR` family treats it as a number:

```text title="redis-cli (Redis 7.x)"
127.0.0.1:6379> INCR page:home:views
(integer) 1
127.0.0.1:6379> INCRBY page:home:views 10
(integer) 11
127.0.0.1:6379> DECR page:home:views
(integer) 10
127.0.0.1:6379> INCRBYFLOAT price:sku-17 0.5
"0.5"
127.0.0.1:6379> SET name "Asha"
OK
127.0.0.1:6379> INCR name
(error) ERR value is not an integer or out of range
```

`INCR` on a missing key treats it as `0`, so the first call returns `1`. The important property is **atomicity**. If a thousand application threads run `INCR` concurrently, Redis executes the commands one after another, and the counter ends at exactly 1,000. Compare that with `GET` followed by `SET value+1` from the application: two threads can both read `10` and both write `11`, losing an increment. This is why counters, rate limiters ([[c10-fixed-window]]) and ID generators use `INCR`.

Internally, a value that fits in a `long` is stored with the `int` encoding (no string buffer at all), short strings up to 44 bytes use `embstr` (the object header and bytes in a single allocation), and anything longer uses `raw`, a separately allocated Simple Dynamic String (SDS) that tracks its length so that `STRLEN` is O(1) and the bytes can contain zeros.

### Partial operations and batching

`APPEND`, `GETRANGE`, `SETRANGE` and `STRLEN` work on parts of the value. `MSET` and `MGET` set or read several keys in one round trip, which matters more than you might expect: at 0.5 ms network latency, 100 separate `GET`s cost 50 ms of waiting, while one `MGET` of 100 keys costs one round trip.

### When a string is the right choice and when it is not

Strings are the right structure for a cached blob that is always read and written whole (a rendered page, a serialised DTO), for counters, for flags, and for lock values. They are the wrong structure for an object whose individual fields change independently, because every field update rewrites the entire value and races with other writers. That is the job of a hash.

> [!MISTAKE] Caching huge values as one string
> A 5 MB JSON string means every read moves 5 MB over the network and every write blocks the single command thread while it copies. Cache the smaller, derived view the caller needs, or split the data across keys. Values above roughly 100 KB deserve a second look.

## Hashes {#c10-hashes}

A **hash** is a key whose value is a map from field names to string values — like a small `Map<String, String>` stored in Redis. It is the natural shape for an object: a user profile, a product's attributes, a shopping cart (product code to quantity), or a set of per-feature settings.

```text title="redis-cli (Redis 7.x)"
127.0.0.1:6379> HSET user:42 name "Asha" plan "pro" logins 0
(integer) 3
127.0.0.1:6379> HGET user:42 plan
"pro"
127.0.0.1:6379> HINCRBY user:42 logins 1
(integer) 1
127.0.0.1:6379> HMGET user:42 name missing
1) "Asha"
2) (nil)
127.0.0.1:6379> HSET user:42 plan "team"
(integer) 0
127.0.0.1:6379> HGETALL user:42
1) "name"
2) "Asha"
3) "plan"
4) "team"
5) "logins"
6) "1"
```

`HSET` returns the number of *new* fields created, which is why changing `plan` returns `0`. Values are strings, so `logins` comes back as `"1"`; there are no nested hashes or typed values. `HINCRBY` and `HINCRBYFLOAT` increment a single field atomically, which makes a hash a convenient group of related counters. Other useful commands are `HDEL`, `HEXISTS`, `HLEN`, `HKEYS`, `HVALS`, and `HSETNX` (set a field only if it is absent).

### Why use a hash instead of a JSON string

There are three reasons, and they are worth stating precisely in an interview.

1. **Partial updates are atomic.** Changing one field is one command that touches one field. Two services that update different fields of the same object cannot overwrite each other, which they can with read-modify-write of a JSON string.
2. **Partial reads are cheap.** `HGET user:42 plan` transfers only that value instead of the whole document.
3. **Small hashes are memory-efficient.** A hash with up to 128 fields whose values are at most 64 bytes is stored as a listpack, with no per-field pointers.

The trade-off is that a hash is flat. If your object has nested lists or maps, you either flatten it into field names such as `address.city`, store the nested part as a JSON string inside one field, or use a JSON module such as RedisJSON (included in Redis Stack and in Redis 8). A JSON string is also fine when the object is always read and replaced whole.

### Expiry belongs to the key, mostly

A key's TTL applies to the whole hash: when `user:42` expires, every field goes with it. You cannot normally give one field its own lifetime. Redis 7.4 added per-field expiry commands (`HEXPIRE`, `HPEXPIRE`, `HTTL`, `HPERSIST`), so on 7.4+ a field such as a one-time code inside a session hash can expire on its own. On older versions, give short-lived data its own key.

### Big hashes and iteration

`HGETALL`, `HKEYS` and `HVALS` are O(n) in the number of fields. On a hash with a million fields, one `HGETALL` blocks the server for a noticeable time and produces a huge reply. Iterate large hashes with `HSCAN`, which returns a page of fields and a cursor. A classic memory trick is **hash bucketing**: instead of a million string keys `user:1:email` … `user:1000000:email`, store them in hashes of about 100 fields each (`emails:0` holds users 0–99, and so on), so each bucket stays in the compact listpack encoding.

```java title="CartService.java (fragment, Spring Data Redis)"
// HashOperations maps directly onto HSET / HINCRBY / HGETALL
HashOperations<String, String, String> ops = redis.opsForHash();
String key = "cart:" + userId;
ops.increment(key, sku, 1);                    // HINCRBY cart:42 sku-17 1
Map<String, String> lines = ops.entries(key);  // HGETALL cart:42
redis.expire(key, Duration.ofDays(7));         // the whole cart expires together
```

This fragment assumes a `StringRedisTemplate redis` injected by Spring Boot; it is not a standalone program.

## Lists {#c10-lists}

A Redis **list** is an ordered sequence of strings that you can push to and pop from at both ends. Order is insertion order, duplicates are allowed, and elements are addressed by index (`0` is the head, `-1` the tail). Lists are the structure for queues, stacks, "most recent N" timelines and simple work distribution.

```text title="redis-cli (Redis 7.x)"
127.0.0.1:6379> RPUSH jobs "email:1" "email:2" "email:3"
(integer) 3
127.0.0.1:6379> LPOP jobs
"email:1"
127.0.0.1:6379> LPUSH recent:42 "post:9" "post:8" "post:7"
(integer) 3
127.0.0.1:6379> LRANGE recent:42 0 -1
1) "post:7"
2) "post:8"
3) "post:9"
127.0.0.1:6379> LTRIM recent:42 0 1
OK
127.0.0.1:6379> LRANGE recent:42 0 -1
1) "post:7"
2) "post:8"
```

`RPUSH` then `LPOP` gives a FIFO queue; `LPUSH` then `LPOP` gives a stack. Notice that `LPUSH` with several values pushes them one at a time onto the head, so the last value ends up first. The `LPUSH` + `LTRIM` pair is the standard **capped list**: push the newest item, then trim to the newest N, so a "recent activity" list never grows without bound.

### Complexity: ends are cheap, the middle is not

Internally a list is a **quicklist**: a doubly linked list of listpack nodes, each holding several elements (by default up to about 8 KB per node; very small lists are a single listpack). Pushing or popping at either end touches only the first or last node, so `LPUSH`, `RPUSH`, `LPOP`, `RPOP` are O(1). Anything that has to walk to a position is O(n): `LINDEX`, `LSET`, `LINSERT`, `LREM`, and `LRANGE` costs O(S + N) where S is the start offset and N the number of elements returned. Reading the first ten items of a huge list is cheap; reading items 5,000,000 to 5,000,010 is not.

### Blocking pops and reliable queues

A worker that polls an empty queue in a loop wastes CPU and network. `BLPOP` and `BRPOP` instead **block** the client connection until an element arrives or a timeout passes:

```text title="redis-cli (Redis 7.x), worker connection"
127.0.0.1:6379> BRPOP jobs 5
1) "jobs"
2) "email:2"
```

The reply names the list (because you may wait on several) and the element. If nothing arrives within five seconds, the reply is `(nil)`; a timeout of `0` waits forever.

A plain pop has a reliability gap: once `BRPOP` returns, the job exists only in the worker's memory. If the worker crashes before finishing, the job is lost. The fix is `LMOVE` / `BLMOVE` (Redis 6.2+, replacing the older `RPOPLPUSH`), which atomically moves the element into a per-worker "processing" list. The worker removes it with `LREM` after finishing, and a reaper process moves stuck items back. This is the **reliable queue** pattern, and its complexity is why [[c10-job-queues]] and [[c10-streams]] exist: streams give consumer groups, acknowledgements and redelivery out of the box.

> [!WARNING] Lists are not a durable event log
> A popped element is gone, so a list cannot be replayed and cannot serve several independent consumer groups. If you need replay, ordering per partition and long retention, use Redis Streams or Kafka; and remember that durability also depends on persistence settings ([[c10-persistence]]).

## Sets {#c10-sets}

A **set** is an unordered collection of unique strings. Adding a member that is already present does nothing. Sets answer "is X in the group?" in O(1) and combine groups with set algebra. Typical uses are tags on an article, the IDs of users who liked a post, the users currently online, and de-duplicating events.

```text title="redis-cli (Redis 7.x)"
127.0.0.1:6379> SADD post:7:likes 42 51 42 63
(integer) 3
127.0.0.1:6379> SISMEMBER post:7:likes 51
(integer) 1
127.0.0.1:6379> SCARD post:7:likes
(integer) 3
127.0.0.1:6379> SADD user:42:follows 51 99
(integer) 2
127.0.0.1:6379> SADD user:63:follows 51 77
(integer) 2
127.0.0.1:6379> SINTER user:42:follows user:63:follows
1) "51"
```

`SADD` returns how many members were *new*: four arguments but `42` was repeated, so the answer is `3`. That return value is useful by itself: "add this event ID; if the reply is `0`, I have already processed it" is a one-command idempotency check ([[c10-deduplication]]). `SISMEMBER` returns `1` or `0`; `SMISMEMBER` (6.2+) checks several members at once.

### Set algebra

`SINTER`, `SUNION` and `SDIFF` compute intersections ("mutual friends"), unions ("everyone in any of these groups") and differences ("followers of A who do not follow B"). The `...STORE` variants write the result to a new key, and `SINTERCARD` (7.0+) returns just the size of the intersection, optionally stopping at a `LIMIT`. These are convenient but not free: `SINTER` costs roughly O(N × M) where N is the size of the smallest set and M the number of sets, and `SUNION`/`SDIFF` are linear in the total size of the inputs. Running them over sets with millions of members on a busy server blocks everything else for that time.

`SRANDMEMBER` returns random members without removing them and `SPOP` removes and returns random members, which is handy for raffles or sampling. `SMEMBERS` returns everything and is O(n); use `SSCAN` for large sets.

### Encodings

A set whose members are all integers and which has at most 512 members uses an **intset**, a sorted array of integers searched with binary search. Since Redis 7.2, small sets of non-integer strings (up to 128 members of up to 64 bytes) use a listpack. Larger sets use a hash table with no values, which is what gives O(1) membership. The consequence: a set of a million user IDs costs real memory — tens of megabytes — and if you only need the *count* of distinct members, HyperLogLog does it in 12 KB.

## Sorted Sets {#c10-sorted-sets}

A **sorted set** (type `zset`) is a set in which every member carries a floating-point **score**, and members are kept ordered by score. Members are unique; scores need not be. When two members have the same score, Redis orders them lexicographically by member name. This is the structure behind leaderboards, priority queues, delayed-job schedulers, time-ordered indexes and sliding-window rate limiters.

```text title="redis-cli (Redis 7.x)"
127.0.0.1:6379> ZADD board 1200 alice 950 bob 1430 chen
(integer) 3
127.0.0.1:6379> ZINCRBY board 300 bob
"1250"
127.0.0.1:6379> ZRANGE board 0 -1 REV WITHSCORES
1) "chen"
2) "1430"
3) "bob"
4) "1250"
5) "alice"
6) "1200"
127.0.0.1:6379> ZREVRANK board alice
(integer) 2
127.0.0.1:6379> ZSCORE board chen
"1430"
127.0.0.1:6379> ZRANGE board 1000 1300 BYSCORE
1) "alice"
2) "bob"
```

Walk through it. `ZADD` inserts three members with scores. `ZINCRBY` adds to bob's score atomically and moves him in the ordering. `ZRANGE ... REV` returns members from highest to lowest score, the leaderboard view; `ZREVRANK` gives alice's 0-based position counted from the top, so `2` means third place. `BYSCORE` switches `ZRANGE` from index ranges to score ranges. Since Redis 6.2, `ZRANGE` with `BYSCORE`, `BYLEX`, `REV` and `LIMIT` replaces the older `ZRANGEBYSCORE` and `ZREVRANGE` commands, which still work.

### Why it is fast: skip list plus hash table

A large sorted set is stored as two structures that share the members. A **hash table** maps member to score, so `ZSCORE` is O(1). A **skip list** keeps members ordered by (score, member): a linked list with extra "express lane" pointers at random heights, so that finding a position takes O(log n) on average. Each skip-list node also records how many elements its forward pointers jump over, which lets Redis compute a member's rank while walking, so `ZRANK` is O(log n) instead of O(n). As a result:

| Operation | Command | Cost |
|---|---|---|
| Add or update a member | `ZADD`, `ZINCRBY` | O(log n) |
| Score of a member | `ZSCORE` | O(1) |
| Rank of a member | `ZRANK`, `ZREVRANK` | O(log n) |
| Top k | `ZRANGE key 0 k-1 REV` | O(log n + k) |
| Members in a score range | `ZRANGE key min max BYSCORE` | O(log n + m) |
| Remove a score range | `ZREMRANGEBYSCORE` | O(log n + m) |

Small sorted sets (up to 128 members, members up to 64 bytes) are stored as a listpack sorted by score instead, which is slower in theory but faster and smaller in practice at that size.

### ZADD options

`ZADD` accepts flags that turn a write into a conditional update: `NX` adds only new members, `XX` updates only existing ones, `GT` / `LT` (6.2+) update only when the new score is greater / less than the current one, and `CH` makes the reply count changed members rather than only added ones. `ZADD board GT 1500 alice` therefore means "record alice's best score": it never lowers a high score, and it is one atomic command instead of a read-compare-write.

### Patterns built on scores

The score is any number you choose, which is what makes sorted sets so versatile. Use a timestamp as the score and you get a **delayed queue**: `ZADD delayed <runAtMillis> job:9`, and a poller runs `ZRANGE delayed -inf <now> BYSCORE LIMIT 0 100` to fetch due jobs (claiming each with `ZREM`, whose reply of `1` tells you that you won the race). Use the request time as the score and you get a **sliding-window rate limiter**: add the request, `ZREMRANGEBYSCORE` everything older than the window, `ZCARD` to count ([[c10-sliding-window-redis]]). Use a points total and you get a **leaderboard** ([[c10-leaderboards]]).

Scores are IEEE 754 double-precision floats, so integers are exact only up to 2^53. Packing two values into one score, such as points and a tie-breaking timestamp, works only while the combined number stays under that limit.

> [!INTERVIEW] "Design a top-100 leaderboard for ten million players"
> A sorted set keyed by game or season: `ZINCRBY` on each score event (O(log n)), `ZRANGE ... 0 99 REV WITHSCORES` for the board, `ZREVRANK` for "your position". Strong answers mention memory (ten million members is on the order of a gigabyte), ties (same score, ordered by member name unless you encode a tie-breaker), and sharding the board by region or time period if one key becomes a hot spot.

## HyperLogLog {#c10-hyperloglog}

**HyperLogLog** (HLL) is a probabilistic structure that estimates the number of *distinct* elements you have added — the **cardinality** — using at most 12 KB of memory, no matter whether you add a thousand or a billion elements. The price is that the answer is approximate (Redis's standard error is 0.81%) and you cannot list or check individual members.

The problem it solves is counting unique things at scale. "How many distinct visitors did the home page have today?" With a set, you store every visitor ID: ten million IDs of 36-character UUIDs cost hundreds of megabytes per page per day. With an HLL, each counter is 12 KB.

```text title="redis-cli (Redis 7.x)"
127.0.0.1:6379> PFADD visitors:2026-11-29 u1 u2 u3 u2
(integer) 1
127.0.0.1:6379> PFCOUNT visitors:2026-11-29
(integer) 3
127.0.0.1:6379> PFADD visitors:2026-11-29 u1
(integer) 0
127.0.0.1:6379> PFADD visitors:2026-11-30 u3 u4
(integer) 1
127.0.0.1:6379> PFCOUNT visitors:2026-11-29 visitors:2026-11-30
(integer) 4
127.0.0.1:6379> PFMERGE visitors:week visitors:2026-11-29 visitors:2026-11-30
OK
```

`PFADD` returns `1` if the internal registers changed and `0` if not. That is *not* a reliable "was this element new?" test: a new element can leave the registers unchanged. `PFCOUNT` with several keys returns the cardinality of their union without modifying them, and `PFMERGE` stores the union. Small counts like these are exact in practice; the error appears as cardinality grows. (The "PF" prefix honours Philippe Flajolet, who co-invented the algorithm.)

### How it works, in outline

Hash every element to a 64-bit value; a good hash makes the bits look random. In random bit strings, a run of k leading zeros happens about once in 2^k values, so the *longest* run of zeros you have seen hints at how many distinct values you have hashed. One such observation is very noisy, so Redis splits the hashes into 16,384 buckets using 14 bits of the hash, remembers the longest run seen in each bucket (6 bits per register, 16,384 × 6 bits = 12 KB), and combines the registers with a harmonic mean plus bias corrections. Duplicates hash to the same value and change nothing, which is why only distinct elements count. Merging is a register-wise maximum, which is why unions are cheap and exact relative to the individual estimates.

Redis stores small HLLs in a **sparse** encoding that is much smaller than 12 KB and converts to the **dense** 12 KB form as they fill. An HLL is stored as a string value, so `GET` returns its bytes and `TYPE` reports `string`.

### What it cannot do

You cannot ask "did user u7 visit?", list members, or delete one member. Intersections are not supported directly; you can estimate |A ∩ B| as |A| + |B| − |A ∪ B|, but the error of that difference can be large relative to a small intersection. Use HLL when the business question is "roughly how many distinct", such as unique visitors, distinct search queries or distinct IPs, and an error of about 1% is acceptable. Use a set when you need exact counts, membership or the members themselves.

## Bitmaps & Bitfields {#c10-bitmaps-bitfields}

A **bitmap** is not a separate type: it is a string value treated as an array of bits, with commands to set, read and count individual bits. A **bitfield** goes one step further and treats the same string as an array of small integers of any width from 1 to 64 bits. Both pack large numbers of flags or tiny counters into very little memory.

### Bitmaps

The canonical use is per-user daily flags when user IDs are dense integers. Bit number `userId` in the key `active:2026-11-29` is `1` if that user was active that day.

```text title="redis-cli (Redis 7.x)"
127.0.0.1:6379> SETBIT active:2026-11-29 3 1
(integer) 0
127.0.0.1:6379> SETBIT active:2026-11-29 7 1
(integer) 0
127.0.0.1:6379> SETBIT active:2026-11-29 7 1
(integer) 1
127.0.0.1:6379> GETBIT active:2026-11-29 5
(integer) 0
127.0.0.1:6379> BITCOUNT active:2026-11-29
(integer) 2
127.0.0.1:6379> SETBIT active:2026-11-30 3 1
(integer) 0
127.0.0.1:6379> BITOP AND active:both active:2026-11-29 active:2026-11-30
(integer) 1
127.0.0.1:6379> BITCOUNT active:both
(integer) 1
```

`SETBIT` returns the bit's *previous* value, which makes "mark and tell me if it was already marked" a single atomic command. `BITCOUNT` counts set bits (population count); since Redis 7.0 its optional range can be given in `BYTE` or `BIT` units. `BITOP AND | OR | XOR | NOT` combines bitmaps into a destination key and returns the destination's length in bytes. `BITPOS` finds the first `0` or `1` bit.

The memory rule is simple and has one trap: a bitmap is as long as its **highest set bit**, not the number of set bits. The string grows to cover offset N, zero-filled. Ten million users means 10,000,000 bits, about 1.2 MB per day, a fraction of a set holding the same IDs. But setting bit 4,000,000,000 for a single user allocates about 500 MB at once (the maximum offset is 2^32 − 1, a 512 MB string). Bitmaps suit dense integer IDs; sparse or non-numeric IDs belong in a set, or should be mapped to a dense range first.

The same idea in Java, using `java.util.BitSet` to mirror the commands:

```java title="DailyActiveBitmap.java"
import java.util.BitSet;

public class DailyActiveBitmap {
    public static void main(String[] args) {
        // one bit per user id, like SETBIT active:2026-11-29 <userId> 1
        BitSet mon = new BitSet(), tue = new BitSet();
        for (int id : new int[] {3, 7, 1_000_000}) mon.set(id);
        for (int id : new int[] {3, 9}) tue.set(id);

        BitSet both = (BitSet) mon.clone();
        both.and(tue);                 // BITOP AND
        BitSet either = (BitSet) mon.clone();
        either.or(tue);                // BITOP OR

        System.out.println("Monday active:  " + mon.cardinality());   // BITCOUNT
        System.out.println("active both:    " + both.cardinality() + " " + both);
        System.out.println("active either:  " + either.cardinality());
        // the highest id decides the size: 1,000,000 bits is about 122 KB
        System.out.println("bytes for Monday: " + mon.toByteArray().length);
    }
}
```

```output
Monday active:  3
active both:    1 {3}
active either:  4
bytes for Monday: 125001
```

Monday has only three active users, yet the bitmap needs 125,001 bytes because user `1,000,000` forces the array to reach that bit. Redis behaves the same way.

### Bitfields

`BITFIELD` reads and writes integers of a chosen width at a chosen offset inside a string. Types are written `u8` (unsigned 8-bit), `i16` (signed 16-bit) and so on; an offset prefixed with `#` is multiplied by the type width, so `#2` with `u8` means "the third 8-bit slot".

```text title="redis-cli (Redis 7.x)"
127.0.0.1:6379> BITFIELD player:42 SET u8 #0 200 INCRBY u8 #0 100
1) (integer) 0
2) (integer) 44
127.0.0.1:6379> BITFIELD player:42 OVERFLOW SAT INCRBY u8 #1 300
1) (integer) 255
127.0.0.1:6379> BITFIELD player:42 OVERFLOW FAIL INCRBY u8 #1 1
1) (nil)
127.0.0.1:6379> BITFIELD player:42 GET u8 #0 GET u8 #1
1) (integer) 44
2) (integer) 255
```

The first call sets slot 0 to 200 (returning the old value, `0`) and then adds 100. An unsigned 8-bit value holds 0–255, so 300 wraps around to 44: the default overflow policy is `WRAP`. The second call uses `OVERFLOW SAT`, which saturates at the maximum, 255. `OVERFLOW FAIL` refuses the operation and returns `nil`. Several sub-operations in one `BITFIELD` call execute atomically, in order. `BITFIELD_RO` (6.0+) is the read-only variant that can run on replicas.

Bitfields suit many small counters for the same entity, such as per-hour counts for a day in 24 `u16` slots, or game state packed into a few bytes. They trade readability for memory, so reach for them when you have measured that the memory matters.

## Choosing the Right Structure {#c10-choosing-structure}

Choosing a Redis structure means starting from the **access pattern** — the reads and writes your code performs most often — and picking the type whose native commands do those operations atomically and cheaply. The data's shape matters less than you might think: the same "user" might be a string (cached whole), a hash (edited field by field), or a member in a dozen sets and sorted sets (indexed for different questions).

Ask these questions in order.

1. **What is the hot operation?** Increment, read one field, push and pop, membership test, top-k by score, count distinct, flip a flag?
2. **Must it be exact?** If an approximate distinct count is enough, HyperLogLog is thousands of times smaller than a set.
3. **How large will one key grow, and is it bounded?** A collection that grows forever needs trimming, expiry or sharding.
4. **Is it read and written whole, or in parts?** Whole means string; parts means hash or a collection.
5. **Do you need ordering, and by what?** Insertion order means a list; order by a number means a sorted set; no order means a set.

| Need | Structure | Key commands | Why not the obvious alternative |
|---|---|---|---|
| Cache an object read whole | String | `SET ... EX`, `GET` | A hash adds nothing if you never touch single fields |
| Atomic counter | String | `INCR`, `INCRBY` | `GET` then `SET` loses updates under concurrency |
| Object with independent field updates | Hash | `HSET`, `HGET`, `HINCRBY` | A JSON string forces read-modify-write races |
| FIFO queue, recent-N timeline | List | `LPUSH`, `BRPOP`, `LTRIM` | A sorted set costs O(log n) per push with no benefit |
| Uniqueness, membership, tags | Set | `SADD`, `SISMEMBER`, `SINTER` | A list allows duplicates and has O(n) search |
| Ranking, top-k, time-ordered index | Sorted set | `ZADD`, `ZRANGE`, `ZRANK` | Sorting a set in the application is O(n log n) per read |
| Distinct count at scale | HyperLogLog | `PFADD`, `PFCOUNT` | A set stores every member |
| Per-user flags with dense integer IDs | Bitmap | `SETBIT`, `BITCOUNT`, `BITOP` | A set is far larger for dense IDs |
| Durable event log, consumer groups | Stream | `XADD`, `XREADGROUP` | A list loses popped items and has no acknowledgements |

### Worked decision: an article page

Suppose an article page shows its body, a view counter, a like button ("you liked this"), the number of unique readers, and the five most-read articles on the site. One structure per question:

```text title="Key design for the article page"
article:9:html          String       SET ... EX 600   cached rendered body
article:9:views         String       INCR             exact counter
article:9:likes         Set          SADD / SISMEMBER who liked, did I like
article:9:readers:{day} HyperLogLog  PFADD / PFCOUNT  approximate unique readers
articles:popular:{day}  Sorted set   ZINCRBY / ZRANGE top 5 by views today
```

Each line answers one question with one O(1) or O(log n) command, and each can expire or be trimmed on its own schedule. A single JSON blob for "the article" could not do that.

### Costs that cut across all types

Every key carries fixed overhead (the key string, an object header, a dictionary entry, roughly 50–100 bytes before your data), so millions of tiny keys can cost more than the data inside them; grouping them in small hashes helps. A **big key** — a collection with millions of elements or a multi-megabyte value — makes O(n) commands slow, makes `DEL` block the server (use `UNLINK`, which frees memory in a background thread), and cannot be split across Redis Cluster shards, because a key lives on exactly one shard. A **hot key** read or written by every request concentrates load on one shard's single command thread ([[c10-hot-keys]]). Find big keys with `redis-cli --bigkeys` or `MEMORY USAGE <key>`.

> [!TIP] Model for the question, not the entity
> Relational modelling starts from entities and normalises. Redis modelling starts from the queries and often stores the same fact several times, each copy shaped for one question. That duplication is deliberate; keep it consistent with transactions or Lua scripts ([[c10-transactions-scripting]]) when several keys must change together.

## In real systems

A typical Spring Boot service uses several of these structures at once. The cache layer stores serialised DTOs as strings with a TTL ([[c10-cache-aside]]). Sessions live in hashes, one per session, which is how Spring Session's Redis repository stores attributes ([[c10-session-store]]). Rate limiters use `INCR` with an expiry or a sorted set window. Feature flags and per-user experiment assignments often live in hashes or sets ([[c10-feature-flags]]). Analytics dashboards use HyperLogLog for unique counts and bitmaps for retention cohorts ("users active on day 1 and day 7" is one `BITOP AND` and one `BITCOUNT`). Background jobs use lists or streams.

With Spring Data Redis, `RedisTemplate` exposes one operations interface per type: `opsForValue()` (strings), `opsForHash()`, `opsForList()`, `opsForSet()`, `opsForZSet()`, `opsForHyperLogLog()`, and `opsForStream()`. Knowing the underlying commands tells you what each method costs.

## Common mistakes

**Storing objects as JSON strings and updating fields.** Two writers each `GET`, modify and `SET`, and one change is lost. Use a hash with `HSET`/`HINCRBY`, or a Lua script or `WATCH` transaction if the object must stay a string.

**Unbounded collections.** A list of "recent events" that is never trimmed, or a rate-limit sorted set without `ZREMRANGEBYSCORE` and an expiry, grows until memory runs out. Every collection needs a bound: `LTRIM`, score-range removal, `EXPIRE`, or a key per time period.

**Running O(n) commands on large keys in production.** `HGETALL`, `SMEMBERS`, `LRANGE 0 -1` and `KEYS *` on large data block every other client. Use the `SCAN` family and paginate.

**Using `PFADD`'s reply as an exact "is new" check.** It reports whether registers changed, not whether the element was new. Use `SADD` or `SETBIT` replies when exactness matters.

**Bitmaps with sparse or huge IDs.** Setting a bit at a large offset allocates the whole string up to it. Map IDs to a dense range or use a set.

**Assuming a type converts on demand.** A `WRONGTYPE` error usually means two features chose the same key name. Namespacing keys (`feature:entity:id`) prevents collisions.

## Interview perspective

**"Why does Redis have so many types instead of just strings?"** Because operations run inside the server. A typed structure makes increments, field updates, membership tests and range queries atomic single commands with known complexity, without read-modify-write round trips from the client.

**"How is a sorted set implemented, and what is the cost of rank?"** A skip list ordered by (score, member) for range and rank queries, plus a hash table for O(1) score lookups; rank is O(log n) because skip-list pointers store span counts. Small sorted sets use a listpack.

**"Count unique visitors per page per day for a billion page views."** HyperLogLog per page per day: 12 KB each, 0.81% standard error, `PFMERGE` for weekly roll-ups. Follow-up: if exact counts are needed for billing, use a set or an offline batch job.

**"When would you choose a hash over a string?"** When fields are read or updated independently, and to benefit from listpack memory savings for small objects. Mention that TTL is per key (per field only from Redis 7.4).

Strong answers name the command, its complexity and the failure mode (big keys, hot keys, unbounded growth). Weak answers list types without saying which access pattern each one makes cheap.

## Practice

1. Design keys and structures for a URL shortener that needs: the long URL for a short code, a total click counter per code, approximate unique visitors per code per day, and the top 10 codes this week. Name the command for each operation.
2. A rate limiter must allow at most 100 requests per user per rolling minute. Write the sequence of sorted-set commands per request, and explain why it must run atomically (a `MULTI` block or Lua script).
3. Your team stores `user:{id}:email` as 20 million separate string keys. Propose a hash-bucketing layout and explain why it saves memory.
4. Explain why `SETBIT flags 4294967295 1` on an empty key is dangerous.

```quiz
Q: Two services update different fields of the same user object at the same moment. Which storage choice avoids losing one of the updates without extra locking?
- [ ] One JSON string per user, updated with GET then SET
- [x] One hash per user, each service using HSET on its own field
- [ ] One list per user with LPUSH for every change
- [ ] One HyperLogLog per user
> `HSET` changes a single field inside the server in one atomic command, so two writers to different fields cannot overwrite each other. With a JSON string, both services read the old document and the second `SET` replaces the first service's change. A list records changes but does not give you the current object, and HyperLogLog only estimates distinct counts.
```

```quiz
Q: What does ZREVRANK board alice return when alice has the third-highest score?
- [ ] 3
- [x] 2
- [ ] 1
- [ ] Her score
> Ranks are 0-based. `ZREVRANK` counts from the highest score, so first place is `0`, second is `1` and third is `2`. `ZSCORE` returns the score itself.
```

```quiz
Q: A team needs the exact number of distinct customers who bought a product, for an invoice. Which structure fits?
- [ ] HyperLogLog, because it uses only 12 KB
- [x] A set, or a database query, because the count must be exact
- [ ] A bitmap keyed by customer email
- [ ] A list with LPUSH
> HyperLogLog has a standard error of about 0.81%, which is unacceptable for billing. A set gives exact cardinality with `SCARD` (and the database is often the better source of truth for invoices). Bitmaps need integer offsets, not emails, and a list keeps duplicates.
```

```quiz
Q: Why can BITFIELD player:42 INCRBY u8 #0 100 return 44 when the slot held 200?
- [ ] BITFIELD stores signed values only
- [x] The default overflow policy is WRAP, and 300 wraps modulo 256 to 44
- [ ] The offset #0 refers to the highest bits
- [ ] INCRBY subtracts when the value would overflow
> A `u8` holds 0 to 255. With the default `WRAP` policy, 200 + 100 = 300 wraps to 300 − 256 = 44. `OVERFLOW SAT` would return 255 and `OVERFLOW FAIL` would return nil and leave the value unchanged.
```

## Quick revision {#quick-revision}

- Every key holds one typed value; using the wrong command gives `WRONGTYPE`. Each command is atomic because the server executes commands one at a time.
- Small collections use compact **listpack** (or **intset**) encodings; past a threshold (often 128 entries / 64 bytes) Redis converts to hash tables, skip lists or quicklists, one way.
- **String**: bytes up to 512 MB; `SET` with `EX`/`NX`/`XX`/`GET`; `INCR` family for atomic counters; `MGET`/`MSET` to batch.
- **Hash**: field → string map; `HSET`, `HGET`, `HINCRBY`, `HSCAN`; atomic partial updates; TTL per key (per field with `HEXPIRE` from 7.4).
- **List**: quicklist; O(1) at the ends, O(n) in the middle; `LPUSH`+`LTRIM` capped list; `BRPOP` blocking queue; `LMOVE` for reliable queues.
- **Set**: unique members, O(1) `SISMEMBER`; `SADD` reply detects duplicates; `SINTER`/`SUNION`/`SDIFF` cost grows with set sizes.
- **Sorted set**: member + double score; skip list + hash table; `ZADD` (NX/XX/GT/LT/CH), `ZRANGE ... BYSCORE/REV/LIMIT`, `ZRANK` O(log n); leaderboards, delayed queues, sliding windows; ties ordered by member.
- **HyperLogLog**: ≤12 KB, 0.81% standard error, `PFADD`/`PFCOUNT`/`PFMERGE`; no membership; `PFADD` reply is not an exact "new" test.
- **Bitmap**: string as bits; `SETBIT` returns old bit; `BITCOUNT`, `BITOP`, `BITPOS`; size follows the highest offset.
- **Bitfield**: packed integers `u8`/`i16`…; `OVERFLOW WRAP|SAT|FAIL`; multiple sub-commands run atomically.
- Choose by hot operation, exactness, growth bound, whole-versus-partial access and ordering. Watch big keys (`UNLINK`, `--bigkeys`) and hot keys.

## Key takeaways {#key-takeaways}

- A Redis structure is chosen for the operations it makes atomic and cheap, not for how the data looks.
- Strings for whole values and counters, hashes for objects with field-level updates, lists for queues and capped timelines, sets for uniqueness, sorted sets for anything ranked or time-ordered.
- HyperLogLog and bitmaps trade exactness or flexibility for dramatic memory savings; use them only when their limits fit the question.
- Know the O(n) commands and keep every collection bounded; big keys and hot keys are the usual production failures.
- Redis modelling duplicates facts across several keys, each shaped for one query, and keeps them consistent with transactions or scripts.
