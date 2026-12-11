---
summary: Amazon SQS is a fully managed message queue that lets one part of a system hand work to another without both being up at the same moment. You will learn how messages are sent, received and deleted, how the visibility timeout and dead-letter queues make failures safe, and when to choose a standard or a FIFO queue.
difficulty: intermediate
minutes: 55
objectives:
  - Explain the send, receive, delete lifecycle and why SQS delivers at least once
  - Choose between standard and FIFO queues from ordering, duplication and throughput needs
  - Size a visibility timeout and extend it safely for long-running work
  - Configure a dead-letter queue and redrive policy, and handle poison messages
  - Design an idempotent consumer that tolerates duplicate deliveries
---

## Introduction

When a customer places an order, the checkout API has a lot to do: charge the card, reserve stock, send a confirmation email, update analytics, notify the warehouse. If the API does all of it inline, the customer waits for the slowest step, and if the email provider is down the whole order fails. Worse, during a flash sale the API receives ten times its normal traffic, and every downstream system receives that spike at the same moment.

A **message queue** fixes this by putting a buffer between the part of the system that *creates* work and the part that *does* it. The checkout API writes a small message such as "order 4211 was placed" to the queue and returns to the customer. Separate **worker** processes read messages from the queue at their own pace and do the slow work. If the workers fall behind, messages wait. If a worker crashes, the message is not lost; another worker picks it up.

**Amazon Simple Queue Service (SQS)** is AWS's managed message queue, and one of its oldest services. You create a queue with one API call, and AWS runs the storage, replication and scaling. There are no brokers to size and no disks to fill. You pay per request (with a free tier of one million requests a month), not for idle capacity.

This lesson explains the message lifecycle, the two queue types (standard and FIFO), and the two features that make failures manageable: the visibility timeout and the dead-letter queue. It then shows how SQS is used with Lambda, Spring and SNS, and how it compares with Kafka.

## Before you start

- [[c15-iam]] — SQS access is controlled by IAM policies and by a queue policy.
- [[c15-lambda]] — Lambda is the most common SQS consumer; the event-source section links back here.
- [[c12-idempotency]] — the main defence against duplicate messages. This lesson explains what it needs, but the linked lesson goes deeper.
- [[c11-kafka-foundations]] — optional; useful for the comparison near the end.

## The intuition

Picture a shared to-do board in a workshop. Anyone can pin a job card on the board. A worker walks up, takes a card, and moves it to a "being worked on" tray that has a timer on it. When the worker finishes, they throw the card away. If the timer runs out first (because the worker went home sick), the card goes back on the board for someone else.

That board is a queue. Pinning a card is **sending** a message. Taking a card is **receiving** it. The tray with a timer is the **visibility timeout**. Throwing the card away is **deleting** it. And if one card keeps coming back because nobody can do the job (the instructions are unreadable), a supervisor eventually moves it to a separate "problem jobs" board: the **dead-letter queue**.

The analogy breaks in one important way. A real board has exactly one copy of each card. SQS stores every message on several servers for durability, and in rare cases two workers can both receive the same message. Your workers must be written so that doing a job twice is harmless.

## The message lifecycle

Every SQS interaction is an HTTPS API call. Three calls matter most.

1. **`SendMessage`** — a **producer** sends a message body (text, usually JSON) plus optional **message attributes** (typed key-value metadata). SQS stores it redundantly across multiple Availability Zones and returns a `MessageId`. The message can be up to 1 MiB; AWS raised this from 256 KiB in August 2025, so older documentation and client libraries still quote the smaller limit. For larger payloads, store the data in S3 and send a pointer (the "claim check" pattern; the SQS Extended Client Library for Java automates it).
2. **`ReceiveMessage`** — a **consumer** asks for up to 10 messages. Each message comes back with a **receipt handle**, a token that identifies *this particular receipt*. From that moment the message is **in flight**: hidden from other consumers for the visibility timeout.
3. **`DeleteMessage`** — after the consumer has finished the work, it deletes the message using the receipt handle. Only then is the message gone.

