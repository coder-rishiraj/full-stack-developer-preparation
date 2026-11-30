---
summary: A Kafka producer turns your objects into bytes, groups them into batches per partition, sends them to partition leaders and decides when a write counts as successful. You will learn what each step does, how acks, batching, retries and idempotence interact, and which settings stop events from being lost or duplicated.
difficulty: intermediate
minutes: 60
objectives:
  - Explain the path of a record through KafkaProducer, from send() to the broker's acknowledgement
  - Choose acks and min.insync.replicas for a given durability requirement and explain what each setting can lose
  - Tune batch.size and linger.ms and predict their effect on throughput and latency
  - Explain how the idempotent producer removes retry duplicates and what it does not protect against
  - Configure retries and delivery.timeout.ms correctly and handle the failures that remain in a callback
  - Write key and value serializers and explain why the key's bytes decide the partition
---

## Introduction

An order service has just saved an order and wants to tell the rest of the company about it: billing must charge the card, the warehouse must reserve stock, and analytics must count the sale. It does that by writing an `OrderPlaced` event to the Kafka topic `orders`. The component that does the writing is the **producer**: a client library object, `KafkaProducer` in Java, that the application calls with a topic, a key and a value.

From the application's side this looks like one method call. Underneath, the producer does a surprising amount of work. It converts the key and value objects to bytes, picks a partition, holds the record in memory so it can travel together with others, sends the group to whichever broker currently leads that partition, waits for an acknowledgement, retries if the network or broker hiccups, and finally tells your code whether the write succeeded. Each of those steps has settings, and the settings decide three things you care about in production:

- **Durability** — once the producer reports success, can the event still disappear?
- **Duplicates and order** — can a retry write the same event twice, or reorder two events?
- **Throughput and latency** — how many events per second, and how long each one waits.

This lesson follows a record through the producer in that order. The nested sections teach each mechanism on its own: the API and records, `acks`, batching and `linger.ms`, the idempotent producer, retries and the delivery timeout, and serialization. Configuration names and defaults are those of the Apache Kafka Java client 3.x and 4.0; where a default changed between versions the lesson says so.

## Before you start

- [[c11-kafka-foundations]] — what a topic, a record, an offset and a log are. The producer appends to that log.
- [[c11-partitions]] — topics are split into partitions, and ordering holds only within one partition. The producer chooses the partition.
- [[c11-cluster-architecture]] — each partition has a **leader** broker and follower replicas, and the **in-sync replica set (ISR)** is the set of replicas that are caught up. `acks=all` is defined in terms of the ISR.
- Basic Java: lambdas, `Future`, and `try`-with-resources.

## The intuition

Think of a producer as a post room in an office building. People drop letters on the counter (calling `send()`) and walk away; they do not wait at the counter while the letter crosses the country. The post room sorts letters into sacks by destination city (partitions), and a sack leaves when it is full or when the van's scheduled departure arrives (batch size and `linger.ms`). The van goes to the regional sorting office responsible for that city (the partition leader). Depending on the service you paid for, you get a receipt when the van leaves, when the regional office signs for it, or only when the regional office has also made copies at its two backup sites (`acks=0`, `1` and `all`). If the van breaks down, the post room sends the sack again (retries), and a good regional office notices a sack it already signed for and does not file its letters twice (idempotence).

The analogy stops working in one place: real letters are already physical, whereas a producer must first turn your Java object into bytes (serialization), and the label on the envelope, the key, is what decides the destination.

## A record's path through the producer

Before looking at each part, here is the whole journey once. The producer has two sides: the **application thread** that calls `send()`, and a background **sender thread** (named `kafka-producer-network-thread`) that does all network I/O.

```mermaid title="From send() to acknowledgement"
flowchart LR
  A["send(record, callback)"] --> B["Serialize key and value"]
  B --> C["Partitioner picks partition"]
  C --> D["RecordAccumulator: append to batch for that partition"]
  D --> E{"Batch full or linger.ms passed?"}
  E -->|yes| F["Sender thread: produce request to partition leader"]
  F --> G{"Ack per acks setting?"}
  G -->|success| H["Complete Future and run callback"]
  G -->|retriable error| F
  G -->|fatal or timeout| I["Callback with exception"]
```

1. **Serialize.** The configured key and value serializers convert the objects to `byte[]`. Brokers only ever see bytes.
2. **Partition.** If the record names a partition, it is used. Otherwise, if it has a key, the default partitioner hashes the key bytes (murmur2) modulo the partition count, so the same key always lands on the same partition while the count stays the same. With no key, Kafka 2.4 and later use a "sticky" strategy that fills a batch for one partition before moving to the next (refined in 3.3 to favour faster brokers).
3. **Accumulate.** The record is appended to the open batch for its partition inside the **RecordAccumulator**, a memory pool of `buffer.memory` bytes (32 MB by default). `send()` returns a `Future` now; nothing has been sent yet.
4. **Send.** The sender thread drains batches that are ready, groups them by destination broker into produce requests, and sends them. At most `max.in.flight.requests.per.connection` (default 5) unanswered requests may be outstanding per broker connection.
5. **Acknowledge.** The partition leader appends the batch to its log and replies when the `acks` condition is met. The producer completes the record's `Future` and runs its callback.
6. **Retry or fail.** Retriable errors (leader moved, not enough replicas, timeout) are retried until `delivery.timeout.ms` runs out; fatal errors (record too large, authorization failure, serialization failure) fail the record at once.

If the accumulator is full because the brokers cannot keep up, `send()` itself blocks for up to `max.block.ms` (default 60 s) and then throws. That is the one place where a producer can stall the thread that calls it, and it is the reason the notes on this topic warn about "producer buffer full blocks the request thread". The same `max.block.ms` also bounds how long `send()` waits for topic metadata the first time it sees a topic.

## Producer API and records {#c11-producer-api}

The **Producer API** is the small set of Java types an application uses to write to Kafka: `KafkaProducer<K, V>` (the client), `ProducerRecord<K, V>` (one record to send), `RecordMetadata` (what the broker tells you after a successful write) and `Callback` (the code that runs when the outcome is known). Everything else in this lesson is configuration on top of these four.

