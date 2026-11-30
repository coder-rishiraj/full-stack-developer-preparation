---
summary: Kafka guarantees order only within a single partition. You will learn exactly what that guarantee covers, why a topic as a whole has no order, how message keys keep related events in one partition, and which producer settings — retries, `max.in.flight.requests.per.connection` and idempotence — protect or break order on the way in.
difficulty: intermediate
minutes: 45
objectives:
  - State precisely what ordering Kafka guarantees and what it does not
  - Explain why records in different partitions have no defined order, and design around it
  - Choose a partition key that keeps related events ordered and predict how keys map to partitions
  - Explain how retries with several in-flight requests can reorder records and how idempotence prevents it
  - Identify consumer-side designs that silently break per-partition order
---

## Introduction

An order goes through `OrderCreated`, `PaymentCaptured` and `OrderShipped`. A downstream service that sees `OrderShipped` before `OrderCreated` might reject the shipment for an unknown order, or worse, create a half-formed order from the shipping event. Many systems depend on events about the same thing arriving in the order they happened.

Kafka gives a precise but limited promise: **records in one partition are stored and delivered in the order they were written**. It gives no promise at all about records in different partitions, even of the same topic. Everything about ordering in Kafka follows from that one sentence: you keep related events in the same partition by giving them the same **key**, you accept that unrelated events have no order relative to each other, and you configure the producer so that retries cannot shuffle records on the way in.

This lesson works through the guarantee, the lack of a global order, key affinity, and the producer settings that affect order. It refers to Kafka 3.x and 4.x clients and brokers.

## Before you start

- [[c11-partitions]] — topics are split into partitions; each is an append-only log.
- [[c11-partition-keys]] — records carry an optional key that the producer uses to choose a partition.
- [[c11-producers]] — the producer batches records and sends them to partition leaders, retrying on errors.
- [[c11-consumer-groups]] — one consumer per partition per group, which is what carries order through to processing.

## The intuition

Picture a supermarket with six checkout lanes. Within a lane, customers are served strictly in the order they joined. Across lanes, nothing is coordinated: a customer who joined lane 4 after you may well finish first. If a family wants to be served in a fixed sequence, they must all join the same lane.

The lanes are partitions, joining a lane is producing a record, and the family is the set of events sharing a key. The analogy breaks in one useful place: in Kafka, the producer does not pick lanes by looking at queue length; for keyed records it picks by hashing the key, so the same key always goes to the same lane as long as the number of lanes does not change.

## What Kafka guarantees

For a single partition, Kafka guarantees:

1. The partition leader assigns offsets in the order it appends records; offsets never change and are never reused.
2. Consumers receive records of that partition in offset order.
3. For a single producer with idempotence enabled, records sent to one partition are appended in the order `send()` was called, even with retries.

It does **not** guarantee any order between partitions, between topics, or between different producers writing to the same partition (their records interleave in whatever order they reach the leader). The next sections take each part in turn.

## Order Within a Partition {#c11-partition-order}

**Order within a partition** is Kafka's core ordering guarantee: a partition is an append-only log, every record is placed at the next offset, and every reader sees the records in that offset order. If record A has a lower offset than record B in the same partition, every consumer of that partition will see A before B, on every read and every replay.

### Where the order comes from

A partition has one **leader** broker at a time, and only the leader accepts writes ([[c11-partition-leaders]]). The leader appends records to the end of its log and gives each the next offset. Followers copy the log in the same order. Because there is a single writer per partition and the log is never rewritten in place, the order is fixed the moment a record is appended. Even log compaction, which removes older records for a key, keeps the surviving records in their original offset order.

On the read side, a consumer fetches a partition sequentially from its position, and the client returns records in offset order within each partition. With one consumer per partition per group, that order reaches your handler intact — provided your handler processes them one after another.

### What "order" means here

The guarantee is about **append order at the leader**, not about the time an event happened in the real world. If two producers write to the same partition, their records interleave in the order they arrived at the leader. A record carrying a timestamp from 10:00:05 can sit at a lower offset than one stamped 10:00:03 from a different producer with a slow network. If your logic needs event-time order across producers, it has to sort or buffer by timestamp itself; that is what stream processors such as Kafka Streams or Flink do with windows and grace periods.

For a single producer, the order is the order of `send()` calls, with the caveat about retries covered under [[c11-max-in-flight]].

### Order survives replay

Because records are not removed when read, a group that resets its offsets ([[c11-from-beginning]]) reads the same partition in the same order again. This property is what makes Kafka usable as an event log for rebuilding state: replaying a partition reproduces the same sequence of changes.

