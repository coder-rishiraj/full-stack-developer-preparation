---
summary: The outbox pattern makes "save this change and tell the world about it" reliable by writing the event into the same database transaction as the business data and publishing it to Kafka afterwards. You will learn why the naive dual write loses or invents events, how a relay or CDC connector moves outbox rows to Kafka, and why consumers must still be idempotent.
difficulty: intermediate
minutes: 40
objectives:
  - Explain the dual-write problem and show the two failure orderings that corrupt state
  - Design an outbox table and write the business row and event row in one local transaction
  - Compare a polling relay with Change Data Capture (CDC) using Debezium
  - Explain why the outbox gives at-least-once delivery and design consumers that tolerate duplicates
  - Debug common outbox failures such as marking rows sent too early or an unindexed backlog query
---

## Introduction

An order service receives a request, saves the order in PostgreSQL, and then has to tell the rest of the company: the payment service must charge the card, the warehouse must reserve stock, the email service must send a confirmation. The usual way to tell them is to publish an `OrderPlaced` event to Kafka.

That gives the service two separate systems to update for one business action: a database and a message broker. Writing to two systems that do not share a transaction is called a **dual write**, and it cannot be made reliable by careful ordering alone. Whichever write you do first, a crash between the two leaves the systems disagreeing.

The **outbox pattern** (also called the **transactional outbox**) removes the dual write. Instead of publishing to Kafka inside the request, the service inserts the event as a row in an `outbox` table *in the same database transaction* as the order. The database guarantees that both rows commit or neither does. A separate process, the **relay**, later reads committed outbox rows and publishes them to Kafka, retrying until the broker acknowledges them.

You will meet this pattern anywhere a service owns a database and emits integration events: order and payment platforms, banking ledgers, inventory systems, and as the reliable trigger for the steps of a [[c11-saga]]. The system-design view of the same idea, alongside log-based CDC, is in [[d4-outbox-cdc]].

## Before you start

- **Local transactions and ACID** — what `COMMIT` and `ROLLBACK` guarantee inside one database. See [[c7-acid]].
- **Kafka producers and acknowledgements** — what it means for a send to be acknowledged. See [[c11-acks]].
- **Delivery semantics** — at-most-once, at-least-once and exactly-once. See [[d4-delivery-semantics]].
- **Idempotent consumers** — processing the same message twice without double effects. See [[c11-idempotent-consumers]].

## The intuition

Picture an office where every outgoing letter must match an entry in the ledger. A careless clerk writes the ledger entry and then walks to the post box; if they are called away on the way, the ledger says a letter was sent that never was. Another clerk posts the letter first and then updates the ledger; if they are interrupted, a customer receives a letter about a transaction the ledger never recorded.

The fix is an out-tray on the desk. The clerk writes the ledger entry and drops the letter into the out-tray in one motion, and the desk is locked so that either both happen or neither does. A mail runner empties the tray on a schedule, posts each letter, and only then crosses it off. If the runner trips after posting but before crossing off, the next runner posts that letter again, so recipients must recognise a letter they already have.

The analogy stops in one place: in a real database "one motion" is a genuine atomic commit, not a habit. That atomicity is what the pattern is built on.

## The dual-write problem

Here is the naive code, as many first versions are written in Spring Boot 3:

```java title="OrderService.java (fragment, the broken version)"
@Transactional
public void placeOrder(PlaceOrder cmd) {
    Order order = orderRepository.save(new Order(cmd));
    kafkaTemplate.send("orders", order.getId().toString(), toJson(order)); // dual write
}
```

It looks safe because of `@Transactional`, but that annotation controls only the database transaction. `KafkaTemplate.send` is asynchronous and talks to a different system. Two orderings of failure break it:

| What happens | Database | Kafka | Result |
|---|---|---|---|
| Send succeeds, then the commit fails (constraint violation, connection lost, pod killed) | Order rolled back | `OrderPlaced` delivered | Downstream charges a card for an order that does not exist |
| Commit succeeds, then the send fails (broker unreachable, process crashes before the send completes) | Order saved | Nothing | Order exists, but no one is ever told |

