---
summary: A consumer group is how Kafka spreads the work of reading a topic across many processes while keeping each partition's records in order. You will learn how partitions are shared out among group members, why one partition never has two readers in the same group, how separate groups each get every record, and how to size and run groups in production.
difficulty: intermediate
minutes: 45
objectives:
  - Explain what `group.id` does and how a group divides a topic's partitions among its members
  - Predict the assignment produced for a given number of partitions and consumers, including idle members
  - Explain why a partition is read by at most one consumer per group, and what that guarantees
  - Compare load balancing inside one group with fan-out across several groups
  - Diagnose common group mistakes such as over-provisioned consumers and shared group ids
---

## Introduction

Imagine an `orders` topic that receives 20,000 records a second, and a fulfilment service that needs about one millisecond of work per record. One process can handle roughly 1,000 records a second, so a single reader would fall further behind every second. You need twenty processes reading in parallel. That raises two questions at once: how do twenty processes split the topic so that no record is handled twice and none is skipped, and how do they keep doing that while instances start, crash and get redeployed?

Kafka's answer is the **consumer group**. Every consumer is started with a **`group.id`**, a string naming the application it belongs to, such as `fulfillment-service`. Kafka treats all consumers with the same `group.id` as one logical subscriber and shares the topic's **partitions** out among them. Each partition is given to exactly one member, so that member reads it alone, in order, and records its progress for the whole group.

The same mechanism also solves the opposite problem. A second application, say `analytics-service`, uses a different `group.id` and receives every record of `orders` too, independently and at its own pace. So one concept gives you both of the classic messaging patterns: **load balancing** within a group and **publish/subscribe fan-out** across groups.

Almost every Kafka consumer in production runs inside a group, including every Spring `@KafkaListener`. This lesson covers how groups divide work, the rule that one partition has one reader per group, what happens behind the scenes, and how to size and operate groups. The moving parts of membership changes have their own lesson, [[c11-rebalancing]]; this one uses rebalancing only as "the group recomputes who owns what". Versions referenced are Apache Kafka 3.x and 4.x.

## Before you start

- [[c11-partitions]] — a topic is split into partitions, each an independently ordered log. Groups share out partitions, not individual records.
- [[c11-consumers]] — the poll loop: a consumer repeatedly calls `poll()`, gets a batch of records and processes it.
- [[c11-distributed-commit-log]] — records are addressed by **offset**, their position in a partition. Groups remember progress as offsets; [[c11-offsets]] covers that in depth.
- [[c11-point-to-point-vs-pubsub]] — helpful background on the two messaging patterns groups unify.

## The intuition

Picture a restaurant kitchen with six order rails, one per table section. Each rail holds tickets in the order they arrived. The kitchen team is the group. The head chef hands out rails: with three cooks, each takes two rails; with six cooks, each takes one. A cook works through their rails top to bottom, so the tickets for a given section are always cooked in order. Two cooks never pull tickets from the same rail, because then a dessert might come out before the starter.

If a seventh cook arrives, there is no rail left for them. They stand around until somebody leaves. The way to use more cooks is to add more rails, which in Kafka means more partitions.

Now a second team arrives — the bar staff — who also need to see every ticket to prepare drinks. They do not take rails away from the cooks. They get their own copy of every rail and keep their own bookmark on each. That is a second consumer group.

The analogy has one limit worth naming: in a kitchen, tickets are torn off once cooked. Kafka records are not removed when a group reads them. A partition is a log that stays put (until retention deletes old segments), and each group only moves its own bookmark forward. That is why many groups can read the same data at no extra cost to each other.

## What a consumer group is

A consumer group is a set of consumer instances sharing one `group.id` and subscribing to one or more topics. Kafka guarantees two things about it:

1. **Every partition of the subscribed topics is assigned to exactly one member** of the group at any time (as long as the group has at least one member).
2. **The group has one committed position per partition**, stored by Kafka, so whichever member owns a partition next continues from where the previous owner left off.

Here is the shape in the Java client. The subscription and the group id are all a consumer needs to join; it does not choose partitions itself.

