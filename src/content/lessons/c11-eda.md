---
summary: Event-driven architecture connects services by having them publish facts about what happened and react to facts published by others, instead of calling each other directly. This lesson explains producers, consumers and brokers, how an event store enables replay, how CQRS builds read models from events, and how to design events that stay useful as systems grow.
difficulty: intermediate
minutes: 55
objectives:
  - Explain how event-driven architecture differs from synchronous request/response and what coupling it removes
  - Describe the roles of producers, consumers and brokers, and why consumers must be idempotent
  - Explain an event store and replay, and distinguish event notification, event-carried state transfer and event sourcing
  - Design a CQRS read model fed by an event stream and reason about its eventual consistency
  - Choose event granularity and payload size, and avoid the dual-write problem with the outbox pattern
---

## Introduction

In a request-driven system, services ask each other to do things. The order service calls the inventory service, then the payment service, then the email service, and waits for each answer. Every call is a dependency: if email is slow, checkout is slow; if inventory is down, nobody can order; and each new integration means changing the order service.

**Event-driven architecture (EDA)** reverses the direction of knowledge. The order service does its own job — records the order — and announces a fact: `OrderPlaced`. It does not know or care who listens. Inventory, payment, email, analytics and a fraud service each subscribe and react on their own schedule. Adding a sixth reaction means deploying a sixth subscriber; the order service does not change.

This lesson teaches EDA as an architectural style, with Kafka as the usual implementation in Track C. It assumes the log model from [[c11-kafka-foundations]]. Coordinating multi-step business processes over events (sagas, choreography and orchestration) is covered separately in [[c11-saga]] and [[c11-choreography-orchestration]].

## Before you start

- [[c11-kafka-foundations]] — topics, partitions, offsets, consumer groups and replay.
- [[c11-point-to-point-vs-pubsub]] — fan-out to multiple subscribers is the heart of EDA.
- [[d7-microservices]] — EDA is mostly used between independently deployed services.
- Database transactions, from any Track C database lesson, for the outbox section.

## The intuition

A request-driven system is like a manager phoning each team in turn: "warehouse, reserve this; finance, charge this; marketing, send this", waiting on the line each time. An event-driven system is like a company noticeboard: sales pins up "order 42 placed", and every team that cares reads the board and acts. Sales can go home once the note is pinned. A team that was out to lunch reads it when it returns. A new team can read all the old notes.

The analogy has a limit. On a noticeboard, sales cannot tell whether anyone acted. In EDA that is also true, and it is a real cost: the producer gets no confirmation that downstream work succeeded, so failures must be detected and handled by consumers and by monitoring, not by the caller.

## Events, Producers and Consumers {#c11-events-producers-consumers}

An **event** is an immutable record of something that happened in the business domain, such as `OrderPlaced` or `PaymentFailed`. A **producer** (or publisher) is the component that detects the change and publishes the event. A **consumer** (or subscriber) is a component that receives events and reacts — updating its own data, calling an external system, or publishing further events. In EDA these three ideas replace direct calls as the main way services cooperate.

### Events versus commands

The distinction that most often goes wrong is between an event and a **command**. A command asks a specific receiver to do something and may be refused: `ReserveStock`, `SendEmail`. An event states a fact that has already happened and cannot be refused: `OrderPlaced`. Events are named in the past tense for that reason.

The difference changes who depends on whom. With a `SendConfirmationEmail` command, the order service knows email exists and what it should do — it is coupled to it. With `OrderPlaced`, the email service decides on its own that a placed order deserves an email. Knowledge of the reaction lives with the reactor. Commands still have their place (often over a queue to one handler), but a system that publishes "events" which are really commands to named services has the coupling of RPC with the debugging difficulty of messaging.

### Producers

