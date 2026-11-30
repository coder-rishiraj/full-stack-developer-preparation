---
summary: A Kafka cluster is a group of brokers that store copies of every partition, elect one leader per partition, and keep the copies in step so that losing a machine loses no acknowledged data. You will learn how a record travels from producer to broker to consumer, how cluster metadata is managed with KRaft (and why ZooKeeper was removed), and how replication factor, leaders and the in-sync replica set decide durability and availability.
difficulty: intermediate
minutes: 50
objectives:
  - Explain what a broker, a cluster, a controller and a bootstrap server are, and how a client finds the right broker
  - Trace a record from `send()` through the partition leader, follower replication and the high watermark to a consumer `poll()`
  - Compare KRaft and ZooKeeper metadata management and name the Kafka versions where each changed
  - Choose a replication factor and `min.insync.replicas` for a topic and predict how many broker failures it survives for reads and writes
  - Explain how the in-sync replica set grows and shrinks and how it interacts with `acks=all` and unclean leader election
---

## Introduction

A single server that stores a stream of events has two obvious limits. It can only accept as many writes per second as one machine's disk and network allow, and when it dies, the events on it are unavailable — or gone. Apache Kafka removes both limits by spreading each topic over many servers and keeping several copies of every piece of data. The servers are called **brokers**, and a group of brokers that cooperate is a **Kafka cluster**.

This lesson explains how that cluster is organised. You will see what a broker actually does, how a producer knows which broker to send a record to, how the copies of a partition are kept identical, and what "acknowledged" really guarantees. These ideas decide the questions engineers face every week when running Kafka: *how many copies should this topic have?*, *what happens when a broker restarts during a deploy?*, *why did my producer get `NotEnoughReplicasException`?*

Everything here refers to Apache Kafka 3.x and 4.x. Kafka 4.0 (released March 2025) is the first version that runs only in **KRaft** mode, without Apache ZooKeeper; where behaviour differs by version, the version is named.

## Before you start

- [[c11-what-is-kafka]] — what Kafka is for, and the vocabulary of producers, consumers and topics.
- [[c11-distributed-commit-log]] — the idea of an append-only log addressed by offsets.
- [[c11-eda]] — why systems publish events at all; useful context but not required.
- [[d4-replication]] — general leader/follower replication. This lesson explains the Kafka version from scratch, so it is helpful rather than essential.

You only need two terms in advance. A **topic** is a named stream of records, such as `orders`. A topic is split into **partitions**, each an ordered, append-only log where every record gets a sequential number called its **offset**. Topics are taught fully in [[c11-topics]] and partitions in [[c11-partitions]]; here we care about where partitions live and how they are copied.

## The intuition

Imagine a library that keeps its most important ledgers in several branches. Each ledger has one **head branch** where new entries are written. Every other branch holding that ledger copies new entries from the head branch as soon as it can. A central office keeps the directory: which branches hold which ledger and which branch is currently the head for each.

If the head branch for a ledger burns down, the central office picks another branch that was fully up to date and makes it the new head. Readers and writers are told the new address and carry on. Nobody loses an entry, provided the office only promotes a branch that really had every entry.

Map the picture onto Kafka: branches are **brokers**, ledgers are **partitions**, the head branch is the **partition leader**, the other copies are **followers**, the set of branches that are fully caught up is the **in-sync replica set (ISR)**, and the central office is the **controller**. The analogy stops working in one place: Kafka's followers *pull* entries from the leader rather than having them pushed, and that detail matters later.

## Brokers and clusters {#c11-brokers}

A **broker** is one running Kafka server process. It listens on a network port (9092 by convention), accepts produce requests from producers, serves fetch requests from consumers and from other brokers, and stores partition data as files on its local disks. Each broker has a unique integer id set by the `node.id` property (older ZooKeeper-mode clusters used `broker.id`).

A **cluster** is a set of brokers that share the same cluster metadata: the list of topics, their partitions, where each partition's copies live, and which copy is the leader. A cluster in production usually has at least three brokers so that each partition can have three copies on three different machines. Large deployments run dozens or hundreds of brokers.

### What one broker stores