### Creating a producer

A producer is configured with a `Properties` object or a `Map`. Three settings are required: where the cluster is, and how to turn keys and values into bytes.

```java title="OrderEventsPublisher.java"
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.serialization.StringSerializer;
import java.util.Properties;

public class OrderEventsPublisher {
    public static void main(String[] args) {
        Properties props = new Properties();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:9092");
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        // Explicit even though these are the defaults since Kafka 3.0:
        // a reader of this file should not need to know the client version.
        props.put(ProducerConfig.ACKS_CONFIG, "all");
        props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);

        try (KafkaProducer<String, String> producer = new KafkaProducer<>(props)) {
            ProducerRecord<String, String> record =
                    new ProducerRecord<>("orders", "order-42", "{\"status\":\"PLACED\"}");

            producer.send(record, (metadata, exception) -> {
                if (exception != null) {
                    System.err.println("send failed: " + exception);
                } else {
                    System.out.printf("written to %s-%d at offset %d%n",
                            metadata.topic(), metadata.partition(), metadata.offset());
                }
            });
        } // close() flushes buffered records and waits for their callbacks
    }
}
```

This program needs the `kafka-clients` library and a running broker, so it was not run for this lesson. Against a local single-broker cluster with a three-partition `orders` topic it prints one line of the form `written to orders-1 at offset 0`; the partition number depends on the hash of `"order-42"` and the offset on what the topic already holds.

`bootstrap.servers` is only a starting list. The producer contacts one of those brokers, downloads **metadata** (which partitions exist and which broker leads each), and from then on talks directly to the leaders. When a leader changes, a send fails with a retriable error such as `NOT_LEADER_OR_FOLLOWER`, the producer refreshes metadata and retries against the new leader. You never route records yourself.

`KafkaProducer` is **thread-safe**, and one instance per application (per target cluster and configuration) is the normal design. Sharing it lets records from many threads land in the same batches, which is exactly what batching needs. Creating a producer per request is a classic mistake: each instance opens its own connections, metadata and buffer, and its batches never fill.

### The anatomy of a ProducerRecord

A `ProducerRecord` carries:

| Field | Required | Purpose |
|---|---|---|
| `topic` | yes | Where to write |
| `value` | no (may be `null`) | The event payload; a `null` value on a compacted topic is a **tombstone** that deletes the key |
| `key` | no | Decides the partition and therefore per-key ordering; also the identity for compaction |
| `partition` | no | Forces a partition and bypasses the partitioner — rarely the right choice |
| `timestamp` | no | Defaults to the send time; the topic's `message.timestamp.type` may replace it with broker time |
| `headers` | no | Key/value byte pairs for metadata such as a trace id, schema id or content type |

Headers deserve a sentence of their own: they let infrastructure (tracing, routing, schema lookup) attach information without changing the payload format. Adding a header looks like `record.headers().add("trace-id", traceId.getBytes(UTF_8))`.

The key is the field beginners most often get wrong. If every `OrderPlaced`, `OrderPaid` and `OrderShipped` for one order uses the order id as the key, all three land in the same partition and every consumer sees them in the order they were written. Leave the key out and they may be spread across partitions, so a consumer could process `OrderShipped` before `OrderPlaced`. Choosing keys is covered in depth in [[c11-partition-keys]].

### Three ways to call send()

`send()` is **always asynchronous**: it returns a `Future<RecordMetadata>` as soon as the record is in the accumulator. What you do with that future decides the semantics your code gets.

```java
// 1. Fire and forget: no one learns about a failure.
producer.send(record);

// 2. Synchronous: block until the broker answers. Simple, but one record per round trip.
RecordMetadata md = producer.send(record).get();

// 3. Asynchronous with a callback: the normal production style.
producer.send(record, (metadata, ex) -> {
    if (ex != null) handleFailure(record, ex);
});
```

Fire-and-forget is not the same as `acks=0` — the broker may still acknowledge — but your code discards the answer, so a record that exhausts its retries vanishes with only a log line. Calling `.get()` after every send defeats batching: the next record cannot be sent until the previous round trip completes, so throughput falls to one record per network round trip. The callback style keeps batching and still reacts to every failure.

Two rules apply to callbacks. They run on the producer's sender thread, so a slow callback (a database call, a blocking HTTP request) delays every other partition's acknowledgements; hand slow work to another executor. And callbacks for records sent to the *same partition* run in send order, which is what lets you reason about "the last successful offset".

`flush()` blocks until every buffered record has completed, and `close()` calls it before shutting down. An application that exits without closing its producer can lose whatever is still in the accumulator — the records were "sent" from the application's point of view but never left the process.

In Spring Boot applications the same API sits behind `KafkaTemplate`. Since Spring for Apache Kafka 3.0, `kafkaTemplate.send(topic, key, value)` returns a `CompletableFuture<SendResult<K, V>>` (version 2.x returned a `ListenableFuture`), and you attach `whenComplete` instead of a `Callback`. The semantics underneath are the ones described here.

## acks=0 / 1 / all {#c11-acks}

The **`acks`** setting tells the producer when a write counts as successful: how many replicas must have the record before the partition leader replies. It is the producer's main durability dial. Moving it towards safety costs latency, because the leader must wait for followers before answering.

Recall from [[c11-cluster-architecture]] that each partition has one leader and some followers, that followers copy the leader's log, and that the **ISR** is the set of replicas currently caught up with the leader. A record is **committed** once every ISR member has it; only committed records are visible to consumers and guaranteed to survive the loss of the leader.

### The three values

**`acks=0`** — the producer does not wait for any reply. A record counts as sent as soon as it has been written to the socket. The producer cannot know whether the broker received it, so retries cannot help (there is no error to react to), and the offset in the returned `RecordMetadata` is `-1`. Any broker restart, network blip or full disk loses records silently. It is suitable only for data you are happy to lose a little of, such as high-volume metrics samples.

**`acks=1`** — the leader replies once the record is in *its own* log. Followers have not necessarily copied it yet. If the leader crashes after replying but before any follower fetched the record, a follower becomes the new leader without that record, and the old leader truncates it when it rejoins. The producer was told "success", yet the event is gone.

