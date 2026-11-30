---
summary: An offset is a record's position in a Kafka partition, and a consumer group's committed offset is its bookmark in that partition. You will learn how positions and commits differ, how commit timing decides whether records are lost or duplicated, when to use automatic or manual and synchronous or asynchronous commits, where a new group starts reading, and how Kafka stores commits in `__consumer_offsets`.
difficulty: intermediate
minutes: 50
objectives:
  - Distinguish a record's offset, a consumer's position, a group's committed offset and the log-end offset
  - Predict whether a crash causes loss or duplication given when offsets are committed
  - Choose between auto commit, `commitSync` and `commitAsync`, and combine them correctly
  - Control where a group starts with `auto.offset.reset`, `seek` and `kafka-consumer-groups.sh --reset-offsets`
  - Explain how committed offsets are stored, retained and used to compute consumer lag
---

## Introduction

A Kafka partition is an append-only log. Every record written to it gets the next sequence number, starting at 0: the **offset**. The broker does not track which records a reader has handled; it keeps the log and serves whatever range is asked for. That design makes Kafka cheap to read from, and it means the *consumer side* has to remember how far it got.

Kafka helps by storing that bookmark for each consumer group: the **committed offset** for each partition. When a consumer restarts, or a partition moves to another member of the group, reading resumes from the committed offset. Almost every delivery guarantee you will hear about — at-most-once, at-least-once, exactly-once — comes down to *when* that bookmark is moved relative to *when* the work is done.

This lesson builds the vocabulary of offsets, then covers the four practical topics every Kafka consumer author must decide on: automatic or manual commits, synchronous or asynchronous commits, where a group starts reading, and how Kafka stores commits. It refers to the Java client in Kafka 3.x and 4.x.

## Before you start

- [[c11-distributed-commit-log]] — the append-only log, addressed by position.
- [[c11-consumers]] — the poll loop: `poll()` returns a batch, the code processes it, and repeats.
- [[c11-consumer-groups]] — offsets are committed per group, per partition; members share them.
- [[c11-rebalancing]] — partitions change owner, and the new owner starts at the committed offset.

## The intuition

Think of reading a long book with a bookmark you share with your housemates. The page numbers are offsets: they belong to the book and never change. Where your eyes are right now is your **position**. The bookmark is the **committed offset**: what anyone picking up the book will trust.

If you move the bookmark forward *before* you read the pages and then fall asleep, whoever picks up the book next skips pages nobody read — those are **lost**. If you read first and move the bookmark afterwards, but fall asleep before moving it, the next reader re-reads pages you already read — those are **duplicates**. There is no way to make "read the page" and "move the bookmark" one atomic act with ordinary tools, so you choose which failure you prefer. Kafka transactions can make them atomic for Kafka-to-Kafka pipelines ([[c11-eos-transactions]]); this lesson covers the ordinary case.

## The four numbers

For one partition, four numbers matter:

| Term | Meaning | Who holds it |
|---|---|---|
| Record offset | The position of one record in the partition | The record, forever |
| Log-end offset (LEO) | The offset the *next* produced record will get | The partition leader |
| Position | The offset of the next record this consumer will fetch | The consumer, in memory |
| Committed offset | The offset the group will resume from | Kafka, in `__consumer_offsets` |

Two conventions trip people up. First, the committed offset is the offset of the **next record to read**, not the last one processed. After processing offset 41 you commit 42. Second, the oldest offset available is not necessarily 0: retention deletes old segments and moves the **log-start offset** forward, so a partition might contain offsets 1,250,000 to 1,900,000.

There is also the **high watermark**: the highest offset replicated to all in-sync replicas. Consumers can read only up to it. And a consumer with `isolation.level=read_committed` reads only up to the **last stable offset**, which excludes records from open transactions. For simple, non-transactional topics with healthy replicas these all sit close to the LEO.

**Consumer lag** for a partition is the log-end offset minus the group's committed offset: how many records the group has still to process. `kafka-consumer-groups.sh --describe` prints it per partition, and it is the single most useful health signal for a consumer ([[c11-consumer-lag]]).

```mermaid title="One partition, one group"
flowchart LR
  A["log-start 100"] --> B["...committed 140..."] --> C["...position 150..."] --> D["log-end 180"]
```