A producer's responsibilities are small but strict: publish an event for every relevant state change, with a stable schema, *only after* the change is durable. That last condition hides the hardest problem in EDA, the **dual write**: the order service must both commit to its database and publish to Kafka, and those are two systems with no shared transaction. If it commits and crashes before publishing, the event is lost; if it publishes and the commit fails, consumers react to an order that does not exist. The standard fix is the **transactional outbox**: write the event into an `outbox` table in the same database transaction as the order, and have a separate relay (a poller or a CDC tool such as Debezium) publish outbox rows to Kafka. The full pattern is in [[c11-outbox]] and [[c11-transactional-outbox]].

### Consumers

Consumers must cope with three facts of life:

1. **Delivery is usually at-least-once.** A consumer that processes a record and crashes before committing its offset will see that record again after restart ([[c11-at-least-once]]). Consumers must therefore be **idempotent**: processing the same event twice must have the same effect as once. Common techniques are storing processed event ids, using upserts keyed by business id, or carrying a version number and ignoring older versions ([[c11-idempotent-consumers]]).
2. **Order is guaranteed only per partition.** Events for one aggregate (one order) stay ordered if they share a key; events for different aggregates do not.
3. **Consumers run independently.** Each has its own lag, failures and deployment cycle. A consumer that cannot process an event (a "poison pill") must not block its partition forever; move it to a retry or dead-letter topic ([[c11-dlq]]).

## Event Brokers and Loose Coupling {#c11-event-brokers}

An **event broker** is the infrastructure that receives events from producers and delivers them to consumers: Kafka, RabbitMQ, Amazon SNS/SQS, Google Pub/Sub, Azure Event Hubs, or Redis Streams. In EDA it is the intermediary that lets producers and consumers avoid knowing about each other. **Loose coupling** is the property that one component can change, fail or be replaced with little effect on others.

### What the broker decouples

A broker removes three kinds of coupling that a direct call has:

- **Location and identity.** The producer addresses a topic, not a host or service. Consumers can be added, removed or moved without the producer knowing.
- **Time.** Producer and consumer need not be running at the same moment. With Kafka's retention, a consumer down for an hour catches up; with direct HTTP, the call simply fails.
- **Rate.** The broker buffers bursts. If orders spike to ten times normal, the topic absorbs them and consumers work through the backlog at their own pace instead of collapsing.

```mermaid title="Fan-out through a broker"
flowchart LR
  OS[Order service] -->|OrderPlaced| K[(Kafka topic: orders)]
  K --> INV[Inventory]
  K --> PAY[Payment]
  K --> EM[Email]
  K --> AN[Analytics]
  K --> FR["Fraud (added later)"]
```

Adding the fraud service required no change to the order service: it is a new consumer group on an existing topic.

### What stays coupled

Loose is not zero. Consumers are coupled to the **event schema**: rename a field and every consumer that reads it breaks. This is why schemas are versioned, governed with a schema registry, and evolved with compatibility rules ([[c11-schema-registry]], [[c11-schema-evolution]]). Consumers are also coupled to the **semantics** of events — what "placed" means — which needs documentation, often an event catalogue. And the whole system is coupled to the broker's availability, which is why brokers are replicated clusters.

### Costs of brokered communication

The flexibility has a price. A business process no longer appears in one place in the code; it emerges from several consumers reacting, which makes it harder to understand and debug. Propagate a correlation or trace id in event headers so distributed tracing can stitch the flow together, and monitor consumer lag as a primary health signal. Data across services becomes **eventually consistent**: right after checkout, the customer's order history (owned by another service) may not show the order yet. And synchronous APIs do not disappear: a user who clicks "check stock" needs an answer now, and that is still a request. EDA is for propagating changes, not for every interaction.

## Event Store and Replay {#c11-event-store}

An **event store** is durable storage that keeps events in the order they occurred so they can be read again later. **Replay** is reprocessing stored events from some earlier point to rebuild state, fix a bug's effects, or feed a new consumer. A Kafka topic with sufficient retention (or with compaction) acts as an event store; dedicated databases such as EventStoreDB, or an append-only table in a relational database, are others.

