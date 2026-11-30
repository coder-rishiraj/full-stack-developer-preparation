---
summary: How Redis moves messages between services — fire-and-forget Pub/Sub, job queues built on lists, durable Redis Streams with consumer groups — and how sorted sets power real-time leaderboards, with the delivery guarantees that decide which tool fits.
difficulty: intermediate
minutes: 60
objectives:
  - Explain how PUBLISH, SUBSCRIBE and PSUBSCRIBE deliver messages and what a subscribed connection can do
  - Identify the delivery limits of Pub/Sub — no persistence, no acknowledgement, slow-subscriber disconnects — and the use cases they rule out
  - Build a reliable job queue with lists (BLMOVE) and with Redis Streams consumer groups (XREADGROUP, XACK, XAUTOCLAIM)
  - Implement a leaderboard with sorted sets, including ranks, top-N and tie-breaking
  - Choose between Pub/Sub, lists, Streams and an external broker such as Kafka for a given requirement
---

## Introduction

Services that share a Redis instance often need to tell each other things. A product's price changed, so every app instance should drop its in-memory copy. A user uploaded a video, so some worker should transcode it. A chat message arrived on one WebSocket server, and the recipient is connected to another. A player scored, and the live leaderboard on everyone's screen should update.

These are messaging problems, and Redis offers three different tools for them, each with different guarantees:

- **Pub/Sub** broadcasts a message to every client listening on a channel *right now*. Nothing is stored. It is the fastest and simplest, and messages are lost if nobody is listening.
- **Lists** used as queues hold jobs until a worker takes them. Each job goes to one worker.
- **Streams** are an append-only log with IDs, consumer groups and acknowledgements — closer to a small Kafka inside Redis.

Choosing well depends on one question above all: what happens to a message when the receiver is offline or crashes halfway? This lesson works through each tool with that question in mind, then covers sorted-set leaderboards, the other common "real-time" Redis pattern.

## Before you start

- **Redis lists and sorted sets** — `LPUSH`, `RPOP`, `ZADD`, scores. See [[c10-lists]] and [[c10-sorted-sets]].
- **Redis Java clients** — how Spring Data Redis talks to Redis. See [[c10-java-client]].
- **Cache invalidation** — the problem Pub/Sub is often used for. See [[c10-invalidation]].

## The intuition

Pub/Sub is a **radio broadcast**. The station transmits; every radio tuned in at that moment hears it; a radio that was off hears nothing, and there is no rewind.

A list queue is a **ticket rail in a kitchen**. Orders are clipped on; each cook takes the next one; each order is cooked by exactly one cook. If a cook drops an order on the floor, it is gone — unless the kitchen has a rule that orders move to a "being cooked" rail until finished.

A stream is a **ledger**. Every entry is written down with a number and kept. Readers keep a bookmark, and a group of clerks shares the work, each initialling entries when done; entries nobody initialled can be reassigned.

## PUBLISH / SUBSCRIBE {#c10-publish-subscribe}

**Pub/Sub** (publish/subscribe) lets clients send messages to named **channels** without knowing who receives them. A **publisher** sends with `PUBLISH channel message`. A **subscriber** registers interest with `SUBSCRIBE channel [channel ...]` and from then on receives every message published to those channels. Publishers and subscribers are decoupled: neither needs to know the other exists, and there can be any number of each.

Two terminals show it. The subscriber first:

```text title="redis-cli (terminal 1)"
127.0.0.1:6379> SUBSCRIBE cache:invalidate
1) "subscribe"
2) "cache:invalidate"
3) (integer) 1
```

Then the publisher:

```text title="redis-cli (terminal 2)"
127.0.0.1:6379> PUBLISH cache:invalidate product:42
(integer) 1
127.0.0.1:6379> PUBLISH nobody-listens hello
(integer) 0
```

Terminal 1 immediately shows:

```text title="redis-cli (terminal 1, continued)"
1) "message"
2) "cache:invalidate"
3) "product:42"
```

The subscription confirmation's last element (`1`) is how many channels this connection is now subscribed to. `PUBLISH` returns how many subscribers received the message: 1 for the first, 0 for the second, which was simply discarded. Channels do not need to be created; a channel exists whenever someone publishes or subscribes to its name.