Two consequences follow, and both surprise newcomers. First, **reading a message does not remove it**. If your code receives a message and forgets to delete it, the message comes back. Second, SQS is **pull-based**: consumers poll. Nothing is pushed to your code (Lambda appears to receive pushes, but it is the Lambda service polling on your behalf).

```mermaid title="One message from send to delete"
sequenceDiagram
  participant P as Producer
  participant Q as SQS queue
  participant C as Consumer
  P->>Q: SendMessage(body)
  Q-->>P: MessageId
  C->>Q: ReceiveMessage(WaitTimeSeconds=20)
  Q-->>C: message + receipt handle (now invisible)
  C->>C: process the order
  C->>Q: DeleteMessage(receipt handle)
```

### Long polling

A consumer that calls `ReceiveMessage` in a loop on an empty queue wastes requests, and each request is billed. With **short polling** (the default, `WaitTimeSeconds=0`) SQS answers immediately and queries only a subset of its servers, so it can even return nothing while a message exists. With **long polling** (`WaitTimeSeconds` from 1 to 20), SQS waits until at least one message arrives or the wait expires, and queries all servers. Long polling cuts empty responses and cost, and lowers latency because the message is returned as soon as it arrives. Set it per call or as the queue's `ReceiveMessageWaitTimeSeconds` attribute; there is almost no reason not to use 20 seconds.

### Retention, delay and other queue settings

| Setting | Range | What it does |
|---|---|---|
| Message retention period | 1 minute to 14 days, default 4 days | Messages older than this are deleted whether processed or not |
| Visibility timeout | 0 seconds to 12 hours, default 30 seconds | How long a received message stays hidden |
| Delivery delay | 0 to 15 minutes | New messages stay invisible for this long after sending |
| Receive wait time | 0 to 20 seconds | Default long-poll wait |
| Redrive policy | DLQ ARN + `maxReceiveCount` | Where repeatedly failing messages go |

Delay can also be set per message on standard queues with a **message timer** (`DelaySeconds` on `SendMessage`); FIFO queues support only the queue-wide delay. Delays are useful for "retry this in five minutes" or "send the reminder after a short pause", but 15 minutes is the cap; longer schedules belong in EventBridge Scheduler.

### At-least-once delivery

SQS promises that a stored message is delivered **at least once**, not exactly once. For standard queues the duplication comes from SQS's own design: copies of each message live on several servers, and if one server is unavailable when you delete, that copy can later be delivered again. Duplicates also come from your side for both queue types: a consumer can finish the work, then crash or time out before `DeleteMessage` succeeds, and the message reappears.

The only robust answer is an **idempotent consumer**, one where processing the same message twice has the same effect as processing it once. Typical techniques are a database unique constraint on a business key ("one shipment per order id"), a processed-messages table written in the same transaction as the work, or a conditional write such as DynamoDB's `attribute_not_exists`. [[c11-idempotent-consumers]] covers these patterns in detail; they apply to SQS unchanged.

## Standard vs FIFO Queues {#c15-sqs-standard-vs-fifo}

SQS offers two queue types, and you choose when you create the queue; you cannot convert one to the other later. A **standard queue** gives the highest throughput with best-effort ordering and occasional duplicates. A **FIFO queue** (first in, first out) keeps messages in order within a group and removes duplicate sends, at the cost of lower throughput and some extra design work.

### Standard queues

A standard queue supports a nearly unlimited number of API calls per second. To get there, SQS spreads messages across many servers, which has two visible effects. **Ordering is best effort**: messages usually come out in roughly the order they went in, but not always. And **delivery is at least once**: a message can occasionally be delivered more than once.

For most background work these are fine. Sending emails, resizing images, indexing documents or recalculating a recommendation does not depend on order, and an idempotent consumer makes duplicates harmless. Standard is the default choice.

### FIFO queues

A FIFO queue's name must end in `.fifo`, for example `payments.fifo`. It adds two guarantees.

