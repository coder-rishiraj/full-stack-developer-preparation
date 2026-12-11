---
summary: Amazon SNS delivers one published message to many subscribers at once, which lets a service announce an event without knowing who listens. You will learn how topics, subscriptions and filter policies work, why SNS is almost always paired with SQS for reliable processing, and when EventBridge or Kinesis is the better tool.
difficulty: intermediate
minutes: 55
objectives:
  - Explain the publish/subscribe model and how SNS differs from a queue
  - Configure topics, subscriptions, filter policies and raw message delivery
  - Design an SNS to SQS fan-out with correct queue policies, DLQs and idempotent consumers
  - Compare SNS, SQS, EventBridge and Kinesis and choose one for a given integration problem
---

## Introduction

When an order is placed, several parts of a system care. The email service wants to send a confirmation. The warehouse wants to start picking. Analytics wants a record. A fraud check wants to score it. The order service could call each of them, but then it must know every consumer, wait for each one, handle each one's failures, and be changed every time a new consumer appears.

**Publish/subscribe** (pub/sub) inverts that. The order service **publishes** one message, "order 4211 was placed", to a named channel. Anyone interested has **subscribed** to that channel, and the messaging system delivers a copy to each subscriber. The publisher does not know how many subscribers there are, and adding a new one requires no change to the publisher.

**Amazon Simple Notification Service (SNS)** is AWS's managed pub/sub service. The channel is called a **topic**. Subscribers can be SQS queues, Lambda functions, HTTP(S) endpoints, email addresses, phone numbers (SMS), mobile apps (push notifications) and Amazon Data Firehose streams. SNS is push-based: it delivers to subscribers as soon as a message is published, rather than waiting for them to poll.

This lesson covers topics and subscriptions, filter policies, the SNS to SQS fan-out pattern that most production systems use, and an overview of EventBridge and Kinesis, the two other AWS integration services you will meet when SNS is not the right fit.

## Before you start

- [[c15-sqs]] — queues, visibility timeouts and DLQs. Fan-out delivers into SQS queues, so this lesson assumes the queue model.
- [[c15-iam]] — topic policies and queue policies are resource-based IAM policies.
- [[c15-lambda]] — Lambda subscribers and the asynchronous invocation model.
- [[c11-kafka-foundations]] — optional, for the Kinesis comparison.

## The intuition

A queue is a to-do board: each card is taken by one worker. A topic is a **newsletter**. The publisher writes an issue once, and the mailing service sends a copy to every subscriber. Some subscribers have a filter ("only send me issues about Europe"). If a subscriber's mailbox is full, the mailing service retries for a while, and can put undeliverable copies aside.

The important property of a newsletter, and of SNS, is that it **does not keep back issues** for new subscribers. A standard SNS topic delivers a message to whoever is subscribed at the moment of publishing and then forgets it. If nobody is subscribed, the message is simply dropped. That is why SNS is usually paired with SQS: the queue is the mailbox that keeps each subscriber's copy until it has been processed.

## Topics & Subscriptions {#c15-sns-topics-subscriptions}

An SNS **topic** is a named communication channel that publishers send messages to. A **subscription** connects a topic to one endpoint, such as an SQS queue or an HTTPS URL, and tells SNS to deliver a copy of every message (or every matching message) there. One topic can have many subscriptions, and one endpoint can subscribe to many topics.

### Creating a topic and publishing

A topic is identified by its Amazon Resource Name (ARN), for example `arn:aws:sns:eu-west-1:123456789012:orders`. Publishing is one API call carrying a message body (up to 256 KiB) and optional **message attributes**, typed key-value pairs used mainly for filtering.

```bash title="sns-cli.sh"
TOPIC_ARN=$(aws sns create-topic --name orders --query TopicArn --output text)

aws sns publish --topic-arn "$TOPIC_ARN" \
  --message '{"orderId":4211,"total":59.90}' \
  --message-attributes '{
    "eventType": {"DataType": "String", "StringValue": "OrderPlaced"},
    "country":   {"DataType": "String", "StringValue": "DE"}
  }'
```

`publish` returns a `MessageId` once SNS has durably accepted the message (it is stored across multiple Availability Zones until delivery). It does not wait for subscribers; delivery happens afterwards and independently for each subscription.

