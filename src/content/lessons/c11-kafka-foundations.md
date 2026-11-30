---
summary: Apache Kafka is a distributed, durable, append-only log that many applications write events to and read events from independently. This lesson builds the mental model everything else in Kafka depends on — the commit log, offsets, how Kafka differs from classic message queues, and what an event record actually contains.
difficulty: beginner
minutes: 50
objectives:
  - Explain what Kafka is and which problems it solves that a database or REST call does not
  - Describe a distributed commit log, offsets and retention, and trace how two consumers read the same log independently
  - Compare Kafka with traditional message brokers on delivery, retention, ordering and replay
  - Distinguish point-to-point from publish/subscribe and show how consumer groups give Kafka both
  - Identify the parts of a Kafka record — key, value, timestamp, headers, offset — and choose a sensible key
---

## Introduction

Picture an online shop. When a customer places an order, several things must happen: stock is reserved, payment is taken, a confirmation email goes out, the analytics dashboard updates, and the fraud model scores the order. The simplest design has the order service call each of those services in turn over HTTP. It works until the email service is down for a deploy and orders start failing, or until the analytics team wants a sixth integration and the order team has to change their code again.

What the shop really needs is a place where the order service can write down "order 42 was placed" once, durably, and where every interested service can read that fact whenever it is ready — now, in five minutes after a restart, or next month when a new service is built and wants the whole history. **Apache Kafka** is that place. It is a distributed system that stores streams of events in order, keeps them for a configurable time, and lets any number of applications read them independently and at their own pace.

Kafka started at LinkedIn around 2010 to move activity data and logs between systems, became an Apache project in 2011, and is now used for event-driven microservices, data pipelines, log aggregation and real-time analytics. This lesson gives you the model under all of that. The following modules build on it: [[c11-eda]] for architecture, [[c11-cluster-architecture]] for brokers and partitions, and the producer and consumer modules for code.

## Before you start

- [[c10-pubsub]] — Redis Pub/Sub is a useful contrast: it delivers messages only to currently connected subscribers and stores nothing.
- Basic networking and client-server ideas from [[c10-redis-foundations]] or any backend lesson.
- Java records and collections, used in the worked example.

No prior Kafka knowledge is assumed.

## The intuition

Think of a ship's logbook. The crew writes entries at the end, in order, and never tears out or rewrites a page. Each entry has a line number. Anyone can read the book: the captain reads from where they last stopped, an auditor reads from page one, and a new officer can start at today's entries. Reading does not remove anything; it only moves the reader's bookmark.

Kafka is that logbook made distributed and durable: the book is split into many volumes spread across machines, each volume is copied to several machines so it survives failures, and old pages are discarded after a retention period rather than kept forever. The analogy fails in one way worth noting: Kafka guarantees order only *within* one volume (a **partition**), not across the whole book.

## What Kafka Is {#c11-what-is-kafka}

Apache Kafka is an open-source **distributed event streaming platform**: a cluster of servers that stores streams of records durably and in order, and lets applications publish records to those streams and subscribe to them. In one sentence, it is a replicated, partitioned, append-only log with a network protocol in front of it.

The vocabulary you need for the rest of Track C's Kafka material is small:

- An **event** (also called a record or message) is a fact that something happened: "order 42 placed at 10:31".
- A **topic** is a named stream of related events, such as `orders` or `page-views`. You can think of it as a table name or folder name for events.
- A topic is split into **partitions**. Each partition is an ordered, append-only sequence of events stored on disk. Partitions let a topic grow beyond one machine and be read in parallel.
- A **broker** is one Kafka server. A **cluster** is a group of brokers that share the partitions between them and keep copies (replicas) of each one.
- A **producer** is an application that writes events to a topic. A **consumer** is an application that reads them.
- An **offset** is the position of an event inside a partition: 0, 1, 2 and so on.

### What it is for

Kafka solves three problems at once, and that combination is what makes it different from other tools.

**Decoupling in time and in knowledge.** A producer writes to a topic without knowing who will read it or whether they are running. Consumers read when they are ready. If a consumer is down for an hour, it catches up afterwards because the events are still stored.