```java title="FulfillmentConsumer.java"
import java.time.Duration;
import java.util.List;
import java.util.Properties;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;

public class FulfillmentConsumer {
    public static void main(String[] args) {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:9092");
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "fulfillment-service");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);

        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(props)) {
            consumer.subscribe(List.of("orders"));   // join the group; Kafka picks partitions
            while (true) {
                for (ConsumerRecord<String, String> r : consumer.poll(Duration.ofMillis(500))) {
                    System.out.printf("p%d@%d %s%n", r.partition(), r.offset(), r.value());
                }
            }
        }
    }
}
```

This program needs the `kafka-clients` library and a running broker, so it is shown without output. Start it three times and the three processes will report records from different partitions: each instance prints only the partitions it was given. Stop one, and within seconds the other two start printing records from its partitions as well.

The key call is `subscribe`. It says "I am a member of `fulfillment-service`, interested in `orders`", and leaves the division of partitions to the group protocol. The alternative, `assign`, picks partitions by hand and bypasses group membership entirely; [[c11-subscribe-assign]] compares the two.

In Spring for Apache Kafka the same thing is declared with an annotation. The `concurrency` attribute starts several consumers inside one application instance, all in the same group:

```java title="FulfillmentListener.java"
@Component
class FulfillmentListener {
    // concurrency = 3 creates three KafkaConsumer instances, all members of the group
    @KafkaListener(topics = "orders", groupId = "fulfillment-service", concurrency = "3")
    void fulfill(ConsumerRecord<String, OrderCreated> record) {
        fulfillmentService.process(record.value());
    }
}
```

Two instances of this service, each with `concurrency = "3"`, make a group of six members.

## Group Load Balancing {#c11-group-load-balancing}

**Group load balancing** is the way a consumer group divides the partitions of its topics among its members, so that adding members spreads the reading work and removing members hands that work to the survivors. The unit of work is the partition: Kafka never splits one partition between members, it only decides which member gets which whole partitions.

### Who decides, and how

When the membership of a group changes, the group goes through a **rebalance** and a new assignment is computed. With the classic protocol, which every Kafka 3.x client uses, one consumer is elected **group leader** and runs a pluggable **assignor** — a class that takes the list of members and partitions and returns who gets what. The broker passes the result back to every member. With the newer consumer protocol from KIP-848 (generally available in Kafka 4.0, enabled on the client with `group.protocol=consumer`) the broker computes the assignment itself. Either way, the input is the same: the members, their subscriptions and the partitions.

The assignor is chosen with `partition.assignment.strategy`. The built-in classic assignors are:

| Assignor | How it divides | Notes |
|---|---|---|
| `RangeAssignor` | Per topic, gives each member a consecutive block of partitions | Part of the default list; can skew across many topics |
| `RoundRobinAssignor` | Lays out all topic-partitions and deals them out one at a time | Even counts, but moves everything on a rebalance |
| `StickyAssignor` | Balanced, and keeps previous ownership where it can | Still revokes everything during the rebalance (eager) |
| `CooperativeStickyAssignor` | Balanced and sticky, revokes only what must move | Incremental rebalancing; see [[c11-cooperative-rebalance]] |

Since Kafka 3.0 the Java client's default is the list `[RangeAssignor, CooperativeStickyAssignor]`: groups use range by default, and the list allows a later rolling switch to cooperative-sticky.

### Seeing an assignment

The program below implements the range and round-robin strategies in plain Java so you can see what they produce. It is a simplified model (the real assignors also handle different subscriptions per member), but for a group where everyone subscribes to the same topics it gives the same split.