Moving the send after the commit, for example with `@TransactionalEventListener(phase = AFTER_COMMIT)`, removes the first row of the table but not the second: a crash after commit and before the send still loses the event, and an in-memory listener has nothing durable to retry from. Wrapping both in a distributed transaction (XA / two-phase commit) is not an option either: Kafka does not take part in XA transactions, and Kafka's own transactions cover only Kafka writes and consumer offsets ([[c11-eos-transactions]]), not your PostgreSQL rows.

The root problem is that there is no single place that records "this change happened and this event must go out" atomically. The outbox creates that place inside the database you already trust.

## Transactional Outbox with DB {#c11-transactional-outbox}

The **transactional outbox** is the concrete implementation: an `outbox` table in the service's own database, written in the same local transaction as the business change, plus a relay that publishes committed rows to the broker. The database's atomic commit is what makes the event and the state change agree.

### The outbox table

A typical PostgreSQL 16 schema:

```sql title="outbox.sql"
CREATE TABLE outbox (
    id             uuid        PRIMARY KEY,
    aggregate_type text        NOT NULL,          -- e.g. 'Order'; often decides the topic
    aggregate_id   text        NOT NULL,          -- becomes the Kafka key
    event_type     text        NOT NULL,          -- e.g. 'OrderPlaced'
    payload        jsonb       NOT NULL,
    created_at     timestamptz NOT NULL DEFAULT now(),
    sent_at        timestamptz                    -- NULL until the relay publishes it
);

-- The relay only ever asks for unsent rows; keep that query tiny and fast.
CREATE INDEX outbox_unsent ON outbox (created_at) WHERE sent_at IS NULL;
```

Each column has a job. `id` is the **event id**: a stable identifier consumers use to detect duplicates. `aggregate_id` is used as the Kafka message key, so all events for one order go to the same partition and keep their order ([[c11-consumer-groups]] explains why key-based partitioning preserves per-key order). `payload` is the event body as consumers will see it, a deliberate public contract rather than a copy of the internal row. The **partial index** on unsent rows keeps relay queries fast even when the table holds millions of already-sent rows.

### Writing the event atomically

```java title="OrderService.java (fragment, Spring Boot 3)"
@Transactional
public UUID placeOrder(PlaceOrder cmd) {
    Order order = orderRepository.save(new Order(cmd));
    outboxRepository.save(new OutboxEvent(
        UUID.randomUUID(),
        "Order",
        order.getId().toString(),
        "OrderPlaced",
        objectMapper.writeValueAsString(new OrderPlaced(order.getId(), order.total())),
        Instant.now()));
    return order.getId();
}
```

Both `save` calls run on the same JDBC connection inside one transaction. If either insert fails, or the method throws, or the process dies before `COMMIT`, PostgreSQL discards both rows. If `COMMIT` returns, both rows are durable. There is no Kafka call in the request path at all, which also means a Kafka outage no longer makes order placement fail.

### The relay: polling publisher

The simplest relay polls the table:

```java title="OutboxRelay.java (fragment, Spring Boot 3 + Spring Kafka)"
@Scheduled(fixedDelay = 500)
@Transactional
public void publishBatch() {
    // SKIP LOCKED lets several relay instances share the work without blocking each other.
    List<OutboxEvent> batch = outboxRepository.lockUnsentBatch(100);
    for (OutboxEvent e : batch) {
        // Wait for the broker's acknowledgement before recording success.
        kafkaTemplate.send(topicFor(e), e.getAggregateId(), e.getPayload()).get(10, SECONDS);
        e.setSentAt(Instant.now());
    }
}
```

with a query such as:

```sql title="lockUnsentBatch"
SELECT * FROM outbox
WHERE sent_at IS NULL
ORDER BY created_at
LIMIT 100
FOR UPDATE SKIP LOCKED;
```

Three choices here matter. First, the relay **waits for the acknowledgement** (`.get(...)`) before setting `sent_at`. Marking a row sent before Kafka confirmed it is the one way to lose events in this design. Second, `FOR UPDATE SKIP LOCKED` (PostgreSQL 9.5 and later) lets two relay instances run without publishing the same rows at the same time; the alternative is a single active relay elected with a lock such as ShedLock. Third, rows are read in `created_at` order. That keeps the relay roughly in commit order, but not exactly: `created_at` is taken when the row is inserted, and a transaction that inserted earlier can commit later. If strict per-aggregate order matters, publish with the aggregate id as the key and have consumers check a per-aggregate version number.

