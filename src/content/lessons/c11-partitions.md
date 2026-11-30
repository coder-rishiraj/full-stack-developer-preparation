---
summary: Partitions are the unit of parallelism, ordering and replication in Kafka. You will learn how records are assigned to partitions by key, how partition leaders fail over, how to choose a partition count from throughput and consumer needs, and how to detect and fix hot partitions caused by skewed keys.
difficulty: intermediate
minutes: 50
objectives:
  - Explain why topics are split into partitions and what ordering guarantee a partition gives
  - Predict which partition a keyed record goes to and explain what changes when partitions are added
  - Describe leader and follower roles per partition and trace a leader failover
  - Calculate a partition count from target throughput and consumer parallelism, and justify the trade-offs
  - Diagnose a hot partition and choose a fix such as key salting or a different key
---

## Introduction

A Kafka topic could, in principle, be one long log on one broker. That log would be easy to reason about — every record in one global order — but it would hit a wall quickly. One broker's disk and network would cap write throughput, and only one consumer in a group could read it at a time, because two consumers reading the same log would have to coordinate record by record.

Kafka solves this by splitting each topic into **partitions**. A partition is one ordered, append-only log. A topic with 12 partitions is 12 independent logs that can live on different brokers, be written in parallel, and be read by up to 12 consumers in the same group at once. Partitions are also the unit Kafka replicates and the unit within which it guarantees order.

That makes the partition the most important design decision in a Kafka system. The key you choose decides which records stay in order; the partition count decides the maximum parallelism; and a poor key can send most traffic to one partition, leaving the rest of the cluster idle. This lesson covers all three, plus what happens to a partition when its broker fails. It refers to Apache Kafka 3.x and 4.x.

## Before you start

- [[c11-topics]] — topics, offsets and how a partition is stored as segments.
- [[c11-cluster-architecture]] — brokers, replication factor, the in-sync replica set (ISR) and the high watermark.
- [[a2-hashing]] — hash functions and the modulo trick for mapping a hash to a bucket.
- [[c11-consumer-groups]] — helpful for the parallelism discussion; the essentials are explained here.

## The intuition

Picture a supermarket with one checkout lane. Customers are served strictly in arrival order, but the queue grows as soon as the store gets busy. Open twelve lanes and throughput rises twelvefold, at a price: two customers in different lanes are no longer served in a defined order relative to each other. If a family needs to stay together, they all join the same lane.

Lanes are partitions, cashiers are consumers in a group, and "a family joins the same lane" is a **partition key**: records with the same key go to the same partition and stay in order. The analogy also shows the main failure mode. If one family has a hundred trolleys, their lane jams while the others stand empty — a **hot partition**.

## What a partition guarantees

Each partition is a log in which every record has an **offset**, assigned in the order the leader appended it. Consumers read a partition in offset order. So Kafka guarantees: **records in the same partition are read in the order they were written**. It gives no ordering across partitions. If `OrderPlaced` goes to partition 0 and `OrderCancelled` for the same order goes to partition 5, a consumer can process the cancellation first ([[c11-no-global-order]]).

Partitions also bound consumer parallelism. Within one **consumer group**, each partition is assigned to exactly one consumer at a time, so that the partition's order is preserved. A consumer can own several partitions. With 12 partitions:

| Consumers in the group | Partitions per consumer | Notes |
|---|---|---|
| 1 | 12 | One consumer reads everything |
| 4 | 3 each | |
| 5 | 2 or 3 | Uneven but all busy |
| 12 | 1 each | Maximum parallelism |
| 15 | 1 each for 12; 3 idle | Extra consumers wait as standbys |

Adding consumers beyond the partition count does not increase throughput ([[c11-one-partition-one-consumer]]). Different consumer groups are independent: each gets all 12 partitions.

## Key-based partitioning {#c11-partition-keys}

**Key-based partitioning** is how the producer decides which partition a record goes to: by hashing the record's key, so that every record with the same key lands in the same partition. It is the mechanism that turns "partitions give per-partition order" into the useful guarantee "all events for one order, customer or device are processed in order".

### The default rule

The Java producer's built-in logic (Kafka 3.3 and later) chooses a partition in this order:

1. If the record specifies a partition explicitly, use it.
2. If the record has a **key**, compute `murmur2(keyBytes)`, clear the sign bit, and take the result modulo the number of partitions.
3. If the key is `null`, use **sticky partitioning**: send records to one partition until the current batch for it is full or sent, then switch, favouring partitions on less loaded brokers. Over time records spread evenly; individual batches are bigger, which improves throughput.

(Before Kafka 2.4 null-key records were sent round-robin, one record per partition; 2.4 introduced sticky partitioning, and 3.3 replaced the `DefaultPartitioner` class with the built-in uniform sticky logic.) Clients in other languages that use librdkafka default to a different hash (CRC32) unless configured with `partitioner=murmur2_random`, so a Java producer and a Python producer can map the same key to different partitions. Mixed-language systems set the partitioner explicitly.

### Seeing it work

The program below reproduces the keyed rule. The `murmur2` method follows the algorithm in Kafka's `Utils.murmur2`, which is what the Java producer uses.

```java title="KeyPartitioning.java"
import java.nio.charset.StandardCharsets;

public class KeyPartitioning {
    // Same algorithm as Kafka's Utils.murmur2, used by the Java producer for keyed records.
    static int murmur2(byte[] data) {
        int length = data.length;
        int seed = 0x9747b28c;
        final int m = 0x5bd1e995;
        final int r = 24;
        int h = seed ^ length;
        int length4 = length / 4;
        for (int i = 0; i < length4; i++) {
            int i4 = i * 4;
            int k = (data[i4] & 0xff) + ((data[i4 + 1] & 0xff) << 8)
                    + ((data[i4 + 2] & 0xff) << 16) + ((data[i4 + 3] & 0xff) << 24);
            k *= m;
            k ^= k >>> r;
            k *= m;
            h *= m;
            h ^= k;
        }
        switch (length % 4) {
            case 3: h ^= (data[(length & ~3) + 2] & 0xff) << 16;
            case 2: h ^= (data[(length & ~3) + 1] & 0xff) << 8;
            case 1: h ^= data[length & ~3] & 0xff;
                    h *= m;
        }
        h ^= h >>> 13;
        h *= m;
        h ^= h >>> 15;
        return h;
    }

    static int partitionFor(String key, int numPartitions) {
        int hash = murmur2(key.getBytes(StandardCharsets.UTF_8));
        return (hash & 0x7fffffff) % numPartitions; // clear the sign bit, then wrap
    }

    public static void main(String[] args) {
        String[] keys = {"customer-17", "customer-42", "customer-17", "customer-99", "customer-42"};
        for (String key : keys) {
            System.out.printf("%-12s -> partition %d of 6%n", key, partitionFor(key, 6));
        }
        System.out.println("After growing the topic to 8 partitions:");
        for (String key : new String[] {"customer-17", "customer-42", "customer-99"}) {
            System.out.printf("%-12s -> partition %d of 8%n", key, partitionFor(key, 8));
        }
    }
}
```

```output
customer-17  -> partition 4 of 6
customer-42  -> partition 3 of 6
customer-17  -> partition 4 of 6
customer-99  -> partition 4 of 6
customer-42  -> partition 3 of 6
After growing the topic to 8 partitions:
customer-17  -> partition 0 of 8
customer-42  -> partition 1 of 8
customer-99  -> partition 0 of 8
```

Walk through the output. The same key always gives the same partition: both `customer-17` records go to partition 4, so a consumer sees them in the order they were produced. Different keys can share a partition (`customer-99` also lands on 4); a partition holds many keys. The `& 0x7fffffff` step matters because Java's `%` keeps the sign of the left operand, and a negative hash would give a negative partition number; Kafka clears the sign bit rather than using `Math.abs`, which fails for `Integer.MIN_VALUE`.

The last three lines show the most important consequence: **changing the partition count remaps keys**. `customer-17` moves from partition 4 to 0. Records already in partition 4 stay there, so for a while the key's history is split across two partitions, and a consumer can process a new event for `customer-17` from partition 0 before older ones still waiting in partition 4. This is why teams choose the partition count carefully up front for keyed topics.

### Choosing a key