### Pattern subscriptions

`PSUBSCRIBE` subscribes to every channel matching a glob-style pattern: `PSUBSCRIBE order:*` receives messages published to `order:created`, `order:paid` and so on. Pattern messages arrive as `pmessage` with the matching pattern included, so a handler can tell which subscription fired. A client subscribed to both `order:paid` and `order:*` receives a message on `order:paid` **twice**, once per matching subscription. Pattern matching is checked for every publish against every pattern, so thousands of patterns make publishing slower.

### The subscribed connection

With the RESP2 protocol, a connection that has subscribed enters **subscribed state**: it may only send `SUBSCRIBE`, `PSUBSCRIBE`, `SSUBSCRIBE`, their unsubscribe counterparts, `PING`, `RESET` and `QUIT`. A `GET` on it is an error. That is why client libraries use a dedicated connection for subscriptions, separate from the pool used for normal commands. RESP3 (Redis 6+) can mix pushed messages and normal replies on one connection, though libraries commonly still keep them apart.

### Spring Data Redis

In Spring, publishing is `convertAndSend`, and subscriptions are managed by a `RedisMessageListenerContainer`, which owns the subscribed connection and dispatches messages to listeners on a thread pool:

```java title="CacheInvalidation.java (fragments of Spring beans)"
// Publisher, after the database update commits
redisTemplate.convertAndSend("cache:invalidate", "product:42");

// Subscriber wiring
@Bean
RedisMessageListenerContainer container(RedisConnectionFactory cf,
                                        CacheInvalidationListener listener) {
    var c = new RedisMessageListenerContainer();
    c.setConnectionFactory(cf);
    c.addMessageListener(listener, new ChannelTopic("cache:invalidate"));
    return c;
}

@Component
class CacheInvalidationListener implements MessageListener {
    private final Cache<String, Object> localCache;   // e.g. a Caffeine cache
    CacheInvalidationListener(Cache<String, Object> localCache) {
        this.localCache = localCache;
    }
    @Override
    public void onMessage(Message message, byte[] pattern) {
        localCache.invalidate(new String(message.getBody(), StandardCharsets.UTF_8));
    }
}
```

Every app instance runs the listener, so one `PUBLISH` clears the entry from every instance's local cache — the classic use of Pub/Sub in a two-level cache. Note that the publish happens *after* the database commit; publishing before would let another instance reload the old value from the database before the commit lands.

### Pub/Sub in a cluster

In Redis Cluster, a classic `PUBLISH` is propagated to every node over the cluster bus so subscribers connected to any node receive it. That makes publishing cost grow with cluster size. Redis 7.0 added **sharded Pub/Sub** — `SPUBLISH` and `SSUBSCRIBE` — where a channel is assigned to a hash slot like a key, and messages stay within the shard that owns it. Sharded channels scale with the cluster; classic channels do not.

## Pub/Sub Delivery Limits {#c10-pubsub-limits}

Pub/Sub's simplicity comes from what it does not do. It offers **at-most-once delivery**: each message is delivered zero or one times to each subscriber, and Redis keeps no record of it afterwards. Knowing exactly when "zero" happens is what decides whether Pub/Sub is acceptable for a use case.

**No persistence.** A message is pushed to the subscribers connected at that instant and then forgotten. If a subscriber's connection drops for two seconds — a deploy, a network blip, a failover — every message published in those two seconds is lost to it, and it receives no indication that it missed anything. There is no history to read on reconnect.

**No acknowledgement.** Redis considers a message delivered once it has been written to the subscriber's output buffer. If the subscriber process crashes while handling it, nothing redelivers it.

**Slow subscribers are disconnected.** Messages wait in each subscriber's output buffer until the client reads them. To protect its memory, Redis disconnects any Pub/Sub client whose buffer exceeds a limit; the default is `client-output-buffer-limit pubsub 32mb 8mb 60` — disconnect immediately above 32 MB, or after staying above 8 MB for 60 seconds. A disconnected subscriber loses everything in its buffer and everything published until it resubscribes.

**No load balancing.** Every subscriber gets every message. Ten workers subscribed to `jobs` would all process every job. Pub/Sub cannot distribute work.

