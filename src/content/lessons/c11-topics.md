---
summary: A Kafka topic is a named, partitioned, replicated log with its own settings for how long data is kept and how it is cleaned up. You will learn how to name and organise topics, what a topic looks like on disk as segment files, how time/size retention and log compaction decide what survives, and how to create and inspect topics with the command-line tools.
difficulty: intermediate
minutes: 50
objectives:
  - Design topic names and boundaries for a domain, and explain when to split or merge event types
  - Explain how a partition is stored as append-only segments with offset and time indexes
  - Choose between `cleanup.policy=delete`, `compact` and both, and predict what data survives each
  - Trace log compaction on a sequence of keyed records, including tombstones
  - Create, describe and alter topics with `kafka-topics.sh` and `kafka-configs.sh`
---

## Introduction

When a service publishes an event — an order was placed, a payment failed, a user changed their email — it has to say *where* the event goes. In Kafka that destination is a **topic**: a named stream of records such as `orders.order-placed` or `payments.events`. Producers write to a topic, and any number of consumer groups read from it independently, each at its own pace.

A topic is more than a name. It is a set of decisions that are hard to change later: how many partitions it has, how many copies of each partition exist, how long records are kept, and whether old records are deleted by age or reduced to the latest value per key. Getting those decisions right decides whether a team can replay last month's events after a bug, whether a disk fills up overnight, and whether a new service can rebuild its state from Kafka alone.

This lesson covers topics from the outside in: how to name and organise them, how they are stored on disk, how retention and compaction work, and how to create and inspect them. It refers to Apache Kafka 3.x and 4.x; defaults are stated with their versions where they changed.

## Before you start

- [[c11-what-is-kafka]] — producers, consumers and the idea of a broker.
- [[c11-distributed-commit-log]] — an append-only log addressed by offsets; this lesson shows how Kafka stores one.
- [[c11-cluster-architecture]] — brokers, replication factor and `min.insync.replicas`, which appear as topic settings here.
- [[c11-partitions]] — useful alongside this lesson; here a partition is simply "one ordered log inside a topic".

## The intuition

Think of a topic as a filing cabinet for one kind of document, with several drawers. Each drawer (a **partition**) is filled strictly front to back; new documents always go at the back and are never edited. Every document gets a number in its drawer (its **offset**). Readers keep a bookmark per drawer and move it forward as they read; reading never removes a document.

Two different cleaning rules can apply to a cabinet. Under the first, a clerk throws away the oldest folders once they are more than a week old or the drawer gets too full. Under the second, the clerk keeps only the newest document for each customer and throws away older versions of the same customer's file. The first is **retention by time or size**; the second is **log compaction**. The analogy stops working in one place: the clerk works on whole folders of documents (segments), never single sheets, and never touches the folder currently being filled.

## What a topic is

A **topic** is a named log split into one or more **partitions**. Each partition is an independent, ordered, append-only sequence of records. Each record has an optional **key**, a **value**, a **timestamp** and optional **headers**, and gets an **offset** — its position in its partition. Order is guaranteed within a partition, not across the topic ([[c11-partition-order]]).

Each topic carries configuration. The most important settings are:

| Setting | Meaning | Default (broker) |
|---|---|---|
| partitions | Number of independent logs; upper bound on consumer parallelism in a group | `num.partitions=1` |
| replication factor | Copies of each partition on different brokers | `default.replication.factor=1` |
| `min.insync.replicas` | Minimum in-sync copies for an `acks=all` write | 1 |
| `cleanup.policy` | `delete`, `compact`, or `compact,delete` | `delete` |
| `retention.ms` | How long records are kept under `delete` | 604800000 (7 days) |
| `retention.bytes` | Size limit per partition under `delete` | -1 (no limit) |
| `segment.bytes` | Size at which a new segment file starts | 1073741824 (1 GiB) |

Topic-level settings override broker defaults. The broker property is usually prefixed with `log.` (for example `log.retention.hours=168` on the broker, `retention.ms` on the topic). Production clusters almost always override the defaults for replication, because RF 1 means one dead disk loses data.

