---
summary: A saga runs one business transaction across several services as a chain of local transactions, undoing completed steps with compensating actions when a later step fails. This lesson teaches sagas on Kafka, how to choose between orchestration and choreography, and the operational side of running Kafka in production — lag monitoring, security and a go-live checklist.
difficulty: advanced
minutes: 60
objectives:
  - Explain why cross-service work cannot use one ACID transaction and how a saga replaces it with local transactions and compensations
  - Design compensating actions that are idempotent and handle the visible intermediate states
  - Compare orchestration and choreography and choose one for a given workflow
  - Interpret consumer lag and design alerts that catch stalled or slow consumers
  - Configure TLS, SASL and ACLs and apply a production checklist for a Kafka-based system
---

## Introduction

Placing an order in a microservice shop touches several services, each with its own database: the order service records the order, the inventory service reserves stock, the payment service charges the card, the shipping service books a courier. In a monolith with one database, all of that would be one `@Transactional` method, and a failure in any step would roll everything back.

Across services there is no shared transaction to roll back. Distributed two-phase commit (2PC) exists, but it holds locks in every participant while a coordinator waits for votes, it blocks if the coordinator dies at the wrong moment, and many systems (including Kafka and most managed cloud databases used this way) do not take part in it. [[d4-distributed-transactions]] covers why it is avoided.

A **saga** is the standard alternative. It splits the business transaction into a sequence of **local transactions**, one per service, each committed immediately. If a later step fails, the saga runs **compensating transactions** for the steps that already committed: release the stock, refund the payment. The overall result is either "all steps done" or "all completed steps compensated", reached through **eventual consistency** rather than one atomic commit.

The second half of this lesson covers what you need once sagas and other event flows run on Kafka in production: watching consumer lag, securing the cluster, and a checklist for going live.

## Before you start

- **The outbox pattern** — how a service reliably publishes an event after a local commit. See [[c11-outbox]].
- **Idempotent consumers and retries** — handling repeated messages safely. See [[c11-idempotent-consumers]] and [[c11-retries]].
- **Consumer groups and offsets** — how consumers track progress through partitions. See [[c11-consumer-groups]].
- **Replication and acks** — how Kafka keeps data durable. See [[c11-replication-factor]] and [[c11-acks]].

## The intuition

Booking a holiday is a saga you have done by hand. You book the flight, then the hotel, then the rental car. If the car is unavailable, you do not travel back in time; you cancel the hotel and the flight, perhaps paying a cancellation fee. Each booking was real and visible to others while it existed, and each cancellation is a new action with its own rules.

That gives the three properties to remember. Each step **commits for real**. Undo is a **business action**, not a database rollback, and it may not restore the exact previous state (a fee, an apology email). Between steps, the world can **see the partial state**: for a few seconds a hotel room is held for a trip that will not happen.

## How a saga works

A saga is defined by its steps and, for each step, its compensation:

| Step | Local transaction | Compensation |
|---|---|---|
| 1 | Order service: create order as `PENDING` | Mark order `CANCELLED` |
| 2 | Inventory: reserve 1 unit | Release the reservation |
| 3 | Payment: charge the card | Refund the charge |
| 4 | Shipping: book courier | (last step; if it fails, compensate 3, 2, 1) |
| 5 | Order service: mark order `CONFIRMED` | none needed |

Compensations run in **reverse order** of completion, because later steps may depend on earlier ones: you refund before you release stock, and you cancel the order last. Some steps have no meaningful undo (an email already sent). Put such steps after the point where the saga can no longer fail; the step after which everything else is guaranteed to succeed or be retried is often called the **pivot**.

Because each step commits independently, a saga gives up the **I** of ACID: other requests can observe intermediate states. Designs counter this with **semantic locks**, business states such as `PAYMENT_PENDING` that tell other operations "this order is mid-flight, do not ship or edit it", and with UI that shows "processing" rather than pretending the order is final.

Every step and every compensation must be **idempotent**. Messages are delivered at least once (the outbox guarantees that), so "refund order 42" may arrive twice; the payment service must refund only once, typically by recording a processed command id.

### Worked example: an orchestrated saga in plain Java

This program runs the reserve, charge and ship steps for two customers. Alice can pay; Bob cannot, so his saga compensates the stock reservation.