Here the group has committed 140 (records 100–139 done), the consumer has fetched up to 149, and 30 records have not yet been fetched. Lag reported by tools is 180 − 140 = 40.

## Why commit timing matters

The program below simulates one partition of five records and a consumer that crashes once, in the middle of handling the record at offset 2. It then restarts from the committed offset. The only difference between the two runs is whether the consumer commits before or after doing the work.

```java title="CommitDemo.java"
import java.util.*;

public class CommitDemo {
    static final List<String> LOG = List.of("o-100", "o-101", "o-102", "o-103", "o-104");

    // Runs one consumer "life". The process dies after the FIRST of the two steps
    // (process, commit) for the record at crashAt. Returns the committed offset.
    static int life(boolean commitFirst, int committed, int crashAt, List<String> effects) {
        for (int pos = committed; pos < LOG.size(); pos++) {
            if (commitFirst) committed = pos + 1;   // committed offset = next record to read
            else effects.add(LOG.get(pos));
            if (pos == crashAt) return committed;  // crash between the two steps
            if (commitFirst) effects.add(LOG.get(pos));
            else committed = pos + 1;
        }
        return committed;
    }

    static void demo(String name, boolean commitFirst) {
        List<String> effects = new ArrayList<>();
        int committed = life(commitFirst, 0, 2, effects);
        System.out.println(name + ": crashed, committed offset = " + committed);
        life(commitFirst, committed, -1, effects);          // restart, no crash
        System.out.println(name + ": side effects = " + effects);
    }

    public static void main(String[] args) {
        demo("process-then-commit", false);
        demo("commit-then-process", true);
    }
}
```

```output
process-then-commit: crashed, committed offset = 2
process-then-commit: side effects = [o-100, o-101, o-102, o-102, o-103, o-104]
commit-then-process: crashed, committed offset = 3
commit-then-process: side effects = [o-100, o-101, o-103, o-104]
```

Processing first, then committing, crashes after `o-102`'s side effect but before its commit. The bookmark still says 2, so the restart handles `o-102` again: a **duplicate**, which is **at-least-once** delivery. Committing first, then processing, has already moved the bookmark to 3 when the crash happens. The restart begins at `o-103`, and `o-102` is never handled: **loss**, which is **at-most-once** delivery.

Most systems choose at-least-once and make processing idempotent so that a duplicate is harmless — for example, an upsert keyed on order id instead of an insert. [[c11-at-most-once]] and [[c11-at-least-once]] cover the semantics; the rest of this lesson covers the mechanics of committing.

## Auto vs Manual Commit {#c11-auto-vs-manual-commit}

**Auto commit** means the Kafka consumer client commits offsets for you on a timer. **Manual commit** means your code calls `commitSync` or `commitAsync` at points it chooses, usually after records have been fully processed. The setting that chooses between them is `enable.auto.commit`, which defaults to `true` in the plain Java client.

### How auto commit really works

With `enable.auto.commit=true`, the client commits at most every `auto.commit.interval.ms` (default 5,000 ms). The commit is not done by a background thread at arbitrary moments. It happens **inside `poll()`** (and in `close()`): when you call `poll()` and the interval has passed, the client first commits the position reached by the records returned from previous polls, then fetches more.

That detail determines the guarantee. In the standard loop, you process every record of a batch before calling `poll()` again. By the time the next `poll()` commits, everything from the previous batch has been handled. A crash loses at most the records processed since the last commit, and they are re-delivered: **at-least-once**, with up to about five seconds of duplicates.

```java title="Safe use of auto commit"
// enable.auto.commit=true
while (true) {
    ConsumerRecords<String, String> batch = consumer.poll(Duration.ofMillis(500));
    for (ConsumerRecord<String, String> r : batch) {
        handle(r);        // finished before the next poll(), so the next commit is safe
    }
}
```

The guarantee breaks as soon as processing leaves the polling thread. If the loop hands records to an executor and immediately polls again, the next `poll()` commits offsets for records that may still be in a queue. A crash then loses them: **at-most-once by accident**. The same happens if you buffer records in memory to write in large batches later.

### Manual commit

With `enable.auto.commit=false`, nothing is committed until you say so. You choose the granularity:

- **Per batch** — process the whole batch, then call `commitSync()` with no arguments, which commits the positions returned by the last `poll()` for all assigned partitions.
- **Per record or per partition** — pass an explicit map of `TopicPartition` to `OffsetAndMetadata(offset + 1)`. This is how you commit after each database transaction, or after a downstream acknowledgement.

```java title="Manual per-batch commit"
// enable.auto.commit=false
while (true) {
    ConsumerRecords<String, String> batch = consumer.poll(Duration.ofMillis(500));
    for (ConsumerRecord<String, String> r : batch) {
        handle(r);
    }
    if (!batch.isEmpty()) consumer.commitSync();   // only after all of them succeeded
}
```

If `handle` throws halfway through a batch, the loop exits without committing, and the restart re-reads from the last committed offset. That is still at-least-once, but now under your control: you decide what "done" means, which matters when "done" includes an asynchronous write or a call to another service.

### Spring for Apache Kafka

Spring sets `enable.auto.commit=false` on the consumers it creates (since Spring Kafka 2.3) and commits on your behalf according to the container's `AckMode`. The default, `BATCH`, commits after all records returned by a poll have been passed to the listener. `RECORD` commits after each record; `MANUAL` and `MANUAL_IMMEDIATE` give the listener an `Acknowledgment` parameter to call `acknowledge()` on. So a Spring listener is at-least-once by default even though the Kafka auto-commit flag is off.

| Approach | Commits when | Typical guarantee | Use when |
|---|---|---|---|
| Auto commit | Inside `poll()` every 5 s | At-least-once if processing is synchronous | Simple consumers, duplicates tolerated |
| Manual per batch | After the batch is processed | At-least-once | Most services |
| Manual per record | After each record | At-least-once, smallest duplicate window | Expensive, non-idempotent side effects |
| Commit before processing | Before work starts | At-most-once | Metrics or logs where loss beats duplication |

## commitSync vs commitAsync {#c11-commit-sync-async}

**`commitSync`** sends an offset commit to the group coordinator and blocks until the coordinator confirms it, retrying recoverable errors. **`commitAsync`** sends the commit and returns immediately; the result is reported later to an optional callback, and failed commits are not retried. Both write the same kind of record to `__consumer_offsets`; they differ in latency and in how failures are handled.

### commitSync

`commitSync()` and `commitSync(Map<TopicPartition, OffsetAndMetadata>)` block the polling thread for a round trip to the coordinator, typically a few milliseconds on a healthy cluster. They retry retriable errors such as a coordinator move, until the commit succeeds or the timeout expires — `default.api.timeout.ms`, 60 seconds by default, or a `Duration` you pass. Non-retriable errors are thrown: most importantly `CommitFailedException`, which means the group has rebalanced and this consumer no longer owns the partitions it is committing for (its generation is stale). There is no point retrying that one; the new owner will re-process from the previous commit.

The cost is throughput. If you commit synchronously after every record and each commit takes 5 ms, you cannot exceed 200 records per second per consumer, whatever the processing speed.

### commitAsync

`commitAsync` puts the request on the wire and returns. When the coordinator answers, the client calls your `OffsetCommitCallback` on the polling thread during a later `poll()` (or `commitSync`/`close`).

```java title="Async commit with a callback"
consumer.commitAsync((offsets, exception) -> {
    if (exception != null) {
        // Log only. A later commit (with higher offsets) will supersede this one.
        log.warn("commit failed for {}", offsets, exception);
    }
});
```

Why no automatic retry? Because of ordering. Suppose commit A (offset 2,000) fails with a transient error and commit B (offset 3,000) is sent and succeeds. If the client retried A afterwards and A succeeded, the committed offset would go *backwards* to 2,000, and a restart would re-process 1,000 records. If you write your own retry, compare against a sequence number and retry only if no newer commit has been sent since.

### Combining them: the standard pattern

The usual production pattern uses both: fast asynchronous commits in the steady state, where an occasional failed commit does not matter because the next one will cover it, and one synchronous commit at the points where there will be no "next one" — before closing and when partitions are revoked.