### Subscription protocols

| Protocol | Typical use | Notes |
|---|---|---|
| `sqs` | Durable processing by a worker service | The default choice for service-to-service events |
| `lambda` | Small reactions to events | SNS invokes the function asynchronously |
| `http` / `https` | Webhooks to external systems | Endpoint must confirm the subscription; retries follow a delivery policy |
| `email` / `email-json` | Human notifications, such as alarm emails | Recipient clicks a confirmation link |
| `sms` | Text messages to phones | Subject to country rules and spending limits |
| `application` | Mobile push via APNs, FCM and others | Uses platform application endpoints |
| `firehose` | Archiving events to S3 or analytics stores | Via Amazon Data Firehose |

HTTP(S) and email subscriptions start in a *pending confirmation* state: SNS sends a confirmation message with a token, and the subscription becomes active only after the endpoint confirms. This stops anyone from subscribing a victim's URL or inbox to a noisy topic. Subscriptions of SQS queues and Lambda functions in the same account are confirmed automatically when the owner creates them.

### Message format and raw delivery

By default SNS wraps each message in a JSON **envelope** before delivering it to SQS or HTTP endpoints:

```json title="SNS envelope as an SQS consumer sees it"
{
  "Type": "Notification",
  "MessageId": "5b1f8c2e-...",
  "TopicArn": "arn:aws:sns:eu-west-1:123456789012:orders",
  "Message": "{\"orderId\":4211,\"total\":59.90}",
  "Timestamp": "2026-12-11T09:15:02.123Z",
  "SignatureVersion": "1",
  "Signature": "...",
  "SigningCertURL": "https://sns.eu-west-1.amazonaws.com/...",
  "UnsubscribeURL": "https://sns.eu-west-1.amazonaws.com/?Action=Unsubscribe&...",
  "MessageAttributes": {
    "eventType": { "Type": "String", "Value": "OrderPlaced" }
  }
}
```

The original body is a string inside `Message`, so the consumer has to parse JSON twice. The signature fields let an HTTP endpoint verify that the message really came from SNS, which public webhooks should always do. For SQS subscribers, enabling **raw message delivery** on the subscription sends the original body unchanged and turns SNS message attributes into SQS message attributes. Most teams enable it for SQS subscriptions so that consumers see the same body whether a message came straight from a producer or through SNS.

### Filter policies

Without a filter, every subscriber receives every message. A **subscription filter policy** is a JSON document attached to a subscription; SNS delivers a message to that subscription only if the message matches. By default the policy is evaluated against message attributes. Setting the subscription's `FilterPolicyScope` to `MessageBody` evaluates it against the JSON body instead.

```json title="Filter policy on the eu-tax-queue subscription"
{
  "eventType": ["OrderPlaced", "OrderCancelled"],
  "country": ["DE", "FR"]
}
```

Matching rules: values inside one array are alternatives (OR), and different keys must all match (AND). So this policy accepts a message whose `eventType` is either value *and* whose `country` is DE or FR. A message missing a key the policy requires does not match. Beyond exact strings, policies support operators such as `{"prefix": "Order"}`, `{"anything-but": ["test"]}`, `{"numeric": [">=", 100]}` and `{"exists": true}`.

Filtering happens inside SNS, which has two benefits: subscribers do not pay to receive and discard messages they do not care about, and the producer still publishes each event exactly once.

The program below models a topic with three SQS subscriptions, two of them filtered. It is a simulation of SNS's matching logic in plain Java, not a call to AWS.