The key should be the entity whose events must stay in order: order id for order lifecycle events, account id for balance updates, device id for sensor readings. The key also determines how evenly load spreads, which is the subject of the hot-partitions section. If no ordering is needed, leave the key `null` and let sticky partitioning spread records. A custom `Partitioner` implementation (set with `partitioner.class`) is possible but rarely needed; changing what you put in the key is usually simpler. Related ideas are in [[c11-key-affinity]] and [[c11-ordering]].

> [!NOTE] Ordering also needs the producer configured correctly
> Same key, same partition is necessary but not sufficient for ordering. Retries could reorder batches if several requests are in flight. The idempotent producer, on by default since Kafka 3.0, preserves order with up to 5 in-flight requests per connection ([[c11-idempotent-producer]], [[c11-max-in-flight]]).

## Leaders, followers and failover {#c11-partition-leaders}

Every partition is replicated to as many brokers as the topic's replication factor. Of those copies, **one is the leader**, which handles all writes and by default all reads, and **the others are followers**, which copy the leader's log by fetching from it. Leadership is assigned per partition, not per broker, so a broker is typically leader for some partitions and follower for others. This spreads client traffic across the cluster.

### Normal operation

```mermaid title="Topic orders, 3 partitions, RF 3 (L = leader)"
flowchart LR
  subgraph B1 [Broker 1]
    A0["orders-0 L"]
    A1["orders-1"]
    A2["orders-2"]
  end
  subgraph B2 [Broker 2]
    C0["orders-0"]
    C1["orders-1 L"]
    C2["orders-2"]
  end
  subgraph B3 [Broker 3]
    D0["orders-0"]
    D1["orders-1"]
    D2["orders-2 L"]
  end
```

Producers send `orders-0` records to broker 1, `orders-1` to broker 2 and `orders-2` to broker 3. Each follower fetches from its partition's leader. The leader keeps the **in-sync replica set (ISR)**: followers caught up within `replica.lag.time.max.ms` (30 seconds by default). The **high watermark** — the smallest log end offset in the ISR — marks which records are committed and visible to consumers. All of this is explained in [[c11-cluster-architecture#c11-isr|In-sync replicas]].

### Failover step by step

Suppose broker 1 crashes.

1. The active controller stops receiving broker 1's heartbeats and, after `broker.session.timeout.ms` (9 seconds by default in KRaft), fences it.
2. For every partition broker 1 led — here `orders-0` — the controller picks a new leader from the remaining ISR members, usually the next replica in the list, say broker 2.
3. The controller writes the change, with a new **leader epoch**, to the metadata log; every broker applies it. Broker 2 starts accepting writes for `orders-0`.
4. Producers sending to broker 1 get errors, refresh metadata and resend to broker 2. With idempotence enabled, retried batches are not duplicated. Consumers refresh metadata and continue fetching from their committed offsets.
5. `orders-0` now has two replicas in its ISR. With `min.insync.replicas=2`, `acks=all` writes still succeed.
6. When broker 1 returns, it truncates any records above the point where its epoch ended (they were never committed), catches up from broker 2 and rejoins the ISR. Because it is the **preferred leader** (first in the replica list), automatic leader rebalancing later moves `orders-0` leadership back to it, restoring the even spread.

A planned restart is smoother: the broker performs a **controlled shutdown**, asking the controller to move its leaderships away before it stops, so clients see a brief leader change instead of timeouts.

If no ISR member survives, the partition goes **offline** — no leader, no reads or writes — unless `unclean.leader.election.enable=true` allows an out-of-sync replica to lead, at the cost of losing committed records. The default is `false`.

> [!MISTAKE] "RF 3 survives two failures"
> For reads, yes. For `acks=all` writes with the common `min.insync.replicas=2`, only one broker can be lost; with two down the ISR has one member and writes are rejected with `NotEnoughReplicasException`. State both numbers when asked.

## Choosing the partition count {#c11-partition-count}

**Choosing the partition count** means deciding, when you create a topic, how many partitions it gets. The decision sets the topic's maximum consumer parallelism and its throughput ceiling, and for keyed topics it is hard to change later because adding partitions remaps keys. Partitions can be increased but never decreased; going down means creating a new topic and migrating.

### Start from throughput

