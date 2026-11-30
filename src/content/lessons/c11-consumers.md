---
summary: A Kafka consumer pulls records from partitions in a poll loop, turns their bytes back into objects, processes them and records how far it has got. You will learn how poll() works, when to subscribe or assign, how to measure and read consumer lag, how to survive poison messages, and which timeouts decide whether a slow consumer is thrown out of its group.
difficulty: intermediate
minutes: 55
objectives:
  - Write a correct consumer poll loop with manual commits and a clean shutdown
  - Explain the difference between a consumer's position and its committed offset, and how auto.offset.reset applies
  - Choose between subscribe() and assign() for a given tool or service
  - Calculate consumer lag, read kafka-consumer-groups output and decide whether lag is a problem
  - Handle deserialization failures without blocking a partition forever
  - Explain max.poll.interval.ms and session.timeout.ms and fix a consumer that keeps being kicked out of its group
---

## Introduction

The order service from [[c11-producers]] writes an `OrderPlaced` event for every checkout. The billing service needs to read those events, charge each card, and never charge one twice or skip one. The search service needs the same events to update its index, at its own pace. Each of them does its reading through a **consumer**: a client object, `KafkaConsumer` in Java, that fetches records from a topic's partitions and hands them to application code.

Kafka consumers **pull**. The broker does not push records to them; the consumer asks for the next records after a given offset, as fast or as slowly as it can handle them. That one design decision explains most of what this lesson covers. Because the consumer drives, it must loop forever calling `poll()`. Because it reads from a durable log, it must remember its place — the offset — and decide when to record it. Because the broker cannot tell a slow consumer from a dead one, there are timeouts that eject consumers which stop polling. And because records are only bytes until the consumer interprets them, a record it cannot interpret can stop it in its tracks.

The nested sections teach each piece: the Consumer API and `poll()`, `subscribe()` versus `assign()`, consumer lag, deserialization and poison messages, and the `max.poll.interval.ms` and session timeouts. Settings and defaults are those of the Apache Kafka Java client 3.x and 4.0. How a group divides partitions among its members is introduced here and taught fully in [[c11-consumer-groups]] and [[c11-rebalancing]].

## Before you start

- [[c11-kafka-foundations]] — records, offsets and the idea that the log is kept after it is read, so many consumers can read it independently.
- [[c11-partitions]] — ordering holds within a partition, and a partition is the unit of parallelism for consumers.
- [[c11-producers]] — especially the serialization section; a consumer's deserializer must match the producer's serializer.
- Java basics: loops, exceptions, threads and `try`/`finally`.

## The intuition

Picture a library's newspaper archive, where each newspaper (partition) is a numbered stack of daily issues that only grows. A reader (consumer) sits with a bookmark in each stack it is responsible for. It takes the next few issues (`poll()`), reads them (processing), and moves its bookmark forward. Every so often it writes the bookmark position into the library's register at the front desk (committing offsets), so that if the reader goes home sick, a replacement can sit down and continue from the registered position.

Two rules follow from this picture. If the reader writes the bookmark down *before* reading the issues and then goes home, the replacement skips those issues — data lost to processing. If it reads them and goes home *before* writing the bookmark down, the replacement reads them again — duplicates. Choosing when to commit is choosing which of these you prefer. The librarian also checks on readers: one who has not picked up a new issue for a long time is assumed to have left, and their stacks are given to someone else.

Where the picture misleads: reading an issue does not remove it. Every reader group has its own bookmarks, and the issues stay until the topic's retention deletes them.

## Position, committed offset and auto.offset.reset

Two numbers per partition drive everything a consumer does, and mixing them up causes many bugs.

The **position** is the offset of the next record this consumer will be given. It lives in the consumer's memory and advances every time `poll()` returns records. The **committed offset** is the position the consumer has *saved* in Kafka, in the internal topic `__consumer_offsets`, under its `group.id`. It is what a restarted or replacement consumer resumes from. By convention the committed offset is the offset of the next record to read — after processing offset 41, you commit 42.

When a consumer starts reading a partition, it asks for the group's committed offset. If one exists, it starts there. If none exists (a brand-new group, or the committed offset has been deleted by retention), **`auto.offset.reset`** decides: `latest` (the default) starts at the end and sees only records written from now on; `earliest` starts at the oldest retained record; `none` throws an exception so that a human decides. A new group created with `earliest` on a topic retaining seven days of data will process all seven days — sometimes exactly what you want for a new read model, sometimes a flood of duplicate emails. The setting does nothing once the group has committed offsets.

```mermaid title="Where a consumer starts reading"
flowchart TD
  A["Partition assigned"] --> B{"Committed offset for this group?"}
  B -->|"yes, and still retained"| C["Start at committed offset"]
  B -->|"no, or deleted by retention"| D{"auto.offset.reset"}
  D -->|latest| E["Start at log end: only new records"]
  D -->|earliest| F["Start at oldest retained record"]
  D -->|none| G["Throw NoOffsetForPartitionException"]
```

## Consumer API and poll() {#c11-consumer-api}