**High throughput.** Kafka is designed for very large volumes — commonly hundreds of thousands to millions of events per second across a cluster — by writing sequentially to disk, relying on the operating system's page cache, batching records, and spreading partitions across brokers. [[c11-pagecache]] explains the internals.

**Durability and replay.** Events are persisted and replicated. They are kept according to a **retention** policy (by default seven days, `log.retention.hours=168`) or compacted to the latest value per key ([[c11-compaction]]), regardless of whether anyone has read them. Any consumer can go back and read again.

### What it is not

Kafka is not a database you query by field — you cannot ask "give me orders over 100 dollars" without reading the stream. It is not a request/response system: a producer does not get an answer from consumers. And it is not a task queue with per-message acknowledgements, priorities and delays out of the box (Kafka 4.0 introduced "queues for Kafka", share groups from KIP-932, as an early-access feature, but the classic model is the log described here).

### Architecture in one picture

```mermaid title="Producers, a topic with three partitions, and two consumer groups"
flowchart LR
  P1[Order service] --> T
  P2[Checkout service] --> T
  subgraph T["topic: orders"]
    A["partition 0"]
    B["partition 1"]
    C["partition 2"]
  end
  T --> G1["group: billing"]
  T --> G2["group: analytics"]
```

Since **Kafka 4.0** (released March 2025) the cluster manages its own metadata with the built-in **KRaft** consensus protocol; earlier versions depended on a separate Apache ZooKeeper ensemble. Older tutorials that start ZooKeeper first describe that previous design. See [[c11-kraft-vs-zookeeper]].

## Distributed Commit Log {#c11-distributed-commit-log}

A **commit log** is a data structure where records are only ever appended to the end, each record receives a sequential position number, and existing records are never modified. A **distributed** commit log splits that log into partitions spread over several machines and replicates each partition so that it survives machine failures. This is the core abstraction of Kafka; almost every Kafka behaviour follows from it.

### Append-only and offsets

When a producer sends a record to partition 0 of `orders`, the broker that leads that partition appends it to the end of the partition's log on disk and assigns the next offset. Offsets are per partition: partition 0 and partition 1 both have an offset 7, and they are unrelated records.

Because records are never changed in place, writes are sequential disk appends, which are fast even on spinning disks and very fast on SSDs. And because reading does not remove anything, many readers can share one log.

### Consumers track their own position

A consumer reads a partition by asking "give me records starting at offset N". After processing, it **commits** its offset — records "I have processed up to here" — so that after a restart it resumes from the right place. Kafka stores committed offsets per consumer group in an internal topic called `__consumer_offsets` ([[c11-offset-storage]]). The broker does not track which individual messages each consumer has seen; it only stores one number per group per partition. That is a big part of why Kafka scales to many consumers.

The program below models one partition and two consumer groups in plain Java, without Kafka, so you can see the mechanics:

```java title="CommitLog.java"
import java.util.*;

public class CommitLog {
    record Event(long offset, String key, String value) {}

    static final List<Event> log = new ArrayList<>();
    static final Map<String, Long> committed = new HashMap<>(); // group -> next offset

    static long append(String key, String value) {
        long offset = log.size();
        log.add(new Event(offset, key, value));
        return offset;
    }

    static void poll(String group) {
        long from = committed.getOrDefault(group, 0L);
        for (long i = from; i < log.size(); i++) {
            Event e = log.get((int) i);
            System.out.println(group + " read " + e);
        }
        committed.put(group, (long) log.size());
    }

    public static void main(String[] args) {
        append("order-1", "PLACED");
        append("order-2", "PLACED");
        poll("billing");
        append("order-1", "SHIPPED");
        poll("billing");
        poll("analytics");            // a new group starts from offset 0
        committed.put("billing", 0L);  // rewind: replay history
        poll("billing");
        System.out.println("log size still " + log.size());
    }
}
```