```java title="AssignmentDemo.java"
import java.util.*;

public class AssignmentDemo {
    // Range: per topic, consecutive blocks; the first (n % c) consumers get one extra.
    static Map<String, List<String>> range(List<String> consumers, Map<String, Integer> topics) {
        Map<String, List<String>> out = new TreeMap<>();
        consumers.forEach(c -> out.put(c, new ArrayList<>()));
        List<String> sorted = new ArrayList<>(consumers);
        Collections.sort(sorted);
        for (var t : new TreeMap<>(topics).entrySet()) {
            int n = t.getValue(), c = sorted.size(), next = 0;
            for (int i = 0; i < c; i++) {
                int count = n / c + (i < n % c ? 1 : 0);
                for (int k = 0; k < count; k++) out.get(sorted.get(i)).add(t.getKey() + "-" + next++);
            }
        }
        return out;
    }

    // Round-robin: lay out every topic-partition and deal them like cards.
    static Map<String, List<String>> roundRobin(List<String> consumers, Map<String, Integer> topics) {
        Map<String, List<String>> out = new TreeMap<>();
        consumers.forEach(c -> out.put(c, new ArrayList<>()));
        List<String> sorted = new ArrayList<>(consumers);
        Collections.sort(sorted);
        int i = 0;
        for (var t : new TreeMap<>(topics).entrySet())
            for (int p = 0; p < t.getValue(); p++)
                out.get(sorted.get(i++ % sorted.size())).add(t.getKey() + "-" + p);
        return out;
    }

    public static void main(String[] args) {
        Map<String, Integer> orders = Map.of("orders", 6);
        System.out.println("3 consumers, range:   " + range(List.of("c1", "c2", "c3"), orders));
        System.out.println("4 consumers, range:   " + range(List.of("c1", "c2", "c3", "c4"), orders));
        List<String> eight = List.of("c1", "c2", "c3", "c4", "c5", "c6", "c7", "c8");
        System.out.println("8 consumers, range:   " + range(eight, orders));
        Map<String, Integer> two = Map.of("orders", 3, "payments", 3);
        List<String> two2 = List.of("c1", "c2");
        System.out.println("2 topics x 3, range:  " + range(two2, two));
        System.out.println("2 topics x 3, rr:     " + roundRobin(two2, two));
    }
}
```

```output
3 consumers, range:   {c1=[orders-0, orders-1], c2=[orders-2, orders-3], c3=[orders-4, orders-5]}
4 consumers, range:   {c1=[orders-0, orders-1], c2=[orders-2, orders-3], c3=[orders-4], c4=[orders-5]}
8 consumers, range:   {c1=[orders-0], c2=[orders-1], c3=[orders-2], c4=[orders-3], c5=[orders-4], c6=[orders-5], c7=[], c8=[]}
2 topics x 3, range:  {c1=[orders-0, orders-1, payments-0, payments-1], c2=[orders-2, payments-2]}
2 topics x 3, rr:     {c1=[orders-0, orders-2, payments-1], c2=[orders-1, payments-0, payments-2]}
```

Read the lines in order. With three consumers and six partitions the split is perfect: two each. With four, six does not divide evenly, so the first two members (in sorted member-id order) get two and the others get one. Load is now uneven — `c1` and `c2` carry twice the traffic of `c3` and `c4` if partitions are equally busy.

With eight consumers, `c7` and `c8` get nothing. They are connected, they heartbeat, they count as members — and they do no work. This is the most important sizing rule for groups: **the useful number of consumers in a group is at most the number of partitions** of the topics it reads.

The last two lines show why range can skew. Range works topic by topic, and in each topic it gives the "extra" partition to the same first member. With two topics of three partitions, `c1` ends up with four partitions and `c2` with two. Round-robin deals across all topic-partitions together and gets a 3/3 split. The sticky assignors also balance across topics, and additionally try to keep each partition where it was.

### Balance is by partition count, not by traffic

Every built-in assignor balances the *number* of partitions, not the bytes or records in them. If partition 3 holds a very busy key (a "hot partition", see [[c11-hot-partitions]]), whichever member owns it will lag behind no matter how the counts look. The fix is upstream: a better partition key or more partitions, not a different assignor.

### Elastic scaling

Because the assignment is recomputed whenever members join or leave, a group scales elastically. In Kubernetes, raising a deployment from 3 to 6 replicas adds 3 members; the group rebalances and the six-partition topic is now read at one partition per pod. Scaling down hands partitions back. Crashes are handled the same way: if a member stops heartbeating for `session.timeout.ms` (default 45 seconds since Kafka 3.0), the coordinator removes it and its partitions go to the survivors, who continue from the last committed offsets.