### Three ways to use events

Martin Fowler's well-known classification distinguishes patterns that are often confused:

| Pattern | What the event carries | Source of truth | Consumer needs |
|---|---|---|---|
| **Event notification** | Minimal: "order 42 changed" plus an id | Producer's database | Calls back to the producer's API for details |
| **Event-carried state transfer** | The relevant state: lines, totals, customer | Producer's database; consumers keep local copies | Nothing else; works when producer is down |
| **Event sourcing** | Every state change, as the primary record | The event log itself | State is computed by folding events |

Event notification keeps events small but recreates runtime coupling: if the order API is down, consumers cannot get details, and many consumers calling back can overload it. Event-carried state transfer removes that, at the cost of larger events and duplicated data in consumers. **Event sourcing** goes furthest: the service does not store "current order state" at all as its source of truth; it stores the sequence `OrderPlaced`, `ItemAdded`, `OrderPaid`, and current state is derived by replaying them, usually with periodic snapshots to avoid replaying from the very beginning. Event sourcing gives a complete audit history and the ability to answer "what was the state on 1 March?", but makes schema changes, deletion requests (for example under GDPR) and querying harder. It is a choice for specific domains, not a default; see [[d5-event-sourcing]].

### Replay in practice

With Kafka, replay means resetting a consumer group's offsets — for example with `kafka-consumer-groups.sh --reset-offsets --to-datetime ... --execute` while the group is stopped — or starting a new group with `auto.offset.reset=earliest`. Common reasons are:

- A consumer had a bug that wrote wrong values; fix it and reprocess the affected period.
- A new service needs historical data; it reads the topic from the start.
- A read model's schema changed; rebuild it from scratch into a new table and switch over.

Replay is only safe if consumers are idempotent and if side effects are controlled. Replaying `OrderPlaced` into an analytics table is harmless; replaying it into the email service sends every customer their confirmation again. Separate pure state-building consumers from side-effecting ones, or give side-effecting consumers a way to recognise events they have already acted on.

Retention bounds replay. A topic kept for seven days can only replay seven days. If you need full history, use longer or infinite retention (`retention.ms=-1`), compaction for "latest per key" history, or archive events to object storage.

## CQRS with Event Streams {#c11-cqrs}

**Command Query Responsibility Segregation (CQRS)** is the pattern of using separate models for changing data (the **command** or write side) and for reading it (the **query** or read side). With event streams, the write side publishes events describing each change, and one or more read sides consume those events to build **read models** (also called projections or materialised views) shaped for specific queries.

### Why separate them

A single model must serve both writes, which need validation, invariants and normalised data, and reads, which want denormalised, pre-joined, quickly searchable data. As queries multiply — "revenue per customer", "orders awaiting shipment by warehouse", full-text product search — one schema serves none of them well. CQRS lets each read model use the store that fits: a relational summary table, an Elasticsearch index, a Redis sorted set for a leaderboard.

```mermaid title="CQRS with Kafka"
flowchart LR
  C[Client] -->|command| W[Order service: write model]
  W -->|"events via outbox"| K[(orders topic)]
  K --> R1["Revenue projection (SQL)"]
  K --> R2["Search projection (Elasticsearch)"]
  C -->|query| R1
  C -->|query| R2
```

### Worked example

The program below is a plain Java model of the essentials: an append-only store, subscribers, an idempotent projection that maintains revenue per customer, and a full rebuild by replay. A real system would put Kafka where `store` and `subscribers` are.