```output
billing read Event[offset=0, key=order-1, value=PLACED]
billing read Event[offset=1, key=order-2, value=PLACED]
billing read Event[offset=2, key=order-1, value=SHIPPED]
analytics read Event[offset=0, key=order-1, value=PLACED]
analytics read Event[offset=1, key=order-2, value=PLACED]
analytics read Event[offset=2, key=order-1, value=SHIPPED]
billing read Event[offset=0, key=order-1, value=PLACED]
billing read Event[offset=1, key=order-2, value=PLACED]
billing read Event[offset=2, key=order-1, value=SHIPPED]
log size still 3
```

Walk through it. `billing` reads offsets 0–1 and commits 2. A new record lands at offset 2; billing's next poll returns only that one, because its committed position is 2. `analytics` has never committed, so it starts at 0 and sees everything — in real Kafka, where a new group starts is controlled by `auto.offset.reset` (`latest` by default, `earliest` to read from the beginning; see [[c11-from-beginning]]). Resetting billing to 0 replays history, which is how teams reprocess data after fixing a bug. Throughout, the log never shrinks: consumption is a read, not a removal.

### Retention, not deletion on read

Records leave the log only through **retention**: when they are older than `retention.ms` or the partition exceeds `retention.bytes`, whole **segments** (the files a partition is stored in) are deleted, or, with log compaction, older records for a key are removed once a newer one exists. A consumer that falls further behind than the retention window loses data, which is one reason to monitor [[c11-consumer-lag]].

### The "distributed" part

Each partition has one **leader** replica on one broker, which handles writes, and **follower** replicas on other brokers that copy it. Followers that are fully caught up form the **in-sync replica set (ISR)**. If the leader's broker fails, an in-sync follower becomes leader and producers and consumers carry on. With producer setting `acks=all`, a write is acknowledged only after all in-sync replicas have it, so an acknowledged record survives the loss of a broker. Details are in [[c11-isr]] and [[c11-acks]]; for now the key point is that a partition is the unit of ordering, parallelism and replication.

> [!IMPORTANT] Ordering is per partition
> Kafka guarantees that records in one partition are read in the order they were written. There is no ordering across partitions of a topic. If you need all events for order 42 in order, they must go to the same partition — which the record key achieves, as explained below.

## Kafka vs Traditional Messaging {#c11-vs-traditional-messaging}

Traditional message brokers — RabbitMQ, ActiveMQ, IBM MQ, and anything behind the Java Message Service (JMS) API — and Kafka both move messages from producers to consumers, but they are built on different models. A traditional broker is a **queue manager**: it holds messages until a consumer acknowledges them, then deletes them. Kafka is a **log**: it keeps messages for a retention period regardless of consumption, and consumers track their own positions.

| Aspect | Traditional broker (e.g. RabbitMQ classic queues) | Kafka |
|---|---|---|
| Storage model | Messages removed after acknowledgement | Records kept until retention or compaction removes them |
| Who tracks progress | Broker tracks each message's delivery state | Consumer group commits one offset per partition |
| Replay | Generally not possible once acknowledged | Rewind offsets and reread |
| Many independent readers | Copy each message into a queue per reader (exchanges/topics) | Every group reads the same stored log |
| Ordering | Per queue; competing consumers and redelivery can reorder | Per partition |
| Routing | Rich: exchanges, routing keys, headers, priorities, delayed delivery | Minimal: topic plus partition chosen by key |
| Throughput focus | Moderate, low latency per message | Very high, batch-oriented |
| Typical use | Task distribution, request/work queues, complex routing | Event streams, pipelines, many consumers, replay |

The difference in **who tracks progress** has large consequences. A queue broker does per-message bookkeeping: delivered, unacknowledged, redelivered, dead-lettered. That allows features like per-message retries and priorities but costs work per message and makes the broker the bottleneck as consumers multiply. Kafka does almost no per-message bookkeeping, so adding a tenth consumer group costs little beyond the reads.

The **storage model** decides whether replay exists. In a queue, an acknowledged message is gone; to give a new service last week's orders you must get them from somewhere else. In Kafka, a new consumer group reads from the earliest retained offset.