A partition is read by one consumer per group and written through one leader, so each partition has a practical throughput limit. Measure two numbers for your own workload: how many MB/s one partition can accept from producers (*p*), and how many MB/s one consumer instance can process from one partition (*c*). The consumer side is usually the bottleneck, because the consumer does real work per record — calls a database, transforms data. With a target throughput *T*, you need at least:

```text
partitions >= max(T / p, T / c)
```

Worked example. An order-events topic must handle a peak of 30 MB/s. Producer benchmarks show one partition comfortably takes 10 MB/s, so *T / p* = 3. Each consumer writes to a database and manages 2 MB/s per partition, so *T / c* = 15. You need at least 15 partitions.

### Then add headroom and parallelism

Next, adjust for factors the formula leaves out:

- **Growth.** Because adding partitions to a keyed topic remaps keys, size for the throughput you expect over the topic's planned lifetime (say two years), not today's peak. If 30 MB/s may become 60, plan for 30 partitions.
- **Consumer scaling.** The partition count caps the number of consumers that can work in parallel. If the service may need 24 instances during a backlog, you need at least 24 partitions.
- **Even division.** A count with many divisors (12, 24, 36, 48, 60) spreads evenly over common consumer and broker counts. Thirty partitions over 8 consumers gives some consumers 4 and others 3.

For the example, 36 partitions would be a reasonable choice: above 30 for growth, divisible by 2, 3, 4, 6, 9, 12 and 18.

### Why not just use thousands

Partitions are not free:

- **Metadata and files.** Each partition replica has open segment and index files and an entry in cluster metadata. KRaft raised the practical cluster limit well beyond the old ZooKeeper ceiling, but per-broker guidance is still in the low thousands of partition replicas, depending on hardware.
- **Batching efficiency.** Producer batches are per partition. Spreading the same traffic over more partitions makes each batch smaller, which reduces compression ratio and throughput and raises request counts.
- **Failover work.** More partitions per broker means more leader elections when it fails.
- **Rebalances.** Consumer group rebalances must reassign more partitions ([[c11-rebalancing]]).
- **End-to-end latency for `acks=all`.** Followers replicate many more partitions, each with its own fetch state.

The resulting rule of thumb: enough partitions for your peak throughput, planned growth and maximum consumer count, and not many more. Small topics are often fine with 3 to 6.

### Adding partitions later

If you must grow a keyed topic, the options are: accept a temporary ordering break (sometimes fine, for example if consumers are idempotent and order only matters within a short window), pause producers until consumers drain the old partitions and then add partitions, or create a new topic with the new count and migrate producers and consumers deliberately. For unkeyed topics, adding partitions is harmless.

## Hot partitions and skew {#c11-hot-partitions}

A **hot partition** is a partition that receives far more traffic than the others in its topic. The cause is **skew**: the key distribution is uneven, so the hash of a few very common keys sends a disproportionate share of records to one or a few partitions. Because one partition is handled by one leader broker and one consumer in a group, a hot partition caps the whole topic's effective throughput at what that one leader and that one consumer can do, however many partitions exist.

### How skew arises

The hash spreads *distinct keys* evenly across partitions; it does nothing about how many records each key has. Common causes:

- **Natural popularity.** A marketplace keyed by seller id where one seller does 40% of sales; a social app keyed by account where a celebrity has millions of events; an IoT topic keyed by gateway where one gateway fronts thousands of devices.
- **Low-cardinality keys.** Keying by country or event type gives only a handful of distinct values, so many partitions get no traffic at all and a few get everything.
- **Default or placeholder keys.** Code that falls back to `"unknown"`, `""` or `"0"` when a field is missing sends all those records to the same partition. An empty string is a real key and hashes like any other; only `null` triggers sticky spreading.

### How to detect it

Symptoms appear in metrics before anyone looks at keys:

- **Uneven bytes-in per partition.** Broker metrics (`BytesInPerSec` by topic) and partition size on disk show one partition far larger than the rest.
- **Lag concentrated in one partition.** Consumer lag ([[c11-consumer-lag]]) is near zero on most partitions and growing on one. Adding consumers does not help, because the hot partition still has only one.
- **One broker hotter than others** in CPU, network or disk because it leads the hot partition.

To confirm, sample records from the hot partition and count keys; a handful of keys usually dominates.