A broker does not hold whole topics. It holds **replicas** — copies of individual partitions. Suppose topic `orders` has three partitions and each partition has three copies, spread across brokers 1, 2 and 3:

| Partition | Replicas (broker ids) | Leader |
|---|---|---|
| `orders-0` | 1, 2, 3 | 1 |
| `orders-1` | 2, 3, 1 | 2 |
| `orders-2` | 3, 1, 2 | 3 |

Every broker holds a copy of every partition here, but each broker is leader for exactly one of them. That spreading is deliberate. All produce and (by default) consume traffic for a partition goes to its leader, so if one broker led all three, it would carry all the load while the others only copied. Kafka's default assignment rotates the first replica across brokers to spread leadership. On disk, each replica is a directory such as `orders-0/` under a path from the `log.dirs` setting, containing segment files ([[c11-log-anatomy]]).

The first broker in each replica list is the **preferred leader**. When a broker comes back after a restart, it rejoins as a follower; with `auto.leader.rebalance.enable=true` (the default) the controller periodically moves leadership back to preferred leaders so the load evens out again.

### How a client finds the right broker

A producer is configured with `bootstrap.servers`, for example `kafka1:9092,kafka2:9092`. These are not "the servers I will write to". They are entry points. The client connects to any one of them and sends a **metadata request**. Every broker can answer it, because every broker has a copy of the cluster metadata. The answer lists all brokers and, for each partition, its current leader.

From then on the client connects directly to the leader of whichever partition it needs. If a leader moves, the client's next request to the old leader fails with an error such as `NOT_LEADER_OR_FOLLOWER`; the client refreshes metadata and retries against the new leader. This is why listing two or three bootstrap servers is enough even for a 100-broker cluster, and why listing more than one matters: if the only bootstrap broker is down at startup, the client cannot learn anything.

> [!MISTAKE] Advertised listeners
> A broker tells clients how to reach it using its `advertised.listeners` setting, not the address the client used for bootstrap. If that value is `localhost:9092` inside a Docker container, a client on another machine bootstraps successfully, receives `localhost:9092` as the leader address, and then fails to connect. When "bootstrap works but producing times out", check `advertised.listeners` first.

### The controller

Somebody must decide which replica leads each partition, notice that a broker has died, and record the new layout. That role is the **controller**. In KRaft mode (covered below) the controller is a small group of dedicated controller nodes that run a consensus protocol; one of them is the active controller at any moment. The controller watches broker heartbeats, elects new leaders when a broker is lost, handles topic creation and deletion, and publishes every change as a metadata record that all brokers follow. The role is covered in more depth in [[c11-controller]].

### Why a cluster scales

Throughput grows by adding partitions and brokers. Writes to different partitions are independent, so a topic with 12 partitions led by 6 brokers can absorb roughly six times what one broker can, as long as producers spread their records across partitions. Adding a broker does not move existing partitions automatically; an operator reassigns some replicas to it (with `kafka-reassign-partitions.sh` or a tool such as Cruise Control) so that it starts carrying load.

## The produce → broker → consume workflow {#c11-workflow}

This section follows one record from a producer's `send()` call to a consumer's `poll()`. It is the single most useful mental model for Kafka, because every reliability setting you will meet later changes one specific step of it.

```mermaid title="One record through the cluster (acks=all)"
sequenceDiagram
  participant P as Producer
  participant L as Leader (broker 1)
  participant F as Follower (broker 2)
  participant C as Consumer
  P->>L: Produce orders-0 batch
  L->>L: Append to local log (offset 41)
  F->>L: Fetch from offset 41
  L-->>F: Records from 41
  F->>F: Append to its log
  F->>L: Fetch from offset 42
  L->>L: All ISR have 41, HW = 42
  L-->>P: Ack with offset 41
  C->>L: Fetch from offset 41
  L-->>C: Record 41 (below HW)
```

### Step 1: the producer picks a partition

The application calls `producer.send(new ProducerRecord<>("orders", "customer-17", json))`. The producer serialises key and value into bytes, then chooses a partition. If the record has a key, the default partitioner hashes the key so that the same key always lands in the same partition; without a key, records are spread across partitions. The details are in [[c11-partition-keys]]. The record is added to an in-memory **batch** for that partition, and a background sender thread ships batches to the partition leaders, grouping several batches per broker into one request ([[c11-batching-linger]]).

