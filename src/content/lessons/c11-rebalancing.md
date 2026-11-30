---
summary: A rebalance is how a Kafka consumer group reassigns partitions when its membership changes. You will learn what triggers one, what happens step by step, how the eager and cooperative protocols differ, how to commit safely when partitions move, and how to stop rebalance storms with sticky assignment, static membership and correct timeouts.
difficulty: intermediate
minutes: 45
objectives:
  - List the events that trigger a consumer group rebalance and explain how each is detected
  - Trace an eager and a cooperative rebalance and compare which partitions pause in each
  - Implement a `ConsumerRebalanceListener` that commits progress before partitions are revoked
  - Diagnose a rebalance storm from its symptoms and choose the right fix
  - Configure static membership and the cooperative-sticky assignor for rolling deploys
---

## Introduction

A consumer group divides a topic's partitions among its members (see [[c11-consumer-groups]]). That division cannot be fixed, because the members are not fixed: pods are deployed, autoscaled, killed by the out-of-memory killer, and paused by long garbage collections. Every time the set of members changes, somebody must decide again which member owns which partition, and the old owners must stop reading the partitions they are giving up before the new owners start. That coordinated reassignment is a **rebalance**.

Rebalances are what make groups elastic and fault-tolerant. They are also the most common source of operational pain in Kafka consumers. During a classic rebalance the whole group stops consuming; if rebalances happen every few seconds the group makes no progress at all, lag climbs, and records get processed twice because ownership moved before progress was committed.

This lesson explains what triggers a rebalance, what happens during one, the difference between the older eager protocol and the cooperative protocol, how to handle partition revocation in code, and how to prevent rebalance storms. It describes the classic group protocol used by Kafka 3.x clients and notes where the KIP-848 protocol (generally available in Kafka 4.0) changes things.

## Before you start

- [[c11-consumer-groups]] — group membership, the one-owner-per-partition rule, the group coordinator and assignors.
- [[c11-consumers]] — the poll loop; rebalance work happens inside `poll()`.
- [[c11-offsets]] — committed offsets, which decide where a new owner starts. [[c11-auto-vs-manual-commit]] is especially relevant.
- [[c11-max-poll]] — `max.poll.interval.ms` and `max.poll.records`, the most frequent cause of unexpected rebalances.

## The intuition

Think of a library reading room where volunteers transcribe six ledgers. A supervisor (the coordinator) keeps a list of who has which ledger. When a new volunteer walks in, the supervisor must give them some work.

The old way: the supervisor rings a bell, **everyone** puts their ledger back on the desk, writes a bookmark, and waits. The supervisor redistributes all six ledgers, mostly back to the same people, and work resumes. Simple and safe, but the whole room stopped to give one person one ledger.

The newer way: the supervisor tells only the volunteer who is about to lose a ledger to bookmark and return it. Everyone else keeps transcribing. Once that ledger is back on the desk, the supervisor hands it to the newcomer. Only one ledger was idle for a moment.

The first is the **eager** protocol; the second is the **cooperative** (incremental) protocol. The analogy captures the pause; what it leaves out is that a "volunteer who walked out" in Kafka is often one who merely looked away for too long, which is how rebalance storms start.

## What triggers a rebalance

A rebalance starts when the coordinator learns that the group's membership or subscription has changed. The triggers are:

| Trigger | How it is detected |
|---|---|
| A consumer joins | It sends `JoinGroup` on its first `poll()` after `subscribe()` |
| A consumer leaves cleanly | `close()` sends `LeaveGroup` (dynamic members only) |
| A consumer crashes or is cut off | No heartbeat for `session.timeout.ms` (default 45 s since Kafka 3.0) |
| A consumer stops polling | Gap between `poll()` calls exceeds `max.poll.interval.ms` (default 300 s); the client leaves the group itself |
| Subscription changes | A member subscribes to different topics, or a regex subscription matches a new topic |
| Partition count changes | A subscribed topic gains partitions |

Two of these are worth separating, because they cover different failures. **Heartbeats** are sent by a background thread every `heartbeat.interval.ms` (default 3 s), so they prove the *process* is alive. The **poll interval** proves the *application* is still making progress: if your handler blocks for six minutes on a slow database, heartbeats keep flowing, but the client notices that `poll()` has not been called within `max.poll.interval.ms`, leaves the group, and the coordinator rebalances. Your next `poll()` after the slow work then rejoins, which causes another rebalance.