The **Consumer API** is the set of Java types an application uses to read from Kafka: `KafkaConsumer<K, V>` (the client), `ConsumerRecords<K, V>` (the batch one `poll()` returns), `ConsumerRecord<K, V>` (one record, with its topic, partition, offset, timestamp, headers, key and value) and the commit methods. At its centre is **`poll()`**, the method that fetches the next records and, as a side effect, keeps the consumer alive in its group.

### A complete poll loop

```java title="BillingConsumer.java"
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.errors.WakeupException;
import org.apache.kafka.common.serialization.StringDeserializer;
import java.time.Duration;
import java.util.List;
import java.util.Properties;

public class BillingConsumer {
    public static void main(String[] args) {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:9092");
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "billing");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false); // commit after processing
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");

        KafkaConsumer<String, String> consumer = new KafkaConsumer<>(props);
        Thread mainThread = Thread.currentThread();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            consumer.wakeup(); // the only KafkaConsumer method safe to call from another thread
            try { mainThread.join(); } catch (InterruptedException ignored) { }
        }));

        try {
            consumer.subscribe(List.of("orders"));
            while (true) {
                ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(500));
                for (ConsumerRecord<String, String> r : records) {
                    System.out.printf("p%d@%d key=%s value=%s%n",
                            r.partition(), r.offset(), r.key(), r.value());
                    // charge the card here; must be idempotent (see below)
                }
                if (!records.isEmpty()) consumer.commitSync(); // offsets of this batch
            }
        } catch (WakeupException e) {
            // expected on shutdown: poll() was interrupted by wakeup()
        } finally {
            consumer.close(); // commits nothing by itself here; leaves the group promptly
        }
    }
}
```

This program needs the `kafka-clients` library and a broker, so it was not run for this lesson. Against a topic holding the three order events from [[c11-kafka-foundations]] it prints lines such as `p1@0 key=order-1 value=PLACED`, with partitions depending on the key hashes.

Walk through what each part is for:

- **`group.id`** names the consumer group. Committed offsets are stored per group, and consumers with the same group id share the topic's partitions between them. `subscribe()` requires a group id.
- **`subscribe(List.of("orders"))`** joins the group and lets the group coordinator assign partitions. The call itself does nothing on the network; the joining happens inside the first `poll()`.
- **`poll(timeout)`** returns as soon as it has records, or after the timeout with an empty batch. It is also where the consumer joins the group, takes part in rebalances, runs rebalance callbacks and sends automatic commits. A consumer that stops calling `poll()` stops doing all of these.
- **`commitSync()`** with no arguments commits the current position for every assigned partition, which after the loop means "everything this poll returned". It blocks until the broker confirms and retries retriable errors. `commitAsync()` does not block and does not retry; a common pattern is `commitAsync()` inside the loop and a final `commitSync()` on shutdown.
- **`wakeup()`** makes a blocked or future `poll()` throw `WakeupException`. `KafkaConsumer` is **not thread-safe**: every other method must be called from the thread that owns the consumer, so the shutdown hook can only signal it.
- **`close()`** leaves the group immediately, so its partitions are reassigned at once instead of after a session timeout.

### What poll() actually does

A consumer sends **fetch requests** to the leaders of its assigned partitions (or, since Kafka 2.4, to a nearby follower if the cluster is configured for rack-aware fetching). The broker answers when it has at least `fetch.min.bytes` (default 1 byte) or after `fetch.max.wait.ms` (default 500 ms). Responses are buffered in the client, and each `poll()` hands back at most **`max.poll.records`** (default 500) from that buffer, prefetching the next data in the background. So `max.poll.records` does not change how much is fetched over the network; it changes how much work your loop gets per iteration, which matters for the poll interval discussed later.

Records come back in offset order within each partition. Across partitions there is no ordering at all, so code that needs "everything about order 42 in order" relies on the producer having keyed by order id.

### Committing: when, and what it means

The commit position decides the **delivery semantics** of your consumer:

| Pattern | Semantics | Failure case |
|---|---|---|
| Process, then commit | **At-least-once** | Crash after processing, before commit: the batch is processed again |
| Commit, then process | **At-most-once** | Crash after commit, before processing: the batch is never processed |
| Auto-commit (`enable.auto.commit=true`, the default) | At-least-once if processing finishes inside the loop | Commits run in `poll()` every `auto.commit.interval.ms` (5 s) and cover records returned by *earlier* polls |

Auto-commit is safer than its reputation if, and only if, each record is fully processed before the next `poll()`. It becomes at-most-once the moment you hand records to another thread and loop around: the next poll commits offsets for records the worker has not finished. Most services that care about every record disable auto-commit and commit after processing, and make processing idempotent so the at-least-once replays are harmless ([[c11-idempotent-consumers]]). Commit modes in detail are the subject of [[c11-auto-vs-manual-commit]] and [[c11-commit-sync-async]].

Two more settings matter for correctness. **`isolation.level`** is `read_uncommitted` by default; set it to `read_committed` to hide records from aborted or open producer transactions. And **`pause(partitions)`** / **`resume(partitions)`** stop fetching from chosen partitions while still calling `poll()` — the standard tool for back-pressure when a downstream system is slow.