### Step 2: the leader appends

The leader for `orders-0` receives the produce request, validates it and appends the batch to the end of its local log. Appending assigns offsets: if the log previously ended at 40, this record becomes offset 41. The write goes to the operating system's page cache; Kafka does not call `fsync` on every write by default and relies on replication, rather than one disk, for durability ([[c11-pagecache]]).

### Step 3: followers copy the record

Followers continuously send **fetch requests** to the leader, the same kind of request a consumer sends. Each fetch says "give me records starting at offset N". The leader returns what it has from N. The follower appends those records to its own log and fetches again from the next offset. A follower's fetch position therefore tells the leader exactly how far that follower has got.

Every replica tracks its **log end offset (LEO)**: the offset the next appended record will receive. After broker 2 appends offset 41, its LEO is 42.

### Step 4: the high watermark advances

The leader computes the **high watermark (HW)**: the smallest LEO among the replicas in the ISR. Every offset below the high watermark is present on every in-sync replica, so it is called **committed**. Committed records survive the loss of the leader, because whichever in-sync follower becomes the new leader already has them.

### Step 5: the producer is acknowledged

When the leader replies depends on the producer's `acks` setting ([[c11-acks]]):

| `acks` | Leader replies when | Data lost if the leader dies right after the reply? |
|---|---|---|
| `0` | Never; the producer does not wait | Possible, and the producer would not even know the write failed |
| `1` | It has appended to its own log | Possible: followers may not have the record yet |
| `all` (or `-1`) | Every replica currently in the ISR has the record | No, as long as at least one in-sync replica survives |

`acks=all` has been the producer default since Kafka 3.0, together with `enable.idempotence=true`.

### Step 6: the consumer reads committed records

A consumer sends fetch requests to the leader and receives records **only below the high watermark**. A record at offset 41 that the leader has appended but no follower has copied yet is invisible to consumers. That rule prevents a consumer from processing a record that a leader failover could later erase. A consistent result is that consumers can see a record slightly after the producer received its acknowledgement, and with `acks=1` the producer may be acknowledged for a record no consumer ever sees.

The consumer tracks its position in each partition and periodically commits that position as an **offset** to the internal topic `__consumer_offsets`, so that after a restart it resumes where it left off ([[c11-offsets]]). Reading does not delete anything; another consumer group can read the same records independently, and the records stay until retention removes them ([[c11-retention]]).

> [!NOTE] Reading from followers
> Since Kafka 2.4 (KIP-392), consumers can fetch from a nearby follower instead of the leader by setting `client.rack` on the consumer and `replica.selector.class` on the brokers. This cuts cross-zone network cost. Followers also serve only records below the high watermark, so the visibility rule above still holds.

## KRaft vs ZooKeeper metadata {#c11-kraft-vs-zookeeper}

**Cluster metadata** is everything the cluster must agree on that is not the records themselves: which brokers are alive, which topics exist with which configuration, where each partition's replicas live, who leads each partition, which replicas are in sync, plus access-control lists and quotas. If two brokers disagreed about who leads `orders-0`, both might accept writes and the log would fork. So metadata must be stored by something that provides agreement even when machines fail. That needs a consensus protocol.

### The ZooKeeper era

From its first release until Kafka 3.x, Kafka stored metadata in **Apache ZooKeeper**, a separate coordination service with its own cluster (usually three or five nodes). One broker at a time won an election in ZooKeeper to become the controller. The controller read the state from ZooKeeper, made decisions, wrote them back, and pushed the results to every broker with RPCs.

This worked, but it had costs that grew with scale:

- **Two systems to run.** Operators deployed, secured, monitored and upgraded ZooKeeper as well as Kafka, with different configuration, tooling and failure modes.
- **Slow controller failover.** A newly elected controller had to load the full metadata from ZooKeeper before it could act. With hundreds of thousands of partitions this took long enough that partitions could be leaderless for a noticeable time.
- **A scale ceiling.** The ZooKeeper-based design practically limited clusters to a few hundred thousand partitions.
- **Inconsistent views.** Metadata reached brokers through separate pushes, so brokers could briefly disagree.

