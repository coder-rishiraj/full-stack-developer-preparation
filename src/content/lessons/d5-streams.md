---
summary: An event stream is an ordered, durable log of things that happened, which many consumers read independently, at their own pace, and can re-read from any point. This lesson teaches how an append-only log differs from a queue, how partitions, consumer groups and offsets give ordered, scalable and replayable consumption, how stream processing handles time, windows and late data compared with batch jobs, and how event sourcing, change data capture and materialized views use streams to keep many systems in step, ending with the Lambda and Kappa architectures.
difficulty: intermediate
minutes: 115
objectives:
  - Explain how an append-only, partitioned log differs from a queue in retention, fan-out, ordering and replay, and choose between them for a workload
  - Trace how consumer groups and committed offsets give at-least-once processing, and choose a commit strategy that avoids both lost and duplicated effects
  - Compare batch and stream processing, and explain event time, processing time, windows and watermarks with a worked example of late data
  - Distinguish event sourcing from event streaming and design an event-sourced entity with snapshots and projections
  - Design a change-data-capture pipeline that keeps a materialized view (a cache, search index or warehouse) consistent with a database, and compare the Lambda and Kappa architectures for reprocessing
---

## Introduction

A message queue, as taught in [[d5-queues]], is a to-do list: a message represents a task, one worker does it, and then it is deleted. That is exactly right for "send this email". It is the wrong shape for a different and very common need: *several* systems want to know *everything* that happened, in order, each at its own pace, and some of them want to look at history again later.

Think of every order placed in a shop. Billing needs each order once, right away. The warehouse needs each order once, within minutes. The analytics team loads them into a warehouse every hour. The fraud team's model scores them in real time. The search team keeps a product-popularity index. Next month, a new recommendations team will want the last six months of orders to train a model, and when the analytics team finds a bug in its revenue calculation, it will want to recompute last week from scratch. A queue that deletes each order once one consumer has acknowledged it cannot serve any of that.