In Spring Boot, `@KafkaListener` runs this loop for you in a listener container. `AckMode.RECORD` or `BATCH` commits after the listener returns, and `MANUAL` / `MANUAL_IMMEDIATE` hand you an `Acknowledgment` to call yourself. The poll, commit and timeout rules in this lesson still apply underneath.

## Subscribe vs assign {#c11-subscribe-assign}

A consumer can get its partitions in two ways. With **`subscribe()`** it names topics and lets its consumer group decide which partitions it reads, rebalancing automatically as members join and leave. With **`assign()`** it names exact partitions itself, and no group coordination happens at all. The first is how almost every service consumes; the second is for tools and special cases that need full control.

### subscribe(): group management

```java
consumer.subscribe(List.of("orders", "refunds"));
consumer.subscribe(java.util.regex.Pattern.compile("orders\\..*")); // e.g. orders.eu, orders.us
consumer.subscribe(List.of("orders"), rebalanceListener);          // be told about changes
```

When you subscribe, the consumer joins the group named by `group.id`, and the group's coordinator (a broker) arranges for the group's partitions to be divided among its live members. Start a second instance with the same group id and some partitions move to it; stop one and its partitions move to the survivors. Pattern subscriptions also pick up matching topics created later. A **`ConsumerRebalanceListener`** gets `onPartitionsRevoked` before partitions are taken away (the moment to commit what you have processed) and `onPartitionsAssigned` after new ones arrive (the moment to load state or seek). How the division and the rebalance protocol work is taught in [[c11-consumer-groups]] and [[c11-rebalancing]].

### assign(): manual control

```java
TopicPartition p0 = new TopicPartition("orders", 0);
TopicPartition p1 = new TopicPartition("orders", 1);
consumer.assign(List.of(p0, p1));
consumer.seekToBeginning(List.of(p0)); // or consumer.seek(p1, 1_000L)
```

With `assign()`, this consumer reads exactly `orders-0` and `orders-1`, regardless of what other consumers are doing. There is no join, no heartbeat to a coordinator, no rebalance and no automatic failover: if this process dies, nobody takes over its partitions. A `group.id` is optional. Without one you cannot commit offsets (a commit throws `InvalidGroupIdException`), so you track positions yourself; with one, commits are stored under that group id, but the group does not coordinate anything — two assigned consumers sharing a group id can overwrite each other's offsets.

`seek(partition, offset)`, `seekToBeginning` and `seekToEnd` move the position. They work with both styles, but with `subscribe()` you may only seek partitions currently assigned to you, which usually means inside `onPartitionsAssigned`.

### Choosing

| Need | Use | Why |
|---|---|---|
| A service that processes a topic and should scale and fail over | `subscribe()` | The group spreads partitions and reassigns them when instances die |
| A CLI that dumps partition 3 from offset 5,000 | `assign()` + `seek()` | No group join, no side effects on other consumers |
| Rebuilding a local cache or state store from one partition at startup | `assign()` | Read a known partition from the beginning to the end, then stop |
| A framework that manages its own partition ownership (Kafka Streams standby tasks, some connectors) | `assign()` | Ownership is decided elsewhere |
| A replay or reprocessing job | Either; often `assign()` with explicit start offsets | Precise start and stop points |

The two styles cannot be mixed on one consumer: calling `assign()` after `subscribe()` (or the reverse) throws `IllegalStateException` until you call `unsubscribe()`. Choose per consumer instance.

> [!TIP] The console consumer uses both
> `kafka-console-consumer.sh --topic orders --partition 2 --offset 100` uses `assign()` under the hood, while the same command with `--group audit` instead subscribes and commits offsets for the `audit` group. That makes it an easy way to see the difference: only the second appears in `kafka-consumer-groups.sh --list`.

## Deserialization and poison messages {#c11-deserialization}

**Deserialization** is the consumer-side reverse of serialization: turning the key and value bytes of a record back into objects. A **poison message** (or poison pill) is a record the consumer cannot deserialize or cannot process, no matter how many times it tries. Handled naively, one poison message stops a whole partition, because the consumer cannot move past a record it cannot read.

### Deserializers

A deserializer implements `org.apache.kafka.common.serialization.Deserializer<T>`, whose core method is `T deserialize(String topic, byte[] data)`. The client ships the mirror images of the serializers — `StringDeserializer`, `LongDeserializer`, `ByteArrayDeserializer` and so on — configured with `key.deserializer` and `value.deserializer`. JSON, Avro and Protobuf deserializers come from Jackson-based libraries, Spring, or the Schema Registry client. The deserializer must match what the producer wrote: a `LongDeserializer` reading keys written by `StringSerializer` either throws (wrong length) or silently produces nonsense numbers.

Deserialization happens inside `poll()`, while the client converts fetched bytes into `ConsumerRecord`s. So a failure surfaces as an exception thrown from `poll()`, before your loop sees any record of that batch from that partition. Since Kafka 2.8 that exception is a `RecordDeserializationException`, which carries the `topicPartition()` and `offset()` of the bad record.

### Why a poison message loops forever