### How to fix it

The right fix depends on whether you need per-key ordering for the heavy keys.

| Fix | How | Cost |
|---|---|---|
| Better key | Key by a finer-grained entity: order id instead of seller id, device id instead of gateway id | Order is now per finer entity; usually that is what was actually needed |
| Key salting | For known heavy keys, append a suffix: `seller-7#0` … `seller-7#7`, chosen by a hash of the order id or round-robin | Order for that key only holds within each sub-key; consumers that need a per-seller view must merge |
| Drop the key | Use a `null` key if no ordering is needed | No ordering at all |
| Separate topic | Route the few giant keys to their own topic with many partitions | More topics and routing logic |
| Custom partitioner | Spread named heavy keys over a reserved set of partitions | Code to maintain; must match across all producers |
| Faster processing | Speed up the hot consumer (batching, async I/O, parallel processing within the partition with per-key ordering) | Complexity in the consumer |

**Key salting** deserves a closer look because it is the most common targeted fix. Suppose seller 7 produces 40% of a topic's traffic. Instead of keying by `seller-7`, the producer keys by `seller-7#` plus `orderId.hashCode() & 7` — a value from 0 to 7. Seller 7's traffic now spreads across up to eight partitions, while all events for a given order still share a key and stay in order. What is lost is ordering *across* orders of seller 7, which is often not required. Salt only the keys that need it; salting everything throws away ordering for no gain.

Adding partitions does **not** fix skew: one key still maps to exactly one partition, so a single hot key stays hot. And because skew can change (a seller becomes popular), the detection metrics should be on a dashboard, not checked only during an incident.

> [!INTERVIEW] Spotting the trap
> When an interviewer says "consumer lag keeps growing on one partition even after we doubled the consumers", the expected answer is a hot partition: one partition is consumed by one consumer, so more consumers cannot help. Then propose finding the heavy keys and re-keying or salting them.

## In real systems

A payments platform might key `payments.payment-events` by payment id for lifecycle order, with 48 partitions sized for two years of growth and a consumer fleet that autoscales up to 48 pods. Operators watch per-partition bytes-in and lag, and an alert on "max partition lag ÷ median partition lag" catches skew early. A ride-hailing system keyed by city would quickly discover that its largest city creates a hot partition, and would re-key by trip id or driver id instead, keeping city as a field in the value.

## Trade-offs and alternatives

More partitions buy parallelism and throughput but cost batching efficiency, metadata, failover time and rebalance work. Keys buy ordering but risk skew and lock you into a partition count. Kafka's model — order within a partition, none across — is a deliberate trade: global order would require a single log and a single consumer. Systems that need strict global order either accept one partition (and its throughput limit) or reorder downstream using timestamps or sequence numbers. Apache Pulsar's key-shared subscriptions and newer Kafka share groups (KIP-932, early access in Kafka 4.0) offer other ways to parallelise consumption, covered in [[c11-vs-flink-pulsar]].

## Common mistakes

- **Expecting global order across a topic.** Order holds only within a partition.
- **Running more consumers than partitions** and expecting more throughput.
- **Adding partitions to a keyed topic without a plan.** Keys remap and per-key ordering breaks for a while.
- **Keying by a low-cardinality field** like country or status. Few distinct keys means few busy partitions.
- **Using `""` as a fallback key.** All those records hit one partition; use `null` if you mean "no key".
- **Assuming Java and librdkafka clients partition identically.** Their default hashes differ.
- **Picking 1,000 partitions "to be safe".** Batches shrink, failover and rebalances slow down.

## Interview perspective

- *"Why does Kafka have partitions?"* Parallel writes across brokers, parallel consumption within a group, replication unit; at the cost of global order.
- *"How does Kafka decide the partition?"* Explicit partition, else murmur2 of key mod partition count, else sticky for null keys.
- *"How do you pick partition count?"* Throughput formula with measured per-partition rates, growth headroom, max consumers, divisibility; explain costs of too many.
- *"What happens when a partition leader fails?"* Controller elects an ISR member, new epoch, clients refresh metadata; offline if no ISR unless unclean election.
- *"One partition is lagging. Why and what do you do?"* Hot partition from key skew; re-key or salt.