```java title="SagaDemo.java"
import java.util.*;

public class SagaDemo {
    // One saga step: a forward local transaction plus the business action that undoes it.
    record Step(String name, Runnable action, Runnable compensation) {}

    static class StepFailed extends RuntimeException {
        StepFailed(String msg) { super(msg); }
    }

    static boolean run(String orderId, List<Step> steps) {
        Deque<Step> completed = new ArrayDeque<>();
        for (Step step : steps) {
            try {
                step.action().run();
                completed.push(step);          // remember it so we can undo it later
                System.out.println(orderId + ": " + step.name() + " done");
            } catch (StepFailed e) {
                System.out.println(orderId + ": " + step.name() + " failed (" + e.getMessage() + ")");
                // Undo in reverse order: the newest completed step is compensated first.
                while (!completed.isEmpty()) {
                    Step done = completed.pop();
                    done.compensation().run();
                    System.out.println(orderId + ": compensated " + done.name());
                }
                return false;
            }
        }
        return true;
    }

    public static void main(String[] args) {
        Map<String, Integer> stock = new HashMap<>(Map.of("book", 1));
        Map<String, Integer> balance = new HashMap<>(Map.of("alice", 30, "bob", 5));

        for (String customer : List.of("alice", "bob")) {
            String orderId = "order-" + customer;
            List<Step> steps = List.of(
                new Step("reserve stock",
                    () -> {
                        if (stock.get("book") < 1) throw new StepFailed("out of stock");
                        stock.merge("book", -1, Integer::sum);
                    },
                    () -> stock.merge("book", 1, Integer::sum)),
                new Step("charge 20",
                    () -> {
                        if (balance.get(customer) < 20) throw new StepFailed("insufficient funds");
                        balance.merge(customer, -20, Integer::sum);
                    },
                    () -> balance.merge(customer, 20, Integer::sum)),
                new Step("schedule shipment", () -> {}, () -> {}));
            boolean ok = run(orderId, steps);
            System.out.println(orderId + " -> " + (ok ? "COMPLETED" : "CANCELLED")
                + " stock=" + stock + " balance=" + balance);
            if (customer.equals("alice")) stock.put("book", 1); // restock for the next order
        }
    }
}
```

```output
order-alice: reserve stock done
order-alice: charge 20 done
order-alice: schedule shipment done
order-alice -> COMPLETED stock={book=0} balance={bob=5, alice=10}
order-bob: reserve stock done
order-bob: charge 20 failed (insufficient funds)
order-bob: compensated reserve stock
order-bob -> CANCELLED stock={book=1} balance={bob=5, alice=10}
```

The `completed` deque is the heart of it: every successful step is pushed, and on failure steps are popped and compensated newest first. For Bob, the reservation committed, the charge failed, and the reservation was released, so stock returns to 1. (The order in which `HashMap` prints `bob` and `alice` is not specified by Java; it is stable for these keys on OpenJDK 21 but should not be relied on.)

The demo leaves out what makes real sagas hard, and those gaps are the point of the next sections. Each step here is a method call; in production it is a message to another service that may time out, be delivered twice, or arrive while that service is down. The `completed` deque lives in memory; a real orchestrator persists saga state in a **saga log** table (`saga_id`, current step, status such as `RUNNING`, `COMPENSATING`, `DONE`) so it can resume after a crash. And a compensation can fail too; after bounded retries it goes to a dead-letter queue ([[c11-dlq]]) and a human.

## Choreography vs Orchestration {#c11-choreography-orchestration}

A saga needs something to decide which step runs next. There are two ways to arrange that. In **orchestration**, one component, the **orchestrator**, holds the workflow and tells each service what to do. In **choreography**, there is no central controller: each service listens for events and reacts by doing its step and publishing a new event. The system-design comparison is also in [[d4-saga]]; this section focuses on how each looks on Kafka.

### Orchestration

The orchestrator (often a dedicated "order saga" component inside the order service) sends **commands** and receives **replies**:

```mermaid title="Orchestrated order saga"
sequenceDiagram
  participant O as Saga orchestrator
  participant I as Inventory
  participant P as Payment
  O->>I: ReserveStock(order 42)
  I-->>O: StockReserved
  O->>P: ChargeCard(order 42)
  P-->>O: PaymentFailed
  O->>I: ReleaseStock(order 42)
  I-->>O: StockReleased
  O->>O: mark saga CANCELLED
```

On Kafka this usually means a command topic per service (`inventory.commands`) and a reply topic for the orchestrator. The orchestrator stores the saga state, so one query answers "where is order 42 stuck?". The flow is readable in one place, timeouts are easy to add ("no payment reply in 30 s, compensate"), and changing the order of steps touches one component. The costs are a component that knows about every participant, and the risk of turning it into a "god service" that holds business logic belonging to the participants. Workflow engines such as Temporal and Camunda are orchestrators with durable state, retries and timers built in.