**`acks=all`** (also written `acks=-1`) — the leader replies only after every member of the current ISR has the record, that is, once it is committed. This is the default since Kafka 3.0 (before that, the default was `1`).

### Why acks=all alone is not enough: min.insync.replicas

`acks=all` means "all *in-sync* replicas", and the ISR can shrink. If both followers fall behind or their brokers go down, the ISR becomes just the leader, and `acks=all` then waits for exactly one copy — the same guarantee as `acks=1`.

The fix is the topic (or broker) setting **`min.insync.replicas`**. When a produce request with `acks=all` arrives and the ISR has fewer members than this number, the leader refuses the write with `NotEnoughReplicasException` instead of accepting a record that only one machine holds. The error is retriable, so the producer keeps trying until the ISR recovers or the delivery timeout expires. The broker default is `1`, which gives no protection; it must be raised explicitly.

The standard production combination is **replication factor 3, `min.insync.replicas=2`, `acks=all`**. Every acknowledged record is on at least two brokers, and the partition keeps accepting writes while one broker is down for maintenance. Losing a second broker makes the partition reject writes rather than silently weaken the guarantee — a deliberate choice of consistency over availability.

| Setting | Producer told "success" when | Can an acknowledged record be lost? | Latency |
|---|---|---|---|
| `acks=0` | The bytes left the producer | Yes, easily — the broker may never have received it | Lowest |
| `acks=1` | The leader appended it | Yes, if the leader fails before followers copy it | Low |
| `acks=all`, `min.insync.replicas=1` | All current ISR members have it | Yes, if the ISR had shrunk to the leader alone | Higher |
| `acks=all`, `min.insync.replicas=2`, RF 3 | At least two replicas have it | Only if two brokers fail together | Higher |

### A timeline of the acks=1 loss

The table row "lost if the leader fails" is easier to believe when you watch it happen:

| Step | Broker 1 (leader) | Broker 2 (follower) | Producer |
|---|---|---|---|
| 1 | Appends offset 100 (`order-42 PAID`) | Has offsets up to 99 | — |
| 2 | Replies success | Has not fetched yet | Callback: success |
| 3 | Crashes | — | — |
| 4 | — | Elected leader; its log ends at 99 | Next records go to broker 2 at offset 100 |
| 5 | Restarts, truncates its log to match the new leader | Leader | — |

Offset 100 now holds a *different* record, and `order-42 PAID` exists nowhere. No exception was ever raised. With `acks=all` and `min.insync.replicas=2`, step 2 cannot happen until broker 2 has offset 100, so the newly elected leader has it.

### What acks does not do

Kafka acknowledges a write when the record is in the replicas' memory (the operating system's page cache), not when it has been forced to disk. Durability comes from having copies on several machines, not from `fsync`. A power loss that takes out every replica at once can still lose recent acknowledged data; spreading replicas across racks or availability zones is what guards against that.

`acks` also says nothing about duplicates. With `acks=all`, a lost acknowledgement makes the producer retry a record the broker already stored. That is the problem the idempotent producer solves, and it is why idempotence *requires* `acks=all`: setting `enable.idempotence=true` together with `acks=1` is rejected as a configuration error.

> [!WARNING] acks=all with min.insync.replicas=1
> This pairing looks safe in a code review but behaves like `acks=1` whenever followers lag. Check the topic's `min.insync.replicas` (`kafka-configs.sh --describe`) rather than assuming the producer setting is enough.

## Batch size and linger.ms {#c11-batching-linger}

**Batching** means sending many records to a partition in a single request instead of one request per record. A Kafka producer never sends records one by one over the wire; it always sends **record batches**, and two settings decide how big those batches get: **`batch.size`**, the maximum bytes in one partition's batch, and **`linger.ms`**, how long the producer is willing to wait for more records before sending a batch that is not full.

### Why batching matters so much

Each produce request has fixed costs: a network round trip, request headers, a broker thread to handle it, a log append and, with `acks=all`, a replication wait. Sending 1,000 records of 400 bytes as 1,000 requests pays those costs 1,000 times. Sending them as 25 batches pays them 25 times and moves the same 400 KB. Batching also makes **compression** effective: `compression.type` (`none` by default, or `gzip`, `snappy`, `lz4`, `zstd`) compresses a whole batch at once, and JSON events in one batch share most of their field names, so larger batches compress far better than single records. The broker stores the batch still compressed (with the default topic setting `compression.type=producer`) and consumers decompress it, so the saving applies to network, disk and replication.

### How the two settings interact

Records for each partition collect in that partition's open batch in the accumulator. The sender thread treats a batch as ready to send when either:

- it is **full** — adding the next record would exceed `batch.size` (default 16,384 bytes); or
- it has **lingered** — `linger.ms` has passed since the batch was created; or
- something forces it out: `flush()`, `close()`, or the accumulator running out of memory.

So `batch.size` is an upper limit, not a target the producer waits to reach. Under light traffic, batches leave when `linger.ms` expires with only a few records in them; under heavy traffic, they fill and leave before the linger time is up.

The simulation below models one partition. Six 400-byte records arrive at 0, 1, 2, 3, 4 and 30 ms, and the program prints when each batch would be sent.

```java title="AccumulatorDemo.java"
import java.util.*;

public class AccumulatorDemo {
    record Rec(int arrivesAtMs, int bytes) {}

    // Simulates one partition's batch: it is sent when it is full (batchSize)
    // or when lingerMs has passed since its first record arrived.
    static void simulate(List<Rec> recs, int batchSize, int lingerMs) {
        System.out.println("batch.size=" + batchSize + " linger.ms=" + lingerMs);
        int batchBytes = 0, count = 0, openedAt = -1;
        for (Rec r : recs) {
            if (count > 0 && r.arrivesAtMs() >= openedAt + lingerMs) {
                System.out.printf("  t=%3dms send %d records (%d bytes): linger expired%n",
                        openedAt + lingerMs, count, batchBytes);
                count = 0; batchBytes = 0;
            }
            if (count > 0 && batchBytes + r.bytes() > batchSize) {
                System.out.printf("  t=%3dms send %d records (%d bytes): batch full%n",
                        r.arrivesAtMs(), count, batchBytes);
                count = 0; batchBytes = 0;
            }
            if (count == 0) openedAt = r.arrivesAtMs();
            batchBytes += r.bytes();
            count++;
        }
        if (count > 0) System.out.printf("  t=%3dms send %d records (%d bytes): linger expired%n",
                openedAt + lingerMs, count, batchBytes);
    }

    public static void main(String[] args) {
        List<Rec> recs = List.of(new Rec(0, 400), new Rec(1, 400), new Rec(2, 400),
                new Rec(3, 400), new Rec(4, 400), new Rec(30, 400));
        simulate(recs, 16384, 0);
        simulate(recs, 16384, 10);
        simulate(recs, 1000, 10);
    }
}
```

