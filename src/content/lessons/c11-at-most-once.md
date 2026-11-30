---
summary: Delivery semantics describe what happens to a message when producers, brokers or consumers fail mid-flight — whether it can be lost, duplicated, or neither. This lesson explains at-most-once, at-least-once and exactly-once in Kafka, where each guarantee comes from, what Kafka transactions really cover, and why most production systems reach "effectively once" through idempotent consumers.
difficulty: intermediate
minutes: 60
objectives:
  - Explain at-most-once, at-least-once and exactly-once in terms of when the offset is committed relative to the side effect
  - Trace a consumer crash and predict whether a record is lost or processed twice
  - Describe how the idempotent producer and Kafka transactions work and what read_committed consumers see
  - Explain why Kafka exactly-once stops at the edge of Kafka and how idempotent consumers give effectively-once results end to end
  - Choose a delivery guarantee for a given workload and justify the choice
---

## Introduction

A consumer reads a record from Kafka, does something with it — charges a card, updates a row, sends an email — and then tells Kafka "I am done up to here". Between those steps the process can crash, the network can drop, or a rebalance can hand the partition to another instance. After the failure, somebody has to decide where to resume. Resume too far ahead and a record is never processed. Resume too far back and a record is processed twice.

**Delivery semantics** name the outcome a system promises under those failures:

| Guarantee | Can a message be lost? | Can its effect happen twice? |
|---|---|---|
| **At-most-once** | Yes | No |
| **At-least-once** | No | Yes |
| **Exactly-once** | No | No |

These words are used loosely in marketing, and interviewers know it. The engineering question is always *where* the guarantee holds: between producer and broker, inside a Kafka-to-Kafka pipeline, or all the way to a database and a payment gateway. This lesson builds the answer one layer at a time.

## Before you start

- [[c11-offsets]] — a consumer group's committed offset is the position it resumes from after a restart or rebalance.
- [[c11-auto-vs-manual-commit]] and [[c11-commit-sync-async]] — how and when offsets are committed.
- [[c11-acks]] and [[c11-idempotent-producer]] — producer-side durability, used in the exactly-once section.
- [[c11-rebalancing]] — rebalances are a common, non-crash source of redelivery.
- A database transaction (any Track C database lesson, for example [[c8-transactions]]).

## The intuition

Picture a clerk processing a stack of numbered forms and keeping a bookmark that says "next form to handle". The bookmark lives in a separate drawer, and the clerk might faint at any moment.

If the clerk **moves the bookmark first and then handles the form**, fainting in between means the replacement clerk starts after a form nobody handled. The form is not destroyed — it is still in the stack — but nobody will look at it again. That is at-most-once.

If the clerk **handles the form first and then moves the bookmark**, fainting in between means the replacement handles that form again. Nothing is skipped, but one form is handled twice. That is at-least-once.

There is no third ordering of two separate actions. To get exactly-once, the two actions must become one: either the bookmark and the work are saved together atomically, or handling a form twice must be harmless. Every technique in this lesson is one of those two ideas.

## At-most-once

**At-most-once** delivery means each message's effect happens zero or one times: duplicates are impossible, loss is possible. In a Kafka consumer, it comes from committing the offset *before* doing the work.

```mermaid title="Commit before processing: a crash skips offset 50"
sequenceDiagram
    participant K as Kafka
    participant C as Consumer
    K->>C: poll returns offset 50
    C->>K: commit offset 51
    Note over C: crash before processing 50
    C->>K: restart, fetch from committed offset 51
    Note over K: offset 50 is never processed by this group
```

Notice what "lost" means here. Kafka has not deleted record 50; it stays in the log until retention removes it. The consumer group has simply recorded that it is past 50, so it never reads it again. You could recover it by resetting the group's offset — if anyone noticed the gap before retention expired.

Ways a consumer ends up at-most-once:

- Calling `commitSync()` right after `poll()` and only then processing the batch.
- Handing records to another thread pool ("fire and forget") and letting the poll loop carry on committing, so commits run ahead of the actual work.
- On the producer side, setting `acks=0` or `retries=0`: a send that fails is simply not retried. That is a separate, producer-side at-most-once.