```java title="Async in the loop, sync at the edges"
try {
    while (running) {
        ConsumerRecords<String, String> batch = consumer.poll(Duration.ofMillis(500));
        for (ConsumerRecord<String, String> r : batch) handle(r);
        consumer.commitAsync();                 // cheap; the next one covers a failure
    }
} finally {
    try {
        consumer.commitSync();                  // last chance: block until it lands
    } finally {
        consumer.close();
    }
}
```

The same reasoning applies in `onPartitionsRevoked`, shown in [[c11-rebalancing]]: once you lose a partition you cannot commit for it again, so that commit must be synchronous.

| | `commitSync` | `commitAsync` |
|---|---|---|
| Blocks the poll thread | Yes, one round trip | No |
| Retries | Retriable errors, up to the timeout | Never |
| Error reporting | Throws | Callback |
| Use for | Shutdown, revocation, low-volume consumers | Steady-state commits |

## earliest / latest / specific Offset {#c11-from-beginning}

Where a consumer starts reading a partition depends on whether its group has a committed offset there. If it does, the consumer resumes from it. If it does not — a brand-new group, or a commit that has expired or points to deleted data — the consumer falls back to the **`auto.offset.reset`** policy. And at any time, code or an operator can move the position explicitly to the earliest, latest, a specific offset or a timestamp.

### auto.offset.reset

The policy has three values:

- **`latest`** (the default) — start at the log-end offset, reading only records produced from now on.
- **`earliest`** — start at the log-start offset, the oldest record still retained.
- **`none`** — throw `NoOffsetForPartitionException`, forcing the application to decide.

The policy is used **only when there is no valid committed offset**. This is the most misunderstood setting in Kafka. Changing `auto.offset.reset` to `earliest` on an existing group with commits does nothing; the group continues from its commits. To re-read from the start you must either reset the group's offsets or use a new group id.

"No valid committed offset" also covers one surprise case: if the committed offset is older than the log-start offset because retention deleted those segments while the group was down, the fetch fails with an out-of-range error and the consumer applies the policy. With `latest`, a group that was down longer than the retention period silently skips everything in between. Alerting on lag catches this before it happens.

The command-line consumer exposes the same choice as `--from-beginning`, which sets `auto.offset.reset=earliest` for its group (by default a fresh, randomly named group, so it always starts at the beginning).

### Seeking in code

The consumer can move its position on assigned partitions at any time:

```java title="Seeking"
consumer.seekToBeginning(consumer.assignment());          // oldest retained records
consumer.seekToEnd(consumer.assignment());                // only new records
consumer.seek(new TopicPartition("orders", 3), 1_250_000); // one exact offset

// By time: find the first offset at or after a timestamp, per partition.
long since = Instant.now().minus(Duration.ofHours(24)).toEpochMilli();
Map<TopicPartition, Long> query = new HashMap<>();
consumer.assignment().forEach(tp -> query.put(tp, since));
consumer.offsetsForTimes(query).forEach((tp, ot) -> {
    if (ot != null) consumer.seek(tp, ot.offset());   // null: no record that new
});
```

Seeking only changes the in-memory position; it takes effect on the next `poll()` and becomes durable once you commit. It can only be applied to partitions this consumer currently owns, which with `subscribe()` means calling it after the assignment exists — typically in `onPartitionsAssigned`.

### Resetting a group from the command line

Operators reset a whole group with `kafka-consumer-groups.sh`. The group must have no active members, so stop the application first. Always run with `--dry-run` before `--execute`; the dry run prints the new offsets per partition.

```bash title="Replay the last 24 hours"
kafka-consumer-groups.sh --bootstrap-server localhost:9092 \
  --group fulfillment-service --topic orders \
  --reset-offsets --by-duration PT24H --dry-run

# Then the same command with --execute instead of --dry-run.
```

The other targets are `--to-earliest`, `--to-latest`, `--to-offset <n>`, `--to-datetime 2026-11-29T00:00:00.000`, `--shift-by <±n>` and `--to-current`. Replaying production history re-runs side effects, so it is safe only when the consumer is idempotent.

> [!WARNING] Reset scope
> Without `--topic`, `--all-topics` applies to every topic the group has committed for. Resetting a large group to earliest by mistake can trigger days of reprocessing. Use the dry run and scope by topic.

## __consumer_offsets {#c11-offset-storage}

