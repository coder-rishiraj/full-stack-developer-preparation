---
summary: A message queue lets one part of a system hand work to another without waiting for it, so spikes are absorbed, failures are retried and services can be scaled and deployed on their own. This lesson teaches how producers, brokers and consumers cooperate, when to use a work queue and when to fan events out with publish/subscribe, how acknowledgements, visibility timeouts and dead-letter queues give at-least-once delivery, how ordering is kept per key with partitions and consumer groups, and how to retry, park and replay messages that fail.
difficulty: intermediate
minutes: 110
objectives:
  - Explain what a producer, a broker and a consumer each guarantee, and trace a message from publish to acknowledgement, including what happens when any of the three crashes
  - Choose between a point-to-point work queue and publish/subscribe fan-out for a given workflow, and draw the resulting topology
  - Calculate queue depth, waiting time and drain time for a traffic spike, and pick a backpressure strategy for when the buffer fills
  - Configure acknowledgements, a visibility timeout and a dead-letter queue so that work is never lost and duplicates are harmless
  - Design per-key ordering with partitions or message groups, and a retry policy that separates transient failures from poison messages and supports replay
---

## Introduction

When a customer places an order, a lot has to happen: the payment is captured, stock is reserved, a confirmation email goes out, the warehouse gets a pick list, analytics records the sale, and a loyalty service adds points. If the order endpoint did all of that itself, one call after another, the customer would wait for the slowest of six services, and if the email provider were down, the order would fail even though nothing about the order itself was wrong.

A **message queue** fixes this by putting a durable buffer between the part of the system that *asks for work* and the part that *does it*. The order service writes a small message, "order 991 was paid", into the queue and returns to the customer at once. Other services read messages from the queue at their own pace, do their part, and tell the queue when they are finished. If one of them is slow or down, messages wait in the queue instead of failing the order.

That simple idea, **asynchronous work through a buffer**, is behind email sending, image and video processing, webhooks, payment reconciliation, search indexing, notification fan-out and most "do this later" features in real products. It also introduces new questions that synchronous code never had to answer. What if a worker crashes half-way through a message? What if the same message is delivered twice? What if the order of messages matters? What if one message can never be processed? How big can the backlog grow, and how long does it take to clear? This lesson answers each of them, with simulations you can run to watch queues absorb spikes, redeliver work, lose ordering and recover from outages.

## Before you start

- **Latency, throughput and Little's law** — the arithmetic that sizes queues and worker pools. See [[d4-performance-fundamentals]] and [[d4-queueing-saturation]].
- **Idempotency** — because queues deliver messages at least once, consumers must make duplicates harmless. See [[d4-idempotency]]; this lesson uses idempotency keys without re-deriving them.
- **Partitioning by key** — ordered queues split traffic by a key, exactly like database sharding. See [[d4-partitioning]] and [[d4-hot-partitions]].
- **Replication basics** help in the failure sections: brokers keep copies of messages on several machines. See [[d4-replication]].
- The companion lesson [[d5-streams]] covers log-based systems such as Kafka in depth; this lesson mentions them where they differ from classic queues.

## The intuition: the ticket rail in a restaurant kitchen

Picture a busy restaurant. Waiters take orders at tables and clip each order ticket onto a rail above the kitchen pass. Cooks take tickets from the rail, cook the dish, and spike the finished ticket. Nobody hands a ticket directly to a particular cook.

Every idea in this lesson has a place in that kitchen:

- The waiters are **producers**: they create work and do not wait for it to be done before serving the next table.
- The rail is the **broker**: it holds tickets in order and does not care who wrote them or who will cook them.
- The cooks are **consumers**: they pull the next ticket when they are free. Add a cook and the rail empties faster; nobody had to tell the waiters.
- When a coach of forty tourists arrives, the rail fills up but the waiters keep working. That is **load leveling**: the kitchen cooks at its own steady rate and the backlog drains after the rush.
- If the rail holds more tickets than the kitchen can cook in a reasonable time, the host stops seating new tables. That is **backpressure**.
- Spiking the ticket only after the plate leaves the pass is the **acknowledgement**. If a cook burns a hand and walks away, the ticket is still on the rail for someone else. That is **redelivery**.
- A ticket for a dish the kitchen cannot make ("the fish is off") gets pinned to a separate board for the manager instead of being retried forever. That is a **dead-letter queue**.
- A table's starter must come out before its main course, so one cook handles all courses for that table. That is **ordering by key**.

The analogy stops working in two places. Cooks can see a colleague collapse; a broker cannot tell a crashed consumer from a slow one, so it relies on timeouts, which is why duplicates happen. And a kitchen ticket is cooked exactly once because a human checks; in software, "exactly once" has to be engineered with idempotent handlers.

## Why synchronous calls break, and what a queue changes

Consider an order service that calls three downstream services directly over HTTP. Each call has its own latency and its own availability. If each is available 99.9% of the time, the chance that all three are up together is 0.999³ ≈ 99.7%, so the order endpoint can be available at best about 99.7% of the time: roughly 26 hours of downtime a year from its dependencies alone, instead of under 9 for any one of them ([[d4-availability-math]]). Its latency is the sum of the three calls (or the slowest one, if they run in parallel), and its throughput is capped by the slowest service.

With a queue between them, three things change:

1. **Temporal decoupling.** Producer and consumer no longer need to be running at the same moment. The order service only needs the broker to be up. If the email service is deployed, restarted or down for an hour, emails wait and go out later.
2. **Rate decoupling.** The producer can publish at 3,000 messages per second during a sale while consumers process at a steady 1,000. The difference accumulates in the queue and drains afterwards.
3. **Failure isolation.** A bug in the loyalty service makes its messages fail and retry; it does not fail orders, and it does not slow emails, provided each kind of work has its own queue.

What you give up is just as important. The order service can no longer tell the customer "your email has been sent", only "your order is confirmed and an email is on its way". The system becomes **eventually consistent**: for a while the order exists but the points have not been added. Messages may be delivered more than once, and sometimes out of order. And there is a new piece of infrastructure to run, monitor and pay for. A good design uses a queue for work that can happen *after* the response, and keeps work the user must see succeed (charging the card, for example) on the synchronous path or behind an explicit "pending" state.

```mermaid title="The same order flow, synchronous and queued"
flowchart LR
  subgraph Sync["Synchronous: the user waits for everything"]
    A1[Order API] --> B1[Payment]
    A1 --> C1[Email]
    A1 --> D1[Loyalty]
  end
  subgraph Async["Queued: the user waits only for the order"]
    A2[Order API] --> DB2[(Orders DB)]
    A2 --> Q[(Broker)]
    Q --> C2[Email workers]
    Q --> D2[Loyalty workers]
  end
```

Notice that in the queued version the order API depends on only two things, its database and the broker; the email and loyalty services have moved off the request path entirely.

## Queue vs publish/subscribe {#d5-queue-vs-pubsub}

Messaging systems deliver messages in two fundamentally different shapes, and choosing the wrong one is a common design mistake.

A **point-to-point queue**, also called a **work queue** or **task queue**, delivers each message to **exactly one** of the consumers reading it. Several consumers reading one queue are called **competing consumers**: they share the work, and adding consumers increases throughput. The message represents a *task to be done once*: "resize image 77", "send password-reset email to user 12", "charge invoice 5521". It would be a bug for two workers to both do the task, so the queue hands it to one.

**Publish/subscribe** (pub/sub) delivers each message to **every subscriber**. The producer publishes to a **topic**, and each interested service has its own **subscription**. The message represents a *fact that happened*: "order 991 was paid". The email service, the warehouse service and analytics all need to know, and each reacts in its own way. The producer does not know or care how many subscribers exist; new ones can be added without changing it.

The two shapes combine. In practice almost every pub/sub system gives each subscription its own queue of messages, and within one subscription the messages are shared among competing consumers. So "order 991 was paid" is copied once per subscribing *service*, and within each service exactly one *instance* processes it.

```mermaid title="Fan-out: one event, one queue per subscribing service, competing workers inside each"
flowchart LR
  P[Order service] -->|"OrderPaid"| T{{Topic: orders}}
  T --> QE[(Email queue)]
  T --> QW[(Warehouse queue)]
  T --> QA[(Analytics queue)]
  QE --> E1[Email worker 1]
  QE --> E2[Email worker 2]
  QW --> W1[Warehouse worker]
  QA --> A1[Analytics loader]
```

Read the diagram left to right: the topic copies the event three times (fan-out), and each queue then splits its copy among its own workers (competing consumers). If the warehouse worker is down, only the warehouse queue grows; email and analytics are unaffected.

### How real systems express the two shapes

| System | Point-to-point | Publish/subscribe | How fan-out plus sharing works |
|---|---|---|---|
| AWS | SQS queue | SNS topic, or EventBridge | SNS topic with one SQS queue subscribed per service |
| RabbitMQ | A queue bound to the default or a direct exchange | A fanout or topic exchange | The exchange routes a copy to every bound queue; consumers compete on each queue |
| Google Cloud Pub/Sub | One subscription with many subscribers | Many subscriptions on one topic | Each subscription gets every message; its subscribers share them |
| Azure Service Bus | Queue | Topic with subscriptions | Each subscription is a virtual queue |
| Kafka | One consumer group reading a topic | Several consumer groups on one topic | Each group gets every record; partitions are shared within a group ([[d5-streams]]) |
| Redis | A list with `BLMOVE`/`BRPOP`, or a stream with one consumer group | `PUBLISH`/`SUBSCRIBE` (fire and forget), or a stream with several groups | Plain Redis pub/sub keeps no messages for absent subscribers ([[c10-pubsub-limits]]) |