## What happens during a rebalance

Under the classic protocol, a rebalance runs in rounds controlled by the coordinator:

1. The coordinator marks the group as rebalancing and tells members, in their next heartbeat response, to rejoin.
2. Each member, inside its next `poll()`, runs its revocation logic and sends `JoinGroup`. The coordinator waits until all known members have rejoined, or until the rebalance timeout (equal to `max.poll.interval.ms` for the Java consumer) expires; members that do not rejoin in time are dropped.
3. One member, the group leader, receives the member list and runs the assignor.
4. All members send `SyncGroup`; the coordinator hands each its new partitions.
5. Each member runs its assignment logic, looks up the committed offset for each new partition, and resumes fetching. The group's **generation** number has increased by one.

The waiting in step 2 is why a single slow member can stall a whole group: everyone else has stopped and is waiting at the barrier for the last member to call `poll()`.

## Handling revocation in code

Whatever the protocol, a partition that moves to another member is picked up at the group's last committed offset. If your consumer processed records 100–149 but had committed only up to 100, the new owner reprocesses 100–149. To shrink that window, commit when partitions are taken away. The client gives you a hook for this, `ConsumerRebalanceListener`, whose callbacks run on the polling thread inside `poll()`:

```java title="CommitOnRevoke.java"
import java.time.Duration;
import java.util.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.TopicPartition;

public class CommitOnRevoke {
    // Progress we have processed but not yet committed, per partition.
    private final Map<TopicPartition, OffsetAndMetadata> pending = new HashMap<>();
    private final KafkaConsumer<String, String> consumer;

    CommitOnRevoke(KafkaConsumer<String, String> consumer) { this.consumer = consumer; }

    void run() {
        consumer.subscribe(List.of("orders"), new ConsumerRebalanceListener() {
            @Override
            public void onPartitionsRevoked(Collection<TopicPartition> partitions) {
                // Still the owner here: commit what we finished so the next owner skips it.
                Map<TopicPartition, OffsetAndMetadata> toCommit = new HashMap<>();
                for (TopicPartition tp : partitions) {
                    OffsetAndMetadata o = pending.remove(tp);
                    if (o != null) toCommit.put(tp, o);
                }
                if (!toCommit.isEmpty()) consumer.commitSync(toCommit);
            }

            @Override
            public void onPartitionsAssigned(Collection<TopicPartition> partitions) {
                System.out.println("now own " + partitions);
            }

            @Override
            public void onPartitionsLost(Collection<TopicPartition> partitions) {
                // Ownership already gone (e.g. session expired): committing would be rejected.
                partitions.forEach(pending::remove);
            }
        });

        while (true) {
            for (ConsumerRecord<String, String> r : consumer.poll(Duration.ofMillis(500))) {
                handle(r);
                pending.put(new TopicPartition(r.topic(), r.partition()),
                            new OffsetAndMetadata(r.offset() + 1)); // next offset to read
            }
            consumer.commitAsync(new HashMap<>(pending), null);
        }
    }

    void handle(ConsumerRecord<String, String> r) { /* business logic */ }
}
```

This is a class fragment that needs `kafka-clients` and a broker, so it has no output here. Three details carry the safety:

- The committed value is `offset + 1`, the *next* record to read, which is the Kafka convention ([[c11-offsets]]).
- `commitSync` in `onPartitionsRevoked` blocks until the coordinator confirms. An asynchronous commit here could still be in flight when the new owner reads the committed offset. [[c11-commit-sync-async]] explains the difference.
- `onPartitionsLost` exists because sometimes the member is told after the fact that it no longer owns partitions, for example when its session expired. Committing then would fail, since the generation is stale, and another member may already be processing those records.

Even with this listener, a crash (as opposed to a clean revoke) still re-delivers anything uncommitted. A rebalance listener narrows the duplicate window; idempotent processing closes it ([[c11-idempotent-consumers]]).

## Eager vs Cooperative Rebalancing {#c11-cooperative-rebalance}

**Eager** and **cooperative** are the two ways a classic consumer group can carry out a rebalance. In an eager rebalance every member gives up *all* of its partitions before the new assignment is computed, so the whole group stops consuming. In a cooperative (incremental) rebalance members keep the partitions they will still own and give up only the ones that must move, so most of the group keeps consuming throughout.

### Eager: stop the world