An **event stream** can. It is an **append-only log**: producers add events to the end, nothing is modified or deleted on read, and each consumer keeps its own bookmark of how far it has read. Apache Kafka, Amazon Kinesis, Azure Event Hubs, Apache Pulsar and Redpanda are built around this idea. Around it has grown a family of patterns that this lesson covers: stream processing (computing results continuously rather than in nightly batches), event sourcing (storing state *as* its history of events), change data capture (turning a database's own log into a stream), materialized views (derived copies kept up to date from a stream), and architectures for reprocessing history. Each is shown with a simulation you can run.

## Before you start

- **Message queues** — producers, brokers, consumers, acknowledgements and at-least-once delivery. See [[d5-queues]]; this lesson builds on that vocabulary.
- **Partitioning by key** — streams split data across partitions exactly as databases shard. See [[d4-partitioning]] and [[d4-hot-partitions]].
- **Replication and leaders** — each partition is replicated with a leader. See [[d4-replication]].
- **Idempotency** — consumers see duplicates after crashes. See [[d4-idempotency]] and [[d4-exactly-once-scope]].
- Kafka's own APIs and settings are taught hands-on in Track C, starting at [[c11-kafka-foundations]]; this lesson stays at the design level and links there for details.

## The intuition: a ship's logbook and its readers

A ship keeps a logbook. Every event is written on the next free line, with a line number: "08:00 left port", "09:12 changed course to 270", "11:40 engine 2 temperature high". Nothing is ever erased or rewritten; a mistake is corrected by writing a new line ("11:55 correction: it was engine 1").

Many people read that logbook, each for their own purpose. The engineer reads only engine entries and keeps a slip of paper marking the last line she read. The navigator keeps his own slip at a different line. An insurance investigator, months later, starts at line 1 and reads everything. None of them removes anything, and none of them affects the others. If the engineer realises she misread a week of entries, she moves her slip back and reads them again.

That is an event stream. The logbook is the **log**, the line numbers are **offsets**, the slips of paper are **committed consumer offsets**, and each reader is a **consumer group**. A big shipping company would keep several logbooks, one per ship, so that writing is not a bottleneck: those are **partitions**, and entries are ordered within one logbook but not across them.

The analogy stops working in two places. A real logbook is kept forever, while streams usually keep events for a **retention** period (days, or "the latest entry per key") and then discard them. And a reader of a paper logbook cannot crash half-way through acting on a line and forget that it did so; a software consumer can, which is why offsets must be committed carefully.

## Append-only log vs queue {#d5-log-vs-queue}

An **append-only log** is a sequence of records to which new records are only ever added at the end. Each record gets a position number, its **offset**, which never changes. Records are not deleted when they are read; reading is looking at a position. A **queue**, in contrast, is a buffer from which a delivered and acknowledged message is removed. That single difference, *does reading remove the message?*, leads to almost every other difference between the two.

### What follows from "reading does not remove"

**Any number of consumers can read everything.** Because records stay, a second, third or tenth consumer reads the same records with its own position. Fan-out costs nothing extra on the broker; there are no per-subscriber copies as with queue-based pub/sub.

**Consumers keep their own position.** The broker does not track the state of each message ("in flight", "acknowledged"); each consumer group stores one number per partition, the offset of the next record to read. That is far cheaper than per-message bookkeeping, and it is one reason logs reach very high throughput: a consumer reads records sequentially from disk or page cache, in large batches.

**History can be replayed.** A consumer can move its offset backwards and reprocess records: to recover from a bug, to build a new service from historical data, or to rebuild a cache. With a queue, acknowledged messages are gone.

**Order is natural, within a partition.** Records are read in the order they were appended. Because a partition is consumed sequentially by one consumer in a group, per-partition order holds by construction. The price is the parallelism rule from [[d5-ordering-partitions]]: within one group, at most one consumer per partition.

**Storage must be managed explicitly.** Since reading does not free space, a log needs a **retention policy**: delete records older than a time limit (Kafka's default is 7 days), beyond a size limit, or keep only the latest record per key, called **log compaction** ([[c11-compaction]]). A compacted topic keeps "the current value for every key" forever, which makes it a durable, replayable table of the latest state.

**There is no per-message acknowledgement or redelivery.** A consumer cannot skip a failed record and come back to it later; its offset is a single number. If record 500 fails, the consumer either retries it until it works (blocking the partition), or publishes it to a separate retry topic and moves on ([[c11-retry-topics]]). Queues handle individual failures more gracefully.

### Hands-on: the same ten events through a queue and a log

Ten "order paid" events are delivered first through a queue to two services, then through a log to two consumer groups. The analytics consumer has a bug (it reports cents as euros), which is fixed and replayed. Finally, retention trims the oldest records and a new consumer group arrives.

```js title="log-vs-queue.js"
// The same ten "order paid" events, delivered by a queue and by an append-only log.
const events = [120, 45, 300, 80, 15, 60, 220, 95, 40, 130]
  .map((cents, i) => ({ id: `e${i}`, amountCents: cents * 100 }));

// --- Queue: each message goes to one consumer and is deleted on ack. ---
const queue = [...events];
const seen = { billing: [], analytics: [] };
let turn = 0;
while (queue.length) {                       // two services compete for messages
  const who = turn++ % 2 === 0 ? 'billing' : 'analytics';
  seen[who].push(queue.shift().id);          // shift = receive + ack + delete
}
console.log('QUEUE   billing saw', seen.billing.length, '| analytics saw',
  seen.analytics.length, '| left to replay:', queue.length);

// --- Log: records stay; each consumer group keeps its own offset. ---
class Log {
  constructor() { this.records = []; this.start = 0; }        // start = oldest kept offset
  append(r) { this.records.push(r); return this.start + this.records.length - 1; }
  read(offset, max) {
    if (offset < this.start) throw new Error(`offset ${offset} expired (oldest is ${this.start})`);
    return this.records.slice(offset - this.start, offset - this.start + max);
  }
  get end() { return this.start + this.records.length; }
  trimBefore(offset) { this.records = this.records.slice(offset - this.start); this.start = offset; }
}
const log = new Log();
events.forEach(e => log.append(e));
const offsets = { billing: 0, analytics: 0 };
function consume(group, handle, batch = 4) {
  while (offsets[group] < log.end) {
    const recs = log.read(offsets[group], batch);
    recs.forEach(handle);
    offsets[group] += recs.length;           // commit the next offset to read
  }
}
let billed = 0; consume('billing', r => { billed += r.amountCents; });
let revenue = 0; consume('analytics', r => { revenue += r.amountCents; }); // bug: cents
console.log(`LOG     billing total ${billed} cents | analytics revenue "${revenue}" (bug: cents shown as euros)`);

offsets.analytics = 0; revenue = 0;          // fix the bug, rewind, reprocess history
consume('analytics', r => { revenue += r.amountCents / 100; });
console.log(`REPLAY  analytics revenue ${revenue} euros | billing untouched at offset ${offsets.billing}`);

log.trimBefore(6);                           // retention deletes offsets 0..5
offsets.audit = 0;
try { consume('audit', () => {}); } catch (e) { console.log('RETAIN  new group "audit":', e.message); }
offsets.audit = log.start; let n = 0; consume('audit', () => n++);
console.log(`RETAIN  "audit" from earliest kept offset reads ${n} of 10 events`);
```

```output
QUEUE   billing saw 5 | analytics saw 5 | left to replay: 0
LOG     billing total 110500 cents | analytics revenue "110500" (bug: cents shown as euros)
REPLAY  analytics revenue 1105 euros | billing untouched at offset 10
RETAIN  new group "audit": offset 0 expired (oldest is 6)
RETAIN  "audit" from earliest kept offset reads 4 of 10 events
```

The queue split the ten events between billing and analytics, five each, because a queue gives each message to one consumer. That is correct for tasks and wrong here: both services needed all ten. (Fan-out through per-service queues would fix that, but the copies would still vanish after acknowledgement.) The log gave both groups all ten events, and when analytics fixed its bug it rewound its offset to 0 and recomputed, without billing noticing anything. The last two lines show the limit: once retention has removed offsets 0 to 5, a new group asking for offset 0 gets an error (Kafka reports an out-of-range offset and applies the consumer's `auto.offset.reset` policy, earliest or latest), and starting from the earliest kept offset it sees only four of the ten events. **Replay only reaches as far back as retention.**

### Comparison

| Property | Queue (SQS, RabbitMQ classic queue) | Log (Kafka, Kinesis, Pulsar) |
|---|---|---|
| Effect of reading | Acknowledged messages are deleted | Nothing; records stay until retention removes them |
| Fan-out | Copy per subscription (SNS to SQS, exchanges) | Any number of groups read the same records |
| Consumer state | Broker tracks each message (visible, in flight, acked) | Consumer group stores one offset per partition |
| Ordering | None (standard) or per group (FIFO) | Per partition |
| Scaling consumers | Add consumers freely | Up to one active consumer per partition per group |
| Failed message | Redelivered alone after a timeout; DLQ after N tries | Blocks the partition unless moved to a retry topic |
| Replay | Not possible after ack | Rewind the offset, within retention |
| Typical throughput | Thousands to tens of thousands per second per queue | Hundreds of thousands to millions of records per second per cluster |
| Best for | Independent tasks, per-message retries, variable processing times | Event distribution to many consumers, ordered per-key processing, replay, stream processing |

**Choose a queue when** messages are tasks, each handled once, with per-message retries and processing times that vary a lot (a slow message in a log would hold up its whole partition). **Choose a log when** the same events feed several consumers, when order per entity matters at high volume, when you need to replay, or when you will run stream processing over the data. Many systems use both: a log as the backbone that carries every business event, and queues feeding task workers that hang off it.

```quiz
Q: A team stores user-profile updates in a Kafka topic with cleanup.policy=compact, keyed by user ID. A new service starts a consumer group from the earliest offset. What will it read?
- [ ] Only events from the last 7 days, the default retention
- [x] At least the latest update for every user that has not been deleted (plus possibly some older updates not yet compacted)
- [ ] Every update ever made to every profile, in order
- [ ] Nothing, because compacted topics cannot be read from the beginning
> Compaction keeps the most recent record for each key and eventually removes older ones, so reading from the start rebuilds the current state of every profile. Compaction runs in the background on closed segments, so some superseded records may still be present; consumers must tolerate seeing a few older values first. A delete is a record with a null value (a tombstone), which is itself removed after a configurable delay. Time-based retention is a different cleanup policy.
```

## Event streaming and consumer offsets {#d5-event-streaming}

**Event streaming** is the practice of publishing every significant change in a system as an event to a durable log, and having any number of services consume those events continuously, each tracking its progress with a **consumer offset**. The offset is the consumer's bookmark: the position of the next record it will read in each partition. Where and when a consumer saves (**commits**) its offset decides what happens after a crash: whether records are lost, processed twice, or processed exactly once in effect.

### The moving parts

A **topic** is a named stream, such as `orders` or `page-views`. It is split into **partitions**, each an independent append-only log stored on a broker and replicated to others for durability (Kafka calls the copies that are up to date the in-sync replicas; see [[c11-isr]]). A producer chooses the partition by hashing the record's **key**, so all events for one order or one user land in the same partition and stay in order. Records without a key are spread across partitions for throughput, with no ordering between them.

A **consumer group** is a named set of consumer instances that share the work of reading a topic. The group coordinator assigns each partition to exactly one member; when members join, leave or crash, partitions are reassigned in a **rebalance** ([[c11-rebalancing]]). Two groups reading the same topic are completely independent: each receives every record and has its own offsets.

```mermaid title="One topic, three partitions, two independent consumer groups"
flowchart LR
  P[Producers] -->|"key = orderId"| T0[Partition 0]
  P --> T1[Partition 1]
  P --> T2[Partition 2]
  subgraph G1["Group: fulfilment (offsets 812, 790, 805)"]
    F1[Instance A]
    F2[Instance B]
  end
  subgraph G2["Group: analytics (offsets 400, 371, 388)"]
    A1[Instance X]
  end
  T0 --> F1
  T1 --> F1
  T2 --> F2
  T0 --> A1
  T1 --> A1
  T2 --> A1
```

The fulfilment group splits the three partitions between two instances and is near the end of the log; analytics runs one instance that reads all three and is hundreds of records behind. Neither affects the other, and adding a third fulfilment instance would let each take one partition, but a fourth would sit idle.

### Lag: the number to watch

**Consumer lag** is the difference between the newest offset in a partition (the log end) and the group's committed offset. It counts records written but not yet processed. Lag that stays small and flat means the consumer keeps up; lag that grows steadily means it does not, and the gap will eventually exceed retention, at which point unprocessed records are deleted. Lag in records is easy to measure; lag in *time* (how old is the oldest unprocessed record?) is what users feel, so good monitoring reports both ([[c11-consumer-lag]]).

### Committing offsets: before, after, or with the data

A consumer loop is: poll a batch of records, process them, commit the offset of the next record to read. A crash can happen anywhere in that loop, and when the consumer (or its replacement after a rebalance) starts again, it resumes from the **last committed offset**. The simulation below shows four strategies on a ten-record partition, with a crash just before record 8.

```js title="offset-commit-strategies.js"
// When to commit the consumer offset. A partition holds records 0..9; the consumer
// polls 5 at a time. Its first process dies just before handling record 8; a new
// process then resumes from the saved position. Each strategy starts from scratch.
const records = Array.from({ length: 10 }, (_, i) => ({ offset: i, id: `pay-${i}` }));

function run(strategy) {
  const sink = { rows: [], ids: new Set(), offset: 0 };     // the database we write to
  let committed = 0;                                       // offset saved in the broker
  const apply = r => {
    if (strategy === 'idempotent sink' && sink.ids.has(r.id)) return;   // dedupe by id
    sink.rows.push(r.id); sink.ids.add(r.id);
    if (strategy === 'offset in sink txn') sink.offset = r.offset + 1;  // same transaction
  };
  const resumeAt = () => (strategy === 'offset in sink txn' ? sink.offset : committed);

  for (const crashAt of [8, Infinity]) {                   // two process lifetimes
    let next = resumeAt();
    life: while (next < records.length) {
      const batch = records.slice(next, next + 5);         // poll()
      if (strategy === 'commit before') committed = next + batch.length;
      for (const r of batch) {
        if (r.offset === crashAt) break life;              // process dies here
        apply(r);
      }
      next += batch.length;
      if (strategy !== 'commit before') committed = next;  // commit after the batch
    }
  }
  const counts = {};
  sink.rows.forEach(id => { counts[id] = (counts[id] ?? 0) + 1; });
  const missing = records.filter(r => !counts[r.id]).map(r => r.offset);
  const dupes = Object.keys(counts).filter(id => counts[id] > 1).map(id => id.slice(4));
  console.log(`${strategy.padEnd(19)} rows ${String(sink.rows.length).padStart(2)} | ` +
    `missing [${missing}] | duplicated [${dupes}]`);
}
['commit before', 'commit after', 'idempotent sink', 'offset in sink txn'].forEach(run);
```

```output
commit before       rows  8 | missing [8,9] | duplicated []
commit after        rows 13 | missing [] | duplicated [5,6,7]
idempotent sink     rows 10 | missing [] | duplicated []
offset in sink txn  rows 10 | missing [] | duplicated []
```

- **Commit before processing** gives **at-most-once**: the offset 10 was saved when the second batch was polled, so after the crash the consumer resumes at 10 and records 8 and 9 are never processed. Acceptable for metrics you can afford to lose; dangerous for payments.
- **Commit after processing** gives **at-least-once**: the offset was still 5 when the process died, so records 5, 6 and 7 are processed again. This is the normal default.
- **An idempotent sink** turns at-least-once into an exactly-once *effect*: the database skips IDs it has already stored, so the redelivered records change nothing ([[c11-effectively-once]]).
- **Storing the offset in the same transaction as the result** gives the same outcome by a different route: on restart, the consumer reads its position from its own database rather than from the broker, so the data and the position can never disagree. This is how many stream-processing frameworks and database sinks achieve exactly-once results.

Kafka's consumer commits automatically every 5 seconds by default (`enable.auto.commit`), committing offsets of records already returned by `poll()`. If the consumer processes records asynchronously, handing them to another thread, an automatic commit can run before processing finishes, which quietly turns at-least-once into at-most-once. Commit manually after processing when the effect matters ([[c11-auto-vs-manual-commit]]).

### Exactly-once in streams, and its scope

Kafka offers **transactions**: a producer can write records to several partitions *and* commit a consumer's offsets atomically, and consumers configured with `isolation.level=read_committed` see only committed transactions ([[c11-eos-transactions]]). This gives exactly-once processing for **read from Kafka, transform, write to Kafka** pipelines, which is what Kafka Streams and Flink use internally. It does not extend to side effects outside Kafka. A consumer that sends an email or calls a payment API must still be idempotent or record its progress transactionally in the external system. When someone says a stream is "exactly-once", ask: *between which two points?*

### Partitions: choosing the count and the key

The partition count sets the ceiling on consumer parallelism within a group, and the key sets ordering and balance:

- **Count**: estimate the peak throughput the topic must carry and the throughput one consumer instance can process. If consumers handle 5,000 records per second each and the peak is 120,000 per second, you need at least 24 partitions; choose more (say 48) for growth, because adding partitions later moves keys to different partitions and breaks per-key order during the transition ([[c11-partition-count]]). Do not go to extremes: each partition costs broker memory, file handles and recovery time.
- **Key**: choose the entity whose events must stay in order: order ID, account ID, device ID. A key with a few very hot values (one celebrity user, one huge tenant) creates a **hot partition** that one consumer cannot keep up with. Remedies are to choose a finer key, or to split hot keys across several partitions by adding a suffix and accept that their events are no longer totally ordered ([[c11-hot-partitions]]).

### Worked estimate: can the consumers catch up?

Assumptions: a topic receives 50,000 events per second at peak, 1 KB each; a consumer group has 24 instances, each processing 2,500 events per second; the group was down for 45 minutes during a deployment incident at peak; retention is 3 days.

- Group capacity: 24 × 2,500 = 60,000 per second. Spare capacity at peak: 60,000 − 50,000 = 10,000 per second.
- Backlog after 45 minutes: 50,000 × 2,700 s = 135 million events, about 135 GB.
- Time to catch up at peak load: 135,000,000 ÷ 10,000 = 13,500 s, about 3.75 hours. At off-peak (say 20,000 per second incoming) it would be 135,000,000 ÷ 40,000 ≈ 56 minutes.
- Retention check: 3 days is far longer than 3.75 hours, so nothing is lost.
- Can we go faster? Only up to one instance per partition. If the topic has 24 partitions, adding instances does nothing; if it has 48, doubling the group to 48 instances doubles capacity to 120,000 per second and cuts recovery to about 32 minutes (70,000 spare per second), provided the downstream database can take the extra writes.

The habit to keep from this: **recovery speed is limited by spare capacity, the partition count and the downstream sink**, all three of which should be checked before promising a recovery time.

```quiz
Q: A consumer reads payment records, hands each to a thread pool that calls a ledger service, and relies on Kafka's default automatic offset commit. After a crash, a few payments are missing from the ledger. Why?
- [ ] Kafka deleted the records when they were read
- [ ] Automatic commit causes duplicates, not losses, so the cause must be the ledger service
- [x] Auto-commit saved offsets for records that poll() had returned but the thread pool had not yet processed; after the crash the consumer resumed past them
- [ ] The consumer group rebalanced and another group consumed the records
> Automatic commit records progress based on what `poll()` has returned, not on what your code has finished. With processing on other threads, the commit can run ahead of the work, so a crash skips records: at-most-once by accident. The fix is to commit manually, after the ledger confirms, and to make the ledger write idempotent so the resulting duplicates are harmless. Kafka never deletes records on read, and another group has its own offsets and cannot "take" records from this group.
```

## Batch vs stream processing {#d5-batch-vs-stream}

**Batch processing** runs a job over a **bounded** dataset, all the data for yesterday or for the last hour, that is complete before the job starts, and produces a result when the job finishes. **Stream processing** runs continuously over an **unbounded** dataset, events that keep arriving with no end, and updates its results as each event (or small group of events) arrives. The difference is not the technology so much as the question each can answer: batch answers "what happened in this period?" accurately but late; streaming answers "what is happening now?" quickly but has to decide when it has seen *enough* data to give an answer.

### Two ways to compute the same number

Suppose you want page views per product per hour. A **batch** job runs at 01:10, reads every event from 00:00 to 01:00 from object storage or a data warehouse, groups by product, counts, and writes the results. It sees the whole hour at once, it can be re-run if it fails, and it is simple to reason about. But the number for 00:00 to 01:00 is not available until about 01:10, and a dashboard showing "views in the last five minutes" is impossible.

A **stream** job keeps a running count per product per hour in memory (backed by durable state), increments it as each event arrives, and can publish the current value at any moment. Results are seconds old instead of an hour old. The cost is complexity: the job runs forever, must survive restarts without losing or double-counting its state, and must cope with events that arrive late or out of order.

| Dimension | Batch | Stream |
|---|---|---|
| Input | Bounded: a complete file, table or time range | Unbounded: events keep arriving |
| Latency of results | Minutes to hours (job schedule plus run time) | Milliseconds to seconds |
| Completeness | The whole period is present when the job starts | The job must guess when a period is complete (watermarks) |
| Failure recovery | Re-run the job on the same input | Restore state from a checkpoint and replay the log from the matching offsets |
| Throughput per dollar | Very high: large sequential scans, cheap spot capacity | Lower: always-on resources sized for peaks |
| Correcting a bug | Fix the code, re-run over the stored input | Fix the code, replay from the log (if retention allows) or backfill |
| Typical tools | Spark, SQL in a warehouse, MapReduce-style jobs, dbt | Flink, Kafka Streams, Spark Structured Streaming, Beam/Dataflow |
| Choose when | Reports, billing runs, model training, large joins over history | Fraud detection, alerting, live dashboards, keeping caches and indexes fresh |

The line is blurrier than the table suggests. Spark Structured Streaming runs streams as a sequence of small batches (**micro-batching**), with latencies around a second; Flink processes event by event but can also run batch jobs over bounded input. Many teams run both styles over the same data: streams for freshness, nightly batches for authoritative numbers.

### Event time and processing time

Every event has two timestamps that matter. **Event time** is when the thing happened: the user tapped "buy" at 10:00:05 on their phone. **Processing time** is when the stream processor saw the event. Usually they are close, but not always: a phone in a tunnel uploads its events ten minutes late; a consumer restarted after an outage processes an hour of backlog in five minutes; a network partition delays one data centre's events.

If you group events by processing time, those delays move events into the wrong bucket: a backlog processed after an outage looks like a sudden traffic spike. If you group by event time, the counts are right, but you face a new question: **when is the bucket for 10:00 to 10:01 finished?** An event with event time 10:00:30 might still be on its way.

### Windows

A **window** is how a stream job groups an unbounded stream into finite pieces to aggregate:

- **Tumbling windows** are fixed-size and non-overlapping: 10:00-10:01, 10:01-10:02. Each event belongs to exactly one. Use them for "count per minute".
- **Hopping (sliding-interval) windows** are fixed-size and overlap: five-minute windows starting every minute. Each event belongs to several. Use them for "rolling five-minute average, updated each minute".
- **Sliding windows** are defined relative to each event: "all events within 5 minutes of this one". Used for "more than 3 failed logins within any 5-minute span".
- **Session windows** have no fixed size: a window per user that closes after a gap of inactivity, say 30 minutes. Used for "session length" and "pages per visit".

### Watermarks: deciding a window is complete

A **watermark** is the stream processor's running estimate of event-time progress: a statement that it expects no more events with an event time earlier than W. When the watermark passes the end of a window, the window is **emitted** (its result is published). A common heuristic is "largest event time seen so far minus an allowed delay". A small delay emits results quickly but treats more events as **late**; a large delay waits longer and catches more stragglers. Events that arrive after their window was emitted are dropped, sent to a side output for correction, or used to emit an updated result, depending on the framework settings.

### Hands-on: one stream, three answers

Six hundred clicks happen over two minutes. Ninety percent reach the processor within 2 seconds; ten percent are delayed 5 to 40 seconds. The program counts clicks per 10-second window three ways: by arrival (processing) time, by event time with a watermark 5 seconds behind the newest event, and by event time with a 30-second watermark, and shows when each event-time window was emitted.

```js title="windows-and-watermarks.js"
// Counting clicks per 10-second window. Each click has an event time (when it happened
// on the phone) and an arrival time (when the stream processor saw it). Most arrive
// within 2 s; 10% are delayed 5-40 s (a phone in a tunnel). Compare three answers.
function mulberry32(a) {
  return () => { a |= 0; a = (a + 0x6d2b79f5) | 0; let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; };
}
const rand = mulberry32(2026);
const clicks = [];
for (let i = 0; i < 600; i++) {                  // two minutes of clicks
  const eventTime = rand() * 120;
  const delay = rand() < 0.9 ? rand() * 2 : 5 + rand() * 35;
  clicks.push({ eventTime, arrival: eventTime + delay });
}
clicks.sort((a, b) => a.arrival - b.arrival);        // the order the processor sees them
const win = t => Math.floor(t / 10) * 10;

function eventTimeWithWatermark(maxDelay) {
  // Watermark = largest event time seen so far minus the allowed delay. A window
  // [s, s+10) is emitted once the watermark passes s+10; later clicks for it are late.
  const counts = {}, firedAt = {}; let maxSeen = 0, late = 0;
  for (const c of clicks) {
    const w = win(c.eventTime);
    if (firedAt[w] !== undefined) late++;
    else counts[w] = (counts[w] ?? 0) + 1;
    maxSeen = Math.max(maxSeen, c.eventTime);
    for (let s = 0; s < 120; s += 10)
      if (firedAt[s] === undefined && maxSeen - maxDelay >= s + 10) firedAt[s] = c.arrival;
  }
  return { counts, firedAt, late };   // a window the watermark never passes stays open
}
const truth = {}, byArrival = {};
clicks.forEach(c => { truth[win(c.eventTime)] = (truth[win(c.eventTime)] ?? 0) + 1; });
clicks.forEach(c => { byArrival[win(c.arrival)] = (byArrival[win(c.arrival)] ?? 0) + 1; });
const wm5 = eventTimeWithWatermark(5), wm30 = eventTimeWithWatermark(30);

console.log('window   truth  by-arrival  wm 5s (emitted at)  wm 30s (emitted at)');
for (let s = 0; s < 60; s += 10) {
  const at = r => (r.firedAt[s] === undefined ? 'end' : 't=' + r.firedAt[s].toFixed(0));
  const cell = r => `${String(r.counts[s] ?? 0).padStart(3)} (${at(r).padStart(4)})`;
  console.log(`${String(s).padStart(2)}-${String(s + 10).padEnd(3)}  ${String(truth[s]).padStart(5)}` +
    `  ${String(byArrival[s] ?? 0).padStart(10)}  ${cell(wm5).padStart(18)}  ${cell(wm30).padStart(19)}`);
}
console.log(`late clicks dropped (all windows): wm 5s = ${wm5.late}, wm 30s = ${wm30.late}`);
```

```output
window   truth  by-arrival  wm 5s (emitted at)  wm 30s (emitted at)
 0-10      45          38           42 (t=15)            45 (t=41)
10-20      55          48           51 (t=27)            54 (t=50)
20-30      56          52           48 (t=36)            56 (t=62)
30-40      54          44           43 (t=46)            50 (t=71)
40-50      61          60           56 (t=56)            61 (t=81)
50-60      45          56           42 (t=66)            44 (t=91)
late clicks dropped (all windows): wm 5s = 59, wm 30s = 6
```

Read the columns against the truth.

- **By arrival time** the counts are wrong in both directions: the 0-10 window lost clicks that arrived after 10 s, and the 50-60 window gained 11 extra because delayed clicks from earlier windows arrived during it. Processing-time windows are only acceptable when you really mean "what did the system receive in this period", for example for monitoring the pipeline itself.
- **Event time with a 5-second watermark** emits each window about 5 to 7 seconds after it ends, but its counts are low: 59 clicks arrived after their window had been emitted and were dropped. Fresh but incomplete.
- **Event time with a 30-second watermark** is almost exactly right (only 6 clicks dropped, and window 30-40 is the only one noticeably short), but each window is emitted about 30 seconds after it ends. Complete but slower.

There is no setting that is both instant and complete; the trade-off is a product decision. Real systems often emit an early result at a short watermark and **update** it as late events arrive (Flink's allowed lateness and Beam's triggers do this), and run a nightly batch over the full data to produce the authoritative numbers, which leads to the architectures in [[d5-lambda-kappa]].

### State and fault tolerance in a stream job

A windowed count is **state**: the processor must remember partial counts across events. If the processor crashes, that state must not be lost or double-counted. Stream processors solve this by **checkpointing**: periodically saving a consistent snapshot of all operator state together with the input offsets it corresponds to, to durable storage. After a crash the job restores the last checkpoint and rewinds the input to the saved offsets, so every event after the checkpoint is processed again exactly once *with respect to the state*. Flink uses distributed snapshots; Kafka Streams keeps state in local stores backed by compacted changelog topics ([[c11-kafka-streams]]). Outputs to external systems need idempotent or transactional sinks to keep the end-to-end result exactly-once, the same scope rule as before.

### Joins on streams

Streams are often joined: enrich each click with the user's current country (a **stream-table join**, where the table is itself kept up to date from a changelog stream); match each ad impression with a click on it within an hour (a **stream-stream join**, which must buffer events in a time window); or combine two changelogs into a joined table (a **table-table join**, which is exactly a materialized view of a SQL join). Each join keeps state, and each must decide what to do about time: joining a 10:00 click to the user's country as of 10:00 or as of now gives different answers if the user moved.

```quiz
Q: A fraud team must flag cards used in two different countries within 10 minutes, and the finance team must publish exact daily card totals for regulators. Which processing styles fit?
- [ ] Batch for both, because only batch is accurate
- [ ] Streaming for both, with a 10-minute watermark
- [x] Streaming with event-time sliding windows for fraud; a daily batch over complete data (possibly reconciled with the stream) for regulatory totals
- [ ] Processing-time tumbling windows for fraud, because they emit results fastest
> Fraud detection is worthless an hour later, so it needs a stream, and "within 10 minutes of each other" is a sliding window over event time, since a delayed mobile event must still be compared with the right neighbours. Regulatory totals must be complete and exact; a batch over the closed day, after late data has arrived, is the simplest way to guarantee that. Processing-time windows would misplace delayed events and miss real fraud or flag innocent customers.
```

## Event sourcing vs event streaming {#d5-event-sourcing}

**Event sourcing** is a way to store an application's own state: instead of keeping the current values of an entity (an account's balance) and overwriting them, you store the full sequence of events that happened to it (opened, deposited 500, withdrew 120, ...) as the source of truth, and compute current state by replaying those events. **Event streaming**, covered in [[d5-event-streaming]], is a way to *communicate* between systems: services publish events to a log so that others can react. The two are often confused because both involve "events in a log", but they answer different questions. Event sourcing is a storage decision inside one service's boundary; event streaming is an integration decision between services. You can do either without the other.

### How event sourcing works

An event-sourced service handles a request in four steps:

1. **Load** the entity by reading its events from the event store (or a snapshot plus later events) and folding them into current state.
2. **Decide**: check the incoming **command** ("withdraw 500") against the current state. Commands can be rejected; events cannot, because they describe facts that already happened.
3. **Append** the new event(s) to the entity's stream, with an expected version number. If another request appended in the meantime, the version check fails and the request retries. This **optimistic concurrency control** replaces row locks.
4. **Publish** the new events to **projections**, read models built from the events for queries (the account list page, a monthly statement, a search index).

### Hands-on: an event-sourced bank account

```js title="event-sourced-account.js"
// Event sourcing: the account's state is never stored directly; it is derived by
// folding over its events. Snapshots shorten the fold; new views can be built later.
const events = [
  { seq: 1, type: 'AccountOpened', owner: 'Ana', day: 'Mon' },
  { seq: 2, type: 'Deposited', amount: 500, day: 'Mon' },
  { seq: 3, type: 'Withdrawn', amount: 120, day: 'Tue' },
  { seq: 4, type: 'Deposited', amount: 75, day: 'Tue' },
  { seq: 5, type: 'Withdrawn', amount: 300, day: 'Wed' },
  { seq: 6, type: 'Deposited', amount: 40, day: 'Thu' },
];
// The fold: one pure function from (state, event) to the next state.
function apply(state, e) {
  switch (e.type) {
    case 'AccountOpened': return { owner: e.owner, balance: 0, version: e.seq };
    case 'Deposited': return { ...state, balance: state.balance + e.amount, version: e.seq };
    case 'Withdrawn': return { ...state, balance: state.balance - e.amount, version: e.seq };
    default: return state;                 // unknown event types are ignored, not fatal
  }
}
const full = events.reduce(apply, undefined);
console.log('rebuilt from all events:', JSON.stringify(full));

// A snapshot taken at version 4 means only events after seq 4 must be replayed.
const snapshot = events.filter(e => e.seq <= 4).reduce(apply, undefined);
const fromSnap = events.filter(e => e.seq > snapshot.version).reduce(apply, snapshot);
console.log('snapshot at v4 + 2 events:', JSON.stringify(fromSnap));

// State at any past point is a shorter fold: "what was the balance on Tuesday?"
const tuesday = events.filter(e => ['Mon', 'Tue'].includes(e.day)).reduce(apply, undefined);
console.log('as of end of Tuesday:', tuesday.balance);

// A brand-new read model, invented after the fact, built from the same history.
const withdrawalsPerDay = {};
for (const e of events) if (e.type === 'Withdrawn')
  withdrawalsPerDay[e.day] = (withdrawalsPerDay[e.day] ?? 0) + e.amount;
console.log('new view, withdrawals per day:', JSON.stringify(withdrawalsPerDay));

// Commands are checked against current state before an event is recorded.
function withdraw(state, amount) {
  if (amount > state.balance) return { rejected: `insufficient funds (${state.balance})` };
  return { event: { seq: state.version + 1, type: 'Withdrawn', amount, day: 'Fri' } };
}
console.log('command withdraw 500 ->', JSON.stringify(withdraw(full, 500)));
console.log('command withdraw 100 ->', JSON.stringify(withdraw(full, 100)));
```

```output
rebuilt from all events: {"owner":"Ana","balance":195,"version":6}
snapshot at v4 + 2 events: {"owner":"Ana","balance":195,"version":6}
as of end of Tuesday: 455
new view, withdrawals per day: {"Tue":120,"Wed":300}
command withdraw 500 -> {"rejected":"insufficient funds (195)"}
command withdraw 100 -> {"event":{"seq":7,"type":"Withdrawn","amount":100,"day":"Fri"}}
```

Each line demonstrates a property that a table with a `balance` column cannot provide directly:

- **State is derived.** Folding all six events gives a balance of 195 at version 6. The `apply` function is pure, so the same events always produce the same state.
- **Snapshots are an optimisation, not a source of truth.** Starting from a snapshot at version 4 and applying the two later events gives the identical result. Production systems snapshot every few hundred events so loading an account does not replay ten years of history.
- **Time travel is free.** The balance at the end of Tuesday (455) is a shorter fold; no separate audit table was needed.
- **New read models can be built later from old history.** Nobody planned "withdrawals per day" when the account was created, yet it was built from existing events. This is the strongest argument for event sourcing in domains where future questions are unknown.
- **Commands are validated against state; events are not.** Withdrawing 500 is rejected; withdrawing 100 produces event 7 with the next sequence number.

### Costs and hard parts

Event sourcing is powerful and costly, and an interviewer will probe the costs:

- **Querying across entities is indirect.** "All accounts with a balance over 10,000" cannot be answered from the event store; it needs a projection, which is eventually consistent with the events. Event sourcing nearly always comes with **CQRS** (command query responsibility segregation): separate models for writing and reading ([[c11-cqrs]]).
- **Events are forever, so their schema must evolve carefully.** Old events must stay readable by new code. Teams version event types and convert old shapes when reading (**upcasting**) rather than rewriting history ([[c11-schema-evolution]]).
- **Deleting personal data conflicts with immutability.** A privacy law may require erasing a person's data, but the log is append-only. Common answers are to keep personal data outside the events and refer to it by ID, or to encrypt each person's data with their own key and delete the key (**crypto-shredding**).
- **Events must capture intent, not just field changes.** `AddressCorrected` (a typo fix) and `CustomerMoved` (a real move) may set the same field but mean different things downstream. Designing good events is domain-modelling work.
- **It is a big commitment.** Converting an existing CRUD service to event sourcing is a rewrite of its persistence layer. Use it where history and auditability are central: ledgers, order lifecycles, inventory movements, collaborative editing. Do not use it for a user-preferences table.

### Event sourcing and event streaming together

The two often meet. An event-sourced service may publish its events (or a curated subset) to a stream for other services. Be careful about exposing internal events directly: they are the service's private storage format, and once other teams consume them, they can never change. Many teams publish separate, stable **integration events** for external consumers and keep **domain events** internal.

| | Event sourcing | Event streaming |
|---|---|---|
| Purpose | Store one service's state as its history | Move events between services |
| Source of truth | The event store | Usually each service's own database; the stream carries copies |
| Retention | Forever (it is the database) | Days, or compacted latest-per-key |
| Consumers | The service itself and its projections | Many independent services |
| Typical store | EventStoreDB, a relational table of events, or a log with infinite retention | Kafka, Kinesis, Pulsar |
| Main risk | Complexity, schema evolution, deletion | Coupling to event contracts, ordering, duplicates |

```quiz
Q: A team says: "We use Kafka with 7-day retention for all service-to-service events, so our system is event-sourced." What is the most accurate response?
- [ ] Correct: any system that publishes events to Kafka is event-sourced
- [x] That is event streaming; event sourcing means a service's events are its permanent source of truth, and 7-day retention would delete the history it depends on
- [ ] It is event sourcing only if the events are in Avro
- [ ] It is event sourcing as long as consumers can replay within the 7 days
> Event sourcing is about where a service's state lives: its event history, kept for as long as the entity exists, is the system of record, and current state is derived from it. A stream that deletes events after a week cannot be that. Publishing events for integration is event streaming, a valuable but different pattern; the services still hold their state in their own databases. Serialization format has nothing to do with it.
```

## CDC and materialized views {#d5-cdc-materialized-views}

**Change data capture** (CDC) is reading a database's own change log, the write-ahead log in PostgreSQL or the binary log in MySQL, and publishing every committed insert, update and delete as an event on a stream, in commit order. A **materialized view**, in the broad sense used in system design, is any copy of data that is **derived** from a source of truth and kept up to date as the source changes: a cache, a search index, a denormalised read table, an analytics warehouse, a recommendation feature store. CDC is the most reliable way to feed materialized views, because it turns "everything that changed in the database" into an ordered stream that any number of views can consume and, when needed, replay.

### The problem CDC solves: dual writes

Most applications have one primary database and several derived stores: Redis for caching, Elasticsearch for search ([[d5-search]]), a warehouse for analytics. The obvious way to keep them in step is for the application to write to each one in turn. That is a **dual write**, and it fails in two ways. If the process crashes between writes, one store has the change and the other never gets it. Worse, even without crashes, concurrent requests can interleave so that the stores end up permanently different:

```js title="dual-write-vs-cdc.js"
// Keeping a search index in step with a database.
// Part 1: dual writes. Two requests update product p1; each writes the database,
// then the search index. The writes interleave, so the two stores disagree for good.
const db = {}, index = {};
const timeline = [
  ['A', 'db', 'price=10'], ['B', 'db', 'price=12'],     // B's DB write lands last
  ['B', 'index', 'price=12'], ['A', 'index', 'price=10'], // A's index write lands last
];
for (const [req, store, value] of timeline) (store === 'db' ? db : index).p1 = value;
console.log(`dual write -> db p1 ${db.p1}, index p1 ${index.p1} (permanently different)`);

// Part 2: change data capture. The database log orders every change with a log
// sequence number (LSN). The connector delivers at least once, so the consumer sees
// a duplicate and a late redelivery.
const changes = {
  10: { op: 'c', key: 'p1', after: { name: 'Lamp', price: 30 } },
  11: { op: 'c', key: 'p2', after: { name: 'Desk', price: 200 } },
  12: { op: 'u', key: 'p1', after: { name: 'Lamp', price: 25 } },
  13: { op: 'd', key: 'p2', after: null },
  14: { op: 'u', key: 'p1', after: { name: 'Desk lamp', price: 25 } },
};
const delivered = [10, 11, 12, 13, 12, 14, 11];          // 12 duplicated, 11 redelivered late

function build(versioned) {
  const view = {};                                       // key -> { lsn, doc | null }
  for (const lsn of delivered) {
    const ch = changes[lsn], cur = view[ch.key];
    if (versioned && cur && cur.lsn >= lsn) continue;    // older or same change: skip
    // Deletes leave a tombstone that remembers its LSN, so a late create cannot revive it.
    view[ch.key] = { lsn, doc: ch.op === 'd' ? null : ch.after };
  }
  return Object.entries(view).filter(([, v]) => v.doc)
    .map(([k, v]) => `${k}:${v.doc.name}/${v.doc.price}`).join(' ');
}
console.log('source table      ->', 'p1:Desk lamp/25');
console.log('naive apply       ->', build(false));
console.log('versioned by LSN  ->', build(true));
```

```output
dual write -> db p1 price=12, index p1 price=10 (permanently different)
source table      -> p1:Desk lamp/25
naive apply       -> p1:Desk lamp/25 p2:Desk/200
versioned by LSN  -> p1:Desk lamp/25
```

The first line is the race: request B's database write lands after A's, but A's index write lands after B's, so the database says 12 and the search index says 10, and nothing will ever correct it. No amount of retrying fixes this, because each write individually succeeded.

The remaining lines show CDC's answer. The database itself decides the order of changes, and every change carries its **log sequence number** (LSN), which increases with commit order. A consumer that applies changes in that order converges on the same state as the source. But CDC connectors deliver **at least once**, so a consumer can see duplicates and, after a restart or a retry path, an old change arriving late. The naive consumer applies whatever arrives last, so the late redelivery of "create p2" brings a deleted desk back to life in the view. The versioned consumer stores the LSN with each key, ignores any change not newer than what it has, and keeps a **tombstone** (a deleted marker with its LSN) for deleted keys so a late create cannot resurrect them. Its view matches the source exactly.

### How a CDC pipeline is built

```mermaid title="A CDC pipeline feeding three materialized views"
flowchart LR
  App[Application] -->|"INSERT / UPDATE / DELETE"| DB[(PostgreSQL)]
  DB -->|"write-ahead log"| C[CDC connector]
  C --> K[(Topic per table, keyed by primary key)]
  K --> S[Search indexer] --> ES[(Search index)]
  K --> R[Cache updater] --> RD[(Redis)]
  K --> W[Warehouse loader] --> WH[(Warehouse)]
```

What to notice: the application writes only to its database, exactly as before; every derived store is fed from the same ordered change stream, and adding a fourth view means adding one more consumer group, not touching the application.

The steps inside the connector, using Debezium (the most widely used open-source CDC tool) as the example:

1. **Initial snapshot.** A change log does not contain the whole history (it is truncated), so the connector first reads a consistent snapshot of the existing tables, noting the log position it corresponds to, and emits a record for every existing row (Debezium marks these with operation `r`, for read).
2. **Streaming.** It then reads the log from that position onward, emitting `c` (create), `u` (update) and `d` (delete) events with the row's state before and after the change, the transaction ID and the log position. In PostgreSQL this uses logical decoding through a **replication slot**, which makes the database keep log segments until the connector has read them ([[c7-replication-slots]], [[c7-logical-replication]]).
3. **Publishing.** Events go to one topic per table, keyed by primary key, so all changes to one row land in one partition, in order.
4. **Offset tracking.** The connector records the last log position it published, so after a restart it resumes there (with possible duplicates, as in the simulation).

Two operational facts matter in interviews. A stalled connector with a replication slot makes the database retain write-ahead log indefinitely, which can fill the primary's disk; monitor slot lag. And schema changes in the source table flow into the events, so consumers must handle added and removed columns ([[c11-schema-evolution]]).

### CDC or a transactional outbox?

Both avoid dual writes. They differ in *what* is published:

- **Plain CDC** publishes table changes. It needs no application changes and captures every write, including manual fixes and batch jobs. But the events expose your internal schema (column names, normalisation) to every consumer, and a business event that spans several tables ("order placed" touching `orders`, `order_lines` and `payments`) arrives as several unrelated row changes.
- **An outbox** has the application write a deliberate, well-designed event into an `outbox` table in the same transaction as its data change, and CDC (or a poller) publishes only the outbox table ([[d4-outbox-cdc]], [[c11-transactional-outbox]]). Consumers get stable integration events; the price is application code for every event.

A common rule: CDC for feeding your own derived stores (cache, search, warehouse), where the internal schema is acceptable; outbox for events that other teams depend on.

### Maintaining a materialized view correctly

Whatever feeds it, a view consumer should:

1. **Apply changes idempotently and in version order**, comparing an LSN, a version column or an event sequence per key, as in the simulation.
2. **Handle deletes with tombstones**, and in compacted topics use null-value records so the delete itself is kept long enough for every consumer to see it.
3. **Be rebuildable.** A view is derived data, so you must be able to throw it away and rebuild it: replay a compacted topic from the start, or re-snapshot the source. Build the new copy alongside the old one and switch reads when it has caught up (the same alias-swap technique search indexes use, see [[d5-search-indexing-pipeline]]).
4. **Expose its freshness.** Record the LSN or timestamp of the last applied change, so readers and monitors know how stale the view is. A view is always eventually consistent with its source; read-your-writes needs extra work, such as reading from the source for the user who just wrote ([[d4-session-guarantees]]).

> [!NOTE] "Materialized view" in databases
> PostgreSQL's `CREATE MATERIALIZED VIEW` stores a query's result and recomputes it only on `REFRESH MATERIALIZED VIEW`, a full batch recomputation. Stream processors and some databases (and streaming databases such as Materialize or RisingWave) maintain views **incrementally**, applying each change as it happens. In system design, "materialized view" usually means the incremental, stream-fed kind.

```quiz
Q: A product catalogue in PostgreSQL feeds a search index through CDC. After a connector restart, some products deleted yesterday reappear in search results. What is the most likely cause, and the fix?
- [ ] CDC cannot capture deletes; add a nightly batch job that removes them
- [x] The indexer applies events in arrival order; a redelivered older create or update overwrote the delete. Store the source LSN per document, ignore older changes, and keep tombstones for deletes
- [ ] The replication slot was dropped; recreate it
- [ ] Search engines cache deleted documents; lower the refresh interval
> A restart resumes from the connector's last recorded position, so changes after it are redelivered, and if the indexer applies whatever arrives, an older event can undo a newer delete. Versioning each document by the source's log position and remembering deletes makes the indexer converge on the source state no matter how events are duplicated or delayed. CDC captures deletes as `d` events; a dropped slot loses changes rather than resurrecting old ones.
```

## Lambda vs Kappa architecture {#d5-lambda-kappa}

**Lambda** and **Kappa** are two architectures for systems that need both fresh results from streaming and correct results over all historical data, and that must be able to recompute results when the processing code changes. The **Lambda architecture** runs two parallel paths, a batch layer that periodically recomputes accurate results from all stored data and a speed layer that streams approximate recent results, and merges them when answering queries. The **Kappa architecture** keeps only the streaming path and handles recomputation by replaying the retained event log through a new version of the stream job.

### Lambda: batch for truth, stream for speed

The Lambda architecture, named and popularised by Nathan Marz, has three parts:

1. **A batch layer** stores the immutable master dataset (all raw events, usually in object storage or a data lake) and periodically recomputes **batch views** from scratch, for example every few hours with Spark.
2. **A speed layer** processes only recent events as a stream and maintains **real-time views** covering the gap since the last batch run.
3. **A serving layer** answers queries by combining the batch view (accurate up to its last run) with the real-time view (approximate since then).

```mermaid title="Lambda: two paths over the same events"
flowchart LR
  E[Events] --> L[(Raw event store)]
  E --> S[Stream job: speed layer]
  L --> B[Batch job: recompute all]
  B --> BV[(Batch views)]
  S --> RV[(Real-time views)]
  BV --> Q[Serving / query layer]
  RV --> Q
```

What to notice: the same business logic exists twice, once in the batch job and once in the stream job, and the query layer has to merge their outputs.

Its strengths are real. Batch recomputation from immutable raw data is simple and robust: if the code had a bug, fix it and the next batch run produces correct numbers. The speed layer can be approximate (it may drop late events or use probabilistic counters), because the batch layer will overwrite its numbers later. Its weakness is the duplication: two codebases, often in two frameworks, that must produce the same answers, two systems to run, and subtle differences between them that show up as numbers that change when the batch view replaces the real-time one.

### Kappa: one streaming path, replay to recompute

The Kappa architecture, proposed by Jay Kreps, removes the batch layer. All data flows through a log with long enough retention (or tiered storage, or a compacted topic, plus raw events archived to object storage). There is one processing codebase: the stream job. To change the logic or fix a bug:

1. Deploy version 2 of the job as a new consumer group, starting from the beginning of the retained log (or from the archive).
2. Let it write to a new output table while version 1 keeps serving.
3. When version 2 has caught up to the head of the log, switch readers to its output.
4. Stop version 1 and delete its output.

```mermaid title="Kappa: reprocess by replaying the log into a new job version"
flowchart LR
  E[Events] --> L[(Log with long retention)]
  L --> J1[Stream job v1] --> O1[(Output v1, serving)]
  L -->|"replay from offset 0"| J2[Stream job v2] --> O2[(Output v2, catching up)]
  O1 -.->|"switch when v2 catches up"| O2
```

What to notice: there is only one kind of job; reprocessing is the same code run again from an earlier offset, and the switch between outputs is the only coordination needed.

### Choosing

| Criterion | Lambda | Kappa |
|---|---|---|
| Codebases | Two (batch and stream) that must agree | One |
| Reprocessing | Re-run the batch job over raw storage | Replay the log through a new job version |
| Historical depth | Unlimited (all raw data in cheap storage) | Limited by log retention or archive replay speed |
| Cost of reprocessing years of data | Efficient: batch engines scan cheaply | Can be slow and expensive through a streaming engine |
| Correctness of late data | Batch fixes it on the next run | Stream must handle it (allowed lateness, updates) |
| Operational complexity | Higher: two systems | Lower, but needs a mature stream processor and log |
| Choose when | Heavy historical recomputation, complex batch-only analytics or ML training, an existing batch platform | Most event-driven products where one streaming codebase can produce the final answer |

In practice the strict forms are rare. Modern engines (Flink, Spark, Beam) run the same code in batch and streaming mode, which removes Lambda's two-codebase problem while keeping a batch path for big backfills, and data lakes with table formats such as Apache Iceberg or Delta Lake let one store serve both streaming writes and batch reads. In an interview, describe the requirement (fresh approximate numbers plus exact historical recomputation) and how your design meets it, rather than naming an architecture as a badge.

```quiz
Q: An ad platform shows advertisers live spend within seconds, but invoices must be exact, and the counting logic changes a few times a year, requiring two years of history to be recomputed. Which approach fits best?
- [ ] Kappa with 7-day log retention, replaying the log after each logic change
- [x] A streaming path for live spend, raw events archived to object storage, and batch recomputation (with the same code run in batch mode if the engine allows) for invoices and backfills
- [ ] Batch only, refreshed every few seconds
- [ ] Streaming only, with invoices computed from the live counters
> Seven days of retention cannot replay two years, and pushing two years through a streaming engine is slow and costly; exact invoices also benefit from recomputation over complete, closed periods. That is the Lambda idea, ideally with one codebase running in both modes. Batch every few seconds is not feasible at scale, and live counters that may drop late events are not exact enough to bill from.
```

## Putting it together: a clickstream analytics pipeline

A video platform wants to show creators live view counts (within 10 seconds), to feed a recommendation model with per-user watch history, and to produce exact daily reports. It must keep raw events for two years and be able to recompute reports when the counting rules change.

### Estimates

Assumptions: 400 million daily active users; each produces 60 events a day (plays, pauses, seeks, heartbeats); events average 500 bytes; peak traffic is 2.5 times the daily average; replication factor 3; 7 days of retention in the log; compression reduces stored size by about 4 times (a typical figure for JSON-like events, but measure your own data).

1. **Events per day**: 400,000,000 × 60 = 24 billion.
2. **Average rate**: 24,000,000,000 ÷ 86,400 ≈ 278,000 events per second. **Peak**: about 700,000 per second.
3. **Ingest bandwidth at peak**: 700,000 × 500 B ≈ 350 MB per second before compression, about 90 MB per second compressed; replication triples the bytes written to broker disks, to about 270 MB per second.
4. **Log storage for 7 days**: 24 billion × 500 B = 12 TB per day raw, about 3 TB compressed, × 3 replicas ≈ 9 TB per day, × 7 ≈ 63 TB across the cluster.
5. **Archive for two years**: 3 TB per day compressed × 730 ≈ 2.2 PB in object storage, where it costs far less than broker disk.
6. **Partitions**: if one stream-processing task handles about 20,000 events per second, peak needs 700,000 ÷ 20,000 = 35 tasks; with growth headroom, 128 partitions for the main topic.

### Design

```mermaid title="Clickstream: one log feeding live counts, user history and an archive"
flowchart LR
  C[Clients] --> G[Ingest gateway]
  G -->|"key = videoId"| K[(views topic, 128 partitions)]
  K --> F[Flink: 10 s event-time windows] --> V[(Live counts store)]
  K --> U[User-history job, rekeyed by userId] --> FS[(Feature store)]
  K --> A[Archiver] --> S3[(Object storage, 2 years)]
  S3 --> B[Daily batch reports] --> R[(Warehouse)]
```

What to notice: the topic is keyed by video so per-video windowed counts need no shuffle; the user-history job re-partitions by user, because a stream can only be in one key order at a time; and the archive makes two-year recomputation a batch job over cheap storage.

Decisions and why: the gateway batches and compresses events and assigns event-time stamps from the client with a server receive time alongside, so skewed client clocks can be detected. Live counts use event-time tumbling windows with a 10-second watermark and accept a small number of late events as updates. Viral videos create hot keys: the live-count job pre-aggregates per partition and per video before writing, and if one video still overloads a partition, the gateway splits its key into a few sub-keys (`videoId#0..#7`) whose counts are summed downstream. Daily reports come from the archive, so they are exact and recomputable, while live counts are approximate and marked as such: a Lambda-style split with one codebase where the engine allows it.

## Failure walkthroughs

### A broker holding a partition leader fails

1. Producers writing to that partition get errors or timeouts; consumers reading it see their fetches fail.
2. The cluster controller notices the broker's failure (missed heartbeats) and elects a new leader from the partition's **in-sync replicas**.
3. Producers and consumers refresh their metadata and reconnect to the new leader, typically within seconds.
4. With `acks=all` and a minimum of two in-sync replicas, every acknowledged record is on the new leader, so nothing acknowledged is lost. Producers retry unacknowledged sends; the idempotent producer prevents those retries from creating duplicates in the log.

If producers used `acks=1`, records acknowledged by the old leader but not yet copied are lost. That is the stream version of the asynchronous-replication trade-off in [[d4-sync-async-replication]].

### A consumer instance crashes

1. The group coordinator stops receiving its heartbeats and, after the session timeout, removes it from the group.
2. A rebalance assigns its partitions to the remaining members.
3. They start each partition from the last committed offset, so records processed but not committed are processed again.
4. With idempotent or transactional sinks, the duplicates are harmless. Lag rises during the rebalance and recovers afterwards.

A consumer that is alive but takes too long between polls (a slow external call inside the loop) is treated the same way, which can cause rebalances to repeat over and over. Keep per-poll work bounded ([[c11-max-poll]]).

### One record always fails (a poison record)

1. The consumer cannot process record 9,001 in partition 4: a schema it cannot deserialise, or a value that crashes the handler.
2. It cannot acknowledge that one record on its own; its offset is a single number. Retrying in place blocks partition 4 completely, and lag on partition 4 grows while other partitions are fine.
3. The fix is to catch the failure, publish the record (with error details) to a dead-letter or retry topic, commit past it, and continue; then alert on the dead-letter topic ([[c11-dlq]], [[c11-deserialization]]). This deliberately breaks ordering for that one record's key, which must be acceptable or handled with versioning.

### A consumer falls behind beyond retention

1. A low-priority consumer group is slow for days; its lag grows.
2. Retention deletes segments containing records it has not read.
3. On its next fetch it requests an offset that no longer exists; depending on `auto.offset.reset`, it jumps to the earliest kept offset (silently skipping the deleted records) or to the latest (skipping even more), or fails if set to `none`.
4. The data it missed must be recovered from an archive, if one exists. The prevention is alerting on lag in time well before it approaches retention, and archiving raw events.

## In real systems

- **Apache Kafka** is the most widely deployed event log: partitioned, replicated topics, consumer groups, compaction, transactions, Kafka Connect for moving data in and out (including Debezium for CDC, see [[c11-kafka-connect]]), and Kafka Streams for processing. Since Kafka 4.0 (2025) clusters run without ZooKeeper, using the built-in KRaft consensus ([[c11-kraft-vs-zookeeper]]). Recent versions also support tiered storage, which moves older segments to object storage so retention can be much longer at lower cost.
- **Amazon Kinesis Data Streams** is a managed log with **shards** (each accepting up to 1 MB or 1,000 records per second of writes and serving 2 MB per second of reads), retention from 24 hours up to 365 days, and integrations with Lambda and Firehose ([[c15-eventbridge-kinesis]]). DynamoDB Streams is a CDC stream of a DynamoDB table ([[c15-dynamodb-streams-lambda]]).
- **Azure Event Hubs** offers a Kafka-compatible endpoint; **Google Cloud Pub/Sub** with ordering keys and replay by seeking to a timestamp covers many of the same use cases; **Apache Pulsar** separates serving brokers from storage (Apache BookKeeper) and supports both queue-style and stream-style subscriptions; **Redpanda** is a Kafka-compatible implementation in C++.
- **Stream processors**: Apache Flink (event-time windows, watermarks, checkpointed state, exactly-once sinks), Kafka Streams (a library inside your service), Spark Structured Streaming (micro-batches), and Apache Beam with Google Dataflow ([[c11-vs-flink-pulsar]]).
- **Redis Streams** provide a lighter-weight log with consumer groups inside Redis, suitable for moderate volumes with bounded retention ([[c10-streams]]).

Real products built on streams include activity feeds and notifications, fraud and abuse detection, real-time dashboards, search and cache invalidation via CDC, metrics and log pipelines, and microservice integration in event-driven architectures ([[c11-eda]], [[d7-event-driven]]). The ad-click aggregation case study ([[d10-ad-window-aggregation]]) applies windows and watermarks end to end.

## Trade-offs and alternatives

| Option | Latency | Consistency | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| **Event log (Kafka, Kinesis)** | Milliseconds | Ordered per partition; at-least-once by default; exactly-once inside the log with transactions | Brokers and disk, or a managed per-throughput price | High: partitions, offsets, rebalances, schemas | Replicated; consumers resume from offsets; replay within retention | Many consumers of the same events, high volume, replay, stream processing |
| **Work queue (SQS, RabbitMQ)** | Milliseconds to seconds | Per-message ack; ordering only per group | Low | Moderate | Per-message redelivery and DLQ | Independent tasks with per-message retries ([[d5-queues]]) |
| **Batch over a data lake** | Minutes to hours | Exact over closed periods | Lowest per byte processed | Moderate | Re-run the job | Reports, training data, large historical recomputation |
| **Stream processing (Flink, Kafka Streams)** | Seconds | Event-time correctness with watermarks; exactly-once state with checkpoints | Always-on compute | High: state, time, upgrades | Restore checkpoint and replay | Continuous aggregates, joins, alerts, keeping views fresh |
| **Event sourcing** | Write: append; read: via projections | Strong per entity (append with expected version); projections eventual | Storage grows forever | High | Rebuild any view from history | Audit-heavy domains: ledgers, orders, inventory |
| **CDC into materialized views** | Seconds | Views converge to the source in commit order if applied by version | Connector plus consumers | Moderate | Resume from log position; rebuild from snapshot | Keeping caches, search and analytics in step with a database without dual writes |
| **Dual writes from application code** | Lowest | Can diverge permanently | Lowest | Looks low, is high to debug | Silent divergence on crashes and races | Only for best-effort data where divergence is acceptable |

## Common mistakes

**Treating a log like a queue.** Expecting Kafka to delete records after consumption, or to redeliver one failed record later while moving on, leads to blocked partitions and confusion. Use retry and dead-letter topics, or a real queue, for per-message retries.

**Committing offsets before the work is durable.** Auto-commit with asynchronous processing, or commit-then-process, silently drops records on crashes. Commit after processing, or store offsets with the results.

**Assuming exactly-once end to end.** Kafka transactions cover Kafka-to-Kafka pipelines. Emails, payments and external databases need idempotent writes or transactional offset storage.

**Too few partitions, or the wrong key.** The partition count caps consumer parallelism and is painful to change; a skewed key creates hot partitions. Size from peak throughput per consumer, with headroom, and check key distribution.

**Windowing by processing time when the question is about event time.** Backlogs and delayed devices land in the wrong windows. Use event time with watermarks, and decide how late data is handled.

**Ignoring retention when planning recovery.** If lag can exceed retention, data is lost. Alert on lag in time, and archive raw events if you ever need history older than retention.

**Dual writes to keep derived stores in sync.** Races and crashes make the stores disagree permanently. Use CDC or an outbox, and apply changes by version.

**Event sourcing everything.** Event sourcing adds projections, schema evolution and deletion problems. Use it where history is the point, not as a default persistence style.

**Exposing internal events as public contracts.** Consumers come to depend on your table columns or domain events, and you can no longer change them. Publish deliberate integration events for other teams.

## Interview perspective

Streams appear whenever a design has many consumers of the same events, real-time analytics, activity feeds, search or cache synchronisation, or "how would you recompute this after a bug?".

> [!INTERVIEW] What a strong answer sounds like
> "Order events go to a Kafka topic keyed by order ID with 48 partitions, sized for 2,000 events a second per consumer and growth. Fulfilment, analytics and search each have their own consumer group, so a slow analytics job doesn't affect fulfilment, and analytics can rewind if it ships a bug. Consumers commit offsets after writing, and the writes are idempotent by event ID, so redeliveries after a rebalance are harmless. The search index is fed by CDC from the orders database rather than by the order service writing to two places, and the indexer keeps the source LSN per document so out-of-order redeliveries can't resurrect deleted orders. Live dashboards use event-time windows with a 30-second watermark; daily finance reports run as batch over the archived events."

Questions you should expect, and what a strong answer covers:

- **"Kafka or SQS?"** Log versus queue: fan-out to many groups, replay, per-partition ordering and throughput versus per-message retries and simple scaling.
- **"How do you guarantee ordering?"** Key by the entity; one partition per key; one consumer per partition in a group; what happens on repartitioning; versioning when retries reorder.
- **"What happens when a consumer crashes?"** Rebalance, resume from committed offset, duplicates, idempotent processing; when to commit.
- **"Is it exactly-once?"** Scope: inside Kafka with transactions; end to end only with idempotent or transactional sinks.
- **"How do you handle late events?"** Event time versus processing time, windows, watermarks, allowed lateness, updates and batch reconciliation.
- **"How do you keep the search index in sync?"** CDC or outbox, not dual writes; ordering by key; versioned apply; rebuild by replay.
- **"Event sourcing: when?"** Audit and history needs; projections and CQRS; snapshots; schema evolution; deletion.

Follow-ups interviewers push on: "Consumer lag is growing, what do you do?" (find the bottleneck, scale up to the partition count, optimise the handler, check the sink, extend retention if needed), "How do you handle a hot partition?", "How would you delete a user's data from the log?" (compaction tombstones for keyed data, crypto-shredding, short retention plus deletion in derived stores), "How long would replaying a week take?" (arithmetic with spare capacity), and "Why not just query the database?".

Mistakes that cost candidates: saying Kafka "guarantees ordering" without naming the partition key; adding consumers beyond the partition count; claiming exactly-once without a scope; drawing an application writing to the database, cache and search index in sequence; and proposing a stream for a single-consumer task queue where SQS would be simpler.

## Practice

### Easy: log or queue?

For each, choose an append-only log or a work queue and explain the deciding property: (a) resize each uploaded image once; (b) distribute "price changed" events to search, cache, recommendations and a partner feed; (c) process bank transactions per account in order, at 50,000 per second; (d) send webhook deliveries where some customer endpoints are down for hours.

> [!HINT] Hint
> Look for: many consumers of the same message, replay, per-key order at high volume, or per-message retries with long delays.

> [!HINT] Solution
> (a) Queue: one task done once by any worker, no replay or ordering needed. (b) Log: four independent consumers of the same events, and a new one can be added and backfilled by replay. (c) Log keyed by account ID: per-key order at high throughput is exactly what partitions provide. (d) Queue (per-customer, or with message groups): failing endpoints need per-message delayed retries over hours; in a log, a stuck message would block its partition, and every other customer's webhooks behind it.

### Medium: recovery time and retention

A `payments` topic has 32 partitions and receives 24,000 records per second at peak and 8,000 off-peak. The ledger consumer group runs 16 instances, each processing 2,000 records per second. A bad deploy stops the group for 2 hours at peak. Retention is 24 hours. (1) Is the group healthy before the incident? (2) How big is the backlog, and how long does recovery take at peak and off-peak? (3) What single change would speed recovery most, and what limits it? (4) What is the risk if the incident had lasted 30 hours?

> [!HINT] Hint
> Compare capacity with peak load before anything else. Partitions cap the instance count.

> [!HINT] Solution
> (1) Capacity is 16 × 2,000 = 32,000 per second against a 24,000 peak, so it keeps up with 8,000 per second spare at peak.
>
> (2) Backlog: 24,000 × 7,200 s = 172.8 million records. At peak, recovery takes 172,800,000 ÷ 8,000 = 21,600 s, 6 hours; if traffic is off-peak, spare is 32,000 − 8,000 = 24,000 per second, so 7,200 s, 2 hours.
>
> (3) Scale the group to 32 instances, one per partition: capacity 64,000 per second, spare at peak 40,000, recovery about 72 minutes. Beyond 32 instances nothing improves without more partitions. The real limit may be the ledger database: 64,000 writes per second may exceed what it can take, so check the sink and batch writes.
>
> (4) Records older than 24 hours would be deleted before the group read them: lost payments in the ledger unless raw events are archived elsewhere. Alert on lag in time (for example at 2 hours) and consider longer retention for financial topics.

### Hard: a product-search and cache pipeline without dual writes

An e-commerce site stores 20 million products in PostgreSQL, with about 300 writes per second (price and stock changes, peaking at 3,000 during sales). It needs a search index updated within 5 seconds, a Redis cache of product pages that must never show a price older than the database's for more than 5 seconds, and a daily warehouse export. Today the application writes to PostgreSQL, then Redis, then the search service, and the three drift apart. Design the replacement, including the initial load, ordering, deletes, how to rebuild the search index after a mapping change, and what happens if the search cluster is down for an hour.

> [!HINT] Hint
> One ordered change stream, several independent consumers, each applying changes by version. Think about what a replication slot does while a consumer is down, and about building a second index while the first serves.

> [!HINT] Solution
> **Capture**: Debezium reads PostgreSQL's write-ahead log through a replication slot and publishes changes for the `products`, `prices` and `stock` tables to topics keyed by product ID, so every change to one product is in one partition, in commit order. The application writes only to PostgreSQL. **Initial load**: the connector's snapshot emits every existing product (20 million read events) before streaming, so new consumers start from a complete picture.
>
> **Consumers**: the search indexer and the cache updater are separate consumer groups. Each stores the source LSN with every document or cache entry and ignores changes not newer than it; deletes write tombstones (a deleted marker with its LSN) so late redeliveries cannot resurrect products. For the cache, the updater can either write the new page data or delete the key so the next read refills it from PostgreSQL; deletion is simpler and avoids rendering pages in the updater, but the versioned check still matters for writes. Lag alarms at 2 seconds keep both inside the 5-second freshness target. Capacity is easy: 3,000 changes per second at peak over, say, 12 partitions.
>
> **Rebuild after a mapping change**: create `products_v2` with the new mapping; start a new indexer consumer group that reads from the earliest offset of a compacted products topic (or re-runs a snapshot) into `products_v2`; when its lag reaches zero, switch the search alias from `products_v1` to `products_v2`, then delete v1 ([[d5-search-indexing-pipeline]]).
>
> **Search down for an hour**: the indexer's lag grows (about 300 × 3,600 ≈ 1.1 million changes at normal rates); Kafka retains them; searches serve slightly stale results or fall back to a degraded mode. When search returns, the indexer catches up at spare capacity, minutes at these rates. The PostgreSQL replication slot is unaffected because Debezium keeps reading into Kafka; if the *connector* itself were down, the slot would make PostgreSQL retain WAL, so monitor slot lag and disk. **Warehouse**: a third consumer writes changes to object storage, and the daily export is a batch job over them.

## Quick revision {#quick-revision}

- Log: append-only, records keep their offsets, reading does not delete. Queue: acknowledged messages are deleted.
- Log consequences: unlimited fan-out via consumer groups; one offset per partition per group; replay within retention; per-partition order; no per-message retry (use retry and dead-letter topics). Retention by time, size or compaction (latest value per key, tombstones for deletes).
- Topic → partitions (replicated, leader per partition) → key chooses partition → order per key. Consumer group: one consumer per partition; partitions cap parallelism; rebalances on membership change.
- Lag = log end − committed offset; watch it in records and in time; it must stay well below retention. Catch-up time = backlog ÷ (capacity − incoming).
- Commit before processing: at-most-once. After: at-least-once. Idempotent sink or offset stored with the result: exactly-once effect. Auto-commit plus async processing can lose records. Kafka transactions give exactly-once only within Kafka.
- Batch: bounded input, complete, late results, simple re-runs. Stream: unbounded, fresh, must handle time and state. Micro-batching sits between.
- Event time versus processing time; windows: tumbling, hopping, sliding, session. Watermark = expected event-time progress; short is fresh but drops late data, long is complete but slow. Checkpoints make state exactly-once.
- Event sourcing: events are the source of truth; state = fold over events; snapshots; projections and CQRS; optimistic concurrency by expected version; upcasting; crypto-shredding for deletion. Event streaming: events as integration between services.
- CDC: snapshot + read the database log (WAL, binlog) → ordered change events keyed by primary key. Avoids dual-write races. Apply by LSN or version, keep tombstones, make views rebuildable, expose freshness. Outbox for stable integration events; plain CDC for your own derived stores. Monitor replication slots.
- Lambda: batch layer for exact recomputation + speed layer for fresh approximations, merged at query time; two codebases. Kappa: one stream job; recompute by replaying the log into a new version and switching outputs; limited by retention.

## Key takeaways {#key-takeaways}

- A log keeps events after they are read, which makes fan-out, ordering per key and replay cheap; a queue deletes them, which makes per-message retries and elastic workers easy. Choose by what consumers need.
- Partitions are both the unit of order and the unit of parallelism; the key and the count are design decisions with long-lasting consequences.
- Offsets are a consumer's whole memory: commit them after the work is durable, and make the work idempotent so the resulting duplicates do not matter.
- Stream processing trades completeness for freshness; event time, windows and watermarks make that trade explicit, and batch jobs remain the simplest route to exact numbers over closed periods.
- Event sourcing stores history as the truth and derives state; event streaming moves events between services. They solve different problems.
- Derived stores should be fed from the database's own ordered change log and applied by version, never by dual writes from the application.
- Reprocessing is a requirement to plan for: archive raw events, size retention, and decide whether a batch path or a log replay will recompute results.