Two details in that table matter in interviews. First, **plain Redis pub/sub is not durable**: a subscriber that is disconnected when a message is published never sees it. It is fine for "push a live update to whoever is connected" and wrong for "make sure the warehouse ships this order". Second, Kafka is pub/sub at its core (every consumer group reads everything), and it gets queue-like sharing from partitions, which is why its ordering and scaling rules differ from SQS or RabbitMQ.

### Choosing between them

Use a **work queue** when the message is a command or task that must be done once, by whichever worker is free: thumbnail generation, sending a specific email, calling a webhook, running a report. Use **pub/sub** when the message is an event that several independent services may care about, especially when you expect new subscribers later: order placed, user signed up, price changed.

A useful test is to ask who decides what happens next. If the *producer* decides ("resize this image"), it is a command, and a queue fits. If each *consumer* decides ("an order was paid; I, the email service, will send a receipt"), it is an event, and pub/sub fits. Events keep the producer ignorant of its consumers, which is what lets teams add the loyalty service next quarter without touching the order service. The cost is that nobody owns the end-to-end workflow; when a business process needs steps in a strict sequence with compensation on failure, that is a saga or a workflow engine ([[d4-saga]], [[c11-saga]]), not a free-for-all of subscribers.

```quiz
Q: A ride-sharing app emits "trip completed". The payments service must charge the rider, the ratings service must prompt for a rating, and analytics must record the trip. Two instances of each service run. How should messages flow?
- [ ] One work queue shared by all six instances, so each event is processed once
- [x] A topic with one subscription (queue) per service; the two instances of each service compete on that service's queue
- [ ] A separate topic per instance, so each of the six instances receives every event
- [ ] Plain Redis PUBLISH/SUBSCRIBE, because it delivers to every connected subscriber
> Each *service* needs every event, which is pub/sub, but within a service only one *instance* should act on it, which is a work queue. One shared queue would give each event to only one of the six instances, so most trips would never be charged or rated. One topic per instance would make both payment instances charge the rider. Plain Redis pub/sub drops events for any instance that is restarting at the moment of publish, which is unacceptable for payments.
```

## Producer, broker and consumer {#d5-producer-consumer}

Every messaging system has three roles. The **producer** creates messages and sends them. The **broker** stores them durably and delivers them. The **consumer** receives messages, processes them and tells the broker when it is done. Most bugs in queue-based systems happen at the hand-off between two of these roles, so it is worth looking at what each one promises.

```mermaid title="The life of one message"
sequenceDiagram
  participant P as Producer
  participant B as Broker
  participant C as Consumer
  P->>B: publish(message)
  B->>B: store on disk, replicate
  B-->>P: confirm (message is safe)
  C->>B: receive / poll
  B-->>C: message + receipt handle
  Note over B: message hidden, not deleted
  C->>C: process, perform side effects
  C->>B: ack(receipt handle)
  B->>B: delete message
```

There are two hand-offs in that diagram, and each has its own "is it safe yet?" moment: the broker's confirm to the producer, and the consumer's acknowledgement to the broker. Everything between them is the broker's responsibility.

### The producer's job

A producer's main question is: **when may I forget about this message?** Only after the broker has confirmed that the message is stored durably. Brokers offer this under different names: SQS returns success from `SendMessage` once the message is stored redundantly; RabbitMQ has **publisher confirms**; Kafka has `acks=all` ([[c11-acks]]). A producer that fires messages without waiting for confirmation is faster and will occasionally lose messages when a broker node fails.

If the confirm does not arrive (timeout, connection reset), the producer cannot know whether the broker stored the message. Its only safe move is to send it again, which means **duplicates start at the producer**. Some brokers deduplicate retried sends: SQS FIFO queues use a deduplication ID within a five-minute window, and Kafka's idempotent producer uses sequence numbers ([[c11-idempotent-producer]]). Even so, consumers should assume duplicates can arrive.

The hardest producer problem is the **dual write**. The order service must save the order in its database *and* publish "order paid". These are two different systems, so there is no transaction covering both:

- Commit the database, then publish: if the process crashes between the two, the order exists but no event is ever sent. The customer never gets an email and the warehouse never ships.
- Publish, then commit: if the commit fails, consumers act on an order that does not exist.

The standard fix is the **transactional outbox**: in the same database transaction as the order, insert a row into an `outbox` table. A separate relay process reads new outbox rows and publishes them, marking each as sent after the broker confirms. If the relay crashes, it republishes on restart (a duplicate, which consumers already handle); nothing is ever lost, and nothing is published for a rolled-back order. Change data capture can play the relay's role by reading the database's log directly. Both are taught in [[d4-outbox-cdc]] and [[c11-outbox]].

### The message itself

A message is an envelope with metadata and a small payload. A typical one looks like this:

```json title="An order event envelope"
{
  "messageId": "evt-7f3a9c",
  "type": "OrderPaid",
  "schemaVersion": 2,
  "occurredAt": "2026-03-14T09:26:53Z",
  "key": "order-991",
  "correlationId": "req-55e1",
  "payload": {
    "orderId": "order-991",
    "customerId": "cust-42",
    "totalCents": 12999,
    "currency": "EUR"
  }
}
```

Each field earns its place. `messageId` is the **idempotency key** consumers use to detect duplicates. `type` and `schemaVersion` let consumers handle old and new formats during a deployment ([[c11-schema-evolution]]). `key` is what ordering and partitioning use (see [[d5-ordering-partitions]]). `correlationId` lets you trace one user request through every service that touched it.

Keep messages **small**. Brokers have size limits (SQS's is measured in hundreds of kilobytes up to about a megabyte depending on version; Kafka's default maximum is about 1 MB), and large messages slow everything down. For a video or a large report, store the bytes in object storage ([[d5-object-storage]]) and send a pointer: `"videoUrl": "s3://uploads/v/77.mp4"`. This is called the **claim-check** pattern.

Decide deliberately between a **thin event** (only IDs: "order 991 changed") and a **fat event** (the full state). Thin events are small and never stale, but every consumer must call back to the order service to read the details, which re-creates the coupling the queue was meant to remove. Fat events let consumers work alone but carry more data and leak more of the producer's model. A common middle ground carries the fields most consumers need.

### The broker's job

The broker stores messages until they are acknowledged or expire, and it decides who gets each one. Three of its design choices shape everything above it.

**Durability.** A durable broker writes messages to disk and to several machines before confirming. SQS stores messages across several availability zones; a RabbitMQ quorum queue replicates through the Raft consensus protocol; a Kafka partition has a replication factor. A non-durable, in-memory broker is faster and loses everything on a crash. Choose per queue: losing a "user is typing" indicator is fine, losing a payment instruction is not.

**Retention.** A queue holds a message until someone acknowledges it, up to a limit (SQS keeps messages for 4 days by default, configurable from 1 minute to 14 days). After acknowledgement the message is gone. That makes queues unsuitable when you might want to **re-read** old messages later; logs such as Kafka keep messages for a retention period whether or not they were consumed ([[d5-log-vs-queue]]).

**Push or pull.** RabbitMQ *pushes* messages to subscribed consumers, limited by a **prefetch** count: with `prefetch = 10`, the broker sends a consumer at most 10 unacknowledged messages at a time. SQS and Kafka are *pull*-based: the consumer asks for messages. Pulling with **long polling** (SQS waits up to 20 seconds for a message to arrive before returning an empty response) avoids hammering the broker with empty requests. Push gives lower latency; pull lets each consumer control its own rate. Both need a cap on in-flight work, or a fast broker will flood a slow consumer.

### The consumer's job

A consumer receives a message, does the work, and then **acknowledges** it so the broker can delete it. The order of those steps is the single most important rule in this lesson: **acknowledge after the work is done, never before**. Acknowledging first means a crash in the middle of processing loses the message forever (at-most-once delivery). Acknowledging after means a crash between finishing the work and acknowledging causes a redelivery and a duplicate (at-least-once delivery). Duplicates can be handled; lost messages cannot be recovered. [[d5-ack-visibility-dlq]] covers this in detail.

Consumers scale **horizontally**: run more instances, each pulling from the same queue. Inside one instance, you can process several messages concurrently with a thread pool or async I/O. Two numbers then govern throughput: how many consumer instances, and how many messages each handles at once. By Little's law ([[d4-queueing-saturation]]), throughput = concurrency ÷ time per message. Twenty concurrent handlers that each take 200 ms process at most 20 ÷ 0.2 = 100 messages per second.

```quiz
Q: An order service commits an order to PostgreSQL and then publishes "OrderPaid" to a broker. In production, about one order in fifty thousand never gets a confirmation email. What is the most likely cause, and the fix?
- [ ] The broker drops messages under load; switch to a bigger broker instance
- [ ] Email workers acknowledge before sending; acknowledge after sending instead
- [x] The process sometimes dies between the commit and the publish; write the event to an outbox table in the same transaction and publish it from a relay
- [ ] The email provider rejects some messages; add a dead-letter queue
> A rare, silent loss with no error in any consumer is the signature of the dual-write gap: the commit succeeded, the process crashed or was killed during a deploy before publishing, and nothing remembers that an event was owed. An outbox row committed atomically with the order guarantees the event will be published eventually, at the cost of possible duplicates. Acknowledging too early would also lose messages, but the message would have been received, so worker logs would show it; a DLQ only helps once a message has reached the broker.
```