Eager rebalancing is what the original protocol does with `RangeAssignor`, `RoundRobinAssignor` and `StickyAssignor`. When a rebalance starts, each member calls `onPartitionsRevoked` with *every* partition it owns, stops fetching, and rejoins. Only after the new assignment arrives does each member get `onPartitionsAssigned` and resume.

The advantage is simplicity: at the moment of reassignment nobody owns anything, so there is no possibility of two members both believing they own a partition. The cost is that a rebalance caused by one member joining a 50-member group pauses all 50. In a rolling deploy of 50 pods, the group can be stopped dozens of times.

### Cooperative: move only what must move

Cooperative rebalancing (KIP-429, Kafka 2.4) is used when every member runs `CooperativeStickyAssignor`. It works in two rounds:

1. **First rebalance.** Members rejoin *while still owning and consuming* their partitions, and report what they own. The assignor computes the target. Each member compares the target with its current set and revokes only the partitions it is losing. Partitions that are moving are not assigned to anyone yet.
2. **Second rebalance.** Members that revoked something trigger an immediate follow-up rebalance. Now that those partitions are free, they are assigned to their new owners.

A partition is never owned by two members at once, because it is released in round one and claimed in round two. Partitions that do not move are never paused.

The program below models what happens when a fourth consumer joins a group of three reading six partitions. The sticky step keeps as much of the old assignment as possible while balancing counts, and then counts how many partitions changed owner.

```java title="RebalanceDemo.java"
import java.util.*;

public class RebalanceDemo {
    // Sticky reassignment: keep what each member owns, move only the excess.
    static Map<String, List<Integer>> sticky(Map<String, List<Integer>> old,
                                            List<String> members, int partitions) {
        Map<String, List<Integer>> next = new TreeMap<>();
        Deque<Integer> free = new ArrayDeque<>();
        for (int p = 0; p < partitions; p++) free.add(p);
        // Quotas: the members owning most keep the larger share, so fewer partitions move.
        List<String> byLoad = new ArrayList<>(members);
        byLoad.sort((x, y) -> old.getOrDefault(y, List.of()).size()
                - old.getOrDefault(x, List.of()).size());
        Map<String, Integer> quota = new HashMap<>();
        for (int i = 0; i < byLoad.size(); i++)
            quota.put(byLoad.get(i), partitions / members.size()
                    + (i < partitions % members.size() ? 1 : 0));
        for (String m : members) {
            List<Integer> keep = new ArrayList<>();
            for (int p : old.getOrDefault(m, List.of()))
                if (keep.size() < quota.get(m)) { keep.add(p); free.remove(p); }
            next.put(m, keep);
        }
        for (String m : members)
            while (next.get(m).size() < quota.get(m)) next.get(m).add(free.poll());
        return next;
    }

    static int moved(Map<String, List<Integer>> a, Map<String, List<Integer>> b) {
        int n = 0;
        for (var e : b.entrySet())
            for (int p : e.getValue())
                if (!a.getOrDefault(e.getKey(), List.of()).contains(p)) n++;
        return n;
    }

    public static void main(String[] args) {
        Map<String, List<Integer>> before = new TreeMap<>(Map.of(
                "c1", List.of(0, 1), "c2", List.of(2, 3), "c3", List.of(4, 5)));
        List<String> members = List.of("c1", "c2", "c3", "c4");
        Map<String, List<Integer>> after = sticky(before, members, 6);
        System.out.println("before:  " + before);
        System.out.println("after:   " + after);
        System.out.println("eager revokes every partition: 6, partitions that change owner: "
                + moved(before, after));
        System.out.println("cooperative revokes only those: " + moved(before, after));
    }
}
```

```output
before:  {c1=[0, 1], c2=[2, 3], c3=[4, 5]}
after:   {c1=[0, 1], c2=[2, 3], c3=[4], c4=[5]}
eager revokes every partition: 6, partitions that change owner: 1
cooperative revokes only those: 1
```

Only partition 5 needs a new owner. An eager rebalance would still revoke all six, pause the group, and hand five of them straight back to the same members. A cooperative rebalance revokes partition 5 from `c3` in round one and gives it to `c4` in round two; partitions 0–4 never stop.

```mermaid title="Cooperative rebalance when c4 joins"
sequenceDiagram
  participant C3 as c3 (owns 4,5)
  participant C4 as c4 (new)
  participant G as coordinator
  C4->>G: JoinGroup
  C3->>G: JoinGroup (still consuming 4,5)
  G-->>C3: target: keep 4
  Note over C3: onPartitionsRevoked([5]), commit, stop 5
  C3->>G: JoinGroup again (round 2)
  C4->>G: JoinGroup
  G-->>C4: assigned 5
  Note over C3: partition 4 consumed throughout
```