```java title="OrderEvents.java"
import java.util.*;
import java.util.function.Consumer;

public class OrderEvents {
    sealed interface OrderEvent permits OrderPlaced, OrderCancelled {
        String eventId();
        String orderId();
    }
    record OrderPlaced(String eventId, String orderId, String customer, int totalCents)
            implements OrderEvent {}
    record OrderCancelled(String eventId, String orderId) implements OrderEvent {}

    // The "broker": an append-only store plus subscribers it pushes to.
    static final List<OrderEvent> store = new ArrayList<>();
    static final List<Consumer<OrderEvent>> subscribers = new ArrayList<>();

    static void publish(OrderEvent e) {
        store.add(e);
        subscribers.forEach(s -> s.accept(e));
    }

    // Read model (CQRS query side): revenue per customer, built only from events.
    static final Map<String, Integer> revenue = new TreeMap<>();
    static final Map<String, OrderPlaced> placed = new HashMap<>();
    static final Set<String> seen = new HashSet<>(); // idempotency: processed event ids

    static void project(OrderEvent e) {
        if (!seen.add(e.eventId())) {
            System.out.println("skip duplicate " + e.eventId());
            return;
        }
        switch (e) {
            case OrderPlaced p -> {
                placed.put(p.orderId(), p);
                revenue.merge(p.customer(), p.totalCents(), Integer::sum);
            }
            case OrderCancelled c -> {
                OrderPlaced p = placed.get(c.orderId());
                revenue.merge(p.customer(), -p.totalCents(), Integer::sum);
            }
        }
    }

    public static void main(String[] args) {
        subscribers.add(OrderEvents::project);
        subscribers.add(e -> System.out.println("email service saw " + e.getClass().getSimpleName()
                + " for " + e.orderId()));

        publish(new OrderPlaced("e1", "o1", "ana", 4_000));
        publish(new OrderPlaced("e2", "o2", "ben", 2_500));
        publish(new OrderPlaced("e3", "o3", "ana", 1_000));
        publish(new OrderCancelled("e4", "o1"));
        project(store.get(1)); // redelivery of e2 (at-least-once)
        System.out.println("revenue " + revenue);

        // Rebuild the read model from scratch by replaying the store.
        revenue.clear(); placed.clear(); seen.clear();
        store.forEach(OrderEvents::project);
        System.out.println("rebuilt " + revenue + " from " + store.size() + " events");
    }
}
```

```output
email service saw OrderPlaced for o1
email service saw OrderPlaced for o2
email service saw OrderPlaced for o3
email service saw OrderCancelled for o1
skip duplicate e2
revenue {ana=1000, ben=2500}
rebuilt {ana=1000, ben=2500} from 4 events
```

Step through it. Each `publish` appends to the store and pushes to both subscribers, so the projection and the email service each see all four events — fan-out. Ana places orders of 4,000 and 1,000 cents and cancels the first, so her revenue is 1,000; Ben's is 2,500. The line `project(store.get(1))` simulates the broker redelivering `e2`, which happens under at-least-once delivery; the `seen` set recognises the id and skips it, so Ben is not counted twice. Without that check his total would read 5,000. Finally the read model is wiped and rebuilt from the store, producing the identical result — the property that lets you change a projection's logic and recompute it.

The sealed interface and pattern-matching `switch` (Java 21) make the projection exhaustive: adding a third event type without handling it is a compile error. In production, the `seen` set would be a table updated in the same transaction as the read model, and the projection would also need to handle a cancel arriving for an order it has not seen (here `placed.get` would return `null`), which per-order keys and partition ordering prevent in Kafka.

### Eventual consistency

The read side always lags the write side by however long the event takes to flow through. A user who places an order and immediately opens "my orders" may not see it. Typical mitigations: return the new state directly from the command response, show the pending item optimistically in the UI, or have the client wait until the read model has processed the event's offset or version. If the business genuinely needs read-your-writes on every query, CQRS with asynchronous projections is the wrong fit for that query.

CQRS does not require event sourcing; the write side can be an ordinary database that publishes events through an outbox. It also adds moving parts, so use it where read and write needs truly diverge, not for simple CRUD.

## Event Granularity and Best Practices {#c11-event-granularity}