```output
batch.size=16384 linger.ms=0
  t=  0ms send 1 records (400 bytes): linger expired
  t=  1ms send 1 records (400 bytes): linger expired
  t=  2ms send 1 records (400 bytes): linger expired
  t=  3ms send 1 records (400 bytes): linger expired
  t=  4ms send 1 records (400 bytes): linger expired
  t= 30ms send 1 records (400 bytes): linger expired
batch.size=16384 linger.ms=10
  t= 10ms send 5 records (2000 bytes): linger expired
  t= 40ms send 1 records (400 bytes): linger expired
batch.size=1000 linger.ms=10
  t=  2ms send 2 records (800 bytes): batch full
  t=  4ms send 2 records (800 bytes): batch full
  t= 14ms send 1 records (400 bytes): linger expired
  t= 40ms send 1 records (400 bytes): linger expired
```

The three runs show the trade-off:

- With `linger.ms=0`, every record leaves in its own request. Latency is minimal, but six requests carry six records.
- With `linger.ms=10`, the first five records travel together at 10 ms. The first record waited 10 ms longer than it needed to, and the request count dropped from six to two.
- With a small `batch.size` of 1,000 bytes, batches fill after two records and leave immediately; linger only matters for the stragglers.

The model is deliberately simpler than the real client in one respect. With `linger.ms=0` the real producer still batches *by accident* whenever the sender thread is busy: records that arrive while a request is in flight wait in the accumulator and leave together in the next request. Under load, batching therefore happens even with no linger; `linger.ms` adds deliberate waiting so it also happens under moderate load.

### Defaults and versions

Until Kafka 3.9 the default `linger.ms` was `0`. Kafka 4.0 changed it to `5` (KIP-1030), because a few milliseconds of waiting usually raises throughput enough to *lower* overall latency once a system is busy. If you are on an older client, setting `linger.ms` between 5 and 20 and `batch.size` to 32–64 KB is a common starting point for throughput-oriented producers; measure with the producer metrics `batch-size-avg`, `records-per-request-avg` and `record-queue-time-avg` before and after.

A record larger than `batch.size` is not rejected: it gets a batch of its own. The hard limit on one request is `max.request.size` (1 MB by default), and the broker separately enforces `message.max.bytes`; exceeding either fails that record with `RecordTooLargeException`, which retries cannot fix.

### When to keep linger low

A payment authorisation that a user is waiting on should not sit in a buffer for 20 ms if it is the only record in flight. For low-volume, latency-sensitive topics keep `linger.ms` at 0–5. For event pipelines, logs and change-data-capture streams, where throughput matters and nobody waits on a single record, larger linger values and compression pay for themselves. The memory side matters too: every partition the producer writes to can hold an open batch, so a producer writing to thousands of partitions with large `batch.size` can exhaust `buffer.memory` and start blocking in `send()`.

## Idempotent producer {#c11-idempotent-producer}

An operation is **idempotent** when doing it twice has the same effect as doing it once. The **idempotent producer** (`enable.idempotence=true`) makes Kafka's write path idempotent for retries: if the producer sends the same batch twice because it never received the first acknowledgement, the broker stores it only once and keeps the original order.

### The problem: a lost acknowledgement

Retries are necessary — leaders move, networks drop packets, brokers restart. But a retry happens whenever the producer *did not hear* a success, and not hearing a success is not the same as failing. Consider:

1. The producer sends a batch containing `order-42 PAID`.
2. The leader appends it and replicates it; the record is committed.
3. The acknowledgement is lost (a connection reset, or a timeout that fired a moment too early).
4. The producer, seeing no reply, sends the batch again, and the leader appends it a second time.

Now billing charges the customer twice. Without idempotence, `acks=all` plus retries gives you **at-least-once** delivery: nothing is lost, but duplicates are possible.

A second, subtler problem is reordering. With several requests in flight, batch A can fail and be retried after batch B has already succeeded, leaving B before A in the log. Before idempotence, the only cure was `max.in.flight.requests.per.connection=1`, which costs a full round trip per batch.

### How it works: producer ids and sequence numbers

When an idempotent producer starts, it asks a broker for a **producer id (PID)** and an **epoch**. Then, for every partition it writes to, it numbers its batches with a **sequence number** starting at 0. The partition leader remembers, for each PID, the sequences it has recently appended, and checks each incoming batch:

- sequence = last + 1: new data, append it;
- sequence ≤ last (a batch it has already stored): a duplicate, so acknowledge it again without appending;
- sequence > last + 1: a gap, meaning an earlier batch is missing, so reject it with `OutOfOrderSequenceException` and let the producer resend in order.

The broker keeps metadata for the last five batches per producer per partition, which is why idempotence allows up to five in-flight requests (`max.in.flight.requests.per.connection ≤ 5`) and still guarantees order: a retried earlier batch is detected and placed correctly instead of landing after its successors.

The program below models a partition leader with and without this check, replaying the lost-acknowledgement scenario.