The program below models the difference between broadcast and a log. A list of connected names stands in for Pub/Sub; an `ArrayList` with a per-reader position stands in for a stream.

```java title="DeliveryDemo.java"
import java.util.ArrayList;
import java.util.List;

public class DeliveryDemo {
    // Pub/Sub: deliver only to subscribers connected right now.
    static final List<String> connected = new ArrayList<>();

    static int publish(String msg) {
        for (String s : connected) System.out.println("  " + s + " got " + msg);
        return connected.size();          // PUBLISH returns receiver count
    }

    // Stream: append to a log; each reader remembers the last id it read.
    static final List<String> stream = new ArrayList<>();

    static List<String> readAfter(int lastId) {
        return stream.subList(lastId, stream.size());
    }

    public static void main(String[] args) {
        connected.add("A");
        connected.add("B");
        System.out.println("PUBLISH m1 -> " + publish("m1"));
        connected.remove("B");            // B's connection drops
        System.out.println("PUBLISH m2 -> " + publish("m2"));
        connected.add("B");               // B reconnects
        System.out.println("PUBLISH m3 -> " + publish("m3"));

        System.out.println("Stream:");
        int bLast = 0;
        stream.add("m1");
        bLast += readAfter(bLast).size(); // B reads m1
        stream.add("m2");                 // B is offline
        stream.add("m3");
        System.out.println("  B reconnects and reads " + readAfter(bLast));
    }
}
```

```output
  A got m1
  B got m1
PUBLISH m1 -> 2
  A got m2
PUBLISH m2 -> 1
  A got m3
  B got m3
PUBLISH m3 -> 2
Stream:
  B reconnects and reads [m2, m3]
```

(The "got" lines print before each `PUBLISH` line because `publish` runs while the string to print is being built.) B never receives `m2` through Pub/Sub, and the return value 1 is the only trace of it. With the log, B resumes from its position and gets both messages it missed.

### When the limits are acceptable

Pub/Sub fits when a lost message is harmless or self-correcting:

- **Cache invalidation with a TTL backstop** — if an instance misses an invalidation, its local entry is stale only until the TTL expires. Keep that TTL short enough to bound the damage, and clear the whole local cache on reconnect if staleness matters.
- **Live UI updates** — a dashboard tick or "user is typing" indicator; the next update replaces it.
- **Signals to re-check state** — "config changed, reload it from the source"; on reconnect, reload unconditionally.

It does not fit for anything that must be processed: orders, payments, emails, audit events. For those use a list queue, a stream, or a broker such as Kafka or RabbitMQ.

> [!WARNING] Keyspace notifications are Pub/Sub too
> Redis can publish events when keys change or expire (`notify-keyspace-events`). They inherit every limit above, and expiry events fire when Redis actually deletes the key, which can be after the TTL. Do not build billing or reservation logic on them.

## Lists & Streams as Job Queues {#c10-job-queues}

A **job queue** holds units of work until a worker takes them, and gives each job to **exactly one** worker. That is the opposite of Pub/Sub's broadcast, and it needs storage: a job submitted while every worker is busy or down must wait, not vanish.

### A simple list queue

A Redis list works as a First-In First-Out (FIFO) queue when producers push at one end and workers pop from the other:

```text title="redis-cli"
127.0.0.1:6379> LPUSH jobs:email '{"to":"a@x.com","tpl":"welcome"}'
(integer) 1
127.0.0.1:6379> LPUSH jobs:email '{"to":"b@x.com","tpl":"reset"}'
(integer) 2
127.0.0.1:6379> BRPOP jobs:email 5
1) "jobs:email"
2) "{\"to\":\"a@x.com\",\"tpl\":\"welcome\"}"
```

`BRPOP key timeout` is the **blocking** pop: if the list is empty, the worker's connection waits up to `timeout` seconds (0 means forever) until an item arrives, instead of polling in a loop. When several workers block on the same list, Redis gives each new item to the one that has waited longest, so work is spread across workers automatically.

The flaw is in what happens after the pop. The job has left Redis. If the worker crashes before finishing, the job is lost.

### The reliable list queue