### Ways the order gets lost after Kafka

Kafka delivers in order; applications sometimes undo it:

- **Thread pools inside one consumer.** Submitting each record of a partition to an executor lets later records finish first.
- **Retrying a failed record later.** Sending a failed record to a retry topic or a dead-letter queue and moving on means that record will be processed after its successors. That is often the right trade, but it breaks per-key order unless later records for the same key are held back too ([[c11-retry-topics]]).
- **Async writes downstream.** Issuing non-blocking database writes for records 1, 2 and 3 can apply them as 2, 1, 3.

## No Global Topic Order {#c11-no-global-order}

**No global topic order** means that a Kafka topic with more than one partition has no defined order across all of its records. Each partition is ordered internally, but a record in partition 0 is neither before nor after a record in partition 1. Consumers of the whole topic see the partitions' records interleaved in an order that depends on timing.

### Why there is none

A global order would require one place that decides the sequence of every record in the topic. That single sequencer would cap the topic's write throughput at what one broker can append and would add a coordination step to every write. Kafka's scalability comes from the opposite design: partitions live on different brokers and accept writes independently. You can have parallelism or a single total order, not both.

### What it looks like to a consumer

A consumer that owns partitions 0 and 1 fetches from both and returns batches that can contain records from either, in no promised arrangement. Different runs interleave them differently, because fetch timing, batch sizes and broker load differ. Even within one `poll()`, records are grouped per partition; the relative position of partition 0's records and partition 1's records carries no meaning.

So if `OrderCreated` for order 17 lands in partition 3 and `OrderShipped` for order 17 lands in partition 5, a consumer can see the shipment first. The fix is not a consumer setting; it is to make sure both events go to the same partition, which is the job of the key.

### If you truly need a total order

Sometimes a total order is a real requirement — a ledger where every entry must apply in sequence, or a configuration stream where each change builds on the last. The options are:

| Option | How | Cost |
|---|---|---|
| Single-partition topic | All records in partition 0 | Throughput of one partition; one consumer per group |
| Narrower key | Order only what must be ordered, e.g. per account, not globally | Requires rethinking the requirement |
| Sequence numbers + reorder | Producer stamps a global sequence; consumers buffer and sort | Coordination for the sequence, buffering, gap handling |

In practice the second option is almost always the answer: "everything must be in order" usually turns out to mean "everything about one account (or one order, or one user) must be in order", which keys handle well.

> [!NOTE] Adding consumers does not change ordering scope
> More consumers in a group spread partitions out; they never widen or narrow what is ordered. Order is a property of partitions, decided when records are produced.

## Key Affinity for Related Events {#c11-key-affinity}

**Key affinity** is the practice of giving every event about the same entity the same record key, so the producer sends them all to the same partition and they stay in order relative to each other. Using `orderId` as the key for all order events means all events for order 17 share one partition, while different orders spread across partitions and are processed in parallel.

### How the producer maps keys to partitions

For a record with a non-null key and no explicit partition, the Java producer's default partitioning computes a **murmur2** hash of the serialized key bytes, makes it non-negative, and takes it modulo the topic's partition count. The same key bytes and the same partition count always produce the same partition, across producers and restarts.

The program below ports Kafka's murmur2 function and routes six events for three orders into a six-partition topic. It also shows what happens to each key if the topic grows to eight partitions.

```java title="KeyRouting.java"
import java.nio.charset.StandardCharsets;
import java.util.*;

public class KeyRouting {
    // Port of Kafka's Utils.murmur2 (the default partitioner's hash for keyed records).
    static int murmur2(byte[] data) {
        int length = data.length, seed = 0x9747b28c, m = 0x5bd1e995, r = 24;
        int h = seed ^ length, length4 = length / 4;
        for (int i = 0; i < length4; i++) {
            int i4 = i * 4;
            int k = (data[i4] & 0xff) + ((data[i4 + 1] & 0xff) << 8)
                    + ((data[i4 + 2] & 0xff) << 16) + ((data[i4 + 3] & 0xff) << 24);
            k *= m; k ^= k >>> r; k *= m;
            h *= m; h ^= k;
        }
        switch (length % 4) {
            case 3: h ^= (data[(length & ~3) + 2] & 0xff) << 16;
            case 2: h ^= (data[(length & ~3) + 1] & 0xff) << 8;
            case 1: h ^= data[length & ~3] & 0xff; h *= m;
        }
        h ^= h >>> 13; h *= m; h ^= h >>> 15;
        return h;
    }

    static int partitionFor(String key, int numPartitions) {
        byte[] bytes = key.getBytes(StandardCharsets.UTF_8);
        return (murmur2(bytes) & 0x7fffffff) % numPartitions;   // toPositive, then modulo
    }

    public static void main(String[] args) {
        String[][] events = {
            {"order-17", "OrderCreated"}, {"order-23", "OrderCreated"},
            {"order-17", "PaymentCaptured"}, {"order-31", "OrderCreated"},
            {"order-17", "OrderShipped"}, {"order-23", "PaymentCaptured"}};
        Map<Integer, List<String>> partitions = new TreeMap<>();
        for (String[] e : events)
            partitions.computeIfAbsent(partitionFor(e[0], 6), p -> new ArrayList<>())
                      .add(e[0] + ":" + e[1]);
        partitions.forEach((p, recs) -> System.out.println("partition " + p + " -> " + recs));
        for (String k : List.of("order-17", "order-23", "order-31"))
            System.out.println(k + ": 6 partitions -> " + partitionFor(k, 6)
                    + ", 8 partitions -> " + partitionFor(k, 8));
    }
}
```