**`__consumer_offsets`** is the internal Kafka topic in which consumer groups' committed offsets (and their membership metadata) are stored. Committing an offset is, physically, producing a small record to this topic. It replaced the original ZooKeeper-based storage in Kafka 0.9, because writing to a replicated log scales far better than writing to ZooKeeper nodes.

### Layout

The topic is created automatically with `offsets.topic.num.partitions` partitions (default 50) and `offsets.topic.replication.factor` replicas (default 3). Each group maps to one partition by hashing its `group.id` modulo the partition count, and the broker that leads that partition is the group's **coordinator**: it handles that group's commits, offset fetches and membership.

Each commit record has a **key** of (group id, topic, partition) and a **value** containing the committed offset, an optional metadata string, the leader epoch and a commit timestamp. The topic uses `cleanup.policy=compact`, so log compaction eventually keeps only the latest record per key — the current committed offset for each group-partition — and the topic stays small regardless of how often groups commit ([[c11-compaction]]).

The coordinator also caches the latest offsets in memory. Fetching a committed offset (when a consumer is assigned a partition) is served from that cache. When coordinatorship moves to another broker after a failure, the new coordinator loads the partition to rebuild the cache, during which offset fetches for those groups briefly wait.

### Retention of committed offsets

Committed offsets do not live forever. `offsets.retention.minutes` (default 10,080, i.e. 7 days, since Kafka 2.0) controls expiry, and since Kafka 2.1 (KIP-211) the clock for a group starts only when the group becomes **empty** — no active members. An active group's offsets never expire. A group that has been shut down for more than seven days loses its offsets, and when it next starts it falls back to `auto.offset.reset`. Teams that pause a consumer for a long holiday, with `latest`, can come back to find the backlog skipped.

### Using it, and not using it

You never read or write `__consumer_offsets` directly. Use the consumer's `committed()` method, the Admin client's `listConsumerGroupOffsets` and `alterConsumerGroupOffsets`, or `kafka-consumer-groups.sh`. Those go through the coordinator, which validates group membership and generation.

Some applications store offsets outside Kafka instead, in the same database transaction as their results: write the result rows and the offset in one transaction, and on assignment `seek()` to the offset read from the database. That gives exactly-once *effects* for a database sink without Kafka transactions, at the cost of more code. Kafka Connect sink connectors and Kafka Streams have their own well-tested approaches to the same problem.

## In real systems

A typical Spring Boot consumer uses the default `BATCH` ack mode, an idempotent handler keyed on a business id, and a dashboard of lag per partition. Teams agree a **replay runbook**: stop the group, reset with `--dry-run`, check the counts, execute, start, watch lag drain. New services backfill history by starting under a new group id with `auto.offset.reset=earliest`.

Lag alerts are usually based on time as well as count: "the oldest unprocessed record is more than five minutes old" is more meaningful than "lag above 10,000" for a topic whose volume varies through the day. [[c11-consumer-lag-alerting]] covers this.

## Trade-offs and alternatives

Offset commits are cheap, simple and replayable, but they are separate from your side effects, so they give at-least-once or at-most-once, not exactly-once. Frequent commits shrink the duplicate window and cost throughput; infrequent commits do the reverse. Storing offsets with your results removes the gap for one sink at the cost of custom code. Kafka transactions ([[c11-eos-transactions]]) make read-process-write within Kafka atomic.

## Common mistakes

> [!MISTAKE] Committing the processed offset instead of the next one
> Committing `record.offset()` instead of `record.offset() + 1` re-delivers the last record of every partition on each restart. Always commit the next offset to read.

**Setting `auto.offset.reset=earliest` to replay an existing group.** It has no effect while commits exist. Reset the group's offsets or use a new group.

**Auto commit with asynchronous processing.** If records leave the polling thread, auto commit can commit work that has not happened. Switch to manual commits after the work completes.

**Retrying `commitAsync` blindly.** A late retry can move the committed offset backwards. Retry only if no newer commit has been sent.

**Forgetting the final commit.** Closing without `commitSync` after a series of async commits can lose the last few seconds of progress and cause duplicates on the next start.

## Interview perspective

**"How does a Kafka consumer resume after a restart?"** From the group's committed offset per partition, stored in `__consumer_offsets` via the coordinator; if none exists, `auto.offset.reset` applies.