Kafka also gives up things. There is no per-message acknowledgement: committing offset 100 means "everything before 100 is done", so one slow or failing message blocks those after it in the same partition unless you move it aside to a retry or dead-letter topic ([[c11-dlq]]). There are no message priorities and no built-in delayed delivery. Parallelism inside a group is limited by the partition count. If your problem is "distribute independent jobs to workers with retries per job", a traditional queue is often the simpler tool.

> [!NOTE] The lines are blurring
> RabbitMQ added Streams (an append-only log type) in version 3.9, and Kafka 4.0 added share groups as early access. The table compares the classic models, which is still how most systems use each product.

## Point-to-Point vs Pub/Sub {#c11-point-to-point-vs-pubsub}

These are the two classic **messaging models**, describing how many consumers receive each message. In **point-to-point** messaging, each message is delivered to exactly one consumer out of a pool; it is a queue of work. In **publish/subscribe (pub/sub)**, each message is delivered to every subscriber; it is a broadcast.

A point-to-point example is image resizing: 10,000 upload jobs and five worker processes. Each job should be done once, by whichever worker is free. Adding workers shares the load. A pub/sub example is "order placed": billing, email and analytics each need *every* order. Adding a subscriber adds a new independent recipient.

Traditional JMS separated these as two destination types, queues and topics. Kafka provides both through one mechanism, the **consumer group**:

- Within one consumer group, each partition is assigned to exactly one consumer at a time. The group's members therefore *share* the work, which is point-to-point behaviour.
- Different consumer groups each receive the complete stream independently, which is pub/sub behaviour.

```mermaid title="Two groups on one three-partition topic"
flowchart LR
  P0["partition 0"] --> B1["billing-1"]
  P1["partition 1"] --> B2["billing-2"]
  P2["partition 2"] --> B2
  P0 --> A1["analytics-1"]
  P1 --> A1
  P2 --> A1
```

The `billing` group has two instances sharing three partitions; each record is processed by one billing instance. The `analytics` group has one instance reading all partitions; it also gets every record. To scale billing you add instances, up to the number of partitions — a fourth billing instance on a three-partition topic would sit idle, as [[c11-one-partition-one-consumer]] explains. When instances join or leave, the group **rebalances**, reassigning partitions ([[c11-rebalancing]]).

This design is why topic partition count is an important early decision: it is the ceiling on parallelism for each group. The trade-off is covered in [[c11-partition-count]].

> [!MISTAKE] Giving every instance its own group id
> If each instance of a service uses a unique `group.id`, each one forms its own group and receives every message — pub/sub when you wanted work sharing, so every order is billed three times. Instances of one logical service must share a `group.id`.

## Analytics, Logs, Integration and Messaging Use Cases {#c11-use-cases}

Kafka's use cases are the kinds of system where a durable, high-throughput, replayable event stream is the natural backbone. They fall into four broad families, and many companies use one cluster for several of them.

**Messaging between services.** Microservices publish domain events (`OrderPlaced`, `PaymentCaptured`) and other services react, as in the shop from the introduction. Compared with synchronous calls, a slow or failed consumer does not break the producer, and new consumers join without producer changes. This is the subject of [[c11-eda]], and patterns such as [[c11-outbox]] and [[c11-saga]] build on it.

**Activity tracking and real-time analytics.** Kafka's original LinkedIn use: page views, clicks and searches published as events at high volume, consumed by dashboards, recommendation systems and fraud detection. Stream processors such as [[c11-kafka-streams]] or Apache Flink compute rolling counts and aggregates on the fly.

**Log and metrics aggregation.** Applications or agents send logs and metrics to Kafka, which buffers them before indexing systems such as Elasticsearch or a data lake. Kafka absorbs bursts — a spike in log volume fills the topic rather than overwhelming the indexer.

**Data integration and pipelines.** Change Data Capture (CDC) tools such as Debezium read a database's transaction log and publish every row change to Kafka; [[c11-kafka-connect]] connectors then deliver those changes to search indexes, caches, warehouses and other databases. Kafka becomes the central pipe between systems instead of a web of point-to-point jobs.

