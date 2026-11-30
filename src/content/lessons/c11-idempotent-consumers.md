---
summary: An idempotent consumer produces the same result whether a message arrives once or five times. This lesson shows why Kafka consumers receive duplicates, the main techniques for neutralising them (natural idempotency, dedup tables, business keys, stored results), how to choose deduplication keys, and how outbox markers keep the producing side safe too.
difficulty: intermediate
minutes: 45
objectives:
  - Explain why at-least-once Kafka consumers must be idempotent and where duplicates come from
  - Implement a dedup check and the business effect in one database transaction and justify why they must share it
  - Choose a stable deduplication key and explain why offsets and random ids generated at consume time fail
  - Compare natural idempotency, dedup tables, business-key constraints and stored results
  - Describe how outbox status markers and event ids make the publish side safe to retry
---

## Introduction

A Kafka consumer that commits offsets after doing its work never loses a message — but it will sometimes see the same message twice: after a crash between the work and the commit, after a rebalance, after a retry, after an operator replays a topic. [[c11-at-most-once|Delivery semantics]] explains why this is unavoidable without transactions spanning every system involved.

An **idempotent consumer** makes those duplicates harmless. An operation is **idempotent** when applying it several times has the same effect as applying it once: "set order 42's status to SHIPPED" is idempotent; "add 250 cents to Alice's balance" is not. The consumer's job is to make every side effect behave like the first kind, even when the underlying operation is the second kind.

This is the pattern that turns at-least-once delivery into **effectively-once** results, and it is the standard design for payment, order and inventory consumers.

## Before you start

- [[c11-at-most-once]] — at-least-once delivery and the sources of duplicates.
- [[c11-auto-vs-manual-commit]] — committing offsets after the work is done.
- [[c8-transactions]] — `@Transactional` and what commits together.
- [[c12-idempotency]] — the same idea applied to HTTP APIs with idempotency keys.

## The intuition

A cashier handed a stack of cheques can deposit one twice by accident. A careful cashier stamps each cheque number into a ledger at the moment of deposit and refuses any number already in the ledger. The stamp and the deposit happen at the same counter in the same motion, so there is never a deposit without a stamp. The cheque number is printed by the person who wrote it, not invented by the cashier, so a photocopy of the same cheque has the same number.

Each part of that story is a rule of the pattern: a **stable key** chosen by the producer, a **record of processed keys**, and recording the key **atomically with the effect**.

## Why duplicates reach the consumer

At-least-once consumers re-process a record whenever processing finished but the offset commit did not. That happens on crashes, on rebalances triggered by exceeding `max.poll.interval.ms`, on failed commits, on error-handler retries ([[c11-retries]]), on DLQ replays ([[c11-dlq]]) and on deliberate offset resets. Upstream, a producer without idempotence or an outbox relay that crashed after publishing can write the same event twice at two different offsets.

Committing more carefully does not remove the problem. Manual acknowledgement decides *whether* duplicates or losses are possible, not whether a crash can land between two separate systems. Only idempotent handling closes the gap.

## Techniques

| Technique | Idea | Example |
|---|---|---|
| **Natural idempotency** | Write the operation so a repeat changes nothing | `UPDATE orders SET status='SHIPPED' WHERE id=42 AND status='PAID'` |
| **Business-key constraint** | The effect's own row has a unique key | `payments.payment_id UNIQUE`; second insert fails |
| **Dedup table** | Record processed event ids separately | `processed_events(event_id PRIMARY KEY)` |
| **Upsert** | Insert or overwrite to the same final state | `INSERT ... ON CONFLICT (id) DO UPDATE SET ...` |
| **Version check** | Apply only if the event is newer than stored state | `WHERE version < :eventVersion` |
| **Stored result** | Remember the outcome and return it for the same key | Gateway idempotency keys, response cache |

**Natural idempotency** is the cheapest and should be the first thing you look for. Setting absolute values (status, address, latest price) is idempotent; incrementing, appending and sending are not. A conditional update can turn a transition into an idempotent one: the second `SHIPPED` update matches zero rows because the status is no longer `PAID`.

**Upserts and version checks** suit events that carry full state. If `CustomerUpdated` contains the whole customer with a version number, `ON CONFLICT DO UPDATE ... WHERE customers.version < EXCLUDED.version` applies new versions, ignores repeats, and also ignores older events arriving late.

**Dedup tables and business keys** handle everything else — increments, inserts, external calls — and are the subject of the next section.