```java title="FanoutDemo.java"
import java.util.*;
import java.util.function.Predicate;

public class FanoutDemo {
    // A subscription = an endpoint name + a filter over message attributes
    record Subscription(String endpoint, Predicate<Map<String, String>> filter) {}

    static final List<Subscription> subscriptions = new ArrayList<>();
    static final Map<String, List<String>> queues = new TreeMap<>();

    static void subscribe(String queue, Predicate<Map<String, String>> filter) {
        subscriptions.add(new Subscription(queue, filter));
        queues.put(queue, new ArrayList<>());
    }

    // Publish once; the topic copies the message to every matching subscriber
    static void publish(String body, Map<String, String> attrs) {
        int delivered = 0;
        for (Subscription s : subscriptions) {
            if (s.filter().test(attrs)) {
                queues.get(s.endpoint()).add(body);
                delivered++;
            }
        }
        System.out.println("publish " + body + " -> copies: " + delivered);
    }

    public static void main(String[] args) {
        // Like {"eventType": ["OrderPlaced"]}
        subscribe("email-queue", a -> "OrderPlaced".equals(a.get("eventType")));
        // Like {"eventType": ["OrderPlaced", "OrderCancelled"], "country": ["DE", "FR"]}
        subscribe("eu-tax-queue", a -> Set.of("OrderPlaced", "OrderCancelled")
                .contains(a.get("eventType")) && Set.of("DE", "FR").contains(a.get("country")));
        // No filter policy: receives everything
        subscribe("analytics-queue", a -> true);

        publish("order-1", Map.of("eventType", "OrderPlaced", "country", "DE"));
        publish("order-2", Map.of("eventType", "OrderPlaced", "country", "US"));
        publish("order-1-cancel", Map.of("eventType", "OrderCancelled", "country", "DE"));
        publish("cart-9", Map.of("eventType", "CartAbandoned", "country", "US"));

        queues.forEach((q, msgs) -> System.out.println(q + ": " + msgs));
    }
}
```

```output
publish order-1 -> copies: 3
publish order-2 -> copies: 2
publish order-1-cancel -> copies: 2
publish cart-9 -> copies: 1
analytics-queue: [order-1, order-2, order-1-cancel, cart-9]
email-queue: [order-1, order-2]
eu-tax-queue: [order-1, order-1-cancel]
```

Each `publish` is a single call, yet `order-1` lands in three queues. `order-2` is a US order, so the EU tax queue's `country` condition fails. `cart-9` matches neither filter and reaches only the unfiltered analytics queue. The publisher never decided any of this; adding a fourth subscriber would not change a line of publishing code. (`TreeMap` is used only so the queues print in a stable order.)

### Delivery, retries and failures

SNS delivers to each subscription independently. If an endpoint fails, SNS retries according to a **delivery policy**. For AWS-managed endpoints (SQS and Lambda), SNS retries for a very long time, many thousands of attempts over days, so a temporary throttle does not lose messages. For HTTP(S) endpoints the default policy is much shorter, a few retries over roughly a minute, and you can configure the number of retries, backoff and throttle rate.

When retries are exhausted, the message is dropped for that subscription unless the subscription has its own **redrive policy** pointing to an SQS dead-letter queue. A subscription DLQ catches messages SNS could not *deliver* (for example, because the queue policy denies SNS, the KMS key is not usable, or the HTTP endpoint keeps returning 500). It is different from the DLQ on an SQS queue, which catches messages that were delivered but that the consumer could not *process*.

### Standard and FIFO topics

A **standard topic** offers very high throughput, best-effort ordering and at-least-once delivery, so subscribers may occasionally see duplicates. A **FIFO topic** (name ending in `.fifo`) preserves order per `MessageGroupId` and deduplicates publishes within a five-minute window, mirroring SQS FIFO queues. FIFO topics deliver only to SQS queues (FIFO or standard), have lower throughput limits than standard topics, and offer **message archiving and replay**: you can keep published messages for a retention period and replay them to a subscription, for example to rebuild a consumer's state. Standard topics have no replay.

### Access control

A **topic policy** is a resource-based policy that says who may publish to and subscribe to the topic, used for cross-account access and for AWS services such as S3 event notifications or CloudWatch alarms publishing to the topic. Publishers inside the account also need IAM permission for `sns:Publish`. Topics can be encrypted at rest with a KMS key; when they are, the publishing service and SNS itself need permission to use that key, a common source of silently failing integrations.

## SNS → SQS Fan-out Pattern {#c15-sns-sqs-fanout}

The **fan-out pattern** connects one SNS topic to several SQS queues, one per consuming service. The producer publishes each event once; SNS copies it into every queue; each service processes its own queue at its own pace, with its own retries and dead-letter queue. It is the standard way on AWS to send one event to many independent consumers durably.

### Why not subscribe services directly?