```java title="IdempotenceDemo.java"
import java.util.*;

public class IdempotenceDemo {
    // A toy partition log that optionally deduplicates by (producerId, sequence).
    static class PartitionLog {
        final List<String> records = new ArrayList<>();
        final Map<Long, Integer> lastSeq = new HashMap<>();
        final boolean idempotent;
        PartitionLog(boolean idempotent) { this.idempotent = idempotent; }

        String append(long producerId, int seq, String value) {
            if (idempotent) {
                int last = lastSeq.getOrDefault(producerId, -1);
                if (seq <= last) return "duplicate seq " + seq + " ignored, acked again";
                if (seq > last + 1) return "OutOfOrderSequence: expected " + (last + 1);
                lastSeq.put(producerId, seq);
            }
            records.add(value);
            return "appended at offset " + (records.size() - 1);
        }
    }

    static void run(boolean idempotent) {
        PartitionLog log = new PartitionLog(idempotent);
        long pid = 4001;
        System.out.println("idempotent=" + idempotent);
        System.out.println("  send seq 0: " + log.append(pid, 0, "order-1 PLACED"));
        // The broker wrote seq 1, but the ack was lost on the network,
        // so the producer's retry sends the same batch again.
        System.out.println("  send seq 1: " + log.append(pid, 1, "order-1 PAID"));
        System.out.println("  retry seq 1: " + log.append(pid, 1, "order-1 PAID"));
        System.out.println("  send seq 2: " + log.append(pid, 2, "order-1 SHIPPED"));
        System.out.println("  log = " + log.records);
    }

    public static void main(String[] args) {
        run(false);
        run(true);
    }
}
```

```output
idempotent=false
  send seq 0: appended at offset 0
  send seq 1: appended at offset 1
  retry seq 1: appended at offset 2
  send seq 2: appended at offset 3
  log = [order-1 PLACED, order-1 PAID, order-1 PAID, order-1 SHIPPED]
idempotent=true
  send seq 0: appended at offset 0
  send seq 1: appended at offset 1
  retry seq 1: duplicate seq 1 ignored, acked again
  send seq 2: appended at offset 2
  log = [order-1 PLACED, order-1 PAID, order-1 SHIPPED]
```

Without the check, the retried `order-42 PAID` lands twice at offsets 1 and 2. With it, the leader recognises sequence 1, acknowledges it so the producer can move on, and the log stays exactly as the application intended. The real broker tracks sequences per partition and per batch rather than per record, but the decision is the same.

### Configuration and defaults

Since Kafka 3.0 the producer enables idempotence by default, together with `acks=all`. Idempotence requires `acks=all`, `retries > 0` and `max.in.flight.requests.per.connection ≤ 5`. If you set `enable.idempotence=true` explicitly alongside a conflicting value, the producer refuses to start with a `ConfigException`. If you leave idempotence unset and set a conflicting value (say `acks=1`), the client quietly disables idempotence instead — an easy way to lose it without noticing. (The first 3.0.0 and 3.1.0 releases also failed to apply the new default in some cases, fixed in 3.0.1, 3.1.1 and 3.2.0.) Setting it explicitly, as in the producer example above, removes all doubt. The cost is small: a few bytes of header per batch and a little broker memory per active producer.

### What idempotence does not cover

The guarantee is narrower than the name suggests, and interviewers probe exactly these edges:

- **One producer session.** A restarted application gets a new PID, so the broker cannot connect its sequences to the old ones. If your code re-sends events after a crash (for example, from an outbox table it had not marked as published), those can be duplicated.
- **Retries inside the client only.** If your application calls `send()` twice with the same event — a user double-clicks, or your own retry loop resends after a timeout — those are two different records with two sequence numbers, and both are stored.
- **One partition at a time.** Writing atomically to several partitions, or tying a consumed offset to a produced record, needs **transactions** (`transactional.id`), which build on idempotence. See [[c11-eos-transactions]] and [[c11-exactly-once]].

Because of these gaps, consumers of business events should still be idempotent themselves ([[c11-idempotent-consumers]]). Idempotence at the producer removes the most common source of duplicates; it does not make an end-to-end pipeline exactly-once.

> [!INTERVIEW] "Does enable.idempotence give exactly-once?"
> No. It gives exactly-once *writes per partition for one producer session*, removing retry duplicates and retry reordering. End-to-end exactly-once needs transactions for read-process-write in Kafka, or an idempotent consumer when the side effect is outside Kafka.

## Producer retries and delivery timeout {#c11-producer-retries}

A **producer retry** is the client automatically resending a batch after a *retriable* error, without your code being involved. The **delivery timeout** (`delivery.timeout.ms`) is the total time the producer will spend trying to deliver a record before giving up and reporting failure to your callback. Together they decide how long a record can be in limbo, and what your code sees when Kafka is unhealthy.

### Retriable and non-retriable errors

Brokers return error codes, and the client classifies them:

| Kind | Examples | What the producer does |
|---|---|---|
| Retriable (transient) | `NOT_LEADER_OR_FOLLOWER` (leader moved), `NotEnoughReplicasException` (ISR below `min.insync.replicas`), `NetworkException`, request timeouts, `UNKNOWN_TOPIC_OR_PARTITION` while metadata catches up | Refresh metadata if needed, wait `retry.backoff.ms`, resend |
| Non-retriable | `RecordTooLargeException`, authorization failures, `InvalidTopicException`, `SerializationException` | Fail the record immediately |

A serialization failure never reaches the network: it is thrown directly from `send()` on your thread, so wrap `send()` in a `try` as well as handling the callback.

### Count-based retries gave way to a time budget

Older guidance tuned `retries` (how many attempts). Since Kafka 2.1 the default is `retries=Integer.MAX_VALUE`, and the setting that actually bounds retrying is **`delivery.timeout.ms`** (default 120,000 ms, two minutes). The clock starts when `send()` returns and covers everything after: waiting in the accumulator (including `linger.ms`), every in-flight attempt, and every backoff. When it runs out, the callback receives a `TimeoutException` saying the record expired.

The related settings fit inside that budget:

- **`request.timeout.ms`** (default 30,000) — how long one attempt waits for a broker reply before it counts as failed and is retried.
- **`retry.backoff.ms`** (default 100) — the pause before a retry. Since Kafka 3.7 the backoff grows exponentially up to `retry.backoff.max.ms` (default 1,000) so a struggling cluster is not hammered.
- The client requires `delivery.timeout.ms ≥ linger.ms + request.timeout.ms` and refuses to start otherwise, because a budget shorter than one attempt makes no sense.