### KRaft: metadata as a Kafka log

**KRaft** (Kafka Raft, proposed in KIP-500) removes ZooKeeper and stores metadata inside Kafka itself, in an internal single-partition topic called `__cluster_metadata`. A small set of **controller** nodes forms a **quorum** that replicates this log using a variant of the Raft consensus algorithm ([[d4-raft]]). One controller is the active leader; the others are hot standbys that already hold the full log.

Every metadata change — "topic `orders` created", "leader of `orders-0` is now broker 2", "broker 3 removed from ISR of `orders-1`" — is a record appended to that log. Brokers act as consumers of the metadata log: each one fetches new records from the active controller and applies them to its in-memory view. This brings three concrete improvements:

1. **Fast failover.** A standby controller already has the log, so taking over is nearly immediate.
2. **One ordered history.** Each broker knows exactly how far through the metadata log it has applied, so views converge in a defined order instead of through ad-hoc pushes.
3. **One system.** The same binary, configuration style and security model serve both roles.

A node's role is set with `process.roles`: `broker`, `controller`, or `broker,controller` (**combined mode**, convenient for development but not recommended for production clusters). Controllers are listed in the configuration (`controller.quorum.voters` for a static quorum, or `controller.quorum.bootstrap.servers` with the dynamic quorums added in Kafka 3.9). A quorum of three controllers tolerates one controller failure; five tolerate two, because Raft needs a majority to commit a change.

### The timeline

| Version | Change |
|---|---|
| 2.8 (2021) | KRaft available as early access |
| 3.3 (2022) | KRaft marked production-ready for new clusters |
| 3.5 (2023) | ZooKeeper mode deprecated |
| 3.6 (2023) | Migration of existing ZooKeeper clusters to KRaft production-ready |
| 3.9 (2024) | Last release line that supports ZooKeeper; the bridge for migrations |
| 4.0 (2025) | ZooKeeper support removed; KRaft only |

A ZooKeeper-mode cluster cannot upgrade directly to 4.0: it must first migrate to KRaft on a 3.x release (3.9 is the recommended bridge) and then upgrade.

> [!INTERVIEW] "Why did Kafka drop ZooKeeper?"
> A strong answer names the operational cost of running two distributed systems, slow controller failover because the new controller had to reload all metadata, and the partition-count ceiling. Then say what replaced it: a Raft-replicated metadata log inside Kafka, `__cluster_metadata`, followed by every broker.

## Replication factor and leaders {#c11-replication-factor}

The **replication factor (RF)** of a topic is the number of copies of each of its partitions. With RF 3, every partition exists on three different brokers. It is set when the topic is created (`--replication-factor 3`, or the broker default `default.replication.factor`, which is 1 unless you change it) and can only be changed later by a partition reassignment.

Of the RF copies, one is the **leader** and the rest are **followers**. The leader handles all writes for the partition. Followers do nothing for clients by default; their job is to stay identical to the leader so that one of them can take over. Replication in Kafka is per partition, not per broker: broker 1 can be leader for `orders-0` and follower for `orders-1` at the same time.

### What happens when a leader fails

The controller notices a broker is gone when its heartbeats stop (in KRaft, after `broker.session.timeout.ms`, 9 seconds by default) or when the broker shuts down cleanly and says so. For every partition that broker led, the controller picks a new leader **from the ISR**, writes the change to the metadata log, and the brokers apply it. Producers and consumers get `NOT_LEADER_OR_FOLLOWER` or a metadata refresh and switch to the new leader. A clean shutdown is smoother: the broker hands off leadership before it stops (controlled shutdown), so rolling restarts cause only brief pauses.

Kafka also tags every leadership change with an increasing number, the **leader epoch**. When an old leader comes back, it compares epochs with the current leader and truncates any records it wrote that the new leader never received. Those records were never committed (they were above the high watermark), so no acknowledged `acks=all` write is lost by truncation.

### Choosing a replication factor

RF is a trade between safety and cost. Each extra copy multiplies disk use and adds replication traffic.