You could subscribe each service's Lambda function or HTTP endpoint directly to the topic. The problem is that SNS pushes and does not wait. If the email service is down for an hour, SNS's HTTP retries are long exhausted; if a Lambda subscriber is throttled, it depends on the asynchronous invocation retries. Inserting a queue changes the failure model:

- **Durability per consumer.** Each queue holds its copy for up to 14 days, so a consumer that is down simply catches up when it comes back.
- **Independent pace.** A slow analytics consumer does not slow the email consumer; each queue drains at its own rate and scales on its own backlog.
- **Independent retries and DLQs.** A bug in one consumer sends its messages to *its* DLQ without affecting others.
- **Batching and back-pressure.** Workers pull batches of up to 10 when they have capacity, instead of being pushed to by SNS.

```mermaid title="Order events fanned out to three services"
flowchart LR
  O["Order service"] -->|"Publish once"| T["SNS topic: orders"]
  T -->|"filter: OrderPlaced"| Q1["SQS email-queue"]
  T -->|"no filter"| Q2["SQS analytics-queue"]
  T -->|"filter: country DE or FR"| Q3["SQS eu-tax-queue"]
  Q1 --> W1["Email worker"]
  Q2 --> W2["Analytics worker"]
  Q3 --> W3["Tax worker"]
  Q1 -.-> D1["email DLQ"]
  Q3 -.-> D3["tax DLQ"]
```

### Wiring it correctly

Setting up fan-out takes four pieces per consumer, and missing any one of them is the usual reason "SNS publishes but nothing arrives".

1. **The queue**, with its own DLQ and redrive policy as in [[c15-sqs-visibility-dlq]].
2. **A queue policy allowing SNS to send.** SQS rejects messages from SNS unless the queue's resource policy grants `sqs:SendMessage` to the service principal `sns.amazonaws.com`, restricted to your topic:

```json title="Queue policy on email-queue"
{
  "Version": "2012-10-17",
  "Statement": [{
    "Effect": "Allow",
    "Principal": { "Service": "sns.amazonaws.com" },
    "Action": "sqs:SendMessage",
    "Resource": "arn:aws:sqs:eu-west-1:123456789012:email-queue",
    "Condition": {
      "ArnEquals": { "aws:SourceArn": "arn:aws:sns:eu-west-1:123456789012:orders" }
    }
  }]
}
```

   The `aws:SourceArn` condition matters: without it, any SNS topic in any account could send to your queue.
3. **The subscription**, usually with raw message delivery and a filter policy.
4. **KMS permissions**, if the queue is encrypted with a customer managed key: the key policy must allow `sns.amazonaws.com` to use `kms:GenerateDataKey` and `kms:Decrypt`. The default SQS-managed encryption (SSE-SQS) needs nothing extra.

```bash title="Subscribe a queue with raw delivery and a filter"
aws sns subscribe --topic-arn "$TOPIC_ARN" --protocol sqs \
  --notification-endpoint arn:aws:sqs:eu-west-1:123456789012:email-queue \
  --attributes '{
    "RawMessageDelivery": "true",
    "FilterPolicy": "{\"eventType\":[\"OrderPlaced\"]}"
  }'
```

### Design rules that keep fan-out healthy

**Every consumer must be idempotent.** Standard SNS and standard SQS are both at-least-once, so duplicates can enter at two hops. Key each side effect on the event id or business key, as described in [[c11-idempotent-consumers]].

**Publish events, not commands.** A fan-out message should describe something that happened (`OrderPlaced`, with the data consumers need), not tell a particular service what to do. Commands addressed to one service belong on that service's queue directly.

**Publish reliably.** If the order service commits the order to its database and then crashes before calling `Publish`, the event is lost. The [[c11-transactional-outbox|transactional outbox]] writes the event to an outbox table in the same transaction and publishes from there.

**Ordering needs FIFO end to end.** If consumers must see events for one order in sequence, use a FIFO topic with FIFO queues and the order id as the message group id. A standard topic does not preserve order even if the queues are FIFO.

**Watch every queue.** Alarm on each queue's `ApproximateAgeOfOldestMessage` and on each DLQ's depth, and on the topic's `NumberOfNotificationsFailed`.

> [!TIP] Fan-out also works with S3 events
> An S3 bucket can send event notifications to one SNS topic, which then fans out to several queues. This avoids the limitation that overlapping S3 notification rules cannot target several destinations for the same event type and prefix.

