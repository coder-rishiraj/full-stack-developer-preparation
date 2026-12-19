---
summary: A distributed message queue lets services hand work and events to each other durably, absorbing bursts and failures, at millions of messages a second. This lesson designs a log-based queue in the style of Apache Kafka, then goes deep on partitions, ordering and replication, offsets, acknowledgements and consumer groups, and retention, replay and rebalancing, comparing it with classic queues such as RabbitMQ and Amazon SQS, and ends with a 45-minute interview walkthrough.
difficulty: advanced
minutes: 115
objectives:
  - Estimate produce and consume bandwidth, replication traffic, storage, partitions and brokers for a message queue, stating every assumption
  - Explain how partitions give ordering per key and parallelism, and how leader-follower replication with in-sync replicas and a high watermark protects acknowledged messages
  - Compare at-most-once, at-least-once and effectively-once consumption, and design offset commits, visibility timeouts and dead-letter queues
  - Choose retention and compaction policies, use replay safely, and explain how consumer-group rebalancing works and why sticky, incremental protocols matter
  - Walk through broker, consumer and network failures and present the design in a 45-minute interview
---

## Introduction

A **message queue** is a service that sits between programs: **producers** write messages into it, and **consumers** read them out later, at their own pace. The producer does not need the consumer to be running, fast or even known; the queue stores each message durably until it has been handled. An online shop's checkout service writes "order placed" and returns to the customer at once, while the email service, the warehouse service and the analytics pipeline each pick the event up when they can. A **distributed** message queue spreads this work over many machines, so it can store terabytes, serve millions of messages a second and survive machines failing.

An analogy: a large post office sorting hall. Senders drop letters into numbered pigeonholes (partitions); letters for the same address always go into the same pigeonhole, so they stay in order. Each pigeonhole is copied by clerks to two other halls in case of fire (replication). Delivery teams come by and take letters from their assigned pigeonholes, writing down in a ledger how far they got (offsets), so a replacement can continue where a sick colleague stopped. Unlike a real post office, a log-based queue does not hand the letter over: it keeps every letter for a week, so a new team can read the whole week's post from the start (replay). The analogy breaks there, and that difference between a queue that deletes delivered messages and a log that keeps them is one of the main ideas in this lesson.

Interviewers ask this problem to see whether a candidate understands the guarantees behind tools they use daily: what ordering really means, when a message can be lost or duplicated, why consumers must be idempotent, and what happens during a broker failure or a consumer rebalance. This lesson follows the module's fixed structure: requirements, estimates, API, data model, high-level design, three deep dives, scaling, failures, trade-offs and an interview walkthrough. It designs a log-based system because that is what most interviews mean by "design Kafka", and contrasts it with classic queues throughout.

## Before you start

- **Queues, logs and pub/sub** as building blocks. See [[d5-queues]], [[d5-log-vs-queue]] and [[d5-queue-vs-pubsub]].
- **Replication and leaders**: leader-follower, synchronous versus asynchronous copies. See [[d4-leader-follower]] and [[d4-sync-async-replication]].
- **Consensus** for choosing leaders and storing cluster metadata. See [[d4-consensus]] and [[d4-raft]].
- **Delivery semantics and idempotency**. See [[d4-delivery-semantics]], [[d4-idempotency]] and [[d4-exactly-once-scope]].
- **Acknowledgement, visibility timeouts and dead-letter queues**. See [[d5-ack-visibility-dlq]] and [[d5-poison-replay]].
- **Partitioning and ordering**. See [[d4-partitioning]] and [[d5-ordering-partitions]].

## Requirements

### Functional requirements

1. **Topics**: named streams of messages (`orders`, `payments`). Producers publish to a topic; consumers subscribe to it.
2. **Produce** a message with an optional **key**, a value (bytes) and headers; receive an acknowledgement once it is stored durably.
3. **Consume** messages in order per key, with many consumers sharing the work of one topic (a **consumer group**), and many independent groups each receiving every message.
4. **Acknowledge** progress, so that after a crash a consumer resumes where it left off.
5. **Retain** messages for a configured time or size, and **replay** from an earlier position.
6. **Dead-letter** messages that repeatedly fail processing.

Out of scope unless asked: cross-datacentre replication (discussed as a follow-up), schema registry, stream processing frameworks built on top, per-message delay scheduling ([[d10-job-scheduler]]).

### Non-functional requirements

- **Durability**: once acknowledged, a message must not be lost, even if a machine dies.
- **High throughput**: around a million messages a second on average, three times that at peak.
- **Low latency**: end-to-end (produce to consume) in tens of milliseconds normally.
- **Ordering**: messages with the same key are consumed in the order they were produced.
- **Availability**: losing one broker must not stop producers or consumers for more than seconds.
- **Scalability**: add brokers and partitions without downtime.
- **Delivery semantics**: at least once by default; effectively once achievable with idempotent producers and consumers.

## Scale estimates

Assume **1 million messages a second** on average at **1 KB** each, a peak of **3×**, **replication factor 3**, **7 days** of retention, **4 consumer groups** reading everything, about **10 MB/s** of comfortable write throughput per partition, brokers with **20 TB** of usable disk and network cards giving about **1,000 MB/s** each way.

```js title="mq-estimate.js"
// Back-of-the-envelope numbers for a distributed log-based message queue.
const MSGS_PER_SEC = 1e6;          // average messages produced per second (all topics)
const MSG_BYTES = 1000;            // average message incl. key, headers, overhead
const PEAK_FACTOR = 3;
const REPLICATION = 3;             // copies of every partition
const RETENTION_DAYS = 7;
const CONSUMER_GROUPS = 4;         // independent services reading every message
const PARTITION_MBPS = 10;         // comfortable write throughput per partition (assumed)
const BROKER_DISK_TB = 20;         // usable disk per broker
const BROKER_NET_MBPS = 1000;      // usable network per broker in MB/s (~10 Gbit/s NIC, 80%)

const MB = 1e6, TB = 1e12;
const inAvg = MSGS_PER_SEC * MSG_BYTES, inPeak = inAvg * PEAK_FACTOR;
console.log("produce   avg", (inAvg / MB).toFixed(0), "MB/s  peak", (inPeak / MB).toFixed(0), "MB/s");
const replicationOut = inPeak * (REPLICATION - 1);
const consumeOut = inPeak * CONSUMER_GROUPS;
console.log("replication traffic at peak", (replicationOut / MB).toFixed(0), "MB/s",
  " consumer reads at peak", (consumeOut / MB).toFixed(0), "MB/s");
const stored = inAvg * 86400 * RETENTION_DAYS * REPLICATION;
console.log("stored (7 days x3)", (stored / TB).toFixed(0), "TB");
const partitions = Math.ceil(inPeak / MB / PARTITION_MBPS);
console.log("partitions for peak writes", partitions);
const brokersDisk = Math.ceil(stored / TB / BROKER_DISK_TB);
// Network cards are full duplex: inbound and outbound each have their own capacity.
const inbound = inPeak + replicationOut;           // producers + followers fetching copies
const outbound = replicationOut + consumeOut;      // copies sent to followers + consumers
console.log("cluster network at peak: in", (inbound / MB).toFixed(0), "MB/s  out",
  (outbound / MB).toFixed(0), "MB/s");
const brokersNet = Math.ceil(Math.max(inbound, outbound) / MB / BROKER_NET_MBPS);
console.log("brokers needed: by disk", brokersDisk, " by network", brokersNet);
```