The consumer's position does not move past a record that failed to deserialize. The next `poll()` fetches from the same position and fails on the same bytes, forever. The program below models one partition whose offset 2 holds bytes that are not a number, first with a naive loop and then with one that skips and records the bad offset.

```java title="PoisonDemo.java"
import java.util.*;

public class PoisonDemo {
    // Raw bytes in one partition; offset 2 holds bytes the consumer cannot parse.
    static final List<String> PARTITION = List.of("10", "20", "oops", "40");

    static int deserialize(String raw, int offset) {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            throw new IllegalStateException("cannot deserialize offset " + offset);
        }
    }

    // One poll: return records from 'position' until the end, failing on a bad one.
    static List<Integer> poll(int position) {
        List<Integer> out = new ArrayList<>();
        for (int off = position; off < PARTITION.size(); off++) {
            out.add(deserialize(PARTITION.get(off), off));
        }
        return out;
    }

    public static void main(String[] args) {
        System.out.println("-- naive loop: retries the same position --");
        int position = 2; // offsets 0 and 1 were already processed and committed
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                System.out.println("processed " + poll(position));
            } catch (IllegalStateException e) {
                System.out.println("attempt " + attempt + ": " + e.getMessage());
            }
        }

        System.out.println("-- skip-and-park loop --");
        List<String> deadLetters = new ArrayList<>();
        position = 2;
        while (position < PARTITION.size()) {
            try {
                List<Integer> values = poll(position);
                System.out.println("processed " + values);
                position += values.size();
            } catch (IllegalStateException e) {
                deadLetters.add("offset " + position + " raw=" + PARTITION.get(position));
                position++; // like consumer.seek(partition, badOffset + 1)
            }
        }
        System.out.println("dead letters " + deadLetters);
    }
}
```

```output
-- naive loop: retries the same position --
attempt 1: cannot deserialize offset 2
attempt 2: cannot deserialize offset 2
attempt 3: cannot deserialize offset 2
-- skip-and-park loop --
processed [40]
dead letters [offset 2 raw=oops]
```

The naive loop fails on offset 2 on every attempt, and offset 3, a perfectly good record, is never processed. In a real consumer the loop would spin forever, the logs would fill with the same stack trace, and lag on that partition would grow without bound while other partitions carried on — which is often how the problem is noticed. The second loop records offset 2 as a dead letter, moves the position past it, and processes offset 3.

### Handling it in a real consumer

With the plain Java client, catch the exception, park the bad record and seek past it:

```java
try {
    records = consumer.poll(Duration.ofMillis(500));
} catch (org.apache.kafka.common.errors.RecordDeserializationException e) {
    deadLetters.record(e.topicPartition(), e.offset(), e); // log, metric, or DLQ topic
    consumer.seek(e.topicPartition(), e.offset() + 1);     // skip only the bad record
    continue;
}
```

This fragment sits inside the poll loop shown earlier; `deadLetters` stands for whatever your service uses to keep failed records. It skips exactly one offset in one partition and leaves every other partition's position alone.

Spring for Apache Kafka packages the same idea. Wrapping the real deserializer in **`ErrorHandlingDeserializer`** makes it catch the failure and return a `null` value with the exception in a header, so `poll()` succeeds. The container's `DefaultErrorHandler` then sees the failed record, does not retry it (a deserialization failure is not retryable), and hands it to a `DeadLetterPublishingRecoverer`, which writes the original bytes to a dead-letter topic (by default `<topic>.DLT`) and commits past it.

The same thinking applies to records that deserialize but fail in your handler — a field that violates a business rule, a reference to a customer that does not exist. Retrying a few times with a backoff makes sense for transient causes like a database timeout; a record that fails deterministically should go to a **dead-letter queue (DLQ)** after the retries, so the partition keeps moving. DLQ design, replay and retry topics are covered in [[c11-dlq]] and [[c11-retry-topics]].

> [!IMPORTANT] Skipping is a decision, not a fix
> Seeking past a poison record keeps the consumer alive, but the event is now missing from everything downstream. Always keep the original bytes, partition and offset somewhere a human or a replay job can act on, and alert on the dead-letter rate.

The best defence is upstream: a schema registry with compatibility checks rejects incompatible bytes at the producer, so poison messages caused by schema drift never enter the topic.

## max.poll.interval and session timeout {#c11-max-poll}

A consumer group must notice when a member can no longer do its job, so that its partitions go to someone who can. Kafka uses two independent checks. The **session timeout** detects a consumer *process* that has died or lost the network: if the coordinator hears no heartbeat for `session.timeout.ms`, the member is removed. The **poll interval** detects a consumer that is alive but *stuck*: if the application does not call `poll()` within `max.poll.interval.ms`, the member leaves the group. Both end the same way — a rebalance that moves the member's partitions — but they catch different failures and are tuned differently.

### Two threads, two clocks

Since Kafka 0.10.1 the Java consumer sends heartbeats from a background thread, separately from your poll loop. That separation is why there are two settings:

| Setting | Default | Detects | Clock resets when |
|---|---|---|---|
| `session.timeout.ms` | 45,000 ms (10,000 before Kafka 3.0) | Crashed process, network partition, long GC pause | A heartbeat reaches the coordinator |
| `heartbeat.interval.ms` | 3,000 ms | — (how often heartbeats are sent; keep it under a third of the session timeout) | — |
| `max.poll.interval.ms` | 300,000 ms (5 minutes) | Processing that takes too long between polls, a deadlock, a blocked downstream call | Your thread calls `poll()` |

With only a session timeout (as before 0.10.1), a consumer had to keep processing short enough to heartbeat in time. With the background thread, a consumer can spend minutes on a batch and still be "alive" — so a second limit is needed to catch a consumer whose heartbeat thread is happy while its processing thread is stuck forever.

### What happens when processing is too slow

Suppose each record takes 1 second to process (a slow payment API) and `max.poll.records` is 500. One batch takes 500 seconds, longer than the 300-second poll interval.

| Time | Consumer thread | Heartbeat thread | Group |
|---|---|---|---|
| 0 s | `poll()` returns 500 records; starts processing | Heartbeats every 3 s | Member owns partitions 0–2 |
| 300 s | Still processing record 300 | Notices the poll interval expired; sends a leave-group request | Rebalance: partitions 0–2 go to another member |
| 300–500 s | Keeps processing records 300–499 | — | The new owner starts from the last *committed* offset and processes records 0–499 again |
| 500 s | Calls `commitSync()`: throws `CommitFailedException` because it no longer owns the partitions | — | — |
| 500 s+ | Next `poll()` rejoins the group, triggering another rebalance | — | Cycle can repeat |

The symptoms are the ones the notes for this topic list: duplicate processing, `CommitFailedException` in the logs, and frequent rebalances — and if every member is equally slow, a rebalance storm in which the group never makes progress ([[c11-rebalance-storms]]).

### Fixing a slow consumer

Work on the cause, in roughly this order:

1. **Reduce work per poll.** Lower `max.poll.records` so one batch finishes well inside the interval. With 1-second records, `max.poll.records=100` gives 100 seconds per batch against a 300-second limit. This is usually the first and cheapest fix.
2. **Make processing faster.** Batch database writes, call downstream APIs in bulk, add timeouts to every outbound call so a hung dependency cannot freeze the loop.
3. **Raise `max.poll.interval.ms`** when long processing is legitimate (for example a 10-minute video transcode per record). The cost is slower detection of a truly stuck consumer, and longer rebalances, because a rebalance waits for members to reach their next `poll()`.
4. **Process asynchronously with `pause()`.** Hand records to a worker pool, `pause()` the partitions, keep calling `poll()` (which returns nothing for paused partitions but keeps the member in the group), and `resume()` and commit when the work is done. This keeps the poll interval short but makes offset tracking and per-partition ordering your responsibility.

Tune the session timeout separately. Lowering it detects crashed instances faster but makes long garbage-collection pauses or brief network blips look like crashes; the 45-second default (raised from 10 seconds in Kafka 3.0 for exactly that reason) suits most services. **Static membership** (`group.instance.id`) lets a restarting instance rejoin within the session timeout without any rebalance, which makes rolling deployments much calmer.

### The new consumer group protocol (Kafka 4.0)

Kafka 4.0 made the next-generation group protocol from KIP-848 generally available (`group.protocol=consumer` on the client). Under it, heartbeats go to the broker-side coordinator and the session timeout is a broker setting (`group.consumer.session.timeout.ms`, default 45 s); the client settings `session.timeout.ms` and `heartbeat.interval.ms` are not used and are rejected if set. `max.poll.interval.ms` still applies on the client exactly as above. The classic protocol remains the default for the Java client in 4.0, so check which one your consumers use before tuning.

## Consumer lag {#c11-consumer-lag}

**Consumer lag** is how far a consumer group is behind the end of a partition: the number of records written but not yet consumed (committed) by that group. For one partition,

`lag = log-end offset − committed offset`

where the **log-end offset** is the offset the next produced record will receive. A group's total lag is the sum over its partitions. Lag is the most important health signal a consumer has, because it measures the thing users care about — how stale downstream data is — rather than whether the process is running.

### Reading lag

The command-line tool reports it per partition:

```bash
kafka-consumer-groups.sh --bootstrap-server localhost:9092 --describe --group billing
```

Its output has one row per partition with columns `GROUP`, `TOPIC`, `PARTITION`, `CURRENT-OFFSET` (the committed offset), `LOG-END-OFFSET`, `LAG`, `CONSUMER-ID`, `HOST` and `CLIENT-ID`. The consumer also exposes a client-side metric, `records-lag-max`, the largest lag across its assigned partitions as of its last fetch.

A single number says little. What matters is the **trend**, and whether lag is spread evenly. The simulation below compares two snapshots of the same group taken a minute apart.