**Where it fits.** At-most-once is reasonable when an occasional missing record is cheaper than handling duplicates: high-volume metrics, debug logs, click telemetry feeding approximate dashboards. A duplicated data point would skew an aggregate; a missing one in a million barely moves it. It is never right for orders, payments or inventory, where a lost event is a lost sale or an unshipped parcel.

If you choose it, make the loss measurable. Publish the expected loss rate as part of the service's contract and run **reconciliation** — compare counts at the source with counts at the sink per hour — so that a bug which turns "rare loss" into "lose everything after a deploy" is caught in hours, not months.

## At-Least-Once {#c11-at-least-once}

**At-least-once** delivery means every message's effect happens one or more times: nothing is lost, duplicates are possible. In a Kafka consumer, it comes from committing the offset only *after* the work is done. It is the standard way to run Kafka consumers, because losing business events is usually unacceptable and duplicates can be made harmless.

```mermaid title="Commit after processing: a crash repeats offset 100"
sequenceDiagram
    participant K as Kafka
    participant C as Consumer
    K->>C: poll returns offset 100
    C->>C: charge payment (succeeds)
    Note over C: crash before commit
    C->>K: restart, fetch from committed offset 100
    K->>C: offset 100 again
    C->>C: second charge unless the handler is idempotent
```

The program below simulates both orderings over a five-record log with a crash while handling offset 2, followed by a restart from the committed offset. It uses no Kafka library so you can run it as-is; the committed offset and the list of side effects play the roles of the group's offset and the database.

```java title="DeliveryDemo.java"
import java.util.*;

public class DeliveryDemo {
    // The "topic": offsets 0..4. Kafka keeps these whatever the consumer does.
    static final List<String> LOG = List.of("e0", "e1", "e2", "e3", "e4");

    static void run(String mode, int crashAtOffset) {
        long committed = 0;                 // the group's committed offset
        List<String> effects = new ArrayList<>();
        boolean crashed = false;

        // Two "lives" of the consumer: before and after the crash.
        for (int life = 1; life <= 2; life++) {
            for (long off = committed; off < LOG.size(); off++) {
                String rec = LOG.get((int) off);
                if (mode.equals("commit-then-process")) {
                    committed = off + 1;
                    if (!crashed && off == crashAtOffset) { crashed = true; break; }
                    effects.add(rec);
                } else { // process-then-commit
                    effects.add(rec);
                    if (!crashed && off == crashAtOffset) { crashed = true; break; }
                    committed = off + 1;
                }
            }
        }
        System.out.println(mode + " -> effects " + effects);
    }

    public static void main(String[] args) {
        run("commit-then-process", 2);
        run("process-then-commit", 2);
    }
}
```

```output
commit-then-process -> effects [e0, e1, e3, e4]
process-then-commit -> effects [e0, e1, e2, e2, e3, e4]
```

The only difference between the branches is the order of two lines, and it decides the outcome. Committing first loses `e2`; committing last applies `e2` twice. Neither is a bug in the simulation — they are the two possible behaviours of two non-atomic steps.

### Sources of duplicates

A crash between work and commit is the textbook case, but production duplicates come from several places:

- **Rebalances.** If a consumer takes longer than `max.poll.interval.ms` (default 5 minutes) between `poll()` calls, the group coordinator considers it dead and gives its partitions to another member. The new owner resumes from the last committed offset and re-processes whatever the slow consumer had finished but not committed. See [[c11-max-poll]].
- **Commit failures.** The database write succeeds, then `commitSync()` throws because the group rebalanced. The record comes back.
- **Consumer retries.** An error handler that retries a failed record re-runs any side effects that happened before the failure point.
- **Producer retries.** Without idempotence, a producer whose acknowledgement was lost resends, and the topic holds two copies. See the exactly-once section below.
- **Deliberate replays.** Resetting offsets to reprocess after a bug fix re-delivers everything since the reset point.

### Auto-commit is not simply one or the other