That last point has a consequence. Records the crashed member processed but had not yet committed will be read again by the new owner. Groups give **at-least-once** delivery across failures unless you design for more; [[c11-at-least-once]] and [[c11-idempotent-consumers]] cover how to live with that.

> [!TIP] Plan partitions for peak consumers
> The partition count is the ceiling on parallelism for every group that reads the topic, and increasing it later changes which partition each key maps to. Choose it at topic creation for the largest consumer group you expect, with headroom. [[c11-partition-count]] walks through the arithmetic.

### Load balancing versus fan-out

Everything above happens *inside* one group. Across groups, nothing is shared: each group gets its own full assignment of all partitions and its own committed offsets. So:

- **Same `group.id`** — instances split the partitions; each record is processed by one of them. This is a work queue.
- **Different `group.id`s** — each group sees every record. This is publish/subscribe.

```mermaid title="One topic, two groups"
flowchart LR
  subgraph T["topic orders"]
    P0[P0]
    P1[P1]
    P2[P2]
    P3[P3]
  end
  subgraph G1["group fulfillment-service"]
    A[consumer A]
    B[consumer B]
  end
  subgraph G2["group analytics-service"]
    X[consumer X]
  end
  P0 --> A
  P1 --> A
  P2 --> B
  P3 --> B
  P0 --> X
  P1 --> X
  P2 --> X
  P3 --> X
```

Fulfilment splits the four partitions between two instances. Analytics, with one instance, reads all four. Neither group slows the other down beyond normal broker load, because reading does not modify the log.

## One Consumer per Partition per Group {#c11-one-partition-one-consumer}

**One consumer per partition per group** is the rule that, inside a single consumer group, each partition is owned by at most one member at a time. Two members of the same group never read the same partition simultaneously. Members of *different* groups can, and do, read the same partition at the same time.

### Why Kafka enforces it

The rule exists to protect two properties that would be lost without it.

The first is **ordering**. Kafka guarantees that records within a partition are stored and delivered in offset order. If producers use an entity id such as `orderId` as the key, all events for one order land in one partition (see [[c11-key-affinity]]). With a single reader, `OrderCreated` is processed before `PaymentCaptured`, which is processed before `OrderShipped`. If two members shared the partition and took alternate batches, the second batch might finish before the first, and the shipping step could run against an order the system has not yet created.

The second is **simple progress tracking**. A group's position in a partition is one number: the committed offset, meaning "everything before this has been processed". That works only because one reader moves through the partition sequentially. With two readers, offset 500 might be finished while 480 is still in flight, and a single number could no longer describe what is done. Kafka would need per-record acknowledgements, which is the design of a traditional queue such as RabbitMQ, with the bookkeeping cost that implies (see [[c11-vs-traditional-messaging]]).

So the rule is not a limitation that slipped in. It is the trade Kafka makes to get cheap, ordered, high-throughput reading: parallelism comes from the number of partitions, not from the number of readers per partition.

### What it implies

Several practical facts follow directly.

**Parallelism per group equals the partition count.** A topic with 12 partitions can be processed by at most 12 consumers in one group. A thirteenth is idle; it is not useless, because it becomes a hot standby that takes over immediately when another member leaves, but it adds no throughput.

**A member can own many partitions; a partition cannot have many owners.** One consumer reading all 12 partitions is perfectly valid — that is what a group of one does. The relation is one-to-many from consumer to partitions.

**Ownership can move, but never overlaps on purpose.** During a rebalance, a partition is revoked from one member before it is assigned to another. With the eager protocol every member stops first; with the cooperative protocol only the moving partitions pause (see [[c11-cooperative-rebalance]]). In normal operation the protocol makes sure an old owner has given up a partition before the new owner starts.