**Ordering within a message group.** Every message sent to a FIFO queue must carry a **`MessageGroupId`**. Messages with the same group id are delivered in the exact order they were sent, and SQS will not hand out a later message from a group while an earlier one from that group is still in flight. Messages in *different* groups are independent and can be processed in parallel by different consumers. The group id is therefore the unit of both ordering and parallelism: use something like an account id or an order id, so that events for one entity stay ordered while many entities are processed at once. If every message uses the same group id, the queue becomes strictly serial: one message at a time, everything else waits.

**Deduplication of sends.** Each message has a **`MessageDeduplicationId`**. If SQS receives a second message with the same deduplication id within a **five-minute window**, it accepts the call but does not deliver the copy. You can set the id yourself (for example the payment's transaction id) or enable **content-based deduplication**, where SQS uses a SHA-256 hash of the body. This protects against the most common duplicate source on the producer side: a network timeout that makes the producer retry a send that had actually succeeded.

AWS describes this as **exactly-once processing**, and that phrase needs care. It means SQS will not introduce duplicates and will drop duplicate sends inside the window. It does *not* mean your consumer cannot see a message twice: if a consumer receives a message and fails to delete it before the visibility timeout expires, the message is delivered again. Consumers of FIFO queues still need to be idempotent.

### Watching the guarantees happen

The program below is a small model, not the AWS SDK. It shows deduplication dropping a producer retry, and the group lock that stops a second message from `account-A` being handed out while the first is in flight. (Real SQS can return several messages of the *same* group in one batch, in order; the model takes one per group per receive to keep the lock easy to see.)

```java title="FifoGroups.java"
import java.util.*;

public class FifoGroups {
    record Msg(String group, String body, String dedupId) {}

    static final Deque<Msg> queue = new ArrayDeque<>();
    static final Map<String, Long> seenDedupIds = new HashMap<>();
    static final long DEDUP_WINDOW = 300; // seconds, as in SQS FIFO

    static void send(Msg m, long now) {
        Long firstSeen = seenDedupIds.get(m.dedupId());
        if (firstSeen != null && now - firstSeen < DEDUP_WINDOW) {
            System.out.println("send " + m.body() + " -> accepted but dropped as duplicate");
            return;
        }
        seenDedupIds.put(m.dedupId(), now);
        queue.add(m);
        System.out.println("send " + m.body() + " -> stored");
    }

    // One receive: the first message of each group that has nothing in flight
    static List<Msg> receive(Set<String> inFlightGroups) {
        List<Msg> batch = new ArrayList<>();
        Set<String> taken = new HashSet<>(inFlightGroups);
        for (Msg m : queue) {
            if (taken.add(m.group())) batch.add(m); // only the head of each free group
        }
        return batch;
    }

    public static void main(String[] args) {
        send(new Msg("account-A", "A1 deposit 100", "tx-1"), 0);
        send(new Msg("account-A", "A2 withdraw 30", "tx-2"), 1);
        send(new Msg("account-B", "B1 deposit 50", "tx-3"), 2);
        send(new Msg("account-A", "A1 deposit 100", "tx-1"), 3);   // producer retry

        List<Msg> first = receive(Set.of());
        System.out.println("receive 1: " + first.stream().map(Msg::body).toList());

        // A1 and B1 are in flight and not yet deleted: groups A and B are locked
        System.out.println("receive 2: " + receive(Set.of("account-A", "account-B")));

        queue.removeAll(first); // consumer deletes A1 and B1
        System.out.println("receive 3: " + receive(Set.of()).stream().map(Msg::body).toList());
    }
}
```

```output
send A1 deposit 100 -> stored
send A2 withdraw 30 -> stored
send B1 deposit 50 -> stored
send A1 deposit 100 -> accepted but dropped as duplicate
receive 1: [A1 deposit 100, B1 deposit 50]
receive 2: []
receive 3: [A2 withdraw 30]
```

The retry of `tx-1` arrives three seconds after the original, well inside the five-minute window, so it is dropped. The first receive gets the head of each group, so accounts A and B are processed in parallel. The second receive returns nothing even though `A2` is waiting, because `A1` is still in flight; if `A2` (a withdrawal) were processed before `A1` (the deposit that funds it), the account could go negative. Only after `A1` is deleted does `A2` become available.

That lock has a cost: **head-of-line blocking**. If `A1` fails repeatedly, every later message in group A waits until `A1` is deleted or moved to a dead-letter queue. Messages in other groups are unaffected.

### Throughput

Without batching, a FIFO queue supports 300 API calls per second per action (send, receive, delete). Batching up to 10 messages per call raises that to 3,000 messages per second. **High-throughput mode** for FIFO queues raises the limits much further (tens of thousands of messages per second, varying by Region) provided the load is spread over many message groups. A single message group is always processed one message at a time, so a hot group stays a bottleneck regardless of mode.

### Choosing

| Question | Standard | FIFO |
|---|---|---|
| Order matters per entity (account, order, document)? | No guarantee | Yes, per `MessageGroupId` |
| Duplicate sends must be dropped? | No, consumer handles it | Yes, five-minute window |
| Throughput | Nearly unlimited | 300/s per action, 3,000/s batched, more in high-throughput mode |
| Per-message delay | Yes | Queue-level only |
| Name | Any | Must end in `.fifo` |

A useful rule: start with standard and an idempotent consumer. Move to FIFO when the business logic is wrong if events for the same entity are processed out of order, as with balance changes, state machines (created, paid, shipped) or replicating changes to another store. Even then, think about whether you can make the consumer order-tolerant instead, for example by attaching a version number and ignoring stale updates.

## Visibility Timeout & DLQ {#c15-sqs-visibility-dlq}

The **visibility timeout** is the period after a consumer receives a message during which SQS hides that message from every other consumer. A **dead-letter queue (DLQ)** is an ordinary SQS queue that receives messages which have been received too many times without being deleted. Together they answer the question every queue must answer: what happens when a consumer fails?

### How the visibility timeout works

SQS has no idea whether your consumer succeeded. It only knows whether `DeleteMessage` was called. So when it hands a message out, it starts a timer, 30 seconds by default and up to 12 hours. If the consumer deletes the message before the timer runs out, the message is gone. If not, the message becomes visible again and the next `ReceiveMessage` can return it, to the same consumer or another. Each delivery increments the message's `ApproximateReceiveCount` attribute.

This is a **lease**, and it covers both failure modes. If the consumer process crashes, the lease expires and the work is retried. If the consumer throws an exception and does not delete, the same thing happens. No acknowledgement protocol or heartbeat is needed.

The danger is a timeout that is **too short**. Suppose processing usually takes 10 seconds but occasionally 45, and the timeout is 30. On the slow occasions the message reappears while the first consumer is still working, a second consumer picks it up, and the work is done twice in parallel. When the first consumer finally calls `DeleteMessage`, its receipt handle may no longer be the current one. A timeout that is **too long** has the opposite cost: after a crash, the message sits invisible for the whole period before anyone retries it.

Practical sizing:

- Set the timeout comfortably above the worst realistic processing time (around the p99 plus margin), not the average.
- For work whose length varies a lot, keep a modest timeout and **extend** it while working with `ChangeMessageVisibility`, like renewing a lease every so often. Spring Cloud AWS and other libraries can do this for you.
- With Lambda as the consumer, AWS recommends a queue visibility timeout of at least six times the function timeout, because the Lambda poller may retry a throttled batch.
- To give a message back early on purpose (for example, to retry sooner after a transient error), call `ChangeMessageVisibility` with `0`.

### Dead-letter queues and the redrive policy

Some messages can never succeed: a malformed JSON body, an order id that does not exist, a bug triggered by one specific input. These are **poison messages**. Without protection, a poison message is received, fails, reappears, fails again, and so on until the retention period expires, wasting compute and, in a FIFO queue, blocking its whole group.

A **redrive policy** on the source queue names a DLQ and a **`maxReceiveCount`**. When a message's receive count passes that number, SQS moves it to the DLQ instead of delivering it again. The DLQ must be the same type as the source (a FIFO queue needs a FIFO DLQ) and in the same account and Region. A **redrive allow policy** on the DLQ can restrict which source queues may use it.

The model below shows the timeline for one good message and one poison message with a 30-second timeout and `maxReceiveCount` of 3. Like the FIFO example it is a simulation, written to make each state change visible.

```java title="QueueSimulation.java"
import java.util.*;

public class QueueSimulation {
    // A tiny model of one SQS queue: just enough state to show the visibility timeout
    record Message(String id, String body, int receiveCount, long invisibleUntil) {}

    static final long VISIBILITY_TIMEOUT = 30; // seconds
    static final int MAX_RECEIVE_COUNT = 3;    // redrive policy
    static final List<Message> queue = new ArrayList<>();
    static final List<Message> dlq = new ArrayList<>();

    // ReceiveMessage: returns one visible message and hides it for the timeout
    static Optional<Message> receive(long now) {
        for (int i = 0; i < queue.size(); i++) {
            Message m = queue.get(i);
            if (m.invisibleUntil() > now) continue;          // still in flight
            if (m.receiveCount() >= MAX_RECEIVE_COUNT) {     // would exceed the limit
                dlq.add(queue.remove(i--));
                System.out.printf("t=%3d  %s moved to DLQ after %d receives%n",
                        now, m.id(), m.receiveCount());
                continue;
            }
            Message leased = new Message(m.id(), m.body(), m.receiveCount() + 1,
                    now + VISIBILITY_TIMEOUT);
            queue.set(i, leased);
            return Optional.of(leased);
        }
        return Optional.empty();
    }

    static void delete(String id) {
        queue.removeIf(m -> m.id().equals(id));
    }

    public static void main(String[] args) {
        queue.add(new Message("m1", "order 41", 0, 0));
        queue.add(new Message("m2", "order 42 (corrupt)", 0, 0));

        for (long now = 0; now <= 120; now += 10) {
            Optional<Message> got = receive(now);
            if (got.isEmpty()) continue;
            Message m = got.get();
            if (m.body().contains("corrupt")) {
                // The consumer throws, so it never calls DeleteMessage
                System.out.printf("t=%3d  %s receive #%d failed, not deleted%n",
                        now, m.id(), m.receiveCount());
            } else {
                delete(m.id());
                System.out.printf("t=%3d  %s processed and deleted%n", now, m.id());
            }
        }
        System.out.println("main queue: " + queue.size() + ", DLQ: " + dlq.size());
    }
}
```

```output
t=  0  m1 processed and deleted
t= 10  m2 receive #1 failed, not deleted
t= 40  m2 receive #2 failed, not deleted
t= 70  m2 receive #3 failed, not deleted
t=100  m2 moved to DLQ after 3 receives
main queue: 0, DLQ: 1
```

Read the gaps between lines. `m2` is received at t=10, then hidden until t=40; the polls at t=20 and t=30 find nothing. Each failure costs one full visibility timeout, so the visibility timeout multiplied by `maxReceiveCount` is roughly how long a poison message can hold things up. At t=100 the message would be on its fourth receive, so it goes to the DLQ instead.

### Operating a DLQ

A DLQ is only useful if someone looks at it. Three practices make it work:

- **Alarm on it.** Create a CloudWatch alarm on the DLQ's `ApproximateNumberOfMessagesVisible` greater than zero. A message in the DLQ is a bug or a data problem that a human should see (see [[c15-cloudwatch]]).
- **Keep retention long.** For standard queues, a message moved to a DLQ keeps its *original* enqueue timestamp, so a DLQ with the same retention as its source deletes messages almost immediately if they spent days failing. Set the DLQ's retention to the 14-day maximum. (For FIFO queues the timestamp is reset on the move.)
- **Redrive after fixing.** Once the bug is fixed, move the messages back to the source queue with the console's "Start DLQ redrive" or the `StartMessageMoveTask` API, and they are processed normally.

Pick `maxReceiveCount` with transient failures in mind. A value of 1 sends a message to the DLQ after a single timeout caused by a brief database outage; values of 3 to 5 are common. Be aware that a receive counts even if your consumer never got to process the message (for example, it received a batch of 10 and crashed on the first), so a too-low value moves healthy messages.

> [!WARNING] Delete after the work, never before
> Deleting the message first and then processing it turns at-least-once into at-most-once: if the process crashes between the two steps, the order is lost with no trace. Delete only after the work, including database commits, has succeeded.

## Consuming SQS in practice

### With the AWS CLI

The commands below create a DLQ and a main queue that uses it, then send, receive and delete one message. They need AWS credentials; the queue URL and account id will differ in your account.

```bash title="sqs-cli.sh"
aws sqs create-queue --queue-name orders-dlq \
  --attributes MessageRetentionPeriod=1209600

DLQ_ARN=$(aws sqs get-queue-attributes \
  --queue-url "$(aws sqs get-queue-url --queue-name orders-dlq --query QueueUrl --output text)" \
  --attribute-names QueueArn --query Attributes.QueueArn --output text)

aws sqs create-queue --queue-name orders --attributes '{
  "VisibilityTimeout": "60",
  "ReceiveMessageWaitTimeSeconds": "20",
  "RedrivePolicy": "{\"deadLetterTargetArn\":\"'"$DLQ_ARN"'\",\"maxReceiveCount\":\"5\"}"
}'

Q=$(aws sqs get-queue-url --queue-name orders --query QueueUrl --output text)
aws sqs send-message --queue-url "$Q" --message-body '{"orderId":4211}'
aws sqs receive-message --queue-url "$Q" --max-number-of-messages 10
# copy ReceiptHandle from the output, then:
aws sqs delete-message --queue-url "$Q" --receipt-handle "<receipt-handle>"
```

`MessageRetentionPeriod=1209600` is 14 days in seconds. Note that `RedrivePolicy` is itself a JSON string inside the attributes JSON, hence the escaped quotes.

### With Lambda

A Lambda **event source mapping** polls the queue for you, invokes the function with a batch of up to 10 messages (more with a batching window), and deletes the batch if the function returns successfully. If the function throws, the whole batch becomes visible again after the visibility timeout, including messages that succeeded. To avoid reprocessing those, enable **partial batch responses** (`ReportBatchItemFailures`) and return the ids of only the failed messages. [[c15-lambda-event-sources]] covers the mapping, scaling and retry behaviour.

### With Spring Boot

Spring Cloud AWS 3.x provides `@SqsListener`, which runs a long-polling loop, converts the JSON body to your type and, by default, deletes the message only if the method returns normally.

```java title="OrderListener.java"
import io.awspring.cloud.sqs.annotation.SqsListener;
import org.springframework.stereotype.Component;

@Component
public class OrderListener {
    private final OrderProcessor processor;

    public OrderListener(OrderProcessor processor) {
        this.processor = processor;
    }

    @SqsListener("orders")
    public void onOrder(OrderPlaced event) {
        // Throwing here leaves the message undeleted: it returns after the
        // visibility timeout and eventually reaches the DLQ.
        processor.handle(event); // must be idempotent: duplicates can happen
    }
}
```

This fragment needs `OrderProcessor` and the `OrderPlaced` record from your application, plus the `spring-cloud-aws-starter-sqs` dependency, so it is not runnable on its own.

## In real systems

- **Work queues behind an API.** The API validates the request, writes the essential state to the database, sends a message and returns `202 Accepted`. Workers in ECS or Lambda do the slow parts. To avoid losing the message when the database commit succeeds but the send fails, teams use the [[c11-transactional-outbox|transactional outbox]].
- **Load levelling.** During a spike the queue absorbs the burst and workers drain it at a steady rate that the database can handle.
- **Auto scaling on backlog.** Worker fleets scale on `ApproximateNumberOfMessagesVisible`, ideally divided by the number of workers ("backlog per instance") so that the target reflects how long the backlog will take to drain. See [[c15-auto-scaling]].
- **Fan-out.** One event published to an SNS topic is copied into several SQS queues, one per consuming service. See [[c15-sns-sqs-fanout]].
- **Monitoring.** The key metrics are `ApproximateNumberOfMessagesVisible` (backlog), `ApproximateAgeOfOldestMessage` (how stale the oldest work is, the best "are we keeping up" signal), `NumberOfMessagesSent` and DLQ depth.
- **Security.** Encryption at rest with SQS-managed keys (SSE-SQS, on by default for new queues) or KMS keys; a **queue policy** (a resource-based policy) to allow other accounts or services such as SNS and S3 to send; VPC interface endpoints so private subnets reach SQS without a NAT gateway.

## Trade-offs and alternatives

SQS is attractive because there is nothing to run: no brokers, partitions or capacity planning, and a standard queue absorbs almost any load. The costs are those of a simple queue. Consumers poll, so there is some latency (milliseconds with long polling, but not a push). Delivery is at least once. Once a message is deleted it is gone: there is no way to replay last week's messages to a new consumer, and each message is consumed by one consumer, not broadcast.

| Need | Better fit |
|---|---|
| Several services each need every event | SNS topic fanning out to one SQS queue per service, or EventBridge |
| Replay history, many independent readers, stream processing | Kafka (Amazon MSK) or Kinesis Data Streams; see [[c11-kafka-foundations]] |
| Content-based routing of events between services and SaaS | EventBridge ([[c15-eventbridge-kinesis]]) |
| Scheduling a job hours or days ahead | EventBridge Scheduler |
| Synchronous request and response | A direct HTTP call; a queue adds latency and complexity |

## Common mistakes

- **Treating receive as consume.** Forgetting `DeleteMessage` makes every message come back forever. Always delete after success (frameworks do it for you if the handler returns normally).
- **Visibility timeout shorter than processing time.** Produces parallel duplicate processing that looks like random double charges. Size it to the slow tail and extend it for long jobs.
- **Non-idempotent consumers.** "We use FIFO, so no duplicates" is wrong: a consumer failure or timeout redelivers even on FIFO. Guard every side effect with an idempotency key.
- **No DLQ, or a DLQ nobody watches.** Poison messages either loop until retention expires or disappear silently into the DLQ. Configure one and alarm on it.
- **DLQ retention equal to the source.** On standard queues, the original timestamp carries over, so messages can expire from the DLQ almost immediately.
- **One message group id for everything.** Turns a FIFO queue into a single-threaded queue and lets one poison message block all traffic.
- **Short polling in a tight loop.** Costs money and returns false empties. Use `WaitTimeSeconds=20`.

## Interview perspective

**"How would you make order processing asynchronous?"** Describe the API writing the order and enqueuing a message (with an outbox if consistency matters), workers long-polling the queue, deleting after success, a DLQ with an alarm, and an idempotent handler keyed on order id. Mention scaling workers on backlog or age of oldest message.

**"How do you prevent duplicate processing?"** Strong answers do not claim SQS prevents it. They explain at-least-once delivery, then a consumer-side idempotency mechanism: unique constraint, processed-message table in the same transaction, or a conditional write. FIFO deduplication helps only with duplicate *sends* inside five minutes.

**"What is the visibility timeout and how do you choose it?"** It is a lease; it must exceed the worst realistic processing time; extend it with `ChangeMessageVisibility` for long work; Lambda needs six times the function timeout.

**Follow-up: "SQS or Kafka?"** SQS for task queues where each message is work for one consumer and is then discarded; Kafka when many consumers read the same ordered stream independently, need replay, or you need very high throughput per partition with ordering.

```quiz
Q: A consumer receives a message, processes it successfully, then crashes before calling `DeleteMessage`. What happens?
- [ ] The message is lost because it was already received
- [ ] SQS detects the crash and deletes the message
- [x] The message becomes visible again after the visibility timeout and is delivered again
- [ ] The message moves to the DLQ immediately
> SQS only knows about deletes. When the visibility timeout expires the message reappears and is redelivered, which is why consumers must be idempotent. It moves to the DLQ only once its receive count passes `maxReceiveCount`.
```

```quiz
Q: In a FIFO queue, all messages use `MessageGroupId = "orders"`. One message keeps failing. What is the effect?
- [ ] Only that message is delayed; others continue in parallel
- [x] All later messages in the queue wait until the failing message is deleted or moved to the DLQ
- [ ] SQS skips the failing message and preserves order for the rest
- [ ] FIFO queues do not retry failed messages
> Ordering is enforced per group, and with a single group the whole queue is one ordered sequence. Nothing behind the failing head is delivered until it leaves the queue. Using a per-entity group id limits the blocking to that entity.
```

```quiz
Q: Which statement about FIFO "exactly-once processing" is accurate?
- [ ] Consumers of FIFO queues never see the same message twice
- [x] SQS drops duplicate sends with the same deduplication id within five minutes, but a consumer can still receive a message again if it fails to delete it in time
- [ ] FIFO deduplication lasts as long as the message retention period
- [ ] Content-based deduplication compares message attributes
> The guarantee concerns sending and SQS's own storage. A consumer that misses the visibility timeout gets the message again. The window is five minutes, and content-based deduplication hashes the body, not the attributes.
```

## Practice

1. Sketch the timeline for a message with visibility timeout 20 seconds and `maxReceiveCount` 4 whose consumer always fails after 5 seconds. When does it reach the DLQ? Change `VISIBILITY_TIMEOUT` and `MAX_RECEIVE_COUNT` in `QueueSimulation.java` to check.
2. Modify `QueueSimulation` so the consumer takes 40 seconds for `m1` with a 30-second timeout. Show how a second consumer could receive `m1` while the first is still working.
3. Design the message format and group id for a FIFO queue that carries bank account events. What would you use as the deduplication id?
4. Write the idempotency check for an `OrderPlaced` consumer that inserts a shipment row: what unique constraint, and what happens on the duplicate insert?
5. Choose CloudWatch alarms for a production queue and its DLQ, with thresholds and reasons.

## Quick revision {#quick-revision}

- SQS: managed, pull-based queue. `SendMessage` → `ReceiveMessage` (receipt handle, message in flight) → `DeleteMessage`. Reading does not delete.
- Delivery is at least once; consumers must be idempotent.
- Message size up to 1 MiB (256 KiB before August 2025); larger payloads go to S3 with a pointer.
- Retention 1 minute to 14 days (default 4 days). Delay up to 15 minutes. Receive up to 10 per call.
- Long polling: `WaitTimeSeconds` up to 20; fewer empty receives, lower cost and latency.
- Standard: nearly unlimited throughput, best-effort order, occasional duplicates.
- FIFO: `.fifo` name, ordering per `MessageGroupId`, five-minute dedup by `MessageDeduplicationId` or content hash, 300 calls/s per action (3,000 msg/s batched, more in high-throughput mode).
- Visibility timeout: default 30 s, max 12 h; size above slow-tail processing; extend with `ChangeMessageVisibility`; Lambda: at least 6x function timeout.
- DLQ via redrive policy and `maxReceiveCount`; same type, account and Region; alarm on its depth; long retention; redrive back after the fix.
- Key metrics: `ApproximateNumberOfMessagesVisible`, `ApproximateAgeOfOldestMessage`.

## Key takeaways {#key-takeaways}

- SQS decouples producers from consumers in time, absorbing spikes and surviving consumer failures.
- A message stays in the queue until it is explicitly deleted; the visibility timeout is a lease that makes crashed or failed work retry automatically.
- Duplicates are always possible, so every consumer needs an idempotency mechanism, FIFO or not.
- FIFO queues trade throughput for per-group ordering and send-side deduplication; choose the group id as the unit of ordering and parallelism.
- A dead-letter queue isolates poison messages, but only helps if it is alarmed, retained long enough and redriven after fixes.
- Use SQS for one-consumer work queues; reach for SNS or EventBridge to broadcast, and Kafka or Kinesis for replayable streams.