### The relay: Change Data Capture

Polling adds latency (up to the poll interval) and load (a query every interval). The alternative is **Change Data Capture (CDC)**: a connector reads the database's write-ahead log (in PostgreSQL, through logical replication) and streams every committed insert into Kafka. **Debezium**, running on Kafka Connect ([[c11-kafka-connect]]), does this and ships an **outbox event router** transformation (`io.debezium.transforms.outbox.EventRouter`) that turns each inserted outbox row into a clean Kafka message: it routes by the aggregate type column to a topic, uses the aggregate id as the key, and uses the payload column as the value.

With CDC the service does not need a `sent_at` column at all. The connector tracks its position in the log, and the service can delete outbox rows soon after inserting them (some teams delete in the same transaction, because the insert is still recorded in the log). Because the connector reads the log in commit order, CDC also avoids the commit-order gap a polling relay has.

### Why the result is at-least-once, never exactly-once

Run the relay's sequence in your head: publish, wait for acknowledgement, then update `sent_at`. If the relay crashes after Kafka acknowledged but before the update commits, the row is still unsent, and the next pass publishes it again. CDC has the same gap: a connector that restarts from its last committed log offset re-emits events it had already sent. The outbox therefore guarantees **at-least-once** delivery: no event is lost, but some may arrive twice.

That is a deliberate trade. Avoiding duplicates would need the database update and the Kafka write to be atomic, which is the very dual write the pattern exists to remove. The fix is on the consumer side: carry the outbox `id` in a header or the payload, and have consumers record processed ids (an **inbox** table, see [[c12-inbox-outbox-reliability]]) or make the operation naturally idempotent. Turning on the idempotent producer ([[c11-idempotent-producer]]) prevents duplicates caused by the producer's internal retries, but not this relay-level re-send.

## Worked example: simulating the outbox end to end

The program below models the whole pattern in memory so you can watch every step: a transaction that commits order and event together, one that rolls back both, a relay that crashes between publishing and marking, and a consumer that removes the resulting duplicate.

```java title="OutboxDemo.java"
import java.util.*;

public class OutboxDemo {
    record OutboxRow(long id, String aggregateId, String type, String payload) {}

    // A stand-in for one database: two "tables" that change together or not at all.
    static final Map<String, String> orders = new LinkedHashMap<>();
    static final List<OutboxRow> outbox = new ArrayList<>();
    static final Set<Long> sent = new HashSet<>();
    static long nextId = 1;

    static void placeOrder(String orderId, boolean failBeforeCommit) {
        // Stage both writes, then apply them together: this models one DB transaction.
        Map<String, String> stagedOrders = new LinkedHashMap<>(orders);
        List<OutboxRow> stagedOutbox = new ArrayList<>(outbox);
        stagedOrders.put(orderId, "PLACED");
        stagedOutbox.add(new OutboxRow(nextId, orderId, "OrderPlaced", "{\"orderId\":\"" + orderId + "\"}"));
        if (failBeforeCommit) {
            System.out.println("tx for " + orderId + " rolled back: no order, no event");
            return;
        }
        orders.clear(); orders.putAll(stagedOrders);
        outbox.clear(); outbox.addAll(stagedOutbox);
        nextId++;
        System.out.println("tx for " + orderId + " committed: order + outbox row");
    }

    static final List<OutboxRow> broker = new ArrayList<>();

    // The relay publishes first and marks sent second. A crash in between causes a duplicate.
    static void relayPass(boolean crashAfterPublish) {
        for (OutboxRow row : outbox) {
            if (sent.contains(row.id())) continue;
            broker.add(row);
            System.out.println("relay published event " + row.id());
            if (crashAfterPublish) {
                System.out.println("relay crashed before marking event " + row.id() + " sent");
                return;
            }
            sent.add(row.id());
        }
    }

    public static void main(String[] args) {
        placeOrder("o-1", false);
        placeOrder("o-2", true);
        relayPass(true);   // publishes event 1, then dies
        relayPass(false);  // restarts, sees event 1 still unsent, publishes it again

        Set<Long> processed = new HashSet<>();
        for (OutboxRow e : broker) {
            if (!processed.add(e.id())) {
                System.out.println("consumer skipped duplicate event " + e.id());
                continue;
            }
            System.out.println("consumer handled " + e.type() + " for " + e.aggregateId());
        }
        System.out.println("orders=" + orders + " brokerMessages=" + broker.size());
    }
}
```