### Callback differences you must know

With eager assignment, `onPartitionsRevoked` receives all owned partitions at the start of every rebalance. With cooperative assignment it receives **only the partitions being taken away**, and is not called at all if nothing is lost; `onPartitionsAssigned` receives only the *newly added* partitions (possibly an empty set). Code written for eager that "clears all local state in onPartitionsRevoked and rebuilds it in onPartitionsAssigned" breaks under cooperative, because it would drop state for partitions it still owns. Keep per-partition state keyed by `TopicPartition` and touch only the partitions in the callback argument.

### Switching a running group

All members of a group must agree on the protocol. To move a live group from eager to cooperative without downtime, the Kafka documentation describes two rolling bounces: first deploy every member with `CooperativeStickyAssignor` added to `partition.assignment.strategy` alongside the old assignor, then deploy again with only `CooperativeStickyAssignor`. Removing the old assignor in a single bounce can leave members on different protocols.

### Under the KIP-848 protocol

With `group.protocol=consumer` (Kafka 4.0+), the broker computes assignments and members reconcile toward them individually through heartbeats. Revocation is always incremental, and there is no group-wide barrier where all members must rejoin. The `ConsumerRebalanceListener` callbacks still fire, with the cooperative-style partial sets. The client-side `partition.assignment.strategy` setting does not apply under this protocol; the server-side assignor is chosen with `group.remote.assignor`.

| | Eager | Cooperative |
|---|---|---|
| Partitions revoked | All, from every member | Only those that move |
| Consumption during rebalance | Whole group paused | Unmoved partitions continue |
| Rounds | One | Two (revoke, then assign) |
| Assignors | Range, RoundRobin, Sticky | CooperativeSticky |
| Callback arguments | Full sets | Deltas only |

## Rebalance Storms & Sticky Assignment {#c11-rebalance-storms}

A **rebalance storm** is a state in which a consumer group rebalances repeatedly — one rebalance triggers conditions that cause the next — so the group spends most of its time reassigning partitions instead of processing records. **Sticky assignment** is the assignor behaviour of keeping partitions with their current owners whenever balance allows; together with static membership and correct timeouts it is the main defence against storms.

### How a storm builds

The most common pattern starts with slow processing. A consumer polls 500 records (the default `max.poll.records`); each takes a database call of 800 ms during an incident, so the batch needs 400 seconds. At 300 seconds the client exceeds `max.poll.interval.ms` and leaves the group. The coordinator rebalances; the other members pause (eager) and take over its partitions, which are now hot with backlog, so *they* get large slow batches too. Meanwhile the first consumer finishes its batch, calls `poll()`, rejoins, and causes another rebalance. Each rebalance re-delivers uncommitted records, adding more work. The group can loop like this for as long as the database stays slow.

Other common causes:

- **Rolling deploys** of many pods with dynamic membership: each pod leaving and rejoining is two rebalances.
- **Liveness probes** that restart pods during long processing or GC, turning a brief stall into a leave and a join.
- **Long GC pauses or CPU throttling** exceeding `session.timeout.ms`, which was only 10 s by default before Kafka 3.0.
- **Rebalance callbacks that are slow**, such as committing huge offset maps or flushing large caches, stretching every rebalance until it hits the timeout.

The symptoms are recognisable: lag rising in a sawtooth, logs full of "Attempt to heartbeat failed since group is rebalancing" or "consumer poll timeout has expired", `CommitFailedException` because the member's generation is stale, and a high value for the consumer's rebalance-rate metrics.

### Fixes, in order of impact

**Keep each poll loop iteration short.** The poll interval must cover the slowest batch you will see. Either lower `max.poll.records` so a batch is small, or raise `max.poll.interval.ms` to match your worst handler time, or both. Moving slow work off the polling thread (with `pause()`/`resume()` on the partitions so `poll()` keeps being called without fetching more) is another option. The goal is that a consumer that is alive and working is never mistaken for one that is stuck.

**Use sticky, cooperative assignment.** `CooperativeStickyAssignor` (or the KIP-848 protocol) means a membership change pauses only the partitions that move, and moves as few as possible. Stickiness matters beyond pausing: a consumer that keeps its partitions keeps its warm caches and local state, and does not have to re-read from the last commit.