## EventBridge & Kinesis Overview {#c15-eventbridge-kinesis}

SNS and SQS are not the only integration services on AWS. **Amazon EventBridge** is an event bus that routes events to targets using content-based rules. **Amazon Kinesis Data Streams** is a durable, ordered, replayable stream for high-volume data, closer to Kafka than to a queue. Knowing what each does well lets you pick the simplest one that fits.

### EventBridge

An **event bus** receives events, which are JSON documents with a standard envelope (`source`, `detail-type`, `detail`, `time`, `account`, `region`). Every account has a **default event bus** on which AWS services publish their own events: an EC2 instance changed state, a CodePipeline execution failed, an S3 object was created (if enabled). You can create **custom buses** for your application events and receive events from SaaS partners such as Zendesk or Datadog.

A **rule** on a bus has an **event pattern**, and each rule can have up to five **targets** (Lambda, SQS, SNS, Step Functions, API destinations that call any HTTP API, other buses, and many more). The pattern language is the same family as SNS filter policies, but it matches against the whole event, including nested fields in `detail`:

```json title="Rule pattern: large orders from the checkout service"
{
  "source": ["com.example.checkout"],
  "detail-type": ["OrderPlaced"],
  "detail": { "total": [{ "numeric": [">=", 1000] }] }
}
```

EventBridge adds features SNS does not have: an **archive** that stores events so you can **replay** them later, a **schema registry** that discovers event shapes and generates code bindings, **input transformers** that reshape events per target, **EventBridge Pipes** for point-to-point source → filter → enrich → target integrations, and **EventBridge Scheduler** for one-off and recurring schedules at scale. Delivery to targets is retried for up to 24 hours by default, with a DLQ per target.

The trade-offs are latency and throughput. EventBridge typically adds more latency than SNS (often tens to hundreds of milliseconds) and has per-account, per-Region publishing quotas (adjustable), while SNS standard topics handle very high publish rates with lower latency. A common rule of thumb: use **EventBridge** for routing domain events between services, teams and accounts, and for reacting to AWS service events; use **SNS** for high-throughput fan-out, mobile push, SMS and email.

### Kinesis

**Kinesis Data Streams** stores records in an ordered, append-only log split into **shards**. A producer writes a record with a **partition key**; the key's hash decides the shard, and records with the same key stay in order within that shard. In provisioned mode each shard accepts up to 1 MB/s or 1,000 records/s of writes and serves 2 MB/s of reads; **on-demand** mode manages shard count for you.

The key difference from SQS: reading does not remove anything. Records stay for the **retention period** (24 hours by default, extendable up to 365 days), and every consumer keeps its own position (a sequence number checkpoint). Many applications can read the same stream independently, and any of them can rewind and **replay**. That makes Kinesis suitable for clickstreams, telemetry, change data capture and real-time analytics, where several consumers each need the whole ordered stream. The cost is capacity planning (shards), per-shard ordering only, and consumer complexity (the Kinesis Client Library or Lambda event source mappings handle checkpointing).

**Amazon Data Firehose** (formerly Kinesis Data Firehose) is a different service: a fully managed delivery pipe that buffers incoming records and writes them to S3, Redshift, OpenSearch or HTTP endpoints, optionally transforming them with Lambda. You do not read from Firehose; it delivers for you. It is the usual way to land event streams in a data lake.

### Choosing between them

| Need | Service | Why |
|---|---|---|
| One consumer processes each task, with retries | SQS | Queue semantics, visibility timeout, DLQ |
| Broadcast each event to several consumers, high throughput | SNS (+ SQS per consumer) | Push fan-out with filter policies |
| Route events by content between services, accounts, SaaS; react to AWS events | EventBridge | Rich patterns, many targets, archive and replay |
| Ordered, replayable high-volume stream read by many consumers | Kinesis Data Streams (or Kafka on MSK) | Log with retention and per-consumer positions |
| Load streaming data into S3 or a warehouse | Data Firehose | Managed buffering and delivery |

These services combine. A clickstream might enter Kinesis, be processed by a Lambda that emits business events to EventBridge, whose rules send some events to an SNS topic that fans out to SQS queues. Pick each hop by the semantics it needs, not by habit.

## In real systems

