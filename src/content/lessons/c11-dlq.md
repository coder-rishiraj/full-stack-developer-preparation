---
summary: A dead-letter queue is where messages go when they cannot be processed after retries, so one bad record does not stop a whole partition. This lesson explains how dead-letter topics work in Kafka, what to record with each failed message, how to commit safely, how to monitor the DLQ, and how to inspect and replay dead letters once the cause is fixed.
difficulty: intermediate
minutes: 40
objectives:
  - Explain why a consumer needs a dead-letter topic and what happens to a partition without one
  - Configure retry-then-dead-letter routing and explain when the main offset may be committed
  - Choose the metadata a dead letter must carry for diagnosis and replay
  - Design monitoring and ownership so dead letters are not silently forgotten
  - Plan a safe replay of dead letters, including idempotency and ordering concerns
---

## Introduction

A consumer reads records from a partition in order. If one record cannot be processed — its JSON is truncated, it references a product that does not exist, a new producer version sends a field your code rejects — the consumer has three choices. It can retry forever, and every record behind the bad one waits: lag climbs, alerts fire, the business stops. It can log the error and skip, and the record is effectively lost. Or it can move the record aside, somewhere safe, and carry on.

A **dead-letter queue (DLQ)** is that "somewhere safe": a destination for messages that failed processing after the retry policy gave up. In Kafka, it is an ordinary topic — often called a **dead-letter topic (DLT)**, such as `orders.DLT` — to which the consumer publishes the failed record along with information about why it failed. Healthy records keep flowing; failed ones wait for a human or a tool to inspect, fix and replay them.