There is one edge case to know. If a member stalls — for example a long garbage-collection pause or a handler that blocks longer than `max.poll.interval.ms` (default 5 minutes) — the group may decide it has left and hand its partitions to someone else. When the stalled member wakes up it may still hold a batch of records and process them before it notices it was kicked out. For a moment, two processes have handled records from the same partition. Its offset commit will then be rejected by the coordinator, because its group membership is out of date, but the side effects already happened. This is one reason consumers should be idempotent, and why [[c11-max-poll]] tuning matters.

### Getting more parallelism without breaking the rule

When processing is slow and the partition count is fixed, teams reach for one of these options.

| Option | How it works | What it costs |
|---|---|---|
| Add partitions | More partitions allows more members | Changes key-to-partition mapping for new records; plan it |
| Faster handler | Batch database writes, cache lookups, avoid per-record round trips | Engineering effort, but no ordering risk |
| Worker pool per consumer | The polling thread hands records to a thread pool | Breaks per-partition order unless you route by key; offset commits get harder |
| Key-ordered parallel library | e.g. Confluent Parallel Consumer: parallel by key inside a partition | Extra dependency; tracks completed offsets per record |

The worker-pool option is where the rule gets broken by accident. If one consumer polls a batch from partition 0 and submits each record to an eight-thread executor, the eight threads finish in any order. Kafka still believes partition 0 has one reader, but your code has turned it into eight. If ordering per key matters, route records to workers by `hash(key) % workers` so each key always goes to the same thread, and commit only offsets for which every earlier record has finished.

Note also that the `KafkaConsumer` object itself is not thread-safe: all calls to it, including `poll` and `commitSync`, must come from one thread (the exception is `wakeup()`, which may be called from another thread to interrupt a blocking poll).

> [!NOTE] Share groups in Kafka 4.x
> KIP-932 adds **share groups**, in which several consumers can read the same partition and acknowledge records individually, like a queue. They arrived as early access in Kafka 4.0 and are not the classic consumer groups this lesson describes. Classic groups keep the one-owner rule.

## How it works internally

A consumer group needs somewhere to keep its membership and its offsets. Kafka uses brokers for both.

**The group coordinator.** Each group is managed by one broker, its coordinator. Kafka picks it deterministically: it hashes the `group.id` to one partition of the internal topic `__consumer_offsets` (50 partitions by default, set by `offsets.topic.num.partitions`), and the broker leading that partition is the coordinator. All of the group's membership traffic and offset commits go to that broker. If it fails, leadership of that `__consumer_offsets` partition moves to another broker, which becomes the coordinator and rebuilds group state by reading the partition.

**Joining (classic protocol).** A new consumer first asks any broker which broker is its coordinator (`FindCoordinator`). It then sends `JoinGroup` with its subscription. The coordinator waits for current members to rejoin too, picks a leader, and gives the leader the full member list. The leader runs the assignor and returns the plan in `SyncGroup`; the coordinator sends each member its share. From then on each member sends heartbeats (every `heartbeat.interval.ms`, default 3 seconds) on a background thread. Each completed rebalance bumps the group's **generation**, an epoch number; commits from an older generation are rejected, which is what stops a zombie member from overwriting progress.

```mermaid title="Classic join and sync"
sequenceDiagram
  participant C1 as consumer c1
  participant C2 as consumer c2 (new)
  participant G as coordinator broker
  C2->>G: JoinGroup(orders)
  G-->>C1: heartbeat reply: rebalance in progress
  C1->>G: JoinGroup(orders)
  G-->>C1: you are leader, members c1 and c2
  G-->>C2: you are a follower
  C1->>G: SyncGroup(plan: c1 gets P0,P1, c2 gets P2,P3)
  C2->>G: SyncGroup(empty)
  G-->>C1: assigned P0,P1
  G-->>C2: assigned P2,P3
```

**The new protocol (KIP-848).** With `group.protocol=consumer`, members send a periodic `ConsumerGroupHeartbeat` that carries their subscription, and the coordinator computes assignments on the broker with a server-side assignor (`uniform` or `range`). There is no group-wide join barrier: members converge on the target assignment incrementally. It is generally available from Kafka 4.0 for brokers and Java clients; older clients keep using the classic protocol.