- **Domain events in microservices.** Each service owns one or more topics (`orders`, `payments`) and other services subscribe their own queues. Teams agree on a versioned event schema, add fields compatibly, and never rename or remove fields without a new version.
- **Alarms and operations.** CloudWatch alarms publish to SNS topics, which fan out to email, an on-call tool's HTTPS endpoint and a Lambda that posts to chat (see [[c15-cloudwatch-metrics-alarms]]).
- **Cross-account events.** A central topic in one account with a topic policy allowing subscriptions from other accounts, or an EventBridge bus that forwards events across accounts in an organisation.
- **Mobile and SMS notifications.** SNS mobile push and SMS for user-facing notifications, with spend limits and opt-out handling.
- **Monitoring.** `NumberOfMessagesPublished`, `NumberOfNotificationsDelivered`, `NumberOfNotificationsFailed` and `NumberOfNotificationsFilteredOut` per topic, plus each subscriber queue's age of oldest message.

## Trade-offs and alternatives

SNS is simple, fast and cheap for fan-out: one publish, many deliveries, no infrastructure. Its limits come from being push-based and storage-light. Standard topics keep no history, so a subscriber added tomorrow cannot see today's events, and a direct HTTP or Lambda subscriber that fails for long enough loses messages unless a subscription DLQ catches them. Ordering is best effort unless you use FIFO, which reduces throughput and restricts subscribers to SQS. Messages are limited to 256 KiB, so large payloads go to S3 with a reference in the message.

If you need replay, pick EventBridge archives, FIFO topic archiving, Kinesis or Kafka. If you have exactly one consumer, send to its SQS queue directly; a topic adds a hop with no benefit until a second consumer appears (though some teams publish to a topic from day one to make adding consumers trivial).

## Common mistakes

- **Expecting SNS to store messages.** Publishing to a topic with no subscribers loses the message. Subscribe a queue before you rely on the events.
- **Missing queue policy.** The subscription shows as confirmed, publishes succeed, and the queue stays empty because SQS rejects SNS. Grant `sqs:SendMessage` to `sns.amazonaws.com` with an `aws:SourceArn` condition.
- **Encrypted queue with a customer managed KMS key that SNS cannot use.** Same symptom; fix the key policy.
- **Forgetting raw delivery, then parsing the wrong layer.** Consumers read the envelope's `Message` string as if it were the event, or vice versa. Decide on raw delivery per subscription and be consistent.
- **Filter on an attribute the publisher never sets.** Filter policies evaluate message attributes by default; if the publisher puts `eventType` only in the body, nothing matches. Set the attribute, or use `FilterPolicyScope: MessageBody`.
- **Critical work on a direct Lambda or HTTP subscription without a buffer.** Use SNS → SQS → consumer for anything that must not be lost.
- **Assuming no duplicates.** Standard topics are at-least-once; consumers must be idempotent.

## Interview perspective

**"How do you notify several services when an order is placed?"** Publish an `OrderPlaced` event once to an SNS topic (via an outbox for reliability); each service subscribes its own SQS queue, with filter policies where it only needs some events, a DLQ per queue, and idempotent handlers keyed on the event id. Explain why the queues are there: durability, independent pace and isolated failures.

**"SNS vs SQS?"** SNS is push-based pub/sub: one message, many subscribers, no storage. SQS is a pull-based queue: each message processed by one consumer, stored until deleted. They are complementary, not alternatives.

**"SNS vs EventBridge?"** Both fan out. EventBridge offers richer content-based routing, many more target types, AWS service events, SaaS sources, schema registry, archive and replay, at higher latency and lower default throughput. SNS is better for high-throughput fan-out and for SMS, email and mobile push.

**Follow-up: "A new service needs last month's events."** Standard SNS cannot provide them. Options are an EventBridge archive with replay, FIFO topic archiving, a Kinesis or Kafka stream with long retention, or rebuilding from the source of truth (a database export or an S3 event archive fed by Firehose).