Choose the delivery timeout by asking how long your application can tolerate not knowing. Two minutes rides through a leader election, a rolling broker restart and most network partitions. A shorter value fails faster to a fallback; a longer one holds more records in memory while the cluster is down, and memory pressure eventually blocks `send()` through `max.block.ms`.

### Retries, duplicates and ordering

Retrying is only safe with idempotence. Without it, every retry after a lost acknowledgement can duplicate a record, and with more than one request in flight a retry can reorder records within a partition. With idempotence on (the default since 3.0), both problems disappear for the life of the producer, which is why "infinite retries bounded by a delivery timeout, plus idempotence" is the recommended configuration rather than "a few retries". For the in-flight limit and its effect on ordering in more depth, see [[c11-max-in-flight]].

### What to do when delivery finally fails

After the delivery timeout, the record is your problem again. Logging it and moving on means losing it. Realistic options are:

- **Fail the caller.** If the send happens inside a request (rare, and usually a design smell), return an error so the client can try again.
- **Persist it for later.** Write the event to a database table or local file and replay it, with care for ordering.
- **Avoid the situation with the outbox pattern.** Write the event to an `outbox` table in the same database transaction as the business change, and let a separate relay publish it, retrying for as long as needed. The request never depends on Kafka being up. See [[c11-transactional-outbox]].

Whichever you choose, count failures: the producer metric `record-error-rate` and your own callback counter should both be on a dashboard, because a producer that fails quietly looks healthy until someone notices missing data.

```java title="Callback that handles failure"
producer.send(record, (metadata, ex) -> {
    if (ex == null) return;
    failedSends.increment(); // a metrics counter
    if (ex instanceof org.apache.kafka.common.errors.RetriableException) {
        // The client already retried for delivery.timeout.ms; the cluster is unhealthy.
        fallbackStore.save(record);
    } else {
        // Too large, unauthorized, ...: resending the same record will fail again.
        log.error("permanent failure for key {}", record.key(), ex);
    }
});
```

This fragment assumes a `producer`, a `record`, a metrics counter, a `fallbackStore` and a logger from the surrounding class. The split between the two branches is the important part: a retriable exception that reaches your callback has already exhausted the client's budget, whereas a non-retriable one will never succeed as it is.

## Key/value serialization {#c11-serialization}

**Serialization** is converting an in-memory object into a sequence of bytes so it can be sent over a network or stored. Kafka brokers store and replicate only bytes; they never look inside a key or value. So every producer needs a **key serializer** and a **value serializer**, and every consumer needs matching deserializers to turn the bytes back into objects. The contract between them — which byte layout means what — is the real interface between your services.

### The Serializer interface