Kafka also has **internal topics** whose names start with two underscores: `__consumer_offsets` stores consumer group positions, `__transaction_state` stores transaction coordinator state, and in KRaft clusters `__cluster_metadata` stores the cluster metadata. Do not produce to them or rely on their format.

## Topic naming and organisation {#c11-topic-naming}

**Topic naming** is the convention a team uses to name topics; **topic organisation** is how it decides what goes into each topic. Both matter more than they first appear, because a topic name ends up in dozens of consumers' configuration, in access-control rules, in dashboards and in data catalogues. Renaming a topic is not possible: you create a new one, migrate producers and consumers, and delete the old one.

### The hard rules

Kafka allows topic names of up to 249 characters made from ASCII letters, digits, `.`, `_` and `-`. The names `.` and `..` are not allowed. One more rule is easy to miss: Kafka uses topic names in metric names, where `.` and `_` are treated the same, so `orders.created` and `orders_created` would collide. The tools warn when you create a name containing either character, and refuse a name that collides with an existing one. Pick one separator and use it everywhere.

### A naming convention

There is no single standard, but good conventions share the same idea: the name should say who owns the data and what it contains, from general to specific. A common pattern is:

```text
<domain>.<entity-or-stream>.<event-or-kind>[.<version>]
```

Examples:

| Name | Meaning |
|---|---|
| `orders.order.placed` | Orders domain, one event type |
| `orders.order-events.v1` | All events for the order aggregate, schema version 1 |
| `payments.payment.dlq` | Dead-letter topic for the payments consumer ([[c11-dlq]]) |
| `customers.customer.snapshot` | Compacted topic holding the latest state per customer |

Some guidelines that hold up in practice:

- **Use the business domain as the prefix.** Access control lists (ACLs) can grant rights on a prefix (`orders.`), so one rule covers a team's topics.
- **Do not put the environment in the name** when each environment has its own cluster. `orders.order.placed` on the staging cluster and the same name on production is simpler than `orders.order.placed.prod`, and lets the same configuration move between environments. Use an environment prefix only when environments share a cluster.
- **Do not name topics after the producing service.** Services are renamed and split; the domain and event survive.
- **Version only for incompatible changes.** Schema evolution with a schema registry ([[c11-schema-evolution]]) handles compatible changes inside one topic; a new `.v2` topic is for breaking ones.

### What goes in one topic

The harder question is how many event types share a topic. Two forces pull in opposite directions.

**Put events in the same topic when their relative order matters.** Kafka only orders records within a partition. If `OrderPlaced`, `OrderPaid` and `OrderShipped` for the same order go to three different topics, a consumer reading all three can see "shipped" before "placed". Putting all events for the order aggregate in one topic, keyed by order id, keeps them in order ([[c11-event-granularity]]).

**Use separate topics when the data has different needs.** Retention, compaction, access rights, partition count and throughput are all per topic. Audit events kept for a year should not share a topic with click events kept for a day. A consumer that only wants `PaymentFailed` should not have to read and discard millions of `PageViewed` records.

The two failure modes are the **single company-wide topic** (every consumer reads everything, one retention fits nobody, one schema change can break everyone) and **thousands of tiny topics** (every topic and partition costs metadata, file handles and operational attention). Most teams land on one topic per aggregate or per event type with a clear owner.

> [!TIP] Turn off automatic topic creation
> `auto.create.topics.enable` is `true` by default: a producer or consumer that references a missing topic creates it with the broker defaults — one partition and RF 1 unless changed. A typo in a topic name then silently creates a new, unreplicated topic. Production clusters usually set it to `false` and create topics through code reviewed in version control (Terraform, a Kubernetes operator such as Strimzi, or an admin client script).

## Log anatomy: append-only segments {#c11-log-anatomy}

**Log anatomy** is how a partition is laid out on a broker's disk. A partition is not one huge file; it is a directory of **segments**, each segment being a slice of the log covering a contiguous range of offsets. Understanding segments explains how Kafka writes quickly, how consumers jump to any offset, and why retention and compaction work the way they do.

### The partition directory