```output
partition 3 -> [order-17:OrderCreated, order-17:PaymentCaptured, order-17:OrderShipped]
partition 4 -> [order-31:OrderCreated]
partition 5 -> [order-23:OrderCreated, order-23:PaymentCaptured]
order-17: 6 partitions -> 3, 8 partitions -> 1
order-23: 6 partitions -> 5, 8 partitions -> 7
order-31: 6 partitions -> 4, 8 partitions -> 0
```

All three events for `order-17` land in partition 3, in the order they were sent, so the consumer owning partition 3 sees created, paid, shipped. `order-23` is in partition 5, ordered among its own events. Across orders there is no order — which is fine, because nothing about order 23 depends on order 17. Different orders being in different partitions is exactly what lets the group process them in parallel.

The last three lines show the catch. With eight partitions, every key here maps somewhere else. If you add partitions to a live topic, new events for `order-17` go to partition 1 while its older events sit in partition 3. A consumer could process the new `OrderShipped` from partition 1 before it reaches the old `OrderCreated` in partition 3. Kafka does not move existing records when partitions are added, so plan the partition count up front ([[c11-partition-count]]), or migrate by creating a new topic and switching producers over at a quiet point.

### Choosing the key

Pick the key from the unit that needs ordering, which is usually the **aggregate** or entity whose state the events change:

| Events | Good key | Why |
|---|---|---|
| Order lifecycle | `orderId` | All events change one order |
| Account balance changes | `accountId` | Debits and credits must apply in sequence |
| User profile updates | `userId` | Later updates override earlier ones |
| Sensor readings | `deviceId` | Readings of one device are a time series |

Two pitfalls follow. A key that is too **coarse** — say `country` — concentrates traffic: one partition carries most of the load and its consumer falls behind ([[c11-hot-partitions]]). A key that is too **fine** — a random UUID per event — spreads load evenly but puts related events in different partitions, so their order is lost. And the key must be stable: if one service keys order events by `orderId` and another by `customerId`, the same order's events end up in different partitions.

### Records without a key

A record with a null key has no affinity. Since Kafka 2.4 the producer does not round-robin such records one by one; it uses a **sticky** strategy (refined in Kafka 3.3 by KIP-794) that fills a batch for one partition, then switches to another, which improves batching. Either way, null-keyed records for the same entity can land in different partitions, so they have no relative order. Use null keys only for events where order does not matter, such as independent log lines.

### Hot keys

Key affinity has a ceiling: all events for one key are processed by one consumer, sequentially. If one key — a celebrity account, a marketplace's largest seller — produces far more events than others, its partition becomes a bottleneck. The usual responses are to accept partial order by salting the key (`sellerId + "-" + (hash % 4)`), which spreads that key across four partitions and orders events only within each salt bucket, or to move the heavy entity to a dedicated topic. Both are trade-offs against strict per-entity order.

## max.in.flight.requests & Ordering {#c11-max-in-flight}

**`max.in.flight.requests.per.connection`** is a producer setting that limits how many produce requests the producer may send to one broker before receiving responses (default 5). Allowing several requests in flight improves throughput, but when a request fails and is retried, a later request may already have succeeded — so without idempotence, a retry can place an earlier batch *after* a later one in the partition.

### How reordering happens

The producer groups records into batches per partition and sends batches in requests. Suppose two batches for partition 0 are in flight, `retries` is enabled (its default is effectively unlimited, bounded by `delivery.timeout.ms`, default 2 minutes), and idempotence is off:

| Step | Producer | Partition 0 leader |
|---|---|---|
| 1 | Sends batch A (records 1–10) | — |
| 2 | Sends batch B (records 11–20) without waiting | — |
| 3 | — | A fails with a transient error, not appended |
| 4 | — | B succeeds: records 11–20 at offsets 0–9 |
| 5 | Retries A | A succeeds: records 1–10 at offsets 10–19 |

The log now says 11–20 happened before 1–10. Every consumer, on every replay, will see them in that wrong order. The same thing can happen with a timeout: the leader may have appended A but the response was lost, so a retry also creates a **duplicate**.

### The fix: idempotence

With **`enable.idempotence=true`**, the producer gets a producer id from the broker and stamps each batch with a per-partition **sequence number**. The leader accepts a batch only if its sequence number is exactly the next one expected. In the scenario above, when B arrives before A's retry, the leader sees a gap and rejects B with an out-of-order sequence error; the producer then resends in order, so A lands before B. A retried batch that was already appended is recognised by its sequence number and not written twice. The leader keeps the sequence state for the last five batches per producer and partition, which is why idempotence requires `max.in.flight.requests.per.connection` to be 5 or less.

Since Kafka 3.0 the producer defaults to `enable.idempotence=true` and `acks=all`, with `max.in.flight.requests.per.connection=5`. A modern producer with default settings therefore keeps order and avoids retry duplicates while still pipelining requests. Idempotence needs `acks=all`, retries enabled and in-flight requests of at most 5. If you override one of those incompatibly, for example `acks=1`, the producer does not run idempotently (and if you had also set `enable.idempotence=true` explicitly, it refuses to start with a `ConfigException`). [[c11-idempotent-producer]] covers the mechanism in depth.

### The older fix: one request at a time

Before idempotence was available (Kafka 0.11) or where it cannot be used, the way to preserve order with retries was `max.in.flight.requests.per.connection=1`: the producer waits for each request's response before sending the next, so a retry can never be overtaken. It works, but it serialises requests to each broker and can cut throughput sharply on high-latency links. Prefer idempotence.

```properties title="producer.properties (Kafka 3.x defaults written out)"
enable.idempotence=true
acks=all
max.in.flight.requests.per.connection=5
# retries default to Integer.MAX_VALUE, bounded by delivery.timeout.ms
delivery.timeout.ms=120000
```

### What idempotence does not cover

The guarantee is per producer instance and per partition. It does not order records from two different producer instances, and it does not survive a producer restart without transactions (the new instance gets a new producer id). It also cannot help if a send fails permanently: if batch A exhausts `delivery.timeout.ms` and its callback reports an error, later batches may already be written, and A is simply missing. Applications that care check send callbacks and stop or alert rather than silently continuing.

| Configuration | Order with retries | Duplicates on retry | Throughput |
|---|---|---|---|
| Idempotence on, in-flight ≤ 5 (3.x default) | Preserved | Prevented | High |
| Idempotence off, in-flight 1 | Preserved | Possible | Lower |
| Idempotence off, in-flight > 1 | Can reorder | Possible | High |

## In real systems

Event-driven services key domain events by aggregate id and rely on per-partition order for state machines: a consumer applies order events to its order table in sequence and can reject impossible transitions. Change-data-capture pipelines such as Debezium key records by primary key for the same reason, so updates to one row arrive in commit order.

Teams monitor bytes and records per partition to catch skew from hot keys, and avoid changing partition counts on keyed topics without a migration plan. Where some records must be retried later, they decide explicitly whether per-key order matters enough to block the key until the retry succeeds.

## Trade-offs and alternatives

Per-partition ordering gives high throughput and a natural ordering scope for entity-based events, at the cost of no cross-partition order, a parallelism ceiling per key, and a partition count that is hard to change. A single partition gives total order but no parallelism. Sequence numbers with consumer-side reordering give a global order at the cost of buffering and complexity. Stream processors re-key data through internal repartition topics when a pipeline needs a different ordering key mid-way.

## Common mistakes

> [!MISTAKE] Assuming the topic is ordered
> A 12-partition topic has 12 independent orders. Two related events with different keys, or with null keys, can be consumed in either order. Key related events by the same entity id.

**Using a random or per-event key.** It balances load but scatters an entity's events across partitions. Use the entity id.

**Increasing partitions on a keyed topic casually.** Keys remap, and new events for an entity can overtake old ones in a different partition. Plan partition counts, or migrate to a new topic.