**Offsets.** When a member commits, the coordinator appends a record to the group's `__consumer_offsets` partition with key (group, topic, partition) and value (offset, metadata). The topic is log-compacted, so only the latest commit per key is retained. [[c11-offset-storage]] explains the format and retention.

**Lag.** For each partition, the group's **lag** is the log-end offset minus the committed offset — how many records the group still has to process. `kafka-consumer-groups.sh` reports it per partition, together with which member owns each partition:

```bash title="Describe a group"
kafka-consumer-groups.sh --bootstrap-server localhost:9092 \
  --describe --group fulfillment-service
```

The output has the columns `GROUP`, `TOPIC`, `PARTITION`, `CURRENT-OFFSET`, `LOG-END-OFFSET`, `LAG`, `CONSUMER-ID`, `HOST` and `CLIENT-ID`. A partition showing `-` in `CONSUMER-ID` has no current owner, which happens when the group is empty or mid-rebalance. Lag monitoring is covered in [[c11-consumer-lag]].

## In real systems

**One group per service.** The convention is that `group.id` names the consuming application, often with the environment: `fulfillment-service`, `fraud-scoring.prod`. All instances of a service share it; every distinct service has its own. This makes fan-out free: adding a new downstream service never requires producer changes, it only requires a new group.

**Rolling deploys.** Each pod restart is a member leaving and rejoining. With default settings every restart causes a rebalance, and with the eager protocol each rebalance pauses the whole group. Production teams use the cooperative-sticky assignor and **static membership** (`group.instance.id`, a stable per-pod identity) so that a quick restart does not move partitions at all. Both are explained in [[c11-rebalancing]].

**Replays with a fresh group.** Because a new `group.id` has no committed offsets, starting a consumer under a new group with `auto.offset.reset=earliest` reads a topic from its oldest retained record, without disturbing the production group. Teams use this to backfill a new database or debug a stream.

**Autoscaling on lag.** Tools such as KEDA scale consumer deployments on group lag. They cap the replica count at the partition count, because more replicas than partitions would only add idle members.

## Trade-offs and alternatives

Consumer groups give horizontal scaling, automatic failover and independent fan-out with very little code. The costs are structural: parallelism is capped by partitions, ordering exists only within a partition, membership changes cause rebalances that pause some or all consumption, and failover implies re-delivery of uncommitted records.

When those costs do not fit, the alternatives are:

- **Manual assignment** with `assign()`, when a process must read specific partitions (for example a state store that owns partition 3) and you handle failover yourself.
- **Kafka Streams or Flink**, which build on groups but add state, repartitioning and exactly-once processing ([[c11-kafka-streams]]).
- **A traditional queue or share groups**, when the workload is a pool of independent jobs with no ordering need and you want more workers than partitions.

## Common mistakes

> [!MISTAKE] Scaling consumers past the partition count
> Running 10 instances on a 3-partition topic leaves 7 idle. Lag does not improve. Check the partition count before adding replicas, and add partitions if you need more parallelism.

**Reusing a `group.id` across different applications.** If `billing` and `email` both use `group.id=orders-consumer`, they become one group and split the partitions: billing sees some orders and email sees the others. Each application must have its own group id.

**Expecting a new group to read history.** A brand-new group has no committed offsets, so it starts wherever `auto.offset.reset` says. The default is `latest`, which means a new group sees only records produced after it joins. Set `earliest` when the group should start from the beginning.

**Parallelising inside the consumer without thinking about order.** Handing records to a thread pool raises throughput but processes a partition's records concurrently. Route by key and commit carefully, or keep one thread per partition.

**Ignoring idle members in dashboards.** An idle member looks healthy: it is connected and heartbeating. Monitor partitions per member and lag per partition, not only "consumers up".

## Interview perspective

**"How do you scale a Kafka consumer?"** A strong answer: add instances with the same `group.id`; the group divides partitions among them; the maximum useful count is the partition count; beyond that, add partitions (planned, because it remaps keys) or make processing faster. Mention that rebalances happen during scaling and that cooperative-sticky assignment reduces their impact.