```output
tx for o-1 committed: order + outbox row
tx for o-2 rolled back: no order, no event
relay published event 1
relay crashed before marking event 1 sent
relay published event 1
consumer handled OrderPlaced for o-1
consumer skipped duplicate event 1
orders={o-1=PLACED} brokerMessages=2
```

Walk through it. `placeOrder("o-1", false)` stages both writes and applies them together, so order `o-1` and event 1 exist. `placeOrder("o-2", true)` fails before commit, and neither the order nor its event appears: there is no state in which an event describes an order that was never saved. The first relay pass publishes event 1 and "crashes" before adding it to `sent`. The second pass finds event 1 still unsent and publishes it again, so the broker now holds two copies. The consumer's `processed` set, keyed by event id, handles the first copy and skips the second. If you delete the `processed` check, the consumer handles `OrderPlaced` twice, which is exactly what would double-charge a card in a real system.

The ordering in `relayPass` is the important design decision. Swap the two lines so that `sent.add` runs before `broker.add`, and a crash between them loses the event permanently: the row is marked sent but nothing reached the broker. Publish-then-mark turns a crash into a duplicate; mark-then-publish turns it into a loss. Duplicates can be filtered; losses cannot be recovered.

```mermaid title="Transactional outbox with a polling relay"
sequenceDiagram
  participant S as OrderService
  participant DB as PostgreSQL
  participant R as Relay
  participant K as Kafka
  participant C as Consumer
  S->>DB: BEGIN, INSERT order, INSERT outbox, COMMIT
  R->>DB: SELECT unsent FOR UPDATE SKIP LOCKED
  R->>K: send(key = aggregate_id)
  K-->>R: ack
  R->>DB: UPDATE outbox SET sent_at = now()
  K->>C: OrderPlaced (event id)
  C->>C: skip if event id already processed
```

## In real systems

Production outboxes add a few pieces around the core. A **cleanup job** deletes rows sent more than a few days ago, otherwise the table grows forever and vacuum work grows with it. Teams keep **payloads small**: a large document is stored in object storage (for example S3) and the event carries a reference. The event payload is versioned like any public API, often with a schema registry, because consumers in other teams depend on its shape.

The most useful metric is the **age of the oldest unsent row**: `now() - min(created_at) WHERE sent_at IS NULL`. It rises when the relay is down, stuck on a poison row, or cannot keep up, and it is the number to alert on. With Debezium, the equivalent is connector lag and replication slot size; an abandoned PostgreSQL replication slot keeps write-ahead log files from being removed and can fill the disk, so slot monitoring is part of running CDC.

## Trade-offs and alternatives

| Approach | Strengths | Costs |
|---|---|---|
| Polling outbox relay | Simple; only needs SQL and a scheduler | Latency up to the poll interval; query load; commit-order gaps |
| Outbox + Debezium CDC | Low latency; commit order; no `sent_at` updates | Runs Kafka Connect and Debezium; replication slot to operate |
| CDC on business tables (no outbox) | No schema change in the service | Publishes internal table shape; consumers couple to your columns |
| Event sourcing | Events are the source of truth, so nothing to synchronise | Large change to how the service stores and reads state |
| Direct publish after commit | Fewest moving parts | Loses events on crash; acceptable only when loss is acceptable |

Use the outbox when a service changes its own database and other services must reliably learn about it. Skip it for fire-and-forget telemetry where losing an occasional event is harmless, and for a single service that only needs its own `@Transactional` boundary.

## Common mistakes

> [!MISTAKE] Marking the row sent before the broker acknowledged it
> Calling `kafkaTemplate.send(...)` without waiting for its future and then setting `sent_at` loses any event whose send later fails. Wait for the acknowledgement (or handle the callback) and update the row only on success.