**Disabling idempotence for "performance".** Combined with in-flight requests above 1 and retries, it allows reordering and duplicates. The 3.x defaults are already fast.

**Parallel processing inside the consumer.** A thread pool per partition reorders records after Kafka delivered them in order. Route by key to a fixed worker if you need parallelism.

## Interview perspective

**"What ordering does Kafka guarantee?"** Total order within a partition; none across partitions or topics. Strong answers add that the order is append order at the leader, and that a single idempotent producer's records keep `send()` order per partition.

**"How do you guarantee events for an order are processed in sequence?"** Key by `orderId`, keep one consumer per partition processing sequentially, keep idempotence on, avoid changing partition counts.

**"Can retries break ordering?"** Yes, without idempotence when more than one request is in flight; walk through the A/B timeline and the sequence-number fix.

**Follow-up: "What about a hot key?"** Discuss the per-key parallelism ceiling, salting, a dedicated topic, and what order you give up with each.

## Practice

1. Modify `KeyRouting` to route keys `user-1` through `user-20` into 6 partitions and count records per partition. How even is it?
2. A topic keyed by `customerId` must grow from 12 to 24 partitions. Describe a migration that never lets a customer's new events be processed before older ones.
3. Draw the A/B retry timeline for a producer with idempotence on and explain each broker response.
4. A team says "we need global order" for a payments topic. Write three questions you would ask to find the real ordering scope.

```quiz
Q: A topic has 6 partitions. Events A and B have different keys and are produced in that order by the same producer. What can a consumer of the whole topic observe?
- [ ] Always A before B, because the producer sent A first
- [x] Either order, unless A and B happen to map to the same partition
- [ ] Always B before A
> Order is guaranteed only within a partition. Different keys usually map to different partitions, and records from different partitions are interleaved by fetch timing. If the hashes happen to collide they share a partition and keep send order, but that is luck, not design.
```

```quiz
Q: Why does idempotence allow up to 5 in-flight requests while still preserving order?
- [ ] The broker sorts incoming batches by timestamp
- [x] Each batch carries a sequence number and the leader appends only the next expected one, rejecting out-of-order batches so the producer resends them in order
- [ ] The producer waits for each response before sending the next request
> Waiting for each response is the `max.in.flight=1` approach, not idempotence. The broker does not sort by timestamp. Sequence numbers let the leader detect a gap and refuse a batch that overtook a failed one; it tracks state for the last five batches, hence the limit of five.
```

```quiz
Q: A keyed topic grows from 6 to 8 partitions. What happens to ordering for an existing key?
- [ ] Nothing; Kafka moves old records to the new partitions
- [x] New records for the key may go to a different partition, so they can be consumed before the key's older records
- [ ] The producer refuses to send until a rebalance finishes
> The default partitioner computes hash modulo partition count, so changing the count changes most keys' partitions. Existing records stay where they are. Old and new events for one key then live in two partitions with no relative order.
```

## Quick revision {#quick-revision}

- Order guaranteed only within one partition: append order at the single leader, offset order on read, preserved on replay and by compaction.
- No order across partitions or topics; consumers see partitions interleaved by timing. More consumers do not change ordering scope.
- Total order needs one partition (no parallelism) or sequence numbers + consumer reordering. Usually narrow the scope to an entity instead.
- Key affinity: same key → same partition via murmur2(key bytes) & 0x7fffffff % partitions. Key by aggregate id (`orderId`, `accountId`).
- Adding partitions remaps keys; old records stay put → plan counts or migrate.
- Null keys: sticky partitioning (2.4+, KIP-794 in 3.3), no relative order.
- Too coarse key → hot partition; too fine/random → lost order; salting trades order for spread.
- Without idempotence, retries with `max.in.flight.requests.per.connection` > 1 can reorder and duplicate.
- Idempotence (default since 3.0, with `acks=all`, in-flight ≤ 5): producer id + per-partition sequence numbers keep order and drop retry duplicates.
- Fallback: in-flight = 1. Idempotence is per producer instance; permanent send failures can still leave gaps.
- Consumers break order with thread pools, async writes and skip-and-retry-later.

## Key takeaways {#key-takeaways}

- Kafka's only ordering promise is per partition; design everything else around that.
- Give related events the same key so they share a partition; unrelated events need no common order and gain parallelism.
- Partition counts are part of the ordering contract for keyed topics; changing them remaps keys.
- Keep producer idempotence on: it preserves order and prevents duplicates while pipelining requests.
- Order delivered by Kafka can still be lost in the consumer; process each partition sequentially or route by key.