The fix is to move the job atomically into a per-worker **processing list** instead of removing it, and delete it from there only when done:

```text title="redis-cli"
127.0.0.1:6379> BLMOVE jobs:email jobs:email:processing:w1 RIGHT LEFT 5
"{\"to\":\"b@x.com\",\"tpl\":\"reset\"}"
127.0.0.1:6379> LREM jobs:email:processing:w1 1 '{"to":"b@x.com","tpl":"reset"}'
(integer) 1
```

`BLMOVE` (Redis 6.2+; earlier versions use `BRPOPLPUSH`, now deprecated) pops from the right of the source and pushes to the left of the destination in one atomic step, so the job is always in exactly one of the two lists. After the work succeeds, `LREM` removes it. A separate reaper process inspects processing lists of workers that have died (detected by heartbeat keys with TTLs) and pushes their jobs back onto the main queue.

This gives **at-least-once delivery**: a job whose worker crashed after doing the work but before `LREM` will run again. Jobs must therefore be **idempotent** — safe to run twice — for example by recording a job id in a set of completed ids, or relying on an idempotency key at the email provider.

Lists stay a good choice for simple background work: they are small, fast and easy to inspect. Delayed jobs ("send this in 10 minutes") are usually a sorted set scored by run time, which a scheduler moves into the list when due.

### Streams with consumer groups

A **Redis Stream** (Redis 5.0+) is an append-only log of entries, each a small set of field-value pairs with an ID like `1700000000000-0` (milliseconds, then a sequence number). Unlike a list, reading does not remove entries. A **consumer group** shares a stream's entries among several consumers, tracks what each has been given, and keeps every delivered-but-unacknowledged entry in a **Pending Entries List (PEL)** until the consumer confirms it with `XACK`. This builds the reliable-queue machinery into Redis itself.

```text title="redis-cli"
127.0.0.1:6379> XADD orders * orderId 1001 total 49.90
"1700000000000-0"
127.0.0.1:6379> XGROUP CREATE orders billing 0
OK
127.0.0.1:6379> XREADGROUP GROUP billing w1 COUNT 10 BLOCK 5000 STREAMS orders >
1) 1) "orders"
   2) 1) 1) "1700000000000-0"
         2) 1) "orderId"
            2) "1001"
            3) "total"
            4) "49.90"
127.0.0.1:6379> XACK orders billing 1700000000000-0
(integer) 1
```

`XADD orders *` appends with an auto-generated ID. `XGROUP CREATE orders billing 0` creates the group starting from the beginning of the stream (`$` would mean "only new entries"). In `XREADGROUP`, the special ID `>` means "entries never delivered to anyone in this group"; worker `w1` receives the entry and it goes into the group's PEL under `w1`. `XACK` removes it from the PEL.

If `w1` crashes before acknowledging, the entry stays pending. `XPENDING orders billing` lists pending entries with their owner and idle time, and `XAUTOCLAIM orders billing w2 60000 0` (Redis 6.2+) transfers entries idle for more than 60 seconds to worker `w2`. Each pending entry also carries a delivery count; an entry that has failed many times can be moved to a dead-letter stream instead of retried forever. When `w1` restarts, reading with ID `0` instead of `>` returns its own pending entries first.

Several groups can read the same stream independently — `billing` and `analytics` each get every order, while consumers within each group share the work. That combines Pub/Sub's fan-out with a queue's work sharing and durability.

| | List queue | List + processing list | Stream + consumer group |
|---|---|---|---|
| Delivery | at most once | at least once | at least once |
| Crash recovery | none | custom reaper | `XPENDING` / `XAUTOCLAIM` |
| Multiple independent consumers | no | no | yes, one group each |
| History after processing | gone | gone | kept until trimmed |

## Leaderboards with Sorted Sets {#c10-leaderboards}

A **leaderboard** ranks players by score and answers three questions fast, however many players there are: who is in the top N, what is this player's rank, and what is their score. Storing scores in a database and running `ORDER BY score DESC` works for small tables, but computing one player's rank among millions on every page view is expensive. A Redis **sorted set** keeps members ordered by score at all times, so all three questions are O(log N) lookups.