On each broker that holds a replica, the partition `orders-0` lives in a directory named `orders-0` under one of the paths in `log.dirs`. Inside it you will find files like these:

```text
orders-0/
  00000000000000000000.log
  00000000000000000000.index
  00000000000000000000.timeindex
  00000000000000052817.log
  00000000000000052817.index
  00000000000000052817.timeindex
  00000000000000052817.snapshot
  leader-epoch-checkpoint
  partition.metadata
```

Each segment is named after its **base offset**, the offset of its first record, padded to 20 digits. The first segment above holds offsets 0 to 52816; the second starts at 52817. The segment with the highest base offset is the **active segment**: the only one that receives new writes. All older segments are closed and immutable.

The three files per segment have distinct jobs:

- **`.log`** holds the records themselves, grouped into **record batches** exactly as producers sent them (compressed batches stay compressed). Each batch header carries the base offset, record count, timestamps, producer id and epoch for idempotence, and a CRC checksum.
- **`.index`** is a sparse **offset index**. It maps some offsets (roughly one entry per `index.interval.bytes`, 4096 bytes by default) to a byte position in the `.log` file.
- **`.timeindex`** is a sparse **time index** mapping timestamps to offsets.

The `.snapshot` files store producer state used by idempotence and transactions, and `leader-epoch-checkpoint` records the leader epochs used to truncate logs correctly after a failover ([[c11-cluster-architecture]]).

### How a read finds an offset

A consumer asks for offset 60000 in `orders-0`. The broker does three cheap steps:

1. **Pick the segment.** The base offsets are kept in a sorted in-memory structure; the segment with the largest base offset ≤ 60000 is `00000000000000052817`. This is a binary search ([[a3-binary-search]]).
2. **Use the sparse index.** Binary-search that segment's `.index` for the largest entry ≤ 60000, giving a byte position close to the target.
3. **Scan forward** in the `.log` from that position to the batch that contains offset 60000, and send data from there.

The index is sparse to stay small enough to keep memory-mapped; the short forward scan is the price. The time index enables `offsetsForTimes`, which lets a consumer start "from yesterday at 09:00" ([[c11-from-beginning]]).

### Why append-only is fast

Writes only ever go to the end of the active segment, so the disk sees sequential writes, which are much faster than random ones on both spinning disks and SSDs. Reads of recent data usually hit the operating system's page cache, and sending file data to a socket can use zero-copy transfer (`sendfile`) when the connection is not encrypted with TLS ([[c11-pagecache]]).

### Rolling segments

A new segment starts (the log **rolls**) when the active segment reaches `segment.bytes` (1 GiB by default), when it is older than `segment.ms` (7 days by default), or when an index file fills up. Rolling matters because, as the next section shows, retention and compaction only ever act on closed segments. More detail is in [[c11-segments-rolling]].

## Time/size retention and compaction {#c11-retention}

**Retention** is the rule that decides when Kafka removes old records. Unlike a traditional message queue, Kafka does not delete a record when it is consumed. Records stay for as long as the topic's retention allows, which is what lets several consumer groups read the same data and lets a team replay history after a bug. The rule is chosen per topic with **`cleanup.policy`**, which has three values:

| `cleanup.policy` | What is removed | Typical use |
|---|---|---|
| `delete` (default) | Whole segments older than `retention.ms` or beyond `retention.bytes` | Event streams: clicks, orders, logs |
| `compact` | Older records whose key has a newer record | Latest state per key: customer profiles, configuration, changelogs |
| `compact,delete` | Both: compacted, and also removed by age or size | Latest state per key, but only for keys updated recently |

### Delete policy: by time

With `retention.ms=604800000` (7 days), a background task that runs every `log.retention.check.interval.ms` (5 minutes by default) looks at each closed segment. If the **newest** record timestamp in a segment is older than 7 days, the whole segment is deleted. A segment is deleted as a unit, never trimmed record by record.

This has a practical consequence that surprises people: records can live **longer** than the retention period. A record written just after a segment rolled sits in that segment until the segment closes and then until the segment's newest record expires. With the default 1 GiB segment on a low-traffic topic, the active segment may not roll for up to `segment.ms` (7 days), so a 1-day retention can keep data for over a week. If you need retention to be tight, lower `segment.ms` as well. Retention is a minimum guarantee of availability, not a deletion deadline — which matters for privacy requirements.