**Event granularity** is how much one event represents and how much data it carries: a fine-grained `CustomerEmailChanged` versus a coarse `CustomerUpdated` with the whole customer, or a single `OrderPlaced` versus separate events per line item. Getting it right decides whether events remain useful and stable as consumers multiply.

### Choosing the size of an event

**Model business facts, not database changes.** `OrderShipped` tells consumers something meaningful. A row-level change "status column updated from 3 to 4" leaks the producer's internal schema, forcing consumers to understand it and breaking them when it changes. CDC streams of raw tables are useful for data integration but are a poor public contract between services; publish domain events, or transform raw changes into them.

**Prefer intention-revealing events over generic updates.** `CustomerUpdated` forces every consumer to diff old and new to find out what happened. `CustomerAddressChanged` lets the shipping service subscribe to exactly what it needs. Too fine, though, and one business action becomes ten events that consumers must reassemble, possibly from different partitions. A good test: one event per business action a domain expert would name.

**Carry enough state to avoid call-backs**, but not everything. Include what consumers need to act — ids, the changed values, amounts, and useful context such as currency — so they do not need to query the producer (event-carried state transfer). Avoid embedding huge blobs; Kafka's default maximum record size is about 1 MB, and large payloads hurt throughput. Store large documents elsewhere and reference them.

### Best practices checklist

- **Name events in the past tense** within the domain language: `PaymentCaptured`, not `CapturePayment` or `PaymentEvent`.
- **Give every event a unique id and occurrence time**, plus the aggregate id and ideally a version or sequence number, so consumers can deduplicate and detect out-of-order updates.
- **Key by aggregate id** so all events for one entity are ordered on one partition.
- **Use an explicit, versioned schema** (Avro, Protobuf or JSON Schema) and evolve it compatibly — add optional fields, never repurpose or remove required ones without a migration ([[c11-compatibility-modes]], [[c11-breaking-changes]]).
- **Put metadata in headers**: trace id, correlation id, schema version, source service.
- **Publish reliably** with the outbox pattern; never fire-and-forget after a commit.
- **Design consumers to be idempotent** and to tolerate unknown fields and unknown event types.
- **One topic per event stream with clear ownership.** Only the owning service publishes to its topics. Grouping related event types of one aggregate in one topic preserves their relative order; splitting them across topics loses it. See [[c11-topic-naming]].
- **Document events in a catalogue**: meaning, schema, owner, and who consumes them.
- **Avoid event loops**: service A reacting to B's event by publishing one that B reacts to, and so on. Map flows and watch for cycles.

> [!WARNING] Events are a public API
> Once other teams consume an event, its schema and meaning are a contract as binding as a REST endpoint. Treat breaking changes the same way: version, run old and new side by side, and migrate consumers before removing anything.

## In real systems

A typical Spring Boot service writes the order and an outbox row in one `@Transactional` method; Debezium streams the outbox table to an `orders` topic keyed by order id; inventory, payment and notification services consume with separate `group.id`s and idempotent handlers; failures go to retry and dead-letter topics; a projection service builds customer-facing order history in PostgreSQL and a search index; every event carries a `traceparent` header so traces span services. Business processes spanning services are coordinated with sagas — compensating events such as `PaymentFailed` triggering `StockReleased` — rather than distributed transactions.

## Trade-offs and alternatives

EDA gives loose coupling, independent scaling and deployment, resilience to consumer outages, cheap addition of new consumers, and an audit trail with replay. It costs eventual consistency, harder debugging and tracing, schema governance, duplicate handling, and infrastructure to run.

Synchronous REST or gRPC is simpler and better when the caller needs an immediate answer or strong consistency. Batch ETL suffices when data can be hours old. A shared database between services looks easy but couples every service to one schema and is generally considered an anti-pattern. Most real systems mix styles: synchronous queries, asynchronous events for propagating changes.

## Common mistakes