### A runnable comparison

The program simulates a payment event delivered twice. A `HashSet` stands in for a table with a primary key on `event_id`: `add` returns `false` for an existing key, just as `INSERT ... ON CONFLICT DO NOTHING` reports zero inserted rows.

```java title="IdempotentConsumerDemo.java"
import java.util.*;

public class IdempotentConsumerDemo {
    record PaymentEvent(String eventId, String account, long cents) {}

    static final Map<String, Long> balances = new HashMap<>();
    // Stands in for a table with PRIMARY KEY (event_id).
    static final Set<String> processed = new HashSet<>();

    static void naive(PaymentEvent e) {
        balances.merge(e.account(), e.cents(), Long::sum);
    }

    static void idempotent(PaymentEvent e) {
        // Set.add returns false like "INSERT ... ON CONFLICT DO NOTHING" returning 0 rows.
        if (!processed.add(e.eventId())) {
            System.out.println("skip duplicate " + e.eventId());
            return;
        }
        balances.merge(e.account(), e.cents(), Long::sum);
    }

    public static void main(String[] args) {
        var deliveries = List.of(
            new PaymentEvent("pay-1", "alice", 500),
            new PaymentEvent("pay-2", "alice", 250),
            new PaymentEvent("pay-2", "alice", 250)); // redelivered after a crash

        deliveries.forEach(IdempotentConsumerDemo::naive);
        System.out.println("naive balance:      " + balances.get("alice"));

        balances.clear();
        deliveries.forEach(IdempotentConsumerDemo::idempotent);
        System.out.println("idempotent balance: " + balances.get("alice"));
    }
}
```

```output
naive balance:      1000
skip duplicate pay-2
idempotent balance: 750
```

The naive handler credits Alice 250 cents too much. The idempotent one detects `pay-2` and skips it. In memory, the check and the update cannot be torn apart by a crash; in a real service they live in a database, and keeping them together is the whole difficulty.

## How it works in a real service

### Same transaction, or it does not work

The dedup record and the business effect must commit in **one database transaction**. Consider the two wrong orders:

- **Effect, then dedup record in a separate transaction.** A crash between them leaves the effect applied but unrecorded; the redelivery applies it again.
- **Dedup record, then effect in a separate transaction.** A crash between them leaves the key recorded but the effect missing; the redelivery is skipped and the event is lost.

With both in one transaction, a crash before commit leaves neither (the redelivery does both), and a crash after commit leaves both (the redelivery skips). The Kafka offset is committed after the database transaction, so the only remaining window — after the DB commit, before the offset commit — produces a duplicate delivery that the dedup row absorbs.

```java title="PaymentConsumer.java (fragment of a Spring Boot 3 application)"
@Component
class PaymentConsumer {
    private final JdbcTemplate jdbc;
    PaymentConsumer(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @KafkaListener(topics = "payments")
    @Transactional          // dedup row and balance change commit together
    public void onPayment(PaymentEvent e) {
        int inserted = jdbc.update(
            "INSERT INTO processed_events (event_id) VALUES (?) ON CONFLICT DO NOTHING",
            e.eventId());
        if (inserted == 0) {
            return;         // already applied; the listener returns and the offset is committed
        }
        jdbc.update("UPDATE accounts SET balance_cents = balance_cents + ? WHERE id = ?",
            e.cents(), e.account());
    }
}
```

Spring commits the database transaction when the method returns, and the listener container then commits the offset. An exception rolls back both database statements and hands the record to the error handler for retry.

### Concurrent duplicates

Two consumers can briefly process the same record at once — for example, the old owner of a partition still finishing a record during a rebalance while the new owner starts it. A check-then-insert (`SELECT` to see if the key exists, then `INSERT`) has a race: both `SELECT`s find nothing. The **unique constraint** closes it. The database lets one insert win; the other waits on the row lock and then either inserts nothing (`ON CONFLICT DO NOTHING`) or fails with a unique-violation, and its transaction rolls back. Always rely on the constraint, never on an application-level check alone.

### External side effects

A database transaction cannot roll back an email or a card charge. For external calls, either pass a key the external system deduplicates on — payment gateways such as Stripe accept an idempotency key and return the original result for a repeat — or split the work: record the intent in the database idempotently, and have a separate step perform the external call with its own key. If the external system offers no deduplication, you can only reduce duplicates (record "sent" right after the call), not eliminate them.

### Retention of dedup records