- **Believing `@Transactional` covers Kafka.** It covers the JDBC connection. A send inside the method is still a dual write, which is the trap the naive version falls into.
- **No index for unsent rows.** Without the partial index, `WHERE sent_at IS NULL` scans the whole table, and relay latency grows as history accumulates.
- **Consumers that are not idempotent.** The outbox guarantees duplicates will eventually occur. Deduplicate by event id or make the handler naturally idempotent.
- **Several relays without coordination.** Two pollers reading the same rows double the duplicates. Use `FOR UPDATE SKIP LOCKED` or a single elected relay.
- **A poison row blocking the batch.** A payload Kafka rejects (for example larger than `max.request.size`) fails forever. Count attempts per row and move it aside after a limit, alerting a human.

## Interview perspective

A common question is "how do you reliably publish an event after saving to the database?" A strong answer names the dual-write problem with both failure orderings, proposes the outbox insert in the same transaction, describes a relay (polling or Debezium), and finishes with "this is at-least-once, so consumers deduplicate by event id". Interviewers often follow up with "can you make it exactly-once?" The precise answer is that delivery stays at-least-once, but the *effect* can be exactly-once if each consumer records processed ids in the same transaction as its own change ([[c12-exactly-once-effect]]). Another follow-up is "outbox versus CDC on the orders table?": the outbox gives an explicit, versioned event contract, whereas raw table CDC exposes internal columns and every unrelated update.

```quiz
Q: A relay publishes an outbox row to Kafka, Kafka acknowledges, and the relay crashes before updating `sent_at`. What happens next?
- [ ] The event is lost because the relay never recorded success
- [x] The next relay pass publishes the same event again, so consumers see a duplicate
- [ ] The database rolls back the original order because the event was not marked sent
- [ ] Kafka removes the message because the producer did not commit
> The row is still unsent, so it is published again: at-least-once delivery. It is not lost, because the row remains in the outbox until marked. The order transaction committed long before and is unaffected, and a plain (non-transactional) Kafka send is visible once acknowledged.
```

```quiz
Q: Why does moving `kafkaTemplate.send` into an `AFTER_COMMIT` listener not fully solve the dual-write problem?
- [ ] Because the listener runs before the transaction commits
- [ ] Because Kafka rejects messages sent outside a transaction
- [x] Because a crash after commit but before the send loses the event, and nothing durable records that it is still owed
- [ ] Because `AFTER_COMMIT` listeners are not supported in Spring Boot 3
> It fixes the "event without order" case, since the send happens only after commit. But the pending event lives only in memory, so a crash in that window loses it. The outbox stores the owed event durably in the same commit.
```

## Practice

1. Write the SQL a monitoring job would run to report the age, in seconds, of the oldest unsent outbox row.
2. Modify `OutboxDemo` so that `relayPass` marks sent before publishing, and add a crash. Show that the consumer never sees the event.
3. Design an `inbox` table for the payment consumer and write, in pseudocode, a handler that inserts the event id and charges the card in one local transaction.
4. Two `OrderPlaced` events for different orders were inserted by transactions that committed in the opposite order. Explain what a polling relay might publish first and why per-order ordering is still preserved.

## Quick revision {#quick-revision}

- Dual write: DB commit and Kafka send are separate; either order of failure leaves them inconsistent.
- Outbox: insert the event row in the same local transaction as the business row.
- Relay publishes committed rows; polling (`FOR UPDATE SKIP LOCKED`, partial index on unsent) or Debezium CDC with the outbox event router.
- Publish, wait for ack, then mark sent. The reverse order loses events.
- Delivery is at-least-once; consumers deduplicate by event id (inbox table) or are naturally idempotent.
- Key Kafka messages by aggregate id for per-aggregate order.
- Operate it: clean up sent rows, keep payloads small, alert on oldest-unsent age or connector lag.

## Key takeaways {#key-takeaways}

- You cannot atomically write to a database and Kafka, so do not try; write the event into the database instead.
- The outbox row and the business row commit together, which removes both "event without data" and "data without event".
- A relay or CDC connector moves events to Kafka asynchronously, so a broker outage no longer fails requests.
- Crashes in the relay produce duplicates, never losses, as long as rows are marked only after acknowledgement.
- Idempotent consumers are part of the pattern, not an optional extra.
- The outbox is the usual trigger for each step of a saga, which is the subject of [[c11-saga]].