What these share is that the data is a **stream of facts**, more than one system wants it, and losing it or being unable to reprocess it would be costly. Where none of that holds — a single consumer needing request/response, or a few messages a minute between two services — Kafka's operational cost (a cluster to run, partitions to plan, schemas to govern) may not be worth it; see the trade-offs below and [[c11-vs-flink-pulsar]].

## Events as Key-Value Records with Timestamps {#c11-events-as-records}

In Kafka, every event is stored as a **record**: a small structure with an optional key, a value, a timestamp and optional headers, to which the broker adds the partition and offset. Kafka treats the key and value as opaque byte arrays; your application decides what they mean through **serialization** (JSON, Avro, Protobuf), covered in [[c11-serialization]].

| Field | Set by | Purpose |
|---|---|---|
| Key | Producer (optional) | Chooses the partition; groups related events; used by compaction |
| Value | Producer | The event payload; may be `null` (a "tombstone" in compacted topics) |
| Timestamp | Producer or broker | When the event happened or was appended |
| Headers | Producer (optional) | Metadata key-value pairs: trace ids, content type, schema version |
| Partition, offset | Broker | Where the record is stored |

A realistic `orders` record might look like this (shown as JSON for readability):

```json title="OrderPlaced record"
{
  "key": "order-42",
  "value": {"type": "OrderPlaced", "orderId": "order-42", "customerId": "c-7",
            "totalCents": 4599, "currency": "EUR"},
  "timestamp": 1764498660000,
  "headers": {"traceparent": "00-4bf92f...-01", "schema-version": "3"}
}
```

### The key decides the partition

With the default partitioner, a record with a non-null key goes to partition `hash(key) % partitionCount`, using the murmur2 hash of the serialized key. Therefore **all records with the same key go to the same partition and are read in order**. Keying order events by `orderId` guarantees that `OrderPlaced`, `OrderPaid` and `OrderShipped` for order 42 arrive in that order for every consumer. Records with a null key are spread across partitions (since Kafka 2.4 using a "sticky" strategy that fills a batch for one partition before moving on), with no ordering between them.

Two consequences follow. Changing the partition count changes `hash % count`, so the same key may map to a different partition afterwards, breaking per-key ordering across the change. And a key that is far more common than others creates a **hot partition** ([[c11-hot-partitions]]). Choose a key that matches the unit you need ordered — usually the business entity id — and that has many distinct values. See [[c11-partition-keys]].

### Timestamps

Every record carries a timestamp. The topic setting `message.timestamp.type` decides its meaning: **`CreateTime`** (the default) keeps the timestamp the producer set, normally when the event was created; **`LogAppendTime`** makes the broker overwrite it with the time it appended the record. CreateTime is what stream processors use for **event-time** logic such as "orders per minute", because events can arrive late or out of order. Time-based retention and offset lookup by time (`offsetsForTimes`) also use these timestamps.

### Events are facts

Treat a record as an immutable statement about the past: `OrderPlaced`, not `PlaceOrder`. You cannot edit a record once written; to correct something, publish a new event (`OrderAmountCorrected`). This immutability is what makes replay safe and is explored further in [[c11-eda]].

## Trade-offs and alternatives

Kafka gives decoupling, very high throughput, durable storage, many independent consumers and replay. It costs a distributed system to operate (or pay for as a managed service), careful partition and key design, schema governance, and a more complex consumer model than a queue: offset management, rebalancing and at-least-once delivery that requires idempotent processing ([[c11-idempotent-consumers]]).

Choose a traditional broker such as RabbitMQ for task queues with per-message retry, priorities, delays or complex routing at moderate volume. Choose Redis Pub/Sub or Streams for lightweight, low-volume messaging where you already run Redis ([[c10-streams]]). Choose plain HTTP when the caller needs an answer now. Choose Kafka when events are facts that many systems need, volumes are high, or replay matters.

## Common mistakes