```text title="redis-cli"
127.0.0.1:6379> ZADD game:lb 120 ana 300 ben 300 chen 90 dev
(integer) 4
127.0.0.1:6379> ZINCRBY game:lb 200 ana
"320"
127.0.0.1:6379> ZRANGE game:lb 0 2 REV WITHSCORES
1) "ana"
2) "320"
3) "chen"
4) "300"
5) "ben"
6) "300"
127.0.0.1:6379> ZREVRANK game:lb dev
(integer) 3
127.0.0.1:6379> ZSCORE game:lb chen
"300"
```

`ZADD` adds or updates members; `ZINCRBY` adds to a score atomically, so concurrent score updates from many game servers never lose points. `ZRANGE ... REV` (Redis 6.2+; `ZREVRANGE` on older versions) returns the highest scores first. `ZREVRANK` gives the zero-based rank from the top, so `dev` is fourth.

Notice that `chen` is above `ben` although both have 300. When scores are equal, Redis orders members lexicographically by name, and the reversed range reverses that too. The program below reproduces this ordering in plain Java, so the rule can be experimented with:

```java title="LeaderboardDemo.java"
import java.util.*;

public class LeaderboardDemo {
    // Mimics a Redis sorted set: highest score first, ties broken by
    // member name in reverse lexicographic order, as ZREVRANGE does.
    static final Map<String, Double> scores = new HashMap<>();
    static final Comparator<String> ORDER = Comparator
        .comparing((String m) -> scores.get(m)).reversed()
        .thenComparing(Comparator.<String>reverseOrder());

    static double zincrby(String member, double by) {
        return scores.merge(member, by, Double::sum);
    }

    static List<String> zrevrange(int start, int stop) {
        List<String> all = new ArrayList<>(scores.keySet());
        all.sort(ORDER);
        return all.subList(start, Math.min(stop + 1, all.size()));
    }

    static int zrevrank(String member) {
        return zrevrange(0, scores.size() - 1).indexOf(member);
    }

    public static void main(String[] args) {
        zincrby("ana", 120);
        zincrby("ben", 300);
        zincrby("chen", 300);
        zincrby("dev", 90);
        zincrby("ana", 200);              // ana scores again: 320
        for (String m : zrevrange(0, 2)) {
            System.out.printf("%d. %-5s %.0f%n", zrevrank(m) + 1, m, scores.get(m));
        }
        System.out.println("dev is rank " + (zrevrank("dev") + 1));
    }
}
```

```output
1. ana   320
2. chen  300
3. ben   300
dev is rank 4
```

This simulation sorts the whole map on every call, which is O(N log N); Redis gets the same answers in O(log N) because a sorted set is a skip list plus a hash table, and every node in the skip list knows how many elements it spans, which is what makes rank queries fast.

**Fair tie-breaking.** Alphabetical order is rarely the rule a game wants; usually whoever reached the score first should rank higher. Since a score is a 64-bit floating-point number, a common trick packs both into it: `score = points × 10^10 + (10^10 − secondsSinceEpochStart)`, so for equal points an earlier time gives a larger score. A double represents integers exactly only up to 2^53 (about 9 × 10^15), so the points and time ranges must fit within that.

**Variations.** Daily and weekly boards use one key per period (`lb:2026-11-30`) with a TTL; `ZUNIONSTORE` combines several days into a weekly board. "Players around me" is `ZREVRANK` followed by `ZRANGE ... REV` from rank−5 to rank+5. Very large boards can be split by region or league. Pushing live updates to screens combines this with Pub/Sub: after `ZINCRBY`, publish "board changed", and connected WebSocket servers fetch the new top 10.

## Redis Streams Overview {#c10-streams}

A **Redis Stream** is a data type for append-only sequences of events. Each entry has a unique, increasing ID and a small map of fields; entries are kept until they are trimmed, can be read by ID range, and can be consumed live by many readers. Streams were added in Redis 5.0 to cover what Pub/Sub and lists cannot: durable, replayable event logs with acknowledgement.

**IDs.** An auto-generated ID is `<milliseconds>-<sequence>`, such as `1700000000000-3`: the server's time in milliseconds when the entry was added, and a counter for entries in the same millisecond. IDs always increase, even if the clock goes backwards (Redis then reuses the last millisecond and increments the sequence). Because they encode time, IDs double as timestamps for range queries.