**Use static membership.** By default each consumer is a *dynamic* member: on restart it gets a new member id, so the group sees a leave and a join. Setting **`group.instance.id`** to a stable, unique value per instance, such as the Kubernetes StatefulSet pod name `orders-consumer-2`, makes it a *static* member (KIP-345, Kafka 2.3). A static member does not send `LeaveGroup` on shutdown, and when it comes back with the same instance id within `session.timeout.ms`, the coordinator gives it the same partitions without a rebalance. For a pod that restarts in 30 seconds, set `session.timeout.ms` comfortably above that, say 60–120 seconds.

```properties title="consumer.properties"
group.id=orders-consumer
# Stable per instance; must be unique within the group
group.instance.id=orders-consumer-2
partition.assignment.strategy=org.apache.kafka.clients.consumer.CooperativeStickyAssignor
# Long enough to cover a pod restart, so a restart is not a rebalance
session.timeout.ms=90000
heartbeat.interval.ms=3000
max.poll.records=200
max.poll.interval.ms=300000
```

The trade-off of static membership is slower failure detection: if a static member really dies, its partitions sit unconsumed until `session.timeout.ms` expires. Two instances sharing one `group.instance.id` is an error — the coordinator fences the older one with a `FencedInstanceIdException`.

**Make probes and callbacks cheap.** Liveness checks should test that the poll loop is progressing, not that a single record finished quickly. Rebalance callbacks should commit and return, not do heavy work.

### Sticky does not mean frozen

Stickiness is a preference applied after balance. If one member owns four partitions and another owns none, the sticky assignor still moves partitions to fix that. What it avoids is the gratuitous shuffling of the round-robin and range assignors, which can give a member an entirely different set after every rebalance even when the member count only changed by one.

## In real systems

Teams running consumers on Kubernetes typically combine three settings: cooperative-sticky assignment, static membership with pod names, and a `session.timeout.ms` that covers a restart. With those, a rolling deploy of a 12-pod group causes almost no partition movement. Spring for Apache Kafka exposes the same settings as consumer properties (`spring.kafka.consumer.properties.group.instance.id`, and so on) and runs any `ConsumerRebalanceListener` you register on the container.

Kafka Streams applications rebalance too, and pay more for each one because moving a partition can mean restoring a local state store from a changelog topic. Streams has used cooperative rebalancing by default since Kafka 2.4 and adds standby replicas for faster failover.