## Load leveling and backpressure {#d5-load-buffering}

**Load leveling** means using a queue to absorb bursts of work so that consumers can process at a steady rate they can sustain, instead of being sized for the worst second of the day. **Backpressure** is what happens when the buffer is not enough: a signal that travels back towards the producers to make them slow down, wait, or have their work refused, so the system degrades in a controlled way instead of collapsing.

Without a buffer, a service must be sized for its peak or it fails during the peak. Traffic is rarely flat: a flash sale, a push notification sent to every user, the top of the hour when scheduled jobs fire, or a batch upload can multiply arrivals several times for seconds or minutes. A queue turns those spikes into a temporary backlog.

### Hands-on: a spike against three designs

The simulation below sends 50 messages per second to a worker pool that can process 100 per second, except for 20 seconds in which arrivals jump to 300 per second. It compares calling the workers directly with no buffer, an unbounded queue, and a queue that refuses messages once 2,000 are waiting.

```js title="load-leveling.js"
// Load leveling: a 20-second spike hits a worker pool that can do 100 messages/s.
// Compare calling the workers directly, an unbounded queue, and a bounded queue.
const CAPACITY = 100;                       // 4 workers x 25 messages/s
const arrivals = t => (t >= 20 && t < 40 ? 300 : 50);   // spike from t=20 to t=40

function run(mode, limit = Infinity) {
  let depth = 0, rejected = 0, processed = 0, peak = 0, peakWait = 0, drainedAt = null;
  for (let t = 0; t < 150; t++) {
    const incoming = arrivals(t);
    if (mode === 'direct') {
      // No buffer: whatever the workers cannot take this second fails.
      processed += Math.min(incoming, CAPACITY);
      rejected += Math.max(0, incoming - CAPACITY);
      continue;
    }
    const accepted = Math.min(incoming, limit - depth);   // bounded: refuse the rest
    rejected += incoming - accepted;
    depth += accepted;
    const done = Math.min(depth, CAPACITY);
    depth -= done; processed += done;
    peak = Math.max(peak, depth);
    // A message arriving now waits roughly depth / capacity seconds (FIFO).
    peakWait = Math.max(peakWait, depth / CAPACITY);
    if (t >= 40 && depth === 0 && drainedAt === null) drainedAt = t;
  }
  const label = mode === 'direct' ? 'direct calls'
    : limit === Infinity ? 'unbounded queue' : `bounded queue ${limit}`;
  console.log(`${label.padEnd(20)} processed ${String(processed).padStart(5)} | ` +
    `rejected ${String(rejected).padStart(4)} | peak depth ${String(peak).padStart(4)} | ` +
    `worst wait ${peakWait.toFixed(0).padStart(2)} s | backlog gone at t=${drainedAt ?? '-'}`);
}
run('direct');
run('queue');
run('queue', 2000);
```

```output
direct calls         processed  8500 | rejected 4000 | peak depth    0 | worst wait  0 s | backlog gone at t=-
unbounded queue      processed 12500 | rejected    0 | peak depth 4000 | worst wait 40 s | backlog gone at t=119
bounded queue 2000   processed 10400 | rejected 2100 | peak depth 1900 | worst wait 19 s | backlog gone at t=77
```

Each row tells a different story.

- **Direct calls** reject 4,000 requests, every one that arrived above capacity during the spike. In a real system those are errors returned to users, or retries that make the spike worse.
- **The unbounded queue** accepts all 12,500 messages and processes every one, but the price is time: the backlog peaks at 4,000 messages, the last message of the spike waits 40 seconds, and the queue only empties at t = 119, nearly 80 seconds after the spike ended. For emails that is fine. For "show the user their uploaded photo" it is not.
- **The bounded queue** caps the wait at about 20 seconds by refusing 2,100 messages once 2,000 are waiting. It trades completeness for latency, and it pushes the decision about the refused work back to the producer, which is exactly what backpressure means.

The arithmetic behind the numbers is worth being able to do on a whiteboard. During the spike the backlog grows at arrivals minus capacity: 300 − 100 = 200 messages per second, for 20 seconds, so 4,000 messages. After the spike it drains at capacity minus ongoing arrivals: 100 − 50 = 50 per second, so 4,000 ÷ 50 = 80 seconds. The **drain rate is the spare capacity, not the full capacity**, a point candidates often miss. A worker pool running at 90% utilisation drains a backlog ten times more slowly than its raw speed suggests.

### Worked estimate: how big a buffer, how much headroom?

Assumptions: a photo-upload service receives 2 million uploads a day; the busiest hour carries 15% of the day's traffic; within that hour, short bursts reach twice the hourly average; generating thumbnails takes 400 ms of CPU per photo; each message is 1 KB (a pointer to the photo, not the photo); users expect a thumbnail within 30 seconds.