### Choreography

Each service subscribes to the events it cares about:

```mermaid title="Choreographed order saga"
flowchart LR
  O["Order: OrderPlaced"] --> I["Inventory reserves: StockReserved"]
  I --> P["Payment charges: PaymentCompleted or PaymentFailed"]
  P -->|PaymentCompleted| S["Shipping books courier"]
  P -->|PaymentFailed| R["Inventory releases stock"]
  P -->|PaymentFailed| C["Order marks CANCELLED"]
```

Here there are only **events** (facts about what happened), no commands. Services stay loosely coupled: adding a loyalty-points service means subscribing it to `PaymentCompleted`, with no change elsewhere. The cost is that the workflow exists nowhere as code. To learn what happens after `OrderPlaced` you read several services. Tracing a stuck order means correlating events across topics by an order id or correlation id. As steps grow, it becomes easy to create **cyclic dependencies** where events trigger each other in loops, and hard to answer "which state is order 42 in?" without building a separate view.

### Choosing

| Question | Orchestration | Choreography |
|---|---|---|
| Where is the workflow defined? | One orchestrator | Spread across subscribers |
| Coupling | Orchestrator knows every participant | Services know only events |
| Visibility of a single saga | Query the saga state | Correlate events across topics |
| Adding a step | Change the orchestrator | Add a subscriber (may need new events) |
| Timeouts and deadlines | Natural, in one place | Each service must own its own |
| Fits best | Many steps, branching, deadlines, audits | Few steps, independent reactions |

A practical rule: choreography suits two or three steps where each reaction is independent; once there are branches, timeouts or an auditor asking "show me every order stuck in payment", orchestration pays for itself. Both styles depend on the same foundations: every message published through an outbox, every handler idempotent, and every event carrying the saga or order id as a correlation id and Kafka key so that one saga's messages stay ordered within a partition.

## Lag, Throughput & Alerting {#c11-consumer-lag-alerting}

**Consumer lag** is how far a consumer group is behind the newest data in a partition: the partition's **log-end offset** (the offset the next produced record will get) minus the group's **committed offset** (the next record the group will read). If the log-end offset is 10,500 and the committed offset is 10,200, lag is 300 records. Lag is the single most important health signal for a saga or any event pipeline, because a saga step that is 20 minutes behind means customers waiting 20 minutes for confirmation. The concept itself is introduced in [[c11-consumer-lag]]; this section is about reading it and alerting on it.

You can see lag per partition with the tool that ships with Kafka:

```bash title="terminal"
bin/kafka-consumer-groups.sh --bootstrap-server localhost:9092 \
  --describe --group payment-service
```

The output has one row per partition with columns including `TOPIC`, `PARTITION`, `CURRENT-OFFSET`, `LOG-END-OFFSET`, `LAG` and `CONSUMER-ID`. (Not run here; the column set is from the Kafka 3.x and 4.x tool.) The client also exposes lag as metrics: the Java consumer reports `records-lag-max` and per-partition `records-lag`, and tools such as Burrow, Kafka Exporter for Prometheus, or a managed provider's console compute lag for every group.

### Reading lag correctly

A lag number on its own is ambiguous. 50,000 records of lag on a topic that receives 100,000 records a second is half a second of delay; on a topic receiving ten records a minute it is days. Three readings are more useful:

- **Lag trend.** Steady lag that goes up and down with traffic is normal. Lag that grows without limit means the consumers' **throughput** (records processed per second) is below the produce rate.
- **Time lag.** Convert records to time, either lag divided by the consume rate, or "now minus the timestamp of the last consumed record". Alerts in seconds match how users feel delay.
- **Per-partition shape.** Lag on one partition only points to a hot key, a poison message being retried, or one stuck consumer instance. Lag on all partitions points to a slow downstream dependency or too few consumers.

A **stalled consumer** is the dangerous case: committed offsets stop moving while lag grows. This happens when a handler loops on a poison message, when a consumer is stuck in a rebalance cycle ([[c11-consumer-groups]]), or when the process is alive but blocked on a downstream call with no timeout. An alert on "offset has not advanced for N minutes while lag is above zero" catches it even when absolute lag is still small.

### Improving throughput