A `processed_events` table grows forever unless pruned. You can delete rows older than some window, but the window must exceed the longest gap after which a duplicate can still arrive — including topic retention if anyone might replay from the beginning, and DLQ replays days later. A business-key constraint on the effect's own table (`payments.payment_id`) avoids the separate table and the retention question entirely, which is one reason to prefer it when the domain has a natural key.

## Deduplication Keys & Outbox Markers {#c11-dedupe-keys}

A **deduplication key** is the value an idempotent consumer uses to recognise "I have already handled this". Choosing it well matters more than any other part of the design: a key that changes between copies of the same event lets duplicates through, and a key shared by different events silently drops real work.

### What makes a good key

The key must be **assigned once, by the producer, when the business fact happens**, and travel unchanged through every retry, republish and replay. Typical choices:

- **An event id** — a UUID generated when the event is created, stored in the outbox row or the payload, and sent as a header or field. Every copy of that event carries it.
- **A business key** — `paymentId`, `orderId + "-paid"`, `reservationId`. Ideal when the domain already has one identity per intended effect, because it also catches duplicates created by an upstream service emitting the same fact twice with different event ids.
- **A deterministic hash of the business facts** — for sources that cannot assign ids, a hash of fields that together identify the fact. Use it only if two genuinely different facts can never have identical fields.

Keys that fail:

- **The Kafka offset** or `topic-partition-offset`. Two copies of one event published twice have different offsets; a replay into a rebuilt or retry topic changes them all.
- **A UUID generated by the consumer.** Each delivery gets a new one, so nothing ever matches.
- **A timestamp of consumption.** Same problem.
- **A key that is too coarse**, such as `orderId` for an event type where one order legitimately produces several events (two partial refunds). The second refund is dropped as a "duplicate". Include whatever distinguishes intended effects: `refundId`, or `orderId` plus a sequence number.

### Same key, different payload

If a second message arrives with an existing key but different content, something upstream is wrong — a bug reusing ids, or a corrected event. Silently skipping hides the problem. Store a hash of the payload alongside the key and, on a mismatch, reject the message to the DLQ or raise an alert. Corrections should be new events with new keys (or carry a higher version handled by a version check).

### Outbox markers on the producing side

Duplicates also start on the publish side. A service that writes to its database and then publishes to Kafka can crash in between; the **transactional outbox** fixes this by inserting the event into an `outbox` table in the same transaction as the business change, and having a relay publish rows to Kafka ([[c11-transactional-outbox]], [[c11-outbox]]).

```sql title="Outbox table with a status marker (PostgreSQL 16)"
CREATE TABLE outbox (
    event_id     uuid PRIMARY KEY,         -- the dedup key consumers will use
    aggregate_id text NOT NULL,            -- becomes the Kafka record key
    type         text NOT NULL,
    payload      jsonb NOT NULL,
    created_at   timestamptz NOT NULL DEFAULT now(),
    sent_at      timestamptz                -- NULL until the relay has published it
);
```

The relay selects unsent rows, publishes each with `event_id` as a header, waits for the broker acknowledgement, then sets `sent_at`. That **marker** stops the relay re-publishing rows it has already sent in normal operation. It cannot be atomic with the Kafka send: if the relay crashes after the acknowledgement but before updating `sent_at`, it publishes the row again on restart. The outbox is therefore at-least-once, and the `event_id` it assigned at write time is what lets consumers drop the repeat. The two halves depend on each other: the outbox provides a stable key, and the idempotent consumer uses it.

Change-data-capture relays such as Debezium read the outbox from the database log instead of polling and marking rows; they track their position in the log, and the same at-least-once reasoning applies.

## In real systems

- **Payments**: `payment_id UNIQUE` on the payments table plus a gateway idempotency key derived from it.
- **Inventory**: a `reservations(reservation_id PRIMARY KEY)` row inserted in the same transaction as `UPDATE stock SET qty = qty - :n WHERE sku = :s AND qty >= :n`; a duplicate fails on the reservation row before the stock moves.
- **Read models**: projections built by upserts with version checks, so a replay from the beginning rebuilds the same state.
- **Metrics**: a counter `idempotent_skips_total` per topic. A sudden jump signals redelivery storms; a drop to zero after a deploy can signal that the dedup check broke.

## Trade-offs and alternatives