- **Dual writes** — committing to the database and publishing separately, losing or inventing events on failure. Use an outbox.
- **Commands disguised as events** — `SendWelcomeEmail` published "as an event" couples the producer to the consumer.
- **Non-idempotent consumers** — redelivery double-charges or double-counts.
- **Leaking table schemas** as the event contract.
- **No dead-letter handling** — one malformed event blocks a partition indefinitely.
- **Assuming read-your-writes** across services after an event.

## Interview perspective

**"Design an order flow with Kafka."** Order service writes order plus outbox in one transaction; relay publishes `OrderPlaced` keyed by order id; inventory, payment and email consume in separate groups, idempotently; saga with compensating events for failures; DLQ; tracing. Strong candidates raise the dual-write problem before being asked.

**"EDA versus REST?"** Coupling in time, location and rate; who knows about reactions; consistency and debuggability costs; use both.

**"Event notification versus event sourcing?"** Notification carries an id and leaves truth in the producer's database; event sourcing makes the log the source of truth and derives state by replay.

```quiz
Q: The order service commits an order to PostgreSQL and then publishes `OrderPlaced`, but crashes between the two steps. What is the problem and the standard fix?
- [ ] Kafka will publish the event automatically when the service restarts
- [x] The event is lost; write it to an outbox table in the same transaction and relay it to Kafka
- [ ] The order is rolled back automatically, so nothing is wrong
> The database and Kafka do not share a transaction, so a crash between the two writes loses the
> event while the order stays committed. The outbox makes the event part of the database commit,
> and a relay publishes it afterwards, possibly more than once, which is why consumers dedupe.
```

```quiz
Q: Which name is a well-designed event rather than a command?
- [ ] `ReserveInventory`
- [ ] `SendInvoiceEmail`
- [x] `OrderPlaced`
> An event records a fact that already happened, in the past tense, and does not name who must
> react. The other two instruct a specific receiver, which couples the sender to that receiver.
```

```quiz
Q: A user places an order and the "My orders" page, served by a CQRS read model, does not show it for a second. Why?
- [ ] The write failed and will be retried
- [x] The read model is updated asynchronously from events and lags the write side
- [ ] Kafka delivers events in random order
> Projections consume events after they are published, so the read side is eventually
> consistent. The write succeeded; mitigations include returning state from the command or
> showing the item optimistically.
```

## Practice

1. Extend `OrderEvents` with an `OrderShipped` event and a second projection that lists unshipped orders. Confirm the compiler forces you to handle the new case.
2. Make the projection tolerate an `OrderCancelled` for an unknown order without throwing, and explain when that situation could arise.
3. For a library-loan system, list five domain events with names, keys and payload fields, and identify which consumers need event-carried state versus notification.

## Quick revision {#quick-revision}

- EDA: services publish past-tense facts; subscribers react independently via a broker.
- Event (fact, cannot be refused) vs command (request to a named receiver).
- Producers: publish only after durable change; avoid dual writes with the transactional outbox.
- Consumers: at-least-once delivery → idempotent; per-partition order → key by aggregate id; DLQ for poison pills.
- Broker decouples location, time and rate; schema and semantics remain coupled.
- Patterns: event notification (id only), event-carried state transfer (payload), event sourcing (log is truth).
- Replay: reset offsets or new group from earliest; bounded by retention; beware side effects.
- CQRS: write model emits events; read models are projections per query; eventually consistent; does not require event sourcing.
- Granularity: one event per named business action, enough state to avoid call-backs, no raw table changes, versioned schemas, ids and timestamps, headers for trace ids.

## Key takeaways {#key-takeaways}

- Event-driven architecture moves knowledge of reactions from the producer to the consumers, which is what makes adding new behaviour cheap.
- Brokers decouple services in location, time and rate, but schemas and meanings remain contracts.
- Reliable EDA rests on two disciplines: the outbox for publishing and idempotency for consuming.
- A durable event store enables replay and CQRS read models, as long as side effects are controlled.
- Well-designed events are past-tense business facts with ids, keys and versioned schemas — a public API, not a database dump.