```java title="LagDemo.java"
import java.util.*;

public class LagDemo {
    record PartitionState(int partition, long logEndOffset, long committedOffset) {
        long lag() { return logEndOffset - committedOffset; }
    }

    public static void main(String[] args) {
        // Two snapshots of group "billing" on topic "orders", taken 60 seconds apart.
        List<PartitionState> t0 = List.of(new PartitionState(0, 1_000, 990),
                new PartitionState(1, 1_200, 1_200), new PartitionState(2, 900, 400));
        List<PartitionState> t60 = List.of(new PartitionState(0, 1_600, 1_590),
                new PartitionState(1, 1_800, 1_795), new PartitionState(2, 1_500, 700));

        System.out.println("PARTITION  LOG-END  COMMITTED  LAG-60s-AGO  LAG-NOW  TREND");
        for (int i = 0; i < t0.size(); i++) {
            PartitionState a = t0.get(i), b = t60.get(i);
            // Small changes are noise; a partition falling further behind each minute is not.
            String trend = b.lag() - a.lag() > 100 ? "FALLING BEHIND" : "keeping up";
            System.out.printf("%9d  %7d  %9d  %11d  %7d  %s%n", b.partition(), b.logEndOffset(),
                    b.committedOffset(), a.lag(), b.lag(), trend);
        }
        long total = t60.stream().mapToLong(PartitionState::lag).sum();
        System.out.println("total lag now = " + total);
    }
}
```

```output
PARTITION  LOG-END  COMMITTED  LAG-60s-AGO  LAG-NOW  TREND
        0     1600       1590           10       10  keeping up
        1     1800       1795            0        5  keeping up
        2     1500        700          500      800  FALLING BEHIND
total lag now = 815
```

Partitions 0 and 1 have small lag that stays roughly constant: the group consumes as fast as producers write, and the lag is only the records in flight between a write and the next commit. Partition 2 is the problem. Its lag grew from 500 to 800 in a minute because 600 records arrived and only 300 were consumed. At that rate it will never catch up. Total lag (815) would hide this — two healthy partitions average away one failing one — which is why alerting looks at per-partition lag and its rate of change.

### What lag tells you, and what causes it

Steady small lag is normal. Growing lag means consumption rate < production rate on at least one partition. The usual causes, and how to tell them apart:

- **Slow processing everywhere.** All partitions grow. The fix is faster handlers or more consumers — but only up to the partition count, since each partition is read by one member of a group ([[c11-one-partition-one-consumer]]).
- **A hot partition.** One partition grows while others are fine, because one key gets far more traffic ([[c11-hot-partitions]]). More consumers will not help; that partition is still read by one of them.
- **A stuck partition.** Lag grows on one partition and its committed offset does not move at all: often a poison message, or a handler blocked on one record.
- **Rebalancing.** Lag rises for every partition during repeated rebalances, because nobody consumes while partitions move.
- **A traffic burst.** Lag jumps and then falls back. Usually fine if it recovers within your freshness target.

Records are measured in offsets, but people care about time. "50,000 records behind" may be two seconds or two hours depending on throughput, so production monitoring often converts lag to **time lag** — the age of the oldest unconsumed record — using tools such as Burrow, Kafka exporters for Prometheus, or a managed platform's metrics. Alert on time lag against the freshness the business needs (for example, "billing must be under 60 seconds behind"), and on lag that keeps growing. Alerting design is the subject of [[c11-consumer-lag-alerting]].

Two details avoid confusion. For a `read_committed` consumer, the relevant end is the **last stable offset** (records of open transactions are not yet readable), not the raw log end. And lag is computed from *committed* offsets, so a consumer that processes quickly but commits rarely shows lag that is higher than the true processing gap.

> [!NOTE] Lag can drop for the wrong reason
> If a group falls so far behind that retention deletes records it has not read, its committed offset becomes invalid and `auto.offset.reset` moves it — with `latest`, straight to the end. Lag "recovers" instantly while the deleted records were never processed. Watch for offset-out-of-range resets in consumer logs.

## In real systems

A production billing consumer built with Spring Boot typically looks like this:

```yaml title="application.yml"
spring:
  kafka:
    consumer:
      group-id: billing
      auto-offset-reset: earliest
      enable-auto-commit: false
      max-poll-records: 100
      key-deserializer: org.apache.kafka.common.serialization.StringDeserializer
      value-deserializer: org.springframework.kafka.support.serializer.ErrorHandlingDeserializer
      properties:
        spring.deserializer.value.delegate.class: org.springframework.kafka.support.serializer.JsonDeserializer
        isolation.level: read_committed
        group.instance.id: ${HOSTNAME}
    listener:
      ack-mode: record
      concurrency: 3
```

Each of those lines answers a section of this lesson. Auto-commit is off and the container commits after each record is handled (at-least-once), and the handler deduplicates on the order id so replays do not double-charge. `max.poll.records=100` keeps a batch well inside the poll interval even when the payment provider is slow. `ErrorHandlingDeserializer` plus a dead-letter recoverer stops poison messages from blocking a partition. `concurrency: 3` runs three consumers in the instance, useful only if the topic has at least as many partitions as total consumers across instances. Static membership keeps rolling deployments from triggering rebalances. Dashboards show per-partition lag and time lag, the dead-letter rate and the rebalance rate.