- **Expecting global order across a topic.** Only per-partition order exists; key related events together.
- **Using a random or null key when order matters.** Events for one entity scatter across partitions.
- **Treating Kafka as a database.** There are no secondary indexes or ad hoc queries; build a read model from the stream.
- **Assuming consumption deletes data.** Retention does; consumers can reread, and slow consumers can lose data after retention passes.
- **Creating more consumers than partitions** and expecting more throughput.

## Interview perspective

**"What is Kafka and how does it differ from RabbitMQ?"** Describe the partitioned, replicated append-only log; consumers tracking offsets; retention instead of delete-on-ack; replay and many consumer groups; then what queues do better (per-message acks, routing, priorities).

**"How does Kafka guarantee ordering?"** Per partition only; same key, same partition; caution about changing partition count and about retries with multiple in-flight requests (idempotent producer, [[c11-idempotent-producer]]).

**"How do you get both queue and broadcast behaviour?"** Consumer groups: members share partitions; separate groups each get everything.

```quiz
Q: Three instances of the email service each use a different `group.id`. What happens when one `OrderPlaced` event is published?
- [ ] One instance receives it, chosen by the broker
- [x] All three instances receive it, so three emails may be sent
- [ ] None receive it until the group ids are made equal
> Each distinct group id is an independent subscriber that reads the whole topic. Work is shared
> only between members of the same group, so instances of one service must share a group id.
```

```quiz
Q: A topic has 6 partitions and a consumer group has 8 instances. What is true?
- [ ] Each instance gets 0.75 of a partition
- [ ] Kafka creates 2 more partitions automatically
- [x] Two instances are assigned no partitions and stay idle
> Within a group each partition goes to exactly one consumer, so at most 6 instances can be
> active. Kafka does not add partitions automatically; that is an administrative change.
```

```quiz
Q: Why does keying order events by order id give per-order ordering?
- [x] Records with the same key are hashed to the same partition, and a partition is read in write order
- [ ] Kafka sorts each topic by key before delivering
- [ ] The broker delays records until earlier ones for that key are acknowledged
> The default partitioner maps a key to a partition by hash, and Kafka preserves order within a
> partition. Kafka never sorts by key; order is append order.
```

## Practice

1. Extend `CommitLog` to hold two partitions and route records by `Math.floorMod(key.hashCode(), 2)`. Show that records for one key stay in order while two keys can interleave differently across partitions.
2. For a ride-hailing app, list three topics, choose a key for each, and justify it in terms of ordering and partition balance.
3. Write a paragraph explaining to a teammate why you would use RabbitMQ instead of Kafka for a PDF-rendering job queue.

## Quick revision {#quick-revision}

- Kafka: distributed, replicated, partitioned append-only log; producers write, consumers read independently.
- Topic → partitions → records with offsets; ordering only within a partition.
- Consumers commit offsets per group (stored in `__consumer_offsets`); reading never deletes; retention (default 7 days) or compaction does.
- New group start position: `auto.offset.reset` (`latest` default, `earliest`); rewind offsets to replay.
- Leader per partition, followers, ISR; `acks=all` for durability. KRaft only since Kafka 4.0 (no ZooKeeper).
- Vs queues: no per-message ack, no priorities or delays, but replay and cheap fan-out to many groups.
- Consumer group: members share partitions (point-to-point); different groups each get all (pub/sub); max active consumers = partitions.
- Record: key, value, timestamp (`CreateTime` default or `LogAppendTime`), headers, plus partition and offset. Same key → same partition via murmur2 hash.

## Key takeaways {#key-takeaways}

- Kafka is a durable log, not a queue: messages stay after being read and consumers track their own positions.
- Partitions are the unit of ordering, parallelism and replication, so key and partition count are core design choices.
- Consumer groups give work sharing inside a group and broadcast across groups from one mechanism.
- Replay and many independent consumers are Kafka's distinctive strengths; per-message routing and acks are where queues are simpler.
- An event is an immutable key-value record with a timestamp; the key ties related events to one ordered partition.