When lag grows because consumers are too slow, the options in order of preference: make each record cheaper (batch database writes, avoid one HTTP call per record); add consumer instances, up to the number of partitions, since a partition is read by at most one consumer in a group; increase partitions if instances are already equal to partitions (this changes key-to-partition mapping for new records, so plan it); and move slow, retryable failures to retry topics ([[c11-retry-topics]]) so they stop blocking healthy records.

### What to alert on

Alert on symptoms that need a human, and send the rest to dashboards. A reasonable starting set for a saga:

| Alert | Why |
|---|---|
| Time lag above the business target (for example payment step more than 60 s behind for 5 min) | Users are waiting |
| Committed offset not advancing for 10 min while lag is above 0 | Stalled consumer or poison message |
| Dead-letter topic receiving messages | Some step or compensation needs manual handling |
| Sagas in `RUNNING` or `COMPENSATING` older than their deadline | Stuck workflows not visible as lag |
| Outbox oldest-unsent age rising | Events are not leaving the producer service |

Use a duration ("for 5 minutes") on lag alerts, because short spikes after a deployment or rebalance are normal and paging on them trains people to ignore alerts.

## TLS, SASL & ACLs {#c11-kafka-security}

A default Kafka listener uses `PLAINTEXT`: no encryption, no authentication and, unless an authorizer is configured, no access control. Anyone who can reach the port can read payment events or publish a fake `PaymentCompleted`. Securing Kafka involves three separate layers: **TLS** encrypts traffic, **SASL** (Simple Authentication and Security Layer) or TLS client certificates prove who the client is, and **ACLs** (access control lists) decide what that identity may do.

### Encryption with TLS