**"Auto or manual commit?"** Explain that auto commit runs inside `poll()`, so it is at-least-once for synchronous processing and unsafe once processing is asynchronous; manual commit after processing is the controlled choice.

**"Replay the last 24 hours safely?"** Stop the group, `--reset-offsets --by-duration PT24H --dry-run`, then execute; require idempotent consumers; watch lag. Or use a separate group to avoid disturbing production.

**Follow-up: "Why doesn't `commitAsync` retry?"** Because a retried old commit could overwrite a newer one.

## Practice

1. A partition has log-start offset 500 and log-end offset 2,000. A group has committed 1,200. What is the lag? Which offset will a new group read first with `earliest`, and with `latest`?
2. Change `CommitDemo` so the consumer crashes at offset 4 instead of 2. Predict both outputs before running it.
3. A service hands records to a 16-thread pool and uses default auto commit. Describe a crash that loses a record, then redesign the commit strategy.
4. Write the `kafka-consumer-groups.sh` commands to move a group on topic `payments` back to the first record after `2026-11-29T00:00:00.000`.

```quiz
Q: A consumer finishes processing the record at offset 41 in partition 0. What offset should it commit?
- [ ] 41
- [x] 42
- [ ] 40
> The committed offset means "the next record to read". Committing 41 would cause record 41 to be read again after a restart or rebalance. 40 would re-deliver two records.
```

```quiz
Q: An existing group with committed offsets is restarted with `auto.offset.reset=earliest`. Where does it start?
- [ ] At the oldest retained record
- [x] At its committed offsets
- [ ] At the log-end offset
> `auto.offset.reset` is only consulted when no valid committed offset exists for a partition. With commits present the group resumes from them. To replay, reset the group's offsets or use a new group id.
```

```quiz
Q: Why does the standard pattern use `commitAsync` in the loop but `commitSync` before closing?
- [ ] `commitAsync` writes to a different topic than `commitSync`
- [x] A failed async commit in the loop is superseded by the next one, but at shutdown there is no next commit
- [ ] `commitSync` is faster at shutdown
> Both write to `__consumer_offsets`. In the loop, losing one async commit costs nothing because a later commit carries higher offsets. Before closing, or on revocation, there will be no later commit, so the code must block until this one succeeds.
```

## Quick revision {#quick-revision}

- Offset = position in a partition. Committed offset = the group's bookmark = next record to read (`offset + 1`).
- Lag = log-end offset − committed offset. Log-start offset moves forward with retention.
- Process then commit → at-least-once (duplicates). Commit then process → at-most-once (loss).
- `enable.auto.commit=true` (default), every `auto.commit.interval.ms` (5 s), executed inside `poll()`; safe only for synchronous processing.
- Spring Kafka disables Kafka auto commit and commits per `AckMode` (default `BATCH`).
- `commitSync`: blocks, retries retriable errors up to `default.api.timeout.ms`, throws `CommitFailedException` after a rebalance. `commitAsync`: no retry, callback; retrying could move offsets backwards.
- Pattern: async in the loop, sync in `finally` and `onPartitionsRevoked`.
- `auto.offset.reset` = `latest` (default) / `earliest` / `none`; used only without a valid commit (incl. out-of-range).
- `seek`, `seekToBeginning`, `seekToEnd`, `offsetsForTimes`; CLI `--reset-offsets` with `--dry-run`, group must be inactive.
- `__consumer_offsets`: 50 partitions, RF 3, compacted, key (group, topic, partition); coordinator = leader of hash(group.id) partition.
- Offsets of empty groups expire after `offsets.retention.minutes` (7 days).

## Key takeaways {#key-takeaways}

- Kafka stores data; consumers own their progress as committed offsets, one per group per partition.
- Whether a crash loses or duplicates records depends only on whether you commit before or after the work.
- Auto commit is at-least-once only while processing stays on the polling thread; otherwise commit manually.
- Use asynchronous commits for throughput and a synchronous commit wherever no later commit will follow.
- `auto.offset.reset` decides the start only for groups without valid commits; resetting a group is an explicit, dry-run-first operation.
- Commits are records in the compacted `__consumer_offsets` topic, and they expire seven days after a group becomes empty.