In the Java client a serializer implements `org.apache.kafka.common.serialization.Serializer<T>`, whose core method is `byte[] serialize(String topic, T data)`. (There is also an overload that receives the record's headers, plus `configure` and `close` for setup and cleanup.) The client ships serializers for common types: `StringSerializer` (UTF-8 by default), `ByteArraySerializer`, `IntegerSerializer`, `LongSerializer`, `DoubleSerializer`, `UUIDSerializer` and a few more. You choose them with `key.serializer` and `value.serializer`, or pass instances to the `KafkaProducer` constructor.

The program below re-creates that interface in plain Java so you can see exactly which bytes each choice produces.

```java title="SerializerDemo.java"
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public class SerializerDemo {
    // Same shape as org.apache.kafka.common.serialization.Serializer<T>.
    interface Serializer<T> { byte[] serialize(String topic, T data); }

    record OrderPlaced(String orderId, long amountCents) {}

    static final Serializer<String> STRING =
            (topic, s) -> s == null ? null : s.getBytes(StandardCharsets.UTF_8);

    static final Serializer<Long> LONG =
            (topic, n) -> n == null ? null : ByteBuffer.allocate(8).putLong(n).array();

    // A hand-written JSON serializer; real code would use Jackson or Avro.
    static final Serializer<OrderPlaced> ORDER_JSON = (topic, o) -> STRING.serialize(topic,
            "{\"orderId\":\"" + o.orderId() + "\",\"amountCents\":" + o.amountCents() + "}");

    public static void main(String[] args) {
        byte[] key = STRING.serialize("orders", "order-42");
        byte[] value = ORDER_JSON.serialize("orders", new OrderPlaced("order-42", 1999));
        System.out.println("key bytes   = " + Arrays.toString(key));
        System.out.println("value       = " + new String(value, StandardCharsets.UTF_8));
        System.out.println("value size  = " + value.length + " bytes");
        System.out.println("long 1999   = " + Arrays.toString(LONG.serialize("t", 1999L)));
        System.out.println("string 1999 = " + Arrays.toString(STRING.serialize("t", "1999")));
    }
}
```

```output
key bytes   = [111, 114, 100, 101, 114, 45, 52, 50]
value       = {"orderId":"order-42","amountCents":1999}
value size  = 41 bytes
long 1999   = [0, 0, 0, 0, 0, 0, 7, -49]
string 1999 = [49, 57, 57, 57]
```

Three things in this output matter.

First, the key `"order-42"` became eight UTF-8 bytes, and **those bytes are what the default partitioner hashes**. The partition is a function of the serialized key, not of the Java object.

Second, the number 1999 has two completely different byte forms: eight big-endian bytes from `LongSerializer`, four ASCII digits from `StringSerializer`. If one service produces customer ids as `Long` keys and another produces them as `String` keys, the same customer hashes to different partitions, and per-customer ordering is silently broken. **Every producer of a topic must serialize keys identically.**

Third, the JSON value spends most of its 41 bytes on field names. That is fine for many systems, and compression across a batch recovers much of it, but it is one reason high-volume pipelines choose binary formats.

### Choosing a value format

| Format | How the schema travels | Strengths | Costs |
|---|---|---|---|
| JSON (for example Jackson, or Spring's `JsonSerializer`) | Implicit, in field names | Human-readable, easy to debug, universal | Larger, no enforced schema, type drift between teams |
| Avro | Schema id in each message, schema in a **Schema Registry** | Compact, strong compatibility rules for evolution | Needs the registry and generated or generic classes |
| Protobuf | Same, via Schema Registry | Compact, good cross-language tooling | Same infrastructure need |
| Raw bytes or strings | Nowhere | No dependencies | Every consumer must know the layout by convention |

With Confluent's Schema Registry serializers, each value starts with a magic byte `0` and a 4-byte schema id before the encoded payload, so a consumer can fetch the exact schema that wrote it. Schema evolution and compatibility modes are covered in [[c11-avro-json-protobuf]] and [[c11-schema-registry]].

### Where serialization goes wrong

Serialization runs inside `send()` on your thread, before the record enters the accumulator. A serializer that throws — a `null` field your JSON mapper rejects, an object that has no registered schema — surfaces as a `SerializationException` from `send()` itself, not in the callback. Producers seldom suffer badly from this, because the bad object never reaches Kafka. The painful version is on the consumer side: a producer writes bytes that a consumer cannot deserialize, and that consumer is stuck on the record. That is the **poison message** problem taught in [[c11-consumers]]. The best producer-side defence is a schema contract that the registry enforces, so incompatible bytes are rejected at write time rather than discovered by every consumer later.

## In real systems

A typical Spring Boot order service configures one reliable producer and reuses it everywhere:

```yaml title="application.yml"
spring:
  kafka:
    bootstrap-servers: kafka-1:9092,kafka-2:9092,kafka-3:9092
    producer:
      key-serializer: org.apache.kafka.common.serialization.StringSerializer
      value-serializer: org.springframework.kafka.support.serializer.JsonSerializer
      acks: all
      compression-type: lz4
      batch-size: 65536
      properties:
        enable.idempotence: true
        linger.ms: 10
        delivery.timeout.ms: 120000
```

The topic is created with replication factor 3 and `min.insync.replicas=2`, so `acks=all` means two copies. Events are keyed by the aggregate id (`orderId`) so each order's history stays in order. Publishing happens from an outbox relay rather than from the HTTP request thread, so a Kafka outage delays events instead of failing checkouts. Dashboards track `record-error-rate`, `request-latency-avg`, `record-queue-time-avg` and `buffer-available-bytes`; a falling buffer means the brokers are not keeping up and `send()` is about to block.

Different workloads move the same dials in different directions:

| Workload | Typical producer settings | Why |
|---|---|---|
| Payments, orders, ledgers | `acks=all`, idempotence, RF 3 / min ISR 2, outbox | Loss or duplication costs money |
| Clickstream, logs | `acks=1` or `all`, large `linger.ms` and `batch.size`, `zstd` | Volume dominates; a rare loss is tolerable |
| Metrics samples | Sometimes `acks=0` | The next sample replaces the lost one |
| Change data capture (Debezium, Kafka Connect) | `acks=all`, idempotence, keyed by primary key | Order per row must match the database |

## Trade-offs and alternatives

The producer's settings trade three properties against each other, and no configuration maximises all three:

- **Durability vs latency.** `acks=all` adds a replication round trip to every write. Inside one data centre that is usually a few milliseconds; across zones it can be more. The alternative — fewer acknowledgements — is cheaper only until a broker fails.
- **Throughput vs latency.** `linger.ms` and `batch.size` buy throughput with a bounded per-record delay. A busy producer barely notices; a producer sending one record a second adds the whole linger time to each.
- **Availability vs safety.** `min.insync.replicas=2` makes a partition reject writes when only one replica is healthy. Lowering it keeps writes flowing during an outage but lets a single disk hold the only copy.

Kafka is not the only way to publish events. For low-volume, request-scoped notifications, a synchronous HTTP call is simpler and gives an immediate answer. When the event must be consistent with a database write, the outbox pattern sits *in front of* the producer rather than replacing it. When you need atomic writes across partitions, or consume-transform-produce without duplicates, the transactional producer is the next step up.

## Common mistakes

> [!MISTAKE] Treating send() as synchronous
> `send()` returns before anything is sent. Code that logs "event published" right after calling it, or that exits without `close()` or `flush()`, reports success for records that may never leave the process. Attach a callback and close the producer on shutdown.

- **Calling `.get()` on every send.** It makes each send wait a full round trip, turning a producer capable of hundreds of thousands of records per second into one that manages a few hundred. Use callbacks; block only when the business logic truly needs the offset before continuing.
- **A new producer per request.** Each instance opens connections and allocates a 32 MB buffer, and its batches never fill. Create one shared producer.
- **`acks=all` without `min.insync.replicas`.** As shown in the acks section, the broker default of 1 lets `acks=all` degrade to a single copy.
- **Disabling idempotence by accident.** Setting `acks=1` or `max.in.flight.requests.per.connection=10` while leaving idempotence at its default silently turns it off. Set `enable.idempotence=true` explicitly so a conflict fails at startup.
- **No key for entity events.** Without a key, events for one order spread across partitions and lose their order. Key by the entity whose history must stay ordered.
- **Mixed key serializers across services.** The same logical key serialized as `Long` in one service and `String` in another lands on different partitions.
- **Slow work in callbacks.** Callbacks run on the single sender thread; a blocking call there stalls acknowledgements for every partition.
- **Swallowing the final failure.** A callback that only logs means data loss during every Kafka outage longer than the delivery timeout. Persist, alert, or use an outbox.

## Interview perspective

**"How do you make sure a Kafka producer never loses a message?"** A strong answer names the whole chain: `acks=all`, a replication factor of 3 with `min.insync.replicas=2` on the topic, idempotence enabled so the infinite retries do not duplicate, a delivery timeout that rides through leader elections, a callback that handles the final failure, and closing the producer on shutdown. Then add that "never" needs one more piece — the outbox pattern — if the event must be consistent with a database write.

**"What does acks=all mean exactly?"** The leader waits for all current ISR members, not all replicas. Follow-up: "So what if the ISR is only the leader?" — that is what `min.insync.replicas` prevents, by rejecting the write with `NotEnoughReplicasException`.

**"Why might a retry create a duplicate, and how does Kafka prevent it?"** Explain the lost acknowledgement, then PIDs and per-partition sequence numbers. The follow-up is usually "does that make the system exactly-once?" — no, only for that producer session and partition; restarts and application-level resends still duplicate, so consumers stay idempotent.

**"Your producer's throughput is poor. What do you check?"** Whether code blocks on `.get()`, whether instances are created per request, `linger.ms` and `batch.size` (look at `records-per-request-avg`), compression, and whether `acks=all` latency is dominated by a slow follower.

**"What happens when the brokers are down for five minutes?"** Records queue in the accumulator; after `delivery.timeout.ms` their callbacks fail with `TimeoutException`; if the buffer fills first, `send()` blocks for `max.block.ms` and then throws. The design answer is to publish from an outbox so user requests never depend on this.

## Practice

1. Write the full producer configuration for a `payments` topic that must survive the loss of any one broker without losing acknowledged records, and state the topic-level setting it depends on.
2. A teammate sets `acks=1` "for speed" on a producer that does not set `enable.idempotence`. List everything that changes about the producer's guarantees.
3. Extend `AccumulatorDemo` to handle two partitions, with records alternating between them. How does the number of requests change for `linger.ms=10`?
4. Extend `IdempotenceDemo` so the producer restarts with a new producer id and resends `order-1 PAID`. What does the log contain, and which pattern in this lesson prevents that duplicate?
5. Two services write to the `customers` topic, one with `LongSerializer` keys and one with `StringSerializer` keys. Describe the bug a consumer of that topic would see and how you would detect it.

```quiz
Q: A topic has replication factor 3 and min.insync.replicas=1. Producers use acks=all. Two followers fall out of the ISR. What happens to new writes?
- [ ] They are rejected with NotEnoughReplicasException until a follower catches up
- [x] They succeed once the leader alone has them, so a leader failure can lose them
- [ ] They block in send() until max.block.ms expires
- [ ] The producer automatically switches to acks=1 and logs a warning
> acks=all waits for every member of the current ISR, and the ISR is now only the leader. The
> rejection in the first option happens only when min.insync.replicas is higher than the ISR
> size, which is why production topics set it to 2. Nothing changes on the producer side.
```

```quiz
Q: With linger.ms=10 and batch.size=16384, a producer receives one 200-byte record per second for one partition. Roughly how long does each record wait before being sent?
- [ ] Until 16,384 bytes have accumulated, about 80 seconds
- [x] About 10 ms, because the batch is sent when linger.ms expires even though it is not full
- [ ] No time at all, because a batch with one record is always sent immediately
- [ ] Up to delivery.timeout.ms
> batch.size is an upper bound, not a target. A batch becomes ready when it is full or when
> linger.ms has passed since it was opened, whichever comes first. At one record per second it
> never fills, so linger.ms decides the delay.
```

```quiz
Q: Which situation can still produce a duplicate record even with enable.idempotence=true?
- [ ] The broker stores a batch but its acknowledgement is lost, and the client retries
- [ ] Two in-flight batches fail and are retried in a different order
- [x] The application crashes after sending, restarts, and sends the same event again
- [ ] A leader election happens between the original send and the retry
> Idempotence deduplicates by producer id and sequence number within one producer session. A
> restarted application gets a new producer id, so its resend looks like new data. The other
> three are exactly the retry cases the sequence numbers handle, including across a leader
> change, because the new leader has replicated the producer state.
```

```quiz
Q: A record's JSON serializer throws because a required field is null. Where does your code see the error?
- [x] As a SerializationException thrown from send() on the calling thread
- [ ] In the callback, after delivery.timeout.ms expires
- [ ] In the callback, after the broker rejects the record
- [ ] Nowhere; the record is skipped and the producer continues
> Serialization happens inside send(), before the record enters the accumulator, so the
> exception is thrown directly to the caller. The callback only reports outcomes for records
> that were successfully serialized and queued. Wrap send() in a try as well as using a callback.
```

## Quick revision {#quick-revision}

- Path: `send()` → serialize → partition (key hash, or sticky when no key) → accumulator batch → sender thread → leader → ack → callback.
- `send()` is asynchronous and returns a `Future`. Use a callback; `.get()` per record kills throughput; always `close()`/`flush()` on shutdown.
- `KafkaProducer` is thread-safe; share one instance.
- `acks=0` no wait; `acks=1` leader only (lost if leader dies before replication); `acks=all` all ISR members (default since 3.0).
- `min.insync.replicas` (broker default 1) makes `acks=all` meaningful; RF 3 + min ISR 2 is standard. Below it: `NotEnoughReplicasException`.
- Batch ready when full (`batch.size`, default 16 KB) or after `linger.ms` (default 0, 5 ms since Kafka 4.0). Compression is per batch.
- Buffer full → `send()` blocks up to `max.block.ms` (60 s) then throws.
- Idempotence: PID + epoch + per-partition sequence; broker drops duplicates and rejects gaps; up to 5 in flight with order kept; requires `acks=all`. Default on since 3.0, silently off if a conflicting setting is made without setting it explicitly.
- Idempotence does not cover restarts, application resends or multi-partition atomicity (transactions).
- `retries` defaults to `MAX_VALUE`; `delivery.timeout.ms` (120 s) bounds total delivery time; must be ≥ `linger.ms + request.timeout.ms`.
- Final failures arrive in the callback; persist or use an outbox, and count them.
- Key bytes decide the partition; every producer must serialize keys the same way. Serialization errors throw from `send()`.

## Key takeaways {#key-takeaways}

- A producer is an asynchronous batching client: `send()` only queues a record, and success or failure arrives later in a callback.
- Durability is a pair of settings: `acks=all` on the producer and `min.insync.replicas=2` on a topic with replication factor 3.
- `batch.size` and `linger.ms` trade a small, bounded delay for far fewer requests and better compression.
- Retries are bounded by time (`delivery.timeout.ms`), and they are safe only because the idempotent producer removes retry duplicates and reordering.
- Idempotence covers one producer session and one partition; restarts and application-level resends still need idempotent consumers, transactions or an outbox.
- The serialized key decides the partition, so keys must be chosen deliberately and serialized identically everywhere.