With `enable.auto.commit=true` (the plain Java client's default), the consumer commits periodically, every `auto.commit.interval.ms` (default 5000 ms). The commit happens inside `poll()` (and on `close()`) and covers the offsets returned by the *previous* `poll()`. So if you process every record synchronously before calling `poll()` again, auto-commit is at-least-once: a crash loses at most five seconds of commits and those records are re-delivered.

It turns into at-most-once the moment processing is asynchronous. If the loop hands records to an executor and immediately polls again, the next `poll()` commits offsets for work that may still be queued; a crash then skips it. "Auto-commit is at-least-once" and "auto-commit is at-most-once" are both heard in interviews; the accurate answer is that it depends on whether processing finishes before the next poll.

Spring for Apache Kafka (Spring Boot 3) disables the client's auto-commit by default and commits for you after the listener returns, using `AckMode.BATCH` unless you choose another mode. With `AckMode.MANUAL`, you acknowledge explicitly:

```java title="OrderListener.java (fragment of a Spring Boot 3 application)"
@KafkaListener(topics = "orders")
void onOrder(ConsumerRecord<String, OrderEvent> rec, Acknowledgment ack) {
    orderService.processIdempotent(rec.value()); // upsert keyed by orderId
    ack.acknowledge();                           // offset committed only after success
}
```

The comment on the first line matters as much as the acknowledgement. Committing after success guarantees no loss, but it is exactly what makes duplicates possible, so the handler has to tolerate them. That is the subject of [[c11-idempotent-consumers]] and of the effectively-once section below.

### Durability on the produce side

At-least-once also needs the record to survive on the broker. A producer with `acks=all`, a topic with replication factor 3 and `min.insync.replicas=2` means a send is acknowledged only once at least two replicas have it, so a single broker failure does not lose acknowledged data ([[c11-acks]], [[c11-isr]]). Producer retries then resend anything not acknowledged. Neither setting prevents duplicates at the consumer; they prevent loss before the consumer ever sees the record.

## Exactly-Once Concepts {#c11-exactly-once}

**Exactly-once semantics** means the *observable effect* is as if each message was processed once: no loss and no duplicate side effects. The key word is effect. Messages can still be physically delivered more than once — networks retry — but something makes the repeats invisible.

Over an unreliable network with crashing processes, you cannot guarantee a message is *delivered* exactly once; senders must retry to avoid loss, and retries can duplicate. What you can build is exactly-once *processing*, by one of the two ideas from the intuition section:

1. **Make the work and the progress marker atomic.** If the output and the committed offset are written in one transaction, a crash either keeps both or neither; on restart you redo the whole step from the old offset, and the half-done output is discarded.
2. **Make repetition harmless.** If processing the same message twice yields the same result as once (the operation is **idempotent**), at-least-once delivery produces exactly-once effects.

In Kafka these ideas appear as three layers that compose:

| Layer | What it prevents | Scope and limits |
|---|---|---|
| **Idempotent producer** | Duplicate records caused by producer retries | One producer session, per partition |
| **Transactions** (`transactional.id`) | Partial output and offset commits that disagree after a crash | Reads and writes inside one Kafka cluster |
| **`read_committed` consumers** | Reading output of aborted transactions | Consumers that opt in |
| **Application idempotency** | Duplicate side effects in databases and external services | Whatever your keys and constraints cover |

The first three are covered in the next section. The fourth is the only one that reaches outside Kafka, which is why it shows up in almost every real payment or order system.

Be precise about the claim. "Kafka supports exactly-once" is true for **consume–transform–produce pipelines where the input, output and offsets all live in Kafka** — Kafka Streams applications being the main example. It is not true for "consume from Kafka, write to PostgreSQL, call Stripe". A Kafka transaction cannot include a PostgreSQL commit or an HTTP call to a card gateway, so if the consumer crashes after the charge but before the Kafka transaction commits, the charge has happened and the transaction aborts. The record is re-processed and the card is charged again unless the charge itself is idempotent.

## Kafka Transactions / EOS {#c11-eos-transactions}

Kafka's **exactly-once semantics (EOS)** is built from the idempotent producer and transactions. This section explains what each does internally, because the limits only make sense once you know the mechanism.

### The idempotent producer

When a producer sends a batch and the acknowledgement is lost (the broker wrote it, but the response timed out), the producer retries and the broker would normally append the batch again. The **idempotent producer** prevents this. On start-up it obtains a **producer id (PID)** from the cluster and numbers every batch with a per-partition **sequence number**. The partition leader remembers the last sequence numbers per PID and discards a batch it has already written, while still acknowledging it.

Since Apache Kafka 3.0, `enable.idempotence=true` is the producer default (with `acks=all` and `retries` effectively unlimited, bounded by `delivery.timeout.ms`, default 120 s). It allows up to `max.in.flight.requests.per.connection=5` while still preserving order per partition ([[c11-max-in-flight]], [[c11-idempotent-producer]]). Its scope is narrow: it deduplicates retries *within one producer session*. If the application restarts and sends the same business event again, it gets a new PID and the broker sees a new record.

### Transactions

A **Kafka transaction** lets one producer write to several partitions — including the internal `__consumer_offsets` topic — so that all the writes become visible together or not at all. The pieces:

- **`transactional.id`** — a stable name you configure per producer instance (for example, per input partition or per application instance). It lets Kafka recognise the same logical producer across restarts.
- **Transaction coordinator** — a broker that owns the transaction's state, stored in the internal `__transaction_state` topic.
- **Control records** — markers the coordinator writes into every partition the transaction touched, saying COMMIT or ABORT.
- **Epoch and fencing** — each time a producer calls `initTransactions()` with a `transactional.id`, the coordinator bumps an epoch. An older instance with the same id (a **zombie**, for example a process that paused for a long GC and was replaced) gets a `ProducerFencedException` when it tries to write, so it cannot commit stale results.
- **`transaction.timeout.ms`** (producer default 60 s) — if a transaction is not committed within this time, the coordinator aborts it.

A consume–transform–produce loop with the plain Java client looks like this (fragment; consumer and producer construction omitted, consumer has `enable.auto.commit=false` and `isolation.level=read_committed`):

```java title="Transactional loop (fragment)"
producer.initTransactions();                       // registers transactional.id, fences zombies
while (running) {
    ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(500));
    if (records.isEmpty()) continue;
    producer.beginTransaction();
    try {
        Map<TopicPartition, OffsetAndMetadata> next = new HashMap<>();
        for (ConsumerRecord<String, String> r : records) {
            producer.send(new ProducerRecord<>("orders-enriched", r.key(), enrich(r.value())));
            next.put(new TopicPartition(r.topic(), r.partition()),
                     new OffsetAndMetadata(r.offset() + 1));
        }
        // The input offsets are committed inside the same transaction as the output.
        producer.sendOffsetsToTransaction(next, consumer.groupMetadata());
        producer.commitTransaction();
    } catch (ProducerFencedException e) {
        producer.close();                           // another instance owns this id now
        break;
    } catch (KafkaException e) {
        producer.abortTransaction();               // output discarded, offsets not moved
        resetToLastCommitted(consumer);            // re-read the batch (helper not shown)
    }
}
```

The essential line is `sendOffsetsToTransaction`. The consumer does not commit its own offsets; the producer writes them as part of the transaction. A crash anywhere before `commitTransaction()` completes leaves both the output records and the offset move uncommitted, so the batch is re-read and re-processed, and the earlier attempt's output is never visible to `read_committed` readers. That is idea 1 — atomic work plus progress marker — implemented inside the log.

```mermaid title="One transactional step"
sequenceDiagram
    participant App as App (producer + consumer)
    participant TC as Transaction coordinator
    participant Out as Output partitions
    participant Off as __consumer_offsets
    App->>TC: beginTransaction (partitions registered on first send)
    App->>Out: send output records (uncommitted)
    App->>Off: sendOffsetsToTransaction (uncommitted)
    App->>TC: commitTransaction
    TC->>Out: write COMMIT marker
    TC->>Off: write COMMIT marker
```

### What consumers see: isolation levels

Transactional records are written to the log immediately; the commit marker comes later. Consumers choose what to do with records whose transaction is still open:

- **`read_uncommitted`** (the default) returns every record, including those from transactions that later abort. A downstream consumer using the default can therefore see duplicates and aborted output, so the end-to-end guarantee is broken.
- **`read_committed`** returns only records from committed transactions (and non-transactional records). It reads up to the **last stable offset (LSO)** — the first offset belonging to a still-open transaction — and filters out aborted records. A long-running open transaction therefore delays `read_committed` consumers on that partition until it commits or times out.

### Kafka Streams

Writing that loop correctly by hand is fiddly; rebalances, fencing and state stores all have to line up. **Kafka Streams** does it for you with one setting, `processing.guarantee=exactly_once_v2` (available since Kafka 2.8 / 3.0; the older `exactly_once` mode was deprecated in 3.0 and removed in 4.0). State-store changelog writes, output records and input offsets are all committed in one transaction per commit interval. Apache Flink offers a comparable guarantee with its own checkpointing and a two-phase-commit Kafka sink. See [[c11-kafka-streams]].

### Costs and limits

- **Latency.** Output becomes visible to `read_committed` consumers only at commit time, so latency is at least the commit interval (Kafka Streams defaults `commit.interval.ms` to 100 ms under EOS).
- **Throughput.** Each commit adds coordinator round trips and markers in every touched partition; very small transactions are expensive. Benchmark rather than assume.
- **Single cluster.** Transactions cover one Kafka cluster. MirrorMaker replication to another cluster is a separate, at-least-once hop.
- **Nothing outside Kafka.** Database writes, HTTP calls and emails are not part of the transaction.
- **Mixed producers.** If non-transactional producers write to the same topic, those records have no transactional protection, so consumers can still see duplicates of them.

## Effectively-Once via Idempotent Consumers {#c11-effectively-once}

**Effectively-once** is the name for exactly-once *effects* achieved without Kafka transactions: deliver at-least-once, and make the consumer's side effects idempotent so duplicates change nothing. It is idea 2 from the intuition, and it is how most services that write to a database or call external APIs get exactly-once behaviour.

The recipe has three parts:

1. **At-least-once delivery.** Commit offsets only after the side effect succeeds (manual ack, or Spring's default after-listener commit).
2. **A stable deduplication key per message.** An id the producer assigns once and keeps on every retry and replay — an event UUID, or a business key such as `paymentId`. Not the Kafka offset: the same business event published twice has two offsets, and a replay to a rebuilt topic changes them.
3. **Record the key in the same transaction as the effect.** For a relational database: insert the key into a `processed_events` table with a unique constraint, and perform the business update, in one transaction. A duplicate fails the insert (or `ON CONFLICT DO NOTHING` inserts zero rows) and the handler skips the work.

```sql title="Dedup and effect in one PostgreSQL 16 transaction"
BEGIN;
INSERT INTO processed_events (event_id) VALUES ('pay-2')
ON CONFLICT (event_id) DO NOTHING;
-- The application checks the row count: 0 means already processed, so ROLLBACK and skip.
UPDATE accounts SET balance_cents = balance_cents + 250 WHERE id = 'alice';
COMMIT;
```

Because the key and the balance change commit together, a crash before `COMMIT` leaves neither, and the redelivered record applies both. A crash after `COMMIT` but before the Kafka offset commit leaves both, and the redelivered record finds the key and skips. Either way the balance moves once.

For an external service, the same idea needs the service's cooperation: payment APIs such as Stripe accept an **idempotency key** header and return the original result for a repeated key. You pass a key derived from the event, so a retried charge is recognised by the gateway rather than by your database.

Effectively-once also covers the producing side of a service. A service that updates its database and must publish an event cannot do both atomically (the dual-write problem); the **transactional outbox** writes the event to an outbox table in the same database transaction, and a relay publishes it at-least-once. Downstream consumers deduplicate by the event id. See [[c11-transactional-outbox]].

The full design — key choice, races between concurrent consumers, dedup-table retention, outbox markers — is taught in [[c11-idempotent-consumers]].

| | Kafka EOS transactions | Effectively-once (idempotent consumer) |
|---|---|---|
| Works for | Kafka → Kafka pipelines | Anything with a key and a constraint: databases, APIs |
| Duplicates delivered? | Hidden from `read_committed` readers | Yes, detected and skipped |
| Extra cost | Transaction overhead, `read_committed` latency | Dedup storage, key design |
| Typical home | Kafka Streams, Flink | Order, payment and inventory services |

## In real systems

- **Payments and orders** run at-least-once with idempotent handlers: a unique constraint on `payment_id` or a processed-events table, plus idempotency keys toward the card gateway. Kafka EOS alone would not stop a double charge, because the gateway is outside the transaction.
- **Stream processing** — enriching, joining and aggregating topics into other topics — uses Kafka Streams with `exactly_once_v2`, so aggregates such as "revenue per minute" are neither inflated nor missing after a crash.
- **Telemetry and logs** often accept at-most-once or at-least-once without dedup, because approximate counts are fine and dedup storage at millions of events per second is costly.
- **Observability** for each guarantee differs: at-most-once needs reconciliation counts, at-least-once needs a duplicate-skip counter and consumer-lag alerts, EOS pipelines need aborted-transaction metrics.

## Trade-offs and alternatives

| Choose | When | Cost |
|---|---|---|
| At-most-once | Loss is tolerable, duplicates are worse, volume is high | Silent loss; needs reconciliation to measure it |
| At-least-once without dedup | Duplicates are harmless or naturally idempotent (setting a status, overwriting a cache entry) | Duplicate work |
| At-least-once + idempotent consumer | Business events with external side effects | Dedup keys, same-transaction discipline |
| Kafka EOS transactions | Input, output and state all in Kafka | Latency, throughput, operational complexity |

A useful rule: start from at-least-once, ask whether the handler is naturally idempotent, add a dedup key if not, and reach for transactions only for Kafka-internal pipelines.

## Common mistakes

- **Committing before processing on a critical topic.** Orders silently disappear on every crash. Commit after the side effect.
- **Assuming at-least-once means "no duplicates".** It means the opposite: duplicates are expected. Design handlers for them and count them rather than trying to drive them to zero.
- **Believing `enable.idempotence=true` gives end-to-end exactly-once.** It only removes duplicates caused by producer retries in one session.
- **Believing Kafka transactions cover a database write.** They do not. Use an idempotent consumer or an outbox for anything outside Kafka.
- **Forgetting `isolation.level=read_committed` downstream.** Default consumers read aborted transactional records, undoing the guarantee.
- **Reusing one `transactional.id` across concurrently running instances, or generating a random one per start.** Sharing makes instances fence each other constantly; a random id per start defeats zombie fencing because Kafka cannot link the new instance to the old one.
- **Processing slower than `max.poll.interval.ms`.** The rebalance hands the partition away and the work is repeated by another consumer.

## Interview perspective

**"What is the difference between at-most-once and at-least-once in Kafka?"** Answer in terms of commit order: commit-then-process can skip a record on crash; process-then-commit can repeat one. Mention that Kafka still holds the skipped record — the loss is in the consumer's position.

**"What delivery guarantee does Kafka give by default?"** The producer has been idempotent with `acks=all` by default since Kafka 3.0. A consumer that processes synchronously and commits after processing (or uses auto-commit with synchronous processing) is at-least-once; asynchronous processing with auto-commit can be at-most-once. Strong answers state the dependency rather than one word.

**"Is exactly-once possible?"** Exactly-once *delivery* over a network is not; exactly-once *processing* is, either by making output and offsets atomic (Kafka transactions, within Kafka) or by making effects idempotent (everywhere else). Follow-ups probe zombies (`transactional.id` fencing), `read_committed` and the LSO, and why a card charge is not covered.

**"How would you avoid charging a customer twice?"** At-least-once consumption, a stable payment id, a unique constraint or dedup row in the same database transaction as the charge record, and an idempotency key on the gateway call. A strong signal is volunteering that offsets are the wrong dedup key.

## Practice

1. In `DeliveryDemo`, change the crash point to offset 4 and predict both outputs before running. Then add a third mode that commits only every two records and describe its worst case.
2. A consumer uses auto-commit and submits each record to an `ExecutorService`. Explain, step by step, how a crash can skip records.
3. Draw the sequence of a transactional consume–transform–produce step where the process crashes after `send` but before `commitTransaction`. What does a `read_committed` consumer of the output see? What does a `read_uncommitted` one see?
4. A Kafka Streams app with `exactly_once_v2` also calls an HTTP API inside a `foreach`. Which effects are exactly-once and which are not?
5. Design the dedup key for a `ShipmentCreated` event that may be republished by an outbox relay after a crash.

```quiz
Q: A consumer commits its offset immediately after `poll()` and then processes the records. It crashes halfway through the batch. What happens to the unprocessed records?
- [ ] Kafka redelivers them because they were never acknowledged
- [x] The group resumes after them, so they are not processed, although they still exist in the log
- [ ] Kafka deletes them because their offsets were committed
- [ ] They are processed twice
> The committed offset is the group's resume point, and it was already moved past the batch. Kafka does not track per-record acknowledgement, so nothing is redelivered; the records remain in the log until retention removes them, so an operator could reset the offset if the gap is noticed.
```

```quiz
Q: A service consumes `payments`, inserts a row into PostgreSQL and calls a card gateway, all inside a Kafka transaction with `sendOffsetsToTransaction`. What does the transaction guarantee?
- [ ] The card is charged exactly once
- [ ] The PostgreSQL insert and the offset commit are atomic
- [x] Only the Kafka writes (output records and offsets) are atomic; the insert and the charge can repeat on retry
- [ ] Nothing, because transactions require Kafka Streams
> Kafka transactions span partitions in one Kafka cluster only. A crash after the charge but before commit aborts the Kafka part, the record is re-read, and the charge runs again unless it uses an idempotency key. Transactions work with the plain producer and consumer clients too; Kafka Streams wraps them.
```

```quiz
Q: Why is the Kafka offset a poor deduplication key for an idempotent consumer?
- [ ] Offsets are not unique within a partition
- [x] The same business event can be published twice or replayed into another topic, producing different offsets
- [ ] Offsets are only available with auto-commit
- [ ] Offsets are reset on every rebalance
> An offset identifies a position in one partition, not a business event. A producer retry without idempotence, an outbox relay republishing after a crash, or a replay through a DLQ all create the same event at a new offset, which an offset-based check would treat as new.
```

## Quick revision {#quick-revision}

- At-most-once: commit then process; crash skips records (still in the log); no duplicates. For telemetry with reconciliation.
- At-least-once: process then commit; crash, rebalance, commit failure or retry repeats records; no loss. Standard for business events.
- Auto-commit commits the previous poll's offsets inside `poll()` every 5 s by default: at-least-once if processing is synchronous, possibly at-most-once if asynchronous.
- Exactly-once means exactly-once effect, built by atomic work + offset, or by idempotent effects.
- Idempotent producer (default since Kafka 3.0): PID + per-partition sequence numbers dedupe retries within a session.
- Transactions: `transactional.id`, coordinator, COMMIT/ABORT markers, epoch fencing of zombies, `sendOffsetsToTransaction`, `transaction.timeout.ms` (60 s).
- `read_committed` consumers read up to the LSO and skip aborted records; default `read_uncommitted` does not.
- Kafka Streams: `processing.guarantee=exactly_once_v2`.
- EOS stops at the edge of the Kafka cluster; databases and APIs need idempotent consumers (dedup key in same DB transaction, gateway idempotency keys) — effectively-once.

## Key takeaways {#key-takeaways}

- Delivery semantics are decided by the order of two non-atomic steps: doing the work and recording progress.
- At-most-once loses on crash, at-least-once duplicates on crash; choose by which failure your business can absorb.
- Exactly-once is about effects, not deliveries, and always comes from atomicity or idempotency.
- Kafka transactions make output records and consumer offsets atomic within one cluster, and need `read_committed` readers.
- Anything outside Kafka — a database row, a card charge — needs an idempotent consumer with a stable business key.
- Most production services run at-least-once plus idempotent consumers and call the result effectively-once.