**Writing and trimming.** `XADD key * field value ...` appends. Streams grow forever unless trimmed: `XADD events MAXLEN ~ 100000 * ...` keeps about the last 100,000 entries, and `MINID` trims by age. The `~` lets Redis trim only whole internal nodes, which is much cheaper than exact trimming and leaves slightly more entries than requested.

**Reading without groups.** `XRANGE key start end` reads history (`XRANGE events - +` is everything; `XREVRANGE` reads backwards). `XREAD BLOCK 5000 STREAMS events $` waits for new entries, like a durable `SUBSCRIBE`: every reader receives every entry, and a reader that disconnects can resume with the last ID it saw instead of `$`. This is fan-out without loss.

**Reading with groups.** Consumer groups, described in [the job queue section](#c10-job-queues), distribute entries among consumers and track acknowledgements: `XGROUP CREATE`, `XREADGROUP ... >`, `XACK`, `XPENDING`, `XCLAIM`/`XAUTOCLAIM`. `XINFO STREAM` and `XINFO GROUPS` show length, last ID and each group's lag.

```mermaid title="One stream, two consumer groups"
flowchart LR
  P[Order service XADD] --> S[(Stream orders)]
  S --> G1{{Group billing}}
  S --> G2{{Group analytics}}
  G1 --> W1[billing w1]
  G1 --> W2[billing w2]
  G2 --> A1[analytics a1]
```

In Spring Data Redis, `StreamMessageListenerContainer` polls `XREADGROUP` and dispatches records to a `StreamListener`; acknowledgement can be automatic or explicit with `acknowledge`.

### Streams compared with Kafka

Streams borrow Kafka's ideas — an ordered log, offsets, consumer groups — but differ in ways that matter. A stream lives in Redis memory, so its retention is bounded by RAM, while Kafka keeps days or months on disk. A stream is a single key on a single shard; to scale writes you split events across several stream keys yourself, whereas Kafka partitions a topic across brokers. Durability depends on Redis persistence and asynchronous replication, so a crash or failover can lose the most recent entries; Kafka can be configured to acknowledge only after replication to several brokers. In return, Streams need no extra infrastructure if Redis is already there, and have sub-millisecond latency. They suit moderate-volume work queues, activity feeds and event notification inside one system; Kafka suits high-volume event pipelines, long retention and integration between many teams.

## How it works internally

For Pub/Sub, Redis keeps a dictionary from channel name to the list of subscribed clients, and a list of pattern subscriptions. `PUBLISH` looks up the channel, appends the message to each subscriber's output buffer, checks every pattern, and returns the count. The cost is proportional to the number of receivers and patterns, and no data is stored except in output buffers on the way out.

Lists are stored as quicklists (linked lists of compact listpack blocks), so pushes and pops at either end are O(1). A blocking pop parks the client in a per-key waiting list; when a push arrives, Redis serves the longest-waiting client before returning to other work. Streams are stored in a radix tree keyed by ID, with entries packed into listpacks, which makes appends cheap, lookups by ID O(log N), and range reads efficient. Each consumer group keeps its last-delivered ID and its PEL, itself a radix tree. Sorted sets combine a hash table (member to score) with a skip list ordered by score, giving O(log N) inserts, updates and rank queries; small sorted sets use a compact listpack until they pass a size threshold.

All of these replicate to replicas like any other write, with the usual asynchronous-replication caveat: a failover can lose the last few stream entries or list pushes. Pub/Sub messages are not stored at all, so there is nothing to lose — or recover.

## In real systems

Typical deployments mix the tools. Pub/Sub carries cache-invalidation broadcasts and lets horizontally scaled WebSocket or Server-Sent Events servers forward chat and notification messages to whichever server holds the recipient's connection (missed messages are recovered from a database when the client reconnects). Background job frameworks such as Sidekiq (Ruby), BullMQ (Node.js) and RQ (Python) are built on lists and sorted sets, and Spring applications often use Streams with consumer groups for internal work queues. Game backends, fitness apps and quiz platforms use sorted sets for leaderboards, with one key per period. When event volume, retention or cross-team integration grows, teams move the durable streams to Kafka and keep Redis for the low-latency parts.

## Trade-offs and alternatives

| Need | Tool |
|---|---|
| Broadcast to all live instances; loss tolerable | Pub/Sub (sharded Pub/Sub in Cluster on 7.0+) |
| Simple background jobs, one worker each | List with `BLMOVE` processing list |
| Durable queue, acknowledgement, retries, several consumer groups | Redis Streams |
| High volume, long retention, replay, many teams | Kafka |
| Complex routing, per-message TTL and dead-lettering out of the box | RabbitMQ |
| Ranked data with rank queries | Sorted sets |

The cost of Redis messaging is that it sits in memory on a store chosen mainly for caching; a queue backlog during an outage can fill memory and trigger eviction or out-of-memory errors. Queues and streams in Redis should live on an instance configured with `maxmemory-policy noeviction`, sized for the worst backlog you expect, with persistence enabled if losing a few seconds of jobs on a crash is unacceptable.

## Common mistakes

- **Using Pub/Sub as a queue.** Every subscriber gets every message, and offline workers miss jobs. Use a list or a stream.
- **Relying on Pub/Sub for must-process events.** Orders and payments sent via `PUBLISH` disappear during any disconnect. Use Streams or a broker.
- **Running normal commands on the subscriber connection.** On RESP2 they fail; use a separate connection.
- **`BRPOP` for important jobs.** A crash after the pop loses the job. Use `BLMOVE` to a processing list, or Streams.
- **Never acknowledging stream entries.** Without `XACK`, the PEL grows forever and entries look stuck. Acknowledge after processing and monitor pending counts.
- **Never trimming streams.** A stream without `MAXLEN` or `MINID` grows until memory runs out.
- **Assuming leaderboard ties are ordered by time.** Equal scores are ordered by member name. Encode time in the score if order of arrival matters.

## Interview perspective

Expect "how would you notify all instances that a cache entry changed?" — Pub/Sub, with a TTL backstop because delivery is at-most-once. Follow-up: "what if an instance is down?" — it misses the message; it should clear its local cache on reconnect, or the system should use a stream. For "design a job queue on Redis", explain the lost-job problem with `BRPOP`, then the processing-list or consumer-group solution, at-least-once delivery and idempotent jobs. "Design a real-time leaderboard for 10 million players" — sorted set with `ZINCRBY`, `ZRANGE ... REV` for top-N, `ZREVRANK` for a player's rank, per-period keys, and a tie-breaking score encoding. A strong candidate can say when Redis Streams stop being enough and Kafka is warranted: retention beyond RAM, throughput beyond one shard per stream, or replication-acknowledged durability.

```quiz
Q: A subscriber's network connection drops for 3 seconds while 50 messages are published to its channel. What happens to those messages for that subscriber?
- [ ] Redis buffers them and delivers them on reconnect
- [ ] Redis retries delivery until the subscriber acknowledges
- [x] They are lost; Pub/Sub stores nothing and the subscriber is not told
> Pub/Sub delivers only to clients connected at the moment of publishing. Output buffers belong to connections, so they disappear with a dropped connection, and there is no history to replay. Streams, read from the last seen ID, are the tool that can recover missed messages.
```

```quiz
Q: Why does a reliable list-based queue use `BLMOVE jobs processing:w1` instead of `BRPOP jobs`?
- [ ] `BLMOVE` is faster than `BRPOP`
- [x] The job stays in Redis, in the processing list, until the worker removes it after finishing, so a crash does not lose it
- [ ] `BRPOP` cannot block
> `BRPOP` removes the job from Redis immediately; if the worker dies mid-job, the job is gone. `BLMOVE` atomically moves it to a processing list, from which it is deleted only on success, and a reaper can requeue jobs of dead workers. The result is at-least-once delivery.
```

```quiz
Q: In a stream consumer group, worker `w1` read an entry with `XREADGROUP ... >` and then crashed. How can another worker take over that entry?
- [ ] Read again with `>`; the entry will be delivered to the next caller
- [x] Use `XAUTOCLAIM` (or `XPENDING` and `XCLAIM`) to transfer entries idle longer than a threshold
- [ ] It cannot; the entry is lost
> Delivered but unacknowledged entries stay in the group's Pending Entries List under `w1`. `>` only returns entries never delivered to the group. `XAUTOCLAIM` reassigns pending entries that have been idle long enough, so another worker can process and acknowledge them.
```

```quiz
Q: Two players both have 300 points in a sorted set leaderboard. Which one does `ZRANGE lb 0 -1 REV` list first?
- [ ] The one who reached 300 first
- [ ] The one added to the set first
- [x] The member whose name is lexicographically greater
> Redis orders equal scores by member name, and `REV` reverses that order too, so the lexicographically greater name comes first. Redis does not record when a score was reached; to rank earlier achievers higher, encode the time into the score.
```

## Practice

1. Extend `DeliveryDemo` with a second stream reader that starts after `m3` has been added, reading from the beginning. What does it receive, and how does that differ from a Pub/Sub subscriber that joins late?
2. Write the reaper for the reliable list queue: given worker heartbeat keys `hb:w1`, `hb:w2` with TTLs, find processing lists whose worker has no heartbeat and move their jobs back to `jobs:email` atomically.
3. Modify `LeaderboardDemo` to break ties by who reached the score first, using the combined-score encoding. Check that the order of `ben` and `chen` follows the order of their updates.
4. Design the messaging for a chat app with 20 WebSocket servers: what goes over Pub/Sub, what is stored, and how a client that reconnects catches up.
5. For an order-processing pipeline, write the sequence of stream commands for normal processing, a worker crash, takeover by another worker, and moving an entry to a dead-letter stream after five failed deliveries.

## Quick revision {#quick-revision}

- `PUBLISH ch msg` returns the number of receivers; `SUBSCRIBE ch` receives live messages; `PSUBSCRIBE pattern` uses globs; overlapping subscriptions deliver duplicates.
- RESP2 subscribed connections accept only (un)subscribe commands, `PING`, `RESET`, `QUIT`; use a dedicated connection.
- Spring: `convertAndSend`, `RedisMessageListenerContainer`, `MessageListener`.
- Cluster: classic Pub/Sub broadcasts to all nodes; Redis 7.0 sharded Pub/Sub (`SPUBLISH`/`SSUBSCRIBE`) stays in one shard.
- Pub/Sub is at-most-once: no storage, no acknowledgement, slow clients disconnected (`client-output-buffer-limit pubsub 32mb 8mb 60`), no load balancing.
- Good for cache invalidation with TTL backstop, live UI updates, reload signals; bad for anything that must be processed.
- List queue: `LPUSH` + `BRPOP` (loses jobs on crash); reliable: `BLMOVE` to processing list, `LREM` on success, reaper; at-least-once, idempotent jobs.
- Streams (5.0+): `XADD` with `ms-seq` IDs, `MAXLEN ~`/`MINID` trimming, `XRANGE`, `XREAD BLOCK`.
- Consumer groups: `XGROUP CREATE`, `XREADGROUP ... >`, PEL, `XACK`, `XPENDING`, `XAUTOCLAIM` (6.2+), delivery counts, dead-lettering.
- Leaderboards: `ZADD`, `ZINCRBY`, `ZRANGE ... REV WITHSCORES`, `ZREVRANK`, `ZSCORE`; O(log N); ties ordered by member name; encode time for fair ties.
- Streams vs Kafka: memory-bound retention, single-shard keys, async durability vs disk retention, partitions, replicated acks.

## Key takeaways {#key-takeaways}

- Pub/Sub is a live broadcast: fast and simple, but anything published while a subscriber is away is lost without notice.
- Use Pub/Sub only where a missed message is harmless or corrected by a TTL or a reload on reconnect.
- Work that must be done needs storage and acknowledgement: a list with a processing list, or a stream with a consumer group, both giving at-least-once delivery with idempotent handlers.
- Streams add history, independent consumer groups and pending-entry recovery, making them the most capable Redis messaging tool short of an external broker.
- Sorted sets keep members ranked at all times, so top-N, rank and score queries stay O(log N) at millions of players.