Other common shapes: search indexers and cache updaters consume with large batches and bulk writes; audit and replay tools use `assign()` with explicit offsets; change-data-capture sinks (Kafka Connect) run the same poll loop inside the Connect framework; Kafka Streams applications wrap it with state stores and exactly-once processing.

## Trade-offs and alternatives

The pull model gives consumers control over their own pace, which is why a slow consumer never harms producers or other groups — its lag just grows. The price is that every consumer is an active loop with timeouts to respect, offsets to manage and failure modes (stuck partitions, poison messages, rebalances) that a push-based queue would handle inside the broker.

Inside the consumer, the main dials pull in opposite directions:

- **Commit early vs commit late.** Committing before processing risks loss; committing after risks duplicates. Almost everyone picks duplicates plus idempotent handlers.
- **Big batches vs short poll intervals.** Larger `max.poll.records` amortises per-poll overhead and enables bulk writes, but lengthens each iteration towards `max.poll.interval.ms`.
- **Simple loop vs parallel processing.** One thread per consumer keeps per-partition order trivially. Parallel processing of one partition's records raises throughput but must re-impose ordering per key and track offsets carefully; libraries such as Confluent's Parallel Consumer exist for this.
- **Fast failure detection vs false alarms.** Short session timeouts catch crashes sooner but misfire on GC pauses.

Alternatives depend on the job. Kafka Connect sink connectors replace hand-written consumers for moving data into databases and search engines. Kafka Streams replaces them for stateful transformations. Share groups (KIP-932, early access in Kafka 4.0, preview in 4.1) add queue-like consumption in which several consumers share one partition with per-record acknowledgement, for work queues where ordering does not matter. For synchronous request-response, HTTP or gRPC remains simpler than any consumer.

## Common mistakes

> [!MISTAKE] Sharing one KafkaConsumer between threads
> `KafkaConsumer` is not thread-safe. Calling `poll()` or `commitSync()` from two threads throws `ConcurrentModificationException`. Use one consumer per thread, or one polling thread that hands records to workers, and call only `wakeup()` from elsewhere.

- **Auto-commit with asynchronous processing.** Handing records to an executor and looping back to `poll()` lets auto-commit commit records that are still being processed; a crash loses them. Commit only offsets whose processing finished.
- **`auto.offset.reset=earliest` on a new group in production without thinking.** The new group replays the whole retained topic, possibly sending months of emails again. Decide deliberately, or reset offsets to a chosen point with `kafka-consumer-groups.sh --reset-offsets` before starting.
- **Committing the offset of the last processed record.** The committed offset is the *next* record to read; committing `offset` instead of `offset + 1` reprocesses one record per partition on every restart. `commitSync()` with no arguments gets this right; manual offset maps are where it goes wrong.
- **Long blocking calls in the loop.** A downstream call with no timeout can exceed `max.poll.interval.ms`, eject the consumer and cause duplicates. Put timeouts on every outbound call and size `max.poll.records` from the worst case.
- **Retrying a poison message forever.** A failure that will never succeed blocks its partition. Distinguish retryable from non-retryable errors and send the latter to a DLQ.
- **More consumers than partitions.** Extra group members sit idle. Scale partitions first.
- **Not closing the consumer.** Without `close()`, the group waits a full session timeout before reassigning the dead member's partitions.

## Interview perspective

**"How does a Kafka consumer work?"** Describe the pull model and the poll loop: subscribe with a group id, `poll()` fetches batches from partition leaders, process, commit the next offset to `__consumer_offsets`, with heartbeats on a background thread. Mention that `poll()` also drives group membership.

**"earliest vs latest?"** They only apply when the group has no valid committed offset. A strong answer adds the production trap (a new group replaying everything) and the retention trap (a group so far behind that its offset was deleted).

**"Your handler takes two minutes per batch and the group keeps rebalancing. What is happening?"** Walk through `max.poll.interval.ms`, the leave-group, the reassignment, the duplicates and the `CommitFailedException`, then the fixes in order: fewer records per poll, faster processing, a higher interval, or pause-and-process-asynchronously.

**"subscribe or assign?"** `subscribe` for services that need scaling and failover through a group; `assign` for tools, replays and frameworks that manage ownership themselves — with no rebalance and no failover.

**"How do you handle a message that cannot be deserialized?"** It stalls the partition because the position cannot move past it. Catch `RecordDeserializationException`, record the bytes and offset, seek to `offset + 1`; in Spring, `ErrorHandlingDeserializer` with a dead-letter recoverer. Add the upstream fix: schema registry compatibility.

**"How do you monitor consumers?"** Per-partition lag and its trend, time lag against a freshness target, rebalance frequency, dead-letter rate and handler latency — not just "is the process up".

## Practice

1. Modify `BillingConsumer` to commit with `commitAsync()` in the loop and `commitSync()` once on shutdown. Explain why the final synchronous commit matters.
2. A consumer processes each record in 2 s with default settings. Compute the largest safe `max.poll.records` with a 50% safety margin on `max.poll.interval.ms`.
3. Extend `PoisonDemo` so that a record that deserializes but fails processing is retried three times before being parked, while a deserialization failure is parked immediately.
4. Using the `LagDemo` numbers, compute the consumption rate of partition 2 in records per second, and how many more consumers would help if the topic has three partitions.
5. Write a small tool outline that prints the last 10 records of every partition of a topic. Which of `subscribe()` and `assign()` does it use, and which seek calls?