Each broker listener has a security protocol: `PLAINTEXT`, `SSL` (TLS; Kafka's config keeps the older name), `SASL_PLAINTEXT` or `SASL_SSL`. With `SSL` or `SASL_SSL`, clients and brokers perform a TLS handshake ([[c4-tls]]), and the client verifies the broker's certificate against a trust store. Production clusters use `SASL_SSL` or `SSL` for client traffic and also encrypt inter-broker and controller traffic. TLS costs some CPU, and it disables Kafka's zero-copy transfer for consumers on that listener, because data must be encrypted in user space; on modern hardware this is usually acceptable.

### Authentication: mTLS or SASL

There are two common ways to identify clients. **Mutual TLS (mTLS)** ([[c4-mtls]]): with `ssl.client.auth=required`, the client presents its own certificate and the certificate's distinguished name becomes the principal. **SASL** runs an authentication exchange over the connection. The mechanisms Kafka supports are:

| Mechanism | How it works | Notes |
|---|---|---|
| `PLAIN` | Username and password | Only safe over TLS; credentials are sent as given |
| `SCRAM-SHA-256` / `SCRAM-SHA-512` | Salted challenge-response; password never sent | Credentials stored in the cluster metadata |
| `GSSAPI` | Kerberos | Common in enterprises with Active Directory |
| `OAUTHBEARER` | OAuth 2 bearer tokens | Fits identity providers and short-lived tokens |

A Java client configured for SCRAM over TLS:

```properties title="client.properties"
bootstrap.servers=broker1:9093
security.protocol=SASL_SSL
sasl.mechanism=SCRAM-SHA-512
sasl.jaas.config=org.apache.kafka.common.security.scram.ScramLoginModule required \
  username="payment-service" password="${PAYMENT_KAFKA_PASSWORD}";
ssl.truststore.location=/etc/kafka/truststore.jks
```

The `${...}` placeholder stands for a secret injected by your platform; never commit the password itself. Each service should get its own identity, so a leaked credential is limited to one service and the audit trail shows who did what.

### Authorization with ACLs

Once a client is authenticated as a **principal** such as `User:payment-service`, the broker's authorizer checks each request against ACLs. An ACL says: principal P is allowed (or denied) operation O on resource R from host H. Resources include topics, consumer groups, transactional ids and the cluster. In KRaft mode (the only mode in Kafka 4.0 and later), the authorizer is `org.apache.kafka.metadata.authorizer.StandardAuthorizer`, set with `authorizer.class.name`. With an authorizer enabled and `allow.everyone.if.no.acl.found=false` (the default), anything not explicitly allowed is denied.

For the payment service, which reads `orders` and writes `payments`:

```bash title="terminal"
bin/kafka-acls.sh --bootstrap-server broker1:9093 --command-config admin.properties \
  --add --allow-principal User:payment-service \
  --operation Read --topic orders --group payment-service

bin/kafka-acls.sh --bootstrap-server broker1:9093 --command-config admin.properties \
  --add --allow-principal User:payment-service \
  --operation Write --topic payments
```

(Shown for illustration; not run here.) Note that consuming needs `Read` on both the topic **and** the consumer group. A producer using idempotence or transactions may also need `IdempotentWrite` on the cluster (older versions) or `Write` on its transactional id. Grant the least privilege each service needs; a saga participant that can write to every topic can forge any step of every saga.

## Production Checklist {#c11-production-checklist}

A **production checklist** is the set of settings and practices to confirm before a Kafka-based system, sagas included, carries real traffic. Each item exists because a team lost data or had an outage without it.

### Durability

- **`replication.factor=3`** for important topics, so two brokers can be lost before data is ([[c11-replication-factor]]).
- **`min.insync.replicas=2`** together with producer **`acks=all`**: a write succeeds only when at least two replicas have it ([[c11-isr]]). With `acks=1`, a leader crash right after acknowledging can lose the record.
- **`enable.idempotence=true`** on producers (the default since Kafka 3.0, as long as conflicting settings are not overridden) so producer retries do not duplicate records ([[c11-idempotent-producer]]).
- **`unclean.leader.election.enable=false`** (the default) so an out-of-date replica never becomes leader and silently drops acknowledged writes.
- **Rack awareness** (`broker.rack`) so replicas of one partition land in different availability zones.

### Consumers and correctness

- Commit offsets **after** processing, never before, so a crash causes reprocessing rather than loss; make handlers idempotent to absorb that.
- Configure a dead-letter or retry topic for records that keep failing ([[c11-dlq]]), with a documented replay procedure ([[c11-dlq-replay]]).
- Size partitions for peak consumer parallelism and key messages by the entity whose order matters (order id for a saga).
- Set `max.poll.interval.ms` above your worst-case batch processing time, or a slow batch triggers a rebalance loop.

### Operations

- Monitor under-replicated partitions, offline partitions, controller health, broker disk usage, request latency, and consumer lag as described above.
- Set retention (`retention.ms`, `retention.bytes`) per topic deliberately, and keep enough disk headroom for a consumer outage to be replayed.
- Use a schema registry and compatibility rules so a producer change cannot break consumers.
- Practise broker restarts and rolling upgrades in a staging cluster.

### Security

- TLS on every listener, one authenticated identity per service, ACLs with least privilege, and secrets in a secret manager.

### Sagas specifically

- Every step and compensation idempotent; every event published through an outbox; saga state persisted with a deadline per step; a dashboard and alert for sagas stuck past their deadline; a runbook for compensations that end in the dead-letter topic.

## In real systems

Payment and e-commerce platforms run checkout as an orchestrated saga, often on Temporal or an in-house orchestrator over Kafka, because auditors and support staff need to look up one order's full history. Choreography is common for reactions that are not part of the core transaction: analytics, notifications, loyalty points. Teams frequently mix both: an orchestrated core saga emits events that choreographed side services consume.

## Trade-offs and alternatives

Sagas give each service ownership of its data and avoid cross-service locks, at the cost of compensation logic, visible intermediate states and harder debugging. Use a local transaction when the data can live in one database; consider redesigning service boundaries when two services always change together. Use 2PC only inside one technology that supports it well and when the participants are few and close. Choose a saga when a business process genuinely spans services or takes long enough (minutes, days, human approval) that holding locks is unthinkable.

## Common mistakes

> [!MISTAKE] Treating compensation as a rollback
> A refund is not "the charge never happened": the customer may have seen it on a statement, fees may apply, and the refund itself can fail. Design compensations as business operations with their own failure handling.

- **No compensation for early steps.** Teams write the happy path and the failure handler for the last step only, leaving stock reserved forever when payment fails.
- **Non-idempotent compensations.** A retried `ReleaseStock` that adds stock twice creates inventory from nothing.
- **Hiding intermediate states.** Showing "order confirmed" while payment is still pending leads to support tickets when the saga cancels. Expose `PENDING`.
- **Alerting on raw lag only.** A stalled consumer with small lag goes unnoticed; alert on offsets not advancing and on time lag.
- **One shared Kafka credential.** Every service can then write every topic, and a leak compromises all of them.

> [!INTERVIEW] What interviewers listen for
> For "payment succeeded but shipping failed", a strong answer refunds the payment and releases stock in reverse order, makes both idempotent, marks the order cancelled, persists saga state, and sends repeatedly failing compensations to a dead-letter queue with an alert.

## Interview perspective

Expect "design the order flow across inventory, payment and shipping". Walk through steps and compensations, choose orchestration or choreography with a reason, explain the outbox for publishing each step, and mention idempotency and semantic locks. Follow-ups include "saga versus 2PC" (availability and no cross-service locks versus atomic isolation), "how do you know a saga is stuck" (saga state with deadlines, lag and offset-progress alerts), and "how do you stop another service publishing fake payment events" (authenticated identities and ACLs on the topic).

```quiz
Q: In a saga, payment and shipping have both succeeded and the final "confirm order" step fails permanently. Which compensations run, and in what order?
- [ ] Only the failed step is retried; earlier steps are never undone
- [ ] Inventory release first, then refund, then shipping cancellation
- [x] Cancel shipping, then refund payment, then release inventory, newest completed step first
- [ ] The database rolls back all three services automatically
> Compensations undo completed steps in reverse order because later steps may depend on earlier ones. There is no automatic cross-service rollback; each compensation is a separate business transaction. In practice a final confirm step should be retried rather than compensated, which is why it belongs after the pivot.
```

```quiz
Q: A consumer group's lag is only 40 records, but its committed offset has not changed for 15 minutes while producers keep writing. What is the most likely problem?
- [ ] Nothing; 40 records of lag is healthy
- [x] The consumer is stalled, for example retrying a poison message or blocked on a call without a timeout
- [ ] The topic needs a higher replication factor
- [ ] The producer is using `acks=all`
> Small lag is not proof of health. A committed offset that stops moving while new records arrive means no progress is being made; lag will keep growing. Replication factor and `acks` affect durability, not consumer progress.
```

```quiz
Q: The payment service authenticates as `User:payment-service` and has an ACL allowing `Read` on topic `orders`, yet it is denied when it starts consuming with group `payment-service`. Why?
- [ ] SCRAM cannot be used with consumer groups
- [ ] ACLs only apply to producers
- [x] Consuming in a group also requires `Read` on the consumer group resource
- [ ] The topic must also allow `Write` for consumers
> Kafka checks the group resource when a consumer joins and commits offsets, so both the topic and the group need `Read`. Consumers do not need `Write` on the topic, and ACLs apply to all clients.
```

## Practice

1. Write the step and compensation table for a hotel booking saga (reserve room, charge deposit, send confirmation email). Where is the pivot, and why must the email come after it?
2. Extend `SagaDemo` so that a compensation can throw. Retry it twice, then print "sent to DLQ" and continue compensating the remaining steps.
3. Redraw the orchestrated diagram as choreography and list every event each service must subscribe to.
4. A topic receives 2,000 records per second and the group processes 1,500 per second. How fast does lag grow, and what are three ways to fix it?
5. Write the ACLs for a shipping service that consumes `payments` with group `shipping` and produces to `shipments`.

## Quick revision {#quick-revision}

- Saga: local transactions per service plus compensating transactions in reverse order on failure; no global lock.
- Compensations are idempotent business actions, not rollbacks; steps without undo go after the pivot.
- Intermediate states are visible: use semantic locks (`PAYMENT_PENDING`) and honest UI.
- Orchestration: central coordinator, commands and replies, saga state in one place. Choreography: services react to events, loose coupling, harder to trace.
- Publish every step via an outbox; key by order id; carry a correlation id.
- Lag = log-end offset minus committed offset; watch trend, time lag, per-partition shape, and offsets not advancing.
- Security: TLS (`SSL`/`SASL_SSL`), SASL (`SCRAM`, `OAUTHBEARER`, `GSSAPI`, `PLAIN` only over TLS) or mTLS, ACLs with least privilege; consumers need `Read` on topic and group.
- Checklist: RF 3, `min.insync.replicas=2`, `acks=all`, idempotent producer, no unclean election, rack awareness, commit after processing, DLQ, monitoring, schema registry.

## Key takeaways {#key-takeaways}

- A saga replaces one cross-service transaction with committed local steps and explicit undo actions.
- Because steps commit independently, design for partial states and duplicate messages from the start.
- Orchestration gives visibility and control; choreography gives loose coupling; choose by workflow complexity.
- Lag measured in time and offset progress tells you whether a saga is keeping up or stuck.
- An unsecured cluster lets anyone forge saga events; TLS, per-service identities and ACLs close that gap.
- Durable settings (`acks=all`, `min.insync.replicas`, replication factor 3) and good monitoring are what make sagas trustworthy in production.