Dashboards should track rebalance frequency (the consumer's `rebalance-rate-per-hour` and `last-rebalance-seconds-ago` metrics in the `consumer-coordinator-metrics` group) alongside lag. A healthy group rebalances on deploys and scaling events, not continuously.

## Trade-offs and alternatives

Rebalancing is the price of automatic failover and elastic scaling. Eager rebalancing is simple and safe but pauses everything; cooperative rebalancing pauses far less but takes two rounds and requires callback code that handles partial sets. Static membership trades quicker failure detection for fewer rebalances. Very long poll intervals avoid false evictions but delay the detection of genuinely stuck consumers.

The alternative is manual partition assignment with `assign()`, which never rebalances because there is no group membership. You then own failover entirely, which is rarely worth it outside frameworks that manage it for you.

## Common mistakes

> [!MISTAKE] Not committing on revoke
> With manual commits and no `onPartitionsRevoked` handling, every rebalance hands the new owner a stale committed offset and everything since is processed twice. Commit synchronously in `onPartitionsRevoked` for the partitions being revoked.

**Heavy work in the poll loop with default limits.** 500 records × 1 s each blows the 5-minute poll interval and starts a storm. Size `max.poll.records` from your worst-case per-record time.

**Clearing all state in `onPartitionsRevoked` under cooperative assignment.** The argument is only the partitions being lost. Clear state for those partitions alone.

**Reusing a `group.instance.id`.** Copying the same instance id into every replica fences all but one. Derive it from something unique per instance, such as the pod name.

**Treating a rebalance as free.** Even a cooperative rebalance re-reads from committed offsets for moved partitions and briefly pauses them. Frequent scaling up and down by an autoscaler can be worse than a slightly over-provisioned group.

## Interview perspective

**"What triggers a rebalance?"** Joins, clean leaves, session timeouts (missed heartbeats), poll-interval timeouts (application not calling `poll()`), subscription changes and partition-count changes. Distinguishing heartbeat liveness from poll-interval progress is a strong signal.

**"Why does my consumer group keep rebalancing?"** Walk through the storm loop from slow processing, then the fixes: smaller batches or longer poll interval, cooperative-sticky assignor, static membership, safe liveness probes.

**"How do you avoid duplicates on rebalance?"** Commit synchronously in `onPartitionsRevoked`; accept that crashes still cause duplicates; make processing idempotent.

**Follow-up: "Eager vs cooperative?"** All partitions revoked vs only moving ones; one round vs two; callback arguments are deltas under cooperative.

## Practice

1. A group of 4 consumers reads 8 partitions with `CooperativeStickyAssignor`, two each. Consumer `c4` crashes. Which partitions pause, and for roughly how long, if `session.timeout.ms=45000`? What changes if `c4` is a static member that restarts in 20 seconds?
2. Change `RebalanceDemo` to start with 4 consumers owning 8 partitions and remove one. How many partitions move?
3. A handler takes up to 2 seconds per record under load. Choose `max.poll.records` and `max.poll.interval.ms` and justify them.
4. Review a listener that calls `cache.clear()` in `onPartitionsRevoked`. What breaks after switching to cooperative assignment, and how would you fix it?

```quiz
Q: In a cooperative rebalance caused by a new member joining, which partitions stop being consumed?
- [ ] All partitions in the group, until the second round completes
- [x] Only the partitions that are moving to a new owner
- [ ] None; cooperative rebalances never pause any partition
> Cooperative members keep consuming what they will still own and revoke only partitions being reassigned. Those moving partitions are idle between the revoke in round one and the assignment in round two, so "none" is wrong; "all" describes eager rebalancing.
```

```quiz
Q: A consumer's heartbeats are healthy, but it is repeatedly removed from its group during slow database incidents. What is the most likely cause?
- [ ] `session.timeout.ms` is too low
- [x] Processing a polled batch takes longer than `max.poll.interval.ms`
- [ ] The group coordinator broker is down
> Heartbeats come from a background thread, so they keep the session alive even while the application is stuck. The poll interval checks that the application calls `poll()` again in time; a slow batch breaks that and the client leaves the group. A low session timeout would show missed heartbeats instead.
```

```quiz
Q: What does setting `group.instance.id` change?
- [ ] It lets two consumers in one group read the same partition
- [ ] It makes failure detection faster
- [x] A restart that returns within `session.timeout.ms` keeps its partitions without a rebalance
> Static members do not leave on shutdown and are recognised by their instance id when they return, so a quick restart is invisible to the group. The cost is slower detection of real failures, because the coordinator waits the full session timeout. The one-owner rule is unchanged.
```

## Quick revision {#quick-revision}

- Rebalance = group recomputes partition ownership after membership or subscription changes.
- Triggers: join, `LeaveGroup`, missed heartbeats for `session.timeout.ms` (45 s default since 3.0), no `poll()` within `max.poll.interval.ms` (300 s), subscription or partition-count change.
- Classic flow: rejoin barrier → leader runs assignor → SyncGroup → new generation.
- New owner starts at the committed offset → commit with `commitSync` in `onPartitionsRevoked`; `onPartitionsLost` means you can no longer commit.
- Eager: everyone revokes everything, whole group pauses. Cooperative (`CooperativeStickyAssignor`, Kafka 2.4+): two rounds, only moving partitions pause, callbacks receive deltas.
- Eager → cooperative needs two rolling bounces.
- KIP-848 (`group.protocol=consumer`, 4.0): broker-side assignment, always incremental, no global barrier.
- Storm causes: slow batches, rolling deploys, aggressive probes, GC pauses, slow callbacks.
- Fixes: smaller `max.poll.records` / longer poll interval, cooperative-sticky, static membership (`group.instance.id`, unique per instance) with a session timeout that covers a restart.

## Key takeaways {#key-takeaways}

- Rebalancing is what makes groups elastic and fault-tolerant, and it always costs some pause and some re-delivery.
- Heartbeats prove the process is alive; the poll interval proves the application is progressing. Most surprise rebalances are poll-interval timeouts.
- Commit synchronously on revoke, and design consumers to be idempotent because crashes still re-deliver.
- Cooperative-sticky assignment pauses only the partitions that move; write callbacks that handle partial sets.
- Static membership plus a suitable session timeout turns routine restarts into non-events.