| RF | Survives losing | Typical use |
|---|---|---|
| 1 | Nothing: one broker failure makes the partition unavailable, and a disk failure loses it | Local development only |
| 2 | One broker, but with no margin while that broker is down | Rare; one more failure during a restart loses availability |
| 3 | Two brokers for reads; one broker for `acks=all` writes with `min.insync.replicas=2` | The production default almost everywhere |
| 5 | More failures, at much higher cost | Critical data or stretched clusters |

The table's middle row deserves a careful look because it is often misquoted. RF 3 with `min.insync.replicas=2` keeps accepting `acks=all` writes when **one** broker is down. When two are down, the partition still has a leader and can still be read, but `acks=all` producers are rejected because only one in-sync replica remains. The next section explains why.

Replicas of the same partition should sit in different failure domains. Setting `broker.rack` on each broker (for example to the cloud availability zone) makes Kafka's assignment place the copies of a partition in different racks, so losing a whole zone loses at most one copy.

## In-sync replicas (ISR) {#c11-isr}

The **in-sync replica set (ISR)** of a partition is the leader plus every follower that is currently caught up with it. Only ISR members count when the leader decides that a record is committed, and only ISR members are eligible to become leader in a normal election. The ISR is how Kafka answers a hard question: *which copies can I trust to be complete?*

### How a follower enters and leaves the ISR

A follower stays in the ISR as long as it keeps up. Since Kafka 0.9 the rule is time-based: if a follower has not caught up to the leader's log end for longer than `replica.lag.time.max.ms` (30 seconds by default since Kafka 2.5; 10 seconds before), the leader removes it from the ISR. Typical causes are a broker that is down, a long garbage-collection pause, a saturated disk, or a network problem. When the follower catches up again, the leader adds it back. Every change to the ISR is reported to the controller and recorded in the metadata, so the next election knows who is eligible.

The ISR is not a count of healthy brokers; it is a per-partition property that changes over time. A monitoring metric worth alerting on is **under-replicated partitions**: partitions whose ISR is smaller than their replica list.

### Why the ISR changes the high watermark

The high watermark is the minimum LEO over the ISR, so a slow follower that is still in the ISR holds the high watermark back, and with it consumer visibility and `acks=all` acknowledgements. Removing it lets the partition move on. This small program models that calculation for one partition.

```java title="HighWatermark.java"
import java.util.*;

public class HighWatermark {
    public static void main(String[] args) {
        // Log end offset (LEO) of each replica of one partition: next offset it will write.
        Map<String, Long> leo = new LinkedHashMap<>();
        leo.put("broker-1 (leader)", 10L);
        leo.put("broker-2", 10L);
        leo.put("broker-3", 7L);

        Set<String> isr = new LinkedHashSet<>(leo.keySet());
        System.out.println("ISR " + isr + " -> HW " + hw(leo, isr));

        // broker-3 falls behind for longer than replica.lag.time.max.ms and is removed.
        isr.remove("broker-3");
        System.out.println("ISR " + isr + " -> HW " + hw(leo, isr));
    }

    // Consumers may read offsets below the high watermark: the smallest LEO in the ISR.
    static long hw(Map<String, Long> leo, Set<String> isr) {
        return isr.stream().mapToLong(leo::get).min().orElseThrow();
    }
}
```

```output
ISR [broker-1 (leader), broker-2, broker-3] -> HW 7
ISR [broker-1 (leader), broker-2] -> HW 10
```

While broker 3 is in the ISR, offsets 7, 8 and 9 exist on the leader but are not committed: consumers cannot see them, and `acks=all` producers waiting on them are not yet acknowledged. Once broker 3 is dropped, the high watermark jumps to 10. The model is simplified — a real leader learns follower LEOs from their fetch requests and advances the high watermark gradually — but the rule it computes is the real one.

### `min.insync.replicas`: a floor under `acks=all`

Shrinking the ISR keeps the partition moving, but it has a danger. If the ISR shrinks to just the leader, `acks=all` means "the leader has it", which is no safer than `acks=1`. The topic or broker setting **`min.insync.replicas`** prevents this. When a producer with `acks=all` writes to a partition whose ISR is smaller than this value, the leader rejects the write with `NotEnoughReplicasException` instead of accepting it with weak durability. The default is 1, which gives no protection; production topics with RF 3 usually set 2.