```output
produce   avg 1000 MB/s  peak 3000 MB/s
replication traffic at peak 6000 MB/s  consumer reads at peak 12000 MB/s
stored (7 days x3) 1814 TB
partitions for peak writes 300
cluster network at peak: in 9000 MB/s  out 18000 MB/s
brokers needed: by disk 91  by network 18
```

What each line means for the design:

- **1 GB/s produced on average, 3 GB/s at peak.** Every byte is written to disk on three machines and read by four consumer groups, so the work multiplies.
- **6 GB/s of replication traffic and 12 GB/s of consumer reads at peak.** Reads are the biggest flow. Brokers must serve reads efficiently, ideally straight from the operating system's page cache without copying data through the application (Kafka uses the kernel's zero-copy `sendfile` for this when TLS is not in the way).
- **About 1.8 PB stored** for 7 days at 3 copies. Disk, not CPU, sets the cluster size here: **91 brokers by disk, 18 by network**. Shortening retention, compressing messages (often 3-5× for JSON) or moving old segments to object storage (tiered storage) changes the answer dramatically.
- **300 partitions** for the peak write rate at 10 MB/s each. In practice more are created (headroom, and parallelism for consumers, since one partition is read by at most one consumer in a group), but each partition has a cost in files, memory and recovery time, so "as many as possible" is wrong too.

> [!NOTE] Where the bytes go
> Many candidates size a queue by the produce rate alone. Here the produce rate is 3 GB/s at peak, but the cluster moves 9 GB/s in and 18 GB/s out because of replication and fan-out to consumer groups. Always multiply by both.

## API

```http title="queue-api.http"
# Admin: create a topic with partitions and replication.
POST /v1/topics
{ "name": "orders", "partitions": 48, "replication_factor": 3,
  "config": { "retention.ms": 604800000, "min.insync.replicas": 2, "cleanup.policy": "delete" } }

# Produce: batched; each record has an optional key. acks = "all" waits for in-sync replicas.
POST /v1/topics/orders/records?acks=all
{ "producer_id": 8812, "epoch": 0, "base_sequence": 4100,
  "records": [ { "key": "order-7", "value": "eyJ...", "headers": { "trace": "a1" } }, ... ] }
-> 200 { "partition": 17, "base_offset": 99812, "count": 25 }

# Consume: a group member fetches from the partitions assigned to it, from a position.
GET /v1/topics/orders/partitions/17/records?offset=99800&max_bytes=1048576&wait_ms=500
-> 200 { "records": [ { "offset": 99800, "key": "order-7", "value": "..." }, ... ],
         "high_watermark": 99837 }

# Commit progress for a consumer group.
POST /v1/groups/billing/offsets
{ "offsets": [ { "topic": "orders", "partition": 17, "offset": 99837 } ] }
```