## Practice

1. A topic must sustain 80 MB/s at peak. One partition accepts 15 MB/s from producers; one consumer processes 4 MB/s. The service may scale to 30 instances. Choose a partition count and justify it.
2. Run `KeyPartitioning.java` with 12 and then 13 partitions for ten keys of your choice. What fraction of keys moved? Why does going from 12 to 24 move about half of them?
3. Modify the program to simulate 10,000 records where key `seller-7` makes up 40% of traffic, and print records per partition for 12 partitions. Then add salting for `seller-7` and print again.
4. Write the failover steps for a partition whose leader's broker loses its disk, and say what an `acks=1` producer could lose.

```quiz
Q: A topic has 6 partitions. A keyed record for `customer-17` goes to partition 4. The topic is altered to 8 partitions. Where do the next `customer-17` records go?
- [ ] Still partition 4, because Kafka remembers key assignments
- [x] To whatever `murmur2(key) mod 8` gives, which may be a different partition
- [ ] To one of the two new partitions only
- [ ] Kafka rejects the alter because the topic has keyed data
> The partition is computed from the hash modulo the current partition count; Kafka stores no key-to-partition map. Changing the count changes the result for many keys, so a key's history can be split across partitions and per-key ordering breaks until old records are consumed.
```

```quiz
Q: Consumer lag grows on partition 3 only. The team doubles the number of consumers in the group, but lag on partition 3 keeps growing. What is the most likely cause?
- [ ] The consumers are using the wrong group id
- [ ] Partition 3's leader is a follower
- [x] Partition 3 is hot because of key skew, and only one consumer in a group can read it
- [ ] The topic needs a higher replication factor
> Within a group, each partition is consumed by exactly one consumer, so extra consumers cannot share partition 3's load. Lag on one partition only points to skewed keys. Replication factor affects durability, not consumer throughput.
```

```quiz
Q: Which statement about choosing a partition count is correct?
- [ ] More partitions always increase throughput with no downside
- [ ] Partition count can be reduced later if it was too high
- [x] It should cover peak throughput, planned growth and the maximum number of consumers, because adding partitions to a keyed topic remaps keys
- [ ] It should equal the number of brokers
> Too many partitions cost batching efficiency, metadata, failover and rebalance time, and partitions can never be decreased. Sizing up front avoids remapping keys later. Broker count is a factor in spreading leaders, not the target number.
```

## Quick revision {#quick-revision}

- Partition = one ordered append-only log; order only within a partition.
- In a group, one partition → one consumer; consumers beyond partition count sit idle.
- Partitioner (Java, 3.3+): explicit partition → `murmur2(key) & 0x7fffffff % n` → null key uses uniform sticky.
- librdkafka default hash differs (CRC32); set `murmur2_random` in mixed-language systems.
- Adding partitions remaps keys; partitions can never be decreased.
- Ordering also needs idempotent producer (default 3.0+, ≤ 5 in flight).
- Leader per partition takes writes; followers fetch; leadership spread across brokers.
- Failover: controller fences broker (~9 s session timeout), elects ISR member, new leader epoch, clients refresh metadata; old leader truncates and rejoins; preferred leader restored.
- RF 3 + min ISR 2: lose 1 broker for `acks=all` writes, 2 for reads.
- Count ≥ max(T/p, T/c), plus growth, max consumers, many divisors (12, 24, 36, 48).
- Too many partitions: smaller batches, more metadata/files, slower failover and rebalances.
- Hot partition = key skew; detect via per-partition bytes-in and lag; fix by finer key, salting heavy keys, null key, separate topic. More partitions do not fix a hot key.

## Key takeaways {#key-takeaways}

- Partitions are how Kafka scales: independent logs spread across brokers, written and consumed in parallel.
- Kafka orders records only within a partition, so the key you choose decides what stays in order.
- The producer maps a key to a partition by hashing it modulo the partition count, so changing the count remaps keys.
- Each partition has one leader and several followers; when a leader fails, the controller promotes an in-sync follower and clients follow the metadata.
- Size the partition count from measured throughput, growth and consumer parallelism, and avoid both too few and far too many.
- A hot partition caps throughput regardless of partition count; fix it by changing or salting the key, not by adding partitions.