Putting the numbers together for RF 3 and `min.insync.replicas=2`:

| Brokers down (holding replicas) | ISR size | Reads | `acks=all` writes | `acks=1` writes |
|---|---|---|---|---|
| 0 | 3 | Yes | Yes | Yes |
| 1 | 2 | Yes | Yes | Yes |
| 2 | 1 | Yes | Rejected | Yes, with risk |
| 3 | 0 | No leader | No | No |

The setting only affects producers using `acks=all`; it is a guarantee about acknowledged writes, not a read-side limit.

### Unclean leader election

If every ISR member is lost, the remaining out-of-sync replicas may hold an older copy of the log. Kafka then has two choices. With `unclean.leader.election.enable=false` (the default since 0.11) it waits, leaving the partition unavailable, until an ISR member returns. With `true` it promotes an out-of-sync replica, restoring availability but silently discarding any committed records that replica lacked. This is the consistency-versus-availability choice from the CAP theorem made concrete. Most systems keep the default; some logging or metrics pipelines choose availability.

## How it works internally

Pulling the pieces together, a healthy cluster continuously runs four loops:

1. **Controller quorum** replicates `__cluster_metadata` with Raft; the active controller makes all decisions.
2. **Brokers** heartbeat to the active controller and fetch metadata records, keeping their view current.
3. **Followers** fetch from leaders for every partition they replicate, reporting their position as they do.
4. **Leaders** shrink or expand the ISR based on follower lag, advance the high watermark, acknowledge `acks=all` producers and serve consumers up to the high watermark.

When a broker dies, loop 2 notices the missing heartbeats; the controller elects new leaders from the ISR and writes them into the metadata log; loop 2 delivers the change to every broker; clients refresh their metadata and carry on.

## In real systems

A common production baseline for a business-critical topic is three or more brokers spread across three availability zones with `broker.rack` set, RF 3, `min.insync.replicas=2`, producers on the default `acks=all` with idempotence, and `unclean.leader.election.enable=false`. Operators alert on under-replicated partitions, offline partitions (no leader), active controller count (exactly one) and ISR shrink/expand rates. Rolling restarts are done one broker at a time, waiting for under-replicated partitions to return to zero before moving on; restarting the next broker while the previous one is still catching up is how teams accidentally drop below `min.insync.replicas`.

Managed services (Amazon MSK, Confluent Cloud, Aiven) hide the brokers and controllers, but the same settings still decide what an acknowledged write means, so it pays to know them.

## Common mistakes

- **Running RF 1 in production because `auto.create.topics.enable` created the topic.** Auto-created topics use the broker defaults (`default.replication.factor` is 1). Create topics explicitly, or raise the defaults.
- **Setting `min.insync.replicas` equal to RF.** With RF 3 and min ISR 3, one broker restart blocks all `acks=all` writes. Use RF − 1.
- **Believing `acks=all` means "all replicas".** It means all replicas *currently in the ISR*. Without `min.insync.replicas`, that can be just the leader.
- **Listing a single bootstrap server.** It is only for discovery, but if that one host is down, clients cannot start.
- **Expecting a new broker to take load immediately.** Existing partitions stay where they are until reassigned.
- **Assuming consumers see a record as soon as it is appended.** They see it once it is below the high watermark.

## Interview perspective

Interviewers use this topic to see whether you understand distributed durability, not configuration trivia.

- *"Walk me through what happens when a producer sends a record."* Give the six steps: partition choice, leader append, follower fetch, high watermark, ack according to `acks`, consumer read below the high watermark.
- *"RF 3, min ISR 2: how many broker failures can you survive?"* One for `acks=all` writes, two for reads. Explain why.
- *"What is the ISR and why not just wait for all replicas?"* Waiting for all replicas lets one slow broker stall the partition; the ISR drops laggards so the partition keeps moving, and `min.insync.replicas` keeps that from weakening durability.
- *"What is unclean leader election?"* Promoting an out-of-sync replica: availability at the cost of losing committed data.
- *"ZooKeeper vs KRaft?"* As in the callout above, with versions.

A strong signal is connecting settings to failure scenarios: "with these settings, a zone outage does X to producers and Y to consumers".

## Practice