```quiz
Q: An SNS topic has an SQS subscription that shows as confirmed. Publishes succeed, but the queue stays empty. What is the most likely cause?
- [ ] SNS only delivers to SQS FIFO queues
- [x] The queue's resource policy does not allow `sns.amazonaws.com` to call `sqs:SendMessage` for this topic
- [ ] The consumer has not called `ReceiveMessage` yet, so SNS waits
- [ ] SNS delivers only after the subscriber polls the topic
> SNS pushes into the queue, and SQS rejects the send unless the queue policy grants SNS permission. SNS does not wait for consumers, and standard queues are valid subscribers. A customer managed KMS key that SNS cannot use produces the same symptom.
```

```quiz
Q: A filter policy is `{"eventType": ["OrderPlaced", "OrderCancelled"], "country": ["DE"]}`. Which message attributes match?
- [ ] `eventType=OrderPlaced`, no `country` attribute
- [ ] `eventType=OrderShipped`, `country=DE`
- [x] `eventType=OrderCancelled`, `country=DE`
- [ ] `eventType=OrderPlaced`, `country=FR`
> Values within one key are alternatives, and all keys must match. A missing key does not match, so the first option fails. Only the third satisfies both `eventType` and `country`.
```

```quiz
Q: Which service fits "five analytics jobs each need to read the same ordered clickstream, and one of them must be able to reprocess the last three days"?
- [ ] SQS standard queue
- [ ] SNS standard topic
- [x] Kinesis Data Streams with retention of at least three days
- [ ] Data Firehose
> Kinesis keeps records for the retention period and lets each consumer track its own position, so several readers can share one stream and rewind. SQS deletes consumed messages, SNS keeps no history, and Firehose delivers data to a destination rather than serving readers.
```

## Practice

1. Extend `FanoutDemo.java` with a numeric filter (orders with `total >= 100`) and an "anything-but" filter (all events except `CartAbandoned`). Predict the output before running it.
2. Write the full set of resources (topic, two queues, two DLQs, queue policies, subscriptions with raw delivery) for an `orders` fan-out, as CLI commands or CloudFormation.
3. A team publishes `OrderPlaced`, `OrderPaid` and `OrderShipped`, and the shipping service needs them in order per order. Redesign the topic and queues and name the group id.
4. For each scenario, choose SQS, SNS, EventBridge or Kinesis and justify it: nightly report jobs; reacting when any EC2 instance in the account stops; IoT telemetry from 50,000 devices; sending an SMS when a delivery is near.

## Quick revision {#quick-revision}

- SNS: managed push-based pub/sub. Publisher → topic → copy per subscription. Standard topics store nothing after delivery.
- Protocols: SQS, Lambda, HTTP(S), email, SMS, mobile push, Firehose. HTTP(S) and email require confirmation.
- Message up to 256 KiB; larger payloads go to S3 with a reference.
- Envelope JSON by default (`Message` is a string); raw message delivery sends the original body to SQS/HTTP/Firehose.
- Filter policies: per subscription; OR within a key, AND across keys; on attributes by default or on the body with `FilterPolicyScope: MessageBody`; operators `prefix`, `anything-but`, `numeric`, `exists`.
- Delivery retries per subscription; long for SQS and Lambda, short and configurable for HTTP; subscription DLQ for undeliverable messages.
- FIFO topics: `.fifo`, order per `MessageGroupId`, dedup in five minutes, SQS subscribers only, archive and replay.
- Fan-out: topic → one SQS queue per consumer, each with DLQ; queue policy for `sns.amazonaws.com` with `aws:SourceArn`; KMS key policy if CMK; idempotent consumers; outbox for reliable publish.
- EventBridge: buses, rules with event patterns, up to 5 targets per rule, AWS service events, archive and replay, Pipes, Scheduler.
- Kinesis Data Streams: shards, partition key ordering, retention 24 h to 365 days, replay, many readers. Firehose: managed delivery to S3 and warehouses.

## Key takeaways {#key-takeaways}

- SNS lets a producer announce an event once without knowing its consumers; subscribers and filters decide who receives it.
- SNS pushes and forgets, so durable processing comes from subscribing SQS queues, each with its own DLQ and pace.
- Most "nothing arrives" problems are permissions: the queue policy, the topic policy or the KMS key policy.
- Both hops are at-least-once, so consumers must be idempotent; ordering requires FIFO from topic to queue.
- EventBridge is the richer router for domain and AWS service events; Kinesis is the replayable stream for high-volume ordered data; SQS remains the work queue.