```quiz
Q: A brand-new consumer group with auto.offset.reset=latest subscribes to a topic that already holds a million records. What does it read first?
- [ ] The oldest retained record, because a new group always starts at the beginning
- [x] Only records produced after it was assigned its partitions
- [ ] Nothing, until an administrator commits a starting offset
- [ ] The last committed offset of any other group on the same topic
> With no committed offset for this group, auto.offset.reset applies, and latest starts at the
> log end. Offsets are stored per group, so other groups' positions are irrelevant. Waiting for
> an administrator is what none would do, by throwing an exception instead.
```

```quiz
Q: A consumer's handler takes 400 seconds for one poll's batch, with default settings. What happens?
- [ ] The session times out after 45 seconds because no heartbeats are sent during processing
- [x] After 300 seconds the consumer leaves the group, its partitions are reassigned, and its later commit fails
- [ ] Nothing, because the background heartbeat thread keeps the consumer in the group indefinitely
- [ ] The broker stops delivering records to that consumer but keeps its partition assignment
> Heartbeats continue on a background thread, so the session timeout is not the issue. That is
> exactly why max.poll.interval.ms (300 s by default) exists: it catches a live consumer that is
> not polling. The partitions go to another member, which reprocesses from the last commit, and
> the original consumer's commit throws CommitFailedException.
```

```quiz
Q: A partition's committed offset has not moved for an hour and its lag keeps growing, while the group's other partitions are healthy. What is the most likely cause?
- [ ] Too few partitions in the topic
- [ ] The producer is using acks=0
- [x] A poison message or a handler stuck on one record in that partition
- [ ] auto.offset.reset is set to earliest
> A committed offset that never moves means the consumer cannot get past one position, which is
> the signature of a poison message or a blocked handler. Too few partitions or a slow handler
> would show slowly rising lag with offsets still advancing. auto.offset.reset only matters when
> no committed offset exists.
```

```quiz
Q: Which statement about assign() is true?
- [ ] It joins the consumer group and rebalances like subscribe(), but with a fixed partition list
- [ ] It requires a group.id
- [x] It reads exactly the listed partitions with no rebalancing and no automatic failover
- [ ] It can be combined with subscribe() on the same consumer to add extra partitions
> assign() bypasses group management completely: no join, no rebalance, and no one takes over if
> the process dies. A group.id is optional and only needed to commit offsets. Mixing it with
> subscribe() on one consumer throws IllegalStateException.
```

## Quick revision {#quick-revision}

- Consumers pull with `poll(timeout)`; `poll()` also joins the group, handles rebalances and runs auto-commits. Stop polling and you stop being a member.
- Position = next offset this consumer will get (memory). Committed offset = saved in `__consumer_offsets` per `group.id`; commit `last processed + 1`.
- `auto.offset.reset` (`latest` default, `earliest`, `none`) applies only with no valid committed offset.
- Process then commit = at-least-once (make handlers idempotent). Commit then process = at-most-once. Auto-commit (5 s, inside `poll()`) is at-least-once only if processing finishes before the next poll.
- `KafkaConsumer` is not thread-safe; `wakeup()` + `WakeupException` + `close()` for clean shutdown.
- `max.poll.records` (500) limits records per poll, not network fetch size.
- `subscribe()`: group-managed, scales, fails over, rebalances. `assign()`: exact partitions, no group coordination, no failover, commits need a `group.id`. Cannot mix.
- Deserialization runs in `poll()`; failures throw `RecordDeserializationException` (2.8+) with partition and offset. Poison messages loop forever unless you seek past them to a DLQ. Spring: `ErrorHandlingDeserializer` + `DeadLetterPublishingRecoverer`.
- `session.timeout.ms` (45 s since 3.0) catches dead processes via heartbeats; `max.poll.interval.ms` (5 min) catches stuck processing. Exceeding it: leave group, rebalance, duplicates, `CommitFailedException`.
- Fix slow consumers: fewer records per poll, faster handlers, higher interval, or `pause()` + async.
- KIP-848 protocol (Kafka 4.0, `group.protocol=consumer`): session timeout moves to the broker.
- Lag = log-end offset − committed offset, per partition. Watch trend and time lag, not one total. One growing partition = hot or stuck; all growing = slow or too few consumers.

## Key takeaways {#key-takeaways}

- A consumer is a loop you own: poll, process, commit, and keep polling often enough to stay in the group.
- Where you commit relative to processing decides between losing records and repeating them; choose repetition and idempotent handlers.
- `subscribe()` is for services that should scale and fail over; `assign()` is for tools that need exact control.
- A record that cannot be deserialized blocks its partition until you deliberately skip it and keep it somewhere safe.
- The session timeout catches dead consumers and the poll interval catches stuck ones; most "rebalancing constantly" bugs are batches that take longer than `max.poll.interval.ms`.
- Lag, read per partition and over time, is the clearest measure of whether consumers are keeping up.