1. A topic has RF 3 and `min.insync.replicas=2`. Broker 2 is down for maintenance and broker 3 starts a 40-second garbage-collection pause. What happens to an `acks=all` producer writing to a partition with replicas on brokers 1, 2 and 3? What about an `acks=1` producer?
2. Modify `HighWatermark.java` so broker 3 rejoins the ISR after its LEO reaches 10, and print the high watermark at each step.
3. Explain to a teammate why a consumer can be slightly behind what the producer was acknowledged for, and when it is the other way round.
4. Draw the metadata flow when a topic is created in a KRaft cluster, from the admin client to every broker.

```quiz
Q: A topic has replication factor 3 and `min.insync.replicas=2`. Two of the three brokers holding a partition fail. What happens?
- [ ] The partition becomes unavailable for reads and writes
- [x] Consumers can still read, but `acks=all` producers get `NotEnoughReplicasException`
- [ ] Everything keeps working because one replica remains
- [ ] Kafka automatically creates two new replicas on other brokers
> With one live replica it is the leader and the ISR has size 1, below the minimum of 2, so `acks=all` writes are refused. Reads still work because the leader serves committed data. Kafka never re-replicates to other brokers automatically; that needs a reassignment.
```

```quiz
Q: Why can a consumer not read a record that the leader has appended but no follower has copied yet?
- [ ] The leader has not flushed it to disk
- [ ] Consumers only read from followers
- [x] It is above the high watermark, so a leader failover could erase it
- [ ] The producer has not committed its transaction
> Consumers only receive records below the high watermark, the smallest log end offset in the ISR. A record only on the leader could be truncated if a follower became leader, so exposing it would let consumers act on data that later disappears. Disk flushing is not what decides visibility.
```

```quiz
Q: What replaced ZooKeeper in Kafka 4.0?
- [ ] An external etcd cluster
- [x] A Raft-replicated metadata log, `__cluster_metadata`, managed by a controller quorum
- [ ] Each broker storing its own metadata independently
- [ ] The `__consumer_offsets` topic
> KRaft keeps metadata inside Kafka as a log replicated by controller nodes using Raft, and brokers follow it. Independent per-broker metadata would allow disagreement about leaders, which is exactly what consensus prevents. `__consumer_offsets` stores consumer positions, not cluster metadata.
```

## Quick revision {#quick-revision}

- Broker: one Kafka server process, id `node.id`; cluster: brokers sharing metadata.
- Brokers hold partition replicas; one leader per partition, rest followers; spread leadership.
- Clients bootstrap from any broker, fetch metadata, then talk to partition leaders directly; check `advertised.listeners`.
- Workflow: partition choice → leader append → followers fetch → HW = min LEO of ISR → ack per `acks` → consumers read below HW.
- `acks=all` + idempotence default since Kafka 3.0.
- KRaft: metadata in `__cluster_metadata`, Raft controller quorum (3 tolerates 1, 5 tolerates 2). Production-ready 3.3, ZK deprecated 3.5, ZK removed 4.0; migrate via 3.x (3.9 bridge).
- RF = copies per partition; RF 3 standard; set `broker.rack`; RF changes only via reassignment.
- ISR = leader + caught-up followers; laggards removed after `replica.lag.time.max.ms` (30 s).
- `min.insync.replicas` (default 1, use 2 with RF 3) rejects `acks=all` writes when ISR too small.
- RF 3 / min ISR 2: survive 1 failure for `acks=all` writes, 2 for reads.
- Unclean leader election (default off): availability over committed data.

## Key takeaways {#key-takeaways}

- A Kafka cluster scales by spreading partitions over brokers and survives failures by keeping replicas of each partition on different brokers.
- Every partition has one leader that takes all writes; followers pull from it and stand ready to replace it.
- A record is committed once every in-sync replica has it; consumers only see committed records, and `acks=all` producers are only acknowledged for them.
- The ISR lets a partition keep moving when a follower lags, and `min.insync.replicas` stops that flexibility from quietly weakening durability.
- KRaft stores cluster metadata in a Raft-replicated Kafka log; since Kafka 4.0 it is the only mode.
- RF 3 with `min.insync.replicas=2`, rack awareness and unclean election disabled is the standard production baseline.