Design notes: real systems use a binary protocol over long-lived TCP connections rather than HTTP, with batching everywhere (Kafka's protocol is the usual reference); the HTTP shape above shows the same information. Fetch requests **long-poll** (`wait_ms`): they wait briefly for new data rather than returning empty, which cuts latency and wasted requests. The producer's `producer_id` and sequence numbers let the broker drop duplicate retries (idempotent producer, deep dive 2). The consumer sends the **offset of the next record to read**, not the last one processed.

## Data model

```text title="what the brokers store"
Topic metadata (in the controller's replicated metadata log)
  topic(name, partitions, replication_factor, config)
  partition(topic, id, leader, replicas[], isr[], leader_epoch)

Partition data (on each replica's local disk)
  /data/orders-17/
    00000000000099000.log        segment: records appended in offset order
    00000000000099000.index      sparse offset -> byte position index
    00000000000099000.timeindex  timestamp -> offset index
    00000000000101500.log        active segment (only this one receives appends)

Consumer group state (in an internal, compacted topic)
  committed_offset(group, topic, partition) -> offset, metadata, commit time
```

A partition is an **append-only log**: records get consecutive **offsets** (0, 1, 2, ...) and are never modified in place. The log is split into **segment** files of about a gigabyte; only the newest one is written, and old ones are deleted or compacted whole, which makes retention cheap. Sparse indexes map offsets and timestamps to positions so a consumer can seek quickly. Committed offsets are themselves stored as messages in an internal compacted topic (Kafka calls it `__consumer_offsets`), so the queue stores its own bookkeeping with the same durability.

## High-level design

```mermaid title="Log-based message queue"
flowchart LR
  P1["Producers"] --> B1["Broker 1: leader p0, follower p1"]
  P1 --> B2["Broker 2: leader p1, follower p2"]
  P1 --> B3["Broker 3: leader p2, follower p0"]
  B1 -->|"replicate"| B3
  B2 -->|"replicate"| B1
  B3 -->|"replicate"| B2
  CT["Controller quorum (Raft): metadata, leader election"] --> B1
  CT --> B2
  CT --> B3
  B1 --> G1["Consumer group: billing"]
  B2 --> G1
  B3 --> G2["Consumer group: analytics"]
  B1 --> G2
```

What to notice: each partition has one **leader** broker that handles its writes and reads, and followers on other brokers that copy it; leadership is spread so every broker leads some partitions. A small **controller quorum** using Raft holds the metadata (which broker leads which partition) and elects new leaders when brokers fail ([[d4-raft]]). Each consumer group independently reads all partitions. Kafka adopted exactly this controller design (KRaft) and removed its earlier dependence on ZooKeeper entirely in version 4.0 (2025).

The life of a message:

1. The producer library hashes the key `order-7` to pick partition 17, adds the record to a batch for that partition, compresses it, and sends the batch to partition 17's leader.
2. The leader appends the batch to its active segment (writing to the page cache; the operating system flushes to disk). Followers fetch the new records and append them too.
3. When every **in-sync replica** has the records, the leader advances the **high watermark** and, with `acks=all`, acknowledges the producer.
4. A consumer in the `billing` group, which owns partition 17, long-polls the leader and receives records up to the high watermark.
5. After processing them, it commits offset 99837 for partition 17. If it crashes, its replacement starts from there.

## Partitions, ordering and replication {#d10-mq-partitions-replication}

A **partition** is one ordered, append-only log; a topic is split into many partitions so that its data and load can be spread across machines. **Replication** keeps copies of each partition on several brokers so that a machine failure loses nothing acknowledged. Together they decide the queue's throughput, its ordering guarantee and its durability.

### Why partition at all

A single log on a single machine is limited by that machine's disk and network, and only one consumer could read it in order. Splitting a topic into `P` partitions gives `P` independent logs that can live on different brokers, be written in parallel and be read by up to `P` consumers in a group in parallel. The price is that **order is guaranteed only within a partition**. There is no global order across a topic with more than one partition, and asking for one means using a single partition, with a single partition's throughput.

### Choosing the partition: keys

Most applications need order only per entity: all events of order 7 in sequence, but no particular order between order 7 and order 9. The producer therefore picks the partition by hashing the **message key** (`partition = hash(key) mod P`), so all messages with one key land in one partition, in production order. Messages without a key are spread for balance; Kafka's producer, since version 2.4, fills a batch for one partition before moving to the next ("sticky" partitioning), which makes larger batches than strict round-robin.

The simulation's first part shows keyed partitioning:

```js title="replication.js"
// A partitioned log with leader-follower replication. Shows (1) per-key ordering via
// key hashing, (2) the high watermark, and (3) what acks=1 and acks=all lose when the
// leader dies before followers have copied its latest records.
function hash(s) {                                   // small deterministic string hash
  let h = 0x811c9dc5;
  for (let i = 0; i < s.length; i++) { h ^= s.charCodeAt(i); h = Math.imul(h, 0x01000193); }
  return h >>> 0;
}
const PARTITIONS = 3;
const partitionFor = (key) => hash(key) % PARTITIONS;

// 1. Keyed partitioning keeps each key's events in order inside one partition.
const logs = Array.from({ length: PARTITIONS }, () => []);
const events = [["order-7", "created"], ["order-9", "created"], ["order-7", "paid"],
  ["order-4", "created"], ["order-9", "paid"], ["order-7", "shipped"]];
for (const [key, value] of events) logs[partitionFor(key)].push(`${key}:${value}`);
logs.forEach((l, p) => console.log(`partition ${p}: ${l.join(", ") || "(empty)"}`));

// 2 and 3. One partition, replicas on brokers A (leader), B and C.
function run(acks) {
  const replicas = { A: [], B: [], C: [] };
  let leader = "A";
  const isr = new Set(["A", "B", "C"]);
  const acked = [];
  const highWatermark = () => Math.min(...[...isr].map((r) => replicas[r].length));
  const produce = (record, followersFetch) => {
    replicas[leader].push(record);
    for (const f of followersFetch) replicas[f].push(record);   // followers that fetched in time
    // acks=1: confirm once the leader has it. acks=all: once every in-sync replica has it.
    if (acks === "1" || [...isr].every((r) => replicas[r].length === replicas[leader].length)) {
      acked.push(record);
    }
  };
  produce("m1", ["B", "C"]);
  produce("m2", ["B", "C"]);
  produce("m3", []);                 // the network to B and C stalls: only A has m3
  produce("m4", []);
  const hwBefore = highWatermark();
  // Leader A crashes. B, which is in sync up to the high watermark, becomes leader.
  isr.delete("A");
  leader = "B";
  replicas.A.length = hwBefore;      // when A returns it truncates to the high watermark
  const survived = replicas.B;
  const lost = acked.filter((r) => !survived.includes(r));
  console.log(`acks=${acks.padEnd(3)} producer saw acks for [${acked}]  high watermark ${hwBefore}` +
    `  new leader B has [${survived}]  acknowledged but lost: [${lost}]`);
}
run("1");
run("all");
```

```output
partition 0: order-9:created, order-4:created, order-9:paid
partition 1: order-7:created, order-7:paid, order-7:shipped
partition 2: (empty)
acks=1   producer saw acks for [m1,m2,m3,m4]  high watermark 2  new leader B has [m1,m2]  acknowledged but lost: [m3,m4]
acks=all producer saw acks for [m1,m2]  high watermark 2  new leader B has [m1,m2]  acknowledged but lost: []
```

The three events of `order-7` all land in partition 1 in order; `order-9` and `order-4` share partition 0, interleaved but each in its own order. Partition 2 happens to receive nothing in this tiny example, a reminder that hashing balances only on average. Two consequences matter in practice:

- **Changing the number of partitions changes `hash mod P`** for most keys, so new messages for a key may go to a different partition than old ones, breaking per-key order across the change. Choose a partition count with headroom up front, and if it must grow, accept a transition or migrate deliberately.
- **Hot keys**: one very busy key (a celebrity account, a huge customer) overloads its partition, and no amount of partitions helps, since one key maps to one partition. Fixes are application-level: split the key (`customer-42#3`) when strict per-key order is not needed, or give the hot entity its own topic ([[d4-hot-partitions]]).

### Leader-follower replication

Each partition has a **replication factor**, typically 3: one **leader** and two **followers** on different brokers (and ideally different racks or availability zones). Producers write to the leader; followers continuously fetch from the leader and append the same records at the same offsets ([[d4-leader-follower]]).

The leader tracks which followers are keeping up: the **in-sync replica set** (ISR). A follower that stops fetching or falls too far behind for a configured time (`replica.lag.time.max.ms`, 30 seconds by default in recent Kafka versions) is removed from the ISR, and rejoins once it catches up. The **high watermark** is the highest offset that every member of the ISR has; only records below it are **committed** and visible to consumers. This prevents a consumer from reading a record that could still disappear in a failover.

### What acks means for durability

The producer chooses how long to wait before treating a write as done:

- **`acks=0`**: do not wait at all. Fastest, and messages can vanish silently.
- **`acks=1`**: wait until the leader has appended it. If the leader dies before followers copy the record, it is lost even though the producer was told it succeeded.
- **`acks=all`**: wait until every replica currently in the ISR has it. Combined with **`min.insync.replicas=2`** (refuse writes when fewer than 2 replicas are in sync), an acknowledged message survives the loss of any one broker.

The simulation's second part makes this concrete. The leader A receives m1 and m2, which both followers copy, then m3 and m4 while the network to the followers stalls. A crashes and follower B becomes leader. With `acks=1`, the producer was told all four succeeded, but B has only m1 and m2: **two acknowledged messages are lost**. With `acks=all`, the producer received acknowledgements only for m1 and m2; m3 and m4 were never confirmed, so the producer retries them against the new leader and nothing acknowledged is lost. In real Kafka the stalled followers would eventually drop out of the ISR, after which `acks=all` would succeed with fewer copies; `min.insync.replicas` is what stops it shrinking to only the leader.

Since Kafka 3.0, the Java producer's defaults are `acks=all` with idempotence enabled; the broker-side `min.insync.replicas` still defaults to 1 and must be raised for the guarantee above.

### Leader failure and truncation

When a leader's broker dies, the controller notices (missed heartbeats) and chooses a new leader **from the ISR**, so the new leader has every committed record. It increments the partition's **leader epoch**. When the old leader returns, it may hold records that were never committed (m3 and m4 above); it learns the new epoch's starting offset and **truncates** its log back to that point, then follows the new leader. Truncation of uncommitted records is safe because no consumer saw them (they were above the high watermark) and no `acks=all` producer was told they were stored.

If every ISR member is gone, the system must choose between availability and consistency ([[d4-cap]]): wait for an in-sync replica to come back, or elect an out-of-sync replica and lose whatever it is missing (**unclean leader election**). Kafka disables unclean election by default, choosing consistency.

### Replication across racks and regions

Placing the three replicas of each partition in three availability zones means a whole zone can fail without data loss; the price is cross-zone network traffic for replication (and cross-zone transfer charges in the cloud), which consumers can reduce by reading from a follower in their own zone, a feature Kafka added in version 2.4. Replication across regions is usually done asynchronously by a separate mirroring process, because waiting for another region on every write would add tens of milliseconds ([[d5-multi-region-replication]]).

```quiz
Q: A topic has replication factor 3, `acks=all` and `min.insync.replicas=1`. Two followers fall behind and leave the ISR; then the leader's disk fails. What happens to messages acknowledged after the followers left?
- [ ] They are safe, because acks=all always waits for three copies
- [x] They are lost: with only the leader in the ISR, acks=all waited for the leader alone, and the remaining replicas never received them
- [ ] They are recovered from the consumers' local caches
- [ ] The producer receives an error for each of them after the failure
> acks=all waits for the current ISR, not for the replication factor. When the ISR shrinks to the leader, every acknowledgement means "one copy". min.insync.replicas=2 would have rejected writes instead (NotEnoughReplicas), trading availability for durability. Consumers do not hold a recovery copy, and acknowledgements already sent cannot be withdrawn.
```

## Offsets, acknowledgements and consumer groups {#d10-mq-offsets-ack}

Reading a message is not the hard part; knowing **what has been processed** is. An **offset** is a record's position in a partition, and a consumer's committed offset is its bookmark: "everything before this has been handled". An **acknowledgement** is how a consumer tells the queue that one message is done. A **consumer group** is a set of consumers sharing the work of a topic. How these three fit together decides whether a crash loses messages, repeats them, or neither.

### Consumer groups

Every consumer belongs to a named group. Within a group, **each partition is assigned to exactly one consumer**, so each message is processed by one member of the group, and per-partition order is preserved. Different groups are independent: `billing` and `analytics` each receive every message and keep their own offsets. This one mechanism gives both work sharing (queue semantics, within a group) and broadcast (pub/sub semantics, across groups) ([[d5-queue-vs-pubsub]]).

The limit follows directly: a group can have at most as many **active** consumers as the topic has partitions. With 12 partitions, a 13th consumer sits idle. To scale consumption beyond that, add partitions (with the key-mapping caveat above) or process each partition's messages with internal parallelism while keeping per-key order (for example, a pool of worker threads, each handling a subset of keys).

### Two ways to track progress

**Log-based systems (Kafka, Pulsar, Kinesis)** track one offset per partition per group. Committing offset 100 acknowledges everything below 100 at once. This is cheap (one number), and it makes replay trivial (move the offset back), but it means a message cannot be skipped individually: one slow or failing message blocks those behind it in that partition.

**Classic queues (RabbitMQ, Amazon SQS, ActiveMQ)** track each message. A consumer receives a message, which becomes invisible to others for a **visibility timeout** (in SQS, 30 seconds by default, up to 12 hours); if the consumer deletes (acknowledges) it in time, it is gone; if not, it becomes visible again and another consumer gets it. Each message is acknowledged individually, so one slow message does not block others, but order is weaker (most standard queues do not guarantee it, and FIFO variants trade throughput for it) and there is no replay after deletion.

### Delivery semantics come from where you commit

Consider a consumer that applies payments to balances and crashes once mid-batch. Where it commits its offset decides the outcome:

- **Commit before processing → at-most-once.** The bookmark moves first. If the consumer crashes before finishing, the replacement starts after the unprocessed messages: **lost**.
- **Commit after processing → at-least-once.** The bookmark moves only after the work is done. A crash between the work and the commit makes the replacement redo that work: **duplicates**.
- **Commit after processing, with idempotent processing → effectively once.** Duplicates still arrive, but applying a message twice has no further effect, because the consumer records which message IDs it has applied **in the same transaction as the effect** (or stores the consumed offset alongside the result).

```js title="offsets.js"
// Consumer offsets and acknowledgement. A consumer reads a partition, applies each
// message to a bank balance, and crashes once, right after message 6. Where it commits
// its offset decides whether messages are lost, duplicated, or applied exactly once.
const log = Array.from({ length: 10 }, (_, i) => ({ offset: i, id: `pay-${i}`, amount: 10 }));
const CRASH_AFTER = 6;

function consume(strategy) {
  let committed = 0;                  // next offset to read, stored durably by the broker
  let balance = 0;
  const applied = new Set();          // for the idempotent strategy: stored WITH the balance
  let crashed = false;
  for (;;) {
    const pos = committed;
    const batch = log.slice(pos, pos + 4);           // poll up to 4 messages
    if (!batch.length) break;
    if (strategy === "commit-before") committed = pos + batch.length;   // at-most-once
    let crashedNow = false;
    for (const m of batch) {
      if (strategy === "idempotent" && applied.has(m.id)) continue;      // already done
      balance += m.amount;
      if (strategy === "idempotent") applied.add(m.id);  // same transaction as the balance
      if (m.offset === CRASH_AFTER && !crashed) { crashed = true; crashedNow = true; break; }
    }
    if (crashedNow) continue;         // restart: resume from the last committed offset
    if (strategy !== "commit-before") committed = pos + batch.length;   // at-least-once
  }
  return balance;
}
const expected = log.length * 10;
for (const s of ["commit-before", "commit-after", "idempotent"]) {
  const b = consume(s);
  const note = b === expected ? "correct" : b < expected ? "LOST messages" : "DUPLICATES applied";
  console.log(`${s.padEnd(13)} balance ${b} (expected ${expected}) -> ${note}`);
}

// Queue-style acknowledgement with a visibility timeout and a dead-letter queue.
const MAX_RECEIVES = 3;
const queue = [{ id: "job-a", failsTimes: 0 }, { id: "job-b", failsTimes: 2 },
  { id: "job-c", failsTimes: 99 }];
const dlq = [], done = [];
let t = 0;
const pending = queue.map((m) => ({ ...m, receives: 0, visibleAt: 0 }));
while (pending.length) {
  pending.sort((a, b) => a.visibleAt - b.visibleAt);
  const m = pending[0];
  t = Math.max(t, m.visibleAt);
  m.receives++;
  if (m.receives > m.failsTimes) { done.push(`${m.id}@${t}s`); pending.shift(); continue; }
  // Worker fails and never deletes the message: it reappears after the 30 s timeout.
  if (m.receives >= MAX_RECEIVES) { dlq.push(m.id); pending.shift(); continue; }
  m.visibleAt = t + 30;
}
console.log("processed:", done.join(", "), " dead-lettered:", dlq.join(", "));
```

```output
commit-before balance 90 (expected 100) -> LOST messages
commit-after  balance 130 (expected 100) -> DUPLICATES applied
idempotent    balance 100 (expected 100) -> correct
processed: job-a@0s, job-b@60s  dead-lettered: job-c
```

Reading the output:

- **commit-before** ends at 90 instead of 100: it committed offset 8 before processing the batch 4-7, crashed after 6, and the restart skipped message 7.
- **commit-after** ends at 130: it applied 4, 5 and 6, crashed before committing, and the restart applied them again.
- **idempotent** ends at exactly 100: the restart re-delivered 4, 5 and 6, but they were recorded as applied and skipped. The **dedupe record must be stored atomically with the effect**; if it were saved separately, a crash between the two would reintroduce either loss or duplicates.
- The second part shows the classic-queue model: `job-a` succeeds at once; `job-b` fails twice, reappears after each 30-second visibility timeout and succeeds at 60 s; `job-c` always fails and after 3 receives moves to the **dead-letter queue** instead of retrying forever.

### Exactly once, precisely

"Exactly once" is a statement about a **scope** ([[d4-exactly-once-scope]]). Inside the queue, Kafka provides two tools:

- The **idempotent producer**: each producer has an ID and numbers its batches per partition; the broker rejects a batch whose sequence number it has already stored, so a producer retry after a lost acknowledgement does not create a duplicate.
- **Transactions**: a producer can write to several partitions and commit consumer offsets **atomically**; consumers reading with `isolation.level=read_committed` see only committed transactions. This gives exactly-once for read-process-write pipelines that stay within Kafka (consume from one topic, produce to another).

Once processing has an external side effect (charging a card, sending an email, writing to another database), the queue cannot make it exactly once. The consumer must be idempotent, using an idempotency key or a dedupe table stored with the effect ([[d4-idempotency]]), or the outbox pattern on the producing side ([[d4-outbox-cdc]]).

### Poison messages and dead letters

A **poison message** is one that always fails (malformed, or triggering a bug). In a classic queue it is redelivered until its receive count passes a limit, then moved to a dead-letter queue. A log has no per-message redelivery: the consumer must decide. Common patterns are: retry a few times in process with backoff; then publish the message to a **retry topic** (processed later, possibly with delay) and after more failures to a **dead-letter topic**; commit the original offset and move on, so the partition is not blocked. Dead-lettered messages are monitored, inspected and replayed after a fix ([[d5-poison-replay]]).

### Liveness of consumers

The group needs to know when a member died so its partitions can move. Consumers send **heartbeats**; if none arrive within the session timeout (45 seconds by default since Kafka 3.0), the member is removed. Separately, a consumer that keeps heartbeating but stops polling (stuck in a long processing loop) is removed after `max.poll.interval.ms` (5 minutes by default). Processing that legitimately takes longer than that must either poll more often with smaller batches or hand work to other threads while pausing the partition.

```quiz
Q: A consumer reads a batch of 500 messages, writes each to a database, then commits the offset. Occasionally it crashes between the database writes and the commit. Which change makes the end result correct?
- [ ] Commit the offset before writing to the database
- [ ] Increase the session timeout so the consumer is never considered dead
- [x] Make the database write idempotent, for example by upserting on a message ID or storing the consumed offset in the same database transaction as the data
- [ ] Use acks=all on the producer
> The setup is at-least-once: after a crash, some messages are processed again. Committing first would turn duplicates into losses. A longer timeout does not prevent crashes. Producer acks affect durability in the queue, not consumer duplicates. Making the effect idempotent, or storing the offset atomically with the data and seeking to it on restart, makes reprocessing harmless.
```

## Retention, replay and rebalancing {#d10-mq-retention-rebalance}

A log-based queue keeps messages after they are consumed, so it needs rules for when to delete them: **retention**. Because messages stay, consumers can go back and read them again: **replay**. And because consumers come and go, partitions must be redistributed among the members of a group: **rebalancing**. All three are routine operations that cause production incidents when misunderstood.

### Retention policies

Retention is set per topic and works on whole **segment files**, which is why it is cheap: deleting a 1 GB file is one operation, compared with deleting millions of records individually.

- **Time-based deletion** (Kafka's default, 7 days): a segment is deleted when its newest record is older than the retention period.
- **Size-based deletion**: delete the oldest segments when the partition exceeds a size.
- **Compaction**: keep only the **latest record for each key**, removing older values for the same key. A record with a key and a null value (a **tombstone**) means "delete this key"; the tombstone itself is removed after a further delay so that slow consumers still see the deletion. A compacted topic acts as a durable, replayable table of current values: the latest address per user, the latest configuration per service, consumer offsets themselves.
- **Tiered storage**: keep recent segments on broker disks and move older ones to object storage, making long retention affordable. Kafka added this as a production feature in version 3.9; other systems such as Pulsar were built around separating serving from storage.

The simulation's second part shows both deletion and compaction on a ten-record partition with segments of four records:

```js title="rebalance.js"
// Part 1: how many partitions change owner when a consumer joins or leaves a group,
// under range assignment (recompute from scratch) and sticky assignment (keep what you can).
const parts = Array.from({ length: 12 }, (_, i) => `p${i}`);

function rangeAssign(consumers) {
  const out = {}, per = Math.floor(parts.length / consumers.length);
  let extra = parts.length % consumers.length, i = 0;
  for (const c of [...consumers].sort()) {
    const n = per + (extra-- > 0 ? 1 : 0);
    out[c] = parts.slice(i, i + n); i += n;
  }
  return out;
}
function stickyAssign(prev, consumers) {
  const base = Math.floor(parts.length / consumers.length);
  let extra = parts.length % consumers.length;   // this many consumers may hold base + 1
  const out = {}, free = [];
  for (const c of consumers) {                   // keep what you owned, up to a fair share
    const owned = prev[c] ?? [];
    const quota = base + (extra > 0 && owned.length > base ? (extra--, 1) : 0);
    out[c] = owned.slice(0, quota);
    free.push(...owned.slice(quota));
  }
  for (const p of parts) {                       // partitions of departed consumers are free
    if (!consumers.some((c) => (prev[c] ?? []).includes(p))) free.push(p);
  }
  for (const p of free) {                        // hand free partitions to the least loaded
    const c = consumers.reduce((a, b) => (out[b].length < out[a].length ? b : a));
    out[c].push(p);
  }
  return out;
}
const ownerOf = (a, p) => Object.keys(a).find((c) => a[c].includes(p));
const moved = (a, b) => parts.filter((p) => ownerOf(a, p) !== ownerOf(b, p)).length;
const fmt = (a) => Object.entries(a).map(([c, ps]) => `${c}=${ps.length}`).join(" ");

let range = rangeAssign(["c1", "c2", "c3"]), sticky = range;
console.log("start (3 consumers):", fmt(range));
const changes = [["c4 joins", ["c1", "c2", "c3", "c4"]], ["c2 leaves", ["c1", "c3", "c4"]]];
for (const [label, group] of changes) {
  const r = rangeAssign(group), s = stickyAssign(sticky, group);
  console.log(`${label.padEnd(9)} range moves ${moved(range, r)} partitions (${fmt(r)});` +
    ` sticky moves ${moved(sticky, s)} (${fmt(s)})`);
  range = r; sticky = s;
}

// Part 2: retention. A partition log is a series of segment files; time-based retention
// deletes whole old segments, while compaction keeps only the latest value per key.
const SEGMENT_RECORDS = 4;
const records = [
  ["user-1", "a@x"], ["user-2", "b@x"], ["user-1", "a2@x"], ["user-3", "c@x"],
  ["user-2", "b2@x"], ["user-4", "d@x"], ["user-3", null], ["user-1", "a3@x"],
  ["user-5", "e@x"], ["user-2", "b3@x"],
].map(([key, value], offset) => ({ offset, key, value, day: Math.floor(offset / 2) }));
const segments = [];
for (let i = 0; i < records.length; i += SEGMENT_RECORDS) {
  segments.push(records.slice(i, i + SEGMENT_RECORDS));
}
const today = 5, RETENTION_DAYS = 3;
const kept = segments.filter((seg) => today - seg[seg.length - 1].day < RETENTION_DAYS);
console.log(`delete policy, ${RETENTION_DAYS}-day retention: keeps offsets`,
  kept.flat().map((r) => r.offset).join(","), `(segments kept ${kept.length} of ${segments.length})`);
const latest = new Map();
for (const r of records) latest.set(r.key, r);
const compacted = [...latest.values()]
  .filter((r) => r.value !== null)               // a null value is a tombstone: delete key
  .sort((a, b) => a.offset - b.offset);
console.log("compact policy: keeps", compacted.map((r) => `${r.offset}:${r.key}=${r.value}`).join(" "));
```

```output
start (3 consumers): c1=4 c2=4 c3=4
c4 joins  range moves 6 partitions (c1=3 c2=3 c3=3 c4=3); sticky moves 3 (c1=3 c2=3 c3=3 c4=3)
c2 leaves range moves 4 partitions (c1=4 c3=4 c4=4); sticky moves 3 (c1=4 c3=4 c4=4)
delete policy, 3-day retention: keeps offsets 4,5,6,7,8,9 (segments kept 2 of 3)
compact policy: keeps 5:user-4=d@x 7:user-1=a3@x 8:user-5=e@x 9:user-2=b3@x
```

The retention lines show:

- **Deletion with 3 days of retention** keeps offsets 4 to 9. The first segment (offsets 0-3, newest record from day 1) is older than 3 days and is deleted whole. Offset 4, from day 2, is exactly at the limit but survives because its segment also holds newer records: retention is approximate at segment granularity, and data can live somewhat longer than the setting.
- **Compaction** keeps one record per live key: user-4, user-1, user-5 and user-2, each with its latest value. user-3 disappears because its latest record is a tombstone. Offsets are preserved (5, 7, 8, 9), with gaps, so consumers' bookmarks remain valid. (Real compaction runs in the background and never touches the active segment, so recent duplicates remain until their segment closes.)

### Replay

Because offsets are just numbers, a consumer group can **reset** them: to the earliest retained offset, to a timestamp (using the time index), or to a specific offset. Uses:

- **Recovering from a bug**: deploy the fixed consumer and replay the last six hours to recompute results.
- **Backfilling a new service**: a new consumer group starts from the earliest offset and builds its state from history.
- **Rebuilding a derived store**: a search index or cache is rebuilt by replaying a compacted topic ([[d5-event-sourcing]]).

Replay is only as safe as the consumer's idempotency: replaying a topic that sends emails sends them again. Replays also compete with live traffic for broker disk reads, since old segments are no longer in the page cache, so they are throttled or run against follower replicas. Classic queues cannot replay deleted messages; a common pattern is to put a log in front and fan out to queues from it.

### Rebalancing

A **rebalance** redistributes a group's partitions when a consumer joins, leaves or dies, or when partitions are added. One member (or, in Kafka's newer protocol, the broker-side group coordinator) computes an assignment; members stop consuming the partitions they lose, commit their offsets for them, and start consuming the ones they gain from the committed offsets.

The original protocol was **eager**: every member gave up **all** its partitions at the start of each rebalance and waited for the new assignment, so the whole group stopped consuming ("stop the world"), even if only one partition moved. In large groups with frequent membership changes (rolling deployments, autoscaling, a flapping instance) this caused repeated pauses and growing lag.

Two improvements matter:

- **Sticky assignment**: keep each partition with its current owner when possible and move only as many as balance requires. Moving a partition is costly beyond the pause, because the new owner may need to rebuild local state or warm caches for it.
- **Incremental cooperative rebalancing**: only the partitions that actually move are revoked; members keep consuming everything else during the rebalance. Kafka clients have supported a cooperative-sticky assignor since 2.4, and Kafka 4.0 made a new consumer group protocol (KIP-848) generally available, in which the broker computes assignments and reconciles members incrementally, avoiding group-wide pauses.

The simulation's first part compares a **range** assignor, which recomputes contiguous ranges from scratch, with a **sticky** one, for 12 partitions:

- When `c4` joins a 3-member group, range assignment moves **6** partitions, while sticky moves **3**, the minimum needed to give the newcomer its share of 3.
- When `c2` leaves, its 3 partitions must move under any strategy. Sticky moves exactly those **3** and leaves every other partition where it was; range moves **4**, because recomputing contiguous ranges also shifts one partition between two members that stayed.

Fewer moves means fewer pauses, fewer reprocessed messages (each moved partition restarts from its last commit, so uncommitted work is redone) and less state to rebuild.

### Making rebalances rare and cheap

- **Static membership**: give each consumer instance a stable ID (Kafka's `group.instance.id`), so a quick restart during a deployment does not trigger a rebalance as long as it returns within the session timeout.
- **Commit before giving up a partition**: in the revocation callback, commit offsets for revoked partitions, so the new owner does not redo work.
- **Right-size timeouts**: too short and slow garbage collection pauses cause needless rebalances; too long and real failures take a long time to detect.
- **Avoid long processing inside the poll loop** that trips `max.poll.interval.ms` and expels a healthy consumer.

```quiz
Q: A team runs 40 consumers in one group on a 40-partition topic and deploys by restarting instances one at a time. During each deployment, consumer lag spikes across all partitions for several minutes. What is the most likely cause and fix?
- [ ] The topic needs 400 partitions
- [x] Each restart triggers an eager rebalance that pauses every consumer; use cooperative incremental rebalancing (or the newer group protocol) with sticky assignment, and static membership so quick restarts do not rebalance at all
- [ ] Retention is too short, so messages are deleted during the deployment
- [ ] The producers must be stopped during deployments
> A rolling restart of 40 instances can cause dozens of rebalances. With the eager protocol each one revokes all partitions from all members, so the whole group stops repeatedly. Cooperative rebalancing revokes only partitions that move, sticky assignment minimises moves, and static membership lets a restarted instance reclaim its partitions without any rebalance. More partitions would not help, and nothing is deleted or requires stopping producers.
```

## Scaling and bottlenecks

| Stage | Design | What breaks next |
|---|---|---|
| 1. Single node | One broker, a few topics, no replication | Disk or network of one machine; total loss on failure |
| 2. Replicated cluster | Partitions spread over brokers, RF 3, ISR, acks=all | Partition count limits consumer parallelism; hot keys |
| 3. Many partitions and groups | Hundreds to thousands of partitions; many consumer groups | Metadata and recovery time; rebalances in big groups |
| 4. Efficient storage | Compression, batching, tiered storage to object storage | Cross-zone traffic cost; replay load on brokers |
| 5. Multi-cluster | Regional clusters with asynchronous mirroring; cluster per domain | Cross-region ordering and offset translation |

Specific bottlenecks:

- **Disk capacity** is set by rate × retention × replication; compression and tiered storage are the main levers.
- **Consumer reads** dominate network; serve from the page cache, let consumers fetch from same-zone followers, and keep consumers caught up so reads do not hit disk.
- **Partition count** costs files, memory and leader-election time; prefer fewer, well-used partitions over thousands of idle ones.
- **Small messages** waste throughput per request; batch with `linger.ms` and compress.
- **Slow consumers** grow lag; scale out up to the partition count, then add partitions or parallelise inside the consumer.

## Failure handling

**A broker dies.** The controller moves leadership of its partitions to in-sync followers within seconds; producers and consumers refresh metadata and reconnect. Partitions are under-replicated until the broker returns or replicas are reassigned. With RF 3 and `min.insync.replicas=2`, writes continue.

**A whole availability zone fails.** With replicas spread over three zones, every partition still has two replicas; behaviour is as above, at larger scale. Consumers fetching from same-zone followers switch to other zones.

**The controller leader fails.** The Raft quorum elects a new controller; data flow continues on existing leaders meanwhile, but leader changes wait until the new controller is ready.

**A consumer crashes.** Heartbeats stop; after the session timeout its partitions are reassigned; the new owners start from the last committed offsets and reprocess anything uncommitted. Idempotent processing makes this harmless.

**A consumer is slow or stuck.** Lag grows; alert on lag per partition and on time lag (age of the oldest unconsumed message). If lag approaches the retention period, messages will be deleted before they are read; this is the silent data-loss case to alert on early.

**A producer cannot reach the cluster.** It retries with backoff, buffering in memory up to a limit, then blocks or fails the caller. Services that must not lose events while the queue is down write them to a local outbox first ([[d4-outbox-cdc]]).

**Network partition isolates a leader.** It can no longer reach the controller or followers; the controller elects a new leader with a higher epoch, and the old leader's writes cannot reach `min.insync.replicas`, so `acks=all` producers get errors rather than silently writing to a stale leader ([[d4-split-brain-fencing]]).

## Trade-offs

| Decision | Option A | Option B | Choose A when | Choose B when |
|---|---|---|---|---|
| Model | Log (Kafka, Pulsar, Kinesis) | Classic queue (RabbitMQ, SQS) | Many consumer groups, replay, ordered streams, high throughput | Per-message acks, task distribution, per-message retry and delay |
| Producer acks | `acks=1` | `acks=all` + `min.insync.replicas=2` | Losing a few messages on failover is acceptable; lowest latency | Acknowledged must mean durable |
| Partition count | Few | Many | Strict ordering across more keys; low overhead | High throughput and consumer parallelism |
| Delivery | At-least-once + idempotent consumers | Transactions within the queue | External side effects | Read-process-write pipelines inside the queue |
| Retention | Delete after time | Compaction | Event history, replay windows | Latest state per key, rebuildable tables |
| Storage | Local disks only | Tiered to object storage | Short retention | Long retention at lower cost |
| Rebalancing | Eager | Cooperative, sticky, static membership | Tiny groups | Large groups, rolling deploys, stateful consumers |

On the module's axes: `acks=all` costs a few milliseconds of latency for durability; more partitions cost overhead and weaker global order for throughput; at-least-once with idempotent consumers is cheaper and more general than transactions but pushes work to every consumer; and long retention costs storage but buys replay and recovery.

## A 45-minute interview walkthrough

**Minutes 0-5: requirements.** Ask: is this a task queue or an event log? Ordering needs (global, per key, none)? Delivery semantics? Throughput, message size, retention, number of consumer groups? State durability, ordering per key, at-least-once, availability under broker failure.

**Minutes 5-10: estimates.** "A million 1 KB messages a second is 1 GB/s, 3 at peak. Times three replicas and four consumer groups, the cluster moves about 9 GB/s in and 18 out at peak. Seven days at three copies is about 1.8 PB, so disk sets the size: around 90 brokers at 20 TB each, unless we compress or tier to object storage. At 10 MB/s per partition we need at least 300 partitions."

**Minutes 10-15: API and data model.** Produce with key and acks, fetch by partition and offset with long-poll, commit offsets per group. Partition = append-only segmented log with offset and time indexes; offsets in a compacted internal topic; metadata in a Raft quorum.

**Minutes 15-22: high-level design.** Brokers leading and following partitions, controller quorum, producers partitioning by key, consumer groups. Walk one message from produce to commit.

**Minutes 22-40: deep dives.** Partitions and replication (per-key order, hot keys, ISR, high watermark, acks and min.insync.replicas, leader epochs and truncation, unclean election). Offsets and acks (consumer groups, commit placement and semantics, idempotent producer, transactions, poison messages, liveness timeouts, classic queue visibility timeouts and DLQs). Retention and rebalancing (segments, deletion, compaction and tombstones, tiered storage, replay, eager versus cooperative, sticky, static membership).

**Minutes 40-45: failures and wrap-up.** Broker and zone failure, consumer crash and lag, isolated leader, producer outage. Mention cross-region mirroring and monitoring of lag.

Mid-level candidates should produce partitions, replication, consumer groups and offsets, with at-least-once delivery. Senior candidates are expected to explain the ISR and high watermark, the interaction of `acks=all` and `min.insync.replicas`, where offset commits create loss or duplicates and how idempotency fixes it, retention by segments and compaction, and why rebalancing protocols matter operationally.

## Common mistakes

- **Promising global ordering** on a multi-partition topic. Order is per partition; choose keys accordingly.
- **Believing `acks=all` alone guarantees durability**, without `min.insync.replicas` of at least 2.
- **Committing offsets before processing**, silently losing messages after crashes.
- **Assuming exactly once end to end** without idempotent consumers or transactional scope.
- **More consumers than partitions**, expecting more throughput.
- **Ignoring hot keys**, which no partition count can fix.
- **Letting lag approach retention**, so data is deleted before it is read.
- **Blocking a partition on a poison message** forever instead of using retry and dead-letter topics.
- **Treating rebalances as free**, then suffering pauses during every deployment.

## Interview perspective

**"How do you guarantee ordering?"** Per partition only; key-based partitioning for per-entity order; one partition for global order at one partition's throughput; idempotent producer to keep order across retries.

**"How do you avoid losing messages?"** Replication factor 3 across zones, `acks=all`, `min.insync.replicas=2`, unclean election disabled, commit offsets after processing, alert on lag versus retention.

**"How do you get exactly once?"** Define the scope: idempotent producer and transactions inside the queue; idempotent consumers or outbox for external effects.

**"What happens when a consumer dies?"** Heartbeats and session timeout, rebalance, new owner resumes from the committed offset, reprocessing handled by idempotency; cooperative sticky rebalancing limits disruption.

**"Kafka or SQS/RabbitMQ?"** Log for streams, many readers, replay and high throughput; classic queue for task distribution with per-message acknowledgements, visibility timeouts and delays. Kafka 4.0 also introduced "queues for Kafka" (share groups, KIP-932) as an early-access feature, bringing per-message acknowledgement to Kafka; treat it as evolving.

**Follow-ups interviewers push on:** delayed and scheduled messages (separate delay topics or a scheduler, [[d10-job-scheduler]]); priority (separate topics per priority, [[d7-priority-fairness]]); very large messages (store the payload in object storage and send a reference); multi-tenancy (quotas per client); schema evolution (schema registry, [[d6-schema-contracts]]); cross-region replication and failover; backpressure from slow consumers ([[d7-backpressure]]).

> [!INTERVIEW] What a strong answer sounds like
> "Ordering is per partition, so I'll key by order ID and accept no global order. Durability means replication factor 3 across zones, acks=all with min.insync.replicas=2, and no unclean election, so an acknowledged write survives any single failure. Consumers commit after processing, which gives at-least-once, and every consumer is idempotent on the message ID stored in the same transaction as its effect. Sizing is driven by disk: rate times retention times three copies, so I'd compress and tier older segments to object storage."

## Practice

### Easy: partition count

A topic receives a peak of 240 MB/s. Each partition comfortably handles 10 MB/s of writes, and each consumer instance can process 4 MB/s. How many partitions do you need?

> [!HINT] Approach and solution
> For writes: 240 ÷ 10 = 24 partitions. For consumption: 240 ÷ 4 = 60 consumer instances, and since each partition is read by at most one consumer in the group, at least 60 partitions. The consumer side dominates: use at least 60, and with headroom for growth and for keys not hashing perfectly evenly, something like 72 or 96. Choosing it up front matters because adding partitions later changes which partition each key maps to.

### Medium: the double-charged customer

A payments consumer reads `payment-requested` events and calls a card processor, then commits offsets every 5 seconds automatically. After a deployment, some customers were charged twice. Explain why and fix it.

> [!HINT] Approach and solution
> Automatic periodic commits mean that at shutdown or crash, up to 5 seconds of processed events had not been committed. The new instances (after the rebalance) resumed from the last commit and charged those events again: at-least-once delivery without an idempotent effect. Fix: pass an idempotency key derived from the event (payment ID) to the card processor, which then returns the original result for repeats; record each processed payment ID in the payments database in the same transaction as the charge record and skip known IDs; commit offsets after processing (and in the partition revocation callback, so a clean rebalance does not cause redelivery). Use cooperative rebalancing and static membership to reduce how often this happens, but rely on idempotency for correctness.

### Hard: a queue with 30-day replay at low cost

Design storage for a topic of 500 MB/s average that must support replay of any point in the last 30 days, with recent data (last 6 hours) served at low latency. Estimate storage and describe the design.

> [!HINT] Approach and solution
> 500 MB/s × 86,400 s × 30 days ≈ 1.3 PB of raw data per copy; with replication factor 3 on broker disks that is about 3.9 PB, expensive. Use tiered storage: keep only recent segments locally, e.g. 6 hours × 500 MB/s ≈ 10.8 TB per copy, about 32 TB with three replicas, on fast broker disks. Closed segments are uploaded to object storage, which handles durability itself (no RF 3 needed at the queue level), so 1.3 PB, reduced further by compression (say 4× to about 330 TB). Consumers reading recent data are served from broker page cache and disks; replay consumers reading older offsets are served by brokers fetching segments from object storage, which is slower (higher latency per fetch) and should be throttled so it does not affect live consumers. Indexes (offset and time) are uploaded with segments so seeks to a timestamp stay cheap. Retention in object storage is enforced by deleting whole segments older than 30 days.

## Quick revision {#quick-revision}

- Log-based queue: topics split into partitions; each partition an append-only, segmented log with offsets; consumer groups track offsets per partition; messages retained, not deleted on read.
- Estimates (1M msg/s × 1 KB, 3× peak, RF 3, 7 days, 4 groups): 1 GB/s avg, 3 peak; 6 GB/s replication + 12 GB/s consumer reads at peak; 9 GB/s in, 18 out; ~1.8 PB stored; disk-bound ~90 brokers; ≥300 partitions at 10 MB/s.
- Ordering only within a partition; key hash picks the partition; changing partition count remaps keys; hot keys cannot be fixed by more partitions.
- Replication: leader + followers; ISR; high watermark = committed; consumers read below it; acks 0/1/all; `acks=all` + `min.insync.replicas=2` survives one failure; leader epochs and truncation; unclean election off by default. Kafka 3.0+ producer defaults: acks=all, idempotence on. KRaft only from Kafka 4.0.
- Consumer groups: one consumer per partition per group; groups independent; idle consumers beyond partition count.
- Commit before = at-most-once; after = at-least-once; after + idempotent effect stored atomically = effectively once. Idempotent producer (producer ID + sequence); transactions + read_committed for in-queue pipelines.
- Classic queues: per-message ack, visibility timeout (SQS default 30 s), redelivery, max receives → DLQ; no replay.
- Poison messages: retry topics, dead-letter topic, commit and move on.
- Liveness: heartbeats + session timeout (45 s default), `max.poll.interval.ms` (5 min).
- Retention by whole segments (time or size, default 7 days); compaction keeps latest per key, tombstones delete; tiered storage to object storage.
- Replay: reset offsets to earliest, timestamp or offset; needs idempotent consumers; throttle.
- Rebalancing: eager = stop the world; sticky minimises moves; cooperative revokes only moving partitions; Kafka 4.0 broker-side protocol (KIP-848); static membership avoids rebalances on quick restarts.

## Key takeaways {#key-takeaways}

- A distributed log stores ordered partitions durably and lets any number of consumer groups read them at their own pace and replay them; a classic queue hands out and deletes individual messages. Pick the model that matches the workload.
- Ordering exists only within a partition, so choose keys to match the order the business needs, and watch for hot keys.
- Durability is a combination of settings: replication across zones, `acks=all`, `min.insync.replicas` of at least 2, and no unclean election.
- Delivery semantics are decided by where the consumer commits; at-least-once plus idempotent processing, with the dedupe record stored alongside the effect, is the practical standard.
- Retention works on whole segments, compaction turns a topic into a table of latest values, and tiered storage makes long replay windows affordable.
- Rebalances are operational events with real cost; sticky, cooperative protocols and static membership keep them rare and cheap.