Idempotent consumers make at-least-once safe with plain databases and work across Kafka, SQL and external APIs that accept keys. Their costs are storage and lookups for dedup keys, careful key design, and the discipline of keeping check and effect in one transaction. Replays also need thought: re-processing after a bug fix requires the dedup records for the affected events to be removed, or the replayed events skip.

The alternative for Kafka-only pipelines is [[c11-eos-transactions|Kafka transactions]], which hide duplicates from `read_committed` readers without any dedup store. For metrics, accepting occasional duplicates is often cheaper than deduplicating.

## Common mistakes

- **Dedup record and effect in separate transactions** — reintroduces either loss or duplication on crash.
- **Deduplicating on the offset** — every republish or replay is treated as new.
- **Check-then-insert without a unique constraint** — concurrent duplicates both pass the check.
- **Believing manual ack prevents duplicates** — it prevents loss; duplicates still arrive.
- **Pruning dedup rows sooner than the replay window** — old duplicates slip through after a DLQ replay.
- **Partial side effects before the dedup check** — sending an email, then discovering the event was a duplicate.

## Interview perspective

**"How do you implement an idempotent Kafka consumer?"** At-least-once commit after work; a stable producer-assigned key; a unique constraint (business key or processed-events table) written in the same database transaction as the effect; idempotency keys for external calls. Mention the concurrent-duplicate race and why the constraint, not a `SELECT`, resolves it.

**"Event id or business id?"** Business id when one exists per intended effect, because it also catches upstream double-publishing with different event ids; event id otherwise. Neither is the offset.

**"How do you replay after a bug fix?"** Identify the affected events, remove or bypass their dedup records (or let the fixed handler recognise them), and replay; the idempotent handler protects the events that were processed correctly.

**"Isn't Kafka exactly-once enough?"** Only for Kafka-to-Kafka; a database write or gateway call needs this pattern.

## Practice

1. Modify `IdempotentConsumerDemo` so a second event `pay-2` arrives with 300 cents. Make the handler detect the payload mismatch instead of skipping silently.
2. Write the SQL for an inventory consumer that reserves stock idempotently using a `reservation_id`.
3. An order can be refunded several times partially. Propose a dedup key for `OrderRefunded` and explain what would go wrong with `orderId` alone.
4. Describe the exact crash point at which an outbox relay publishes a row twice, and show how the consumer handles it.

```quiz
Q: A consumer inserts the event id into `processed_events` in one transaction, then updates the account balance in a second transaction. It crashes between the two. What happens on redelivery?
- [ ] The balance is updated twice
- [x] The event is skipped as a duplicate, so the balance update is lost
- [ ] Kafka detects the problem and rolls back the first transaction
- [ ] The balance is updated once, correctly
> The dedup row committed without the effect, so the redelivered event finds its key and is skipped. Kafka knows nothing about database transactions. Putting both statements in one transaction is what guarantees "both or neither".
```

```quiz
Q: Which deduplication key lets a duplicate through after an outbox relay crashes and republishes an event?
- [ ] The `event_id` stored in the outbox row
- [ ] The business `paymentId`
- [x] The Kafka partition and offset of the record
- [ ] A hash of the payment's business fields
> The republished copy is a new record at a new offset, so an offset-based key looks new. The outbox `event_id`, the business key and a deterministic hash of the facts are all identical in both copies.
```

## Quick revision {#quick-revision}

- Idempotent: applying twice = applying once. At-least-once + idempotent consumer = effectively-once.
- Techniques: natural idempotency (absolute sets, conditional updates), upsert/version check, business-key unique constraint, processed-events table, stored results / gateway idempotency keys.
- Dedup record and effect in one DB transaction; offset committed after it.
- Unique constraint resolves concurrent duplicates; never rely on check-then-insert.
- Keys: producer-assigned event id or business key; never offsets or consumer-generated ids; fine-grained enough to separate distinct effects.
- Same key, different payload → alert or DLQ, do not silently skip.
- Outbox: event row in same DB transaction, relay marks `sent_at`; relay crash after send republishes, so consumers dedupe on `event_id`.
- Dedup retention must exceed the longest replay window.

## Key takeaways {#key-takeaways}

- Kafka consumers that never lose messages will see duplicates; idempotency makes them harmless.
- The dedup record and the business effect must commit atomically, or crashes reintroduce loss or duplication.
- A database unique constraint, not an application check, is the real guard against concurrent duplicates.
- The deduplication key must be assigned by the producer and survive every retry and replay; offsets do not.
- The transactional outbox is at-least-once by design and relies on idempotent consumers downstream.