**"Two services need the same events. How?"** Different group ids. Each group has its own offsets and receives every record. Producers do not change.

**"Why can't two consumers in a group read one partition?"** Ordering per partition and a single committed offset per partition. Explain both; interviewers look for the offset-tracking reason, not only ordering.

**Follow-up: "What happens when a consumer crashes?"** Missed heartbeats for `session.timeout.ms` remove it, a rebalance assigns its partitions to others, and they resume from the last committed offsets, so uncommitted records are reprocessed. That leads naturally into idempotent processing.

## Practice

1. A topic has 8 partitions. A group starts with 3 consumers using the range assignor. Write down each member's partitions. Then a fourth joins: what changes?
2. Modify `AssignmentDemo` to print the assignment for 2 consumers reading three topics of 5 partitions each, with range and round-robin. Which member is overloaded under range, and by how much?
3. Your team runs `fulfillment-service` with 6 pods on a 6-partition topic and lag keeps growing during sales. List three options, with what each would cost.
4. Explain to a colleague why their new `audit-service` received no historical records even though the topic retains 7 days.

```quiz
Q: A topic has 6 partitions. A consumer group has 9 running members. How many members receive records?
- [ ] 9, each receiving two-thirds of a partition
- [x] 6; the other 3 are idle standbys
- [ ] 3, because 9 does not divide 6
> Partitions are the unit of assignment and are never split. At most one member per group owns each partition, so 6 members get one partition each and 3 get none. They still matter as standbys that take over when a member leaves.
```

```quiz
Q: Services A and B both need every record from the `payments` topic. What should their group ids be?
- [ ] The same id, so Kafka load-balances between them
- [x] Different ids, so each group has its own offsets and receives every record
- [ ] No group id; use `assign()` for both
> Members of the same group split partitions, so each service would see only part of the data. Different groups each get a complete, independent view. `assign()` would work but gives up automatic failover and offset management for no benefit here.
```

```quiz
Q: Which is the main reason Kafka allows only one reader per partition within a group?
- [ ] Brokers cannot serve two fetches for one partition at once
- [ ] It saves network bandwidth
- [x] It keeps processing in offset order and lets one committed offset describe the group's progress
> Brokers happily serve many readers of one partition, which is how multiple groups work. The rule is about the group: one sequential reader means records are processed in order and "everything before offset N is done" stays true, so progress fits in one number.
```

## Quick revision {#quick-revision}

- Consumer group = consumers sharing a `group.id`; Kafka divides the subscribed partitions among them.
- Each partition: exactly one owner per group. Same group = load balancing; different groups = fan-out.
- Useful consumers per group ≤ partition count; extras are idle standbys.
- Assignors: `RangeAssignor` (per-topic blocks, can skew), `RoundRobinAssignor`, `StickyAssignor`, `CooperativeStickyAssignor`. Java client default since 3.0: `[RangeAssignor, CooperativeStickyAssignor]`.
- Assignors balance partition counts, not traffic; hot keys still overload one member.
- Coordinator = leader of the `__consumer_offsets` partition chosen by hashing `group.id` (50 partitions default).
- Classic protocol: JoinGroup, leader runs assignor, SyncGroup, heartbeats; generation number fences zombies. KIP-848 (`group.protocol=consumer`, GA in 4.0): broker-side assignment.
- Failover resumes from committed offsets → uncommitted records are re-delivered (at-least-once).
- `KafkaConsumer` is single-threaded; thread pools inside a consumer can break per-partition order.
- New group + default `auto.offset.reset=latest` reads only new records.

## Key takeaways {#key-takeaways}

- A consumer group turns many processes into one logical reader by giving each partition to exactly one member.
- Parallelism comes from partitions: plan the partition count for the largest group you will run.
- One owner per partition keeps per-key ordering and makes progress a single committed offset per partition.
- Different groups never interfere; adding a service means adding a group, not changing producers.
- Membership changes trigger rebalances and failover re-delivers uncommitted records, so consumers should be idempotent.