Kafka itself has no built-in DLQ for consumers. The pattern is implemented by the consumer application (Spring's `DeadLetterPublishingRecoverer`) or by frameworks such as Kafka Connect, which has an `errors.deadletterqueue.topic.name` setting for sink connectors.

## Before you start

- [[c11-retries]] — the retry policy that runs before a record is dead-lettered, and retryable versus permanent errors.
- [[c11-idempotent-consumers]] — replays deliver records again, so handlers must tolerate repeats.
- [[c11-offsets]] — what committing the main topic's offset means.
- [[c11-ordering]] — dead-lettering removes a record from its partition's order.

## The intuition

A post office sorting machine cannot read an address on one envelope. Stopping the machine until someone deciphers it would halt all mail. Throwing the envelope away loses it. So the machine drops it into a "dead letter office" tray with a note — which machine, when, what was wrong — and keeps sorting. Later, a clerk works through the tray, fixes what can be fixed, and puts those letters back into the stream.

The analogy holds for the essentials: isolate, annotate, continue, repair later. It stops where Kafka differs: a dead-letter topic is not a special tray with its own rules. It is a normal topic with retention, partitions and access controls, and nothing reads it unless you build something that does.

## How dead-lettering works

```mermaid title="Retry, then dead-letter"
flowchart LR
    M["orders topic"] --> C["consumer"]
    C -->|success| OK["commit offset"]
    C -->|"fails after retries"| P["publish to orders.DLT with headers"]
    P --> OK
    D["orders.DLT"] --> T["inspect and replay tool"]
    T -->|"after fix"| M
    P -.-> D
```

The sequence for one failed record:

1. The handler throws. The retry policy re-attempts it (blocking or via retry topics) for transient errors; permanent errors skip straight to step 2.
2. The **recoverer** publishes the record — original key, value and headers — to the dead-letter topic, adding headers that describe the failure.
3. Only after the dead-letter publish is acknowledged does the consumer commit the main topic's offset past the record.
4. The next record in the partition is processed.

The order of steps 2 and 3 matters. If the offset were committed first and the DLT publish then failed, the record would be gone from both places. Spring's `DeadLetterPublishingRecoverer` waits for the send to complete (with a timeout) and throws if it fails, so the error handler does not commit and the record is redelivered. A DLT publish is at-least-once: a crash after publishing but before the commit produces a second dead letter for the same record, which is harmless for inspection and handled by idempotent replay.

### Spring configuration

```java title="KafkaDltConfig.java (fragment of a Spring Boot 3 application)"
@Bean
DefaultErrorHandler errorHandler(KafkaTemplate<Object, Object> template) {
    var recoverer = new DeadLetterPublishingRecoverer(template);
    // 3 retries, 1 s apart, then publish to orders.DLT (same partition number)
    var handler = new DefaultErrorHandler(recoverer, new FixedBackOff(1_000L, 3));
    handler.addNotRetryableExceptions(InvalidOrderException.class);
    return handler;
}
```

By default the recoverer sends to a topic named after the original with a `.DLT` suffix, **to the same partition number** as the original record. The DLT therefore needs at least as many partitions as the source topic, or you must supply a destination resolver (a `BiFunction` from record and exception to a `TopicPartition`; a negative partition lets the producer choose). Non-blocking retries via `@RetryableTopic` use a `-dlt` suffix instead and support a `@DltHandler` method. See [[c11-retries]] for both.

The recoverer adds headers to each dead letter, including:

| Header | Content |
|---|---|
| `kafka_dlt-original-topic`, `-partition`, `-offset` | Where the record came from |
| `kafka_dlt-original-timestamp` | When it was originally produced |
| `kafka_dlt-original-consumer-group` | Which group failed to process it |
| `kafka_dlt-exception-fqcn`, `-message`, `-stacktrace` | Why it failed |

These headers answer the first questions anyone investigating asks — which record, from where, and what broke — without access to the consumer's logs.

### A runnable model

The program below models the flow without a broker: three records arrive, one has a quantity a buggy parser rejects, and the dead letter carries headers like Spring's. Then the "fix" is deployed and the dead letters replayed.

```java title="DlqDemo.java"
import java.util.*;

public class DlqDemo {
    record Rec(String topic, int partition, long offset, String value) {}
    record DeadLetter(Rec original, Map<String, String> headers) {}

    static final List<DeadLetter> dlt = new ArrayList<>();
    static final List<String> saved = new ArrayList<>();
    static boolean bugFixed = false;

    static void process(Rec r) {
        // The bug: quantities written as "3.0" by a new producer version are rejected.
        if (!bugFixed && r.value().contains(".")) {
            throw new NumberFormatException("For input string: \"" + r.value() + "\"");
        }
        saved.add(r.value());
    }

    static void consume(Rec r) {
        try {
            process(r);
        } catch (RuntimeException e) {
            var h = new LinkedHashMap<String, String>();
            h.put("dlt-original-topic", r.topic());
            h.put("dlt-original-partition", String.valueOf(r.partition()));
            h.put("dlt-original-offset", String.valueOf(r.offset()));
            h.put("dlt-exception-fqcn", e.getClass().getName());
            dlt.add(new DeadLetter(r, h));
        }
        // Either way the main partition moves on: commit offset + 1 here.
    }

    public static void main(String[] args) {
        String[] values = {"2", "3.0", "5"};
        for (int i = 0; i < values.length; i++) {
            consume(new Rec("orders", 0, 40 + i, values[i]));
        }
        System.out.println("saved: " + saved);
        System.out.println("DLT size: " + dlt.size());
        dlt.forEach(d -> System.out.println("  " + d.original().value() + " " + d.headers()));

        bugFixed = true;   // deploy the fix, then replay
        var toReplay = new ArrayList<>(dlt);
        dlt.clear();
        toReplay.forEach(d -> consume(d.original()));
        System.out.println("after replay saved: " + saved + ", DLT size: " + dlt.size());
    }
}
```

```output
saved: [2, 5]
DLT size: 1
  3.0 {dlt-original-topic=orders, dlt-original-partition=0, dlt-original-offset=41, dlt-exception-fqcn=java.lang.NumberFormatException}
after replay saved: [2, 5, 3.0], DLT size: 0
```

Record `5` is saved even though `3.0` before it failed — the partition kept moving. The dead letter records exactly where `3.0` came from. After the fix, the replay saves it; note it now lands *after* `5`, which is the ordering cost discussed below.

### What to dead-letter

A DLQ is for records that will not succeed without a change: malformed payloads, schema mismatches, business-rule violations, bugs in the handler. Transient infrastructure errors — a database failover, a gateway timeout — should be retried first with backoff; dead-lettering them on the first failure fills the DLQ with records that would have succeeded a minute later. Classify exceptions explicitly and document the classification per consumer.

Deserialization failures are a special case: the consumer cannot even turn the bytes into an object. With Spring's `ErrorHandlingDeserializer`, the raw bytes reach the error handler, and the recoverer publishes them unchanged to the DLT, which is what you want — a dead letter should preserve the original bytes, not a re-serialized interpretation of them.

### Monitoring and ownership

A DLQ that nobody watches converts a loud failure (stuck partition) into a silent one (lost business events). Treat the DLT as an alerting source:

- **Rate of dead letters** per topic and exception type; a spike usually means a bad deploy upstream or schema drift.
- **Age of the oldest unresolved dead letter**, so a single failure does not sit for weeks.
- **Retention** on the DLT long enough for the team's response time — often longer than the main topic's.
- **An owner and a runbook**: who triages, how to classify, how to replay.

## DLQ Inspection & Replay {#c11-dlq-replay}

**Replay** means taking dead letters and feeding them back for processing once their cause has been fixed. **Inspection** is the step before: reading the dead letters to understand what failed and deciding what to do with each. Together they are what turns a DLQ from a graveyard into a recovery mechanism.

### Inspecting dead letters

Start by grouping dead letters by exception type and original topic using the headers. A thousand dead letters with the same `NumberFormatException` after Tuesday's deploy are one bug; three unrelated failures are three investigations. Tools range from the console consumer (`kafka-console-consumer.sh --topic orders.DLT --property print.headers=true --from-beginning`) to cluster UIs and small internal admin services that display dead letters, their headers and payloads. Remember dead letters may contain personal data; access to the DLT needs the same controls as the source topic.

Each group ends in one of three decisions:

| Cause | Action |
|---|---|
| Bug in the consumer | Deploy the fix, then replay the records unchanged |
| Bad data from a producer | Fix the producer; correct the records (new events) or discard with a recorded reason |
| Record is genuinely invalid or obsolete | Discard, and record why (audit) |

### Replaying

A replay tool reads selected dead letters and republishes them. Common designs:

- **Republish to the original topic** (from the `original-topic` header). Simple, and the fixed consumer processes them like any other record. The replayed record gets a new offset and goes to the partition chosen by its key — the same partition as before if the key and partition count are unchanged.
- **Publish to a dedicated replay topic** consumed by the same handler. Keeps replay traffic separate and lets you throttle it.
- **Process directly** from the DLT with a one-off consumer that calls the handler.

A replay tool reads the DLT with its own consumer group so its progress is tracked, can filter by header (only `NumberFormatException`, only records from a time window), and should support a dry run that reports what it would replay.

### Replay safety

**Idempotency is mandatory.** A replay can deliver a record that was in fact partly processed, and dead letters themselves can be duplicated (the at-least-once DLT publish). The consumer must deduplicate on a stable business or event id, never on the offset — the replayed record has a new one. See [[c11-dedupe-keys]].

**Ordering is not restored.** A dead-lettered `OrderCreated` replayed after `OrderShipped` for the same order arrives out of order. Handlers must either tolerate it (version checks, state guards) or the replay must be coordinated — for example, dead-lettering later events for a key whose earlier event is already in the DLT, then replaying them together in their original order.

**Replay loops.** If the fix is incomplete, the replayed record fails again and lands back in the DLT. Count replay attempts in a header and stop at a limit, so a record does not cycle forever between topic and DLT.

**Volume.** Replaying a million dead letters at full speed can overload the downstream services that caused the failure in the first place. Throttle replays and watch consumer lag.

**Staleness.** Some events lose meaning with time — a price update from last week, a one-time code. Decide per event type whether old dead letters should be replayed at all.

## In real systems

- Every production consumer of externally produced data has a DLT and a dashboard showing its rate and oldest age, with a page or ticket on growth.
- Kafka Connect sink connectors use `errors.tolerance=all` with `errors.deadletterqueue.topic.name` (and `errors.deadletterqueue.context.headers.enable=true` for failure headers) so one bad record does not stop the connector.
- Very large payloads are sometimes quarantined in object storage with only a pointer in the DLT.
- Teams keep a small internal tool for searching, discarding and replaying dead letters with an audit trail of who replayed what.

## Trade-offs and alternatives

A DLQ keeps partitions moving, makes failures visible and allows controlled recovery. Its costs are operational: someone must own it, topics and retention must be governed, replay tooling must exist, and ignored DLQs become silent data loss. Ordering for dead-lettered keys is broken. The alternatives are infinite retry (correct order, but a poison pill stops everything) and log-and-skip (simple, loses data). For strictly ordered streams, some teams prefer to stop the consumer and page someone rather than dead-letter, accepting downtime over reordering.

## Common mistakes

- **Committing the offset when the DLT publish failed.** The record is lost from both topics.
- **No alerting on the DLT.** Failures accumulate unseen until retention deletes them.
- **Dead-lettering transient errors immediately.** The DLT fills with records that a retry would have handled.
- **Replaying without idempotency.** Partly processed records apply twice.
- **Replaying before fixing the cause.** Records cycle back into the DLT.
- **DLT with fewer partitions than the source** under the default same-partition routing, so publishing fails.
- **Assuming Kafka retries DLT records automatically.** Nothing consumes a DLT unless you build it.

## Interview perspective

**"How do you handle a poison message in Kafka?"** Bounded retries for transient errors, immediate routing for permanent ones, publish to a DLT with original coordinates and exception headers, commit the main offset only after the DLT publish succeeds. Mention `DefaultErrorHandler` with `DeadLetterPublishingRecoverer`.

**"How do you replay safely?"** Fix first, filter by cause, replay to the original or a replay topic at a controlled rate, rely on idempotent consumers with business keys, guard against replay loops, and consider ordering per key.

**"Retry versus DLQ?"** Retries handle failures that resolve on their own; the DLQ handles those that need a change. They are stages of one policy, not alternatives.

## Practice

1. Extend `DlqDemo` so dead letters carry a `replay-count` header, and make replay refuse records whose count reaches 3.
2. Design the headers and the replay tool's filters for a team that receives dead letters from five upstream producers.
3. An `OrderCreated` event is dead-lettered and `OrderCancelled` for the same order succeeds. Describe what happens on replay and two ways to handle it.
4. Write the alert conditions (metric and threshold) you would set on `payments.DLT`.

```quiz
Q: A consumer's recoverer commits the main topic offset, then tries to publish the failed record to the DLT, and the publish fails. What is the result?
- [ ] The record is retried on the main topic
- [x] The record is lost: the main offset is past it and it never reached the DLT
- [ ] Kafka moves the record to the DLT automatically
- [ ] The record stays in the DLT pending retry
> The committed offset says the group is done with the record, and the publish never succeeded, so neither topic's consumers will process it. Publishing first and committing only after the DLT acknowledges is what makes dead-lettering safe. Kafka has no automatic consumer DLQ.
```

```quiz
Q: Why must a consumer receiving replayed dead letters deduplicate on a business or event id rather than the offset?
- [ ] Replayed records have no offset
- [ ] Offsets are reset when a DLT is created
- [x] A replayed record is written at a new offset, so an offset check treats a possibly processed record as new
- [ ] Offsets cannot be read inside a listener
> Republishing appends the record again, giving it a new offset in the target topic. Only a key that travels with the record — event id or business key — can recognise that it was already applied, and dead letters can themselves be duplicated by the at-least-once DLT publish.
```

## Quick revision {#quick-revision}

- DLQ/DLT: an ordinary Kafka topic for records that failed after retries; keeps the partition moving. Not built into Kafka consumers; Spring `DeadLetterPublishingRecoverer` or Connect `errors.deadletterqueue.topic.name`.
- Order: retry (transient) → publish to DLT with headers → wait for ack → commit main offset.
- Spring default destination: `<topic>.DLT`, same partition number (DLT needs ≥ partitions); `@RetryableTopic` uses `-dlt`.
- Headers: original topic, partition, offset, timestamp, consumer group, exception class, message, stack trace.
- Dead-letter permanent failures; retry transient ones. Preserve original bytes for deserialization failures (`ErrorHandlingDeserializer`).
- Monitor DLT rate, oldest age, retention; assign an owner and runbook.
- Replay: inspect and group by cause → fix → replay to original or replay topic, throttled, filtered, with dry run.
- Replay needs idempotent consumers (new offsets), handles ordering per key, caps replay count, considers staleness.

## Key takeaways {#key-takeaways}

- A dead-letter topic isolates records that cannot succeed, so one poison pill does not stop a partition.
- Commit the main offset only after the dead letter is safely published, or the record is lost.
- Dead letters must carry their origin and failure reason so they can be diagnosed without logs.
- An unmonitored DLQ is silent data loss; alert on its rate and age.
- Replay after fixing the cause, at a controlled rate, into idempotent consumers, accepting that per-key order must be handled explicitly.