1. **Average rate**: 2,000,000 ÷ 86,400 s ≈ 23 per second.
2. **Peak hour**: 0.15 × 2,000,000 = 300,000 per hour ≈ 83 per second.
3. **Burst rate**: 2 × 83 ≈ 167 per second.
4. **Concurrency needed to keep up with the peak hour** (Little's law): 83 per second × 0.4 s ≈ 33 concurrent thumbnail jobs. With 8 cores per worker machine, that is about 5 machines; provision 7 for headroom so utilisation stays near 70%, giving capacity of about 7 × 8 ÷ 0.4 = 140 per second.
5. **Backlog during a 60-second burst at 167 per second**: (167 − 140) × 60 ≈ 1,600 messages. Drain at 140 − 83 = 57 per second: about 28 seconds. The worst wait is about 1,600 ÷ 140 ≈ 11 seconds, within the 30-second target.
6. **Queue storage**: 1,600 messages × 1 KB = 1.6 MB. Trivial. Even a full day's uploads would be 2 GB. Queue storage is almost never the constraint; waiting time is.

The design conclusion: buffer the bursts, provision for the busy hour with headroom, and alert when the *age of the oldest message* passes, say, 20 seconds, because that is the number users feel.

### What to do when the buffer fills

A queue only postpones the problem if arrivals stay above capacity for long. Sooner or later something has to give, and a design should choose what. The options, from the producer's side to the consumer's:

| Strategy | What happens | Good for | Risk |
|---|---|---|---|
| **Block the producer** | Publish calls wait until there is room | Internal pipelines where the producer can slow down | Blocked request threads pile up and the slowness spreads upstream |
| **Reject with a retryable error** | Producer gets "busy, retry later" (HTTP 429 or 503 with `Retry-After`) | Public APIs; clients that can retry | Clients that retry immediately make it worse; they need backoff and jitter ([[c12-exponential-backoff]]) |
| **Shed low-priority work** | Drop or defer analytics, previews, recommendations; keep payments | Mixed-priority traffic | Needs separate queues per priority to work |
| **Drop the oldest or newest** | Discard messages that are no longer useful | Live telemetry, "latest position" updates | Silent data loss if applied to the wrong kind of message |
| **Scale consumers** | Add workers when depth or message age rises | Elastic, stateless work | Takes minutes to react; downstream may be the real limit |
| **Rate-limit consumers on purpose** | Workers stay below what the downstream can take | Protecting a fragile database or third-party API | The backlog grows; it must be bounded by one of the other strategies |

Two of these deserve emphasis. First, **scaling consumers only helps if the consumers are the bottleneck**. If every email worker calls a provider that allows 1,000 sends per second, the twentieth worker adds nothing except more throttling errors. Second, **an unbounded queue is a latency bug waiting to happen**: messages keep being accepted while their usefulness expires. Many teams set a maximum age and treat older messages as expired (a password-reset email that arrives two hours late is worse than none), and set alarms on both depth and age.

The general principle, covered in [[d7-backpressure]] and [[c12-bounded-queues]], is that every queue in a system should be **bounded**, and the system should decide in advance what happens at the bound.

```quiz
Q: A worker pool processes 1,000 messages per second. Normal traffic is 900 per second. A 10-minute campaign doubles traffic to 1,800 per second. How long after the campaign ends does the backlog clear?
- [ ] About 8 minutes, because the workers process 1,000 per second
- [ ] 10 minutes, the same as the campaign
- [x] 80 minutes, because the backlog only drains at the 100 per second of spare capacity
- [ ] It never clears without adding workers
> During the campaign the backlog grows at 1,800 − 1,000 = 800 per second for 600 s: 480,000 messages. Afterwards new work still arrives at 900 per second, so only 1,000 − 900 = 100 per second of capacity is left to drain the backlog: 480,000 ÷ 100 = 4,800 s, 80 minutes. Dividing by the full 1,000 per second forgets that ongoing traffic keeps using most of it. It does clear, because capacity exceeds normal load, but this is why systems running near full utilisation need temporary extra workers after a spike.
```

## Acknowledgements, visibility timeout and DLQ {#d5-ack-visibility-dlq}

When a consumer receives a message, the broker faces a dilemma. If it deletes the message immediately and the consumer crashes, the work is lost. If it keeps the message and gives it to the next consumer that asks, two consumers do the same work. Brokers resolve this with three cooperating mechanisms. An **acknowledgement** (ack) is the consumer's explicit statement "I have finished this message; delete it". A **visibility timeout** (or ack deadline, or lock duration) is how long the broker keeps a received message hidden from other consumers while it waits for that ack. A **dead-letter queue** (DLQ) is a separate queue where the broker moves messages that have been delivered too many times without being acknowledged, so they stop circulating.

### Delivery guarantees, stated precisely

Where the consumer acknowledges decides which delivery guarantee the system offers:

| Guarantee | Consumer behaviour | Crash between receive and ack causes | Used for |
|---|---|---|---|
| **At-most-once** | Ack (or auto-ack) on receipt, then process | The message is lost | Metrics samples, typing indicators, anything cheaper to drop than to duplicate |
| **At-least-once** | Process, then ack | The message is redelivered; the work may run twice | The default for almost all business messages |
| **Exactly-once effect** | At-least-once delivery plus an idempotent or deduplicating handler | Redelivery, but the second run changes nothing | Payments, emails, stock changes, anything with side effects |

The third row is worded carefully. No broker can guarantee that your handler *runs* exactly once, because the consumer can always crash after its side effect and before its ack, and the broker cannot tell whether the side effect happened. What you can achieve is that the *effect* happens once: the consumer records the message ID in the same database transaction as its change (an **inbox** or processed-messages table), and on a redelivery it finds the ID and skips the work. Features marketed as "exactly-once", such as SQS FIFO deduplication or Kafka transactions, narrow the window for duplicates inside the messaging system; they do not cover an email sent to an external provider. [[d4-exactly-once-scope]] explains where those boundaries lie.

### How the visibility timeout works

In SQS terms: when a consumer receives a message, the message is not deleted but becomes **invisible** for the visibility timeout (30 seconds by default, up to 12 hours). The consumer gets a **receipt handle** identifying this particular delivery. If the consumer calls `DeleteMessage` with that handle before the timeout expires, the message is gone. If the timeout expires first, because the consumer crashed, hung or was slow, the message becomes visible again and the next receive hands it to another consumer, with a new receipt handle and an incremented receive count.

Other brokers use the same idea with different names. Google Cloud Pub/Sub calls it the **ack deadline**. Azure Service Bus calls it **peek-lock** with a **lock duration**. RabbitMQ does not use a timer for redelivery in the normal case: it tracks unacknowledged messages per consumer channel, and when the channel or connection closes, those messages are requeued. RabbitMQ does also enforce a consumer delivery acknowledgement timeout (30 minutes by default in recent versions) after which it closes a channel that is holding a message too long. Kafka has no per-message timeout at all; it tracks a committed offset per partition, and the equivalent problem appears as a consumer being removed from its group when it stops polling ([[c11-max-poll]]).

### Hands-on: a crash, a slow job and a poison message

The simulation runs a small broker with a 30-second visibility timeout, a limit of three receives before dead-lettering, and two workers. Message A is ordinary. Message B takes 40 seconds, longer than the timeout. Message C has a corrupt payload and fails every time. Message D's first worker crashes half-way through. Workers record completed message IDs in an idempotency table before acknowledging. (In this model a crashed worker restarts at once, and an ack carrying an out-of-date receipt handle is ignored.)

```js title="ack-visibility-dlq.js"
// A broker with acknowledgements, a visibility timeout and a dead-letter queue (DLQ).
// Two workers poll once per second. Times are in seconds on a simulated clock.
const VISIBILITY = 30, MAX_RECEIVES = 3;
const jobs = {
  A: { work: 5 },                     // ordinary job
  B: { work: 40 },                    // slower than the visibility timeout
  C: { work: 2, poison: true },       // malformed payload: fails every time
  D: { work: 8 },                     // its first worker crashes half-way
};
const queue = Object.keys(jobs).map(id => ({ id, visibleAt: 0, receives: 0, handle: 0 }));
const dlq = [], effects = [], processed = new Set();   // processed = idempotency table
const workers = [{ name: 'w1', busy: null }, { name: 'w2', busy: null }];
const log = (t, s) => console.log(`t=${String(t).padStart(3)}  ${s}`);

for (let t = 0; t <= 110; t++) {
  for (const w of workers) {
    const b = w.busy;
    if (b && t === b.crashAt) { log(t, `${w.name} crashes holding ${b.msg.id}`); w.busy = null; }
    else if (b && t === b.doneAt) {
      w.busy = null;
      if (jobs[b.msg.id].poison) { log(t, `${w.name} fails ${b.msg.id} (bad payload), no ack`); continue; }
      // The side effect is guarded by the idempotency table, then the message is acked.
      if (processed.has(b.msg.id)) log(t, `${w.name} finishes ${b.msg.id}: already done, effect skipped`);
      else { processed.add(b.msg.id); effects.push(b.msg.id); log(t, `${w.name} finishes ${b.msg.id}: effect applied`); }
      const live = queue.find(m => m.id === b.msg.id);
      if (live && live.handle === b.handle) { queue.splice(queue.indexOf(live), 1); log(t, `${w.name} acks ${b.msg.id}: deleted`); }
      else if (live) log(t, `${w.name} acks ${b.msg.id} with a stale receipt: ignored`);
    }
  }
  for (const w of workers) {
    if (w.busy) continue;
    const m = queue.find(x => x.visibleAt <= t);
    if (!m) continue;
    if (m.receives === MAX_RECEIVES) {          // redrive before handing it out again
      queue.splice(queue.indexOf(m), 1); dlq.push(m.id);
      log(t, `${m.id} reached ${MAX_RECEIVES} receives: moved to DLQ`); continue;
    }
    m.receives++; m.handle++; m.visibleAt = t + VISIBILITY;
    const crash = m.id === 'D' && m.receives === 1 ? t + 4 : null;
    w.busy = { msg: m, handle: m.handle, doneAt: t + jobs[m.id].work, crashAt: crash };
    log(t, `${w.name} receives ${m.id} (receive #${m.receives}, hidden until t=${m.visibleAt})`);
  }
}
console.log(`effects applied: ${effects.join(', ')} | DLQ: ${dlq.join(', ')} | left in queue: ${queue.length}`);
```

```output
t=  0  w1 receives A (receive #1, hidden until t=30)
t=  0  w2 receives B (receive #1, hidden until t=30)
t=  5  w1 finishes A: effect applied
t=  5  w1 acks A: deleted
t=  5  w1 receives C (receive #1, hidden until t=35)
t=  7  w1 fails C (bad payload), no ack
t=  7  w1 receives D (receive #1, hidden until t=37)
t= 11  w1 crashes holding D
t= 30  w1 receives B (receive #2, hidden until t=60)
t= 40  w2 finishes B: effect applied
t= 40  w2 acks B with a stale receipt: ignored
t= 40  w2 receives C (receive #2, hidden until t=70)
t= 42  w2 fails C (bad payload), no ack
t= 42  w2 receives D (receive #2, hidden until t=72)
t= 50  w2 finishes D: effect applied
t= 50  w2 acks D: deleted
t= 60  w2 receives B (receive #3, hidden until t=90)
t= 70  w1 finishes B: already done, effect skipped
t= 70  w1 acks B with a stale receipt: ignored
t= 70  w1 receives C (receive #3, hidden until t=100)
t= 72  w1 fails C (bad payload), no ack
t= 90  B reached 3 receives: moved to DLQ
t=100  w2 finishes B: already done, effect skipped
t=100  C reached 3 receives: moved to DLQ
effects applied: A, B, D | DLQ: B, C | left in queue: 0
```

Follow each message through the log.

- **A** is the happy path: received, processed in 5 seconds, acknowledged, deleted.
- **D** shows why acknowledging *after* processing matters. Worker w1 crashes at t = 11 holding D. Nobody acknowledged it, so at t = 37 it became visible again and w2 processed it at t = 42. No work was lost; the user's action was merely delayed by the timeout.
- **C** is a **poison message**: it fails on every attempt. Each failure is followed by the visibility timeout, so C is attempted at t = 5, 40 and 70, and on its fourth trip to the front of the queue (t = 100) the broker moves it to the DLQ instead of handing it out again. Without a receive limit it would cycle forever, consuming a worker slot every 30 seconds.
- **B** is the surprising one. It *succeeds*, but takes 40 seconds against a 30-second timeout. At t = 30, while w2 is still working on it, it becomes visible and w1 receives it too: two workers process the same message at once. The idempotency table saves the side effect (the second finisher sees "already done"), but every ack uses an out-of-date receipt handle because the message has been received again since, so B is never deleted. It keeps cycling and finally lands in the DLQ as if it were broken. **A visibility timeout shorter than the job turns healthy messages into duplicates and eventually into dead letters.**

The fixes for B are the standard ones. Set the timeout comfortably above the slowest normal processing time (well above the 99th percentile). For jobs whose duration varies widely, have the worker **extend the timeout while it works**, a heartbeat: SQS's `ChangeMessageVisibility`, Pub/Sub's `modifyAckDeadline`, and Service Bus's lock renewal all exist for this. And split very long jobs into steps that each fit comfortably, recording progress so a redelivered message resumes rather than restarts.

### Choosing the timeout

A timeout that is too short causes duplicates (as with B). A timeout that is too long delays recovery: when a worker crashes, its messages wait out the whole timeout before anyone retries them. If D's timeout had been 12 hours, the customer's order would have sat for half a day. The balance is usually:

- timeout ≈ several times the typical processing time and above the slowest normal case;
- heartbeat extension for anything with a long or unpredictable tail;
- a hard maximum, after which the job is considered stuck and the worker abandons it.

### Dead-letter queues

A DLQ is an ordinary queue configured as the destination for messages that exceeded a delivery limit. In SQS this is a **redrive policy** with `maxReceiveCount`; RabbitMQ uses a **dead-letter exchange** (and quorum queues support a delivery limit; RabbitMQ 4.0 set a default of 20); Azure Service Bus has a built-in dead-letter subqueue with a `MaxDeliveryCount` (10 by default); Pub/Sub has dead-letter topics with a maximum number of delivery attempts. Kafka has no built-in DLQ; applications or frameworks publish failed records to a separate topic ([[c11-dlq]]).

A DLQ is only useful if someone looks at it. A healthy setup has:

1. **An alarm on DLQ depth above zero**, or above a small baseline. A message in the DLQ is a customer whose action did not happen.
2. **Enough context in the message** to diagnose it: the original message, the last error, the number of attempts and the time of the first failure. Some systems add these as message attributes on the way into the DLQ.
3. **Longer retention than the source queue.** In SQS a standard queue's messages keep their original enqueue time when moved to the DLQ, so a message that spent three days failing in a four-day queue expires from a four-day DLQ one day later. Give the DLQ the 14-day maximum.
4. **A redrive tool** to send messages back to the source queue after a fix. SQS supports moving messages from a DLQ back to their source queue; in other systems this is a small script. See [[d5-poison-replay]].

```quiz
Q: Image-resize jobs normally take 5 to 20 seconds, but large panoramas take up to 4 minutes. The queue's visibility timeout is 60 seconds and maxReceiveCount is 5. Users report that panorama thumbnails are generated several times and some never appear. What is the best fix?
- [ ] Raise maxReceiveCount to 50 so panoramas get more attempts
- [ ] Lower the visibility timeout so failed jobs are retried sooner
- [x] Have workers extend the visibility timeout periodically while they work (a heartbeat), keeping a moderate base timeout
- [ ] Acknowledge each message as soon as it is received, so it is never redelivered
> Panoramas outlive the 60-second timeout, so they reappear while still being processed: duplicate work, acks with stale receipts, and eventually the DLQ even though nothing is broken. Extending visibility while working fixes the cause and keeps fast recovery for crashed workers. Raising the receive limit only makes the duplicates continue longer. A shorter timeout makes it worse. Acknowledging on receipt removes duplicates by accepting message loss whenever a worker crashes.
```

## Ordering, partitions and consumer groups {#d5-ordering-partitions}

**Ordering** is the guarantee that messages are processed in the order they were sent. It sounds like a basic property of anything called a queue, but most scalable queues do *not* provide it, and the ones that do provide it only within a **key**: all messages with the same key (the same order ID, account ID or user ID) are processed in sequence, while messages with different keys are processed in parallel. The mechanism behind that is **partitioning**: messages are routed to a partition by key, each partition is consumed by one consumer at a time, and the set of consumers sharing the partitions is called a **consumer group**.

### Why order breaks

Three things reorder messages even when the broker stores them in order:

1. **Competing consumers.** Message 1 goes to worker A, message 2 to worker B. If A is slower, message 2's effect lands first.
2. **Redelivery.** Message 1 fails and becomes visible again after its timeout; meanwhile messages 2 and 3 succeed. Message 1 is now processed after them.
3. **Best-effort brokers.** SQS standard queues, for example, explicitly offer best-effort ordering to achieve nearly unlimited throughput.

For many messages, order does not matter: thumbnails can be generated in any order. For others it is essential. If "order paid" and "order cancelled" are processed in the wrong order, the warehouse ships a cancelled order. If two "set balance" messages swap, the account ends with the older balance.

### Hands-on: three consumers, with and without keyed partitions

Forty orders each emit three events in quick succession: created, paid, shipped. Three consumers take between 1 and 12 ms per message (from a seeded random generator, so the run is repeatable). In the shared mode any free consumer takes the next message; in the partitioned mode each order ID is hashed to one of three partitions, and each partition has exactly one consumer.

```js title="ordering-by-key.js"
// Per-key ordering: 3 consumers, 40 orders, each order emits created -> paid -> shipped.
// Shared queue (any consumer takes the next message) vs partitions keyed by order id.
function mulberry32(a) {
  return () => { a |= 0; a = (a + 0x6d2b79f5) | 0; let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; };
}
const STEPS = ['created', 'paid', 'shipped'];
const msgs = [];
for (let o = 0; o < 40; o++)                   // an order's three events arrive together
  for (let step = 0; step < 3; step++) msgs.push({ order: `o${o}`, step });

function simulate(mode, seed) {
  const rand = mulberry32(seed);
  const consumers = [0, 1, 2].map(() => ({ freeAt: 0, queue: [] }));
  const applied = [];                           // [finishTime, order, step]
  msgs.forEach((m, i) => {
    const arrive = i * 3;                       // one message every 3 ms
    let c;
    if (mode === 'shared') c = consumers.reduce((a, b) => (b.freeAt < a.freeAt ? b : a));
    else c = consumers[Number(m.order.slice(1)) % 3];      // partition = hash(key) % 3
    const start = Math.max(arrive, c.freeAt);
    const done = start + 1 + Math.floor(rand() * 12);       // 1..12 ms of work
    c.freeAt = done;
    applied.push([done, m.order, m.step]);
  });
  applied.sort((a, b) => a[0] - b[0]);          // the order effects hit the database
  const last = {}; let violations = 0;
  for (const [, order, step] of applied) {
    if ((last[order] ?? -1) > step) violations++;   // e.g. "paid" applied after "shipped"
    last[order] = Math.max(last[order] ?? -1, step);
  }
  const finish = applied[applied.length - 1][0];
  console.log(`${mode.padEnd(11)} seed ${seed}: out-of-order effects ${String(violations).padStart(2)}` +
    ` | all done at ${finish} ms`);
}
for (const seed of [1, 2]) { simulate('shared', seed); simulate('partitioned', seed); }
console.log('step names:', STEPS.join(' -> '));
```

```output
shared      seed 1: out-of-order effects 25 | all done at 368 ms
partitioned seed 1: out-of-order effects  0 | all done at 369 ms
shared      seed 2: out-of-order effects 29 | all done at 361 ms
partitioned seed 2: out-of-order effects  0 | all done at 369 ms
step names: created -> paid -> shipped
```

With a shared queue, 25 to 29 of the 120 effects are applied out of order: a "paid" landing after "shipped", for example. With partitions keyed by order ID, there are none, and the total processing time is essentially the same. The cost of per-key ordering in this run is nothing; its costs appear elsewhere, as the next sections show.

### Mechanisms in real brokers

- **SQS FIFO queues** order messages within a **message group ID**. While a message from a group is in flight, no other message from that group is delivered, so one group is processed strictly in order while different groups are processed in parallel. FIFO queues also deduplicate by deduplication ID within a five-minute window. Their throughput is lower than standard queues (a few hundred operations per second per action by default, much more in high-throughput mode; check current limits, which AWS has raised over time).
- **Kafka** orders records within a **partition**. The producer's key is hashed to choose the partition; within a consumer group, each partition is assigned to exactly one consumer instance, which reads it in order ([[c11-partition-order]], [[c11-one-partition-one-consumer]]).
- **RabbitMQ** keeps a queue in order but competing consumers break it, so per-key ordering uses either a **single active consumer** per queue, or several queues with a consistent-hash exchange routing each key to one of them.
- **Azure Service Bus** uses **sessions**: messages with the same session ID are locked to one receiver at a time.
- **Google Cloud Pub/Sub** uses **ordering keys**.

All of these are the same idea: pick a key, send all messages with that key down one lane, and allow only one consumer per lane at a time.

### Consumer groups and the parallelism ceiling

A **consumer group** is a set of consumer instances that share the work of one subscription: each partition (or message group) is handled by one member at a time. Two consequences follow.

First, **partitions cap parallelism**. With 12 partitions, at most 12 consumers in a group do useful work; a thirteenth sits idle. So the partition count must be chosen for the peak consumer count you expect, with room to grow, because increasing it later changes which partition each key maps to and briefly breaks per-key ordering during the change ([[c11-partition-count]]). SQS FIFO avoids this ceiling by allowing a huge number of message groups, but each group is still sequential. (Newer Kafka versions add "share groups", proposed in KIP-932, which let several consumers share a partition queue-style at the cost of per-partition ordering; check your version before relying on them.)

Second, **one slow message blocks its whole lane**. If message 1 for order 991 is being retried, messages 2 and 3 for order 991 must wait, which is correct, but so must every other key that hashes to the same partition in Kafka, which is usually not what anyone wanted. This is **head-of-line blocking**. SQS FIFO blocks only the affected message group; Kafka blocks the whole partition. A **hot key**, one customer generating a large share of traffic, overloads its lane in the same way ([[d4-hot-partitions]]).

| Approach | Ordering | Parallelism | Blast radius of one stuck message |
|---|---|---|---|
| Standard queue, competing consumers | None | Unlimited | One message |
| One queue, one consumer | Total | One | Everything |
| FIFO with message groups (SQS) | Per group | Number of active groups | That group |
| Partitioned log (Kafka) | Per partition, so per key | Number of partitions | Every key in that partition |
| Unordered queue plus versioned writes | Effects converge to the latest version | Unlimited | One message |

The last row is often the best answer. Instead of forcing delivery order, include a **version** or sequence number in each message, and have the consumer apply a message only if its version is newer than what it already has ("update order 991 to status shipped, version 3; ignore if current version ≥ 3"). Out-of-order delivery then cannot regress the state, and you keep the throughput of an unordered queue. This works for state updates; it does not work when each message is an increment that must all be applied, such as "add 10 points".

> [!TIP] Ask "ordered relative to what?"
> Global ordering of every message is almost never needed and is very expensive: it limits the whole system to one consumer. Per-entity ordering (per order, per account, per document) is what most business processes require, and it scales by key. In a design discussion, name the key.

```quiz
Q: A bank publishes account events to a Kafka topic with 6 partitions, keyed by account ID. A consumer group of 6 instances applies them. The team adds 6 more instances to handle a backlog. What happens?
- [ ] Throughput doubles, because each partition is now shared by two consumers
- [x] Six instances get no partitions and sit idle; to use them, the partition count must be raised, which remaps keys
- [ ] Ordering per account breaks, because two consumers now read each partition
- [ ] The broker creates six new partitions automatically
> In a classic Kafka consumer group each partition is assigned to exactly one member, so 12 members over 6 partitions leaves 6 idle. That rule is what guarantees per-partition, and therefore per-account, order. Adding partitions would allow 12 active consumers, but hashing by key over 12 partitions sends many accounts to different partitions than before, so the change must be planned (for example while old records drain). Kafka never adds partitions on its own.
```

## Poison messages, retry and replay {#d5-poison-replay}

A **poison message** is one that fails every time it is processed, no matter how often it is retried: a malformed payload, a reference to a deleted record, a value that triggers a bug. It is different from a message that failed because of a **transient** problem, such as a timeout, a deadlock or a downstream service being briefly down, which will succeed if tried again later. A good retry design treats the two differently: retry transient failures patiently, with growing delays; move poison messages aside quickly, so they stop consuming capacity and blocking ordered lanes; and keep everything needed to **replay** them after the bug or data is fixed.

### Classify the failure first

The handler is the only place that knows why something failed, so it should classify errors rather than throwing everything back to the broker:

| Error | Example | Retry? |
|---|---|---|
| Transient infrastructure | Connection reset, timeout, HTTP 503, database failover | Yes, with backoff |
| Throttled | HTTP 429 with `Retry-After` | Yes, after the indicated delay |
| Permanent, caused by the message | Unparseable JSON, missing required field, unknown enum value | No; dead-letter immediately |
| Permanent, caused by the state | Referenced order was deleted; business rule rejects it | No; dead-letter or record the outcome |
| Bug in the consumer | `NullPointerException` on a valid message | Not until the code is fixed; dead-letter, fix, replay |

Retrying a permanent error burns capacity. Dead-lettering a transient error means a human must replay messages that would have succeeded on their own. Many frameworks let you list non-retryable exception types for exactly this reason.

### Retry strategies

**Immediate redelivery** (fail, and the broker hands the message straight back) is only useful for very short glitches. Against a downstream outage it achieves nothing except load on the struggling service.

**Delayed retry with exponential backoff and jitter** waits longer after each failure: 2 s, 4 s, 8 s, and so on up to a cap, with randomness so that a thousand messages that failed together do not all retry in the same second ([[c12-exponential-backoff]], [[d7-retry-strategies]]). Brokers implement the delay in different ways: changing a message's visibility timeout before releasing it (SQS), publishing to a delayed or scheduled message (Service Bus, RabbitMQ with a delay plugin or per-message TTL plus dead-lettering), or using **retry topics** with increasing delays, `orders-retry-30s`, `orders-retry-5m`, `orders-retry-1h`, and finally a DLQ topic ([[c11-retry-topics]]). Retry topics keep the main topic flowing while a message waits, which matters for partitioned logs where a blocked message would otherwise hold up its whole partition; the price is that the retried message is no longer in order with later messages for the same key.

**A circuit breaker on the consumer side** stops consuming entirely when a downstream dependency is clearly down, instead of failing every message one by one ([[c12-circuit-breakers]]). Messages wait in the queue, which is exactly what queues are for.

### Hands-on: an outage against two retry policies

A payment provider is down from t = 10 s to t = 70 s. One hundred webhook messages arrive, one per second. Message 42 has a corrupt body and can never succeed. Policy one retries after a fixed 5 seconds and gives up after three attempts. Policy two uses exponential backoff with full jitter (a random delay up to 2, 4, 8, ... seconds, capped at 60) and allows eight attempts. Afterwards, the DLQ is replayed once the provider is healthy.

```js title="retry-and-replay.js"
// A payment provider is down from t=10 s to t=70 s. 100 webhook messages arrive at t=0..99.
// Policy 1: retry after a fixed 5 s, give up after 3 attempts.
// Policy 2: exponential backoff with full jitter (2, 4, 8, ... s, capped at 60 s), 8 attempts.
// Afterwards the DLQ is replayed at t=200, when the provider is healthy.
function mulberry32(a) {
  return () => { a |= 0; a = (a + 0x6d2b79f5) | 0; let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; };
}
const healthy = t => t < 10 || t >= 70;
const poison = id => id === 42;                      // one message has a corrupt body

function run(name, delayFor, maxAttempts) {
  const rand = mulberry32(7);
  let ok = 0, calls = 0, callsDuringOutage = 0; const dlq = [];
  for (let id = 0; id < 100; id++) {
    let t = id;                                      // first attempt when it arrives
    for (let attempt = 1; ; attempt++) {
      calls++; if (!healthy(t)) callsDuringOutage++;
      if (healthy(t) && !poison(id)) { ok++; break; }
      if (attempt === maxAttempts) { dlq.push(id); break; }
      t += delayFor(attempt, rand);
    }
  }
  // Replay: the outage is over, so everything but the poison message now succeeds.
  const replayOk = dlq.filter(id => !poison(id)).length;
  console.log(`${name.padEnd(22)} succeeded ${String(ok).padStart(3)} | provider calls ` +
    `${calls} (${callsDuringOutage} during outage) | DLQ ${String(dlq.length).padStart(2)} | ` +
    `replay recovers ${replayOk}, still failing: ${dlq.filter(poison).join(',')}`);
}
run('fixed 5 s x3', () => 5, 3);
run('backoff+jitter x8', (n, rand) => Math.floor(rand() * Math.min(60, 2 ** n)) + 1, 8);
```

```output
fixed 5 s x3           succeeded  50 | provider calls 215 (165 during outage) | DLQ 50 | replay recovers 49, still failing: 42
backoff+jitter x8      succeeded  97 | provider calls 396 (296 during outage) | DLQ  3 | replay recovers 2, still failing: 42
```

The fixed policy gives up on every message that arrived between t = 10 and t = 59, because all three attempts fall inside the 60-second outage: 50 messages land in the DLQ and need a manual replay, which then recovers 49 of them. Backoff with jitter rides out the outage for 97 messages; only two unlucky ones (whose random delays happened to be short) and the poison message reach the DLQ. Notice the cost the output also shows: backoff made *more* calls to the provider during its outage (296 against 165), because it kept trying for longer. That is why real systems combine backoff with a circuit breaker, or cap total retry time, rather than relying on retries alone. Notice too that message 42 fails again during replay. Replaying a poison message without fixing anything only moves it back to the DLQ.

### Replay after a fix

**Replay** (or **redrive**) means sending dead-lettered messages back to be processed again, normally after deploying a fix or repairing data. Doing it safely needs a few habits:

1. **Make the consumer idempotent first.** Some DLQ messages may have partly succeeded (the email was sent, then the ack failed). Replay must not double their effects.
2. **Replay at a controlled rate.** Ten thousand messages released at once are a self-inflicted spike. Use a rate limit or replay in batches.
3. **Replay selectively.** Filter by error type, message type or time range, so a fix for one bug does not resend messages that failed for another reason.
4. **Check that messages are still meaningful.** A "send verification code" message from three days ago should probably be discarded, not sent.
5. **Watch ordering.** A replayed "order paid" message may now arrive after "order shipped" for the same order. Versioned writes (see [[d5-ordering-partitions]]) make this harmless.

There is a deeper limit: a classic queue deletes messages once acknowledged, so you can only replay what failed. If a bug caused messages to be processed *wrongly but without error*, they are gone. Systems that need to reprocess history, for example to rebuild a search index after fixing a tokenizer bug, use a retained log instead of, or in addition to, a queue ([[d5-log-vs-queue]]).

> [!WARNING] A DLQ nobody watches is a data-loss mechanism
> Messages in a DLQ have been removed from normal processing and will expire at the end of the retention period. Without an alarm and an owner, a DLQ converts "a bug that failed 300 orders" into "300 orders silently never shipped". Treat DLQ depth as a paging metric for business-critical queues.

## Putting it together: an order-fulfilment pipeline

Here is how the pieces combine in a design you could draw in an interview. An online shop must, after each paid order, reserve stock, create a shipping label and email a receipt. Requirements: the checkout response must not wait for any of the three; no paid order may be silently skipped; a shipping label must never be created twice; an email outage must not delay shipping; operators must be able to see and retry failures.

```mermaid title="Order fulfilment with an outbox, fan-out, per-task queues and DLQs"
flowchart LR
  API[Checkout API] -->|"one transaction"| DB[(Orders + outbox)]
  Relay[Outbox relay] --> DB
  Relay --> T{{Topic: order-events}}
  T --> QS[(Stock queue FIFO by orderId)]
  T --> QL[(Label queue)]
  T --> QE[(Email queue)]
  QS --> WS[Stock workers]
  QL --> WL[Label workers]
  QE --> WE[Email workers]
  QS -.->|"after 5 receives"| DS[(Stock DLQ)]
  QL -.-> DL[(Label DLQ)]
  QE -.-> DE[(Email DLQ)]
```

What to notice: the only synchronous dependency of checkout is its own database; each downstream task has its own queue and DLQ, so an email outage fills only the email queue; and the stock queue is ordered per order ID because "reserve" and "release" for the same order must not swap.

Each component exists for a reason:

- **The outbox** closes the dual-write gap, so "no paid order skipped" holds even if the API process dies right after committing.
- **The topic with three subscriptions** lets each team own its consumer and lets a fourth service (loyalty points) subscribe later without touching checkout.
- **Separate queues** give separate failure domains, separate scaling and separate alarms.
- **Idempotent consumers** make the outbox's and the broker's duplicates harmless. The label worker stores `(orderId, labelId)` with a unique constraint on `orderId` and, crucially, passes the order ID as an idempotency key to the shipping carrier's API, so a retry after a timeout does not buy a second label.
- **DLQs with alarms and a redrive tool** make failures visible and recoverable.

### Capacity estimate

Assumptions: 2 million orders a day; the peak hour has 12% of daily orders; a flash sale can briefly triple the peak-hour rate; messages are 2 KB; stock reservation takes 30 ms, label creation 400 ms (an external API), email 150 ms.

- Average: 2,000,000 ÷ 86,400 ≈ 23 orders per second. Peak hour: 0.12 × 2,000,000 ÷ 3,600 ≈ 67 per second. Flash sale: about 200 per second.
- Broker traffic at flash-sale rate: one publish to the topic, three deliveries, three acks, so roughly 7 broker operations per order ≈ 1,400 operations per second. Well within the capability of any managed queue; on SQS the cost is per request, so batching sends and receives (up to 10 messages per call) cuts it substantially.
- Concurrency by Little's law at 200 orders per second: stock 200 × 0.03 = 6 concurrent; labels 200 × 0.4 = 80 concurrent; email 200 × 0.15 = 30 concurrent. The label workers need the most concurrency, and the carrier's rate limit, not CPU, is probably the real ceiling: if it allows 100 requests per second, labels lag during the flash sale and catch up afterwards, which is acceptable because labels are needed within hours, not seconds.
- Backlog if the email provider is down for one hour at peak: 67 × 3,600 ≈ 240,000 messages × 2 KB ≈ 480 MB, comfortably inside a queue. If email workers can send 300 per second once the provider is back, the backlog drains at 300 − 67 = 233 per second, in about 17 minutes.
- Visibility timeouts: stock 30 s, labels 5 minutes with heartbeat extension (the carrier's API sometimes takes over a minute), email 60 s.

## Failure walkthroughs

### A consumer crashes mid-message

1. The worker has received message M and written half of its work.
2. It crashes. No ack is sent.
3. M's visibility timeout expires (or, in RabbitMQ, the connection closes) and M becomes deliverable again.
4. Another worker receives M with an incremented receive count and processes it from the start.
5. Because the handler is idempotent (it checks its processed-messages table, or uses upserts), the half-written work is either completed or overwritten, not duplicated.

The visible cost is delay, equal to the remaining visibility timeout. If the handler is not idempotent, the cost is a duplicate side effect, such as a second email.

### The broker loses a node

1. A durable broker has replicated each confirmed message to other nodes or zones before confirming it to the producer.
2. When one node dies, another replica takes over its queues (a new leader for a RabbitMQ quorum queue or Kafka partition; transparently inside a managed service such as SQS).
3. Producers whose publish was in flight at the moment of failure get a timeout and retry, creating possible duplicates.
4. Consumers holding unacknowledged messages may see them redelivered after reconnecting.

Messages that were *confirmed* survive. Messages published without waiting for confirmation, or to a non-durable queue, may be lost. Duplicates are the expected side effect.

### All consumers are down for an hour

1. Producers keep publishing; the broker keeps accepting.
2. Queue depth and the age of the oldest message rise steadily. The alarm on message age fires within minutes.
3. Consumers come back. Autoscaling sees the depth and adds instances, up to the downstream's limits.
4. The backlog drains at spare capacity (capacity minus ongoing arrivals), and the age metric falls.
5. If the outage outlasts the retention period, the oldest messages expire and are lost. This is why retention must be longer than your worst plausible outage plus recovery time, and why the age alarm must fire long before retention runs out.

### A downstream dependency is slow, not down

This is the nastier case. Each message now takes 5 seconds instead of 200 ms, so each worker's throughput drops 25-fold. The queue grows, autoscaling adds workers, and the extra workers send even more concurrent requests to the already struggling dependency, which slows further. The remedy is to limit concurrency towards the dependency (a bulkhead or a rate limit), let the queue absorb the difference, and use a circuit breaker to pause consumption when the dependency's error rate or latency crosses a threshold. A queue makes slowness safe only if the consumers do not amplify it.

## In real systems

- **Amazon SQS** is the canonical managed work queue: standard queues with at-least-once delivery and best-effort ordering, FIFO queues with message groups and deduplication, visibility timeouts, long polling, delay queues, redrive to a DLQ and back. Paired with **SNS** for fan-out ([[c15-sns-topics-subscriptions]]). You pay per request, not for storage.
- **RabbitMQ** is the most common self-hosted broker: exchanges (direct, topic, fanout, headers) route to queues; consumer acks and prefetch; dead-letter exchanges; quorum queues for replicated durability; streams for log-style retention.
- **Apache Kafka** and similar logs (Redpanda, Amazon Kinesis, Azure Event Hubs) are pub/sub logs with retention and partitions. They are used as queues too, but their model is different enough that it has its own lesson, [[d5-streams]].
- **Google Cloud Pub/Sub** and **Azure Service Bus** are managed brokers with subscriptions, ack deadlines or locks, ordering keys or sessions, and dead-lettering.
- **Background-job libraries** such as Sidekiq (Ruby), Celery (Python) and BullMQ (Node.js) build task queues on Redis or RabbitMQ, adding retries, scheduling and dashboards. Spring applications use Spring AMQP, Spring for Apache Kafka or Spring Cloud AWS listeners ([[c10-job-queues]]).

Real products put queues behind email and push notifications ([[d10-notification-system]]), video transcoding, payment webhooks ([[c4-webhooks]]), search indexing, audit logging and data exports. The case study [[d10-message-queue]] designs a distributed queue itself.

## Trade-offs and alternatives

| Option | Latency | Consistency and ordering | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| **Synchronous call** | Lowest for one call; sum of all calls on the path | Caller knows the result immediately | No extra infrastructure | Lowest | Caller fails when the callee fails or is slow | The user must see the result now, the path is short and dependencies are reliable |
| **Work queue (SQS, RabbitMQ)** | Adds milliseconds to seconds; backlog adds more under load | At-least-once; per-key order only with FIFO/groups | Low; pay per request or per broker | Moderate: idempotency, DLQs, monitoring | Work waits during outages; duplicates on retries | Tasks that can finish after the response, and each must be done once |
| **Pub/sub with per-service queues** | Same as a work queue | Each subscriber sees every event; ordering per subscription | Per-subscription copies | Moderate to high: event contracts, many consumers | One slow subscriber does not affect the others | Several services react to the same business event |
| **Retained log (Kafka)** | Low, high throughput | Ordered per partition; replay from any offset | Higher operational cost or managed price | High: partitions, offsets, rebalances | Consumers can rewind and reprocess history | Many consumers, high volume, replay, stream processing |
| **Database table as a queue** | Polling interval | Transactional with your data | Nothing new to run | Low at small scale; lock contention later | Shares fate with the database | Modest volume, and you want enqueue in the same transaction (`SELECT ... FOR UPDATE SKIP LOCKED` in PostgreSQL) |
| **Workflow engine (Temporal, Step Functions)** | Higher per step | Durable, explicit step order and compensation | Higher | Moderate, but the hard parts are handled | Resumes long workflows after crashes | Multi-step business processes with timeouts and compensation |

The database-as-a-queue option deserves a fair hearing: for a few hundred jobs per second, a jobs table polled with `FOR UPDATE SKIP LOCKED` gives transactional enqueue (no outbox needed), easy inspection with SQL and no new system to operate. It stops scaling when polling and row locks start to load the primary database.

## Common mistakes

**Acknowledging before processing.** Auto-ack on receipt, or acknowledging and then doing the work, loses the message whenever the process crashes. Acknowledge after the side effects are durable.

**Assuming exactly-once delivery.** Every practical queue can deliver a message twice: producer retries, visibility timeouts, consumer crashes after the effect. Handlers must be idempotent, using a processed-messages table, unique constraints, upserts, or idempotency keys passed to external APIs.

**A visibility timeout shorter than the job.** Healthy long jobs get processed twice and eventually dead-lettered. Measure the processing-time distribution, set the timeout above its tail, and heartbeat for long jobs.

**No DLQ, or a DLQ without an alarm.** Without one, poison messages cycle forever. With one nobody watches, failed work quietly expires.

**One queue for everything.** Mixing slow and fast, critical and optional work in one queue lets a flood of analytics events delay password resets. Separate queues by priority and by failure domain.

**Expecting global order from a standard queue.** Standard queues and competing consumers reorder. Use keyed ordering where it is needed, or design consumers to tolerate reordering with version checks.

**Huge messages.** Sending files or large documents through the broker hits size limits and slows everything. Store the payload in object storage and send a reference.

**Scaling consumers into a bottleneck.** More workers against a rate-limited or struggling dependency add errors, not throughput. Find the real bottleneck before scaling.

**Publishing outside the transaction.** Commit-then-publish loses events on crashes; publish-then-commit emits events for rolled-back data. Use an outbox.

## Interview perspective

Queues appear in almost every system design interview: whenever work can happen after the response (notifications, uploads, payments reconciliation, feeds), or when the interviewer asks "what if this downstream service is down?".

> [!INTERVIEW] What a strong answer sounds like
> "Checkout writes the order and an outbox row in one transaction and returns. A relay publishes OrderPaid to a topic, which fans out to separate queues for stock, labels and email, each with its own workers, DLQ and alarms on oldest-message age. Delivery is at-least-once, so every consumer is idempotent: the label worker keys on order ID and passes it to the carrier as an idempotency key. Stock events are ordered per order with a FIFO message group; the others don't need ordering. At peak we expect 200 orders a second, so labels need about 80 concurrent requests, and the carrier's rate limit is the real cap; the label queue absorbs the excess and drains after the peak."

Questions you should expect, and what a strong answer covers:

- **"Why use a queue here?"** Decoupling in time, rate and failure; what the user no longer waits for; what becomes eventually consistent.
- **"Queue or pub/sub?"** Commands versus events; fan-out to per-service queues; competing consumers within a service.
- **"What happens if a worker crashes?"** Ack after processing, visibility timeout, redelivery, idempotent handler.
- **"How do you avoid sending the email twice?"** Exactly-once effect through deduplication keys, inbox tables and provider idempotency keys, and an honest statement that delivery itself is at-least-once.
- **"Do you need ordering?"** Name the key; FIFO groups or partitions; the parallelism and head-of-line costs; versioned writes as an alternative.
- **"What if messages keep failing?"** Classify errors, backoff with jitter, DLQ after N attempts, alarms, redrive after a fix.
- **"How many workers?"** Little's law with stated processing times; drain-time arithmetic after a spike; the downstream limit.

Follow-ups interviewers push on: "How do you publish the event atomically with the database write?", "What's your visibility timeout and why?", "The queue has 2 million messages in it, what do you do?", "How do you prioritise premium customers?" (separate queues or weighted consumption), "How would you replay last Tuesday's messages?" (you cannot with a classic queue; you need a retained log or an archive), and "Why not Kafka?".

Mistakes that cost candidates: drawing a queue and saying nothing about duplicates; claiming exactly-once delivery; forgetting the dual write; putting a queue on a path where the user needs the answer synchronously; and computing drain time with full capacity instead of spare capacity.

## Practice

### Easy: pick the shape

For each, say whether you would use a work queue, pub/sub fan-out, or no queue at all, and why: (a) generate a PDF invoice after an order; (b) notify the warehouse, the email service and analytics that a user cancelled an order; (c) check a user's password at login; (d) send each of 10,000 webinar attendees a reminder email.

> [!HINT] Hint
> Ask whether the message is a task done once or an event several services react to, and whether the user needs the result before the response.

> [!HINT] Solution
> (a) Work queue: one task, done once by any worker, and the user does not need the PDF before the order confirmation. (b) Pub/sub: one event, three independent subscribers, each with its own queue; adding a fourth later should not change the order service. (c) No queue: the login response depends on the result, so it must be synchronous. (d) Work queue: a scheduler enqueues 10,000 "send reminder to user X" tasks (or batches of them) and email workers drain them at the provider's rate limit; each reminder is a task done once, and idempotency keys prevent double sends if a worker retries.

### Medium: size and protect a webhook sender

A platform delivers webhooks to customers' servers. It produces 5,000 webhook events per second at peak. Customer endpoints respond in 300 ms on average, but some are slow (10 s) or down for hours. Design the queueing so one broken customer cannot delay everyone else; compute the concurrency needed at peak; and specify retries, timeouts and the DLQ policy.

> [!HINT] Hint
> A single shared queue lets one customer's failing messages occupy workers that everyone needs. Think about per-customer isolation and a per-request timeout well below the visibility timeout.

> [!HINT] Solution
> **Concurrency**: by Little's law, 5,000 per second × 0.3 s = 1,500 concurrent requests at peak for healthy endpoints. With async I/O at, say, 200 concurrent requests per worker process, that is 8 processes; provision 12 for headroom.
>
> **Isolation**: a slow endpoint at 10 s would need 33 times the concurrency of a healthy one, so slow or failing customers must not share a pool. Use a per-request HTTP timeout of, for example, 5 s; enforce a per-customer concurrency limit (say 20 in flight); and when a customer's error rate is high, move their messages to a per-customer retry lane (or pause their lane) instead of the shared queue. With SQS, one approach is a FIFO queue with message group = customer ID, so a customer's backlog does not block others' groups.
>
> **Retries**: exponential backoff with jitter starting at 10 s, doubling to a cap of 1 hour, for up to about 24 hours in total (a common industry convention for webhooks); 4xx responses other than 408 and 429 are treated as permanent, and 429 honours `Retry-After`. After the final attempt, the event goes to a DLQ with the last status code and error, and the customer sees it in a delivery log with a "redeliver" button. Each webhook carries an event ID so customers can deduplicate, and a signature so they can verify it ([[c4-webhooks]]). Visibility timeout: well above the 5 s request timeout, for example 30 s.

### Hard: payment-status updates that must not regress

A payment processor sends status updates for each payment (`authorised`, `captured`, `refunded`, `failed`) to your service through a queue at up to 20,000 updates per second. Updates for one payment can arrive in quick succession and the processor sometimes resends old ones. Your service must show the correct final status, trigger exactly one refund email per refund, and keep up at peak. Choose between strict per-payment ordering and an unordered design, and specify the consumer's database logic.

> [!HINT] Hint
> Strict ordering needs one lane per key and blocks on failures. Can the consumer make the final state correct regardless of arrival order? The email is a side effect that needs separate deduplication.

> [!HINT] Solution
> **Choose the unordered design with versioned writes.** The processor attaches a monotonically increasing sequence number per payment (or a timestamp it guarantees to increase per payment; if it provides neither, define a precedence order of statuses, such as failed or refunded beating captured beating authorised). Use a standard queue with competing consumers, which scales to 20,000 per second without partition planning and has no head-of-line blocking.
>
> **Consumer logic, in one transaction**: `INSERT INTO processed_updates (update_id) VALUES (...)`; if it violates the unique constraint, this is a resend, so ack and stop. Otherwise `UPDATE payments SET status = :s, seq = :n WHERE payment_id = :id AND seq < :n`. If zero rows are updated, the update is older than what we have, so the state is unchanged; ack. If the new status is `refunded` and a row was updated, insert an `outbox` row for the refund email in the same transaction. Commit, then ack.
>
> **Email exactly once**: the email worker consumes the outbox events and records `(payment_id, 'refund_email')` with a unique constraint before calling the provider with that as the idempotency key, so a redelivered outbox event cannot send twice.
>
> **Why not strict ordering**: a FIFO lane per payment would also work, but a stuck message blocks that payment's later updates and redeliveries can still arrive late; the sequence check is needed anyway for resends of old updates, so ordering buys nothing extra. **Capacity**: at 20,000 updates per second and about 5 ms per transaction, 100 concurrent consumers suffice; the database write rate (20,000 small transactions per second) is the real constraint and may need batching of updates or sharding by payment ID ([[d5-sharding]]).

## Quick revision {#quick-revision}

- A queue is a durable buffer between producers and consumers: it decouples them in time, rate and failure, and makes the downstream work eventually consistent.
- Work queue: each message to one of many competing consumers (tasks, commands). Pub/sub: each message to every subscription (events); in practice, one queue per subscribing service with competing consumers inside it. Plain Redis pub/sub is not durable.
- Producer: wait for the broker's confirm; retries cause duplicates; use a transactional outbox to publish atomically with a database write. Keep messages small; claim-check large payloads.
- Broker: durability by replication; retention until ack (SQS: 4 days default, up to 14); push with prefetch or pull with long polling.
- Consumer: process, then ack. Throughput = concurrency ÷ time per message.
- Load leveling: backlog grows at arrivals − capacity, drains at capacity − ongoing arrivals. Alarm on oldest-message age. Bound every queue and decide what happens at the bound: block, reject with retry-after, shed, drop, scale.
- At-most-once (ack first), at-least-once (ack after), exactly-once effect (at-least-once + idempotent handler).
- Visibility timeout: received messages are hidden, not deleted; reappear if not acked in time. Too short: duplicates and false dead letters. Too long: slow recovery. Heartbeat to extend.
- DLQ after N receives; alarm on depth; keep context; longer retention than the source; redrive after a fix.
- Ordering only per key: FIFO message groups, Kafka partitions, RabbitMQ single active consumer, Service Bus sessions. Partitions cap group parallelism; one stuck message blocks its lane. Alternative: unordered delivery plus version checks.
- Poison messages: classify errors; dead-letter permanent ones fast; retry transient ones with exponential backoff, jitter and a circuit breaker; retry topics keep partitions flowing. Replay idempotently, selectively and at a controlled rate.

## Key takeaways {#key-takeaways}

- A queue moves work off the request path; use it for work that can finish after the response, and state what becomes eventually consistent.
- Pick the shape from the message: tasks go to work queues, events fan out through pub/sub to one queue per subscribing service.
- Delivery is at-least-once in practice, so every consumer must make duplicates harmless; "exactly once" is an effect you build, not a delivery the broker gives you.
- Acknowledge after processing, size the visibility timeout above the slow tail, and put a watched DLQ behind every queue.
- Ordering is a per-key property with real costs in parallelism and head-of-line blocking; often version checks are a cheaper way to get a correct final state.
- Queues postpone overload rather than removing it: compute backlog and drain time with spare capacity, bound the queue, and decide what happens when it is full.
- Retry transient failures with backoff and jitter, dead-letter permanent ones quickly, and only replay after the cause is fixed.