`retention.ms=-1` disables time-based deletion.

### Delete policy: by size

`retention.bytes` limits the size of **each partition**, not the whole topic. With `retention.bytes=10737418240` (10 GiB) on a 12-partition topic with RF 3, the topic can use up to about 12 × 10 × 3 = 360 GiB of cluster disk, plus the active segments. When a partition exceeds the limit, the oldest closed segments are deleted until it fits. If both limits are set, whichever triggers first wins.

### Choosing a retention

Retention should come from requirements, not habit:

- **Replay window.** How far back might a consumer need to re-read after a bug or an outage? If a broken deploy might go unnoticed over a long weekend, 3 days is too short.
- **New consumers.** Can a new service bootstrap from Kafka, or will it load history from a database?
- **Disk cost.** Bytes per day × retention days × replication factor.
- **Compliance.** Personal data may need to be deleted within a fixed time; very long retention may conflict with that.

**Tiered storage** (KIP-405, production-ready in Kafka 3.9) moves closed segments to object storage such as S3 while the broker keeps recent segments locally, making long retention much cheaper. It is enabled per topic with `remote.storage.enable=true` once the cluster is configured for it.

Compaction, the other policy, is important enough to have its own section below: [[c11-topics#c11-compaction|log compaction]].

## Create and describe topics {#c11-create-describe-topics}

Creating and describing topics means using Kafka's admin tools to make a topic with chosen settings and to inspect its partitions, leaders, replicas and configuration. The tools ship in the `bin/` directory of the Kafka distribution and talk to the cluster with `--bootstrap-server`. (Very old guides pass `--zookeeper`; that option was removed in Kafka 3.0.)

The commands below were not run for this lesson; output is shown in the shape Kafka 3.x and 4.x print it, with long fields shortened.

### Creating a topic

```bash
bin/kafka-topics.sh --bootstrap-server localhost:9092 \
  --create --topic orders.order-events.v1 \
  --partitions 12 --replication-factor 3 \
  --config min.insync.replicas=2 \
  --config retention.ms=1209600000
```

This creates 12 partitions, each with 3 replicas, requires 2 in-sync replicas for `acks=all` writes and keeps data for 14 days (14 × 24 × 3600 × 1000 ms). Creation fails if the cluster has fewer brokers than the replication factor. Add `--if-not-exists` to make a script safe to re-run.

### Describing a topic

```bash
bin/kafka-topics.sh --bootstrap-server localhost:9092 \
  --describe --topic orders.order-events.v1
```

```output
Topic: orders.order-events.v1  TopicId: 3vQ...  PartitionCount: 12  ReplicationFactor: 3  Configs: min.insync.replicas=2,retention.ms=1209600000
  Topic: orders.order-events.v1  Partition: 0  Leader: 1  Replicas: 1,2,3  Isr: 1,2,3
  Topic: orders.order-events.v1  Partition: 1  Leader: 2  Replicas: 2,3,1  Isr: 2,3,1
  Topic: orders.order-events.v1  Partition: 2  Leader: 3  Replicas: 3,1,2  Isr: 3,1
  ...
```

Read each partition line from left to right. **Leader** is the broker currently taking writes. **Replicas** lists every broker that should hold a copy, preferred leader first. **Isr** lists the copies that are caught up. In partition 2, broker 2 is missing from the ISR, so that partition is under-replicated. Newer versions print extra columns (for example for eligible leader replicas); the ones above are present in all current versions.

Two filters are useful on a whole cluster: `--describe --under-replicated-partitions` lists partitions whose ISR is smaller than the replica list, and `--describe --unavailable-partitions` lists partitions with no leader. Both should normally print nothing.

### Changing a topic

```bash
# Increase partitions (they can never be decreased)
bin/kafka-topics.sh --bootstrap-server localhost:9092 \
  --alter --topic orders.order-events.v1 --partitions 24

# Change a config
bin/kafka-configs.sh --bootstrap-server localhost:9092 \
  --alter --entity-type topics --entity-name orders.order-events.v1 \
  --add-config retention.ms=2592000000

# Show configs that differ from the defaults
bin/kafka-configs.sh --bootstrap-server localhost:9092 \
  --describe --entity-type topics --entity-name orders.order-events.v1
```

Adding partitions changes which partition a given key maps to, so it breaks per-key ordering for keyed topics; [[c11-partition-count]] explains why. Changing the replication factor is not done with `--alter`; it needs `kafka-reassign-partitions.sh`.

### Creating topics from Java

Applications and infrastructure code often create topics with the `Admin` client from `kafka-clients`:

```java title="CreateTopic.java"
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;

public class CreateTopic {
    public static void main(String[] args) throws Exception {
        Properties props = new Properties();
        props.put(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:9092");
        try (Admin admin = Admin.create(props)) {
            NewTopic topic = new NewTopic("orders.order-events.v1", 12, (short) 3)
                .configs(Map.of("min.insync.replicas", "2",
                                "retention.ms", "1209600000"));
            // all().get() waits until the controller has created the topic, or throws
            admin.createTopics(List.of(topic)).all().get();
        }
    }
}
```

This needs the `kafka-clients` library and a running cluster, so it cannot run in the in-page Java runner. If the topic exists, `get()` throws an `ExecutionException` wrapping `TopicExistsException`; scripts that should be re-runnable catch that case. Spring Kafka users can declare `NewTopic` beans instead, and `KafkaAdmin` creates them at startup.

## Log compaction {#c11-compaction}

**Log compaction** is a cleanup policy that keeps, for every key, at least the most recent record and removes older records with the same key. A topic with `cleanup.policy=compact` is therefore not a history of everything that happened; it is a log that eventually contains the **latest value for each key**, like a table that can be rebuilt by reading the topic from the start.

### Why it exists

Some data is naturally "current state": a customer's email address, a product's price, a feature flag's value. A service that needs that state on startup could read it from a database, but often the state *is* a stream of updates in Kafka. With time-based retention, a customer who has not changed their email in a month would disappear from a 7-day topic, so a new consumer would never learn their address. With compaction, every key keeps its newest value forever (until deleted), while the topic does not grow without bound as values change. Kafka itself uses compaction for `__consumer_offsets`, and Kafka Streams uses compacted changelog topics to restore its state stores ([[c11-kafka-streams]]).

### What compaction does to a log

Here is a compacted topic's partition before compaction, and a program that applies the "keep the latest per key" rule to it:

```java title="Compaction.java"
import java.util.*;

public class Compaction {
    record Rec(long offset, String key, String value) {}

    public static void main(String[] args) {
        List<Rec> log = List.of(
            new Rec(0, "user-1", "email=a@x.io"),
            new Rec(1, "user-2", "email=b@x.io"),
            new Rec(2, "user-1", "email=a@new.io"),
            new Rec(3, "user-3", "email=c@x.io"),
            new Rec(4, "user-2", null),          // tombstone: delete user-2
            new Rec(5, "user-1", "email=a@final.io"));

        // Pass 1: remember the last offset seen for each key.
        Map<String, Long> latest = new HashMap<>();
        for (Rec r : log) latest.put(r.key(), r.offset());

        // Pass 2: keep a record only if it is the latest for its key. Offsets never change.
        for (Rec r : log) {
            if (latest.get(r.key()) == r.offset()) {
                System.out.println(r.offset() + " " + r.key() + " = " + r.value());
            }
        }
    }
}
```

```output
3 user-3 = email=c@x.io
4 user-2 = null
5 user-1 = email=a@final.io
```

Three things in the output show how real compaction behaves:

1. **Offsets are preserved.** The surviving records keep offsets 3, 4 and 5. The log now has gaps (0, 1 and 2 are missing), and consumers handle that transparently: asking for offset 1 returns the next record that exists, offset 3.
2. **Order is preserved.** Survivors stay in their original order.
3. **A null value is a delete marker.** A record with a key and a `null` value is a **tombstone**. It tells consumers "this key was deleted" and tells the cleaner it may drop older records for the key. The tombstone itself survives for a while, then is removed too (see below).

The program does in two passes what Kafka's cleaner does at scale: the real **log cleaner** threads build an in-memory map from key hash to latest offset over the "dirty" part of the log, then copy segments, keeping only records that are the latest for their key, and swap the cleaned segments in.

### When compaction runs and what it never touches

Compaction is not instant, and some records are always left alone:

- **The active segment is never compacted.** Recent duplicates remain until their segment closes.
- **The cleaner runs on a partition when its dirty ratio is high enough.** The **dirty ratio** is the fraction of the log written since the last cleaning. The default `min.cleanable.dirty.ratio=0.5` means the cleaner waits until at least half the log is uncleaned. `min.compaction.lag.ms` (default 0) can guarantee a record stays uncompacted for a minimum time; `max.compaction.lag.ms` can force cleaning even below the ratio.
- **Tombstones are kept for `delete.retention.ms`** (24 hours by default) after the segment containing them is cleaned, so that a consumer that is reading through the log has time to see the delete. A consumer that takes longer than that to read from the beginning may miss a tombstone and keep a deleted key.

So a consumer of a compacted topic can see several values for the same key; it must treat each as "the value is now X" and keep the last one. Compaction guarantees what *eventually* remains, not what any one read sees.

### Requirements and pitfalls

Every record in a compacted topic must have a key; a broker rejects a keyless record for such a topic. Keys should identify the entity whose latest state you want (`customer-42`), not an event id; with unique keys nothing is ever removed and the topic grows forever. Compacted topics with very many distinct keys still grow with the number of keys, so a topic with a billion keys is a billion records even after compaction.

With `cleanup.policy=compact,delete`, records are compacted and also deleted once older than `retention.ms`, which suits state that is only interesting for recently active keys, such as session data.

> [!WARNING] Compaction is not a database
> A compacted topic gives you the latest value per key *once you have read the whole topic*. It has no secondary indexes and no point lookups. Services typically read it into a local store (a hash map, RocksDB via Kafka Streams, or a cache) and serve queries from there.

## In real systems

A typical order-processing platform might have: `orders.order-events.v1` (delete policy, 12–48 partitions, RF 3, 7–30 days retention, keyed by order id); `orders.order-events.dlq` for records a consumer could not process; `customers.customer.snapshot` (compacted, keyed by customer id) so that any service can rebuild a customer cache on startup; and change-data-capture topics from Debezium, often compacted, mirroring database tables ([[c11-kafka-connect]]). All of them are created by a reviewed Terraform or operator configuration rather than by producers.

## Common mistakes

- **Leaving auto-creation on.** A typo creates an RF 1, single-partition topic. Disable it in production.
- **Retention shorter than the longest plausible incident.** If a bug is found after the data expired, it cannot be replayed.
- **Expecting retention to delete exactly on time.** Deletion is per closed segment; data can live up to roughly `segment.ms` plus `retention.ms`.
- **Reading `retention.bytes` as a topic limit.** It is per partition, and replicas multiply it.
- **Compacting a topic keyed by event id.** Every key is unique, so nothing is removed.
- **Producing `null` values to a compacted topic by accident.** That deletes the key.
- **Mixing `.` and `_` in names.** Metric names collide.

## Interview perspective

- *"Design topics for an order system."* Topic per aggregate keyed by order id for ordering; separate topics for data with different retention or access; DLQ topics; explicit creation with RF 3 and min ISR 2.
- *"Delete versus compact?"* Delete removes whole segments by age or size, for event streams. Compact keeps the latest value per key, for state; tombstones delete keys.
- *"How does Kafka find offset N quickly?"* Segment chosen by base offset, sparse offset index, short scan.
- *"Why can data outlive `retention.ms`?"* Segment granularity and the active segment.
- *Follow-up:* "Can you shrink a topic's partitions?" No; create a new topic and migrate.

## Practice

1. A topic receives 2 MB/s, has RF 3 and keeps 14 days. Estimate its disk use across the cluster.
2. A low-traffic topic has `retention.ms` of 1 day and default segment settings. Explain why records from 5 days ago are still readable, and fix it.
3. Extend `Compaction.java` so tombstones older than a given "delete retention" are also dropped.
4. Propose names and settings for topics carrying shipments, a latest-address-per-customer table and shipment-processing failures.

```quiz
Q: A topic has `cleanup.policy=delete` and `retention.ms` of 1 day. Why can a record written 3 days ago still be readable?
- [ ] The broker clock is wrong
- [x] Retention deletes whole closed segments, and the record's segment has not closed or its newest record is not yet 1 day old
- [ ] Consumers that have not read the record prevent its deletion
- [ ] Retention only applies to compacted topics
> Deletion works on whole segments, and only once the segment's newest record is older than the retention. The active segment is never deleted, and on a quiet topic it may not roll for up to `segment.ms`. Consumer progress plays no role in Kafka retention, unlike in many message queues.
```

```quiz
Q: A compacted topic contains, in order, `k1=A`, `k2=B`, `k1=C`, `k2=null`. What does it eventually contain after compaction and after `delete.retention.ms` has passed?
- [ ] `k1=A`, `k1=C`
- [ ] `k1=C`, `k2=null`
- [x] `k1=C` only
- [ ] Nothing, because a tombstone deletes the whole partition
> Compaction keeps the latest record per key: `k1=C` and the tombstone for `k2`. The tombstone is kept for `delete.retention.ms` so consumers can see the delete, then removed, leaving only `k1=C`. A tombstone deletes only its own key.
```

```quiz
Q: What does the `.index` file in a segment do?
- [ ] Stores every record's key for compaction
- [ ] Lists which consumers have read the segment
- [x] Maps a sparse set of offsets to byte positions in the `.log` file
- [ ] Holds the segment's records in compressed form
> The offset index is sparse — about one entry per 4 KiB of log — so it stays small. The broker binary-searches it for the nearest offset at or below the target and scans forward in the `.log`. Records live in the `.log`, and consumer positions live in `__consumer_offsets`.
```

## Quick revision {#quick-revision}

- Topic: named log of partitions with its own config; order only within a partition.
- Key settings: partitions, RF, `min.insync.replicas`, `cleanup.policy`, `retention.ms` (7 days), `retention.bytes` (per partition, -1), `segment.bytes` (1 GiB), `segment.ms` (7 days).
- Names: ≤ 249 chars of `[a-zA-Z0-9._-]`; do not mix `.` and `_`; domain prefix; no service names; version only for breaking changes; cannot rename.
- One topic per aggregate keeps related events ordered; split when retention, access or throughput differ.
- Disable `auto.create.topics.enable` in production; create topics via reviewed code.
- Partition directory = segments named by 20-digit base offset: `.log`, sparse `.index`, `.timeindex`; active segment takes writes.
- Lookup: segment by base offset → sparse index → scan.
- Delete policy removes whole closed segments by age or size; data can outlive retention.
- Compact keeps latest record per key; offsets and order preserved; tombstone = key with `null` value, kept `delete.retention.ms` (24 h).
- Active segment never compacted or deleted; cleaner waits for `min.cleanable.dirty.ratio` (0.5).
- Tools: `kafka-topics.sh --create/--describe/--alter`, `kafka-configs.sh`; partitions can grow, never shrink.

## Key takeaways {#key-takeaways}

- A topic is a named, partitioned, replicated log whose partition count, replication and cleanup policy are decided up front and are expensive to change.
- Good topic boundaries follow ordering needs and data needs: related events that must stay ordered share a topic and key; data with different retention or access gets its own topic.
- Each partition is stored as a series of append-only segments with sparse indexes, which makes writes sequential and lookups by offset or time cheap.
- Delete-policy retention removes whole old segments by time or size; it is a minimum keep-time, not an exact deletion deadline.
- Log compaction keeps the latest value per key, uses tombstones for deletes, and turns a topic into a rebuildable table of current state.
- Create and inspect topics with `kafka-topics.sh` and `kafka-configs.sh`, and watch for under-replicated or leaderless partitions in describe output.
